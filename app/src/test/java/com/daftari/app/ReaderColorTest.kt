package com.daftari.app

import android.text.Spanned
import android.text.style.ForegroundColorSpan
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * القارئ الملون — الشاشة نفسها: وجوه المتن تتلوّن من علامات المصدر،
 * والكتاب اللي مصدره بلا علامات ما بيتغيّرش شكله.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class ReaderColorTest {

    @Test fun bookWithSourceMarksPaintsThem() {
        val texts = openSection("zad1", 2)
        val painted = texts.filterIsInstance<Spanned>().count { it.getSpans(0, it.length, ForegroundColorSpan::class.java).isNotEmpty() }
        assertTrue("مفيش أي تلوين في قسم فيه آيات واسم النبي", painted > 0)
    }

    @Test fun bookWithoutSourceMarksIsUnchanged() {
        val texts = openSection("jawab", 0)
        val painted = texts.filterIsInstance<Spanned>().count { it.getSpans(0, it.length, ForegroundColorSpan::class.java).isNotEmpty() }
        assertTrue("كتاب مصدره بلا علامات اتلوّن من غير سبب: $painted", painted == 0)
    }

    private fun openSection(id: String, sec: Int): List<CharSequence> {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        com.daftari.app.ui.design.ThemeStore(a).tourSeen = true
        com.daftari.app.data.Prefs(a).welcomed = true
        val frag = com.daftari.app.library.LibScreenFragment.make("wb_sec", sec, id)
        a.supportFragmentManager.beginTransaction().replace(R.id.container, frag).commitNow()
        val root = a.window.decorView
        val w = 1080
        var found: List<CharSequence> = emptyList()
        for (i in 0 until 60) {
            shadowOf(android.os.Looper.getMainLooper()).idle()
            if (i % 5 == 0) Thread.sleep(20)
            root.measure(android.view.View.MeasureSpec.makeMeasureSpec(w, android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(1780, android.view.View.MeasureSpec.EXACTLY))
            root.layout(0, 0, w, 1780)
            repeat(6) { shadowOf(android.os.Looper.getMainLooper()).idle() }
            found = collectTexts(root)
            if (found.size > 6) break
        }
        assertTrue("الشاشة ما اتعرضتش: $id", found.size > 3)
        return found
    }

    private fun collectTexts(v: android.view.View): List<CharSequence> {
        val out = ArrayList<CharSequence>()
        fun walk(x: android.view.View) {
            when (x) {
                is android.widget.TextView -> out.add(x.text ?: "")
                is android.view.ViewGroup -> for (i in 0 until x.childCount) walk(x.getChildAt(i))
            }
        }
        walk(v)
        return out
    }
}
