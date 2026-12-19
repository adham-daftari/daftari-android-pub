package com.daftari.app

import com.daftari.app.blk2.pray.LeaveMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * PRAY-15 — «اخرج الآن» بقى بيدقايق المشي اللي المستخدم بيدخلها، مش بمسافة وسرعة مفترضة.
 *
 * الاختبار بيثبت الحساب (وقت الصلاة ناقص المشي ناقص الهامش) وبيثبت إن الوحدات دقايق.
 */
class LeaveMathTest {

    private val prayer = 1_000_000_000L

    @Test
    fun leaveTimeIsPrayerMinusWalkMinusMargin() {
        // ١٠ دقايق مشي + ٥ هامش = ربع ساعة قبل الصلاة
        assertEquals(prayer - 15 * 60_000L, LeaveMath.leaveAt(prayer, 10, 5))
        // ٢٠ + ٢
        assertEquals(prayer - 22 * 60_000L, LeaveMath.leaveAt(prayer, 20, 2))
        // صفر + صفر = وقت الصلاة نفسه
        assertEquals(prayer, LeaveMath.leaveAt(prayer, 0, 0))
    }

    @Test
    fun choicesAreMinutesNotMetres() {
        assertTrue("دقايق المشي لازم تبقى دقايق", LeaveMath.WALK_CHOICES.all { it in 1..120 })
        assertTrue("الهامش دقايق", LeaveMath.MARGIN_CHOICES.all { it in 1..60 })
        assertTrue(LeaveMath.DEFAULT_WALK in LeaveMath.WALK_CHOICES)
        assertTrue(LeaveMath.DEFAULT_MARGIN in LeaveMath.MARGIN_CHOICES)
    }
}
