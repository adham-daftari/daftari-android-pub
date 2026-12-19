package com.daftari.app.ui.blk3

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout

/** شبكة بسيطة بعمودين. */
internal fun gridRows(ctx: Context, cells: List<View>, cols: Int = 2, gapDp: Float = 8f): LinearLayout {
    val col = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        layoutDirection = View.LAYOUT_DIRECTION_RTL
    }
    var i = 0
    while (i < cells.size) {
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { if (i > 0) topMargin = Deep.dp(ctx, gapDp) }
        }
        for (k in 0 until cols) {
            val cell = cells.getOrNull(i + k)
            val h = (cell?.layoutParams as? LinearLayout.LayoutParams)?.height ?: -2
            if (cell == null) {
                row.addView(View(ctx), LinearLayout.LayoutParams(0, 1, 1f).apply { if (k > 0) marginEnd = Deep.dp(ctx, gapDp) })
            } else {
                row.addView(cell, LinearLayout.LayoutParams(0, h, 1f).apply { if (k > 0) marginEnd = Deep.dp(ctx, gapDp) })
            }
        }
        col.addView(row)
        i += cols
    }
    return col
}

/** لوحة داخلية فاتحة جوه الكارت. */
internal fun innerPanel(ctx: Context): LinearLayout = LinearLayout(ctx).apply {
    orientation = LinearLayout.VERTICAL
    layoutDirection = View.LAYOUT_DIRECTION_RTL
    background = GradientDrawable().apply { setColor(Deep.CARD_IN); cornerRadius = Deep.dp(ctx, 10f).toFloat() }
    setPadding(Deep.dp(ctx, 12f), Deep.dp(ctx, 12f), Deep.dp(ctx, 12f), Deep.dp(ctx, 12f))
}

/** 62 — استوديو الألوان. */
object S62 {

    private val SWATCHES = listOf(
        "حبري" to 0xFF1B2436.toInt(),
        "كريمي" to Deep.CARD,
        "كحلي" to Deep.NAVY,
        "لازوردي" to 0xFF2B4A80.toInt(),
        "ذهبي" to Deep.GOLD,
        "مطفي" to Deep.PILL_SOFT
    )

    fun build(ctx: Context): View {
        val p = Deep.page(ctx, "استوديو الألوان", "معاينة الألوان قبل الحفظ", Blk3.date(ctx))

        val c1 = Deep.card(ctx)
        c1.addView(Deep.cardHeader(ctx, Ico.Kind.PALETTE, "لوحة الألوان", "6 ألوان أساسية"))
        val cells = SWATCHES.map { (name, color) ->
            val cell = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                gravity = Gravity.CENTER
                background = GradientDrawable().apply { setColor(Deep.TILE); cornerRadius = Deep.dp(ctx, 10f).toFloat() }
                setPadding(Deep.dp(ctx, 6f), Deep.dp(ctx, 6f), Deep.dp(ctx, 6f), Deep.dp(ctx, 6f))
            }
            val sw = View(ctx).apply {
                background = GradientDrawable().apply {
                    setColor(color); cornerRadius = Deep.dp(ctx, 8f).toFloat(); setStroke(Deep.dp(ctx, 1f), Deep.LINE)
                }
                layoutParams = LinearLayout.LayoutParams(-1, Deep.dp(ctx, 34f))
            }
            cell.addView(sw)
            cell.addView(Deep.tv(ctx, name, 10f, Deep.INK, bold = true).apply {
                gravity = Gravity.CENTER; setPadding(0, Deep.dp(ctx, 6f), 0, 0)
            })
            cell
        }
        c1.addView(gridRows(ctx, cells, 3, 8f))
        p.add(c1)

        val c2 = Deep.card(ctx)
        c2.addView(Deep.cardHeader(ctx, Ico.Kind.DOC, "معاينة", "شكل النص على الخلفية"))
        val panel = innerPanel(ctx).apply { gravity = Gravity.CENTER; setPadding(Deep.dp(ctx, 12f), Deep.dp(ctx, 18f), Deep.dp(ctx, 12f), Deep.dp(ctx, 18f)) }
        panel.addView(Deep.tv(ctx, "نموذج نص للمعاينة", 17f, Deep.INK, bold = true, naskhFont = true).apply { gravity = Gravity.CENTER })
        panel.addView(Deep.tv(ctx, "خط أميري · على كريمي", 10f, Deep.MUTED).apply {
            gravity = Gravity.CENTER; setPadding(0, Deep.dp(ctx, 6f), 0, 0)
        })
        c2.addView(panel)
        p.add(c2)

