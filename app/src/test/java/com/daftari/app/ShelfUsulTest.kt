package com.daftari.app

import com.daftari.app.library.SHELF_USUL_NOTE
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * بند ٣٨٠ — رفّ الأصول والمنهج.
 * الترتيب من عند المساعد، ولا يوجد نص شرعي جديد: كل كتاب مذكور موجود فعلًا في حزمة التطبيق.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class ShelfUsulTest {

    private val bundled = listOf("tahawi", "lumat", "wasitiyya", "tadmuriyya", "furqan", "iqtida", "ighatha", "wabil", "iddat", "tariq", "jawab", "risala", "fawaid")

    @Test fun noteMarksTheAssistantAsTheSource() {
        assertTrue("النص لازم يعلّم إنه من عند المساعد", SHELF_USUL_NOTE.contains("من عند المساعد، وليس اختيارًا من المستخدم"))
        assertTrue("مافيش «ليست» مؤنثة في وصف الترتيب", !SHELF_USUL_NOTE.contains("ليست"))
        assertTrue("النص لازم ينفي الفتوى والتزكية", SHELF_USUL_NOTE.contains("فتوى") && SHELF_USUL_NOTE.contains("تزكية"))
        assertTrue("النص لازم يذكر الرخصة", SHELF_USUL_NOTE.contains("CC BY-SA 4.0"))
    }

    @Test fun everyShelfBookExistsInTheBundle() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val raw = ctx.assets.open("books/wbooks.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        val arr = org.json.JSONArray(raw)
        val ids = (0 until arr.length()).map { arr.getJSONObject(it).getString("id") }.toSet()
        val missing = bundled.filter { it !in ids }
        assertTrue("كتب في الرفّ غير موجودة في الحزمة: $missing", missing.isEmpty())
        bundled.forEach { id ->
            assertTrue("ملف الكتاب $id غير موجود", ctx.assets.open("books/w_$id.json").available() > 0)
        }
    }

    @Test fun shelfBooksAllHaveSourceAndLicence() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        bundled.forEach { id ->
            val js = org.json.JSONObject(ctx.assets.open("books/w_$id.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
            assertTrue("الكتاب $id بلا مصدر", js.optString("source").isNotBlank())
            assertTrue("الكتاب $id بلا رخصة", js.optString("licence").isNotBlank())
        }
    }
}
