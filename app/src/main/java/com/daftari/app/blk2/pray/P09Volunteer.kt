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
import java.time.LocalDate

/**
 * PRAY-09 — منسّق التطوع في المسجد: خانات (مهمة · يوم · شخص) مع كشف التعارض.
 *
 * المنطق حقيقي: لو نفس الشخص متسجّل في نفس اليوم مرتين، الوحدة بتعلّم التعارض.
 * مفيش محتوى ديني، ومفيش بيانات بتخرج من الجهاز.
 */
class P09Volunteer : Fragment() {

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = PStore(ctx)
        val sc = B2.screen(ctx, "منسّق التطوع في المسجد", "مين معاه إيه، وإمتى")
        val col = sc.col

        val slots = store.list("slots")
        val conflicts = HashMap<String, Int>()
        for (slot in slots) {
            val parts = slot.split("|")
            val who = parts.getOrNull(2) ?: ""
            val day = parts.getOrNull(1) ?: ""
            val key = who + "@" + day
            if (who.isNotBlank()) conflicts[key] = (conflicts[key] ?: 0) + 1
        }
        val conflictCount = conflicts.count { it.value > 1 }

        val card = B2.card(ctx, 12, 14, 14)
        card.addView(B2.t(ctx, com.daftari.app.ArCount.count(slots.size.toLong(), "خانة واحدة", "خانتان", "خانات", "خانة", com.daftari.app.U.arabicMode), 16f, B2.INK, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        card.addView(B2.t(ctx,
            if (conflictCount == 0) "مفيش تعارض في الجدول" else com.daftari.app.U.digits(conflictCount.toString()) + " تعارض: نفس الشخص في نفس اليوم",
            11f, if (conflictCount == 0) B2.MUTED else B2.NAVY, center = true))
        col.addView(card)

        col.addView(B2.section(ctx, "الجدول", onDark = true))
        if (slots.isEmpty()) col.addView(B2.note(ctx, "مفيش خانات. ضيف مهمة ويوم وشخص تحت."))
        B2.moreNote(ctx, 15, slots.size)?.let { col.addView(it) }
        for (slot in slots.take(15)) {
            val parts = slot.split("|")
            val task = parts.getOrNull(0) ?: slot
            val day = parts.getOrNull(1) ?: ""
            val who = parts.getOrNull(2) ?: ""
            val dup = who.isNotBlank() && (conflicts[who + "@" + day] ?: 0) > 1
            col.addView(B2.row(ctx, GlyphKind.USER, task,
                listOf(day, who).filter { it.isNotBlank() }.joinToString(" · "),
                chip = if (dup) "تعارض" else null, chipDark = dup))
        }

        col.addView(B2.section(ctx, "خانة جديدة", onDark = true))
        val task = field(ctx, "المهمة (مثال: فتح المسجد)")
        val day = field(ctx, "اليوم (مثال: 2026-12-23)")
        val who = field(ctx, "الشخص")
        col.addView(task)
        col.addView(day)
        col.addView(who)
        col.addView(B2.button(ctx, "ضيف الخانة").apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
            setOnClickListener {
                val t = task.text.toString().trim()
                if (t.isNotBlank()) {
                    val d = day.text.toString().trim().ifBlank { LocalDate.now().toString() }
                    store.addToList("slots", t + "|" + d + "|" + who.text.toString().trim())
                    recreate()
                }
            }
        })
        col.addView(B2.note(ctx, "التعارض بيتحسب لما نفس الشخص ياخد خانتين في نفس اليوم. الجدول محفوظ على الجهاز بس."))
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
