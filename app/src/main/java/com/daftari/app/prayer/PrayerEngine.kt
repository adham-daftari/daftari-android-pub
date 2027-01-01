package com.daftari.app.prayer

import android.content.Context
import com.batoulapps.adhan.HighLatitudeRule
import com.batoulapps.adhan.CalculationMethod
import com.batoulapps.adhan.CalculationParameters
import com.batoulapps.adhan.Coordinates
import com.batoulapps.adhan.Madhab
import com.batoulapps.adhan.PrayerTimes
import com.batoulapps.adhan.data.DateComponents
import com.daftari.app.data.Prefs
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import com.daftari.app.U

object PrayerEngine {
    val PRAYERS = listOf("الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء")
    val FIVE = listOf("الفجر", "الظهر", "العصر", "المغرب", "العشاء")

    val METHODS = linkedMapOf(
        "EGYPTIAN" to "الهيئة المصرية العامة للمساحة",
        "UMM_AL_QURA" to "أم القرى",
        "MUSLIM_WORLD_LEAGUE" to "رابطة العالم الإسلامي",
        "KARACHI" to "جامعة كراتشي",
        "NORTH_AMERICA" to "أمريكا الشمالية (ISNA)"
    )
    /**
     * ١ يناير ٢٠٢٧ — **بلد ← طريقة معتمدة** (قرار Main).
     *
     * المصدر: نفس جدول `Sys135` (٢٢ بلد) — مفيش صف مخترع. أي بلد مش هنا **ماياخدش طريقة
     * بلد تاني**: بيروح على `DEFAULT_METHOD` (رابطة العالم الإسلامي) مع سطر تأكيد في الشاشة.
     * المسافة مش بديل عن البلد: القاهرة↔عمّان ٥٠٠ كم وطريقتهم مختلفة.
     */
    val COUNTRY_METHODS = linkedMapOf(
        "السعودية" to "UMM_AL_QURA", "مصر" to "EGYPTIAN", "الإمارات" to "UMM_AL_QURA",
        "تركيا" to "MUSLIM_WORLD_LEAGUE", "المغرب" to "MUSLIM_WORLD_LEAGUE",
        "الجزائر" to "MUSLIM_WORLD_LEAGUE", "تونس" to "MUSLIM_WORLD_LEAGUE",
        "ليبيا" to "MUSLIM_WORLD_LEAGUE", "السودان" to "EGYPTIAN",
        "الأردن" to "MUSLIM_WORLD_LEAGUE", "العراق" to "MUSLIM_WORLD_LEAGUE",
        "باكستان" to "KARACHI", "الهند" to "KARACHI",
        "إندونيسيا" to "MUSLIM_WORLD_LEAGUE", "ماليزيا" to "MUSLIM_WORLD_LEAGUE",
        "نيجيريا" to "MUSLIM_WORLD_LEAGUE", "كينيا" to "MUSLIM_WORLD_LEAGUE",
        "بريطانيا" to "MUSLIM_WORLD_LEAGUE", "فرنسا" to "MUSLIM_WORLD_LEAGUE",
        "ألمانيا" to "MUSLIM_WORLD_LEAGUE", "أمريكا" to "NORTH_AMERICA",
        "كندا" to "NORTH_AMERICA", "أستراليا" to "MUSLIM_WORLD_LEAGUE"
    )

    /** أسماء البلد بالإنجليزي زي ما `Geocoder` بيرجّعها على أجهزة بلغة إنجليزية. */
    private val COUNTRY_METHODS_EN = linkedMapOf(
        "Saudi Arabia" to "UMM_AL_QURA", "Egypt" to "EGYPTIAN", "United Arab Emirates" to "UMM_AL_QURA",
        "Turkey" to "MUSLIM_WORLD_LEAGUE", "Morocco" to "MUSLIM_WORLD_LEAGUE",
        "Algeria" to "MUSLIM_WORLD_LEAGUE", "Tunisia" to "MUSLIM_WORLD_LEAGUE",
        "Libya" to "MUSLIM_WORLD_LEAGUE", "Sudan" to "EGYPTIAN",
        "Jordan" to "MUSLIM_WORLD_LEAGUE", "Iraq" to "MUSLIM_WORLD_LEAGUE",
        "Pakistan" to "KARACHI", "India" to "KARACHI",
        "Indonesia" to "MUSLIM_WORLD_LEAGUE", "Malaysia" to "MUSLIM_WORLD_LEAGUE",
        "Nigeria" to "MUSLIM_WORLD_LEAGUE", "Kenya" to "MUSLIM_WORLD_LEAGUE",
        "United Kingdom" to "MUSLIM_WORLD_LEAGUE", "France" to "MUSLIM_WORLD_LEAGUE",
        "Germany" to "MUSLIM_WORLD_LEAGUE", "United States" to "NORTH_AMERICA",
        "Canada" to "NORTH_AMERICA", "Australia" to "MUSLIM_WORLD_LEAGUE"
    )

