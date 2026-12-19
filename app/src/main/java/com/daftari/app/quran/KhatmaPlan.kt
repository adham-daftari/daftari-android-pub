package com.daftari.app.quran

object KhatmaPlan {
    /** مرجع واحد لعدد صفحات المصحف: [com.daftari.app.library.Khatma.TOTAL_PAGES]. */
    const val TOTAL_PAGES = com.daftari.app.library.Khatma.TOTAL_PAGES
    fun pagesPerDay(days: Int): Int = if (days <= 0) 0 else (TOTAL_PAGES + days - 1) / days
    fun coversAll(days: Int): Boolean = days > 0 && pagesPerDay(days) * days >= TOTAL_PAGES
}
