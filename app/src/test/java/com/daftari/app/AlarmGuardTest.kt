package com.daftari.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Intent
import com.daftari.app.data.Prefs
import com.daftari.app.prayer.AdhanReceiver
import com.daftari.app.prayer.AlarmGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config

/**
 * P1 #١٥ — «الأذان ممكن يبقى ميت على تليفونه، بصمت».
 *
 * قبل الإصلاح: ٩ مواضع جدولة، ٦ منهم `catch (e: SecurityException) {}` فاضية. لو الصلاحية
 * مش ممنوحة، المنبّه بيتلغي والمستخدم ما بيعرفش.
 *
 * الاختبار بيثبت التلاتة: دقيق لو مسموح، **تقريبي مش صامت** لو مقفول، والحالة بتتسجّل.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class AlarmGuardTest {

    private fun app() = RuntimeEnvironment.getApplication()
    private fun am() = app().getSystemService(AlarmManager::class.java)
    private fun pi() = PendingIntent.getBroadcast(app(), 7, Intent(app(), AdhanReceiver::class.java), PendingIntent.FLAG_IMMUTABLE)
    private fun at() = System.currentTimeMillis() + 60_000L

    @Test
    fun schedulesExactlyWhenThePermissionIsGranted() {
        val shadow = Shadows.shadowOf(am())
        shadow.setCanScheduleExactAlarms(true)
        Prefs(app()).exactAlarmBlocked = true // قيمة قديمة لازم تتصلح

        assertTrue(AlarmGuard.set(app(), am(), at(), pi(), "اختبار"))
        assertEquals("المنبّه لازم يكون متسجل", 1, shadow.scheduledAlarms.size)
        assertFalse("الصلاحية موجودة، فمفيش تحذير", Prefs(app()).exactAlarmBlocked)
        assertFalse(AlarmGuard.blocked(app()))
    }

    @Test
    fun fallsBackToInexactInsteadOfDroppingTheAlarm() {
        val shadow = Shadows.shadowOf(am())
        shadow.setCanScheduleExactAlarms(false)

        assertTrue("لازم يتحط تقريبي بدل ما يتلغي", AlarmGuard.set(app(), am(), at(), pi(), "اختبار"))
        assertEquals("المنبّه موجود رغم إن الصلاحية مقفولة", 1, shadow.scheduledAlarms.size)
        assertTrue("الحالة لازم تتسجل عشان الشاشة تقول", Prefs(app()).exactAlarmBlocked)
        assertTrue(AlarmGuard.blocked(app()))
    }

    @Test
    fun nullAlarmManagerDoesNotCrash() {
        assertFalse(AlarmGuard.set(app(), null, at(), pi(), "اختبار"))
    }
}
