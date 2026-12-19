package com.daftari.app.ui.design

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.view.Gravity

/**
 * أيقونات الأبواب الثمانية (v8): عائلة خطية واحدة، سماكة موحّدة ونهايات مستديرة،
 * إطار النجمة الثمانية (مربعان متقاطعان) وعلامة هندسية داخل كل باب. بلا أي تجسيد لذوات الأرواح.
 */
object DoorIcons {
    val ids = listOf("worship", "quran", "knowledge", "dhikr", "seasons", "money", "family", "life")
    private val names = mapOf(
        "worship" to "العبادة اليومية", "quran" to "القرآن", "knowledge" to "العلم", "dhikr" to "الأذكار والدعاء",
        "seasons" to "المواسم والسفر", "money" to "المال والأمانة", "family" to "الأسرة والأطفال", "life" to "حياتي")

    fun label(id: String) = names[id] ?: id

    /** شاشة اليوم لها علامتها الخاصة (شمس النهار) ولا تشارك العلم أيقونته */
    /** أيقونة وحدة داخل باب: دايرة بلون الباب وبداخلها علامته، بحجم صغير واضح */
    fun badge(ctx: Context, id: String, color: Int, sizeDp: Int): View {
        val size = (sizeDp * ctx.resources.displayMetrics.density).toInt()
        return object : View(ctx) {
            private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; setColor(0x1F000000) }
            override fun onDraw(canvas: Canvas) {
                val cx = width / 2f; val cy = height / 2f
                canvas.drawCircle(cx, cy, (minOf(width, height) / 2f) - 1f, bg)
                val inner = minOf(width, height) * 0.68f
                draw(canvas, cx - inner / 2f, cy - inner / 2f, inner, id, color)
            }
        }.apply { layoutParams = LinearLayout.LayoutParams(size, size) }
    }

    fun iconIdFor(id: String) = if (id == "home" || id in ids) id else "knowledge"

    private fun p(color: Int, w: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = w; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND; setColor(color)
    }

    fun draw(c: Canvas, left: Float, top: Float, size: Float, id: String, color: Int) {
        val u = size / 24f
        val stroke = 1.7f * u
        val paint = p(color, stroke)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; setColor(color) }
        val cx = left + size / 2f; val cy = top + size / 2f
        val r = size * 0.44f

        // إطار النجمة الثمانية: مربعان متقاطعان بزاوية ٤٥
        for (rot in listOf(0f, 45f)) {
            c.save(); c.rotate(rot, cx, cy)
            val half = r * 0.80f
            c.drawRect(cx - half, cy - half, cx + half, cy + half, paint)
            c.restore()
        }

        val g = r * 0.42f   // نصف قطر العلامة الداخلية
        when (id) {
            "home" -> {      // اليوم: قرص شمس بأشعة قصيرة داخل الإطار
                c.drawCircle(cx, cy, g * 0.62f, paint)
                for (k in 0 until 8) {
                    val a = Math.toRadians((k * 45).toDouble())
                    val x1 = cx + (g * 0.95f) * Math.cos(a).toFloat(); val y1 = cy + (g * 0.95f) * Math.sin(a).toFloat()
                    val x2 = cx + (g * 1.35f) * Math.cos(a).toFloat(); val y2 = cy + (g * 1.35f) * Math.sin(a).toFloat()
                    c.drawLine(x1, y1, x2, y2, paint)
                }
            }
            "worship" -> {   // محراب: عقد مدبّب
                val path = Path()
                path.moveTo(cx - g * 0.8f, cy + g)
                path.lineTo(cx - g * 0.8f, cy - g * 0.15f)
                path.quadTo(cx - g * 0.8f, cy - g, cx, cy - g)
                path.quadTo(cx + g * 0.8f, cy - g, cx + g * 0.8f, cy - g * 0.15f)
                path.lineTo(cx + g * 0.8f, cy + g)
                c.drawPath(path, paint)
                c.drawLine(cx - g * 1.05f, cy + g, cx + g * 1.05f, cy + g, paint)
            }
            "quran" -> {     // مصحف مفتوح
                val path = Path()
                path.moveTo(cx, cy - g * 0.5f)
                path.quadTo(cx - g * 0.7f, cy - g * 0.95f, cx - g * 1.1f, cy - g * 0.45f)
                path.lineTo(cx - g * 1.1f, cy + g * 0.75f)
                path.quadTo(cx - g * 0.7f, cy + g * 0.3f, cx, cy + g * 0.8f)
                path.quadTo(cx + g * 0.7f, cy + g * 0.3f, cx + g * 1.1f, cy + g * 0.75f)
                path.lineTo(cx + g * 1.1f, cy - g * 0.45f)
                path.quadTo(cx + g * 0.7f, cy - g * 0.95f, cx, cy - g * 0.5f)
                c.drawPath(path, paint)
                c.drawLine(cx, cy - g * 0.5f, cx, cy + g * 0.8f, paint)
            }
            "knowledge" -> { // ثلاثة كتب مرصوصة
                for (i in -1..1) {
                    val y = cy + i * g * 0.75f
                    c.drawRoundRect(RectF(cx - g, y - g * 0.28f, cx + g, y + g * 0.28f), g * 0.2f, g * 0.2f, paint)
                }
            }
            "dhikr" -> {     // سبحة: خمس حبات وقوس
                val rr = g * 0.16f
                for (i in 0 until 5) {
                    val a = Math.toRadians((205.0 + i * 32.0))
                    val x = cx + (Math.cos(a) * g * 0.95).toFloat()
                    val y = cy + (Math.sin(a) * g * 0.95).toFloat() + g * 0.45f
                    c.drawCircle(x, y, rr, fill)
                }
                c.drawCircle(cx, cy + g * 1.05f, rr * 0.8f, paint)
            }
            "seasons" -> {   // هلال
                val path = Path()
                val outer = RectF(cx - g, cy - g, cx + g, cy + g)
                path.addArc(outer, 60f, 250f)
                val inner = RectF(cx - g * 0.35f, cy - g * 0.8f, cx + g * 1.15f, cy + g * 0.8f)
                path.addArc(inner, 300f, -230f)
                c.drawPath(path, paint)
            }
            "money" -> {     // ميزان
                c.drawLine(cx, cy - g * 0.95f, cx, cy + g * 0.95f, paint)
                c.drawLine(cx - g * 0.85f, cy - g * 0.55f, cx + g * 0.85f, cy - g * 0.55f, paint)
                for (sx in listOf(-1f, 1f)) {
                    val bx = cx + sx * g * 0.85f
                    c.drawLine(bx, cy - g * 0.55f, bx, cy - g * 0.1f, paint)
                    c.drawArc(RectF(bx - g * 0.45f, cy - g * 0.1f, bx + g * 0.45f, cy + g * 0.5f), 0f, 180f, false, paint)
                }
            }
            "family" -> {    // ثلاث دوائر متراكبة (رمز مجرد، بلا تجسيد)
                c.drawCircle(cx, cy - g * 0.72f, g * 0.40f, paint)
                c.drawCircle(cx - g * 0.70f, cy + g * 0.42f, g * 0.34f, paint)
                c.drawCircle(cx + g * 0.70f, cy + g * 0.42f, g * 0.34f, paint)
            }
            "life" -> {      // ثلاثة أعمدة صاعدة
                val w = g * 0.42f
                c.drawRoundRect(RectF(cx - g, cy + g * 0.2f, cx - g + w, cy + g), w / 2, w / 2, fill)
                c.drawRoundRect(RectF(cx - w / 2, cy - g * 0.35f, cx + w / 2, cy + g), w / 2, w / 2, fill)
                c.drawRoundRect(RectF(cx + g - w, cy - g * 0.85f, cx + g, cy + g), w / 2, w / 2, fill)
            }
        }
    }

    /** أيقونة فقط بلا اسم (للشبكات اللي بتكتب الاسم بنفسها) */
    fun icon(ctx: Context, id: String, color: Int, sizeDp: Int = 56): View {
        val sizePx = Tokens.dp(ctx, sizeDp)
        return object : View(ctx) {
            override fun onDraw(canvas: Canvas) {
                super.onDraw(canvas)
                draw(canvas, 0f, 0f, width.toFloat().coerceAtMost(height.toFloat()), id, color)
            }
        }.apply { layoutParams = LinearLayout.LayoutParams(sizePx, sizePx) }
    }

    /** مكوّن أيقونة + اسم الباب، جاهز للشبكة */
    fun tile(ctx: Context, id: String, color: Int, sizeDp: Int = 56, textColor: Int = Tokens.greys[7]): View {
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(Tokens.dp(ctx, 4), Tokens.dp(ctx, 8), Tokens.dp(ctx, 4), Tokens.dp(ctx, 8))
        }
        val sizePx = Tokens.dp(ctx, sizeDp)
        box.addView(object : View(ctx) {
            override fun onDraw(canvas: Canvas) {
                super.onDraw(canvas)
                draw(canvas, 0f, 0f, width.toFloat().coerceAtMost(height.toFloat()), id, color)
            }
        }.apply { layoutParams = LinearLayout.LayoutParams(sizePx, sizePx) })
        box.addView(TextView(ctx).apply {
            text = label(id); textSize = 11f; gravity = Gravity.CENTER; setTextColor(textColor)
            setPadding(0, Tokens.dp(ctx, 6), 0, 0)
        })
        return box
    }
}
