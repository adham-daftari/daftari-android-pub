package com.daftari.app

import com.daftari.app.data.Prefs
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * ITM-0057 — «تصحيح يدوي ليوم الهلال».
 *
 * الفجوة كانت إن التاريخ الهجري محسوب من أم القرى بس، ومفيش طريقة للمستخدم يصحّحه
 * لو أهل بلده بدأوا الشهر يوم قبله أو بعده. الاختبار بيثبت إن التصحيح بيتطبّق فعلًا
 * على اليوم اللي بنحوّله، وإن الإعداد محدود في −٢..+٢، وإن الصفر ما بيغيّرش حاجة.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class HijriOffsetTest {

    private val day = LocalDate.of(2026, 12, 13)

    @After
    fun reset() { U.hijriOffsetDays = 0 }

    @Test
    fun zeroOffsetLeavesTheDateAlone() {
        U.hijriOffsetDays = 0
        val plain = U.hijri(day, false)
        assertTrue("لازم يطلع تاريخ هجري فعلًا: $plain", plain.contains("رجب") && plain.contains("1448"))
    }

    @Test
    fun plusOneShowsTheNextDaysHijriDate() {
        U.hijriOffsetDays = 0
        val tomorrowAtZero = U.hijri(day.plusDays(1), false)
        U.hijriOffsetDays = 1
        assertEquals("+١ يوم = تاريخ بكرة", tomorrowAtZero, U.hijri(day, false))
    }

    @Test
    fun minusTwoShowsTheDateTwoDaysEarlier() {
        U.hijriOffsetDays = 0
        val earlierAtZero = U.hijri(day.minusDays(2), false)
        U.hijriOffsetDays = -2
        assertEquals("−٢ يوم = تاريخ قبلها بيومين", earlierAtZero, U.hijri(day, false))
    }

    @Test
    fun thePreferenceIsClampedToTwoDaysEitherWay() {
        val p = Prefs(RuntimeEnvironment.getApplication())
        p.hijriOffset = 9
        assertEquals(2, p.hijriOffset)
        p.hijriOffset = -9
        assertEquals(-2, p.hijriOffset)
        p.hijriOffset = 0
        assertEquals(0, p.hijriOffset)
    }

    @Test
    fun theOffsetSurvivesAReread() {
        val ctx = RuntimeEnvironment.getApplication()
        Prefs(ctx).hijriOffset = 1
        assertEquals("القيمة محفوظة على الجهاز", 1, Prefs(ctx).hijriOffset)
        Prefs(ctx).hijriOffset = 0
    }
}
