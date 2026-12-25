package com.daftari.app.blk2.family

import com.daftari.app.ui.design.Kb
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
import java.time.temporal.WeekFields
import java.util.Locale

/**
 * FAMILY-11 — مصلّى البيت بتوزيع أدوار الأسرة.
 *
 * التوزيع حقيقي: رقم الأسبوع في السنة مقيّس على عدد الأدوار، فدور كل أسبوع محسوب.
 */
class F11HomeMusalla : Fragment() {

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = FStore(ctx)
        val sc = B2.screen(ctx, "مصلّى البيت", "توزيع أدوار الأسرة")
        val col = sc.col

        val roles = store.list("musalla_roles")
        val week = LocalDate.now().get(WeekFields.of(Locale.US).weekOfWeekBasedYear())
        val index = if (roles.isEmpty()) -1 else ((week - 1) % roles.size + roles.size) % roles.size

        val card = B2.card(ctx, 12, 14, 14)
        card.addView(B2.t(ctx, if (index < 0) "مفيش أدوار" else roles[index], 18f, B2.INK, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        card.addView(B2.t(ctx, "أسبوع " + com.daftari.app.U.digits("$week") + (if (index >= 0) " · الترتيب " + com.daftari.app.U.digits("${index + 1}") + " من " + com.daftari.app.U.digits("${roles.size}") else ""),
            11f, B2.MUTED, center = true))
        col.addView(card)

        col.addView(B2.section(ctx, "الترتيب", onDark = true))
        if (roles.isEmpty()) col.addView(B2.note(ctx, "ضيف أدوار البيت بالأسماء — التوزيع بيتلف عليهم أسبوع بأسبوع."))
        for ((i, role) in roles.withIndex()) {
            col.addView(B2.row(ctx, if (i == index) GlyphKind.CHECK else GlyphKind.USER, role,
                if (i == index) "دور هذا الأسبوع" else "بعد " + com.daftari.app.ArCount.count((((i - index) + roles.size) % roles.size).toLong(), "أسبوع", "أسبوعين", "أسابيع", "أسبوعًا")))
        }

        col.addView(B2.section(ctx, "ضيف دور", onDark = true))
        val field = EditText(ctx).apply {
            hint = "اسم الدور أو الشخص"
            textSize = 12f
            setTextColor(B2.INK)
            background = B2.round(ctx, B2.CARD_IN, 8)
            setPadding(B2.dp(ctx, 10), B2.dp(ctx, 8), B2.dp(ctx, 10), B2.dp(ctx, 8))
            gravity = Gravity.END
        }
        col.addView(field)
        col.addView(B2.button(ctx, "ضيف الدور").apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
            setOnClickListener {
                val t = field.text.toString().trim()
                if (t.isNotBlank()) {
                    Kb.hide(field)
                    store.addToList("musalla_roles", t)
                    recreate()
                }
            }
        })
        col.addView(B2.note(ctx, "الوحدة ما بتقولش إيه اللي يتعمل في المصلّى ولا ترتيب الإمامة — دي أدوار بيتك إنت، والتوزيع حساب بس."))
        return sc.root
    }

    private fun recreate() {
        try { parentFragmentManager.beginTransaction().detach(this).attach(this).commit() } catch (e: Throwable) {}
    }
}
