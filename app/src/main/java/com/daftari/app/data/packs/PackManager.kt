package com.daftari.app.data.packs

import kotlinx.coroutines.CancellationException

/** One pack in a plan: what it costs and whether it is already here. */
data class PackStep(
    val packId: String,
    val title: String,
    val downloadBytes: Long,
    val installBytes: Long,
    val alreadyPresent: Boolean
)

/**
 * Everything the download screen shows before the user commits: the total bytes over the wire, the
 * space it will take, which volume it will land on, whether Wi-Fi is needed, and what is already
 * installed. Nothing is downloaded until [PackManager.install] is called with this plan.
 */
data class PackPlan(
    val packId: String,
    val title: String,
    val version: Int,
    val steps: List<PackStep>,
    val rootId: String?,
    val downloadBytes: Long,
    val installBytes: Long,
    val freeAfterBytes: Long,
    val requiresUnmetered: Boolean,
    val blockedReason: String?,
    val needsNothing: Boolean
) {
    val canStart: Boolean get() = blockedReason == null && !needsNothing
}

sealed class InstallOutcome {
    data class Done(val installed: List<InstalledRecord>) : InstallOutcome()
    data class AlreadyPresent(val packId: String) : InstallOutcome()
    data class OutOfSpace(val neededBytes: Long, val availableBytes: Long, val rootId: String) : InstallOutcome()
    data class Paused(val packId: String, val bytesDone: Long, val totalBytes: Long, val reason: PauseReason, val message: String) : InstallOutcome()
    data class Failed(val packId: String, val message: String, val retryable: Boolean) : InstallOutcome()
}

/** The user's tap, after they have seen a [PackPlan]. */
data class DownloadConsent(val allowMetered: Boolean)

/**
 * The single entry point for the rest of the app. A screen holds one of these, asks the index for
 * content, asks for a plan when something is missing, and starts the plan when the user agrees.
 */
