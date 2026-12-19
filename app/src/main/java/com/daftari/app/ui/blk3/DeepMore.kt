package com.daftari.app.ui.blk3

import com.daftari.app.ui.design.ScopedPalette

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/**
 * مكوّنات إضافية للشاشات 61–79: صفوف بقيمة، مجموعة عريضة، صندوق فاضي، زر متقطّع،
 * بلاطات الرسم، ومربّع الاختيار. كلها بنفس رموز «الطبقة العميقة».
 */
object DeepX {

    /** صف بعنوان على اليمين وقيمة على الشمال. */
    fun rowValue(ctx: Context, title: String, value: String, tinted: Boolean = false, titleColor: Int = Deep.INK): LinearLayout {
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(Deep.dp(ctx, 6f), Deep.dp(ctx, 3f), Deep.dp(ctx, 6f), Deep.dp(ctx, 3f))
            if (tinted) background = GradientDrawable().apply { setColor(Deep.ROW_ON); cornerRadius = Deep.dp(ctx, 6f).toFloat() }
        }
        row.addView(Deep.tv(ctx, title, 13f, titleColor, bold = true), LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(Deep.tv(ctx, value, 12f, if (tinted) Deep.BADGE else Deep.INK, bold = tinted))
        return row
    }

    /** مجموعة عريضة على خلفية الشاشة (زي تابات «الكل/نشطة/مكتملة»). */
    fun segWide(ctx: Context, options: List<String>, selected: Int): LinearLayout {
        val track = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = GradientDrawable().apply { setColor(Deep.CARD); cornerRadius = Deep.dp(ctx, 12f).toFloat() }
            setPadding(Deep.dp(ctx, 4f), Deep.dp(ctx, 4f), Deep.dp(ctx, 4f), Deep.dp(ctx, 4f))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = Deep.dp(ctx, Deep.CARD_GAP) }
        }
        options.forEachIndexed { i, label ->
            val on = i == selected
            val cell = TextView(ctx).apply {
                text = label
                textSize = 12f
                typeface = Deep.ui(ctx, on)
                includeFontPadding = false
                gravity = Gravity.CENTER
                setPadding(0, Deep.dp(ctx, 7f), 0, Deep.dp(ctx, 7f))
                setTextColor(if (on) Deep.INK else Deep.MUTED)
                if (on) background = GradientDrawable().apply {
                    setColor(Deep.CARD_IN); cornerRadius = Deep.dp(ctx, 9f).toFloat(); setStroke(Deep.dp(ctx, 1f), Deep.blend(Deep.GOLD, Deep.CARD, 0.45f))
                }
            }
            track.addView(cell, LinearLayout.LayoutParams(0, -2, 1f).apply { if (i > 0) marginEnd = Deep.dp(ctx, 3f) })
        }
        return track
    }

    /** صندوق فاضي متقطّع الحواف. */
    fun emptyBox(ctx: Context, title: String, sub: String, icon: Ico.Kind? = Ico.Kind.DOC, heightDp: Float = 0f): LinearLayout {
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            gravity = Gravity.CENTER
            background = DashedDrawable(Deep.CARD_IN, Deep.blend(Deep.GOLD, Deep.CARD, 0.5f), Deep.dp(ctx, 10f).toFloat())
            setPadding(Deep.dp(ctx, 12f), Deep.dp(ctx, 16f), Deep.dp(ctx, 12f), Deep.dp(ctx, 16f))
            if (heightDp > 0f) layoutParams = LinearLayout.LayoutParams(-1, Deep.dp(ctx, heightDp))
        }
        if (icon != null) box.addView(Ico.view(ctx, icon, 22f, Deep.GOLD), LinearLayout.LayoutParams(Deep.dp(ctx, 22f), Deep.dp(ctx, 22f)))
        box.addView(Deep.tv(ctx, title, 13f, Deep.INK, bold = true).apply {
            gravity = Gravity.CENTER; setPadding(0, Deep.dp(ctx, 8f), 0, 0)
        })
        if (sub.isNotEmpty()) box.addView(Deep.tv(ctx, sub, 10f, Deep.MUTED).apply {
            gravity = Gravity.CENTER; setPadding(0, Deep.dp(ctx, 4f), 0, 0)
        })
        return box
    }

    /** زر بحواف متقطّعة (زي «هدف جديد»). */
    fun dashedBtn(ctx: Context, text: String, icon: Ico.Kind? = Ico.Kind.PLUS): LinearLayout {
        val b = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            gravity = Gravity.CENTER
            background = DashedDrawable(Deep.NAVY, Deep.blend(Deep.GOLD, Deep.NAVY, 0.15f), Deep.dp(ctx, 12f).toFloat())
            layoutParams = LinearLayout.LayoutParams(-1, Deep.dp(ctx, 54f)).apply { bottomMargin = Deep.dp(ctx, Deep.CARD_GAP) }
        }
        b.addView(Deep.tv(ctx, text, 14f, Deep.GOLD, bold = true).apply { gravity = Gravity.CENTER })
        if (icon != null) b.addView(Ico.view(ctx, icon, 16f, Deep.GOLD), LinearLayout.LayoutParams(Deep.dp(ctx, 16f), Deep.dp(ctx, 16f)).apply {
            marginEnd = Deep.dp(ctx, 8f)
        })
        return b
    }

    /** مربّع اختيار العمل (معلّم = كحلي بعلامة صح). */
    fun checkBox(ctx: Context, on: Boolean, sizeDp: Float = 22f): View = CheckBoxView(ctx, on, sizeDp)

    class CheckBoxView(ctx: Context, private val on: Boolean, private val size: Float) : View(ctx) {
        init { layoutParams = LinearLayout.LayoutParams(Deep.dp(context, size), Deep.dp(context, size)) }
        override fun onDraw(canvas: Canvas) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            val r = RectF(0f, 0f, width.toFloat(), height.toFloat())
            val rr = Deep.dp(context, 6f).toFloat()
            if (on) {
                p.color = Deep.BADGE; canvas.drawRoundRect(r, rr, rr, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = Deep.dp(context, 1f).toFloat(); p.color = Deep.GOLD
                canvas.drawRoundRect(r, rr, rr, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = width * 0.10f; p.strokeCap = Paint.Cap.ROUND
                p.color = Color.WHITE
                val path = Path()
                path.moveTo(width * 0.26f, height * 0.52f); path.lineTo(width * 0.44f, height * 0.70f); path.lineTo(width * 0.76f, height * 0.32f)
                canvas.drawPath(path, p)
            } else {
                p.style = Paint.Style.STROKE; p.strokeWidth = Deep.dp(context, 1.2f).toFloat(); p.color = Deep.TRACK_BAR
                canvas.drawRoundRect(r, rr, rr, p)
            }
        }
    }

    /** بلاطة صورة: تدرّج + زخرفة هندسية (بلا أي صورة ذات روح). */
    fun artTile(ctx: Context, motif: Int, top: Int, bottom: Int): View = ArtTile(ctx, motif, top, bottom)

    class ArtTile(ctx: Context, private val motif: Int, private val top: Int, private val bottom: Int) : View(ctx) {
        init { minimumHeight = Deep.dp(context, 60f) }
        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            val rect = RectF(0f, 0f, w, h)
            val rr = Deep.dp(context, 10f).toFloat()
            p.shader = android.graphics.LinearGradient(0f, 0f, 0f, h, top, bottom, android.graphics.Shader.TileMode.CLAMP)
            canvas.drawRoundRect(rect, rr, rr, p)
            p.shader = null
            p.color = ScopedPalette.GOLD
            p.alpha = 255
            when (motif) {
                0 -> { // قبة
                    val r = RectF(w * 0.28f, h * 0.42f, w * 0.72f, h * 0.92f)
                    canvas.drawRoundRect(r, w * 0.22f, w * 0.22f, p)
                    canvas.drawRect(w * 0.26f, h * 0.86f, w * 0.74f, h * 0.94f, p)
                }
                1 -> { // محراب
                    val r = RectF(w * 0.30f, h * 0.34f, w * 0.70f, h * 0.90f)
                    canvas.drawRoundRect(r, w * 0.20f, w * 0.20f, p)
                    canvas.drawRect(w * 0.12f, h * 0.40f, w * 0.18f, h * 0.92f, p)
                    canvas.drawRect(w * 0.82f, h * 0.40f, w * 0.88f, h * 0.92f, p)
                }
                2 -> { // هلال
                    val outer = Path()
                    outer.addCircle(w * 0.52f, h * 0.55f, Math.min(w, h) * 0.26f, Path.Direction.CW)
                    canvas.drawPath(outer, p)
                    p.xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR)
                    val cut = Path()
                    cut.addCircle(w * 0.42f, h * 0.48f, Math.min(w, h) * 0.24f, Path.Direction.CW)
                    canvas.drawPath(cut, p)
                    p.xfermode = null
                }
                3 -> { // منبر
                    canvas.drawRect(w * 0.26f, h * 0.30f, w * 0.74f, h * 0.42f, p)
                    canvas.drawRect(w * 0.30f, h * 0.46f, w * 0.70f, h * 0.58f, p)
                    canvas.drawRect(w * 0.34f, h * 0.62f, w * 0.66f, h * 0.74f, p)
                }
                4 -> { // معيّنات
                    var y = 0f; var row = 0
                    while (y < h) {
                        var x = if (row % 2 == 0) 0f else w * 0.12f
                        while (x < w) {
                            val path = Path()
                            path.moveTo(x + w * 0.12f, y); path.lineTo(x + w * 0.24f, y + h * 0.12f)
                            path.lineTo(x + w * 0.12f, y + h * 0.24f); path.lineTo(x, y + h * 0.12f); path.close()
                            canvas.drawPath(path, p)
                            x += w * 0.24f
                        }
                        y += h * 0.24f; row++
                    }
                }
                else -> { // ثمانية
                    val path = Path()
                    val cx = w / 2f; val cy = h / 2f; val r1 = Math.min(w, h) * 0.30f
                    for (i in 0 until 8) {
                        val a = Math.toRadians((i * 45).toDouble())
                        val px = cx + (r1 * Math.cos(a)).toFloat(); val py = cy + (r1 * Math.sin(a)).toFloat()
                        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    }
                    path.close(); canvas.drawPath(path, p)
                }
            }
        }
    }

    /** بلاطة رسم بياني: 0 خط، 1 أعمدة، 2 أشرطة، 3 دونات. */
    fun chartTile(ctx: Context, kind: Int): View = ChartTile(ctx, kind)

    class ChartTile(ctx: Context, private val kind: Int) : View(ctx) {
        init { minimumHeight = Deep.dp(context, 60f) }
        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            p.color = Deep.CARD_IN
            canvas.drawRoundRect(RectF(0f, 0f, w, h), Deep.dp(context, 10f).toFloat(), Deep.dp(context, 10f).toFloat(), p)
            val pad = w * 0.12f
            when (kind) {
                0 -> {
                    val xs = floatArrayOf(pad, w * 0.34f, w * 0.50f, w * 0.68f, w * 0.88f - pad)
                    val ys = floatArrayOf(h * 0.74f, h * 0.56f, h * 0.66f, h * 0.34f, h * 0.26f)
                    val area = Path()
                    area.moveTo(xs[0], h * 0.88f)
                    for (i in xs.indices) area.lineTo(xs[i], ys[i])
                    area.lineTo(xs[xs.size - 1], h * 0.88f); area.close()
                    p.color = Deep.blend(Deep.GOLD, Deep.CARD_IN, 0.80f)
                    canvas.drawPath(area, p)
                    p.style = Paint.Style.STROKE; p.strokeWidth = Deep.dp(context, 2.4f).toFloat(); p.color = Deep.GOLD
                    val line = Path()
                    for (i in xs.indices) { if (i == 0) line.moveTo(xs[i], ys[i]) else line.lineTo(xs[i], ys[i]) }
                    canvas.drawPath(line, p)
                    p.style = Paint.Style.FILL; p.color = Deep.BADGE
                    for (i in xs.indices) canvas.drawCircle(xs[i], ys[i], Deep.dp(context, 3f).toFloat(), p)
                    p.color = Deep.TRACK_BAR
                    canvas.drawRect(pad, h * 0.88f, w - pad, h * 0.90f, p)
                }
                1 -> {
                    val bars = floatArrayOf(0.44f, 0.66f, 0.30f, 0.58f, 0.40f)
                    val colors = intArrayOf(Deep.GOLD, Deep.GOLD, Deep.blend(Deep.GOLD, Deep.CARD_IN, 0.55f), Deep.BADGE, Deep.blend(Deep.BADGE, Deep.CARD_IN, 0.45f))
                    val bw = (w - 2 * pad) / (bars.size * 1.7f)
                    for (i in bars.indices) {
                        val x = pad + i * bw * 1.7f
                        p.color = colors[i]
                        canvas.drawRoundRect(RectF(x, h * 0.86f - h * 0.66f * bars[i], x + bw, h * 0.86f), bw * 0.25f, bw * 0.25f, p)
                    }
                }
                2 -> {
                    val widths = floatArrayOf(0.72f, 0.62f, 0.50f, 0.30f)
                    val colors = intArrayOf(Deep.GOLD, Deep.BADGE, Deep.blend(Deep.GOLD, Deep.CARD_IN, 0.45f), Deep.blend(Deep.BADGE, Deep.CARD_IN, 0.40f))
                    for (i in widths.indices) {
                        val y = h * 0.22f + i * h * 0.19f
                        p.color = Deep.TRACK_BAR
                        canvas.drawRoundRect(RectF(pad, y, w - pad, y + h * 0.11f), h * 0.055f, h * 0.055f, p)
                        p.color = colors[i]
                        canvas.drawRoundRect(RectF(pad, y, pad + (w - 2 * pad) * widths[i], y + h * 0.11f), h * 0.055f, h * 0.055f, p)
                    }
                }
                else -> {
                    val r = Math.min(w, h) * 0.32f
                    val cx = w / 2f; val cy = h / 2f
                    val rect = RectF(cx - r, cy - r, cx + r, cy + r)
                    p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.55f
                    p.color = Deep.blend(Deep.BADGE, Deep.CARD_IN, 0.55f)
                    canvas.drawArc(rect, 180f, 120f, false, p)
                    p.color = Deep.GOLD
                    canvas.drawArc(rect, 300f, 240f, false, p)
                }
            }
        }
    }

    /** مربّع رقم (لأيام الصيام والمسافات). */
    fun numBox(ctx: Context, value: String, unit: String = "", sizeDp: Float = 38f): LinearLayout {
        val b = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply { setColor(Deep.TILE); cornerRadius = Deep.dp(ctx, 9f).toFloat() }
            layoutParams = LinearLayout.LayoutParams(Deep.dp(ctx, sizeDp), Deep.dp(ctx, sizeDp))
        }
        b.addView(Deep.tv(ctx, value, if (unit.isEmpty()) 14f else 13f, Deep.INK, bold = true).apply { gravity = Gravity.CENTER })
        if (unit.isNotEmpty()) b.addView(Deep.tv(ctx, unit, 8f, Deep.MUTED).apply { gravity = Gravity.CENTER })
        return b
    }
}

/** مستطيل بحواف متقطّعة. */
class DashedDrawable(private val fill: Int, private val stroke: Int, private val radius: Float) : android.graphics.drawable.Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = stroke
        strokeWidth = 2f
        pathEffect = android.graphics.DashPathEffect(floatArrayOf(9f, 7f), 0f)
    }
    override fun draw(canvas: Canvas) {
        val r = RectF(0f, 0f, bounds.width().toFloat(), bounds.height().toFloat())
        paint.color = fill
        canvas.drawRoundRect(r, radius, radius, paint)
        strokePaint.strokeWidth = 1.5f
        canvas.drawRoundRect(r, radius, radius, strokePaint)
    }
    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = android.graphics.PixelFormat.TRANSLUCENT
}
