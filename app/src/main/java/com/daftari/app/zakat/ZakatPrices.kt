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

    fun forYear(ctx: Context, hijri: Int): FitrPrice? = pick(all(ctx), hijri)

    fun latest(ctx: Context): FitrPrice? = latestOf(all(ctx))
}
