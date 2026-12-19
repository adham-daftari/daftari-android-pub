package com.daftari.app

import com.daftari.app.prayer.PrayerEngine
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class PrayerEngineTest {
    private val suez = 29.9668 to 32.5498

    @Test fun orderingIsValid() {
        val t = PrayerEngine.timesFor(suez.first, suez.second, "EGYPTIAN", "SHAFI", LocalDate.of(2026, 6, 1))
        val fajr = t["الفجر"]!!; val sunrise = t["الشروق"]!!; val dhuhr = t["الظهر"]!!
        val asr = t["العصر"]!!; val maghrib = t["المغرب"]!!; val isha = t["العشاء"]!!
        assertTrue(fajr.before(sunrise)); assertTrue(sunrise.before(dhuhr))
        assertTrue(dhuhr.before(asr)); assertTrue(asr.before(maghrib)); assertTrue(maghrib.before(isha))
    }
    @Test fun daylightLengthPlausible() {
        val t = PrayerEngine.timesFor(suez.first, suez.second, "EGYPTIAN", "SHAFI", LocalDate.of(2026, 6, 1))
        val hours = (t["المغرب"]!!.time - t["الشروق"]!!.time) / 3600000.0
        assertTrue("نهار يونيو في مصر بين 12 و15 ساعة، وجدنا $hours", hours in 12.0..15.0)
    }
    @Test fun hanafiAsrLaterThanShafi() {
        val d = LocalDate.of(2026, 6, 1)
        val shafi = PrayerEngine.timesFor(suez.first, suez.second, "EGYPTIAN", "SHAFI", d)["العصر"]!!
        val hanafi = PrayerEngine.timesFor(suez.first, suez.second, "EGYPTIAN", "HANAFI", d)["العصر"]!!
        assertTrue(hanafi.after(shafi))
    }
    @Test fun ishaAfterMaghribReasonableGap() {
        val t = PrayerEngine.timesFor(suez.first, suez.second, "EGYPTIAN", "SHAFI", LocalDate.of(2026, 6, 1))
        val gapMin = (t["العشاء"]!!.time - t["المغرب"]!!.time) / 60000.0
        assertTrue("العشاء بعد المغرب بـ ٦٠-١٥٠ دقيقة، وجدنا $gapMin", gapMin in 60.0..150.0)
    }
    @Test fun allMethodsProduceTimes() {
        for (m in PrayerEngine.METHODS.keys) {
            val t = PrayerEngine.timesFor(suez.first, suez.second, m, "SHAFI", LocalDate.of(2026, 12, 8))
            assertEquals(6, t.size)
            assertTrue(t["الفجر"]!!.before(t["العشاء"]!!))
        }
    }
}
