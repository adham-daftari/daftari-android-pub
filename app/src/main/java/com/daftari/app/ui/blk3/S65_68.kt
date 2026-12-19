package com.daftari.app.ui.blk3

import com.daftari.app.ui.design.ScopedPalette

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout

/** 65 — المعرض. */
object S65 {

    private val ALBUMS = listOf(
        "أذكار الصباح والمساء" to "5 صور",
        "المساجد" to "4 صور",
        "مقتنيات" to "صورتان",
        "أدعية مختارة" to "صورة واحدة"
    )

    private val TILES = listOf(
        0 to (ScopedPalette.NAVY to ScopedPalette.NAVY),
        1 to (ScopedPalette.EMERALD to ScopedPalette.EMERALD),
        2 to (ScopedPalette.NAVY to ScopedPalette.NAVY),
        3 to (ScopedPalette.EMERALD to ScopedPalette.EMERALD),
        4 to (ScopedPalette.NAVY to ScopedPalette.NAVY),
        5 to (ScopedPalette.NAVY to ScopedPalette.NAVY)
    )

    fun build(ctx: Context): View {
        val p = Deep.page(ctx, "المعرض", "صور محفوظة في التطبيق", Blk3.date(ctx))

        val c1 = Deep.card(ctx)
        c1.addView(Deep.cardHeader(ctx, Ico.Kind.IMAGE, "الصور", "6 من 12 صورة"))
        val cells = TILES.map { (motif, colors) ->
            DeepX.artTile(ctx, motif, colors.first, colors.second).apply {
                layoutParams = LinearLayout.LayoutParams(-1, Deep.dp(ctx, 74f))
            }
        }
        c1.addView(gridRows(ctx, cells, 2, 8f))
        p.add(c1)

        val c2 = Deep.card(ctx)
        c2.addView(Deep.cardHeader(ctx, Ico.Kind.IMAGE, "الألبومات", "4 ألبومات"))
        ALBUMS.forEachIndexed { i, a ->
            if (i > 0) c2.addView(Deep.divider(ctx))
            c2.addView(Deep.row(ctx, a.first, a.second, chevron = true))
        }
        p.add(c2)

        Deep.end(ctx, p, "الصور بتتخزن على الجهاز ومش بتترفع لأي مكان")
        return p.root
    }
}

/** 66 — الرسوم. */
object S66 {

    fun build(ctx: Context): View {
        val p = Deep.page(ctx, "الرسوم", "رسوم بيانية محفوظة", Blk3.date(ctx))

        val c1 = Deep.card(ctx)
        c1.addView(Deep.cardHeader(ctx, Ico.Kind.CHART, "الرسوم", "4 رسوم محفوظة"))
        val cells = (0..3).map { k ->
            DeepX.chartTile(ctx, k).apply { layoutParams = LinearLayout.LayoutParams(-1, Deep.dp(ctx, 74f)) }
        }
        c1.addView(gridRows(ctx, cells, 2, 8f))
        p.add(c1)

        val c2 = Deep.card(ctx)
        c2.addView(Deep.cardHeader(ctx, Ico.Kind.PENCIL, "إعدادات الرسم", "قبل التصدير"))
        c2.addView(Deep.row(ctx, "نوع الرسم", "أعمدة أو خط", Deep.segmented(ctx, listOf("أعمدة", "خط"), 0)))
        c2.addView(Deep.divider(ctx))
        c2.addView(Deep.row(ctx, "المحور الأفقي", "تسميات الأيام", Deep.segmented(ctx, listOf("ظاهر", "مخفي"), 0)))
        c2.addView(Deep.divider(ctx))
        c2.addView(Deep.row(ctx, "الأرقام", "فوق كل عمود", Deep.segmented(ctx, listOf("ظاهرة", "مخفية"), 0)))
        c2.addView(Deep.divider(ctx))
        c2.addView(Deep.row(ctx, "الألوان", "تدرّج الذهبي", Deep.segmented(ctx, listOf("ذهبي", "زمردي"), 0)))
        c2.addView(Deep.divider(ctx))
        c2.addView(Deep.row(ctx, "العنوان", "فوق الرسم", Deep.segmented(ctx, listOf("ظاهر", "مخفي"), 0)))
        c2.addView(Deep.divider(ctx))
        c2.addView(Deep.row(ctx, "حد القيم", "أعلى قيمة على المحور", Deep.segmented(ctx, listOf("تلقائي", "يدوي"), 0)))
        c2.addView(Deep.divider(ctx))
        c2.addView(Deep.row(ctx, "ترتيب الأعمدة", "حسب القيمة أو التاريخ", Deep.segmented(ctx, listOf("تاريخ", "قيمة"), 0)))
        p.add(c2)

        Deep.end(ctx, p, "التصدير بصيغة PNG وبمقاس 1080 عرض")
        return p.root
    }
}

/** 67 — أدوات النص. */
object S67 {

