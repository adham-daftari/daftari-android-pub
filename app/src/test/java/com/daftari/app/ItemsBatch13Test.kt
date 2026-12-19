package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import com.daftari.app.data.Prefs
import com.daftari.app.quran.FocusMode
import com.daftari.app.ui.design.Typography
import com.daftari.app.ui.history.BarChartView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

/** الدفعة الثالثة عشرة: وضع القراءة/التركيز، حجم الخط، الرسوم الإحصائية، فصل الوحدات. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class ItemsBatch13Test {

    private fun idle() = repeat(20) { shadowOf(android.os.Looper.getMainLooper()).idle() }
    private fun src(): File = listOf(File("src/main"), File("app/src/main")).first { it.exists() }

    private fun act(): MainActivity {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        Prefs(a).welcomed = true
        com.daftari.app.ui.design.ThemeStore(a).tourSeen = true
        idle(); return a
    }

    // SYS-19 — وضع القراءة بلا مشتتات: ضغطة تبدّل إظهار الواجهة
    @Test
    fun sys19FocusTapTogglesChrome() {
        var chrome = true
        chrome = FocusMode.chromeVisibleAfterTap(chrome)
        assertTrue("الضغطة الأولى مش خبّت الواجهة", !chrome)
        chrome = FocusMode.chromeVisibleAfterTap(chrome)
        assertTrue("الضغطة التانية مش رجّعت الواجهة", chrome)
        // حافة التقليب: السحب من الحافة اليمين يقلب صفحة، والنص الوسط لأ
        val w = 1080
        // الحافة الشمال (x صغير) = 1، الحافة اليمين (x كبير) = -1، نص الشاشة = 0
        assertEquals("الحافة الشمال مش متعرفة", 1, FocusMode.edgeOf(30f, w))
        assertEquals("الحافة اليمين مش متعرفة", -1, FocusMode.edgeOf(1050f, w))
        assertEquals("نص الشاشة اتعامل كحافة", 0, FocusMode.edgeOf(540f, w))
        assertTrue("سحب كبير من الشمال مش بيقلب", FocusMode.turnFor(1, -400f, w) != 0)
        assertTrue("سحب صغير من الشمال بيقلب غلط", FocusMode.turnFor(1, -10f, w) == 0)
        assertTrue("السحب من نص الشاشة بيقلب", FocusMode.turnFor(0, -400f, w) == 0)
        assertTrue("السحب في الاتجاه الغلط بيقلب", FocusMode.turnFor(1, 400f, w) == 0)
    }

    // SYS-21 — وضع التركيز: تكبير الخط بالقُرص محصور بين حدين، والدفء بيقف لو الجهاز ثابت
    @Test
    fun sys21FocusPinchAndWarmth() {
        val base = 22f
        val bigger = FocusMode.sizeAfterPinch(base, 1.4f)
        assertTrue("القُرص مش بيكبّر: $bigger", bigger > base)
        assertTrue("التكبير تعدّى الحد الأقصى", bigger <= FocusMode.MAX_SIZE)
        val smaller = FocusMode.sizeAfterPinch(base, 0.3f)
        assertTrue("القُرص مش بيصغّر", smaller < base)
        assertTrue("التصغير نزل تحت الحد الأدنى", smaller >= FocusMode.MIN_SIZE)
        assertEquals("الحصر مش شغال", FocusMode.MAX_SIZE, FocusMode.clampSize(999f))
        assertTrue("الدفء شغال والجهاز ثابت", !FocusMode.warmthEnabled(true, true))
        assertTrue("الدفء واقف والجهاز بيتحرك", FocusMode.warmthEnabled(true, false))
    }

    // SYS-23 — تخصيص حجم الخط: التكبير بيزوّد المقاس الفعلي وبيتحفظ لكل قسم
    @Test
    fun sys23FontScalePersistsPerSection() {
        val a = act()
        val sec = Typography.SEC_TEXT
        val before = Typography.effectiveSp(a, sec)
        Typography.setScale(a, sec, Typography.scaleOf(a, sec) + 0.2f)
        val after = Typography.effectiveSp(a, sec)
        assertTrue("التكبير مش بيغيّر المقاس الفعلي: $before → $after", after > before)
        assertTrue("المقاس مش بيتحفظ", Math.abs(Typography.scaleOf(a, sec) - 1.2f) < 0.001f)
        val uiBefore = Typography.effectiveSp(a, Typography.SEC_UI)
        assertTrue("القسم التاني اتأثر (لازم مستقل)", Math.abs(uiBefore - before) > 0.01f || uiBefore != after)
        Typography.setStyle(a, sec, "elder")
        assertTrue("النمط مش بيتحفظ", Typography.styleOf(a, sec) == "elder")
        assertTrue("نمط كبار السن مش بيكبّر", Typography.effectiveSp(a, sec) > after)
    }

    // SYS-14 — رسم إحصائي: القيم بتتحول لأعمدة مرسومة فعليًا، والبيانات الفاضية مش بترسم حاجة
    @Test
    fun sys14BarChartActuallyPaints() {
        val a = act()
        val v = BarChartView(a)
        v.setData(listOf("السبت" to 20, "الأحد" to 90, "الاتنين" to 50, "الثلاثاء" to 0))
        v.measure(View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(360, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, 720, 360)
        // نتحقق من نداءات الرسم نفسها (تحت Robolectric البكسلات مش مضمونة)
        var bars = 0; var lines = 0; var labels = 0; var tallBar = false
        val rec = object : Canvas(Bitmap.createBitmap(720, 360, Bitmap.Config.ARGB_8888)) {
            override fun drawRoundRect(l: Float, t: Float, r: Float, b: Float, rx: Float, ry: Float, p: android.graphics.Paint) {
                bars++; if (b - t > 100f) tallBar = true
            }
            override fun drawLine(x1: Float, y1: Float, x2: Float, y2: Float, p: android.graphics.Paint) { lines++ }
            override fun drawText(t: String, x: Float, y: Float, p: android.graphics.Paint) { labels++ }
        }
        v.draw(rec)
        assertEquals("عدد الأعمدة غلط (المفروض ٣ لأن الرابع صفر)", 3, bars)
        assertTrue("مفيش عمود طويل للقيمة ٩٠", tallBar)
        assertEquals("عدد التسميات غلط", 4, labels)
        assertTrue("خط الأساس مش مرسوم", lines >= 1)
        val empty = BarChartView(a)
        empty.setData(emptyList())
        empty.measure(View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(360, View.MeasureSpec.EXACTLY))
        empty.layout(0, 0, 720, 360)
        var none = 0
        val rec2 = object : Canvas(Bitmap.createBitmap(720, 360, Bitmap.Config.ARGB_8888)) {
            override fun drawRoundRect(l: Float, t: Float, r: Float, b: Float, rx: Float, ry: Float, p: android.graphics.Paint) { none++ }
            override fun drawLine(x1: Float, y1: Float, x2: Float, y2: Float, p: android.graphics.Paint) { none++ }
            override fun drawText(t: String, x: Float, y: Float, p: android.graphics.Paint) { none++ }
        }
        empty.draw(rec2)
        assertEquals("الرسم الفاضي بيرسم حاجة", 0, none)
    }

    // LIFE-20 — فصل الواجهة عن المنطق: مفيش واجهة بتلمس قاعدة البيانات مباشرة
    @Test
    fun life20UiSeparatedFromDataLayer() {
        val pkg = File(src(), "java/com/daftari/app")
        for (p in listOf("ui", "data", "review", "quran", "prayer")) {
            assertTrue("الحزمة $p مش موجودة", File(pkg, p).isDirectory)
        }
        val uiFiles = File(pkg, "ui").walkTopDown().filter { it.isFile && it.name.endsWith(".kt") }.toList()
        assertTrue("ملفات الواجهة قليلة بشكل مريب", uiFiles.size > 10)
        val leaks = uiFiles.filter { f ->
            val t = f.readText()
            t.contains("androidx.room") && !f.name.contains("Test")
        }.map { it.name }
        assertTrue("واجهة بتستخدم Room مباشرة: $leaks", leaks.isEmpty())
    }
}
