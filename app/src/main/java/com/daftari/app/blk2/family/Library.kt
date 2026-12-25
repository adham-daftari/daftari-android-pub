package com.daftari.app.blk2.family

import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind

/**
 * عدة المكتبات (FAMILY-03 · 04 · 05 · 06 · 07 · 13 · 20).
 *
 * بتعرض العدد المستهدف من سجل المشروع جنب العدد الفعلي، وتخلي **المستخدم** يضيف التصنيفات
 * والبنود بأسمائها. مفيش تصنيف ولا بند مكتوب من عندنا: الخانة الفاضية أمانة، والاسم المخترع مش أمانة.
 */
object Library {

    fun page(
        ctx: Context,
        title: String,
        sub: String?,
        store: FStore,
        key: String,
        targetCount: Int,
        targetLabel: String,
        onChanged: () -> Unit
    ): View {
        val sc = B2.screen(ctx, title, sub)
        val col = sc.col
        val cats = store.list(key + "_cats")
        val items = store.list(key + "_items")

        val card = B2.card(ctx, 12, 14, 14)
        card.addView(B2.t(ctx, com.daftari.app.U.digits(cats.size.toString()) + " / " + com.daftari.app.U.digits(targetCount.toString()), 22f, B2.INK, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        card.addView(B2.t(ctx, targetLabel + " · " + com.daftari.app.ArCount.count(items.size.toLong(), "بند", "بندين", "بنود", "بندًا"), 11f, B2.MUTED, center = true))
        card.addView(B2.progress(ctx, if (targetCount == 0) 0f else cats.size.toFloat() / targetCount, 5))
        col.addView(card)

        col.addView(B2.section(ctx, "التصنيفات", onDark = true))
        if (cats.isEmpty()) col.addView(B2.note(ctx, "مفيش تصنيفات. العدد المستهدف " + targetCount + " من سجل المشروع، والأسماء بيدخلها المراجع."))
        for ((index, cat) in cats.withIndex()) {
            val count = items.count { it.split("|").getOrNull(0) == cat }
            val line = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = B2.round(ctx, B2.CARD, 11, 1, B2.CARD_EDGE)
                setPadding(B2.dp(ctx, 8), B2.dp(ctx, 8), B2.dp(ctx, 8), B2.dp(ctx, 8))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = B2.dp(ctx, 4)
                }
            }
            val del = B2.t(ctx, "×", 16f, B2.MUTED, bold = true, center = true).apply {
                contentDescription = "حذف التصنيف"
                layoutParams = LinearLayout.LayoutParams(B2.dp(ctx, 22), B2.dp(ctx, 22))
                isClickable = true
                setOnClickListener {
                    val updated = cats.toMutableList()
                    updated.removeAt(index)
                    store.saveList(key + "_cats", updated)
                    onChanged()
                }
            }
            line.addView(del)
            line.addView(B2.t(ctx, com.daftari.app.ArCount.count(count.toLong(), "بند", "بندين", "بنود", "بندًا"), 10f, B2.MUTED).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginStart = B2.dp(ctx, 8)
                }
            })
            line.addView(View(ctx).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
            line.addView(B2.t(ctx, cat, 13f, B2.INK, bold = true))
            line.addView(B2.circle(ctx, GlyphKind.BOOK, 21).apply {
                layoutParams = LinearLayout.LayoutParams(B2.dp(ctx, 21), B2.dp(ctx, 21)).apply { marginStart = B2.dp(ctx, 8) }
            })
            col.addView(line)
        }

        col.addView(B2.section(ctx, "ضيف تصنيف", onDark = true))
        val catField = field(ctx, "اسم التصنيف (من المراجع)")
        col.addView(catField)
        col.addView(B2.button(ctx, "ضيف التصنيف").apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
            setOnClickListener {
                val name = catField.text.toString().trim()
                if (name.isNotBlank() && !cats.contains(name)) {
                    store.addToList(key + "_cats", name)
                    onChanged()
                }
            }
        })

        col.addView(B2.section(ctx, "ضيف بند", onDark = true))
        val catName = field(ctx, "التصنيف (لازم يكون موجود فوق)")
        val body = field(ctx, "نص البند (من مصدره)")
        val source = field(ctx, "المصدر / رقم الحديث")
        col.addView(catName)
        col.addView(body)
        col.addView(source)
        col.addView(B2.button(ctx, "ضيف البند").apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
            setOnClickListener {
                val c = catName.text.toString().trim()
                val b = body.text.toString().trim()
                if (c.isNotBlank() && b.isNotBlank() && cats.contains(c)) {
                    store.addToList(key + "_items", c + "|" + b + "|" + source.text.toString().trim())
                    onChanged()
                }
            }
        })

        col.addView(B2.section(ctx, "آخر البنود"))
        if (items.isEmpty()) col.addView(B2.note(ctx, "مفيش بنود. كل بند محتاج نصه ومصدره — «محتاج مصدر» لحد ما يوصل."))
        B2.moreNote(ctx, 10, items.size)?.let { col.addView(it) }
        for (item in items.take(10)) {
            val p = item.split("|")
            col.addView(B2.row(ctx, GlyphKind.BOOK, p.getOrNull(1) ?: item,
                (p.getOrNull(0) ?: "") + (if ((p.getOrNull(2) ?: "").isNotBlank()) " · " + p[2] else " · محتاج مصدر")))
        }
        return sc.root
    }

    private fun field(ctx: Context, hintText: String): EditText = EditText(ctx).apply {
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
}
