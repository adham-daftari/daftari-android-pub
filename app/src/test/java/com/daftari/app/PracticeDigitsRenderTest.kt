package com.daftari.app

import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.daftari.app.hifz.PracticeScreen
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * الأرقام في شاشة الحفظ/المراجعة/الختمة: **مفيش رقم لاتيني في نص مرسوم**.
 * التست بيرندر الشاشة فعلًا ويقرا النص اللي المستخدم بيشوفه — مش grep على السورس.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w320dp-h760dp-xhdpi")
class PracticeDigitsRenderTest {

    private fun texts(root: View): List<String> {
        val out = ArrayList<String>()
        fun walk(v: View) {
            if (v is TextView) (v.text?.toString() ?: "").let { if (it.isNotBlank()) out.add(it) }
            if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(root)
        return out
    }

    @Test
    fun noLatinDigitsOnThePracticeTabs() {
        // زي الإقلاع: U.arabicMode بيتظبط من المفتاح (DaftariApp).
        com.daftari.app.U.arabicMode = com.daftari.app.data.Prefs(
            org.robolectric.RuntimeEnvironment.getApplication()).arabicDigits
        for (tab in 0..2) {
            val ctl = Robolectric.buildActivity(MainActivity::class.java).setup()
            val a = ctl.get()
            a.supportFragmentManager.beginTransaction()
                .replace(R.id.container, PracticeScreen.open(tab)).commitNow()
            repeat(10) { shadowOf(Looper.getMainLooper()).idle() }
            val root = a.window.decorView
            val w = (320 * a.resources.displayMetrics.density).toInt()
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec((760 * a.resources.displayMetrics.density).toInt(),
                    View.MeasureSpec.EXACTLY))
            root.layout(0, 0, w, root.measuredHeight)
            val all = texts(root)
            // الروابط مُستثناة: مُعرِّف بيتقرا بره التطبيق.
            val offenders = all.filter { t -> t.any { it in '0'..'9' } && !t.startsWith("http") }
            assertTrue("تبويب " + tab + " فيه رقم لاتيني في نص مرسوم: " + offenders.take(4), offenders.isEmpty())
            ctl.pause().stop().destroy()
        }
    }

    /** الحالة الفارغة والشرائح: نص المستخدم، مش نص مطوّر. */
    @Test
    fun emptyReviewAndDurationSegmentsReadAsUserCopy() {
        com.daftari.app.U.arabicMode = true
        val ctl = Robolectric.buildActivity(MainActivity::class.java).setup()
        val a = ctl.get()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, PracticeScreen.open(1)).commitNow()
        repeat(10) { shadowOf(Looper.getMainLooper()).idle() }
        val review = texts(a.window.decorView)
        assertTrue("الحالة الفارغة مش بصيغة المستخدم: " + review.take(6), review.any { it.contains("لا شيء ينتظرك اليوم") })
        println("REVIEWTEXTS " + review.joinToString(" | "))
        assertTrue("سطر أقرب موعد مش موجود", review.any { it.contains("أقرب موعد") || it.contains("لا موعد مراجعة قادم") })
        a.supportFragmentManager.beginTransaction().replace(R.id.container, PracticeScreen.open(2)).commitNow()
        repeat(10) { shadowOf(Looper.getMainLooper()).idle() }
        val khatma = texts(a.window.decorView)
        for (d in listOf("٣٠", "٦٠", "٩٠")) {
            assertTrue("شريحة المدة " + d + " مش موجودة", khatma.any { it.contains(d + " يومًا") })
        }
        ctl.pause().stop().destroy()
    }
}
