package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import com.daftari.app.hifz.PracticeScreen
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** التبويبات التلاتة زي ما هي في الكود دلوقتي — دي رندر من الكود (Robolectric) مش من جهاز. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w320dp-h760dp-xhdpi")
class PracticeShotsTest {

    @Test
    fun threeTabs() { shots("100", 1.0f) }

    @Test
    fun threeTabsAt160() { shots("160", 1.6f) }

    @Test
    fun threeTabsAt130() { shots("130", 1.3f) }

    private fun shots(tag: String, fontScale: Float) {
        for (tab in 0..2) {
            val ctl = Robolectric.buildActivity(MainActivity::class.java).setup()
            val a = ctl.get()
            if (fontScale != 1f) {
                val cfg = android.content.res.Configuration(a.resources.configuration)
                cfg.fontScale = fontScale
                a.resources.updateConfiguration(cfg, a.resources.displayMetrics)
            }
            val f = PracticeScreen.open(tab)
            a.supportFragmentManager.beginTransaction().replace(R.id.container, f).commitNow()
            repeat(10) { shadowOf(Looper.getMainLooper()).idle() }
            val root = a.window.decorView
            val w = (320 * a.resources.displayMetrics.density).toInt()
            val h = (760 * a.resources.displayMetrics.density).toInt()
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            root.layout(0, 0, w, h)
            val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            root.draw(Canvas(b))
            val out = File("/downloads/practice-tab" + tab + "-320x" + tag + ".png")
            out.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
            b.recycle()
            println("TAB" + tab + " " + w + "x" + h + " bytes=" + out.length())
            assertTrue("لقطة التبويب " + tab + " فاضية", out.length() > 5000)
            ctl.pause().stop().destroy()
        }
    }
}
