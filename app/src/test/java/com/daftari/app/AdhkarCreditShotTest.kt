package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import com.daftari.app.library.Adhkar2Screen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** تذييل شاشة الأذكار بنسبة التشكيل — دي رندر من الكود (Robolectric) مش من جهاز. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class AdhkarCreditShotTest {
    @Test fun footer() {
        val ctl = Robolectric.buildActivity(MainActivity::class.java).setup()
        val a = ctl.get()
        val f = Adhkar2Screen()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, f).commitNow()
        repeat(8) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        val root = a.window.decorView
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(2280, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, 1080, 2280)
        (f.view as android.widget.ScrollView).fullScroll(View.FOCUS_DOWN)
        repeat(3) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(2280, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, 1080, 2280)
        val bmp = Bitmap.createBitmap(1080, 2280, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File("/downloads/adhkar-credit-footer.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        ctl.pause().stop().destroy()
    }
}
