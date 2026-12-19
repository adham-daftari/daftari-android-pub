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

/** لقطات حقيقية: الرئيسية، و«المزيد» ← «أدواتي» (الوحدات اللي رجعت). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h640dp-xhdpi")
class ToolsShotTest {
    @Before fun setUp() {
        val st = ThemeStore(ApplicationProvider.getApplicationContext())
        st.tourSeen = true
        st.newShape = true
        NavMemo.forget(ApplicationProvider.getApplicationContext())
    }

    private fun shot(name: String, frag: () -> androidx.fragment.app.Fragment) {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        repeat(30) { shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(20) }
        a.supportFragmentManager.beginTransaction().replace(R.id.container, frag()).commitNow()
        repeat(20) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        val root = a.window.decorView
        val w = 720; val h = 1280
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, w, h)
        shadowOf(android.os.Looper.getMainLooper()).idle()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs()
        File("/tmp/shots/$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun homeShot() = shot("tools-home") { com.daftari.app.ui.home.MoslayHomeFragment() }

    @Test fun toolsHubShot() = shot("tools-hub") { com.daftari.app.tools.ToolsHub() }

    @Test fun doorsShot() = shot("tools-doors") { com.daftari.app.ui.doors.DoorsGridFragment() }

    @Test fun anaslimDoaaShot() = shot("anaslim-doaa") { com.daftari.app.tools.AnaslimScreen("doaa") }

    @Test fun anaslimHisnShot() = shot("anaslim-hisn") { com.daftari.app.tools.AnaslimScreen("hisn") }
}
