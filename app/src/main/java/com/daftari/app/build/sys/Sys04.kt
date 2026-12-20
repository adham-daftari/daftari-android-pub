package com.daftari.app.build.sys

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * SYS-04 — خلفيات مستوحاة من العمارة الإسلامية.
 *
 * اللي كان: زخارف في أماكن متفرقة، ومفيش خلفية معماريّة يختارها المستخدم.
 * اللي هنا: ٤ أنماط هندسية **مرسومة بالكود** (Canvas) — مفيش صور ولا ملفات،
 * فمفيش وزن ولا ترخيص. النمط والشدّة بيتحفظوا في `Prefs` بمفتاح `sysb_bg`.
 *
 * **التطبيق على الشاشات محتاج باتش واحد** (P-9 في مؤجَّل) في `B4.page()`.
 */
object SysBPatterns {

    const val KEY = "sysb_bg"
    const val KEY_ALPHA = "sysb_bg_alpha"

    /** (المعرّف، الاسم، الوصف) */
    val styles: List<List<String>> = listOf(
        listOf("star", "نجمة ثمانية", "نجمتان مربّعتان متقاطعتان — أساس الزخرفة المملوكية"),
        listOf("lattice", "شبكة معينات", "معينات متكرّرة — قريب من المشربية"),
        listOf("arch", "أقواس", "أقواس مدبّبة متتابعة — إيوان وقوس جامع"),
        listOf("muqarnas", "مقرنص", "صفوف نازلة متدرّجة — أركان المقرنص")
    )

    fun saved(c: Context): String {
        val v = try { S.prefs(c).get(KEY, "star") } catch (e: Throwable) { "star" }
        return if (styles.any { it[0] == v }) v else "star"
    }

    fun save(c: Context, id: String) { try { S.prefs(c).put(KEY, id) } catch (e: Throwable) { } }

    /** ٠ = مقفول · ١ = خفيف · ٢ = واضح */
    fun level(c: Context): Int = try { S.prefs(c).getInt(KEY_ALPHA, 1) } catch (e: Throwable) { 1 }

    fun setLevel(c: Context, v: Int) { try { S.prefs(c).putInt(KEY_ALPHA, v.coerceIn(0, 2)) } catch (e: Throwable) { } }

    fun alphaOf(level: Int): Int = when (level) { 0 -> 0; 2 -> 46; else -> 24 }

    fun name(id: String): String = styles.firstOrNull { it[0] == id }?.get(1) ?: id

    /**
     * خلفية صفحة كاملة: الكحلي + النمط، **بسقف شفافية ١٥ (≈٥.٩٪)**.
     *
     * ليه سقف: النمط زخرفة، والنص هو اللي لازم يتقري. الشدّة اللي المستخدم بيختارها
     * (٢٤ أو ٤٦) مناسبة لمعاينة في شاشة الإعدادات، مش لصفحة فيها نص. السقف هنا
     * بيمنع الزخرفة إنها تاكل التباين، مهما اختار المستخدم.
     */
    /**
     * تدرّج الخلفية الرأسي — خطي، طرفاه من رموز التصميم الموجودة:
     * `c_bg_top #0E1A32` ← `c_bg_bottom #050913`. الفرق بين الطرفين في الإضاءة
     * ٠.٧٩ نقطة مئوية (الحد المسموح ٦) — يعني نزول هادي، مش درج.
     */
    fun gradient(c: Context): android.graphics.drawable.Drawable = try {
        android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                c.getColor(com.daftari.app.R.color.c_bg_top),
                c.getColor(com.daftari.app.R.color.c_bg_bottom)
            )
        )
    } catch (e: Throwable) {
        android.graphics.drawable.ColorDrawable(B4.navy(c, B4.Pal.NEW))
    }

    /**
     * ترتيب الطبقات في الصفحة: **تدرّج → نمط → محتوى → فينييت**.
     * النمط بسقف شفافية ١٥ (≈٥.٩٪) مهما اختار المستخدم.
     */
    fun pageBackground(c: Context, cap: Int = 15): android.graphics.drawable.Drawable {
        val base = gradient(c)
        val a = alphaOf(level(c))
        if (a == 0) return base
        val layers = arrayOf(base, SysBPatternDrawable(saved(c), B4.gold(c), a.coerceAtMost(cap)))
        return android.graphics.drawable.LayerDrawable(layers)
    }

    /**
     * الفينييت — بيتحط `foreground` على الصفحة، فبيترسم فوق المحتوى وما بياخدش لمس.
     * شفاف في النص، وغامق شويّة عند الأطراف (٢٤/٢٥٥ = ٩.٤٪ من الأسود، من ٦٠٪ من نصف القطر).
     * النص فاتح، فالتغميق الخفيف بيزوّد تباينه مش بيقلّله.
     */
    fun vignette(c: Context, strength: Int = 0x18): android.graphics.drawable.Drawable =
        object : android.graphics.drawable.Drawable() {
            private val p = Paint(Paint.ANTI_ALIAS_FLAG)
            override fun onBoundsChange(b: android.graphics.Rect) {
                super.onBoundsChange(b)
                val r = Math.hypot(b.width().toDouble(), b.height().toDouble()).toFloat() * 0.62f
                if (r <= 0f) return
                p.shader = android.graphics.RadialGradient(
                    b.exactCenterX(), b.exactCenterY(), r,
                    intArrayOf(0x00000000, 0x00000000, strength shl 24),
                    floatArrayOf(0f, 0.60f, 1f),
                    android.graphics.Shader.TileMode.CLAMP
                )
            }
            override fun draw(canvas: Canvas) { canvas.drawRect(bounds, p) }
            override fun setAlpha(a: Int) { }
            override fun setColorFilter(cf: android.graphics.ColorFilter?) { }
            override fun getOpacity(): Int = android.graphics.PixelFormat.TRANSLUCENT
        }

    /** خلفية جاهزة لأي شاشة: الكحلي + النمط بالشدّة المختارة. */
    fun background(c: Context): android.graphics.drawable.Drawable {
        val a = alphaOf(level(c))
        if (a == 0) return android.graphics.drawable.ColorDrawable(B4.navy(c, B4.Pal.NEW))
        val layers = arrayOf(
            android.graphics.drawable.ColorDrawable(B4.navy(c, B4.Pal.NEW)),
            SysBPatternDrawable(saved(c), B4.gold(c), a)
        )
        return android.graphics.drawable.LayerDrawable(layers)
    }
}

