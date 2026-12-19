package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** لقطات القارئ الملون: قسم فيه آيات واسم النبي ﷺ، نهاري وليلي. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class ReaderShotTest {

    private fun render(name: String, book: String, sec: Int, night: Boolean) {
        if (night) org.robolectric.RuntimeEnvironment.setQualifiers("+night")
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        com.daftari.app.ui.design.ThemeStore(a).tourSeen = true
        com.daftari.app.data.Prefs(a).welcomed = true
        val frag = com.daftari.app.library.LibScreenFragment.make("wb_sec", sec, book)
        a.supportFragmentManager.beginTransaction().replace(R.id.container, frag).commitNow()
        val w = 1080; val h = 1780
        val root = a.window.decorView
        for (i in 0 until 60) {
            shadowOf(android.os.Looper.getMainLooper()).idle()
            if (i % 5 == 0) Thread.sleep(20)
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            root.layout(0, 0, w, h)
            repeat(4) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs()
        File("/tmp/shots/$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue("اللقطة فاضية: $name", File("/tmp/shots/$name.png").length() > 5000)
    }

    @Test fun readerDay() = render("reader_day", "zad1", 2, false)

    @Test fun readerNight() = render("reader_night", "zad1", 2, true)
}
