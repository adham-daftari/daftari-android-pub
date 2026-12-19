package com.daftari.app

import com.daftari.app.review.ReviewGate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * بندا ٧١ و٧٢ من ملحق ١٢.
 * يتحقق من ملفات السجل الحقيقية في الحزمة، ويثبت أن البوابة فعلاً تفشل عند المخالفة
 * (مادة حكم بمراجع واحد، مادة لغة بلا مراجع لغوي، مادة معتمدة بلا تاريخ).
 */
@RunWith(RobolectricTestRunner::class)
class ReviewGateTest {

    private fun mainDir(): File {
        val c = listOf(File("src/main"), File("app/src/main"))
        return c.firstOrNull { it.isDirectory } ?: error("لم أجد src/main")
    }

    private fun asset(name: String): String =
        File(mainDir(), "assets/review/$name").readText(Charsets.UTF_8)

    @Test
    fun shippedRegistryIsValid() {
        val reviewers = ReviewGate.parseReviewers(asset("reviewers.json"))
        val materials = ReviewGate.parseMaterials(asset("materials.json"))
        val problems = ReviewGate.reviewerProblems(reviewers) + ReviewGate.materialProblems(materials, reviewers)
        assertTrue("سجل المراجعة في الحزمة فيه مخالفات:\n" + problems.joinToString("\n"), problems.isEmpty())
    }

    private val twoReviewers = """
    {"reviewers":[
      {"id":"rev-1","name":"أحمد","specialty":"فقه","entity":"دار الإفتاء","joined":"2026-01-01"},
      {"id":"rev-2","name":"محمود","specialty":"حديث","entity":"الأزهر","joined":"2026-02-01"},
      {"id":"rev-3","name":"سلمى","specialty":"لغة","entity":"مجمع اللغة","joined":"2026-03-01","hide_name":true}
    ]}
    """

    @Test
    fun rulingWithOneReviewerFails() {
        val revs = ReviewGate.parseReviewers(twoReviewers)
        val mats = ReviewGate.parseMaterials(
            """{"materials":[{"id":"m1","title":"نصيب البنت","kind":"ruling","reviewers":["rev-1"],"reviewed_on":"2026-12-01","source":"المغني","approved":true}]}"""
        )
        val problems = ReviewGate.materialProblems(mats, revs)
        assertTrue("البوابة مرّرت مادة حكم بمراجع واحد: $problems", problems.any { it.contains("مراجع واحد") })
    }

    @Test
    fun languageMaterialNeedsLinguist() {
        val revs = ReviewGate.parseReviewers(twoReviewers)
        val mats = ReviewGate.parseMaterials(
            """{"materials":[{"id":"m2","title":"تشكيل نص","kind":"language","reviewers":["rev-1","rev-2"],"reviewed_on":"2026-12-01","source":"كتاب","approved":true}]}"""
        )
        val problems = ReviewGate.materialProblems(mats, revs)
        assertTrue("البوابة مرّرت مادة لغة بلا لغوي: $problems", problems.any { it.contains("بلا مراجع لغوي") })
    }

    @Test
    fun validRulingPassesAndAttributionShowsDate() {
        val revs = ReviewGate.parseReviewers(twoReviewers)
        val mats = ReviewGate.parseMaterials(
            """{"materials":[{"id":"m3","title":"زكاة عروض","kind":"ruling","reviewers":["rev-1","rev-2"],"reviewed_on":"2026-12-05","source":"المجموع","approved":true}]}"""
        )
        assertEquals(emptyList<String>(), ReviewGate.materialProblems(mats, revs))
        val line = ReviewGate.attribution(mats[0], revs)
        assertTrue("سطر الإسناد ناقص التاريخ: $line", line.contains("2026-12-05"))
        assertTrue("سطر الإسناد ناقص الاسم: $line", line.contains("أحمد"))
    }

    @Test
    fun hiddenNameStaysOutOfUiButInRecord() {
        val revs = ReviewGate.parseReviewers(twoReviewers)
        val hidden = revs.first { it.id == "rev-3" }
        assertEquals("سلمى", hidden.name)                     // السجل الداخلي
        assertTrue(hidden.displayName() != "سلمى")            // الواجهة
    }

    @Test
    fun approvedWithoutDateFails() {
        val revs = ReviewGate.parseReviewers(twoReviewers)
        val mats = ReviewGate.parseMaterials(
            """{"materials":[{"id":"m4","title":"مادة","kind":"quote","reviewers":["rev-1"],"source":"كتاب","approved":true}]}"""
        )
        assertTrue(ReviewGate.materialProblems(mats, revs).any { it.contains("بلا تاريخ مراجعة") })
    }
}
