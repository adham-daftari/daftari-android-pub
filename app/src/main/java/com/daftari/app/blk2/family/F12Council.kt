package com.daftari.app.blk2.family

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * FAMILY-12 — مجلس الأسرة الأسبوعي ومحضره.
 *
 * المحضر نص مركّب من بنودك إنت وتاريخ المجلس المحسوب — مفيش صياغة جاهزة.
 */
class F12Council : Fragment() {
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = FStore(ctx)
        val items = store.list("council")
        return Ledger.page(
            ctx, "مجلس الأسرة", "بنود المجلس ومحضره",
            store, "council",
            listOf("البند", "القرار (اختياري)"),
            { n -> "أقرب مجلس: " + nextCouncil(store.s("council_day", "FRIDAY")).toString() + " · " + com.daftari.app.ArCount.count(n.toLong(), "بند", "بندين", "بنود", "بندًا") },
            { p -> p.getOrNull(0) ?: "" },
            { p -> (p.getOrNull(1) ?: "").let { if (it.isBlank()) "" else "القرار: " + it } },
            "ضيف البند",
            { recreate() },
            afterList = { col ->
                // ٢٣ ديسمبر ٢٠٢٦ — **`council_day` كان بيتقرا ومفيش حاجة بتكتبه**، فـ«أقرب
                // مجلس» كان محسوب على الجمعة دايمًا والمستخدم مش قادر يغيّر يوم مجلسه.
                // الأزرار دي بتكتب المفتاح اللي الشاشة بتقراه (FStore.set).
                col.addView(B2.section(ctx, "يوم المجلس", "الافتراضي الجمعة", onDark = true))
                val dayNames = listOf(
                    "FRIDAY" to "الجمعة", "SATURDAY" to "السبت", "SUNDAY" to "الأحد",
                    "MONDAY" to "الاثنين", "TUESDAY" to "الثلاثاء", "WEDNESDAY" to "الأربعاء",
                    "THURSDAY" to "الخميس"
                )
                val cur = store.s("council_day", "FRIDAY")
                val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
                for ((id, label) in dayNames) {
                    val b = B2.button(ctx, label, primary = id == cur)
                    b.setOnClickListener { store.set("council_day", id); recreate() }
                    row.addView(b, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = B2.dp(ctx, 3)
                    })
                }
                col.addView(row)
                col.addView(B2.section(ctx, "المحضر", onDark = true))
                val date = nextCouncil(store.s("council_day", "FRIDAY"))
                val body = if (items.isEmpty()) "مفيش بنود — المحضر بيتكوّن من بنودك."
                else buildString {
                    append("مجلس الأسرة — ").append(date.toString())
                    items.forEachIndexed { index, raw ->
                        val p = raw.split("|")
                        append("\n").append(index + 1).append(". ").append(p.getOrNull(0) ?: "")
                        val decision = p.getOrNull(1) ?: ""
                        if (decision.isNotBlank()) append(" — القرار: ").append(decision)
                    }
                }
                col.addView(B2.t(ctx, body, 11.5f, B2.INK).apply {
                    setLineSpacing(0f, 1.6f)
                    background = B2.round(ctx, B2.CARD_IN, 8)
                    setPadding(B2.dp(ctx, 10), B2.dp(ctx, 10), B2.dp(ctx, 10), B2.dp(ctx, 10))
                    layoutParams = android.widget.LinearLayout.LayoutParams(
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT)
                })
                col.addView(B2.note(ctx, "المحضر مركّب من بنودك وتواريخها. مفيش بند مكتوب من الوحدة."))
            }
        )
    }

    private fun nextCouncil(dayName: String): LocalDate {
        val target = try { DayOfWeek.valueOf(dayName) } catch (e: Throwable) { DayOfWeek.FRIDAY }
        val today = LocalDate.now()
        val diff = ((target.value - today.dayOfWeek.value) % 7 + 7) % 7
        return today.plusDays(diff.toLong())
    }

    private fun recreate() {
        try { parentFragmentManager.beginTransaction().detach(this).attach(this).commit() } catch (e: Throwable) {}
    }
}
