package com.daftari.app.blk2.pray

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind
import com.daftari.app.data.Prefs
import com.daftari.app.prayer.PrayerEngine
import java.time.LocalDate
import java.util.Locale

/**
 * PRAY-24 — سجل القرار الحسابي: ليه وقت الصلاة طلع كده.
 *
 * كل سطر هنا مقروء من الحساب الفعلي: الطريقة والمذهب والموقع والتعديلات لكل صلاة،
 * والأوقات نفسها من `PrayerEngine.timesFor` — مفيش رقم مكتوب بالإيد.
 */
class P24CalcLog : Fragment() {

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val prefs = Prefs(ctx)
        val sc = B2.screen(ctx, "سجل القرار الحسابي", "ليه وقت الصلاة طلع كده")
        val col = sc.col

        // توقيت العرض يتبع مدينة الصلاة مش توقيت الجهاز — نفس علّة `zoneOf`.
        val times = try { PrayerEngine.timesFor(prefs, LocalDate.now()) } catch (e: Throwable) { emptyMap<String, java.util.Date>() }

        val card = B2.card(ctx, 12, 14, 14)
        card.addView(B2.t(ctx, "المدخلات", 13f, B2.INK, bold = true))
        card.addView(B2.t(ctx,
            "الطريقة: " + PrayerEngine.methodLabel(prefs.method) + "\n" +
            "المذهب في العصر: " + PrayerEngine.madhhabLabel(prefs.madhhab) + "\n" +
            "المدينة: " + PrayerEngine.cityLabel(prefs) + "\n" +
            // بالاسم مش بالترتيب: زوج أرقام في واجهة RTL بيتقلب، و«31.2357 ,30.0444» موقع تاني.
            "الإحداثيات: " + (if (prefs.locationSet)
                "خط العرض " + String.format(Locale.US, "%.4f", prefs.lat) + " · خط الطول " + String.format(Locale.US, "%.4f", prefs.lon)
            else "—"),
            11f, B2.INK).apply {
            setLineSpacing(0f, 1.5f)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 4)
            }
        })
        col.addView(card)

        col.addView(B2.section(ctx, "الأوقات والتعديلات", onDark = true))
        if (times.isEmpty()) {
            col.addView(B2.note(ctx, "مفيش أوقات محسوبة — الموقع أو طريقة الحساب مش متسجلين."))
        } else {
            // **المفاتيح عربية.** `PrayerEngine.timesFor` بترجّع «الفجر»/«الظهر»…، واللوب كان بيدوّر
            // على `"fajr"`/`"dhuhr"` — فكل `times[prayer]` كان null وكل صف بيتخطّى بـ`continue`.
            // والقسم كان بيفضل فاضي في كل الحالات، ورسالة «مفيش أوقات» مش بتظهر لأن `times` مش فاضية.
            // و`PrayerEngine.FIVE` هي نفس القائمة اللي `SettingsScreen` و`LocationScreen` بيكتبوا بيها
            // التعديلات (`off_<الاسم العربي>`) — فالقراءة والكتابة على نفس المفتاح.
            for (prayer in PrayerEngine.FIVE) {
                val t = times[prayer] ?: continue
                val off = prefs.offset(prayer)
                col.addView(B2.row(ctx, GlyphKind.CLOCK, prayer + " (تعديل بالدقائق)",
                    if (off == 0) "بدون تعديل" else com.daftari.app.U.isolate((if (off > 0) "+" else "−") + Math.abs(off).toString()),
                    // **`PrayerEngine.fmt` مش `SimpleDateFormat`.** هي اللي بتطبّق تعديل الدقائق
                    // وبتعدّي الأرقام على `U.digits` حسب اختيار المستخدم. `fmt.format(t)` كان
                    // بيعرض الوقت الخام: التعديل مش بيتطبق والأرقام لاتينية.
                    value = PrayerEngine.fmt(prefs, prayer, t)))
            }
        }

        col.addView(B2.section(ctx, "إيه اللي بيدخل في الحساب"))
        col.addView(B2.t(ctx, "•  الطريقة بتحدد زوايا الفجر والعشاء.\n•  المذهب بيحدد زاوية العصر.\n•  الإحداثيات بتحدد خط الطول والعرض، ومنهم الأوقات.\n•  تعديلك لكل صلاة بيتطبق بعد الحساب، مش قبله.", 11f, B2.SUB).apply {
            setLineSpacing(0f, 1.5f)
        })
        col.addView(B2.note(ctx, "السجل ده بيعرض الحساب الحالي. مفيش سجل تاريخي محفوظ — لو عايز تاريخ قرارات، محتاج جدول في قاعدة البيانات (بره نطاق الوحدة)."))
        return sc.root
    }

}
