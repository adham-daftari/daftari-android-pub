package com.daftari.app

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.ui.design.AstrolabePrayerPanel
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** حالتا الموقع: «بلا مدينة» مقابل مدينة مختارة. رندر من الكود، مش من جهاز. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class LocationStateTest {
    private fun texts(v: View, out: MutableList<String> = mutableListOf()): List<String> {
        if (v is TextView) out.add(v.text.toString())
        if (v is ViewGroup) for (i in 0 until v.childCount) texts(v.getChildAt(i), out)
        return out
    }

    private fun renderHome(): List<String> {
        val ctl = Robolectric.buildActivity(MainActivity::class.java).setup()
        val a = ctl.get()
        a.supportFragmentManager.beginTransaction()
            .replace(R.id.container, AstrolabePrayerPanel.open(false)).commitNow()
        repeat(5) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        val root = a.window.decorView
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(2280, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, 1080, 2280)
        val t = texts(root)
        ctl.pause().stop().destroy()
        return t
    }

    private fun prefs() = ApplicationProvider.getApplicationContext<Context>()
        .getSharedPreferences("daftari", Context.MODE_PRIVATE)

    @Test fun noCityHidesTimings() {
        prefs().edit().clear().apply()
        val t = renderHome()
        assertTrue("لازم تظهر حالة بلا مدينة: $t", t.any { it.contains("لم تحدد مدينتك") })
        assertTrue("لازم رسالة كارت المواقيت: $t", t.any { it.contains("المواقيت محتاجة مدينتك") })
        assertTrue("لازم زر تحديد المدينة: $t", t.any { it == "حدد مدينتك" })
        assertFalse("ممنوع عرض الصلاة القادمة بلا مدينة: $t", t.any { it.contains("الصلاة القادمة") })
        assertFalse("ممنوع ادعاء القبلة بلا مدينة: $t", t.any { it.contains("الشمال الحقيقي") })
    }

    @Test fun ctaOpensLocationScreen() {
        prefs().edit().clear().apply()
        val ctl = Robolectric.buildActivity(MainActivity::class.java).setup()
        val a = ctl.get()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, AstrolabePrayerPanel.open(false)).commitNow()
        repeat(5) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        val root = a.window.decorView
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(2280, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, 1080, 2280)
        val cta = texts2Views(root).firstOrNull { (it.text?.toString() ?: "") == "حدد مدينتك" }
        assertNotNull("زر «حدد مدينتك» مفقود", cta)
        // الزر لازم يكون داخل الشاشة المرئية فعلًا، مش تحت الطية
        val loc = IntArray(2); cta!!.getLocationInWindow(loc)
        val h = cta.height
        assertTrue("الزر خارج الشاشة: y=${loc[1]} h=$h", loc[1] >= 0 && loc[1] + h <= 2280)
        cta.performClick(); shadowOf(android.os.Looper.getMainLooper()).idle()
        val cur = a.supportFragmentManager.findFragmentById(R.id.container)
        assertTrue("الضغط لم يفتح LocationScreen: ${cur?.javaClass?.name}",
            cur is com.daftari.app.prayer.LocationScreen)
        ctl.pause().stop().destroy()
    }

    private fun texts2Views(v: View, out: MutableList<TextView> = mutableListOf()): List<TextView> {
        if (v is TextView) out.add(v)
        if (v is ViewGroup) for (i in 0 until v.childCount) texts2Views(v.getChildAt(i), out)
        return out
    }

    @Test fun chosenCityShowsTimings() {
        prefs().edit().clear().apply()
        prefs().edit().putBoolean("location_set", true).putString("cityName", "الإسكندرية")
            .putLong("lat", java.lang.Double.doubleToRawLongBits(31.2001))
            .putLong("lon", java.lang.Double.doubleToRawLongBits(29.9187)).apply()
        val t = renderHome()
        assertTrue("المدينة المختارة لازم تظهر: $t", t.any { it.contains("الإسكندرية") })
        assertTrue("المواقيت لازم تظهر: $t", t.any { it.contains("الصلاة القادمة") })
        assertFalse("ممنوع رسالة بلا مدينة: $t", t.any { it.contains("المواقيت محتاجة مدينتك") })
    }
}
