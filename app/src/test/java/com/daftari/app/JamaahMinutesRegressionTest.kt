package com.daftari.app

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.data.Prefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

/**
 * دقائق «تنبيه صلاة الجماعة»: كانت `jamaahBeforeMin` بتتقرأ في الجدولة (PrayerPlus) ومفيش أي شاشة
 * بتضبطها، ونص البطاقة كان بيدّعي إنها بتعتمد على فاصل الإقامة وهي مش بتعتمد عليه.
 *
 * الاختبار بيمشي المسار الحقيقي: يفتح شاشة إعدادات الأدوات، يضغط الزر، يختار من الحوار،
 * وبعدين يتأكد إن القيمة اللي اتخزنت هي اللي الجدولة بتحسب منها.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar")
class JamaahMinutesRegressionTest {

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    private fun findClickableText(v: View, prefix: String): TextView? {
        if (v is TextView && v.isClickable && (v.text?.toString() ?: "").startsWith(prefix)) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) findClickableText(v.getChildAt(i), prefix)?.let { return it }
        return null
    }

    private fun openToolsSettings(): View {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        a.openFragment(com.daftari.app.tools.ToolsSettingsScreen())
        ShadowLooper.idleMainLooper()
        val v = a.supportFragmentManager.findFragmentById(R.id.container)?.view
        requireNotNull(v) { "شاشة إعدادات الأدوات ما اتركبتش" }
        return v
    }

    @Test
    fun theControlExistsAndWritesTheChosenMinutes() {
        val p = Prefs(ctx)
        p.jamaahBeforeMin = 5
        val btn = findClickableText(openToolsSettings(), "التنبيه قبل الإقامة بـ")
        requireNotNull(btn) { "مفيش زر لضبط دقائق تنبيه الجماعة — ده العيب الأصلي" }

        btn.performClick()
        ShadowLooper.idleMainLooper()
        val d = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog() as? android.app.AlertDialog
        requireNotNull(d) { "الضغط ما فتحش اختيار الدقائق" }
        val opts = listOf(3, 5, 10, 15, 20)
        val idx = opts.indexOf(15)
        d!!.listView.performItemClick(null, idx, d.listView.adapter.getItemId(idx))
        ShadowLooper.idleMainLooper()

        assertEquals("القيمة المختارة مش هي اللي اتخزنت", 15, Prefs(ctx).jamaahBeforeMin)
    }

    @Test
    fun theScheduledReminderIsComputedFromTheChosenMinutes() {
        val p = Prefs(ctx)
        // ١٤ ديسمبر ٢٠٢٦: الجدولة بقت بتحتاج موقع محدد (`Prefs.locationSet`)، وإلا الإقامة
        // والجماعة ما بيتجدولوش — لأن المواقيت بلا مدينة بتتحسب على إحداثيات القاهرة.
        // التست بيقيس إن التذكير محسوب من الدقايق المختارة، فبنديله موقع عشان يدخل الفرع.
        p.locationSet = true
        p.jamaahOn = true; p.iqamaOn = true; p.quietFrom = 0; p.quietTo = 0
        p.jamaahBeforeMin = 15
        com.daftari.app.prayer.AdhanScheduler.reschedule(ctx)

        val am = ctx.getSystemService(android.app.AlarmManager::class.java)
        val alarms = org.robolectric.Shadows.shadowOf(am).scheduledAlarms
        val now = System.currentTimeMillis()
        val triggers = alarms.mapNotNull { runCatching { it.triggerAtTime }.getOrNull() }.filter { it > now }

        // الوقت اللي الجدولة بتحسبه: إقامة كل صلاة ناقص الدقائق المختارة.
        val expected = ArrayList<Long>()
        for (dayOff in 0..1) {
            val date = java.time.LocalDate.now().plusDays(dayOff.toLong())
            val times = com.daftari.app.prayer.PrayerEngine.timesFor(p, date)
            for (name in com.daftari.app.prayer.PrayerEngine.FIVE) {
                val d = times[name] ?: continue
                val at = com.daftari.app.prayer.PrayerEngine.dateWithOffset(p, name, d).time
                val iq = com.daftari.app.prayer.PrayerPlus.iqamaAt(at, p.iqamaGapMin)
                val jm = iq - p.jamaahBeforeMin * 60_000L
                if (jm > now) expected.add(jm)
            }
        }
        assertTrue("الجدولة ماطلّعتش أي وقت متوقع", expected.isNotEmpty())
        assertTrue(
            "مفيش منبه جماعة واحد على الوقت المحسوب من الدقائق المختارة (١٥). المتوقع: $expected · المسجّل: $triggers",
            expected.any { e -> triggers.any { t -> Math.abs(t - e) < 2_000 } }
        )
    }
}
