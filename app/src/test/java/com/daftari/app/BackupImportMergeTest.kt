package com.daftari.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.data.AppDb
import com.daftari.app.data.DayEntry
import com.daftari.app.data.FixedTask
import com.daftari.app.data.Prefs
import com.daftari.app.ui.misc.BackupImport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlinx.coroutines.runBlocking

/**
 * استيراد نسخة احتياطية **بالدمج** مش بالمسح.
 *
 * الباج اللي بيتمنع هنا: `restoreBackup` القديم كان بينادي `wipeDays()` … قبل الحقن،
 * فاستيراد ملف قديم بيمسح كل اللي المستخدم عمله بعده. الاختبارات دي بتشتغل على Room حقيقي
 * في Robolectric، بملف v1 مبني بالكامل من الصفر.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class BackupImportMergeTest {

    private fun ctx(): Context = ApplicationProvider.getApplicationContext()
    private fun dao() = AppDb.get(ctx()).dao()

    /** ملف v1 زي اللي `MoreFragment.buildBackup` كان بيكتبه. */
    private fun legacyFile(): String = """
        {"version":1,
         "days":[{"date":"2026-12-01","intention":"نية الملف","phraseIndex":3,
                  "q1":"أ","q2":"ب","q3":"ج","q4":"د","q5":"ه","q6":"و",
                  "stars":4,"extraHours":"ساعتان","progress":40,"updatedAt":1000}],
         "fixed_tasks":[{"id":7,"title":"عادة من الملف","position":2,"active":true}],
         "fixed_task_state":[{"date":"2026-12-01","taskId":7,"done":true}],
         "prayer_state":[{"date":"2026-12-01","prayer":"الظهر","done":true,"timeText":"12:04"}],
         "hour_tasks":[{"date":"2026-12-01","hour":9,"task":"مهمة الملف","done":false}],
         "khatma":{"sura":3,"ayah":5,"count":12}
        }
    """.trimIndent()

    @Test
    fun importingAnOldFileDoesNotEraseNewerLocalData() = runBlocking {
        val d = dao()
        // بيانات محلية أحدث من الملف
        d.saveDay(DayEntry("2026-12-05", "نية محلية أحدث", 0, "", "", "", "", "", "", 5, "", 90, 9_000L))
        d.saveTask(FixedTask(7L, "عادة محلية أحدث", 1, true, 9_000L))

        val rep = BackupImport.run(ctx(), d, Prefs(ctx()), legacyFile())
        assertTrue("الاستيراد لازم ينجح: ${rep.message}", rep.ok)

        // ١) اليوم المحلي الأحدث فضل زي ما هو
        val local = d.day("2026-12-05")
        assertEquals("نية محلية أحدث", local?.intention)
        assertEquals(90, local?.progress)

        // ٢) واليوم الجديد من الملف دخل
        val imported = d.day("2026-12-01")
        assertEquals("نية الملف", imported?.intention)
        assertEquals(4, imported?.stars)

        // ٣) العادة ٧ موجودة محليًا أحدث → الملف ما غيّرهاش
        val task = d.allTasks().first { it.id == 7L }
        assertEquals("عادة محلية أحدث", task.title)

        // ٤) الجداول التانية اتستوردت
        assertEquals(1, d.prayerStates("2026-12-01").count { it.prayer == "الظهر" && it.done })
        assertEquals(1, d.hourTasks("2026-12-01").count { it.hour == 9 && it.task == "مهمة الملف" })
        assertEquals(1, d.taskStates("2026-12-01").count { it.taskId == 7L && it.done })

        // ٥) timeText مش بيتنقل — ساعة جهاز تاني ومدينة تانية
        assertEquals("", d.prayerStates("2026-12-01").first { it.prayer == "الظهر" }.timeText)
    }

    @Test
    fun importingATwiceIsStable() = runBlocking {
        val d = dao()
        val f = legacyFile()
        val r1 = BackupImport.run(ctx(), d, Prefs(ctx()), f)
        val r2 = BackupImport.run(ctx(), d, Prefs(ctx()), f)
        assertTrue(r1.ok); assertTrue(r2.ok)
        // الاستيراد التاني مش بيضيف سجلات جديدة ولا بيمسح
        assertEquals(0, r2.added)
        assertEquals(0, r2.deleted)
        assertEquals(1, d.allDays().count { it.date == "2026-12-01" })
    }

    @Test
    fun aFileThatIsNotABackupChangesNothing() = runBlocking {
        val d = dao()
        d.saveDay(DayEntry("2026-12-07", "قبل المحاولة", 0, "", "", "", "", "", "", 1, "", 10, 1L))
        val before = d.allDays().size
        val rep = BackupImport.run(ctx(), d, Prefs(ctx()), """{"hello":"world"}""")
        assertTrue("ملف مش نسخة احتياطية لازم يترفض", !rep.ok)
        assertEquals(before, d.allDays().size)
        assertEquals("قبل المحاولة", d.day("2026-12-07")?.intention)
    }
}
