package com.daftari.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.daftari.app.ui.design.Packs
import com.daftari.app.ui.design.ThemeStore
import com.daftari.app.ui.design.Themer

/**
 * هل الحزمة بتوصل للشاشات فعلًا؟ الاختبار بيقيس المسار كامل:
 * packs.json → Packs.colors → Themer.wrap → PackResources → R.color.*
 * لو فشل، الفشل بيقول أي خطوة مكسورة.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class ThemePipelineTest {

    private fun ctx(): Context = ApplicationProvider.getApplicationContext()

    @Test fun packsFileHasTwelveDistinctThemes() {
        val c = ctx()
        Packs.load(c)
        assertTrue("عدد السمات مش ١٢", Packs.themes.size == 12)
        val makkah = Packs.colors(c, "makkah", false, false, false, false)
        val madina = Packs.colors(c, "madina", false, false, false, false)
        assertTrue("الحزمتين بنفس اللون الأساسي", makkah["primary"] != madina["primary"])
        assertTrue("الحزمتين بنفس خلفية الصفحة", makkah["cream"] != madina["cream"])
    }

    @Test fun wrapOverridesResourceColours() {
        val c = ctx()
        ThemeStore(c).themeId = "makkah"
        val wrapped = Themer.wrap(c)
        val accent = wrapped.resources.getColor(R.color.accent, null)
        val cream = wrapped.resources.getColor(R.color.cream, null)
        val plainAccent = c.resources.getColor(R.color.accent, null)
        val plainCream = c.resources.getColor(R.color.cream, null)
        assertTrue("R.color.accent ما اتغيّرش بالحزمة: ${Integer.toHexString(accent)} == ${Integer.toHexString(plainAccent)}", accent != plainAccent)
        assertTrue("R.color.cream ما اتغيّرش بالحزمة: ${Integer.toHexString(cream)} == ${Integer.toHexString(plainCream)}", cream != plainCream)
    }

    @Test fun nightMapIsDifferentFromDay() {
        val c = ctx()
        val day = Packs.colors(c, "makkah", false, false, false, false)
        val night = Packs.colors(c, "makkah", true, false, false, false)
        assertTrue("مفيش فرق بين نهاري وليلي لنفس السمة", day["cream"] != night["cream"])
    }
}
