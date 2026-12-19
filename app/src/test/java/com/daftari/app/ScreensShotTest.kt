package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.ui.design.NavMemo
import com.daftari.app.ui.design.ThemeStore
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** لقطات حقيقية من التطبيق نفسه (رسم فعلي بالكانفاس في وضع NATIVE)، مكتوبة في /tmp/shots. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class ScreensShotTest {
    private val w = 1080
    private val screenH = 2280

    @Before fun setUp() {
        val st = ThemeStore(ApplicationProvider.getApplicationContext()); st.tourSeen = true; st.newShape = true
        NavMemo.forget(ApplicationProvider.getApplicationContext())
        File("/tmp/shots").mkdirs()
    }

    private fun idle() = shadowOf(android.os.Looper.getMainLooper()).idle()

    private fun activity(): MainActivity {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        repeat(30) { idle(); Thread.sleep(30) }
        return a
    }

    /** يرسم شاشة كاملة (بارتفاع المحتوى) ويحفظ: كامل + أعلى الشاشة + أسفلها */
    private fun shot(name: String, v: View) {
        idle()
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                  View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        val h = v.measuredHeight.coerceAtLeast(screenH)
        v.layout(0, 0, w, h)
        idle()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(android.graphics.Color.WHITE)
        v.draw(Canvas(bmp))
        idle()
        File("/tmp/shots/$name-full.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val top = Bitmap.createBitmap(bmp, 0, 0, w, Math.min(screenH, h))
        File("/tmp/shots/$name.png").outputStream().use { top.compress(Bitmap.CompressFormat.PNG, 100, it) }
        if (h > screenH) {
            val bottom = Bitmap.createBitmap(bmp, 0, Math.max(0, h - screenH), w, screenH)
            File("/tmp/shots/$name-bottom.png").outputStream().use { bottom.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    private fun open(a: MainActivity, f: Fragment) {
        a.supportFragmentManager.beginTransaction().replace(R.id.container, f).commitNow()
        repeat(10) { idle() }
    }

    @Test fun home() {
        val a = activity()
        shot("home", a.window.decorView)
    }

    @Test fun settings() {
        val a = activity()
        val f = com.daftari.app.ui.misc.SettingsScreen()
        open(a, f)
        repeat(10) { idle() }
        shot("settings", f.requireView())
    }

    @Test fun location() {
        val a = activity(); val f = com.daftari.app.prayer.LocationScreen(); open(a, f)
        shot("location", f.requireView())
    }

    @Test fun tasbihSettings() {
        val a = activity(); val f = com.daftari.app.ui.misc.TasbihSettingsScreen(); open(a, f)
        shot("tasbih-settings", f.requireView())
    }

    @Test fun adhkarSettings() {
        val a = activity(); val f = com.daftari.app.ui.misc.AdhkarSettingsScreen(); open(a, f)
        shot("adhkar-settings", f.requireView())
    }

    @Test fun course() {
        val a = activity(); val f = com.daftari.app.course.CourseFragment(); open(a, f)
        repeat(20) { idle(); Thread.sleep(40) }
        shot("course", f.requireView())
    }

    @Test fun podcast() {
        val a = activity(); val f = com.daftari.app.podcast.PodcastsFragment(); open(a, f)
        repeat(20) { idle(); Thread.sleep(40) }
        shot("podcast", f.requireView())
    }
}
