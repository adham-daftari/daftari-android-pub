package com.daftari.app

import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import org.robolectric.Shadows.shadowOf
import android.widget.ScrollView
import android.widget.TextView
import com.daftari.app.library.Adhkar2
import com.daftari.app.library.Adhkar2Screen
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@org.junit.Ignore("December 12: owner requested same dark screen and a meem-only correction; see AdhkarScopedMeemShotTest.")
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-night-xxhdpi")
class AdhkarMeemShotTest {
    private fun descendants(v: View): Sequence<View> = sequence {
        yield(v)
        if (v is ViewGroup) for (i in 0 until v.childCount) yieldAll(descendants(v.getChildAt(i)))
    }
    private fun render(label: String, scale: Float, vocalized: Boolean = false) {
        val ctrl = Robolectric.buildActivity(MainActivity::class.java)
        val a = ctrl.get()
        @Suppress("DEPRECATION")
        a.resources.updateConfiguration(Configuration(a.resources.configuration).apply { fontScale = scale }, a.resources.displayMetrics)
        ctrl.setup()
        val nav = a.findViewById<ViewGroup>(R.id.mh_tabbar)
        a.window.decorView.clearAnimation()
        nav.getChildAt(2).performClick()
        shadowOf(android.os.Looper.getMainLooper()).idle()
        val fragment = a.supportFragmentManager.findFragmentById(R.id.container) as Adhkar2Screen
        assertTrue(nav.getChildAt(2).isSelected)
        assertFalse(nav.getChildAt(0).isSelected)
        if (vocalized) descendants(fragment.requireView()).filterIsInstance<TextView>().single { it.text == "نوم" }.performClick()
        val e = Adhkar2.groups(a).flatMap { it.entries }.single { it.id == if (vocalized) "dhikr-007" else "dhikr-011" }
        val expected = if (vocalized) e.duaText else e.otherParts.single { it.first == "reward" }.second
        val text = descendants(fragment.requireView()).filterIsInstance<TextView>().single { it.text.toString() == expected }
        if (vocalized) assertTrue(expected.count { it in '\u064b'..'\u065f' } >= 4)
        val root = a.window.decorView
        val w = 1080; val h = 2280
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)); root.layout(0, 0, w, h)
        val l = text.layout
        assertTrue(l.lineCount > 1)
        assertEquals(text.text.length, l.getLineEnd(l.lineCount - 1))
        assertTrue(text.height - text.compoundPaddingTop - text.compoundPaddingBottom >= l.height)
        val wordAt = if (vocalized) 0 else text.text.indexOf("فمات")
        val line = l.getLineForOffset(wordAt)
        val scroll = fragment.requireView() as ScrollView
        var top = text.top + l.getLineTop(line)
        var parent = text.parent
        while (parent is View && parent !== scroll) { top += parent.top; parent = (parent as View).parent }
        scroll.scrollTo(0, (top - h / 4).coerceAtLeast(0))
        val bar = a.findViewById<ViewGroup>(R.id.mh_tabbar)
        for (t in descendants(bar).filterIsInstance<TextView>()) {
            assertTrue(t.text.toString(), t.parent is View && t.bottom <= (t.parent as View).height)
            assertTrue(t.text.toString(), t.height >= t.layout.height)
            assertEquals(t.text.toString(), 1, t.layout.lineCount)
            assertEquals(t.text.toString(), 0, t.layout.getEllipsisCount(0))
        }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        val name = System.getenv("MEEM_SHOT_LABEL") ?: "after"
        File("/downloads/adhkar-meem-$name-$label.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        ctrl.pause().stop().destroy()
    }
    @Test fun normal() = render("normal", 1f)
    @Test fun enlarged() = render("200pct", 2f)
    @Test fun sourcedMarks() = render("marks-200pct", 2f, vocalized = true)
}
