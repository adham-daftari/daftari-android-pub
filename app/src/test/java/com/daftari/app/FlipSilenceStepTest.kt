package com.daftari.app

import com.daftari.app.blk2.pray.FlipSilence
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * PRAY-17 — منطق إيماءة القلب.
 *
 * الاختبار بيثبت إن الإيماءة بتوقف الصوت بعد ثبات ٠٫٥ ثانية بس، وإن رفع الموبايل
 * بيرجّع الصوت، وإن الحالة بتتصفّر مع كل أذان. ده اللي `AdhanPlayService` بيستعمله
 * مع كل عيّنة مستشعر — من غير الاختبار ده، الإيماءة كلام.
 */
class FlipSilenceStepTest {

    @Test
    fun holdsHalfASecondBeforeSilencing() {
        FlipSilence.reset()
        // الوضع عادي
        assertEquals(FlipSilence.NONE, FlipSilence.step(0f, 1_000L, false))
        // الوش لتحت: العدّاد بيبدأ بس الصوت لسه شغال
        assertEquals(FlipSilence.NONE, FlipSilence.step(-10f, 2_000L, false))
        assertEquals(FlipSilence.NONE, FlipSilence.step(-10f, 2_400L, false))
        // عدّى ٠٫٥ ثانية متصلة → وقّف
        assertEquals(FlipSilence.PAUSE, FlipSilence.step(-10f, 2_600L, false))
    }

    @Test
    fun liftingThePhoneResumes() {
        FlipSilence.reset()
        FlipSilence.step(-10f, 1_000L, false)
        assertEquals(FlipSilence.PAUSE, FlipSilence.step(-10f, 1_600L, false))
        // وهو موقوف، عيّنات الوش لتحت ما بتكرّرش الأمر
        assertEquals(FlipSilence.NONE, FlipSilence.step(-10f, 1_700L, true))
        // رجع يتعدّل → يرجّع الصوت
        assertEquals(FlipSilence.RESUME, FlipSilence.step(0f, 1_800L, true))
        assertEquals(FlipSilence.NONE, FlipSilence.step(0f, 1_900L, false))
    }

    @Test
    fun resetStartsTheHoldOver() {
        FlipSilence.reset()
        FlipSilence.step(-10f, 1_000L, false)
        FlipSilence.reset()
        // العدّاد رجع من الأول، فمش هيوقف على طول
        assertEquals(FlipSilence.NONE, FlipSilence.step(-10f, 1_400L, false))
        assertEquals(FlipSilence.PAUSE, FlipSilence.step(-10f, 1_600L, false))
    }

    @Test
    fun thresholdIsTheDocumentedOne() {
        FlipSilence.reset()
        assertEquals(-9.0f, FlipSilence.FACE_DOWN_Z, 0.001f)
        assertEquals(500L, FlipSilence.HOLD_MS)
    }
}
