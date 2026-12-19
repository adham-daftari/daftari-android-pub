package com.daftari.app.data.packs

import java.io.File
import java.io.IOException

sealed class SpaceCheck {
    data class Ok(val bytesAfterReserve: Long) : SpaceCheck()
    data class Insufficient(val needed: Long, val available: Long, val rootId: String) : SpaceCheck() {
        val shortfall: Long get() = (needed - available).coerceAtLeast(0)
    }
}

/**
 * Free-space arithmetic, in one place so the answer to "what happens at 0 bytes free" is a rule
 * rather than a hope.
 *
 * A pack needs, on the root it will land on:
 *   download bytes (the .part file) + installed bytes (the extracted tree) + slack + reserve
 * because a zip is unpacked while its archive still exists. FILE and INLINE packs need only one
 * copy. Slack is 2% (minimum 8 MB) for filesystem overhead and the marker writes. The reserve is
 * 256 MB or 10% of the volume, so the phone is never taken to zero: Android fails writes across
 * the whole system at 0, including the launcher and the app's own index.
 */
object SpaceGuard {
    const val MIN_SLACK_BYTES = 8L * 1024 * 1024
    const val SLACK_PERCENT = 2

    fun requirement(manifest: PackManifest): Long {
        val copies = when (manifest.packaging) {
            Packaging.ZIP -> manifest.sizeBytes + manifest.installedBytes
            Packaging.FILE, Packaging.INLINE -> manifest.sizeBytes
        }
        return copies + slack(manifest.sizeBytes)
    }

    fun slack(sizeBytes: Long): Long = maxOf(MIN_SLACK_BYTES, sizeBytes * SLACK_PERCENT / 100)

    fun check(root: StorageRoot, needed: Long): SpaceCheck {
        val usable = root.usableBytes
        return if (usable >= needed) SpaceCheck.Ok(usable - needed)
        else SpaceCheck.Insufficient(needed, usable, root.id)
    }

    /**
     * The "device filled mid-download" detector. Android surfaces ENOSPC as an IOException with the
     * message "No space left on device", sometimes wrapped in ErrnoException; a write can also fail
     * with a short write, which shows up as an EOF or a zero-length read.
     */
    fun isOutOfSpace(error: Throwable): Boolean {
        var t: Throwable? = error
        var depth = 0
        while (t != null && depth < 6) {
            val msg = (t.message ?: "").lowercase()
            if (msg.contains("enospc") || msg.contains("no space left") || msg.contains("not enough space")) return true
            if (t is IOException && t.javaClass.name.contains("ErrnoException")) return true
            t = t.cause
            depth++
        }
        return false
    }

    /** Free bytes on the volume that holds [file], or -1 when it cannot be read. */
    fun freeBytesAt(file: File): Long {
        var f: File? = file
        while (f != null && !f.exists()) f = f.parentFile
        return try {
            f?.usableSpace ?: -1
        } catch (e: Exception) {
            -1
        }
    }
}
