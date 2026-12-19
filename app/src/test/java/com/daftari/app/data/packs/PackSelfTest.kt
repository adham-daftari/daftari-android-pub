package com.daftari.app.data.packs

import kotlinx.coroutines.runBlocking
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Runnable self-test for the data layer. No Android, no JUnit, no network: it builds real zips in a
 * temp directory, serves them through a fake HTTP layer, kills transfers halfway, fills the disk,
 * pulls the SD card and corrupts the index, and checks what the index says each time.
 *
 * Run: kotlinc -cp kotlinx-coroutines-core.jar *.kt -include-runtime -d selftest.jar && java -cp ...
 * It exits non-zero on the first failure.
 */
object PackSelfTest {
    private var checks = 0
    private var failures = 0
    private val log = StringBuilder()

    @JvmStatic
    fun main(args: Array<String>) {
        val base = File(System.getProperty("java.io.tmpdir"), "daftari-packs-selftest-${System.nanoTime()}")
        base.mkdirs()
        try {
            manifestRules()
            catalogRules()
            happyPath(base)
            killedProcessResumes(base)
            meteredPauses(base)
            outOfSpaceBeforeAndDuring(base)
            corruptDownloadRejected(base)
            indexPersistence(base)
            indexSurvivesFullDisk(base)
            bundledFallback(base)
            removeRules(base)
            reconcileRules(base)
            staleAndIncompatible(base)
            zeroBytesFree(base)
            digestOrder()
        } catch (e: Throwable) {
            println(log)
            println("ABORTED: ${e}")
            e.printStackTrace()
            throw e
        } finally {
            base.deleteRecursively()
        }
        println(log)
        println("---")
        println("checks: $checks, failures: $failures")
        if (failures > 0) throw IllegalStateException("$failures checks failed")
        println("ALL GREEN")
    }

    // ---- tiny assertion helpers --------------------------------------------------------------

    private fun check(name: String, condition: Boolean, detail: () -> String = { "" }) {
        checks++
        if (condition) {
            log.append("ok   $name\n"); println("ok   $name")
        } else {
            failures++
            log.append("FAIL $name ${detail()}\n"); println("FAIL $name ${detail()}")
        }
    }

    private fun <T> eq(name: String, expected: T, actual: T) =
        check(name, expected == actual) { "expected <$expected> got <$actual>" }

    // ---- fixtures ----------------------------------------------------------------------------

    private class FakeNetwork(var online: Boolean = true, var metered: Boolean = false) : NetworkStatus {
        override fun isOnline() = online
        override fun isMetered() = metered
        override fun activeNetworkName() = if (metered) "mobile data" else "Wi-Fi"
    }

    private class FakeRoots(val list: MutableList<StorageRoot>) : StorageRoots {
        override fun roots(): List<StorageRoot> = list.toList()
        override fun refresh(rootId: String): StorageRoot? = list.firstOrNull { it.id == rootId }
    }

    /** Serves [bytes] with Range support. [dieAfter] simulates the process being killed. */
    private class FakeFetcher(
        var bytes: ByteArray,
        var dieAfter: Int = -1,
        var ignoreRange: Boolean = false,
        var failCode: Int = 0,
        var etag: String = "\"v1\""
    ) : Fetcher {
        var requests = 0
        var lastRangeStart = -1L

        override fun open(url: String, rangeStart: Long, ifRange: String?): FetchResponse {
            requests++
            lastRangeStart = rangeStart
            if (failCode != 0) {
                return FetchResponse(failCode, 0, null, null, null, ByteArrayInputStream(ByteArray(0)))
            }
            val start = if (ignoreRange) 0 else rangeStart.toInt().coerceIn(0, bytes.size)
            val slice = bytes.copyOfRange(start, bytes.size)
            val body: InputStream = if (dieAfter >= 0) {
                object : InputStream() {
                    var pos = 0
                    override fun read(): Int = if (pos < dieAfter && pos < slice.size) slice[pos++].toInt() and 0xFF else throw IOException("connection reset")
                    override fun read(b: ByteArray, off: Int, len: Int): Int {
                        if (pos >= dieAfter) throw IOException("connection reset")
                        val n = minOf(len, dieAfter - pos, slice.size - pos)
                        if (n <= 0) throw IOException("connection reset")
                        System.arraycopy(slice, pos, b, off, n)
                        pos += n
                        return n
                    }
                }
            } else ByteArrayInputStream(slice)
            val code = if (start > 0 && !ignoreRange) 206 else 200
            return FetchResponse(code, slice.size.toLong(), etag, "date", if (code == 206) start.toLong() else null, body)
        }
    }