    /**
     * ١ يناير ٢٠٢٧ — **الجدول بقى بمفاتيح ISO2** (قرار Main): الاسم النصي بيتغيّر
     * (بريطانيا/المملكة المتحدة، أمريكا/الولايات المتحدة)، والكود الثابت لأ.
     * الترتيب: ISO2 → الطريقة. والأسماء القديمة (عربي/إنجليزي) بتتحوّل لكود قبل البحث.
     */
    val COUNTRY_METHODS_ISO = linkedMapOf(
        "SA" to "UMM_AL_QURA", "EG" to "EGYPTIAN", "AE" to "UMM_AL_QURA",
        "TR" to "MUSLIM_WORLD_LEAGUE", "MA" to "MUSLIM_WORLD_LEAGUE",
        "DZ" to "MUSLIM_WORLD_LEAGUE", "TN" to "MUSLIM_WORLD_LEAGUE",
        "LY" to "MUSLIM_WORLD_LEAGUE", "SD" to "EGYPTIAN",
        "JO" to "MUSLIM_WORLD_LEAGUE", "IQ" to "MUSLIM_WORLD_LEAGUE",
        "PK" to "KARACHI", "IN" to "KARACHI",
        "ID" to "MUSLIM_WORLD_LEAGUE", "MY" to "MUSLIM_WORLD_LEAGUE",
        "NG" to "MUSLIM_WORLD_LEAGUE", "KE" to "MUSLIM_WORLD_LEAGUE",
        "GB" to "MUSLIM_WORLD_LEAGUE", "FR" to "MUSLIM_WORLD_LEAGUE",
        "DE" to "MUSLIM_WORLD_LEAGUE", "US" to "NORTH_AMERICA",
        "CA" to "NORTH_AMERICA", "AU" to "MUSLIM_WORLD_LEAGUE"
    )

    /** الافتراضي المحايد: رابطة العالم الإسلامي — مش مصرية، لأن المصرية رقم بلد واحد. */
    const val DEFAULT_METHOD = "MUSLIM_WORLD_LEAGUE"

    /**
     * بلد المدينة من قايمة `CITIES` اللي في التطبيق. القايمة دي ٢٠ مدينة: ١٥ مصرية +
     * مكة والمدينة والرياض وعمّان ودبي. أي مدينة مش هنا = null (مفيش تخمين).
     */
    fun isoOfCity(city: String?): String? = when (city?.trim()) {
        "السويس", "القاهرة", "الجيزة", "الإسكندرية", "بورسعيد", "الإسماعيلية", "المنصورة",
        "طنطا", "الزقازيق", "المنيا", "أسيوط", "سوهاج", "قنا", "الأقصر", "أسوان" -> "EG"
        "مكة المكرمة", "المدينة المنورة", "الرياض" -> "SA"
        "عمّان" -> "JO"
        "دبي" -> "AE"
        else -> null
    }

    /**
     * كود ISO2 نظيف (حروف كبيرة). **مفيش تحويل من اسم بلد**: الاسم النصي بيتغيّر مع اللغة
     * والمنطقة، و`Geocoder` بيرجّع `countryCode` جاهز — فالنداءات بتبعت الكود على طول.
     */
    fun isoOf(country: String?): String? {
        val c = country?.trim().orEmpty()
        if (c.length != 2 || !c.all { it.isLetter() }) return null
        return c.uppercase()
    }

