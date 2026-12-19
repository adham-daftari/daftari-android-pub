package com.daftari.app.ui.blk3

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout

/** 77 — الاستواء. */
object S77 {

    private val DAY = listOf(
        "الشروق" to "6:42 صباحًا",
        "الظهر" to "11:49 صباحًا",
        "العصر" to "2:38 مساءً",
        "المغرب" to "4:56 مساءً",
        "العشاء" to "6:19 مساءً"
    )

    private fun sunBar(ctx: Context, label: String, value: String, fraction: Float): LinearLayout {
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(0, Deep.dp(ctx, 4f), 0, Deep.dp(ctx, 6f))
        }
        val line = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        line.addView(Deep.tv(ctx, label, 11f, Deep.INK, bold = true), LinearLayout.LayoutParams(0, -2, 1f))
        line.addView(Deep.tv(ctx, value, 10f, Deep.INK, bold = true))
        box.addView(line)
        box.addView(Deep.progress(ctx, fraction).apply {
            layoutParams = LinearLayout.LayoutParams(-1, Deep.dp(ctx, 5f)).apply { topMargin = Deep.dp(ctx, 6f) }
        })
        return box
    }

    fun build(ctx: Context): View {
        val p = Deep.page(ctx, "الاستواء", "الشمس في كبد السماء · اليوم", Blk3.date(ctx))

        val c1 = Deep.card(ctx)
        val head = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = Deep.dp(ctx, 8f) }
        }
        head.addView(Deep.tv(ctx, "وقت قصير قبل الزوال", 10f, Deep.MUTED), LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(Deep.pill(ctx, "الاستواء", Deep.PillStyle.GOLD))
        c1.addView(head)
        val timeRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            gravity = Gravity.CENTER_VERTICAL
        }
        timeRow.addView(Deep.tv(ctx, "11:49", 36f, Deep.BADGE, bold = true))
        timeRow.addView(Deep.tv(ctx, "ص", 14f, Deep.GOLD, bold = true).apply { setPaddingRelative(Deep.dp(ctx, 6f), 0, 0, Deep.dp(ctx, 10f)) })
        c1.addView(timeRow)
        c1.addView(Deep.tv(ctx, "باقي 42 دقيقة · الموقع: المعادي، القاهرة", 10f, Deep.MUTED).apply {
            setPadding(0, Deep.dp(ctx, 2f), 0, 0)
        })
        p.add(c1)

        val c2 = Deep.card(ctx)
        c2.addView(Deep.cardHeader(ctx, Ico.Kind.SUN, "أوقات النهار", "الوقت الحالي متعلّم"))
        DAY.forEachIndexed { i, d ->
            if (i > 0) c2.addView(Deep.divider(ctx))
            val current = d.first == "الظهر"
            c2.addView(DeepX.rowValue(ctx, d.first, d.second, current, if (current) Deep.BADGE else Deep.INK))
        }
        p.add(c2)

        val c3 = Deep.card(ctx)
        c3.addView(Deep.cardHeader(ctx, Ico.Kind.SUN, "مسار الشمس", "من الشروق للمغرب"))
        c3.addView(sunBar(ctx, "مضى من النهار", "4:25", 0.42f))
        c3.addView(sunBar(ctx, "باقي للغروب", "5:49", 0.58f))
        c3.addView(Deep.tv(ctx, "النهار كله · 10:14 · من 6:42 صباحًا إلى 4:56 مساءً", 10f, Deep.MUTED).apply {
            gravity = Gravity.LEFT
        })
        p.add(c3)

        val c4 = Deep.card(ctx)
        c4.addView(Deep.cardHeader(ctx, Ico.Kind.BELL, "التنبيه", "قبل الاستواء"))
        c4.addView(DeepX.rowValue(ctx, "تنبيه قبل الاستواء بـ10 دقائق", "مفعل"))
        c4.addView(Deep.divider(ctx))
        c4.addView(DeepX.rowValue(ctx, "صوت التنبيه", "نغمة 2"))
        p.add(c4)

        Deep.end(ctx, p, "الوقت بيتحدّث كل دقيقة · الأوقات محسوبة من موقعك")
        return p.root
    }
}

/** 78 — الصلاة الحاضرة. */
object S78 {

