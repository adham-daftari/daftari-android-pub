package com.daftari.app.blk2.know

import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind

/**
 * عدة مكتبات KNOW (17 · 20 · 22 · 26 · 28 · 29 · 32 · 34 · 35).
 *
 * بتعرض العدد المستهدف من سجل المشروع جنب الفعلي، وبتخلي المحرر يضيف البنود بحقولها.
 * كل بند من غير مصدر بيظهر «محتاج مصدر» — مفيش بند ولا اسم مكتوب من عندنا.
 */
object Catalog {

    fun page(
        ctx: Context,
        id: String,
        sub: String?,
        store: KStore,
        key: String,
        targetCount: Int,
        targetLabel: String,
        hints: List<String>,
        titleOf: (List<String>) -> String,
        subOf: (List<String>) -> String,
        onChanged: () -> Unit
    ): View {
        // العنوان من مصدر واحد: Routes.kt.
        val sc = B2.screen(ctx, com.daftari.app.ui.doors.Routes.label(id), sub)
        val col = sc.col
        val items = store.list(key)

        val card = B2.card(ctx, 12, 14, 14)
        // سلوك الصفر موحّد مع Library.kt: صفر بنود = «لسه فاضي»، مش «0» كرقم كبير.
        val countLine = if (items.isEmpty() && targetCount <= 0) "لسه فاضي"
        else items.size.toString() + (if (targetCount > 0) " / " + targetCount else "")
        card.addView(B2.t(ctx, countLine, 22f, B2.INK, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        card.addView(B2.t(ctx, targetLabel, 11f, B2.MUTED, center = true))
        if (targetCount > 0) card.addView(B2.progress(ctx, items.size.toFloat() / targetCount, 5))
        col.addView(card)

        col.addView(B2.section(ctx, "البنود", onDark = true))
        if (items.isEmpty()) col.addView(B2.note(ctx, "مفيش بنود. المحتوى بيجي من المراجع — الوحدة بتستقبله وبتعرضه."))
        B2.moreNote(ctx, 15, items.size)?.let { col.addView(it) }
        for (item in items.take(15)) {
            val p = item.split("|")
            val line = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = B2.round(ctx, B2.CARD, 11, 1, B2.CARD_EDGE)
                setPadding(B2.dp(ctx, 8), B2.dp(ctx, 6), B2.dp(ctx, 8), B2.dp(ctx, 6))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = B2.dp(ctx, 4)
                }
            }
            val texts = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.END
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            texts.addView(B2.t(ctx, titleOf(p), 13f, B2.INK, bold = true))
            val subText = subOf(p)
            if (subText.isNotBlank()) texts.addView(B2.t(ctx, subText, 10f, B2.MUTED))
            line.addView(texts)
            line.addView(B2.circle(ctx, GlyphKind.BOOK, 21).apply {
                layoutParams = LinearLayout.LayoutParams(B2.dp(ctx, 21), B2.dp(ctx, 21)).apply { marginStart = B2.dp(ctx, 8) }
            })
            col.addView(line)
        }

        col.addView(B2.section(ctx, "ضيف بند"))
        val fields = ArrayList<EditText>()
        for (hint in hints) {
            val f = EditText(ctx).apply {
                this.hint = hint
                textSize = 12f
                setTextColor(B2.INK)
                background = B2.round(ctx, B2.CARD_IN, 8)
                setPadding(B2.dp(ctx, 10), B2.dp(ctx, 8), B2.dp(ctx, 10), B2.dp(ctx, 8))
                gravity = Gravity.END
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = B2.dp(ctx, 6)
                }
            }
            fields.add(f)
            col.addView(f)
        }
        col.addView(B2.button(ctx, "احفظ البند").apply {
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