    /**
     * طريقة البلد. **المدخل المفضّل ISO2**؛ ولو جاله اسم بيتحوّل لكود الأول.
     * البلد اللي مش في الجدول = null (مفيش تخمين) → الشاشة تقول إنه افتراضي.
     */
    fun methodForCountry(country: String?): String? {
        val iso = isoOf(country) ?: return null
        return COUNTRY_METHODS_ISO[iso]
    }

    val MADHHABS = linkedMapOf(
        "SHAFI" to "الجمهور (الشافعي ومالك وأحمد)",
        "HANAFI" to "الحنفي"
    )

    /**
     * اسم عربي لطريقة الحساب. الكود اللاتيني ما يوصلش للواجهة.
     * أي كود غير معروف بيتحسب في `timesFor` بالهيئة المصرية، فالاسم بيقول كده صريح.
     */
    fun methodLabel(code: String): String = METHODS[code] ?: "الهيئة المصرية العامة للمساحة (الافتراضي)"

    /** اسم عربي لمذهب العصر. أي كود غير معروف بيتحسب شافعي (الجمهور) في `timesFor`. */
    fun madhhabLabel(code: String): String = MADHHABS[code] ?: "الجمهور (الشافعي ومالك وأحمد)"

    val CITIES = linkedMapOf(
        "السويس" to (29.9668 to 32.5498),
        "القاهرة" to (30.0444 to 31.2357),
        "الجيزة" to (30.0131 to 31.2089),
        "الإسكندرية" to (31.2001 to 29.9187),
        "بورسعيد" to (31.2653 to 32.3019),
        "الإسماعيلية" to (30.5965 to 32.2715),
        "المنصورة" to (31.0409 to 31.3785),
        "طنطا" to (30.7865 to 31.0004),
        "الزقازيق" to (30.5877 to 31.5020),
        "المنيا" to (28.1099 to 30.7503),
        "أسيوط" to (27.1809 to 31.1837),
        "سوهاج" to (26.5560 to 31.6948),
        "قنا" to (26.1551 to 32.7160),
        "الأقصر" to (25.6872 to 32.6396),
        "أسوان" to (24.0889 to 32.8998),
        "مكة المكرمة" to (21.3891 to 39.8579),
        "المدينة المنورة" to (24.5247 to 39.5692),
        "الرياض" to (24.7136 to 46.6753),
        "عمّان" to (31.9454 to 35.9284),
        "دبي" to (25.2048 to 55.2708)
    )

    /**
     * قواعد العرض العالي.
     *
     * **الافتراضي (قرار صاحبه ١٩ ديسمبر ٢٠٢٦): «أقرب بلد»** — مواقيت أقرب مدينة ليها ليل
     * حقيقي في اليوم ده، والمدينة بتتسمّى على الشاشة. و«سُبع الليل» بيفضل متاح لأن في
     * علماء بيقولوا بيه، بس مش الافتراضي.
     *
     * «أقرب الأيام» (AQRAB) حاجة تانية: يوم مرجعي قريب من الحد، مش مدينة.
     */
    val HIGH_LAT = linkedMapOf(
        "CITY" to "أقرب بلد",
        "SEVENTH" to "سُبع الليل",
        "AQRAB" to "أقرب الأيام",
        "MIDDLE" to "نصف الليل"
    )

