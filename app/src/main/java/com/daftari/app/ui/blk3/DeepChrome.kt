package com.daftari.app.ui.blk3

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * «الطبقة العميقة» — طبقة العرض المشتركة لشاشات 61–79 (تصميم «دفتري»، المقاس 360×780 نقطة).
 *
 * كل القيم (ألوان، مسافات، مقاسات خط) مأخوذة من صور التصميم نفسها بمقاس 1080×2340 بكسل
 * (٣ بكسل لكل نقطة). الملف ده مستقل تمامًا: مفيش أي اعتماد على باقي ملفات المشروع،
 * عشان يفضل شغل نطاقي لوحده والمالك يدمجه من غير تعارضات.
 */
object Deep {

    // ---------- الألوان كما هي في التصميم ----------
    /** خلفية الشاشة (أعلى التدرّج) */
    val NAVY = com.daftari.app.ui.design.DesignTokens.BG
    /** خلفية الشاشة (أسفل التدرّج) */
    const val NAVY_END = 0xFF070D1B.toInt()
    /** الكارت الكريمي */
    val CARD = com.daftari.app.ui.design.DesignTokens.CARD
    /** اللوح الداخلي الفاتح جوه الكارت */
    const val CARD_IN = 0xFFFBF7EE.toInt()
    /** مسار المجموعة المقسّمة (segmented) */
    const val TRACK = 0xFFEBE4D5.toInt()
    /** دائرة الشارة الزرقاء */
    // ٢٣ ديسمبر ٢٠٢٦ — الشارة ذهبية: اللازوردي اتشال من اللوحة (قرار الوالد).
    val BADGE = com.daftari.app.ui.design.DesignTokens.GOLD
    /** الذهبي */
    val GOLD = com.daftari.app.ui.design.DesignTokens.GOLD
    /** نص أساسي على الكريمي */
    const val INK = 0xFF17242E.toInt()
    /** نص ثانوي على الكريمي */
    const val MUTED = 0xFF545B68.toInt()
    /** نص ثانوي على CARD (#F8F1E0) بس — 5.12:1. على CARD_IN استخدم [MUTED]. */
    const val MUTED_SOFT = 0xFF5F6675.toInt()
    /** نص فاتح على الكحلي (العنوان الفرعي) */
    const val ON_DARK = 0xFFE8E1D4.toInt()
    /** نص باهت على الكحلي (سطر التاريخ والملاحظة السفلية) */
    val DIM = com.daftari.app.ui.design.DesignTokens.MUTED
    /** خط فاصل جوه الكارت */
    const val LINE = 0xFFDFDACD.toInt()
    /** شارة محايدة */
    const val PILL_NEUTRAL = 0xFFDFDACD.toInt()
    /** شارة مقبول */
    val PILL_SOFT = com.daftari.app.ui.design.DesignTokens.MUTED
    /** صف متعلّم (خلفية) */
    const val ROW_ON = 0xFFEFEADB.toInt()
    /** مسار شريط التقدّم */
    const val TRACK_BAR = 0xFFD9D1C1.toInt()
    /** خلفية البلاطة جوه الكارت (شبكة الأدوات) */
    const val TILE = 0xFFF1EBDB.toInt()

    // ---------- المسافات ----------
    const val PAGE_H = 10f
    const val CARD_RADIUS = 16f
    const val CARD_PAD = 14f
    const val CARD_GAP = 12f
    const val ROW_V = 3f
    const val BADGE_SIZE = 40f
    const val NAV_INSET = 84f

    fun dp(ctx: Context, v: Float): Int = Math.round(v * ctx.resources.displayMetrics.density)

    fun rtl(v: View): View {
        v.layoutDirection = View.LAYOUT_DIRECTION_RTL
        return v
    }

    private var amiri: Typeface? = null
    private var amiriBold: Typeface? = null
    private var cairo: Typeface? = null
    private var cairoBold: Typeface? = null

    private fun font(ctx: Context, name: String): Typeface? = try {
        val id = ctx.resources.getIdentifier(name, "font", ctx.packageName)
        if (id != 0) ctx.resources.getFont(id) else null
    } catch (e: Throwable) { null }