        val c3 = Deep.card(ctx)
        c3.addView(Deep.cardHeader(ctx, Ico.Kind.PALETTE, "الوضع والجانب", "قبل الحفظ"))
        c3.addView(Deep.row(ctx, "الوضع", "خلفية الشاشة", Deep.segmented(ctx, listOf("فاتح", "داكن"), 1)))
        c3.addView(Deep.divider(ctx))
        c3.addView(Deep.row(ctx, "شدة الذهبي", "الإطارات والحدود", Deep.segmented(ctx, listOf("خفيف", "متوسط", "قوي"), 1)))
        c3.addView(Deep.divider(ctx))
        c3.addView(Deep.row(ctx, "تباين النص", "على الكروت الكريميّة", Deep.segmented(ctx, listOf("عادي", "عالي"), 0)))
        c3.addView(Deep.divider(ctx))
        c3.addView(Deep.row(ctx, "حِدّة الإطارات", "حدود الكروت الذهبية", Deep.segmented(ctx, listOf("رفيع", "متوسط"), 1)))
        c3.addView(Deep.divider(ctx))
        c3.addView(Deep.row(ctx, "شدة الظل", "عمق الكروت", Deep.segmented(ctx, listOf("خفيف", "متوسط", "قوي"), 1)))
        c3.addView(Deep.divider(ctx))
        c3.addView(Deep.row(ctx, "خلفية المعاينة", "الكارت اللي بيتعاين عليه", Deep.segmented(ctx, listOf("كريمي", "داكن"), 0)))
        p.add(c3)

        Deep.end(ctx, p, "هذه هي الطبقة العميقة — لا يوجد تعديل مباشر على الشاشات")
        return p.root
    }
}

/** 63 — الأنماط والخطوط. */
object S63 {

    fun build(ctx: Context): View {
        val p = Deep.page(ctx, "الأنماط والخطوط", "اختيار الخط والحجم", Blk3.date(ctx))

        val c1 = Deep.card(ctx)
        c1.addView(Deep.cardHeader(ctx, Ico.Kind.PENCIL, "الخط", "خط واحد للواجهة"))
        c1.addView(Deep.row(ctx, "أميري", "للنصوص والعناوين الكبيرة", Deep.pill(ctx, "مختار", Deep.PillStyle.SOFT)))
        c1.addView(Deep.divider(ctx))
        c1.addView(Deep.row(ctx, "كايرو", "للواجهة والأرقام", Deep.pill(ctx, "ثابت")))
        c1.addView(Deep.divider(ctx))
        c1.addView(Deep.row(ctx, "نسخ", "يصلح للنصوص الطويلة", Deep.pill(ctx, "متاح")))
        c1.addView(Deep.divider(ctx))
        c1.addView(Deep.row(ctx, "الخط الافتراضي للنصوص", "يُطبّق على الشاشات الجديدة", Deep.segmented(ctx, listOf("أميري", "كايرو"), 0)))
        c1.addView(Deep.divider(ctx))
        c1.addView(Deep.row(ctx, "حجم العناوين", "منفصل عن حجم النص", Deep.segmented(ctx, listOf("ثابت", "متدرّج"), 1)))
        p.add(c1)

        val c2 = Deep.card(ctx)
        c2.addView(Deep.cardHeader(ctx, Ico.Kind.DOC, "الحجم", "حجم نص القراءة"))
        c2.addView(Deep.row(ctx, "حجم النص", "صغير · متوسط · كبير", Deep.segmented(ctx, listOf("ص", "م", "ك"), 1)))
        c2.addView(Deep.divider(ctx))
        c2.addView(Deep.row(ctx, "تباعد الأسطر", "مريح للقراءة الطويلة", Deep.segmented(ctx, listOf("ضيق", "مريح"), 1)))
        c2.addView(Deep.divider(ctx))
        c2.addView(Deep.row(ctx, "شكم الخط", "للنصوص الطويلة", Deep.segmented(ctx, listOf("عادي", "عريض"), 1)))
        c2.addView(Deep.divider(ctx))
        c2.addView(Deep.row(ctx, "محاذاة النص", "اتجاه القراءة", Deep.segmented(ctx, listOf("يمين", "وسط"), 1)))
        c2.addView(Deep.divider(ctx))
        c2.addView(Deep.row(ctx, "شكم العناوين", "منفصل عن شكم النص", Deep.segmented(ctx, listOf("عادي", "ثقيل"), 1)))
        c2.addView(Deep.divider(ctx))
        c2.addView(Deep.row(ctx, "حجم الأرقام", "الأرقام في الجداول", Deep.segmented(ctx, listOf("مطابق", "أكبر"), 0)))
        p.add(c2)

        val c3 = Deep.card(ctx)
        c3.addView(Deep.cardHeader(ctx, Ico.Kind.DOC, "معاينة", "نفس النص بالخط المختار"))
        val panel = innerPanel(ctx).apply { gravity = Gravity.CENTER; setPadding(Deep.dp(ctx, 12f), Deep.dp(ctx, 18f), Deep.dp(ctx, 12f), Deep.dp(ctx, 18f)) }
        panel.addView(Deep.tv(ctx, "نموذج نص للمعاينة", 17f, Deep.INK, bold = true, naskhFont = true).apply { gravity = Gravity.CENTER })
        panel.addView(Deep.tv(ctx, "أميري · حجم متوسط · تباعد مريح", 10f, Deep.MUTED).apply {
            gravity = Gravity.CENTER; setPadding(0, Deep.dp(ctx, 6f), 0, 0)
        })
        c3.addView(panel)
        p.add(c3)

        Deep.end(ctx, p, "يُطبّق التغيير على الشاشات التي تستخدم النص الطويل فقط")
        return p.root
    }
}

