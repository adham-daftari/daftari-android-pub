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
import java.time.temporal.ChronoUnit

/**
 * PRAY-14 — دفتر الجمعة: ملاحظات الجمعة بتاريخها، وعدّاد للأيام الباقية.
 *
 * الحساب حقيقي: أقرب يوم جمعة من تاريخ الجهاز (`LocalDate` + `DayOfWeek.FRIDAY`).
 * **مفيش قائمة سنن ولا أحكام** — دي محتاجة مصدر، وبتظهر بلاسهولدر.
 */
class P14Friday : Fragment() {

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = PStore(ctx)
        val sc = B2.screen(ctx, "دفتر الجمعة", "ملاحظات الجمعة وأقرب جمعة")
        val col = sc.col

        val today = LocalDate.now()
        val daysToFriday = ((DayOfWeek.FRIDAY.value - today.dayOfWeek.value + 7) % 7).let { if (it == 0) 0 else it }
        val nextFriday = today.plusDays(daysToFriday.toLong())

        val card = B2.card(ctx, 12, 14, 14)
        card.addView(B2.t(ctx, if (daysToFriday == 0) "النهارده جمعة" else "باقي " + com.daftari.app.ArCount.count(daysToFriday.toLong(), "يوم", "يومين", "أيام", "يومًا"), 20f, B2.INK, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        card.addView(B2.t(ctx, "أقرب جمعة: " + com.daftari.app.U.gregorian(nextFriday, com.daftari.app.U.arabicMode), 11f, B2.MUTED, center = true))
        col.addView(card)

        col.addView(B2.section(ctx, "ملاحظات محفوظة", onDark = true))
        val notes = store.list("friday")
        if (notes.isEmpty()) col.addView(B2.note(ctx, "مفيش ملاحظات محفوظة. اكتب تحت وبتحفظ بتاريخ اليوم."))
        B2.moreNote(ctx, 12, notes.size)?.let { col.addView(it) }
        for (n in notes.take(12)) {
            val parts = n.split("|", limit = 2)
            col.addView(B2.row(ctx, GlyphKind.FILE, parts.getOrNull(1) ?: n, parts.getOrNull(0) ?: ""))
        }

        col.addView(B2.section(ctx, "ملاحظة جديدة", onDark = true))
        val field = EditText(ctx).apply {
            hint = "الخطبة، المسجد، الفوائد…"
            textSize = 12f
            setTextColor(B2.INK)
            background = B2.round(ctx, B2.CARD_IN, 8)
            setPadding(B2.dp(ctx, 10), B2.dp(ctx, 10), B2.dp(ctx, 10), B2.dp(ctx, 10))
            gravity = Gravity.TOP or Gravity.END
            minLines = 3
        }
        col.addView(field)
        col.addView(B2.button(ctx, "احفظ الملاحظة").apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
            setOnClickListener {
                val text = field.text.toString().trim()
                if (text.isNotBlank()) {
                    store.addToList("friday", today.toString() + "|" + text)
                    recreate()
                }
            }
        })

        col.addView(B2.section(ctx, "سنن الجمعة", onDark = true))
        col.addView(B2.t(ctx, "محتاج مصدر", 12f, B2.INK, bold = true).apply {
            background = B2.round(ctx, B2.CARD_IN, 8)
            setPadding(B2.dp(ctx, 10), B2.dp(ctx, 10), B2.dp(ctx, 10), B2.dp(ctx, 10))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        col.addView(B2.note(ctx, "قائمة السنن والآداب مش مكتوبة هنا: محتاجة أحاديث بأرقامها ومراجعها. الدفتر بيسجّل ملاحظاتك وخلاص."))
        return sc.root
    }

    private fun recreate() {
        try { parentFragmentManager.beginTransaction().detach(this).attach(this).commit() } catch (e: Throwable) {}
    }
}
