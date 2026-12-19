package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.fragment.app.Fragment
import com.daftari.app.ui.day.DayFragment
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** صورة شاشة اليوم بالنسيج (البند ٣ من ضياء) — اختبار تصوير منفصل عشان الذاكرة. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class DayShot329Test {
    private fun shot(a: MainActivity, f: Fragment, name: String) {
        a.supportFragmentManager.beginTransaction().replace(R.id.container, f).commitNow()
        repeat(20) { shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(60) }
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
    fun dayWithMesh() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        shot(a, DayFragment(), "day329")
    }
}