    fun build(ctx: Context): View {
        val p = Deep.page(ctx, "أدوات النص", "أداة تنسيق النصوص", Blk3.date(ctx))

        val c1 = Deep.card(ctx)
        c1.addView(Deep.cardHeader(ctx, Ico.Kind.PENCIL, "النص", "نموذج للمعاينة"))
        val panel = innerPanel(ctx)
        panel.addView(Deep.tv(ctx,
            "اكتب هنا النص اللي عايز تنسقه، والمعاينة بتتحدّث وأنت بتكتب.\nالتنسيق بيتطبق على النص الجديد بس، والنص القديم يفضل زي ما هو.",
            14f, Deep.INK, naskhFont = true
        ))
        c1.addView(panel)
        p.add(c1)

        val c2 = Deep.card(ctx)
        c2.addView(Deep.cardHeader(ctx, Ico.Kind.PENCIL, "التنسيق", "8 خيارات"))
        c2.addView(Deep.row(ctx, "الخط", "للنص الجديد", Deep.segmented(ctx, listOf("أميري", "كايرو"), 0)))
        c2.addView(Deep.divider(ctx))
        c2.addView(Deep.row(ctx, "الحجم", "حجم النص", Deep.segmented(ctx, listOf("صغير", "متوسط", "كبير"), 1)))
        c2.addView(Deep.divider(ctx))
        c2.addView(Deep.row(ctx, "الاتجاه", "اتجاه الكتابة", Deep.segmented(ctx, listOf("يمين", "وسط"), 0)))
        c2.addView(Deep.divider(ctx))
        c2.addView(Deep.row(ctx, "التشكيل", "إظهار الحركات", Deep.toggle(ctx, true)))
        c2.addView(Deep.divider(ctx))
        c2.addView(Deep.row(ctx, "تباعد الأسطر", "للنصوص الطويلة", Deep.segmented(ctx, listOf("ضيق", "مريح"), 1)))
        c2.addView(Deep.divider(ctx))
        c2.addView(Deep.row(ctx, "هوامش النص", "مسافة من الحواف", Deep.segmented(ctx, listOf("عادية", "واسعة"), 0)))
        c2.addView(Deep.divider(ctx))
        c2.addView(Deep.row(ctx, "الأرقام", "أرقام عربية أو هندية", Deep.segmented(ctx, listOf("عربية", "هندية"), 0)))
        c2.addView(Deep.divider(ctx))
        c2.addView(Deep.row(ctx, "علامات الترقيم", "ضبط تلقائي", Deep.toggle(ctx, true)))
        p.add(c2)

        p.add(Deep.cta(ctx, "حفظ كقوالب", Ico.Kind.SAVE))
        Deep.end(ctx, p, "التنسيق بيتحفظ مع النص ومش بيأثر على باقي الشاشات")
        return p.root
    }
}

/** 68 — أدواتي. */
object S68 {

    private val TOOLS = listOf(
        Triple(Ico.Kind.LIST, "المواريث", "حاسبة"),
        Triple(Ico.Kind.DOC, "الزكاة", "حاسبة"),
        Triple(Ico.Kind.BELL, "الإشعارات", "تذكيرات"),
        Triple(Ico.Kind.DOT, "السبحة", "عدّاد التسبيح"),
        Triple(Ico.Kind.BOOK, "تعليم الختمة", "متابعة"),
        Triple(Ico.Kind.PIN, "أقرب المساجد", "أماكن"),
        Triple(Ico.Kind.CLOCK, "التقويم الهجري", "تحويل"),
        Triple(Ico.Kind.DOC, "الفتاوى", "محتوى")
    )

    fun build(ctx: Context): View {
        val p = Deep.page(ctx, "أدواتي", "كل الأدوات في مكان واحد", Blk3.date(ctx))

        val c1 = Deep.card(ctx)
        c1.addView(Deep.cardHeader(ctx, Ico.Kind.CUBE, "الأدوات", "33 أداة متاحة"))
        val cells = TOOLS.map { Deep.tile(ctx, it.first, it.second, it.third) }
        c1.addView(gridRows(ctx, cells, 2, 8f))
        p.add(c1)

        val c2 = Deep.card(ctx)
        c2.addView(Deep.cardHeader(ctx, Ico.Kind.LIST, "ترتيب الأدوات", "اللي يظهر في المزيد"))
        c2.addView(Deep.row(ctx, "ترتيب مخصص", "اسحب الأداة لمكانها", Deep.toggle(ctx, true)))
        c2.addView(Deep.divider(ctx))
        c2.addView(Deep.row(ctx, "إظهار العادات", "أرقام تحت كل أداة", Deep.toggle(ctx, true)))
        c2.addView(Deep.divider(ctx))
        c2.addView(Deep.row(ctx, "إعدادات الأدوات", "فتح وإغلاق الأدوات", chevron = true))
        c2.addView(Deep.divider(ctx))
        c2.addView(Deep.row(ctx, "اختصارات سريعة", "أداة واحدة على الشاشة الرئيسية", chevron = true))
        p.add(c2)

        Deep.end(ctx, p, "الترتيب بيتحفظ على الجهاز")
        return p.root
    }
}
