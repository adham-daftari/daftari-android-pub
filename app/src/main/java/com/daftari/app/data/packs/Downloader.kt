package com.daftari.app.data.packs

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.IOException
import java.io.InputStream

/** Progress for the download screen: bytes, speed, and the size the user agreed to. */
data class TransferProgress(
    val packId: String,
    val bytesDone: Long,
    val totalBytes: Long,
    val bytesPerSecond: Long,
    val etaSeconds: Long,
    val resumedFrom: Long
) {
    val percent: Int get() = if (totalBytes <= 0) 0 else ((bytesDone * 100) / totalBytes).toInt().coerceIn(0, 100)
}

enum class PauseReason { METERED, NO_NETWORK, USER, APP_STOPPED }

sealed class TransferResult {
    data class Completed(val file: File, val bytes: Long) : TransferResult()

    /** Partial file and resume state are kept; the same pack resumes where it stopped. */
    data class Paused(val bytesDone: Long, val totalBytes: Long, val reason: PauseReason, val message: String) : TransferResult()

    /** Partial file and state are deleted. [neededBytes] is what the user has to free. */
    data class OutOfSpace(val neededBytes: Long, val availableBytes: Long, val rootId: String) : TransferResult()

    data class Failed(val message: String, val retryable: Boolean) : TransferResult()
}

/** One HTTP response. Kept as an interface so the self-test can fake a network that dies. */
data class FetchResponse(
    val code: Int,
    val contentLength: Long,
    val etag: String?,
    val lastModified: String?,
    val contentRangeStart: Long?,
    val body: InputStream
)

interface Fetcher {
    /** @param rangeStart first byte wanted; the server may ignore it and answer 200. */
    fun open(url: String, rangeStart: Long, ifRange: String?): FetchResponse
}

/**
 * Resumable transfer.
 *
 * The rules that make it survive a killed process:
 *  - the partial file is the truth about how much arrived; the state file only says which version
 *    of which pack it is a prefix of (url + etag + total + expected digest);
 *  - the state is written every [stateFlushBytes] and on every pause, so a process kill loses at
 *    most a few megabytes of bookkeeping, and the next start simply reads the file length;
 *  - a changed pack (new version, new etag, different total) is not resumed: the partial and the
 *    state are deleted and the download starts clean, because a mixed file would fail its checksum
 *    anyway and would fail it only after the whole download.
 */
