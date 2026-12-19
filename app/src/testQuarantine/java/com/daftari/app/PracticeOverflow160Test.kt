package com.daftari.app

import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.daftari.app.hifz.PracticeScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * قياس الفائض على ١٦٠٪ (قرار ٢٠٢٦-١٢-١٣ ٠١:٤٦ من المستخدم: التست يقيس مش يوصف).
 * بيقيس تلات حاجات على الشاشة المرسومة فعلًا:
 *  أ) كل تبويب عدد سطوره = ١
 *  ب) شرائح المدة جوه حدود الكارت (مش طالعة بره)
 *  ج) الـpadding السفلي للمحتوى ≥ ارتفاع شريط التنقّل (٩٦dp زي باقي الشاشات)
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w320dp-h760dp-xhdpi")
class PracticeOverflow160Test {

    private fun render(tab: Int): View {
        val ctl = Robolectric.buildActivity(MainActivity::class.java).setup()
        val a = ctl.get()
        val cfg = android.content.res.Configuration(a.resources.configuration)
        cfg.fontScale = 1.6f
        a.resources.updateConfiguration(cfg, a.resources.displayMetrics)
        a.supportFragmentManager.beginTransaction().replace(R.id.container, PracticeScreen.open(tab)).commitNow()
        repeat(10) { shadowOf(Looper.getMainLooper()).idle() }
        val root = a.window.decorView
        val w = (320 * a.resources.displayMetrics.density).toInt()
        val h = (760 * a.resources.displayMetrics.density).toInt()
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, w, h)
        return root
    }

    private fun texts(v: View, out: MutableList<TextView> = mutableListOf()): MutableList<TextView> {
        if (v is TextView) out.add(v)
        if (v is ViewGroup) for (i in 0 until v.childCount) texts(v.getChildAt(i), out)
        return out
    }

    private fun find(root: View, s: String): TextView? = texts(root).firstOrNull { it.text?.toString() == s }

    /** معيار المصمم: صفر تجاوز أفقي — كل نص مرسوم جوه ٠..٣٢٠dp ومفيش «…». */
    @Test
    fun nothingOverflowsHorizontallyAt160() {
        for (tab in 0..2) {
            val root = render(tab)
            val w = (320 * root.resources.displayMetrics.density).toInt()
            for (tv in texts(root)) {
                val s = tv.text?.toString().orEmpty()
                if (s.isBlank()) continue
                val p = IntArray(2).also { tv.getLocationInWindow(it) }
                assertTrue("«$s» طالع من اليمين: ${p[0] + tv.width} > $w", p[0] + tv.width <= w)
                assertTrue("«$s» طالع من الشمال: ${p[0]} < 0", p[0] >= 0)
                val ell = tv.layout?.getEllipsisCount(tv.layout.lineCount - 1) ?: 0
                assertEquals("«$s» متقصود بقص «…»", 0, ell)
            }
        }
    }

    /** معيار المصمم: مناطق اللمس ≥ ٤٨dp على التبويبات والشرائح. */
    @Test
    fun tabsAndChipsAreTappableAt160() {
        val min = (48 * 2).toInt() // xhdpi
        val root = render(2)
        for (name in listOf("الخطة", "المراجعة", "الختمة", "٣٠ يومًا", "٦٠ يومًا", "٩٠ يومًا")) {
            val tv = find(root, name)
            assertNotNull("«$name» مش موجود", tv)
            assertTrue("«$name» ارتفاعه ${tv!!.height}px أقل من ٤٨dp", tv.height >= min)
        }
    }

    /** تنازل مسموح: الشرائح صف واحد أو صفين — مش عمود، وداخل الكارت. */
    @Test
    fun chipsSitInOneRowAt160() {
        val root = render(2)
        val ys = listOf("٣٠ يومًا", "٦٠ يومًا", "٩٠ يومًا").map {
            val tv = find(root, it)!!
            IntArray(2).also { p -> tv.getLocationInWindow(p) }[1]
        }
        assertEquals("الشرائح بقت في صفوف مختلفة: $ys", 1, ys.distinct().size)
    }

    @Test
    fun tabLabelsAreOneLineAt160() {
        for (tab in 0..2) {
            val root = render(tab)
            for (name in listOf("الخطة", "المراجعة", "الختمة")) {
                val tv = find(root, name)
                assertNotNull("تبويب «$name» مش موجود في الشجرة", tv)
                assertEquals("تبويب «$name» اتلف على أكتر من سطر عند ١٦٠٪", 1, tv!!.lineCount)
            }
        }
    }

    @Test
    fun durationChipsStayInsideTheirCardAt160() {
        val root = render(2)
        for (label in listOf("٣٠ يومًا", "٦٠ يومًا", "٩٠ يومًا")) {
            val chip = find(root, label)
            assertNotNull("الشريحة «$label» مش موجودة", chip)
            val row = chip!!.parent as View
            val card = row.parent as View
            // left/right نسبية للأب، فالمقارنة بإحداثيات الشاشة (getLocationInWindow) مش بالحقول.
            val cp = IntArray(2).also { chip.getLocationInWindow(it) }
            val kp = IntArray(2).also { card.getLocationInWindow(it) }
            val cRight = cp[0] + chip.width
            val kRight = kp[0] + card.width
            assertTrue("الشريحة «$label» طالعة من اليمين: الشريحة $cRight والكارت $kRight", cRight <= kRight)
            assertTrue("الشريحة «$label» طالعة من الشمال: الشريحة ${cp[0]} والكارت ${kp[0]}", cp[0] >= kp[0])
            assertEquals("الشريحة «$label» اتلفت على أكتر من سطر", 1, chip.lineCount)
        }
    }

    @Test
    fun contentBottomPaddingClearsTheNavBarAt160() {
        val root = render(0)
        var found: ScrollView? = null
        fun walk(v: View) { if (v is ScrollView) found = v; if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i)) }
        walk(root)
        val sv = found
        assertNotNull("مفيش ScrollView في الشاشة", sv)
        val col = sv!!.getChildAt(0) as LinearLayout
        val needed = (96 * root.resources.displayMetrics.density).toInt()
        assertTrue("الـpadding السفلي ${col.paddingBottom} أقل من ارتفاع شريط التنقّل $needed", col.paddingBottom >= needed)
    }
}
