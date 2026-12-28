package com.daftari.app.ui.design

import com.daftari.app.ui.design.ScopedPalette

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.daftari.app.R

/**
 * نظام الشكل المعتمد — مستخرج من ملفات التصميم نفسها (screens/22 · 30 · 78 · more/design).
 *
 * كل قيمة هنا مقاسة من الـCSS في ملفات التصميم، مقسومة على ٣ (التصميم مرسوم على 1080×2340):
 *   خلفية الشاشة: تدرّج #17302F → #12262A → #0A161A
 *   الإطار الذهبي: #C9A227
 *   الكارت: تدرّج #FBF6E9 → #F4EBD6 → #EFE4CB بحدّ ذهبي ٤٥٪ وزاوية ٣٤px = ١١٫٣dp… مقرّبة ١٨dp
 *   النص على الغامق: #F5EFE0، والثانوي #9BAAA4
 *   دائرة الأيقونة: #1E5050 → #17403F → #10312F بحدّ ذهبي داخلي
 *
 * القاعدة: الشاشات بتتبني بالباني ده، فمفيش شاشة بتخترع مقاسها أو لونها.
 */
object Sys {

    // ---- ألوان التصميم ----
    // ——— عمق (١٧ ديسمبر ٢٠٢٦) ———
    // التدرّج اللي كان موصوف في تعليق الملف من الأول (`#17302F → #12262A → #0A161A`)
    // بيرجع مشتقًّا من الأربعة المعتمدين: كحلي مرفوع ناحية اللازوردي فوق، وكحلي مغمَّق
    // ناحية الأسود تحت. مفيش لون خامس، والتدرّج محسوب في [Depth].
    //
    // **الطريق: التلاتة دول بس.** `screenBg` بتقراهم أصلًا، فمافيش نسخة تانية من جسمها
    // هنا. النسخة اللي كانت موجودة (فروع الورق/الشمس/الأطفال) كانت هتلغي بصمت إصلاحات
    // اتعملت في الجسم الأصلي — الزكاة كانت هتفضل بيضا. **اللي بيتنقل ما بيتنسخش.**
    //
    // **`get()` مش `val` ثابت:** المفتاح بيتقلب وقت التشغيل في اختبار «قبل/بعد»، ولو
    // القيمة اتخزنت مرة واحدة وقت تحميل الكلاس كانت الصورتين هيطلعوا بنفس الخلفية.
    val BG_TOP: Int get() = if (Depth.on()) Depth.BG_TOP else DesignTokens.BG
    val BG_MID: Int get() = DesignTokens.BG
    val BG_BOT: Int get() = if (Depth.on()) Depth.BG_BOTTOM else DesignTokens.BG
    val GOLD = DesignTokens.GOLD
    val GOLD2 = DesignTokens.GOLD2
    val CREAM = DesignTokens.CREAM
    val CARD_A = DesignTokens.CARD
    val CARD_B = DesignTokens.CARD
    val CARD_C = DesignTokens.CARD
    val INK = DesignTokens.INK
    val INK2 = DesignTokens.INK2
    val SUB = DesignTokens.SUB
    val GREEN = DesignTokens.EMERALD
    // ٢٧ ديسمبر ٢٠٢٦ — كان اسمه `GREEN2` وقيمته `#2B4E8C` **أزرق**. مفيش ولا نداء
    // بيستخدمه، بس الاسم الكدّاب بيفضل فخ. بقى `BLUE2` وقيمته زي ما هي.
    val BLUE2 = 0xFF2B4E8C.toInt()
    val CHEV = 0xFF8E96AA.toInt()
    // ٢٤ ديسمبر ٢٠٢٦ — كان GOLD_DIM (٤٫٤٣:١ على الكريمي، تحت ٤٫٥). النص الذهبي على الورق بقى GOLD_INK.
    val GOLD_TXT = DesignTokens.GOLD_INK
    /** ذهبي-نص على الورق — نفس GOLD_TXT، الاسم ده للاستخدام جوه `Sys` نفسه. */
    val GOLD_INK = DesignTokens.GOLD_INK

    private fun goldA(alpha: Int) = Color.argb(alpha, 201, 162, 39)

