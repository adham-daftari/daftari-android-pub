package com.daftari.app.build.sys

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * ITM-0426 — مدرسة القراءة من الصفر (مدخل المدرسة).
 *
 * المدرسة مسار متدرّج كله على الجهاز: حروف → أشكال الحرف → حركات → سكون وشدة → تنوين →
 * مدود → تاء مربوطة → أل الشمسية والقمرية → آيات قصيرة.
 * **الصوت المسجَّل** لسه مش موجود: محتاج تسجيلات مرخّصة أو بإذن أصحابها — والملف بيقول كده
 * بدل ما يشغّل صوتًا مخترعًا.
 */
class Sys426 : Fragment() {
    private lateinit var col: LinearLayout

    private val levels = listOf(
        "1 · الحروف المفردة",
        "2 · أشكال الحرف (أول · وسط · آخر الكلمة)",
        "3 · الحركات: فتحة وضمة وكسرة",
        "4 · السكون والشدة",
        "5 · التنوين",
        "6 · المدود",
        "7 · التاء المربوطة",
        "8 · أل الشمسية والقمرية",
        "9 · قراءة آيات قصيرة"
    )

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        val p = S.prefs(c)
        var done = 0
        for (i in 1..9) if (p.getBool("s426_lvl_" + i, false)) done++
        val s = S.section(c, col, "مدرسة القراءة", "من الحرف للآية — خطوة خطوة", "◈")
        S.kv(c, s, "مستويات مكتملة", S2.n(done) + " من " + S2.n(levels.size), bold = true,
            color = if (done > 0) B4.ok(c) else B4.muted(c, B4.Pal.NEW))
        S.kv(c, s, "الإنترنت", "مش مطلوب — المدرسة كلها على الجهاز", bold = true)
        S.note(c, s, "الصوت المسجَّل لكل درس لسه مش متاح — محتاج تسجيلات مرخّصة أو بإذن أصحابها. مفيش صوت مخترع هنا.")

        val track = B4.card(c, col)
        B4.cardHead(c, track, "المسار", "اضغط على المستوى تفتحه", "◇")
        for (i in levels.indices) {
            val on = p.getBool("s426_lvl_" + (i + 1), false)
            val row = B4.hrow(c)
            row.addView(B4.text(c, if (on) "✓ " + levels[i] else levels[i], 12.5f, if (on) B4.ok(c) else B4.ink(c, B4.Pal.NEW), bold = on),
                LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(B4.button(c, if (on) "مراجعة" else "ابدأ", filled = false) { S2.go(Sys427.new(i)) },
                LinearLayout.LayoutParams(-2, -2))
            track.addView(row)
            B4.hr(c, track, 3, 3)
        }

        val tools = B4.card(c, col)
        B4.cardHead(c, tools, "أدوات المدرسة", "درس نطق · اختبار مستوى", "◇")
        tools.addView(B4.button(c, "درس نطق واختيار من متعدد") { S2.go(Sys428()) },
            LinearLayout.LayoutParams(-1, -2))
        tools.addView(B4.button(c, "اختبار المستوى والشهادة", filled = false) { S2.go(Sys429()) },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) })

        B4.footer(c, col, "مدرسة محلية · بلا إنترنت · بلا صوت مخترع")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "مدرسة القراءة", "ITM-0426 · القاعدة التفاعلية")
        col = c0
        reload()
        return sv
    }
}