class PackManager(
    val index: PackIndex,
    private val store: PackStore,
    private val downloader: PackDownloader,
    private val roots: StorageRoots,
    private val network: NetworkStatus,
    private val indexStore: IndexStore,
    private val clock: Clock = Clock.System
) {
    /** Called once at app start. Reads the index, reconciles it with the disk, writes it back. */
    fun start(): ReconcileReport {
        indexStore.load()?.let { runCatching { index.restore(it) } }
        val report = store.reconcile()
        persist()
        return report
    }

    fun resolve(packId: String): ContentHandle = index.resolve(packId)

    fun catalog(): List<PackEntry> = index.snapshot()

    fun catalog(kind: PackKind): List<PackEntry> = index.snapshot(kind)

    /** Builds the pre-download screen for [packId], including any missing dependencies. */
    fun plan(packId: String, allowMetered: Boolean = false): PackPlan {
        val manifest = index.catalog.pack(packId)
            ?: return PackPlan(packId, packId, 0, emptyList(), null, 0, 0, 0, false, "unknown pack", false)

        // حزمة لسه ما اتنشرتش: مفيش حجم ولا رابط ولا بصمة. الخطة بتقولها صريح بدل ما تعرض
        // زرار تنزيل بيروح لرابط مش موجود، أو تعرض صفر بايت كأنه حقيقة.
        if (manifest.artifactPending) {
            return PackPlan(
                packId, manifest.title(), manifest.version, emptyList(), null, 0, 0, 0,
                requiresUnmetered = false, blockedReason = NOT_PUBLISHED_REASON, needsNothing = false
            )
        }

        val chain = index.catalog.dependenciesOf(packId).map { it.id } + packId
        val steps = chain.mapNotNull { id ->
            val m = index.catalog.pack(id) ?: return@mapNotNull null
            val e = index.entry(id)
            PackStep(
                packId = m.id,
                title = m.title(),
                downloadBytes = if (e?.usable == true && e.hasUpdate.not() && e.state == PackState.INSTALLED) 0 else m.sizeBytes,
                installBytes = m.installedBytes,
                alreadyPresent = e?.state == PackState.INSTALLED || e?.state == PackState.BUNDLED
            )
        }
        val needed = steps.filter { !it.alreadyPresent }
        if (needed.isEmpty()) {
            return PackPlan(packId, manifest.title(), manifest.version, steps, null, 0, 0, 0, false, null, true)
        }

        val downloadBytes = needed.sumOf { it.downloadBytes }
        val installBytes = needed.sumOf { it.installBytes }
        val root = chooseRoot(manifest.kind, downloadBytes + installBytes)
            ?: return PackPlan(
                packId, manifest.title(), manifest.version, steps, null, downloadBytes, installBytes, 0,
                requiresUnmetered(needed.mapNotNull { index.catalog.pack(it.packId) }, allowMetered),
                "not enough free space on any volume", false
            )
        val free = root.usableBytes - (downloadBytes + installBytes)
        val blocked = if (free < 0) {
            "short by ${PackDownloader.humanBytes(-free)}"
        } else null
        return PackPlan(
            packId = packId,
            title = manifest.title(),
            version = manifest.version,
            steps = steps,
            rootId = root.id,
            downloadBytes = downloadBytes,
            installBytes = installBytes,
            freeAfterBytes = free.coerceAtLeast(0),
            requiresUnmetered = requiresUnmetered(needed.mapNotNull { index.catalog.pack(it.packId) }, allowMetered),
            blockedReason = blocked,
            needsNothing = false
        )
    }

    private fun requiresUnmetered(manifests: List<PackManifest>, allowMetered: Boolean): Boolean =
        !allowMetered && manifests.any { !it.meteredOk }

    /**
     * Downloads and installs the plan's steps in dependency order. Every step is resumable and every
     * step is verified before it is used; a failure at step three leaves steps one and two installed
     * and working.
     */
    suspend fun install(
        plan: PackPlan,
        consent: DownloadConsent,
        onProgress: (String, TransferProgress) -> Unit = { _, _ -> }
    ): InstallOutcome {
        if (plan.needsNothing) return InstallOutcome.AlreadyPresent(plan.packId)
        plan.blockedReason?.let { return InstallOutcome.Failed(plan.packId, it, retryable = false) }
        val installed = ArrayList<InstalledRecord>()

        for (step in plan.steps) {
            if (step.alreadyPresent && !step.alreadyPresentWithUpdate()) continue
            val manifest = index.catalog.pack(step.packId)
                ?: return InstallOutcome.Failed(step.packId, "pack is not in the catalog", retryable = false)
            if (manifest.artifactPending) {
                return InstallOutcome.Failed(step.packId, NOT_PUBLISHED_REASON, retryable = false)
            }
            val entry = index.entry(step.packId)
            if (entry?.state == PackState.INSTALLED) continue

            val root = chooseRoot(manifest.kind, SpaceGuard.requirement(manifest))
                ?: return InstallOutcome.OutOfSpace(SpaceGuard.requirement(manifest), 0, plan.rootId ?: "-")

            when (val result = downloader.download(manifest, root, consent.allowMetered) { p -> onProgress(step.packId, p) }) {
                is TransferResult.Completed -> when (val r = store.install(manifest, result.file, root)) {
                    is InstallResult.Installed -> {
                        installed.add(r.record)
                        persist()
                    }
                    is InstallResult.Rejected -> {
                        index.markTransient(step.packId, PackState.CORRUPT, r.reason)
                        persist()
                        return InstallOutcome.Failed(step.packId, r.reason, retryable = true)
                    }
                }
                is TransferResult.Paused -> {
                    index.markTransient(step.packId, if (result.reason == PauseReason.METERED) PackState.WAITING_FOR_WIFI else PackState.PAUSED, result.message)
                    persist()
                    return InstallOutcome.Paused(step.packId, result.bytesDone, result.totalBytes, result.reason, result.message)
                }
                is TransferResult.OutOfSpace -> {
                    index.markTransient(step.packId, PackState.NEEDS_SPACE, "needs ${PackDownloader.humanBytes(result.neededBytes)}")
                    persist()
                    return InstallOutcome.OutOfSpace(result.neededBytes, result.availableBytes, result.rootId)
                }
                is TransferResult.Failed -> {
                    if (result.retryable) index.markTransient(step.packId, PackState.PAUSED, result.message)
                    persist()
                    return InstallOutcome.Failed(step.packId, result.message, result.retryable)
                }
            }
        }
        persist()
        return if (installed.isEmpty()) InstallOutcome.AlreadyPresent(plan.packId) else InstallOutcome.Done(installed)
    }

    private fun PackStep.alreadyPresentWithUpdate(): Boolean = false

    /** Removing frees the space and leaves the bundled copy, if any, serving the feature. */
    fun remove(packId: String): Boolean {
        val ok = store.remove(packId)
        persist()
        return ok
    }

    fun verify(packId: String): Boolean {
        val ok = store.verifyInstalled(packId)
        persist()
        return ok
    }

    /** How much room a set of removals would free, for the "device is full" screen. */
    fun removableBytes(): List<Pair<String, Long>> = index.installedRecords()
        .filter { index.dependents(it.packId).isEmpty() }
        .map { it.packId to it.installedBytes }
        .sortedByDescending { it.second }

    fun persist() {
        runCatching { indexStore.save(index.toPersisted()) }
    }

    /**
     * Media goes to the volume with the most usable room, databases go to internal storage first.
     * If nothing fits, the plan says so and nothing is downloaded.
     */
    fun chooseRoot(kind: PackKind, neededBytes: Long): StorageRoot? {
        val writable = roots.roots().filter { it.writable }
        val ordered = if (kind.media) {
            writable.sortedWith(compareBy({ if (it.kind == RootKind.EXTERNAL) 0 else 1 }, { -it.usableBytes }))
        } else {
            writable.sortedWith(compareBy({ if (it.kind == RootKind.INTERNAL) 0 else 1 }, { -it.usableBytes }))
        }
        return ordered.firstOrNull { it.usableBytes >= neededBytes } ?: ordered.maxByOrNull { it.usableBytes }
    }

    companion object {
        /** السبب الواحد اللي بيتقال لما الحزمة معروفة وملفاتها لسه ما اتنشرتش. */
        const val NOT_PUBLISHED_REASON = "the content is not published for download yet"

        /** For tests and for a screenshot of the sizes; never used by the app itself. */
        fun summarise(plan: PackPlan): String = buildString {
            append(plan.title).append(": ")
            append(PackDownloader.humanBytes(plan.downloadBytes)).append(" to download")
            if (plan.installBytes > 0) append(", ").append(PackDownloader.humanBytes(plan.installBytes)).append(" on disk")
            if (plan.requiresUnmetered) append(", Wi-Fi only")
        }
    }
}

/** Cancellation-aware helper so a screen can stop a download and keep its partial file. */
suspend fun PackManager.installOrCancel(
    plan: PackPlan,
    consent: DownloadConsent,
    onProgress: (String, TransferProgress) -> Unit = { _, _ -> }
): InstallOutcome? = try {
    install(plan, consent, onProgress)
} catch (e: CancellationException) {
    index.markTransient(plan.packId, PackState.PAUSED, "stopped")
    persist()
    null
}