    /** خط الواجهة (كايرو) */
    fun ui(ctx: Context, bold: Boolean = false): Typeface {
        if (bold) {
            cairoBold?.let { return it }
            val t = font(ctx, "cairo_bold") ?: font(ctx, "cairo") ?: Typeface.DEFAULT_BOLD
            cairoBold = Typeface.create(t, Typeface.BOLD); return cairoBold!!
        }
        cairo?.let { return it }
        cairo = font(ctx, "cairo") ?: Typeface.DEFAULT
        return cairo!!
    }

    /** خط النصوص الشرعية (أميري) */
    fun naskh(ctx: Context, bold: Boolean = false): Typeface {
        if (bold) {
            amiriBold?.let { return it }
            val t = font(ctx, "amiri_bold") ?: font(ctx, "amiri") ?: Typeface.SERIF
            amiriBold = Typeface.create(t, Typeface.BOLD); return amiriBold!!
        }
        amiri?.let { return it }
        amiri = font(ctx, "amiri") ?: Typeface.SERIF
        return amiri!!
    }

    fun tv(ctx: Context, text: String, sp: Float, color: Int, bold: Boolean = false, naskhFont: Boolean = false): TextView =
        TextView(ctx).apply {
            this.text = text
            textSize = sp
            setTextColor(color)
            typeface = if (naskhFont) naskh(ctx, bold) else ui(ctx, bold)
            includeFontPadding = false
            gravity = Gravity.RIGHT
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setLineSpacing(0f, 1.12f)
        }

    // ---------- الخلفية ----------
    /** خلفية الشاشة: تدرّج كحلي + إطار ذهبي رفيع بزوايا دائرية. */
    class Bg(ctx: Context) : View(ctx) {
        private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dp(context, 1f).toFloat()
            color = GOLD
            alpha = 120
        }
        private val gradient = LinearGradient(
            0f, 0f, 0f, 2340f, NAVY, NAVY_END, Shader.TileMode.CLAMP
        )

