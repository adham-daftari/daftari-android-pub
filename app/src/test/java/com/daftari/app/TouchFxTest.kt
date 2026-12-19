package com.daftari.app

import com.daftari.app.ui.design.TouchFx
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** أثر اللمس البصري (البند ١٣ من ضياء): المدد، الإيقاف، ومنحنى الظهور. */
class TouchFxTest {

    @Test
    fun durationsAreShort() {
        for (k in TouchFx.Kind.values()) {
            val ms = TouchFx.durationMs(k)
            assertTrue("مدة غريبة للأثر $k: $ms", ms in 120..400)
        }
    }

    @Test
    fun pressIsTheShortestEffect() {
        assertTrue(TouchFx.durationMs(TouchFx.Kind.PRESS) < TouchFx.durationMs(TouchFx.Kind.DONE))
    }

    @Test
    fun effectsRespectTheSwitchAndStillMode() {
        assertTrue(TouchFx.enabled(userEnabled = true, still = false))
        assertFalse("مطفّي من الإعدادات", TouchFx.enabled(userEnabled = false, still = false))
        assertFalse("تقليل الحركة أو توفير الطاقة", TouchFx.enabled(userEnabled = true, still = true))
        assertFalse(TouchFx.enabled(userEnabled = false, still = true))
    }

    @Test
    fun alphaFadesOut() {
        assertTrue(TouchFx.alphaAt(0f) > TouchFx.alphaAt(0.5f))
        assertTrue(TouchFx.alphaAt(0.5f) > TouchFx.alphaAt(1f))
        assertEquals(0f, TouchFx.alphaAt(1f), 0.001f)
        assertEquals(0f, TouchFx.alphaAt(5f), 0.001f)
    }

    @Test
    fun scaleGrowsAndStaysSane() {
        assertTrue(TouchFx.scaleAt(0.5f) > TouchFx.scaleAt(0f))
        assertTrue(TouchFx.scaleAt(1f) <= 1.001f)
        assertEquals(TouchFx.scaleAt(1f), TouchFx.scaleAt(9f), 0.001f)
    }

    @Test
    fun sizesFollowTheMoment() {
        assertTrue("الضغط أصغر من الإنجاز", TouchFx.sizeFactor(TouchFx.Kind.PRESS) < TouchFx.sizeFactor(TouchFx.Kind.DONE))
        for (k in TouchFx.Kind.values()) {
            val f = TouchFx.sizeFactor(k)
            assertTrue("حجم غير معقول $k: $f", f in 0.1f..1f)
        }
    }
}
