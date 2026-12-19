package com.daftari.app.data.packs

import java.io.File

/**
 * The one thing every feature asks. A screen never looks at the filesystem, never asks whether a
 * file exists, and never guesses: it asks the index for a pack id and gets either a handle it can
 * read or a reason plus the size of the download that would fix it.
 */
enum class PackState {
    /** Installed on disk at the catalog version and verified. */
    INSTALLED,

    /** Not installed, but the same content ships inside the APK. The feature works. */
    BUNDLED,

    /** An older version is installed or bundled; the feature works, an update exists. */
    UPDATE_AVAILABLE,

    /** Nothing installed and nothing bundled. The feature must offer the download. */
    MISSING,

    /**
     * In the catalog, but its files are not published for download yet (no size, no hashes, no
     * URL). Nothing to download and nothing bundled: the feature has to say so plainly instead of
     * offering a download that cannot succeed.
     */
    NOT_PUBLISHED,

    /** Installed, but the pack's content format is newer than this build understands. */
    INCOMPATIBLE,

    /** Verification failed. Treated as absent, kept on disk until the user or a re-download clears it. */
    CORRUPT,

    /** The last attempt stopped because the device ran out of room. */
    NEEDS_SPACE,

    /** A partial download is on disk and will resume. */
    PAUSED,

    /** Waiting for an unmetered connection. */
    WAITING_FOR_WIFI,

    /** Was installed on a volume that is not mounted now (SD card removed). */
    VOLUME_MISSING;

    /** Whether some version of this content can be read right now. */
    val readable: Boolean
        get() = this == INSTALLED || this == BUNDLED || this == UPDATE_AVAILABLE
}

data class PackEntry(
    val packId: String,
    val title: String,
    val kind: PackKind,
    val state: PackState,
    val installedVersion: Int?,
    val bundledVersion: Int?,
    val catalogVersion: Int,
    val rootId: String?,
    val installedBytes: Long,
    val downloadBytes: Long,
    val lastError: String?,
    val verifiedAtMs: Long?,
    val licence: PackLicence?
) {
    val usable: Boolean get() = state.readable
    val hasUpdate: Boolean get() = state == PackState.UPDATE_AVAILABLE
    val bundled: Boolean get() = state == PackState.BUNDLED || (state == PackState.UPDATE_AVAILABLE && installedVersion == null)
}

/** What the index persists per installed pack. One line each; the whole index is a few KB. */
data class InstalledRecord(
    val packId: String,
    val version: Int,
    val rootId: String,
    val treeDigest: String,
    val installedBytes: Long,
    val installedAtMs: Long,
    val verifiedAtMs: Long
)

private data class TransientState(val state: PackState, val error: String?, val atMs: Long)

/**
 * @param appVersion the app's versionCode; packs with a higher minAppVersion are INCOMPATIBLE.
 * @param appDataSchema the highest pack content-format version this build understands.
 */