/** خلفية النمط — بترسم نفسها بأي مقاس. */
class SysBPatternView(
    c: Context,
    private val style: String,
    color: Int,
    alpha: Int = 34
) : View(c) {

    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        this.alpha = alpha.coerceIn(0, 255)
        this.style = Paint.Style.STROKE
        strokeWidth = B4.dp(c, 1).toFloat()
    }
    private val path = Path()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        when (style) {
            "lattice" -> lattice(canvas, w, h)
            "arch" -> arch(canvas, w, h)
            "muqarnas" -> muqarnas(canvas, w, h)
            else -> star(canvas, w, h)
        }
    }

    private fun star(canvas: Canvas, w: Float, h: Float) {
        // ٦٠dp مش ٩٠: عند ٩٠ الخلية بتتقرا شبكة هندسية، وعند ٦٠ بتتقرا نسيج محفور.
        // الرقم ده بيغيّر معاينة النمط في الإعدادات كمان — وده مقصود: المستخدم يشوف
        // نفس اللي هيشوفه في الشاشة.
        val step = w / 6f
        var y = step / 2f
        while (y < h + step) {
            var x = step / 2f
            while (x < w + step) {
                path.reset()
                path.moveTo(x - step / 3f, y - step / 3f)
                path.lineTo(x + step / 3f, y - step / 3f)
                path.lineTo(x + step / 3f, y + step / 3f)
                path.lineTo(x - step / 3f, y + step / 3f)
                path.close()
                canvas.drawPath(path, p)
                val s = step / 3f * 1.414f
                path.reset()
                path.moveTo(x, y - s)
                path.lineTo(x + s, y)
                path.lineTo(x, y + s)
                path.lineTo(x - s, y)
                path.close()
                canvas.drawPath(path, p)
                x += step
            }
            y += step
        }
    }

    private fun lattice(canvas: Canvas, w: Float, h: Float) {
        val step = w / 3f
        var y = -h
        while (y < h * 2f) {
            canvas.drawLine(0f, y, w, y + w, p)
            canvas.drawLine(0f, y, w, y - w, p)
            y += step
        }
    }

    private fun arch(canvas: Canvas, w: Float, h: Float) {
        val step = w / 3f
        var x = step / 2f
        while (x < w) {
            path.reset()
            path.moveTo(x - step / 2f, h)
            path.lineTo(x - step / 2f, h * 0.45f)
            path.quadTo(x, h * 0.05f, x + step / 2f, h * 0.45f)
            path.lineTo(x + step / 2f, h)
            canvas.drawPath(path, p)
            x += step
        }
    }

    private fun muqarnas(canvas: Canvas, w: Float, h: Float) {
        val rows = 4
        for (r in 0 until rows) {
            val y = h * (r + 1) / (rows + 1)
            val cols = rows - r + 2
            val cw = w / cols
            for (i in 0 until cols) {
                val x = i * cw
                path.reset()
                path.moveTo(x, y)
                path.quadTo(x + cw / 2f, y - cw / 2f, x + cw, y)
                canvas.drawPath(path, p)
            }
        }
    }
}

