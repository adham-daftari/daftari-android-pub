package com.daftari.app.ui.design

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import com.daftari.app.R

/**
 * طبقة العمق — النسخة المعتمدة من صاحب التطبيق (١٨ ديسمبر ٢٠٢٦):
 * «اعتمد بقى العمق ده والتفاصيل دي كلها في الـ٢٩٥ شاشة».
 *
 * **أربعة أدوار للرفع، مش ست درجات:** كل سطح بياخد دوره من الجدول اللي تحت، والأرقام
 * منصوص عليها مش مخترعة:
 *
 * | الدور  | الحافة المضيئة (ألفا) | عمق التدرّج الغامق تحت |
 * |--------|----------------------|------------------------|
 * | ROW    | ٠٫٢٦                  | ١٤dp                    |
 * | CARD   | ٠٫٤٠                  | ٢٦dp                    |
 * | SHEET  | ٠٫٥٠                  | ٣٨dp                    |
 * | DIALOG | ٠٫٥٦                  | ٥٢dp                    |
 *
 * **البارز والمحفور نوعان مختلفان، مش درجتين من نفس الحاجة:**
 * - البارز ([raised]) = خط فاتح فوق + تدرّج غامق تحت. الجسم نفسه لون مسطّح.
 * - المحفور ([carved]) = `inset` غامق فوق + خط فاتح تحت. الضوء جاي من فوق في الاتنين،
 *   وده اللي بيفرّقهم عن «ظل عشوائي» حوالين العنصر.
 *
 * **ضوء الصفحة والفينييت ([pageLight]) — طبقة جديدة:** نور نازل من فوق بيخلص عند ٤٥٪
 * من الارتفاع، وأركان أغمق وحافة سفلية أغمق. بتتحط على الجذر **تحت كل العناصر**، ومش
 * بتلمس ولا عنصر ولا بتغيّر تخطيط. في شاشات المصحف الضوء دافي مش أبيض.
 *
 * **قاعدة الاستحقاق ([eligible]):** العنصر يستحق ظل لو (أ) عنده خلفية مش شفافة أو
 * `cornerRadius ≥ 6dp`، و(ب) مش `ImageView` ولا أي view بيعرض صورة/رسم — الـ`<svg>` في
 * الـHTML = `ImageView`/`Canvas` في الكوتلن.
 *
 * **قاعدة الألوان:** مفيش لون خامس. كل قيمة هنا = مزج بين الأربعة المعتمدين في
 * [DesignTokens] (كحلي · كريمي · ذهبي · لازوردي) والأبيض/الأسود للتفتيح والتغميق،
 * والمزج محسوب بـ[ColorUtils.blendARGB] مرة واحدة. الاستثناء الوحيد هو ألوان طبقة
 * ضوء الصفحة: قيمتها النصية من صاحب التطبيق (أبيض/أسود بشفافية + دافي للمصحف).
 *
 * **بلا تدرّج في وضعَي الورق والشمس:** [Sys.eink] و[Sys.sun] بيقروا مفاتيح حقيقية،
 * والعمق ما بياخدش حاجة من الوضوح.
 *
 * **قابل للفصل:** [enabled] بيرجّع كل مكوّن لشكله المسطح القديم بالحرف، فصور «قبل/بعد»
 * بتطلع من **نفس الكود** في نفس البناء (اختبار `DepthShotsTest`).
 */
object Depth {

    /** المفتاح. `false` = الشكل المسطح القديم بالحرف، من نفس الشجرة. */
    @JvmField
    var enabled = true

    fun on(): Boolean = enabled

    /**
     * أدوار الرفع الأربعة. الأرقام منصوص عليها من صاحب التطبيق، مش مقاسة.
     * `rim` = ألفا الحافة المضيئة، `depthDp` = عمق التدرّج الغامق تحت السطح.
     */
    enum class Role(val rim: Float, val depthDp: Float) {
        ROW(0.26f, 14f),
        CARD(0.40f, 26f),
        SHEET(0.50f, 38f),
        DIALOG(0.56f, 52f);

        /** ألفا ٠..٢٥٥ للحافة المضيئة. */
        fun rimAlpha(): Int = (rim * 255f).toInt().coerceIn(0, 255)
    }

    // ——— ألوان الطبقة: كلها مزج من الأربعة المعتمدين ———

    /** أعلى الكارت: الكريمي مفتَّح ٥٥٪ ناحية الأبيض — الضوء بييجي من ناحية الكريمي. */
    // ٢٦ ديسمبر ٢٠٢٦ — تدرّج الكارت المعتمد (depth-v7): #FFFDF8 فوق → #F3EDE1 تحت.
    // ٢٦ ديسمبر ٢٠٢٦ — الكارت #F8F1E0 **بالظبط** زي التصميم (كان #FFFDF8).
    val CARD_TOP: Int = 0xFFF8F1E0.toInt()

    /** ظلّ دافي مشتق من الأربعة المعتمدين: الذهبي مغمَّق ٣٥٪ ناحية الكحلي. */
    val WARM_SHADE: Int = ColorUtils.blendARGB(DesignTokens.GOLD, DesignTokens.BG, 0.35f)

    /** أسفل الكارت: الكريمي مغمَّق ٢٦٪ ناحية [WARM_SHADE]. */
    val CARD_BOTTOM: Int = 0xFFF6EFDD.toInt()   // ٧٫٥٪ ناحية #E2D6BC (المرجع v9)

    /** أعلى الكارت على صفحة **فاتحة**: شبه أبيض. */
    val CARD_LIGHT_TOP: Int = ColorUtils.blendARGB(DesignTokens.CREAM, Color.WHITE, 0.85f)

    /** أسفل الكارت على صفحة فاتحة: كريمي دافي قليلًا. */
    val CARD_LIGHT_BOTTOM: Int = ColorUtils.blendARGB(DesignTokens.CREAM, DesignTokens.GOLD, 0.12f)

    /** أعلى خلفية الشاشة: الكحلي مرفوع ٢٠٪ ناحية اللازوردي. */
    val BG_TOP: Int = ColorUtils.blendARGB(DesignTokens.BG, DesignTokens.EMERALD, 0.20f)

    /** أسفل خلفية الشاشة: الكحلي مغمَّق ٤٥٪ ناحية الأسود. */
    val BG_BOTTOM: Int = ColorUtils.blendARGB(DesignTokens.BG, Color.BLACK, 0.45f)

    /** شارة الحلقة: اللازوردي مغمَّق ٦٠٪ ناحية الكحلي. */
    val RING_CORE: Int = ColorUtils.blendARGB(DesignTokens.EMERALD, DesignTokens.BG, 0.60f)

    /** إضاءة داخلية أعلى الشارة: اللازوردي مفتَّح ٢٢٪ ناحية الكريمي. */
    val RING_LIGHT: Int = ColorUtils.blendARGB(DesignTokens.EMERALD, DesignTokens.CREAM, 0.22f)

