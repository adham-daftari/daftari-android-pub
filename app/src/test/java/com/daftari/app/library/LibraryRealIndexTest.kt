package com.daftari.app.library

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * الفهرسة على المحتوى الحقيقي (29 ملف، 66,354 سجل) جوه بيئة أندرويد، مع قياس الزمن
 * من نفس الكود اللي هيشحن — لا أداة موازية ولا تقدير.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = com.daftari.app.DaftariApp::class)
class LibraryRealIndexTest {

    companion object {
        @Volatile private var shared: LibraryStore? = null
        fun store(ctx: android.content.Context): LibraryStore {
            shared?.let { return it }
            synchronized(this) {
                shared?.let { return it }
                val db = File(ctx.filesDir, "real-library.db")
                val st = LibraryStore(ctx, "real-library.db")
                if (!st.isBuilt()) {
                    val dir = File("src/main/assets/library/books")
                    st.buildResumable(dir.listFiles { f -> f.name.endsWith(".jsonl") }!!.sortedBy { it.name }.map {
                        Triple(it.name.substringBefore('.'), it.name.removeSuffix(".jsonl"), it.readText())
                    })
                }
                shared = st
                return st
            }
        }
    }

    private fun books(): List<Pair<String, String>> {
        val dir = File("src/main/assets/library/books")
        return dir.listFiles { f -> f.name.endsWith(".jsonl") }!!.sortedBy { it.name }.map { f ->
            f.name.substringBefore('.') to f.readText()
        }
    }

    @Test fun buildsAndSearchesTheRealCorpus() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val dbFile = File(ctx.filesDir, "real-library.db")
        dbFile.delete()
        val store = LibraryStore(ctx, "real-library.db")
        val t0 = System.currentTimeMillis()
        val r = store.buildResumable(books().map { Triple(it.first, it.first, it.second) })
        val buildMs = System.currentTimeMillis() - t0
        println("BUILD_MS=$buildMs books=${r.books} records=${r.records} chars=${r.chars}")
        assertEquals("23 كتاب", 23, r.books)
        assertEquals("66,354 سجل", 66354, r.records)

        val bodyOf: (String, Int) -> String? = { file, line ->
            val f = File("src/main/assets/library/books").listFiles()!!.firstOrNull { it.name.startsWith("$file.") && it.name.endsWith(".jsonl") }
            f?.let { ff -> ff.readLines().getOrNull(line)?.let { l ->
                Regex("\"text\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").find(l)?.groupValues?.get(1)?.replace("\\n", "\n")
            } }
        }

        for (q in listOf("الصبر", "صلى الله عليه وسلم", "رضي الله عنه")) {
            val s0 = System.currentTimeMillis()
            val hits = store.search(q, 30, bodyOf)
            val ms = System.currentTimeMillis() - s0
            val total = store.count(q)
            println("QUERY=[$q] total=$total shown=${hits.size} ms=$ms first=${hits.firstOrNull()?.bookTitle} loc=${hits.firstOrNull()?.location}")
            assertTrue("البحث [$q] لازم يرجّع نتائج", hits.isNotEmpty())
        }
        val sz = dbFile.length()
        println("DB_BYTES=$sz")
    }

    /**
     * ترتيب القراءة: السجلات في البخاري بتتبادل بين المقدمة والمتن، فترتيب الملف مش ترتيب
     * قراءة. بعد الترتيب لازم يبقى فيه صفر رجوع لورا في رقم الصفحة.
     */
    @Test fun bukhariReadsInOrder() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = store(ctx)
        val recs = store.bookRecords("1681_bukhari")
        assertEquals("سجلات البخاري", 11208, recs.size)
        var backwards = 0
        for (i in 1 until recs.size) if (LibraryOrder.compare(recs[i - 1], recs[i]) > 0) backwards++
        println("BUKHARI_BACKWARDS_AFTER_ORDER=$backwards")
        assertEquals("صفر رجوع لورا بعد الترتيب", 0, backwards)
        val first20 = recs.take(20)
        println("BUKHARI_FIRST20=" + first20.joinToString(",") { "${it.volume}/${it.page}" })
        // المقدمة الأول: أول سجل من المجلد الأمامي، وبعد ما تخلص يبدأ المتن من مجلد 1.
        assertTrue("أول سجل لازم يكون من المقدمة", LibraryOrder.volumeOrder(first20.first().volume) == 0)
        assertTrue("المتن لازم يبدأ بعد المقدمة مباشرة",
            first20.drop(4).all { LibraryOrder.volumeOrder(it.volume) == 1 })
        val keys = first20.map { LibraryOrder.volumeOrder(it.volume) * 100000 + (it.page.toIntOrNull() ?: -1) }
        assertTrue("الترتيب لازم يكون تصاعديًا: $keys", keys == keys.sorted())
    }
}
