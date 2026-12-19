package com.daftari.app.library

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * مطابقة البحث الموحّدة: كلمات كاملة، تطبيع على الطرفين، وسوابق التعريف.
 *
 * العيب اللي التست ده بيحرسه (١٩ ديسمبر ٢٠٢٦): البحث كان `body.contains(needle)`،
 * فـ«بالمد» رجّعت ١٤٥ نتيجة كلها «بالمدينة»، و«يتوضا» رجعت صفر والحديث فيه «يتوضأ».
 */
class SearchMatchTest {

    private val hadith = "أَنَّ رَسُولَ اللَّهِ صلى الله عليه وسلم قَالَ: إِذَا تَوَضَّأَ أَحَدُكُمْ " +
        "فَلْيَجْعَلْ فِي أَنْفِهِ، ثُمَّ لِيَنْثُرْ، وَكَانَ يَتَوَضَّأُ بِالْمُدِّ"
    private val madina = "وَالْمَسْجِدُ فِي الْمَدِينَةِ بَيْنَ الْجَبَلَيْنِ"
    private val madinaPref = "قَالَ: بِالْمَدِينَةِ كَذَا وَكَذَا"

    @Test fun shortNeedleDoesNotMatchInsideLongerWord() {
        assertFalse("«مد» ما تلاقيش «المدينة»", SearchText.matches(madina, "مد"))
        assertFalse("«بالمد» ما ترجّعش «بالمدينة»", SearchText.matches(madina, "بالمد"))
        assertFalse("«مدين» ما تلاقيش «المدينة»", SearchText.matches(madina, "مدين"))
    }

    @Test fun hamzaAndAlefVariantsMatch() {
        assertTrue("«يتوضا» تلاقي «يتوضأ»", SearchText.matches(hadith, "يتوضا"))
        assertTrue("«يتوضا بالمد» ترجّع الحديث", SearchText.matches(hadith, "يتوضا بالمد"))
        assertTrue("«صلاة» تلاقي «الصلاة»", SearchText.matches("أَقِيمُوا الصَّلَاةَ", "صلاة"))
        assertTrue("«مكه» تلاقي «مكة»", SearchText.matches("بِأَنَّهُ فِي مَكَّةَ", "مكه"))
    }

    @Test fun definiteArticlePrefixesWorkBothWays() {
        assertTrue("«بالمدينة» تلاقي «المدينة»", SearchText.matches(madina, "بالمدينة"))
        assertTrue("«المدينة» تلاقي «بالمدينة»", SearchText.matches(madinaPref, "المدينة"))
        assertTrue("«للمدينة» تلاقي «المدينة»", SearchText.matches(madina, "للمدينة"))
        assertTrue("«وبالمدينة» تلاقي «المدينة»", SearchText.matches(madina, "وبالمدينة"))
        assertTrue("«كالمدينة» تلاقي «المدينة»", SearchText.matches(madina, "كالمدينة"))
        assertFalse("«له» ما تلاقيش «الله»", SearchText.matches("قال رسول الله", "له"))
    }

    @Test fun phraseMustBeAdjacent() {
        assertTrue("عبارة متجاورة تتطابق", SearchText.matches("يتوضأ بالمد", "يتوضا بالمد"))
        assertFalse("عبارة مش متجاورة ما تتطابقش", SearchText.matches("يتوضأ ثم بالمد", "يتوضا بالمد"))
        assertFalse("ترتيب مقلوب ما يتطابقش", SearchText.matches("بالمد يتوضأ", "يتوضا بالمد"))
    }

    @Test fun honorificLigatureMatchesItsPhrase() {
        assertTrue(SearchText.matches("قال رسول الله \uFDFA: إنما الأعمال بالنيات", "صلى الله عليه وسلم"))
        assertTrue(SearchText.matches("قال رسول الله صلى الله عليه وسلم", "\uFDFA"))
    }

    @Test fun quranicMarksAndDaggerAlefDoNotBlockTheMatch() {
        assertTrue("الضبط القرآني ما يمنعش المطابقة", SearchText.matches("ذَٰلِكَ ٱلْكِتَٰبُ", "ذلك الكتاب"))
        assertTrue("الألف الخنجرية تتطابق مع الألف المكتوبة", SearchText.matches("ٱلْكِتَٰبُ", "الكتاب"))
    }

    @Test fun numbersAndEmptyNeedle() {
        assertTrue(SearchText.matches("حديث 201 في البخاري", "201"))
        assertTrue("إبرة فاضية = كل حاجة", SearchText.matches("أي نص", "  "))
        assertFalse(SearchText.matches("", "مد"))
    }

    // ── مطابقة بداية الكلمة: لبحث آيات المصحف بس (قرار ١٩ ديسمبر ٢٠٢٦) ──

    private val rahman = "بِسْمِ ٱللَّهِ ٱلرَّحۡمَٰنِ ٱلرَّحِيمِ"

    @Test fun prefixMatchFindsWordBeginnings() {
        assertTrue("«الرحم» تلاقي «الرحمن»", SearchText.matchesPrefix(rahman, "الرحم"))
        assertTrue("«الرحم» تلاقي «الرحمة»", SearchText.matchesPrefix("وَرَحْمَتِي وَسِعَتْ", "الرحم"))
        assertTrue("«استغف» تلاقي «استغفر»", SearchText.matchesPrefix("فَٱسْتَغْفِرُوهُ", "استغف"))
        assertTrue("الكلمة الكاملة لسه شغالة", SearchText.matchesPrefix(rahman, "الرحمن"))
    }

    @Test fun prefixMatchStillStartsAtWordBoundary() {
        assertFalse("«مد» ما تلاقيش «المدينة»", SearchText.matchesPrefix(madina, "مد"))
        assertFalse("«حمن» ما تلاقيش «الرحمن»", SearchText.matchesPrefix(rahman, "حمن"))
        assertTrue("«مد» تلاقي الكلمة «مد» نفسها", SearchText.matchesPrefix("بالـ مد شيء", "مد"))
    }

    @Test fun wholeWordMatchIsUnchangedByThePrefixFeature() {
        assertFalse("البحث العادي: «الرحم» ما تلاقيش «الرحمن»", SearchText.matches(rahman, "الرحم"))
        assertFalse("البحث العادي: «مد» ما تلاقيش «المدينة»", SearchText.matches(madina, "مد"))
    }
}
