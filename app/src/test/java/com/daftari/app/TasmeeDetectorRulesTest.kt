package com.daftari.app

import com.daftari.app.tasmee.TasmeeDetector
import com.daftari.app.tasmee.TasmeeDetector.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * قواعد كاشف السقط التلاتة (مواصفة ١٤ ديسمبر، النسخة النهائية):
 * النص، والتغطية، والبداية. الاختبار ده بيقيس الحكم نفسه على نص، مش المحرك —
 * إعادة قياس المحرك على كود التطبيق لسه محتاجة تسجيل + المحرك (مش موجودين في الشجرة).
 */
class TasmeeDetectorRulesTest {

    @Test
    fun thresholdIsOneNamedConstant() {
        assertEquals("قاعدة التغطية لازم تكون ٣", 3, TasmeeDetector.COVERAGE_RUN_MIN)
    }

    @Test
    fun cleanRecitationReportsNothing() {
        val e = "قل هو الله أحد"
        assertTrue(TasmeeDetector.skips(e, e).isEmpty())
        assertTrue(TasmeeDetector.coverageFailures(e, e).isEmpty())
        assertTrue(TasmeeDetector.verdicts(e, e).all { it == Verdict.CLEAN })
    }

    @Test
    fun oneMissingWordIsASkip() {
        val e = "قل هو الله أحد"
        val skips = TasmeeDetector.skips(e, "قل هو أحد")
        assertEquals("سقط واحد", 1, skips.size)
        assertEquals("الله", skips[0].second)
        assertTrue("مفيش فشل تغطية", TasmeeDetector.coverageFailures(e, "قل هو أحد").isEmpty())
    }

    @Test
    fun twoConsecutiveMissingAreTwoSkips() {
        val e = "قل هو الله أحد"
        val skips = TasmeeDetector.skips(e, "قل أحد")
        assertEquals("سقطين", 2, skips.size)
        assertTrue("مفيش فشل تغطية", TasmeeDetector.coverageFailures(e, "قل أحد").isEmpty())
    }

    @Test
    fun threeConsecutiveMissingIsACoverageFailureNotSkips() {
        val e = "قل هو الله أحد نصر"
        val heard = "قل نصر"
        assertEquals("مفيش سقط", 0, TasmeeDetector.skips(e, heard).size)
        val cf = TasmeeDetector.coverageFailures(e, heard)
        assertEquals("فشل تغطية واحد", 1, cf.size)
        assertEquals("من ١ لـ٣", 1, cf[0].first)
        assertEquals("لحد ٣", 3, cf[0].last)
    }

    @Test
    fun startGuardLeavesOpeningWordsUnjudged() {
        val e = "قل هو الله أحد نصر الفتح"
        val heard = "أحد نصر الفتح"
        val v = TasmeeDetector.verdicts(e, heard)
        assertEquals("أول ٣ مش محكومة", Verdict.UNJUDGED, v[0])
        assertEquals("أول ٣ مش محكومة", Verdict.UNJUDGED, v[2])
        assertTrue("مفيش سقط على البداية", TasmeeDetector.skips(e, heard).isEmpty())
        assertTrue("ومفيش فشل تغطية على البداية", TasmeeDetector.coverageFailures(e, heard).isEmpty())
    }

    @Test
    fun coverageFailureIsNeverShownAsAWordDoubt() {
        val e = "قل هو الله أحد نصر"
        val heard = "قل نصر"
        val doubts = TasmeeDetector.doubts(e, heard, listOf(null, null, null, null, null))
        assertTrue("فشل التغطية ما بيوصلش للقارئ كغلط", doubts.isEmpty())
    }
}
