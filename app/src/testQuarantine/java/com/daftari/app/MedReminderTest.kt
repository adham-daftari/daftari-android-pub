package com.daftari.app

import android.app.AlarmManager
import com.daftari.app.blk2.pray.PStore
import com.daftari.app.prayer.AdhanScheduler
import com.daftari.app.prayer.AlarmGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config

/**
 * P12 — «تذكير الدواء».
 *
 * العيب القديم: الدوا كان بيتخزّن نص `name|time` بلا هوية، فمفيش `PendingIntent` يتلغي،
 * وجرعتين بنفس الاسم والوقت كانوا هيتلخبطوا في نفس رقم الطلب.
 *
 * الاختبار بيثبت التلاتة: الترحيل بيحفظ كل صف وبهوية ثابتة · الهوية الجديدة مش من النص ·
 * والجدولة بتفضل تحصل لو الصلاحية مقفولة (تقريبي، مش صامت).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class MedReminderTest {

    private fun app() = RuntimeEnvironment.getApplication()
    private fun am() = app().getSystemService(AlarmManager::class.java)

    @Test
    fun migratesLegacyRowsWithoutLosingAnyAndKeepsIdsStable() {
        PStore(app()).saveList("meds", listOf("أسبرين|08:30", "فيتامين د", "ميتفورمين|21:00"))
        val first = AdhanScheduler.meds(app())
        assertEquals(3, first.size)
        assertEquals("أسبرين", first[0].name)
        assertEquals("08:30", first[0].time)
        assertEquals("", first[1].time)
        assertTrue(first.all { it.id.isNotBlank() })
        // القراءة التانية لازم ترجّع نفس الهويات — مفيش هوية جديدة كل مرة.
        val second = AdhanScheduler.meds(app())
        assertEquals(first.map { it.id }, second.map { it.id })
    }

    @Test
    fun twoDosesWithTheSameNameAndTimeGetDifferentIds() {
        assertNotEquals(AdhanScheduler.newMedId(), AdhanScheduler.newMedId())
    }

    @Test
    fun schedulesEvenWhenExactAlarmsAreBlocked() {
        Shadows.shadowOf(am()).setCanScheduleExactAlarms(false)
        val nextHour = java.time.LocalTime.now().plusHours(1)
        val t = String.format(java.util.Locale.ROOT, "%02d:%02d", nextHour.hour, nextHour.minute)
        AdhanScheduler.saveMeds(app(), listOf(AdhanScheduler.MedRow(AdhanScheduler.newMedId(), "أسبرين", t)))
        AdhanScheduler.scheduleMeds(app(), am())
        assertTrue(AlarmGuard.blocked(app()))
        // المنبّه موجود رغم إن الصلاحية مقفولة: تقريبي، مش ملغي.
        assertTrue(Shadows.shadowOf(am()).scheduledAlarms.isNotEmpty() ||
            Shadows.shadowOf(am()).peekNextScheduledAlarm() != null)
    }

    @Test
    fun cancelOfAnUnknownDoseCreatesNothing() {
        Shadows.shadowOf(am()).setCanScheduleExactAlarms(true)
        AdhanScheduler.cancelMed(app(), "m-does-not-exist")
        assertTrue(Shadows.shadowOf(am()).scheduledAlarms.isEmpty())
    }
}
