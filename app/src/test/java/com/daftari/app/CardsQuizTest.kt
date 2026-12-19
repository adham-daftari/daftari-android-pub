package com.daftari.app

import com.daftari.app.library.CardsQuiz
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** KNOW-76: اختيار عشوائي بلا تكرار، قابل لإعادة الإنتاج، وحكم آلي واحد بس. */
class CardsQuizTest {

    private fun card(i: Int) = CardsQuiz.QuizCard("c$i", "سؤال $i", "جواب $i")

    private val cards = (1..20).map { card(it) }

    @Test
    fun picksRequestedCountWithoutRepeats() {
        val items = CardsQuiz.pick(cards, count = 7, seed = 42)
        assertEquals(7, items.size)
        assertEquals("فيه تكرار", 7, items.map { it.card.id }.toSet().size)
    }

    @Test
    fun sameSeedGivesSameSession() {
        val a = CardsQuiz.pick(cards, 5, seed = 7).map { it.card.id }
        val b = CardsQuiz.pick(cards, 5, seed = 7).map { it.card.id }
        assertEquals(a, b)
    }

    @Test
    fun differentSeedsGiveDifferentOrder() {
        val a = CardsQuiz.pick(cards, 10, seed = 1).map { it.card.id }
        val b = CardsQuiz.pick(cards, 10, seed = 2).map { it.card.id }
        assertTrue("نفس الترتيب لبذرتين مختلفتين — الاختيار مش عشوائي", a != b)
    }

    @Test
    fun countLargerThanPoolReturnsWholePool() {
        val small = listOf(card(1), card(2))
        assertEquals(2, CardsQuiz.pick(small, count = 50, seed = 3).size)
    }

    @Test
    fun emptyOrBlankCardsAreIgnored() {
        val withBlank = cards + CardsQuiz.QuizCard("x", "  ", "جواب")
        val items = CardsQuiz.pick(withBlank, count = 20, seed = 5)
        assertTrue("بطاقة فاضية دخلت الاختبار", items.none { it.card.id == "x" })
        assertEquals(0, CardsQuiz.pick(emptyList(), 5, 1).size)
    }

    @Test
    fun questionAndAnswerComeFromTheCardItself() {
        val items = CardsQuiz.pick(cards, 3, seed = 9)
        for (it in items) {
            assertEquals(it.card.prompt, it.asked)
            assertEquals(it.card.answer, it.answer)
        }
    }

    @Test
    fun normalizationIgnoresHarakatTatweelAndAlefForms() {
        assertEquals(CardsQuiz.normalize("أَحْـمَد"), CardsQuiz.normalize("احمد"))
        assertEquals(CardsQuiz.normalize("مُحَمَّدٌ"), CardsQuiz.normalize("محمد"))
        assertEquals(CardsQuiz.normalize("صلاة  الفجر"), CardsQuiz.normalize("صلاه الفجر"))
    }

    @Test
    fun onlyExactNormalizedMatchCounts() {
        assertEquals(CardsQuiz.Verdict.MATCH, CardsQuiz.grade("النية", "النِّيَّة"))
        assertEquals(CardsQuiz.Verdict.REVIEW, CardsQuiz.grade("النية", "الإخلاص"))
        assertEquals(CardsQuiz.Verdict.REVIEW, CardsQuiz.grade("   ", "النية"))
    }
}
