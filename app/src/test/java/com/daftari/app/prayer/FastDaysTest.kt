package com.daftari.app.prayer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ٢٠ ديسمبر ٢٠٢٦ — حارس قاعدة أيام التشريق.
 * السبب: شاشات كانت بتعرض «الأيام البيض ١٣–١٤–١٥» بلا استثناء، و١٣ ذي الحجة منها
 * من أيام التشريق وصيامها محرّم. الفرق بين «مستحب» و«محرّم» مش تفصيلة عرض.
 */
class FastDaysTest {

    @Test
    fun tashriq_is_11_to_13_dhulhijjah() {
        for (d in 11..13) assertTrue("يوم $d من ذي الحجة لازم يكون تشريق", FastDays.isTashriq(11, d))
        assertFalse(FastDays.isTashriq(11, 10))   // يوم النحر
        assertFalse(FastDays.isTashriq(11, 14))
        assertFalse(FastDays.isTashriq(10, 12))   // ذو القعدة
    }

    @Test
    fun white_days_skip_the_13th_of_dhulhijjah() {
        assertFalse("١٣ ذي الحجة مش من البيض", FastDays.isWhiteDay(11, 13))
        assertTrue(FastDays.isWhiteDay(11, 14))
        assertTrue(FastDays.isWhiteDay(11, 15))
        assertEquals(listOf(14, 15), FastDays.whiteDays(11))
    }

    @Test
    fun white_days_unchanged_in_other_months() {
        for (m in 0..10) {
            if (m == 8) continue
            assertTrue("يوم ١٣ من الشهر $m", FastDays.isWhiteDay(m, 13))
            assertEquals(listOf(13, 14, 15), FastDays.whiteDays(m))
        }
    }

    @Test
    fun shaaban_exception_is_kept() {
        // سلوك قديم محفوظ زي ما هو: شعبان مش داخل في البيض في الشجرة دي.
        assertFalse(FastDays.isWhiteDay(8, 13))
        assertFalse(FastDays.isWhiteDay(8, 15))
    }
}
