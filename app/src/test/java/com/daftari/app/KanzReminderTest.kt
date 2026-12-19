package com.daftari.app

import com.daftari.app.tools.KanzReminder
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

/**
 * حساب وقت التذكير اليومي لورد «الكنز».
 * التذكير واحد في اليوم، والوقت اللي يختاره المستخدم هو اللي بيتحسب، مش وقت ثابت من عندنا.
 */
class KanzReminderTest {
    private val zone = TimeZone.getTimeZone("Africa/Cairo")

    private fun at(y: Int, mo: Int, d: Int, h: Int, mi: Int): Long =
        Calendar.getInstance(zone).apply {
            clear(); set(y, mo - 1, d, h, mi, 0)
        }.timeInMillis

    private fun hm(ms: Long): String {
        val c = Calendar.getInstance(zone); c.timeInMillis = ms
        return String.format(java.util.Locale.ROOT, "%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
    }

    private fun day(ms: Long): Int {
        val c = Calendar.getInstance(zone); c.timeInMillis = ms
        return c.get(Calendar.DAY_OF_MONTH)
    }

    @Test fun laterTodayWhenTimeHasNotPassed() {
        val now = at(2026, 12, 10, 6, 0)
        val next = KanzReminder.nextFire(now, 6 * 60 + 30, zone)
        assertEquals("06:30", hm(next))
        assertEquals(10, day(next))
    }

    @Test fun tomorrowWhenTimeAlreadyPassed() {
        val now = at(2026, 12, 10, 9, 0)
        val next = KanzReminder.nextFire(now, 6 * 60 + 30, zone)
        assertEquals("06:30", hm(next))
        assertEquals("بعد ما فات الوقت يبقى بكرة", 11, day(next))
    }

    @Test fun exactlyNowGoesToTomorrow() {
        val now = at(2026, 12, 10, 6, 30)
        val next = KanzReminder.nextFire(now, 6 * 60 + 30, zone)
        assertEquals(11, day(next))
    }

    @Test fun midnightIsValidAndNextDay() {
        val now = at(2026, 12, 10, 0, 0)
        val next = KanzReminder.nextFire(now, 0, zone)
        assertEquals("00:00", hm(next))
        assertEquals(11, day(next))
        assertTrue(KanzReminder.valid(0))
        assertTrue(KanzReminder.valid(1439))
    }

    @Test fun offIsNotValid() {
        assertFalse("المقفول مش وقت", KanzReminder.valid(KanzReminder.OFF))
        assertFalse(KanzReminder.valid(1440))
        assertFalse(KanzReminder.valid(-5))
    }

    @Test fun labelUsesWesternOrArabicDigits() {
        assertEquals("06:30", KanzReminder.label(6 * 60 + 30, false))
        assertEquals("٠٦:٣٠", KanzReminder.label(6 * 60 + 30, true))
    }
}
