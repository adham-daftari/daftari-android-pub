package com.daftari.app

import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.daftari.app.tools.ToolsSettingsScreen
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** تسمية حجم الخط: لا ادعاء ٤٠٠٪ والقيمة الفعلية ١٦٠٪. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class FontLabelTest {
    private fun texts(v: View, out: MutableList<String> = mutableListOf()): List<String> {
        if (v is TextView) out.add(v.text.toString())
        if (v is ViewGroup) for (i in 0 until v.childCount) texts(v.getChildAt(i), out)
        return out
    }

    @Test fun elderlyLabelHasNoFourHundredClaim() {
        val ctl = Robolectric.buildActivity(MainActivity::class.java).setup()
        val a = ctl.get()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, ToolsSettingsScreen()).commitNow()
        repeat(6) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        val all = texts(a.window.decorView)
        assertFalse("ادعاء ٤٠٠٪ لسه موجود: $all", all.any { it.contains("٤٠٠") })
        assertTrue("خيار «وضع كبار السن» مفقود: $all", all.any { it.contains("وضع كبار السن") })
        assertTrue("سطر النسبة ١٦٠٪ مفقود: $all", all.any { it.contains("١٦٠") })
        ctl.pause().stop().destroy()
    }
}
