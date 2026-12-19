package com.daftari.sync.android

import com.daftari.sync.EnvelopeCodec
import com.daftari.sync.Json
import com.daftari.sync.Payload
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * The only network code in the app: reading and writing this app's own files in the user's
 * Google Drive app-data folder.
 *
 * Design points that matter:
 *  - One file per device (`daftari-sync-<device>.json`). A device only ever writes its own file, so
 *    two devices syncing at the same moment cannot overwrite each other. There is no server-side
 *    merge and nothing to lock.
 *  - `spaces=appDataFolder` and the `drive.appdata` scope: the app cannot see any other file the
 *    user owns, and the files do not appear in the user's Drive UI.
 *  - No third-party HTTP library: the project ships none and the build is offline.
 *
 * NOT COMPILED in this folder: needs android.jar (and INTERNET permission).
 */
class DriveClient(
    private val accessToken: () -> String,
    private val accountId: () -> String?,        // Google `sub`, the encryption key is derived from it
    private val onUnauthorized: () -> String?    // refresh the token, or null if it cannot be refreshed
) {

    data class RemoteFile(val id: String, val name: String, val modifiedTime: String?, val md5: String?)

    /** The device's own file, or null when this device never synced. */
    fun find(device: String): RemoteFile? {
        val name = EnvelopeCodec.fileName(device)
        val q = URLEncoder.encode("name = '$name' and trashed = false", "UTF-8")
        return parseFiles(get("$FILES?spaces=appDataFolder&fields=files(id,name,modifiedTime,md5Checksum)&q=$q")).firstOrNull()
    }

    /** Every sync file in the app-data folder: one per device, including this one. */
    fun listAll(): List<RemoteFile> {
        val q = URLEncoder.encode("name contains 'daftari-sync-' and trashed = false", "UTF-8")
        return parseFiles(get("$FILES?spaces=appDataFolder&fields=files(id,name,modifiedTime,md5Checksum)&q=$q"))
    }

    private fun parseFiles(body: String?): List<RemoteFile> {
        if (body == null) return emptyList()
        val root = try { Json.parse(body) as? Map<*, *> } catch (e: Exception) { null } ?: return emptyList()
        val files = root["files"] as? List<*> ?: return emptyList()
        return files.mapNotNull { f ->
            val m = f as? Map<*, *> ?: return@mapNotNull null
            val id = m["id"] as? String ?: return@mapNotNull null
            RemoteFile(id, m["name"] as? String ?: "", m["modifiedTime"] as? String, m["md5Checksum"] as? String)
        }
    }

    /** Raw file bytes: an encrypted blob, or an older plain file. */
    fun readRaw(fileId: String): String? = get("$FILES/$fileId?alt=media")

    /** The envelope text, decrypted when the file is encrypted. Throws Payload.PayloadException. */
    fun read(fileId: String): String? {
        val raw = readRaw(fileId) ?: return null
        if (!Payload.isEncrypted(raw)) return raw           // a file written before encryption existed
        val account = accountId() ?: throw Payload.PayloadException("no_account", "مفيش حساب مسجّل دخول.")
        return Payload.open(raw, account)
    }

    /** Creates the device's file the first time; updates it afterwards. */
    fun write(device: String, json: String): Boolean {
        val account = accountId() ?: return false
        val body = Payload.seal(json, account)             // never upload plaintext
        val existing = find(device) ?: return create(device, body)
        if (update(existing.id, body)) return true
        // The file can disappear between the list and the write: the user removed the app from
        // "My Drive" (Google deletes the app-data folder), or deleted the file. Creating it again
        // is the recovery. Drive re-creates the app-data folder by itself on the first create, so
        // this path needs nothing else, and the sync does not stay broken forever.
        return create(device, body)
    }

    fun delete(device: String): Boolean {
        val f = find(device) ?: return true
        val c = open("$FILES/${f.id}", "DELETE")
        return c.responseCode in 200..299
    }

    private fun create(device: String, json: String): Boolean {
        val boundary = "daftari" + System.currentTimeMillis()
        val meta = "{\"name\":\"" + EnvelopeCodec.fileName(device) + "\",\"parents\":[\"appDataFolder\"]}"
        val body = buildString {
            append("--").append(boundary).append("\r\n")
            append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
            append(meta).append("\r\n")
            append("--").append(boundary).append("\r\n")
            append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
            append(json).append("\r\n")
            append("--").append(boundary).append("--")
        }
        val c = open("$UPLOAD?uploadType=multipart&fields=id", "POST")
        c.setRequestProperty("Content-Type", "multipart/related; boundary=$boundary")
        c.doOutput = true
        c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        return c.responseCode in 200..299
    }

    private fun update(fileId: String, json: String): Boolean {
        val c = open("$UPLOAD/$fileId?uploadType=media", "PATCH")
        c.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        c.doOutput = true
        c.outputStream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
        return c.responseCode in 200..299
    }

    private fun get(url: String): String? {
        val c = open(url, "GET")
        if (c.responseCode !in 200..299) return null
        return c.inputStream.use { input ->
            val out = ByteArrayOutputStream()
            input.copyTo(out)
            String(out.toByteArray(), Charsets.UTF_8)
        }
    }

    private fun open(url: String, method: String): HttpURLConnection {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = method
        c.connectTimeout = 20_000
        c.readTimeout = 30_000
        c.setRequestProperty("Authorization", "Bearer " + accessToken())
        return c
    }

    private companion object {
        const val FILES = "https://www.googleapis.com/drive/v3/files"
        const val UPLOAD = "https://www.googleapis.com/upload/drive/v3/files"
    }
}
