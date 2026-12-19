package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.fragment.app.Fragment
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** لقطة شاشة «مكتبة الرسوم» (ضياء، بند ٨). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class IllusShotTest {
    private fun shot(a: MainActivity, f: Fragment, name: String, scroll: Int = 0) {
        (a.findViewById<View>(R.id.container) as? com.google.android.material.bottomnavigation.BottomNavigationView)
            ?.selectedItemId = R.id.nav_more
        shadowOf(android.os.Looper.getMainLooper()).idle()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, f).commitNow()
        repeat(18) { shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(60) }
        if (scroll > 0) {
            val sv = (a.findViewById<View>(R.id.container) as? android.view.ViewGroup)?.getChildAt(0)
            if (sv is android.widget.ScrollView) { sv.scrollTo(0, scroll); repeat(5) { shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(40) } }
        }
        val root = a.window.decorView
        val w = 1080; val h = 2280
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs()
        File("/tmp/shots/$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun top() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        shot(a, com.daftari.app.tools.IllustrationsScreen(), "illus-top")
    }

    @Test fun grid() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        shot(a, com.daftari.app.tools.IllustrationsScreen(), "illus-grid", scroll = 900)
    }

    @Test fun stars() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        shot(a, com.daftari.app.tools.IllustrationsScreen(), "illus-stars", scroll = 2450)
    }

    @Test fun lanterns() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        shot(a, com.daftari.app.tools.IllustrationsScreen(), "illus-lanterns", scroll = 3150)
    }
}