    /**
     * مدن مرجعية لقاعدة «أقرب بلد»: (الاسم، خط العرض، خط الطول).
     * التعريف: **أقرب مدينة بالمسافة على سطح الأرض، من المدن اللي شمسها اليوم
     * بتوصل زاوية الفجر** (يعني عندها فجر وعشاء بالحساب، مش بالقاعدة).
     */
    private val REF_CITIES = listOf(
        Triple("مكة المكرمة", 21.4225, 39.8262), Triple("المدينة المنورة", 24.4686, 39.6142),
        Triple("الرياض", 24.7136, 46.6753), Triple("القاهرة", 30.0444, 31.2357),
        Triple("الخرطوم", 15.5007, 32.5599), Triple("الدار البيضاء", 33.5731, -7.5898),
        Triple("تونس", 36.8065, 10.1815), Triple("الجزائر", 36.7538, 3.0588),
        Triple("بيروت", 33.8938, 35.5018), Triple("عمّان", 31.9539, 35.9106),
        Triple("بغداد", 33.3152, 44.3661), Triple("دبي", 25.2048, 55.2708),
        Triple("إستانبول", 41.0082, 28.9784), Triple("طهران", 35.6892, 51.3890),
        Triple("كراتشي", 24.8607, 67.0011), Triple("دلهي", 28.6139, 77.2090),
        Triple("كوالالمبور", 3.1390, 101.6869), Triple("جاكرتا", -6.2088, 106.8456),
        Triple("مدريد", 40.4168, -3.7038), Triple("روما", 41.9028, 12.4964),
        Triple("أثينا", 37.9838, 23.7275), Triple("لندن", 51.5074, -0.1278),
        Triple("برلين", 52.5200, 13.4050), Triple("موسكو", 55.7558, 37.6173),
        Triple("نيويورك", 40.7128, -74.0060), Triple("شيكاغو", 41.8781, -87.6298),
        Triple("لوس أنجلوس", 34.0522, -118.2437), Triple("تورنتو", 43.6532, -79.3832),
        Triple("مكسيكو سيتي", 19.4326, -99.1332), Triple("ساو باولو", -23.5505, -46.6333),
        Triple("كيب تاون", -33.9249, 18.4241), Triple("نيروبي", -1.2921, 36.8219),
        Triple("طوكيو", 35.6762, 139.6503), Triple("سيدني", -33.8688, 151.2093),
        Triple("أوسلو", 59.9139, 10.7522), Triple("ستوكهولم", 59.3293, 18.0686),
        Triple("هلسنكي", 60.1699, 24.9384), Triple("ريكيافيك", 64.1466, -21.9426),
        Triple("أنكوريج", 61.2181, -149.9003), Triple("إيكالويت", 63.7467, -68.5170)
    )

    /** المسافة بالكيلومتر بين نقطتين على سطح الأرض (هافرساين). */
    private fun km(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val p1 = Math.toRadians(lat1); val p2 = Math.toRadians(lat2)
        val dp = p2 - p1; val dl = Math.toRadians(lon2 - lon1)
        val a = Math.sin(dp / 2) * Math.sin(dp / 2) +
            Math.cos(p1) * Math.cos(p2) * Math.sin(dl / 2) * Math.sin(dl / 2)
        return 2 * r * Math.asin(Math.min(1.0, Math.sqrt(a)))
    }

    /** المدينة المرجعية لليوم ده، أو null لو مفيش مدينة عندها فجر محسوب. */
    fun nearestCity(lat: Double, lon: Double, method: String, madhhab: String, date: LocalDate): Triple<String, Double, Double>? =
        try {
            REF_CITIES
                .filter { angleReached(it.second, it.third, method, madhhab, date) }
                .minByOrNull { km(lat, lon, it.second, it.third) }
        } catch (e: Throwable) { null }

    /** اسم المدينة المرجعية لليوم (للعرض) — فاضي لو القاعدة مش شغّالة أو مفيش مدينة. */
    fun referenceCityName(prefs: Prefs, date: LocalDate): String =
        if (angleReached(prefs.lat, prefs.lon, prefs.method, prefs.madhhab, date)) ""
        else if (ruleOf(prefs) != "CITY") ""
        else nearestCity(prefs.lat, prefs.lon, prefs.method, prefs.madhhab, date)?.first ?: ""

    fun highLatLabel(code: String): String = HIGH_LAT[code] ?: HIGH_LAT["SEVENTH"]!!

    /** الزوايا المنشورة لكل طريقة — من المرجع، مش من المكتبة (المكتبة بتعرّف المصرية ٢٠/١٨). */
    fun angles(method: String): Pair<Double, Double> = when (method) {
        "UMM_AL_QURA" -> 18.5 to 0.0
        "MUSLIM_WORLD_LEAGUE" -> 18.0 to 17.0
        "KARACHI" -> 18.0 to 18.0
        "NORTH_AMERICA" -> 15.0 to 15.0
        else -> 19.5 to 17.5
    }

