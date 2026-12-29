package com.daftari.app.quran

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.text.TextPaint
import android.view.View
import com.daftari.app.R
import com.daftari.app.build.quran.Qa003Select

/**
 * سطر مصحف مضبوط على عرض المساحة.
 *
 * ٢١ ديسمبر ٢٠٢٦ — **قرار صاحب التطبيق: صفر افتراش حر.** المصحف مش بيفرش السطر
 * بمسافات: سطوره مقطوعة جاهزة، والسطر بيتكسر على قطعه، والمقاس الوحيد اللي بيتغيّر
 * هو حجم الخط لحد ما أطول سطر يدخل العرض. فالسطر بيترسم بطوله الطبيعي محاذي لليمين
 * (بداية RTL)، وآخر سطر في الصفحة بيتوسّط. الكشيدة والتمديد بقوا `justify = false`.
 *
 * وليه كلمة كلمة مش نص كامل: تشكيل الحروف العربية **مش بيتخطى المسافة**، فكل كلمة
 * بتتشكّل لوحدها صح. فالتوزيع على مستوى الكلمة آمن.
 */
class MushafLineView(ctx: Context) : View(ctx) {

    private val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply { isAntiAlias = true }

    var words: List<String> = emptyList()
        private set

    /** ارتفاع السطر بالنقاط — بيتحسب من الخط، مش من مسافة ثابتة. */
    var lineHeight: Float = 0f
        private set

    /**
     * ٢١ ديسمبر ٢٠٢٦ — **الرقم بيتقاس بنسبة من الدايرة الداخلية للوردة، مش من حجم الخط.**
     * المستخدم قالها بالحرف: «الأرقام جوّه الدواير مش ظاهرة أصلًا». القياس على اللقطة:
     * حبر الرقم **٣٧px في دايرة داخلية ٣٤٥px = ١٠٫٧٪** (كروب ٤×) — الرقم كان بيغرق في
     * الزخرفة. الطلب: **٥٥–٦٠٪ من الدايرة الداخلية**، ووزن عريض.
     * `digitScale` بقى **مضاعِف على الهدف** (١٫٠ = الهدف)، وشاشة `RoseSizes` بتغيّره
     * عشان نقارن أربع نسب على نفس الوردة.
     */
    var digitScale: Float = 1.0f

    /**
     * هدف نسبة حبر الرقم **لقطر الوردة** (مش للدايرة الداخلية): ٠٫٥٥ — قرار الوالد
     * بعد قياسه على اللقطة: «الرقم يبقى ٥٥px في وردة ١٠٠px (أو نفس النسبة ٠٫٥٥)».
     * القياس القديم كان ١٤px في وردة ١٠٠px = ١٤٪.
     */
    private val digitInkTarget = 0.55f

    /** آخر سطر في الصفحة: بيتساب بطوله الطبيعي ومتوسّط، زي المطبوع. */
    var isLastLine = false
        private set

    /**
     * ٢٠ ديسمبر ٢٠٢٦ — في وضع الصفحتين الشد بالكشيدة **ممنوع**: على عرض العمود الكبير
     * الكشيدة بتتكرر جوه الكلمة فبتقرا كأن الحروف مفصولة («ا ل ل ه») والتشكيل بيبان
     * بعيد عن حروفه. القرار: الافتراش يمدّد **بين الكلمات بس**، والباقي يتوسّط.
     * **والطولي كمان اتوقف فيه** بعد قياس ٢٠ ديسمبر: كروب صفحة ٣ الطولية ورّى
     * كشيدة مفرطة جوه «ٱللَّه» و«يُخَٰدِعُونَ» — نفس العيب اللي اتشاف في العرض.
     * يعني العيب في الشد نفسه مش في وضع الصفحتين. التمديد بقى **بين الكلمات بس**.
     */
    var allowKashida = false

    /** ٢٢ ديسمبر ٢٠٢٦ — ترتيب السطر في الصفحة، للّوج. */
    var lineIndex = 0

    /**
     * ٢٣ ديسمبر ٢٠٢٦ — QURAN-03: **ضغطة مطوّلة على كلمة**. الـView هو اللي بيعرف
     * الكلمة اللي تحت الإصبع (هندسته من الرسم نفسه)، والمستدعي هو اللي بيعرف الآية
     * والسورة (بيانات الصفحة عنده). فالـView بيبلّغ `(line, wordIndex)` وبس.
     * `null` = مفيش تحديد (زي شاشة مقاسات الوردة) — اللمس بيروح للأب زي الأول.
     */
    var onWordLongPress: ((line: Int, wordIndex: Int) -> Unit)? = null

    // ٢٣ ديسمبر ٢٠٢٦ — هندسة آخر رسم، للضغط. مش حساب تاني: نفس `drawn` و`start`
    // و`squeeze` اللي `onDraw` رسم بيهم، فالكلمة اللي تحت الإصبع هي اللي اترسمت.
    private var hitWidths = FloatArray(0)
    private var hitStart = 0f
    private var hitTotal = 0f
    private var hitScale = 1f
    private var downX = 0f
    private var downY = 0f
    private var downAt = 0L
    private var moved = false

    /**
     * ٢١ ديسمبر ٢٠٢٦ — **مقفول بقرار صاحب التطبيق** («المصحف مش بيفرش»). الكود القديم
     * (توزيع الفرق على المسافات + الكشيدة) سايبه تحت للتجارب، بس مش مسار رسم.
     */
    private val justify = false

    /** لوج مرة واحدة لكل View — القيم الفعلية للـpaint (letterSpacing/textScaleX). */
    private var logged = false

    fun setLine(newWords: List<String>, sizePx: Float, face: Typeface?, color: Int, lastLine: Boolean = false,
                stretch: Float = 100f) {
        words = newWords
        isLastLine = lastLine
        paint.textSize = sizePx
        if (face != null) paint.typeface = face
        paint.color = color
        // ٢١ ديسمبر ٢٠٢٦ — قرار صاحب التطبيق: السطر يتمدد **بالحرف** مش بالمسافة.
        // خط المدينة فيه محور عرض `SCLX` (٥٠–٢٠٠)، والقيمة جاية من القياس في MushafFragment.
        try { paint.fontVariationSettings = "'SCLX' " + stretch.toInt() } catch (e: Throwable) { }
        val fm = paint.fontMetrics
        // ١٫٠٤ بس: سطور المصحف متلاصقة. التكبير بيكبّر الحرف، مش المسافة.
        lineHeight = (fm.descent - fm.ascent) * 1.04f
        requestLayout()
        invalidate()
    }

