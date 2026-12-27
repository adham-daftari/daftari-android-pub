package com.daftari.app.ui.blk3

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout

/** 69 — أهدافي. */
object S69 {

    private class Goal(
        val icon: Ico.Kind,
        val title: String,
        val sub: String,
        val percent: String,
        val fraction: Float,
        val week: String,
        val done: String,
        val complete: Boolean
    )

    private val GOALS = listOf(
        Goal(Ico.Kind.BOOK, "ختم القرآن في 3 أشهر", "من 18 جزءًا · ينتهي 12 مارس", "60%", 0.60f, "هذا الأسبوع 3 أجزاء", "منجز 12 جزءًا", false),
        Goal(Ico.Kind.TARGET, "حفظ سورة البقرة", "من 120 آية · ينتهي 30 أبريل", "42%", 0.42f, "هذا الأسبوع 9 آيات", "منجز 166 آية", false),
        Goal(Ico.Kind.MOON, "أذكار الصباح والمساء", "من 21 يومًا · ينتهي 22 ديسمبر", "70%", 0.70f, "هذا الأسبوع 7 أيام", "منجز 9 أيام", false),
        Goal(Ico.Kind.CHECK, "صيام الاثنين والخميس", "من 8 أسابيع · اكتمل 30 نوفمبر", "", 1f, "", "", true),
        Goal(Ico.Kind.CHECK, "صفحة تفسير كل يوم", "من 30 يومًا · اكتمل 5 ديسمبر", "", 1f, "", "", true)
    )

    private fun goalCard(ctx: Context, g: Goal): LinearLayout {
        val card = Deep.card(ctx)
        val head = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            gravity = Gravity.CENTER_VERTICAL
        }
        val texts = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        texts.addView(Deep.tv(ctx, g.title, 15f, Deep.INK, bold = true))
        texts.addView(Deep.tv(ctx, g.sub, 10f, Deep.MUTED).apply { setPadding(0, Deep.dp(ctx, 2f), 0, 0) })
        head.addView(Deep.badge(ctx, g.icon), LinearLayout.LayoutParams(Deep.dp(ctx, 40f), Deep.dp(ctx, 40f)).apply {
            marginStart = Deep.dp(ctx, 10f)
        })
        if (g.complete) {
            head.addView(Deep.pill(ctx, "مكتمل", Deep.PillStyle.NAVY), LinearLayout.LayoutParams(-2, -2).apply { marginStart = Deep.dp(ctx, 8f) })
        }
        head.addView(texts)
        if (!g.complete) {
            head.addView(Deep.tv(ctx, g.percent, 18f, Deep.INK, bold = true).apply { gravity = Gravity.CENTER })
        }
        card.addView(head)
        card.addView(Deep.progress(ctx, g.fraction).apply {
            layoutParams = LinearLayout.LayoutParams(-1, Deep.dp(ctx, 5f)).apply { topMargin = Deep.dp(ctx, 12f) }
        })
        if (!g.complete) {
            val foot = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                setPadding(0, Deep.dp(ctx, 8f), 0, 0)
            }
            foot.addView(Deep.tv(ctx, g.week, 10f, Deep.MUTED, bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            foot.addView(Deep.tv(ctx, g.done, 10f, Deep.MUTED))
            card.addView(foot)
        }
        return card
    }

    fun build(ctx: Context): View {
        val p = Deep.page(ctx, "أهدافي", "متابعة الأهداف", Blk3.date(ctx))
        p.add(DeepX.segWide(ctx, listOf("الكل", "نشطة", "مكتملة"), 0))
        for (g in GOALS) p.add(goalCard(ctx, g))
        p.add(DeepX.dashedBtn(ctx, "هدف جديد"))
        Deep.end(ctx, p, "الأهداف بتتحسب تلقائيًا من وردك اليومي وبتتحفظ محليًا على جهازك")
        return p.root
    }
}

/** 70 — أسبوعي الإيماني. */
object S70 {

    private val LETTERS = listOf("س", "ح", "ن", "ث", "ر", "خ", "ج")
    private val DAYS = listOf("12", "13", "14", "15", "16", "17", "18")

