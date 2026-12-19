package com.daftari.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.ui.design.UiPacks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** قسم «الشكل الجديد»: حزم الواجهة — التفعيل والرجوع الآمن وحالة كل حزمة. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class UiPacksTest {

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("daftari", Context.MODE_PRIVATE)

    @Test
    fun onlyAvailablePacksCanBeActivated() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        prefs(ctx).edit().remove(UiPacks.PREF).commit()
        assertEquals(UiPacks.CURRENT, UiPacks.current(ctx))
        // ضياء لسه تحت الإنشاء: التفعيل مرفوض
        assertEquals("building", UiPacks.info("diya")?.status)
        assertTrue(!UiPacks.set(ctx, "diya"))
        assertTrue(!UiPacks.set(ctx, "nour"))
        assertTrue(!UiPacks.set(ctx, "لا_توجد"))
        assertEquals(UiPacks.CURRENT, UiPacks.current(ctx))
        // الحزمة الحالية متاحة وتتفعّل
        assertTrue(UiPacks.set(ctx, "v8"))
        assertEquals("v8", UiPacks.current(ctx))
    }

    @Test
    fun unknownSavedValueFallsBackSafely() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        prefs(ctx).edit().putString(UiPacks.PREF, "حزمة_تالفة").commit()
        assertEquals("الحزمة التالفة لازم ترجع للحالية", UiPacks.CURRENT, UiPacks.current(ctx))
        assertEquals(UiPacks.CURRENT, UiPacks.fallback(ctx))
        assertEquals(UiPacks.CURRENT, prefs(ctx).getString(UiPacks.PREF, ""))
    }

    @Test
    fun screenShowsEveryPackWithItsRealStatus() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val f = com.daftari.app.tools.UiPackScreen()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, f).commitNow()
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        val texts = ArrayList<String>()
        fun walk(v: android.view.View) {
            if (v is android.widget.TextView) texts.add(v.text?.toString() ?: "")
            if (v is android.view.ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(f.view!!)
        assertTrue(texts.any { it.contains("الشكل الحالي") })
        assertTrue(texts.any { it.contains("نور") })
        assertTrue(texts.any { it.contains("ضياء") })
        assertTrue("حالة ضياء لازم تكون تحت الإنشاء", texts.any { it.contains("تحت الإنشاء") })
        // ممنوع زر تفعيل لحزمة مش جاهزة
        assertTrue("فيه زر تفعيل لحزمة غير جاهزة: " + texts.filter { it.startsWith("فعّل") },
            texts.none { it.startsWith("فعّل ضياء") || it.startsWith("فعّل نور") })
        assertTrue("ما فيش أرقام لاتينية", texts.none { Regex("[0-9]").containsMatchIn(it) })
    }
}