    fun dp(ctx: Context, v: Int) = (v * ctx.resources.displayMetrics.density).toInt()
    fun dpf(ctx: Context, v: Float) = v * ctx.resources.displayMetrics.density

    fun tf(ctx: Context, bold: Boolean): Typeface = try {
        ctx.resources.getFont(if (bold) R.font.cairo_bold else R.font.cairo)
    } catch (e: Throwable) {
        if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    fun amiri(ctx: Context, bold: Boolean = false): Typeface = try {
        ctx.resources.getFont(if (bold) R.font.amiri_bold else R.font.amiri)
    } catch (e: Throwable) { Typeface.SERIF }

    // ---- خلفية الشاشة ----
    /**
     * راية مخزّنة في ملف إعدادات التطبيق.
     *
     * **البادئة جزء من المفتاح:** مخزن `SysStore` بادئته `blk2s_`، ومخزن `FStore` بادئته
     * `blk2f_`. قراءة `kids_on` ببادئة `blk2s_` كانت هتقرا مفتاح مش موجود وترجّع false للأبد —
     * نفس عيلة «مفتاح بيتكتب ومحدش بيقراه»، بس في الاتجاه التاني.
     */
    private fun modeFlag(ctx: Context?, key: String, prefix: String = "blk2s_"): Boolean = try {
        ctx != null && ctx.getSharedPreferences("daftari", Context.MODE_PRIVATE).getBoolean(prefix + key, false)
    } catch (e: Throwable) { false }

    /** وضع الورق الإلكتروني: تباين عالي، بلا تدرّجات. */
    fun eink(ctx: Context?): Boolean = modeFlag(ctx, "mode_eink")

    /** وضع الشمس: تباين أقصى + درجة خط أكبر. */
    fun sun(ctx: Context?): Boolean = modeFlag(ctx, "mode_sun")

    /** وضع الأطفال مفعّل؟ (مخزّن في `FStore` بنفس ملف الإعدادات.) */
    fun kidsOn(ctx: Context?): Boolean = modeFlag(ctx, "kids_on", "blk2f_")
    /** خط أكبر للأطفال — بيشتغل بس والوضع مفعّل. */
    fun kidsBigFont(ctx: Context?): Boolean = kidsOn(ctx) && modeFlag(ctx, "kids_big_font", "blk2f_")
    /** ألوان أهدى للأطفال — بتشتغل بس والوضع مفعّل. */
    fun kidsCalm(ctx: Context?): Boolean = kidsOn(ctx) && modeFlag(ctx, "kids_calm", "blk2f_")

    /**
     * خلفية الشاشة. الوضعان `eink`/`sun` بيبانوا هنا: **لون واحد مسطح** بدل التدرّج،
     * وبتباين أعلى. ده أثر مرئي حقيقي، مش مفتاح بيتخزّن وبس.
     */
    fun screenBg(ctx: Context? = null): GradientDrawable {
        val flat = when {
            kidsCalm(ctx) -> ScopedPalette.CREAM   // أهدى: كريمي بلا تدرّج
            sun(ctx) -> ScopedPalette.CREAM
            eink(ctx) -> ScopedPalette.CREAM
            else -> 0
        }
        if (flat != 0) return GradientDrawable().apply {
            setColor(flat)
            setStroke(dp(null ?: return@apply, 1).coerceAtLeast(1), ScopedPalette.NAVY)
        }
        return GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(BG_TOP, BG_MID, BG_BOT))
    }

    fun paintScreen(v: View) { try { v.background = screenBg(v.context); Depth.pageLight(v) } catch (e: Throwable) {} }