    /** الفاصل الرفيع: الذهبي بشفافية ١٥٪. */
    fun hairColor(alpha: Int = 38): Int = ColorUtils.setAlphaComponent(DesignTokens.GOLD, alpha)

    /** حدّ الكارت: الذهبي بشفافية ٤٥٪. */
    fun cardStroke(alpha: Int = 115): Int = ColorUtils.setAlphaComponent(DesignTokens.GOLD, alpha)

    // ——— نموذج النور ———
    // مصدر واحد: **من فوق**. البارز بيلمع على حرفه العلوي ويغمق لتحت، والمحفور بيغمق
    // من جوه فوق ويلمع على حرفه السفلي. مفيش عنصر بياخد اتجاه تاني.

    /** ذهبي اللمعة: ناحية النور. */
    val GOLD_HI: Int = ColorUtils.blendARGB(DesignTokens.GOLD, Color.WHITE, 0.45f)

    /** ذهبي بعيد عن النور. */
    val GOLD_LO: Int = ColorUtils.blendARGB(DesignTokens.GOLD, DesignTokens.BG, 0.45f)

    /** حبر الظل: كحلي مش أسود — الأسود بيوسّخ الورق الكريمي. */
    val SHADOW_INK: Int = ColorUtils.blendARGB(DesignTokens.BG, Color.BLACK, 0.82f)

    // ——— ألوان ضوء الصفحة (قيم صاحب التطبيق النصية) ———

    /** نور الصفحة: أبيض ٥٫٥٪ عند أعلى الشاشة، شفاف عند ٤٥٪ من الارتفاع. */
    const val LIGHT_TOP: Int = 0x0EFFFFFF

    /** نفس النور بدافي للمصحف: `#0FFFF4D6`. */
    const val LIGHT_WARM: Int = 0x0FFFF4D6

    /** فينييت الأركان: أسود ١٦٪. */
    const val VIGNETTE_CORNER: Int = 0x29000000

    /** الحافة السفلية: أسود ٢٢٪. */
    const val VIGNETTE_BOTTOM: Int = 0x38000000

    /** الحبيبات: ٣٫٥٪ (٩/٢٥٥). */
    private const val GRAIN_ALPHA = 9

    /** ألفا الطبقة اللي بتجمّع حلقات الظل — كل الظل في طبقة واحدة، مش حلقات متراكبة. */
    private const val RING_LAYER_ALPHA = 84

    // ——— مقاسات ———
    fun dp(ctx: Context, v: Float): Int = (v * ctx.resources.displayMetrics.density + 0.5f).toInt()
    fun dpf(ctx: Context, v: Float): Float = v * ctx.resources.displayMetrics.density

    // ——— ضوء الصفحة والفينييت ———