/** 64 — حزم الواجهة. */
object S64 {

    private val PACKS = listOf(
        "مائعة" to "كروت فاتحة بلا زخرفة",
        "ليلية" to "خلفية داكنة بالكامل",
        "كلاسيكية" to "كروت كريميّة بإطار رفيع",
        "مبسطة" to "بلا ظلال ولا تدرجات",
        "رملية" to "خلفية رملية وخط داكن"
    )

    private val DETAILS = listOf(
        "الألوان" to "11 لونًا في وضعين",
        "الزوايا" to "دائرية لكروت المحتوى",
        "الظل" to "خفيف · متوسط · قوي",
        "الإطارات" to "ذهبي رفيع حول الكروت",
        "الخط" to "أميري للنصوص وكايرو للواجهة",
        "الشريط السفلي" to "خمسة تابات ثابتة"
    )

    fun build(ctx: Context): View {
        val p = Deep.page(ctx, "حزم الواجهة", "اختيار شكل التطبيق", Blk3.date(ctx))

        val c1 = Deep.card(ctx)
        c1.addView(Deep.cardHeader(ctx, Ico.Kind.CUBE, "الحزمة الحالية", "مطبقة على كل الشاشات"))
        c1.addView(Deep.row(ctx, "الطبقة العميقة", "كروت كريميّة بإطار ذهبي وشارات داكنة", Deep.pill(ctx, "مختارة")))
        p.add(c1)

        val c2 = Deep.card(ctx)
        c2.addView(Deep.cardHeader(ctx, Ico.Kind.CUBE, "الحزم المتاحة", "5 حزم"))
        PACKS.forEachIndexed { i, pk ->
            if (i > 0) c2.addView(Deep.divider(ctx))
            c2.addView(Deep.row(ctx, pk.first, pk.second, Deep.pill(ctx, "متاحة")))
        }
        p.add(c2)

        val c3 = Deep.card(ctx)
        c3.addView(Deep.cardHeader(ctx, Ico.Kind.PENCIL, "تفاصيل الحزمة", "اللي بيتغيّر الحزمة"))
        DETAILS.forEachIndexed { i, d ->
            if (i > 0) c3.addView(Deep.divider(ctx))
            c3.addView(Deep.row(ctx, d.first, d.second, chevron = true))
        }
        p.add(c3)

        Deep.end(ctx, p, "الحزمة بتتطبق بعد إعادة فتح التطبيق")
        return p.root
    }
}
