package com.daftari.app

import com.daftari.app.quran.QpcPageScreen
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ٣١ ديسمبر ٢٠٢٦ — **حارس على تصحيح خط الأساس** بعد ما إشارة معكوسة عدّت الترجمة
 * والاختبارات والحراس كلها ونزّلت كل صفحات المصحف ٢٣px لفوق (taj27 · b87dab7).
 */
class BaselineFixTest {

    /** الحبر جوه الصندوق أو فوقه شوية — التصحيح لازم يفضل صغير. */
    @Test
    fun correction_staysSmall_forRealisticInkOffsets() {
        // أعلى الصندوق عند ٨٠px من أعلى الصف، والحبر بيبدأ من ٧٦ لـ٨٤.
        for (inkTop in 70f..90f step 1f) {
            val fix = QpcPageScreen.baselineFix(80f, inkTop)
            assertTrue("fix=$fix for inkTop=$inkTop", kotlin.math.abs(fix) <= 5f)
        }
    }

    /** الإشارة: لو الحبر بيطلع فوق الصندوق، لازم ننزّل (تصحيح موجب). */
    @Test
    fun correction_pushesDown_whenInkStartsAboveBox() {
        val fix = QpcPageScreen.baselineFix(boxTop = 80f, inkTop = 76f)
        assertTrue("fix=$fix لازم يكون موجب", fix > 0f)
    }

    /** ولو الحبر بيبدأ تحت الصندوق، لازم نطلّع (تصحيح سالب). */
    @Test
    fun correction_pushesUp_whenInkStartsBelowBox() {
        val fix = QpcPageScreen.baselineFix(boxTop = 80f, inkTop = 84f)
        assertTrue("fix=$fix لازم يكون سالب", fix < 0f)
    }

    /** القيمة اللي كسرت الرن (٢٣px) لازم تفشل الحارس ده. */
    @Test
    fun hugeShift_isRejected() {
        val bad = QpcPageScreen.baselineFix(boxTop = 80f, inkTop = 34f) // فرق ٤٦ ⇒ ٢٣
        assertTrue("المفروض يتفحص: $bad", kotlin.math.abs(bad) > 5f)
    }
}
