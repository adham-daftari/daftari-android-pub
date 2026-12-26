package com.daftari.app.ui.home

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.widget.Scroller
import com.daftari.app.ui.design.GoldGlyphDrawable
import com.daftari.app.ui.doors.Placement
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * ٢٦ ديسمبر ٢٠٢٦ — **دايرة الأبواب** (المرجع النهائي للرئيسية).
 *
 * الدواير هي اللي بتلف، والقرص اللي في النص ثابت (بيترسم بره المكوّن ده).
 * - كل باب = دايرة ذهبية بأيقونته + اسمه في حجيرة تحتها.
 * - الدوران بالإصبع وبيوقف على **خانة** (snap) مش حر.
 * - الباب اللي بيقف على ١٢ اتجاه بيكبر ويضيء واسمه يبان أوضح.
 * - دوسة على دايرة بتفتح بابها.
 *
 * **الأسماء والأعداد بتتقرا من `Placement.doors()`** — مش أرقام مكتوبة هنا، فلو
 * الأبواب زادت أو نقصت الدايرة بتتظبط لوحدها وكل اسم بيظهر مرة واحدة.
 */
class DoorDialView @JvmOverloads constructor(
    ctx: Context,
    attrs: AttributeSet? = null,
) : View(ctx, attrs) {

    /** باب واحد على الدايرة. */
    data class Node(val id: String, val label: String, val target: String)

    /**
     * ٢٦ ديسمبر ٢٠٢٦ — **أسماء العرض المختصرة على الدايرة.** الأسماء الكاملة تفضل في
     * `placement.json` زي ما هي؛ دي للعرض بس، مكتوبة بالقصد عشان تلمّ من غير قصّ آلي.
     * الترتيب هنا هو ترتيب الدايرة، والمفتاح هو `id` الباب.
     */
    private val SHORT = mapOf(
        "quran" to "القرآن",
        "dhikr" to "الأذكار",
        "library" to "المكتبات",
        "tajweed" to "التجويد",
        "fatwa" to "الفتاوى",
        "knowledge" to "العلم",
        "seasons" to "المواسم",
        "alarm" to "المنبه",
        "money" to "المال",
        "family" to "الأسرة",
        "life" to "حياتي",
        "system" to "النظام",
        "settings" to "الإعدادات",
        "usul-fiqh" to "الأصول",
        "adhkar-raaqiq" to "الرقائق",
        "tarajim" to "التراجم",
        "tafsir" to "التفسير",
        "tarikh" to "التاريخ",
        "fiqh" to "الفقه",
        "hadith" to "الحديث",
        "worship" to "العبادة"
    )

    var nodes: List<Node> = emptyList()
        set(v) { field = v; slotAngle = if (v.isEmpty()) 360f else 360f / v.size; invalidate() }
    var onPick: ((Node) -> Unit)? = null

    private val scroller = Scroller(ctx)
    private val density = resources.displayMetrics.density
    private fun dp(v: Float) = v * density

    private var slotAngle = 360f / 14f

    /** كاش الأيقونات: مكوّن واحد لكل اسم، مش رسم جديد في كل إطار. */
    private val glyphs = HashMap<String, GoldGlyphDrawable>()

    /** أيقونة الباب — من مجموعة التطبيق الموجودة، بلا أي صورة جديدة. */
    private fun glyphFor(label: String): Int = when (label) {
        "القرآن" -> com.daftari.app.R.drawable.mh_glyph_quran
        "الأذكار" -> com.daftari.app.R.drawable.mh_glyph_azkar
        "المكتبات" -> com.daftari.app.R.drawable.mh_glyph_library
        "التجويد" -> com.daftari.app.R.drawable.mh_glyph_quran
        "الفتاوى" -> com.daftari.app.R.drawable.mh_glyph_library
        "العلم" -> com.daftari.app.R.drawable.mh_glyph_library
        "المواسم" -> com.daftari.app.R.drawable.mh_glyph_tasks
        "المنبه" -> com.daftari.app.R.drawable.mh_glyph_tasks
        "المال" -> com.daftari.app.R.drawable.mh_glyph_zakat
        "الأسرة" -> com.daftari.app.R.drawable.mh_glyph_hifz
        "حياتي" -> com.daftari.app.R.drawable.mh_glyph_khatma
        "النظام" -> com.daftari.app.R.drawable.mh_glyph_more
        "الإعدادات" -> com.daftari.app.R.drawable.mh_glyph_more_grid
        "العبادة" -> com.daftari.app.R.drawable.mh_glyph_qibla
        "الحديث", "الفقه", "التاريخ", "التفسير", "التراجم", "الرقائق", "الأصول" ->
            com.daftari.app.R.drawable.mh_glyph_library
        else -> com.daftari.app.R.drawable.mh_glyph_more
    }

    /** زاوية الدوران الحالية بالدرجات. */
    private var rotationDeg = 0f

    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = dp(2f); color = 0x66C9A227
    }
    private val thinRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = dp(1f); color = 0x33F2D98A
    }
    private val dotRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL; color = 0x55F2D98A
    }
    private val nodeBody = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val nodeRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = dp(1.5f)
    }
    private val pill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val pillStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = dp(1f); color = 0x66C9A227
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val cx = w / 2f; val cy = h / 2f
        val outer = min(w, h) / 2f - dp(10f)
        val dialR = outer * 0.86f
        val nodeR = dp(15f)

        drawMihrab(canvas, cx, cy, outer)
        canvas.drawCircle(cx, cy, dialR, thinRing)
        drawDots(canvas, cx, cy, dialR - dp(4f))

        val n = nodes.size
        if (n == 0) return
        for (i in nodes.indices) {
            val a = Math.toRadians((rotationDeg + i * slotAngle - 90f).toDouble())
            val x = cx + (dialR * cos(a)).toFloat()
            val y = cy + (dialR * sin(a)).toFloat()
            // ١٢ اتجاه = أعلى الدايرة = زاوية ٠ بعد الدوران.
            val rel = normalize(rotationDeg + i * slotAngle)
            val top = min(rel, 360f - rel) / (slotAngle / 2f)      // ٠ = فوق بالظبط
            val focus = (1f - top).coerceIn(0f, 1f)
            drawNode(canvas, x, y, nodeR, focus, nodes[i].label)
        }
    }

    private fun normalize(d: Float): Float {
        var v = d % 360f
        if (v < 0) v += 360f
        return v
    }

    /** قوس المحراب: خط رفيع مدبّب فوق الدايرة. */
    private fun drawMihrab(c: Canvas, cx: Float, cy: Float, r: Float) {
        val p = Path()
        val top = cy - r
        p.moveTo(cx, top - dp(14f))
        p.quadTo(cx - r * 0.92f, top + r * 0.10f, cx - r * 0.62f, cy + r * 0.30f)
        p.moveTo(cx, top - dp(14f))
        p.quadTo(cx + r * 0.92f, top + r * 0.10f, cx + r * 0.62f, cy + r * 0.30f)
        arc.shader = LinearGradient(0f, top, 0f, cy, 0x99F2D98A.toInt(), 0x22C9A227, Shader.TileMode.CLAMP)
        c.drawPath(p, arc)
        arc.shader = null
    }

    private fun drawDots(c: Canvas, cx: Float, cy: Float, r: Float) {
        val count = 96
        for (i in 0 until count) {
            val a = Math.toRadians((i * 360.0 / count) - 90.0)
            val x = cx + (r * cos(a)).toFloat()
            val y = cy + (r * sin(a)).toFloat()
            c.drawCircle(x, y, dp(1.2f), dotRing)
        }
    }

    private fun drawNode(c: Canvas, x: Float, y: Float, r: Float, focus: Float, label: String) {
        val rr = r * (1f + 0.28f * focus)
        // ٢٦ ديسمبر ٢٠٢٦ — **الدايرة بقت أيقونة حجرية** من `GoldGlyphDrawable` (تدرّج ذهبي،
        // حافة لامعة فوق، ظل داخلي تحت، رمز محفور). مفيش أيقونات خط رفيعة هنا.
        val g = glyphs.getOrPut(label) {
            GoldGlyphDrawable(context, glyphFor(label), glow = false)
        }
        g.setBounds((x - rr).toInt(), (y - rr).toInt(), (x + rr).toInt(), (y + rr).toInt())
        g.draw(c)

        // الاسم في حجيرة تحت الدايرة — بيبان أوضح للباب اللي فوق.
        labelPaint.textSize = dp(9.5f) * (1f + 0.12f * focus)
        labelPaint.color = if (focus > 0.5f) 0xFFFBF6EA.toInt() else 0xCCBFB69C.toInt()
        val tw = labelPaint.measureText(label)
        val padX = dp(6f); val pillH = dp(15f)
        val pr = RectF(x - tw / 2f - padX, y + rr + dp(2f), x + tw / 2f + padX, y + rr + dp(2f) + pillH)
        pill.color = if (focus > 0.5f) 0xCC0A1224.toInt() else 0x990A1224.toInt()
        c.drawRoundRect(pr, pillH / 2f, pillH / 2f, pill)
        pillStroke.color = if (focus > 0.5f) 0xCCF2D98A.toInt() else 0x55C9A227
        c.drawRoundRect(pr, pillH / 2f, pillH / 2f, pillStroke)
        c.drawText(label, x, pr.bottom - dp(4.2f), labelPaint)
    }

    // ——— اللف بالصبع + snap ———

    private var lastX = 0f
    private var dragging = false

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastX = e.x; dragging = false
                scroller.forceFinished(true)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = e.x - lastX
                if (abs(dx) > dp(2f)) dragging = true
                rotationDeg = normalize(rotationDeg + dx * 0.35f)
                lastX = e.x
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (!dragging) {
                    pickAt(e.x, e.y)
                } else {
                    snapToNearest()
                }
                return true
            }
        }
        return super.onTouchEvent(e)
    }

    /** بيقرّب الدوران على أقرب خانة — اللفة بتوقف على خانة مش حر. */
    private fun snapToNearest() {
        if (nodes.isEmpty()) return
        val target = Math.round(rotationDeg / slotAngle) * slotAngle
        val start = rotationDeg
        val delta = target - start
        if (abs(delta) < 0.01f) return
        scroller.startScroll(0, 0, 0, 0, 0)   // تصفير الحالة
        animate().cancel()
        val steps = 12
        for (i in 1..steps) {
            postDelayed({
                rotationDeg = normalize(start + delta * (i / steps.toFloat()))
                invalidate()
            }, (i * 16L))
        }
    }

    /** الدوسة على دايرة = فتح بابها. */
    private fun pickAt(px: Float, py: Float) {
        if (nodes.isEmpty()) return
        val w = width.toFloat(); val h = height.toFloat()
        val cx = w / 2f; val cy = h / 2f
        val dialR = min(w, h) / 2f * 0.86f - dp(10f)
        val dx = px - cx; val dy = py - cy
        val dist = kotlin.math.sqrt(dx * dx + dy * dy)
        if (abs(dist - dialR) > dp(34f)) return
        val ang = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
        val rel = normalize(ang - rotationDeg)
        val idx = Math.round(rel / slotAngle).toInt() % nodes.size
        onPick?.invoke(nodes[idx])
    }

    /** تحميل الأبواب من الشبكة — مرة واحدة عند التركيب. */
    fun loadDoors() {
        try {
            nodes = Placement.doors(context)
                .filter { it.id != "home" }
                .map { Node(it.id, SHORT[it.id] ?: it.label, it.target) }
        } catch (e: Throwable) {
            nodes = emptyList()
            com.daftari.app.CrashGuard.log(e)
        }
    }
}
