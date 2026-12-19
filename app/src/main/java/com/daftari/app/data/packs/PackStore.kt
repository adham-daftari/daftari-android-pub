package com.daftari.app.data.packs

import java.io.File
import java.io.IOException
import java.util.zip.ZipInputStream

sealed class InstallResult {
    data class Installed(val record: InstalledRecord) : InstallResult()
    data class Rejected(val reason: String) : InstallResult()
}

/**
 * Everything that touches a pack directory.
 *
 * Install order, and why:
 *   1. unpack into <id>/<version>.staging, hashing every member as it is written;
 *   2. compare the tree digest with the catalog's checksum;
 *   3. write .pack-ok inside the staging directory;
 *   4. rename staging -> <version>. A rename on the same filesystem is atomic, so a pack is either
 *      completely installed or not installed at all, never half;
 *   5. tell the index, then persist it.
 * If the process dies between 4 and 5, the next reconcile finds a directory with a valid marker and
 * adopts it; nothing is re-downloaded.
 */
class PackStore(
    private val index: PackIndex,
    private val roots: StorageRoots,
    private val clock: Clock = Clock.System
) {
    /** Installs an already-downloaded, checksum-verified artifact. */
    fun install(manifest: PackManifest, artifact: File, root: StorageRoot): InstallResult {
        val finalDir = Layout.versionDir(root, manifest.id, manifest.version)
        val staging = File(Layout.packDir(root, manifest.id), "${manifest.version}.staging")
        try {
            deleteRecursively(staging)
            if (!staging.mkdirs()) return InstallResult.Rejected("cannot create ${staging.path}")
            finalDir.parentFile?.mkdirs()

            val written = when (manifest.packaging) {
                Packaging.FILE -> listOf(unpackSingleFile(manifest, artifact, staging))
                Packaging.INLINE -> listOf(unpackSingleFile(manifest, artifact, staging))
                Packaging.ZIP -> unpackZip(manifest, artifact, staging)
            }

            val missing = manifest.files.map { it.path }.toSet() - written.map { it.path }.toSet()
            if (missing.isNotEmpty()) return InstallResult.Rejected("archive is missing ${missing.take(5)}")

            val tree = Hash.treeDigest(written)
            if (tree != manifest.checksum) {
                deleteRecursively(staging)
                return InstallResult.Rejected("tree digest does not match the catalog")
            }

            val marker = InstallMarker(
                packId = manifest.id,
                version = manifest.version,
                treeDigest = tree,
                installedBytes = written.sumOf { it.sizeBytes },
                installedAtMs = clock.nowMs(),
                fileCount = written.size
            )
            File(staging, Layout.MARKER).writeText(marker.toJson().toJsonString())

            deleteRecursively(finalDir)
            if (!staging.renameTo(finalDir)) {
                return InstallResult.Rejected("cannot move the pack into place")
            }

            val record = InstalledRecord(
                packId = manifest.id,
                version = manifest.version,
                rootId = root.id,
                treeDigest = tree,
                installedBytes = marker.installedBytes,
                installedAtMs = marker.installedAtMs,
                verifiedAtMs = clock.nowMs()
            )
            index.markInstalled(record)
            artifact.delete()
            return InstallResult.Installed(record)
        } catch (e: Throwable) {
            runCatching { deleteRecursively(staging) }
            return InstallResult.Rejected(e.message ?: e.javaClass.simpleName)
        }
    }

    private fun unpackSingleFile(manifest: PackManifest, artifact: File, staging: File): PackFile {
        val spec = manifest.files.first()
        val target = File(staging, spec.path)
        target.parentFile?.mkdirs()
        val sink = Hash.Sink()
        artifact.inputStream().use { input ->
            target.outputStream().use { out ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    sink.update(buf, 0, n)
                }
            }
        }
        if (sink.bytes != spec.sizeBytes || sink.hex() != spec.sha256) {
            throw PackFormatException("'${spec.path}' does not match the manifest")
        }
        return spec
    }

    private fun unpackZip(manifest: PackManifest, artifact: File, staging: File): List<PackFile> {
        val expected = manifest.files.associateBy { it.path }
        val written = ArrayList<PackFile>()
        ZipInputStream(artifact.inputStream().buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.isDirectory) continue
                val path = entry.name.removePrefix("./")
                PackManifest.validateRelativePath(path)
                val spec = expected[path]
                    ?: throw PackFormatException("archive contains an unlisted file '$path'")
                val target = File(staging, path)
                target.parentFile?.mkdirs()
                val sink = Hash.Sink()
                target.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = zip.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        sink.update(buf, 0, n)
                    }
                }
                if (sink.bytes != spec.sizeBytes) throw PackFormatException("'$path' has the wrong size")
                if (sink.hex() != spec.sha256) throw PackFormatException("'$path' failed its checksum")
                written.add(spec)
                zip.closeEntry()
            }
        }
        return written
    }

    /**
     * Removing a pack never removes content: the bundled copy (if any) takes over, and a feature
     * without one degrades to "download this to use it". It refuses while another installed pack
     * depends on it, because that would break something that is working.
     */
    fun remove(packId: String): Boolean {
        val blocked = index.dependents(packId)
        if (blocked.isNotEmpty()) return false
        val rec = index.installedRecord(packId)
        if (rec != null) {
            val root = roots.root(rec.rootId)
            if (root != null) deleteRecursively(Layout.versionDir(root, packId, rec.version))
        }
        // Leftovers from a killed download go too: the user asked for the pack to be gone.
        for (root in roots.roots().filter { it.writable }) {
            val tmp = Layout.tmpDir(root)
            if (tmp.exists()) {
                tmp.listFiles()?.filter { it.name.startsWith("$packId-") }?.forEach { it.delete() }
            }
        }
        index.markRemoved(packId)
        return true
    }

    /**
     * Brings the index back in line with the disk. Runs at most once per app start, reads only
     * marker files (a few hundred bytes each) and never re-hashes content unless a marker is
     * missing or disagrees with the catalog.
     */
    fun reconcile(): ReconcileReport {
        var adopted = 0
        var dropped = 0
        var orphans = 0
        var partials = 0

        for (root in roots.roots().filter { it.writable }) {
            val packsDir = Layout.packsDir(root)
            if (!packsDir.exists()) continue
            for (dir in packsDir.listFiles().orEmpty()) {
                if (!dir.isDirectory) continue
                if (dir.name == Layout.TMP_DIR) {
                    // A partial without its resume state cannot be resumed; a state without its
                    // partial describes nothing. Either way the pair is incomplete, so drop it.
                    for (leftover in dir.listFiles().orEmpty()) {
                        val isPart = leftover.name.endsWith(".part")
                        val base = leftover.name.removeSuffix(".part").removeSuffix(".json")
                        val partner = File(dir, if (isPart) "$base.json" else "$base.part")
                        if (!partner.exists()) {
                            leftover.delete(); orphans++
                        } else if (isPart) {
                            partials++
                        }
                    }
                    continue
                }
                val packId = dir.name
                val manifest = index.catalog.pack(packId)
                for (versionDir in dir.listFiles().orEmpty()) {
                    val version = versionDir.name.toIntOrNull()
                    if (version == null) {
                        deleteRecursively(versionDir); orphans++
                        continue
                    }
                    val markerFile = File(versionDir, Layout.MARKER)
                    if (manifest == null) {
                        // A pack that is no longer in the catalog cannot be trusted or used.
                        deleteRecursively(versionDir); orphans++; continue
                    }
                    val marker = if (markerFile.exists()) runCatching { InstallMarker.parse(markerFile.readText()) }.getOrNull() else null
                    val expectedDigest = if (version == manifest.version) manifest.checksum else null
                    if (marker == null || (expectedDigest != null && marker.treeDigest != expectedDigest)) {
                        deleteRecursively(versionDir); dropped++; continue
                    }
                    val existing = index.installedRecord(packId)
                    if (existing == null || existing.version < version) {
                        index.markInstalled(
                            InstalledRecord(
                                packId = packId,
                                version = version,
                                rootId = root.id,
                                treeDigest = marker.treeDigest,
                                installedBytes = marker.installedBytes,
                                installedAtMs = marker.installedAtMs,
                                verifiedAtMs = clock.nowMs()
                            )
                        )
                        adopted++
                    }
                }
                if (dir.listFiles().orEmpty().isEmpty()) dir.delete()
            }
        }

        // Records whose directory disappeared (an SD card pulled, a file manager delete).
        for (rec in index.installedRecords()) {
            val root = roots.root(rec.rootId)
            val marker = root?.let { File(Layout.versionDir(it, rec.packId, rec.version), Layout.MARKER) }
            if (root == null) {
                index.markTransient(rec.packId, PackState.VOLUME_MISSING, "storage ${rec.rootId} is not mounted")
            } else if (marker == null || !marker.exists()) {
                // The directory is already gone (the sweep above counted it); just forget the record.
                index.markRemoved(rec.packId)
            }
        }
        return ReconcileReport(adopted, dropped, orphans, partials)
    }

    /** Full re-read of an installed pack against the catalog. Only on request: it reads every byte. */
    fun verifyInstalled(packId: String): Boolean {
        val rec = index.installedRecord(packId) ?: return false
        val manifest = index.catalog.pack(packId) ?: return false
        val root = roots.root(rec.rootId) ?: return false
        val dir = Layout.versionDir(root, packId, rec.version)
        if (!dir.exists()) return false
        val actual = manifest.files.map { spec ->
            val f = File(dir, spec.path)
            if (!f.exists()) return false
            val (hash, size) = Hash.sha256HexAndSize(f)
            if (hash != spec.sha256 || size != spec.sizeBytes) return false
            spec
        }
        val tree = Hash.treeDigest(actual)
        val ok = rec.version != manifest.version || tree == manifest.checksum
        if (!ok) index.markTransient(packId, PackState.CORRUPT, "verification failed")
        return ok
    }

    private fun deleteRecursively(f: File) {
        if (!f.exists()) return
        if (f.isDirectory) f.listFiles()?.forEach { deleteRecursively(it) }
        if (!f.delete() && f.exists()) throw IOException("cannot delete ${f.path}")
    }
}

data class ReconcileReport(val adopted: Int, val dropped: Int, val orphansDeleted: Int, val partialsKept: Int)
