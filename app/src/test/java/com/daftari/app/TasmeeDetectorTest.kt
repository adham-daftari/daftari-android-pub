package com.daftari.app

import com.daftari.app.quran.ReciteAlign
import com.daftari.app.tasmee.TasmeeDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * الكاشف: كشفين منفصلين (نص / درجة)، والدرجة بحكم **نسبة من الجلسة** مش رقم مطلق.
 * الأرقام من القياس: موبايل المالك أقل توكن ٠.٤١٨ · استوديو ٠.٥٥٧ · الوسيط ~٠.٩٩.
 */
class TasmeeDetectorTest {

    private val expected = "قل هو الله احد"

    /**
     * حالة اختلاف المتحدثين اللي كسرت الرقم المطلق: جلسة كاملة درجاتها واطية
     * (٠.٤١٨ · ٠.٤٥ · ٠.٥٠ · ٠.٤٧ — زي تسجيل موبايل) وسيطها ٠.٤٨٥، فحد الجلسة ٠.٣٨٨،
     * ومفيش كلمة تحت الحد. الرقم المطلق ٠.٧٠ كان هيعلّم على الأربعة.
     */
    @Test
    fun aUniformlyLowerSessionProducesNoScoreDoubts() {
        val scores = listOf(0.418, 0.45, 0.50, 0.47)
        val d = TasmeeDetector.doubts(expected, expected, scores)
        assertTrue("الحد النسبي علّم على جلسة سليمة درجاتها واطية كلها", d.isEmpty())
    }

    @Test
    fun anOutlierWordInItsOwnSessionIsFlagged() {
        val scores = listOf(0.99, 0.99, 0.42, 0.98)
        val d = TasmeeDetector.doubts(expected, expected, scores)
        assertEquals(1, d.size)
        assertEquals(2, d[0].index)
        assertTrue(d[0].kinds.contains(TasmeeDetector.Kind.LOW_SCORE))
        assertFalse(d[0].kinds.contains(TasmeeDetector.Kind.TEXT_DIFF))
    }

    @Test
    fun aDeletedWordIsCaughtByTextEvenWhenScoresStayHigh() {
        val d = TasmeeDetector.doubts(expected, "قل هو احد", listOf(0.99, 0.99, 0.99, 0.99))
        assertEquals(1, d.size)
        assertEquals(2, d[0].index)
        assertTrue(d[0].kinds.contains(TasmeeDetector.Kind.TEXT_DIFF))
        assertFalse(d[0].kinds.contains(TasmeeDetector.Kind.LOW_SCORE))
    }

    @Test
    fun bothSignalsOnOneWordAreBothReported() {
        val d = TasmeeDetector.doubts(expected, "قل هو الله رحيم", listOf(0.99, 0.99, 0.99, 0.30))
        assertEquals(1, d.size)
        assertEquals(setOf(TasmeeDetector.Kind.TEXT_DIFF, TasmeeDetector.Kind.LOW_SCORE), d[0].kinds)
    }

    @Test
    fun sessionCutIsRelativeNotAbsolute() {
        assertTrue(0.55 < (TasmeeDetector.sessionCut(listOf(0.99, 0.99, 0.98, 0.55)) ?: 0.0))
        assertFalse(0.55 < (TasmeeDetector.sessionCut(listOf(0.60, 0.61, 0.59, 0.55)) ?: 1.0))
    }

    @Test
    fun wordScoreAveragesPiecesAndHandlesEmpty() {
        assertEquals(0.5, TasmeeDetector.wordScore(listOf(0.9, 0.1))!!, 1e-9)
        assertNull(TasmeeDetector.wordScore(emptyList()))
    }

    @Test
    fun noScoresMeansTextOnly() {
        val d = TasmeeDetector.doubts(expected, "قل هو الله رحيم", listOf(null, null, null, null))
        assertEquals(1, d.size)
        assertEquals(setOf(TasmeeDetector.Kind.TEXT_DIFF), d[0].kinds)
        assertEquals(ReciteAlign.Status.MISSING, ReciteAlign.align(expected, "قل هو").marks[2].status)
    }
}
