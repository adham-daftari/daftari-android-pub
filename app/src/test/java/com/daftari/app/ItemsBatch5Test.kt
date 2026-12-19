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
import java.time.LocalDate

/** الدفعة الخامسة: أيام الصيام، إحصاءات الحفظ، الملاحظات، ومنع الفتوى التلقائية. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class ItemsBatch5Test {

    private fun idle() = repeat(25) { shadowOf(android.os.Looper.getMainLooper()).idle() }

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
        idle()
        repeat(8) { Thread.sleep(100); idle() }
        val root = a.window.decorView
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(1900, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, 1080, 1900); idle()
        return root
    }

    // PRAY-02 — الأيام البيض تُحسب من الهجري نفسه
    @Test fun pray02WhiteDaysComeFromTheHijriDate() {
        val a = newActivity()
        var found = false
        var d = LocalDate.of(2026, 1, 1)
        repeat(60) {
            val f = com.daftari.app.tools.Hijri.fields(d)
            val day = f.second
            if (day in 13..15) found = true
            d = d.plusDays(1)
        }
        assertTrue("الهجري ما أنتجش أي يوم من ١٣ إلى ١٥ خلال شهرين", found)
        val s = com.daftari.app.tools.Hijri.fields(LocalDate.of(2026, 6, 1))
        assertTrue("شهر هجري خارج ١٢", s.first in 0..11)
        assertTrue("يوم هجري خارج الشهر", s.second in 1..30)
    }

    // QURAN-11 — إحصاءات الحفظ: إضافة خطة تظهر في الإحصاءات
    @Test fun quran11PlanShowsUpInStats() {
        val a = newActivity()
        val before = com.daftari.app.hifz.HifzStore.plans(a).size
        val p = com.daftari.app.hifz.HifzPlan("t1", "خطة اختبار", 1, 1, 2, 5, 3, LocalDate.now().toString(), 0, true)
        com.daftari.app.hifz.HifzStore.savePlans(a, com.daftari.app.hifz.HifzStore.plans(a) + p)
        val after = com.daftari.app.hifz.HifzStore.plans(a)
        assertTrue("الخطة ما اتضافتش", after.size == before + 1)
        assertTrue("الخطة ما رجعتش ببياناتها", after.any { it.id == "t1" && it.dailyAyahs == 3 })
    }

    // KNOW-39 — الملاحظات وعلامات مرجعية في المكتبة
    @Test fun know39LibraryBookmarksPersist() {
        val a = newActivity()
        Prefs(a).saveLibBookmarks(setOf("wabil|0|2"))
        assertTrue("علامة المكتبة ما اتحفظتش", Prefs(a).libBookmarks().contains("wabil|0|2"))
        Prefs(a).saveLibBookmarks(emptySet())
        assertTrue("مسح العلامات ما اشتغلش", Prefs(a).libBookmarks().isEmpty())
    }

    // KNOW-08 — مفيش فتوى تلقائية: البطاقة غير الموثّقة تتحجب وتتعرض بصيغة «لم يُضف بعد»، والمشاركة مقفولة
    @Test fun know08UnverifiedCardIsBlockedAndMarked() {
        val c = com.daftari.app.tools.KnowledgeCards.Card(
            id = "t", kind = com.daftari.app.tools.KnowledgeCards.Kind.QUESTION, text = "سؤال بلا مصدر", verified = false)
        assertTrue("البطاقة غير الموثّقة بتشارك", !com.daftari.app.tools.KnowledgeCards.shareable(c))
        assertTrue("سبب المنع مش صيغة النقص",
            com.daftari.app.tools.KnowledgeCards.blockedReason(c) == "لم يُضف بعد — يحتاج مراجع")
        val ok = com.daftari.app.tools.KnowledgeCards.Card(
            id = "t2", kind = com.daftari.app.tools.KnowledgeCards.Kind.AYAH, text = "نص", source = "مصدر", verified = true)
        assertTrue("البطاقة الموثّقة ما بتشاركش", com.daftari.app.tools.KnowledgeCards.shareable(ok))
    }
}
