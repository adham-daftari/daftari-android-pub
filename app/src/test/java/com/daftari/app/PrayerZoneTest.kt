package com.daftari.app

import com.daftari.app.data.Prefs
import com.daftari.app.prayer.PrayerEngine
import java.time.LocalDate
import java.util.TimeZone
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * مواقيت الصلاة تتعرض بتوقيت المدينة، مش بتوقيت الجهاز.
 *
 * العيب اللي على الجهاز: جهاز متأخر ٧ ساعات عن القاهرة كان بيعرض الفجر 22:11 والعشاء 11:20 —
 * مواقيت القاهرة ناقص ٧ ساعات، واحد واحد. السبب إن `Prefs.cityTz` كان افتراضيًا فاضي،
 * فـ`PrayerEngine.zoneOf` كان بيرجع `ZoneId.systemDefault()`، و`fmt` بيصبغ بيه.
 * الاختبار بيثبت الحالتين: أول تشغيل، وإن العرض ما بيتحركش مع توقيت الجهاز.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class PrayerZoneTest {

    private lateinit var saved: TimeZone

    @Before fun rememberDeviceZone() { saved = TimeZone.getDefault() }

    @After fun restoreDeviceZone() { TimeZone.setDefault(saved) }

    @Test
    fun freshInstallUsesTheDefaultCityZone() {
        val app = RuntimeEnvironment.getApplication()
        // جهاز جديد: مفيش مدينة مختارة ومفيش منطقة مخزّنة، والإحداثيات هي إحداثيات القاهرة
        assertEquals("Africa/Cairo", PrayerEngine.zoneOf(Prefs(app)).id)
    }

    @Test
    fun displayDoesNotFollowTheDeviceZone() {
        val app = RuntimeEnvironment.getApplication()
        val p = Prefs(app)
        val fajr = PrayerEngine.timesFor(p, LocalDate.now())["الفجر"] ?: return
        TimeZone.setDefault(TimeZone.getTimeZone("Africa/Cairo"))
        val inCairo = PrayerEngine.fmt(p, "الفجر", fajr)
        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
        val onForeignPhone = PrayerEngine.fmt(p, "الفجر", fajr)
        assertEquals("وقت العرض لازم يتبع مدينة الصلاة مش توقيت الجهاز", inCairo, onForeignPhone)
    }
}
