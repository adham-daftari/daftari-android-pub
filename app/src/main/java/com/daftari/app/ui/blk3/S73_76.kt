package com.daftari.app.ui.blk3

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout

/** 73 — الإسناد. */
object S73 {

    private val CHAIN = listOf(
        "الحميدي عبد الله بن الزبير" to "حفظًا",
        "سفيان" to "قال: حدثنا",
        "يحيى بن سعيد الأنصاري" to "قال: أخبرني",
        "محمد بن إبراهيم التيمي" to "أنه سمع",
        "علقمة بن وقاص الليثي" to "يقول: سمعت",
        "عمر بن الخطاب رضي الله عنه" to "على المنبر قال: سمعت"
    )

    fun build(ctx: Context): View {
        val p = Deep.page(ctx, "الإسناد", "حديث «إنما الأعمال بالنيّات»", Blk3.date(ctx))

        val c1 = Deep.card(ctx)
        val head = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = Deep.dp(ctx, 8f) }
        }
        head.addView(Deep.tv(ctx, "أول حديث في البخاري", 10f, Deep.MUTED), LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(Deep.pill(ctx, "رواه البخاري", Deep.PillStyle.GOLD))
        c1.addView(head)
        c1.addView(Deep.tv(ctx,
            "«إنما الأعمال بالنيّات، وإنما لكل امرئ ما نوى، فمن كانت هجرته إلى دنيا يصيبها أو إلى امرأة ينكحها فهجرته إلى ما هاجر إليه»",
            15f, Deep.INK, naskhFont = true
        ).apply { setLineSpacing(0f, 1.5f) })
        c1.addView(Deep.tv(ctx, "اللفظ للبخاري", 10f, Deep.MUTED).apply {
            gravity = Gravity.LEFT; setPadding(0, Deep.dp(ctx, 6f), 0, 0)
        })
        p.add(c1)

        val c2 = Deep.card(ctx)
        c2.addView(Deep.cardHeader(ctx, Ico.Kind.LINK, "سلسلة الرواة", "6 رواة من الشيخ إلى الصحابي"))
        CHAIN.forEachIndexed { i, item ->
            if (i > 0) c2.addView(Deep.divider(ctx))
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(Deep.dp(ctx, 6f), Deep.dp(ctx, 5f), Deep.dp(ctx, 6f), Deep.dp(ctx, 5f))
            }
            val num = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(Deep.dp(ctx, 26f), Deep.dp(ctx, 26f))
                background = GradientDrawable().apply { setColor(Deep.BADGE); cornerRadius = Deep.dp(ctx, 13f).toFloat() }
            }
            num.addView(Deep.tv(ctx, "${i + 1}", 10f, Deep.CARD, bold = true).apply { gravity = Gravity.CENTER })
            val t = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            }
            t.addView(Deep.tv(ctx, item.first, 13f, Deep.INK, bold = true))
            t.addView(Deep.tv(ctx, item.second, 10f, Deep.MUTED).apply { setPadding(0, Deep.dp(ctx, 1f), 0, 0) })
            row.addView(t)
            row.addView(num, LinearLayout.LayoutParams(Deep.dp(ctx, 26f), Deep.dp(ctx, 26f)).apply { marginStart = Deep.dp(ctx, 10f) })
            c2.addView(row)
        }
        c2.addView(Deep.divider(ctx))
        val last = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(Deep.dp(ctx, 6f), Deep.dp(ctx, 8f), Deep.dp(ctx, 6f), Deep.dp(ctx, 2f))
        }
        last.addView(Deep.tv(ctx, "ثم النبي ﷺ", 13f, Deep.INK, bold = true, naskhFont = true), LinearLayout.LayoutParams(0, -2, 1f))
        last.addView(Deep.tv(ctx, "يقول", 10f, Deep.MUTED))
        last.addView(Ico.view(ctx, Ico.Kind.DOT, 8f, Deep.INK), LinearLayout.LayoutParams(Deep.dp(ctx, 8f), Deep.dp(ctx, 8f)).apply {
            marginStart = Deep.dp(ctx, 8f)
        })
        c2.addView(last)
        p.add(c2)

        val c3 = Deep.card(ctx)
        c3.addView(Deep.cardHeader(ctx, Ico.Kind.DOC, "التخريج", "مصدر الحديث ورقمه · متفق عليه"))
        c3.addView(Deep.tv(ctx, "الأرقام على ترقيم النسخة الرقمية المستخدمة في التطبيق", 10f, Deep.DIM).apply {
            setPadding(0, 0, 0, Deep.dp(ctx, 6f))
        })
        c3.addView(Deep.divider(ctx))
        c3.addView(DeepX.rowValue(ctx, "البخاري · كتاب بدء الوحي، باب كيف كان بدء الوحي إلى رسول الله ﷺ", "1"))
        c3.addView(Deep.divider(ctx))
        c3.addView(DeepX.rowValue(ctx, "مسلم", "1907"))
        p.add(c3)

        Deep.end(ctx, p, "الإسناد منقول من البخاري كما هو")
        return p.root
    }
}