class PackDownloader(
    private val fetcher: Fetcher,
    private val network: NetworkStatus,
    private val clock: Clock = Clock.System,
    private val chunkBytes: Int = 64 * 1024,
    private val spaceProbe: (File) -> Long = { SpaceGuard.freeBytesAt(it) },
    private val stateFlushBytes: Long = 4L * 1024 * 1024,
    private val progressIntervalMs: Long = 250
) {
    data class ResumeState(
        val packId: String,
        val version: Int,
        val url: String,
        val etag: String?,
        val lastModified: String?,
        val totalBytes: Long,
        val bytesDone: Long,
        val expectedDigest: String,
        val updatedAtMs: Long
    ) {
        fun toJson(): Json = Json.obj(
            "packId" to Json.of(packId),
            "version" to Json.of(version),
            "url" to Json.of(url),
            "etag" to (etag?.let { Json.of(it) } ?: Json.Null),
            "lastModified" to (lastModified?.let { Json.of(it) } ?: Json.Null),
            "totalBytes" to Json.of(totalBytes),
            "bytesDone" to Json.of(bytesDone),
            "expectedDigest" to Json.of(expectedDigest),
            "updatedAt" to Json.of(updatedAtMs)
        )

        companion object {
            fun parse(text: String): ResumeState {
                val o = Json.parse(text).asObjectOrNull() ?: throw PackFormatException("resume state is not an object")
                return ResumeState(
                    packId = o.reqString("packId"),
                    version = o.reqInt("version"),
                    url = o.reqString("url"),
                    etag = o["etag"]?.asStringOrNull(),
                    lastModified = o["lastModified"]?.asStringOrNull(),
                    totalBytes = o.reqLong("totalBytes"),
                    bytesDone = o.reqLong("bytesDone"),
                    expectedDigest = o.reqString("expectedDigest"),
                    updatedAtMs = o["updatedAt"]?.asLongOrNull() ?: 0L
                )
            }
        }
    }

    /** Reads what is on disk for a pack, so a download screen can say "120 MB of 700 MB done". */
    fun pendingState(root: StorageRoot, packId: String, version: Int): ResumeState? {
        val stateFile = Layout.resumeState(root, packId, version)
        if (!stateFile.exists()) return null
        return runCatching { ResumeState.parse(stateFile.readText()) }.getOrNull()
    }

    /**
     * Downloads [manifest] into [root]. Suspending so the caller can cancel; cancellation keeps the
     * partial file and state, which is the same outcome as the process being killed.
     */
    suspend fun download(
        manifest: PackManifest,
        root: StorageRoot,
        allowMetered: Boolean,
        onProgress: (TransferProgress) -> Unit = {}
    ): TransferResult {
        val requirement = SpaceGuard.requirement(manifest)
        val probe = root.copy(freeBytes = spaceProbe(root.dir!!))
        when (val check = SpaceGuard.check(probe, requirement)) {
            is SpaceCheck.Insufficient -> return TransferResult.OutOfSpace(check.needed, check.available, root.id)
            is SpaceCheck.Ok -> Unit
        }
        if (!network.isOnline()) return TransferResult.Paused(0, manifest.sizeBytes, PauseReason.NO_NETWORK, "no connection")
        if (network.isMetered() && !(allowMetered || manifest.meteredOk)) {
            return TransferResult.Paused(
                partialLength(root, manifest), manifest.sizeBytes, PauseReason.METERED,
                "waiting for Wi-Fi: this pack is ${humanBytes(manifest.sizeBytes)}"
            )
        }

        val tmp = Layout.tmpDir(root).apply { mkdirs() }
        val part = Layout.partial(root, manifest.id, manifest.version)
        val stateFile = Layout.resumeState(root, manifest.id, manifest.version)
        val url = manifest.singleFileUrl

        var state = readState(stateFile)?.takeIf {
            it.packId == manifest.id && it.version == manifest.version &&
                it.url == url && it.expectedDigest == manifest.artifactSha256
        }
        if (state == null) {
            part.delete()
            stateFile.delete()
        }
        // Trust the file, not the bookkeeping: the state may be one flush behind.
        var bytesDone = if (part.exists()) part.length() else 0L
        if (state != null && bytesDone == 0L) {
            part.delete(); stateFile.delete(); state = null
        }

        val digest = Hash.Sink()
        if (bytesDone > 0) {
            // Re-hash the prefix so the finished file can be checked in one pass, not two.
            part.inputStream().use { input ->
                val buf = ByteArray(chunkBytes)
                var read: Long = 0
                while (read < bytesDone) {
                    val n = input.read(buf, 0, minOf(buf.size.toLong(), bytesDone - read).toInt())
                    if (n < 0) break
                    digest.update(buf, 0, n)
                    read += n
                }
                if (read != bytesDone) {
                    part.delete(); stateFile.delete(); bytesDone = 0L
                }
            }
        }

        var response: FetchResponse? = null
        try {
            response = fetcher.open(url, bytesDone, state?.etag ?: state?.lastModified)
            var append = bytesDone > 0 && response.code == 206 && response.contentRangeStart == bytesDone
            if (response.code == 416) {
                // The server no longer has that range: start clean.
                response.body.close()
                part.delete(); stateFile.delete(); bytesDone = 0; state = null
                response = fetcher.open(url, 0, null)
                append = false
            }
            if (response.code !in 200..299) {
                response.body.close()
                return TransferResult.Failed("server answered ${response.code}", retryable = response.code >= 500 || response.code == 429)
            }
            if (!append && bytesDone > 0) {
                // 200 means the server ignored the range (or the pack changed): restart.
                part.delete(); stateFile.delete(); bytesDone = 0; state = null
                digest.reset()
            }

            val rangeStart = response.contentRangeStart
            val total = if (append && rangeStart != null) response.contentLength + rangeStart else response.contentLength
            if (total <= 0) {
                response.body.close()
                return TransferResult.Failed("server did not send a length", retryable = true)
            }
            if (total != manifest.sizeBytes) {
                response.body.close()
                return TransferResult.Failed(
                    "size mismatch: server ${total}, catalog ${manifest.sizeBytes}", retryable = false
                )
            }

            var saved = ResumeState(
                packId = manifest.id, version = manifest.version, url = url,
                etag = response.etag ?: state?.etag, lastModified = response.lastModified ?: state?.lastModified,
                totalBytes = total, bytesDone = bytesDone, expectedDigest = manifest.artifactSha256, updatedAtMs = clock.nowMs()
            )
            stateFile.writeText(saved.toJson().toJsonString())

            val resumedFrom = bytesDone
            val startedAt = clock.nowMs()
            var lastFlush = bytesDone
            var lastProgressAt = 0L

            java.io.FileOutputStream(part, append).use { out ->
                response.body.use { input ->
                    val buf = ByteArray(chunkBytes)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val n = input.read(buf)
                        if (n < 0) break
                        if (n == 0) continue
                        out.write(buf, 0, n)
                        digest.update(buf, 0, n)
                        bytesDone += n

                        if (bytesDone - lastFlush >= stateFlushBytes) {
                            saved = saved.copy(bytesDone = bytesDone, updatedAtMs = clock.nowMs())
                            stateFile.writeText(saved.toJson().toJsonString())
                            lastFlush = bytesDone
                            if (!stillAllowed(allowMetered, manifest)) {
                                return TransferResult.Paused(bytesDone, total, PauseReason.METERED, "metered connection")
                            }
                            val free = spaceProbe(root.dir!!)
                            val reserve = StorageRoot.reserveFor(free)
                            if (free in 0 until reserve) {
                                out.close()
                                discard(part, stateFile)
                                return TransferResult.OutOfSpace(total, free, root.id)
                            }
                        }

                        val now = clock.nowMs()
                        if (now - lastProgressAt >= progressIntervalMs) {
                            lastProgressAt = now
                            val elapsed = (now - startedAt).coerceAtLeast(1)
                            val rate = ((bytesDone - resumedFrom) * 1000) / elapsed
                            onProgress(
                                TransferProgress(
                                    manifest.id, bytesDone, total, rate,
                                    if (rate > 0) (total - bytesDone) / rate else -1, resumedFrom
                                )
                            )
                        }
                    }
                }
            }

            if (bytesDone != total) {
                return TransferResult.Failed("short read: $bytesDone of $total", retryable = true)
            }
            val actual = digest.hex()
            if (actual != manifest.artifactSha256) {
                discard(part, stateFile)
                return TransferResult.Failed("checksum mismatch after download", retryable = true)
            }
            stateFile.delete()
            return TransferResult.Completed(part, bytesDone)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            if (SpaceGuard.isOutOfSpace(e)) {
                discard(part, stateFile)
                val free = spaceProbe(root.dir!!)
                return TransferResult.OutOfSpace(requirement, free, root.id)
            }
            // Anything else keeps the partial and its state: the next attempt resumes.
            runCatching { response?.body?.close() }
            return TransferResult.Failed(e.message ?: e.javaClass.simpleName, retryable = true)
        }
    }

    private fun stillAllowed(allowMetered: Boolean, manifest: PackManifest): Boolean {
        if (!network.isOnline()) return false
        return allowMetered || manifest.meteredOk || !network.isMetered()
    }

    private fun partialLength(root: StorageRoot, manifest: PackManifest): Long =
        Layout.partial(root, manifest.id, manifest.version).let { if (it.exists()) it.length() else 0L }

    private fun readState(file: File): ResumeState? =
        if (!file.exists()) null else runCatching { ResumeState.parse(file.readText()) }.getOrNull()

    private fun discard(part: File, stateFile: File) {
        part.delete()
        stateFile.delete()
    }

    companion object {
        fun humanBytes(bytes: Long): String {
            if (bytes < 1024) return "$bytes B"
            val units = listOf("KB", "MB", "GB", "TB")
            var v = bytes.toDouble() / 1024
            var i = 0
            while (v >= 1024 && i < units.lastIndex) { v /= 1024; i++ }
            return if (v >= 100) "${v.toInt()} ${units[i]}" else String.format(java.util.Locale.US, "%.1f %s", v, units[i])
        }
    }
}

