package com.daftari.app.library

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * تفكيك زمن البحث: الاستعلام لوحده، وجلب المقتطفات لوحده، ومع/بدون كاش للملفات.
 * الرقم المجموع مش بيقول حاجة — لازم يتفك.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = com.daftari.app.DaftariApp::class)
class LibraryTimingTest {

    private val dir = File("src/main/assets/library/books")

    private fun books() = dir.listFiles { f -> f.name.endsWith(".jsonl") }!!.sortedBy { it.name }
        .map { it.name.substringBefore('.') to it.readText() }

    private fun fileFor(book: String) = dir.listFiles()!!.first { it.name.startsWith("$book.") && it.name.endsWith(".jsonl") }

    @Test fun splitTheSearchCost() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = LibraryStore(ctx, "timing.db")
        val t0 = System.currentTimeMillis()
        store.buildResumable(books().map { Triple(it.first, it.first, it.second) })
        println("BUILD_MS=${System.currentTimeMillis() - t0}")

        for (q in listOf("الصبر", "صلى الله عليه وسلم")) {
            // 1) الاستعلام لوحده: MATCH + عدّ، من غير أي مقتطف
            var t = System.currentTimeMillis()
            val total = store.count(q)
            val matchMs = System.currentTimeMillis() - t

            // 2) الاستعلام + جلب 30 مقتطف بقراءة ملف لكل سجل (زي ما كان الاختبار)
            t = System.currentTimeMillis()
            store.search(q, 30) { book, line ->
                fileFor(book).readLines().getOrNull(line)
            }
            val uncachedMs = System.currentTimeMillis() - t

            // 3) نفس الشيء لكن الملفات مقروءة مرة واحدة ومحفوظة (زي ما التطبيق بيعمل)
            val cache = HashMap<String, List<String>>()
            t = System.currentTimeMillis()
            store.search(q, 30) { book, line ->
                cache.getOrPut(book) { fileFor(book).readLines() }.getOrNull(line)
            }
            val cachedMs = System.currentTimeMillis() - t
            println("SPLIT q=[$q] total=$total matchOnlyMs=$matchMs withUncachedSnippetsMs=$uncachedMs withCachedSnippetsMs=$cachedMs")
            assertTrue(total > 0)
        }
    }
}
