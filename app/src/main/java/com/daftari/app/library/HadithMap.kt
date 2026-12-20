package com.daftari.app.library

import android.content.Context
import com.daftari.app.CrashGuard
import org.json.JSONArray
import org.json.JSONObject

/**
 * جدول ربط ترقيم التطبيق بترقيم سنّة.كوم — مصدره ريبو المحتوى `daftari-data`:
 * `library2/bukhari_bab.json` (كائن: رقم التطبيق ← {bab, kitab, ref, sec})
 * `library2/muslim_map.json` (مصفوفة: {app_num, sunnah_ref, book_ar, bab, status})
 *
 * **ليه ده موجود:** ترقيم مسلم في حزمة المصدر متسلسل (٣..٧٥٦٣) وترقيم سنّة.كوم مقسّم على
 * الروايات (لحد ٣٠٣٣)، فرقم ٢٠٠٠ عندنا = **٨٦٣** عند سنّة.كوم. الإحالة برقم غير مربوط
 * بتودّي القارئ لحديث تاني — يعني إسناد غلط للنبي ﷺ، مش عيب شاشة.
 *
 * **القاعدة:** رقم مش موجود في الجدول ما يتطبعش. بنقول «الرقم ده مش موجود في المصدر»
 * بدل ما نطبع رقم من عندنا.
 */
object HadithMap {

    /** مدخل الجدول. [number] = رقم سنّة.كوم بلا اسم المجموعة («863 d»)، و`null` لو مش مربوط. */
    data class Entry(val number: String?, val bab: String?, val kitab: String?, val mapped: Boolean)

    private val cache = HashMap<String, Map<Int, Entry>>()

    private fun file(book: String): String? = when (book) {
        "bukhari" -> "library2/bukhari_bab.json"
        "muslim" -> "library2/muslim_map.json"
        else -> null
    }

    private val PREFIXES = listOf("Sahih al-Bukhari", "Sahih Bukhari", "Sahih Muslim")

    /** «Sahih Muslim 863 d» ← «863 d». اسم المجموعة بيتشال، الرقم بيفضل زي ما المصدر كتبه. */
    fun numberPart(ref: String?): String? {
        var r = ref?.trim().orEmpty()
        if (r.isEmpty()) return null
        for (p in PREFIXES) {
            if (r.startsWith(p, ignoreCase = true)) {
                r = r.substring(p.length).trim()
                break
            }
        }
        return r.ifEmpty { null }
    }

    private fun clean(s: String?): String? =
        s?.trim()?.takeIf { it.isNotEmpty() && it != "null" }

    /** كل مدخلات كتاب واحد، مفهرسة برقم التطبيق. فشل التحميل = خريطة فاضية (والشاشة بتقول إن الجدول مش موجود). */
    fun entries(ctx: Context, book: String): Map<Int, Entry> {
        cache[book]?.let { return it }
        val out = HashMap<Int, Entry>()
        val path = file(book)
        if (path != null) {
            try {
                val txt = ctx.assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() }
                if (book == "muslim") {
                    val a = JSONArray(txt)
                    for (i in 0 until a.length()) {
                        val o = a.optJSONObject(i) ?: continue
                        val n = o.optInt("app_num", -1)
                        if (n <= 0) continue
                        val status = o.optString("status")
                        val num = if (status == "unmapped") null else numberPart(o.optString("sunnah_ref"))
                        out[n] = Entry(num, clean(o.optString("bab")), clean(o.optString("book_ar")), num != null)
                    }
                } else {
                    val o = JSONObject(txt)
                    for (k in o.keys()) {
                        val n = k.toIntOrNull() ?: continue
                        val e = o.optJSONObject(k) ?: continue
                        val num = numberPart(e.optString("ref"))
                        out[n] = Entry(num, clean(e.optString("bab")), clean(e.optString("kitab")), num != null)
                    }
                }
            } catch (e: Throwable) { CrashGuard.log(e) }
        }
        cache[book] = out
        return out
    }

    /** مدخل رقم واحد، أو `null` لو الرقم مش في الجدول أصلًا (جدول ناقص/مش موجود). */
    fun entry(ctx: Context, book: String, appNum: Int): Entry? = entries(ctx, book)[appNum]

    /** هل الجدول متحمّل فعلًا؟ الشاشة بتفرّق بين «رقم مش موجود في المصدر» و«الجدول مش موجود». */
    fun available(ctx: Context, book: String): Boolean = entries(ctx, book).isNotEmpty()

    /**
     * نص رقم الحديث اللي بيتعرض للقارئ: رقم سنّة.كوم، أو رسالة صريحة لو الرقم مش في المصدر.
     * `null` معناها الجدول نفسه مش متحمّل — ساعتها الشاشة بترجع للسلوك القديم بدل ما تدّعي حاجة.
     */
    fun label(ctx: Context, book: String, appNum: Int, digits: (String) -> String): String? {
        val e = entry(ctx, book, appNum)
        if (e != null && e.mapped && e.number != null) return "حديث " + digits(e.number)
        if (available(ctx, book)) return "الرقم ده مش موجود في المصدر"
        return null
    }
}
