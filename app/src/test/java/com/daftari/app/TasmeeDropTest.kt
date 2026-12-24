package com.daftari.app

import com.daftari.app.tasmee.TasmeeDrop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ٢٤ ديسمبر ٢٠٢٦ — **وضع الإخفاء: الكلمة اللي اتقالت تسقط، واللي مش متأكدين منها تفضل.**
 *
 * الحالات اللي هنا كلها محسوبة على نفس الكود بـPython قبل ما تتكتب هنا (شوف تقرير الباتش)،
 * ومش على تخمين. النصوص بتاعت المحرك **ملزوقة** زي ما هو بيرجّعها فعلًا (محرك CTC بحروف
 * من غير مسافات) — ده الفرق الجوهري عن أي محاذاة كلمة بكلمة.
 */
class TasmeeDropTest {

    // «قُلْ هُوَ ٱللَّهُ أَحَدٌ» — نص المحرك لسورة الإخلاص ملزوق
    private val ikhlas = listOf("قُلْ", "هُوَ", "ٱللَّهُ", "أَحَدٌ")
    private val glued = "قُلهُوَللَاهُاَحَد"

    @Test
    fun gluedTranscriptDropsEveryWord() {
        val p = TasmeeDrop.plan(ikhlas, glued)
        assertEquals(4, p.total)
        assertEquals(4, p.dropped)
        assertEquals(0, p.visible)
        assertEquals(-1, p.cursor)
        assertTrue(p.words.all { it.said })
    }

    @Test
    fun wordThatWasNotHeardStaysVisible() {
        // نفس التلاوة بس آخر كلمة مقطوعة — «أَحَدٌ» مش مسموعة خالص
        val p = TasmeeDrop.plan(ikhlas, "قُلهُوَللَاهُ")
        assertTrue(p.words[0].said)
        assertTrue(p.words[1].said)
        assertTrue(p.words[2].said)
        assertFalse("الكلمة اللي مش مسموعة لازم تفضل ظاهرة", p.words[3].said)
        assertEquals("مكان المستخدم = أول كلمة لسه ظاهرة", 3, p.cursor)
    }

    @Test
    fun nothingHeardMeansNothingIsHidden() {
        val p = TasmeeDrop.plan(ikhlas, "")
        assertEquals(0, p.dropped)
        assertEquals(4, p.visible)
        assertEquals(0, p.cursor)
        assertTrue(p.words.none { it.said })
    }

    @Test
    fun wordTextKeepsItsTashkeelAndIsNeverSplit() {
        val p = TasmeeDrop.plan(ikhlas, glued)
        // نفس الكلمات بالحركات، بنفس العدد والترتيب — مفيش قصّ جوّه الكلمة
        assertEquals(ikhlas, p.words.map { it.text })
        assertEquals(ikhlas.size, p.words.size)
    }

    @Test
    fun dropOrderIsFrontToBack() {
        val p = TasmeeDrop.plan(ikhlas, glued)
        assertEquals(listOf(0, 1, 2, 3), p.dropOrder())
    }
}
