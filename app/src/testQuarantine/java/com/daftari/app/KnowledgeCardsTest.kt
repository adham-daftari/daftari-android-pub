package com.daftari.app

import com.daftari.app.tools.KnowledgeCards
import com.daftari.app.tools.KnowledgeCards.Card
import com.daftari.app.tools.KnowledgeCards.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** بطاقات المعرفة المصغّرة (ضياء، بند ٦). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class KnowledgeCardsTest {

    @Test fun deckTurnsAndWraps() {
        assertEquals(1, KnowledgeCards.step(0, 1, 5))
        assertEquals(0, KnowledgeCards.step(4, 1, 5))
        assertEquals(4, KnowledgeCards.step(0, -1, 5))
        assertEquals(0, KnowledgeCards.step(0, 1, 0))
    }

    @Test fun unverifiedCardCannotBeShared() {
        val c = Card("a", Kind.AYAH, "نص", "", false)
        assertFalse(KnowledgeCards.shareable(c))
        assertTrue(KnowledgeCards.blockedReason(c).contains("لم يُضف بعد"))
    }

    @Test fun verifiedCardWithSourceIsShareable() {
        val c = Card("b", Kind.FACT, "عدد الرسوم", "سجل الرسوم", true, "40", "محتسب من السجل")
        assertTrue(KnowledgeCards.shareable(c))
        assertEquals("", KnowledgeCards.blockedReason(c))
    }

    @Test fun cardWithNumberNeedsHowItWasComputed() {
        val withNumber = Card("c", Kind.FACT, "عدد", "سجل", true, "40", null)
        assertTrue(KnowledgeCards.needsHow(withNumber))
        assertFalse("بطاقة فيها رقم من غير شرح ما ينفعش تتعرض", KnowledgeCards.valid(withNumber))
        val explained = withNumber.copy(numberHow = "محتسب من السجل")
        assertTrue(KnowledgeCards.valid(explained))
    }

    @Test fun seedDeckHasOnlyRealCards() {
        val deck = KnowledgeCards.seed(40)
        assertTrue("كل بطاقة فيها رقم لازم يكون ليها شرح", deck.all { KnowledgeCards.valid(it) })
        assertTrue("مفيش كروت فاضية في الرزمة", deck.all { KnowledgeCards.shareable(it) })
        assertTrue(deck.any { it.number == "40" })
    }

    @Test fun pendingMaterialIsOneHonestLineNotEmptyCards() {
        val deck = KnowledgeCards.seed(40)
        assertTrue("البطاقات المستنية مش كروت في الرزمة", deck.none { it.kind in KnowledgeCards.PENDING_KINDS })
        val note = KnowledgeCards.pendingNote()
        assertTrue(note.contains("٤") || note.contains("4"))
        assertTrue(note.contains("مستنية مراجعة"))
        assertTrue(note.contains("مش هتظهر"))
    }

    @Test fun savedCardsKeepInsertionOrder() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val prefs = com.daftari.app.data.Prefs(ctx)
        prefs.saveCardOrdered("illus-count"); prefs.saveCardOrdered("x2"); prefs.saveCardOrdered("illus-count")
        val saved = prefs.savedCards()
        assertEquals(listOf("illus-count", "x2"), saved)
        assertTrue(prefs.cardSaved("x2"))
    }
}
