package com.daftari.app.build.sys

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import java.time.ZoneOffset
import java.time.ZonedDateTime

/**
 * ITM-0186 — حالة القمر وعمره، وحساب إمكانية الرؤية بمعيار فلكي بسيط.
 *
 * الحساب فلكي بحت: العمر من الشهر الاقتراني (٢٩.٥٣٠٥٨٨٨٥٣ يوم) من حقبة معروفة، والإضاءة
 * من الزاوية بين الشمس والقمر. **ده تقريب حسابي، مش رؤية**، والحكم الشرعي بيرجع لجهة
 * الرؤية الرسمية في بلد المستخدم — وده مكتوب على الشاشة.
 */
class Itm0186 : Fragment() {
    private lateinit var col: LinearLayout

    private fun ageDays(): Double {
        val epoch = ZonedDateTime.of(2000, 1, 6, 18, 14, 0, 0, ZoneOffset.UTC)
        val now = ZonedDateTime.now(ZoneOffset.UTC)
        val days = java.time.Duration.between(epoch, now).toMinutes() / 1440.0
        val syn = 29.530588853
        var a = days % syn
        if (a < 0) a += syn
        return a
    }

    private fun phaseName(age: Double): String = when {
        age < 1.85 -> "محاق (قبل الاقتران أو عنده)"
        age < 5.5 -> "هلال أول الشهر"
        age < 9.2 -> "تربيع أول"
        age < 12.9 -> "أحدب متزايد"
        age < 16.6 -> "بدر"
        age < 20.3 -> "أحدب متناقص"
        age < 23.6 -> "تربيع أخير"
        else -> "هلال آخر الشهر"
    }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val age = ageDays()
        val syn = 29.530588853
        val illum = (1 - Math.cos(2 * Math.PI * age / syn)) / 2

        val s = S.section(c, col, "القمر الآن", "حساب فلكي تقريبي", "◐")
        S.kv(c, s, "العمر", S.fmt(c, "%.1f", age) + " يوم", bold = true, color = B4.gold(c))
        S.kv(c, s, "الطور", phaseName(age), bold = true)
        S.kv(c, s, "نسبة الإضاءة", S.pct(c, illum * 100.0), bold = true)
        S.kv(c, s, "الباقي للاقتران القادم", S.fmt(c, "%.1f", syn - age) + " يوم")
        s.addView(B4.bar(c, illum.toFloat(), 8).apply {
            layoutParams = LinearLayout.LayoutParams(-1, B4.dp(c, 8)).apply { topMargin = B4.dp(c, 8) }
        })

        val v = S.section(c, col, "إمكانية الرؤية", "معياران فلكيان معروفان", "◉")
        // معيار يالوب: عمر القمر وبُعده الزاوي عن الشمس وقت الغروب. البُعد هنا تقريبي من العمر.
        val elong = (age / syn) * 360.0
        val yallopOk = age >= 1.0 && elong >= 8.0
        S.kv(c, v, "معيار يالوب (تقريبي)", if (yallopOk) "احتمال رؤية" else "غير مرجّح", bold = true,
            color = if (yallopOk) B4.ok(c) else B4.muted(c, B4.Pal.NEW))
        val odehOk = age >= 0.8
        S.kv(c, v, "معيار عودة (تقريبي)", if (odehOk) "احتمال رؤية" else "غير مرجّح", bold = true,
            color = if (odehOk) B4.ok(c) else B4.muted(c, B4.Pal.NEW))
        S.kv(c, v, "زاوية البعد عن الشمس", S.fmt(c, "%.1f", elong) + "°")
        S.note(c, v, "المعايير دي بتحسب احتمال الرؤية بالبصريات وحدود الهلال، مش حكم شرعي. الحكم الشرعي بيرجع لجهة الرؤية الرسمية في بلدك، وده اللي بيفرق بين البلدان.")
        S.note(c, v, "المعايير مطبّقة بشكل مبسّط (عمر + بُعد زاوي). النسخة الكاملة بتحتاج ارتفاع الهلال واختلاف المنظر لموقع المستخدم.")
        B4.footer(c, col, "الأرقام بتتحدث كل ما تفتح الشاشة")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "حالة القمر", "ITM-0186 · العمر والطور والرؤية")
        col = c0; reload(); return sv
    }
}