    private val PRAYERS = listOf(
        "الفجر" to "5:09 صباحًا",
        "الشروق" to "6:42 صباحًا",
        "الظهر" to "11:49 صباحًا",
        "العصر" to "2:38 مساءً",
        "المغرب" to "4:56 مساءً",
        "العشاء" to "6:19 مساءً"
    )

    fun build(ctx: Context): View {
        val p = Deep.page(ctx, "الصلاة الحاضرة", "الظهر · من 11:49 صباحًا لحد العصر", Blk3.date(ctx))

        val hero = Deep.card(ctx)
        val top = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            gravity = Gravity.CENTER_VERTICAL
        }
        val circle = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply { setColor(Deep.NAVY); cornerRadius = Deep.dp(ctx, 40f).toFloat() }
        }
        circle.addView(Deep.tv(ctx, "1:24", 18f, Deep.CARD, bold = true).apply { gravity = Gravity.CENTER })
        circle.addView(Deep.tv(ctx, "باقي للعصر", 8f, Deep.DIM).apply { gravity = Gravity.CENTER })
        val t = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        val pillRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            layoutParams = LinearLayout.LayoutParams(-1, -2)
        }
        pillRow.addView(Deep.tv(ctx, "", 1f, Deep.INK), LinearLayout.LayoutParams(0, 1, 1f))
        pillRow.addView(Deep.pill(ctx, "حاضرة", Deep.PillStyle.GOLD))
        t.addView(pillRow)
        t.addView(Deep.tv(ctx, "الظهر", 18f, Deep.INK, bold = true).apply { setPadding(0, Deep.dp(ctx, 4f), 0, 0) })
        val timeRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            gravity = Gravity.CENTER_VERTICAL
        }
        timeRow.addView(Deep.tv(ctx, "11:49", 26f, Deep.BADGE, bold = true))
        timeRow.addView(Deep.tv(ctx, "ص", 12f, Deep.GOLD, bold = true).apply { setPaddingRelative(Deep.dp(ctx, 4f), 0, 0, Deep.dp(ctx, 8f)) })
        t.addView(timeRow)
        top.addView(t)
        top.addView(circle, LinearLayout.LayoutParams(Deep.dp(ctx, 80f), Deep.dp(ctx, 80f)).apply { marginStart = Deep.dp(ctx, 10f) })
        hero.addView(top)
        val foot = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(0, Deep.dp(ctx, 10f), 0, 0)
        }
        foot.addView(Deep.tv(ctx, "الأذان 11:49 صباحًا", 9.5f, Deep.MUTED), LinearLayout.LayoutParams(0, -2, 1f))
        foot.addView(Deep.tv(ctx, "العصر 2:38 مساءً", 9.5f, Deep.MUTED))
        hero.addView(foot)
        hero.addView(Deep.progress(ctx, 0.35f).apply {
            layoutParams = LinearLayout.LayoutParams(-1, Deep.dp(ctx, 4f)).apply { topMargin = Deep.dp(ctx, 8f) }
        })
        p.add(hero)

        val c2 = Deep.card(ctx)
        c2.addView(Deep.cardHeader(ctx, Ico.Kind.PIN, "الجماعة", "أقرب مسجد · مسجد النور"))
        c2.addView(DeepX.rowValue(ctx, "الأذان", "11:49 صباحًا"))
        c2.addView(Deep.divider(ctx))
        c2.addView(DeepX.rowValue(ctx, "الإقامة", "12:04 مساءً", true, Deep.BADGE))
        c2.addView(Deep.divider(ctx))
        c2.addView(DeepX.rowValue(ctx, "المسافة", "0.4 كم"))
        p.add(c2)

        val c3 = Deep.card(ctx)
        c3.addView(Deep.cardHeader(ctx, Ico.Kind.CLOCK, "صلوات اليوم", "الوقت الحالي متعلّم"))
        PRAYERS.forEachIndexed { i, pr ->
            if (i > 0) c3.addView(Deep.divider(ctx))
            val current = pr.first == "الظهر"
            c3.addView(DeepX.rowValue(ctx, pr.first, pr.second, current, if (current) Deep.BADGE else Deep.INK))
        }
        p.add(c3)

        p.add(Deep.cta(ctx, "ذكّرني بالإقامة", Ico.Kind.BELL))
        return p.root
    }
}

