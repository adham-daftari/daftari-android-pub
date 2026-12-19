package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.fragment.app.Fragment
import com.daftari.app.quran.MushafFragment
import com.daftari.app.ui.adhkar.AdhkarFragment
import com.daftari.app.ui.home.MoslayHomeFragment
import com.daftari.app.ui.misc.MoreFragment
import com.daftari.app.tools.QiblaScreen
import com.daftari.app.ui.misc.SabhaFragment
import com.daftari.app.ui.misc.SettingsScreen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** صور للواجهات الحقيقية من نفس الكود والبيانات — مش من جهاز. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class AppShotTest {
    private fun shot(a: MainActivity, f: Fragment, name: String) {
        a.supportFragmentManager.beginTransaction().replace(R.id.container, f).commitNow()
        repeat(25) { shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(60) }
        val root = a.window.decorView
        val w = 1080; val h = 2280
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File("/tmp/shots/app").mkdirs()
        File("/tmp/shots/app/$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    @Test fun home() { shot(Robolectric.buildActivity(MainActivity::class.java).setup().get(), MoslayHomeFragment(), "home") }
    @Test fun mushaf() { shot(Robolectric.buildActivity(MainActivity::class.java).setup().get(), MushafFragment(), "mushaf") }
    @Test fun adhkar() { shot(Robolectric.buildActivity(MainActivity::class.java).setup().get(), AdhkarFragment(), "adhkar") }
    @Test fun more() { shot(Robolectric.buildActivity(MainActivity::class.java).setup().get(), MoreFragment(), "more") }
    @Test fun settings() { shot(Robolectric.buildActivity(MainActivity::class.java).setup().get(), SettingsScreen(), "settings") }
    @Test fun sabha() { shot(Robolectric.buildActivity(MainActivity::class.java).setup().get(), SabhaFragment(), "sabha") }
    @Test fun qibla() { shot(Robolectric.buildActivity(MainActivity::class.java).setup().get(), QiblaScreen(), "qibla") }
}
