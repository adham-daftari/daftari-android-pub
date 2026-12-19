package com.daftari.sync.android

import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * The one POST the app needs for sign-in: the token endpoint. No HTTP library in the project, and
 * adding one for a single form post is not worth a dependency.
 */
object Http {

    /** Returns the response body, or null on a network failure. HTTP errors still return their body. */
    fun postForm(url: String, body: String): String? = try {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "POST"
        c.connectTimeout = 20_000
        c.readTimeout = 30_000
        c.doOutput = true
        c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        val stream = if (c.responseCode in 200..299) c.inputStream else c.errorStream
        stream?.use { input ->
            val out = ByteArrayOutputStream()
            input.copyTo(out)
            String(out.toByteArray(), Charsets.UTF_8)
        }
    } catch (e: Exception) {
        null
    }
}
