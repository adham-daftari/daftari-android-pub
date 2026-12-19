package com.daftari.app

import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import com.daftari.app.data.Prefs

/** الدفعة الثالثة: ضغط حقيقي على أزرار الشاشة وقياس الحالة بعدها. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class ItemsBatch3Test {

    private fun idle() = repeat(25) { shadowOf(android.os.Looper.getMainLooper()).idle() }

    private fun newActivity(): MainActivity {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        Prefs(a).welcomed = true
        com.daftari.app.ui.design.ThemeStore(a).tourSeen = true
        idle(); return a
    }

    private fun lay(root: View): View {
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(1900, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, 1080, 1900)
        idle()
        return root
    }

    private fun texts(root: View, out: MutableList<String> = ArrayList()): List<String> {
        if (root is TextView) root.text?.toString()?.let { out.add(it) }
        if (root is ViewGroup) for (i in 0 until root.childCount) texts(root.getChildAt(i), out)
        return out
    }

    private fun clickText(root: View, exact: String): Boolean {
        if (root is TextView && root.text?.toString() == exact && root.isClickable) { root.performClick(); return true }
        if (root is ViewGroup) for (i in 0 until root.childCount) if (clickText(root.getChildAt(i), exact)) return true
        return false
    }

    private fun open(a: MainActivity, f: Fragment): View {
        a.supportFragmentManager.beginTransaction().replace(R.id.container, f).commitNow()
        idle()
        // شاشة الكتاب بتحمّل النص في كوروتين، فبنستنى ونخلي الـLooper يشتغل
        repeat(12) { Thread.sleep(120); idle() }
        return lay(a.window.decorView)
    }

    // KNOW-13 — مكتبة الكتب: فتح كتاب يعرض نصه
    @Test fun know13OpeningBookShowsItsText() {
        val a = newActivity()
        val root = open(a, com.daftari.app.library.LibScreenFragment.make("wb_sec", 0, "wabil"))
        val t = texts(root)
        val longest = t.maxOfOrNull { it.length } ?: 0
        assertTrue("مفيش نص كتاب معروض في شاشة الكتاب (أطول نص $longest حرف)", longest > 300)
    }

    // KNOW-42 — تكبير الخط: الضغط على «أ+» يكبّر وبيتحفظ
    @Test fun know42FontButtonsChangeAndPersistSize() {
        val a = newActivity()
        val p = Prefs(a)
        p.readerSize = 18f
        val root = open(a, com.daftari.app.library.LibScreenFragment.make("wb_sec", 0, "wabil"))
        assertTrue("زر التكبير «أ+» مش موجود", clickText(root, "أ+"))
        idle()
        val bigger = Prefs(a).readerSize
        assertTrue("الضغط على «أ+» ما كبّرش الخط: $bigger", bigger > 18f)
        val root2 = lay(a.window.decorView)
        assertTrue("زر التصغير «أ-» مش موجود", clickText(root2, "أ-"))
        idle()
        assertTrue("الضغط على «أ-» ما صغّرش الخط", Prefs(a).readerSize < bigger)
    }

    // KNOW-45 — العودة لآخر موضع قراءة: فتح كتاب يسجّل موضعه ويظهر «تابع القراءة»
    @Test fun know45LastPositionIsSavedAndOffered() {
        val a = newActivity()
        Prefs(a).libLast = ""
        open(a, com.daftari.app.library.LibScreenFragment.make("wb_sec", 0, "wabil"))
        val last = Prefs(a).libLast
        assertTrue("آخر موضع قراءة ما اتسجلش", last.contains("|"))
        val hub = open(a, com.daftari.app.library.LibScreenFragment.make("hub"))
        assertTrue("«تابع القراءة» مش ظاهر في المكتبة", texts(hub).any { it.contains("تابع القراءة") })
    }
}