class PackIndex(
    val catalog: PackCatalog,
    private val appVersion: Int,
    private val appDataSchema: Int,
    private val roots: StorageRoots,
    private val clock: Clock = Clock.System
) {
    private val installed = LinkedHashMap<String, InstalledRecord>()
    private val transient = LinkedHashMap<String, TransientState>()

    // ---- reads -------------------------------------------------------------------------------

    fun snapshot(): List<PackEntry> = catalog.packs.map { entryOf(it) }

    fun snapshot(kind: PackKind): List<PackEntry> = catalog.packs.filter { it.kind == kind }.map { entryOf(it) }

    fun entry(packId: String): PackEntry? = catalog.pack(packId)?.let { entryOf(it) }

    fun installedRecord(packId: String): InstalledRecord? = installed[packId]

    /** Everything the app can read right now, by pack id. */
    fun readableIds(): Set<String> = catalog.packs.filter { entryOf(it).usable }.map { it.id }.toSet()

    fun entryOf(m: PackManifest): PackEntry {
        val rec = installed[m.id]
        val rootNow = rec?.let { r -> roots.root(r.rootId) }
        val bundled = m.bundled
        val appCompatible = m.minAppVersion <= appVersion && m.schemaVersion <= appDataSchema
        val trans = transient[m.id]

        val state: PackState = when {
            rec != null && rootNow == null -> PackState.VOLUME_MISSING
            rec != null && !appCompatible -> PackState.INCOMPATIBLE
            rec != null && rec.treeDigest != m.checksum && rec.version == m.version -> PackState.CORRUPT
            rec != null && rec.version < m.version -> PackState.UPDATE_AVAILABLE
            rec != null -> PackState.INSTALLED
            bundled != null && !appCompatible -> PackState.BUNDLED
            // نسخة الحزمة في الـAPK أقدم، بس مفيش ملفات منشورة: مفيش تحديث يتعرض.
            bundled != null && bundled.version < m.version && !m.artifactPending -> PackState.UPDATE_AVAILABLE
            bundled != null -> PackState.BUNDLED
            m.artifactPending -> PackState.NOT_PUBLISHED
            trans != null -> trans.state
            else -> PackState.MISSING
        }

        return PackEntry(
            packId = m.id,
            title = m.title(),
            kind = m.kind,
            state = state,
            installedVersion = rec?.version,
            bundledVersion = bundled?.version,
            catalogVersion = m.version,
            rootId = rec?.rootId,
            installedBytes = rec?.installedBytes ?: 0L,
            downloadBytes = m.sizeBytes,
            lastError = trans?.error,
            verifiedAtMs = rec?.verifiedAtMs,
            licence = m.licence
        )
    }

    /**
     * The resolution every feature uses. Prefers an installed pack, falls back to the copy inside
     * the APK, and only then says "not available", with the number the download screen needs.
     */
    fun resolve(packId: String): ContentHandle {
        val m = catalog.pack(packId)
            ?: return ContentHandle.Unavailable(packId, PackState.MISSING, 0L, emptyList(), "unknown pack '$packId'")
        val e = entryOf(m)
        val missingDeps = missingDependencies(packId)

        val rec = installed[packId]
        if (rec != null && (e.state == PackState.INSTALLED || e.state == PackState.UPDATE_AVAILABLE)) {
            val root = roots.root(rec.rootId)
            if (root != null) {
                return ContentHandle.Available(
                    packId = packId,
                    version = rec.version,
                    source = ContentSource.PACK,
                    rootId = rec.rootId,
                    dir = Layout.versionDir(root, packId, rec.version),
                    assetPath = null,
                    hasUpdate = rec.version < m.version,
                    licence = m.licence
                )
            }
        }
        // Bundled fallback. This is the path that keeps every existing screen working on a device
        // that has never downloaded a pack, and the one that keeps working when a pack is removed.
        if (m.bundled != null && m.minAppVersion <= appVersion && m.schemaVersion <= appDataSchema) {
            return ContentHandle.Available(
                packId = packId,
                version = m.bundled.version,
                source = ContentSource.BUNDLED,
                rootId = null,
                dir = null,
                assetPath = m.bundled.assetPath,
                hasUpdate = m.bundled.version < m.version,
                licence = m.licence
            )
        }
        val reason = when (e.state) {
            PackState.VOLUME_MISSING -> "the storage it was installed on is not mounted"
            PackState.INCOMPATIBLE -> "this build cannot read that pack's format"
            PackState.CORRUPT -> "the installed copy failed verification"
            PackState.NEEDS_SPACE -> "there was not enough free space"
            PackState.PAUSED -> "the download is not finished"
            PackState.WAITING_FOR_WIFI -> "waiting for an unmetered connection"
            PackState.NOT_PUBLISHED -> "this content is not published for download yet"
            else -> "not downloaded"
        }
        return ContentHandle.Unavailable(packId, e.state, m.sizeBytes, missingDeps, reason)
    }

    fun missingDependencies(packId: String): List<String> {
        val m = catalog.pack(packId) ?: return emptyList()
        return m.dependencies.filter { d ->
            val rec = installed[d.id]
            val bundledVersion = catalog.pack(d.id)?.bundled?.version ?: 0
            val have = maxOf(rec?.version ?: 0, bundledVersion)
            have < d.minVersion
        }.map { it.id }
    }

    /** Packs that cannot be removed because something installed still needs them. */
    fun dependents(packId: String): List<String> = catalog.dependentsOf(packId)
        .filter { installed.containsKey(it.id) }
        .map { it.id }

    // ---- writes (called by PackStore / PackManager, never by a screen) -----------------------

    fun markInstalled(record: InstalledRecord) {
        installed[record.packId] = record
        transient.remove(record.packId)
    }

    fun markRemoved(packId: String) {
        installed.remove(packId)
        transient.remove(packId)
    }

    fun markTransient(packId: String, state: PackState, error: String? = null) {
        transient[packId] = TransientState(state, error, clock.nowMs())
    }

    fun clearTransient(packId: String) {
        transient.remove(packId)
    }

    fun installedRecords(): List<InstalledRecord> = installed.values.toList()

    // ---- persistence ------------------------------------------------------------------------

    fun toPersisted(): PersistedIndex = PersistedIndex(
        schema = PersistedIndex.SCHEMA,
        catalogVersion = catalog.catalogVersion,
        installed = installed.values.toList(),
        transient = transient.mapValues { (_, t) -> PersistedTransient(t.state.name, t.error, t.atMs) }
    )

    fun restore(p: PersistedIndex) {
        installed.clear()
        transient.clear()
        for (r in p.installed) installed[r.packId] = r
        for ((k, t) in p.transient) {
            val s = runCatching { PackState.valueOf(t.state) }.getOrNull() ?: continue
            transient[k] = TransientState(s, t.error, t.atMs)
        }
    }
}