    fun build(ctx: Context): View {
        val p = Deep.page(ctx, "أسبوعي الإيماني", "السبت 12 إلى الجمعة 18 ديسمبر", Blk3.date(ctx))

        val c1 = Deep.card(ctx)
        c1.addView(Deep.cardHeader(ctx, null, "الأسبوع", "آخر 7 أيام"))
        val strip = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(0, Deep.dp(ctx, 6f), 0, Deep.dp(ctx, 2f))
        }
        for (i in LETTERS.indices) {
            val cell = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            }
            cell.addView(Deep.tv(ctx, LETTERS[i], 10f, Deep.MUTED).apply { gravity = Gravity.CENTER })
            cell.addView(Deep.tv(ctx, DAYS[i], 13f, Deep.INK, bold = true).apply {
                gravity = Gravity.CENTER; setPadding(0, Deep.dp(ctx, 4f), 0, 0)
            })
            strip.addView(cell)
        }
        c1.addView(strip)
        p.add(c1)

        val c2 = Deep.card(ctx)
        c2.addView(Deep.cardHeader(ctx, null, "خلاص الأسبوع", "النوم اليومية"))
        c2.addView(DeepX.emptyBox(ctx, "مفيش نشاط مسجّل لسه", "النشاط بيظهر هنا لما يبقى فيه سجل", null, 250f))
        p.add(c2)

        Deep.end(ctx, p, "بداية الأسبوع بتتظبط من إعدادات التقويم")
        return p.root
    }
}

/** 71 — أيام الصيام. */
object S71 {

    private class Day(val name: String, val sub: String, val num: String, val pill: String)

    /**
     * ١٥ ديسمبر ٢٠٢٦: القايمة كانت **تقويم ثابت مكتوب بالإيد** — سبعة أيام وتلات أرقام
     * («٣ أيام صيام» · «تطوّع: يومان» · «قضاء: ١») بتتعرض لأي مستخدم مهما كان اللي سجّله.
     * بقت بتتحسب من `FastLog` — **مصدر واحد** (`fastlog`) بيقراه رمضان وسجل الصيام
     * والتقرير الأسبوعي. ومفيش نوع (تطوّع/قضاء) بنخترعه: المخزن فيه التاريخ بس.
     */
    private fun monthDays(ctx: Context): List<Day> {
        val today = java.time.LocalDate.now()
        val fasted = com.daftari.app.data.FastLog.days(ctx)
        val out = ArrayList<Day>()
        for (day in 1..today.lengthOfMonth()) {
            val d = today.withDayOfMonth(day)
            if (d.isAfter(today)) continue
            val key = d.toString()
            val isFasted = fasted.contains(key)
            val sub = com.daftari.app.U.digits(d.dayOfMonth.toString()) + " " + com.daftari.app.U.gregorian(d, false).substringAfter(' ')
            out.add(Day(com.daftari.app.U.weekdayShort(d), if (d == today) sub + " · اليوم" else sub,  com.daftari.app.U.digits(d.dayOfMonth.toString()), if (isFasted) "صيام" else "فطر"))
        }
        return out.reversed()
    }

