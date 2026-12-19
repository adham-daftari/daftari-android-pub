package com.daftari.app.library

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * فهرس الـFTS على القرص. أهم اختبار هنا هو [unnormalisedQueryStillFindsTheGlyph]:
 * المستخدم بيكتب «صلى الله عليه وسلم» أو «رضي الله عنه» بالحروف العادية، والنص فيه رموز
 * ليجاتور (ﷺ / ﵁). لو الاستعلام ما اتطبّعش قبل البحث، بيرجع صفر نتائج والنص موجود —
 * وده غلط حصل فعلًا في قياس بايثون، والاختبار ده بيمنع رجوعه.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = com.daftari.app.DaftariApp::class)
class LibraryStoreTest {

    private fun header(book: String) = """{"type":"header","book":"$book","author":"مؤلف","edition":"طبعة"}"""

    private fun book(): Pair<String, String> = "t1" to listOf(
        header("كتاب الاختبار"),
        """{"volume":"1","page":9,"page_label":"ج1 · ص9","chapter":"['باب النية']","text":"قال رسول الله \uFDFA: إنما الأعمال بالنيات"}""",
        """{"volume":"1","page":10,"page_label":null,"chapter":"['باب العلم']","text":"عن ابن عمر \uFD41 قال: سمعت"}""",
        """{"volume":"","page":null,"page_label":null,"chapter":"['مقدمة']","text":"صفحة العنوان والناشر بلا رقم"}""",
        """{"volume":"2","page":11,"page_label":"ج2 · ص11","chapter":"['باب الصبر']","text":"الصبر على البلاء"}"""
    ).joinToString("\n")

    private val bodies = mapOf(
        "t1" to listOf(
            "قال رسول الله \uFDFA: إنما الأعمال بالنيات",
            "عن ابن عمر \uFD41 قال: سمعت",
            "الصبر على البلاء",
            "صفحة العنوان والناشر بلا رقم"
        )
    )
    private val bodyOf: (String, Int) -> String? = { file, line ->
        bodies[file]?.getOrNull(line - 1)
    }

    private fun store(): LibraryStore {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val s = LibraryStore(ctx, "test-library.db")
        s.writableDatabase.use { it.execSQL("DROP TABLE IF EXISTS records"); it.execSQL("DROP TABLE IF EXISTS search"); it.execSQL("DROP TABLE IF EXISTS meta") }
        s.onCreate(s.writableDatabase)
        s.buildResumable(listOf(book().let { Triple(it.first, it.first, it.second) }))
        return s
    }

    @Test fun buildsEveryRecordAndCountsThem() {
        val s = store()
        val (books, records, chars) = s.counts()
        assertEquals("كتاب واحد", 1, books)
        assertEquals("أربع سجلات", 4, records)
        assertTrue("الفهرس لازم يشوف النص كله (المقيس $chars حرف)", chars > 60)
    }

    @Test fun unnormalisedQueryStillFindsTheGlyph() {
        val s = store()
        // العبارة زي ما المستخدم بيكتبها، بدون أي تطبيع
        val hits = s.search("صلى الله عليه وسلم", bodyOf = bodyOf)
        assertTrue("البحث بالعبارة لازم يلاقي السجل اللي فيه الرمز ﷺ", hits.isNotEmpty())
        assertTrue("المقتطف لازم يبان فيه موضع المطابقة", hits.first().snippet.isNotEmpty())
        // ولو كتب الرمز نفسه برضه يلاقيه
        assertTrue("البحث بالرمز لازم يلاقي نفس السجل", s.search("\uFDFA", bodyOf = bodyOf).isNotEmpty())
    }

    @Test fun honouringPhrasesDoNotMatchEachOther() {
        val s = store()
        val radhi = s.search("رضي الله عنه", bodyOf = bodyOf).map { it.page }
        val salat = s.search("صلى الله عليه وسلم", bodyOf = bodyOf).map { it.page }
        assertTrue("الترضي يلاقي سجله", radhi.contains("10"))
        assertTrue("التصلية تلاقي سجلها", salat.contains("9"))
        assertFalse("التصلية ما تلاقيش سجل الترضي", salat.contains("10"))
        assertFalse("الترضي ما يلاقيش سجل التصلية", radhi.contains("9"))
    }

    @Test fun locationUsesPageLabelAndFallsBackToRecordNumber() {
        val s = store()
        val withLabel = s.search("الصبر", bodyOf = bodyOf).first()
        assertEquals("page_label بيتعرض زي ما هو", "ج2 · ص11", withLabel.location)
        // سجل فيه page بس (10) — القاعدة: page_label، وإلا page، وإلا رقم السجل
        val withPage = s.search("سمعت", bodyOf = bodyOf).first()
        assertTrue("مع page بس يعرض رقمها: ${withPage.location}", withPage.location.contains("ص10"))
        // سجل بلا page_label وبلا page (مقدمة) — لازم يعرض موضعًا بلا رقم صفحة
        val withoutLabel = s.search("العنوان", bodyOf = bodyOf).first()
        assertTrue("بدون صفحة يعرض رقم السجل: ${withoutLabel.location}", withoutLabel.location.contains("سجل"))
        assertFalse("ممنوع رقم صفحة وهمي", withoutLabel.location.contains("null"))
    }

    /** لو التطبيق اتقفل في النص، البناء بيكمّل من الكتاب اللي بعده بدل ما يبدأ من الصفر. */
    @Test fun buildResumesFromTheLastFinishedBook() {
        val s = store()
        val (_, before, _) = s.counts()
        val second = "t2" to listOf(
            header("كتاب تاني"),
            """{"volume":"1","page":1,"page_label":"ج1 · ص1","chapter":"['باب']","text":"نص الكتاب التاني"}"""
        ).joinToString("\n")
        s.buildResumable(listOf(book().let { Triple(it.first, it.first, it.second) }, second.let { Triple(it.first, it.first, it.second) }))
        val (books2, records2, _) = s.counts()
        assertEquals("الكتابان", 2, books2)
        assertEquals("سجلات الكتاب الأول + سجل الكتاب التاني", before + 1, records2)
        // إعادة التشغيل بنفس القائمة ما بتضاعفش شيئًا
        s.buildResumable(listOf(book().let { Triple(it.first, it.first, it.second) }, second.let { Triple(it.first, it.first, it.second) }))
        val (books3, records3, _) = s.counts()
        assertEquals("إعادة التشغيل ما بتضيفش كتابًا", 2, books3)
        assertEquals("إعادة التشغيل ما بتضيفش سجلًا", records2, records3)
    }
}