        override fun onDraw(canvas: Canvas) {
            val p = Paint()
            p.shader = LinearGradient(0f, 0f, 0f, height.toFloat(), NAVY, NAVY_END, Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), p)
            val inset = dp(context, 5f).toFloat()
            val r = RectF(inset, inset, width - inset, height - inset)
            canvas.drawRoundRect(r, dp(context, 14f).toFloat(), dp(context, 14f).toFloat(), stroke)
        }
    }

    // ---------- الصفحة ----------
    /** الصفحة: خلفية + عنوان + محتوى قابل للتمرير + ملاحظة سفلية. */
    class Page(val root: FrameLayout, val col: LinearLayout) {
        fun add(v: View) { col.addView(v) }
    }

    fun page(ctx: Context, title: String, sub: String, date: String, footer: String = ""): Page {
        val root = FrameLayout(ctx)
        root.layoutDirection = View.LAYOUT_DIRECTION_RTL
        root.addView(Bg(ctx), FrameLayout.LayoutParams(-1, -1))
        val scroll = ScrollView(ctx).apply {
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(ctx, PAGE_H), 0, dp(ctx, PAGE_H), dp(ctx, NAV_INSET))
        }
        scroll.addView(col, ViewGroup.LayoutParams(-1, -2))
        root.addView(scroll, FrameLayout.LayoutParams(-1, -1))

        // رأس الشاشة
        val head = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, dp(ctx, 12f), 0, dp(ctx, 8f))
        }
        head.addView(tv(ctx, title, 20f, CARD, bold = true).apply { gravity = Gravity.CENTER })
        if (sub.isNotEmpty()) head.addView(tv(ctx, sub, 11f, ON_DARK).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(ctx, 2f), 0, 0)
        })
        if (date.isNotEmpty()) head.addView(tv(ctx, date, 10f, DIM).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(ctx, 4f), 0, 0)
        })
        col.addView(head)

        val page = Page(root, col)
        if (footer.isNotEmpty()) {
            // الملاحظة السفلية تُضاف في الآخر عبر end()
            pageFooter = footer
        }
        return page
    }

    private var pageFooter: String = ""

    /** يضيف الملاحظة السفلية في آخر المحتوى (تُنادى بعد إضافة كل الكروت). */
    fun end(ctx: Context, p: Page, footer: String) {
        if (footer.isEmpty()) return
        p.col.addView(tv(ctx, footer, 11f, DIM).apply {
            gravity = Gravity.CENTER
            setPadding(dp(ctx, 6f), dp(ctx, 16f), dp(ctx, 6f), dp(ctx, 8f))
        })
    }

    // ---------- الكارت ----------
    fun card(ctx: Context): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        layoutDirection = View.LAYOUT_DIRECTION_RTL
        background = GradientDrawable().apply {
            setColor(CARD)
            cornerRadius = dp(ctx, CARD_RADIUS).toFloat()
            setStroke(dp(ctx, 1f), blend(GOLD, CARD, 0.35f))
        }
        setPadding(dp(ctx, CARD_PAD), dp(ctx, CARD_PAD), dp(ctx, CARD_PAD), dp(ctx, CARD_PAD))
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(ctx, CARD_GAP) }
        elevation = dp(ctx, 2f).toFloat()
    }

    /** كارت بلا حشو داخلي (للبلاطات اللي بتلمس الحواف). */
    fun cardTight(ctx: Context): LinearLayout = card(ctx).apply { setPadding(0, 0, 0, 0) }

    fun blend(a: Int, b: Int, t: Float): Int {
        val ar = Color.red(a); val ag = Color.green(a); val ab = Color.blue(a)
        val br = Color.red(b); val bg = Color.green(b); val bb = Color.blue(b)
        return Color.rgb(
            (ar + (br - ar) * t).toInt(),
            (ag + (bg - ag) * t).toInt(),
            (ab + (bb - ab) * t).toInt()
        )
    }

    /** رأس الكارت: دائرة أيقونة على اليمين + عنوان وسطر توضيحي. */
    fun cardHeader(ctx: Context, icon: Ico.Kind?, title: String, sub: String, titleGold: Boolean = false): LinearLayout {
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(ctx, 10f) }
        }
        val texts = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        texts.addView(tv(ctx, title, 14f, if (titleGold) GOLD else INK, bold = true))
        if (sub.isNotEmpty()) texts.addView(tv(ctx, sub, 10f, MUTED).apply { setPadding(0, dp(ctx, 2f), 0, 0) })
        row.addView(texts)
        if (icon != null) {
            row.addView(badge(ctx, icon), LinearLayout.LayoutParams(dp(ctx, BADGE_SIZE), dp(ctx, BADGE_SIZE)).apply {
                marginStart = dp(ctx, 10f)
            })
        }
        return row
    }

    /** دائرة أيقونة كحلية. */
    fun badge(ctx: Context, icon: Ico.Kind, color: Int = BADGE, iconColor: Int = Color.WHITE): View =
        Ico.badge(ctx, icon, BADGE_SIZE, color, iconColor)

    /** صف عنوان + سطر توضيحي، مع عنصر على الشمال (شارة/مجموعة/مفتاح) وسهم اختياري. */
    fun row(
        ctx: Context,
        title: String,
        sub: String = "",
        accessory: View? = null,
        chevron: Boolean = false,
        chevronLeft: Boolean = false,
        tinted: Boolean = false,
        titleColor: Int = INK
    ): LinearLayout {
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(ctx, 6f), dp(ctx, ROW_V), dp(ctx, 6f), dp(ctx, ROW_V))
            if (tinted) background = GradientDrawable().apply { setColor(ROW_ON); cornerRadius = dp(ctx, 6f).toFloat() }
        }
        if (chevronLeft) row.addView(Ico.view(ctx, Ico.Kind.CHEVRON, 14f, GOLD), LinearLayout.LayoutParams(dp(ctx, 14f), dp(ctx, 14f)).apply {
            marginEnd = dp(ctx, 10f)
        })
        val texts = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        texts.addView(tv(ctx, title, 13f, titleColor, bold = true))
        if (sub.isNotEmpty()) texts.addView(tv(ctx, sub, 10f, MUTED).apply { setPadding(0, dp(ctx, 2f), 0, 0) })
        row.addView(texts)
        if (accessory != null) row.addView(accessory, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(ctx, 10f) })
        if (chevron) row.addView(Ico.view(ctx, Ico.Kind.CHEVRON, 14f, GOLD), LinearLayout.LayoutParams(dp(ctx, 14f), dp(ctx, 14f)).apply {
            marginStart = dp(ctx, 10f)
        })
        return row
    }

    fun divider(ctx: Context, inset: Float = 0f): View = View(ctx).apply {
        setBackgroundColor(LINE)
        layoutParams = LinearLayout.LayoutParams(-1, Math.max(1, dp(ctx, 0.6f))).apply {
            marginStart = dp(ctx, inset); marginEnd = dp(ctx, inset)
        }
    }

    // ---------- الشارات ----------
    enum class PillStyle { NEUTRAL, SOFT, NAVY, GOLD, CREAM }

    fun pill(ctx: Context, text: String, style: PillStyle = PillStyle.NEUTRAL): TextView = TextView(ctx).apply {
        this.text = text
        textSize = 9.5f
        typeface = ui(ctx, true)
        includeFontPadding = false
        gravity = Gravity.CENTER
        setPadding(dp(ctx, 8f), dp(ctx, 3f), dp(ctx, 8f), dp(ctx, 3f))
        when (style) {
            PillStyle.NEUTRAL -> { setTextColor(INK); background = GradientDrawable().apply { setColor(PILL_NEUTRAL); cornerRadius = dp(ctx, 8f).toFloat() } }
            PillStyle.SOFT -> { setTextColor(com.daftari.app.ui.design.DesignTokens.LAPIS); background = GradientDrawable().apply { setColor(PILL_SOFT); cornerRadius = dp(ctx, 8f).toFloat() } }
            PillStyle.NAVY -> { setTextColor(Color.WHITE); background = GradientDrawable().apply { setColor(BADGE); cornerRadius = dp(ctx, 8f).toFloat() } }
            PillStyle.GOLD -> { setTextColor(INK); background = GradientDrawable().apply { setColor(GOLD); cornerRadius = dp(ctx, 8f).toFloat() } }
            PillStyle.CREAM -> { setTextColor(INK); background = GradientDrawable().apply { setColor(CARD_IN); cornerRadius = dp(ctx, 8f).toFloat() } }
        }
    }

    // ---------- المجموعة المقسّمة ----------
    fun segmented(ctx: Context, options: List<String>, selected: Int): LinearLayout {
        val track = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = GradientDrawable().apply { setColor(TRACK); cornerRadius = dp(ctx, 10f).toFloat() }
            setPadding(dp(ctx, 3f), dp(ctx, 3f), dp(ctx, 3f), dp(ctx, 3f))
        }
        options.forEachIndexed { i, label ->
            val on = i == selected
            val cell = TextView(ctx).apply {
                text = label
                textSize = 10f
                typeface = ui(ctx, on)
                includeFontPadding = false
                gravity = Gravity.CENTER
                setPadding(dp(ctx, 10f), dp(ctx, 4f), dp(ctx, 10f), dp(ctx, 4f))
                setTextColor(if (on) Color.WHITE else 0xFF3A3A34.toInt())
                if (on) background = GradientDrawable().apply {
                    setColor(BADGE); cornerRadius = dp(ctx, 8f).toFloat(); setStroke(dp(ctx, 1f), GOLD)
                }
            }
            track.addView(cell, LinearLayout.LayoutParams(-2, -2).apply { if (i > 0) marginEnd = dp(ctx, 2f) })
        }
        return track
    }

    // ---------- المفتاح ----------
    fun toggle(ctx: Context, on: Boolean): View = SwitchView(ctx, on)

    class SwitchView(ctx: Context, private val on: Boolean) : View(ctx) {
        init {
            layoutParams = LinearLayout.LayoutParams(dp(context, 42f), dp(context, 24f))
        }

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            setMeasuredDimension(dp(context, 42f), dp(context, 24f))
        }
        override fun onDraw(canvas: Canvas) {
            val h = height.toFloat(); val w = width.toFloat()
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            p.color = if (on) GOLD else TRACK_BAR
            canvas.drawRoundRect(RectF(0f, 0f, w, h), h / 2f, h / 2f, p)
            val k = h - dp(context, 4f)
            val cx = if (on) w - k / 2f - dp(context, 2f) else k / 2f + dp(context, 2f)
            p.color = if (on) NAVY else 0xFFFBF7EE.toInt()
            canvas.drawCircle(cx, h / 2f, k / 2f, p)
            if (!on) {
                p.style = Paint.Style.STROKE; p.strokeWidth = dp(context, 1f).toFloat(); p.color = TRACK_BAR
                canvas.drawCircle(cx, h / 2f, k / 2f, p)
            }
        }
    }

    // ---------- شريط التقدّم ----------
    fun progress(ctx: Context, fraction: Float, color: Int = GOLD, heightDp: Float = 5f): View = ProgressBar(ctx, fraction, color, heightDp)

    class ProgressBar(ctx: Context, private val fraction: Float, private val color: Int, private val h: Float) : View(ctx) {
        init { layoutParams = LinearLayout.LayoutParams(-1, dp(context, h)) }
        override fun onDraw(canvas: Canvas) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            val hh = height.toFloat()
            p.color = TRACK_BAR
            canvas.drawRoundRect(RectF(0f, 0f, width.toFloat(), hh), hh / 2f, hh / 2f, p)
            p.color = color
            canvas.drawRoundRect(RectF(0f, 0f, width * fraction.coerceIn(0f, 1f), hh), hh / 2f, hh / 2f, p)
        }
    }

    // ---------- زر أساسي ----------
    fun cta(ctx: Context, text: String, icon: Ico.Kind? = null, onClick: (() -> Unit)? = null): LinearLayout {
        val b = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(BADGE); cornerRadius = dp(ctx, 14f).toFloat(); setStroke(dp(ctx, 1f), GOLD)
            }
            layoutParams = LinearLayout.LayoutParams(-1, dp(ctx, 52f))
            isClickable = true
            if (onClick != null) setOnClickListener { onClick() }
        }
        b.addView(tv(ctx, text, 15f, Color.WHITE, bold = true).apply { gravity = Gravity.CENTER })
        if (icon != null) b.addView(Ico.view(ctx, icon, 18f, Color.WHITE), LinearLayout.LayoutParams(dp(ctx, 18f), dp(ctx, 18f)).apply {
            marginEnd = dp(ctx, 8f)
        })
        return b
    }

    /** صف ثلاثة أرقام (إحصاءات أعلى الشاشة). */
    fun stats(ctx: Context, items: List<Triple<String, String, String>>): LinearLayout {
        val c = card(ctx).apply { setPadding(dp(ctx, 8f), dp(ctx, 12f), dp(ctx, 8f), dp(ctx, 12f)) }
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        items.forEach { (label, value, unit) ->
            val cell = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                gravity = Gravity.CENTER_HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            }
            cell.addView(tv(ctx, label, 11f, MUTED).apply { gravity = Gravity.CENTER })
            val line = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                gravity = Gravity.CENTER
                setPadding(0, dp(ctx, 4f), 0, 0)
            }
            line.addView(tv(ctx, value, 17f, INK, bold = true))
            if (unit.isNotEmpty()) line.addView(tv(ctx, unit, 11f, MUTED).apply { setPaddingRelative(dp(ctx, 4f), 0, 0, dp(ctx, 3f)) })
            cell.addView(line)
            row.addView(cell)
        }
        c.addView(row)
        return c
    }

    /** بلاطة أيقونة فوق نص (شبكة الأدوات). */
    fun tile(ctx: Context, icon: Ico.Kind, title: String, sub: String): LinearLayout {
        val t = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            gravity = Gravity.CENTER_HORIZONTAL
            background = GradientDrawable().apply { setColor(TILE); cornerRadius = dp(ctx, 12f).toFloat() }
            setPadding(dp(ctx, 8f), dp(ctx, 12f), dp(ctx, 8f), dp(ctx, 12f))
        }
        t.addView(badge(ctx, icon), LinearLayout.LayoutParams(dp(ctx, 38f), dp(ctx, 38f)))
        t.addView(tv(ctx, title, 13f, INK, bold = true).apply { gravity = Gravity.CENTER; setPadding(0, dp(ctx, 7f), 0, 0) })
        t.addView(tv(ctx, sub, 10f, DIM).apply { gravity = Gravity.CENTER; setPadding(0, dp(ctx, 2f), 0, 0) })
        return t
    }
}

