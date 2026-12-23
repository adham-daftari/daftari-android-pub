package com.daftari.app

import com.daftari.app.build.quran.Qa324Match
import com.daftari.app.build.quran.Qa332Review
import com.daftari.app.build.quran.Qa433Levels
import com.daftari.app.build.quran.Qa466Puzzle
import com.daftari.app.build.quran.Sm2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ٢٣ ديسمبر ٢٠٢٦ — المسابقة · الدروس · المستويات · الألغاز. */
class StreamBQuranTest15 {

    // ── المسابقة العائلية ──────────────────────────────────
    @Test fun familyRoundDoesNotCloseDailyChallenge() {
        // القديمة: finishRound كان بيكتب في q324d دايمًا، فالجولة العائلية بتقفل تحدّي اليوم
        val oldDailyDays = listOf("2026-12-23")   // اتكتبت من جولة عائلية
        assertFalse("القديمة: التحدّي مقفول غلط", oldDailyDays.none { it == "2026-12-23" })
        // الجديدة: القرار على أيام تحدّي اليوم نفسه
        assertTrue(Qa324Match.dailyAvailable(emptyList(), "2026-12-23"))
        assertFalse(Qa324Match.dailyAvailable(listOf("2026-12-23"), "2026-12-23"))
        assertTrue("يوم تاني ما بيقفلش النهارده", Qa324Match.dailyAvailable(listOf("2026-12-22"), "2026-12-23"))
    }

    @Test fun certificateRejectsImpossibleScore() {
        assertNull(Qa324Match.certificateError("أحمد", 7, 10))
        assertEquals("الاسم مطلوب.", Qa324Match.certificateError("  ", 7, 10))
        assertEquals("النتيجة من كام لازم يكون أكبر من صفر.", Qa324Match.certificateError("أحمد", 0, 0))
        assertEquals("الدرجة لازم تكون بين 0 و5.", Qa324Match.certificateError("أحمد", 7, 5))
        assertEquals("الدرجة لازم تكون بين 0 و5.", Qa324Match.certificateError("أحمد", -1, 5))
        assertNull("٠ من ٥ شهادة صالحة", Qa324Match.certificateError("أحمد", 0, 5))
    }

    @Test fun winnerAndTurns() {
        assertEquals("الفريق أ", Qa324Match.winner(5, 3))
        assertEquals("الفريق ب", Qa324Match.winner(2, 4))
        assertNull("تعادل", Qa324Match.winner(3, 3))
        assertEquals(1, Qa324Match.nextTeam(0))
        assertEquals(0, Qa324Match.nextTeam(1))
        assertEquals("الفريق أ: 3 · الفريق ب: 3 · تعادل", Qa324Match.resultLine(3, 3))
        assertEquals(50, Qa324Match.percent(5, 10))
        assertEquals(0, Qa324Match.percent(5, 0))
        assertEquals(100, Qa324Match.percent(12, 10))
    }

    // ── الدروس: SM-2 وقاعدة الاستحقاق ──────────────────────
    @Test fun sm2KnownValues() {
        // مرجع SM-2: q=5 أول مرة → ١ يوم، ef 2.6
        val a = Sm2.next(2.5, 0, 0, 5)
        assertEquals(1, a.third)
        assertEquals(1, a.second)
        assertEquals(2.6, a.first, 0.001)
        // q=4 → ef ثابت
        val b = Sm2.next(2.5, 0, 0, 4)
        assertEquals(2.5, b.first, 0.001)
        // التاني → ٦ أيام
        assertEquals(6, Sm2.next(2.5, 1, 1, 4).third)
        // q<3 → إعادة من الأول
        val c = Sm2.next(2.5, 5, 30, 2)
        assertEquals(0, c.second)
        assertEquals(1, c.third)
        // الأرضية 1.3
        var ef = 2.5
        repeat(20) { ef = Sm2.next(ef, 0, 0, 3).first }
        assertTrue("ef ما بينزلش تحت 1.3", ef >= 1.3 - 1e-9)
    }

