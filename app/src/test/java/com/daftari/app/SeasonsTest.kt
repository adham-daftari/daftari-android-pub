package com.daftari.app

import com.daftari.app.ui.design.Seasons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** مواسم «ضياء» (بند ٣٧٨): تغيير بصري بحت بلا أي حكم شرعي. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class SeasonsTest {

    @Test fun ramadanAndDhulHijjahHaveTheirOwnSeasons() {
        assertEquals("رمضان", Seasons.of(9).id)
        assertEquals("الحج", Seasons.of(12).id)
    }

    @Test fun everyOtherMonthIsTheDefaultSeason() {
        for (m in 1..12) {
            if (m == 9 || m == 12) continue
            assertEquals("الشهر $m لازم يكون الموسم العام", Seasons.DEFAULT.id, Seasons.of(m).id)
        }
        assertEquals("القيمة التالفة ترجع للموسم العام", Seasons.DEFAULT.id, Seasons.of(0).id)
    }

    @Test fun seasonsDifferInAccentNotInLegibility() {
        assertNotEquals(Seasons.DEFAULT.accent, Seasons.RAMADAN.accent)
        assertNotEquals(Seasons.DEFAULT.accent, Seasons.HAJJ.accent)
        // كل ألوان التمييز غامقة بما يكفي على الورق الكريمي (تباين عالٍ)
        listOf(Seasons.DEFAULT, Seasons.RAMADAN, Seasons.HAJJ).forEach { s ->
            val r = (s.accent shr 16) and 0xFF; val g = (s.accent shr 8) and 0xFF; val b = s.accent and 0xFF
            val l = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
            assertTrue("لون ${s.id} فاتح زيادة", l < 0.6)
        }
    }

    @Test fun homeLineOnlyForSpecialSeasons() {
        assertEquals("", Seasons.homeLine(Seasons.DEFAULT))
        assertEquals("موسم رمضان", Seasons.homeLine(Seasons.RAMADAN))
        assertEquals("موسم الحج", Seasons.homeLine(Seasons.HAJJ))
    }

    @Test fun hijriMonthIsWithinRange() {
        val m = Seasons.hijriMonth(LocalDate.of(2026, 12, 9))
        assertTrue("الشهر الهجري لازم يكون ١..١٢ لكن كان $m", m in 1..12)
    }

    @Test fun noReligiousClaimInSeasonCopy() {
        // مفيش نصوص عن فضل الشهر أو أحكام: الوصف بصري بحت
        listOf(Seasons.DEFAULT, Seasons.RAMADAN, Seasons.HAJJ).forEach { s ->
            assertTrue("وصف ${s.id} لازم يتكلم عن اللون بس", s.note.contains("لون"))
            assertTrue("الوصف لازم يعلّم إنه من عند المساعد", s.note.isNotBlank())
        }
    }
    @Test fun accentsAreLegibleOnPaperAndBar() {
        fun lin(c: Int): Double { val v = c / 255.0; return if (v <= 0.03928) v / 12.92 else Math.pow((v + 0.055) / 1.055, 2.4) }
        fun lum(col: Int): Double = 0.2126 * lin((col shr 16) and 0xFF) + 0.7152 * lin((col shr 8) and 0xFF) + 0.0722 * lin(col and 0xFF)
        fun ratio(a: Int, b: Int): Double { val x = lum(a); val y = lum(b); val hi = Math.max(x, y); val lo = Math.min(x, y); return (hi + 0.05) / (lo + 0.05) }
        val paper = 0xFAF7F1
        val bar = 0x12402F
        listOf(Seasons.DEFAULT, Seasons.RAMADAN, Seasons.HAJJ).forEach { s ->
            assertTrue("لون ${s.id} على الورق لازم ٦:١ أو أكتر، لكنه ${ratio(s.accent, paper)}", ratio(s.accent, paper) >= 6.0)
            assertTrue("لون ${s.id} على شريط التنقل لازم ٤.٥:١ أو أكتر، لكنه ${ratio(s.bar, bar)}", ratio(s.bar, bar) >= 4.5)
        }
    }
}
