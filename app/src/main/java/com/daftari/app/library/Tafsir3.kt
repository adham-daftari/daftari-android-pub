package com.daftari.app.library

import android.content.Context
import com.daftari.app.CrashGuard
import org.json.JSONObject

/**
 * التفسير: تسعة كتب مشحونة.
 * نص الآية المستقلة يُقرأ من quran.db فقط، وهنا نصوص التفسير فقط.
 *
 * **شكلان للملفات في الحزمة، والاتنين مقروءين هنا:**
 *  - مسطّح: `tafsir3/<id>.json` = `{card, ayahs:{"2:1":{…}}, missing_label}` — للميسر والمختصر والجلالين.
 *  - مجلّد: `tafsir3/<id>/card.json` + `tafsir3/<id>/<1..114>.json` كل واحد `{ayahs:{"2:1":{…}}}` —
 *    للستة اللي جت من QUL (بغوي · قرطبي · ابن كثير · وسيط · سعدي · تنوير).
 * ٢١ ديسمبر ٢٠٢٦ — قبل كده القارئ كان بيعرف الشكل المسطّح بس، فالستة كانوا في الحزمة
 * ومش بيتقروا خالص، والشاشة كانت بتقول «هذا الكتاب غير متاح في هذه النسخة».
 */
object Tafsir3 {

    data class Card(
        val id: String,
        val title: String,
        val authors: String,
        val deathLine: String,
        val sourceUrl: String,
        val rightsLine: String,
        // ١ يناير ٢٠٢٧ — **كتاب واحد بمصدرين.** سور ٦٨–٧١ في ابن كثير من طبعة دار طيبة،
        // وباقي الكتاب من المصدر القديم. `rights_line` بيفضل بتاع المصدر القديم،
        // ومصدر السورة بيتقرا من هنا — عشان ما نكتبش على الكتاب كله مصدر مش منه.
        val suraSourceLines: Map<String, String> = emptyMap(),
        val partialNote: String = ""
    ) {
        /** سطر مصدر السورة اللي القارئ واقف فيها، أو فاضي لو السورة من المصدر الأساسي. */
        fun sourceLine(sura: Int): String = suraSourceLines["" + sura] ?: ""
    }

    /**
     * مقطع التفسير: `ayahStart`/`ayahEnd` حدود الآيات اللي بيغطيها المقطع.
     * الغالب إن الاتنين متساويين (مقطع لآية)، وفيه مقاطع مجمَّعة بتغطي آيتين أو أكتر —
     * قارئ المكتبة محتاج الحدود دي عشان ميعرضش نفس النص مرتين.
     */
    data class Entry(val status: String, val paragraphs: List<String>, val ayahStart: Int = 0, val ayahEnd: Int = 0,
                     // ١ يناير ٢٠٢٧ — **`dup_of` مش «مفقود».** ٨٥ آية في ابن كثير نصّها هو نص
                     // الآية اللي قبلها حرفيًا (اتأكد بمقارنة الفقرات ٨٥/٨٥)، فاتشال النص
                     // المتكرر وتكتب مكانه «التفسير مذكور مع الآية كذا». من غير الحقل ده
                     // الشاشة كانت هتقول «لم يرد في النسخة الرقمية» وهو موجود — كدب على القارئ.
                     val dupOf: String = "") {
        val isMissing: Boolean get() = status == "missing" || (paragraphs.isEmpty() && dupOf.isEmpty())
        val isDup: Boolean get() = paragraphs.isEmpty() && dupOf.isNotEmpty()
    }

    // المسطّح الأول (اللي بيستعمله قارئ السورة والمصحف)، وبعده الستة.
    val BOOKS = listOf("muyassar", "mukhtasar", "jalalayn", "baghawy", "qurtubi", "ibnkathir", "waseet", "saddi", "tanweer")

    fun label(ctx: Context, id: String): String = when (id) {
        "muyassar" -> "التفسير الميسر"
        "mukhtasar" -> "المختصر في التفسير"
        "jalalayn" -> "تفسير الجلالين"
        "baghawy" -> "معالم التنزيل — البغوي"
        "qurtubi" -> "الجامع لأحكام القرآن — القرطبي"
        "ibnkathir" -> "تفسير ابن كثير"
        "waseet" -> "التفسير الوسيط — طنطاوي"
        "saddi" -> "تيسير الكريم الرحمن — السعدي"
        "tanweer" -> "التحرير والتنوير — ابن عاشور"
        else -> id
    }

