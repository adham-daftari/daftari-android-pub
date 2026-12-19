package com.daftari.app

import com.daftari.app.prayer.PrayerEngine
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.util.Calendar
import java.util.Date
import java.util.TimeZone

/**
 * محرك المواقيت: حساب فلكي حقيقي (الانحراف الشمسي ومعادلة الزمن) لا استقراء ولا فرق ثابت.
 *
 * القيم المرجعية محسوبة بـ NOAA/Spencer على 30.0444N 31.2357E بتوقيت UTC+2،
 * والتنفيذ المستقل طابق مكتبة الحساب في كل الأوقات في حدود دقيقة.
 *
 * تحذير لمن يقرأ بعدنا (ده سبب لبس حصل مرة):
 * الطريقة تغيّر **الفجر والعشاء فقط**. الشروق والظهر والعصر والمغرب لا علاقة لهم بزاوية الطريقة
 * إطلاقًا، فبيطلعوا نفس الأرقام في كل الطرق.
 * - زاوية الفجر 19.5 (الهيئة المصرية) تقدّم الفجر عن 18 (رابطة العالم الإسلامي) بنحو 7 دقائق.
 * - زاوية العشاء 17.5 (الهيئة المصرية) تأخّر العشاء عن 17 (رابطة العالم الإسلامي) بنحو 2–3 دقائق.
 * حصل إن أرقامًا محسوبة على 18/17 اتقرأت مع نص بيقول إن الافتراضي 19.5/17.5 فظهرت كأنها غلط.
 * الرقمان صحيحان، كلٌّ على طريقته، وما ينفعش يتحطوا في اختبار واحد.
 *
 * التسامح: دقيقة واحدة. أي فرق أكبر يفشل الاختبار.
 */
class PrayerEngineAstroTest {

    private val cairo = ZoneId.of("Africa/Cairo")
    private val lat = 30.0444
    private val lon = 31.2357
    private val tol = 1

    // منطقة الجهاز بعيدة عن كل وجهة في الاختبارات (نيويورك، −5). لو المحرك اشتق يوم الحساب
    // من لحظة في منطقة الجهاز، وجهة زي طهران (+3:30) تبقى فرقها 8 ساعات ونص والغلط يبان.
    // الرجوع في @After مضمون حتى لو الاختبار وقع، فما يتسممش باقي السويت.
    private lateinit var deviceZoneBefore: TimeZone

    @Before fun moveDeviceZoneFarAway() {
        deviceZoneBefore = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
    }

    @After fun restoreDeviceZone() {
        TimeZone.setDefault(deviceZoneBefore)
    }

    private val egyptian = "EGYPTIAN"          // فجر 19.5 / عشاء 17.5 — الافتراضي
    private val mwl = "MUSLIM_WORLD_LEAGUE"    // فجر 18 / عشاء 17
    private val qura = "UMM_AL_QURA"           // فجر 18.5 / عشاء مغرب + 90 دقيقة

    private fun minutesOfDay(d: Date, zone: ZoneId): Int {
        val c = Calendar.getInstance(TimeZone.getTimeZone(zone))
        c.time = d
        return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
    }

    private fun hhmm(mins: Int): String = String.format(java.util.Locale.ROOT, "%02d:%02d", mins / 60, mins % 60)

    /** يقارن وقتًا واحدًا بقيمة مرجعية بدقة دقيقة. */
    private fun expect(label: String, map: Map<String, Date>, zone: ZoneId, prayer: String, expected: String) {
        val exp = expected.substring(0, 2).toInt() * 60 + expected.substring(3).toInt()
        val actual = minutesOfDay(map[prayer] ?: error("$label: المحرك مرجّعش وقت $prayer"), zone)
        val diff = actual - exp
        assertTrue(
            "$label $prayer: متوقع $expected وطلع ${hhmm(actual)} (فرق $diff دقيقة)",
            Math.abs(diff) <= tol
        )
    }

    private fun times(date: LocalDate, method: String, madhhab: String = "SHAFI", zone: ZoneId = cairo) =
        PrayerEngine.timesFor(lat, lon, method, madhhab, date, zone)

    // ---------- 1) الهيئة المصرية: الافتراضي ----------
    @Test fun egyptianCairoDecember() {
        val rows = listOf(
            LocalDate.of(2026, 12, 1) to ("05:02" to "18:17"),
            LocalDate.of(2026, 12, 12) to ("05:09" to "18:19"),
            LocalDate.of(2026, 12, 31) to ("05:18" to "18:28")
        )
        for ((date, expected) in rows) {
            val t = times(date, egyptian)
            expect("$date الهيئة المصرية", t, cairo, "الفجر", expected.first)
            expect("$date الهيئة المصرية", t, cairo, "العشاء", expected.second)
        }
    }

