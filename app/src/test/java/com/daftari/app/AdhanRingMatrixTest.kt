package com.daftari.app

import android.app.NotificationManager
import android.media.AudioManager
import com.daftari.app.prayer.AdhanRing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ١٩ ديسمبر ٢٠٢٦ — مصفوفة قرار الأذان كاملة.
 *
 * ليه اختبار وحدة مش جهاز: `cmd audio set-ringer-mode silent` مش بيتطبّق على
 * الإيموليتور، فحالة «الصامت» كانت بتتقاس وهي مش مكتومة. القرار هنا دالة نقية،
 * فبيتختبر بقيم محقونة، والحالة على الجهاز بتتكتب «مش قابلة للتحقق» مش success.
 */
class AdhanRingMatrixTest {

    private val ringers = listOf(
        AudioManager.RINGER_MODE_NORMAL,
        AudioManager.RINGER_MODE_SILENT,
        AudioManager.RINGER_MODE_VIBRATE
    )
    private val filters = listOf(
        NotificationManager.INTERRUPTION_FILTER_ALL,
        NotificationManager.INTERRUPTION_FILTER_PRIORITY,
        NotificationManager.INTERRUPTION_FILTER_NONE,
        NotificationManager.INTERRUPTION_FILTER_ALARMS
    )

    @Test fun overrideAlwaysRings() {
        for (r in ringers) for (f in filters) {
            assertTrue("override لازم يرن: ringer=$r filter=$f", AdhanRing.mayRing(r, f, true))
            assertEquals("override مفيش سبب صمت", "", AdhanRing.reasonFor(r, f, true))
        }
    }

    @Test fun normalAndAllRings() {
        assertTrue(AdhanRing.mayRing(AudioManager.RINGER_MODE_NORMAL, NotificationManager.INTERRUPTION_FILTER_ALL, false))
        assertEquals("", AdhanRing.reasonFor(AudioManager.RINGER_MODE_NORMAL, NotificationManager.INTERRUPTION_FILTER_ALL, false))
    }

    @Test fun silentAndVibrateNeverRing() {
        for (r in listOf(AudioManager.RINGER_MODE_SILENT, AudioManager.RINGER_MODE_VIBRATE)) for (f in filters) {
            assertFalse("مكتوم ما يرنّش: ringer=$r filter=$f", AdhanRing.mayRing(r, f, false))
            assertTrue("السبب لازم يذكر الكتم: ringer=$r", AdhanRing.reasonFor(r, f, false).contains("مكتوم"))
        }
    }

    @Test fun dndFiltersNeverRingWhenNormal() {
        for (f in listOf(
            NotificationManager.INTERRUPTION_FILTER_PRIORITY,
            NotificationManager.INTERRUPTION_FILTER_NONE,
            NotificationManager.INTERRUPTION_FILTER_ALARMS
        )) {
            assertFalse("DND ما يرنّش: filter=$f", AdhanRing.mayRing(AudioManager.RINGER_MODE_NORMAL, f, false))
            assertEquals("وضع عدم الإزعاج مفعّل", AdhanRing.reasonFor(AudioManager.RINGER_MODE_NORMAL, f, false))
        }
    }

    @Test fun bothReasonsAreReported() {
        val why = AdhanRing.reasonFor(AudioManager.RINGER_MODE_SILENT, NotificationManager.INTERRUPTION_FILTER_NONE, false)
        assertTrue("لازم يذكر الكتم", why.contains("مكتوم"))
        assertTrue("لازم يذكر عدم الإزعاج", why.contains("عدم الإزعاج"))
    }
}
