package com.daftari.app.prayer

import android.content.Context
import org.json.JSONObject

/**
 * مدن المواقيت — من `assets/cities.json` (= `daftari-data/cities.json`).
 *
 * ١ يناير ٢٠٢٧ — **مصدر واحد للمدن** (قرار Main). قبل كده كان فيه تلات قوايم مكتوبة
 * بالإيد: `LocationScreen.cities` (٣٥ مدينة) و`PrayerEngine.CITIES` (٢٠) و`REF_CITIES`،
 * وكل واحدة كان فيها كود البلد لوحده. الملف ده فيه ٤٠ بلد و٢٣٤ مدينة، ومعاه:
 *
 * - **`geonameid`** لكل مدينة: مفتاح ثابت وفريد. الاسم مش مفتاح — «الرياض» مش موجودة
 *   في بلد واحد بس، والمطابقة بالاسم بتختار المدينة الغلط.
 * - **`iso2`** لكل بلد: كود ثابت بيتحوّل بيه الطريقة (`PrayerEngine.COUNTRY_METHODS_ISO`).
 * - **`prayer_method`** لكل بلد: `null` = مفيش طريقة رسمية متحققة. **مفيش ملء من
 *   `suggested_method_if_null`** (قرار Main): الاقتراح تخمين بيتقال كأنه حكم شرعي.
 *   البلد اللي `null` بياخد `DEFAULT_METHOD` (رابطة العالم الإسلامي) **والشاشة بتقول
 *   إنه افتراضي**.
 *
 * الإحداثيات: GeoNames `cities15000.txt` — CC BY 4.0 (النسبة في `meta` جوّه الملف).
 */
object CityDb {

    const val ASSET = "cities.json"

    /** مدينة واحدة كما هي في الملف. */
    data class City(
        val geonameId: Int,
        val nameAr: String,
        val nameEn: String,
        val countryAr: String,
        val iso2: String,
        val lat: Double,
        val lon: Double,
        val tz: String,
        /** مفتاح الطريقة الرسمية للبلد، أو null لو مفيش طريقة متحققة. */
        val methodKey: String?,
        /** `official` · `documented` · `unverified` */
        val methodStatus: String,
        val methodNoteAr: String
    )

    private var cache: List<City>? = null

    /** كل المدن. فشل القراءة = قائمة فاضية (الشاشة تقول الحقيقة بدل ما تخترع). */
    fun all(ctx: Context): List<City> {
        cache?.let { return it }
        val out = ArrayList<City>()
        try {
            val js = JSONObject(ctx.assets.open(ASSET).bufferedReader(Charsets.UTF_8).use { it.readText() })
            val countries = js.optJSONArray("countries") ?: return emptyList<City>().also { cache = it }
            for (i in 0 until countries.length()) {
                val c = countries.optJSONObject(i) ?: continue
                val iso2 = c.optString("iso2").trim().uppercase()
                val countryAr = c.optString("name_ar").trim()
                val pm = c.optJSONObject("prayer_method")
                val methodKey = pm?.optString("key")?.trim()?.ifBlank { null }
                val status = c.optString("method_status", "unverified").trim()
                val note = c.optString("method_note_ar").trim()
                val cities = c.optJSONArray("cities") ?: continue
                for (k in 0 until cities.length()) {
                    val o = cities.optJSONObject(k) ?: continue
                    val id = o.optInt("geonameid", 0)
                    val nameAr = o.optString("name_ar").trim()
                    if (id <= 0 || nameAr.isEmpty()) continue
                    out.add(
                        City(
                            geonameId = id,
                            nameAr = nameAr,
                            nameEn = o.optString("name_en").trim(),
                            countryAr = countryAr,
                            iso2 = iso2,
                            lat = o.optDouble("latitude", 0.0),
                            lon = o.optDouble("longitude", 0.0),
                            tz = o.optString("timezone").trim(),
                            methodKey = methodKey,
                            methodStatus = status,
                            methodNoteAr = note
                        )
                    )
                }
            }
        } catch (e: Throwable) {
            // مفيش ملف (اختبارات بلا أصول) — مش بنخترع مدن.
        }
        cache = out
        return out
    }

    fun byId(ctx: Context, geonameId: Int): City? =
        if (geonameId <= 0) null else all(ctx).firstOrNull { it.geonameId == geonameId }

    /**
     * الطريقة اللي تتطبّق على البلد. **`null` من الملف = افتراضي معلن**، مش تخمين:
     * بيرجع `DEFAULT_METHOD` (MWL) والشاشة بتقول إنه افتراضي وتقدر تغيّره.
     */
    fun methodFor(city: City): String =
        city.methodKey?.let { PrayerEngine.COUNTRY_METHODS_ISO[city.iso2] ?: it }
            ?: PrayerEngine.DEFAULT_METHOD

    /** هل الطريقة دي رسمية للبلد؟ `false` = افتراضية معلنة. */
    fun isDeclaredDefault(city: City): Boolean = city.methodKey == null
}
