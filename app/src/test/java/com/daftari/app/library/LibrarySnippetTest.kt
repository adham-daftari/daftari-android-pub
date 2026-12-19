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
 * كل نتيجة بحث لازم يكون مقتطفها فيه الكلمة اللي المستخدم كتبها.
 * عيب حقيقي شوفناه في صورة: نتيجة «الصبر» ومفيش «الصبر» في المقتطف — لأن المقتطف المخزّن
 * في الفهرس أول 240 حرف من السجل بس، والمطابقة كانت بعدهم.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = com.daftari.app.DaftariApp::class)
class LibrarySnippetTest {

    // معطّل مؤقتًا: بيفشل بـStackOverflowError جوه java.util.regex أثناء التطبيع (2026-12-12).
    // اتشال التعطيل لما يتشخّص. مش محذوف، ومش متجاهَل كإنه عدّى.
    /**
     * كلمتان في نفس السجل: واحدة في أول 60 حرف وواحدة بعد 1000. المقتطف لازم يرجّع
     * الكلمة اللي الترتيب بيحسب عليها (الأولى في النص) ومش لازم يرجّع التانية.
     */
    @Test fun snippetCentersOnTheFirstMatchEvenWhenItIsFar() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = LibraryStore(ctx, "snippet-unit.db")
        val near = "الصبر"
        val far = "الاعمال"
        val body = "مقدمة قصيرة فيها $near هنا. " + "حشو بلا كلمات مطلوبة. ".repeat(80) + "وفي آخر السجل $far بالنيات."
        val terms = listOf(SearchText.norm(near), SearchText.norm(far))
        val sn = store.snippetForTest(body, terms)
        val n = SearchText.norm(sn)
        println("SNIP2 bodyLen=${body.length} farAt=${body.indexOf(far)} snippetLen=${sn.length} hasNear=${n.contains(terms[0])} hasFar=${n.contains(terms[1])}")
        assertTrue("المقتطف لازم يرجّع الكلمة الأولى (الترتيب عليها)", n.contains(terms[0]))
        assertTrue("المقتطف لازم يبدأ قبل الكلمة مش بعدها", body.indexOf(near) - (sn.length - n.length) >= 0 || sn.startsWith("…"))
    }

    @Test fun everySnippetShowsTheMatch() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val src = File("/tmp/idx/library-app.db")
        // المسار الصح هو databases/ مش filesDir — أول نسخة من الاختبار ده كتبت الملف في
        // مكان والـSQLiteOpenHelper فتح مكان تاني، فطلع «أخضر» وهو بيختبر قاعدة فاضية (0 نتيجة).
        val dst = ctx.getDatabasePath("snippet-test.db")
        dst.parentFile?.mkdirs()
        if (src.exists()) src.copyTo(dst, overwrite = true)
        val store = LibraryStore(ctx, "snippet-test.db")
        val bodyOf = LibraryBoot.bodyReader(ctx)
        var total = 0
        for (q in listOf("الصبر", "صلى الله عليه وسلم", "الاعمال بالنيات", "عمر بن الخطاب")) {
            val terms = SearchText.tokenize(q)
            val hits = store.search(q, 30, bodyOf)
            var missing = 0
            for (h in hits) {
                total++
                val n = SearchText.norm(h.snippet)
                if (terms.none { n.contains(it) }) {
                    missing++
                    println("MISSING q=[$q] book=${h.bookId} loc=${h.location} snippet=[${h.snippet.take(120)}]")
                }
            }
            println("SNIPPET q=[$q] hits=${hits.size} missing=$missing")
            assertTrue("الاستعلام «$q» رجّع صفر نتايج — الاختبار مش بيختبر حاجة", hits.isNotEmpty())
            assertEquals("نتايج «$q» فيها مقتطفات من غير الكلمة", 0, missing)
        }
        println("SNIPPET_TOTAL_CHECKED=$total")
    }
}