    /** عرض السطر الطبيعي بلا توزيع. */
    fun naturalWidth(): Float {
        var w = 0f
        for (i in words.indices) {
            w += wordWidth(words[i])
            if (i < words.size - 1) w += paint.measureText(" ")
        }
        return w
    }

    /** أوسع كلمة لوحدها — لو دي أوسع من المساحة، الحجم كبير مش الكلمة تتقطع. */
    fun widestWord(): Float {
        var w = 0f
        for (x in words) { val m = wordWidth(x); if (m > w) w = m }
        return w
    }

    /**
     * ٢١ ديسمبر ٢٠٢٦ — **قرار صاحب التطبيق:** علامة الآية تبقى **وردة المصحف** نفسها،
     * مش دايرة مرسومة بإيدنا. بنرسم حرف `U+06DD` من خط KFGQPC حفص (خط المصحف المدني)،
     * والرقم بيتحط جوّها. والقطر ١٫١٥× ارتفاع السطر — بحجمها في المصحف مش أكبر.
     */
    private val rosePaint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
        try { typeface = resources.getFont(R.font.digitalkhatt_madina) } catch (e: Throwable) { }
    }

    private val roseRect = android.graphics.Rect()

    /** ارتفاع الوردة عند حجم ١٠٠ — خاصية الخط، بتتحسب مرة واحدة. */
    private val roseH100: Float = try {
        rosePaint.textSize = 100f
        rosePaint.getTextBounds("\u06DD", 0, 1, roseRect)
        roseRect.height().toFloat().coerceAtLeast(1f)
    } catch (e: Throwable) { 100f }

    /**
     * ٢١ ديسمبر ٢٠٢٦ — **قطر الدايرة الداخلية للوردة، مقيس من رسم الحرف نفسه.**
     * الوردة حرف واحد (`U+06DD`) بيتغيّر شكله من خط لخط، فالنسبة ما تتخمّنش: بنرسمه
     * مرة واحدة في صورة، ونمسح الصف اللي في نص الحبر — أول فجوة فاتحة بين حبر
     * اليسار وحبر اليمين هي الدايرة الداخلية. النتيجة نسبة من ارتفاع الحرف.
     */
    private val roseInnerRatio: Float = try { measureRoseInnerRatio() } catch (e: Throwable) { 0.88f }

    private fun measureRoseInnerRatio(): Float {
        val n = 200
        val bmp = android.graphics.Bitmap.createBitmap(n, n, android.graphics.Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        rosePaint.textSize = 100f
        rosePaint.getTextBounds("\u06DD", 0, 1, roseRect)
        val big = Math.max(roseRect.width(), roseRect.height()).coerceAtLeast(1)
        rosePaint.textSize = 100f * (n * 0.9f) / big
        rosePaint.getTextBounds("\u06DD", 0, 1, roseRect)
        c.drawText("\u06DD", n / 2f - roseRect.exactCenterX(), n / 2f - roseRect.exactCenterY(), rosePaint)
        val px = IntArray(n * n)
        bmp.getPixels(px, 0, n, 0, 0, n, n)
        val row = n / 2
        var left = -1
        var right = -1
        for (x in 0 until n) if (px[row * n + x] != 0) { left = x; break }
        for (x in n - 1 downTo 0) if (px[row * n + x] != 0) { right = x; break }
        if (left < 0 || right <= left) return 0.88f
        var gapStart = -1
        var gapEnd = -1
        var seenInk = false
        for (x in left..right) {
            if (px[row * n + x] != 0) {
                if (gapStart >= 0 && gapEnd < 0) gapEnd = x - 1
                seenInk = true
            } else if (seenInk && gapStart < 0) gapStart = x
        }
        if (gapStart < 0 || gapEnd < 0) return 0.88f
        val glyphH = roseRect.height().toFloat().coerceAtLeast(1f)
        return ((gapEnd - gapStart + 1).toFloat() / glyphH).coerceIn(0.5f, 0.98f)
    }

    /** رقم الآية.
     * ٢٢ ديسمبر ٢٠٢٦ — **العيب: «٥» طلعت بقعة مليانة، ٧٢٪ حبر مقابل ٢١–٣٩٪ لباقي الأرقام.**
     * القياس على نفس الصفحة: «٥» ٧٢٪ · «١» ٢١٪ · «٢» ٣٢٪ · «٣» ٣٩٪ · «٤» ٣٦٪.
     * السبب في الكود مش في المقاس: كان `amiri_bold` **و** `isFakeBoldText = true`.
     * «٥» قفلة مقفولة — لما الحبر يتكبّر والفيك-بولد يزوّد السماكة، **الفراغ اللي جوّاها
     * بيتسد**، فتبقى كتلة. «١–٤» خطوط مفتوحة فمش بتتأثر. والمدى: كل صفحة فيها ٥ أو ١٥
     * أو ٢٥ … ١٠٥ … ٥٠٥ — يعني أغلب المصحف.
     * الإصلاح بقرار الوالد: **الخط العادي بلا فيك-بولد، وهدف الحبر زي ما هو** — العيب في
     * الجليف مش في الحجم. الحكم بعدها **نسبة الحبر لكل رقم ٠–٩ لازم تبقى متقاربة (٢٠–٤٠٪)**.
     */
    private val digitPaint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
        try { typeface = resources.getFont(R.font.amiri) } catch (e: Throwable) { }
    }

    /** نسبة الحبر جوّا مستطيل الرقم — نفس القياس اللي الوالد قاسه على الصفحة.
     *  بترسم الرقم في صورة لوحده بنفس المقاس والـpaint اللي بيرسمه بيه، وتعدّ البكسلات
     *  اللي فيها حبر ÷ مساحة المستطيل. رقم شاذ = العيب لسه موجود، بشكل تاني. */
    private fun inkFillRatio(text: String, size: Float): Float {
        val w = Math.ceil(digitPaint.measureText(text).toDouble()).toInt().coerceAtLeast(1)
        val b = Rect()
        digitPaint.getTextBounds(text, 0, text.length, b)
        val h = (b.bottom - b.top).coerceAtLeast(1)
        if (w < 2 || h < 2) return -1f
        val bmp = Bitmap.createBitmap(w + 4, h + 4, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        digitPaint.color = 0xFF000000.toInt()
        c.drawText(text, 2f - b.left, 2f - b.top, digitPaint)
        val px = IntArray(bmp.width * bmp.height)
        bmp.getPixels(px, 0, bmp.width, 0, 0, bmp.width, bmp.height)
        var ink = 0
        for (v in px) if ((v ushr 24) > 40) ink++
        val area = w.toFloat() * h.toFloat()
        bmp.recycle()
        return ink / area
    }

    /** رقم الصفحة — بيتحط من MushafFragment عشان لوج الوردة يتطابق مع اللقطة. */
    var page: Int = -1

    /** ٢٢ ديسمبر ٢٠٢٦ — الشاشة بتعيد استخدام نفس الـView لما الصفحة تتغيّر، والعلامة
     * «سجّلت» كانت بتفضل true فالصفحات اللي بعد الأولى ما كانتش بتتسجّل خالص: جولة
     * ٣٧٢٤٢٣٧ طلعت فيها **٥ سطور وردة بس** كلهم صفحة ١، فالحارس ما لقاش رقم من
     * خانتين ولا تلاتة. العلامة بقت **بالصفحة**، مش بالـView.
     *
     * ٢٢ ديسمبر ٢٠٢٦ — **كل رقم بيتسجّل مرة في كل صفحة، مش أول رقم من كل عدد خانات.**
     * الطلب من الوالد: نسبة الحبر تتقاس لكل رقم ٠–٩، لأن «٥» طلعت ٧٢٪ والباقي ٢١–٣٩٪.
     * التسجيل القديم كان بيطلّع رقم واحد لكل عدد خانات، ف٨ و٩ و٠ ما كانوش بيتقاسوا خالص.
     * المفتاح «صفحة:رقم» فكل رقم بيظهر مرة واحدة في الصفحة، واللوج بيفضل صغير. */
    private val roseLoggedKeys = HashSet<String>()

    /** خانة العلامة = قطر الوردة.
     * ٢١ ديسمبر ٢٠٢٦ — **القياس على البكسل، مش على الـpaint.** الوردة كانت ١٫١٥× ارتفاع
     * السطر، وقيست من اللقطة (صفحة ٣، ١٠٨٠ عرض): **٩٩×١٠١px = ٩٫١٧٪ من عرض الشاشة**،
     * ورقمها ١٠px = **٠٫٩٣٪**. مرجع ترتيل: الوردة ٨٥px/٢٠٤٨ = **٤٫١٥٪** والرقم ٢١px =
     * **١٫٠٣٪** — يعني **الوردة كانت ٢٫٢× أكبر من المرجع والرقم حجمه صح**، والنسبة كانت
     * ٠٫١٠ بدل ٠٫٢٥. قرار صاحب التطبيق: الوردة **٠٫٦×** والرقم يوصل النسبة **٠٫٢٥**.
     */
    // ٢٢ ديسمبر ٢٠٢٦ — خانة الوردة بتتوسّع بعدد خانات الرقم. قرار الوالد بعد ما شاف
    // «١٠» بتتقرا «١»: المشكلة مش النسبة، المشكلة إن الرقمين مش لاقيين عرض.
    // خانة ١× · خانتين ١٫٣٣× · تلات ١٫٦٦×.
    /**
     * ٢٢ ديسمبر ٢٠٢٦ — **خانة رقم الآية: دالة واحدة للرسم والقياس.**
     *
     * العيب اللي كشفته الجولة: `need` سالب و`kashida=0` — يعني السطر عرضه الطبيعي
     * أوسع من المساحة **قبل أي شد**. السبب إن الرسم كان بيحسب الخانة
     * `lineHeight * 0.69 * (1 + 0.33×(n−1))`، والقياس (اللي الـfit بيقرر بيه) كان
     * بيحسبها `(descent−ascent) * 1.04 * 1.15` — **صيغتين لنفس الحاجة**. عند رقم
     * بخانة واحدة الفرق ~٠٫٤٦×ارتفاع السطر، وعند SCLX=200 (سقف المحور) الفرق ده
     * بيخلّي القياس يقول «داخل» والرسم يطلع ٧–٣٠px بره الإطار. فبقى فيه دالة واحدة
     * `markerSlot(paint, digits)` بتتنادى من الاتنين — رقمين من نفس المصدر.
     */
    private fun markerWidth(digits: Int): Float = markerSlot(paint, digits)

    private fun splitMarker(w: String): Pair<String, String> {
        val i = w.lastIndexOf('\u06DD')
        if (i < 0) return w to ""
        val d = w.substring(i + 1)
        if (d.isEmpty() || d.any { it < '\u0660' || it > '\u0669' }) return w to ""
        return w.substring(0, i) to d
    }

    /** عرض الكلمة مع علامة الرقم لو معاها. */
    private fun wordWidth(w: String): Float {
        val (body, d) = splitMarker(w)
        return if (d.isEmpty()) paint.measureText(body)
               else paint.measureText(body) + markerWidth(d.length)
    }

    /** يرسم الكلمة بحيث تكون حافتها اليمين عند `right` (RTL). */
    private fun drawWord(canvas: Canvas, w: String, right: Float, baseline: Float) {
        val (body, d) = splitMarker(w)
        val bw = paint.measureText(body)
        if (d.isEmpty()) { canvas.drawText(body, right - bw, baseline, paint); return }
        canvas.drawText(body, right - bw, baseline, paint)
        // الوردة: حرف U+06DD من خط المصحف، على مقاس السطر ومتوسّط في خانته.
        val slot = markerWidth(d.length)
        val cx = right - bw - slot / 2f
        val cy = baseline - lineHeight * 0.36f
        rosePaint.color = paint.color
        rosePaint.textSize = 100f * slot / roseH100
        rosePaint.getTextBounds("\u06DD", 0, 1, roseRect)
        canvas.drawText("\u06DD", cx - roseRect.exactCenterX(), cy - roseRect.exactCenterY(), rosePaint)
        // ٢١ ديسمبر ٢٠٢٦ — **قرار صاحب التطبيق:** الرقم جوّا الوردة يتقري، والقراية أهم من
        // مطابقة نسبة ٠٫٢٥ — دي أرضية مش سقف. الوردة بقت ٠٫٦× (فوق)، والرقم بقى **١٫٦٥**
        // من حجم الخط بدل ٠٫٩٤، بسقف عرض **٠٫٨٦** من خانة الوردة.
        // ٢١ ديسمبر ٢٠٢٦ — و**التمركز بالحبر مش بخط الأساس:** القياس على اللقطة قال إن
        // الرقم كان قاعد ٢٠px تحت القوس العلوي و٣px فوق السفلي — يعني مش متوسّط. دلوقتي
        // بنوسّطه بـ`getTextBounds` بتاع الرقم نفسه، والفراغ بيبقى متساوي فوق وتحت.
        // ٢١ ديسمبر ٢٠٢٦ — **الحجم من الدايرة الداخلية، والتحقق بالحبر المقاس.**
        // مقاس الخط مش هو ارتفاع الحبر (الأرقام العربية-الهندية صغيرة بالنسبة للـem)،
        // فبنضرب المقاس في (الهدف ÷ الحبر المقاس) ٣ مرات لحد ما الحبر يساوي الهدف
        // بالظبط — قياس مش تقدير، وبيشتغل مع أي خط.
        val innerD = slot * roseInnerRatio
        // الهدف من قطر الوردة نفسه، ومضاعِف شاشة المقاسات فوقه.
        // ٢٢ ديسمبر ٢٠٢٦ — **الخانة الواحدة ٠٫٥٠ والخانتين ٠٫٥٥.** السبب مقيس: «١»
        // عند ٥٥٪ طرفها الأعلى بيدخل في زخرفة الوردة العلوية — الكروب ٥× بيوري
        // الساق ماشية جوه الزخرفة، ومكوّن الحبر واحد (المسافة صفر) وبيفصل بس بعد
        // erosion واحد (جسر ١–٢px). المساحة الحرة جوّه الدايرة الداخلية ٥٨px،
        // والرقم ٥٣px منها، فمفيش فاصل. عند ٥٠٪ يبقى ٤٨px ويسيب ~٤px فاصل.
        val target = if (d.length == 1) 0.50f else digitInkTarget
        val targetInk = slot * target * digitScale
        digitPaint.color = paint.color
        // ٢٢ ديسمبر ٢٠٢٦ — تباعد بين الخانات: «١٠» كانت بتلحم لخط واحد.
        // التباعد بيخلّي كل خانة تقرا لوحدها. مفيش تباعد لرقم من خانة واحدة.
        digitPaint.letterSpacing = if (d.length > 1) 0.10f else 0f
        // ٢٢ ديسمبر ٢٠٢٦ — **التطبيع كان على الارتفاع بس، وده كان أصل عيب «٥».**
        // قياس على `amiri.ttf` نفسه (مقاس ٧٢): «١» صندوقه **٤٢×٤٨** و«٥» **٤٢×٣٢** —
        // يعني «٥» **قصير وعريض**. لما بنجبر الارتفاع على الهدف، «٥» بيتكبّر **١٫٥×**
        // أكتر من إخوته، فالسماكة بتزيد ١٫٥× والفراغ اللي جوّاه بيتسد ويبقى بقعة،
        // وعرضه بيطلع بره خانته (٨٩px مقابل ٧٢px على الجهاز). الفيك-بولد كان نص المشكلة،
        // والنص التاني هو ده.
        // الحل بقرار الوالد: **طبّع الاتجاهين** — `min(targetH/inkH, targetW/inkW)` على
        // حدود الجليف الحقيقية من `getTextBounds`، فكل رقم يقعد جوّه خانته بنسبته
        // الطبيعية بدل ما يتمطّ.
        var dSize = slot * 0.6f
        repeat(4) {
            digitPaint.textSize = dSize
            digitPaint.getTextBounds(d, 0, d.length, roseRect)
            val inkH = (roseRect.bottom - roseRect.top).toFloat().coerceAtLeast(1f)
            val inkW = (roseRect.right - roseRect.left).toFloat().coerceAtLeast(1f)
            dSize *= minOf(targetInk / inkH, targetInk / inkW)
        }
        var dw = digitPaint.measureText(d)
        // ٢١ ديسمبر ٢٠٢٦ — السقف بيصغّر بالتساوي، مش بيضغط الحرف. التصغير هنا بيغيّر
        // textSize (مقاس الخط) مش العرض لوحده، فالحرف بيفضل بنسبه الطبيعية وأصغر شوية
        // في الارتفاع — الضغط الأفقي بيشوّه شكل الرقم.
        // والسقف اترفع لـ٠٫٩٢ من الدايرة الداخلية (كان ٠٫٨٦) لأن الدايرة الداخلية
        // مقيسة ٠٫٦٨ من الوردة، ففيه هامش.
        // ٢٢ ديسمبر ٢٠٢٦ — **سقف العرض للخانتين ٠٫٧٩ × الوردة** (قرار الوالد): الخانتين
        // كانت واقفة على ٤٤٫٤٪ لأن السقف ٠٫٦٣ × slot. التلات خانات بتفضل على سقف
        // الدايرة الداخلية — ٥٥٪ فيها مستحيلة هندسيًا (الرقم محتاج أعرض من الوردة).
        // والبوابة: لو الحبر التحم بالزخرفة (الحارس بيقوله merged) نرجع لـ٠٫٦٥.
        val maxW = if (d.length == 2) slot * 0.79f else innerD * 0.92f
        if (dw > maxW && dw > 0f) {
            dSize *= maxW / dw
            digitPaint.textSize = dSize
            dw = digitPaint.measureText(d)
        }
        digitPaint.getTextBounds(d, 0, d.length, roseRect)
        val inkH = (roseRect.bottom - roseRect.top).toFloat()
        val inkMid = (roseRect.top + roseRect.bottom) / 2f
        // ٢٢ ديسمبر ٢٠٢٦ — **الرقم بيتوسّط في المساحة الحرة بين كوزَي الزخرفة، مش في
        // الدايرة كلها.** الكوز العلوي نازل جوّه الدايرة، فأي رقم متوسّط بيلاقيه —
        // الكروب ١× ورّى ساق «١» ملتحمة بالكوز. التنزيل ٤٪ (٣٪ كانت موجودة ⇒ ٧٪).
        // الشرط (الوالد): فاصل ≥ ٢px عند الطرفين، ولو التنزيل قرّب الرقم من الكوز
        // السفلي ننزّل الحجم مش نزوّد التنزيل.
        // ٢٢ ديسمبر ٢٠٢٦ — التنزيل ٧٪ خلّى **الفاصل السفلي ١px** لأطول الأرقام (٥٠–٥١px):
        // المساحة الحرة جوّه الدايرة ٦٧px، فالفرق ١٦–١٧px، والتنزيل ٦٫٩٣px بيسيب
        // ١٫٥px تحت. شرط الوالد **≥٢px عند الطرفين**، فالتنزيل بقى ٦٪ (٥٫٩٤px) →
        // تحت ٢٫٥px وفوق ١٤px. الفرق بكسل واحد ومش بيقرّب الرقم من الكوز العلوي.
        val digitDy = slot * 0.06f
        canvas.drawText(d, cx - dw / 2f, cy - inkMid + digitDy, digitPaint)
        val shouldLog = roseLoggedKeys.add(page.toString() + ":" + d)
        if (shouldLog) {
            // ٢١ ديسمبر ٢٠٢٦ — الإحداثيات بتتقرا بعد التخطيط مش وقت الرسم. الجولة على
            // التابلت رجّعت مركز وردة الفاتحة على بُعد ٣٧px من مكانه الحقيقي، لأن
            // getLocationOnScreen وقت أول رسم بيقرا مكان قديم قبل ما الـScrollView
            // يستقر، والحارس بيقصّ بالإحداثيات دي فيشوف نص السطر بدل الوردة.
            val cxView = cx
            val cyView = cy
            val slotV = slot
            val innerV = innerD
            val inkHV = inkH
            val inkWV = dw
            val sizeV = dSize
            val cappedV = dw >= maxW - 0.5f
            // ٢٢ ديسمبر ٢٠٢٦ — نسبة الحبر لكل رقم في اللوج، كل جولة. الرقم الشاذ («٥»
            // كان ٧٢٪) بيتقفل هنا قبل ما حد يشوفه على الشاشة.
            val fillV = inkFillRatio(d, dSize)
            // مستطيل حبر الرقم في إحداثيات الـView — الحارس بيقيس اللي اترسم جوّاه.
            val left = cxView - dw / 2f
            val baseY = cyView - inkMid + slotV * 0.03f
            val top = baseY + roseRect.top
            val right = cxView + dw / 2f
            val bottom = baseY + roseRect.bottom
            post { logRose(d, cxView, cyView, innerV, slotV, inkHV, inkWV, cappedV, sizeV, fillV, left, top, right, bottom) }
        }
    }

    /** اللوج بعد ما التخطيط يستقر — الإحداثيات من الشاشة ساعتها. */
    private fun logRose(d: String, cxView: Float, cyView: Float, innerD: Float, slot: Float,
                        inkH: Float, dw: Float, capped: Boolean, dSize: Float, fill: Float,
                        left: Float, top: Float, right: Float, bottom: Float) {
        if (!isAttachedToWindow) return
        val loc = IntArray(2)
        getLocationOnScreen(loc)
        val cx = loc[0] + cxView
        val cy = loc[1] + cyView
        run {
            android.util.Log.i("DAFTARI", "DAFTARI_ROSE page=" + page + " digit=" + d +
                " cx=" + cx.toInt() + " cy=" + cy.toInt() +
                " inner_d=" + innerD.toInt() + " inner_ratio=" + roseInnerRatio +
                " slot=" + slot.toInt() + " ink_h=" + inkH.toInt() +
                " ink_w=" + dw.toInt() +
                " ratio_rose_pct=" + (if (slot > 0f) 100f * inkH / slot else 0f) +
                " ratio_inner_pct=" + (if (innerD > 0f) 100f * inkH / innerD else 0f) +
                " capped=" + (if (capped) 1 else 0) +
                " fill_pct=" + (if (fill >= 0f) (fill * 100f).toInt() else -1) +
                " size_px=" + dSize +
                " dy=" + (slot * 0.06f).toInt() +
                " gap_top=" + ((slot * 0.06f) - inkH / 2f + innerD / 2f).toInt() +
                " gap_bottom=" + ((innerD / 2f) - (slot * 0.06f) - inkH / 2f).toInt() +
                " ink_x0=" + (loc[0] + left).toInt() + " ink_y0=" + (loc[1] + top).toInt() +
                " ink_x1=" + (loc[0] + right).toInt() + " ink_y1=" + (loc[1] + bottom).toInt())
        }
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val w = MeasureSpec.getSize(widthSpec)
        setMeasuredDimension(w, Math.ceil(lineHeight.toDouble()).toInt().coerceAtLeast(1))
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (words.isEmpty()) return
        val avail = width.toFloat()
        val n = words.size
        paint.letterSpacing = 0f
        val spaceW = paint.measureText(" ")
        val fm = paint.fontMetrics
        val baseline = (height + (fm.descent - fm.ascent)) / 2f - fm.descent

        if (n == 1) {
            val ww = wordWidth(words[0])
            canvas.drawText(words[0], (avail - ww) / 2f, baseline, paint)
            // ٢٣ ديسمبر ٢٠٢٦ — سطر كلمة واحدة بيتوسّط، فمداه للضغط هو مكانه المرسوم.
            hitWidths = floatArrayOf(ww)
            hitStart = (avail + ww) / 2f
            hitTotal = ww
            hitScale = 1f
            return
        }

        // ٢١ ديسمبر ٢٠٢٦ — **قرار صاحب التطبيق: صفر افتراش حر.** مفيش توزيع فرق على
        // المسافات ومفيش كشيدة: السطر بيتكسر على قطعه الجاهز من المصحف، وبيترسم بطوله
        // الطبيعي محاذي لليمين. المقاس الوحيد اللي بيتغيّر هو حجم الخط لحد ما أطول سطر
        // يدخل العرض (حلقة الـfit في MushafFragment).
        // ٢٢ ديسمبر ٢٠٢٦ — **الكشيدة بتكمّل اللي `SCLX` ما وصلوش.**
        // القياس من لوج الجولة: `avail=1005` ثابت و`natural` بين ٨٦٣٫٩ و١٠٠٢ — يعني
        // الفرق ١٣٨px. والسبب إن محور `SCLX` في خط المدينة سقفه ٢٠٠، وسطور بتحتاج
        // أكتر منه فبتفضل قصيرة (ده اللي بيعمل `LINE_WIDTH_VAR=150`).
        // الحل: `SCLX` الأول (زي ما هو)، وبعده كشيدة عند **حدود الكلمات** بمواضع وصل
        // صحيحة (مش جوّه «ٱللَّه» — قرار ٢٠ ديسمبر) لتقفيل الباقي.
        // **ومفيش افتراش مسافات** (قرار ٢١ ديسمبر): `gap` بيفضل `spaceW` دايمًا.
        val natBefore = naturalWidth()
        val needK = if (!isLastLine) avail - natBefore else 0f
        // ٢٩ ديسمبر ٢٠٢٦ — **العلم بقى مقروء فعلًا.** `allowKashida` كان بيتحط `false`
        // في `MushafFragment` ومحدش بيقراه، فالكشيدة كانت بتشتغل دايمًا. المستخدم شاف
        // «ٱلنَّاس» مفرودة حروف منفصلة في صفحتي ٢ حفص و٦٠٤ شعبة: ٣٦/٣٩ و٥٦/٥٨ كلمة
        // قابلة للكشيدة. القرار: صفر كشيدة جوه الكلمة، والسطر يبقى بأطوال مختلفة.
        var drawn: List<String> = if (allowKashida && needK > 1f) stretchWithKashida(words, needK) else words
        var sumWords = 0f
        for (x in drawn) sumWords += wordWidth(x)
        val gap = spaceW
        var natural = sumWords + gap * (n - 1)
        // ٢٢ ديسمبر ٢٠٢٦ — **الكشيدة كانت بتعدّي حدّ الإطار.** القياس من الجولة:
        // `left=-13` و`-10` و`-8` على صفحات ٢ و٣ و٥٠، و`w=1018` مقابل `avail=1005`.
        // السبب إن `stretchWithKashida` بتقيس عرضها بدالة تانية غير اللي بترسم،
        // فبتفتكر السطر دخل وهو طالع ١٣px بره الشمال. القرار هنا: **بعد الشد،
        // لو العرض عدّى المساحة، الكشيدة كلها تتشال** — السطر يرجع لطوله الطبيعي
        // (اللي حلقة الـfit ضمنت إنه داخل) وأحسن من حرف مقصوص على الحد.
        if (natural > avail + 0.5f && drawn !== words) {
            android.util.Log.i("DAFTARI", "DAFTARI_KASHIDA_CLAMP page=" + page + " line=" + lineIndex +
                " was=" + Math.round(natural) + " avail=" + Math.round(avail))
            drawn = words
            sumWords = 0f
            for (x in drawn) sumWords += wordWidth(x)
            natural = sumWords + gap * (n - 1)
        }
        // ٢٢ ديسمبر ٢٠٢٦ — **الهندسة من التطبيق نفسه، مش من مسح الصورة.**
        // مسح البكسل بيقيس **حبر** الحروف، والفرق بين أعلى حبر وأعلى السطر بيتغيّر
        // مع المحتوى (سطر فيه مدّ نازل مش زي سطر مفيهوش) — فالـpitch المقيس من الحبر
        // بيطلع متغيّر وهو ثابت في التخطيط. الأرقام دي هي التخطيط الفعلي.
        // آخر سطر في الصفحة: بطوله الطبيعي ومتوسّط زي المطبوع. الباقي: من حد الصفحة (RTL).
        val start = if (isLastLine && natural < avail) (avail + natural) / 2f else avail
        val right = start
        val left = start - natural
        // ٢٣ ديسمبر ٢٠٢٦ — **الأرقام دي قبل الضغط، واسمها بقى بيقول كده.**
        // المراجع قاس `left=-5` و`need=-5` على `page=1 line=3` ووصفها «السطر بيطلع بره
        // الإطار». القياس الفعلي من نفس الجولة (`DAFTARI_DRAWN page=1 line=3
        // actual_w=998 actual_left=7 avail_w=1005 over=-7`) و`DAFTARI_FITFINAL
        // drawn_over=0` بيقول إن السطر مرسوم **جوّه** الإطار بفارق ٧px.
        // السبب: `left/right/w` هنا محسوبين من `natural` **قبل** ضغط `textScaleX`،
        // فالاسم كان بيوهم إنه الوضع النهائي. الأسماء بقت `nat_*`، والوضع المرسوم
        // بيتقرا من `DAFTARI_DRAWN` (`actual_left` و`over`).
        android.util.Log.i("DAFTARI", "DAFTARI_LINE_GEOM page=" + page +
            " line=" + lineIndex + " last=" + (if (isLastLine) 1 else 0) +
            " nat_left=" + Math.round(left) + " nat_right=" + Math.round(right) +
            " nat_w=" + Math.round(right - left) + " avail=" + Math.round(avail) +
            " nat=" + Math.round(natBefore) + " nat_need=" + Math.round(needK) +
            " baseline=" + Math.round(baseline) + " kashida=" + drawn.indices.sumOf { kashidaCount(drawn[it]) })
        if (!logged) {
            logged = true
            android.util.Log.e("DAFTARI_PAINT", "justify=" + justify + " letterSpacing=" + paint.letterSpacing +
                " textScaleX=" + paint.textScaleX + " words=" + n + " avail=" + avail + " natural=" + natural)
        }

        // ٢٢ ديسمبر ٢٠٢٦ — **قياس لحظة الرسم النهائي.** قرار صاحب المشروع (٥:٥٦م):
        // «ضيف سطر القياس اللي بيطبع nat وtextScaleX وkashida وavail_w لحظة الرسم
        //  النهائي لكل سطر — عايز أعرف الـ٦٧px جاية منين بالرقم، مش بالترجيح.»
        // وليه: `DAFTARI_FITFINAL` بيقول `max_line_w=946` و`max_drawn_w=1013` —
        // فرق ٦٧px بين المُقاس والمرسوم، والاتنين من نفس الدالة بعد `7a1f46d`.
        // السطر ده بيطبع كل مُدخل بيأثر على العرض **بعد** كل التعديلات (شد/كشيدة/SCLX)
        // وقبل أول `drawWord` بالظبط، وكمان العرض الفعلي بعد آخر كلمة.
        val kashidaNow = drawn.indices.sumOf { kashidaCount(drawn[it]) }
        android.util.Log.i("DAFTARI", "DAFTARI_DRAW page=" + page + " line=" + lineIndex +
            " avail_w=" + Math.round(avail) + " nat_before=" + Math.round(natBefore) +
            " nat_final=" + Math.round(natural) + " sum_words=" + Math.round(sumWords) +
            " gap=" + String.format(java.util.Locale.ROOT, "%.2f", gap) +
            " words=" + n + " textScaleX=" + String.format(java.util.Locale.ROOT, "%.4f", paint.textScaleX) +
            " textSize=" + String.format(java.util.Locale.ROOT, "%.2f", paint.textSize) +
            " kashida=" + kashidaNow + " start=" + Math.round(start) +
            " left=" + Math.round(start - natural) + " drawn_w=" + Math.round(natural) +
            " over=" + Math.round(natural - avail))
        // ٢٢ ديسمبر ٢٠٢٦ — **السطر اللي بيعدّي العرض بيتضغط أفقيًا بدل ما يتقص.**
        // القياس من جولة 51129953383: على الهاتف `avail_w=1005` و`max_drawn_w=1008`
        // (فرق ٣px عند 25.41) و`1018` عند أرضية ١٨؛ وعلى اللوحي `avail_w=1335`
        // و`1337…1347`. حلقة الـfit في `MushafFragment` بقت تصغّر لحد ما الفرق يبقى
        // تحت ٣٪، والباقي بيتقفل هنا: `textScaleX` بيساوي `avail/natural` فالسطر
        // المرسوم = المساحة بالظبط. مفيش حرف مقصوص، والضغط بيطبع في اللوج بالرقم
        // (`DAFTARI_SQUEEZE`) عشان يبان لو كبر. مفيش قص ولا كشيدة زيادة.
        var squeeze = 1f
        if (natural > avail && natural > 0f) {
            squeeze = avail / natural
            canvas.save()
            canvas.scale(squeeze, 1f, start, baseline)
            android.util.Log.i("DAFTARI", "DAFTARI_SQUEEZE page=" + page + " line=" + lineIndex +
                " natural=" + Math.round(natural) + " avail=" + Math.round(avail) +
                " scale=" + String.format(java.util.Locale.ROOT, "%.4f", squeeze))
        }
        var x = start
        for (i in drawn.indices) {
            val word = drawn[i]
            val ww = wordWidth(word)
            drawWord(canvas, word, x, baseline)
            x -= ww
            if (i < drawn.size - 1) x -= gap
        }
        if (squeeze != 1f) canvas.restore()
        // العرض اللي اترسم فعلًا = من `start` لحد آخر نقطة وصلها `x`، مضروب في ضغط
        // السطر لو اشتغل. الرقم ده هو الحكم، مش العرض الطبيعي قبل الضغط.
        val drawnW = (start - x) * squeeze
        android.util.Log.i("DAFTARI", "DAFTARI_DRAWN page=" + page + " line=" + lineIndex +
            " actual_w=" + Math.round(drawnW) + " actual_left=" + Math.round(start - drawnW) +
            " avail_w=" + Math.round(avail) + " over=" + Math.round(drawnW - avail))
        // ٢٣ ديسمبر ٢٠٢٦ — مدى كل كلمة للضغط: عرضها + المسافة اللي بعدها، فالمجموع
        // = `natural` بالظبط (مفيش فجوة بين كلمتين ومفيش تراكب). الفهرس هنا هو نفس
        // فهرس `words` لأن `stretchWithKashida` بترجّع نفس العدد (كشايد جوّه الكلمات).
        hitWidths = FloatArray(drawn.size)
        for (i in drawn.indices) hitWidths[i] = wordWidth(drawn[i]) + (if (i < drawn.size - 1) gap else 0f)
        hitStart = start
        hitTotal = natural
        hitScale = squeeze
    }

    /**
     * ٢٣ ديسمبر ٢٠٢٦ — رقم الكلمة تحت الإحداثي `x` (بإحداثيات الـView)، أو `-1`.
     * الخط عربي: الكلمة الأولى على أقصى اليمين، والقسمة من اليمين (`Qa003Select.wordAt`).
     * لو السطر اتضغط بـ`textScaleX`، الإحداثي بيرجع لفضاء ما قبل الضغط الأول.
     */
    private fun wordIndexAt(x: Float): Int {
        if (hitWidths.isEmpty() || hitTotal <= 0f) return -1
        val xPre = if (hitScale != 1f) hitStart + (x - hitStart) / hitScale else x
        val xLocal = xPre - (hitStart - hitTotal)
        return Qa003Select.wordAt(xLocal, hitWidths, hitTotal)
    }

    /**
     * ٢٣ ديسمبر ٢٠٢٦ — **الضغط المطوّل: ٤٠٠ مللي بإصبع شبه ثابت.** الحركة بتلغي
     * التحديد (السحب للصفحة التالية مش ضغطة)، واللمس بيرجع `true` عشان الـView
     * يستقبل `ACTION_UP`. الأب (`HorizontalScrollView`/البيجر) بيسحب عادي لأنه
     * بياخد الحدث بالـintercept بعد الـslop.
     */
    override fun onTouchEvent(e: android.view.MotionEvent): Boolean {
        val cb = onWordLongPress ?: return super.onTouchEvent(e)
        val slop = android.view.ViewConfiguration.get(context).scaledTouchSlop.toFloat()
        when (e.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN -> {
                downX = e.x; downY = e.y
                downAt = android.os.SystemClock.uptimeMillis(); moved = false
                return true
            }
            android.view.MotionEvent.ACTION_MOVE -> {
                if (Math.abs(e.x - downX) > slop || Math.abs(e.y - downY) > slop) moved = true
                return true
            }
            android.view.MotionEvent.ACTION_UP -> {
                val held = android.os.SystemClock.uptimeMillis() - downAt
                if (!moved && held >= LONG_PRESS_MS) {
                    val i = wordIndexAt(e.x)
                    android.util.Log.e("DAFTARI_SELECT", "page=" + page + " line=" + lineIndex +
                        " word=" + i + " words=" + hitWidths.size + " held_ms=" + held +
                        " x=" + Math.round(e.x) + " start=" + Math.round(hitStart) +
                        " total=" + Math.round(hitTotal))
                    if (i >= 0) cb(lineIndex, i)
                }
                return true
            }
            android.view.MotionEvent.ACTION_CANCEL -> return true
        }
        return super.onTouchEvent(e)
    }

    /** حروف ما بتتوصلش باللي بعدها — الكشيدة بعدها بتكسر الكلمة. */
    private val nonJoining = "اأإآدذرزوؤةىء"

    /** علامة تشكيل/حركة: الكشيدة بتتحط بعد الحرف وحركته، مش بينهم. */
    private fun isMark(c: Char): Boolean {
        val v = c.code
        return (v in 0x0610..0x061A) || (v in 0x064B..0x065F) ||
            (v == 0x0670) || (v in 0x06D6..0x06ED) || (v in 0x08D3..0x08FF)
    }

    /**
     * مواضع إدخال الكشيدة في الكلمة: بعد الحرف وحركته، وبس لو الحرف بيتوصل باللي بعده،
     * وبس لو مش آخر حرف في الكلمة. الكلمة اللي حرفها واحد ملهاش مواضع.
     */
    private fun kashidaSlots(w: String): List<Int> {
        val out = ArrayList<Int>()
        // ١٩ ديسمبر ٢٠٢٦ — الكلمة ممكن تكون لازق فيها علامة نهاية الآية ورقمها (U+06DD).
        // الكشيدة بتتحط في الكلمة العربية بس: مفيش كشيدة جوّه العلامة ولا بينها وبين الرقم.
        val cut = w.indexOf('\u06DD')
        val limit = if (cut >= 0) cut else w.length
        var i = 0
        while (i < limit) {
            val c = w[i]
            if (isMark(c)) { i++; continue }
            var j = i + 1
            while (j < limit && isMark(w[j])) j++
            val lastLetter = j >= limit
            if (!lastLetter && nonJoining.indexOf(c) < 0) out.add(j)
            i = j
        }
        return out
    }

    /** عدد الكشايد في كلمة — للّوج. */
    private fun kashidaCount(w: String): Int = w.count { it == '\u0640' }

    private fun withKashidas(w: String, slots: List<Int>, k: Int): String {
        if (k <= 0 || slots.isEmpty()) return w
        val counts = IntArray(slots.size)
        var left = k
        var idx = 0
        // توزيع بالتبادل على المواضع — مش كل الكشايد في مكان واحد.
        while (left > 0 && idx < k * slots.size) { counts[idx % slots.size]++; idx++; left-- }
        val sb = StringBuilder(w)
        for (s in slots.indices.reversed()) {
            if (counts[s] > 0) {
                var add = ""
                repeat(counts[s]) { add += "\u0640" }
                sb.insert(slots[s], add)
            }
        }
        return sb.toString()
    }

    /**
     * تمديد السطر بالكشيدة لحد العرض المتاح. التوزيع بالتناسب مع عدد المواضع في كل
     * كلمة (الكلمة الطويلة تاخد أكتر)، والباقي بيتوزّع بالتبادل. لو التمديد عدّى العرض
     * (قياس الخط مش خطي بالظبط) بنشيل كشايد لحد ما يدخل — القياس هو الحكم مش الحساب.
     */
    private fun stretchWithKashida(ws: List<String>, need: Float): List<String> {
        if (need <= 0f) return ws
        val slotsPer = ws.map { kashidaSlots(it) }
        val totalSlots = slotsPer.sumOf { it.size }
        if (totalSlots == 0) return ws
        val kWidth = paint.measureText("\u0640").coerceAtLeast(1f)
        var kTotal = (need / kWidth).toInt()
        if (kTotal <= 0) return ws
        // ١٩ ديسمبر ٢٠٢٦ (قرار صاحبه): الشد المفرط عيب. السقف: ٢ كشيدة لكل موضع،
        // و**٨٥٪** من الحاجة على الأكثر للسطر كله (قرار المدير ٢٢ ديسمبر — كان ٦٠٪).
        // لو لسه فيه فراغ، السطر يبقى **أقصر شوية** — أحسن من حروف مسحوبة.
        // ٢٢ ديسمبر ٢٠٢٦ — **قرار المدير: السقف ٨٥٪ مش ١٠٠٪.** الـ١٠٠٪ بيرجّع
        // «الحروف اتفصلت» اللي المستخدم رفضه؛ والـ٦٠٪ كانت بتسيب فرق كبير.
        // ٨٥٪ هو أقصى شد مسموح، والباقي يفضل حدّ معروف في التقرير مش رقم متغشش.
        kTotal = minOf(kTotal, totalSlots * 2, (need * 0.85f / kWidth).toInt())
        val counts = IntArray(ws.size)
        var assigned = 0
        for (i in ws.indices) {
            val share = (kTotal.toFloat() * slotsPer[i].size / totalSlots).toInt()
            counts[i] = minOf(share, slotsPer[i].size * 2)
            assigned += counts[i]
        }
        var left = kTotal - assigned
        var guard = 0
        while (left > 0 && guard < 500) {
            var progressed = false
            for (i in ws.indices) {
                if (left <= 0) break
                if (counts[i] < slotsPer[i].size * 2) { counts[i]++; left--; progressed = true }
            }
            if (!progressed) break
            guard++
        }
        var out = ArrayList<String>(ws.size)
        for (i in ws.indices) out.add(withKashidas(ws[i], slotsPer[i], counts[i]))
        // القياس هو الحكم: لو عدّى العرض نشيل كشايد من أطول الكلمات لحد ما يدخل.
        var widthNow = lineWidth(out)
        var shrink = 0
        while (widthNow > need + naturalWidth() && shrink < 40) {
            var big = -1
            for (i in out.indices) if (counts[i] > 0 && (big < 0 || counts[i] > counts[big])) big = i
            if (big < 0) break
            counts[big]--
            out = ArrayList(ws.size)
            for (i in ws.indices) out.add(withKashidas(ws[i], slotsPer[i], counts[i]))
            widthNow = lineWidth(out)
            shrink++
        }
        return out
    }

    private fun lineWidth(ws: List<String>): Float {
        var w = 0f
        val sp = paint.measureText(" ")
        for (i in ws.indices) {
            w += wordWidth(ws[i])
            if (i < ws.size - 1) w += sp
        }
        return w
    }

    companion object {
        /** مدة الضغطة المطوّلة (QURAN-03) — قرار الوالد: ٤٠٠ مللي. */
        const val LONG_PRESS_MS = 400L
        /**
         * عرض السطر عند قيمة `SCLX` معيّنة — للبحث الثنائي في الـfit.
         * بيرجّع الـpaint لحالته قبل القياس، عشان القياس اللي بعده يبقى على الوضع الطبيعي.
         */
        fun measureAt(paint: Paint, words: List<String>, sclx: Float): Float {
            val old = try { paint.fontVariationSettings } catch (e: Throwable) { null }
            try { paint.fontVariationSettings = "'SCLX' " + sclx.toInt() } catch (e: Throwable) { }
            val w = measure(paint, words)
            try { paint.fontVariationSettings = old } catch (e: Throwable) { }
            return w
        }

        /**
         * **الدالة الوحيدة** لعرض خانة رقم الآية — الرسم والقياس بيستخدموها الاتنين.
         * مدخلها الـpaint بس (مش حالة الـView)، فبتشتغل قبل ما الـView يتولد.
         * الصيغة هي اللي كانت في الرسم قبل التوحيد: ارتفاع السطر × ٠٫٦٩ × (١ + ٠٫٣٣×(n−١)).
         */
        private fun markerSlot(paint: Paint, digits: Int): Float {
            val fm = paint.fontMetrics
            val lh = (fm.descent - fm.ascent) * 1.04f
            return lh * 0.69f * (1f + 0.33f * (digits - 1).coerceAtLeast(0))
        }

        /** نفس حساب عرض الكلمة (بالعلامة) للـfit قبل الرسم — بلا حالة. */
        private fun wordWidthStatic(paint: Paint, w: String): Float {
            val i = w.lastIndexOf('\u06DD')
            if (i < 0) return paint.measureText(w)
            val d = w.substring(i + 1)
            if (d.isEmpty() || d.any { it < '\u0660' || it > '\u0669' }) return paint.measureText(w)
            // ٢٢ ديسمبر ٢٠٢٦ — نفس دالة الرسم بالحرف (كانت صيغة تانية ⇒ قياس بيكدب).
            return paint.measureText(w.substring(0, i)) + markerSlot(paint, d.length)
        }
        /** عرض طبيعي لكلمات بسطر عند حجم معيّن — للـfit قبل الرسم. */
        fun measure(paint: Paint, words: List<String>): Float {
            var w = 0f
            for (i in words.indices) {
                w += wordWidthStatic(paint, words[i])
                if (i < words.size - 1) w += paint.measureText(" ")
            }
            return w
        }
    }

}
