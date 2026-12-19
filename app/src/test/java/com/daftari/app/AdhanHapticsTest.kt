package com.daftari.app

import com.daftari.app.prayer.AdhanHaptics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * ITM-0202 — «أنماط اهتزاز مختلفة لكل صلاة».
 *
 * الاختبار بيثبت الفجوة اللي في الخريطة بنفس تعريفها: خمس صلوات، خمسة أنماط
 * مختلفة، وكل نمط صالح للـVibrator. لو واحد اتكرر، الاختبار بيفشل — لأن التكرار
 * معناه إن المستخدم مش هيقدر يعرف الصلاة من الإحساس.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class AdhanHapticsTest {

    private val five = listOf("الفجر", "الظهر", "العصر", "المغرب", "العشاء")

    @Test
    fun everyPrayerHasItsOwnPattern() {
        val patterns = five.map { AdhanHaptics.pattern(it).toList() }
        assertEquals("خمس صلوات = خمس أنماط", 5, patterns.toSet().size)
    }

    @Test
    fun patternsArePairwiseDifferent() {
        for (i in five.indices) for (j in i + 1 until five.size) {
            assertNotEquals(
                "نمط " + five[i] + " مكرر مع " + five[j],
                AdhanHaptics.pattern(five[i]).toList(),
                AdhanHaptics.pattern(five[j]).toList()
            )
        }
    }

    @Test
    fun everyPatternIsAValidWaveform() {
        for (p in five + listOf("تنبيه تاني")) {
            val w = AdhanHaptics.pattern(p)
            assertTrue("النمط لازم يبدأ بسكون", w[0] == 0L)
            assertTrue("النمط لازم فيه اهتزاز واحد على الأقل", w.any { it > 0 })
            assertTrue("مفيش مدة سالبة", w.all { it >= 0 })
        }
    }

    @Test
    fun arabicAndEnglishNamesMapToTheSameKey() {
        assertEquals(AdhanHaptics.key("الفجر"), AdhanHaptics.key("Fajr"))
        assertEquals(AdhanHaptics.key("العشاء"), AdhanHaptics.key("Isha"))
        assertEquals("fajr", AdhanHaptics.key("الفجر"))
    }

    @Test
    fun unknownPrayerFallsBackToADefaultThatIsNotOneOfTheFive() {
        val other = AdhanHaptics.pattern("وقت النهي").toList()
        assertTrue(five.none { AdhanHaptics.pattern(it).toList() == other })
    }

    @Test
    fun vibrateDoesNotThrowAndReportsSuccess() {
        val ctx = RuntimeEnvironment.getApplication()
        assertTrue("الجهاز في الاختبار عنده هزّاز، فلازم يرجع true", AdhanHaptics.vibrate(ctx, "الفجر"))
    }
}