    private fun dayRow(ctx: Context, d: Day): LinearLayout {
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(Deep.dp(ctx, 6f), Deep.dp(ctx, 4f), Deep.dp(ctx, 6f), Deep.dp(ctx, 4f))
        }
        val texts = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        texts.addView(Deep.tv(ctx, d.name, 13f, Deep.INK, bold = true))
        texts.addView(Deep.tv(ctx, d.sub, 10f, Deep.MUTED).apply { setPadding(0, Deep.dp(ctx, 1f), 0, 0) })
        row.addView(texts)
        row.addView(DeepX.numBox(ctx, d.num), LinearLayout.LayoutParams(Deep.dp(ctx, 34f), Deep.dp(ctx, 34f)).apply {
            marginStart = Deep.dp(ctx, 10f)
        })
        row.addView(Deep.pill(ctx, d.pill), LinearLayout.LayoutParams(-2, -2).apply { marginStart = Deep.dp(ctx, 10f) })
        return row
    }

    fun build(ctx: Context): View {
        val days = monthDays(ctx)
        val fastedThisMonth = days.count { it.pill == "صيام" }
        val allFasted = com.daftari.app.data.FastLog.days(ctx).size
        val monthName = com.daftari.app.U.gregorian(java.time.LocalDate.now(), false).substringAfter(' ')
        val p = Deep.page(ctx, "أيام الصيام",
            monthName + " · " + com.daftari.app.ArCount.count(fastedThisMonth.toLong(), "يوم صيام واحد", "يومان صيام", "أيام صيام", "يوم صيام"),
            Blk3.date(ctx))
        p.add(Deep.stats(ctx, listOf(
            Triple("صام هذا الشهر", com.daftari.app.U.digits(fastedThisMonth.toString()), "يومًا"),
            Triple("فطر", com.daftari.app.U.digits((days.size - fastedThisMonth).toString()), "يومًا"),
            Triple("إجمالي المسجّل", com.daftari.app.U.digits(allFasted.toString()), "يومًا")
        )))
        p.add(DeepX.segWide(ctx, listOf("الكل", "صيام", "فطر"), 0))

        val c1 = Deep.card(ctx)
        c1.addView(Deep.cardHeader(ctx, Ico.Kind.MOON, "سجل الشهر",
            if (days.isEmpty()) "مفيش أيام بعد" else "من بياناتك المسجّلة"))
        if (days.isEmpty()) {
            c1.addView(Deep.tv(ctx, "مفيش أيام في الشهر ده لحد النهارده.", 12f, Deep.MUTED))
        } else {
            days.forEachIndexed { i, d ->
                if (i > 0) c1.addView(Deep.divider(ctx))
                c1.addView(dayRow(ctx, d))
            }
        }
        p.add(c1)

        val c2 = Deep.card(ctx)
        c2.addView(Deep.cardHeader(ctx, Ico.Kind.SUN, "الأيام البيض", "13 · 14 · 15 من كل شهر هجري"))
        // ٢٠ ديسمبر ٢٠٢٦ — استثناء لازم يتعرض: ١٣ ذي الحجة من أيام التشريق وصيامها محرّم،
        // فمينفعش السطر فوق يفضل بلا استثناء.
        c2.addView(Deep.row(ctx, "في ذي الحجة", "14 و15 فقط · 13 منه من أيام التشريق، صيامها محرّم", null))
        val boxes = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        for (i in 0 until 3) {
            val b = DeepX.numBox(ctx, com.daftari.app.U.digits(listOf("13", "14", "15")[i]))
            b.layoutParams = LinearLayout.LayoutParams(0, Deep.dp(ctx, 40f), 1f).apply { if (i > 0) marginEnd = Deep.dp(ctx, 8f) }
            boxes.addView(b)
        }
        c2.addView(boxes)
        c2.addView(Deep.divider(ctx).apply { setPadding(0, Deep.dp(ctx, 8f), 0, 0) })
        c2.addView(Deep.row(ctx, "تنبيه قبل اليوم بصيام", "", Deep.toggle(ctx, false)))
        p.add(c2)

        val c3 = Deep.card(ctx)
        val h = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = Deep.dp(ctx, 10f) }
        }
        h.addView(Deep.tv(ctx, "تخريج الحديث", 14f, Deep.INK, bold = true), LinearLayout.LayoutParams(0, -2, 1f))
        h.addView(Deep.pill(ctx, "النسائي 2422", Deep.PillStyle.CREAM))
        c3.addView(h)
        val grade = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = GradientDrawable().apply { setColor(0xFFF3E7C2.toInt()); cornerRadius = Deep.dp(ctx, 10f).toFloat() }
            setPadding(Deep.dp(ctx, 12f), Deep.dp(ctx, 8f), Deep.dp(ctx, 12f), Deep.dp(ctx, 8f))
        }
        grade.addView(Deep.tv(ctx, "الدرجة", 9f, Deep.MUTED))
        grade.addView(Deep.tv(ctx, "حسن — قال الترمذي: حسن", 12f, Deep.INK, bold = true).apply { setPadding(0, Deep.dp(ctx, 2f), 0, 0) })
        c3.addView(grade)
        c3.addView(Deep.tv(ctx,
            "أَمَرَنَا رَسُولُ اللهِ ﷺ أَنْ نَصُومَ مِنَ الشَّهْرِ ثَلَاثَةَ أَيَّامٍ الْبِيضِ: ثَلَاثَ عَشْرَةَ، وَأَرْبَعَ عَشْرَةَ، وَخَمْسَ عَشْرَةَ.",
            15f, Deep.INK, naskhFont = true
        ).apply { setPadding(0, Deep.dp(ctx, 10f), 0, Deep.dp(ctx, 6f)) })
        c3.addView(Deep.tv(ctx, "النسائي · 2422 · الترمذي 761", 9f, Deep.MUTED))
        c3.addView(Deep.tv(ctx,
            "النسائي 2422 أول حديث في باب «ذكر الاختلاف على موسى بن طلحة» — الباب 84 من كتاب الصيام، وفيه ثلاث روايات للخبر بطرق مختلفة.",
            9f, Deep.MUTED
        ).apply { setPadding(0, Deep.dp(ctx, 6f), 0, 0) })
        p.add(c3)

        return p.root
    }
}

/** 72 — أقرب المساجد. */
object S72 {

