package com.daftari.app

import com.daftari.app.ui.design.Gate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** انتقالات «البوابة» (البند ٤ من ضياء): الزمن بين ٢٠٠ و٣٢٠ مللي، وبيتعطّل مع تقليل الحركة. */
class GateTest {

    @Test
    fun windowMatchesTheSpec() {
        assertEquals(200, Gate.MIN_MS)
        assertEquals(320, Gate.MAX_MS)
        assertTrue(Gate.MAX_MS > Gate.MIN_MS)
    }

    @Test
    fun durationIsZeroWhenStill() {
        assertEquals(0, Gate.durationMs(true, 0f))
        assertEquals(0, Gate.durationMs(true, 0.5f))
        assertEquals(0, Gate.durationMs(true, 1f))
    }

    @Test
    fun durationStaysInsideTheWindowForAnyLoad() {
        for (load in listOf(-5f, -0.5f, 0f, 0.1f, 0.5f, 0.9f, 1f, 7f)) {
            val ms = Gate.durationMs(false, load)
            assertTrue("مدة خارج النافذة عند الحمل $load: $ms", ms in Gate.MIN_MS..Gate.MAX_MS)
        }
    }

    @Test
    fun heavierLoadTakesLonger() {
        val light = Gate.durationMs(false, 0f)
        val heavy = Gate.durationMs(false, 1f)
        assertTrue("الجهاز الأثقل لازم ياخد وقت أطول", heavy > light)
    }

    @Test
    fun nullLoadDoesNotBlowUp() {
        assertTrue(Gate.durationMs(false, Float.NaN).let { it == 0 || it in Gate.MIN_MS..Gate.MAX_MS })
    }
}
