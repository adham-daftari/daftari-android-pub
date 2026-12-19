package com.daftari.app

import com.daftari.app.library.HadithStore
import com.daftari.app.library.SHELF_HADITH_NOTE
import com.daftari.app.library.SHELF_RIJAL_MISSING
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** بند ٣٨١ — رفّ الحديث الموسّع وكتب الرجال. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class ShelfHadithTest {

    private val books = listOf("bukhari", "muslim", "abudawud", "tirmidhi", "nasai", "ibnmajah", "malik")

    @Test fun noteIsMarkedAsTheAssistantChoice() {
        assertTrue(SHELF_HADITH_NOTE.contains("من عند المساعد، وليس اختيارًا من المستخدم"))
        assertTrue(SHELF_HADITH_NOTE.contains("فتوى") && SHELF_HADITH_NOTE.contains("تزكية"))
        assertTrue("لازم تنبيه إن السنن فيها الصحيح والضعيف", SHELF_HADITH_NOTE.contains("الصحيح والضعيف"))
        assertTrue("مافيش «ليست» مؤنثة", !SHELF_HADITH_NOTE.contains("ليست"))
    }

    @Test fun rijalBooksAreRecordedAsMissingNotInvented() {
        assertTrue(SHELF_RIJAL_MISSING.contains("لم تُضف بعد"))
        assertTrue(SHELF_RIJAL_MISSING.contains("تحتاج إلى مرجع"))
        assertTrue("لا يوجد أي نص مترجم أو ترجمة راوٍ من عندنا", SHELF_RIJAL_MISSING.contains("ولا نكتبها من عندنا"))
        assertTrue("لا توجد «ليست» مؤنثة", !SHELF_RIJAL_MISSING.contains("ليست"))
    }

    @Test fun everyShelfBookLoadsWithSections() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        books.forEach { k ->
            val b = HadithStore.book(ctx, k)
            assertTrue("الكتاب $k غير موجود", b != null)
            assertTrue("الكتاب $k بلا أبواب", (b?.secs?.size ?: 0) > 0)
            assertTrue("اسم الكتاب $k غير معروف", HadithStore.LABELS.containsKey(k))
        }
    }
}
