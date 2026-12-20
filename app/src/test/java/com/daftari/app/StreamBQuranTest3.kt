package com.daftari.app

import com.daftari.app.build.quran.Qa442Plan
import com.daftari.app.build.quran.Qa462Bars
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * الدفعة التالتة: ٠٤٤٢ «خطط التدبر» · ٠٤٦٢ «لوحات الإحصاء».
 * التستات بتقيس الأخطاء اللي كانت موجودة: مدى مقلوب في تقسيم الأيام، وعمود صفر لرقم موجب.
 */
class StreamBQuranTest3 {

    // ------------------------------------------------ 0442 · تقسيم الأيام

    @Test fun splitCoversEveryAyahExactlyOnce() {
        assertEquals(listOf(14, 14, 14, 14, 14, 14, 14), Qa442Plan.perDay(98, 7))
        assertEquals(98, Qa442Plan.perDay(98, 7).sum())
        assertEquals(40, Qa442Plan.perDay(40, 30).sum())
    }

    @Test fun remainderGoesToTheFirstDays() {
        assertEquals(listOf(4, 3, 3), Qa442Plan.perDay(10, 3))
        assertEquals(listOf(2, 2, 2, 1), Qa442Plan.perDay(7, 4))
    }

    @Test fun fortyAyahsOverThirtyDaysStaysContinuous() {
        // ده اللي كان بيكسر: اليوم ٢١ كان بيطلع «٥١ إلى ٤٠».
        val ranges = Qa442Plan.allRanges(40, 30).filterNotNull()
        assertEquals(40, ranges.sumOf { it.last - it.first + 1 })
        assertTrue("التقسيم لازم يغطي ١..٤٠ بلا فجوة", Qa442Plan.isComplete(40, 30))
        assertEquals(1, ranges.first().first)
        assertEquals(40, ranges.last().last)
        for (i in 1 until ranges.size) assertEquals(ranges[i - 1].last + 1, ranges[i].first)
    }

    @Test fun dayOutsideThePlanHasNoRange() {
        assertNull(Qa442Plan.dayRange(98, 7, 7))
        assertNull(Qa442Plan.dayRange(98, 7, -1))
        assertNull(Qa442Plan.dayRange(0, 7, 0))
    }

    @Test fun singleDayHoldsTheWholeRange() {
        assertEquals(1..98, Qa442Plan.dayRange(98, 1, 0))
    }

    // ------------------------------------------------ 0462 · أعمدة الإحصاء

    @Test fun smallValueGetsAVisibleBar() {
        // كان بيطلع صفر عمود: ١ من ٥٠
        assertEquals(1, Qa462Bars.width(1, 50))
        assertEquals(10, Qa462Bars.width(50, 50))
        assertEquals(5, Qa462Bars.width(25, 50))
    }

    @Test fun zeroAndNegativeHaveNoBar() {
        assertEquals(0, Qa462Bars.width(0, 50))
        assertEquals(0, Qa462Bars.width(-3, 50))
        assertEquals(0, Qa462Bars.width(5, 0))
    }

    @Test fun barsCarryLabelNumberAndWidth() {
        val rows = Qa462Bars.bars(listOf("أ" to 50, "ب" to 1))
        assertEquals("أ", rows[0][0])
        assertEquals("50", rows[0][1])
        assertEquals(10, rows[0][2].length)
        assertEquals(1, rows[1][2].length)
    }

    @Test fun emptyListGivesNoRows() {
        assertTrue(Qa462Bars.bars(emptyList()).isEmpty())
    }

    @Test fun percentIsRoundedAndCapped() {
        assertEquals(100, Qa462Bars.percent(50, 50))
        assertEquals(50, Qa462Bars.percent(25, 50))
        assertEquals(2, Qa462Bars.percent(1, 50))
        assertEquals(0, Qa462Bars.percent(0, 50))
    }
}
