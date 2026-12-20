package com.daftari.app.library

import android.content.Context
import com.daftari.app.CrashGuard
import org.json.JSONObject

/**
 * ١٩ ديسمبر ٢٠٢٦ — مصادر الأذكار المراجَعة (٣٠٣ ذكر).
 *
 * القواعد (قرار صاحبه):
 *  - السطر اللي يظهر للمستخدم هو `source_line` **حرفيًا** من الملف، ما يتجمّعش من حقول.
 *  - `refs` بتروح لشاشة المصدر اللي بتفتح من علامة الاستفهام، مش للسطر.
 *  - مفيش `compilation_ref` في الملف أصلًا، ولو ظهر في أي نسخة جاية مابنعرضهوش.
 *  - «بلا مصدر» نصّها جاهز في `source_line`: «لم يُعيّن حديثه في الكتب التسعة».
 *
 * الملف في `assets/library2/adhkar_sources.json`، ومفاتيحه نفس معرّفات
 * `library2/adhkar.json` بالحرف (اتأكد: ٣٠٣ مقابل ٣٠٣، صفر ناقص وصفر زايد).
 */
object AdhkarSources {

    data class Src(val sourceLine: String, val type: String, val refs: List<String>)

    @Volatile private var cache: Map<String, Src>? = null

    private fun parse(ctx: Context): Map<String, Src> {
        // ٢٠ ديسمبر ٢٠٢٦ — قراءة الملف بلا catch كانت كراش. الفشل = خريطة فاضية (سطور
        // المصدر تختفي) + سطر في السجل، مش وقوع الشاشة.
        val items = try {
            val raw = ctx.assets.open("library2/adhkar_sources.json")
                .bufferedReader(Charsets.UTF_8).use { it.readText() }
            JSONObject(raw).optJSONObject("items")
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e); null } ?: return emptyMap()
        val out = HashMap<String, Src>(items.length() * 2)
        val keys = items.keys()
        while (keys.hasNext()) {
            val id = keys.next()
            val o = items.optJSONObject(id) ?: continue
            val line = latin(o.optString("source_line").trim())
            if (line.isEmpty()) continue
            val refs = ArrayList<String>()
            val arr = o.optJSONArray("refs")
            if (arr != null) for (i in 0 until arr.length()) {
                val r = arr.optJSONObject(i) ?: continue
                // `compilation_ref` ممنوع يوصل للشاشة — لو ظهر في أي نسخة، بيتشال هنا.
                if (r.has("compilation_ref")) r.remove("compilation_ref")
                val parts = ArrayList<String>()
                when (r.optString("kind")) {
                    "quran" -> {
                        parts.add(r.optString("surah_name"))
                        val from = r.optInt("ayah_from", -1)
                        val to = r.optInt("ayah_to", -1)
                        if (from > 0) parts.add(if (to > from) "$from-$to" else "$from")
                    }
                    else -> {
                        parts.add(r.optString("book"))
                        parts.add(r.optString("number"))
                        // ٢٠ ديسمبر ٢٠٢٦ (قرار صاحبه): السطر اللي قدام المستخدم = الكتاب · الرقم · الدرجة.
                        // `edition` («ترقيم سنّة.كوم (الترقيم المتعارف عليه للطبعات المطبوعة)») ملاحظة
                        // داخلية عن نظام الترقيم، ووجودها في الحوار بيبان كتحفّظ على المصدر بدل ما يطمّن.
                        // الأثر بيقعد في الملف (`edition` + `numbering_note`) وفي شاشة التفاصيل، مش هنا.
                        parts.add(r.optString("grade"))
                    }
                }
                val line2 = parts.filter { it.isNotBlank() && it != "0" }.joinToString(" — ")
                if (line2.isNotBlank()) refs.add(latin(line2))
            }
            out[id] = Src(line, o.optString("type"), refs)
        }
        return out
    }

    fun all(ctx: Context): Map<String, Src> {
        cache?.let { return it }
        val m = try { parse(ctx) } catch (e: Throwable) { CrashGuard.log(e); emptyMap() }
        cache = m
        return m
    }

    fun of(ctx: Context, id: String): Src? = all(ctx)[id]

    /**
     * ١٩ ديسمبر ٢٠٢٦ (قرار صاحبه): الأرقام لاتينية في كل التطبيق، والملف يفضل حرفي.
     * التحويل وقت العرض بس — للمتن اللي إحنا بنكتبه (تخريج/مراجع/أسانيد/أرقام الشاشة).
     * **مش** لمتن الآيات ولا لأي نص قرآني: دول بيتعرضوا زي ما هم.
     */
    fun latin(s: String): String {
        if (s.isEmpty()) return s
        val sb = StringBuilder(s.length)
        for (ch in s) {
            sb.append(
                when (ch) {
                    in '٠'..'٩' -> ('0' + (ch - '٠'))
                    in '۰'..'۹' -> ('0' + (ch - '۰'))
                    else -> ch
                }
            )
        }
        return sb.toString()
    }
}
