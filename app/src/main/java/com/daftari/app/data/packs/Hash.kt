package com.daftari.app.data.packs

import java.io.File
import java.io.InputStream
import java.security.MessageDigest

/**
 * Checksums. Two levels, both SHA-256:
 *
 *  - per file: sha256 of the member's bytes, listed in the manifest.
 *  - tree: sha256 over the sorted lines "path\0size\0sha256\n" for every member. This is the value
 *    in the manifest's `checksum` field and the only thing the index stores per installed pack, so
 *    verifying an installed pack later is one hash over a small string, not a re-read of 700 MB.
 *
 * The manifest's own JSON is not part of the tree digest: it is shipped inside the APK and its
 * hash is pinned in the catalog, so the digest covers exactly the content the user receives.
 */
object Hash {
    private const val BUFFER = 64 * 1024

    fun sha256Hex(bytes: ByteArray): String {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(bytes)
        return md.digest().toHex()
    }

    fun sha256Hex(stream: InputStream): String {
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(BUFFER)
        while (true) {
            val n = stream.read(buf)
            if (n < 0) break
            if (n > 0) md.update(buf, 0, n)
        }
        return md.digest().toHex()
    }

    fun sha256Hex(file: File): String = file.inputStream().use { sha256Hex(it) }

    /** Streams a file through the digest and returns both the hash and the byte count. */
    fun sha256HexAndSize(file: File): Pair<String, Long> {
        val md = MessageDigest.getInstance("SHA-256")
        var total = 0L
        val buf = ByteArray(BUFFER)
        file.inputStream().use { input ->
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                if (n > 0) {
                    md.update(buf, 0, n)
                    total += n
                }
            }
        }
        return md.digest().toHex() to total
    }

    fun treeDigest(files: List<PackFile>): String {
        val canonical = files.sortedBy { it.path }
            .joinToString(separator = "") { "${it.path}\u0000${it.sizeBytes}\u0000${it.sha256}\n" }
        return sha256Hex(canonical.toByteArray(Charsets.UTF_8))
    }

    /** Verifies one member while it is being written, without a second pass over the bytes. */
    class Sink {
        private val md = MessageDigest.getInstance("SHA-256")
        var bytes: Long = 0
            private set

        fun update(buf: ByteArray, off: Int, len: Int) {
            md.update(buf, off, len)
            bytes += len
        }

        fun reset() {
            md.reset()
            bytes = 0
        }

        fun hex(): String = md.digest().toHex()
    }

    private fun ByteArray.toHex(): String {
        val sb = StringBuilder(size * 2)
        for (b in this) {
            val v = b.toInt() and 0xFF
            sb.append(HEX[v ushr 4]).append(HEX[v and 0x0F])
        }
        return sb.toString()
    }

    private val HEX = "0123456789abcdef".toCharArray()
}