    /** إطار ذهبي حول الشاشة كلها، زي .frame في التصميم (inset 12px = 4dp). */
    fun frameOverlay(ctx: Context): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dpf(ctx, 11f)
        setColor(Color.TRANSPARENT)
        setStroke(dp(ctx, 1).coerceAtLeast(1), goldA(120))
    }

    // ---- نصوص ----
    fun text(
        ctx: Context, s: CharSequence, sizeSp: Float, color: Int,
        bold: Boolean = false, gravity: Int = Gravity.START
    ): TextView = TextView(ctx).apply {
        val high = eink(ctx) || sun(ctx)
        val sunOn = sun(ctx)
        // وضع الأطفال: خط أكبر بدرجتين — ده اللي بيميّزه فعلًا.
        val kids = kidsBigFont(ctx)
        // نفس معالجة الاتجاه اللي بيعملها كيت Ui — الكيتات التلاتة بقوا متسقين.
        text = com.daftari.app.U.bidi(s.toString())
        // وضع الورق/الشمس: تباين أقصى (حبر على ورق) ودرجة خط أكبر في وضع الشمس.
        textSize = when { kids -> sizeSp + 2f; sunOn -> sizeSp + 1f; else -> sizeSp }
        setTextColor(if (high) INK else color)
        this.gravity = gravity
        typeface = tf(ctx, bold || sunOn)
        includeFontPadding = false
    }

    // ---- هيدر ----
    /** عنوان في وسط الشاشة + سطر ثانوي + فاصل الزينة (.head + .orn). */
    fun header(ctx: Context, title: String, sub: CharSequence? = null): LinearLayout {
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        box.addView(text(ctx, title, 22f, CREAM, bold = true, gravity = Gravity.CENTER).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        })
        // نجمة ثمانية صغيرة تحت العنوان — زخرفة المرجع (١٧ ديسمبر ٢٠٢٦).
        box.addView(Depth.star(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(ctx, 6); bottomMargin = dp(ctx, 2) }
        })
        if (!sub.isNullOrBlank()) {
            box.addView(text(ctx, sub, 10.5f, SUB, gravity = Gravity.CENTER).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(ctx, 2) }
            })
        }
        box.addView(ornament(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(ctx, 7) }
        })
        return box
    }

    /** خطّان رفيعان وثلاث نقط ذهبية بينهم (.orn). */
    fun ornament(ctx: Context): LinearLayout {
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        fun line(): View = View(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 25), dp(ctx, 1))
            setBackgroundColor(goldA(72))
        }
        fun dot(): View = View(ctx).apply {
            val s = dp(ctx, 3)
            layoutParams = LinearLayout.LayoutParams(s, s).apply { marginStart = dp(ctx, 3); marginEnd = dp(ctx, 3) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL; setColor(goldA(140))
            }
        }
        row.addView(line()); row.addView(dot()); row.addView(dot()); row.addView(dot()); row.addView(line())
        return row
    }

    // ---- عنوان قسم ----
    fun section(ctx: Context, label: String): TextView = text(ctx, label, 10.5f, goldA(255), bold = true).apply {
        // **الذهبي على صفحة بيضا = ٢٫٤:١.** `text()` فوق بتحوّل النص لـ`INK` في وضع الورق/الشمس
        // (`setTextColor(if (high) INK else color)`)، والسطر ده كان **بيكتب الذهبي فوقه** —
        // يعني وضع التباين الأقصى كان بيلغي نفسه بنفسه، وكل عنوان قسم بيرجع خفيف.
        // الذهبي لون **عنوان على سطح غامق**؛ على صفحة بيضا هو لون تعبئة.
        // ٢٦ ديسمبر ٢٠٢٦ — **السطر ده كان بيحط الذهبي الخام على الورق.** `GOLD2` = #C9A227،
        // وعلى الكريمي #F8F1E0 بيدي **2.15:1** (والمطلوب ٤٫٥ للنص العادي؛ عنوان القسم
        // 10.5sp يعني نص عادي). جولة r618v قاست ٦٣ سطر ذهبي-على-فاتح.
        // القاعدة اللي الملف نفسه بيمشي عليها (سطر ٦٣): الذهبي **حبر** على سطح غامق،
        // و`GOLD_INK` (#6E5410 · **6.35:1** مقاسة على الكريمي) على أي سطح فاتح.
        if (!(eink(ctx) || sun(ctx))) {
            setTextColor(if (com.daftari.app.U.isDarkNow(ctx)) GOLD2 else GOLD_INK)
        }
        setPadding(dp(ctx, 4), dp(ctx, 12), dp(ctx, 4), dp(ctx, 5))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    // ---- كارت ----
    /** كارت المزيد: زجاج غامق شفاف بحدّ ذهبي رقيق (.mrx-card) — مش الكارت الكريمي. */
    fun darkCard(ctx: Context): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply {
            cornerRadius = dpf(ctx, 13f)
            setColor(0x0EFBF6EA)
            setStroke(dp(ctx, 1).coerceAtLeast(1), goldA(51))
        }
        clipToOutline = true
        layoutDirection = View.LAYOUT_DIRECTION_RTL
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    /**
     * ٢٦ ديسمبر ٢٠٢٦ — **كارت كريمي بصفوف** — الشكل المعتمد في المجموعة (٧٤ شاشة):
     * كروت كريمي فاتحة على أرضية كحلية، بفواصل ذهبية رفيعة. `darkCardOfRows` فضلت
     * للشاشات اللي التصميم بتاعها كحلي على كحلي.
     */
    /**
     * ٢٦ ديسمبر ٢٠٢٦ — **الشكل النهائي المعتمد من المستخدم: كحلي على كحلي.**
     * «الشكل كان كحلي وكحلي، والسطور كحلي، كان شكل هندسي.» فالكروت مش كريمي:
     * الصفوف كحلي أفتح درجة (`#14263C`) على أرضية `#0A1224`، والفواصل `#1E3550`.
     * الكريمي (`creamCardOfRows`) فضل موجود على الفرع تحت مفتاح، مش افتراضي.
     */
    const val NAVY_ROW = 0xFF14263C.toInt()
    const val NAVY_LINE = 0xFF1E3550.toInt()

    fun navyCardOfRows(ctx: Context, rows: List<View>): LinearLayout {
        val c = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            // ٢٦ ديسمبر ٢٠٢٦ — **عمق v7 على الكارت الكحلي.** نفس `ShadowCardDrawable`
            // اللي بيرسم ظل تدريجي تحت الكارت + تدرّج جوّاه + حد ذهبي رفيع، بس بألوان
            // كحلية (`#1A2E48` فوق → `#14263C` تحت) بدل الكريمي. مكوّن واحد، فكل
            // الشاشات اللي بتستخدم الكارت الكحلي بتاخد العمق من غير شغل شاشة شاشة.
            background = Depth.cardBg(
                ctx,
                top = 0xFF1A2E48.toInt(),
                bottom = NAVY_ROW,
                strokeColor = goldA(70)
            )
            clipToOutline = true
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(ctx, 2) }
        }
        rows.forEachIndexed { i, r ->
            if (i > 0) c.addView(hairline(ctx, NAVY_LINE))
            c.addView(r)
        }
        return c
    }

    /** معين ذهبي رفيع برقم جواه — زخرفة الصفوف في التصميم المعتمد. */
    fun goldDiamond(ctx: Context, label: String, sizeDp: Int = 28): FrameLayout {
        val s = dp(ctx, sizeDp)
        val box = FrameLayout(ctx).apply { layoutParams = LinearLayout.LayoutParams(s, s) }
        val inner = s - dp(ctx, 9)
        box.addView(View(ctx).apply {
            background = GradientDrawable().apply {
                cornerRadius = dpf(ctx, 3f)
                setColor(Color.TRANSPARENT)
                setStroke(dp(ctx, 1).coerceAtLeast(1), goldA(190))
            }
            rotation = 45f
            layoutParams = FrameLayout.LayoutParams(inner, inner, Gravity.CENTER)
        })
        box.addView(text(ctx, label, 9f, GOLD).apply { gravity = Gravity.CENTER })
        return box
    }

    /**
     * ٢٦ ديسمبر ٢٠٢٦ — **كل باب كارت طاير لوحده** (المرجع v16): برواز ذهبي وحواف محفورة
     * وظلّين، والمسافة بين الكروت ٣٠px ≈ ١١dp. الكارت الواحد بصفوف بخطوط فاصلة كان
     * شكل قديم؛ التصميم المعتمد كارت لكل صف.
     */
    fun creamCardsOfRows(ctx: Context, rows: List<View>): LinearLayout {
        val box = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        rows.forEach { r ->
            val c = card(ctx)
            c.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dpf(ctx, 9.45f).toInt() }
            c.addView(r)
            box.addView(c)
        }
        return box
    }

    fun creamCardOfRows(ctx: Context, rows: List<View>): LinearLayout {
        val c = card(ctx)
        rows.forEachIndexed { i, r ->
            if (i > 0) c.addView(hairline(ctx, goldA(60)))
            c.addView(r)
        }
        return c
    }

    fun darkCardOfRows(ctx: Context, rows: List<View>): LinearLayout {
        val c = darkCard(ctx)
        rows.forEachIndexed { i, r ->
            if (i > 0) c.addView(hairline(ctx, goldA(33)))
            c.addView(r)
        }
        return c
    }

    /** عنوان قسم في المزيد: أخضر باهت مش ذهبي (.mrx-sec). */
    fun sectionMuted(ctx: Context, label: String): TextView = text(ctx, label, 10.5f, 0xFFA8B0C4.toInt()).apply {
        setPadding(dp(ctx, 4), dp(ctx, 12), dp(ctx, 4), dp(ctx, 6))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    fun card(ctx: Context): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        // التدرّج اللي وصفه تعليق الملف من الأول رجع هنا (١٧ ديسمبر ٢٠٢٦) — مشتقًّا من
        // الأربعة المعتمدين: كريمي مفتَّح فوق، كريمي دافي تحت، وظل ناعم تحته.
        // ٢٦ ديسمبر ٢٠٢٦ — كارت v20 (مقاس بالبكسل من صورة المستخدم): حافة محفورة
        // (#1F1E1A + خط نور #E8E7E3)، جسم #F4F3EF→#D2C7B5، وظلّين. مفيش ذهبي على الكارت.
        background = V20CardDrawable(ctx)
        // `clipToOutline` مقفولة: الظل بيترسم بره حدود الكارت (تلات ظلال)، والقص على
        // شكل الحدود كان هيقطعه عند الحافة.
        clipToOutline = false
        // الكارت والصفوف لازم يبقوا RTL صريحين: الأيقونة/الشيك على اليمين والنص بعده،
        // مش معتمدين على وراثة الاتجاه من الأب (اتقاس: طلعوا شمال في شاشة «الموقع»).
        layoutDirection = View.LAYOUT_DIRECTION_RTL
        elevation = dpf(ctx, 5f)
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(ctx, 12) }
    }

    fun hairline(ctx: Context, colorArgb: Int = goldA(33)): View = View(ctx).apply {
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 1).coerceAtLeast(1)
        )
        setBackgroundColor(colorArgb)
    }

    /** دائرة الأيقونة الخضراء (.ico): ٣٢dp. */
    /**
     * ٢٦ ديسمبر ٢٠٢٦ — **الدايرة الكحلي بالمرجع v9:** حلقة ذهبية معدنية (تدرّج فاتح
     * فوق → غامق تحت) حوالين وش كحلي `#1F3B6F`، والدايرة طالعة من الكارت بظلّين
     * (قريب ٦٠٪ وبعيد ٤٠٪). القطر ٣٥dp والأيقونة جوّاها كريمي.
     */
    fun iconCircle(ctx: Context, res: Int, sizeDp: Int = 35, glyphDp: Int = 18): View =
        SphereBall(ctx, res, sizeDp, glyphDp)

    fun chevron(ctx: Context): TextView = text(ctx, "\u2039", 20f, CHEV, gravity = Gravity.CENTER).apply {
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    fun soonChip(ctx: Context, label: String = "قريبًا"): TextView = text(ctx, label, 9f, GOLD2).apply {
        setPadding(dp(ctx, 7), dp(ctx, 2), dp(ctx, 7), dp(ctx, 2))
        background = GradientDrawable().apply {
            cornerRadius = dpf(ctx, 7f)
            setColor(Color.TRANSPARENT)
            setStroke(dp(ctx, 1).coerceAtLeast(1), goldA(115))
        }
    }

    /**
     * صف في كارت: أيقونة يمين، عنوان، سطر وصف، وسهم (أو شيب «قريبًا» لو مش جاهز).
     * `onClick == null` معناها الصف مش قابل للضغط — والتصميم بيمنع سهم على صف ميت.
     */
    fun row(
        ctx: Context,
        iconRes: Int,
        title: String,
        sub: String? = null,
        soon: Boolean = false,
        trailing: String? = null,
        // ٢٦ ديسمبر ٢٦٢٦ — الكارت الكريمي (التصميم المعتمد: كروت كريمي على كحلي).
        // نفس الصف بألوان نص غامقة؛ الافتراضي (false) بيفضل ألوان الكارت الكحلي.
        // **قبل `onClick` بالقصد**: `onClick` هو آخر باراميتر عشان يفضل ياخد اللامدا
        // الأخيرة في كل الاستدعاءات القديمة.
        onCream: Boolean = false,
        // ٢٦ ديسمبر ٢٠٢٦ — الصف الكحلي (الشكل النهائي المعتمد): نص فاتح على `#14263C`،
        // ومعه معين ذهبي برقم اختياري (`badge`) زي التصميم.
        onNavy: Boolean = false,
        badge: String? = null,
        onClick: (() -> Unit)? = null
    ): LinearLayout {
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            gravity = Gravity.CENTER_VERTICAL
            // ٢٦ ديسمبر ٢٠٢٦ — الحشو من `fix3` بالبكسل: النص على ٢٦px من حرف جسم الكارت
            // (قياس على الهيرو: ٨٢ من ٥٧ و٩٩٦ من ١٠٢٢). جسم الكارت نفسه متزحزح ٩px
            // بمساحة الظل، فحشو الـView = ٩ + ٢٦ = ٣٥px ≈ ١٢٫٧dp → ١٣dp.
            setPadding(dp(ctx, 13), dp(ctx, 11), dp(ctx, 13), dp(ctx, 11))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
            if (onClick != null && !soon) {
                isClickable = true
                setOnClickListener { try { onClick() } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) } }
            }
        }
        // التصميم المعتمد: الصف الكحلي بمعين ذهبي برقم، مش دايرة أيقونة.
        if (badge != null) row.addView(goldDiamond(ctx, badge))
        else row.addView(iconCircle(ctx, iconRes))
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                .apply { marginStart = dp(ctx, 11) }
        }
        box.addView(text(ctx, title, 13.5f, if (onCream) 0xFF10233F.toInt() else if (onNavy) 0xFFF2EEE2.toInt() else if (soon) 0xFF9AA3B8.toInt() else 0xFFE8E4D8.toInt(), bold = true))
        if (!sub.isNullOrBlank()) box.addView(text(ctx, sub, 9.5f, if (onCream) 0xFF6E5F3A.toInt() else if (onNavy) 0xFF9FB0C8.toInt() else 0xFFA8B0C4.toInt()).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(0, dp(ctx, 2), 0, 0)
        })
        row.addView(box)
        when {
            soon -> row.addView(soonChip(ctx))
            !trailing.isNullOrBlank() -> row.addView(text(ctx, trailing, 11f, GOLD2).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginStart = dp(ctx, 6) }
            })
            onClick != null -> row.addView(chevron(ctx))
        }
        return row
    }

    /** مجموعة صفوف في كارت واحد، بخط شعرة بينهم (.mrx-row + .mrx-row). */
    fun cardOfRows(ctx: Context, rows: List<View>): LinearLayout {
        val c = card(ctx)
        rows.forEachIndexed { i, r ->
            if (i > 0) c.addView(hairline(ctx, goldA(33)))
            c.addView(r)
        }
        return c
    }

    /** شريط تقدّم من شرائح (.bars). */
    fun bars(ctx: Context, done: Int, total: Int): LinearLayout {
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(ctx, 6) }
        }
        if (total <= 0) return box
        for (i in 0 until total) {
            val bar = View(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(0, dp(ctx, 4), 1f)
                    .apply { if (i > 0) marginStart = dp(ctx, 3) }
                background = GradientDrawable().apply {
                    cornerRadius = dpf(ctx, 3f)
                    if (i < done) setColors(intArrayOf(0xFFC9A328.toInt(), GOLD2))
                    else setColor(goldA(41))
                }
            }
            box.addView(bar)
        }
        return box
    }

    /** شريط تقدّم متصل (.prog في التصميم). */
    fun progress(ctx: Context, fraction: Float): FrameLayout {
        val h = dp(ctx, 3)
        return FrameLayout(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, h
            ).apply { topMargin = dp(ctx, 8) }
            background = GradientDrawable().apply { cornerRadius = dpf(ctx, 2f); setColor(goldA(51)) }
            addView(View(ctx).apply {
                background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(0xFFC9A328.toInt(), GOLD2)).apply {
                    cornerRadius = dpf(ctx, 2f)
                }
                layoutParams = FrameLayout.LayoutParams(
                    (fraction.coerceIn(0f, 1f) * 240 * ctx.resources.displayMetrics.density).toInt().coerceAtLeast(dp(ctx, 2)), h
                )
            })
        }
    }

    /**
     * شريط تقدّم **بيتقاس على عرض حاويته** (مش عرض ثابت زي progress).
     * لازم في كروت الشبكة الضيقة: progress بيرسم عرضه بالـdp فيطلع خارج الكارت.
     */
    fun bar(ctx: Context, fraction: Float, heightDp: Int = 5): View {
        val f = fraction.coerceIn(0f, 1f)
        val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = goldA(46); style = Paint.Style.FILL }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = GOLD; style = Paint.Style.FILL }
        return object : View(ctx) {
            override fun onDraw(canvas: Canvas) {
                val h = height.toFloat()
                val r = h / 2f
                val w = width.toFloat()
                canvas.drawRoundRect(RectF(0f, 0f, w, h), r, r, track)
                if (f > 0f) canvas.drawRoundRect(RectF(0f, 0f, (w * f).coerceAtLeast(h), h), r, r, fill)
            }
        }
    }

    /** تبويبات على شكل حبّة (.tabs). */
    fun pillTabs(ctx: Context, labels: List<String>, selected: Int, onPick: (Int) -> Unit): LinearLayout {
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(ctx, 3), dp(ctx, 3), dp(ctx, 3), dp(ctx, 3))
            background = GradientDrawable().apply {
                cornerRadius = dpf(ctx, 19f)
                setColor(0x0AFFFFFF)
                setStroke(dp(ctx, 1).coerceAtLeast(1), goldA(46))
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(ctx, 9) }
        }
        labels.forEachIndexed { i, s ->
            val on = i == selected
            box.addView(text(ctx, s, 12f, if (on) INK else 0xFFB4BCCD.toInt(), bold = on, gravity = Gravity.CENTER).apply {
                layoutParams = LinearLayout.LayoutParams(0, dp(ctx, 28), 1f)
                    .apply { if (i > 0) marginStart = dp(ctx, 3) }
                gravity = Gravity.CENTER
                background = if (on) GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0xFFFCF8EE.toInt(), 0xFFF1E7D0.toInt())
                ).apply { cornerRadius = dpf(ctx, 16f) } else GradientDrawable().apply {
                    cornerRadius = dpf(ctx, 16f); setColor(Color.TRANSPARENT)
                }
                setOnClickListener { try { onPick(i) } catch (e: Throwable) {} }
            })
        }
        return box
    }

    /** حبّة حالة صغيرة (مثل «حاضرة» / «ملوّن»). */
    fun pill(ctx: Context, label: String, on: Boolean): TextView = text(
        ctx, label, 11f, if (on) INK else 0xFF9FA8B8.toInt(), bold = on, gravity = Gravity.CENTER
    ).apply {
        setPadding(dp(ctx, 11), dp(ctx, 5), dp(ctx, 11), dp(ctx, 5))
        background = GradientDrawable().apply {
            cornerRadius = dpf(ctx, 14f)
            if (on) { setColor(CREAM); setStroke(dp(ctx, 1).coerceAtLeast(1), CREAM) }
            else { setColor(0x08FFFFFF); setStroke(dp(ctx, 1).coerceAtLeast(1), goldA(77)) }
        }
    }

    /** جسم صفحة المصحف: إطار ذهبي خارجي + خط داخلي (.mframe/.mframe2). */
    fun mushafFrame(ctx: Context, inner: View): FrameLayout {
        val outer = FrameLayout(ctx).apply {
            background = GradientDrawable().apply {
                cornerRadius = dpf(ctx, 9f)
                setColor(Color.TRANSPARENT)
                setStroke(dp(ctx, 2).coerceAtLeast(1), GOLD)
            }
            setPadding(dp(ctx, 3), dp(ctx, 3), dp(ctx, 3), dp(ctx, 3))
        }
        val in2 = FrameLayout(ctx).apply {
            background = GradientDrawable().apply {
                cornerRadius = dpf(ctx, 7f)
                setColor(Color.TRANSPARENT)
                setStroke(dp(ctx, 1).coerceAtLeast(1), 0xFF6E5F3A.toInt())
            }
            setPadding(dp(ctx, 11), dp(ctx, 6), dp(ctx, 11), dp(ctx, 5))
        }
        in2.addView(inner, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ))
        outer.addView(in2, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ))
        return outer
    }

    /** حقل بحث بنفس لغة التصميم (.search): حبّة كحلية شفافة بحدّ ذهبي رقيق. */
    fun searchField(
        ctx: Context,
        hint: String,
        onText: (String) -> Unit
    ): android.widget.EditText = android.widget.EditText(ctx).apply {
        this.hint = hint
        textSize = 13f
        setSingleLine()
        setTextColor(CREAM)
        setHintTextColor(SUB)
        setPadding(dp(ctx, 14), dp(ctx, 10), dp(ctx, 14), dp(ctx, 10))
        background = GradientDrawable().apply {
            cornerRadius = dpf(ctx, 18f)
            setColor(0x0AFFFFFF)
            setStroke(dp(ctx, 1).coerceAtLeast(1), goldA(56))
        }
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(ctx, 10) }
        addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(s: android.text.Editable?) = onText(s?.toString() ?: "")
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
    }

    /**
     * صف على **الكارت الكريمي** — نصه غامق مش كريمي.
     * `badge` بيترسم في دايرة بحدّ ذهبي (رقم السورة)، و`sub` سطر صغير على الشمال.
     */
    fun creamRow(
        ctx: Context,
        badge: String?,
        title: String,
        sub: String?,
        trailing: String? = null,
        subStrong: Boolean = false,
        onClick: (() -> Unit)? = null
    ): LinearLayout {
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(ctx, 14), dp(ctx, 11), dp(ctx, 14), dp(ctx, 11))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
            if (onClick != null) {
                isClickable = true
                setOnClickListener { try { onClick() } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) } }
            }
        }
        if (!badge.isNullOrBlank()) {
            val s = dp(ctx, 21)
            row.addView(android.widget.FrameLayout(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(s, s)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.TRANSPARENT)
                    setStroke(dp(ctx, 1).coerceAtLeast(1), goldA(140))
                }
                addView(text(ctx, badge, 10.5f, GOLD_TXT, bold = true, gravity = Gravity.CENTER).apply {
                    layoutParams = android.widget.FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER
                    )
                })
            })
        }
        row.addView(text(ctx, title, 13.5f, INK, bold = true).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                .apply { marginStart = if (badge.isNullOrBlank()) 0 else dp(ctx, 9) }
        })
        if (!sub.isNullOrBlank()) row.addView(text(ctx, sub, if (subStrong) 10f else 9.5f, if (subStrong) GREEN else INK2, bold = subStrong).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = dp(ctx, 6) }
        })
        // ٢٤ ديسمبر ٢٠٢٦ — السهم/العلامة في آخر صف كريمي كانوا `GOLD` = ٢٫١٥:١ على الكريمي.
        // الصف ده كريمي دايمًا، فالنص الذهبي هنا `GOLD_INK` (٦٫٣٥:١). عيب واحد في هيلبر
        // واحد بيغطي كل صفوف `creamRow` في التطبيق — مش حالة في كل شاشة.
        if (!trailing.isNullOrBlank()) row.addView(text(ctx, trailing, 14f, GOLD_INK, bold = true).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = dp(ctx, 8) }
        })
        return row
    }

    /** عمود محتوى الشاشة: تمرير + حشو ٤٤px = ١٥dp، زي .content. */
    fun scrollColumn(ctx: Context, bottomDp: Int = 20): LinearLayout {
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(ctx, 15), dp(ctx, 6), dp(ctx, 15), dp(ctx, bottomDp))
        }
        return col
    }
}
