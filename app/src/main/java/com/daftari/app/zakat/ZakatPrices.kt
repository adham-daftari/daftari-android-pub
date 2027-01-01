package com.daftari.app.zakat

import android.content.Context
import org.json.JSONObject

/**
 * ٣٠ ديسمبر ٢٠٢٦ — **سعر زكاة الفطر من مصدره وبسنته، مش رقم في التصميم.**
 *
 * الرقم اللي كان في التصميم (١٢٠ جنيه) مصدره التصميم مش جهة شرعية. الرقم المعتمد:
 * **٣٥ جنيهًا حد أدنى للفرد — دار الإفتاء المصرية، ١٤٤٧هـ / ٢٠٢٦م** (معلن ١٨ فبراير ٢٠٢٦،
 * بالتنسيق مع مجمع البحوث الإسلامية بالأزهر). المصدر:
 * https://www.dar-alifta.org/ar/articles/details/11042
 *
 * القاعدة: **مفيش رقم ثابت في الكود.** الأسعار في `assets/zakat/prices.json` بتاريخها
 * ومصدرها. ولو مفيش سعر للسنة الهجرية الحالية، الشاشة تقول «يُحدَّد حسب الجهة» بدل ما
 * تعرض رقم سنة فاتت كإنه الحالي. (١٤٤٨هـ لسه ما اتعنش — رمضان ١٤٤٨ ≈ فبراير ٢٠٢٧.)
 *
 * ٣٠ ديسمبر ٢٠٢٦ — **الفدية اتشالت من الشاشة والملف خالص** (قرار Main): بيان دار الإفتاء
 * لسنة ١٤٤٧ (11042) بيذكر زكاة الفطر بس، ومفيش فيه فدية. رقم ٣٠ جنيه اللي بيتنقل في
 * مواقع إخبارية مش من دار الإفتاء، فمش بيتعرض ولا بيتشحن. هيرجع يوم ما يبقى فيه نص رسمي.
 */
data class FitrPrice(
    val hijri: Int,
    val gregorian: Int,
    val minPerPerson: Double,
    val authority: String,
    val authorityNote: String,
    val announced: String,
    val url: String
) {
    /** «١٤٤٧هـ / ٢٠٢٦م» — السنة الهجرية والميلادية جنب الرقم دايمًا. */
    fun yearLabel(): String = hijri.toString() + "هـ / " + gregorian + "م"
}

object ZakatPrices {
    const val ASSET = "zakat/prices.json"

    @Volatile private var cache: List<FitrPrice>? = null

    /** قراءة JSON خالصة — بتتّختبر على الـJVM من غير أندرويد. */
    fun parse(raw: String): List<FitrPrice> {
        val out = ArrayList<FitrPrice>()
        val root = JSONObject(raw)
        val arr = root.optJSONArray("fitr") ?: return out
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val hijri = o.optInt("hijri", 0)
            val min = o.optDouble("min_per_person", 0.0)
            if (hijri <= 0 || min <= 0.0) continue
            out.add(
                FitrPrice(
                    hijri = hijri,
                    gregorian = o.optInt("gregorian", 0),
                    minPerPerson = min,
                    authority = o.optString("authority", ""),
                    authorityNote = o.optString("authority_note", ""),
                    announced = o.optString("announced", ""),
                    url = o.optString("url", "")
                )
            )
        }
        return out.sortedBy { it.hijri }
    }

    /** السعر المعلن لسنة هجرية معيّنة، أو `null` لو السنة دي ما اتعنتش. */
    fun pick(list: List<FitrPrice>, hijri: Int): FitrPrice? = list.firstOrNull { it.hijri == hijri }

    /** آخر سنة معلنة — للمرجع بس، وبيتعرض مع سنتها عشان ما يبقاش رقم قديم شكله حالي. */
    fun latestOf(list: List<FitrPrice>): FitrPrice? = list.maxByOrNull { it.hijri }

    fun all(ctx: Context): List<FitrPrice> = cache ?: synchronized(this) {
        cache ?: (try {
            val raw = ctx.assets.open(ASSET).bufferedReader(Charsets.UTF_8).use { it.readText() }
            parse(raw)
        } catch (e: Throwable) {
            com.daftari.app.CrashGuard.log(e)
            emptyList()
        }).also { cache = it }
    }


    /** سطر جاهز للعرض: عنوان + تفصيل. الشاشة بترسمه زي ما هو، فالنص بيتّختبر من غير أندرويد. */
    data class Line(val title: String, val sub: String)

    private fun money(v: Double): String {
        val n = if (v == Math.floor(v)) v.toLong().toString()
                else String.format(java.util.Locale.ROOT, "%.2f", v)
        // ١ يناير ٢٠٢٧ — مقطع LTR معزول: «٠ ج.م» مش «م.ج ٠»
        return "\u200E" + com.daftari.app.U.digits(n) + "\u00A0ج.م\u200E"
    }

    private fun hijriYearText(y: Int): String = com.daftari.app.U.digits(y.toString()) + "هـ"

    private fun years(p: FitrPrice): String =
        com.daftari.app.U.digits(p.yearLabel())

    /**
     * وسم القسم: **سنة السعر نفسه** — «سعر ١٤٤٧هـ» لو السعر بتاع السنة الحالية،
     * و«آخر سعر معلن: ١٤٤٧هـ» لو السعر لسنة أقدم. ممنوع رقم سنة يتحط تحت عنوان سنة تانية.
     */
    fun fitrTag(price: FitrPrice?, isCurrentYear: Boolean): String? {
        if (price == null) return null
        val y = com.daftari.app.U.digits(price.hijri.toString()) + "هـ"
        return (if (isCurrentYear) "سعر " else "آخر سعر معلن: ") + y
    }

    /**
     * سطور كارت «زكاة الفطر — سعر الفرد» للسنة الهجرية [hijriYear].
     * - سنة ليها سعر معلن: الرقم + سنته الهجرية/الميلادية + «ويُستحب الزيادة» + المصدر.
     * - سنة ما اتعنتش: آخر سعر معلن **بسنته** + سطر «لسه ما اتعنتش — يُحدَّد حسب الجهة».
     * - مفيش أي سعر: «يُحدَّد حسب الجهة» بس، ومفيش رقم.
     * **مفيش سطر فدية**: مفيش نص رسمي من دار الإفتاء بفدية الصيام لسنة ١٤٤٧.
     */
    fun fitrLines(price: FitrPrice?, hijriYear: Int): List<Line> {
        if (price == null) return listOf(Line("سعر الفرد", "يُحدَّد حسب الجهة — مفيش سعر معلن للسنة دي"))
        val out = ArrayList<Line>()
        out.add(Line("الحد الأدنى للفرد", money(price.minPerPerson) + " · " + years(price)))
        out.add(Line("ويُستحب الزيادة", "الحد الأدنى مش سعر ثابت"))
        out.add(Line("المصدر", price.authority + " · " + years(price)))
        if (hijriYear > 0 && hijriYear != price.hijri) {
            out.add(Line("سنة " + hijriYearText(hijriYear) + " لسه ما اتعنتش", "الرقم النهائي يُحدَّد حسب الجهة"))
        }
        return out
    }

    fun forYear(ctx: Context, hijri: Int): FitrPrice? = pick(all(ctx), hijri)

    fun latest(ctx: Context): FitrPrice? = latestOf(all(ctx))
}
