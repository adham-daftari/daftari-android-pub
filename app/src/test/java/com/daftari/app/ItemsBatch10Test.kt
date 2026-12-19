package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.daftari.app.data.Prefs
import com.daftari.app.ui.design.Tokens
import com.daftari.app.ui.design.Typography
import com.daftari.app.ui.home.HomeFragment
import com.daftari.app.ui.onboarding.TourFragment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** الدفعة العاشرة: نظام التصميم (رموز/خطوط/زخارف)، الرئيسية، الشاشة الافتتاحية. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class ItemsBatch10Test {

    private fun idle() = repeat(25) { shadowOf(android.os.Looper.getMainLooper()).idle() }

    private fun act(): MainActivity {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        Prefs(a).welcomed = true
        com.daftari.app.ui.design.ThemeStore(a).tourSeen = true
        idle(); return a
    }

    private fun show(f: Fragment): MainActivity {
        val a = act()
        a.supportFragmentManager.beginTransaction().replace(android.R.id.content, f).commitNow()
        idle(); return a
    }

    private fun texts(root: View, out: MutableList<String> = ArrayList()): List<String> {
        if (root is TextView) root.text?.toString()?.let { out.add(it) }
        if (root is ViewGroup) for (i in 0 until root.childCount) texts(root.getChildAt(i), out)
        return out
    }

    // SYS-01 — نظام تصميم متكامل: الرموز تتحمّل من الأصول، والليل بيغيّر الألوان
    @Test
    fun sys01TokensLoadAndNightDiffers() {
        val a = act()
        Tokens.load(a)
        val dayPrimary = Tokens.primary
        assertNotEquals("اللون الأساسي مش متحمّل من الأصول", 0, dayPrimary)
        assertEquals(7, Tokens.space.size)
        assertEquals(8, Tokens.typeScale.size)
        assertEquals(5, Tokens.elevationDp.size)
        assertTrue("مقياس الخط مش متزايد", Tokens.typeScale.toList() == Tokens.typeScale.sorted())
        // ملاحظة: loadNight بيبني قائمة ألوان الليل (nightSwatches) ومش بيلمس لوحة النهار — ده بالتصميم،
        // والتبديل الفعلي بيحصل في ThemePacks/Themer.wrap. فالتأكيد على قائمة الليل نفسها.
        Tokens.loadNight(a)
        val night = Tokens.nightSwatches.toMap()
        assertTrue("قائمة ألوان الليل فاضية", night.isNotEmpty())
        assertTrue("الليل مش فيه خلفية وسطح ونص", night.containsKey("background") && night.containsKey("surface") && night.containsKey("text"))
        assertNotEquals("الليل مش غيّر اللون الأساسي", dayPrimary, night["primary"])
    }

    // SYS-05 — الخطوط: المقاسات والتباعد بيتغيّروا مع النمط والمقياس
    @Test
    fun sys05TypographyScales() {
        val base = Typography.baseSp(Typography.SEC_TEXT)
        assertTrue("مقاس المتن غلط: $base", base > 14f)
        val s1 = Typography.sizeSp(base, Typography.STYLES[0].id, 1.0f)
        val s2 = Typography.sizeSp(base, Typography.STYLES[0].id, 1.3f)
        assertTrue("تكبير الخط مش بيغيّر المقاس: $s1 / $s2", s2 > s1)
        assertTrue("التباعد مش أكبر من المقاس", Typography.lineSp(s1, Typography.STYLES[0].id) > s1)
        // الحد الأدنى 0.85 بيتطبق على (المقاس + فرق النمط)، والفرق في النمط الأول = -1
        val tiny = Typography.sizeSp(base, Typography.STYLES[0].id, 0.1f)
        val expected = (base + Typography.STYLES[0].deltaSp) * 0.85f
        assertTrue("حد التصغير مش شغال: $tiny مقابل $expected", Math.abs(tiny - expected) < 0.01f)
        assertTrue("أنماط القراءة ناقصة", Typography.STYLES.size >= 3)
    }

    // SYS-03 — زخارف هندسية: المسارات بتتولد وبتترسم بلا سقوط
    @Test
    fun sys03OrnamentDraws() {
        val a = act()
        val cls = Class.forName("com.daftari.app.ui.design.OrnamentKt")
        val m = cls.declaredMethods.firstOrNull { it.name.startsWith("starPath") }
        assertTrue("دالة النجمة مش موجودة", m != null)
        m!!.isAccessible = true
        val path = m.invoke(null, 50f, 50f, 30f) as android.graphics.Path
        assertTrue("المسار فاضي", !path.isEmpty)
        val bmp = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888)
        Canvas(bmp).drawPath(path, android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG))
    }

    // SYS-02 — الواجهة الرئيسية بتفتح وبتبني محتواها
    @Test
    fun sys02HomeRenders() {
        val a = show(HomeFragment())
        val t = texts(a.window.decorView.findViewById(android.R.id.content))
        assertTrue("الرئيسية فاضية", t.isNotEmpty())
        assertTrue("مفيش نص مفهوم في الرئيسية: ${t.take(6)}", t.any { it.trim().length > 3 })
    }

    // SYS-12 — الشاشة الافتتاحية بتظهر وبتعرض محتواها
    @Test
    fun sys12TourShows() {
        val a = show(TourFragment())
        val t = texts(a.window.decorView.findViewById(android.R.id.content))
        assertTrue("شاشة التعريف فاضية", t.isNotEmpty())
        assertTrue("مفيش نص في التعريف: ${t.take(6)}", t.any { it.trim().length > 3 })
    }
}
