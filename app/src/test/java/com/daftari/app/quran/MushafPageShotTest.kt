package com.daftari.app.quran

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.DaftariApp
import com.daftari.app.MainActivity
import com.daftari.app.R
import com.daftari.app.library.KhatmaStore
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class MushafPageShotTest {

    private fun shot(root: View, name: String) {
        val w = 1080; val h = 2280
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File("/downloads").mkdirs()
        File("/downloads/$name").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun doneButtonOnAPage() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = KhatmaStore(ctx); store.reset()
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, MushafFragment.new(176)).commitNow()
        repeat(15) { shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(60) }
        val root = a.window.decorView
        // ننزل لآخر الصفحة عشان آية السجدة (7:206 آخر آية في الصفحة) تبان في الصورة
        scrollToBottom(root)
        repeat(6) { shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(40) }
        val tv = findTag(root, "tv")
        println("MUSHAF sajdaMarkInText=${tv?.text?.contains('\u06E9')} count=${tv?.text?.count { it == '\u06E9' }}")
        shot(root, "mushaf-sajda.png")
        val foot = findTag(root, "foot")
        val prefs = com.daftari.app.data.Prefs(ctx)
        println("MUSHAF foot=[${foot?.text}] arabicDigits=${prefs.arabicDigits} arabicMode=${com.daftari.app.U.arabicMode} font=${foot?.typeface}")
        val btn = findTag(root, "done")
        println("MUSHAF found=${btn != null} text=[${btn?.text}] done=${store.donePages()}")
        btn?.performClick()
        repeat(10) { shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(40) }
        val btn2 = findTag(root, "done")
        println("MUSHAF afterTap text=[${btn2?.text}] done=${store.donePages()}")
        shot(root, "mushaf-sajda-done.png")
        btn2?.performClick()
        repeat(10) { shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(40) }
        val btn3 = findTag(root, "done")
        println("MUSHAF afterSecondTap text=[${btn3?.text}] done=${store.donePages()}")
        store.reset()
    }

    private fun scrollToBottom(v: View) {
        if (v is android.widget.ScrollView) { v.fullScroll(View.FOCUS_DOWN); return }
        if (v is android.view.ViewGroup) for (i in 0 until v.childCount) scrollToBottom(v.getChildAt(i))
    }

    private fun findTag(v: View, tag: String): android.widget.TextView? {
        if (v is android.widget.TextView && v.tag == tag) return v
        if (v is android.view.ViewGroup) for (i in 0 until v.childCount) findTag(v.getChildAt(i), tag)?.let { return it }
        return null
    }
}
