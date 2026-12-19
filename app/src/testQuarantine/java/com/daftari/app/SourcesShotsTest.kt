package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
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
import java.io.File

/** شاشة المصادر: أعلى وأسفل التمرير على ١٠٠٪ و١٦٠٪ — رندر من الكود (Robolectric) مش من جهاز. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w320dp-h760dp-xhdpi")
class SourcesShotsTest {

    @Test fun shots100() = shots("100", 1f)

    @Test fun shots160() = shots("160", 1.6f)

    private fun shots(tag: String, fontScale: Float) {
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
        fun layout() {
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            root.layout(0, 0, w, h)
        }
        fun shot(name: String) {
            val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            root.draw(Canvas(b))
            val out = File("/downloads/sources-" + name + "-320x" + tag + ".png")
            out.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
            b.recycle()
            println("SHOT " + out.name + " " + out.length())
        }
        layout()
        shot("top")

        // ألوان سطر الحقوق مقابل لون العنوان
        var heading = 0; var copyright = 0; var modified = 0; var mutedRef = 0
        fun walk(v: View) {
            if (v is TextView) {
                val t = v.text?.toString().orEmpty()
                when {
                    t == "المصادر والتراخيص" -> heading = v.currentTextColor
                    t.contains("Copyright") -> copyright = v.currentTextColor
                    t.contains("نسخة معدَّلة") -> modified = v.currentTextColor
                }
            }
            if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(root)
        fun rgb(c: Int) = "(" + Color.red(c) + "," + Color.green(c) + "," + Color.blue(c) + ")"
        println("COLOURS heading=" + rgb(heading) + " copyright=" + rgb(copyright) + " modified=" + rgb(modified))

        var sv: ScrollView? = null
        fun find(v: View) { if (v is ScrollView) sv = v; if (v is ViewGroup) for (i in 0 until v.childCount) find(v.getChildAt(i)) }
        find(root)
        val s = sv!!
        val content = s.getChildAt(0)
        s.scrollTo(0, (content.height - s.height).coerceAtLeast(0))
        repeat(5) { shadowOf(Looper.getMainLooper()).idle() }
        layout()
        shot("end")
        assertTrue("التمرير مش واصل الآخر", s.scrollY >= (content.height - s.height).coerceAtLeast(0) - 1)
        ctl.pause().stop().destroy()
    }
}
