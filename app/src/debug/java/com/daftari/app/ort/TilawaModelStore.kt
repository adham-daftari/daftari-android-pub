package com.daftari.app.ort

import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * ٢١ ديسمبر ٢٠٢٦ — مسار تنزيل الموديل والتحقق منه (بند ٣ عند صاحب المشروع).
 *
 * الموديل ٢٥٫٩ م.ب، فمش بيتحط في الـAPK: بيتنزّل أول تشغيل لملف التطبيق،
 * والتحقق بـmd5 قبل أي تحميل في محرك ONNX. الملف الناقص أو المختلف بيتشال،
 * مش بيتحمل. الحد ده كله في `debug` دلوقتي: بيتقاس في CI على الإيموليتور،
 * وأول ما ينزل في النسخة بيتنقل لـ`main`.
 */
object TilawaModelStore {

    const val FILE = "hislabs_tajweed_v2_int8_ort.onnx"
    const val MD5 = "72bc94dc8bde8ccc6c400d96a82e691a"
    const val BYTES = 25_902_589L

    fun target(dir: File): File = File(dir, FILE)

    fun md5(f: File): String {
        val d = MessageDigest.getInstance("MD5")
        f.inputStream().use { s ->
            val buf = ByteArray(1 shl 16)
            while (true) {
                val n = s.read(buf)
                if (n <= 0) break
                d.update(buf, 0, n)
            }
        }
        return d.digest().joinToString("") { "%02x".format(it) }
    }

    /** بيتحقق من الحجم أولًا (رخيص) وبعدين md5. بيرجع سبب الرفض، أو null لو سليم. */
    fun whyNotUsable(f: File): String? {
        if (!f.isFile) return "missing"
        if (f.length() != BYTES) return "size ${f.length()} != $BYTES"
        val got = md5(f)
        if (got != MD5) return "md5 $got != $MD5"
        return null
    }

    /**
     * بينزّل لملف مؤقت، بيتحقق، وبعدين بينقل. لو التحقق فشل الملف المؤقت بيتشال
     * والملف القديم ما بيتلمسش — عشان تشغيل تاني ما يلقاش موديل ناقص.
     */
    fun fetch(url: String, dir: File): String {
        dir.mkdirs()
        val tmp = File(dir, "$FILE.part")
        val c = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000; readTimeout = 60_000; instanceFollowRedirects = true
        }
        try {
            val code = c.responseCode
            if (code !in 200..299) return "http $code"
            c.inputStream.use { i -> FileOutputStream(tmp).use { o -> i.copyTo(o) } }
        } finally { c.disconnect() }
        val bad = whyNotUsable(tmp)
        if (bad != null) { tmp.delete(); return "downloaded file rejected: $bad" }
        val dest = target(dir)
        if (dest.exists()) dest.delete()
        return if (tmp.renameTo(dest)) "ok" else "rename failed"
    }
}
