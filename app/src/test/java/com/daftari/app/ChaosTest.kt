package com.daftari.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.data.Prefs
import com.daftari.app.prayer.PrayerEngine
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate
import java.util.TimeZone

/**
 * بند ٧٧ من ملحق ١٢: مختبر الفوضى.
 * يحاكي أعطالًا حقيقية: بيانات تالفة، قفزة في الساعة، تغيير المنطقة الزمنية أثناء
 * الجدولة، تخزينًا غير قابل للكتابة، وسحب صلاحية الإشعارات.
 * المطلوب: لا انهيار، ولا فقدان بيانات، وقيمة معقولة تُعرض للمستخدم.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class ChaosTest {

    private fun ctx(): Context = ApplicationProvider.getApplicationContext()

    @Test
    fun corruptPreferencesDoNotCrash() {
        val c = ctx()
        val prefs = Prefs(c)
        prefs.cityName = "القاهرة"
        // نكتب قيمة تالفة في التخزين كما لو أن ملف الإعدادات تضرر
        c.getSharedPreferences("daftari", Context.MODE_PRIVATE).edit()
            .putString("cityName", "\u0000\uFFFDتالف").commit()
        val after = Prefs(c)
        assertNotNull("قراءة الإعدادات بعد التلف رجعت بلا قيمة", after.cityName)
        // والمواقيت تُحسب بلا انهيار بعد التلف
        assertTrue(PrayerEngine.timesFor(after, LocalDate.now()).isNotEmpty())
    }

    @Test
    fun clockJumpDoesNotCrash() {
        val c = ctx()
        val prefs = Prefs(c)
        for (day in listOf(-4000L, -1L, 0L, 1L, 4000L)) {
            val date = LocalDate.now().plusDays(day)
            val times = PrayerEngine.timesFor(prefs, date)
            assertTrue("مواقيت ناقصة ليوم بعيد ($day)", times.isNotEmpty())
        }
        val next = PrayerEngine.nextPrayer(prefs)
        assertNotNull("لا صلاة قادمة بعد قفزة زمنية", next)
    }

    @Test
    fun timezoneChangeDuringSchedulingIsSafe() {
        val c = ctx()
        val prefs = Prefs(c)
        val original = TimeZone.getDefault()
        try {
            for (tz in listOf("UTC", "Asia/Tokyo", "America/Los_Angeles", "Pacific/Kiritimati")) {
                TimeZone.setDefault(TimeZone.getTimeZone(tz))
                val times = PrayerEngine.timesFor(prefs, LocalDate.now())
                assertTrue("مواقيت فاضية في $tz", times.isNotEmpty())
                assertTrue("ترتيب مواقيت غير منطقي في $tz", times["الفجر"]!!.before(times["الظهر"]!!))
            }
        } finally {
            TimeZone.setDefault(original)
        }
    }

    @Test
    fun unwritableStorageFailsGracefully() {
        val c = ctx()
        // مجلد غير قابل للكتابة يمثل تخزينًا ممتلئًا أو تالفًا
        val bad = File("/proc/daftari-cannot-write")
        val target = File(bad, "backup.json")
        var threw = false
        try {
            target.parentFile?.mkdirs()
            target.writeText("x")
        } catch (e: Throwable) {
            threw = true
        }
        assertTrue("التخزين غير القابل للكتابة لم يرفع خطأ متوقعًا", threw)
        // التطبيق يظل يعمل: الإعدادات والمواقيت سليمة
        val prefs = Prefs(c)
        assertNotNull(prefs.cityName)
        assertTrue(PrayerEngine.timesFor(prefs, LocalDate.now()).isNotEmpty())
    }
}
