package com.daftari.app

import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.daftari.app.data.Prefs
import com.daftari.app.ui.design.PrayerCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** تحقق بنيوي من كارت المواقيت: الصفوف موجودة، علامات الصح بعدد المسجّل، والأرقام غربية. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w393dp-h852dp-xxhdpi")
class PrayerCardStructureTest {

    private fun texts(v: View, out: MutableList<String> = ArrayList()): List<String> {
        if (v is TextView) v.text?.toString()?.let { out.add(it) }
        if (v is ViewGroup) for (i in 0 until v.childCount) texts(v.getChildAt(i), out)
        return out
    }

    private fun findRing(v: View): View? {
        if (v.javaClass.simpleName == "Ring") return v
        if (v is ViewGroup) for (i in 0 until v.childCount) findRing(v.getChildAt(i))?.let { return it }
        return null
    }

    @Test
    fun cardHasRowsTimesAndChecks() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        Prefs(a).welcomed = true
        repeat(10) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        val rows = listOf(
            PrayerCard.Row("الفجر", "04:40", true),
            PrayerCard.Row("الظهر", "11:42", true),
            PrayerCard.Row("العصر", "15:17", false),
            PrayerCard.Row("المغرب", "17:17", false),
            PrayerCard.Row("العشاء", "18:31", false)
        )
        val h = PrayerCard.build(a, "صلّ في الوقت مع تنبيهات دقيقة", "مواقيت اليوم محسوبة لموقعك المحفوظ", rows, 2, 5)
        val t = texts(h.view)
        for (name in listOf("الفجر", "الظهر", "العصر", "المغرب", "العشاء")) {
            assertTrue("صف الصلاة $name مش موجود", t.contains(name))
        }
        for (time in listOf("04:40", "11:42", "15:17", "17:17", "18:31")) {
            assertTrue("وقت $time مش موجود", t.contains(time))
        }
        // 2026-12-12: علامات الصح بقت CheckDot مرسومة على Canvas (مش حرف ✓ في TextView)،
        // فقياسها بالنص كان بيدّي صفر. بنعدّ الـCheckDot نفسها ونقرأ حالة كل واحدة.
        val dots = ArrayList<com.daftari.app.ui.design.PrayerCard.CheckDot>()
        fun collect(v: android.view.View) {
            if (v is com.daftari.app.ui.design.PrayerCard.CheckDot) dots.add(v)
            if (v is android.view.ViewGroup) for (i in 0 until v.childCount) collect(v.getChildAt(i))
        }
        collect(h.view)
        assertEquals("عدد علامات الصح غلط", 2, dots.count { it.isDone })
        assertEquals("عدد علامات غير المسجّل غلط", 3, dots.count { !it.isDone })
        // نص «2/5» بيتكتب على الـCanvas (مش TextView)، فبنتحقق من حالة الدايرة نفسها
        val ring = findRing(h.view)
        assertTrue("الدايرة مش موجودة في الكارت", ring != null)
        val doneF = ring!!.javaClass.getDeclaredField("done").apply { isAccessible = true }
        val totalF = ring.javaClass.getDeclaredField("total").apply { isAccessible = true }
        assertEquals("عدد المسجّل في الدايرة غلط", 2, doneF.getInt(ring))
        assertEquals("الإجمالي في الدايرة غلط", 5, totalF.getInt(ring))
        assertTrue("مفيش أرقام عربية-هندية مسموحة", t.none { s -> s.any { it in '٠'..'٩' } })
    }

    @Test
    fun westernDigitsAreGlobalByDefault() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        assertTrue("الافتراضي لازم يكون أرقام غربية", !Prefs(a).arabicDigits)
        assertEquals("2026-12-10", U.digits("2026-12-10", true))
        Prefs(a).arabicDigits = true
        U.arabicMode = true
        assertEquals("٢٠٢٦-١٢-١٠", U.digits("2026-12-10", true))
        U.arabicMode = false
        assertEquals("2026-12-10", U.digits("2026-12-10", true))
    }
}
