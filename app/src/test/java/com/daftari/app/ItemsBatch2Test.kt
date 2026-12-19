package com.daftari.app

import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import com.daftari.app.data.Prefs

/** الدفعة الثانية: نفتح الشاشة أو نستدعي المخزن اللي الشاشة بتستدعيه، وبنقيس الحالة الناتجة. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class ItemsBatch2Test {

    private fun idle() = repeat(20) { shadowOf(android.os.Looper.getMainLooper()).idle() }

    private fun newActivity(): MainActivity {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        Prefs(a).welcomed = true
        com.daftari.app.ui.design.ThemeStore(a).tourSeen = true
        idle(); return a
    }

    private fun texts(root: View, out: MutableList<String> = ArrayList()): List<String> {
        if (root is TextView) root.text?.toString()?.let { out.add(it) }
        if (root is ViewGroup) for (i in 0 until root.childCount) texts(root.getChildAt(i), out)
        return out
    }

    private fun open(a: MainActivity, f: Fragment): View {
        a.supportFragmentManager.beginTransaction().replace(R.id.container, f).commitNow()
        idle(); return a.window.decorView
    }

    // KNOW-13 — مكتبة الكتب: فتح كتاب يعرض نصه فعلًا
    @Test fun know13OpeningBookShowsItsText() {
        val a = newActivity()
        // 2026-12-12: الكتاب بيتفتح بـmode = "wb_book" والـid في q (الوضع القديم "wabil" مبقاش مسارًا صالحًا)،
        // والتحميل بقى غير متزامن (openBookAsync: قراءة الملف على IO بمهلة ثانيتين عشان الشاشة ما تتجمّدش
        // على الكتب الكبيرة). فالاختبار بقى يستنى النص يظهر بدل ما يفترض إنه جاهز فورًا.
        val f = com.daftari.app.library.LibScreenFragment.make("wb_book", 0, "wabil")
        val root = open(a, f)
        fun layoutNow() {
            root.measure(android.view.View.MeasureSpec.makeMeasureSpec(1080, android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(1780, android.view.View.MeasureSpec.EXACTLY))
            root.layout(0, 0, 1080, 1780)
        }
        layoutNow(); idle()
        var longest = 0
        var t = texts(root)
        val deadline = System.currentTimeMillis() + 8000
        while (System.currentTimeMillis() < deadline) {
            layoutNow(); idle()
            t = texts(root)
            longest = t.maxOfOrNull { it.length } ?: 0
            if (longest > 300) break
            Thread.sleep(100)
        }
        assertTrue("شاشة الكتاب فاضية", t.isNotEmpty())
        // 2026-12-12: الكتاب بيتعرض صفوفًا (عنوان قسم + فقرات)، فمش كل فقرة بتوصل ٣٠٠ حرف.
        // المقياس الصح: مجموع النص المعروض كبير، وأطول صف نص حقيقي مش عنوان.
        val total = t.sumOf { it.length }
        val longestRow = t.maxByOrNull { it.length } ?: ""
        // RecyclerView تحت Robolectric بيبني الصفوف الظاهرة بس، فمجموع النص مش مقياس؛
        // المقياس: فيه فقرة نص حقيقية (مش عنوان) ومفيش رسالة فشل فتح.
        assertTrue("الشاشة بتقول إن فتح الكتاب فشل: $longestRow", t.none { it.contains("تعذّر فتح الكتاب") })
        assertTrue("مفيش فقرة كتاب معروضة (أطول سطر $longest، الإجمالي $total): $longestRow", longest > 150)
    }

    // QURAN-17 — حفظ محلي للعلامات: الإضافة تتحفظ وترجع بعد قراءة جديدة
    @Test fun quran17BookmarksPersistLocally() {
        val a = newActivity()
        val p = Prefs(a)
        p.saveBookmarks(setOf("2:255", "18:10"))
        val again = Prefs(a).bookmarks()
        assertTrue("العلامات ما اتحفظتش", again.contains("2:255") && again.contains("18:10"))
        p.saveBookmarks(again - "2:255")
        assertTrue("حذف علامة ما اشتغلش", !Prefs(a).bookmarks().contains("2:255"))
        assertTrue("العلامة التانية اتأثرت بالحذف", Prefs(a).bookmarks().contains("18:10"))
    }

    // KNOW-04 — إظهار درجة الحديث ومصدره
    @Test fun know04HadithGradeComesFromSource() {
        val a = newActivity()
        val g = com.daftari.app.library.HadithStore.grades(a, "hadith/abudawud_01.json", "1")
        assertTrue("مفيش درجات حديث في المصدر", g.isNotEmpty())
        val named = g.filter { it.first.isNotBlank() && it.second.isNotBlank() }
        assertTrue("الدرجة مش منسوبة لعالم مسمّى", named.isNotEmpty())
    }
}
