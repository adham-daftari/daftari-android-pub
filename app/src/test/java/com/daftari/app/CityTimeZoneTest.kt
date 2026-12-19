package com.daftari.app

import com.daftari.app.prayer.PrayerEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** منطقة زمنية للمدينة: الوقت المعروض يتبع منطقة المدينة المختارة، والفرق بين منطقتين هو فرق التوقيت فعلًا. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class CityTimeZoneTest {
    private val day = LocalDate.of(2026, 1, 15) // يناير: لا توقيت صيفي في القاهرة ولا الرياض

    @Test fun cityZoneChangesDisplayedClock() {
        val ctx = RuntimeEnvironment.getApplication()
        val p = com.daftari.app.data.Prefs(ctx)
        p.lat = 30.0444; p.lon = 31.2357; p.method = "EGYPTIAN"; p.madhhab = "SHAFI"

        p.cityTz = ""
        val cairoTz = ZoneId.systemDefault()
        val a = PrayerEngine.fmt(p, "الظهر", PrayerEngine.timesFor(p, day)["الظهر"]!!)

        p.cityTz = "Asia/Riyadh"
        val b = PrayerEngine.fmt(p, "الظهر", PrayerEngine.timesFor(p, day)["الظهر"]!!)

        // الرياض متقدمة عن القاهرة بساعة في يناير: نفس اللحظة تُعرض بساعة مختلفة
        val diff = java.time.Duration.between(
            ZonedDateTime.of(day, java.time.LocalTime.parse(a), cairoTz),
            ZonedDateTime.of(day, java.time.LocalTime.parse(b), ZoneId.of("Asia/Riyadh"))
        )
        assertEquals("فرق العرض لازم يساوي فرق المنطقتين", 0L, diff.toMinutes())
        assertNotEquals("العرض ما اتغيّرش مع تغيير المنطقة", a, b)
    }

    @Test fun brokenZoneFallsBackToDevice() {
        val ctx = RuntimeEnvironment.getApplication()
        val p = com.daftari.app.data.Prefs(ctx)
        p.cityTz = "Not/AZone"
        assertEquals(ZoneId.systemDefault(), PrayerEngine.zoneOf(p))
        p.cityTz = "Africa/Cairo"
        assertEquals(ZoneId.of("Africa/Cairo"), PrayerEngine.zoneOf(p))
    }
}
