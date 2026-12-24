package com.daftari.app

import android.content.Context
import com.daftari.app.library.LibraryStore
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import androidx.test.core.app.ApplicationProvider
import java.io.File

/**
 * يبني فهرس المكتبة بكود التطبيق نفسه، ويقيس إنه بيرجّع نتائج، وبيسيب الملف ليتشحن.
 *
 * **ليه ده مش سكريبت `sqlite3`:** العمود `body_norm` مش النص الخام، هو `SearchText.norm(text)`
 * (توسيع رموز ﷺ/رضي الله عنه من `HONORIFICS`، شيل التشكيل والتطويل، توحيد أ/إ/آ/ٱ←ا، ى←ي، ة←ه،
 * ضغط المسافات)، وجانب الاستعلام بيتطبّع بـ`SearchText.tokenize`. أي فهرس مبني بقاعدة تانية
 * هيرجّع نتائج ناقصة أو صفر وهو شكله سليم. فالبناء بيتم بالكود ده، مش بإعادة كتابة القواعد.
 *
 * الملف الناتج بيتنسخ لـ`/downloads/library-fts.db` عشان يتشحن في `assets/library/library-fts.db`؛
 * `LibraryBoot` بيلاقيه وينسخه بدل ما يبني ٦٦ ألف سجل على تليفون المستخدم.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class LibraryIndexBuilder {

    @Test
    fun buildsTheLibraryIndexAndLeavesTheFile() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val dir = File(ctx.cacheDir, "indexbuild").apply { mkdirs() }
        File(dir, "library-fts.db").delete()
        val store = LibraryStore(ctx, "library-fts.db")

        val names = ctx.assets.list("library/books")?.filter { it.endsWith(".jsonl") }?.sorted() ?: emptyList()
        println("LIBIDX books=" + names.size)
        assertTrue("مفيش كتب تحت library/books — الأصول مش في الشجرة", names.isNotEmpty())
        val books = names.map { n ->
            Triple(
                n.substringBefore('.'),
                n.removeSuffix(".jsonl"),
                ctx.assets.open("library/books/$n").bufferedReader(Charsets.UTF_8).use { it.readText() }
            )
        }

        val r = store.buildResumable(books)
        store.compact()
        println("LIBIDX built books=" + r.books + " records=" + r.records + " chars=" + r.chars)
        assertTrue("عدد السجلات قليل: " + r.records, r.records > 60000)
        // ٢٤ ديسمبر ٢٠٢٦ — `isBuilt()` بترجّع Boolean، ولما تفشل مبتقولش ليه، و«مش مبني» مش
        // تشخيص. الشغل هنا لازم يسمّي الشرط اللي وقع: الجداول، ولا العدّاد، ولا صفوف أقل من
        // العدّاد، ولا MATCH بيرجّع صفر. الأربعة بيتقاسوا هنا من نفس الملف على القرص.
        val chk = store.readableDatabase
        val tables = chk.rawQuery(
            "SELECT count(DISTINCT name) FROM sqlite_master WHERE name IN ('records','search','meta')",
            null
        ).use { if (it.moveToFirst()) it.getInt(0) else 0 }
        val declared = chk.rawQuery("SELECT value FROM meta WHERE key='records_indexed'", null)
            .use { if (it.moveToFirst()) it.getInt(0) else -1 }
        val actual = chk.rawQuery("SELECT count(*) FROM records", null)
            .use { if (it.moveToFirst()) it.getInt(0) else -1 }
        val hit = chk.rawQuery(
            "SELECT docid FROM search WHERE search MATCH ? LIMIT 1", arrayOf("\"الله\"")
        ).use { it.moveToFirst() }
        val why = "tables=" + tables + "/3 declared=" + declared + " actual=" + actual + " match=" + hit
        println("LIBIDX isBuilt " + why)
        assertTrue("الفهرس مش مبني — " + why, store.isBuilt())

        // استعلام حقيقي: لازم يرجع نتيجة، مش صفر.
        val hits = store.search("الصبر", 5)
        println("LIBIDX search(الصبر) hits=" + hits.size + " first=" + (hits.firstOrNull()?.bookTitle ?: "-"))
        assertTrue("البحث مش بيرجّع نتائج — الفهرس أو التطبيع غلط", hits.isNotEmpty())

        val produced = ctx.getDatabasePath("library-fts.db")
        assertTrue("ملف الفهرس مش موجود بعد البناء: " + produced.absolutePath, produced.exists())
        println("LIBIDX file=" + produced.absolutePath + " bytes=" + produced.length())
        val out = File("/downloads/library-fts.db")
        try {
            produced.copyTo(out, overwrite = true)
            println("LIBIDX copied=" + out.absolutePath + " bytes=" + out.length())
        } catch (e: Throwable) {
            println("LIBIDX copy_failed=" + e.message)
        }
    }
}
