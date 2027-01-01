package com.daftari.app.ui.design

import android.content.Context
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.daftari.app.R

/** مكوّنات واجهة مشتركة للشاشات البرمجية: بطاقات بعمق وظل، عناوين بخط أميري، أزرار ذهبية. */
/** ٢٢ ديسمبر ٢٠٢٦ — ارتفاع شريط تنقّل النظام بالبكسل، من النظام مش رقم مكتوب. */
fun navBarPx(ctx: android.content.Context): Int = try {
    val id = ctx.resources.getIdentifier("navigation_bar_height", "dimen", "android")
    if (id > 0) ctx.resources.getDimensionPixelSize(id) else 0
} catch (e: Throwable) { 0 }

/**
 * ٣١ ديسمبر ٢٠٢٦ — **الكارت فاتح في الوضعين، فلازم نصه يبقى غامق في الوضعين.**
 *
 * لقطة من جهاز حقيقي (`run3_5`): كارت التقرير الأسبوعي كان **نص كريمي على كارت كريمي** —
 * «صلوات سجلتها 0 من 35» و«أذكار من أزرار الإشعارات 0» مش بيتقروا خالص.
 *
 * السبب: `Ui.card` بيرسم بـ`Depth.cardBg(light = true)` = #F8F1E0 **دايمًا**، بينما
 * `R.color.ink` في الوضع الليلي = #F8F1E0 كمان (لأنه متظبّط للورق الغامق). فالوضع
 * النهاري كان سليم والليلي ميت.
 *
 * `CardBox` بيصلّح الجذر بدل كل شاشة لوحدها: أي `TextView` بيتضاف جوه الكارت ولونه
 * فاتح (إضاءة > ٠٫٥٥) بيتحوّل لـ`ink_card` (#0D172C) بنفس الشفافية — تباين ١٥٫٤:١
 * على #F8F1E0. في الوضع النهاري مفيش أي تغيير (الحبر أصلًا غامق).
 */
class CardBox(c: Context) : LinearLayout(c) {
    /** لون سطح العنصر لو خلفيته `GradientDrawable` صلبة؛ `null` = مفيش خلفية صلبة. */
    private fun surfaceColor(v: View): Int? = try {
        val g = v.background as? android.graphics.drawable.GradientDrawable
        g?.color?.defaultColor
    } catch (e: Throwable) { null }

    /** إضاءة نسبية ٠..١ — نفس أساس WCAG، بلا تصحيح جاما (كافٍ للمقارنة بحد ٠٫٥٥). */
    private fun luminance(c: Int): Double =
        (0.2126 * android.graphics.Color.red(c) +
            0.7152 * android.graphics.Color.green(c) +
            0.0722 * android.graphics.Color.blue(c)) / 255.0


    override fun onViewAdded(child: View?) {
        super.onViewAdded(child)
        child?.let { fixLightText(it) }
    }
    private fun fixLightText(v: View) {
        // **مش تحويل أعمى.** اللي ليه خلفية بنفسه (بانل غامق جوه كارت، شارة، زر) بيتساب
        // زي ما هو — النص الفاتح عليه مقصود. وبنقف عند أي `ViewGroup` له خلفية كمان،
        // فمش بننزل جواه أصلًا. التحويل للورق الكريمي العريان بس.
        // ١ يناير ٢٠٢٧ — **الاستثناء كان واسع زيادة.** القاعدة القديمة «أي عنصر له خلفية = سيبه»
        // كانت بتسيب **خانات الإدخال** (و`EditText` دايمًا له خلفية) بنصها الإرشادي الفاتح على
        // كارت كريمي: `ZakatFragment` قِيس **١٫٨١:١** (`#C6B58B` على `#F8F2E2`).
        // القاعدة الجديدة أدقّ: **الخلفية الغامقة بس هي اللي بتحمي نصها الفاتح.**
        //   • خلفية غامقة (إضاءة ≤ ٠٫٥٥) → سيبه، النص الفاتح عليها مقصود.
        //   • مفيش خلفية، أو خلفية فاتحة → النص الفاتح مش مقروء، يتصلّح.
        //   • `EditText`: النص الإرشادي (hint) بيتصلّح كمان، مش النص المكتوب بس.
        val surface = surfaceColor(v)
        val darkSurface = surface != null && luminance(surface) <= 0.55
        if (darkSurface) return
        val ink = context.resources.getColor(R.color.ink_card, null)
        if (v is TextView) {
            val col = v.currentTextColor
            if (luminance(col) > 0.55) v.setTextColor(
                androidx.core.graphics.ColorUtils.setAlphaComponent(ink, android.graphics.Color.alpha(col)))
            if (v is android.widget.EditText) {
                val hc = try { v.hintTextColors.defaultColor } catch (e: Throwable) { 0 }
                if (hc != 0 && luminance(hc) > 0.55) v.setHintTextColor(
                    androidx.core.graphics.ColorUtils.setAlphaComponent(ink, android.graphics.Color.alpha(hc)))
            }
        } else if (v is android.view.ViewGroup) {
            for (i in 0 until v.childCount) fixLightText(v.getChildAt(i))
        }
    }
}

