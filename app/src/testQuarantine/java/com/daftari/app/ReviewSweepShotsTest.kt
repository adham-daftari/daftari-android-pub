package com.daftari.app
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.fragment.app.Fragment
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.library.Adhkar2Screen
import com.daftari.app.library.LibraryFragment
import com.daftari.app.prayer.PrayerPlusFragment
import com.daftari.app.quran.QuranFragment
import com.daftari.app.ui.home.MoslayHomeFragment
import com.daftari.app.ui.misc.MoreFragment
import com.daftari.app.ui.misc.SabhaFragment
import com.daftari.app.fatawa.FatawaScreen
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** رندرات سويب المراجعة: ٣٢٠dp @ ١٠٠٪ (٩٦٠×١٩٢٠). رندر من الكود (Robolectric) — مش من جهاز. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w320dp-h640dp-xxhdpi")
class ReviewSweepShotsTest {
    private fun shot(v: View, p: String) {
        v.measure(View.MeasureSpec.makeMeasureSpec(960, View.MeasureSpec.EXACTLY),
                  View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, 960, 1920)
        val b = Bitmap.createBitmap(960, 1920, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(b))
        File(p).outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        b.recycle()
    }
    private fun render(f: Fragment, p: String): Boolean = try {
        val c = Robolectric.buildActivity(MainActivity::class.java).setup()
        val a = c.get()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, f).commitNow()
        repeat(10) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        shot(a.window.decorView, p)
        c.pause().stop().destroy()
        File(p).length() > 5000
    } catch (e: Throwable) {
        println("FAIL $p :: " + e.javaClass.simpleName + " " + (e.message ?: ""))
        false
    }
    @Test fun sweep() {
        ApplicationProvider.getApplicationContext<android.content.Context>()
        val shots = listOf(
            "fatawa" to { FatawaScreen() as Fragment },
            "library" to { LibraryFragment() as Fragment },
            "prayer" to { PrayerPlusFragment() as Fragment },
            "more" to { MoreFragment() as Fragment }
        )
        val ok = ArrayList<String>(); val bad = ArrayList<String>()
        for ((name, make) in shots) {
            val p = "/downloads/sweep-320-100-$name.png"
            if (render(make(), p)) ok.add(name) else bad.add(name)
        }
        println("SWEEP_OK=" + ok.joinToString(",") + " SWEEP_FAIL=" + bad.joinToString(","))
        assertTrue("كل الرندرات فشلت", ok.isNotEmpty())
    }
}