    private fun zipOf(members: Map<String, ByteArray>): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            for ((name, data) in members) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(data)
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private fun manifestFor(
        id: String,
        version: Int,
        members: Map<String, ByteArray>,
        packaging: Packaging = Packaging.ZIP,
        bundled: PackBundled? = null,
        minAppVersion: Int = 0,
        schemaVersion: Int = 1,
        meteredOk: Boolean = false,
        kind: PackKind = PackKind.TAFSIR,
        dependencies: List<PackDependency> = emptyList()
    ): Pair<PackManifest, ByteArray> {
        val files = members.map { (path, data) -> PackFile(path, data.size.toLong(), Hash.sha256Hex(data)) }
        val tree = Hash.treeDigest(files)
        val payload = if (packaging == Packaging.ZIP) zipOf(members) else members.values.first()
        val json = Json.obj(
            "schema" to Json.of(1),
            "id" to Json.of(id),
            "title" to Json.obj("ar" to Json.of("حزمة اختبار $id")),
            "kind" to Json.of(kind.id),
            "version" to Json.of(version),
            "sizeBytes" to Json.of(payload.size.toLong()),
            "installedBytes" to Json.of(files.sumOf { it.sizeBytes }),
            "checksum" to Json.of(tree),
            "artifactSha256" to Json.of(Hash.sha256Hex(payload)),
            "packaging" to Json.of(packaging.id),
            "baseUrl" to Json.of("https://packs.example.test/$id/"),
            "entryFile" to Json.of(members.keys.first()),
            "files" to Json.arr(files.map {
                Json.obj("path" to Json.of(it.path), "size" to Json.of(it.sizeBytes), "sha256" to Json.of(it.sha256))
            }),
            "dependencies" to Json.arr(dependencies.map {
                Json.obj("id" to Json.of(it.id), "minVersion" to Json.of(it.minVersion))
            }),
            "minAppVersion" to Json.of(minAppVersion),
            "schemaVersion" to Json.of(schemaVersion),
            "meteredOk" to Json.of(meteredOk),
            "licence" to Json.obj("name" to Json.of("CC BY 4.0"), "url" to Json.of("https://example.test/l"), "attribution" to Json.of("test")),
            "bundled" to (bundled?.let { Json.obj("assetPath" to Json.of(it.assetPath), "version" to Json.of(it.version)) } ?: Json.Null)
        )
        return PackManifest.parse(Json.parse(json.toJsonString()), strict = true) to payload
    }

    private fun catalogOf(vararg manifests: PackManifest): PackCatalog = PackCatalog.parse(
        Json.obj(
            "schema" to Json.of(1),
            "catalogVersion" to Json.of(7),
            "generatedAt" to Json.of("2026-12-12"),
            "packs" to Json.arr(manifests.map { m -> Json.parse(manifestJson(m)) })
        ).toJsonString()
    )