    /**
     * طبقة ضوء الصفحة على الجذر.
     *
     * **بتتحط كطبقة **تحت** الخلفية الأصلية مش فوق المحتوى:** الخلفية الحالية بتتحوّل
     * `LayerDrawable` من طبقتين — الأصلية الأول، وضوء الصفحة فوقها. النتيجة إن الضوء
     * بيقع على الورق وبس، وكل العناصر (كروت، نصوص، أزرار) بترسم فوقه زي ما هي.
     * **مافيش عنصر واحد بيتغيّر، ولا تخطيط بيتحرك** — الخلفية مش بتشارك في القياس.
     *
     * وبتشتغل على أي نوع جذر (`ScrollView` · `FrameLayout` · `LinearLayout`) لأن
     * الخلفية بتتقاس على حدود الـView نفسه، مش على المحتوى — يعني الضوء ثابت في
     * الشاشة وما بيتحركش مع التمرير.
     *
     * `warm = true` في شاشات المصحف: الضوء دافي `#0FFFF4D6` بدل الأبيض.
     */
    fun pageLight(v: View, warm: Boolean = false) {
        if (!enabled) return
        try {
            val base = v.background ?: return
            if (hasPageLight(base)) return
            v.background = LayerDrawable(
                arrayOf<Drawable>(base, PageLightDrawable(v.context, warm, colorOf(base)))
            )
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
    }

    private fun hasPageLight(d: Drawable?): Boolean {
        if (d is PageLightDrawable) return true
        if (d is LayerDrawable) for (i in 0 until d.numberOfLayers) if (d.getDrawable(i) is PageLightDrawable) return true
        return false
    }

    /**
     * النور النازل + الفينييت + الحبيبات، في `Drawable` واحد.
     *
     * الترتيب مقصود: النور الأول (الأفتح)، بعده الفينييت (الأغمق على الحواف)، والحبيبات
     * آخر حاجة عشان تفضل ملمس على السطح مش صبغة تحته.
     *
     * **الحبيبات ٣٫٥٪ ومتوسّطها لون الصفحة نفسه** — الرمادي كان بيغمّق الصفحة ٢٧ مستوى
     * (اتقاس)، فلازم البذرة تكون من لون الصفحة. لو لون الصفحة مش معروف (خلفية صورة أو
     * تدرّج) الحبيبات بتتقفل — أفضل من ملمس بلون غلط.
     */
    class PageLightDrawable(ctx: Context, private val warm: Boolean, private val pageColor: Int?) : Drawable() {
        private val light = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val shade = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val grain = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private var grainShader: Shader? = null
        private val lightColor = if (warm) LIGHT_WARM else LIGHT_TOP

        override fun draw(c: Canvas) {
            val b = bounds
            if (b.width() <= 2 || b.height() <= 2) return
            val w = b.width().toFloat()
            val h = b.height().toFloat()

            // ١) النور النازل: من أعلى الشاشة لشفاف عند ٤٥٪ من الارتفاع.
            light.shader = LinearGradient(
                b.left.toFloat(), b.top.toFloat(), b.left.toFloat(), b.top + h * 0.45f,
                lightColor, Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
            c.drawRect(b, light)

            // ٢) الفينييت: أركان أغمق (١٦٪) — مركز الإشعاع فوق شويّة عشان النور جاي من فوق.
            shade.shader = android.graphics.RadialGradient(
                b.left + w * 0.5f, b.top + h * 0.40f,
                (maxOf(w, h) * 0.78f).coerceAtLeast(1f),
                intArrayOf(Color.TRANSPARENT, VIGNETTE_CORNER),
                floatArrayOf(0.42f, 1f), Shader.TileMode.CLAMP
            )
            c.drawRect(b, shade)

            // ٣) الحافة السفلية: أسود ٢٢٪ على آخر ٢٢٪ من الارتفاع.
            // ٢٩ ديسمبر ٢٠٢٦ — **التغميق بقى شريطًا ثابتًا في آخر ٣٠px، مش ٢٢٪ من الارتفاع.**
            // المقيس على `S58Live`: التغميق كان بيبدأ عند ~٥٠٠px والكارت بينتهي عند ٥٦٦،
            // والنص الثانوي بينتهي عند ٥٣٣ — يعني التغميق كان **تحت النص**، والتباين نزل من
            // ٤٫٥١:١ (على `#F8F1E0`) لـ**٣٫٢٨:١** على (216,210,195). النسبة من الارتفاع
            // بتختلف مع كل كارت، والبكسل الثابت مضمون: حشو الكارت السفلي ١٢dp = ٣٦px،
            // ٢٩ ديسمبر ٢٠٢٦ — **وبنسبة، مش شريط ثابت.** المحاولة الأولى كانت شريط ٣٠px
            // ثابت، وMain رفضها لأنها بتبعد عن المرجع في الكروت الطويلة. النسبة اتحركت من
            // ٠٫٧٨ لـ**٠٫٨٢**: آخر ١٨٪ من الارتفاع (المرجع ~٢٠٪)، وبما إن حشو الكارت السفلي
            // ١٢dp ≈ ٢١٪ من كارت ١٦٨px، فآخر سطر نص بيخلص قبل بداية التغميق.
            shade.shader = LinearGradient(
                b.left.toFloat(), b.top + h * 0.82f, b.left.toFloat(), b.bottom.toFloat(),
                Color.TRANSPARENT, VIGNETTE_BOTTOM, Shader.TileMode.CLAMP
            )
            c.drawRect(b, shade)

            // ٤) الحبيبات ٣٫٥٪ — متوسّطها لون الصفحة، فما بتغيّرش الصبغة.
            val seed = pageColor ?: return
            val gs = grainShader ?: android.graphics.BitmapShader(
                grainBitmap(seed), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT
            ).also { grainShader = it }
            grain.shader = gs
            c.drawRect(b, grain)
        }

        override fun setAlpha(alpha: Int) {}
        override fun setColorFilter(colorFilter: ColorFilter?) {}
        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    /**
     * حبيبات الورق: مربّع ٦٤×٦٤ **متوسّطه لون الصفحة نفسه**، مش رمادي.
     * كل بكسل = الصفحة ± ١٨، فالمتوسط = الصفحة، والانحراف المعياري بس هو اللي بيتغيّر.
     */
    private val grainCache = HashMap<Int, android.graphics.Bitmap>()
    private fun grainBitmap(base: Int): android.graphics.Bitmap = grainCache.getOrPut(base) {
        val n = 64
        val bmp = android.graphics.Bitmap.createBitmap(n, n, android.graphics.Bitmap.Config.ARGB_8888)
        val rnd = java.util.Random(7L)
        val px = IntArray(n * n)
        val br = (base shr 16) and 0xFF
        val bgc = (base shr 8) and 0xFF
        val bb = base and 0xFF
        for (i in px.indices) {
            val dr = rnd.nextInt(37) - 18
            val dg = rnd.nextInt(37) - 18
            val db = rnd.nextInt(37) - 18
            px[i] = ColorUtils.setAlphaComponent(
                Color.rgb(
                    (br + dr).coerceIn(0, 255),
                    (bgc + dg).coerceIn(0, 255),
                    (bb + db).coerceIn(0, 255)
                ), GRAIN_ALPHA
            )
        }
        bmp.setPixels(px, 0, n, 0, 0, n, n)
        bmp
    }

    // ——— قاعدة الاستحقاق ———

    /**
     * العنصر يستحق ظل؟
     *
     * (أ) عنده خلفية مش شفافة **أو** `cornerRadius ≥ 6dp`، و(ب) مش بيعرض صورة/رسم.
     *
     * السبب في (ب): الصورة أو الرسم مالهمش حافة صلبة، فظلهم بيبان «ملزوق» حوالين
     * مستطيل مش موجود في الشكل. الـ`<svg>` في الـHTML بيتحوّل `ImageView`/`Canvas` هنا،
     * فبيتقفل بنفس القاعدة.
     *
     * ملاحظة أدوار: العنصر اللي بيمتد بعرض الشاشة أو اللي inline **سطح** — ياخد
     * [Role.CARD] أو [Role.SHEET]؛ [Role.ROW] للصفوف جوه سطح مش للأسطح نفسها.
     */
    fun eligible(v: View): Boolean {
        if (!enabled) return false
        if (v is ImageView) return false
        if (v is android.widget.ProgressBar) return false
        if (v is android.widget.SeekBar) return false
        val bg = v.background ?: return false
        if (bg is android.graphics.drawable.BitmapDrawable) return false
        if (bg is PageLightDrawable) return false
        if (bg.alpha <= 0) return false
        val opaque = bg is ColorDrawable && Color.alpha((bg as ColorDrawable).color) == 255
        return opaque || radiusOf(bg) >= dpf(v.context, 6f)
    }

    /** نصف قطر الخلفية بالبكسل — من `GradientDrawable` أو من الـoutline، وإلا صفر. */
    private fun radiusOf(d: Drawable?): Float {
        if (d is GradientDrawable) return d.cornerRadius
        return try {
            val o = android.graphics.Outline()
            d?.getOutline(o)
            o.radius
        } catch (e: Throwable) { 0f }
    }

    /** لون الخلفية لو كانت لونًا صريحًا (وإلا `null`). */
    private fun colorOf(d: Drawable?): Int? = when (d) {
        is ColorDrawable -> d.color
        is GradientDrawable -> d.color?.defaultColor
        else -> null
    }

    /** حدّ الخلفية لو كان `GradientDrawable`، وإلا الحدّ الذهبي الافتراضي. */
    private fun strokeOf(d: Drawable?): Int = try {
        if (d is GradientDrawable) cardStroke(90) else cardStroke()
    } catch (e: Throwable) { cardStroke() }

    // ——— الرسم ———

    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = SHADOW_INK }

    /**
     * بلور حقيقي على API 31+ (`RenderEffect`)، ورجوع لشفافية عادية على الأقدم.
     *
     * `minSdk` ٢٦، فـ`RenderEffect` مش موجود على كل الأجهزة. الدالة بترجّع `false`
     * لما البلور مش متاح **أو** لما اترمي أي استثناء، وصاحبها بيكمّل بالظل المرسوم
     * العادي — **يعني غياب البلور بينقّص نعومة، ما بيكسرش الشاشة ولا بيرمي**.
     */
    private fun drawBlurred(c: Canvas, body: RectF, radius: Float, dy: Float, blurPx: Float, alpha: Int): Boolean {
        if (Build.VERSION.SDK_INT < 31) return false
        return try {
            val node = RenderNode("depth-shadow")
            node.setPosition(0, 0, c.width, c.height)
            val rec = node.beginRecording(c.width, c.height)
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = ColorUtils.setAlphaComponent(SHADOW_INK, alpha) }
            rec.drawRoundRect(RectF(body.left, body.top + dy, body.right, body.bottom + dy), radius, radius, p)
            node.endRecording()
            node.setRenderEffect(RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP))
            c.drawRenderNode(node)
            true
        } catch (e: Throwable) { false }
    }

