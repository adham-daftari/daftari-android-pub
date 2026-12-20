package com.daftari.app

import com.daftari.app.build.quran.Qa078Words
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** الدفعة الرابعة: ٠٠٧٨ «لغة القرآن» — عدّ المفردات من نص المصحف. */
class StreamBQuranTest4 {

    @Test fun diacriticsAndTatweelAreRemovedForCountingOnly() {
        assertEquals("الرحمن", Qa078Words.bare("ٱلرَّحۡمَٰنِ"))
        assertEquals("بسم", Qa078Words.bare("بـــسم"))
    }

    @Test fun singleLettersAndForeignTextAreNotWords() {
        assertFalse(Qa078Words.isWord("و"))
        assertFalse(Qa078Words.isWord("abc"))
        assertTrue(Qa078Words.isWord("الله"))
        assertTrue(Qa078Words.isWord("صلاة"))
    }

    @Test fun verseMarksSplitWords() {
        val words = Qa078Words.split("قل هو الله أحد ۖ الله الصمد")
        assertEquals(listOf("قل", "هو", "الله", "أحد", "الله", "الصمد"), words)
    }

    @Test fun repeatedWordsAreCountedAfterNormalisation() {
        val c = Qa078Words.count(listOf("الله الرحمن", "الله الرحيم"))
        assertEquals("الله" to 2, c[0])
    }

    @Test fun tiesKeepFirstAppearanceOrder() {
        val c = Qa078Words.count(listOf("كتاب قلم", "قلم كتاب"))
        assertEquals(listOf("كتاب", "قلم"), c.map { it.first })
    }

    @Test fun limitCapsTheResult() {
        assertEquals(2, Qa078Words.count(listOf("كتاب قلم نحو صرف"), 2).size)
        assertTrue(Qa078Words.count(listOf("كتاب قلم"), 0).isEmpty())
    }
}
