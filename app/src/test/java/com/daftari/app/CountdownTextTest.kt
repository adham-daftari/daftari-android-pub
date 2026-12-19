package com.daftari.app

import com.daftari.app.prayer.PrayerEngine
import com.daftari.app.tools.WhatNow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * عدّاد الصلاة القادمة: الدقايق بتختفي في حالة واحدة مقصودة (لما تبقى صفر)،
 * أو لما بتتقرب لأقرب ساعة (٥٥ دقيقة فأكتر). أي اختفاء تاني عيب.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class CountdownTextTest {

    @Test fun minutesAppearWheneverTheyAreNotZero() {
        val sixOhSix = 6L * 3600_000 + 6 * 60_000
        val t = WhatNow.leftAr(sixOhSix)
        assertTrue("الدقايق لازم تبان لما باقي ٦ ساعات و٦ دقايق، لكن الناتج «$t»", Regex("دقائق|دقيقة|دقيقتان").containsMatchIn(t))
        assertTrue("الناتج لازم يكون فيه 6 دقايق: «$t»", t.contains("6"))
    }

    @Test fun exactlyWholeHoursDropMinutesOnPurpose() {
        assertEquals("ساعة كاملة من غير دقايق", "6 ساعات", WhatNow.leftAr(6L * 3600_000))
    }

    @Test fun fiftyNineMinutesRoundUpToTheHour() {
        assertEquals("59 دقيقة بتتقرب لساعة كاملة", "6 ساعات", WhatNow.leftAr(6L * 3600_000 - 60_000))
    }

    @Test fun underAnHourShowsMinutesOnly() {
        val t = WhatNow.leftAr(9L * 60_000)
        assertTrue("لازم يبان «9 دقائق»: «$t»", t.contains("9") && Regex("دقائق|دقيقة|دقيقتان").containsMatchIn(t))
    }

    /**
     * الاسم القديم (countdownUsesArabicIndicDigitsOnly) بقى غلط بعد قرار المستخدم
     * (10 ديسمبر 2026: «الأرقام تبقى 11:42 و1448 … مش ١١:٤٢»). الحارس دلوقتي بيمنع الهندية.
     */
    @Test fun countdownUsesWesternDigitsOnly() {
        val t = WhatNow.leftAr(3L * 3600_000 + 9 * 60_000)
        assertTrue("في أرقام هندية في العدّاد: «$t»", t.none { it in '\u0660'..'\u0669' })
    }

    /**
     * @Ignore — مقيس في 11 ديسمبر 2026: الشاشة الرئيسية المعروضة بقت MoslayHomeFragment (شكل المصلي)
     * وعدّادها رقمي «00:00:00» مش نص بكلمات، فمفيش «باقي …» في شجرة الرئيسية («مفيش عدّاد في الرئيسية»).
     * الصيغة بالكلمات انتقلت لبطاقة المحراب، ومغطاة في MihrabTest.countdownAr.
     * قرار البارنت (11 ديسمبر، منقول عن المستخدم): «الرئيسية تفضل 10 بلاطات زي المصلي بالحرف».
     * ما تشيلش الاختبار: لو رجّعنا عدّاد بكلمات على الرئيسية، شيل @Ignore وخلّيه يعدّي.
     */
    @org.junit.Ignore("الرئيسية الجديدة عدّادها رقمي؛ الصيغة بالكلمات مغطاة في MihrabTest")
    @Test fun homeCountdownOnlyHidesMinutesInTheIntendedCases() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        com.daftari.app.ui.design.ThemeStore(a).tourSeen = true
        com.daftari.app.data.Prefs(a).welcomed = true
        a.supportFragmentManager.beginTransaction()
            .replace(R.id.container, com.daftari.app.ui.home.HomeFragment()).commitNow()
        repeat(15) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        var shown = ""
        fun walk(v: android.view.View) {
            if (v is android.widget.TextView) {
                val t = v.text?.toString() ?: ""
                // النص بقى «باقي …» بنفس صيغة بطاقة المحراب (من غير تنوين) بعد توحيد العدّاد
                if (t.startsWith("باقي ") || t.startsWith("باقٍ ") || t.startsWith("حان الآن")) shown = t
            }
            if (v is android.view.ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(a.window.decorView)
        assertTrue("مفيش عدّاد في الرئيسية", shown.isNotBlank())
        val np = PrayerEngine.nextPrayer(com.daftari.app.data.Prefs(a)) ?: return
        val leftMin = (np.second.time - System.currentTimeMillis()) / 60_000
        val rem = leftMin % 60
        val hasMinutes = Regex("دقائق|دقيقة|دقيقتان").containsMatchIn(shown)
        if (!hasMinutes && leftMin >= 60) {
            assertTrue("الدقايق اختفت والعدّاد «$shown» والفاضل $leftMin دقيقة (الباقي $rem) وده مش صفر ولا تقريب ساعة", rem == 0L || rem >= 55)
        }
    }
}
