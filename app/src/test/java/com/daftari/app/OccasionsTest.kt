package com.daftari.app

import com.daftari.app.data.Occasions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * ITM-0212 — مناسبات شخصية بالتاريخ الهجري.
 *
 * الشاشة كانت فيها مناسبات ثابتة في الكود ومفيش مكان لتاريخ المستخدم. الاختبار
 * بيثبت إن المناسبة بتتحفظ، وبتتحوّل لتاريخ ميلادي صح، وبتتكرر كل سنة، وإن الإدخال
 * الغلط بيترفض بدل ما يتسجل.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class OccasionsTest {

    private fun ctx() = RuntimeEnvironment.getApplication()

    @Test
    fun addListRemoveRoundTrip() {
        val c = ctx()
        Occasions.list(c).forEach { Occasions.remove(c, it.id) }
        val o = Occasions.add(c, "ميلاد ابني", 12, 3)
        assertNotNull(o)
        assertEquals(1, Occasions.list(c).size)
        assertEquals("ميلاد ابني", Occasions.list(c).first().name)
        Occasions.remove(c, o!!.id)
        assertTrue(Occasions.list(c).isEmpty())
    }

    @Test
    fun badInputIsRejectedNotStored() {
        val c = ctx()
        Occasions.list(c).forEach { Occasions.remove(c, it.id) }
        assertNull("اسم فاضي", Occasions.add(c, "   ", 5, 5))
        assertNull("يوم صفر", Occasions.add(c, "س", 0, 5))
        assertNull("يوم ٣١", Occasions.add(c, "س", 31, 5))
        assertNull("شهر ١٣", Occasions.add(c, "س", 5, 13))
        assertTrue("مفيش حاجة اتسجلت", Occasions.list(c).isEmpty())
    }

    @Test
    fun theNextOccurrenceIsARealHijriDate() {
        val o = Occasions.Occasion("x", "عيد", 1, 10)
        val from = LocalDate.of(2026, 12, 14)
        val next = Occasions.nextDate(o, from)
        assertNotNull("لازم يلاقي موعد جاي", next)
        assertTrue("مش قبل النهارده", !next!!.isBefore(from))
        val f = U.hijriFields(next)
        assertEquals("شهر ١٠", 10, f.second)
        assertEquals("يوم ١", 1, f.third)
        assertTrue("خلال سنة هجرية", next.isBefore(from.plusDays(400)))
    }

    @Test
    fun daysUntilIsNeverNegative() {
        val o = Occasions.Occasion("x", "مناسبة", 15, 8)
        val from = LocalDate.of(2026, 12, 14)
        val d = Occasions.daysUntil(o, from)
        assertNotNull(d)
        assertTrue("مش سالب: $d", d!! >= 0)
    }

    @Test
    fun anImpossibleInputHasNoDate() {
        assertNull(Occasions.nextDate(Occasions.Occasion("x", "غلط", 31, 5)))
    }
}
