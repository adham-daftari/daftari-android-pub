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

/** صور الشاشات الجديدة بعد الدمج. دي رندر من الكود (Robolectric) مش من جهاز. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class NewScreensShotTest {

    private fun shot(fr: Fragment, name: String) {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, fr).commitNow()
        repeat(16) { shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(50) }
        val root = a.window.decorView
        val w = 1080; val h = 2280
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File("/downloads/$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("SHOT $name")
    }

    @Test fun adhkar2() { shot(com.daftari.app.library.Adhkar2Screen(), "new-adhkar") }
    @Test fun hadith2Ordered() { shot(com.daftari.app.library.Hadith2Screen.of("bukhari"), "new-hadith-order") }
    @Test fun texts2() { shot(com.daftari.app.library.TextsScreen(), "new-texts2") }
    @Test fun texts() { shot(com.daftari.app.library.TextsScreen(), "new-texts") }

    @org.junit.Test
    @Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi-night")
    fun adhkarDark() { shot(com.daftari.app.library.Adhkar2Screen(), "new-adhkar-dark") }
    @Test fun tafsir3() { shot(com.daftari.app.tools.Tafsir3Screen.of(2, 255), "new-tafsir") }
    @Test fun hadith2() { shot(com.daftari.app.library.Hadith2Screen.of("bukhari"), "new-hadith") }
}
