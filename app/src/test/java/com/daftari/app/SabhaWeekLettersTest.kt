package com.daftari.app

import com.daftari.app.data.SabhaLog
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import androidx.test.core.app.ApplicationProvider
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * ٢٤ ديسمبر ٢٠٢٦ — **العقد اتغيّر بقرار صاحب التطبيق، والاختبار لسه بيحرسه:** الشريط بقى
 * بيعرض **اسم اليوم** («سبت» · «خميس») بدل الحرف الواحد، لأن صاحب التطبيق وقف عند الشريط
 * ومقدرش يقراه (`f4017e4`). الحروف («س ح ن ث ر خ ج») مكانتش مقروءة.
 * **اللي مبيتغيّرش:** الغرض — الخريطة يوم↔خانة. الاختبار ده لسه بيثبّت السبعة كلهم بالترتيب،
 * فأي إزاحة يوم بترجّعه أحمر زي الأول.
 *
 * ٢٣ ديسمبر ٢٠٢٦ — **حرف اليوم في شريط السبحة كان بيشاور على اليوم اللي قبله.**
 * `DayOfWeek.value` بيبدأ من الاثنين = ١ … الأحد = ٧، والكود كان بيعمل `value % 7` على
 * مصفوفة ترتيبها السبت→الجمعة. النتيجة: السبت «ج»، الأحد «س»، الاثنين «ح»… إزاحة يوم
 * كامل على شاشة بتعدّ عبادة. التست ده بيثبّت الخريطة كلها، مش يوم واحد.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class SabhaWeekLettersTest {

    private val expected = mapOf(
        DayOfWeek.SATURDAY to "سبت",
        DayOfWeek.SUNDAY to "أحد",
        DayOfWeek.MONDAY to "اثنين",
        DayOfWeek.TUESDAY to "ثلاثاء",
        DayOfWeek.WEDNESDAY to "أربعاء",
        DayOfWeek.THURSDAY to "خميس",
        DayOfWeek.FRIDAY to "جمعة",
    )

    private fun log() = SabhaLog(ApplicationProvider.getApplicationContext())

    @Test fun todayLetterMatchesTheRealWeekday() {
        val week = log().week()
        assertEquals("أسبوع السبحة لازم ٧ أيام", 7, week.size)
        val today = LocalDate.now()
        val last = week.last()
        val want = expected[today.dayOfWeek]
        assertEquals(
            "اسم النهاردة (${today.dayOfWeek}) لازم يكون «$want» — طلع «${last.first}»",
            want, last.first
        )
    }

    @Test fun allSevenLettersFollowTheWeekOrder() {
        val week = log().week()
        val today = LocalDate.now()
        for ((i, cell) in week.withIndex()) {
            val d = today.minusDays((6 - i).toLong())
            assertEquals(
                "اليوم $d (${d.dayOfWeek})",
                expected[d.dayOfWeek], cell.first
            )
        }
    }
}
