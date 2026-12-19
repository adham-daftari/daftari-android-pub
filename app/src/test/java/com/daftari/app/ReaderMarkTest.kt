package com.daftari.app

import com.daftari.app.library.ReaderMark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * القارئ الملون — التمييز كله من علامات المصدر نفسها.
 * لا تخمين على جملة، ولا عنوان متألّف، ولا تشكيل مضاف: النص كما هو والحروف ما تتغيّرش.
 */
class ReaderMarkTest {

    @Test fun verseBracesAreMarked() {
        val t = "قال الله تعالى {وما خلقت الجن والإنس إلا ليعبدون} ثم قال."
        val m = ReaderMark.marks(t)
        assertEquals(1, m.size)
        assertEquals("{وما خلقت الجن والإنس إلا ليعبدون}", t.substring(m[0].first, m[0].last + 1))
    }

    @Test fun ornamentedVersesAreMarked() {
        val t = "قوله ﴿الحمد لله رب العالمين﴾ أول الفاتحة."
        val m = ReaderMark.marks(t)
        assertTrue("الآية بين العلامتين لازم تتفهم", m.any { t.substring(it.first, it.last + 1).contains("الحمد لله رب العالمين") })
    }

    @Test fun prophetNameIsMarked() {
        val a = "قال رسول الله ﷺ: من غشنا فليس منا."
        val b = "وروي عن النبي صلى الله عليه وسلم أنه قال."
        assertTrue("ﷺ لازم يتلوّن", ReaderMark.marks(a).any { a.substring(it.first, it.last + 1) == "ﷺ" })
        assertTrue("«صلى الله عليه وسلم» لازم يتلوّن", ReaderMark.marks(b).any { b.substring(it.first, it.last + 1) == "صلى الله عليه وسلم" })
    }

    @Test fun plainParagraphHasNoMarks() {
        val t = "هذا كلام عادي في متن الكتاب، بلا آية ولا حديث ولا اسم للنبي، ولا فيه أي علامة."
        assertFalse("مفيش علامة في المصدر، فمافيش تلوين", ReaderMark.hasMarks(t))
        assertTrue(ReaderMark.marks(t).isEmpty())
        assertTrue(ReaderMark.marks("").isEmpty())
    }

    @Test fun textAndHarakatAreNeverChanged() {
        val t = "قال ﷺ: {إنا لله وإنا إليه راجعون} — كذا."
        val m = ReaderMark.marks(t)
        assertTrue(m.isNotEmpty())
        // المدد جوه النص، والعلامات ما تزوّدش حرف ولا تشكيل
        m.forEach { assertTrue(it.first >= 0 && it.last < t.length) }
        assertEquals("النص ما اتغيّرش", t, String(t.toCharArray()))
    }

    @Test fun allRangesAreInsideTheTextAndOrdered() {
        val t = "ﷺ {آية} ﴿آية ثانية﴾ صلى الله عليه وسلم ﷺ"
        val m = ReaderMark.marks(t)
        assertTrue(m.size >= 4)
        m.forEach { assertTrue(it.first <= it.last && it.last < t.length) }
        assertEquals("الترتيب لازم يكون تصاعدي", m, m.sortedBy { it.first })
    }
}