/** أيقونات خطية بسيطة مرسومة بالكود (مفيش ملفات صور). */
object Ico {
    enum class Kind {
        DOC, PENCIL, PALETTE, CUBE, IMAGE, CHART, MOON, SUN, PIN, CLOCK, BELL, BOOK, TARGET,
        CHECK, LINK, LIST, PLUS, PRINTER, SAVE, NAVIGATE, GRID, CHEVRON, DOT, STAR
    }

    fun badge(ctx: Context, kind: Kind, sizeDp: Float, bg: Int, fg: Int): View = Badge(ctx, kind, sizeDp, bg, fg)

    fun view(ctx: Context, kind: Kind, sizeDp: Float, color: Int): View = Glyph(ctx, kind, sizeDp, color)

    class Badge(ctx: Context, private val kind: Kind, private val sizeDp: Float, private val bg: Int, private val fg: Int) : View(ctx) {
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        init { layoutParams = LinearLayout.LayoutParams(Deep.dp(context, sizeDp), Deep.dp(context, sizeDp)) }
        override fun onDraw(canvas: Canvas) {
            fill.color = bg
            canvas.drawCircle(width / 2f, height / 2f, width / 2f, fill)
            val inset = width * 0.28f
            Ico.paint(canvas, kind, inset, inset, width - inset, height - inset, fg, context)
        }
    }

