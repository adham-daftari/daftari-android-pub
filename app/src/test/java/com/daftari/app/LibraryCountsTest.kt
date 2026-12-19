package com.daftari.app

import com.daftari.app.library.LibraryCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * رقم واحد لكل سؤال، أو رقمين بأسماء مختلفة.
 *
 * **١٤ ديسمبر ٢٠٢٦:** الكتالوج كان بيقول «١٩ تصنيفًا · ٩ كتب» ورفّ المكتبة بيقول
 * «٢٤ كتابًا» — لنفس السؤال «كام كتاب في المكتبة؟». الرقمين بيقيسوا حاجتين مختلفتين
 * فعلًا (كتب مختارة للعرض ≠ كتب مفهرسة وقابلة للبحث)، فبيفضلوا — بس كل واحد بقى
 * مسمّى باسمه: «في الكتالوج» و«في المكتبة». رقمين بنفس الاسم = تناقض.
 */
class LibraryCountsTest {

    @Test fun theLibraryNeverShowsTwoDifferentBookCountsUnderTheSameLabel() {
        val catalogLine = LibraryCatalog.booksCount(9) + " في الكتالوج"
        val shelfLine = LibraryCatalog.shelfLine(24)

        assertNotEquals("الرقمين اتعرضوا بنفس الاسم", catalogLine, shelfLine)
        assertTrue("رقم الكتالوج بلا اسمه: $catalogLine", catalogLine.contains("في الكتالوج"))
        assertTrue("رقم المكتبة بلا اسمه: $shelfLine", shelfLine.contains("في المكتبة"))
        assertFalse(
            "رقم المكتبة اتعرض بلا اسمه — ده اللي كان بيخلي «٩ كتب» و«٢٤ كتابًا» يتناقضوا",
            shelfLine == LibraryCatalog.booksCount(24)
        )
    }

    @Test fun zeroBooksShowNoShelfLine() {
        assertEquals("", LibraryCatalog.shelfLine(0))
    }
}
