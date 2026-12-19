package com.daftari.app.ui.design

import com.daftari.app.ui.design.AppColors
import com.daftari.app.R
import android.content.Context
import android.content.ContextWrapper
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.daftari.app.tools.ToolScreen

/**
 * معرض المكوّنات (v8 — خطوة 1): يعرض رموز التصميم وكل مكوّن بحالاته.
 */
class GalleryScreen : ToolScreen() {
    override val screenTitle = "معرض المكوّنات"

    private fun dp(ctx: Context, v: Int) = Tokens.dp(ctx, v)
    private fun arNum(n: Int) = n.toString().map { c -> if (c in '0'..'9') "0123456789"[c - '0'] else c }.joinToString("")

    private fun swatch(ctx: Context, color: Int, label: String, dark: Boolean = false): View {
        val ll = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(dp(ctx, 4), dp(ctx, 6), dp(ctx, 4), dp(ctx, 6)) }
        ll.addView(View(ctx).apply {
            background = GradientDrawable().apply { setColor(color); cornerRadius = dp(ctx, 12).toFloat(); setStroke(dp(ctx, 1), Tokens.greys[3]) }
            layoutParams = LinearLayout.LayoutParams(-1, dp(ctx, 44))
        })
        ll.addView(TextView(ctx).apply {
            text = label; textSize = 10f; gravity = Gravity.CENTER
            setTextColor(if (dark) Tokens.greys[7] else Tokens.greys[6])
            setPadding(0, dp(ctx, 4), 0, 0)
        })
        return ll
    }

    private fun row(ctx: Context, views: List<View>): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(ctx, 4) }
        views.forEach { v -> v.layoutParams = LinearLayout.LayoutParams(0, -2, 1f); addView(v) }
    }

    /** الـContext هنا ملفوف بحزمة الثيم، فبنطلّع الـActivity الحقيقي عشان نقدر نعيد بناءه. */
    private fun activityOf(c: Context): android.app.Activity? {
        var x: Context? = c
        while (x is ContextWrapper) {
            if (x is android.app.Activity) return x
            x = x.baseContext
        }
        return x as? android.app.Activity
    }

    private fun section(ctx: Context, title: String, sub: String = ""): LinearLayout {
        val c = Ui.card(ctx)
        c.addView(Ui.heading(ctx, title))
        if (sub.isNotEmpty()) c.addView(Ui.muted(ctx, sub))
        return c
    }

    override fun render(ctx: Context, col: LinearLayout) {
        Tokens.load(ctx)
        col.addView(Ui.muted(ctx, "شاشة مرجعية داخل التطبيق: كل لون وكل مكوّن هنا هو نفسه المستخدم في الشاشات."))

        val colors = section(ctx, "الألوان", "اضغط على أي سمة لتطبيقها فورًا. القيم أدناه تتغير مع السمة المختارة.")
        colors.addView(row(ctx, listOf(
            swatch(ctx, Tokens.primary, "أساسي"),
            swatch(ctx, Tokens.primaryDark, "أغمق"),
            swatch(ctx, Tokens.primarySoft, "أفتح"),
            swatch(ctx, Tokens.accent, "إبراز"),
            swatch(ctx, Tokens.accentSoft, "إبراز فاتح"))))
        colors.addView(Ui.muted(ctx, "الثيم الحالي: " + Packs.nameOf(ctx, ThemeStore(ctx).themeId) + " — من اثنتي عشرة سمة، ولكل سمة نسخة ليلية."))
        var themeRow: LinearLayout? = null
        Packs.themes.forEachIndexed { i, pk ->
            if (i % 3 == 0) {
                themeRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; layoutParams = LinearLayout.LayoutParams(-1, -2) }
                colors.addView(themeRow)
            }
            val on = pk.id == ThemeStore(ctx).themeId
            themeRow?.addView(TextView(ctx).apply {
                text = pk.name; textSize = 12f; gravity = Gravity.CENTER; isClickable = true
                contentDescription = "تطبيق سمة " + pk.name
                setTextColor(ScopedPalette.CREAM)
                background = GradientDrawable().apply {
                    setColor(if (on) ScopedPalette.EMERALD else ScopedPalette.NAVY)
                    cornerRadius = dp(ctx, 999).toFloat()
                    setStroke(dp(ctx, if (on) 3 else 1), ScopedPalette.GOLD)
                }
                setPadding(dp(ctx, 10), dp(ctx, 8), dp(ctx, 10), dp(ctx, 8))
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(ctx, 4); rightMargin = dp(ctx, 4); topMargin = dp(ctx, 6) }
                setOnClickListener {
                    ThemeStore(ctx).themeId = pk.id
                    activityOf(ctx)?.recreate()
                }
            })
        }
        colors.addView(Ui.muted(ctx, "الرمادي الدافئ (9 درجات):"))
        colors.addView(row(ctx, (0 until 5).map { swatch(ctx, Tokens.greys[it], "درجة " + arNum(it)) }))
        colors.addView(row(ctx, (5 until 9).map { swatch(ctx, Tokens.greys[it], "درجة " + arNum(it), true) }))
        colors.addView(row(ctx, listOf(
            swatch(ctx, Tokens.success, "نجاح"),
            swatch(ctx, Tokens.warning, "تنبيه"),
            swatch(ctx, Tokens.error, "خطأ"))))
        col.addView(colors)

        val type = section(ctx, "السلّم الطباعي", "ثماني درجات. الواجهة Cairo والقرآن Amiri، الاتنين بترخيص OFL.")
        val names = listOf("12 تلميح", "13 ثانوي", "14 نص", "16 نص بارز", "18 عنوان فرعي", "22 عنوان", "28 عنوان كبير", "34 العدّاد")
        for (i in 0 until 8) type.addView(TextView(ctx).apply {
            text = names[i]; textSize = Tokens.typeScale[i]; setTextColor(Tokens.greys[8])
            setPadding(0, dp(ctx, 2), 0, dp(ctx, 2))
            if (i >= 5) try { typeface = ctx.resources.getFont(com.daftari.app.R.font.cairo_bold) } catch (e: Throwable) {}
        })
        col.addView(type)

        val elev = section(ctx, "العمق (خمس درجات)", "ظل قريب وظل بعيد وحواف رفيعة.")
        for (level in 0..4) elev.addView(TextView(ctx).apply {
            text = "درجة " + com.daftari.app.U.digits("$level")
            textSize = 13f; setTextColor(ScopedPalette.NAVY); gravity = Gravity.CENTER
            setPadding(dp(ctx, 12), dp(ctx, 10), dp(ctx, 12), dp(ctx, 10))
            background = GradientDrawable().apply { setColor(ScopedPalette.CREAM); cornerRadius = dp(ctx, 14).toFloat(); setStroke(dp(ctx, 1), ScopedPalette.GOLD) }
            elevation = dp(ctx, Tokens.elevationDp[level]).toFloat()
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(ctx, 8) }
        })
        col.addView(elev)

        val btn = section(ctx, "الأزرار", "أربع حالات: عادي، مضغوط، معطّل، وتحميل. أقل هدف لمس مريح.")
        fun b(label: String, fill: Int, textColor: Int, stroke: Int) = TextView(ctx).apply {
            text = label; textSize = 15f; gravity = Gravity.CENTER; setTextColor(textColor)
            background = GradientDrawable().apply { setColor(fill); cornerRadius = dp(ctx, 22).toFloat(); setStroke(dp(ctx, 1), stroke) }
            setPadding(dp(ctx, 18), dp(ctx, 13), dp(ctx, 18), dp(ctx, 13))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(ctx, 8) }
        }
        btn.addView(b("زر أساسي", ScopedPalette.EMERALD, ScopedPalette.CREAM, ScopedPalette.GOLD))
        btn.addView(b("زر مضغوط", ScopedPalette.NAVY, ScopedPalette.CREAM, ScopedPalette.GOLD))
        btn.addView(b("زر إبراز", ScopedPalette.NAVY, ScopedPalette.CREAM, ScopedPalette.GOLD))
        btn.addView(b("زر معطّل", ScopedPalette.CREAM, ScopedPalette.EMERALD, ScopedPalette.GOLD))
        btn.addView(b("جارٍ التنفيذ…", ScopedPalette.EMERALD, ScopedPalette.CREAM, ScopedPalette.GOLD))
        col.addView(btn)

        val chips = section(ctx, "الشرائح والحقول")
        val chipRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; layoutParams = LinearLayout.LayoutParams(-1, -2) }
        listOf("الكل" to true, "المواقيت" to false, "الأذكار" to false).forEach { (t, on) ->
            chipRow.addView(TextView(ctx).apply {
                text = t; textSize = 13f; gravity = Gravity.CENTER
                setTextColor(if (on) ScopedPalette.CREAM else ScopedPalette.NAVY)
                background = GradientDrawable().apply { setColor(if (on) ScopedPalette.EMERALD else ScopedPalette.CREAM); cornerRadius = dp(ctx, 999).toFloat(); setStroke(dp(ctx, 1), ScopedPalette.GOLD) }
                setPadding(dp(ctx, 14), dp(ctx, 8), dp(ctx, 14), dp(ctx, 8))
                layoutParams = LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(ctx, 6) }
            })
        }
        chips.addView(chipRow)
        chips.addView(TextView(ctx).apply {
            text = "حقل إدخال"; textSize = 14f; setTextColor(ScopedPalette.EMERALD)
            setPadding(dp(ctx, 12), dp(ctx, 12), dp(ctx, 12), dp(ctx, 12))
            background = GradientDrawable().apply { setColor(ScopedPalette.CREAM); cornerRadius = dp(ctx, 14).toFloat(); setStroke(dp(ctx, 1), ScopedPalette.GOLD) }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(ctx, 10) }
        })
        col.addView(chips)

        val states = section(ctx, "الحالات: فارغة، خطأ، تحميل")
        states.addView(Ui.muted(ctx, "فارغة: «لا يوجد شيء هنا بعد» مع زر إجراء واحد."))
        states.addView(Ui.muted(ctx, "خطأ: «حصلت مشكلة» مع زر إعادة المحاولة، بلا تفاصيل تقنية."))
        for (w in listOf(1f, 0.75f, 0.9f)) states.addView(View(ctx).apply {
            background = GradientDrawable().apply { setColor(Tokens.greys[2]); cornerRadius = dp(ctx, 6).toFloat() }
            layoutParams = LinearLayout.LayoutParams(0, dp(ctx, 12)).apply { topMargin = dp(ctx, 8); weight = w }
        })
        states.addView(Ui.muted(ctx, "تحميل: هيكل عظمي بلا وميض، بنفس مقاسات المحتوى النهائي."))
        col.addView(states)

        val icons = section(ctx, "أيقونات الأبواب الثمانية", "عائلة خطية واحدة بسماكة موحّدة داخل إطار النجمة الثمانية، بلا تجسيد لذوات الأرواح.")
        var pair: LinearLayout? = null
        DoorIcons.ids.forEachIndexed { i, id ->
            if (i % 2 == 0) { pair = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; layoutParams = LinearLayout.LayoutParams(-1, -2) }; icons.addView(pair) }
            val t = DoorIcons.tile(ctx, id, Tokens.primary)
            t.layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            pair?.addView(t)
        }
        col.addView(icons)

        val night = section(ctx, "الوضع الليلي (ملف رموز منفصل)", "نفس أسماء الرموز بقيم أغمق.")
        Tokens.loadNight(ctx)
        val labels = mapOf("background" to "خلفية", "surface" to "سطح", "surfaceHigh" to "سطح أعلى",
            "primary" to "أساسي", "primaryDark" to "أغمق", "primarySoft" to "أفتح", "accent" to "إبراز",
            "accentSoft" to "إبراز فاتح", "text" to "نص", "textMuted" to "نص ثانوي", "line" to "خط")
        val nightSw = Tokens.nightSwatches
        if (nightSw.isEmpty()) night.addView(Ui.muted(ctx, "ملف الرموز الليلي غير موجود، والتطبيق يعمل بقيمه الافتراضية."))
        else {
            var i = 0
            while (i < nightSw.size) {
                val chunk = nightSw.drop(i).take(4)
                night.addView(row(ctx, chunk.map { (k, v) -> swatch(ctx, v, labels[k] ?: k, true) }))
                i += 4
            }
        }
        col.addView(night)

        val space = section(ctx, "الشبكة والمسافات", "شبكة 8.")
        space.addView(Ui.body(ctx, Tokens.space.joinToString(" · "), 14f))
        col.addView(space)

        col.addView(Ui.muted(ctx, "أُنجز: الألوان والسلّم الطباعي والعمق والأزرار والشرائح والحالات، وأيقونات الأبواب الثمانية، ولوحة الوضع الليلي من ملف رموز منفصل. وتبقّى: الحركة والانتقالات، وشريط التنقل الجديد وشبكة الأبواب، والبحث العام."))
    }
}
