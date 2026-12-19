package com.daftari.app

import com.daftari.app.library.CitationFormat
import com.daftari.app.library.CitationFormat.Ref
import com.daftari.app.library.CitationFormat.Style
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ITM-0450: إحالة من حقول موجودة بس، بلا فواصل مكررة وبلا اختراع طبعة. */
class CitationFormatTest {

    private val full = Ref(
        collection = "صحيح البخاري", number = "١٢٣",
        kitab = "بدء الوحي", bab = "كيف كان بدء الوحي",
        continuousNo = "٤٥٦", edition = null
    )

    @Test
    fun fullStylePutsKnownFieldsInOrder() {
        assertEquals(
            "صحيح البخاري · كتاب بدء الوحي · باب كيف كان بدء الوحي · حديث ١٢٣ · ترقيم متصل ٤٥٦",
            CitationFormat.format(full, Style.FULL)
        )
    }

    @Test
    fun shortStyleIsCollectionAndNumberOnly() {
        assertEquals("صحيح البخاري · حديث ١٢٣", CitationFormat.format(full, Style.SHORT))
    }

    @Test
    fun linesStyleIsOneFieldPerLine() {
        val s = CitationFormat.format(full, Style.LINES)
        assertEquals(5, s.split("\n").size)
        assertFalse("فيه سطر فاضي", s.split("\n").any { it.isBlank() })
    }

    @Test
    fun missingFieldsAreOmittedAndNeverLeaveDanglingSeparators() {
        val bare = Ref(collection = "صحيح مسلم", number = "٧")
        val s = CitationFormat.format(bare, Style.FULL)
        assertEquals("صحيح مسلم · حديث ٧", s)
        assertFalse("فاصل معلّق", s.endsWith("·") || s.startsWith("·") || s.contains("· ·"))
    }

    @Test
    fun editionIsNeverInvented() {
        assertEquals(
            "الطبعة غير مسجّلة في بيانات التطبيق — ما نكتبهاش من عندنا.",
            CitationFormat.missingEditionNote(full)
        )
        assertNull(CitationFormat.missingEditionNote(full.copy(edition = "دار طيبة، الطبعة الثانية")))
        assertTrue(CitationFormat.format(full.copy(edition = "دار طيبة"), Style.FULL).contains("الطبعة دار طيبة"))
    }

    @Test
    fun emptyRefGivesEmptyStringNotSeparators() {
        assertEquals("", CitationFormat.format(Ref(collection = "", number = ""), Style.FULL))
        assertEquals("", CitationFormat.format(Ref(collection = "  ", number = " "), Style.LINES))
    }

    @Test
    fun blankOptionalFieldsAreTreatedAsMissing() {
        val s = CitationFormat.format(full.copy(kitab = "  ", bab = "", continuousNo = " "), Style.FULL)
        assertEquals("صحيح البخاري · حديث ١٢٣", s)
    }
}