    private val flatTried = HashSet<String>()
    private val flatCache = HashMap<String, JSONObject>()
    private val cardCache = HashMap<String, JSONObject>()
    /** آخر ٦ سور بس في الذاكرة — السورة الواحدة بتوصل ٨٠ ك.ب، وتصفح كتاب كامل بيفضّي الرام. */
    private val suraCache = object : LinkedHashMap<String, JSONObject>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, JSONObject>?): Boolean = size > 6
    }

    /**
     * مسار كل كتاب مجلّد **كنص صريح** — مش `"tafsir3/$id"` مبني في مكان الاستخدام.
     * ليه: حارس «محتوى بلا قارئ» بيدوّر على المسار كنص في الكود، والمسار المبني
     * بالمتغير بيطلع «مفيش قارئ» حتى لو القارئ موجود. النص الصريح بيفضل صادق:
     * ده فعلًا المسار اللي بيتفتح.
     */
    private val DIR_BASE = mapOf(
        "baghawy" to "tafsir3/baghawy/",
        "qurtubi" to "tafsir3/qurtubi/",
        "ibnkathir" to "tafsir3/ibnkathir/",
        "waseet" to "tafsir3/waseet/",
        "saddi" to "tafsir3/saddi/",
        "tanweer" to "tafsir3/tanweer/"
    )

    private fun base(id: String): String = DIR_BASE[id] ?: "tafsir3/$id/"

    private fun asset(ctx: Context, path: String): JSONObject? = try {
        JSONObject(ctx.assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() })
    } catch (e: Throwable) { CrashGuard.log(e); null }

    /** الشكل المسطّح `tafsir3/<id>.json`. null معناه الكتاب مجلّد مش مسطّح. */
    private fun flat(ctx: Context, id: String): JSONObject? {
        if (!flatTried.add(id)) return flatCache[id]
        val js = asset(ctx, "tafsir3/$id.json")
        if (js != null) flatCache[id] = js
        return js
    }

    /** الشكل المجلّد `tafsir3/<id>/card.json`. */
    private fun dirCard(ctx: Context, id: String): JSONObject? {
        cardCache[id]?.let { return it }
        val js = asset(ctx, base(id) + "card.json") ?: return null
        cardCache[id] = js
        return js
    }

    private fun suraDoc(ctx: Context, id: String, sura: Int): JSONObject? {
        val k = "$id/$sura"
        suraCache[k]?.let { return it }
        val js = asset(ctx, base(id) + "$sura.json") ?: return null
        suraCache[k] = js
        return js
    }

    /** متاح في الحزمة بأي شكل؟ الشاشة بتسأل قبل ما تقول «غير متاح». */
    fun packed(ctx: Context, id: String): Boolean = flat(ctx, id) != null || dirCard(ctx, id) != null

    fun card(ctx: Context, id: String): Card? {
        val js = flat(ctx, id) ?: dirCard(ctx, id) ?: return null
        return try {
            val c = js.getJSONObject("card")
            val authors = c.optJSONArray("authors")?.let { a ->
                (0 until a.length()).mapNotNull { a.optJSONObject(it)?.optString("name")?.takeIf { n -> n.isNotBlank() } }
                    .joinToString(" • ")
            } ?: ""
            Card(
                id = id,
                title = c.optString("title", label(ctx, id)),
                authors = authors,
                deathLine = c.optString("death_year_display", ""),
                sourceUrl = c.optString("source_url", ""),
                rightsLine = c.optString("rights_line", ""),
                suraSourceLines = c.optJSONObject("sura_source_lines")?.let { o ->
                    val m = HashMap<String, String>()
                    for (k in o.keys()) o.optString(k, "").takeIf { it.isNotBlank() }?.let { m[k] = it }
                    m
                } ?: emptyMap(),
                partialNote = c.optString("partial_source_note", "")
            )
        } catch (e: Throwable) { CrashGuard.log(e); null }
    }

    /** تفسير آية واحدة. null لو الكتاب مش متاح في الحزمة. */
    fun entry(ctx: Context, id: String, sura: Int, ayah: Int): Entry? {
        val ayahs = flat(ctx, id)?.optJSONObject("ayahs")
            ?: suraDoc(ctx, id, sura)?.optJSONObject("ayahs")
            ?: return null
        return try {
            val rec = ayahs.optJSONObject("$sura:$ayah") ?: return null
            val status = rec.optString("status", "")
            val pars = ArrayList<String>()
            rec.optJSONArray("paragraphs")?.let { a ->
                for (i in 0 until a.length()) a.optString(i)?.takeIf { it.isNotBlank() }?.let { pars.add(it) }
            }
            Entry(status, pars, rec.optInt("ayah_start", ayah), rec.optInt("ayah_end", ayah),
                rec.optString("dup_of", "").trim())
        } catch (e: Throwable) { CrashGuard.log(e); null }
    }

    /** نص الحالة عند غياب التفسير في المصدر — من الحزمة نفسها، لا نكتبه من عندنا. */
    fun missingLabel(ctx: Context, id: String): String =
        try {
            (flat(ctx, id) ?: dirCard(ctx, id))?.optString("missing_label")?.takeIf { it.isNotBlank() }
                ?: "لا يوجد تفسير لهذه الآية في هذه النسخة"
        } catch (e: Throwable) { "لا يوجد تفسير لهذه الآية في هذه النسخة" }
}
