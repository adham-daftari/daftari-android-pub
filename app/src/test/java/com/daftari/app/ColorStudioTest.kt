package com.daftari.app

import android.graphics.Color
import com.daftari.app.ui.design.ColorStudio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** استوديو الألوان (البند ٧ من ضياء): التباين، التصحيح التلقائي، اشتقاق الثيم، وJSON. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ColorStudioTest {

    @Test
    fun contrastOfBlackOnWhiteIsTwentyOne() {
        val r = ColorStudio.contrastRatio(Color.BLACK, Color.WHITE)
        assertTrue("نسبة الأبيض/الأسود لازم تكون ٢١: $r", Math.abs(r - 21.0) < 0.05)
        assertEquals(1.0, ColorStudio.contrastRatio(Color.RED, Color.RED), 0.001)
    }

    @Test
    fun enforceAaReachesTheTarget() {
        val bg = Color.parseColor("#FBF7EF")
        val weak = Color.parseColor("#CFCFCF")
        assertTrue("اللون الضعيف أصلاً لازم يفشل", ColorStudio.contrastRatio(bg, weak) < ColorStudio.AA_NORMAL)
        val fixed = ColorStudio.enforceAA(bg, weak)
        assertTrue("بعد التصحيح لازم يوصل AA: ${ColorStudio.contrastRatio(bg, fixed)}", ColorStudio.contrastRatio(bg, fixed) >= ColorStudio.AA_NORMAL)
    }

    @Test
    fun enforceAaLeavesAGoodColourAlone() {
        val bg = Color.WHITE
        val good = Color.parseColor("#1B1A17")
        assertEquals(good, ColorStudio.enforceAA(bg, good))
    }

    @Test
    fun derivedTokensMeetAaForText() {
        val t = ColorStudio.derive(ColorStudio.DEFAULT)
        assertTrue("نص البطاقة لازم يوصل AA", ColorStudio.contrastRatio(t.card, t.ink) >= ColorStudio.AA_NORMAL)
        assertTrue("العنوان لازم يوصل AA الكبير", ColorStudio.contrastRatio(t.card, t.heading) >= ColorStudio.AA_LARGE)
        assertTrue("الملاحظة لازم توصل AA", ColorStudio.contrastRatio(t.card, t.muted) >= ColorStudio.AA_NORMAL)
        assertTrue("نص الزر على الذهبي لازم يوصل AA", ColorStudio.contrastRatio(t.gold, t.onGold) >= ColorStudio.AA_NORMAL)
    }

    @Test
    fun darkModeAlsoMeetsAa() {
        val t = ColorStudio.derive(ColorStudio.DEFAULT, dark = true)
        assertTrue(ColorStudio.contrastRatio(t.card, t.ink) >= ColorStudio.AA_NORMAL)
        assertTrue(ColorStudio.contrastRatio(t.card, t.heading) >= ColorStudio.AA_LARGE)
    }

    @Test
    fun jsonRoundTrip() {
        val p = ColorStudio.Palette(Color.parseColor("#123F5A"), Color.parseColor("#C9A227"), Color.parseColor("#F5EFE3"))
        val back = ColorStudio.fromJson(ColorStudio.toJson(p))
        assertNotNull(back)
        assertEquals(p.base, back!!.base)
        assertEquals(p.accent, back.accent)
        assertEquals(p.paper, back.paper)
    }

    @Test
    fun brokenJsonIsRefusedNotCrashed() {
        assertNull(ColorStudio.fromJson(""))
        assertNull(ColorStudio.fromJson("not json"))
        assertNull(ColorStudio.fromJson("{\"base\":1}"))
        assertNull(ColorStudio.fromJson("{\"base\":\"x\",\"accent\":1,\"paper\":2}"))
    }

    @Test
    fun swatchesAreValidOpaqueColours() {
        for (c in ColorStudio.SWATCHES + ColorStudio.PAPER_SWATCHES) {
            assertEquals("لون مش معتم: $c", 255, Color.alpha(c))
        }
        assertTrue(ColorStudio.SWATCHES.size >= 8)
        assertTrue(ColorStudio.PAPER_SWATCHES.size >= 4)
    }
}