/** نفس الأنماط كـDrawable — تتحط خلف أي شاشة من غير View زيادة. */
class SysBPatternDrawable(
    style: String,
    color: Int,
    alphaV: Int
) : android.graphics.drawable.Drawable() {

    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        this.alpha = alphaV.coerceIn(0, 255)
        this.style = Paint.Style.STROKE
        strokeWidth = 1f
    }
    private val path = Path()

    override fun setAlpha(a: Int) { p.alpha = a.coerceIn(0, 255); invalidateSelf() }
    override fun setColorFilter(cf: android.graphics.ColorFilter?) { p.colorFilter = cf; invalidateSelf() }
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = android.graphics.PixelFormat.TRANSLUCENT

    override fun draw(canvas: Canvas) {
        val b = bounds
        val w = b.width().toFloat(); val h = b.height().toFloat()
        if (w <= 0f || h <= 0f) return
        canvas.save()
        canvas.translate(b.left.toFloat(), b.top.toFloat())
        val step = w / 4f
        var y = step / 2f
        while (y < h + step) {
            var x = step / 2f
            while (x < w + step) {
                path.reset()
                path.moveTo(x, y - step / 3f)
                path.lineTo(x + step / 3f, y)
                path.lineTo(x, y + step / 3f)
                path.lineTo(x - step / 3f, y)
                path.close()
                canvas.drawPath(path, p)
                x += step
            }
            y += step
        }
        canvas.restore()
    }
}

class Sys04 : Fragment() {

    private lateinit var col: LinearLayout
    private var note = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        if (note.isNotBlank()) SB.banner(c, col, note, B4.ok(c))

        val cur = SysBPatterns.saved(c)
        val lvl = SysBPatterns.level(c)
        val nowLine = "النمط الحالي: " + SysBPatterns.name(cur) + " · " + listOf("مقفول", "خفيف", "واضح")[lvl]
        SB.banner(c, col, nowLine, B4.gold(c))

        val s = S.section(c, col, "الأنماط", "أربعة — كلهم مرسومين بالكود", "◈")
        for (st in SysBPatterns.styles) {
            val id = st[0]
            val card = B4.card(c, s, id == cur)
            val head = B4.hrow(c)
            head.addView(B4.text(c, st[1], 14f, B4.ink(c, B4.Pal.NEW), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            if (id == cur) head.addView(B4.pill(c, "مختار", true))
            card.addView(head)
            card.addView(B4.text(c, st[2], 11.5f, B4.muted(c, B4.Pal.NEW)))
            val pv = SysBPatternView(c, id, B4.gold(c), 90).apply {
                layoutParams = LinearLayout.LayoutParams(-1, B4.dp(c, 78))
                setBackgroundColor(B4.navy(c, B4.Pal.NEW))
                setPadding(B4.dp(c, 4), B4.dp(c, 4), B4.dp(c, 4), B4.dp(c, 4))
            }
            card.addView(pv)
            SB.action(c, card, if (id == cur) "مختار" else "اختار " + st[1], id != cur) {
                SysBPatterns.save(c, id)
                note = "اتغيّر النمط: " + st[1] + " — والتطبيق على الشاشات لسه ما اتعملش"
                reload()
            }
        }

        val a = S.section(c, col, "الشدّة", "الخلفية ما تنافسش النص", "◐")
        a.addView(S.seg(c, listOf("مقفول", "خفيف", "واضح"), lvl) { i ->
            SysBPatterns.setLevel(c, i)
            note = "الشدّة اتغيّرت"
            reload()
        })
        SB.kv(c, a, "الشفافية", SB.n(c, SysBPatterns.alphaOf(lvl).toLong()) + " من 255")

        val t = S.section(c, col, "الحد", "بصراحة", "⚑")
        S.note(c, t, "الأنماط هندسية عامة — مفيش صورة مسجد ولا خط عربي. رسم بالكود = مفيش ملفات ولا ترخيص ولا وزن.")
        S.note(c, t, "النمط بيتطبق لما يتوصل بهيكل الصفحة اللي بيستخدمه. الشاشات اللي بتبني التمرير بنفسها مش هتتأثر.")
        B4.footer(c, col, "4 أنماط · 3 شدّات · Prefs")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "خلفيات العمارة", "أنماط هندسية مرسومة بالكود")
        col = c0; reload(); return sv
    }
}
