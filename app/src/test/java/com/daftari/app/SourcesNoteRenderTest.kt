package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.daftari.app.library.Adhkar2Screen
import com.daftari.app.library.PathsScreen
import com.daftari.app.library.SourcesNote
import org.junit.Assert.assertEquals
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
 * سطر تنزيل الواحد: **مرة واحدة** في آخر شاشة الأذكار وآخر شاشة الدعاء، بالنص بالحرف،
 * ومعاه كلمة «المصادر» كرابط (قرار المحتوى ٢٠٢٦-١٢-١٣ ٠٠:١٧).
 *
 * القاعدة اللي التست بيحرسها: **التكرار باج**. مش كفاية إن السطر موجود — لازم يكون واحد.
 * (رندر Robolectric: يثبت التخطيط والوجود، مش تشكيل النص العربي.)
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class SourcesNoteRenderTest {

    private fun texts(v: View, out: MutableList<TextView>) {
        if (v is TextView) out.add(v)
        if (v is ViewGroup) for (i in 0 until v.childCount) texts(v.getChildAt(i), out)
    }

    private fun render(f: androidx.fragment.app.Fragment, path: String): List<TextView> {
        val c = Robolectric.buildActivity(MainActivity::class.java).setup()
        val a = c.get()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, f).commitNow()
        repeat(10) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        val v = a.window.decorView
        v.measure(
            View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(2280, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, 1080, 2280)
        val b = Bitmap.createBitmap(1080, 2280, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(b))
        File(path).outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        b.recycle()
        val out = ArrayList<TextView>()
        texts(v, out)
        c.pause().stop().destroy()
        return out
    }

    @Test fun tanzilLineAppearsExactlyOnceOnEachScreen() {
        for ((name, frag, shot) in listOf(
            Triple("الأذكار", Adhkar2Screen(), "/downloads/tanzil-line-adhkar-100.png"),
            Triple("الدعاء", PathsScreen(), "/downloads/tanzil-line-paths-100.png")
        )) {
            val all = render(frag, shot)
            val lines = all.filter { it.text?.toString() == SourcesNote.TANZIL_LINE }
            assertEquals("$name: سطر التنزيل لازم يظهر مرة واحدة", 1, lines.size)
            val link = all.filter { it.text?.toString() == SourcesNote.LINK_WORD }
            assertEquals("$name: كلمة «المصادر» لازم تظهر مرة واحدة", 1, link.size)
            assertTrue("$name: «المصادر» لازم تكون قابلة للضغط", link.first().isClickable)
            assertTrue("$name: الرندر اتعمل", File(shot).length() > 5000)
        }
    }

    /** رندر السطر لوحده — عشان يبان بالعين مش يتقاس بالكود بس. */
    @Test fun tanzilNoteRendersAlone() {
        val c = Robolectric.buildActivity(MainActivity::class.java).setup()
        val a = c.get()
        val v = SourcesNote.view(a) { }
        v.measure(
            View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.AT_MOST))
        v.layout(0, 0, v.measuredWidth, v.measuredHeight)
        val b = Bitmap.createBitmap(v.measuredWidth, v.measuredHeight, Bitmap.Config.ARGB_8888)
        b.eraseColor(0xFFFFFDF6.toInt())
        v.draw(Canvas(b))
        File("/downloads/tanzil-note-alone-100.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        b.recycle()
        assertTrue("ارتفاع معقول (${v.measuredHeight})", v.measuredHeight > 40)
        assertTrue("الرندر اتعمل", File("/downloads/tanzil-note-alone-100.png").length() > 2000)
        c.pause().stop().destroy()
    }
}
