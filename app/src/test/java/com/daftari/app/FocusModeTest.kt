package com.daftari.app

import com.daftari.app.quran.FocusMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** وضع التركيز في القراءة (البند ٩ من ضياء). */
class FocusModeTest {

    @Test
    fun tapTogglesChrome() {
        assertTrue(FocusMode.chromeVisibleAfterTap(false))
        assertFalse(FocusMode.chromeVisibleAfterTap(true))
    }

    @Test
    fun edgesAreDetectedWithinTheFraction() {
        val w = 1000
        assertEquals(1, FocusMode.edgeOf(10f, w))
        assertEquals(-1, FocusMode.edgeOf(995f, w))
        assertEquals(0, FocusMode.edgeOf(500f, w))
        assertEquals(0, FocusMode.edgeOf(500f, 0))
    }

    @Test
    fun swipeFromEdgeTurnsOnlyInTheRightDirection() {
        val w = 1000
        assertEquals("سحب من اليسار لليسار = التالي", 1, FocusMode.turnFor(1, -300f, w))
        assertEquals("سحب من اليمين لليمين = السابق", -1, FocusMode.turnFor(-1, 300f, w))
        assertEquals("حركة صغيرة ما تقلبش", 0, FocusMode.turnFor(1, -50f, w))
        assertEquals("اتجاه غلط ما يقلبش", 0, FocusMode.turnFor(1, 300f, w))
        assertEquals("مش من الحافة", 0, FocusMode.turnFor(0, -300f, w))
    }

    @Test
    fun pinchChangesSizeInsideLimits() {
        assertEquals(20f, FocusMode.sizeAfterPinch(20f, 1f), 0.01f)
        assertEquals(FocusMode.MAX_SIZE, FocusMode.sizeAfterPinch(40f, 3f), 0.01f)
        assertEquals(FocusMode.MIN_SIZE, FocusMode.sizeAfterPinch(16f, 0.1f), 0.01f)
        assertEquals("قرص بقيمة غلط ما يغيّرش الحجم", 20f, FocusMode.sizeAfterPinch(20f, Float.NaN), 0.01f)
    }

    @Test
    fun warmthFollowsTheSwitchAndStillMode() {
        assertTrue(FocusMode.warmthEnabled(true, false))
        assertFalse(FocusMode.warmthEnabled(false, false))
        assertFalse(FocusMode.warmthEnabled(true, true))
    }

    @Test
    fun warmthOffsetIsBoundedAndSensible() {
        assertEquals(0f, FocusMode.warmthOffset(40f, 40f), 0.001f)
        assertTrue("ضوء قوي = دفء أقل", FocusMode.warmthOffset(400f, 40f) < 0f)
        assertTrue("ضوء خافت = دفء أكبر", FocusMode.warmthOffset(5f, 40f) > 0f)
        for (lux in listOf(0.1f, 1f, 10f, 40f, 400f, 10000f)) {
            val o = FocusMode.warmthOffset(lux, 40f)
            assertTrue("خارج الحدود عند $lux: $o", o in -1f..1f)
        }
    }
}

/** دفء لون الورق (البند ٩): اتجاه الدفء ومحدوديته. */
@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [33])
class WarmPaperTest {
    @Test
    fun neutralOffsetKeepsTheColour() {
        val base = android.graphics.Color.parseColor("#FBF7EF")
        org.junit.Assert.assertEquals(base, com.daftari.app.quran.FocusMode.warmPaper(base, 0f))
    }

    @Test
    fun warmOffsetMakesItWarmerAndColdOffsetCooler() {
        val base = android.graphics.Color.parseColor("#FBF7EF")
        val warm = com.daftari.app.quran.FocusMode.warmPaper(base, 1f)
        val cold = com.daftari.app.quran.FocusMode.warmPaper(base, -1f)
        val wr = android.graphics.Color.red(warm); val wb = android.graphics.Color.blue(warm)
        val cr = android.graphics.Color.red(cold); val cb = android.graphics.Color.blue(cold)
        org.junit.Assert.assertTrue("الدفء لازم يزوّد الأحمر عن الأزرق", wr - wb > cr - cb)
        org.junit.Assert.assertTrue("البارد لازم يزوّد الأزرق", cb > wb)
    }

    @Test
    fun offsetIsClamped() {
        val base = android.graphics.Color.parseColor("#FBF7EF")
        org.junit.Assert.assertEquals(
            com.daftari.app.quran.FocusMode.warmPaper(base, 1f),
            com.daftari.app.quran.FocusMode.warmPaper(base, 9f)
        )
    }
}
