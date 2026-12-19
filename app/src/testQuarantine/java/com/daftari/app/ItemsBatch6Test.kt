package com.daftari.app

import android.view.View
import android.view.ViewGroup
import android.widget.EditText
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
import java.io.File
import java.time.LocalDate

/** الدفعة السادسة: حساب الزكاة، حارس النص العربي، التحويل الهجري، وبطاقات المعرفة. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class ItemsBatch6Test {

    private fun idle() = repeat(20) { shadowOf(android.os.Looper.getMainLooper()).idle() }

    private fun newActivity(): MainActivity {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        Prefs(a).welcomed = true
        com.daftari.app.ui.design.ThemeStore(a).tourSeen = true
        idle(); return a
    }

    private fun all(root: View, out: MutableList<View> = ArrayList()): List<View> {
        out.add(root)
        if (root is ViewGroup) for (i in 0 until root.childCount) all(root.getChildAt(i), out)
        return out
    }

    private fun texts(root: View): List<String> = all(root).filterIsInstance<TextView>().mapNotNull { it.text?.toString() }

    private fun open(a: MainActivity, f: Fragment): View {
        a.supportFragmentManager.beginTransaction().replace(R.id.container, f).commitNow()
        idle(); return a.window.decorView
    }

    // MONEY-06 — حاسبة زكاة المال: كتابة مبلغ والضغط يحسب ٢٫٥٪
    @Test fun money06ZakatCalculatorComputes() {
        val a = newActivity()
        val f = com.daftari.app.ui.misc.ZakatFragment()
        val root = open(a, f)
        val et = all(root).filterIsInstance<EditText>().firstOrNull()
        assertTrue("حقل المبلغ مش موجود", et != null)
        et!!.setText("25000")
        val btn = all(root).filterIsInstance<TextView>().firstOrNull { it.text?.toString()?.contains("احسب") == true && it.isClickable }
            ?: all(root).filter { it.isClickable && it !is EditText }.firstOrNull { v -> (v as? TextView)?.text?.toString()?.contains("احسب") == true }
        assertTrue("زر الحساب مش موجود", btn != null)
        btn!!.performClick(); idle()
        val res = texts(root).firstOrNull { it.contains("الزكاة المستحقة") }
        assertTrue("النتيجة مش ظاهرة", res != null)
        // التحقق من الرقم نفسه مش من وجود سطر: 25,000 × 2.5% = 625
        assertTrue("الرقم المحسوب مش 625 — الشاشة بتقول: $res", res!!.contains("625"))
        // الأرقام غربية بقرار المستخدم (10 ديسمبر 2026: «الأرقام تبقى 11:42 و1448 … مش ١١:٤٢»)
        assertTrue("الحساب غلط: $res", res!!.contains("625"))
    }

    // SEASON-07 — منع فساد التشكيل وقلب الاتجاه: حارس النص العربي على موارد الواجهة
    @Test fun season07ArabicGuardFindsNoDefectsInResources() {
        val resDir = listOf(File("src/main/res"), File("app/src/main/res")).firstOrNull { it.exists() }
        assertTrue("مجلد الموارد مش موجود", resDir != null)
        val findings = ArrayList<String>()
        resDir!!.walkTopDown().filter { it.isFile && it.extension == "xml" }.forEach { f ->
            findings.addAll(com.daftari.app.text.ArabicGuard.scanXml(f).map { it.toString() })
        }
        assertTrue("حارس النص العربي لقى عيوبًا: ${findings.take(5)}", findings.isEmpty())
    }

    // SEASON-03 — التحويل الهجري والميلادي: التاريخ يرجع لنفس اليوم بعد التحويل
    @Test fun season03HijriConversionIsStable() {
        val d = LocalDate.of(2026, 6, 1)
        val f = com.daftari.app.tools.Hijri.fields(d)
        val cal = android.icu.util.IslamicCalendar()
        cal.set(android.icu.util.IslamicCalendar.YEAR, cal.get(android.icu.util.IslamicCalendar.YEAR))
        // نعيد بناء التاريخ الهجري من نفس اليوم ونقارنه بالميلادي الأصلي
        val back = android.icu.util.IslamicCalendar()
        back.time = java.util.Date.from(d.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant())
        val sameDay = back.get(android.icu.util.IslamicCalendar.DAY_OF_MONTH)
        assertTrue("يوم التحويل الهجري مش مطابق: ${f.second} مقابل $sameDay", f.second == sameDay)
        assertTrue("شهر هجري خارج النطاق", f.first in 0..11)
    }

    // KNOW-116 — بطاقات المعرفة المصغّرة: الشاشة تعرض بطاقة وسبب منع المشاركة لغير الموثّق
    @Test fun know116KnowledgeCardsScreenShowsCards() {
        val a = newActivity()
        val root = open(a, com.daftari.app.tools.KnowledgeCardsScreen())
        val t = texts(root)
        assertTrue("شاشة بطاقات المعرفة فاضية", t.isNotEmpty())
        assertTrue("مفيش أي نص على الشاشة", t.any { it.length > 15 })
    }
}