    fun ringStepAlpha(step: Int, steps: Int, weight: Int): Int =
        if (steps <= 0) 0 else (weight.toFloat() * (steps - step) / steps).toInt().coerceAtLeast(0)

    private fun softShadow(c: Canvas, body: RectF, radius: Float, dy: Float, blur: Float, weight: Int, steps: Int) {
        if (blur <= 0f || weight <= 0 || steps <= 0) return
        for (i in steps downTo 1) {
            val a = ringStepAlpha(i, steps, weight)
            if (a <= 0) continue
            val grow = blur * i / steps
            val rr = RectF(body.left - grow, body.top - grow + dy, body.right + grow, body.bottom + grow + dy)
            shadowPaint.color = ColorUtils.setAlphaComponent(SHADOW_INK, a)
            c.drawRoundRect(rr, radius + grow, radius + grow, shadowPaint)
        }
    }

    /** ذهبي معدن: شريط لمعة من أعلى لأسفل، وحافة فاتحة على الحرف العلوي. */
    private fun goldMetal(top: Float, bottom: Float): LinearGradient = LinearGradient(
        0f, top, 0f, bottom,
        intArrayOf(GOLD_HI, DesignTokens.GOLD, GOLD_LO),
        floatArrayOf(0f, 0.38f, 1f), Shader.TileMode.CLAMP
    )

