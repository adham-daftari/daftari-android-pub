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
import java.io.File

/** لقطة لشبكة الرئيسية للتأكد بعيني إن آخر صف مش سايب خانتين فاضيين. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class GridShotTest {
    @Before fun setUp() {
        val st = ThemeStore(ApplicationProvider.getApplicationContext()); st.tourSeen = true; st.newShape = true
        NavMemo.forget(ApplicationProvider.getApplicationContext())
    }

    @Test fun homeGridShot() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        repeat(80) { shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(80) }
        val root = a.window.decorView
        val w = 1080; val h = 2280
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, w, h)
        shadowOf(android.os.Looper.getMainLooper()).idle()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs()
        File("/tmp/shots/grid-fix.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
