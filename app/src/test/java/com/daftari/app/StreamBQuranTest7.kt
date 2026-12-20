package com.daftari.app

import com.daftari.app.build.quran.Qa030Ulum
import com.daftari.app.build.quran.Qa441Session
import com.daftari.app.build.quran.Qa444Tajweed
import com.daftari.app.build.quran.Qa456Words
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** الدفعة السادسة: ٠٠٣٠ علوم الآية · ٠٤٤١ جلسة اليوم · ٠٤٤٤ تجويد بديل · ٠٤٥٦ كلماتي. */
class StreamBQuranTest7 {

    // ------------------------------------------------ 0030 · علوم الآية

    private val rows = listOf(
        Qa030Ulum.Row("gharib", "المفردة", "لسان العرب"),
        Qa030Ulum.Row("gharib", "بلا مصدر", ""),
        Qa030Ulum.Row("asbab", "سبب النزول", "صحيح البخاري")
    )

    @Test fun unknownKeyGivesNothingNotEverything() {
        assertTrue(Qa030Ulum.byKey(rows, "xyz").isEmpty())
        assertEquals(2, Qa030Ulum.byKey(rows, "gharib").size)
        assertEquals(2, Qa030Ulum.byKey(rows, " GHARIB ").size)
    }

    @Test fun byKeyIndexKeepsTheOriginalOrder() {
        assertEquals(listOf(0, 1), Qa030Ulum.byKeyIndex(rows, "gharib"))
        assertTrue(Qa030Ulum.byKeyIndex(rows, "nope").isEmpty())
    }

    @Test fun sourcelessRowsAreNotCounted() {
        assertEquals(2, Qa030Ulum.sourcedCount(rows))
        assertEquals(1, Qa030Ulum.sourced(Qa030Ulum.byKey(rows, "gharib")).size)
    }

    @Test fun boardCoversEveryKeyInOrder() {
        val b = Qa030Ulum.board(rows)
        assertEquals(Qa030Ulum.KEYS, b.map { it.first })
        assertEquals(1, b.first { it.first == "asbab" }.second.size)
        assertEquals(0, b.first { it.first == "waqf" }.second.size)
    }

    // ------------------------------------------------ 0441 · جلسة اليوم

    private val counts = intArrayOf(7, 286, 200) // فاتحة · بقرة · آل عمران

    @Test fun globalIndexMapsSuraAyahToAPosition() {
        assertEquals(1, Qa441Session.globalIndex(counts, 1, 1))
        assertEquals(8, Qa441Session.globalIndex(counts, 2, 1))
        assertEquals(493, Qa441Session.globalIndex(counts, 3, 200))
    }

    @Test fun positionsOutsideTheMushafAreRefused() {
        assertEquals(0, Qa441Session.globalIndex(counts, 0, 1))
        assertEquals(0, Qa441Session.globalIndex(counts, 4, 1))
        assertEquals(0, Qa441Session.globalIndex(counts, 1, 8))
        assertEquals(0, Qa441Session.globalIndex(intArrayOf(), 1, 1))
    }

    @Test fun locateIsTheInverseOfGlobalIndex() {
        assertEquals(2 to 1, Qa441Session.locate(counts, 8))
        assertEquals(3 to 200, Qa441Session.locate(counts, 493))
        assertEquals(1 to 1, Qa441Session.locate(counts, 0))
        assertEquals(3 to 200, Qa441Session.locate(counts, 999))
    }

    @Test fun dayStartIsStableAndWraps() {
        assertEquals(1, Qa441Session.dayStart(0, 5, 100))
        assertEquals(6, Qa441Session.dayStart(1, 5, 100))
        assertEquals(1, Qa441Session.dayStart(20, 5, 100))
        assertEquals(0, Qa441Session.dayStart(3, 0, 100))
        assertEquals(0, Qa441Session.dayStart(3, 5, 0))
    }

    @Test fun dayRangeWrapsAroundTheEnd() {
        assertEquals(96 to 100, Qa441Session.dayRange(19, 5, 100))
        val (a, b) = Qa441Session.dayRange(20, 5, 100)
        assertEquals(1, a)
        assertEquals(5, b)
    }

    // ------------------------------------------------ 0444 · تجويد بديل

    @Test fun everyRuleHasASymbol() {
        assertEquals("◌", Qa444Tajweed.symbol('h'))
        assertEquals("", Qa444Tajweed.symbol('z'))
        assertTrue(Qa444Tajweed.SYMBOLS.size >= 17)
    }

    @Test fun modeOutsideTheRangeFallsBackToColour() {
        assertEquals(0, Qa444Tajweed.mode(-1))
        assertEquals(0, Qa444Tajweed.mode(9))
        assertEquals(2, Qa444Tajweed.mode(2))
    }

    @Test fun unknownRuleIsHiddenInSymbolMode() {
        assertTrue(Qa444Tajweed.visible('h', 0))
        assertTrue(Qa444Tajweed.visible('h', 1))
        assertFalse(Qa444Tajweed.visible('z', 1))
        assertTrue(Qa444Tajweed.visible('z', 0))
    }

    // ------------------------------------------------ 0456 · كلماتي

    private val empty = emptyList<Qa456Words.Word>()

    @Test fun addingTheSameWordCountsItOnce() {
        val one = Qa456Words.add(empty, "الصبر", "البقرة", 45)
        val two = Qa456Words.add(one, " الصبر ", "", 0)
        assertEquals(1, two.size)
        assertEquals(2, two[0].hits)
        assertEquals("البقرة", two[0].sura)
    }

    @Test fun tatweelAndExtraSpacesDoNotMakeANewWord() {
        val one = Qa456Words.add(empty, "الـصبر", "", 0)
        val two = Qa456Words.add(one, "الصبر", "", 0)
        assertEquals(1, two.size)
        assertEquals(2, two[0].hits)
    }

    @Test fun blankWordIsIgnored() {
        assertEquals(0, Qa456Words.add(empty, "   ", "x", 1).size)
    }

    @Test fun topOrdersByHits() {
        var l = Qa456Words.add(empty, "أ", "", 0)
        l = Qa456Words.add(l, "ب", "", 0)
        l = Qa456Words.add(l, "ب", "", 0)
        assertEquals("ب", Qa456Words.top(l, 5)[0].text)
        assertEquals(1, Qa456Words.top(l, 1).size)
    }
}
