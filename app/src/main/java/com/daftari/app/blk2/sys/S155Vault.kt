package com.daftari.app.blk2.sys

import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * SYS-155 — سجل الوثائق بتواريخ الانتهاء.
 * الاسم كان «خزانة الوثائق» والشاشة نفسها بتقول إن الملفات مش متخزنة — الاسم كان بيوعد
 * بخزانة والحقيقة في حاشية. «سجل» بيقول اللي الشاشة بتعمله فعلًا: بتسجّل الاسم والتاريخ.
 *
 * الحساب حقيقي: الأيام الباقية لكل وثيقة من تاريخ جهازك، والمنتهية والمقرّبة (٣٠ يوم) معدودة،
 * والقائمة مرتبة بالأقرب انتهاءً.
 *
 * التذكير قبل الانتهاء محتاج إشعار مجدول — بره نطاق الوحدة، ومكتوب في الشاشة.
 */
class S155Vault : Fragment() {

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = SysStore(ctx)
        val sc = B2.screen(ctx, "سجل الوثائق", "تواريخ الانتهاء")
        val col = sc.col

        val today = LocalDate.now()
        val docs = store.list("vault")
        data class Row(val name: String, val date: LocalDate?, val days: Long, val raw: String)
        val rows = docs.map { raw ->
            val p = raw.split("|")
            val name = p.getOrNull(0) ?: raw
            val date = try { LocalDate.parse(p.getOrNull(1) ?: "") } catch (e: Throwable) { null }
            Row(name, date, if (date != null) ChronoUnit.DAYS.between(today, date) else Long.MIN_VALUE, raw)
        }.sortedBy { if (it.days == Long.MIN_VALUE) Long.MAX_VALUE else it.days }

        val expired = rows.count { it.days != Long.MIN_VALUE && it.days < 0 }
        val soon = rows.count { it.days in 0..30 }

        val card = B2.card(ctx, 12, 14, 14)
        card.addView(B2.t(ctx, com.daftari.app.ArCount.count(rows.size.toLong(), "وثيقة واحدة", "وثيقتان", "وثائق", "وثيقة"), 18f, B2.INK, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        card.addView(B2.t(ctx, com.daftari.app.ArCount.count(expired.toLong(), "منتهية واحدة", "منتهيتان", "منتهية", "منتهية") + " · " + com.daftari.app.ArCount.count(soon.toLong(), "واحدة", "اتنين", "بتنتهي", "بتنتهي") + " خلال 30 يوم", 11f,
            if (expired > 0 || soon > 0) B2.NAVY else B2.MUTED, center = true))
        col.addView(card)

        col.addView(B2.section(ctx, "الوثائق", onDark = true))
        if (rows.isEmpty()) col.addView(B2.note(ctx, "الخزانة فاضية — ضيف وثيقة وتاريخ انتهائها."))
        B2.moreNote(ctx, 15, rows.size)?.let { col.addView(it) }
        for (r in rows.take(15)) {
            val status = when {
                r.date == null -> "بدون تاريخ"
                r.days < 0 -> "منتهية من " + com.daftari.app.ArCount.count(-r.days, "يوم", "يومين", "أيام", "يومًا")
                r.days == 0L -> "بتنتهي النهارده"
                else -> "باقي " + com.daftari.app.ArCount.count(r.days, "يوم", "يومين", "أيام", "يومًا")
            }
            col.addView(B2.row(ctx, GlyphKind.FILE, r.name, r.date?.let { com.daftari.app.U.gregorian(it, com.daftari.app.U.arabicMode) } ?: "", value = status,
                chip = if (r.date != null && r.days < 0) "منتهية" else if (r.days in 0..30) "قريبة" else null,
                chipDark = r.date != null && r.days < 0))
        }

        col.addView(B2.section(ctx, "ضيف وثيقة", onDark = true))
        val name = field(ctx, "اسم الوثيقة")
        val date = field(ctx, "تاريخ الانتهاء (مثال: 2026-12-23)")
        col.addView(name)
        col.addView(date)
        col.addView(B2.button(ctx, "احفظ الوثيقة").apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
            setOnClickListener {
                val n = name.text.toString().trim()
                val d = date.text.toString().trim()
                when {
                    n.isBlank() -> com.daftari.app.tools.T.toast(ctx, "اكتب اسم الوثيقة الأول.")
                    // التاريخ كان بيتخزّن زي ما هو: أي نص غلط بيتحفظ، وبعدها الشاشة بتقراه
                    // «بدون تاريخ» — يعني اللي المستخدم كتبه يضيع وهو فاكر إنه اتسجّل.
                    d.isNotBlank() && !validDate(d) -> com.daftari.app.tools.T.toast(ctx, "التاريخ لازم يبقى بصيغة سنة-شهر-يوم، مثال: 2027-03-15")
                    else -> {
                        store.addToList("vault", n + "|" + d)
                        recreate()
                    }
                }
            }
        })
        col.addView(B2.note(ctx, "الخزانة بتسجّل وتحسب بس، والملفات نفسها مش متخزنة."))
        return sc.root
    }

    /** تاريخ مقروء فعلًا؟ الصيغة سنة-شهر-يوم وقيمة موجودة في التقويم. */
    private fun validDate(t: String): Boolean = try {
        java.time.LocalDate.parse(t); true
    } catch (e: Throwable) { false }

    private fun field(ctx: android.content.Context, hintText: String): EditText = EditText(ctx).apply {
        hint = hintText
        textSize = 12f
        setTextColor(B2.INK)
        background = B2.round(ctx, B2.CARD_IN, 8)
        setPadding(B2.dp(ctx, 10), B2.dp(ctx, 8), B2.dp(ctx, 10), B2.dp(ctx, 8))
        gravity = Gravity.END
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = B2.dp(ctx, 6)
        }
    }

    private fun recreate() {
        try { parentFragmentManager.beginTransaction().detach(this).attach(this).commit() } catch (e: Throwable) {}
    }
}
