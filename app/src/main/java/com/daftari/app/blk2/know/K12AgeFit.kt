package com.daftari.app.blk2.know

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

/**
 * KNOW-12 — مناسبة المواد للفئة العمرية.
 *
 * المنطق حقيقي: كل مادة ليها نطاق عمري (من/إلى)، والوحدة بتحسب المناسبة لعمر المستخدم،
 * وبتحذّر لو فيه مواد خارج النطاق. مفيش حكم على محتوى: النطاق بيتحدد من المراجع.
 */
class K12AgeFit : Fragment() {

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = KStore(ctx)
        // العنوان من Routes.kt زي باقي شاشات blk2/know — مصدر واحد للاسم
        val sc = B2.screen(ctx, com.daftari.app.ui.doors.Routes.label("K12AgeFit"), "مين يقرا إيه")
        val col = sc.col

        val age = store.i("reader_age", 0)
        val items = store.list("age_items")
        val suitable = items.count { inRange(it, age) }
        val outOfRange = items.size - suitable

        val card = B2.card(ctx, 12, 14, 14)
        card.addView(B2.t(ctx, if (age == 0) "حدد عمر القارئ" else com.daftari.app.U.digits(age.toString()) + " سنة", 18f, B2.INK, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        card.addView(B2.t(ctx,
            if (items.isEmpty()) "مفيش مواد مسجّلة"
            else com.daftari.app.U.digits(suitable.toString()) + " مادة مناسبة · " + com.daftari.app.U.digits("$outOfRange") + " خارج النطاق",
            11f, if (outOfRange > 0) B2.NAVY else B2.MUTED, center = true))
        col.addView(card)

        col.addView(B2.section(ctx, "عمر القارئ", onDark = true))
        val ageField = EditText(ctx).apply {
            hint = "السن بالسنين"
            textSize = 12f
            setTextColor(B2.INK)
            background = B2.round(ctx, B2.CARD_IN, 8)
            setPadding(B2.dp(ctx, 10), B2.dp(ctx, 8), B2.dp(ctx, 10), B2.dp(ctx, 8))
            gravity = Gravity.END
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            if (age > 0) setText(age.toString())
        }
        col.addView(ageField)
        col.addView(B2.button(ctx, "احفظ السن").apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
            setOnClickListener {
                val v = com.daftari.app.U.parseInt(ageField.text.toString()) ?: 0
                store.setI("reader_age", v)
                recreate()
            }
        })

        col.addView(B2.section(ctx, "المواد", onDark = true))
        if (items.isEmpty()) col.addView(B2.note(ctx, "مفيش مواد. ضيف مادة بنطاقها العمري تحت — النطاق بيتحدد من المراجع."))
        B2.moreNote(ctx, 12, items.size)?.let { col.addView(it) }
        for (item in items.take(12)) {
            val p = item.split("|")
            val title = p.getOrNull(0) ?: item
            val from = p.getOrNull(1)?.toIntOrNull()
            val to = p.getOrNull(2)?.toIntOrNull()
            val hasRange = from != null && to != null
            val ok = age == 0 || !hasRange || (age >= from!! && age <= to!!)
            col.addView(B2.row(ctx, if (ok) GlyphKind.CHECK else GlyphKind.LOCK, title,
                if (hasRange) com.daftari.app.U.digits(from.toString()) + "–" + com.daftari.app.U.digits("$to") + " سنة" else "بدون نطاق عمري",
                chip = if (age == 0) null else if (ok) "مناسب" else "خارج النطاق", chipDark = !ok))
        }

        col.addView(B2.section(ctx, "ضيف مادة", onDark = true))
        val title = field(ctx, "اسم المادة")
        val from = field(ctx, "من سن")
        val to = field(ctx, "إلى سن")
        col.addView(title)
        col.addView(from)
        col.addView(to)
        col.addView(B2.button(ctx, "ضيف المادة").apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
            setOnClickListener {
                val t = title.text.toString().trim()
                if (t.isNotBlank()) {
                    val f = from.text.toString().trim()
                    val e = to.text.toString().trim()
                    store.addToList("age_items", t + "|" + f + "|" + e)
                    recreate()
                }
            }
        })
        return sc.root
    }

    /** بدون نطاق = بتظهر للكل، زي ما هو مطلوب. */
    private fun inRange(item: String, age: Int): Boolean {
        if (age == 0) return true
        val p = item.split("|")
        val from = p.getOrNull(1)?.toIntOrNull() ?: return true
        val to = p.getOrNull(2)?.toIntOrNull() ?: return true
        return age in from..to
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
