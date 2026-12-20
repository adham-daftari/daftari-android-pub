package com.daftari.app

import com.daftari.app.build.quran.Qa171Halaqa
import com.daftari.app.build.quran.Qa280Search
import com.daftari.app.build.quran.Qa398Notes
import com.daftari.app.build.quran.Qa449Highlights
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** الدفعة الخامسة: ٠٣٩٨ دفتر التدبر · ٠٢٨٠ بحث الحديث · ٠٤٤٩ التظليل · ٠١٧١ حلقة التحفيظ. */
class StreamBQuranTest6 {

    // ------------------------------------------------ 0398 · دفتر التدبر

    @Test fun positionIsValidated() {
        assertNull(Qa398Notes.validate(2, 255, "ملاحظة"))
        assertEquals("السورة من 1 إلى 114.", Qa398Notes.validate(0, 1, "x"))
        assertEquals("السورة من 1 إلى 114.", Qa398Notes.validate(115, 1, "x"))
        assertEquals("رقم الآية لازم يكون موجب.", Qa398Notes.validate(1, 0, "x"))
        assertEquals("اكتب ملاحظتك.", Qa398Notes.validate(1, 1, "   "))
    }

    @Test fun tagsAreCountedAndOrdered() {
        val notes = listOf(
            Qa398Notes.Note(2, 1, "أ", "صبر", "2026-12-20"),
            Qa398Notes.Note(2, 2, "ب", "صبر", "2026-12-20"),
            Qa398Notes.Note(3, 1, "ج", "شكر", "2026-12-20"),
            Qa398Notes.Note(3, 2, "د", " ", "2026-12-20")
        )
        assertEquals(listOf("صبر", "شكر"), Qa398Notes.tags(notes))
    }

    @Test fun filterByTagAndAll() {
        val notes = listOf(
            Qa398Notes.Note(2, 1, "أ", "صبر", "d"),
            Qa398Notes.Note(3, 1, "ج", "شكر", "d")
        )
        assertEquals(1, Qa398Notes.filter(notes, "صبر").size)
        assertEquals(2, Qa398Notes.filter(notes, "").size)
        assertTrue(Qa398Notes.filter(notes, "مفيش").isEmpty())
    }

    @Test fun exportLineCarriesRefNoteTagAndDate() {
        assertEquals("البقرة 2:255 — آية الكرسي [توحيد] 2026-12-20",
            Qa398Notes.exportLine("البقرة 2:255", "آية الكرسي", "توحيد", "2026-12-20"))
        assertEquals("آل عمران 3:1 — بداية", Qa398Notes.exportLine("آل عمران 3:1", "بداية", "", ""))
    }

    // ------------------------------------------------ 0280 · بحث الحديث

    private val hadith = "قال رسول الله صلى الله عليه وسلم من غشنا فليس منا ومن غش فليس مني"

    @Test fun snippetCentresOnTheMatch() {
        val s = Qa280Search.snippet(hadith, "غشنا", window = 2)
        assertTrue(s.contains("غشنا"))
        assertTrue(s.startsWith("…"))
        assertTrue(s.endsWith("…"))
    }

    @Test fun snippetWithoutMatchShowsTheStart() {
        val s = Qa280Search.snippet(hadith, "زكاة", window = 2)
        assertTrue(s.startsWith("قال رسول"))
        assertFalse(s.startsWith("…"))
    }

    @Test fun emptyQueryGivesNoSnippet() {
        assertEquals("", Qa280Search.snippet(hadith, "  "))
        assertEquals("", Qa280Search.snippet("", "غشنا"))
    }

    @Test fun snippetIgnoresDiacriticsInTheMatch() {
        val s = Qa280Search.snippet("وَمَن يَتَّقِ اللَّهَ يَجْعَل لَّهُ مَخْرَجًا", "يتق")
        assertTrue(s.contains("يَتَّقِ"))
    }

    private fun assertFalse(b: Boolean) = org.junit.Assert.assertFalse(b)

    // ------------------------------------------------ 0449 · التظليل

    @Test fun unknownColorFallsBackToGold() {
        assertTrue(Qa449Highlights.known("green"))
        assertEquals("gold", Qa449Highlights.colorId("بنفسجي"))
        assertEquals("معنى فهمته", Qa449Highlights.meaning("green"))
    }

    @Test fun tagsAreTrimmedDedupedAndOrdered() {
        assertEquals(listOf("صبر", "شكر"), Qa449Highlights.tags(" صبر , شكر ,صبر, "))
        assertTrue(Qa449Highlights.tags("  ").isEmpty())
    }

    @Test fun cardBackFallsBackToThePosition() {
        assertEquals("ملاحظتي", Qa449Highlights.cardBack(" ملاحظتي ", "البقرة", 255))
        assertEquals("البقرة · آية 255", Qa449Highlights.cardBack("", "البقرة", 255))
    }

    @Test fun countsKeepEveryColourEvenAtZero() {
        val c = Qa449Highlights.countByColor(listOf("green", "green", "مجهول"))
        assertEquals(2, c["green"])
        assertEquals(1, c["gold"])
        assertEquals(0, c["blue"])
    }

    // ------------------------------------------------ 0171 · حلقة التحفيظ

    @Test fun totalIsTheAverageOfFourCriteria() {
        assertEquals(80, Qa171Halaqa.total(80, 80, 80, 80))
        assertEquals(75, Qa171Halaqa.total(100, 50, 100, 50))
        assertEquals(100, Qa171Halaqa.total(200, 100, 100, 100))
    }

    @Test fun scoresAreClamped() {
        assertEquals(0, Qa171Halaqa.score(-20))
        assertEquals(100, Qa171Halaqa.score(180))
    }

    @Test fun averageHandlesEmptyAndRoundsToOneDecimal() {
        assertEquals(0.0, Qa171Halaqa.average(emptyList()), 0.001)
        assertEquals(83.3, Qa171Halaqa.average(listOf(80, 90, 80)), 0.001)
    }

    @Test fun attendanceIsAPercentageOfStudents() {
        assertEquals(75, Qa171Halaqa.attendance(3, 4))
        assertEquals(0, Qa171Halaqa.attendance(0, 0))
        assertEquals(100, Qa171Halaqa.attendance(9, 4))
    }
}