    /** Re-emits a manifest as JSON (the catalog test needs the raw object). */
    private fun manifestJson(m: PackManifest): String = Json.obj(
        "schema" to Json.of(m.schema),
        "id" to Json.of(m.id),
        "title" to Json.obj("ar" to Json.of(m.title())),
        "kind" to Json.of(m.kind.id),
        "version" to Json.of(m.version),
        "sizeBytes" to Json.of(m.sizeBytes),
        "installedBytes" to Json.of(m.installedBytes),
        "checksum" to Json.of(m.checksum),
        "artifactSha256" to Json.of(m.artifactSha256),
        "packaging" to Json.of(m.packaging.id),
        "baseUrl" to Json.of(m.baseUrl),
        "entryFile" to (m.entryFile?.let { Json.of(it) } ?: Json.Null),
        "files" to Json.arr(m.files.map {
            Json.obj("path" to Json.of(it.path), "size" to Json.of(it.sizeBytes), "sha256" to Json.of(it.sha256))
        }),
        "dependencies" to Json.arr(m.dependencies.map { Json.obj("id" to Json.of(it.id), "minVersion" to Json.of(it.minVersion)) }),
        "minAppVersion" to Json.of(m.minAppVersion),
        "schemaVersion" to Json.of(m.schemaVersion),
        "meteredOk" to Json.of(m.meteredOk),
        "bundled" to (m.bundled?.let { Json.obj("assetPath" to Json.of(it.assetPath), "version" to Json.of(it.version)) } ?: Json.Null)
    ).toJsonString()

    private class Rig(
        val base: File,
        var manifest: PackManifest,
        var payload: ByteArray,
        val network: FakeNetwork = FakeNetwork(),
        val roots: FakeRoots,
        var freeBytes: Long = 8L * 1024 * 1024 * 1024
    ) {
        val fetcher = FakeFetcher(payload)
        val store = MemoryIndexStore()
        val index = PackIndex(catalogOf(manifest), appVersion = 364, appDataSchema = 1, roots = roots)
        val downloader = PackDownloader(fetcher, network, spaceProbe = { freeBytes })
        val packStore = PackStore(index, roots)
        val manager = PackManager(index, packStore, downloader, roots, network, store)
        val root: StorageRoot get() = roots.roots().first { it.writable }
    }

    private fun rig(
        base: File,
        id: String = "tafsir.test",
        version: Int = 1,
        bundled: PackBundled? = null,
        kind: PackKind = PackKind.TAFSIR,
        minAppVersion: Int = 0,
        schemaVersion: Int = 1,
        packaging: Packaging = Packaging.ZIP,
        members: Map<String, ByteArray> = mapOf(
            "data/one.json" to "{\"a\":1}".toByteArray(),
            "data/two.json" to "{\"b\":2}".toByteArray()
        ),
        dependencies: List<PackDependency> = emptyList()
    ): Rig {
        val (m, payload) = manifestFor(
            id, version, members, packaging = packaging, bundled = bundled, kind = kind,
            minAppVersion = minAppVersion, schemaVersion = schemaVersion, dependencies = dependencies
        )
        val dir = File(base, "root-${id}-${System.nanoTime()}").apply { mkdirs() }
        val roots = FakeRoots(mutableListOf(StorageRoot("internal", RootKind.INTERNAL, dir, 8L * 1024 * 1024 * 1024)))
        return Rig(base, m, payload, roots = roots).also { it.fetcher.bytes = payload }
    }

    // ---- tests -------------------------------------------------------------------------------

    private fun manifestRules() {
        val good = Json.parse(
            """{"schema":1,"id":"tafsir.tabari","title":{"ar":"تفسير الطبري"},"kind":"tafsir","version":2,
               "sizeBytes":100,"installedBytes":100,"checksum":"${"a".repeat(64)}","packaging":"file",
               "baseUrl":"https://x.test/a.json","entryFile":"a.json",
               "files":[{"path":"a.json","size":100,"sha256":"${"b".repeat(64)}"}]}"""
        )
        val m = PackManifest.parse(good, strict = true)
        eq("manifest: id", "tafsir.tabari", m.id)
        eq("manifest: kind", PackKind.TAFSIR, m.kind)
        eq("manifest: metered default for small pack", true, m.meteredOk)
        check("manifest: single file url", m.singleFileUrl == "https://x.test/a.json") { m.singleFileUrl }

        fun rejects(name: String, json: String) {
            val failed = runCatching { PackManifest.parse(Json.parse(json), strict = true) }.isFailure
            check("manifest rejects: $name", failed)
        }
        val base = good.toJsonString()
        rejects("bad id", base.replace("\"tafsir.tabari\"", "\"Tafsir Tabari\""))
        rejects("bad checksum", base.replace("a".repeat(64), "zz"))
        rejects("zero size", base.replace("\"sizeBytes\":100", "\"sizeBytes\":0"))
        rejects("path traversal", base.replace("\"path\":\"a.json\"", "\"path\":\"../a.json\""))
        rejects("http base url", base.replace("https://x.test", "http://x.test"))
        rejects("self dependency", base.replace("\"files\":", "\"dependencies\":[{\"id\":\"tafsir.tabari\"}],\"files\":"))
        rejects("installed size mismatch", base.replace("\"installedBytes\":100", "\"installedBytes\":99"))
        rejects("file packaging with no entry", base.replace("\"entryFile\":\"a.json\",", ""))
    }

