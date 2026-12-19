package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.ScrollView
import android.widget.TextView
import com.daftari.app.library.Adhkar2
import com.daftari.app.library.AdhkarBabScreen
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * كارت `hisn-207` من شاشة الباب نفسها (adhkar-pack-v37) — الدعاء كان مكرر مرتين، بقى مرة.
 * دي رندر من الكود (Robolectric) مش من جهاز.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w320dp-h760dp-xxhdpi")
class AdhkarHisn207RenderTest {

    @Test
    fun card() {
        val ctl = Robolectric.buildActivity(MainActivity::class.java).setup()
        val a = ctl.get()
        val group = Adhkar2.groups(a).first { g -> g.entries.any { it.id == "hisn-207" } }
        val entry = group.entries.first { it.id == "hisn-207" }
        println("HISN207_GROUP=" + group.name + " words=" + entry.text.split(" ").size)
        val f = AdhkarBabScreen.make(group.name)
        a.supportFragmentManager.beginTransaction().replace(R.id.container, f).commitNow()
        repeat(10) { shadowOf(Looper.getMainLooper()).idle() }

        val root = a.window.decorView
        val w = (320 * a.resources.displayMetrics.density).toInt()
        val h = (640 * a.resources.displayMetrics.density).toInt()
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, w, h)

        var sv: ScrollView? = null
        var target: TextView? = null
        val head = entry.text.split("،").first().trim().take(12)
        fun walk(v: View) {
            if (v is ScrollView && sv == null) sv = v
            if (v is TextView && target == null && (v.text?.toString() ?: "").contains(head)) target = v
            if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(root)
        assertTrue("شاشة الباب مفيهاش ScrollView", sv != null)
        assertTrue("كارت hisn-207 مش ظاهر في الشاشة", target != null)

        // لفّ لموضع الكارت: نجمع الإزاحات لأعلى.
        var y = 0
        var cur: View? = target
        while (cur != null && cur !== sv) { y += cur.top; cur = cur.parent as? View }
        val scroll = sv!!
        scroll.scrollTo(0, (y - (16 * a.resources.displayMetrics.density).toInt()).coerceAtLeast(0))
        repeat(4) { shadowOf(Looper.getMainLooper()).idle() }
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, w, h)

        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(b))
        File("/downloads/adhkar-hisn207-320x100.png").outputStream().use {
            b.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        b.recycle()
        println("HISN207_SHOT " + w + "x" + h + " scrollY=" + scroll.scrollY + " targetY=" + y)
        ctl.pause().stop().destroy()
        assertTrue(File("/downloads/adhkar-hisn207-320x100.png").length() > 5000)
    }
}