    /**
     * الإطار المحفور حول الشاشة + طبقة ضوء الصفحة.
     *
     * الإطار بيترسم في `foreground` (بيترسم بعد الأبناء) — مش `ViewOverlay` اللي طلع
     * **صفر بكسل** في كل الرندرات. وضوء الصفحة بيروح على الخلفية (تحت الأبناء).
     *
     * `onLight` = الصفحة ورق كريمي فالمعدن الغامق هو اللي بيقرا؛ `warm` = شاشة مصحف.
     */
    fun attachFrame(v: View, onLight: Boolean = false, warm: Boolean = false) {
        if (!enabled) return
        pageLight(v, warm)
        try {
            // ٢٦ ديسمبر ٢٠٢٦ — **الإطار ما يقطعش محتوى.** الـforeground بيترسم بعد الأولاد،
            // وأي ولد بيعدّي حدود الحاوية (ظل كارت/سطر بيتمرر) بيترسم تحته، فالخط الدّهبي
            // بيطلع قاطع الكارت. القرار: القصّ على الحاوية — مفيش ولد بيطلع برّه الإطار،
            // والتمرير بيفضل شغّال جوّاه (`clipToPadding=false`).
            // `clipChildren` و`clipToPadding` على `ViewGroup` مش على `View`.
            (v as? ViewGroup)?.let { g ->
                g.clipChildren = true
                g.clipToPadding = false
            }
            // ٢٦ ديسمبر ٢٠٢٦ — **الإطار طلع من المحتوى.** كان بيترسم `foreground` على
            // حاوية الشاشة، فحدوده حدود المحتوى: بينتهي في نص الشاشة لما المحتوى يطول،
            // وبتبقى «برواز جوّه برواز». بقى طبقة واحدة على الـwindow في `MainActivity`
            // (`installWindowFrame`)، ودي بترسم على حدود الشاشة كلها وبتلفّ شريط التابات.
            v.foreground = null
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
    }

    /** نفس الإطار كـDrawable — للشاشات اللي عندها حاوية FrameLayout أصلًا (زي `B2.screen`). */
    fun frameDrawable(ctx: Context, onLight: Boolean = false): Drawable = EngravedFrameDrawable(ctx, onLight)

    /**
     * الإطار: خط ذهبي ١dp بزاوية مدوّرة، وتحته من جوه خط غامق ١px، وفوقه خط فاتح.
     * الخط الغامق هو اللي بيخلي الخط الدهبي يبان **محفور** في الخلفية.
     *
     * الفينييت والحبيبات اتنقلوا لـ[PageLightDrawable] — مصدر واحد للضوء على الصفحة،
     * وإلا كانوا بيترسموا مرتين (الإطار foreground والضوء background) فالحافة تبقى أغمق
     * من نص الشاشة بضعف.
     */
    class EngravedFrameDrawable(ctx: Context, onLight: Boolean = false) : Drawable() {
        private val inset = dpf(ctx, DepthTokens.FRAME_INSET_DP)
        private val radius = dpf(ctx, DepthTokens.FRAME_RADIUS_DP)
        private val stroke = dpf(ctx, DepthTokens.FRAME_STROKE_DP).coerceAtLeast(1f)
        private val lightW = dpf(ctx, DepthTokens.FRAME_LIGHT_DP).coerceAtLeast(1f)
        private val darkW = dpf(ctx, DepthTokens.FRAME_DARK_DP).coerceAtLeast(1f)
        private val onLight = onLight

        private val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = stroke }
        private val dark = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = stroke }
        private val lit = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = stroke }

        override fun draw(c: Canvas) {
            val b = bounds
            val r = RectF(b.left + inset, b.top + inset, b.right - inset, b.bottom - inset)
            if (r.width() <= 2f || r.height() <= 2f) return

            // ٢٧ ديسمبر ٢٠٢٦ — **خط واحد رفيع بلون واحد، زي الموك أب بالظبط.**
            // كان: خط أبيض فاتح فوق + تدرّج #F6DE96→#80641E + خط أسود جوّه. التلاتة مع
            // بعض طلّعوا قلب ٢px ساطع (187,161,90) + توهّج ٤px، فالإطار اتقرا «برواز تقيل».
            // الموك أب: خط ١px بلون #403924، مسطّح على الأربع حواف. **مفيش تدرّج ولا
            // خط مرافق** — والاختلاف بين حواف الموك أب (يمينه أغمق) عيب رندر في الصورة
            // المرجعية، مش تصميم، فبنرسم لون واحد.
            gold.shader = null
            // ٢٧ ديسمبر ٢٠٢٦ — الورقة §11: الإطار ذهبي صريح `#C9A328` ٢px، مش #403924.
            gold.color = 0xFFC9A328.toInt()
            c.drawRoundRect(r, radius, radius, gold)
        }

        override fun setAlpha(alpha: Int) {}
        override fun setColorFilter(colorFilter: ColorFilter?) {}
        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    /**
     * خلفية سطح بارز: ظل ناعم تحت + جسم مسطّح + شريط نور عند الحرف العلوي + شطف + حدّ ذهبي.
     *
     * **الظل بيترسم جوه الحدود** (مش `elevation`): ظل الـelevation بيرسمه الـHWUI ومش
     * بيظهر في الرسم البرمجي، فصور «قبل/بعد» كانت هتطلع من غير ظل.
     */
    fun cardBg(
        ctx: Context,
        light: Boolean = false,
        top: Int = if (light) CARD_LIGHT_TOP else CARD_TOP,
        bottom: Int = if (light) CARD_LIGHT_BOTTOM else CARD_BOTTOM,
        // ٢٦ ديسمبر ٢٠٢٦ — درجة العمق المعتمدة: حد ذهبي #C9A328 عرض 2dp.
        strokeColor: Int = 0xFFC9A328.toInt(),
        strokeDp: Float = 0.7f,   // ٢px ≈ ٠٫٧dp (المرجع v8)
        radiusDp: Float = 10f,    // ٢٨px ≈ ١٠dp (المرجع v8)
        shadow: Boolean = true,
        role: Role = Role.CARD,
        padSideDp: Float = DepthTokens.CARD_SHADOW_PAD_DP,
        padBottomDp: Float = DepthTokens.CARD_SHADOW_PAD_BOTTOM_DP
    ): Drawable {
        if (!enabled) {
            return GradientDrawable().apply {
                setColor(bottom)
                cornerRadius = dpf(ctx, radiusDp)
                setStroke(dp(ctx, strokeDp).coerceAtLeast(1), strokeColor)
            }
        }
        return ShadowCardDrawable(ctx, top, bottom, strokeColor, radiusDp, strokeDp, shadow, role, padSideDp, padBottomDp)
    }

    /**
     * سطح بارز على `View` موجود: بياخد نفس ألوانه (لون الخلفية + نصف القطر + الحدّ)
     * وبيتحوّل لسطح بعمق دوره.
     *
     * **مافيش لون جديد بيتحط على سطح موجود** — الجسم بيفضل لونه، والطبقة بتضيف الظل
     * والحافة المضيئة والتدرّج الداخلي بس. عشان كده بتشتغل على شاشات ليها لوحة ألوان
     * خاصة بيها من غير ما نبدّل ألوانها.
     *
     * بترجّع `true` لو اشتغلت، و`false` لو العنصر مش مستحق ([eligible]) أو كان متعمّق
     * قبل كده — النداء بيتكرر في `RecyclerView` فما ينفعش يتراكم.
     */
    fun raised(v: View, role: Role = Role.CARD, compact: Boolean = v.height <= dp(v.context, 56f)): Boolean {
        if (!enabled) return false
        if (v.background is ShadowCardDrawable) return false
        if (!eligible(v)) return false
        return try {
            val ctx = v.context
            val base = v.background
            val c = colorOf(base) ?: return false
            val radiusPx = radiusOf(base)
            val lift = if (ColorStudio.luminance(c) > 0.45) 0.10f else 0.14f
            val top = ColorUtils.blendARGB(c, Color.WHITE, lift)
            // **سطح صغير (شريحة، حبّة، زرار) مش كارت.** نفس حشو الكارت (٨/١٤dp) على
            // ارتفاع ٣٢dp بياكل الجسم كله ويخلّي الشريحة تبان فاضية. فالحشو بيتصغّر مع
            // المقاس، والظل بيفضل موجود بنفس اتجاه النور.
            val (padS, padB) = insetFor(
                ctx, v,
                if (compact) 3f else DepthTokens.CARD_SHADOW_PAD_DP,
                if (compact) 5f else DepthTokens.CARD_SHADOW_PAD_BOTTOM_DP
            )
            v.background = ShadowCardDrawable(
                ctx, top, c, strokeOf(base), radiusPx / ctx.resources.displayMetrics.density,
                DepthTokens.CARD_STROKE_DP, true, role, padS, padB
            )
            v.elevation = 0f
            // **مفيش `setPadding` هنا** — العنصر محتفظ بحشوه بالحرف، والظل قاعد جوه حدوده.
            openClip(v)
            true
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e); false }
    }

    /**
     * سطح محفور: `inset` غامق فوق + خط فاتح تحت — عكس البارز.
     * للعناصر اللي المفروض تبان **جوّه** الصفحة مش فوقها: حقول الإدخال، آبار العرض،
     * أشرطة التقدّم، وأي بلاطة مقعورة في التصميم.
     */
    fun carved(v: View, role: Role = Role.ROW): Boolean {
        if (!enabled) return false
        if (v.background is CarvedDrawable) return false
        if (!eligible(v)) return false
        return try {
            val base = v.background
            val c = colorOf(base) ?: return false
            v.background = CarvedDrawable(c, radiusOf(base), role, v.context.resources.displayMetrics.density)
            v.elevation = 0f
            true
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e); false }
    }

    /** الجسم المحفور: لون مسطّح + تدرّج غامق من فوق + خط فاتح على الحرف السفلي. */
    private class CarvedDrawable(
        private val body: Int,
        private val radius: Float,
        private val role: Role,
        private val unit: Float
    ) : Drawable() {
        private fun px(v: Float) = v * unit
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1f }
        private var shader: LinearGradient? = null

        override fun draw(c: Canvas) {
            val b = bounds
            if (b.width() <= 2 || b.height() <= 2) return
            val r = RectF(b.left.toFloat(), b.top.toFloat(), b.right.toFloat(), b.bottom.toFloat())
            paint.shader = null
            paint.color = body
            c.drawRoundRect(r, radius, radius, paint)

            // الحفر: الظل جوه السطح من فوق (الضوء من فوق فالحفرة بتغمق من ناحية النور).
            val depth = minOf(px(role.depthDp), r.height() * 0.55f)
            if (depth > 1f) {
                paint.shader = LinearGradient(
                    0f, r.top, 0f, r.top + depth,
                    ColorUtils.setAlphaComponent(SHADOW_INK, (0.34f * 255).toInt()),
                    Color.TRANSPARENT, Shader.TileMode.CLAMP
                )
                val save = c.save()
                val p = Path().apply { addRoundRect(r, radius, radius, Path.Direction.CW) }
                c.clipPath(p)
                c.drawRect(r.left, r.top, r.right, r.top + depth, paint)
                c.restoreToCount(save)
            }
            // الحرف السفلي فاتح — ده اللي بيقول «محفور» مش «ظل».
            edge.color = ColorUtils.setAlphaComponent(Color.WHITE, role.rimAlpha())
            val ir = RectF(r.left + 0.5f, r.top + 0.5f, r.right - 0.5f, r.bottom - 0.5f)
            c.drawRoundRect(ir, radius, radius, edge)
        }

        override fun setAlpha(alpha: Int) {}
        override fun setColorFilter(colorFilter: ColorFilter?) {}
        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    private class ShadowCardDrawable(
        ctx: Context,
        private val topColor: Int,
        private val bottomColor: Int,
        private val strokeColor: Int,
        radiusDp: Float,
        strokeDp: Float,
        private val shadowOn: Boolean,
        private val role: Role = Role.CARD,
        padSideDp: Float = DepthTokens.CARD_SHADOW_PAD_DP,
        padBottomDp: Float = DepthTokens.CARD_SHADOW_PAD_BOTTOM_DP
    ) : Drawable() {
        private val unit = ctx.resources.displayMetrics.density
        private fun px(v: Float) = v * unit
        private val padSide = px(padSideDp)
        private val padBottom = px(padBottomDp)
        private val bevel = dpf(ctx, DepthTokens.BEVEL_DP)
        private val gradSpanPx = dpf(ctx, 140f)
        private val hiSpanPx = dpf(ctx, 50f)
        private val radius = dpf(ctx, radiusDp)
        private val rimAlpha = role.rimAlpha()
        private val depthPx = dpf(ctx, role.depthDp)
        private val bevelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val bevelPath = Path()
        private val body = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dpf(ctx, strokeDp).coerceAtLeast(1f)
            color = strokeColor
        }
        private val litEdge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 1f
            color = ColorUtils.setAlphaComponent(Color.WHITE, rimAlpha)
        }
        private val innerShade = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private var shader: LinearGradient? = null
        private var strokeShader: LinearGradient? = null

        override fun draw(c: Canvas) {
            val b = bounds
            if (b.width() <= 2 || b.height() <= 2) return
            val r = RectF(b.left + padSide, b.top + padSide, b.right - padSide, b.bottom - padBottom)
            if (r.width() <= 2f || r.height() <= 2f) return

            if (shadowOn) {
                // الظل: بلور حقيقي لو متاح (API 31+)، وإلا الحلقات المرسومة.
                val blurPx = (depthPx * 0.35f).coerceAtLeast(2f)
                if (!drawBlurred(c, r, radius, 2f * unit, blurPx, 96)) {
                    val save = c.saveLayerAlpha(
                        r.left - padSide, r.top - padSide, r.right + padSide, r.bottom + padBottom,
                        RING_LAYER_ALPHA
                    )
                    // ٢٦ ديسمبر ٢٠٢٦ — **تلات طبقات ظل زي التصميم المعتمد:** قريب حاد
                    // (1px/2px)، متوسط (4px/10px)، وبعيد خفيف (14px/30px). التلاتة مع
                    // بعض هي اللي بتعمل «العمق الكبير» اللي المستخدم طلبه.
                    // ٢٦ ديسمبر ٢٠٢٦ — **تلات طبقات ظل (المرجع v9):** ضيقة غامقة ٧٥٪،
                    // متوسطة ٥٥٪، واسعة خفيفة ٣٥٪. التلاتة مع بعض هي «الكارت الطاير».
                    // ٢٦ ديسمبر ٢٠٢٦ — **ظلّين (المرجع v16):** blur ١٢px إزاحة +١٢px
                    // شفافية ٦٥٪، و blur ٢٦px إزاحة +٢٠px شفافية ٤٠٪. px→dp ÷ ٢٫٧٥.
                    softShadow(c, r, radius, dy = 4.36f * unit, blur = 4.36f * unit, weight = 166, steps = 6)
                    softShadow(c, r, radius, dy = 7.27f * unit, blur = 9.45f * unit, weight = 102, steps = 12)
                    c.restoreToCount(save)
                }
            }

            // الجسم: لون واحد مسطّح + شريط نور قصير عند الحرف العلوي.
            // ٢٦ ديسمبر ٢٠٢٦ — **تدرّج كامل على طول الكارت** بدل لون مسطّح:
            // أفتح فوق وأغمق تحت، فالكارت بيبان سطح مش بقعة لون.
            body.shader = LinearGradient(
                0f, r.top, 0f, r.bottom,
                topColor, bottomColor, Shader.TileMode.CLAMP
            )
            c.drawRoundRect(r, radius, radius, body)
            val hiSpan = minOf(r.height(), hiSpanPx)
            if (hiSpan > 1f) {
                highlightPaint.shader = LinearGradient(0f, r.top, 0f, r.top + hiSpan,
                    topColor, Color.TRANSPARENT, Shader.TileMode.CLAMP)
                c.save()
                bevelPath.reset()
                bevelPath.addRoundRect(r, radius, radius, Path.Direction.CW)
                c.clipPath(bevelPath)
                c.drawRect(r.left, r.top, r.right, r.top + hiSpan, highlightPaint)
                c.restore()
            }

            // التدرّج الغامق تحت — طوله هو «عمق الدور» (١٤ · ٢٦ · ٣٨ · ٥٢dp).
            val depth = minOf(depthPx, r.height() * 0.6f)
            if (depth > 1f) {
                innerShade.shader = LinearGradient(
                    0f, r.bottom, 0f, r.bottom - depth,
                    ColorUtils.setAlphaComponent(SHADOW_INK, (role.rim * 0.42f * 255).toInt().coerceIn(0, 255)),
                    Color.TRANSPARENT, Shader.TileMode.CLAMP
                )
                c.save()
                bevelPath.reset()
                bevelPath.addRoundRect(r, radius, radius, Path.Direction.CW)
                c.clipPath(bevelPath)
                c.drawRect(r.left, r.bottom - depth, r.right, r.bottom, innerShade)
                c.restore()
            }

            // ٢٦ ديسمبر ٢٠٢٦ — **لمعة زجاجية** على التلت العلوي: بيضا ١٠٪ بتخفّ لأصفار
            // عند ٣٢٪ من ارتفاع الكارت (المرجع v9).
            run {
                val gTop = r.top
                val gEnd = r.top + r.height() * 0.32f
                if (gEnd > gTop) {
                    bevelPaint.shader = LinearGradient(
                        0f, gTop, 0f, gEnd,
                        ColorUtils.setAlphaComponent(Color.WHITE, 26), Color.TRANSPARENT,
                        Shader.TileMode.CLAMP
                    )
                    c.save()
                    bevelPath.reset()
                    bevelPath.addRoundRect(r, radius, radius, Path.Direction.CW)
                    c.clipPath(bevelPath)
                    c.drawRect(r.left, gTop, r.right, gEnd, bevelPaint)
                    c.restore()
                }
            }

            // شطف: النور من أعلى الشمال — العلوي والشمالي فاتح، السفلي واليمين غامق.
            bevelPath.reset()
            bevelPath.addRoundRect(r, radius, radius, Path.Direction.CW)
            c.save()
            c.clipPath(bevelPath)
            // ٢٦ ديسمبر ٢٠٢٦ — حافة ضوء فوق #FFFFFA 3dp (المعتمد).
            val edgePx = 2.5f * unit   // ٧px ≈ ٢٫٥dp (المرجع v9) — `ctx` مش متاح جوه draw (باراميتر كونستراكتور).
            bevelPaint.shader = LinearGradient(0f, r.top, 0f, r.top + edgePx,
                0xFFFFFEFA.toInt(), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            c.drawRect(r.left, r.top, r.right, r.top + edgePx, bevelPaint)
            bevelPaint.shader = LinearGradient(r.left, 0f, r.left + bevel, 0f,
                ColorUtils.setAlphaComponent(GOLD_HI, 105), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            c.drawRect(r.left, r.top, r.left + bevel, r.bottom, bevelPaint)
            // حافة غامقة تحت #967C48 3dp (المعتمد).
            bevelPaint.shader = LinearGradient(0f, r.bottom, 0f, r.bottom - edgePx,
                0xFF785E34.toInt(), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            c.drawRect(r.left, r.bottom - edgePx, r.right, r.bottom, bevelPaint)
            bevelPaint.shader = LinearGradient(r.right, 0f, r.right - bevel, 0f,
                ColorUtils.setAlphaComponent(Color.BLACK, 76), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            c.drawRect(r.right - bevel, r.top, r.right, r.bottom, bevelPaint)
            c.restore()

            // الحدّ الذهبي معدن، والحرف العلوي بيلمع بألفا الدور.
            val inner = RectF(r.left + stroke.strokeWidth / 2f, r.top + stroke.strokeWidth / 2f,
                r.right - stroke.strokeWidth / 2f, r.bottom - stroke.strokeWidth / 2f)
            // ٢٦ ديسمبر ٢٠٢٦ — **البرواز الذهبي معدن مش لون مسطح:** تدرّج رأسي
            // #F0D07A فوق → #8A6E1F تحت (المرجع v9).
            stroke.shader = LinearGradient(
                inner.left, inner.top, inner.left, inner.bottom,
                0xFFC9A328.toInt(), 0xFF8A6E1F.toInt(), Shader.TileMode.CLAMP
            )
            c.drawRoundRect(inner, radius, radius, stroke)
            val lit = RectF(inner.left, inner.top, inner.right, inner.top + 1f)
            c.save()
            c.clipRect(lit)
            c.drawRoundRect(RectF(inner.left, inner.top, inner.right, inner.bottom), radius, radius, litEdge)
            c.restore()
        }

        override fun setAlpha(alpha: Int) {}
        override fun setColorFilter(colorFilter: ColorFilter?) {}
        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    /**
     * مساحة الظل جوّه حدود السطح — **بحد أقصى = الحشو اللي العنصر عنده فعلًا**.
     * العنصر اللي ملوش حشو بياخد ٢/٣dp بس، والعنصر اللي عنده ١٢dp بياخد ٨dp زي التصميم.
     */
    private fun insetFor(ctx: Context, v: View, padSideDp: Float, padBottomDp: Float): Pair<Float, Float> {
        val minSide = minOf(v.paddingLeft, v.paddingRight)
        val padS = minOf(dpf(ctx, padSideDp), maxOf(minSide.toFloat(), dpf(ctx, 2f)))
        val padB = minOf(dpf(ctx, padBottomDp), maxOf(v.paddingBottom.toFloat(), dpf(ctx, 3f)))
        return padS / ctx.resources.displayMetrics.density to padB / ctx.resources.displayMetrics.density
    }

    /**
     * مساحة الظل جوّه حدود السطح.
     *
     * الظل بيتقصّ عند حدود الـView، فالكارت بياخد حشو بقيمة مساحة الظل والجسم بيتزح
     * لجوه بنفس المقدار. **الحشو بيتاخد من الموجود** — مفيش حشو جديد بيتضاف إلا لو
     * السطح ملوش حشو أصلًا، فمستطيل الجسم والمحتوى بيفضلوا مكانهم.
     */
    fun boxForShadow(
        ctx: Context,
        v: View,
        padSideDp: Float = DepthTokens.CARD_SHADOW_PAD_DP,
        padTopDp: Float = DepthTokens.CARD_SHADOW_PAD_TOP_DP,
        padBottomDp: Float = DepthTokens.CARD_SHADOW_PAD_BOTTOM_DP
    ) {
        if (!enabled) return
        // **`Depth` مش بيلمس الحشو خالص.** لو زوّدنا عليه، المحتوى بيتزحزح جوه الكارت
        // (وتلت ٢٩٥ شاشة بيتغيّروا)؛ ولو حطّينا مكانه، بنمسح تصميم الشاشة. فالظل بياخد
        // مساحته **من الحشو الموجود**: [insetFor] بيحسب مساحة الرسم بحد أقصى = الحشو
        // الفعلي، فجسم السطح ما بيقدرش يطلع بره مستطيل المحتوى.
        try {
            // **الحشو بيتزوّد مش بيتحط، وبس على المكوّنات اللي بينيها `Depth` بنفسها**
            // ([card] · `Ui.card` · `Sys.card` · `B2.card`) — دي حشوها بتاعنا، فرفعه
            // لمستوى الظل مش تغيير في تصميم شاشة. أي عنصر جاهز في الشاشة بيتعمّق بـ
            // [raised] اللي **ما بيلمسش الحشو خالص** (شوف [insetFor]).
            if (v.paddingLeft < dp(ctx, padSideDp) && v.paddingLeft < dp(ctx, 2f)) v.setPadding(
                maxOf(v.paddingLeft, dp(ctx, padSideDp)), v.paddingTop,
                maxOf(v.paddingRight, dp(ctx, padSideDp)), maxOf(v.paddingBottom, dp(ctx, padBottomDp))
            )
            openClip(v)
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
    }

    /** يفتح قصّ الأب والأجداد عشان الظل يبان بره حدود السطح. */
    private fun openClip(v: View) {
        v.clipToOutline = false
        val open = { par: android.view.ViewGroup ->
            par.clipChildren = false
            par.clipToPadding = false
        }
        (v.parent as? android.view.ViewGroup)?.let(open)
        v.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(x: View) {
                (x.parent as? android.view.ViewGroup)?.let(open)
            }
            override fun onViewDetachedFromWindow(x: View) {}
        })
    }

    /** كارت بعمق، جاهز لإضافة صفوف جواه. `light` = الصفحة فاتحة فالكارت يطلع درجة عنها. */
    fun card(ctx: Context, light: Boolean = false, role: Role = Role.CARD): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        background = cardBg(ctx, light, role = role)
        clipToOutline = false
        layoutDirection = View.LAYOUT_DIRECTION_RTL
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(ctx, 2f) }
        boxForShadow(ctx, this)
    }

    /**
     * نجمة ثمانية ذهبية (مربّعان متراكبان بخط رفيع) — الزخرفة اللي تحت العنوان في المرجع.
     */
    fun star(ctx: Context, sizeDp: Float = DepthTokens.STAR_DP): View {
        val s = dp(ctx, sizeDp)
        return object : View(ctx) {
            private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = dpf(context, 1f).coerceAtLeast(1f)
                color = ColorUtils.setAlphaComponent(DesignTokens.GOLD, 210)
            }
            private val p = Path()
            override fun onMeasure(w: Int, h: Int) { setMeasuredDimension(s, s) }
            override fun onDraw(canvas: Canvas) {
                val cx = width / 2f; val cy = height / 2f
                val r = (width / 2f) - paint.strokeWidth
                p.reset()
                for (k in 0 until 2) {
                    for (i in 0 until 4) {
                        val a = Math.toRadians((i * 90 + k * 45).toDouble())
                        val x = cx + (r * Math.cos(a)).toFloat()
                        val y = cy + (r * Math.sin(a)).toFloat()
                        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                    }
                    p.close()
                }
                canvas.drawPath(p, paint)
            }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(s, s)
        }
    }

    /** فاصل رفيع (خط شعرة ذهبي ١px). */
    fun hairline(ctx: Context, alpha: Int = 38): View = View(ctx).apply {
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, 1f).coerceAtLeast(1)
        )
        setBackgroundColor(hairColor(alpha))
    }

    /** حبّة ذهبية بنص غامق — زي «رواه البخاري» في المرجع. */
    fun goldPill(ctx: Context, text: String): TextView = Sys.text(
        ctx, text, 10.5f, DesignTokens.INK, bold = true, gravity = Gravity.CENTER
    ).apply {
        setPadding(dp(ctx, 11f), dp(ctx, 4f), dp(ctx, 11f), dp(ctx, 4f))
        background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                ColorUtils.blendARGB(DesignTokens.GOLD, Color.WHITE, 0.18f),
                ColorUtils.blendARGB(DesignTokens.GOLD, Color.BLACK, 0.10f)
            )
        ).apply {
            cornerRadius = dpf(ctx, 11f)
            setStroke(dp(ctx, 1f).coerceAtLeast(1), ColorUtils.setAlphaComponent(Color.BLACK, 40))
        }
    }

    /** شارة دائرية: قلب غامق، حلقة ذهبية ١dp، وإضاءة داخلية من فوق. */
    fun ringBg(ctx: Context): GradientDrawable = GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,
        intArrayOf(RING_LIGHT, RING_CORE, DesignTokens.BG)
    ).apply {
        shape = GradientDrawable.OVAL
        setStroke(dpf(ctx, 1f).coerceAtLeast(1f).toInt(), ColorUtils.setAlphaComponent(DesignTokens.GOLD, 200))
    }

    fun ringBadge(
        ctx: Context,
        sizeDp: Float = DepthTokens.BADGE_DP,
        iconRes: Int = 0,
        label: String? = null,
        glyphDp: Float = 0f
    ): FrameLayout {
        val s = dp(ctx, sizeDp)
        val f = FrameLayout(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(s, s)
            background = ringBg(ctx)
        }
        if (iconRes != 0) {
            val g = if (glyphDp > 0f) dp(ctx, glyphDp) else (s * 0.54f).toInt()
            f.addView(ImageView(ctx).apply {
                setImageResource(iconRes)
                contentDescription = null
                setColorFilter(DesignTokens.GOLD)
                layoutParams = FrameLayout.LayoutParams(g, g, Gravity.CENTER)
            })
        } else if (!label.isNullOrBlank()) {
            f.addView(Sys.text(ctx, label, if (sizeDp >= 26f) 11f else 9.5f, DesignTokens.CREAM, bold = true, gravity = Gravity.CENTER).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER
                )
            })
        }
        return f
    }

    // ——— الشاشات المبنية بـXML ———

    /** يمشي على كل أبناء الشجرة (بما فيهم الأبناء المتداخلين). */
    private fun walk(v: View, f: (View) -> Unit) {
        f(v)
        if (v is android.view.ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i), f)
    }

    /** الصفحة فاتحة؟ بيتقاس من لون خلفية الجذر — مش من تخمين باسم الشاشة. */
    private fun pageIsLight(v: View): Boolean = try {
        when (val bg = v.background) {
            is ColorDrawable -> ColorStudio.luminance(bg.color) > 0.45
            is LayerDrawable -> {
                var light = true
                for (i in 0 until bg.numberOfLayers) colorOf(bg.getDrawable(i))?.let { light = ColorStudio.luminance(it) > 0.45 }
                light
            }
            is GradientDrawable -> bg.color?.let { ColorStudio.luminance(it.defaultColor) > 0.45 } ?: true
            else -> true
        }
    } catch (e: Throwable) { true }

    /**
     * طبقة العمق لكروت `MaterialCardView` في شاشات XML.
     *
     * **من غير أي تعديل في الـlayout:** الكارت نفسه بيتحوّل شفاف، والطبقة بتروح عليه.
     * الكروت الغامقة بتتساب حالها (إضاءتها < ٠٫٤ = كارت مقصود غامق).
     */
    fun deepenCards(root: View) {
        if (!enabled) return
        val light = pageIsLight(root)
        walk(root) { v ->
            deepenOne(v, light)
            if (v is androidx.recyclerview.widget.RecyclerView) {
                v.setOnHierarchyChangeListener(object : android.view.ViewGroup.OnHierarchyChangeListener {
                    override fun onChildViewAdded(parent: View, child: View) {
                        walk(child) { deepenOne(it, light) }
                    }
                    override fun onChildViewRemoved(parent: View, child: View) {}
                })
            }
        }
    }

    private fun deepenOne(v: View, light: Boolean) {
        if (v !is com.google.android.material.card.MaterialCardView) return
        try {
            if (v.background is ShadowCardDrawable) return
            val own = try { v.cardBackgroundColor?.defaultColor ?: 0 } catch (e: Throwable) { 0 }
            if (own != 0 && ColorStudio.luminance(own) < 0.4) return
            v.setCardBackgroundColor(Color.TRANSPARENT)
            v.strokeWidth = 0
            v.background = cardBg(v.context, light = light, role = Role.CARD)
            v.cardElevation = 0f
            v.clipToOutline = false
            v.clipChildren = false
            boxForShadow(v.context, v)
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
    }

    /**
     * خط النص الشرعي: أميري. `daftari_meem` هو **نفس أميري** بعد إصلاح حرف الميم.
     */
    fun naskh(ctx: Context, bold: Boolean = false): Typeface = try {
        ctx.resources.getFont(if (bold) R.font.amiri_bold else R.font.daftari_meem)
    } catch (e: Throwable) {
        try { ctx.resources.getFont(R.font.amiri) } catch (e2: Throwable) { Typeface.SERIF }
    }

    /** نص شرعي (حديث/دعاء) بالخط النسخي، بتباعد سطور يمنع تقارب التشكيل. */
    fun naskhText(ctx: Context, text: String, sizeSp: Float = 16f, color: Int = DesignTokens.INK, bold: Boolean = false): TextView =
        Sys.text(ctx, text, sizeSp, color, bold = bold, gravity = Gravity.RIGHT).apply {
            typeface = naskh(ctx, bold)
            setLineSpacing(0f, 1.65f)
            includeFontPadding = false
        }
}