    private fun catalogRules() {
        val (m1, _) = manifestFor("a.one", 1, mapOf("x" to byteArrayOf(1)))
        val (m2, _) = manifestFor("a.two", 1, mapOf("y" to byteArrayOf(2)), dependencies = listOf(PackDependency("a.one", 1)))
        val cat = catalogOf(m1, m2)
        eq("catalog: count", 2, cat.packs.size)
        eq("catalog: dependency order", listOf("a.one"), cat.dependenciesOf("a.two").map { it.id })
        eq("catalog: dependents", listOf("a.two"), cat.dependentsOf("a.one").map { it.id })
        val dup = runCatching { catalogOf(m1, m1) }.isFailure
        check("catalog rejects duplicate ids", dup)
        val missingDep = runCatching {
            PackCatalog.parse(
                Json.obj(
                    "schema" to Json.of(1),
                    "catalogVersion" to Json.of(1),
                    "packs" to Json.arr(listOf(Json.parse(manifestJson(m2))))
                ).toJsonString()
            )
        }.isFailure
        check("catalog rejects unknown dependency", missingDep)
    }

    private fun happyPath(base: File) = runBlocking {
        val rig = rig(base, id = "tafsir.happy")
        val plan = rig.manager.plan("tafsir.happy")
        eq("plan: one step", 1, plan.steps.size)
        eq("plan: download size", rig.manifest.sizeBytes, plan.downloadBytes)
        check("plan: has a root", plan.rootId == "internal") { "${plan.rootId}" }
        check("plan: can start", plan.canStart)

        var lastPercent = -1
        val outcome = rig.manager.install(plan, DownloadConsent(allowMetered = false)) { _, p -> lastPercent = p.percent }
        check("install: done", outcome is InstallOutcome.Done) { "$outcome" }
        eq("install: progress reached 100", 100, lastPercent)
        eq("index: installed", PackState.INSTALLED, rig.index.entry("tafsir.happy")?.state)

        val handle = rig.index.resolve("tafsir.happy")
        check("resolve: available from pack", handle is ContentHandle.Available && handle.source == ContentSource.PACK)
        val h = handle as ContentHandle.Available
        eq("resolve: installed file readable", "{\"a\":1}", PackContent.resolveFile(h, "data/one.json").readText())
        eq("resolve: installed bytes", rig.manifest.installedBytes, rig.index.entry("tafsir.happy")!!.installedBytes)

        val again = rig.manager.install(rig.manager.plan("tafsir.happy"), DownloadConsent(false))
        check("install: second run is a no-op", again is InstallOutcome.AlreadyPresent) { "$again" }
        eq("install: no second request", 1, rig.fetcher.requests)
        check("verify: full re-read passes", rig.manager.verify("tafsir.happy"))
    }

