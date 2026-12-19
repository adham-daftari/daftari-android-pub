package com.daftari.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.library.SearchAll
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

/**
 * الفشل مش نتيجة سلبية.
 *
 * لو نسخ فهرس البحث فشل، الشاشة كانت بتقول «لا توجد نتائج» — يعني المستخدم
 * يكتب «الصبر»، البحث ما يشتغلش، والتطبيق يقول له الكتاب مفيهوش «الصبر».
 * ده أسوأ من شاشة خطأ: الخطأ بيقول «حاول تاني»، والنتيجة السلبية الكاذبة بتقول «مفيش».
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class SearchFailureTest {

    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val original = SearchAll.indexCopier

    @After fun restore() {
        SearchAll.indexCopier = original
        SearchAll.reset()
    }

    @Test fun searchFailureIsNotReportedAsNoResults() {
        // حقن فشل في نسخ الفهرس نفسه
        SearchAll.indexCopier = { _, _ -> throw IOException("no fts.db in assets") }
        SearchAll.reset()

        val res = SearchAll.search(ctx, "الصبر")

        assertTrue("الفشل لازم يبان فشل، مش نتيجة فاضية", res is SearchAll.Result.Failed)
        assertFalse("ممنوع الفشل يتقال عليه «مفيش نتائج»", SearchAll.reportsNoResults(res))
        assertTrue("الفشل لازم يكون له «حاول تاني»", SearchAll.canRetry(res))
        assertTrue(
            "لازم يكون فيه سبب مقروء للمستخدم",
            (res as SearchAll.Result.Failed).reason.isNotBlank()
        )
    }

    @Test fun emptyResultIsReportedAsNoResults() {
        // الفهرس شغال وبيرجع فاضي: هنا «لا توجد نتائج» كلام صح
        val res = SearchAll.Result.Ok(emptyList(), false)
        assertTrue(SearchAll.reportsNoResults(res))
        assertFalse(SearchAll.canRetry(res))
    }

    @Test fun foundResultsAreNotNoResults() {
        val hit = SearchAll.Hit("quran", "2:153", "", "البقرة", 23, "يا أيها الذين آمنوا استعينوا بالصبر", 153, false)
        val res = SearchAll.Result.Ok(listOf(hit), false)
        assertFalse(SearchAll.reportsNoResults(res))
    }
}
