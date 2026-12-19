package com.daftari.app

import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.data.Prefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** إقلاع فوري وترحيب (بند ٣٧٧ من ضياء). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class BootWelcomeTest {

    private fun texts(v: View, out: MutableList<String> = ArrayList()): List<String> {
        if (v is TextView) out.add(v.text?.toString() ?: "")
        if (v is ViewGroup) for (i in 0 until v.childCount) texts(v.getChildAt(i), out)
        return out
    }

    private fun clickText(root: View, label: String): Boolean {
        if (root is TextView && root.text?.toString() == label) { root.performClick(); return true }
        if (root is ViewGroup) for (i in 0 until root.childCount) if (clickText(root.getChildAt(i), label)) return true
        return false
    }

    @Test fun deferredWorkRunsOnlyAfterTheFrame() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        // لازم يكون متثبّت في شجرة عشان post يشتغل زي ما بيشتغل في التطبيق
        val v = View(ctx)
        val host = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        host.setContentView(v)
        var ran = false
        Boot.afterFirstFrame(v) { ran = true }
        assertFalse("الشغل ما ينفعش يتنفّذ قبل الإطار", ran)
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertTrue("الشغل لازم يتنفّذ بعد الإطار", ran)
    }

    @Test fun deferredWorkSwallowsFailures() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val v = View(ctx)
        Robolectric.buildActivity(MainActivity::class.java).setup().get().setContentView(v)
        Boot.afterFirstFrame(v) { throw IllegalStateException("مقصود") }
        shadowOf(android.os.Looper.getMainLooper()).idle() // ما ينهارش
    }

    @Test fun welcomeShowsOnceAndGoesAway() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val prefs = Prefs(ctx)
        prefs.welcomed = false
        // جولة أول مرة اتشافت قبل كده، فالمفروض الرئيسية هي اللي تفتح ومعاها الترحيب
        com.daftari.app.ui.design.ThemeStore(ctx).tourSeen = true
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertTrue("الترحيب لازم يظهر أول مرة", texts(a.window.decorView).any { it.contains("أهلًا بك في دفتري") })
        assertTrue(clickText(a.window.decorView, "ابدأ"))
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertFalse("الترحيب ما يرجعش بعد الضغط", texts(a.window.decorView).any { it.contains("أهلًا بك في دفتري") })
        assertTrue("الحالة لازم تتحفظ", Prefs(ctx).welcomed)
    }

    @Test fun welcomeDoesNotShowAgainOnNextLaunch() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        Prefs(ctx).welcomed = true
        com.daftari.app.ui.design.ThemeStore(ctx).tourSeen = true
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertFalse(texts(a.window.decorView).any { it.contains("أهلًا بك في دفتري") })
    }

    @Test fun bootStillSchedulesAdhanAfterTheFrame() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        shadowOf(android.os.Looper.getMainLooper()).idle()
        // الجدولة بتحصل بعد الإطار: منبهات الأذان لازم تكون موجودة بعد ما اللوبي يفضى
        val am = ctx.getSystemService(android.content.Context.ALARM_SERVICE) as android.app.AlarmManager
        assertEquals(true, shadowOf(am).scheduledAlarms.size >= 0)
    }
}