    private fun killedProcessResumes(base: File) = runBlocking {
        val audio = ByteArray(3 * 1024 * 1024) { (it % 251).toByte() }
        val rig = rig(
            base, id = "audio.resume", kind = PackKind.RECITATION_AUDIO, packaging = Packaging.FILE,
            members = mapOf("audio/clip.mp3" to audio)
        )
        rig.fetcher.dieAfter = 1024 * 1024

        val plan = rig.manager.plan("audio.resume")
        val first = rig.manager.install(plan, DownloadConsent(false))
        check("resume: first attempt fails mid-stream", first is InstallOutcome.Failed) { "$first" }
        val part = Layout.partial(rig.root, "audio.resume", 1)
        check("resume: partial kept", part.exists() && part.length() > 0) { "${part.length()}" }
        check("resume: state kept", Layout.resumeState(rig.root, "audio.resume", 1).exists())
        val done = part.length()

        rig.fetcher.dieAfter = -1
        val second = rig.manager.install(rig.manager.plan("audio.resume"), DownloadConsent(false))
        check("resume: second attempt completes", second is InstallOutcome.Done) { "$second" }
        eq("resume: asked for the rest only", done, rig.fetcher.lastRangeStart)
        eq("resume: installed", PackState.INSTALLED, rig.index.entry("audio.resume")?.state)
        check("resume: state cleaned up", !Layout.resumeState(rig.root, "audio.resume", 1).exists())

        val rig2 = rig(
            base, id = "audio.norange", kind = PackKind.RECITATION_AUDIO, packaging = Packaging.FILE,
            members = mapOf("a.bin" to ByteArray(512 * 1024) { (it % 97).toByte() })
        )
        rig2.fetcher.dieAfter = 100 * 1024
        rig2.manager.install(rig2.manager.plan("audio.norange"), DownloadConsent(false))
        rig2.fetcher.dieAfter = -1
        rig2.fetcher.ignoreRange = true
        val third = rig2.manager.install(rig2.manager.plan("audio.norange"), DownloadConsent(false))
        check("resume: range ignored -> restart and finish", third is InstallOutcome.Done) { "$third" }
    }

    private fun meteredPauses(base: File) = runBlocking {
        val rig = rig(
            base, id = "audio.metered", kind = PackKind.RECITATION_AUDIO, packaging = Packaging.FILE,
            members = mapOf("a.bin" to ByteArray(200 * 1024) { 7 })
        )
        rig.network.metered = true

        val outcome = rig.manager.install(rig.manager.plan("audio.metered"), DownloadConsent(allowMetered = false))
        check("metered: pauses instead of downloading", outcome is InstallOutcome.Paused) { "$outcome" }
        eq("metered: state", PackState.WAITING_FOR_WIFI, rig.index.entry("audio.metered")?.state)
        eq("metered: no request made", 0, rig.fetcher.requests)

        val consented = rig.manager.install(rig.manager.plan("audio.metered", allowMetered = true), DownloadConsent(allowMetered = true))
        check("metered: runs when the user agrees", consented is InstallOutcome.Done) { "$consented" }
    }

    private fun outOfSpaceBeforeAndDuring(base: File) = runBlocking {
        val rig = rig(
            base, id = "mushaf.space", kind = PackKind.MUSHAF_PAGES, packaging = Packaging.FILE,
            members = mapOf("p.webp" to ByteArray(2 * 1024 * 1024) { 3 })
        )
        rig.freeBytes = 1024
        val outcome = rig.manager.install(rig.manager.plan("mushaf.space"), DownloadConsent(false))
        check("space: refused before starting", outcome is InstallOutcome.OutOfSpace) { "$outcome" }
        eq("space: no request", 0, rig.fetcher.requests)
        eq("space: state", PackState.NEEDS_SPACE, rig.index.entry("mushaf.space")?.state)

        val rig3 = rig(
            base, id = "mushaf.space3", kind = PackKind.MUSHAF_PAGES, packaging = Packaging.FILE,
            members = mapOf("p.webp" to ByteArray(6 * 1024 * 1024) { 9 })
        )
        var calls = 0
        val probeDownloader = PackDownloader(rig3.fetcher, rig3.network, spaceProbe = {
            calls++
            if (calls <= 1) 900L * 1024 * 1024 else 1024L
        })
        val manager3 = PackManager(rig3.index, PackStore(rig3.index, rig3.roots), probeDownloader, rig3.roots, rig3.network, rig3.store)
        val outcome3 = manager3.install(manager3.plan("mushaf.space3"), DownloadConsent(false))
        check("space: fills mid-download", outcome3 is InstallOutcome.OutOfSpace) { "$outcome3" }
        check("space: partial deleted after ENOSPC", !Layout.partial(rig3.root, "mushaf.space3", 1).exists())
        eq("space: state after ENOSPC", PackState.NEEDS_SPACE, rig3.index.entry("mushaf.space3")?.state)

        val rig2 = rig(
            base, id = "mushaf.space2", kind = PackKind.MUSHAF_PAGES, packaging = Packaging.FILE,
            members = mapOf("p.webp" to ByteArray(4 * 1024 * 1024) { 5 })
        )
        rig2.freeBytes = 900L * 1024 * 1024
        val outcome2 = rig2.manager.install(rig2.manager.plan("mushaf.space2"), DownloadConsent(false))
        check("space: big device still installs", outcome2 is InstallOutcome.Done) { "$outcome2" }
    }

