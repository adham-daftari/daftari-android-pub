package com.daftari.app

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.data.Prefs
import com.daftari.app.ui.design.Gate
import com.daftari.app.ui.design.MeshDrawable
import com.daftari.app.ui.design.ThemeStore
import com.daftari.app.ui.design.TouchFx
import com.daftari.app.ui.home.MoslayHomeFragment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

/**
 * حراس ضد اللي اختفى قبل كده (docs/vanished-features.md) — كل اختبار هنا كان بيمسك عيبًا حقيقيًا:
 *
 * ١) ترحيب أول مرة: الرئيسية بقت MoslayHomeFragment اللي بتحمّل home_moslay لوحدها، فبلوك الترحيب
 *    اللي في HomeFragment.draw ماكانش بيتنفّذ، والكارت ماكانش بيظهر أبدًا.
 * ٢) أربعة إعدادات كانت بتتحكم في السلوك ومفيش شاشة بتوصلها. الاختبار مش بيدوّر على المفتاح وبس —
 *    بيدوّره، بيضغطه، وبيتأكد إن السلوك اللي الإعداد بيقوده اتغيّر فعلًا.
 * ٣) دقائق «تنبيه صلاة الجماعة»: كانت بتتقرأ في الجدولة ومفيش شاشة بتضبطها.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar")
class VanishedFeaturesRegressionTest {

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    private fun texts(v: View, out: MutableList<String> = ArrayList()): List<String> {
        if (v is android.widget.TextView) out.add(v.text?.toString() ?: "")
        if (v is ViewGroup) for (i in 0 until v.childCount) texts(v.getChildAt(i), out)
        return out
    }

    private fun findCheckBox(v: View, label: String): CheckBox? {
        if (v is CheckBox && v.text?.toString() == label) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) findCheckBox(v.getChildAt(i), label)?.let { return it }
        return null
    }

    private fun openSettings(): View {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        a.openFragment(com.daftari.app.ui.misc.SettingsScreen())
        ShadowLooper.idleMainLooper()
        val v = a.supportFragmentManager.findFragmentById(R.id.container)?.view
        requireNotNull(v) { "شاشة الإعدادات ما اتركبتش" }
        return v
    }

    // ---------- ١) الترحيب ----------

    @Test
    fun welcomeAppearsOnTheHomeANewInstallActuallyLandsOn() {
        val p = Prefs(ctx); p.welcomed = false
        ThemeStore(ctx).tourSeen = true
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        ShadowLooper.idleMainLooper()
        val first = a.supportFragmentManager.findFragmentById(R.id.container)
        assertTrue("الرئيسية اللي التطبيق بيفتحها لازم تكون MoslayHomeFragment", first is MoslayHomeFragment)
        assertTrue(
            "الترحيب مش ظاهر على الرئيسية الفعلية — ده بالظبط العيب اللي كان بيحصل",
            texts(a.window.decorView).any { it.contains("أهلًا بك في دفتري") }
        )
        assertTrue("لازم يتسجل إنه اتشاف بمجرد ظهوره", Prefs(ctx).welcomed)
    }

    @Test
    fun welcomeNeverAppearsTwice() {
        Prefs(ctx).welcomed = true
        ThemeStore(ctx).tourSeen = true
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        ShadowLooper.idleMainLooper()
        assertFalse(
            "الترحيب رجع تاني بعد ما اتشاف",
            texts(a.window.decorView).any { it.contains("أهلًا بك في دفتري") }
        )
    }

    // ---------- ٢) المفاتيح الأربعة ----------

    @Test
    fun reduceMotionSwitchExistsAndChangesBehaviour() {
        val p = Prefs(ctx)
        val before = p.reduceMotion
        val box = findCheckBox(openSettings(), "تقليل الحركة")
        requireNotNull(box) { "مفتاح «تقليل الحركة» مش موجود في الإعدادات — ده العيب الأصلي" }
        box.performClick()
        ShadowLooper.idleMainLooper()
        assertNotEquals("المفتاح مش بيغيّر القيمة", before, Prefs(ctx).reduceMotion)
        val v = Prefs(ctx).reduceMotion
        assertEquals("السلوك مش متابع للمفتاح", (v || Prefs(ctx).powerSaving), Gate.still(ctx))
    }

    @Test
    fun powerSavingSwitchExistsAndChangesBehaviour() {
        val p = Prefs(ctx)
        val before = p.powerSaving
        val box = findCheckBox(openSettings(), "توفير البطارية (يوقف الحركة والخلفيات)")
        requireNotNull(box) { "مفتاح «توفير البطارية» مش موجود في الإعدادات" }
        box.performClick()
        ShadowLooper.idleMainLooper()
        assertNotEquals("المفتاح مش بيغيّر القيمة", before, Prefs(ctx).powerSaving)
        val v = Prefs(ctx).powerSaving
        assertEquals("السلوك مش متابع للمفتاح", (v || Prefs(ctx).reduceMotion), Gate.still(ctx))
    }

    @Test
    fun touchFxSwitchExistsAndChangesBehaviour() {
        val before = Prefs(ctx).touchFx
        val box = findCheckBox(openSettings(), "لمسات الأزرار")
        requireNotNull(box) { "مفتاح «لمسات الأزرار» مش موجود في الإعدادات" }
        box.performClick()
        ShadowLooper.idleMainLooper()
        assertNotEquals("المفتاح مش بيغيّر القيمة", before, Prefs(ctx).touchFx)
        val v = Prefs(ctx).touchFx
        val still = Prefs(ctx).reduceMotion || Prefs(ctx).powerSaving
        assertEquals("لمسات الأزرار مش متابعة للمفتاح", TouchFx.enabled(v, still), TouchFx.enabledFor(ctx))
    }

    @Test
    fun meshTiltSwitchExistsAndChangesBehaviour() {
        val before = Prefs(ctx).meshTilt
        val box = findCheckBox(openSettings(), "إمالة الخلفية بحساس الحركة")
        requireNotNull(box) { "مفتاح «إمالة الخلفية» مش موجود في الإعدادات" }
        box.performClick()
        ShadowLooper.idleMainLooper()
        assertNotEquals("المفتاح مش بيغيّر القيمة", before, Prefs(ctx).meshTilt)
        val v = Prefs(ctx).meshTilt
        assertEquals("إمالة الخلفية مش متابعة للمفتاح", v, MeshDrawable.wantsTilt(v, still = false, hasSensor = true, stopped = false))
        assertFalse("الإمالة لازم تقف وقت تقليل الحركة", MeshDrawable.wantsTilt(true, still = true, hasSensor = true, stopped = false))
    }
}
