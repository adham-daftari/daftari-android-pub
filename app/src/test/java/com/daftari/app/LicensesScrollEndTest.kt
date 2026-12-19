package com.daftari.app

import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.ScrollView
import android.widget.TextView
import com.daftari.app.ui.misc.LicensesScreen
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** الحشو السفلي على شاشة بتتمرر فعلًا: آخر التمرير في شاشة المصادر — قياس ٢٠٢٦-١٢-١٣. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w320dp-h760dp-xhdpi")
class LicensesScrollEndTest {

    private fun measure(fontScale: Float): String {
        val ctl = Robolectric.buildActivity(MainActivity::class.java).setup()
        val a = ctl.get()
        if (fontScale != 1f) {
            val cfg = android.content.res.Configuration(a.resources.configuration)
            cfg.fontScale = fontScale
            a.resources.updateConfiguration(cfg, a.resources.displayMetrics)
        }
        a.supportFragmentManager.beginTransaction().replace(R.id.container, LicensesScreen()).commitNow()
        repeat(10) { shadowOf(Looper.getMainLooper()).idle() }
        val root = a.window.decorView
        val w = (320 * a.resources.displayMetrics.density).toInt()
        val h = (760 * a.resources.displayMetrics.density).toInt()
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, w, h)
        var sv: ScrollView? = null
        fun find(v: View) { if (v is ScrollView) sv = v; if (v is ViewGroup) for (i in 0 until v.childCount) find(v.getChildAt(i)) }
        find(root)
        val scroll = sv!!
        val content = scroll.getChildAt(0)
        val maxScroll = (content.height - scroll.height).coerceAtLeast(0)
        scroll.scrollTo(0, maxScroll)
        repeat(5) { shadowOf(Looper.getMainLooper()).idle() }
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, w, h)
        var lowest = 0
        fun walk(v: View) {
            if (v is TextView && !v.text.isNullOrBlank() && v.isShown) {
                val p = IntArray(2).also { v.getLocationInWindow(it) }
                val bottom = p[1] + v.height - v.paddingBottom
                if (bottom > lowest) lowest = bottom
            }
            if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(scroll)
        // البند بيتقاس على حدود الحاوية نفسها مش على شريط التنقّل (تصحيح ٢٠٢٦-١٢-١٣ ٠١:٥٦).
        val sp = IntArray(2).also { scroll.getLocationInWindow(it) }
        val containerBottom = sp[1] + scroll.height
        val dens = a.resources.displayMetrics.density
        val gap = (containerBottom - lowest) / dens
        val pad = content.paddingBottom / dens
        val scrolled = scroll.scrollY
        val msg = "scale=$fontScale maxScroll=$maxScroll scrollY=$scrolled paddingBottom=${pad}dp gapToContainerBottom=${gap}dp contentH=${content.height / dens}dp viewH=${scroll.height / dens}dp"
        assertTrue("التمرير مش واصل الآخر ($scrolled من $maxScroll): $msg", scrolled >= maxScroll - 1)
        println("SCROLLEND $msg")
        ctl.pause().stop().destroy()
        return msg
    }

    @Test fun lastLineClearsNavAt100() {
        val m = measure(1f)
        val gap = Regex("gapToContainerBottom=(-?[0-9.]+)").find(m)!!.groupValues[1].toFloat()
        assertTrue("آخر حبر ملزوق في حد الحاوية (البند ٤-أ): $m", gap >= 8f)
    }

    @Test fun lastLineClearsNavAt160() {
        val m = measure(1.6f)
        val gap = Regex("gapToContainerBottom=(-?[0-9.]+)").find(m)!!.groupValues[1].toFloat()
        assertTrue("آخر حبر ملزوق في حد الحاوية عند ١٦٠٪ (البند ٤-أ): $m", gap >= 8f)
    }
}
