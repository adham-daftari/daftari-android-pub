package com.daftari.app.quran

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.TextPaint
import android.view.View

/**
 * سطر مصحف مضبوط على عرض المساحة.
 *
 * ١٩ ديسمبر ٢٠٢٦ — السبب: `TextView` بيتوسّط أو بيقطع، ومش بيملا العرض. وسطر المصحف
 * **بيملا العرض من أول حرف لآخر حرف** — ده اللي بيعمل شكل البلوك. فالرسم هنا بإيدينا:
 * بنقيس عرض كل كلمة بالخط، وبعدين بنوزّع الفرق على المسافات بين الكلمات بالتساوي.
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

    /** لوج مرة واحدة لكل View — القيم الفعلية للـpaint (letterSpacing/textScaleX). */
    private var logged = false

    fun setLine(newWords: List<String>, sizePx: Float, face: Typeface?, color: Int, lastLine: Boolean = false) {
        words = newWords
        isLastLine = lastLine
        paint.textSize = sizePx
        if (face != null) paint.typeface = face
        paint.color = color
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
     * ٢١ ديسمبر ٢٠٢٦ — رقم الآية بقى بيترسم **عندنا**، مش بحرف `U+06DD` من الخط.
     * السبب: الرمز في الخط قطره ثابت، فالأرقام ١٠٠ و١٠١ و١٠٦ بتعدّي الدايرة، و۝١
     * بيتقص عند حد الصفحة. فبنفصل الأرقام عن الكلمة ونرسم دايرة على مقاسها.
     */
    private val markerPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        style = android.graphics.Paint.Style.STROKE
    }

    private fun splitMarker(w: String): Pair<String, String> {
        val i = w.lastIndexOf('\u06DD')
        if (i < 0) return w to ""
        val d = w.substring(i + 1)
        if (d.isEmpty() || d.any { it < '\u0660' || it > '\u0669' }) return w to ""
        return w.substring(0, i) to d
    }

    private fun markerDia(digits: String, size: Float): Float =
        size * (1.06f + 0.40f * (digits.length - 1).coerceAtLeast(0))

    /** عرض الكلمة مع علامة الرقم لو معاها. */
    private fun wordWidth(w: String): Float {
        val (body, d) = splitMarker(w)
        return if (d.isEmpty()) paint.measureText(body)
               else paint.measureText(body) + markerDia(d, paint.textSize) * 0.94f
    }

    /** يرسم الكلمة بحيث تكون حافتها اليمين عند `right` (RTL). */
    private fun drawWord(canvas: Canvas, w: String, right: Float, baseline: Float) {
        val (body, d) = splitMarker(w)
        val bw = paint.measureText(body)
        if (d.isEmpty()) { canvas.drawText(body, right - bw, baseline, paint); return }
        canvas.drawText(body, right - bw, baseline, paint)
        val dia = markerDia(d, paint.textSize)
        val cx = right - bw - dia / 2f
        val cy = baseline - paint.textSize * 0.30f
        markerPaint.color = paint.color
        markerPaint.strokeWidth = (paint.textSize * 0.045f).coerceAtLeast(1.5f)
        canvas.drawCircle(cx, cy, dia / 2f, markerPaint)
        val saved = paint.textSize
        paint.textSize = saved * 0.60f
        val dw = paint.measureText(d)
        canvas.drawText(d, cx - dw / 2f, cy + paint.textSize * 0.36f, paint)
        paint.textSize = saved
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

        // ١٩ ديسمبر ٢٠٢٦ — الكشيدة (U+0640) هي اللي المطابع بتستعملها عشان السطر يوصل
        // العرض الكامل من غير ما الفراغات بين الكلمات تكبر. آمنة على النص لو اتحطت
        // بعد حرف بيتوصل باللي بعده بس؛ بعد «ا د ذ ر ز و» بتكسر الشكل، وبعد آخر حرف
        // في الكلمة بتعمل ديل مقطوع. القواعد دي متطبقة في `kashidaSlots`.
        // آخر سطر في الصفحة بيتساب بطوله الطبيعي ومتوسّط، زي المطبوع.
        val drawn: List<String> = if (isLastLine || !allowKashida) words
                                 else stretchWithKashida(words, avail - naturalWidth())

        var sumWords = 0f
        for (x in drawn) sumWords += wordWidth(x)
        val gapIdeal = (avail - sumWords) / (n - 1)
        // ١٩ ديسمبر ٢٠٢٦ — السقف ٢٫٢× كان بيخلّي السطر ما يوصلش العرض لما الكلمات قليلة
        // (شاشة ضيقة · ٣–٤ كلمات)، فيقف في النص ويسيب فراغ على الجنبين — عكس المطبوع.
        // الكشيدة بتشيل أكبر قدر، والباقي بيتوزّع على المسافات لحد ما السطر يمسك العرض.
        // ٢٠ ديسمبر ٢٠٢٦ — في الافتراش (بلا كشيدة) الفراغ بين الكلمات بيسقف عند ١٫٦×
        // عرض المسافة: أكبر من كده السطر بيبان مفرود بالإيد مش مطبوع.
        // ٢١ ديسمبر ٢٠٢٦ — قرار صاحب التطبيق (مرجع «ترتيل»): السطر يمتد لعرض الصفحة
        // **بالكامل**، ومفيش سقف للفراغ. السقف ١٫٦× اللي كان هنا كان بيسيب فراغ في آخر
        // السطر، وده اللي المستخدم شايفه غلط. آخر سطر في الصفحة بس هو اللي بيفضل بطوله
        // الطبيعي ومتوسّط، زي المطبوع.
        // ٢١ ديسمبر ٢٠٢٦ — الافتراش الكامل على سطر ٤ كلمات بيسيب فراغ كبير بين «بسم» و«الله»
        // (شافه صاحب التطبيق في صفحة ١). فالسطر القصير (٥ كلمات أو أقل) بيتوسّط بعرضه
        // الطبيعي زي آخر سطر الصفحة، والباقي (٨–١٥ كلمة) بيفضل ممتد لعرض الصفحة.
        // ٢١ ديسمبر ٢٠٢٦ (٢) — قرار المدير من لقطة صفحة ٢٠٣: **سقف لتمدد المسافات**.
        // السطر اللي محتاج فراغ أكبر من ٢٫٢× عرض المسافة مايتفرّدش لعرض الصفحة: يتوسّط
        // بعرضه الطبيعي (أقصر شوية) بدل ما الكلمات تتباعد وتبان «سايبة مكانها».
        // الكشيدة لسه بتاخد أكبر قدر من التمدد قبل ما نوصل للسقف ده.
        val overStretched = gapIdeal > spaceW * 2.2f
        val shortLine = n <= 5 || overStretched
        val gapMax = if (isLastLine || shortLine) spaceW else Float.MAX_VALUE
        // رقمين بيتطبعوا في اللوج للفحص: القيم الفعلية للـpaint في الوضعين.
        if (!logged) {
            logged = true
            android.util.Log.e("DAFTARI_PAINT", "letterSpacing=" + paint.letterSpacing +
                " textScaleX=" + paint.textScaleX + " allowKashida=" + allowKashida +
                " words=" + n + " avail=" + avail)
        }
        val gap = gapIdeal.coerceIn(spaceW * 0.6f, gapMax)
        val used = sumWords + gap * (n - 1)
        // آخر سطر: بطوله الطبيعي ومتوسّط. الباقي: يبدأ من حد الصفحة (يمين في RTL)
        // فالسطر يخلص عند الحد التاني — افتراش كامل مش متوسّط.
        val start = if ((isLastLine || shortLine) && used < avail) (avail + used) / 2f else avail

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
        /** نفس حساب عرض الكلمة (بالعلامة) للـfit قبل الرسم — بلا حالة. */
        private fun wordWidthStatic(paint: Paint, w: String): Float {
            val i = w.lastIndexOf('\u06DD')
            if (i < 0) return paint.measureText(w)
            val d = w.substring(i + 1)
            if (d.isEmpty() || d.any { it < '\u0660' || it > '\u0669' }) return paint.measureText(w)
            val dia = paint.textSize * (1.06f + 0.40f * (d.length - 1).coerceAtLeast(0))
            return paint.measureText(w.substring(0, i)) + dia * 0.94f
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