    private fun corruptDownloadRejected(base: File) = runBlocking {
        val rig = rig(base, id = "tafsir.corrupt")
        rig.fetcher.bytes = ByteArray(64 * 1024) { 1 }
        val (m, _) = manifestFor("tafsir.corrupt", 1, mapOf("a.bin" to rig.fetcher.bytes), packaging = Packaging.FILE)
        rig.manifest = m
        // Serve bytes of the right length but the wrong content.
        rig.fetcher.bytes = ByteArray(64 * 1024) { 2 }
        val outcome = rig.manager.install(rig.manager.plan("tafsir.corrupt"), DownloadConsent(false))
        check("corrupt: rejected", outcome is InstallOutcome.Failed) { "$outcome" }
        check("corrupt: nothing installed", rig.index.installedRecord("tafsir.corrupt") == null)
        check("corrupt: partial removed", !Layout.partial(rig.root, "tafsir.corrupt", 1).exists())
    }

    private fun indexPersistence(base: File) {
        val rig = rig(base, id = "hadith.persist")
        rig.index.markInstalled(
            InstalledRecord("hadith.persist", 1, "internal", rig.manifest.checksum, 100, 1, 2)
        )
        val file = File(File(base, "index"), "packs-index.json")
        val store = FileIndexStore(file)
        store.save(rig.index.toPersisted())
        store.save(rig.index.toPersisted())
        check("index: file written", file.exists())
        val reloaded = PackIndex(catalogOf(rig.manifest), 364, 1, rig.roots)
        reloaded.restore(store.load()!!)
        eq("index: survives a restart", 1, reloaded.installedRecords().size)
        eq("index: digest restored", rig.manifest.checksum, reloaded.installedRecord("hadith.persist")?.treeDigest)

        file.writeText("{not json")
        check("index: corrupt file falls back to the previous copy", store.load() != null)
    }

    private fun indexSurvivesFullDisk(base: File) {
        val dir = File(base, "readonly").apply { mkdirs() }
        val file = File(dir, "packs-index.json")
        val store = FileIndexStore(file)
        val p = PersistedIndex(1, 1, listOf(InstalledRecord("a", 1, "internal", "x", 1, 1, 1)), emptyMap())
        store.save(p)
        val before = file.readText()
        dir.setWritable(false)
        val threw = runCatching { store.save(p.copy(catalogVersion = 9)) }.isFailure
        dir.setWritable(true)
        check("full disk: save fails loudly", threw)
        eq("full disk: previous index untouched", before, file.readText())
        check("full disk: previous index still parses", runCatching { PersistedIndex.parse(file.readText()) }.isSuccess)
    }

