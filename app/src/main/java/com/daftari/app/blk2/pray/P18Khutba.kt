package com.daftari.app.blk2.pray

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
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * PRAY-18 — دفتر خطب الجمعة: عنوان الخطبة والمسجد والملاحظات، بتاريخ يوم الجمعة.
 *
 * التاريخ بيتحسب من الجهاز: أقرب جمعة سابقة (النهارده لو جمعة). مفيش نص خطبة ولا محتوى ديني.
 */
class P18Khutba : Fragment() {

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = PStore(ctx)
        val sc = B2.screen(ctx, "دفتر خطب الجمعة", "عنوان الخطبة وملاحظاتك")
        val col = sc.col

        val today = LocalDate.now()
        val back = (today.dayOfWeek.value - DayOfWeek.FRIDAY.value + 7) % 7
        val lastFriday = today.minusDays(back.toLong())

        val card = B2.card(ctx, 12, 14, 14)
        // العرض: تاريخ مقروء. التخزين تحت في `:64` بيفضل ISO (`toString()`) عشان التحليل ما يتكسرش.
        card.addView(B2.t(ctx, com.daftari.app.U.gregorian(lastFriday, com.daftari.app.U.arabicMode), 16f, B2.INK, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        card.addView(B2.t(ctx, if (back == 0) "جمعة النهارده" else "آخر جمعة", 11f, B2.MUTED, center = true))
        col.addView(card)

        col.addView(B2.section(ctx, "خطب مسجّلة", onDark = true))
        val items = store.list("khutba")
        if (items.isEmpty()) col.addView(B2.note(ctx, "مفيش خطب مسجّلة."))
        B2.moreNote(ctx, 12, items.size)?.let { col.addView(it) }
        for (k in items.take(12)) {
            val parts = k.split("|")
            col.addView(B2.row(ctx, GlyphKind.BOOK, parts.getOrNull(1) ?: k,
                (parts.getOrNull(0) ?: "") + (if ((parts.getOrNull(2) ?: "").isNotBlank()) " · " + parts[2] else "")))
        }

        col.addView(B2.section(ctx, "خطبة جديدة", onDark = true))
        val title = field(ctx, "عنوان الخطبة")
        val mosque = field(ctx, "المسجد")
        val notes = field(ctx, "ملاحظات")
        col.addView(title)
        col.addView(mosque)
        col.addView(notes)
        col.addView(B2.button(ctx, "احفظ الخطبة").apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
            setOnClickListener {
                val t = title.text.toString().trim()
                if (t.isNotBlank()) {
                    store.addToList("khutba", lastFriday.toString() + "|" + t + "|" + mosque.text.toString().trim())
                    recreate()
                }
            }
        })
        col.addView(B2.note(ctx, "الدفتر بيسجّل عنوان وملاحظات. نص الخطبة أو فوائدها الشرعية مش جزء من الوحدة."))
        return sc.root
    }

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
