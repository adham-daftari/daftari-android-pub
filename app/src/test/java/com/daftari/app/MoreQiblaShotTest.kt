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

/**
 * صور شاشات «المزيد» و«القبلة» داخل التطبيق نفسه (Activity + ثيم التطبيق).
 * دي رندر من الكود (Robolectric) مش من جهاز.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class MoreQiblaShotTest {

    private fun shot(fr: Fragment, name: String) {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, fr).commitNow()
        repeat(12) { shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(40) }
        val root = a.window.decorView
        val w = 1080; val h = 2280
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File("/downloads").mkdirs()
        File("/downloads/$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("SHOT name=$name w=$w h=$h")
    }

    @Test fun more() { shot(com.daftari.app.ui.misc.MoreFragment(), "more-inapp") }

    @Test fun qibla() { shot(com.daftari.app.tools.QiblaScreen(), "qibla-inapp") }

    @Test fun sabha() { shot(com.daftari.app.ui.misc.SabhaFragment(), "sabha-inapp") }
}
