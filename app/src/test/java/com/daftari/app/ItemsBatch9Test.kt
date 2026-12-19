package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.daftari.app.data.Prefs
import com.daftari.app.tools.CardsScreen
import com.daftari.app.tools.LedgerScreen
import com.daftari.app.tools.QuizScreen
import com.daftari.app.tools.T
import com.daftari.app.ui.history.BarChartView
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** الدفعة التاسعة: الدفتر (ديون/صدقة خفية)، البطاقات، الاختبارات الشرعية، الرسم البياني. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class ItemsBatch9Test {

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

    /** يضيف سجلًا للدفتر عبر نفس المخزن اللي الشاشة بتقرأ منه. */
    private fun seed(ctx: android.content.Context, key: String, obj: JSONObject) {
        val store = T.Store(ctx, key)
        val m = store.javaClass.methods.firstOrNull { it.parameterTypes.size == 1 && it.parameterTypes[0] == JSONObject::class.java }
        if (m != null) { m.invoke(store, obj); return }
        val listM = store.javaClass.methods.firstOrNull { it.parameterTypes.size == 1 && List::class.java.isAssignableFrom(it.parameterTypes[0]) }
        if (listM != null) { listM.invoke(store, listOf(obj)); return }
        throw AssertionError("مخزن الدفتر مش فيه طريقة إضافة معروفة")
    }

    // MONEY-03 — إضافة التزام مالي تظهر في الإجمالي وفي القائمة
    @Test
    fun money03DebtShowsInLedger() {
        val a = act()
        seed(a, "ledger", JSONObject().put("type", "debt").put("title", "قرض").put("amount", 1250.0).put("date", "2026-12-01").put("done", false))
        a.supportFragmentManager.beginTransaction().replace(android.R.id.content, LedgerScreen.make(false)).commitNow()
        idle()
        val t = texts(a.window.decorView.findViewById(android.R.id.content))
        assertTrue("القرض مش ظاهر في القائمة: ${t.take(8)}", t.any { it.contains("قرض") })
        assertTrue("الإجمالي مش ظاهر", t.any { it.contains("الإجمالي") })
        assertTrue("المبلغ مش ظاهر في أي سطر", t.any { it.contains("1,250") || it.contains("١٢٥٠") || it.contains("1250") })
    }

    // MONEY-05 — خزانة الصدقة الخفية مقفولة ومنفصلة عن الدفتر العادي
    @Test
    fun money05HiddenVaultIsLockedAndSeparate() {
        assertTrue("الخزانة الخفية مش مقفولة", LedgerScreen.make(true).needsLock())
        assertTrue("الدفتر العادي اتقفل غلط", !LedgerScreen.make(false).needsLock())
        val a = act()
        seed(a, "ledger", JSONObject().put("type", "sadaqa_hidden").put("title", "صدقة").put("amount", 300.0).put("date", "2026-12-02"))
        a.supportFragmentManager.beginTransaction().replace(android.R.id.content, LedgerScreen.make(true)).commitNow()
        idle()
        val t = texts(a.window.decorView.findViewById(android.R.id.content))
        assertTrue("الخزانة الخفية مش بتعرض مجموعها: ${t.take(8)}", t.any { it.contains("مجموع ما سجّلته") })
    }

    // KNOW-67 — شاشة البطاقات تفتح وتعرض جدول المراجعة المتباعدة
    @Test
    fun know67CardsScreenShowsReviewSchedule() {
        val a = show(CardsScreen())
        val t = texts(a.window.decorView.findViewById(android.R.id.content))
        assertTrue("شاشة البطاقات فاضية", t.isNotEmpty())
        assertTrue("مفيش ذكر للمراجعة: ${t.take(8)}", t.any { it.contains("مراجعة") || it.contains("بطاق") })
    }

    // KNOW-78 — شاشة الاختبارات بتعلن إنها مش بتكتب أسئلة شرعية بلا مصدر
    @Test
    fun know78QuizDeclaresNoUnsourcedQuestions() {
        val a = show(QuizScreen())
        val t = texts(a.window.decorView.findViewById(android.R.id.content))
        assertTrue("شاشة الاختبار فاضية", t.isNotEmpty())
        assertTrue("مفيش إعلان عن غياب بنك أسئلة موثّق: ${t.take(8)}",
            t.any { it.contains("بنك") || it.contains("موثّق") || it.contains("مصدر") })
    }

    // LIFE-10 — الرسم البياني بياخد البيانات ويرسم من غير ما يقع
    @Test
    fun life10BarChartRendersData() {
        val a = act()
        val v = BarChartView(a)
        v.setData(listOf("السبت" to 3, "الأحد" to 7, "الاتنين" to 1))
        v.measure(View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(360, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, 720, 360)
        val bmp = Bitmap.createBitmap(720, 360, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))  // لو وقع هنا الاختبار بيفشل
        val f = v.javaClass.declaredFields.firstOrNull { List::class.java.isAssignableFrom(it.type) }
        assertTrue("البيانات مش متخزنة جوه الرسم", f != null)
        f!!.isAccessible = true
        assertEquals(3, (f.get(v) as List<*>).size)
    }
}
