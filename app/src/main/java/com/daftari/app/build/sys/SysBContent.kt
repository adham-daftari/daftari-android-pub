package com.daftari.app.build.sys

import android.content.Context
import org.json.JSONObject

/**
 * قارئ حزم المحتوى لباب SYS-B.
 *
 * البنود اللي بتتكلم عن «مصدر» و«أصل مقابل شرح» (SYS-66 · SYS-68 · ITM-0243)
 * محتاجة تقرا المحتوى الحقيقي، مش أرقام مكتوبة. الملف اللي في الشجرة دلوقتي:
 * `assets/library2/adhkar.json` (٣٠٣ ذكر، كل واحد بمصدره: كتاب/باب/رقم، ومقاطعه
 * مصنّفة: دعاء · ثواب · تعليم · سند · قرآن · حكم).
 *
 * القراءة مرة واحدة وبتتخزّن — الملف ٨٠٨ ك.ب، ومش منطقي يتقري مع كل فتحة.
 */
object SysBContent {

    class Item(
        val id: String,
        val section: String,
        val text: String,
        val book: String,
        val bab: String,
        val number: Int,
        val verified: String,
        val kinds: List<String>
    )

    private var cache: JSONObject? = null

    fun adhkar(c: Context): JSONObject? {
        cache?.let { return it }
        val t = SB.asset(c, "library2/adhkar.json") ?: return null
        val o = try { JSONObject(t) } catch (e: Throwable) { return null }
        cache = o
        return o
    }

    /** كل المدخلات — مع المصدر وأنواع المقاطع. */
    fun items(c: Context): List<Item> {
        val out = ArrayList<Item>()
        val o = adhkar(c) ?: return out
        val groups = o.optJSONArray("groups") ?: return out
        for (i in 0 until groups.length()) {
            val g = groups.optJSONObject(i) ?: continue
            val name = g.optString("name", "")
            val entries = g.optJSONArray("entries") ?: continue
            for (k in 0 until entries.length()) {
                val e = entries.optJSONObject(k) ?: continue
                val s = e.optJSONObject("source")
                val kinds = ArrayList<String>()
                val segs = e.optJSONArray("segments")
                if (segs != null) {
                    for (j in 0 until segs.length()) {
                        val kind = segs.optJSONObject(j)?.optString("kind", "") ?: ""
                        if (kind.isNotBlank() && !kinds.contains(kind)) kinds.add(kind)
                    }
                }
                val section = e.optString("section", name)
                out.add(
                    Item(
                        e.optString("id", ""),
                        if (section.isBlank()) name else section,
                        e.optString("text", ""),
                        if (s == null) "" else s.optString("book", ""),
                        if (s == null) "" else s.optString("bab", ""),
                        if (s == null) 0 else s.optInt("number", 0),
                        e.optString("verified_against", ""),
                        kinds
                    )
                )
            }
        }
        return out
    }

    /** نفس الـJSON المقروء — للشاشات اللي محتاجة تفاصيل المقاطع. */
    fun raw(c: Context): JSONObject? = adhkar(c)

    /** مقطع أصلي (دعاء أو قرآن) ولا شرح (ثواب · حكم · تعليم · سند)؟ */
    fun isOriginal(kind: String): Boolean = kind == "dua" || kind == "quran"

    fun kindLabel(kind: String): String = when (kind) {
        "dua" -> "دعاء (أصل)"
        "quran" -> "قرآن (أصل)"
        "reward" -> "ثواب (شرح)"
        "ruling" -> "حكم (شرح)"
        "instruction" -> "تعليم (شرح)"
        "narrator" -> "سند (شرح)"
        else -> kind
    }

    /** بيانات الحزمة نفسها: النسخة والنص والترخيص. */
    fun meta(c: Context, key: String): String {
        val o = adhkar(c) ?: return ""
        return o.optString(key, "")
    }
}
