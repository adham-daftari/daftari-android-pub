package com.daftari.app

import android.content.Context
import android.view.View
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.data.Prefs
import com.daftari.app.ui.design.ThemeStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

/**
 * سهمَا شريط التاريخ كانا مرسومين بلا أي مستمع — زرار بيدّي وعد ومبيعملش حاجة.
 * الاختبارات دي بتثبت إن الضغط بيغيّر اليوم المعروض فعلًا (مواقيت + تاريخ)،
 * وإن العدّاد (اللي بيعدّ لصلاة النهارده) بيختفي لما تعرض يوم تاني، وإن الرجوع بيرجّعه.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar")
class HomeDayArrowTest {

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    private fun activity(): android.app.Activity {
        ThemeStore(ctx).tourSeen = true
        Prefs(ctx).welcomed = true
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        ShadowLooper.idleMainLooper()
        return a
    }

    private fun dateText(a: android.app.Activity) =
        a.findViewById<TextView>(R.id.mh_date)?.text?.toString() ?: ""

    private fun timesText(a: android.app.Activity): String {
        val row = a.findViewById<android.widget.LinearLayout>(R.id.mh_times_row)
        val sb = StringBuilder()
        for (i in 0 until (row?.childCount ?: 0)) {
            val col = row!!.getChildAt(i)
            if (col is android.view.ViewGroup) for (k in 0 until col.childCount) {
                (col.getChildAt(k) as? TextView)?.text?.let { sb.append(it).append(' ') }
            }
        }
        return sb.toString()
    }

    @Test
    fun nextArrowShowsAnotherDayAndHidesTodayCountdown() {
        val a = activity()
        val before = dateText(a)
        assertTrue("شريط التاريخ لازم يكون فيه تاريخ", before.isNotBlank())
        val timesBefore = timesText(a)

        a.findViewById<View>(R.id.mh_next_day)!!.performClick()
        ShadowLooper.idleMainLooper()

        val after = dateText(a)
        assertNotEquals("سهم «اليوم التالي» لازم يغيّر التاريخ المعروض", before, after)
        assertNotEquals("سهم «اليوم التالي» لازم يغيّر المواقيت المعروضة", timesBefore, timesText(a))
        assertEquals("العدّاد لازم يختفي في يوم غير اليوم",
            View.GONE, a.findViewById<View>(R.id.mh_next_in)!!.visibility)
        assertEquals("سطر الرجوع لليوم لازم يظهر",
            View.VISIBLE, a.findViewById<View>(R.id.mh_back_today)!!.visibility)
    }

    @Test
    fun prevArrowShowsAnotherDayAndHidesTodayCountdown() {
        val a = activity()
        val before = dateText(a)
        a.findViewById<View>(R.id.mh_prev_day)!!.performClick()
        ShadowLooper.idleMainLooper()
        assertNotEquals("سهم «اليوم السابق» لازم يغيّر التاريخ المعروض", before, dateText(a))
        assertEquals(View.GONE, a.findViewById<View>(R.id.mh_next_in)!!.visibility)
    }

    @Test
    fun backToTodayRestoresTheDateAndTheCountdown() {
        val a = activity()
        val before = dateText(a)
        a.findViewById<View>(R.id.mh_prev_day)!!.performClick()
        a.findViewById<View>(R.id.mh_prev_day)!!.performClick()
        ShadowLooper.idleMainLooper()
        a.findViewById<View>(R.id.mh_next_day)!!.performClick()
        a.findViewById<View>(R.id.mh_next_day)!!.performClick()
        ShadowLooper.idleMainLooper()
        assertEquals("بعد الرجوع لازم يرجع تاريخ اليوم نفسه", before, dateText(a))
        assertEquals("العدّاد لازم يرجع", View.VISIBLE, a.findViewById<View>(R.id.mh_next_in)!!.visibility)
        assertEquals("سطر الرجوع لازم يختفي", View.GONE, a.findViewById<View>(R.id.mh_back_today)!!.visibility)
    }
}
