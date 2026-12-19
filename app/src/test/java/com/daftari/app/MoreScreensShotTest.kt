package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.fragment.app.Fragment
import com.daftari.app.hifz.HifzFragment
import com.daftari.app.prayer.PrayerFragment
import com.daftari.app.ui.history.HistoryFragment
import com.daftari.app.ui.misc.RamadanFragment
import com.daftari.app.ui.tasks.TasksFragment
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** صور لشاشات إضافية من نفس الكود والبيانات — تستخدم لإثبات إن ترحيل القيم ما غيّرش الشكل. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class MoreScreensShotTest {
    private fun shot(f: Fragment, name: String) {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, f).commitNow()
        repeat(25) { shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(60) }
        val root = a.window.decorView
        val w = 1080; val h = 2280
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File("/tmp/shots/more").mkdirs()
        File("/tmp/shots/more/$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    @Test fun tasks() { shot(TasksFragment(), "tasks") }
    @Test fun ramadan() { shot(RamadanFragment(), "ramadan") }
    @Test fun prayer() { shot(PrayerFragment(), "prayer") }
    @Test fun hifz() { shot(HifzFragment(), "hifz") }
    @Test fun history() { shot(HistoryFragment(), "history") }
}
