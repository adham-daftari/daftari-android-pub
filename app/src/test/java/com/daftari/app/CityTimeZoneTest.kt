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
        val a = PrayerEngine.fmt(p, "الظهر", PrayerEngine.timesFor(p, day)["الظهر"]!!)

        p.cityTz = "Asia/Riyadh"
        val b = PrayerEngine.fmt(p, "الظهر", PrayerEngine.timesFor(p, day)["الظهر"]!!)

        // نفس اللحظة تُعرض بساعة مختلفة لما المدينة تتغيّر — والفرق هو فرق المنطقتين.
        // النص المعروض «h:mm ص/م» (U.time12) مش ISO، فبنقراه بالشكل اللى بنكتبه بيه
        // بدل LocalTime.parse — قراءة الشكل الغلط كانت بتكسر التست بلا عيب في الشاشة.
        // الفرق المتوقع = فرق إزاحة المنطقة المختارة عن منطقة الجهاز **وقت الاختبار**،
        // مش ٦٠ ثابتة: منطقة الجهاز في Robolectric هي UTC مش القاهرة، فالثابت ٦٠
        // طلع ١٨٠ على الـCI. الرقم بيتحسب من المنطقتين نفسهم.
        val inst = day.atStartOfDay(java.time.ZoneOffset.UTC).toInstant()
        val expected = ((ZoneId.of("Asia/Riyadh").rules.getOffset(inst).totalSeconds
            - ZoneId.systemDefault().rules.getOffset(inst).totalSeconds) / 60 % 1440 + 1440) % 1440
        val diffMin = ((minutesOf(b) - minutesOf(a)) % 1440 + 1440) % 1440
        assertEquals("فرق العرض لازم يساوي فرق المنطقتين", expected, diffMin)
        assertNotEquals("العرض ما اتغيّرش مع تغيير المنطقة", a, b)
    }

    /** دقايق اليوم من نص «h:mm ص/م» زى ما U.time12 بيكتبه بالحرف. */
    private fun minutesOf(shown: String): Int {
        val parts = shown.trim().split(" ")
        val hm = parts[0].split(":")
        var h = hm[0].toInt() % 12
        if (parts[1] == "م") h += 12
        return h * 60 + hm[1].toInt()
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
