package com.daftari.app

import com.daftari.app.build.quran.Qa005Timer
import com.daftari.app.build.quran.Qa014Quiz
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ٢١ ديسمبر ٢٠٢٦ — المؤقت ونتيجة الاختبار. */
class StreamBQuranTest13 {

    // ── المؤقت ─────────────────────────────────────────────
    @Test fun oldSecondTruncationLostTime() {
        // القديمة: baseSec = elapsed() (ثواني صحيحة) → ٩٠٠ مللي في الإيقاف بتضيع
        var baseSec = 0L
        val startedAt = 1_000_000L
        // تشغيل ١٫٩ ثانية ثم إيقاف
        baseSec = (1_900L) / 1000L
        assertEquals("القديمة سجّلت ثانية واحدة من ١٫٩", 1L, baseSec)
        // الجديدة: نفس اللحظة بالملي
        val ms = Qa005Timer.elapsedMs(0L, startedAt, startedAt + 1_900L, true)
        assertEquals(1_900L, ms)
        assertEquals("والثواني المحفوظة زي القديمة بالظبط", 1L, Qa005Timer.savedSeconds(ms))
    }

    @Test fun pauseResumeKeepsEveryMillisecond() {
        var base = 0L
        var start = 10_000L
        // ٣ جلسات: ١٫٤ + ٢٫٧ + ٠٫٩ ثانية
        base = Qa005Timer.elapsedMs(base, start, start + 1_400L, true)
        start = 20_000L
        base = Qa005Timer.elapsedMs(base, start, start + 2_700L, true)
        start = 30_000L
        val total = Qa005Timer.elapsedMs(base, start, start + 900L, true)
        assertEquals(5_000L, total)
        assertTrue("٥ ثواني بالظبط = جلسة تستاهل", Qa005Timer.saveable(total))
    }

    @Test fun clockGoingBackwardsNeverGoesNegative() {
        val v = Qa005Timer.elapsedMs(2_000L, 50_000L, 10_000L, true)
        assertEquals("ساعة رجعت لورا → ما بينقصش", 2_000L, v)
        assertTrue(Qa005Timer.elapsedMs(0L, 50_000L, 40_000L, true) >= 0L)
        assertEquals("00:00", Qa005Timer.format(-5_000L))
    }

    @Test fun formatPadsAndHandlesHours() {
        assertEquals("00:00", Qa005Timer.format(0L))
        assertEquals("00:09", Qa005Timer.format(9_400L))
        assertEquals("09:05", Qa005Timer.format(545_000L))
        assertEquals("75:03", Qa005Timer.format(4_503_000L))
    }

    @Test fun shortSessionsAreRejected() {
        assertFalse(Qa005Timer.saveable(4_999L))
        assertTrue(Qa005Timer.saveable(5_000L))
        assertEquals(4L, Qa005Timer.savedSeconds(4_999L))
    }

    // ── نتيجة الاختبار ──────────────────────────────────────
    @Test fun neededCorrectRoundsUp() {
        assertEquals(7, Qa014Quiz.neededCorrect(10, 70))
        assertEquals(3, Qa014Quiz.neededCorrect(5, 50))   // 2.5 → 3
        assertEquals(21, Qa014Quiz.neededCorrect(30, 70))
        assertEquals(0, Qa014Quiz.neededCorrect(10, 0))
        assertEquals(10, Qa014Quiz.neededCorrect(10, 100))
        assertEquals(0, Qa014Quiz.neededCorrect(0, 70))
    }

    @Test fun passUsesNeededCorrectNotDisplayedPercent() {
        assertTrue("٢١ من ٣٠ على ٧٠٪ نجاح", Qa014Quiz.isPass(21, 30, 70))
        assertFalse("٢٠ من ٣٠ على ٧٠٪ رسوب", Qa014Quiz.isPass(20, 30, 70))
        assertTrue("٣ من ٥ على ٥٠٪ نجاح (السقف)", Qa014Quiz.isPass(3, 5, 50))
        assertFalse("٢ من ٥ على ٥٠٪ رسوب", Qa014Quiz.isPass(2, 5, 50))
        assertFalse("مفيش أسئلة = مش نجاح", Qa014Quiz.isPass(0, 0, 50))
    }

    @Test fun percentRoundsHalfUp() {
        // القديمة: 29*100/40 = 72 ؛ الجديدة 72.5 → 73
        assertEquals(72, 29 * 100 / 40)
        assertEquals(73, Qa014Quiz.percent(29, 40))
        assertEquals(100, Qa014Quiz.percent(10, 10))
        assertEquals(0, Qa014Quiz.percent(0, 10))
        assertEquals(0, Qa014Quiz.percent(3, 0))
        assertEquals("أكتر من الإجمالي ما بيعديش ١٠٠", 100, Qa014Quiz.percent(12, 10))
    }

    @Test fun timeLimitIsReal() {
        assertNull("بلا حد", Qa014Quiz.remainingSec(0, 100))
        assertEquals(120, Qa014Quiz.remainingSec(300, 180))
        assertEquals(0, Qa014Quiz.remainingSec(300, 400))
        assertFalse(Qa014Quiz.expired(0, 9_999))
        assertFalse(Qa014Quiz.expired(300, 299))
        assertTrue(Qa014Quiz.expired(300, 300))
    }

    @Test fun wrongIndicesForReview() {
        assertEquals(listOf(1, 3), Qa014Quiz.wrongIndices(listOf(0, 2, 1, 0), listOf(0, 1, 1, 3)))
        assertEquals(emptyList<Int>(), Qa014Quiz.wrongIndices(listOf(0, 1), listOf(0, 1)))
        assertEquals(listOf(0), Qa014Quiz.wrongIndices(listOf(9), listOf(1)))
    }
}
