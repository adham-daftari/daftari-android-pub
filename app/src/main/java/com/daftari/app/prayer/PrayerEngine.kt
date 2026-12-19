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
     * قواعد العرض العالي. **الافتراضي بقى «سُبع الليل»** —
     * قرار مؤقت قابل للرجوع (17 ديسمبر 2026): «أقرب الأيام» بتختار يوم مرجعي
     * قريب من الحد فبتدي فجر قبل نص الليل وعشاء بعده، والهامش الصفري غير مستقر عدديًا.
     * المالك هيقرر النهائي بعد ما يشوف الأرقام.
     */
    val HIGH_LAT = linkedMapOf(
        "SEVENTH" to "سُبع الليل",
        "AQRAB" to "أقرب الأيام",
        "MIDDLE" to "نصف الليل"
    )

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

    private fun rawTimes(lat: Double, lon: Double, method: String, madhhab: String, date: LocalDate, rule: String): PrayerTimes {
        val dc = DateComponents(date.year, date.monthValue, date.dayOfMonth)
        return PrayerTimes(Coordinates(lat, lon), dc, baseParams(method, madhhab, rule))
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
    fun timesFor(lat: Double, lon: Double, method: String, madhhab: String, date: LocalDate, zone: ZoneId = ZoneId.systemDefault(), rule: String = "SEVENTH"): Map<String, Date> {
        // الأساس دايمًا بقاعدة «نصف الليل»: لو الزاوية اتحققت، المكتبة بترجّع وقت الزاوية الصافي
        // (اتأكد بالتجربة: القاهرة 21 يونيو = 04:18 / 21:30). قاعدة العرض العالي بتتطبّق **بعد كده**
        // وبس لما الزاوية ماتكونش اتحققت — عشان القاهرة ماتتغيرش لما نغير القاعدة.
        val pt = rawTimes(lat, lon, method, madhhab, date, "MIDDLE")
        var fajr = pt.fajr
        var isha = pt.isha
        if (!angleReached(lat, lon, method, madhhab, date)) {
            val sunrise = pt.sunrise
            val maghrib = pt.maghrib
            val prevMaghrib = rawTimes(lat, lon, method, madhhab, date.minusDays(1), "MIDDLE").maghrib
            val nextSunrise = rawTimes(lat, lon, method, madhhab, date.plusDays(1), "MIDDLE").sunrise
            val nightF = if (sunrise != null && prevMaghrib != null) sunrise.time - prevMaghrib.time else 0L
            val nightI = if (maghrib != null && nextSunrise != null) nextSunrise.time - maghrib.time else 0L
            when (rule) {
                "MIDDLE" -> if (sunrise != null && maghrib != null && nightF > 0 && nightI > 0) {
                    fajr = Date(sunrise.time - nightF / 2)
                    isha = Date(maghrib.time + nightI / 2)
                }
                "AQRAB" -> {
                    val ref = nearestReachedDay(lat, lon, method, madhhab, date)
                    if (ref != null && sunrise != null && maghrib != null) {
                        val r = rawTimes(lat, lon, method, madhhab, ref, "MIDDLE")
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
        return if (v.isNullOrBlank() || !HIGH_LAT.containsKey(v)) "SEVENTH" else v
    }

    fun setRule(prefs: Prefs, code: String) {
        if (HIGH_LAT.containsKey(code)) prefs.putS("highLatRule", code)
    }

    /**
     * السطر اللي بيتعرض على شاشة المواقيت — **فاضي** لو مفيش قاعدة شغّالة.
     * الصياغة معتمدة من مالك المشروع (١٧ ديسمبر ٢٠٢٦): اسم القاعدة بلغة الناس، وسبب قصير،
     * والتنبيه إن الهيئات بتختلف — من غير شرح الميكانيزم ولا وعد بإعداد مش موجود.
     */
    fun ruleLine(prefs: Prefs, date: LocalDate): String {
        if (angleReached(prefs.lat, prefs.lon, prefs.method, prefs.madhhab, date)) return ""
        return "الفجر والعشاء بقاعدة «" + highLatLabel(ruleOf(prefs)) + "» — الشمس النهارده مش بتوصل زاوية الفجر هنا. الهيئات بتختلف في القاعدة دي."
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
        return U.digits(String.format(java.util.Locale.ROOT, "%02d:%02d", c.get(java.util.Calendar.HOUR_OF_DAY), c.get(java.util.Calendar.MINUTE)), prefs.arabicDigits)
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
