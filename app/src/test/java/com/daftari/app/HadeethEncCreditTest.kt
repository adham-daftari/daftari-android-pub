package com.daftari.app

import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.daftari.app.library.Adhkar2Screen
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** شرط HadeethEnc: نسبة ظاهرة للمستخدم، لا داخل ملف البيانات فقط. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class HadeethEncCreditTest {
    private fun texts(v: View, out: MutableList<String> = mutableListOf()): List<String> {
        if (v is TextView) out.add(v.text.toString())
        if (v is ViewGroup) for (i in 0 until v.childCount) texts(v.getChildAt(i), out)
        return out
    }

    @Test fun adhkarScreenShowsCredit() {
        val ctl = Robolectric.buildActivity(MainActivity::class.java).setup()
        val a = ctl.get()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, Adhkar2Screen()).commitNow()
        repeat(6) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        val all = texts(a.window.decorView)
        assertTrue("سطر نسبة HadeethEnc مش موجود في شاشة الأذكار: $all", all.any { it.contains("HadeethEnc.com") })
        assertTrue("سند المؤلف مش ظاهر في الشاشة: لا يوجد نص تخريج", all.any { it.contains("البخاري مع الفتح") })
        assertTrue("عدد الأذكار في الشاشة مش 291: $all", all.any { it.contains("291") })
        ctl.pause().stop().destroy()
    }
}
