package com.daftari.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.ui.design.AstrolabePrayerPanel
import com.daftari.app.ui.misc.LicensesScreen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** صور حالتَي الموقع وشاشة التراخيص — دي رندر من الكود (Robolectric) مش من جهاز. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class LocationShotTest {
    private fun prefs() = ApplicationProvider.getApplicationContext<Context>()
        .getSharedPreferences("daftari", Context.MODE_PRIVATE)

    private fun shot(fragment: androidx.fragment.app.Fragment, name: String) {
        val ctl = Robolectric.buildActivity(MainActivity::class.java).setup()
        val a = ctl.get()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, fragment).commitNow()
        repeat(6) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        val root = a.window.decorView
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(2280, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, 1080, 2280)
        val bmp = Bitmap.createBitmap(1080, 2280, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File("/downloads/$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        ctl.pause().stop().destroy()
    }

    @Test fun homeNoCity() {
        prefs().edit().clear().apply()
        shot(AstrolabePrayerPanel.open(false), "home-no-city")
    }

    @Test fun homeWithCity() {
        prefs().edit().clear().apply()
        prefs().edit().putBoolean("location_set", true).putString("cityName", "الإسكندرية")
            .putLong("lat", java.lang.Double.doubleToRawLongBits(31.2001))
            .putLong("lon", java.lang.Double.doubleToRawLongBits(29.9187)).apply()
        shot(AstrolabePrayerPanel.open(false), "home-with-city")
    }

    @Test fun homeWithCityBottom() {
        prefs().edit().clear().apply()
        prefs().edit().putBoolean("location_set", true).putString("cityName", "الإسكندرية")
            .putLong("lat", java.lang.Double.doubleToRawLongBits(31.2001))
            .putLong("lon", java.lang.Double.doubleToRawLongBits(29.9187)).apply()
        val ctl = Robolectric.buildActivity(MainActivity::class.java).setup()
        val a = ctl.get()
        val f = AstrolabePrayerPanel.open(false)
        a.supportFragmentManager.beginTransaction().replace(R.id.container, f).commitNow()
        repeat(6) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        val root = a.window.decorView
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(2280, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, 1080, 2280)
        val sv = f.view as android.widget.ScrollView
        sv.fullScroll(View.FOCUS_DOWN)
        repeat(3) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(2280, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, 1080, 2280)
        val bmp = Bitmap.createBitmap(1080, 2280, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File("/downloads/home-with-city-bottom.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        // آخر صف مواقيت لازم يكون كامل داخل مساحة المحتوى، مش مغطّى بالشريط
        val bar = a.findViewById<View>(R.id.mh_tabbar)
        val container = a.findViewById<View>(R.id.container)
        val barLoc = IntArray(2); bar.getLocationInWindow(barLoc)
        val contLoc = IntArray(2); container.getLocationInWindow(contLoc)
        org.junit.Assert.assertTrue("الشريط مش أسفل المحتوى: bar=${barLoc[1]} container=${contLoc[1]}+${container.height}",
            barLoc[1] >= contLoc[1] + container.height)
        ctl.pause().stop().destroy()
    }

    @Test fun licenses() {
        prefs().edit().clear().apply()
        shot(LicensesScreen(), "licenses")
    }
}
