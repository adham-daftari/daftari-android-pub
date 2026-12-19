package com.daftari.app

import com.daftari.app.prayer.PrayerEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * الأكواد اللاتينية ما توصلش للواجهة.
 *
 * `PrayerEngine.METHODS` بترجم أكواد مثل `EGYPTIAN`، بس `P03Profile` و`P24CalcLog` كانوا
 * بيطبعوا `prefs.method` و`prefs.madhhab` خام، فالمستخدم بيشوف `SHAFI` و`UMM_AL_QURA`.
 * الاختبار بيثبت إن كل كود معروف له اسم عربي، وإن الكود المجهول ما بيطلعش لاتيني.
 */
class PrayerLabelsTest {

    @Test
    fun everyKnownMethodHasAnArabicName() {
        assertTrue(PrayerEngine.METHODS.isNotEmpty())
        for (code in PrayerEngine.METHODS.keys) {
            val label = PrayerEngine.methodLabel(code)
            assertTrue("اسم فاضي للكود $code", label.isNotBlank())
            assertFalse("الكود اللاتيني ظهر في الاسم: $label", label.contains(code))
        }
    }

    @Test
    fun madhhabLabelsAreArabic() {
        assertEquals("الحنفي", PrayerEngine.madhhabLabel("HANAFI"))
        for (code in PrayerEngine.MADHHABS.keys) {
            val label = PrayerEngine.madhhabLabel(code)
            assertFalse("الكود اللاتيني ظهر في الاسم: $label", label.contains(code))
        }
    }

    @Test
    fun unknownCodesDoNotLeakLatin() {
        assertFalse(PrayerEngine.methodLabel("SOMETHING_ELSE").contains("SOMETHING_ELSE"))
        assertFalse(PrayerEngine.madhhabLabel("WAT").contains("WAT"))
        // الكود الفاضي كمان ما بيرجّعش لاتيني
        assertFalse(PrayerEngine.madhhabLabel("").contains("SHAFI"))
    }
}
