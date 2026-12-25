package com.daftari.app.build.sys

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONObject

/**
 * ITM-0506 — رادار الكسوف والخسوف.
 *
 * **حدّ مهم:** التطبيق ما بيحسبش مواعيد الكسوف (الحساب محتاج فلكيات دقيقة، ولو غلط في دقيقة
 * يبقى ضرر على المستخدم). الرادار بيمشي كده: أنت تدخّل الموعد من مصدر موثوق (رصد فلكي رسمي)،
 * والتطبيق يجهّز: العدّاد · التذكير · دليل صلاة الكسوف من الشاشة الموجودة · سجل الرصد.
 */
class Sys506 : Fragment() {
    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        val list = S.store(c, "s506").list()
        val s = S.section(c, col, "رادار الكسوف والخسوف", "موعد من مصدر رسمي + تجهيز", "◈")
        S.kv(c, s, "مواعيد مسجّلة", S2.n(list.size), bold = true)
        S.kv(c, s, "حساب المواعيد", "مش في التطبيق — تدخّلها أنت من مصدر رسمي", bold = true, color = B4.emeraldInk(c))
        S.note(c, s, "مفيش موعد كسوف مكتوب من الذاكرة هنا. الموعد بيتدخّل من رصد فلكي رسمي، والتطبيق يجهّز العدّاد والتذكير.")

        for (o in list) {
            val card = B4.card(c, col)
            B4.cardHead(c, card, o.optString("kind"), o.optString("date"), "◆")
            S.kv(c, card, "المصدر", o.optString("src"), bold = true)
            S.kv(c, card, "تذكير", if (o.optBoolean("remind")) "مفعّل" else "مقفول", bold = true)
            S.kv(c, card, "العدّاد", days(o.optString("date")), bold = true)
            card.addView(B4.button(c, "افتح دليل صلاة الكسوف") { S2.go(com.daftari.app.build.pray.PrayEclipse()) },
                LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) })
            card.addView(B4.button(c, "امسح الموعد", filled = false) {
                S.store(requireContext(), "s506").remove(o.optString("id")); reload()
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 4) })
        }

        col.addView(B4.button(c, "أضف موعدًا من مصدر رسمي") {
            S.ask(requireContext(), "موعد الكسوف",
                listOf("النوع (كسوف شمسي/خسوف قمري)" to "", "التاريخ (سنة-شهر-يوم)" to "", "المصدر الرسمي" to "")) { v ->
                if (v[1].isNotBlank() && v[2].isNotBlank()) {
                    val o = JSONObject()
                    o.put("kind", if (v[0].isBlank()) "كسوف" else v[0])
                    o.put("date", v[1])
                    o.put("src", v[2])
                    o.put("remind", true)
                    S.store(requireContext(), "s506").add(o)
                    reload()
                } else S.info(requireContext(), "ناقص", "التاريخ والمصدر لازم.")
            }
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 10) })

        B4.footer(c, col, "الموعد من مصدرك · التطبيق يجهّز بس")
    }

    private fun days(d: String): String = try {
        val target = java.time.LocalDate.parse(d)
        val n = java.time.temporal.ChronoUnit.DAYS.between(java.time.LocalDate.now(), target)
        if (n < 0) "فات" else S2.n(n) + " يوم"
    } catch (e: Throwable) { "تاريخ غير مقروء" }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "رادار الكسوف", "ITM-0506 · تجهيز لا حساب")
        col = c0
        reload()
        return sv
    }
}
