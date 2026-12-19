package com.daftari.app

import android.content.Context
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.ui.design.NavMemo
import com.daftari.app.ui.design.ThemeStore
import com.daftari.app.ui.home.HomeFragment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * فحص الشبكة الرئيسية: كل وحدة من الـ16 لازم تفتح شاشة حقيقية (مش تفضل في الرئيسية، ومش تقفل التطبيق)،
 * والرجوع منها يرجّع للرئيسية. الاختبار بيبعت لمس حقيقي (DOWN/UP) على كارت الوحدة.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class HomeUnitsTest {
    /**
     * قرار البارنت (11 ديسمبر 2026، مُبلَّغ من المستخدم): الرئيسية تفضل 10 بلاطات زي «المصلي» بالحرف،
     * ومفيش شبكة أكبر، والوحدات اللي مش على الرئيسية تتحط جوه «الأبواب» ← «أدواتي».
     * (بلاطة «المزيد» على الرئيسية بقيت «الأبواب» في ١٤ ديسمبر ٢٠٢٦ — كانت بتفتح شاشة اسمها
     * «كل الأبواب والأدوات» وفي نفس الوقت تاب تحته اسمه «المزيد» بيفتح حاجة تانية، فالاسم كان بيلبس.)
     * فالتقسيم بقى: البلاطات العشرة اللي على الرئيسية هنا، والباقي في [offHomeUnits] اللي بيتفحص
     * من «الأبواب» ← «أدواتي». الاختبار القديم كان بيدوّر على 18 وحدة على الرئيسية، وده اتغيّر بقرار المستخدم.
     */
    private val units = listOf(
        "المصحف", "الأذكار", "السبحة", "القبلة", "المهام", "الحفظ", "الختمة", "الزكاة",
        "المكتبة", "الأبواب"
    )

    /** وحدات كانت على الرئيسية القديمة وبقت في «المزيد» ← «أدواتي». */
    private val offHomeUnits = listOf(
        "المؤقتات", "الطاعات", "المجتمع", "الدعاء والرقية", "الفتاوى", "ورد المحاسبة",
        "الكنز", "الإشعارات", "الإعدادات"
    )

    private fun ctx(): Context = ApplicationProvider.getApplicationContext()
    private fun idle() = shadowOf(android.os.Looper.getMainLooper()).idle()

    @Before fun setUp() {
        val st = ThemeStore(ctx()); st.tourSeen = true; st.newShape = true
        NavMemo.forget(ctx())
    }

    private fun activity() = Robolectric.buildActivity(MainActivity::class.java).setup().get()

    private fun layout(a: MainActivity) {
        val root = a.window.decorView
        root.measure(
            View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(2280, View.MeasureSpec.EXACTLY)
        )
        root.layout(0, 0, 1080, 2280)
        idle()
    }

    private fun flat(v: View, out: MutableList<View> = ArrayList()): List<View> {
        out.add(v)
        if (v is ViewGroup) for (i in 0 until v.childCount) flat(v.getChildAt(i), out)
        return out
    }

    private fun touch(v: View) {
        if (v.width == 0 || v.height == 0) v.layout(v.left, v.top, v.left + v.measuredWidth.coerceAtLeast(2), v.top + v.measuredHeight.coerceAtLeast(2))
        val t = SystemClock.uptimeMillis()
        val x = (v.width / 2).toFloat(); val y = (v.height / 2).toFloat()
        v.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, y, 0))
        v.dispatchTouchEvent(MotionEvent.obtain(t, t + 30, MotionEvent.ACTION_UP, x, y, 0))
        idle()
    }

    private fun clickableWithText(root: View, text: String): View? {
        for (v in flat(root)) {
            val label = (v as? TextView)?.text?.toString() ?: continue
            if (label.trim() != text) continue
            if (v.isClickable) return v
            var p = v.getParent()
            while (p is View) { if (p.isClickable) return p; p = p.getParent() }
        }
        return null
    }

    private fun container(a: MainActivity) = a.supportFragmentManager.findFragmentById(R.id.container)

    private fun audit(titles: List<String>) {
        val notOpened = ArrayList<String>()
        val notBack = ArrayList<String>()
        var tested = 0
        // نشاط واحد لكل الوحدات: بنفتح الوحدة، نتأكد، نرجع، ونكمل — كده الذاكرة تفضل ثابتة.
        val a = activity()
        titles.forEach { title ->
            idle(); layout(a)
            if (container(a) !is HomeFragment) {
                while (container(a) !is HomeFragment && a.supportFragmentManager.backStackEntryCount > 0) {
                    a.onBackPressedDispatcher.onBackPressed(); idle(); layout(a)
                }
            }
            if (container(a) !is HomeFragment) { notOpened.add("$title:مش راجع للرئيسية"); return@forEach }
            val card = clickableWithText(a.window.decorView, title)
            if (card == null) { notOpened.add("$title:الكارت مش موجود"); return@forEach }
            touch(card)
            tested++
            val f = container(a)
            if (f == null || f is HomeFragment) { notOpened.add("$title:مافتحش"); return@forEach }
            a.onBackPressedDispatcher.onBackPressed(); idle(); layout(a)
            if (container(a) !is HomeFragment) notBack.add(title)
        }
        println("HOME UNITS TESTED=$tested NOT_OPENED=$notOpened NOT_BACK=$notBack")
        assertEquals("وحدات مش بتفتح شاشة: $notOpened", 0, notOpened.size)
        assertEquals("وحدات الرجوع منها مش بيرجع للرئيسية: $notBack", 0, notBack.size)
        assertEquals("عدد الوحدات المختبَرة", titles.size, tested)
    }

    @Test fun firstFourUnitsOpenAndReturn() = audit(units.subList(0, 4))

    @Test fun nextFourUnitsOpenAndReturn() = audit(units.subList(4, 8))

    @Test fun lastTwoUnitsOpenAndReturn() = audit(units.subList(8, 10))

    /**
     * الوحدات اللي مش على الرئيسية لازم تبقى موجودة وتفتح شاشة حقيقية من «الأبواب» ← «أدواتي».
     * ده حارس «مفيش ميزة اتشالت» بعد قرار الشكل الجديد.
     * اسم الدالة اتساب زي ما هو لأن `PORT-STATE.md` بيشاور عليه؛ المسار اتغيّر من «المزيد» لـ«الأبواب».
     */
    @Test fun unitsOffHomeOpenFromMoreThenTools() {
        val a = activity(); idle(); layout(a)
        val more = clickableWithText(a.window.decorView, "الأبواب")
            ?: error("بلاطة «الأبواب» مش موجودة على الرئيسية")
        touch(more); idle(); layout(a)
        val tools = clickableWithText(a.window.decorView, "أدواتي")
            ?: error("صف «أدواتي» مش موجود جوه الأبواب")
        touch(tools); idle(); layout(a)
        val problems = ArrayList<String>()
        offHomeUnits.forEach { title ->
            val row = clickableWithText(a.window.decorView, title)
            if (row == null) { problems.add("$title:مش موجود في أدواتي"); return@forEach }
            touch(row); idle()
            val f = container(a)
            if (f == null || f is HomeFragment) problems.add("$title:مافتحش شاشة")
            a.onBackPressedDispatcher.onBackPressed(); idle(); layout(a)
        }
        println("OFF-HOME UNITS PROBLEMS=$problems")
        assertEquals("وحدات مش متاحة من المزيد: $problems", 0, problems.size)
    }
}