    private val MOSQUES = listOf(
        Triple("جامع الرحمة", "شارع 77 · المعادي", "0.9"),
        Triple("مسجد الفتح", "عرب المعادي", "1.2"),
        Triple("مسجد التقوى", "زهراء المعادي", "1.6"),
        Triple("جامع الإيمان", "المعادي الجديدة", "2.1"),
        Triple("جامع الأنصار", "كورنيش النيل · دار السلام", "2.8"),
        Triple("مسجد الهدى", "دار السلام", "3.0"),
        Triple("جامع الصفا", "المعادي · شارع 105", "3.4")
    )

    fun build(ctx: Context): View {
        val p = Deep.page(ctx, "أقرب المساجد", "بحث في نطاق 2 كم و5 كم", Blk3.date(ctx))

        val c1 = Deep.card(ctx)
        c1.addView(Deep.row(ctx, "موقعك الحالي", "المعادي، القاهرة · دقة 12 م",
            Deep.pill(ctx, "تحديث", Deep.PillStyle.NAVY), chevronLeft = false).apply {
            // الأيقونة على اليمين زي باقي الكروت
        })
        p.add(c1)
        p.add(DeepX.segWide(ctx, listOf("الكل", "أقل من 1 كم", "به إقامة"), 0))

        // أقرب مسجد
        val near = Deep.card(ctx)
        val top = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            gravity = Gravity.CENTER_VERTICAL
        }
        val left = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(Deep.dp(ctx, 80f), Deep.dp(ctx, 80f))
            background = GradientDrawable().apply { setColor(Deep.NAVY); cornerRadius = Deep.dp(ctx, 40f).toFloat() }
        }
        left.addView(Deep.tv(ctx, "0.4", 20f, Deep.CARD, bold = true).apply { gravity = Gravity.CENTER })
        left.addView(Deep.tv(ctx, "كم", 9f, Deep.DIM).apply { gravity = Gravity.CENTER })
        val texts = LinearLayout(ctx).apply {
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
        pillRow.addView(Deep.pill(ctx, "الأقرب"))
        texts.addView(pillRow)
        texts.addView(Deep.tv(ctx, "مسجد النور", 18f, Deep.INK, bold = true).apply { setPadding(0, Deep.dp(ctx, 6f), 0, 0) })
        texts.addView(Deep.tv(ctx, "5 دقائق مشي", 10f, Deep.MUTED).apply { setPadding(0, Deep.dp(ctx, 2f), 0, 0) })
        val nav = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply { setColor(Deep.BADGE); cornerRadius = Deep.dp(ctx, 10f).toFloat() }
            setPadding(Deep.dp(ctx, 12f), Deep.dp(ctx, 6f), Deep.dp(ctx, 12f), Deep.dp(ctx, 6f))
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply { topMargin = Deep.dp(ctx, 10f) }
        }
        nav.addView(Deep.tv(ctx, "الاتجاهات", 10f, Deep.CARD, bold = true))
        nav.addView(Ico.view(ctx, Ico.Kind.NAVIGATE, 12f, Deep.CARD), LinearLayout.LayoutParams(Deep.dp(ctx, 12f), Deep.dp(ctx, 12f)).apply {
            marginEnd = Deep.dp(ctx, 4f)
        })
        texts.addView(nav, LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.START })
        top.addView(texts)
        top.addView(left, LinearLayout.LayoutParams(Deep.dp(ctx, 80f), Deep.dp(ctx, 80f)).apply { marginStart = Deep.dp(ctx, 12f) })
        near.addView(top)
        p.add(near)

        for (m in MOSQUES) {
            val card = Deep.card(ctx).apply { setPadding(Deep.dp(ctx, 12f), Deep.dp(ctx, 10f), Deep.dp(ctx, 12f), Deep.dp(ctx, 10f)) }
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                gravity = Gravity.CENTER_VERTICAL
            }
            val t = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            }
            t.addView(Deep.tv(ctx, m.first, 14f, Deep.INK, bold = true))
            t.addView(Deep.tv(ctx, m.second, 10f, Deep.MUTED).apply { setPadding(0, Deep.dp(ctx, 1f), 0, 0) })
            row.addView(t)
            row.addView(Deep.badge(ctx, Ico.Kind.PIN), LinearLayout.LayoutParams(Deep.dp(ctx, 36f), Deep.dp(ctx, 36f)).apply {
                marginStart = Deep.dp(ctx, 8f)
            })
            row.addView(DeepX.numBox(ctx, m.third, "كم"), LinearLayout.LayoutParams(Deep.dp(ctx, 40f), Deep.dp(ctx, 38f)).apply {
                marginStart = Deep.dp(ctx, 8f)
            })
            card.addView(row)
            p.add(card)
        }

        Deep.end(ctx, p, "المسافات على خط مستقيم · الاتجاه من بوصلة الجهاز")
        return p.root
    }
}
