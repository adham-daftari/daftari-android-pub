package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import androidx.fragment.app.Fragment
import com.daftari.app.data.Prefs
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** لقطات استوديو الألوان: الافتراضي، وبعد اختيار تلات ألوان. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class ColorsShot331Test {

    private fun shot(a: MainActivity, f: Fragment, name: String, scrollToBottom: Boolean = false) {
        // مسار المستخدم الحقيقي: «أدواتي» و«استوديو الألوان» من تبويب «المزيد»
        (a.findViewById<android.view.View>(R.id.container) as? com.google.android.material.bottomnavigation.BottomNavigationView)
            ?.selectedItemId = R.id.nav_more
        shadowOf(android.os.Looper.getMainLooper()).idle()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, f).commitNow()
        repeat(20) { shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(60) }
        if (scrollToBottom) {
            val sv = (a.findViewById<android.view.View>(R.id.container) as? android.view.ViewGroup)?.getChildAt(0)
            if (sv is android.widget.ScrollView) {
                sv.scrollTo(0, 10000)
                repeat(6) { shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(40) }
            }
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

    @Test
    fun defaultTheme() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val p = Prefs(a)
        p.colorBase = 0xFF0F3D2E.toInt(); p.colorAccent = 0xFFC9A227.toInt(); p.colorPaper = 0xFFFBF7EF.toInt()
        shot(a, com.daftari.app.tools.ColorStudioScreen(), "colors-default")
    }

    @Test
    fun pickedTheme() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val p = Prefs(a)
        p.colorBase = 0xFF123F5A.toInt(); p.colorAccent = 0xFF6B4A6E.toInt(); p.colorPaper = 0xFFF2F4F1.toInt()
        shot(a, com.daftari.app.tools.ColorStudioScreen(), "colors-picked")
        shot(a, com.daftari.app.tools.ColorStudioScreen(), "colors-bottom", scrollToBottom = true)
        // نرجّع الافتراضي عشان الاختبار ما يسبش أثر
        p.colorBase = 0xFF0F3D2E.toInt(); p.colorAccent = 0xFFC9A227.toInt(); p.colorPaper = 0xFFFBF7EF.toInt()
    }
}
