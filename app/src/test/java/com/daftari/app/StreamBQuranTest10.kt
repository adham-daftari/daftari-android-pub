package com.daftari.app

import com.daftari.app.build.quran.Qa084Goals
import com.daftari.app.build.quran.Qa461Stats
import com.daftari.app.build.quran.Qa489Quiz
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** الدفعة التاسعة: ٠٤٨٩ تدريب ذاكرة الصفحة · ٠٠٨٤ أهداف طويلة المدى · ٠٤٦١ إحصاءات. */
class StreamBQuranTest10 {

    // ------------------------------------------------ 0489

    private val items = listOf(
        Qa489Quiz.Item("البقرة", 255, 42, "أول الصفحة"),
        Qa489Quiz.Item("يس", 5, 440, "وسط")
    )

    @Test fun questionsAlternateDirectionAndWrap() {
        assertEquals(false, Qa489Quiz.make(items, 0)!!.reversed)
        assertEquals(true, Qa489Quiz.make(items, 1)!!.reversed)
        assertEquals("البقرة", Qa489Quiz.make(items, 2)!!.item.sura)
        assertEquals("يس", Qa489Quiz.make(items, 3)!!.item.sura)
        assertNull(Qa489Quiz.make(emptyList(), 0))
    }

    @Test fun pageMustMatchExactly() {
        val ask = Qa489Quiz.make(items, 0)!!
        assertTrue(Qa489Quiz.checkPage(ask, 42))
        assertFalse("صفحة قريبة (±١) مش إجابة صح", Qa489Quiz.checkPage(ask, 43))
    }

    @Test fun spotIgnoresOuterSpacesOnly() {
        val ask = Qa489Quiz.make(items, 0)!!
        assertTrue(Qa489Quiz.checkSpot(ask, "  أول الصفحة  "))
        assertFalse(Qa489Quiz.checkSpot(ask, "اول الصفحه"))
    }

    @Test fun percentHandlesZeroAttempts() {
        assertEquals(0, Qa489Quiz.percent(0, 0))
        assertEquals(50, Qa489Quiz.percent(1, 2))
        assertEquals(100, Qa489Quiz.percent(9, 4))
    }

    // ------------------------------------------------ 0084

    @Test fun percentOfSteps() {
        assertEquals(0, Qa084Goals.percent(0, 0))
        assertEquals(50, Qa084Goals.percent(3, 6))
        assertEquals(100, Qa084Goals.percent(9, 6))
        assertEquals(0, Qa084Goals.percent(-3, 6))
    }

    @Test fun daysLeftRoundsUp() {
        assertEquals(0, Qa084Goals.daysLeft(10, 10, 3))
        assertEquals(1, Qa084Goals.daysLeft(9, 10, 3))
        assertEquals(2, Qa084Goals.daysLeft(4, 10, 3))
        assertEquals(10, Qa084Goals.daysLeft(0, 10, 1))
    }

    @Test fun perDayZeroDoesNotDivideByZero() {
        assertEquals(10, Qa084Goals.daysLeft(0, 10, 0))
        assertEquals(0, Qa084Goals.daysLeft(10, 10, 0))
    }

    @Test fun finishedNeedsPositiveSteps() {
        assertFalse(Qa084Goals.finished(0, 0))
        assertTrue(Qa084Goals.finished(5, 5))
        assertTrue(Qa084Goals.finished(9, 5))
    }

    // ------------------------------------------------ 0461

    private val text = "قل هو الله أحد ۖ الله الصمد"

    @Test fun wordsAreSplitOnVerseMarksAndBared() {
        assertEquals(listOf("قل", "هو", "الله", "أحد", "الله", "الصمد"), Qa461Stats.words(text))
        assertEquals("الصمد", Qa461Stats.bare("الصَّمَد"))
    }

    @Test fun topWordsOrdersByCountThenFirstAppearance() {
        val t = Qa461Stats.topWords(text, 3)
        assertEquals("الله" to 2, t[0])
        assertEquals(listOf("قل", "هو"), t.drop(1).map { it.first })
    }

    @Test fun lettersCountOnlyArabicLetters() {
        val m = Qa461Stats.letters("قل هو 123")
        assertEquals(1, m['ق'])
        assertEquals(1, m['ل'])
        assertFalse(m.containsKey('1'))
    }

    @Test fun averageWordLengthIsZeroForEmptyText() {
        assertEquals(0.0, Qa461Stats.avgWordLen(""), 0.0001)
        assertEquals(4.5, Qa461Stats.avgWordLen("الله الصمد"), 0.0001) // ٤ و٥
    }
}