/** 74 — الفتاوى. */
object S74 {

    fun build(ctx: Context): View {
        val p = Deep.page(ctx, "الفتاوى", "سؤال وجواب معتمد من أهل العلم", Blk3.date(ctx))

        val c1 = Deep.card(ctx)
        c1.addView(Deep.cardHeader(ctx, Ico.Kind.CLOCK, "السؤال", "نص السؤال كما ورد"))
        c1.addView(Deep.row(ctx, "سؤال", "اكتب سؤالك · 400 حرف", Deep.pill(ctx, "سؤال", Deep.PillStyle.NAVY)))
        c1.addView(DeepX.emptyBox(ctx, "النص هيتضاف بعد المراجعة", "مفيش نص ديني معروض قبل ما أهل العلم يعتمدوه", Ico.Kind.DOC, 120f).apply {
            setPadding(Deep.dp(ctx, 12f), Deep.dp(ctx, 16f), Deep.dp(ctx, 12f), Deep.dp(ctx, 16f))
        })
        p.add(c1)

        val c2 = Deep.card(ctx)
        c2.addView(Deep.cardHeader(ctx, Ico.Kind.DOC, "الجواب", "نص الفتوى المعتمدة"))
        c2.addView(Deep.row(ctx, "جواب", "اكتب الجواب هنا", Deep.pill(ctx, "جواب", Deep.PillStyle.NAVY)))
        c2.addView(DeepX.emptyBox(ctx, "النص هيتضاف بعد المراجعة", "مفيش نص ديني معروض قبل ما أهل العلم يعتمدوه", Ico.Kind.DOC, 140f).apply {
            setPadding(Deep.dp(ctx, 12f), Deep.dp(ctx, 16f), Deep.dp(ctx, 12f), Deep.dp(ctx, 16f))
        })
        p.add(c2)

        val c3 = Deep.card(ctx)
        c3.addView(Deep.cardHeader(ctx, Ico.Kind.CLOCK, "المصدر والتاريخ", "بيانات الفتوى"))
        listOf("المفتي", "الجهة", "التاريخ", "رقم الفتوى").forEachIndexed { i, t ->
            if (i > 0) c3.addView(Deep.divider(ctx))
            c3.addView(DeepX.rowValue(ctx, t, "—"))
        }
        p.add(c3)

        Deep.end(ctx, p, "مفيش نص فتوى مكتوب في الشاشة · المحتوى بييجي من القاعدة بعد مراجعة أهل العلم")
        return p.root
    }
}

/** 75 — الطاعات. */
object S75 {

    private class Deed(val title: String, val sub: String, val whenText: String, val done: Boolean)

    private val DEEDS = listOf(
        Deed("الفجر في وقتها", "الفرض", "5:09 صباحًا", true),
        Deed("أذكار الصباح", "ورد", "بعد الفجر", true),
        Deed("ورد القرآن", "جزء واحد", "5:39 صباحًا", true),
        Deed("صلاة الضحى", "سنة", "8:42 صباحًا", false),
        Deed("الظهر في وقتها", "الفرض", "11:49 صباحًا", true),
        Deed("أذكار المساء", "ورد", "بعد العصر", false),
        Deed("صلة الرحم", "اتصال", "أي وقت", true),
        Deed("سبحة الاستغفار", "ذكر ورد مفتوح", "أي وقت", false),
        Deed("الصدقة", "صدقة اليوم", "أي وقت", false),
        Deed("قيام الليل", "توهّد", "بعد العشاء", false),
        Deed("قراءة صفحة تفسير", "علم", "أي وقت", false),
        Deed("صلاة الوتر", "سنة", "بعد العشاء", false)
    )