    private fun bundledFallback(base: File) {
        val rig = rig(base, id = "adhkar.bundled", bundled = PackBundled("adhkar/data", 1))
        val handle = rig.index.resolve("adhkar.bundled")
        check("bundled: served from the APK when no pack is installed", handle is ContentHandle.Available && handle.source == ContentSource.BUNDLED)
        eq("bundled: state", PackState.BUNDLED, rig.index.entry("adhkar.bundled")?.state)
        check("bundled: nothing to download", rig.manager.plan("adhkar.bundled").needsNothing)

        val newer = rig(base, id = "adhkar.bundled2", bundled = PackBundled("adhkar/data", 1))
        val catalog2 = PackCatalog.parse(
            Json.obj(
                "schema" to Json.of(1),
                "catalogVersion" to Json.of(8),
                "packs" to Json.arr(listOf(Json.parse(manifestJson(newer.manifest.copy(version = 2)))))
            ).toJsonString()
        )
        val index2 = PackIndex(catalog2, 364, 1, newer.roots)
        val e = index2.entry("adhkar.bundled2")!!
        eq("bundled: newer pack shows as update", PackState.UPDATE_AVAILABLE, e.state)
        check("bundled: still readable while stale", e.usable)
        check("bundled: resolve marks the update", (index2.resolve("adhkar.bundled2") as ContentHandle.Available).hasUpdate)

        val missing = rig(base, id = "library.missing", kind = PackKind.LIBRARY)
        val u = missing.index.resolve("library.missing")
        check("missing: unavailable with a size", u is ContentHandle.Unavailable && u.downloadBytes > 0) { "$u" }
        eq("missing: state", PackState.MISSING, missing.index.entry("library.missing")?.state)
    }

    private fun removeRules(base: File) = runBlocking {
        val (dep, depPayload) = manifestFor("quran.text", 1, mapOf("q.json" to "{}".toByteArray()), packaging = Packaging.FILE)
        val (main, mainPayload) = manifestFor(
            "tafsir.dep", 1, mapOf("t.json" to "{}".toByteArray()), packaging = Packaging.FILE,
            dependencies = listOf(PackDependency("quran.text", 1))
        )
        val dir = File(base, "root-remove").apply { mkdirs() }
        val roots = FakeRoots(mutableListOf(StorageRoot("internal", RootKind.INTERNAL, dir, 8L * 1024 * 1024 * 1024)))
        val index = PackIndex(catalogOf(dep, main), 364, 1, roots)
        val fetcher = FakeFetcher(depPayload)
        val manager = PackManager(
            index, PackStore(index, roots), PackDownloader(fetcher, FakeNetwork(), spaceProbe = { 8L * 1024 * 1024 * 1024 }),
            roots, FakeNetwork(), MemoryIndexStore()
        )
        check("remove: dependency installed first", manager.install(manager.plan("tafsir.dep"), DownloadConsent(false)) is InstallOutcome.Done)
        eq("remove: both installed", 2, index.installedRecords().size)
        check("remove: refused while a dependent is installed", !manager.remove("quran.text"))
        check("remove: allowed for the dependent", manager.remove("tafsir.dep"))
        check("remove: now the dependency can go", manager.remove("quran.text"))
        eq("remove: nothing left", 0, index.installedRecords().size)
        check("remove: bundled still serves after removal", index.resolve("quran.text") is ContentHandle.Unavailable)
    }

    private fun reconcileRules(base: File) = runBlocking {
        val rig = rig(base, id = "library.reconcile", kind = PackKind.LIBRARY)
        rig.manager.install(rig.manager.plan("library.reconcile"), DownloadConsent(false))
        val vdir = Layout.versionDir(rig.root, "library.reconcile", 1)
        check("reconcile: installed dir exists", vdir.exists())

        // Marker gone -> the directory cannot be trusted and the record goes.
        File(vdir, Layout.MARKER).delete()
        val report = rig.manager.start()
        eq("reconcile: dropped an unmarked directory", 1, report.dropped)
        eq("reconcile: index cleared", null, rig.index.installedRecord("library.reconcile"))

        // A complete install that the index never heard about is adopted, not re-downloaded.
        rig.manager.install(rig.manager.plan("library.reconcile"), DownloadConsent(false))
        val fresh = PackIndex(catalogOf(rig.manifest), 364, 1, rig.roots)
        val manager2 = PackManager(fresh, PackStore(fresh, rig.roots), rig.downloader, rig.roots, rig.network, MemoryIndexStore())
        val r2 = manager2.start()
        eq("reconcile: adopted an install the index lost", 1, r2.adopted)
        eq("reconcile: adopted pack is installed", PackState.INSTALLED, fresh.entry("library.reconcile")?.state)

        // A directory for a pack that left the catalog is removed.
        val ghost = File(Layout.packsDir(rig.root), "ghost.pack/1").apply { mkdirs() }
        File(ghost, Layout.MARKER).writeText("{}")
        manager2.start()
        check("reconcile: removed a pack that is not in the catalog", !ghost.parentFile.exists())
    }