    @Test fun dueRuleIsDateNotString() {
        assertTrue(Qa332Review.isDue("2026-12-23", "2026-12-23"))
        assertTrue(Qa332Review.isDue("2026-12-22", "2026-12-23"))
        assertFalse(Qa332Review.isDue("2026-12-24", "2026-12-23"))
        // القديمة: نص فاضي أو «قريب» كان بيقارن نصيًا ويفضل مخفي
        assertTrue("تاريخ مش صالح = مستحق", Qa332Review.isDue("", "2026-12-23"))
        assertTrue(Qa332Review.isDue("قريب", "2026-12-23"))
        assertFalse("تاريخ النهارده نفسه مش صالح", Qa332Review.isDue("2026-12-23", "مش تاريخ"))
    }

    @Test fun reviewMovesDueForward() {
        val st = Qa332Review.initial("2026-12-23")
        assertEquals("درس جديد مستحق النهارده", "2026-12-23", st.due)
        assertTrue(Qa332Review.isDue(st.due, "2026-12-23"))
        val r1 = Qa332Review.applyReview(st, 5, "2026-12-23")
        assertEquals("أول مراجعة بكرة", "2026-12-24", r1.due)
        assertFalse(Qa332Review.isDue(r1.due, "2026-12-23"))
        val r2 = Qa332Review.applyReview(r1, 4, "2026-12-24")
        assertEquals("تاني مراجعة بعد ٦ أيام", "2026-12-30", r2.due)
        val r3 = Qa332Review.applyReview(r2, 2, "2026-12-30")
        assertEquals("رسوب يرجّعه بكرة", "2026-12-31", r3.due)
    }

    // ── المستويات ───────────────────────────────────────────
    @Test fun accuracyAndDistractors() {
        assertEquals(0, Qa433Levels.accuracy(0, 0))
        assertEquals(60, Qa433Levels.accuracy(3, 5))
        assertEquals(100, Qa433Levels.accuracy(9, 5))
        assertEquals("لسه", Qa433Levels.accuracyLabel(0, 0))
        assertEquals("50%", Qa433Levels.accuracyLabel(1, 2))
        for (probe in 0 until 28) {
            val d = Qa433Levels.distractors(probe, 28)
            assertEquals(2, d.size)
            assertTrue("مختلف عن الصح", d.none { it == probe })
            assertTrue("مختلفين عن بعض", d[0] != d[1])
            assertTrue("جوّه الحدود", d.all { it in 0 until 28 })
            assertEquals(3, Qa433Levels.options(probe, 28).size)
        }
        // حجم صغير: ما يكرّرش
        assertTrue(Qa433Levels.distractors(0, 2, 2).size <= 1)
        assertTrue(Qa433Levels.distractors(0, 1).isEmpty())
        assertEquals(0, Qa433Levels.nextProbe(27, 28))
    }

    // ── الألغاز ────────────────────────────────────────────
    @Test fun puzzleReportsPlacedAndSkipped() {
        val words = listOf("علم", "نور", "قلب", "كلمةطويلةجدامشهتدخل")
        val p = Qa466Puzzle.build(words, 8, 42L)
        assertEquals(8, p.size)
        assertTrue("الكلمة الطويلة اتخطّت ومعلنة", p.skipped.contains("كلمةطويلةجدامشهتدخل"))
        assertTrue("فيه كلمات اتركبت", p.placed.isNotEmpty())
        assertEquals("كل كلمة إما اتركبت أو اتخطّت", words.size, p.placed.size + p.skipped.size)
        for (w in p.placed) assertTrue("«" + w + "» لازم تكون في الشبكة", p.contains(w))
    }

    @Test fun sameSeedSamePuzzle() {
        val a = Qa466Puzzle.build(listOf("علم", "نور"), 8, 7L)
        val b = Qa466Puzzle.build(listOf("علم", "نور"), 8, 7L)
        assertEquals(a.placed, b.placed)
        for (r in 0 until a.size) for (c in 0 until a.size) assertEquals(a.grid[r][c], b.grid[r][c])
        val c1 = Qa466Puzzle.build(listOf("علم", "نور"), 8, 8L)
        assertTrue("بذرة تانية = شبكة تانية", c1.grid[0].joinToString("") != a.grid[0].joinToString(""))
    }

    @Test fun gridIsFullAndInBounds() {
        val p = Qa466Puzzle.build(listOf("ا", "ب", "ت"), 5, 1L)
        for (r in 0 until p.size) for (c in 0 until p.size) assertTrue("خلية فاضية", p.grid[r][c] != ' ')
        assertFalse("كلمة أطول من الشبكة مش موجودة", p.contains("كلمةأطولمنالشبكة"))
    }
}
