package com.daftari.app

import com.daftari.app.prayer.PrayerEngine
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.TimeZone

/** مصفوفة الحواف الجغرافية والزمنية (v12-13): مناطق كسور الساعة، خط التاريخ، +١٤، التوقيت الصيفي، والقطب */
class EdgeMatrixTest {
    private val old = TimeZone.getDefault()
    @After fun restore() { TimeZone.setDefault(old) }

    private fun ordered(name: String, lat: Double, lon: Double, tz: String, date: LocalDate) {
        TimeZone.setDefault(TimeZone.getTimeZone(tz))
        val t = PrayerEngine.timesFor(lat, lon, "EGYPTIAN", "SHAFI", date)
        val fajr = t["الفجر"]!!.time; val sun = t["الشروق"]!!.time; val dhuhr = t["الظهر"]!!.time
        val asr = t["العصر"]!!.time; val mag = t["المغرب"]!!.time; val isha = t["العشاء"]!!.time
        assertTrue("$name: فجر<شروق", fajr < sun)
        assertTrue("$name: شروق<ظهر", sun < dhuhr)
        assertTrue("$name: ظهر<عصر", dhuhr < asr)
        assertTrue("$name: عصر<مغرب", asr < mag)
        assertTrue("$name: مغرب<عشاء", mag < isha)
    }

    @Test fun nepal545() = ordered("نيبال", 27.7, 85.3, "Asia/Kathmandu", LocalDate.of(2026, 3, 15))
    @Test fun chatham() = ordered("تشاتام", -43.95, -176.55, "Pacific/Chatham", LocalDate.of(2026, 1, 15))
    @Test fun lordHowe() = ordered("لورد هاو", -31.55, 159.08, "Australia/Lord_Howe", LocalDate.of(2026, 1, 15))
    @Test fun kiritimati14() = ordered("كيريتيماتي", 1.87, -157.4, "Pacific/Kiritimati", LocalDate.of(2026, 6, 15))
    @Test fun dateLine() = ordered("خط التاريخ", -14.3, -170.7, "Pacific/Pago_Pago", LocalDate.of(2026, 9, 15))
    @Test fun dstMidnight() = ordered("القاهرة DST", 30.04, 31.23, "Africa/Cairo", LocalDate.of(2026, 4, 24))
    @Test fun tehran() = ordered("طهران", 35.7, 51.4, "Asia/Tehran", LocalDate.of(2026, 3, 21))

    @Test fun polarSummerNoCrash() {
        TimeZone.setDefault(TimeZone.getTimeZone("Arctic/Longyearbyen"))
        val t = PrayerEngine.timesFor(78.2, 15.6, "EGYPTIAN", "SHAFI", LocalDate.of(2026, 6, 21))
        // القطب: لا انهيار، والقيم غير سالبة الزمن
        t.forEach { (k, v) -> assertTrue("$k سالب", v.time > 0) }
    }
    @Test fun polarWinterNoCrash() {
        TimeZone.setDefault(TimeZone.getTimeZone("Arctic/Longyearbyen"))
        val t = PrayerEngine.timesFor(78.2, 15.6, "EGYPTIAN", "SHAFI", LocalDate.of(2026, 12, 21))
        t.forEach { (k, v) -> assertTrue("$k سالب", v.time > 0) }
    }
    @Test fun anchorageHighLat() = ordered("أنكوريج", 61.2, -149.9, "America/Anchorage", LocalDate.of(2026, 3, 15))
}
