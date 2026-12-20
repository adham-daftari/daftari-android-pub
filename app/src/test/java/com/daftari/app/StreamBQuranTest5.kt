package com.daftari.app

import com.daftari.app.build.quran.Qa003Select
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * QURAN-03: قرار التحديد من المصحف — إحداثي → كلمة → آية → نص.
 * سلوك اللمس نفسه بيتأكد بلقطة من الباني؛ اللي هنا هو القرار.
 */
class StreamBQuranTest5 {

    private val widths = floatArrayOf(100f, 60f, 40f) // الكلمة الأولى على اليمين
    private val total = 200f

    @Test fun firstWordIsOnTheRight() {
        assertEquals(0, Qa003Select.wordAt(150f, widths, total))
        assertEquals(0, Qa003Select.wordAt(200f, widths, total))
    }

    @Test fun middleAndLastWordsResolve() {
        // الكلمة ٠ بتمتد من ٢٠٠ لـ١٠٠ · الكلمة ١ من ١٠٠ لـ٤٠ · الكلمة ٢ من ٤٠ لـ٠
        assertEquals(1, Qa003Select.wordAt(70f, widths, total))
        assertEquals(2, Qa003Select.wordAt(30f, widths, total))
    }

    @Test fun outsideTheLineGivesNoWord() {
        assertEquals(-1, Qa003Select.wordAt(-5f, widths, total))
        assertEquals(-1, Qa003Select.wordAt(260f, widths, total))
        assertEquals(-1, Qa003Select.wordAt(10f, floatArrayOf(), total))
    }

    @Test fun decorativeWordsHaveNoAya() {
        val ayahs = listOf(listOf(1, 1, -1))
        assertEquals(1, Qa003Select.ayaAt(ayahs, 0, 0))
        assertNull(Qa003Select.ayaAt(ayahs, 0, 2))
        assertNull(Qa003Select.ayaAt(ayahs, 5, 0))
    }

    private val words = listOf(
        listOf("قل", "هو", "الله", "أحد"),
        listOf("الله", "الصمد")
    )
    private val ayahs = listOf(
        listOf(1, 1, 1, 1),
        listOf(2, 2)
    )

    @Test fun ayaTextJoinsWordsAcrossLines() {
        assertEquals("الله الصمد", Qa003Select.ayaText(words, ayahs, 2))
        assertEquals("قل هو الله أحد", Qa003Select.ayaText(words, ayahs, 1))
    }

    @Test fun singleWordSelectionIsItsAya() {
        val from = Qa003Select.WordRef(0, 0, 1)
        assertEquals("قل هو الله أحد", Qa003Select.selection(words, ayahs, from, from))
    }

    @Test fun selectionAcrossAyasCoversBothDirections() {
        val a = Qa003Select.WordRef(0, 0, 1)
        val b = Qa003Select.WordRef(1, 1, 2)
        assertEquals("قل هو الله أحد الله الصمد", Qa003Select.selection(words, ayahs, a, b))
        assertEquals("قل هو الله أحد الله الصمد", Qa003Select.selection(words, ayahs, b, a))
    }

    @Test fun selectingANonAyaWordGivesNothing() {
        val a = Qa003Select.WordRef(0, 2, -1)
        val b = Qa003Select.WordRef(1, 1, 2)
        assertEquals("", Qa003Select.selection(words, ayahs, a, b))
    }

    @Test fun refIsSuraColonAya() {
        assertEquals("112:2", Qa003Select.ref(112, 2))
    }
}
