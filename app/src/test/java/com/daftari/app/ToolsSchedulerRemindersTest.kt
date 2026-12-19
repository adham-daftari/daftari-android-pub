package com.daftari.app

import android.app.AlarmManager
import com.daftari.app.blk2.family.FStore
import com.daftari.app.blk2.pray.PStore
import com.daftari.app.tools.T
import com.daftari.app.tools.ToolsScheduler
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config

/**
 * ربط المنبّهات: الدوا (PRAY-12)، سنن الفطرة (PRAY-10)، الرسائل بموعد (FAM-26).
 *
 * قبل الباتش ده، `ToolsScheduler` مكانش بيقرا غير الدفتر والصدقة الخفية والليالي الفاضلة،
 * والثلاث شاشات دول كانوا بيسجّلوا بيانات وما فيش حاجة بتنبه عليها. الاختبار بيثبت إن
 * التنبيه بيتحط على الوقت المحسوب من البيانات نفسها، وإن الصفوف الناقصة بتتخطّى.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ToolsSchedulerRemindersTest {

    @Test
    fun schedulesTheThreeNewKindsOnTheirComputedTimes() {
        val app = RuntimeEnvironment.getApplication()
        val am = app.getSystemService(AlarmManager::class.java)
        val shadow = Shadows.shadowOf(am)
        shadow.setCanScheduleExactAlarms(true)

        val zone = ZoneId.systemDefault()
        val today = LocalDate.now()
        val now = today.atTime(7, 0).atZone(zone).toInstant().toEpochMilli()

        // دوا: واحد بوقت صالح، واحد بلا وقت، واحد وقت متأخر. الناقص بيتخطّى.
        PStore(app).saveList("meds", listOf("دوا الصبح|08:00", "دوا بلا وقت|", "دوا الليل|21:30"))
        // فطرة: مستحق بعد يومين، وواحد بلا تاريخ آخر مرة (بيتخطّى).
        PStore(app).saveList("fitra", listOf("السواك|7|" + today.minusDays(5).toString(), "بلا تاريخ|3|"))
        // رسالة: بعد تلات أيام، وواحدة بلا تاريخ (بتتخطّى).
        FStore(app).saveList("letters", listOf("يوسف|عيد|" + today.plusDays(3).toString() + "|نص الرسالة", "بلا تاريخ|مناسبة||نص"))

        // تنبيهات الأدوات القديمة تتقفل عشان العد يبقى على الجداد بس.
        T.sp(app).edit().putInt("hidden_rem", 0).putBoolean("blessed_alert", false).apply()

        ToolsScheduler.schedule(app, now)

        val times = shadow.scheduledAlarms.map { it.triggerAtTime }
        val expected = listOf(
            "دوا الصبح ٠٨:٠٠" to today.atTime(8, 0).atZone(zone).toInstant().toEpochMilli(),
            "دوا الليل ٢١:٣٠" to today.atTime(21, 30).atZone(zone).toInstant().toEpochMilli(),
            "الفطرة بعد يومين ٩:٠٠" to today.minusDays(5).plusDays(7).atTime(9, 0).atZone(zone).toInstant().toEpochMilli(),
            "الرسالة بعد تلات أيام ٩:٠٠" to today.plusDays(3).atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
        )
        for ((label, at) in expected) {
            assertTrue("مفيش تنبيه على $label ($at) · اللي اتحدد: $times", times.contains(at))
        }
        assertEquals("أربع تنبيهات بس: الصفوف الناقصة ما بتحطّش تنبيه", 4, times.size)
    }

    @Test
    fun clearsTheSlotsWhenTheListsAreEmpty() {
        val app = RuntimeEnvironment.getApplication()
        val am = app.getSystemService(AlarmManager::class.java)
        val shadow = Shadows.shadowOf(am)
        shadow.setCanScheduleExactAlarms(true)
        T.sp(app).edit().putInt("hidden_rem", 0).putBoolean("blessed_alert", false).apply()

        PStore(app).saveList("meds", listOf("دوا|08:00"))
        val today = LocalDate.now()
        val now = today.atTime(7, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        ToolsScheduler.schedule(app, now)
        assertEquals(1, shadow.scheduledAlarms.size)

        // المستخدم مسح الدوا: إعادة الجدولة لازم تشيل التنبيه القديم.
        PStore(app).saveList("meds", emptyList())
        ToolsScheduler.schedule(app, now)
        assertEquals("التنبيه القديم لازم يتشال", 0, shadow.scheduledAlarms.size)
    }
}
