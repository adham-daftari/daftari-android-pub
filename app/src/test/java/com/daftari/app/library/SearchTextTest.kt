package com.daftari.app.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** البحث لازم يلاقي الرمز من العبارة والعبارة من الرمز، وميفرّقش بين علامات مختلفة. */
class SearchTextTest {

    @Test fun spelledPhraseFindsTheLigature() {
        val page = "قال رسول الله \uFDFA: إنما الأعمال بالنيات"
        assertTrue("البحث بالعبارة لازم يلاقي الرمز", SearchText.norm(page).contains(SearchText.norm("صلى الله عليه وسلم")))
        assertTrue("البحث بالرمز لازم يلاقي نفسه", SearchText.norm(page).contains(SearchText.norm("\uFDFA")))
    }

    @Test fun everyHonorificExpandsToItsOwnPhrase() {
        for ((ch, phrase) in SearchText.HONORIFICS) {
            assertEquals("الرمز $ch لازم يتوسّع لعبارته", SearchText.norm(phrase), SearchText.norm(ch.toString()))
        }
        assertTrue("عدد العلامات المتوقعة 13", SearchText.HONORIFICS.size == 13)
    }

    @Test fun differentHonorificsDoNotCollide() {
        val radhi = SearchText.norm("\uFD41")
        val salat = SearchText.norm("\uFDFA")
        assertFalse("الترضي ما ينفعش يتطابق مع التصلية", radhi == salat)
        val text = "عن ابن عمر \uFD41 قال"
        assertFalse("البحث بالتصلية ما يلاقيش صفحة فيها ترضي بس", SearchText.norm(text).contains(salat))
        assertTrue("البحث بالترضي يلاقيها", SearchText.norm(text).contains(radhi))
    }

    @Test fun harakatAndLetterVariantsStillNormalise() {
        assertEquals(SearchText.norm("صلى الله عليه وسلم"), SearchText.norm("صَلَّى اللَّهُ عَلَيْهِ وَسَلَّمَ"))
        assertEquals(SearchText.norm("اسلام"), SearchText.norm("إسلام"))
    }
}
