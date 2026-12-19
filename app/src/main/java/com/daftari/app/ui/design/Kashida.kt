package com.daftari.app.ui.design

import android.content.Context
import android.util.AttributeSet
import android.widget.TextView

/**
 * محاذاة العناوين بالكشيدة (SYS-131).
 *
 * الكشيدة (U+0640) بتتحط بين حرفين **متصلين** بس، وبعد تشكيل الحرف الأول مش قبله،
 * عشان الحركة تفضل ملزوقة بحرفها وما يحصلش قصّ للتشكيل. مفيش كشيدة في أول كلمة،
 * ولا قبل مسافة أو ترقيم، ولا اتنين ورا بعض.
 *
 * الدالة نقية: بتاخد `measure` كـlambda، فالاختبار بيشتغل بلا شاشة ولا خط حقيقي.
 */
object Kashida {

    const val TATWEEL = '\u0640'

    /** حروف ما بتوصلش باللي بعدها، فالكشيدة بعدها بتبان مقطوعة. */
    private const val NON_JOINING = "اأإآدذرزوؤةءى"

    /** تشكيل وعلامات فوق الحرف: ما ينفعش كشيدة بين الحرف وعلامته. */
    private fun isMark(c: Char): Boolean =
        c in '\u064B'..'\u065F' || c == '\u0670' || c == '\u06D6' || c == '\u06DF'

    /** حرف عربي أساسي (مش كشيدة، مش تشكيل). */
    private fun isBase(c: Char): Boolean =
        (c in '\u0621'..'\u064A' || c == '\u0671') && c != TATWEEL && !isMark(c)

    private fun joinsForward(c: Char): Boolean = isBase(c) && NON_JOINING.indexOf(c) < 0

    /**
     * مواضع الكشيدة الممكنة: فهرس في النص الأصلي بيتحط قبله.
     * الموضع بيتحسب **بعد** تشكيل الحرف الأول وقبل الحرف اللي بعده.
     */
    fun gaps(text: String): List<Int> {
        val out = ArrayList<Int>()
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (!isBase(c)) { i++; continue }
            var j = i + 1
            while (j < text.length && isMark(text[j])) j++          // تشكيل الحرف الأول
            if (joinsForward(c) && j < text.length && isBase(text[j]) && text[j] != TATWEEL) {
                out.add(j)
            }
            i = j
        }
        return out
    }

    private fun build(text: String, gaps: List<Int>, counts: IntArray): String {
        if (gaps.isEmpty()) return text
        val sb = StringBuilder(text.length + counts.sum())
        var prev = 0
        for (k in gaps.indices) {
            sb.append(text, prev, gaps[k])
            repeat(counts[k]) { sb.append(TATWEEL) }
            prev = gaps[k]
        }
        sb.append(text, prev, text.length)
        return sb.toString()
    }

    /**
     * توزيع كشيدة لحد ما العرض يوصل [targetPx] أو ما يبقاش فيه موضع صالح.
 * الافتراضي كشيدة واحدة لكل موضع: اتنين ورا بعض بيبانوا خطًّا مش مدًّا (العيب اللي التست بيمنعه).
     * بيرجّع النص الأصلي زي ما هو لو كان واصل أصلًا أو مفيش مواضع.
     */
    fun justify(text: String, measure: (String) -> Float, targetPx: Float, maxPerGap: Int = 1): String {
        if (text.isBlank() || targetPx <= 0f || maxPerGap <= 0) return text
        val gaps = gaps(text)
        if (gaps.isEmpty()) return text
        if (measure(text) >= targetPx) return text
        val counts = IntArray(gaps.size)
        val budget = gaps.size * maxPerGap
        var added = 0
        while (added < budget) {
            var bestK = -1
            var bestOver = Float.MAX_VALUE
            var bestUnder = -1f
            for (k in gaps.indices) {
                if (counts[k] >= maxPerGap) continue
                counts[k]++
                val w = measure(build(text, gaps, counts))
                counts[k]--
                if (w >= targetPx) {
                    if (w - targetPx < bestOver) { bestOver = w - targetPx; bestK = k }
                } else if (w > bestUnder) { bestUnder = w; bestK = k }
            }
            if (bestK < 0) break
            counts[bestK]++
            added++
            if (measure(build(text, gaps, counts)) >= targetPx) break
        }
        return build(text, gaps, counts)
    }

    /** هل النص فيه كشيدة؟ */
    fun hasKashida(s: String): Boolean = s.indexOf(TATWEEL) >= 0
}

/**
 * عنوان بيرسم نفسه بالكشيدة على عرضه الحقيقي (SYS-131).
 *
 * الكشيدة محتاجة العرض قبل الرسم، والعرض مش معروف وقت إنشاء الـView — فالتوزيع
 * بيحصل في [onLayout] بعد ما العرض يستقر، مش في [onMeasure]: تغيير النص جوّه القياس
 * بيكسر إعادة التخطيط في أندرويد. النص الأصلي بيتحفظ في [setTitle] عشان كل مرة تبدأ منه.
 */
class KashidaTitleView @JvmOverloads constructor(
    ctx: Context,
    attrs: AttributeSet? = null
) : TextView(ctx, attrs) {

    private var original: String? = null
    private var reflowing = false

    /** يحط النص الأصلي (بلا كشيدة) ويعرضه. */
    fun setTitle(t: String) {
        original = t
        text = t
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed, l, t, r, b)
        if (reflowing) return
        val src = original ?: return
        val avail = (r - l) - paddingLeft - paddingRight
        if (avail <= 0) return
        val measure = measurerHook ?: { s: String -> paint.measureText(s) }
        val natural = measure(src)
        // عنوان قصير ما يتمطّطش على عرض السطر: الكشيدة للسطر اللي قرب يمتلي بس.
        val j = if (natural >= avail * MIN_FILL && natural < avail)
            Kashida.justify(src, measure, avail.toFloat()) else src
        if (j != text) {
            reflowing = true
            try { text = j } finally { reflowing = false }
            requestLayout()
        }
    }

    companion object {
        /** أقل نسبة من السطر لازم العنوان يوصلها قبل ما نمدّه بكشيدة. */
        const val MIN_FILL = 0.75f

        /** خطّاف للاختبار: قياس وهمي بلا خط حقيقي. */
        @JvmStatic
        var measurerHook: ((String) -> Float)? = null
    }
}
