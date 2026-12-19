package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.fragment.app.Fragment
import com.daftari.app.prayer.PrayerFragment
import com.daftari.app.quran.QuranFragment
import com.daftari.app.ui.day.DayFragment
import com.daftari.app.ui.misc.MoreFragment
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * مصفوفة اللقطات: ثلاثة أحجام شاشة + ٢٠٠٪ تكبير خط، كلها بالعربية (RTL).
 * المخرجات: /tmp/shots/matrix-<tag>-<screen>.png
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class)
class MatrixTest {

    private fun render(tag: String, w: Int, h: Int, screens: List<Pair<String, () -> Fragment>>, fontScale: Float = 1f) {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        if (fontScale != 1f) {
            val cfg = android.content.res.Configuration(a.resources.configuration)
            cfg.fontScale = fontScale
            a.resources.updateConfiguration(cfg, a.resources.displayMetrics)
        }
        for ((name, make) in screens) {
            try {
                a.supportFragmentManager.beginTransaction().replace(R.id.container, make()).commitNow()
                repeat(12) { shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(50) }
                val root = a.window.decorView
                repeat(2) {
                    root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
                    root.layout(0, 0, w, h)
                    repeat(6) { shadowOf(android.os.Looper.getMainLooper()).idle() }
                }
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                root.draw(Canvas(bmp))
                File("/tmp/shots").mkdirs()
                File("/tmp/shots/matrix-$tag-$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            } catch (e: Throwable) {
                File("/tmp/shots").mkdirs()
                File("/tmp/shots/matrix-$tag-$name.ERR.txt").writeText(e.toString())
            }
        }
    }

    private val screens = listOf(
        "day" to { DayFragment() as Fragment },
        "prayer" to { PrayerFragment() as Fragment },
        "quran" to { QuranFragment() as Fragment },
        "more" to { MoreFragment() as Fragment }
    )

    @Test
    @Config(qualifiers = "ar-w320dp-h640dp-xhdpi")
    fun small() = render("small", 640, 1280, screens)

    @Test
    @Config(qualifiers = "ar-w411dp-h891dp-xxhdpi")
    fun large() = render("large", 1233, 2673, screens)

    @Test
    @Config(qualifiers = "ar-w360dp-h760dp-xxhdpi")
    fun bigText() {
        render("bigtext", 1080, 2280, screens, 2.0f)
    }
}
