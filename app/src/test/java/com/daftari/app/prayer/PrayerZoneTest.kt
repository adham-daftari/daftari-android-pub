package com.daftari.app.prayer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.util.Calendar
import java.util.Date
import java.util.TimeZone

/**
 * ٢٨ ديسمبر ٢٠٢٦ — **أوقات الصلاة بتوقيت المدينة، مش UTC** (طلب Main ١:٣٨).
 *
 * العيب المقاس: `PrayerTimes` في adhan 1.2.1 بياخد `TimeZone.getDefault()` لو محدش
 * بعتله منطقة. على إيميولاتور/جهاز على UTC كانت أوقات القاهرة تطلع ١٥:٠٢ بدل ١٧:٠٢،
 * والشاشة تعرضها كأنها محلية. الفرق ساعتين = EET بالظبط.
 *
 * التست ده بيقفل الباب من ناحيتين:
 *  ١) أرقام حقيقية للقاهرة يوم ٢٨ ديسمبر ٢٠٢٦ (المغرب ١٦:٥٥–١٧:١٠ · الفجر ٠٥:١٠–٠٥:٣٠).
 *  ٢) **الاستقلال عن توقيت الجهاز**: نفس الحساب والجهاز على UTC أو على طوكيو لازم يطلع
 *     نفس الساعة المحلية في القاهرة. لو رجع يعتمد على الافتراضي، التست التاني بيقع.
 */
class PrayerZoneTest {

    private val cairoLat = 30.0444
    private val cairoLon = 31.2357
    private val cairo = ZoneId.of("Africa/Cairo")
    private val day = LocalDate.of(2026, 12, 28)

    private fun minutesInZone(d: Date, zone: ZoneId): Int {
        val c = Calendar.getInstance(TimeZone.getTimeZone(zone))
        c.time = d
        return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
    }

    private fun hhmm(m: Int): String = "%02d:%02d".format(m / 60, m % 60)

    private fun times(zone: ZoneId): Map<String, Date> =
        PrayerEngine.timesFor(cairoLat, cairoLon, "EGYPTIAN", "SHAFI", day, zone, "CITY")

    @Test
    fun cairoMaghribAndFajrAreLocalTimes() {
        val t = times(cairo)
        val maghrib = t["المغرب"] ?: error("مفيش «المغرب» في النتيجة — الحساب رجع خريطة ناقصة")
        val fajr = t["الفجر"] ?: error("مفيش «الفجر» في النتيجة — الحساب رجع خريطة ناقصة")

        val m = minutesInZone(maghrib, cairo)
        val f = minutesInZone(fajr, cairo)

        assertTrue(
            "المغرب في القاهرة ٢٨ ديسمبر ٢٠٢٦ لازم يبقى بين 16:55 و17:10 — طلع ${hhmm(m)}. " +
                "لو طلع حوالي 15:00 فالحساب بياخد UTC بدل منطقة المدينة.",
            m in (16 * 60 + 55)..(17 * 60 + 10)
        )
        assertTrue(
            "الفجر في القاهرة ٢٨ ديسمبر ٢٠٢٦ لازم يبقى بين 05:10 و05:30 — طلع ${hhmm(f)}. " +
                "لو طلع حوالي 03:15 فالحساب بياخد UTC بدل منطقة المدينة.",
            f in (5 * 60 + 10)..(5 * 60 + 30)
        )
    }

    @Test
    fun deviceTimezoneDoesNotChangeTheAnswer() {
        val saved = TimeZone.getDefault()
        try {
            val results = listOf("UTC", "Asia/Tokyo", "America/Los_Angeles").map { deviceTz ->
                TimeZone.setDefault(TimeZone.getTimeZone(deviceTz))
                val t = times(cairo)
                minutesInZone(t.getValue("المغرب"), cairo) to minutesInZone(t.getValue("الفجر"), cairo)
            }
            results.zipWithNext().forEach { (a, b) ->
                assertEquals("وقت المغرب اتغيّر مع تغيير توقيت الجهاز: $a مقابل $b", a.first, b.first)
                assertEquals("وقت الفجر اتغيّر مع تغيير توقيت الجهاز: $a مقابل $b", a.second, b.second)
            }
        } finally {
            TimeZone.setDefault(saved)
        }
    }
}
