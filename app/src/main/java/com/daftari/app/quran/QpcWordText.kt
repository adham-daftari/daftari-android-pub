package com.daftari.app.quran

import android.content.Context
import org.json.JSONObject

/**
 * ٣٠ ديسمبر ٢٠٢٦ — **التلوين حرف حرف: نص الكلمة وأحكامها من بيانات الآية.**
 *
 * القياس اللي فرض الطريق ده: في خط الصفحة المطبوع **٩٤٫٤٪ من الكلمات رمز واحد**
 * (الكلمة كلها شكل واحد)، فمفيش «حرف» يتلوّن جوّاه. قرار Main: وضع «ملوّن» يرسم
 * بخط الحروف (`UthmanicHafs`) بنفس تخطيط الصفحة (١٥ سطر · عمود ٨٦٧ · مسافة ١٠١)،
 * ووضع «عادي» يفضل على خط الطبعة زي ما هو.
 *
 * الملف `quran-tajweed/qpc-word-loc.json`: معرّف كلمة QPC ← (سورة:آية:رقم الكلمة).
 * ونص الكلمة + أحكامها من `TajweedStore` (نفس مصدر مفتاح الألوان).
 * أي كلمة مش موجودة أو مش متأكد منها ⇒ `null` ⇒ بتترسم حبر عادي (مفيش تخمين).
 */
object QpcWordText {
    private const val ASSET = "quran-tajweed/qpc-word-loc.json"

    /** قطعة نص بلون واحد (أو `null` = حبر عادي). */
    data class Run(val text: String, val color: Int?)

    @Volatile private var loc: HashMap<Int, IntArray>? = null

    private fun load(ctx: Context): HashMap<Int, IntArray> = loc ?: synchronized(this) {
        loc ?: (try {
            val raw = ctx.assets.open(ASSET).bufferedReader(Charsets.UTF_8).use { it.readText() }
            val o = JSONObject(raw).optJSONObject("words") ?: JSONObject()
            val m = HashMap<Int, IntArray>(o.length() * 2)
            for (k in o.keys()) {
                val id = k.toIntOrNull() ?: continue
                val parts = o.optString(k).split(":")
                if (parts.size != 3) continue
                val s = parts[0].toIntOrNull() ?: continue
                val a = parts[1].toIntOrNull() ?: continue
                val w = parts[2].toIntOrNull() ?: continue
                if (s > 0 && a > 0 && w > 0) m[id] = intArrayOf(s, a, w)
            }
            android.util.Log.i("DAFTARI", "QPC_WORD_LOC loaded=" + m.size)
            m
        } catch (e: Throwable) {
            com.daftari.app.CrashGuard.log(e)
            HashMap()
        }).also { loc = it }
    }

    /** حدود كلمات نص الآية (بداية/نهاية كل كلمة). */
    private fun wordBounds(text: String): List<IntArray> {
        val out = ArrayList<IntArray>()
        var start = -1
        for (i in text.indices) {
            if (text[i] == ' ') {
                if (start >= 0) { out.add(intArrayOf(start, i)); start = -1 }
            } else if (start < 0) start = i
        }
        if (start >= 0) out.add(intArrayOf(start, text.length))
        return out
    }

    /** مقاطع الكلمة بألوانها — أو `null` لو مفيش بيانات كافية (يفضل حبر عادي). */
    fun runs(ctx: Context, wordId: Int): List<Run>? {
        val l = load(ctx)[wordId] ?: return null
        val ayah = try { TajweedStore.sura(ctx, l[0]).getOrNull(l[1] - 1) } catch (e: Throwable) { null } ?: return null
        if (ayah.text.isEmpty()) return null
        val bounds = wordBounds(ayah.text)
        val wi = l[2] - 1
        if (wi < 0 || wi >= bounds.size) return null
        val lo = bounds[wi][0]
        val hi = bounds[wi][1]
        if (hi <= lo) return null
        // لون كل حرف: الحكم اللي بيغطيه. مفيش تغطية ⇒ حبر.
        val out = ArrayList<Run>()
        val sb = StringBuilder()
        var cur: Int? = null
        for (i in lo until hi) {
            var col: Int? = null
            for (sp in ayah.spans) {
                if (sp.start <= i && i < sp.end) {
                    col = TajweedStore.RULES[sp.rule]?.second
                    if (col != null) break
                }
            }
            if (col != cur && sb.isNotEmpty()) {
                out.add(Run(sb.toString(), cur))
                sb.setLength(0)
            }
            cur = col
            sb.append(ayah.text[i])
        }
        if (sb.isNotEmpty()) out.add(Run(sb.toString(), cur))
        return if (out.isEmpty()) null else out
    }
}
