package com.daftari.app.ui.design

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** ITM-1186: نسب التباين في ملف التصميم مطابقة للمحسوب. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ReadingColorsTest {

    private fun near(expected: Double, actual: Double) = Math.abs(expected - actual) <= 0.05

    @Test
    fun everyPaletteMeetsAa() {
        for (p in ReadingColors.ALL) {
            assertTrue(p.styleId + " ink", p.inkOnBg() >= 4.5)
            assertTrue(p.styleId + " muted", p.mutedOnBg() >= 4.5)
            assertTrue(p.styleId + " accent", p.accentOnBg() >= 4.5)
        }
    }

    @Test
    fun elderReachesAaaOnAllThree() {
        val p = ReadingColors.ELDER
        assertTrue("ink", p.inkOnBg() >= 7.0)
        assertTrue("muted", p.mutedOnBg() >= 7.0)
        assertTrue("accent", p.accentOnBg() >= 7.0)
    }

    @Test
    fun documentedRatiosMatchTheComputedOnes() {
        assertTrue("fast ink 17.89", near(17.89, ReadingColors.FAST.inkOnBg()))
        assertTrue("fast muted 5.95", near(5.95, ReadingColors.FAST.mutedOnBg()))
        assertTrue("comfort ink 14.56", near(14.56, ReadingColors.COMFORT.inkOnBg()))
        assertTrue("comfort muted 4.60", near(4.60, ReadingColors.COMFORT.mutedOnBg()))
        assertTrue("comfort accent 5.22", near(5.22, ReadingColors.COMFORT.accentOnBg()))
        assertTrue("elder ink 18.5", near(18.5, ReadingColors.ELDER.inkOnBg()))
        assertTrue("elder muted 9.04", near(9.04, ReadingColors.ELDER.mutedOnBg()))
        assertTrue("elder accent 7.63", near(7.63, ReadingColors.ELDER.accentOnBg()))
        assertTrue("hifz ink 12.07", near(12.07, ReadingColors.HIFZ.inkOnBg()))
        assertTrue("hifz muted 5.31", near(5.31, ReadingColors.HIFZ.mutedOnBg()))
        assertTrue("hifz accent 4.68", near(4.68, ReadingColors.HIFZ.accentOnBg()))
    }

    @Test
    fun comfortIsTheCurrentDefault() {
        assertEquals(0xFFF2F6FA.toInt(), ReadingColors.COMFORT.bg)
        assertEquals(0xFF17242E.toInt(), ReadingColors.COMFORT.ink)
        assertEquals(0xFF64717D.toInt(), ReadingColors.COMFORT.muted)
        assertEquals(ReadingColors.COMFORT, ReadingColors.of("unknown"))
    }

    /**
     * حد أدنى محمي: تمييز «حفظ» على 4.68، أي 0.18 فوق الحد. لو أي لون في النمط اتغيّر،
     * التست ده يفشل بدل ما حد يلاحظ بعدين إن النسبة نزلت تحت 4.5.
     */
    @Test
    fun hifzAccentStaysAboveTheProtectedFloor() {
        val actual = ReadingColors.HIFZ.accentOnBg()
        assertTrue("hifz accent نزل تحت 4.6 (المقيس " + actual + ")", actual >= 4.6)
        assertTrue("hifz muted نزل تحت 5.0", ReadingColors.HIFZ.mutedOnBg() >= 5.0)
    }
}
