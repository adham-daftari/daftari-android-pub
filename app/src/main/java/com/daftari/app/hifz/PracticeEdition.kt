package com.daftari.app.hifz

import android.content.Context
import org.json.JSONArray
import java.security.MessageDigest
import java.util.Locale

internal data class PracticeEdition(val id: String, val pages: Int) {
    companion object {
        fun load(context: Context): PracticeEdition {
            // ٢٠ ديسمبر ٢٠٢٦ — قراءة المانيفست بلا catch = كراش عند فتح المصحف.
            // الفشل بيرجّع نسخة افتراضية (٦٠٤ صفحة) وبيتسجل، مش بيوقّع الشاشة.
            val bytes = try { context.assets.open("ship_1080/manifest.json").use { it.readBytes() } }
                        catch (e: Throwable) { com.daftari.app.CrashGuard.log(e); return PracticeEdition("default", com.daftari.app.library.Khatma.TOTAL_PAGES) }
            val rows = JSONArray(bytes.toString(Charsets.UTF_8))
            check(rows.length() == com.daftari.app.library.Khatma.TOTAL_PAGES)
            val actual = context.assets.list("ship_1080").orEmpty().toSet()
            for (i in 0 until rows.length()) {
                val row = rows.getJSONObject(i)
                val name = String.format(Locale.ROOT, "page_%03d.webp", i + 1)
                check(row.getInt("page") == i + 1 && row.getString("file") == name && name in actual)
            }
            val id = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it.toInt() and 255) }
            return PracticeEdition(id, rows.length())
        }
    }
}
