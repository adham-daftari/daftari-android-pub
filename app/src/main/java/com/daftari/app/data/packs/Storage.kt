package com.daftari.app.data.packs

import java.io.File

/**
 * Where packs may live.
 *
 * Decision, written down because the whole point of the pack system depends on it:
 *
 *  1. The APK (read-only assets) carries the app itself and a floor of content: quran.db, the
 *     adhkar text, the core tafsir sample, the adhan sound, fonts, and this catalog. Anything a
 *     screen needs in order to show something on a fresh install stays in the APK. That is why the
 *     APK is ~62 MB and why the app is usable with no pack at all.
 *
 *  2. App-private internal storage (noBackupFilesDir) carries the packs whose content is a database
 *     or a small index that the app opens constantly and that must never be user-visible:
 *     hadith, tafsir, library, fatwa, mushaf word coordinates. SQLite needs a real file path, and
 *     this is the one place where a file is guaranteed to exist, be private, and not be backed up
 *     to the cloud (2 GB of packs in a Google backup would be absurd and would fail).
 *
 *  3. App-specific external storage (getExternalFilesDir, one directory per volume) carries the
 *     bulk media: mushaf page images, recitation audio, adhkar audio. It is the only place with
 *     room for 1.5-2.5 GB on a normal phone, it needs no runtime permission on any supported API
 *     level, and the user can see and delete it from a file manager if they want their space back.
 *     Packs there are recorded per volume, so pulling an SD card turns those packs into
 *     VOLUME_MISSING rather than into corrupt files.
 *
 * Nothing is stored in shared storage (Downloads, /sdcard root) and nothing uses the Storage Access
 * Framework: no permission prompts, no tree URIs to lose, and no way for the user to half-delete a
 * pack behind the index's back without the next reconcile noticing.
 */
enum class RootKind {
    /** Inside the APK. Read-only, always present. */
    BUNDLED,

    /** App-private internal storage. */
    INTERNAL,

    /** App-specific external storage, per volume. */
    EXTERNAL
}

data class StorageRoot(
    val id: String,
    val kind: RootKind,
    /** Null for the BUNDLED root, which is read through AssetManager rather than File. */
    val dir: File?,
    /** Free bytes as reported by the platform; only meaningful for writable roots. */
    val freeBytes: Long,
    /** Bytes the app may not fill. Kept clear so the phone stays usable and a pack can be removed. */
    val reserveBytes: Long = DEFAULT_RESERVE_BYTES
) {
    val writable: Boolean get() = kind != RootKind.BUNDLED && dir != null

    /** Free bytes after the reserve: what a download may actually consume. */
    val usableBytes: Long get() = (freeBytes - reserveBytes).coerceAtLeast(0)

    companion object {
        /**
         * 256 MB, or 10% of a small volume, whichever is larger. Phones below ~2 GB free get the
         * 10% rule so a 1 GB download cannot take a device to zero, where Android starts failing
         * writes everywhere and the launcher itself struggles.
         */
        const val DEFAULT_RESERVE_BYTES = 256L * 1024 * 1024

        fun reserveFor(freeBytes: Long): Long = maxOf(DEFAULT_RESERVE_BYTES, freeBytes / 10)
    }
}

/**
 * The app implements this once. The module never asks Android anything directly, which is what lets
 * the whole data layer run under a plain JVM in the self-test.
 */
interface StorageRoots {
    /** All roots, including the bundled one, cheapest-first for reads is not guaranteed. */
    fun roots(): List<StorageRoot>

    /** Re-reads free space. Cheap enough to call before a download and every few MB during one. */
    fun refresh(rootId: String): StorageRoot?

    fun root(rootId: String): StorageRoot? = roots().firstOrNull { it.id == rootId }
}

/** Answers "is the connection metered right now", and whether any network is up. */
interface NetworkStatus {
    fun isOnline(): Boolean
    fun isMetered(): Boolean
    /** A human-facing name for the active network, e.g. "Wi-Fi" or "mobile data". */
    fun activeNetworkName(): String
}

/** Anything that needs a clock, so the self-test can control it. */
interface Clock {
    fun nowMs(): Long

    object System : Clock {
        override fun nowMs(): Long = java.lang.System.currentTimeMillis()
    }
}

/**
 * Layout inside one writable root:
 *
 *   packs/<packId>/<version>/            installed content, exactly what the zip contained
 *   packs/<packId>/<version>/.pack-ok    marker: tree digest, size, install time
 *   packs/.tmp/<packId>-<version>.part   bytes on the way in
 *   packs/.tmp/<packId>-<version>.json   resume state (etag, bytes done, expected digest)
 *
 * A pack only becomes visible to the index after the directory is complete and the marker is
 * written, so a killed process leaves at worst a directory the next reconcile deletes.
 */
object Layout {
    const val PACKS_DIR = "packs"
    const val TMP_DIR = ".tmp"
    const val MARKER = ".pack-ok"

    fun packsDir(root: StorageRoot): File = File(requireNotNull(root.dir), PACKS_DIR)
    fun packDir(root: StorageRoot, packId: String): File = File(packsDir(root), packId)
    fun versionDir(root: StorageRoot, packId: String, version: Int): File = File(packDir(root, packId), version.toString())
    fun marker(root: StorageRoot, packId: String, version: Int): File = File(versionDir(root, packId, version), MARKER)
    fun tmpDir(root: StorageRoot): File = File(packsDir(root), TMP_DIR)
    fun partial(root: StorageRoot, packId: String, version: Int): File = File(tmpDir(root), "$packId-$version.part")
    fun resumeState(root: StorageRoot, packId: String, version: Int): File = File(tmpDir(root), "$packId-$version.json")
}

/** The marker written next to an installed pack. Cheap to read, enough to trust the install. */
data class InstallMarker(
    val packId: String,
    val version: Int,
    val treeDigest: String,
    val installedBytes: Long,
    val installedAtMs: Long,
    val fileCount: Int
) {
    fun toJson(): Json = Json.obj(
        "packId" to Json.of(packId),
        "version" to Json.of(version),
        "treeDigest" to Json.of(treeDigest),
        "installedBytes" to Json.of(installedBytes),
        "installedAt" to Json.of(installedAtMs),
        "fileCount" to Json.of(fileCount)
    )

    companion object {
        fun parse(text: String): InstallMarker {
            val o = Json.parse(text).asObjectOrNull() ?: throw PackFormatException("marker is not an object")
            return InstallMarker(
                packId = o.reqString("packId"),
                version = o.reqInt("version"),
                treeDigest = o.reqString("treeDigest"),
                installedBytes = o.reqLong("installedBytes"),
                installedAtMs = o["installedAt"]?.asLongOrNull() ?: 0L,
                fileCount = o["fileCount"]?.asIntOrNull() ?: 0
            )
        }
    }
}
