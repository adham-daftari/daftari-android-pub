package com.daftari.app

import android.app.AlarmManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.data.Prefs
import com.daftari.app.prayer.AdhanScheduler
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.TimeZone

/**
 * إشعارات أوقات النهي: تُجدول في نواة الأذان، وتحترم المفاتيح وساعات الهدوء،
 * وتصمد أمام تغيير المنطقة الزمنية وقفزة الساعة (بند ٧٧).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class NahyScheduleTest {

    private fun ctx(): Context = ApplicationProvider.getApplicationContext()

    private fun alarms(kind: String): Int {
        val am = ctx().getSystemService(AlarmManager::class.java)
        return Shadows.shadowOf(am).scheduledAlarms.count { it.operation != null && it.type == AlarmManager.RTC_WAKEUP }
    }

    private fun schedule(now: Long): Int {
        val am = ctx().getSystemService(AlarmManager::class.java)
        Shadows.shadowOf(am).scheduledAlarms.clear()
        AdhanScheduler.scheduleNahy(ctx(), Prefs(ctx()), am, now)
        return Shadows.shadowOf(am).scheduledAlarms.size
    }

    private fun startOfToday(): Long {
        val c = java.util.Calendar.getInstance()
        c.set(java.util.Calendar.HOUR_OF_DAY, 0); c.set(java.util.Calendar.MINUTE, 0)
        c.set(java.util.Calendar.SECOND, 0); c.set(java.util.Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    @Test
    fun schedulesThreeWindowsPerDay() {
        val p = Prefs(ctx())
        p.nahyMaster = true; p.nahyFajr = true; p.nahyIstiwa = true; p.nahyAsr = true
        p.quietFrom = 0; p.quietTo = 0
        val n = schedule(startOfToday())
        assertTrue("المتوقع ٩ منبهات (٣ أوقات × ٣ أيام) ووجدت $n", n == 9)
    }

    @Test
    fun respectsPerWindowSwitches() {
        val p = Prefs(ctx())
        p.nahyMaster = true; p.nahyFajr = true; p.nahyIstiwa = false; p.nahyAsr = false
        p.quietFrom = 0; p.quietTo = 0
        val n = schedule(startOfToday())
        assertTrue("إطفاء وقتين لازم يترك ٣ منبهات، وجدت $n", n == 3)
    }

    @Test
    fun masterSwitchStopsEverything() {
        val p = Prefs(ctx())
        p.nahyMaster = false
        val n = schedule(startOfToday())
        assertTrue("المفتاح الرئيسي مطفأ ولازم ما فيش منبهات، وجدت $n", n == 0)
    }

    @Test
    fun quietHoursSuppressNotifications() {
        val p = Prefs(ctx())
        p.nahyMaster = true; p.nahyFajr = true; p.nahyIstiwa = true; p.nahyAsr = true
        p.quietFrom = 0; p.quietTo = 1439   // هدوء طول اليوم
        val n = schedule(startOfToday())
        assertTrue("ساعات الهدوء لازم تمنع كل شيء، وجدت $n", n == 0)
    }

    @Test
    fun timezoneChangeAndClockJumpKeepScheduling() {
        val original = TimeZone.getDefault()
        try {
            val p = Prefs(ctx())
            p.nahyMaster = true; p.nahyFajr = true; p.nahyIstiwa = true; p.nahyAsr = true
            p.quietFrom = 0; p.quietTo = 0
            for (tz in listOf("UTC", "Asia/Tokyo", "America/Los_Angeles")) {
                TimeZone.setDefault(TimeZone.getTimeZone(tz))
                val n = schedule(startOfToday())
                assertTrue("الجدولة انكسرت بعد تغيير المنطقة إلى $tz (منبهات: $n)", n == 9)
            }
            // قفزة ساعة: وقت البداية بعد أسبوع
            val jumped = startOfToday() + 7L * 24 * 3600 * 1000
            val n = schedule(jumped)
            assertTrue("الجدولة انكسرت بعد قفزة الساعة (منبهات: $n)", n == 9)
        } finally {
            TimeZone.setDefault(original)
        }
    }
}
