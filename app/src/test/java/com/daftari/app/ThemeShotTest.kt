package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import com.daftari.app.data.Prefs
import com.daftari.app.ui.design.ThemeStore
import java.io.File

/**
 * لقطات السمة: نفس الشاشة بسمتين مختلفتين وفي الوضعين.
 * الهدف إثبات بصري إن تغيير السمة بيغيّر الأسطح فعلًا.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class ThemeShotTest {

    private fun render(name: String, theme: String, height: Int = 1780) {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        ThemeStore(a).tourSeen = true
        Prefs(a).welcomed = true
        ThemeStore(a).themeId = theme
        repeat(20) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        val f = com.daftari.app.ui.misc.MoreFragment()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, f).commitNow()
        repeat(25) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        val root = a.window.decorView
        val w = 1080
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, w, height)
        repeat(15) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        val bmp = Bitmap.createBitmap(w, height, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs()
        File("/tmp/shots/$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun moreMadinaDay() = render("theme_more_madina_day", "madina")

    @Test fun moreMakkahDay() = render("theme_more_makkah_day", "makkah")

    @Test fun moreMakkahNight() {
        org.robolectric.RuntimeEnvironment.setQualifiers("+night")
        render("theme_more_makkah_night", "makkah")
    }

    @Test fun galleryColoursMakkah() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        ThemeStore(a).tourSeen = true
        Prefs(a).welcomed = true
        ThemeStore(a).themeId = "makkah"
        repeat(20) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        val f = com.daftari.app.ui.design.GalleryScreen()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, f).commitNow()
        repeat(25) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        val root = a.window.decorView
        val w = 1080; val h = 2400
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, w, h)
        repeat(15) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs()
        File("/tmp/shots/theme_gallery_makkah.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
