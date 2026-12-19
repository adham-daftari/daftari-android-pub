package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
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

/**
 * لقطة حقيقية للرئيسية الجديدة (MoslayHomeFragment) من غير محاكي:
 * الرئيسية بتتفتح في MainActivity، والـview hierarchy الحقيقي بيترسم على 720×1280.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h640dp-xhdpi")
class MoslayHomeShotTest {
    @Before fun setUp() {
        val st = ThemeStore(ApplicationProvider.getApplicationContext())
        st.tourSeen = true
        st.newShape = true
        NavMemo.forget(ApplicationProvider.getApplicationContext())
    }

    @Test fun homeShot() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        repeat(60) {
            shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(50)
        }
        val root = a.window.decorView
        val w = 720
        val h = 1280
        root.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
        )
        root.layout(0, 0, w, h)
        shadowOf(android.os.Looper.getMainLooper()).idle()
        // قياسات للتشخيص: هل الكارت تحت الشبكة بيبان كامل؟
        // الأسماء القديمة (mh_header · mh_times_card · mh_countdown) اتغيّرت في ليوت المصمم،
        // فالتستات بتشاور على الأسماء الحالية: العنوان mh_title وكارت الصلاة mh_card.
        val hdr = root.findViewById<View>(R.id.mh_title)
        val times = root.findViewById<View>(R.id.mh_card)
        val grid = root.findViewById<View>(R.id.mh_grid)
        val scroll = root.findViewById<View>(R.id.mh_scroll)
        val d = root.resources.displayMetrics.density
        fun px2dp(v: Int) = String.format(java.util.Locale.US, "%.1f", v / d)
        println("MEAS header=" + px2dp(hdr.height) + "dp times=" + px2dp(times.height) + "dp")
        println("MEAS scroll=" + px2dp(scroll.height) + "dp grid=" + px2dp(grid.height) + "dp")
        val last = (grid as android.view.ViewGroup).getChildAt(grid.childCount - 1)
        println("MEAS wordcard=" + px2dp(last.height) + "dp gridChildBottomInScroll=" + px2dp(last.bottom + grid.top - scroll.top) + "dp")
        println("MEAS scrollContentH=" + px2dp((scroll as android.view.ViewGroup).getChildAt(0).height) + "dp")

        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs()
        File("/tmp/shots/moslay-home-720x1280.png").outputStream().use {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
