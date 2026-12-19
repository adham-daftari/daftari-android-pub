package com.daftari.app

import android.hardware.Sensor
import android.hardware.SensorManager
import com.daftari.app.blk2.pray.FlipSilence
import com.daftari.app.blk2.pray.PStore
import com.daftari.app.prayer.AdhanPlayService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSensorManager

/**
 * PRAY-17 مربوط بالأذان: المستشعر بيتسجّل طول ما الصوت شغال بس، وبس لو الميزة مفعّلة،
 * وكل عيّنة بتتحوّل لقرار وقف/تشغيل على المشغّل.
 *
 * الاختبار بيثبت البوابة (المفتاح `flip_on`) والقرار (`onFlipSample`). جهاز Robolectric
 * من غير مستشعر تسارع بيرجّع `false` من التسجيل، والاختبار بيتعامل مع الحالتين
 * بدل ما يدّعي إن المستشعر اتسجل.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class AdhanFlipWatchTest {

    private fun service(): AdhanPlayService =
        Robolectric.buildService(AdhanPlayService::class.java).create().get()

    @Test
    fun watchFollowsTheSetting() {
        val app = RuntimeEnvironment.getApplication()
        val sm = app.getSystemService(SensorManager::class.java)
        val shadow: ShadowSensorManager = Shadows.shadowOf(sm)
        val hasSensor = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null
        val s = service()

        PStore(app).setB("flip_on", false)
        assertFalse("الميزة مقفولة، مفيش تسجيل", s.flipWatchAllowed())
        assertFalse(s.startFlipWatch())
        assertTrue(shadow.listeners.isEmpty())

        PStore(app).setB("flip_on", true)
        assertTrue("المفتاح مفعّل", s.flipWatchAllowed())
        assertEquals("التسجيل بيعتمد على وجود مستشعر", hasSensor, s.startFlipWatch())
        assertEquals(hasSensor, shadow.listeners.isNotEmpty())

        s.stopFlipWatch()
        assertTrue("بعد الإيقاف مفيش مستمع", shadow.listeners.isEmpty())
    }

    @Test
    fun faceDownPausesAndLiftingResumes() {
        val s = service()
        FlipSilence.reset()
        assertEquals(FlipSilence.NONE, s.onFlipSample(0f, 1_000L))
        assertEquals(FlipSilence.NONE, s.onFlipSample(-10f, 2_000L))
        assertEquals(FlipSilence.PAUSE, s.onFlipSample(-10f, 2_600L))
        assertTrue("الصوت اتوقف", s.flipPaused)
        assertEquals(FlipSilence.NONE, s.onFlipSample(-10f, 2_700L))
        assertEquals(FlipSilence.RESUME, s.onFlipSample(0f, 2_800L))
        assertFalse("الصوت رجع", s.flipPaused)
    }
}