    // ---------- 2) رابطة العالم الإسلامي: نفس اليوم بأرقام مختلفة في الفجر والعشاء فقط ----------
    @Test fun muslimWorldLeagueCairoDecember() {
        val rows = listOf(
            LocalDate.of(2026, 12, 1) to ("05:09" to "18:15"),
            LocalDate.of(2026, 12, 12) to ("05:16" to "18:17"),
            LocalDate.of(2026, 12, 31) to ("05:25" to "18:25")
        )
        for ((date, expected) in rows) {
            val t = times(date, mwl)
            expect("$date رابطة العالم الإسلامي", t, cairo, "الفجر", expected.first)
            expect("$date رابطة العالم الإسلامي", t, cairo, "العشاء", expected.second)
        }
    }

    // ---------- 3) الأوقات المشتركة: لا تتغير بالطريقة ----------
    @Test fun sharedTimesAreMethodIndependent() {
        val shared = mapOf(
            LocalDate.of(2026, 12, 1) to mapOf("الشروق" to "06:33", "الظهر" to "11:44", "العصر" to "14:36", "المغرب" to "16:55"),
            LocalDate.of(2026, 12, 12) to mapOf("الشروق" to "06:41", "الظهر" to "11:49", "العصر" to "14:37", "المغرب" to "16:56"),
            LocalDate.of(2026, 12, 31) to mapOf("الشروق" to "06:51", "الظهر" to "11:58", "العصر" to "14:47", "المغرب" to "17:05")
        )
        for ((date, expected) in shared) {
            for (method in listOf(egyptian, mwl, qura)) {
                val t = times(date, method)
                for ((prayer, value) in expected) expect("$date $method", t, cairo, prayer, value)
            }
        }
    }

