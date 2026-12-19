package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** لقطة شاشة «بطاقات المعرفة» (ضياء، بند ٦). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class CardsShotTest {
    @Test fun cards() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        (a.findViewById<View>(R.id.container) as? com.google.android.material.bottomnavigation.BottomNavigationView)
            ?.selectedItemId = R.id.nav_more
        shadowOf(android.os.Looper.getMainLooper()).idle()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, com.daftari.app.tools.KnowledgeCardsScreen()).commitNow()
        repeat(18) { shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(60) }
        // نضغط «حفظ في خريطتي» قبل اللقطة عشان الحالة تبان: «محفوظ في خريطتي ✓» + خريطتي (١)
        fun findText(v: android.view.View?, s: String): android.widget.TextView? {
            if (v == null) return null
            if (v is android.widget.TextView && v.text?.toString() == s) return v
            if (v is android.view.ViewGroup) for (i in 0 until v.childCount) findText(v.getChildAt(i), s)?.let { return it }
            return null
        }
        findText(a.window.decorView, "حفظ في خريطتي")?.performClick()
        repeat(6) { shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(40) }
        val root = a.window.decorView
        val w = 1080; val h = 2280
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs()
        File("/tmp/shots/cards.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