    private fun baseParams(method: String, madhhab: String, rule: String): CalculationParameters {
        val a = angles(method)
        val p = CalculationMethod.MUSLIM_WORLD_LEAGUE.parameters
        p.fajrAngle = a.first
        p.ishaAngle = a.second
        p.ishaInterval = if (method == "UMM_AL_QURA") 90 else 0
        p.madhab = if (madhhab == "HANAFI") Madhab.HANAFI else Madhab.SHAFI
        p.highLatitudeRule = when (rule) {
            "SEVENTH" -> HighLatitudeRule.SEVENTH_OF_THE_NIGHT
            "MIDDLE" -> HighLatitudeRule.MIDDLE_OF_THE_NIGHT
            else -> HighLatitudeRule.MIDDLE_OF_THE_NIGHT // تُستبدل بحساب أقرب الأيام بعد كده
        }
        return p
    }

    /**
     * ٢٨ ديسمبر ٢٠٢٦ — **المنطقة الزمنية بقت بتتحقن، ومش بتتساب للجهاز.**
     *
     * العيب اللي اتقاس: `PrayerTimes(coords, date, params)` في adhan بياخد
     * `TimeZone.getDefault()` — يعني على جهاز/إيميولاتور على UTC بيرجّع أوقات UTC
     * (المغرب ١٥:٠٢ بدل ١٧:٠٢ في القاهرة). الشاشة كانت بتعرضها كأنها محلية.
     * المنطقة اللي بتتبعت هنا هي منطقة **المدينة المختارة** (`Prefs.cityTz`)،
     * فالوقت مابيتغيّرش لو المستخدم سافر أو غيّر توقيت الجهاز.
     */
    private fun rawTimes(lat: Double, lon: Double, method: String, madhhab: String, date: LocalDate, rule: String,
                         zone: ZoneId = ZoneId.systemDefault()): PrayerTimes {
        val dc = DateComponents(date.year, date.monthValue, date.dayOfMonth)
        // ٢٨ ديسمبر ٢٠٢٦ — **adhan 1.2.1 ماعندهاش constructor بياخد TimeZone.**
        // المحاولة الأولى (`PrayerTimes(coords, dc, params, TimeZone)`) وقعت بالترجمة:
        // «Too many arguments». فالمنطقة بتتحقن بالطريقة الوحيدة المتاحة: تثبيت
        // الافتراضي حول البناء نفسه وإرجاعه زي ما كان في `finally`. القفل بيمنع
        // إن خيطين يحسبوا بمنطقتين مختلفتين في نفس اللحظة.
        return withDefaultZone(zone) { PrayerTimes(Coordinates(lat, lon), dc, baseParams(method, madhhab, rule)) }
    }

    private val TZ_LOCK = Any()