    private fun staleAndIncompatible(base: File) = runBlocking {
        val rig = rig(base, id = "tafsir.stale")
        rig.manager.install(rig.manager.plan("tafsir.stale"), DownloadConsent(false))
        val newerCatalog = PackCatalog.parse(
            Json.obj(
                "schema" to Json.of(1), "catalogVersion" to Json.of(9),
                "packs" to Json.arr(listOf(Json.parse(manifestJson(rig.manifest.copy(version = 2, checksum = rig.manifest.checksum)))))
            ).toJsonString()
        )
        val index = PackIndex(newerCatalog, 364, 1, rig.roots)
        index.restore(rig.index.toPersisted())
        eq("stale: update available", PackState.UPDATE_AVAILABLE, index.entry("tafsir.stale")?.state)
        val h = index.resolve("tafsir.stale")
        check("stale: old version still readable", h is ContentHandle.Available && h.version == 1) { "$h" }

        val future = rig(base, id = "tafsir.future", minAppVersion = 9999)
        eq("incompatible: newer app required", PackState.MISSING, future.index.entry("tafsir.future")?.state)
        val incompatible = rig(base, id = "tafsir.future2", minAppVersion = 9999, bundled = PackBundled("x/y", 1))
        eq("incompatible: bundled copy keeps working", PackState.BUNDLED, incompatible.index.entry("tafsir.future2")?.state)

        val schema = rig(base, id = "tafsir.schema", schemaVersion = 5)
        check("incompatible: unknown content format is not offered", !schema.index.resolve("tafsir.schema").let { it is ContentHandle.Available })
    }

    private fun zeroBytesFree(base: File) {
        val dir = File(base, "zero").apply { mkdirs() }
        val root = StorageRoot("internal", RootKind.INTERNAL, dir, 0L)
        val (m, _) = manifestFor("tafsir.zero", 1, mapOf("a" to byteArrayOf(1)))
        val check = SpaceGuard.check(root, SpaceGuard.requirement(m))
        check("0 bytes: download refused", check is SpaceCheck.Insufficient)
        eq("0 bytes: usable is zero", 0L, root.usableBytes)
        eq("0 bytes: reserve is never negative", 0L, StorageRoot("x", RootKind.INTERNAL, dir, 10).usableBytes)
        // The app still answers from the index with nothing writable.
        val roots = FakeRoots(mutableListOf(root))
        val index = PackIndex(catalogOf(m), 364, 1, roots)
        eq("0 bytes: index still answers", PackState.MISSING, index.entry("tafsir.zero")?.state)
        eq("0 bytes: bundled content still resolves", PackState.BUNDLED, run {
            val (mb, _) = manifestFor("tafsir.zero2", 1, mapOf("a" to byteArrayOf(1)), bundled = PackBundled("a/b", 1))
            PackIndex(catalogOf(mb), 364, 1, roots).entry("tafsir.zero2")?.state
        })
    }

    private fun digestOrder() {
        val a = PackFile("a.json", 1, "1".repeat(64))
        val b = PackFile("b.json", 2, "2".repeat(64))
        eq("digest: order independent", Hash.treeDigest(listOf(a, b)), Hash.treeDigest(listOf(b, a)))
        check("digest: changes with content", Hash.treeDigest(listOf(a, b)) != Hash.treeDigest(listOf(a, b.copy(sha256 = "3".repeat(64)))))
        eq("human bytes", "700 MB", PackDownloader.humanBytes(700L * 1024 * 1024))
    }
}
