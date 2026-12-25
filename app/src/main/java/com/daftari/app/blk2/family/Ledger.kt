package com.daftari.app.blk2.family

import android.content.Context
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind

/**
 * عدة الدفاتر العائلية: شاشة واحدة = هيدر + عدّاد + قائمة بنود + حقول إضافة + حذف.
 *
 * كل بند بيتخزن كسطر نصي بحقول مفصولة بـ`|` في `FStore`. مفيش محتوى جاهز هنا:
 * الحقول والقيم بتيجي من الوحدة اللي بتستدعي العدة.
 */
object Ledger {

    fun page(
        ctx: Context,
        title: String,
        sub: String?,
        store: FStore,
        key: String,
        hints: List<String>,
        counterLabel: (Int) -> String,
        titleOf: (List<String>) -> String,
        subOf: (List<String>) -> String,
        addLabel: String,
        onChanged: () -> Unit,
        numericFields: Set<Int> = emptySet(),
        afterList: ((LinearLayout) -> Unit)? = null
    ): View {
        val sc = B2.screen(ctx, title, sub)
        val col = sc.col
        val items = store.list(key)

        val card = B2.card(ctx, 12, 14, 14)
        card.addView(B2.t(ctx, com.daftari.app.U.digits(items.size.toString()), 24f, B2.INK, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        card.addView(B2.t(ctx, counterLabel(items.size), 11f, B2.MUTED, center = true))
        col.addView(card)

        col.addView(B2.section(ctx, "المسجّل", onDark = true))
        if (items.isEmpty()) col.addView(B2.note(ctx, "مفيش بنود لسه — ضيف من تحت."))
        for ((index, raw) in items.withIndex()) {
            val parts = raw.split("|")
            val line = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = B2.round(ctx, B2.CARD, 11, 1, B2.CARD_EDGE)
                setPadding(B2.dp(ctx, 8), B2.dp(ctx, 6), B2.dp(ctx, 8), B2.dp(ctx, 6))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = B2.dp(ctx, 4)
                }
            }
            val del = B2.t(ctx, "×", 16f, B2.MUTED, bold = true, center = true).apply {
                contentDescription = "حذف البند"
                layoutParams = LinearLayout.LayoutParams(B2.dp(ctx, 22), B2.dp(ctx, 22))
                isClickable = true
                setOnClickListener {
                    val updated = items.toMutableList()
                    updated.removeAt(index)
                    store.saveList(key, updated)
                    onChanged()
                }
            }
            val texts = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.END
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            texts.addView(B2.t(ctx, titleOf(parts), 13f, B2.INK, bold = true))
            val subText = subOf(parts)
            if (subText.isNotBlank()) texts.addView(B2.t(ctx, subText, 10f, B2.MUTED))
            line.addView(del)
            line.addView(View(ctx).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
            line.addView(texts)
            line.addView(B2.circle(ctx, GlyphKind.FILE, 21).apply {
                layoutParams = LinearLayout.LayoutParams(B2.dp(ctx, 21), B2.dp(ctx, 21)).apply { marginStart = B2.dp(ctx, 8) }
            })
            col.addView(line)
        }

        afterList?.invoke(col)

        col.addView(B2.section(ctx, "إضافة", onDark = true))
        val fields = ArrayList<EditText>()
        for ((index, hint) in hints.withIndex()) {
            val f = EditText(ctx).apply {
                this.hint = hint
                setHintTextColor(B2.MUTED)   // الافتراضي ~2.0:1 على CARD_IN #D9D1C1
                textSize = 12f
                setTextColor(B2.INK)
                background = B2.round(ctx, B2.CARD_IN, 8)
                setPadding(B2.dp(ctx, 10), B2.dp(ctx, 8), B2.dp(ctx, 10), B2.dp(ctx, 8))
                gravity = Gravity.END
                if (numericFields.contains(index)) inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = B2.dp(ctx, 6)
                }
            }
            fields.add(f)
            col.addView(f)
        }
        col.addView(B2.button(ctx, addLabel).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
            setOnClickListener {
                val values = fields.map { it.text.toString().trim() }
                if (values.firstOrNull()?.isNotBlank() == true) {
                    store.addToList(key, values.joinToString("|"))
                    onChanged()
                }
            }
        })
        return sc.root
    }

}
