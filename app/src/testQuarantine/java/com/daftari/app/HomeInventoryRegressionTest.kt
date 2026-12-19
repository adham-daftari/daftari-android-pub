package com.daftari.app

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.data.Prefs
import com.daftari.app.ui.design.ThemeStore
import com.daftari.app.ui.home.MoslayHomeFragment
import com.daftari.app.ui.misc.SettingsScreen
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

/**
 * حارس ضد اختفاء عناصر الرئيسية — الجرد الكامل في `docs/home-inventory.md`.
 *
 * السبب: الرئيسية بقت `MoslayHomeFragment` (بتحمّل `home_moslay` لوحدها)، فكل اللي كان بيتبني
 * في `HomeFragment.draw` اختفى من غير ما حد ياخد باله: بطاقة «صلوات اليوم»، «آية اليوم»،
 * «حديث اليوم»، «إنجاز اليوم»، رابط «دفتر اليوم»، ووضع كبار السن. الاختبارات هنا بتفشل لو أي
 * واحد منهم رجع يختفي، وبتفشل كمان لو ترس الإعدادات اتشال من الهيدر.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar")
class HomeInventoryRegressionTest {

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    private fun texts(v: View, out: MutableList<String> = ArrayList()): List<String> {
        if (v is android.widget.TextView) out.add(v.text?.toString() ?: "")
        if (v is ViewGroup) for (i in 0 until v.childCount) texts(v.getChildAt(i), out)
        return out
    }

    private fun homeTexts(): List<String> {
        ThemeStore(ctx).tourSeen = true
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        ShadowLooper.idleMainLooper()
        val f = a.supportFragmentManager.findFragmentById(R.id.container)
        assertTrue("الرئيسية لازم تكون MoslayHomeFragment", f is MoslayHomeFragment)
        return texts(a.window.decorView)
    }

    private fun assertOnHome(label: String) {
        val t = homeTexts()
        assertTrue(
            "«$label» مش موجود على الرئيسية — ده عنصر كان موجود واتشال (docs/home-inventory.md §ب)",
            t.any { it.contains(label) }
        )
    }

    @Test
    fun prayerCardWithTodayProgressIsOnTheHome() {
        Prefs(ctx).welcomed = true
        assertOnHome("صلّ في الوقت مع تنبيهات دقيقة")
        assertOnHome("مواقيت اليوم محسوبة لموقعك المحفوظ")
    }

    @Test
    fun dailyAyahIsOnTheHome() {
        Prefs(ctx).welcomed = true
        assertOnHome("آية اليوم")
        assertOnHome("سورة ")
    }

    @Test
    fun dailyHadithWithItsSourceIsOnTheHome() {
        Prefs(ctx).welcomed = true
        assertOnHome("حديث اليوم")
        assertOnHome("صحيح البخاري")
    }

    @Test
    fun todayProgressCardIsOnTheHome() {
        Prefs(ctx).welcomed = true
        assertOnHome("إنجاز اليوم")
    }

    @Test
    fun dayBookShortcutIsOnTheHome() {
        Prefs(ctx).welcomed = true
        assertOnHome("دفتر اليوم")
    }

    @Test
    fun gearInTheHeaderOpensSettings() {
        Prefs(ctx).welcomed = true
        ThemeStore(ctx).tourSeen = true
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        ShadowLooper.idleMainLooper()
        val root = a.supportFragmentManager.findFragmentById(R.id.container)?.view
        requireNotNull(root) { "الرئيسية ما اتركبتش" }
        val gear: ImageView = root.findViewById(R.id.mh_gear)
        assertTrue("ترس الإعدادات مش في هيدر الرئيسية", root.findViewById<ImageView>(R.id.mh_gear) != null)
        gear.performClick()
        ShadowLooper.idleMainLooper()
        val now = a.supportFragmentManager.findFragmentById(R.id.container)
        assertTrue("الترس مش بيفتح شاشة الإعدادات", now is SettingsScreen)
    }

    @Test
    fun elderlyModeStillShowsTheSimplifiedHome() {
        Prefs(ctx).welcomed = true
        com.daftari.app.tools.T.sp(ctx).edit().putBoolean("elderly", true).apply()
        try {
            assertOnHome("وضع كبار السن مفعّل")
        } finally {
            com.daftari.app.tools.T.sp(ctx).edit().putBoolean("elderly", false).apply()
        }
    }
}
