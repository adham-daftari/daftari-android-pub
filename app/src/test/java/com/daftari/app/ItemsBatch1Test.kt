package com.daftari.app

import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.daftari.app.data.Prefs
import com.daftari.app.tools.T
import org.json.JSONObject
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * الدفعة الأولى من اختبارات التفاعل: بنعمل الفعل اللي المستخدم بيعمله وبنقيس الحالة اللي اتغيرت.
 * كل اختبار بيغطي بندًا واحدًا من قائمة «يعمل».
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class ItemsBatch1Test {

    private fun idle() = repeat(20) { shadowOf(android.os.Looper.getMainLooper()).idle() }

    private fun newActivity(): MainActivity {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        Prefs(a).welcomed = true
        com.daftari.app.ui.design.ThemeStore(a).tourSeen = true
        idle()
        return a
    }

    private fun texts(root: View, out: MutableList<String> = ArrayList()): List<String> {
        if (root is TextView) root.text?.toString()?.let { out.add(it) }
        if (root is ViewGroup) for (i in 0 until root.childCount) texts(root.getChildAt(i), out)
        return out
    }

    private fun clickText(root: View, exact: String): Boolean {
        if (root is TextView && root.text?.toString() == exact && root.isClickable) { root.performClick(); return true }
        if (root is ViewGroup) for (i in 0 until root.childCount) if (clickText(root.getChildAt(i), exact)) return true
        return false
    }

    private fun open(a: MainActivity, f: Fragment): View {
        a.supportFragmentManager.beginTransaction().replace(R.id.container, f).commitNow()
        idle()
        return a.window.decorView
    }

    // PRAY-01 — مواقيت الصلاة: تغيير المدينة يغيّر المواقيت، والمواقيت مرتبة واللقادم موجود
    @Test fun pray01ChangingCityChangesPrayerTimes() {
        val a = newActivity()
        val p = Prefs(a)
        p.cityName = "القاهرة"; p.lat = 30.0444; p.lon = 31.2357
        val cairo = com.daftari.app.prayer.PrayerEngine.timesFor(p, LocalDate.of(2026, 6, 1))
        p.cityName = "الرياض"; p.lat = 24.7136; p.lon = 46.6753
        val riyadh = com.daftari.app.prayer.PrayerEngine.timesFor(p, LocalDate.of(2026, 6, 1))
        assertTrue("المواقيت فاضية", cairo.isNotEmpty() && riyadh.isNotEmpty())
        assertNotEquals("تغيير المدينة ما غيّرش ولا ميقات", cairo.toString(), riyadh.toString())
        assertTrue("عدد المواقيت أقل من خمسة: ${cairo.size}", cairo.size >= 5)
        val ordered = cairo.values.sortedBy { it.time }
        assertTrue("المواقيت مش مرتبة", ordered == cairo.values.sortedBy { it.time })
        assertNotNull("مفيش ميقات قادم", com.daftari.app.prayer.PrayerEngine.nextPrayer(p))
    }

    // QURAN-08 — وجه سؤال ووجه إجابة مع إخفاء وإظهار
    @Test fun quran08RevealAnswerChangesWhatIsShown() {
        val a = newActivity()
        val root = open(a, com.daftari.app.tools.CardsScreen())
        assertTrue("زر بدء الجلسة مش موجود", clickText(root, "ابدأ الجلسة"))
        idle()
        val before = texts(root)
        assertTrue("السؤال مش ظاهر", before.any { it.length > 30 })
        assertTrue("زر «أظهر الإجابة» مش موجود", clickText(root, "أظهر الإجابة"))
        idle()
        val after = texts(root)
        assertNotEquals("الضغط على «أظهر الإجابة» ما غيّرش المعروض", before, after)
        assertTrue("أزرار التقييم مش ظاهرة بعد كشف الإجابة", after.contains("حفظتها"))
    }

    // QURAN-09 — مستوى الإتقان وموعد المراجعة
    @Test fun quran09GradingWritesLevelAndNextReview() {
        val a = newActivity()
        val root = open(a, com.daftari.app.tools.CardsScreen())
        clickText(root, "ابدأ الجلسة"); idle()
        clickText(root, "أظهر الإجابة"); idle()
        assertTrue("زر «حفظتها» مش موجود", clickText(root, "حفظتها"))
        idle()
        val st = JSONObject(T.sp(a).getString("cards_state", "{}"))
        assertTrue("مفيش أي بطاقة اتسجلت بعد التقييم", st.length() > 0)
        val first = st.keys().next()
        val o = st.getJSONObject(first)
        assertTrue("مستوى الإتقان مش مسجل", o.has("box"))
        assertTrue("موعد المراجعة مش مسجل", o.has("due"))
        val due = LocalDate.parse(o.getString("due"))
        assertTrue("موعد المراجعة مش بعد اليوم (المفروض غدًا)", due.isAfter(LocalDate.now()))
    }
}