    // ---------- 4) أم القرى: العشاء = المغرب + 90 دقيقة ----------
    @Test fun ummAlQuraIshaIsNinetyMinutesAfterMaghrib() {
        for (date in listOf(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 12), LocalDate.of(2026, 12, 31))) {
            val t = times(date, qura)
            val diff = (t["العشاء"]!!.time - t["المغرب"]!!.time) / 60000
            assertTrue("$date أم القرى: العشاء بعد المغرب بـ $diff دقيقة بدل 90", diff == 90L)
        }
    }

    // ---------- 5) العصر: الجمهور افتراضي، والحنفي خيار ----------
    @Test fun asrMadhabChangesAsrOnly() {
        val date = LocalDate.of(2026, 12, 1)
        val shafi = times(date, egyptian, "SHAFI")
        val hanafi = times(date, egyptian, "HANAFI")
        expect("$date الجمهور", shafi, cairo, "العصر", "14:36")
        expect("$date الحنفي", hanafi, cairo, "العصر", "15:18")
        assertTrue(
            "الحنفي لازم يكون بعد الجمهور",
            minutesOfDay(hanafi["العصر"]!!, cairo) > minutesOfDay(shafi["العصر"]!!, cairo)
        )
        // المذهب لا يغيّر غير العصر. المقارنة بالدقيقة لا بالملي ثانية:
        // المكتبة ترجّع فروقًا أجزاء من الألف من الثانية بين نداءين (1 مللي ثانية مقاسة) وده مش تغيير وقت.
        for (p in listOf("الفجر", "الشروق", "الظهر", "المغرب", "العشاء")) {
            val d = minutesOfDay(shafi[p]!!, cairo) - minutesOfDay(hanafi[p]!!, cairo)
            assertTrue("$p اتغير مع المذهب بفرق $d دقيقة", Math.abs(d) <= tol)
        }
    }

    // ---------- 6) الاتجاه: كل الأوقات تتأخر من أول ديسمبر لآخره ----------
    @Test fun timesMoveForwardThroughDecember() {
        val first = times(LocalDate.of(2026, 12, 1), egyptian)
        val last = times(LocalDate.of(2026, 12, 31), egyptian)
        for (p in PrayerEngine.PRAYERS) {
            val a = minutesOfDay(first[p]!!, cairo)
            val b = minutesOfDay(last[p]!!, cairo)
            assertTrue("$p: ${hhmm(a)} ← ${hhmm(b)} — لازم يتأخر مش يتقدّم", b > a)
        }
        // وفي النص كذلك: 12 ديسمبر بين الاتنين
        val mid = times(LocalDate.of(2026, 12, 12), egyptian)
        for (p in PrayerEngine.PRAYERS) {
            val a = minutesOfDay(first[p]!!, cairo)
            val m = minutesOfDay(mid[p]!!, cairo)
            val b = minutesOfDay(last[p]!!, cairo)
            assertTrue("$p: الترتيب مقلوب (${hhmm(a)} / ${hhmm(m)} / ${hhmm(b)})", a < m && m < b)
        }
    }

    // ---------- 7) مدينة تانية: الإحداثيات بتأثر فعلًا ----------
    @Test fun otherCitiesFollowTheirCoordinates() {
        val date = LocalDate.of(2026, 12, 1)
        val cairoTimes = times(date, egyptian)
        val londonZone = ZoneId.of("Europe/London")
        val london = PrayerEngine.timesFor(51.5074, -0.1278, mwl, "SHAFI", date, londonZone)
        val meccaZone = ZoneId.of("Asia/Riyadh")
        val mecca = PrayerEngine.timesFor(21.4225, 39.8262, qura, "SHAFI", date, meccaZone)

        val cairoDhuhr = cairoTimes["الظهر"]!!.time
        val londonDhuhr = london["الظهر"]!!.time
        val meccaDhuhr = mecca["الظهر"]!!.time
        assertTrue("لندن لازم تفرق عن القاهرة بأكثر من ساعة", Math.abs(londonDhuhr - cairoDhuhr) > 60L * 60000)
        assertTrue("مكة ولندن ما ينفعش يطلعوا نفس الوقت", Math.abs(meccaDhuhr - londonDhuhr) > 60L * 60000)
        // الظهر بيقع حول الظهر الشمسي في كل مدينة بتوقيتها هي (مكة خط 39.83 ← حوالي 12:24 بتوقيت الرياض).
        for ((label, instant, zone) in listOf(
            Triple("القاهرة", cairoDhuhr, cairo),
            Triple("مكة", meccaDhuhr, meccaZone),
            Triple("لندن", londonDhuhr, londonZone)
        )) {
            val m = minutesOfDay(Date(instant), zone)
            assertTrue("ظهر $label بتوقيتها = ${hhmm(m)} — مش حول الظهر الشمسي", m in (11 * 60 + 30)..(12 * 60 + 40))
        }

        // الشروق كذلك يتأثر بالإحداثيات (لندن في ديسمبر شروقها متأخر جدًا)
        assertTrue(
            "شروق لندن لازم يتأخر عن شروق القاهرة بأكثر من ساعة",
            london["الشروق"]!!.time - cairoTimes["الشروق"]!!.time > 60L * 60000
        )
    }

    // ---------- 8) منطقة الوجهة: اليوم والساعة الاتنين ----------
    /**
     * المكتبة بترجّع الـDate بمنطقة الجهاز، فالوجهة اللي فرقها ساعة ونص كانت تطلع:
     * يوم غلط (لأن اليوم كان بيتاخد من لحظة منتصف الليل في منطقة الجهاز) وساعة منزاحة
     * بفرق المنطقتين. الاختبار ده بيقيس الاتنين على طهران (+3:30، خط طول 51.389).
     */
    @Test fun destinationZoneDecidesTheDayAndTheClock() {
        val date = LocalDate.of(2026, 12, 1)
        val tehran = ZoneId.of("Asia/Tehran")
        val t = PrayerEngine.timesFor(35.6892, 51.3890, mwl, "SHAFI", date, tehran)
        for (p in PrayerEngine.PRAYERS) {
            val day = java.time.Instant.ofEpochMilli(t[p]!!.time).atZone(tehran).toLocalDate()
            assertTrue("$p اتحسب على يوم $day بدل $date", day == date)
        }
        val dhuhr = minutesOfDay(t["الظهر"]!!, tehran)
        assertTrue(
            "ظهر طهران بتوقيت طهران = ${hhmm(dhuhr)} — لازم حوالي 11:58 مش منزاح بفرق المنطقة",
            dhuhr in (11 * 60 + 45)..(12 * 60 + 15)
        )
        // شبكة الأمان: القاهرة ما اتغيّرتش بعد التعديل
        val c = times(date, egyptian)
        expect("$date القاهرة بعد تعديل المنطقة", c, cairo, "الظهر", "11:44")
        expect("$date القاهرة بعد تعديل المنطقة", c, cairo, "المغرب", "16:55")
        expect("$date القاهرة بعد تعديل المنطقة", c, cairo, "الفجر", "05:02")
    }
}