    fun build(ctx: Context): View {
        val p = Deep.page(ctx, "الطاعات", "ديسمبر 2026 · 5 أعمال من 12 اليوم", Blk3.date(ctx))
        p.add(Deep.stats(ctx, listOf(
            Triple("متمّم", "5", "أعمال"),
            Triple("متبقّي", "7", "أعمال"),
            Triple("الكل", "12", "عملًا")
        )))
        p.add(DeepX.segWide(ctx, listOf("الكل", "متقدم", "متبقّي"), 0))

        val c = Deep.card(ctx)
        c.addView(Deep.cardHeader(ctx, Ico.Kind.CHECK, "أعمال اليوم", "علم اللي خلصته"))
        DEEDS.forEachIndexed { i, d ->
            if (i > 0) c.addView(Deep.divider(ctx))
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(Deep.dp(ctx, 6f), Deep.dp(ctx, 4f), Deep.dp(ctx, 6f), Deep.dp(ctx, 4f))
                if (d.done) background = GradientDrawable().apply { setColor(Deep.ROW_ON); cornerRadius = Deep.dp(ctx, 6f).toFloat() }
            }
            val t = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            }
            t.addView(Deep.tv(ctx, d.title, 13f, Deep.INK, bold = true))
            t.addView(Deep.tv(ctx, d.sub, 10f, Deep.MUTED).apply { setPadding(0, Deep.dp(ctx, 1f), 0, 0) })
            row.addView(t)
            row.addView(Deep.tv(ctx, d.whenText, 9.5f, if (d.done) Deep.MUTED else Deep.DIM).apply {
                gravity = Gravity.CENTER
            }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = Deep.dp(ctx, 8f) })
            row.addView(DeepX.checkBox(ctx, d.done), LinearLayout.LayoutParams(Deep.dp(ctx, 24f), Deep.dp(ctx, 24f)).apply {
                marginStart = Deep.dp(ctx, 10f)
            })
            c.addView(row)
        }
        p.add(c)

        Deep.end(ctx, p, "الأعمال اللي بتعلمها بتتسجل في أسبوعك وتاريخك")
        return p.root
    }
}

/** 76 — الرخصة. */
object S76 {

    fun build(ctx: Context): View {
        val p = Deep.page(ctx, "الرخصة", "أحكام الرخصة في الصيام", Blk3.date(ctx))

        val c1 = Deep.card(ctx)
        val head = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = Deep.dp(ctx, 6f) }
        }
        head.addView(Deep.tv(ctx, "أحكام الصيام", 10f, Deep.MUTED), LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(Deep.pill(ctx, "الرخصة", Deep.PillStyle.NAVY))
        c1.addView(head)
        c1.addView(Deep.tv(ctx, "باب الرخصة", 18f, Deep.INK, bold = true).apply { setPadding(0, Deep.dp(ctx, 4f), 0, 0) })
        c1.addView(Deep.tv(ctx, "ملخص أحكام الرخصة في الصيام.", 11f, Deep.MUTED).apply {
            setPadding(0, Deep.dp(ctx, 4f), 0, 0)
        })
        p.add(c1)

        val c2 = Deep.card(ctx)
        c2.addView(Deep.cardHeader(ctx, Ico.Kind.DOC, "نص الباب", "الباب كامل · 900 حرف"))
        c2.addView(DeepX.emptyBox(ctx, "النص هيتضاف بعد المراجعة", "مفيش نص ديني معروض قبل ما أهل العلم يعتمدوه", Ico.Kind.DOC, 140f).apply {
            setPadding(Deep.dp(ctx, 12f), Deep.dp(ctx, 16f), Deep.dp(ctx, 12f), Deep.dp(ctx, 16f))
        })
        p.add(c2)

        val c3 = Deep.card(ctx)
        c3.addView(Deep.cardHeader(ctx, Ico.Kind.LIST, "الأحكام", "بند لكل حكم"))
        listOf("متى تُشرع الرخصة", "الفدية", "القضاء", "المصدر").forEachIndexed { i, t ->
            if (i > 0) c3.addView(Deep.divider(ctx))
            c3.addView(DeepX.rowValue(ctx, t, "—"))
        }
        p.add(c3)

        Deep.end(ctx, p, "المحتوى بيتحدّث بعد المراجعة العلمية")
        return p.root
    }
}