/**
 * The real network. HttpURLConnection because the app already ships no HTTP client of its own and
 * a pack transfer needs nothing a library would add: Range, If-Range, a timeout and a stream.
 */
class HttpFetcher(
    private val connectTimeoutMs: Int = 15_000,
    private val readTimeoutMs: Int = 30_000,
    private val userAgent: String = "daftari-packs/1"
) : Fetcher {
    override fun open(url: String, rangeStart: Long, ifRange: String?): FetchResponse {
        val conn = (java.net.URL(url).openConnection() as java.net.HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            setRequestProperty("User-Agent", userAgent)
            setRequestProperty("Accept-Encoding", "identity")
            if (rangeStart > 0) setRequestProperty("Range", "bytes=$rangeStart-")
            if (ifRange != null) setRequestProperty("If-Range", ifRange)
        }
        val code = conn.responseCode
        val body: InputStream = if (code in 200..299) conn.inputStream else (conn.errorStream ?: java.io.ByteArrayInputStream(ByteArray(0)))
        val contentRange = conn.getHeaderField("Content-Range")
        val rangeFrom = contentRange?.substringAfter("bytes ", "")?.substringBefore('-')?.toLongOrNull()
        return FetchResponse(
            code = code,
            contentLength = conn.getHeaderFieldLong("Content-Length", -1L),
            etag = conn.getHeaderField("ETag"),
            lastModified = conn.getHeaderField("Last-Modified"),
            contentRangeStart = rangeFrom,
            body = body
        )
    }
}
