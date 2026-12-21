package com.daftari.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ٢١ ديسمبر ٢٠٢٦ — مسافة غير فاصلة حقيقية بين الرقم والكلمة.
 *
 * العيب اللي الملف ده بيقفله: منتقي الروايات كان بيعرض «٦٢١٧ آية» بمسافة عادية،
 * فالكلمة كانت بتقع لوحدها في سطر، والتعليق كان بيقول إن المسافة غير الفاصلة موجودة.
 */
class StreamBNbspTest {

    @Test fun joinHasNoPlainSpace() {
        val s = Nbsp.join("6217", "آية")
        assertFalse("مفيش مسافة عادية جوّه الوحدة", s.contains(' '))
    }

    @Test fun joinUsesU00A0Exactly() {
        val s = Nbsp.join("6217", "آية")
        assertEquals("6217\u00A0آية", s)
        assertEquals('\u00A0', s[4])
    }

    @Test fun joinKeepsNumberAndWord() {
        val s = Nbsp.join("١٠", "دقائق")
        assertTrue(s.startsWith("١٠"))
        assertTrue(s.endsWith("دقائق"))
    }

    @Test fun charAndStringAgree() {
        assertEquals(Nbsp.CHAR.toString(), Nbsp.STR)
        assertEquals('\u00A0', Nbsp.CHAR)
    }

    @Test fun everyJoinIsOneTokenForLineBreaking() {
        // الكسر في Android بيحصل عند U+0020؛ الوصلة بين الرقم والكلمة لازم تكون غير فاصلة.
        // (الكلمة نفسها ممكن تكون جملة فيها مسافة — «آية واحدة» — فالحكم على الوصلة بس.)
        for (pair in listOf("6236" to "آية", "7" to "آيات", "1" to "آية واحدة")) {
            val s = Nbsp.join(pair.first, pair.second)
            assertEquals("الوصلة بعد الرقم لازم تكون U+00A0", '\u00A0', s[pair.first.length])
        }
        assertFalse(Nbsp.join("6236", "آية").contains(' '))
        assertFalse(Nbsp.join("7", "آيات").contains(' '))
    }

    @Test fun joinIsNotTrimmedOrAltered() {
        assertEquals("0\u00A0صفحة", Nbsp.join("0", "صفحة"))
        assertEquals("\u00A0", Nbsp.join("", ""))
    }
}
