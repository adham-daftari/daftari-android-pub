package com.daftari.app

import com.daftari.app.quran.QpcPageView
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * ٣١ ديسمبر ٢٠٢٦ — **حارس على تصحيح خط الأساس** بعد ما إشارة معكوسة عدّت الترجمة
 * والاختبارات والحراس كلها ونزّلت كل صفحات المصحف ٢٣px لفوق (taj27 · b87dab7).
 */
class BaselineFixTest {

    /** إزاحات حبر واقعية — التصحيح لازم يفضل صغير (≤ ٥px). */
    @Test
    fun correction_staysSmall_forRealisticInkOffsets() {
        for (i in 70..90) {
            val inkTop = i.toFloat()
            val fix = QpcPageView.baselineFix(80f, inkTop)
            assertTrue("fix=$fix for inkTop=$inkTop", abs(fix) <= 5f)
        }
    }

    /** الإشارة: لو الحبر بيطلع فوق الصندوق، لازم ننزّل (تصحيح موجب). */
    @Test
    fun correction_pushesDown_whenInkStartsAboveBox() {
        val fix = QpcPageView.baselineFix(80f, 76f)
        assertTrue("fix=$fix لازم يكون موجب", fix > 0f)
    }

    /** ولو الحبر بيبدأ تحت الصندوق، لازم نطلّع (تصحيح سالب). */
    @Test
    fun correction_pushesUp_whenInkStartsBelowBox() {
        val fix = QpcPageView.baselineFix(80f, 84f)
        assertTrue("fix=$fix لازم يكون سالب", fix < 0f)
    }

    /** القيمة اللي كسرت الرن (فرق ٤٦ ⇒ ٢٣px) لازم تتفحص — الحارس بيمسكها. */
    @Test
    fun hugeShift_isDetectedAsOutOfRange() {
        val bad = QpcPageView.baselineFix(80f, 34f)
        assertTrue("المفروض > ٥: $bad", abs(bad) > 5f)
    }
}