/** 79 — الطباعة. */
object S79 {

    private fun pagePreview(ctx: Context): View = PagePreview(ctx)

    class PagePreview(ctx: Context) : View(ctx) {
        override fun onDraw(canvas: android.graphics.Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            p.color = 0xFFFFFFFF.toInt()
            val rr = Deep.dp(context, 8f).toFloat()
            canvas.drawRoundRect(android.graphics.RectF(0f, 0f, w, h), rr, rr, p)
            // ١٦ ديسمبر ٢٠٢٦: حد شعري — بند ١ «كل بطاقة لها حد أو ظل» (الصفحة دي بطاقة مرسومة بالكود).
            val bp = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                style = android.graphics.Paint.Style.STROKE
                strokeWidth = Deep.dp(context, 1f).toFloat()
                color = Deep.LINE
            }
            canvas.drawRoundRect(android.graphics.RectF(0.5f, 0.5f, w - 0.5f, h - 0.5f), rr, rr, bp)
            p.color = Deep.GOLD
            canvas.drawRoundRect(android.graphics.RectF(w * 0.14f, h * 0.12f, w * 0.86f, h * 0.17f), 3f, 3f, p)
            p.color = Deep.LINE
            var y = h * 0.24f
            while (y < h * 0.86f) {
                val right = if (((y * 10).toInt() / 3) % 3 == 0) 0.80f else 0.88f
                canvas.drawRoundRect(android.graphics.RectF(w * 0.10f, y, w * right, y + h * 0.035f), 3f, 3f, p)
                y += h * 0.075f
            }
        }
    }

    fun build(ctx: Context): View {
        val p = Deep.page(ctx, "الطباعة", "إعدادات الورق والتنسيق", Blk3.date(ctx))

        val c1 = Deep.card(ctx)
        c1.addView(Deep.cardHeader(ctx, Ico.Kind.PRINTER, "الورق", "مقاس الصفحة والهوامش", titleGold = true))
        c1.addView(Deep.row(ctx, "مقاس الورق", "148×210 · A5 مم", Deep.segmented(ctx, listOf("A4", "A5"), 1)))
        c1.addView(Deep.divider(ctx))
        c1.addView(Deep.row(ctx, "الهوامش", "عادي", Deep.segmented(ctx, listOf("ضيق", "عادي", "واسع"), 1)))
        c1.addView(Deep.divider(ctx))
        c1.addView(Deep.row(ctx, "حجم الخط", "18 نقطة", Deep.segmented(ctx, listOf("16", "18", "22"), 1)))
        c1.addView(Deep.divider(ctx))
        c1.addView(Deep.row(ctx, "الترقيم", "رقم الصفحة تحت", Deep.toggle(ctx, true)))
        p.add(c1)

        val c2 = Deep.card(ctx)
        c2.addView(Deep.cardHeader(ctx, Ico.Kind.DOC, "معاينة", "شكل الصفحة قبل الطباعة", titleGold = true))
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        for (i in 0 until 2) {
            row.addView(pagePreview(ctx), LinearLayout.LayoutParams(0, Deep.dp(ctx, 74f), 1f).apply { if (i > 0) marginEnd = Deep.dp(ctx, 8f) })
        }
        c2.addView(row)
        p.add(c2)

        val c3 = Deep.card(ctx)
        c3.addView(Deep.cardHeader(ctx, Ico.Kind.PLUS, "إضافات", "خيارات الطباعة", titleGold = true))
        c3.addView(Deep.row(ctx, "عدد النسخ", "نسخة واحدة", Deep.segmented(ctx, listOf("1", "2", "3"), 0)))
        c3.addView(Deep.divider(ctx))
        c3.addView(Deep.row(ctx, "حفظ نسخة PDF", "في مجلد التنزيلات", Deep.toggle(ctx, true)))
        c3.addView(Deep.divider(ctx))
        c3.addView(Deep.row(ctx, "علامة مائية", "اسم السورة أسفل الصفحة", Deep.toggle(ctx, false)))
        p.add(c3)

        p.add(Deep.cta(ctx, "طباعة 2 صفحة", Ico.Kind.PRINTER))
        return p.root
    }
}
