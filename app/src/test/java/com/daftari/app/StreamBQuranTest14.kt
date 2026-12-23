package com.daftari.app

import com.daftari.app.build.quran.Qa015Schedule
import com.daftari.app.build.quran.Qa016Badges
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

/** ٢٣ ديسمبر ٢٠٢٦ — مواعيد الدروس والإنجازات. */
class StreamBQuranTest14 {

    // ── المواعيد ────────────────────────────────────────────
    @Test fun oldStringSortPutEveningBeforeMorning() {
        // القديمة: sortedBy { "8:30" vs "20:00" } نصيًا → "20:00" الأول
        val old = listOf("8:30", "20:00").sorted()
        assertEquals(listOf("20:00", "8:30"), old)
        assertEquals(listOf("8:30", "20:00"), Qa015Schedule.sortTimes(listOf("20:00", "8:30")))
    }

    @Test fun invalidTimesAreRejectedNotClamped() {
        // القديمة: "25:99" كان بيتحفظ، وnextLesson بيحصره لـ23:59 بصمت
        assertNull(Qa015Schedule.parseTime("25:99"))
        assertNull(Qa015Schedule.parseTime("24:00"))
        assertNull(Qa015Schedule.parseTime("12:60"))
        assertNull(Qa015Schedule.parseTime(""))
        assertNull(Qa015Schedule.parseTime("بلا"))
        assertNull(Qa015Schedule.normalize("8:30:20"))
        assertEquals("08:30", Qa015Schedule.normalize("8:30"))
        assertEquals("20:00", Qa015Schedule.normalize("20"))
        assertEquals("05:07", Qa015Schedule.normalize("٥:٧"))
    }

    @Test fun minutesOfDayIsNumeric() {
        assertEquals(510, Qa015Schedule.minutesOfDay("8:30"))
        assertEquals(1200, Qa015Schedule.minutesOfDay("20:00"))
        assertNull(Qa015Schedule.minutesOfDay("xx"))
        // غير الصالح يروح الآخر مش الأول
        assertEquals(listOf("8:30", "20:00", "xx"), Qa015Schedule.sortTimes(listOf("xx", "20:00", "8:30")))
    }

    @Test fun dayIndexMatchesScreenOrder() {
        // ٢٠٢٦-١٢-٢٦ سبت
        assertEquals(0, Qa015Schedule.dayIndex(LocalDate.parse("2026-12-26")))
        assertEquals(1, Qa015Schedule.dayIndex(LocalDate.parse("2026-12-27")))  // أحد
        assertEquals(6, Qa015Schedule.dayIndex(LocalDate.parse("2027-01-01")))  // جمعة
    }

    @Test fun nextOccurrenceIsTheSoonestRealOne() {
        // السبت ٢٦ ديسمبر ٢٠٢٦ · ١٠:٠٠
        val now = LocalDateTime.parse("2026-12-26T10:00")
        // موعد السبت ١٢:٠٠ → النهارده
        assertEquals(LocalDateTime.parse("2026-12-26T12:00"), Qa015Schedule.nextOccurrence(now, 0, "12:00"))
        // موعد السبت ٠٩:٠٠ → الأسبوع الجاي
        assertEquals(LocalDateTime.parse("2027-01-02T09:00"), Qa015Schedule.nextOccurrence(now, 0, "09:00"))
        // موعد الأحد ٠٧:٠٠ → بكرة
        assertEquals(LocalDateTime.parse("2026-12-27T07:00"), Qa015Schedule.nextOccurrence(now, 1, "7:00"))
        // وقت غلط → مفيش
        assertNull(Qa015Schedule.nextOccurrence(now, 0, "25:00"))
        assertNull(Qa015Schedule.nextOccurrence(now, 9, "12:00"))
    }

    // ── الإنجازات ───────────────────────────────────────────
    @Test fun badgeOpensExactlyAtTarget() {
        val b = Qa016Badges.Badge("x", "قارئ", "15 جلسة", 14, 15)
        assertFalse("١٤ من ١٥ لسه مقفول", b.unlocked)
        assertEquals("14/15", b.label)
        assertTrue("١٥ من ١٥ مفتوح", b.copy(have = 15).unlocked)
        assertEquals("مفتوح", b.copy(have = 15).label)
        assertTrue("٢٠ من ١٥ مفتوح برضه", b.copy(have = 20).unlocked)
    }

    @Test fun progressNeverExceedsOneAndSurvivesZeroTarget() {
        val b = Qa016Badges.Badge("x", "t", "t", 3, 10)
        assertEquals(0.3f, b.progress, 0.001f)
        assertEquals(1f, b.copy(have = 50).progress, 0.001f)
        // القديمة: have/need على need = 0 → قسمة على صفر
        assertEquals(1f, b.copy(need = 0, have = 0).progress, 0.001f)
        assertFalse("هدف صفر مش إنجاز", b.copy(need = 0, have = 5).unlocked)
    }

    @Test fun unlockedCountAndPercent() {
        val list = listOf(
            Qa016Badges.Badge("a", "a", "", 5, 5),
            Qa016Badges.Badge("b", "b", "", 4, 5),
            Qa016Badges.Badge("c", "c", "", 0, 3),
            Qa016Badges.Badge("d", "d", "", 9, 9)
        )
        assertEquals(2, Qa016Badges.unlockedCount(list))
        assertEquals(50, Qa016Badges.unlockedPercent(list))
        assertEquals(0, Qa016Badges.unlockedPercent(emptyList()))
    }

    @Test fun streakCountsBackFromTodayOrYesterday() {
        val days = setOf("2026-12-23", "2026-12-22", "2026-12-21", "2026-12-19")
        assertEquals(3, Qa016Badges.streak(days, "2026-12-23"))
        assertEquals("نشاط امبارح بس = ١", 1, Qa016Badges.streak(setOf("2026-12-22"), "2026-12-23"))
        assertEquals("نشاط قديم مقطوع = ٠", 0, Qa016Badges.streak(setOf("2026-12-19"), "2026-12-23"))
        assertEquals(0, Qa016Badges.streak(emptySet(), "2026-12-23"))
        assertEquals(0, Qa016Badges.streak(days, "مش تاريخ"))
    }
}