    private fun <T> withDefaultZone(zone: ZoneId, block: () -> T): T = synchronized(TZ_LOCK) {
        val saved = java.util.TimeZone.getDefault()
        try {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone(zone))
            block()
        } finally {
            java.util.TimeZone.setDefault(saved)
        }
    }

    /** ميل الشمس بالدرجات — معادلة سبنسر (خطأ أقل من ٠٫٠١°). */
    private fun declination(d: LocalDate): Double {
        val g = 2.0 * Math.PI / 365.0 * (d.dayOfYear - 1 + 0.5)
        return Math.toDegrees(
            0.006918 - 0.399912 * Math.cos(g) + 0.070257 * Math.sin(g) -
                0.006758 * Math.cos(2 * g) + 0.000907 * Math.sin(2 * g) -
                0.002697 * Math.cos(3 * g) + 0.00148 * Math.sin(3 * g)
        )
    }

    /** أقل ارتفاع للشمس في اليوم ده (بالدرجات، سالب تحت الأفق): |خط العرض + الميل| − 90. */
    private fun lowestAltitude(lat: Double, d: LocalDate): Double = Math.abs(lat + declination(d)) - 90.0

    /**
     * هل الزاوية بتتحقق في اليوم ده؟ **قياس هندسي** على أقل ارتفاع للشمس، مش مقارنة نتيجتين.
     * (المقارنة القديمة كانت بتقارن ناتج قاعدتين والمكتبة بتعدّل الاتنين،
     * فكانت بترجّع «مش بتتحقق» حتى في القاهرة — وده اللي خلّى «أقرب الأيام» تشتغل في يوم الزاوية فيه متحققة.)
     */
    private fun angleReached(lat: Double, lon: Double, method: String, madhhab: String, date: LocalDate): Boolean {
        val a = angles(method)
        val lowest = lowestAltitude(lat, date)
        val fajrOk = lowest <= -a.first
        val ishaOk = a.second <= 0.0 || lowest <= -a.second
        return fajrOk && ishaOk
    }

    /** أقرب يوم بتتحقق فيه الزاوية — أساس قاعدة «أقرب الأيام». */
    private fun nearestReachedDay(lat: Double, lon: Double, method: String, madhhab: String, date: LocalDate): LocalDate? {
        for (k in 1..180) {
            val fwd = date.plusDays(k.toLong())
            if (angleReached(lat, lon, method, madhhab, fwd)) return fwd
            val bwd = date.minusDays(k.toLong())
            if (angleReached(lat, lon, method, madhhab, bwd)) return bwd
        }
        return null
    }

    /**
     * مواقيت اليوم. **أي وقت مش بيتحسب مش بيرجع في الخريطة** — مفيش تقدير مخترع.
     * قاعدة العرض العالي: `SEVENTH` (افتراضي مؤقت) أو `AQRAB` أو `MIDDLE`.
     * حارس: الفجر والعشاء مايطلعوش نفس اللحطة — لو حصل، الاتنين مايرجعوش خالص.
     */
    fun timesFor(lat: Double, lon: Double, method: String, madhhab: String, date: LocalDate, zone: ZoneId = ZoneId.systemDefault(), rule: String = "CITY"): Map<String, Date> {
        // الأساس دايمًا بقاعدة «نصف الليل»: لو الزاوية اتحققت، المكتبة بترجّع وقت الزاوية الصافي
        // (اتأكد بالتجربة: القاهرة 21 يونيو = 04:18 / 21:30). قاعدة العرض العالي بتتطبّق **بعد كده**
        // وبس لما الزاوية ماتكونش اتحققت — عشان القاهرة ماتتغيرش لما نغير القاعدة.
        val pt = rawTimes(lat, lon, method, madhhab, date, "MIDDLE", zone)
        var fajr = pt.fajr
        var isha = pt.isha
        if (!angleReached(lat, lon, method, madhhab, date)) {
            val sunrise = pt.sunrise
            val maghrib = pt.maghrib
            val prevMaghrib = rawTimes(lat, lon, method, madhhab, date.minusDays(1), "MIDDLE", zone).maghrib
            val nextSunrise = rawTimes(lat, lon, method, madhhab, date.plusDays(1), "MIDDLE", zone).sunrise
            val nightF = if (sunrise != null && prevMaghrib != null) sunrise.time - prevMaghrib.time else 0L
            val nightI = if (maghrib != null && nextSunrise != null) nextSunrise.time - maghrib.time else 0L
            when (rule) {
                "MIDDLE" -> if (sunrise != null && maghrib != null && nightF > 0 && nightI > 0) {
                    fajr = Date(sunrise.time - nightF / 2)
                    isha = Date(maghrib.time + nightI / 2)
                }
                "CITY" -> {
                    // أقرب بلد: مواقيت أقرب مدينة ليها فجر محسوب اليوم، باسمها على الشاشة.
                    val c = nearestCity(lat, lon, method, madhhab, date)
                    var applied = false
                    if (c != null) {
                        val r = rawTimes(c.second, c.third, method, madhhab, date, "MIDDLE", zone)
                        val rf = r.fajr; val ri = r.isha
                        if (rf != null && ri != null) { fajr = rf; isha = ri; applied = true }
                    }
                    // مفيش مدينة مرجعية → **سُبع الليل** (والشاشة بتقول إن الوقت تقديري).
                    // ما ينفعش نسيب قيم «نصف الليل» من الحساب الأول: هذه قاعدة تالتة مش بديل.
                    if (!applied && sunrise != null && maghrib != null && nightF > 0 && nightI > 0) {
                        fajr = Date(sunrise.time - nightF / 7)
                        isha = Date(maghrib.time + nightI / 7)
                    }
                }
                "AQRAB" -> {
                    val ref = nearestReachedDay(lat, lon, method, madhhab, date)
                    if (ref != null && sunrise != null && maghrib != null) {
                        val r = rawTimes(lat, lon, method, madhhab, ref, "MIDDLE", zone)
                        val rf = r.fajr
                        val ri = r.isha
                        val rs = r.sunrise
                        val rm = r.maghrib
                        if (rf != null && ri != null && rs != null && rm != null) {
                            fajr = Date(sunrise.time - (rs.time - rf.time))
                            isha = Date(maghrib.time + (ri.time - rm.time))
                        }
                    }
                }
                else -> if (sunrise != null && maghrib != null && nightF > 0 && nightI > 0) {
                    // سُبع الليل: الفجر = الشروق − سُبع الليل اللي قبله، والعشاء = المغرب + سُبع الليل اللي بعده.
                    fajr = Date(sunrise.time - nightF / 7)
                    isha = Date(maghrib.time + nightI / 7)
                }
            }
        }
        // حارس التساوي: فجر = عشاء معناه القاعدة بترجّع رقمين مستحيلين، مش وقت صلاة.
        if (fajr != null && isha != null && Math.abs(fajr.time - isha.time) < 60_000L) { fajr = null; isha = null }
        val out = LinkedHashMap<String, Date>()
        fajr?.let { out["الفجر"] = it }
        pt.sunrise?.let { out["الشروق"] = it }
        pt.dhuhr?.let { out["الظهر"] = it }
        pt.asr?.let { out["العصر"] = it }
        pt.maghrib?.let { out["المغرب"] = it }
        isha?.let { out["العشاء"] = it }
        return out
    }

    private fun params(prefs: Prefs): CalculationParameters {
        val m = when (prefs.method) {
            "UMM_AL_QURA" -> CalculationMethod.UMM_AL_QURA
            "MUSLIM_WORLD_LEAGUE" -> CalculationMethod.MUSLIM_WORLD_LEAGUE
            "KARACHI" -> CalculationMethod.KARACHI
            "NORTH_AMERICA" -> CalculationMethod.NORTH_AMERICA
            else -> CalculationMethod.EGYPTIAN
        }
        val p = m.parameters
        p.madhab = if (prefs.madhhab == "HANAFI") Madhab.HANAFI else Madhab.SHAFI
        if (Math.abs(prefs.lat) > 48.0) p.highLatitudeRule = HighLatitudeRule.MIDDLE_OF_THE_NIGHT
        return p
    }

    /** منطقة المدينة المختارة إن وُجدت، وإلا منطقة الجهاز */
    fun zoneOf(prefs: Prefs): ZoneId = try {
        if (prefs.cityTz.isNotBlank()) ZoneId.of(prefs.cityTz) else ZoneId.systemDefault()
    } catch (e: Throwable) { ZoneId.systemDefault() }

    fun timesFor(prefs: Prefs, date: LocalDate): Map<String, Date> =
        timesFor(prefs.lat, prefs.lon, prefs.method, prefs.madhhab, date, zoneOf(prefs), ruleOf(prefs))

    /** قاعدة العرض العالي المحفوظة — بتتقرا من التفضيلات العامة عشان ما نلمسش Prefs.kt. */
    fun ruleOf(prefs: Prefs): String {
        val v = try { prefs.getS("highLatRule") } catch (e: Throwable) { null }
        return if (v.isNullOrBlank() || !HIGH_LAT.containsKey(v)) "CITY" else v
    }

    fun setRule(prefs: Prefs, code: String) {
        if (HIGH_LAT.containsKey(code)) prefs.putS("highLatRule", code)
    }

    /**
     * السطر اللي بيتعرض على شاشة المواقيت — **فاضي** لو مفيش قاعدة شغّالة.
     * الصياغة معتمدة من مالك المشروع (١٧ ديسمبر ٢٠٢٦): اسم القاعدة بلغة الناس، وسبب قصير،
     * والتنبيه إن الهيئات بتختلف — من غير شرح الميكانيزم ولا وعد بإعداد غير موجود.
     */
    fun ruleLine(prefs: Prefs, date: LocalDate): String {
        if (angleReached(prefs.lat, prefs.lon, prefs.method, prefs.madhhab, date)) return ""
        // ١٩ ديسمبر ٢٠٢٦ — صياغة «مواقيت مقدّرة» إلزامية: الشمس في اليوم ده ما بتوصلش زاوية
        // الفجر، فمفيش «فجر حقيقي» بيتحسب أصلاً. كل الطرق هنا **تقدير**، واللي بيتغير هو
        // طريقة التقدير بس. ممنوع أي لفظ بيوحي إن الوقت هو الفجر الفلكي الحقيقي.
        val r = ruleOf(prefs)
        if (r == "CITY") {
            val city = referenceCityName(prefs, date)
            return if (city.isNotEmpty())
                // ١٩ ديسمبر ٢٠٢٦ — «حقيقي» اتشالت من السطر كله (قرار صاحبه): إحنا بنقول
                // اللي بيحصل، مش بننفي وجود حاجة. «ليل كامل» بدل «ليل حقيقي».
                "الفجر والعشاء مواقيت مقدّرة — الشمس هنا ما بتوصلش زاوية الفجر، فالفجر ما بيتحسبش بالزاوية. " +
                    "طريقة التقدير: «أقرب بلد» — مواقيت أقرب مدينة عندها ليل كامل (" + city + "). " +
                    "الهيئات بتختلف في طريقة هذه التقدير."
            else
                "الفجر والعشاء مواقيت مقدّرة — مفيش مدينة مرجعية مناسبة، فبنستعمل طريقة «سُبع الليل». " +
                    "الهيئات بتختلف في طريقة هذه التقدير."
        }
        return "الفجر والعشاء مواقيت مقدّرة بطريقة «" + highLatLabel(r) +
            "» — الشمس اليوم ما بتوصلش زاوية الفجر هنا. الهيئات بتختلف في طريقة التقدير."
    }

    /** تعذّر الحساب؟ الشاشة تعرض رسالة بدل أرقام. */
    fun unavailable(prefs: Prefs, date: LocalDate): Boolean = timesFor(prefs, date).size < 4

    /**
     * «القاهرة» أو «القاهرة (افتراضي)». قرار المستخدم ١٥ ديسمبر ٢٠٢٦: أي شاشة بتعرض وقت صلاة
     * لازم تقول لمكان إيه — الشاشة اللي بتعرض أرقام بلا مصدر كدّابة.
     */
    fun cityLabel(prefs: Prefs): String {
        val base = prefs.cityName + if (prefs.locationSet) "" else " (افتراضي)"
        if (!prefs.locationSet || prefs.cityTz.isNotBlank()) return base
        // المنطقة جاية من الجهاز (موقع GPS أو مدينة بلا منطقة محفوظة). نقولها بصراحة، ولو خط الطول
        // بعيد عن منطقة الجهاز أكتر من ٣ ساعات (تليفون على توقيت بلد تانية) نطلب مراجعة المنطقة.
        val devOff = try { ZoneId.systemDefault().rules.getOffset(java.time.Instant.now()).totalSeconds / 3600.0 } catch (e: Throwable) { 0.0 }
        val far = Math.abs(devOff - prefs.lon / 15.0) > 3.0
        return base + if (far) " · بتوقيت جهازك — راجع منطقة الجهاز" else " · بتوقيت جهازك"
    }

    fun fmt(prefs: Prefs, prayer: String, d: Date): String {
        val c = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone(zoneOf(prefs)))
        c.time = d
        c.add(java.util.Calendar.MINUTE, if (prayer == "الشروق") 0 else prefs.offset(prayer))
        // ١ يناير ٢٠٢٧ — ١٢ ساعة بـ«ص»/«م» وبلا صفر في الساعة (قرار Main).
        return U.time12(c.get(java.util.Calendar.HOUR_OF_DAY), c.get(java.util.Calendar.MINUTE))
    }

    fun dateWithOffset(prefs: Prefs, prayer: String, d: Date): Date {
        val c = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone(zoneOf(prefs)))
        c.time = d
        c.add(java.util.Calendar.MINUTE, prefs.offset(prayer))
        return c.time
    }

    fun nextPrayer(prefs: Prefs): Pair<String, Date>? {
        val zone = ZoneId.systemDefault()
        val now = Date()
        for (i in 0..1) {
            val date = LocalDate.now().plusDays(i.toLong())
            for ((name, d) in timesFor(prefs, date)) {
                if (name == "الشروق") continue
                val dd = dateWithOffset(prefs, name, d)
                if (dd.after(now)) return name to dd
            }
        }
        return null
    }
}