data class PersistedTransient(val state: String, val error: String?, val atMs: Long)

data class PersistedIndex(
    val schema: Int,
    val catalogVersion: Int,
    val installed: List<InstalledRecord>,
    val transient: Map<String, PersistedTransient>
) {
    fun toJson(): Json = Json.obj(
        "schema" to Json.of(schema),
        "catalogVersion" to Json.of(catalogVersion),
        "installed" to Json.arr(installed.map { r ->
            Json.obj(
                "packId" to Json.of(r.packId),
                "version" to Json.of(r.version),
                "rootId" to Json.of(r.rootId),
                "treeDigest" to Json.of(r.treeDigest),
                "installedBytes" to Json.of(r.installedBytes),
                "installedAt" to Json.of(r.installedAtMs),
                "verifiedAt" to Json.of(r.verifiedAtMs)
            )
        }),
        "transient" to Json.obj(*transient.map { (k, t) ->
            k to Json.obj(
                "state" to Json.of(t.state),
                "error" to (t.error?.let { Json.of(it) } ?: Json.Null),
                "at" to Json.of(t.atMs)
            )
        }.toTypedArray())
    )

    companion object {
        const val SCHEMA = 1

        fun parse(text: String): PersistedIndex {
            val o = Json.parse(text).asObjectOrNull() ?: throw PackFormatException("index is not an object")
            val schema = o["schema"]?.asIntOrNull() ?: 0
            if (schema != SCHEMA) throw PackFormatException("unsupported index schema $schema")
            val installed = (o["installed"]?.asArrayOrNull() ?: emptyList()).map { j ->
                val r = j.asObjectOrNull() ?: throw PackFormatException("bad installed entry")
                InstalledRecord(
                    packId = r.reqString("packId"),
                    version = r.reqInt("version"),
                    rootId = r.reqString("rootId"),
                    treeDigest = r.reqString("treeDigest"),
                    installedBytes = r.reqLong("installedBytes"),
                    installedAtMs = r["installedAt"]?.asLongOrNull() ?: 0L,
                    verifiedAtMs = r["verifiedAt"]?.asLongOrNull() ?: 0L
                )
            }
            val transient = (o["transient"]?.asObjectOrNull() ?: emptyMap()).mapValues { (_, v) ->
                val t = v.asObjectOrNull() ?: throw PackFormatException("bad transient entry")
                PersistedTransient(
                    state = t.reqString("state"),
                    error = t["error"]?.asStringOrNull(),
                    atMs = t["at"]?.asLongOrNull() ?: 0L
                )
            }
            return PersistedIndex(schema, o["catalogVersion"]?.asIntOrNull() ?: 1, installed, transient)
        }
    }
}

/** Persistence boundary for the index. The app uses [FileIndexStore]; the self-test uses memory. */
interface IndexStore {
    fun load(): PersistedIndex?
    fun save(index: PersistedIndex)
}

/**
 * Two copies plus a temp file, and the old copy is only replaced by a rename.
 *
 * At 0 bytes free the temp write fails; the previous index file is untouched and the app carries on
 * with the state it already had. The index is never the reason a download corrupts or a pack
 * disappears.
 */
class FileIndexStore(private val file: File) : IndexStore {
    override fun load(): PersistedIndex? {
        if (file.exists()) {
            runCatching { return PersistedIndex.parse(file.readText()) }
                .onFailure { renameAsideBroken(file) }
        }
        val prev = File(file.parentFile, file.name + ".prev")
        if (prev.exists()) {
            runCatching { return PersistedIndex.parse(prev.readText()) }
        }
        return null
    }

    override fun save(index: PersistedIndex) {
        val dir = file.parentFile ?: return
        if (!dir.exists() && !dir.mkdirs()) throw PackFormatException("cannot create index directory $dir")
        val tmp = File(dir, file.name + ".tmp")
        tmp.writeText(index.toJson().toJsonString())
        // fsync the file so a power cut cannot leave a renamed-but-empty index behind.
        java.io.FileOutputStream(tmp, true).use { it.fd.sync() }
        if (file.exists()) {
            val prev = File(dir, file.name + ".prev")
            prev.delete()
            if (!file.renameTo(prev)) file.copyTo(prev, overwrite = true)
        }
        if (!tmp.renameTo(file)) {
            // Rename can fail on a nearly-full filesystem; fall back to an in-place copy.
            tmp.copyTo(file, overwrite = true)
            tmp.delete()
        }
    }

    private fun renameAsideBroken(f: File) {
        runCatching { f.renameTo(File(f.parentFile, f.name + ".broken")) }
    }
}

class MemoryIndexStore : IndexStore {
    private var value: PersistedIndex? = null
    override fun load(): PersistedIndex? = value
    override fun save(index: PersistedIndex) { value = index }
}
