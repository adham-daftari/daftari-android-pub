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

/** صورة شاشة «أدواتي» (مصدر انتقالات البوابة) بعد تغييرات البند ٤. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class GateShot330Test {
    @Test
    fun toolsHub() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        // الرئيسية الجديدة (MoslayHomeFragment) شريط تنقلها مخصص (mh_tabbar) مش BottomNavigationView،
        // فمفيش تبويب برمجي نختاره هنا؛ اللقطة بتتصور على نفس مسار المستخدم: الرئيسية ← أدواتي.
        // (قرار البارنت 11 ديسمبر 2026: الرئيسية تفضل 10 بلاطات بشكل المصلي.)
        shadowOf(android.os.Looper.getMainLooper()).idle()
        val f: Fragment = com.daftari.app.tools.ToolsHub()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, f).commitNow()
        repeat(20) { shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(60) }
        val root = a.window.decorView
        val w = 1080; val h = 2280
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs()
        File("/tmp/shots/tools330.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
