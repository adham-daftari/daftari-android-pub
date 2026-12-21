package com.daftari.app.quran

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.TextPaint
import android.view.View
import com.daftari.app.R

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
     * ٢١ ديسمبر ٢٠٢٦ — مقاس الرقم جوّا الوردة كنسبة من حجم الخط. الافتراضي ١٫٣٠ (≈٢١px)،
     * وشاشة `RoseSizes` بتغيّره عشان نقارن أربع مقاسات على نفس الوردة في لقطة واحدة.
     */
    var digitScale: Float = 1.30f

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

    /** خانة العلامة = قطر الوردة.
     * ٢١ ديسمبر ٢٠٢٦ — **القياس على البكسل، مش على الـpaint.** الوردة كانت ١٫١٥× ارتفاع
     * السطر، وقيست من اللقطة (صفحة ٣، ١٠٨٠ عرض): **٩٩×١٠١px = ٩٫١٧٪ من عرض الشاشة**،
     * ورقمها ١٠px = **٠٫٩٣٪**. مرجع ترتيل: الوردة ٨٥px/٢٠٤٨ = **٤٫١٥٪** والرقم ٢١px =
     * **١٫٠٣٪** — يعني **الوردة كانت ٢٫٢× أكبر من المرجع والرقم حجمه صح**، والنسبة كانت
     * ٠٫١٠ بدل ٠٫٢٥. قرار صاحب التطبيق: الوردة **٠٫٦×** والرقم يوصل النسبة **٠٫٢٥**.
     */
    private fun markerWidth(): Float = lineHeight * 0.69f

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
               else paint.measureText(body) + markerWidth()
    }

    /** يرسم الكلمة بحيث تكون حافتها اليمين عند `right` (RTL). */
    private fun drawWord(canvas: Canvas, w: String, right: Float, baseline: Float) {
        val (body, d) = splitMarker(w)
        val bw = paint.measureText(body)
        if (d.isEmpty()) { canvas.drawText(body, right - bw, baseline, paint); return }
        canvas.drawText(body, right - bw, baseline, paint)
        // الوردة: حرف U+06DD من خط المصحف، على مقاس السطر ومتوسّط في خانته.
        val slot = markerWidth()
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
        val saved = paint.textSize
        val wasBold = paint.isFakeBoldText
        paint.isFakeBoldText = true
        // ٢١ ديسمبر ٢٠٢٦ — **٢٧px طلع بيلامس القوس.** قياس اللقطة: الفراغ فوق ٢px وتحت ٨px،
        // والرقم من خانتين (١٤/١٥) بيلمس زخرفة الوردة على الجنبين. فنزلنا لـ**١٫٣٠** (≈٢١px)
        // وسقف العرض **٠٫٧٠** من الخانة، والرقم بيتزحلق **٠٫٠٥ من الخانة لتحت** عشان يبقى
        // متوسّط بصريًا (زخرفة الوردة فوق بتخلي مركز الحبر فوق مركز الوعاء).
        var dSize = saved * digitScale
        paint.textSize = dSize
        var dw = paint.measureText(d)
        val maxW = slot * 0.70f
        if (dw > maxW && dw > 0f) {
            dSize *= maxW / dw
            paint.textSize = dSize
            dw = paint.measureText(d)
        }
        paint.getTextBounds(d, 0, d.length, roseRect)
        val inkMid = (roseRect.top + roseRect.bottom) / 2f
        canvas.drawText(d, cx - dw / 2f, cy - inkMid + slot * 0.05f, paint)
        paint.textSize = saved
        paint.isFakeBoldText = wasBold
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
            return
        }

        // ٢١ ديسمبر ٢٠٢٦ — **قرار صاحب التطبيق: صفر افتراش حر.** مفيش توزيع فرق على
        // المسافات ومفيش كشيدة: السطر بيتكسر على قطعه الجاهز من المصحف، وبيترسم بطوله
        // الطبيعي محاذي لليمين. المقاس الوحيد اللي بيتغيّر هو حجم الخط لحد ما أطول سطر
        // يدخل العرض (حلقة الـfit في MushafFragment).
        val drawn: List<String> = if (justify && !isLastLine) stretchWithKashida(words, avail - naturalWidth()) else words
        var sumWords = 0f
        for (x in drawn) sumWords += wordWidth(x)
        val gap = if (justify) ((avail - sumWords) / (n - 1)).coerceAtLeast(spaceW * 0.6f) else spaceW
        val natural = sumWords + gap * (n - 1)
        if (!logged) {
            logged = true
            android.util.Log.e("DAFTARI_PAINT", "justify=" + justify + " letterSpacing=" + paint.letterSpacing +
                " textScaleX=" + paint.textScaleX + " words=" + n + " avail=" + avail + " natural=" + natural)
        }
        // آخر سطر في الصفحة: بطوله الطبيعي ومتوسّط زي المطبوع. الباقي: من حد الصفحة (RTL).
        val start = if (isLastLine && natural < avail) (avail + natural) / 2f else avail

        var x = start
        for (i in drawn.indices) {
            val word = drawn[i]
            val ww = wordWidth(word)
            drawWord(canvas, word, x, baseline)
            x -= ww
            if (i < drawn.size - 1) x -= gap
        }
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
        // و٦٠٪ من الحاجة على الأكثر للسطر كله. لو لسه فيه فراغ، السطر يبقى **أقصر
        // شوية** ومتوسّط — أحسن من حروف مسحوبة ومتشكيل بيبان بعيد عن حروفه.
        kTotal = minOf(kTotal, totalSlots * 2, (need * 0.6f / kWidth).toInt())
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

        /** نفس حساب عرض الكلمة (بالعلامة) للـfit قبل الرسم — بلا حالة. */
        private fun wordWidthStatic(paint: Paint, w: String): Float {
            val i = w.lastIndexOf('\u06DD')
            if (i < 0) return paint.measureText(w)
            val d = w.substring(i + 1)
            if (d.isEmpty() || d.any { it < '\u0660' || it > '\u0669' }) return paint.measureText(w)
            val fm = paint.fontMetrics
            val marker = (fm.descent - fm.ascent) * 1.04f * 1.15f
            return paint.measureText(w.substring(0, i)) + marker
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
