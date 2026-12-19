package com.daftari.app

import com.daftari.app.ui.day.DayLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ITM-0327 — اليوم كخط زمني: المحطات بترتيبها، وموضع «الآن» على الخط، والحالتين بره اليوم.
 *
 * الاختبار على الحساب الخالص (DayLine) مش على الرسم: يوم من الفجر للعشاء، والساعة = ٣٦٠٠٠٠٠.
 */
class DayLineTest {

    private val h = 3_600_000L
    private val t0 = 1_700_000_000_000L
    private fun times() = mapOf(
        "الفجر" to t0,
        "الشروق" to t0 + 1 * h,
        "الظهر" to t0 + 6 * h,
        "العصر" to t0 + 10 * h,
        "المغرب" to t0 + 13 * h,
        "العشاء" to t0 + 16 * h
    )

    @Test
    fun theStopsRunFromFajrToIshaInOrder() {
        val l = DayLine.build(times(), t0 + 8 * h)!!
        assertEquals(DayLine.ORDER, l.stops.map { it.label })
        assertEquals(0f, l.stops.first().fraction, 0.0001f)
        assertEquals(1f, l.stops.last().fraction, 0.0001f)
        assertTrue("المواضع لازم تزيد", l.stops.zipWithNext().all { (a, b) -> a.fraction < b.fraction })
    }

    @Test
    fun nowSitsWhereTheClockIs() {
        val l = DayLine.build(times(), t0 + 8 * h)!!
        assertEquals("نص اليوم = نصف الخط", 0.5f, l.nowFraction, 0.001f)
        assertEquals(DayLine.Phase.INSIDE, l.phase)
        assertEquals("العصر", DayLine.next(l, t0 + 8 * h)?.label)
        assertEquals(2 * h, DayLine.remainingToNext(l, t0 + 8 * h))
    }

    @Test
    fun beforeFajrAndAfterIshaAreBothClamped() {
        val before = DayLine.build(times(), t0 - 2 * h)!!
        assertEquals(0f, before.nowFraction, 0.0001f)
        assertEquals(DayLine.Phase.BEFORE, before.phase)
        val after = DayLine.build(times(), t0 + 20 * h)!!
        assertEquals(1f, after.nowFraction, 0.0001f)
        assertEquals(DayLine.Phase.AFTER, after.phase)
        assertNull("مفيش محطة بعد العشاء", DayLine.next(after, t0 + 20 * h))
    }

    @Test
    fun donePrayersAreMarkedOnTheLine() {
        val l = DayLine.build(times(), t0 + 8 * h, setOf("الفجر", "الظهر"))!!
        assertEquals(listOf("الفجر", "الظهر"), l.stops.filter { it.done }.map { it.label })
    }

    @Test
    fun aBrokenOrEmptyDayGivesNoLineInsteadOfAWrongOne() {
        assertNull("مفيش مواقيت", DayLine.build(emptyMap(), t0))
        assertNull("مواقيت مقلوبة", DayLine.build(mapOf("الفجر" to t0 + h, "العشاء" to t0), t0))
    }

    @Test
    fun theStatusLineTellsTheUserWhereHeIs() {
        val l = DayLine.build(times(), t0 + 8 * h)!!
        assertTrue(DayLine.phaseText(l, t0 + 8 * h).contains("العصر"))
        assertTrue(DayLine.phaseText(l, t0 + 8 * h).contains("2 س"))
    }

    @Test
    fun theWindowsBetweenPrayersAreTheRealFreeTime() {
        val l = DayLine.build(times(), t0 + 8 * h)!!
        val w = DayLine.windows(l)
        assertEquals("خمس نوافذ بين ست محطات", 5, w.size)
        assertEquals(1 * h, w.first().ms)
        val cur = DayLine.currentWindow(l, t0 + 8 * h)
        assertEquals("بين الظهر والعصر", "الظهر", cur?.from)
        assertEquals("فاضل ساعتين", 2 * h, cur?.remaining(t0 + 8 * h))
        assertTrue(DayLine.windowText(l, t0 + 8 * h).contains("فاضل منها"))
    }

    @Test
    fun afterTheLastPrayerThereIsNoWindowLeft() {
        val l = DayLine.build(times(), t0 + 20 * h)!!
        assertNull(DayLine.currentWindow(l, t0 + 20 * h))
        assertNull(DayLine.nextWindow(l, t0 + 20 * h))
        assertEquals("", DayLine.windowText(l, t0 + 20 * h))
    }
}
