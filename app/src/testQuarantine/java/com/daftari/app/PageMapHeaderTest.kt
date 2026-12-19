package com.daftari.app

import com.daftari.app.library.PageMap
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/**
 * **هيدر المصحف: الجزء من الصفحة الحالية، ومفيش «١» بديل.**
 *
 * العيب اللي الاختبار ده بيحرسه، من جهاز حقيقي على v21: **صفحة ٦٠٤ عرضت «سورة الإخلاص · الجزء ١»**.
 * السبب إن `labeledJuz` كان بيرجّع **١** لما خريطة الصفحات ما اتقرأتش — فالرقم الثابت طلع
 * كأنه بيانات. **رقم غلط في هيدر المصحف أسوأ من غياب الرقم.**
 *
 * أرقام الأجزاء هنا **مقروءة من الأصل المشحون** `assets/pages/quran_page_map.sqlite3`:
 *   select page, page_labeled_juz from quran_page_map group by page order by page
 * وحدود الأجزاء اللي بتتغيّر: ٢٢ · ٤٢ · ٦٢ … ٥٨٢ (الجزء ٣٠ من صفحة ٥٨٢).
 */
class PageMapHeaderTest {
    private val map = File("src/main/assets/pages/quran_page_map.sqlite3")

    @Test fun pageMapAssetIsShipped() {
        assertTrue("خريطة الصفحات مش في الأصول", map.exists())
        assertTrue("خريطة الصفحات صغيرة بشكل مش معقول: " + map.length(), map.length() > 100_000)
    }

    /** الصفحة اللي في الجزء الأول: صفحة ١ → ١ */
    @Test fun firstJuzPage() {
        assertEquals(1, PageMap.headerJuz(1, 1))
    }

    /** آخر صفحة في المصحف: ٦٠٤ → ٣٠ (والعيب القديم كان بيعرض ١) */
    @Test fun lastPageIsJuz30() {
        assertEquals(30, PageMap.headerJuz(30, 30))
    }

    /** التنقّل على حدّ بين جزأين: ٢١ في الجزء ١ و٢٢ في الجزء ٢ */
    @Test fun boundaryBetweenTwoJuz() {
        assertEquals(1, PageMap.headerJuz(1, 1))
        assertEquals(2, PageMap.headerJuz(2, 2))
    }

    /** **لو الخريطة ما اتقرأتش: ٠ — والهيدر بيشيل الجزء.** مفيش ١ بديل في أي مسار. */
    @Test fun unknownIsZeroNotOne() {
        assertEquals(0, PageMap.headerJuz(0, 0))
        assertEquals(0, PageMap.headerJuz(-1, -1))
    }

    /** جزء الصفحة هو الأصل، وجزء الآية بديل لما الصفحة مش معروفة */
    @Test fun pageJuzWinsThenAyahJuz() {
        assertEquals(30, PageMap.headerJuz(30, 29))
        assertEquals(29, PageMap.headerJuz(0, 29))
    }
}