    class Glyph(ctx: Context, private val kind: Kind, private val sizeDp: Float, private val color: Int) : View(ctx) {
        init { layoutParams = LinearLayout.LayoutParams(Deep.dp(context, sizeDp), Deep.dp(context, sizeDp)) }
        override fun onDraw(canvas: Canvas) {
            paint(canvas, kind, 0f, 0f, width.toFloat(), height.toFloat(), color, context)
        }
    }

    /** يرسم الأيقونة داخل مستطيل (l,t,r,b) بمقاس ثابت. */
    fun paint(canvas: Canvas, kind: Kind, l: Float, t: Float, r: Float, b: Float, color: Int, ctx: Context) {
        val w = r - l; val h = b - t
        val s = Math.min(w, h)
        val ox = l + (w - s) / 2f; val oy = t + (h - s) / 2f
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = Math.max(1.4f, s * 0.075f)
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        fun x(f: Float) = ox + s * f
        fun y(f: Float) = oy + s * f
        val path = Path()
        when (kind) {
            Kind.DOC -> {
                path.addRoundRect(RectF(x(0.24f), y(0.16f), x(0.76f), y(0.84f)), s * 0.08f, s * 0.08f, Path.Direction.CW)
                canvas.drawPath(path, p)
                for (i in 0..2) canvas.drawLine(x(0.36f), y(0.34f + i * 0.14f), x(0.64f), y(0.34f + i * 0.14f), p)
            }
            Kind.PENCIL -> {
                canvas.drawLine(x(0.30f), y(0.70f), x(0.70f), y(0.30f), p)
                canvas.drawLine(x(0.30f), y(0.70f), x(0.24f), y(0.78f), p)
                canvas.drawLine(x(0.24f), y(0.78f), x(0.34f), y(0.76f), p)
                canvas.drawLine(x(0.62f), y(0.24f), x(0.76f), y(0.38f), p)
            }
            Kind.PALETTE -> {
                canvas.drawCircle(x(0.5f), y(0.5f), s * 0.26f, p)
                canvas.drawCircle(x(0.5f), y(0.78f), s * 0.06f, p)
            }
            Kind.CUBE -> {
                path.moveTo(x(0.5f), y(0.18f)); path.lineTo(x(0.80f), y(0.34f)); path.lineTo(x(0.80f), y(0.66f))
                path.lineTo(x(0.5f), y(0.82f)); path.lineTo(x(0.20f), y(0.66f)); path.lineTo(x(0.20f), y(0.34f)); path.close()
                canvas.drawPath(path, p)
                canvas.drawLine(x(0.5f), y(0.18f), x(0.5f), y(0.50f), p)
                canvas.drawLine(x(0.5f), y(0.50f), x(0.20f), y(0.34f), p)
                canvas.drawLine(x(0.5f), y(0.50f), x(0.80f), y(0.34f), p)
            }
            Kind.IMAGE -> {
                path.addRoundRect(RectF(x(0.18f), y(0.24f), x(0.82f), y(0.76f)), s * 0.08f, s * 0.08f, Path.Direction.CW)
                canvas.drawPath(path, p)
                canvas.drawCircle(x(0.36f), y(0.40f), s * 0.06f, p)
                path.reset(); path.moveTo(x(0.22f), y(0.72f)); path.lineTo(x(0.44f), y(0.50f)); path.lineTo(x(0.62f), y(0.66f)); path.lineTo(x(0.72f), y(0.56f)); path.lineTo(x(0.80f), y(0.64f))
                canvas.drawPath(path, p)
            }
            Kind.CHART -> {
                canvas.drawLine(x(0.22f), y(0.78f), x(0.22f), y(0.24f), p)
                canvas.drawLine(x(0.22f), y(0.78f), x(0.80f), y(0.78f), p)
                canvas.drawLine(x(0.36f), y(0.60f), x(0.52f), y(0.42f), p)
                canvas.drawLine(x(0.52f), y(0.42f), x(0.66f), y(0.54f), p)
            }
            Kind.MOON -> {
                val outer = Path().apply { addCircle(x(0.52f), y(0.5f), s * 0.28f, Path.Direction.CW) }
                val inner = Path().apply { addCircle(x(0.64f), y(0.46f), s * 0.24f, Path.Direction.CW) }
                outer.op(inner, Path.Op.DIFFERENCE)
                val fp = Paint(p).apply { style = Paint.Style.FILL }
                canvas.drawPath(outer, fp)
            }
            Kind.SUN -> {
                canvas.drawCircle(x(0.5f), y(0.5f), s * 0.18f, p)
                for (i in 0 until 8) {
                    val a = Math.toRadians((i * 45).toDouble())
                    val cx = x(0.5f) + (s * 0.32f * Math.cos(a)).toFloat()
                    val cy = y(0.5f) + (s * 0.32f * Math.sin(a)).toFloat()
                    val dx = x(0.5f) + (s * 0.24f * Math.cos(a)).toFloat()
                    val dy = y(0.5f) + (s * 0.24f * Math.sin(a)).toFloat()
                    canvas.drawLine(dx, dy, cx, cy, p)
                }
            }
            Kind.PIN -> {
                path.moveTo(x(0.5f), y(0.82f))
                path.cubicTo(x(0.24f), y(0.56f), x(0.26f), y(0.20f), x(0.5f), y(0.20f))
                path.cubicTo(x(0.74f), y(0.20f), x(0.76f), y(0.56f), x(0.5f), y(0.82f))
                canvas.drawPath(path, p)
                canvas.drawCircle(x(0.5f), y(0.40f), s * 0.07f, p)
            }
            Kind.CLOCK -> {
                canvas.drawCircle(x(0.5f), y(0.5f), s * 0.30f, p)
                canvas.drawLine(x(0.5f), y(0.5f), x(0.5f), y(0.32f), p)
                canvas.drawLine(x(0.5f), y(0.5f), x(0.64f), y(0.56f), p)
            }
            Kind.BELL -> {
                path.moveTo(x(0.28f), y(0.66f))
                path.lineTo(x(0.28f), y(0.46f))
                path.cubicTo(x(0.28f), y(0.26f), x(0.72f), y(0.26f), x(0.72f), y(0.46f))
                path.lineTo(x(0.72f), y(0.66f))
                path.close()
                canvas.drawPath(path, p)
                canvas.drawLine(x(0.22f), y(0.68f), x(0.78f), y(0.68f), p)
                path.reset(); path.addArc(RectF(x(0.42f), y(0.68f), x(0.58f), y(0.80f)), 0f, 180f)
                canvas.drawPath(path, p)
            }
            Kind.BOOK -> {
                path.addRoundRect(RectF(x(0.24f), y(0.18f), x(0.76f), y(0.82f)), s * 0.06f, s * 0.06f, Path.Direction.CW)
                canvas.drawPath(path, p)
                canvas.drawLine(x(0.36f), y(0.18f), x(0.36f), y(0.82f), p)
            }
            Kind.TARGET -> {
                canvas.drawCircle(x(0.5f), y(0.5f), s * 0.30f, p)
                canvas.drawCircle(x(0.5f), y(0.5f), s * 0.16f, p)
                canvas.drawCircle(x(0.5f), y(0.5f), s * 0.04f, p)
            }
            Kind.CHECK -> {
                path.moveTo(x(0.28f), y(0.52f)); path.lineTo(x(0.44f), y(0.68f)); path.lineTo(x(0.74f), y(0.34f))
                canvas.drawPath(path, p)
            }
            Kind.LINK -> {
                canvas.drawCircle(x(0.36f), y(0.42f), s * 0.13f, p)
                canvas.drawCircle(x(0.64f), y(0.58f), s * 0.13f, p)
                canvas.drawLine(x(0.44f), y(0.48f), x(0.56f), y(0.52f), p)
            }
            Kind.LIST -> {
                for (i in 0..2) {
                    canvas.drawCircle(x(0.28f), y(0.30f + i * 0.20f), s * 0.045f, p)
                    canvas.drawLine(x(0.40f), y(0.30f + i * 0.20f), x(0.74f), y(0.30f + i * 0.20f), p)
                }
            }
            Kind.PLUS -> {
                canvas.drawLine(x(0.5f), y(0.26f), x(0.5f), y(0.74f), p)
                canvas.drawLine(x(0.26f), y(0.5f), x(0.74f), y(0.5f), p)
            }
            Kind.PRINTER -> {
                path.addRoundRect(RectF(x(0.22f), y(0.42f), x(0.78f), y(0.70f)), s * 0.06f, s * 0.06f, Path.Direction.CW)
                canvas.drawPath(path, p)
                canvas.drawRect(x(0.32f), y(0.20f), x(0.68f), y(0.42f), p)
                canvas.drawRect(x(0.32f), y(0.62f), x(0.68f), y(0.80f), p)
            }
            Kind.SAVE -> {
                path.addRoundRect(RectF(x(0.22f), y(0.22f), x(0.78f), y(0.78f)), s * 0.08f, s * 0.08f, Path.Direction.CW)
                canvas.drawPath(path, p)
                canvas.drawRect(x(0.34f), y(0.24f), x(0.66f), y(0.42f), p)
                canvas.drawRect(x(0.34f), y(0.58f), x(0.66f), y(0.76f), p)
            }
            Kind.NAVIGATE -> {
                path.moveTo(x(0.24f), y(0.30f)); path.lineTo(x(0.76f), y(0.50f)); path.lineTo(x(0.24f), y(0.70f))
                path.lineTo(x(0.36f), y(0.50f)); path.close()
                canvas.drawPath(path, p)
            }
            Kind.GRID -> {
                for (i in 0..1) for (j in 0..1) {
                    path.reset()
                    path.addRoundRect(RectF(x(0.24f + i * 0.28f), y(0.24f + j * 0.28f), x(0.48f + i * 0.28f), y(0.48f + j * 0.28f)), s * 0.05f, s * 0.05f, Path.Direction.CW)
                    canvas.drawPath(path, p)
                }
            }
            Kind.CHEVRON -> {
                path.moveTo(x(0.60f), y(0.28f)); path.lineTo(x(0.38f), y(0.50f)); path.lineTo(x(0.60f), y(0.72f))
                canvas.drawPath(path, p)
            }
            Kind.DOT -> {
                p.style = Paint.Style.FILL
                canvas.drawCircle(x(0.5f), y(0.5f), s * 0.14f, p)
            }
            Kind.STAR -> {
                path.moveTo(x(0.5f), y(0.22f)); path.lineTo(x(0.60f), y(0.44f)); path.lineTo(x(0.82f), y(0.46f))
                path.lineTo(x(0.65f), y(0.60f)); path.lineTo(x(0.70f), y(0.80f)); path.lineTo(x(0.5f), y(0.68f))
                path.lineTo(x(0.30f), y(0.80f)); path.lineTo(x(0.35f), y(0.60f)); path.lineTo(x(0.18f), y(0.46f))
                path.lineTo(x(0.40f), y(0.44f)); path.close()
                canvas.drawPath(path, p)
            }
        }
    }
}