object Ui {
    private fun dp(ctx: Context, v: Int) = (v * ctx.resources.displayMetrics.density).toInt()
    fun page(ctx: Context): Pair<ScrollView, LinearLayout> {
        // ٢٢ ديسمبر ٢٠٢٦ — **آخر كارت كان بيروح تحت شريط التابات.** الـpadding كان
        // dp(56) = ١٦٨px والناف بار ١٧١px → المحتوى بيمتد تحت الشريط. الرقم بقى
        // **من النظام** (navigation_bar_height) + هامش، مش تقدير.
        // ٢٢ ديسمبر ٢٠٢٦ — **الهامش كان على المحتوى مش على الحاوية.** الوالد شاف في
        // `blank-CoverageScreen` إن **الإطار الذهبي الخارجي نفسه بيمتد تحت شريط التابات**:
        // `Depth.attachFrame(sv)` بيرسم الإطار على حدود الـScrollView، والـScrollView
        // بيمتد لحد آخر الشاشة. فالـpadding الداخلي بيبعد الكروت عن الشريط، **والإطار لأ**.
        // الحل: الهامش على **الـScrollView نفسه** (`bottomMargin`)، والمحتوى يسيب بس
        // هامش تنفّس ٢٤dp — مفيش هامشين متراكبين.
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(ctx, 14), dp(ctx, 14), dp(ctx, 14), dp(ctx, 24))
        }
        val sv = ScrollView(ctx).apply { isVerticalScrollBarEnabled = false; clipToPadding = false; addView(col); setBackgroundColor(ctx.resources.getColor(R.color.cream, null)); isFillViewport = true
            // نسيج «المشربية» (ضياء، بند ٣): نفس العنصر في كل الشاشات، بنفس المقاس والشفافية
            try {
                val mesh = MeshDrawable(ctx)
                background = mesh
                viewTreeObserver.addOnScrollChangedListener {
                    try { mesh.setScroll(scrollY.toFloat()) } catch (e: Throwable) {}
                }
            } catch (e: Throwable) {
                try { background = IslamicPattern(ctx) } catch (e2: Throwable) {}
            } }
        // الإطار المحفور حوالين الشاشة (١٧ ديسمبر ٢٠٢٦) — في `ViewOverlay` فما بيغيّرش
        // نوع الجذر ولا التخطيط. `onLight = true` لأن صفحة `Ui` ورق كريمي: الدهبي الفاتح
        // عليها بيروح في الورق، فالخط بيتحول لـ`gold_dim` الغامق.
        Depth.attachFrame(sv, onLight = true)
        // الحاوية نفسها بتقف فوق شريط التابات — فالإطار المحفور بيقف معاها.
        // ٢٦ ديسمبر ٢٠٢٦ — **`bottomMargin = navBarPx` اتشال.** الحاوية (`R.id.container`)
        // في `activity_main.xml` بتنتهي عند شريط التابات، والشريط بينتهي عند آخر الشاشة،
        // فشريط تنقّل النظام **مش تحت المحتوى أصلًا**. طرحه تاني كان بيقصّر الـScrollView
        // بلا داعي: على الإيموليتور (تنقّل بالإيماءات) `navBarPx = 0` والعيب مش باين،
        // وعلى تليفون بأزرار `navBarPx > 0` فالـScrollView بيخلص فوق شريط التابات بشريط
        // فاضي، والإطار بيترسم على حدّه — **خط ذهبي بيقطع آخر كارت** (لقطة المستخدم:
        // الإطار بيقفل عند y=1743 والمحتوى بيكمّل لـ2079).
        sv.layoutParams = android.widget.FrameLayout.LayoutParams(
            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
            android.view.ViewGroup.LayoutParams.MATCH_PARENT
        )
        return sv to col
    }
    /**
     * ٢٥ ديسمبر ٢٠٢٦ — **كل نص محتوى بيتعرض من هنا.**
     * `U.latinDigits` بترجّع ٠-٩ لاتيني (وعلامة الآية ﴿…﴾ مستثناة)، وبعدها `U.digits`
     * بتحترم إعداد المستخدم لو حابب أرقام عربي-هندي. الحاجتين في مكان واحد، فمفيش
     * شاشة تنسى واحدة منهم.
     */
    private fun num(t: String) = com.daftari.app.U.digits(com.daftari.app.U.latinDigits(t))

    fun title(ctx: Context, t: String) = TextView(ctx).apply {
        // عنوان الصفحة بـgold_text، مش بـgold. الذهبي الفاتح تعبئة وزينة، وكنص بيفشل حد
        // WCAG AA (قرار 2026-12-13). الأرقام مش مكتوبة هنا بقصد: `ContrastTest` بيقيسها من
        // الألوان نفسها، وهو المرجع. نفس الحجم والوزن والموضع لكل الشاشات — نظام عنوان واحد.
        // ٣١ ديسمبر ٢٠٢٦ — 32sp مقاس الموكاب (حبر ٧٦px مقابل ٥١px عند 22sp ⇒ ×١٫٤٩ ≈ ٣٣sp،
        // و32 أأمن للعناوين الطويلة). الحجم في مكانه الطبيعي جوه السطر: حارس التمييز بقى
        // بيسجّل بالملف + تعبير اللون + العنصر، مش بنص السطر.
        text = num(t); textSize = 28f; setTextColor(ctx.resources.getColor(R.color.accent_ink, null)); gravity = Gravity.CENTER; setPadding(0, dp(ctx, 4), 0, dp(ctx, 4))
        // ٣١ ديسمبر ٢٠٢٦ — **خط التصميم.** عنوان الموكاب المعتمد (٢٨ ديسمبر) هندسي بسماكة واحدة
        // = Cairo Bold، مش Amiri (نسخ متفتّح بميل). `amiri_bold` هنا كان انحراف عن التصميم،
        // وهو اللي كان بيكسر «الإعدادات» (همزة تحت مفصولة) في settings3.
        try { typeface = ctx.resources.getFont(R.font.cairo_bold) } catch (e: Throwable) {}
    }
    /**
     * ٢٠ ديسمبر ٢٠٢٦ — **مكوّنات سطح كحلي.**
     * `title` و`muted` و`buttonSecondary` مضبوطين على صفحة **كريمية**: `gold_text` و`ink`
     * و`muted` كلهم ألوان غامقة. على صفحة كحلي (`DesignTokens.BG`) التباين المقاس:
     * `gold_text` **١٫٥٤:١** · `ink` **١٫٢٠:١** · `muted` **٢٫٥١:١** — التلاتة مش مقروءة،
     * والحد الأدنى ٤٫٥ لنص عادي و٣ لنص كبير.
     * الشاشات اللي بتحط خلفيتها الكحلي بنفسها (`HadithIndexScreen` · `Hadith2Screen`)
     * لازم تستعمل الدوال دي، مش الأصلية. المقابل المقاس على الكحلي:
     * `gold` **7.72:1** · `c_muted` **٨٫٦٠:١** · `cream` **١٦٫٥٨:١**.
     */
    fun titleOnDark(ctx: Context, t: String) = TextView(ctx).apply {
        // ٣١ ديسمبر ٢٠٢٦ — 32sp مقاس الموكاب: حبر العنوان في الموكاب ٧٦px مقابل ٥١px على 22sp
        // (نفس طريقة القياس) ⇒ ×١٫٤٩ ≈ ٣٣sp. خدنا 32 عشان العناوين الطويلة (فهرس الأبواب) تفضل في البار.
        text = num(t); textSize = 28f; gravity = Gravity.CENTER
        setTextColor(ctx.resources.getColor(R.color.cream, null))
        setPadding(0, dp(ctx, 4), 0, dp(ctx, 4))
        // نفس قرار `title`: خط التصميم Cairo Bold، واللون cream (١٦٫٥٨:١ على الكحلي).
        try { typeface = ctx.resources.getFont(R.font.cairo_bold) } catch (e: Throwable) {}
    }

    /** عنوان فرعي (اسم الكتاب) على سطح كحلي — `heading` بيستخدم `R.color.heading` الغامق. */
    fun headingOnDark(ctx: Context, t: String) = KashidaTitleView(ctx).apply {
        val (sz, lf) = typed(ctx, 17f)
        setTitle(com.daftari.app.U.bidi(num(t))); textSize = sz
        setTextColor(ctx.resources.getColor(R.color.cream, null))
        setPadding(0, dp(ctx, 4), 0, dp(ctx, 6))
        setLineSpacing(Typography.titleExtraSpacingSp(sz) * ctx.resources.displayMetrics.density, lf)
        try { typeface = ctx.resources.getFont(R.font.cairo_bold) } catch (e: Throwable) {}
    }

    fun mutedOnDark(ctx: Context, t: String) = TextView(ctx).apply {
        text = num(t); textSize = 12.5f
        setTextColor(ctx.resources.getColor(R.color.c_muted, null))
        setPadding(0, dp(ctx, 2), 0, dp(ctx, 2))
    }

    fun buttonSecondaryOnDark(ctx: Context, t: String, f: () -> Unit) = TextView(ctx).apply {
        text = t; textSize = 15f; gravity = Gravity.CENTER
        setTextColor(ctx.resources.getColor(R.color.cream, null)); isClickable = true; tag = "secondary"
        background = android.graphics.drawable.GradientDrawable().apply {
            setColor(0x00000000); cornerRadius = dp(ctx, 22).toFloat()
            setStroke(dp(ctx, 2), ctx.resources.getColor(R.color.c_gold, null))
        }
        setPadding(dp(ctx, 20), dp(ctx, 12), dp(ctx, 20), dp(ctx, 12))
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(ctx, 10) }
        setOnClickListener { try { f() } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) } }
    }

    fun card(ctx: Context, gold: Boolean = false, strokeColor: Int? = null): LinearLayout = CardBox(ctx).apply {
        orientation = LinearLayout.VERTICAL
        // عمق (١٧ ديسمبر ٢٠٢٦): الكارت بيطلع درجة عن الورق (تدرّج أبيض ← كريمي) وظل ناعم تحته
        // وحدّ ذهبي رفيع. الورق فاتح فـ`light = true`. الـ`gold` القديم معناه حدّ أبرز → سماكة ٢.
        background = if (Depth.on()) Depth.cardBg(
            ctx, light = true,
            strokeColor = strokeColor ?: (if (gold) ctx.resources.getColor(R.color.gold, null) else Depth.cardStroke(90)),
            strokeDp = if (gold) 2f else DepthTokens.CARD_STROKE_DP
        ) else ctx.resources.getDrawable(R.drawable.bg_card, null).mutate().also {
            if (gold) (it as android.graphics.drawable.GradientDrawable).setStroke(
                dp(ctx, if (strokeColor != null) 2 else 1),
                strokeColor ?: ctx.resources.getColor(R.color.gold, null)
            )
        }
        setPadding(dp(ctx, 16), dp(ctx, 14), dp(ctx, 16), dp(ctx, 14)); elevation = if (Depth.on()) 0f else dp(ctx, 4).toFloat()
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(ctx, 10) }
        // مساحة الظلين: حشو + هوامش سالبة بنفس القيمة = مستطيل الجسم والمحتوى مكانهم بالحرف.
        Depth.boxForShadow(ctx, this)
    }

    /** نجمة زخرفية ذهبية صغيرة — تحت العنوان، زي المرجع. */
    fun star(ctx: Context): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER
        addView(Depth.star(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(Depth.dp(ctx, DepthTokens.STAR_DP), Depth.dp(ctx, DepthTokens.STAR_DP))
        })
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(ctx, 4) }
    }
    /** المقاس الفعلي من نظام الطباعة (البند ٥ من ضياء): النمط والمقياس المختارين للواجهة. */
    private fun typed(ctx: Context, base: Float): Pair<Float, Float> {
        return try {
            val style = Typography.styleOf(ctx, Typography.SEC_UI)
            Typography.sizeSp(base, style, Typography.scaleOf(ctx, Typography.SEC_UI)) to Typography.style(style).lineFactor
        } catch (e: Throwable) { base to 1.12f }
    }

    fun heading(ctx: Context, t: String) = KashidaTitleView(ctx).apply {
        val (sz, lf) = typed(ctx, 17f)
        // SYS-131: النص بيتحط عبر setTitle عشان العرض يتحسب من الأصل، والكشيدة تتوزّع على عرض السطر.
        setTitle(com.daftari.app.U.bidi(num(t))); textSize = sz; setTextColor(ctx.resources.getColor(R.color.heading, null)); setPadding(0, 0, 0, dp(ctx, 6))
        // مسافة زيادة بتمنع قصّ التشكيل (الشدة والحركات) فوق الحرف.
        setLineSpacing(Typography.titleExtraSpacingSp(sz) * ctx.resources.displayMetrics.density, lf)
        try { typeface = ctx.resources.getFont(R.font.cairo_bold) } catch (e: Throwable) {}
    }
    fun body(ctx: Context, t: String, size: Float = 14f) = TextView(ctx).apply {
        val (sz, lf) = typed(ctx, size)
        text = com.daftari.app.U.bidi(num(t)); textSize = sz; setTextColor(ctx.resources.getColor(R.color.ink, null)); setLineSpacing(0f, lf)
    }
    /**
     * نص قرآني بخط المصحف (KFGQPC حفص). الخط الافتراضي ما بيعرضش الألف الوصلية U+0671 (بتطلع مربع فاضي)
     * ويلبّس ض/ح/غ/ع على المقاسات الصغيرة — فكل آية لازم تترسم بالخط ده.
     */
    fun quran(ctx: Context, t: String, size: Float = 18f, lineSpacing: Float = 1.7f) = TextView(ctx).apply {
        text = t
        textSize = size
        setLineSpacing(0f, lineSpacing)
        setTextColor(ctx.resources.getColor(R.color.ink, null))
        try { typeface = ctx.resources.getFont(R.font.kfgqpc_hafs) } catch (e: Throwable) {}
    }
    /**
     * رابط مصدر: سطر واحد باتجاه LTR يُقص من وسطه لو طال، والضغط عليه يفتح المتصفح.
     * السبب: الروابط الطويلة داخل فقرة عربية بتتقص وتتقسم سطرين وبترجع معكوسة، فبتطلع غير مفهومة.
     */
    fun link(ctx: Context, url: String) = TextView(ctx).apply {
        text = url
        textSize = 11f
        setTextColor(ctx.resources.getColor(R.color.muted, null))
        setTextDirection(TextView.TEXT_DIRECTION_LTR)
        textAlignment = TextView.TEXT_ALIGNMENT_VIEW_START
        maxLines = 1
        ellipsize = android.text.TextUtils.TruncateAt.MIDDLE
        setPadding(0, dp(ctx, 4), 0, 0)
        setOnClickListener {
            try {
                ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e: Throwable) { com.daftari.app.tools.T.toast(ctx, "لا يوجد تطبيق متصفح") }
        }
    }
    /**
     * عدّ بصيغة مقروءة: صفر ← «لا شيء»، وغير كده الرقم + الوحدة، والأرقام بتحترم إعداد المستخدم.
     * الشاشات اللي بتطبع عدّاد خام تستخدم دي بدل ما تبني النص بنفسها.
     */
    fun count(ctx: Context, n: Int, one: String, few: String = one, many: String = few): String {
        if (n <= 0) return "لا شيء"
        val unit = when {
            n == 1 -> one
            n in 2..10 -> few
            else -> many
        }
        val digits = try { com.daftari.app.U.digits(n.toString()) } catch (e: Throwable) { n.toString() }
        return digits + " " + unit
    }

    fun muted(ctx: Context, t: String) = TextView(ctx).apply {
        val (sz, lf) = typed(ctx, 12f)
        text = com.daftari.app.U.bidi(num(t)); textSize = sz; setTextColor(ctx.resources.getColor(R.color.muted, null)); setLineSpacing(0f, lf); setPadding(0, dp(ctx, 8), 0, 0)
    }
    /**
     * سطر مصدر مقروء: ١٤sp بوزن medium بلون muted على أسطح التطبيق.
     * التباين بيتقاس في `ContrastTest` — وهو المرجع، مش رقم مكتوب هنا.
     * مقاسه ثابت مش داخل سلم الطباعة، عشان ما ينزلش تحت ١٤sp مهما كان اختيار المستخدم.
     */
    fun source(ctx: Context, t: String) = TextView(ctx).apply {
        text = com.daftari.app.U.bidi(num(t))
        textSize = 14f
        setLineSpacing(0f, 1.2f)
        setTextColor(ctx.resources.getColor(R.color.muted, null))
        try { typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL) } catch (e: Throwable) {}
        setPadding(0, dp(ctx, 6), 0, 0)
    }

    fun button(ctx: Context, t: String, f: () -> Unit) = TextView(ctx).apply {
        text = t; textSize = 15f; gravity = Gravity.CENTER; setTextColor(ctx.resources.getColor(R.color.on_gold, null)); isClickable = true
        val g = ctx.resources.getColor(R.color.gold, null)
        background = android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(androidx.core.graphics.ColorUtils.blendARGB(g, android.graphics.Color.WHITE, 0.22f), g,
                androidx.core.graphics.ColorUtils.blendARGB(g, android.graphics.Color.BLACK, 0.16f))).apply {
            cornerRadius = dp(ctx, 22).toFloat()
            setStroke(dp(ctx, 1), androidx.core.graphics.ColorUtils.blendARGB(g, android.graphics.Color.BLACK, 0.30f))
        }
        setPadding(dp(ctx, 20), dp(ctx, 12), dp(ctx, 20), dp(ctx, 12)); elevation = dp(ctx, 4).toFloat()
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(ctx, 10) }
        setOnClickListener {
            try { TouchFx.press(this) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
            try { f() } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        }
    }
    /** زر ثانوي: إطار بلا تعبئة ولون هادئ، للإجراءات اللي مش أساسية أو اللي بتمسح بيانات.
     *  ⚠ جوّه `LinearLayout.HORIZONTAL` بيمدّ لعرض الأب (`-1`)، فكل زرار بيحط اللي بعده بعد الحافة.
     *  متحطّهوش في صف بنفسك — استخدم [buttonRow]. */
    fun buttonSecondary(ctx: Context, t: String, f: () -> Unit) = TextView(ctx).apply {
        text = t; textSize = 15f; gravity = Gravity.CENTER
        setTextColor(ctx.resources.getColor(R.color.ink, null)); isClickable = true; tag = "secondary"
        background = android.graphics.drawable.GradientDrawable().apply {
            setColor(0x00000000); cornerRadius = dp(ctx, 22).toFloat()
            setStroke(dp(ctx, 2), ctx.resources.getColor(R.color.line, null))
        }
        setPadding(dp(ctx, 20), dp(ctx, 12), dp(ctx, 20), dp(ctx, 12))
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(ctx, 10) }
        setOnClickListener { try { f() } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) } }
    }
    /** شريحة اختيار: قيمة واحدة من مجموعة (زي «هدف ١٠ / ٣٣ / ١٠٠»). عرضها بنصها مش بعرض الأب، فتتّسع في صف. */
    fun chip(ctx: Context, t: String, selected: Boolean, f: () -> Unit) = TextView(ctx).apply {
        text = t; textSize = 14f; gravity = Gravity.CENTER; isClickable = true
        setTextColor(ctx.resources.getColor(if (selected) R.color.on_gold else R.color.ink, null))
        background = android.graphics.drawable.GradientDrawable().apply {
            cornerRadius = dp(ctx, 16).toFloat()
            if (selected) { setColor(ctx.resources.getColor(R.color.gold, null)) }
            else { setColor(0x00000000) }
            setStroke(dp(ctx, 1), ctx.resources.getColor(if (selected) R.color.gold else R.color.line, null))
        }
        setPadding(dp(ctx, 14), dp(ctx, 8), dp(ctx, 14), dp(ctx, 8))
        layoutParams = LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(ctx, 6); marginEnd = dp(ctx, 6) }
        setOnClickListener {
            try { TouchFx.press(this) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
            try { f() } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        }
    }
    /** صف أفعال: يوزّع [buttonSecondary] بالـweight جوّه صف أفقي، فمفيش زرار بيروح بعد الحافة. */
    fun buttonRow(ctx: Context, vararg b: Pair<String, () -> Unit>): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        b.forEachIndexed { i, (t, f) ->
            val v = buttonSecondary(ctx, t, f)
            v.layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { topMargin = dp(ctx, 6); if (i > 0) marginStart = dp(ctx, 6) }
            addView(v)
        }
    }
    fun check(ctx: Context, t: String, on: Boolean, f: (Boolean) -> Unit) = CheckBox(ctx).apply {
        text = t; textSize = 15f; isChecked = on; setTextColor(ctx.resources.getColor(R.color.ink, null))
        setOnCheckedChangeListener { _, c -> try { f(c) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) } }
    }
    fun divider(ctx: Context) = if (Depth.on()) Depth.hairline(ctx, 46) else View(ctx).apply {
        setBackgroundColor(ctx.resources.getColor(R.color.line, null))
        layoutParams = LinearLayout.LayoutParams(-1, 2).apply { topMargin = dp(ctx, 8); bottomMargin = dp(ctx, 8) }
    }
}
