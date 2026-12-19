package com.daftari.app.review

import android.content.Context
import com.daftari.app.library.PageMap
import com.daftari.app.quran.QuranDb

/**
 * صفحة ↔ آية، مبنيّ على PageMap الموجود في الشجرة
 * (٦٠٤ بدايات صفحات من assets/pages/quran_page_map.sqlite3).
 * لا يخترع خريطة: لو الملف غير موجود يرجع emptyList ويعرف المُنادي أن الترقيم غير متاح.
 */
class HifzPages(ctx: Context) {

    private val starts: List<Pair<Int, Int>> = PageMap.starts(ctx)

    val pageCount: Int get() = starts.size
    val available: Boolean get() = starts.isNotEmpty()

    /** آخر صفحة بدايتها ≤ (surah, ayah) — بحث ثنائي على ترتيب المصحف. */
    fun pageOf(surah: Int, ayah: Int): Int? {
        if (starts.isEmpty()) return null
        var lo = 0
        var hi = starts.size - 1
        var found = -1
        while (lo <= hi) {
            val mid = (lo + hi) / 2
            val s = starts[mid].first
            val a = starts[mid].second
            if (s < surah || (s == surah && a <= ayah)) {
                found = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return if (found < 0) null else found + 1
    }

    /** أول آية في الصفحة. */
    fun startOf(page: Int): Pair<Int, Int>? =
        if (page in 1..starts.size) starts[page - 1] else null

    /** آخر آية في الصفحة = ما قبل بداية الصفحة التالية. */
    fun endOf(page: Int): Pair<Int, Int>? {
        if (page !in 1..starts.size) return null
        if (page == starts.size) return 114 to QuranDb.SURA_AYAH_COUNTS[113]
        val s = starts[page].first
        val a = starts[page].second
        return if (a > 1) s to (a - 1) else (s - 1) to QuranDb.SURA_AYAH_COUNTS[s - 2]
    }

    /** الصفحات التي يقع فيها نطاق آيات (للترحيل). */
    fun pagesFor(surah: Int, ayahFrom: Int, ayahTo: Int): IntRange {
        val a = pageOf(surah, ayahFrom) ?: return IntRange.EMPTY
        val b = pageOf(surah, ayahTo) ?: return IntRange.EMPTY
        return a..b
    }
}
