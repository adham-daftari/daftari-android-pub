package com.daftari.app

import com.daftari.app.build.quran.Qa008Content
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** ٢٣ ديسمبر ٢٠٢٦ — قارئ المحتوى المدقَّق: السند شرط، والنص ما يتقصّش. */
class StreamBQuranTest16 {

    @Test fun bomDoesNotTurnHeaderIntoContent() {
        // القديمة: أول حقل بيبقى "\uFEFFitem_id" فسطر العنوان يظهر كمحتوى
        val old = "\uFEFFitem_id,key,text,source".split(",")
        assertEquals("\uFEFFitem_id", old[0])
        val r = Qa008Content.parse("\uFEFFitem_id,key,text,source\n0035,nuzul,نص,مصدر")
        assertEquals("سطر العنوان مش محتوى", 1, r.rows.size)
        assertEquals("0035", r.rows[0].itemId)
    }

    @Test fun commaInsideQuotesStaysInTheField() {
        val raw = "0035,nuzul,\"نص فيه فاصلة, وكمان فاصلة\",مصدر,صحيح"
        val r = Qa008Content.parse(raw)
        assertEquals(1, r.rows.size)
        assertEquals("نص فيه فاصلة, وكمان فاصلة", r.rows[0].text)
        assertEquals("صحيح", r.rows[0].grade)
    }

    @Test fun newlineInsideQuotesDoesNotCutTheText() {
        // القديمة: كل سطر بيتقرأ لوحده، فالسطر التاني من النص بيضيع
        val raw = "0035,nuzul,\"سطر أول\nسطر تاني\",مصدر"
        val r = Qa008Content.parse(raw)
        assertEquals("سطر واحد كامل مش اتنين", 1, r.rows.size)
        assertTrue(r.rows[0].text.contains("سطر تاني"))
        assertEquals("مفيش سطر مبتور", 0, r.droppedOther)
    }

    @Test fun rowsWithoutSourceAreDroppedAndCounted() {
        val raw = """
            item_id,key,text,source
            0035,nuzul,نص بمصدر,كتاب أ
            0035,nuzul,نص بلا مصدر,
            0035,qiraat,نص تاني,كتاب ب
        """.trimIndent()
        val r = Qa008Content.parse(raw)
        assertEquals(2, r.rows.size)
        assertEquals("السطر بلا مصدر بيتشال ويتعدّ", 1, r.droppedNoSource)
        assertTrue(r.rows.all { it.source.isNotBlank() })
    }

    @Test fun rowsOfAnotherItemAreDropped() {
        val raw = """
            item_id,key,text,source
            0035,nuzul,نص ٠٠٣٥,كتاب أ
            0049,shari,نص ٠٠٤٩,كتاب ب
        """.trimIndent()
        val all = Qa008Content.parse(raw)
        assertEquals("بلا فلتر: الاتنين", 2, all.rows.size)
        val only = Qa008Content.parse(raw, "0035")
        assertEquals(1, only.rows.size)
        assertEquals("0035", only.rows[0].itemId)
        assertEquals(1, only.droppedOther)
    }

    @Test fun shortAndCommentLinesAreSkipped() {
        val raw = "# تعليق\n0035,nuzul\n\n0035,nuzul,نص,مصدر"
        val r = Qa008Content.parse(raw)
        assertEquals(1, r.rows.size)
        assertEquals(1, r.droppedOther)
    }

    @Test fun escapedQuotesSurvive() {
        val raw = "0035,nuzul,\"نص فيه \"\"تنصيص\"\" جوّه\",مصدر"
        val r = Qa008Content.parse(raw)
        assertEquals("نص فيه \"تنصيص\" جوّه", r.rows[0].text)
    }

    @Test fun emptyFileIsEmptyNotBroken() {
        val r = Qa008Content.parse("")
        assertEquals(0, r.rows.size)
        assertEquals(0, r.droppedNoSource)
        assertEquals(0, r.droppedOther)
    }
}
