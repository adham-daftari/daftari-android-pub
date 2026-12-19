package com.daftari.app

import com.daftari.app.library.LibraryItem
import com.daftari.app.library.LibraryLocation
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * الموضع اللي المستخدم بيقراه بيمر على مفتاح الأرقام — والقاعدة: عربي-هندي (قرار 2026-12-13 00:57).
 * المفتاح اللي في الإعدادات لازم يعمل اللي بيوعد بيه.
 */
class LibraryLocationDigitsTest {

    private fun item(volume: String = "", page: String = "", pageLabel: String = "", record: Int = 7) =
        LibraryItem(bookId = "b", volume = volume, page = page, chapter = "", text = "", pageLabel = pageLabel, recordNumber = record)

    @Test
    fun everyNumberGoesThroughTheSwitch() {
        // `U.digits` بيتطلب المفتاح العام كمان (بيتظبط من الإعدادات وقت الإقلاع) — في التست بنظبطه بإيدينا.
        com.daftari.app.U.arabicMode = true
        val withPage = item(volume = "1", page = "368")
        com.daftari.app.U.arabicMode = false
        assertEquals("ج1 · ص368", LibraryLocation.of(withPage, arabic = false))
        com.daftari.app.U.arabicMode = true
        assertEquals("ج١ · ص٣٦٨", LibraryLocation.of(withPage, arabic = true))

        val label = item(pageLabel = "ج1 ص368")
        assertEquals("ج١ ص٣٦٨", LibraryLocation.of(label, arabic = true))

        val recordOnly = item(volume = "2", record = 41)
        assertEquals("ج٢ · سجل ٤١", LibraryLocation.of(recordOnly, arabic = true))
        com.daftari.app.U.arabicMode = false
        assertEquals("ج2 · سجل 41", LibraryLocation.of(recordOnly, arabic = false))
        com.daftari.app.U.arabicMode = true
    }
}
