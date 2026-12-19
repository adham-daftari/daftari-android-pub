package com.daftari.app.quran

import com.daftari.app.ui.design.AppColors

/**
 * وضع التركيز في القراءة (البند ٩ من ضياء) — المنطق الخالص، بلا اعتماديات أندرويد.
 *
 * ضغطة واحدة تُخفي كل عناصر الواجهة وتعيدها، والقرص بالإصبعين يغيّر حجم النص،
 * والسحب من الحافة يقلّب الصفحة. ودفء اللون (حساس الإضاءة) اختياري ويمكن إيقافه.
 */
object FocusMode {

    /** أقل وأكبر حجم خط للمصحف. */
    const val MIN_SIZE = 14f
    // ١٩ ديسمبر ٢٠٢٦: ٤٤ → ٩٦. طلب المستخدم «أعلى خط ممكن»؛ الحجم اللي بيتقفل عنده
    // هو اللي يفضل مقروء على شاشة ١٠٨٠ (بيتقاس بلقطات، مش برقم).
    const val MAX_SIZE = 96f

    /** نسبة الحافة من عرض الشاشة اللي يبدأ منها سحب تقليب الصفحة. */
    const val EDGE_FRACTION = 0.12f

    /** أقل مسافة أفقية (بالنسبة لعرض الشاشة) تُعتبر سحبًا للتقليب. */
    const val MIN_TURN_FRACTION = 0.18f

    /** ضغطة واحدة تبدّل إظهار/إخفاء عناصر الواجهة. */
    fun chromeVisibleAfterTap(current: Boolean): Boolean = !current

    /** ٠ = مش من الحافة، ‎-١‎ = الحافة اليمنى (السابقة)، +١ = الحافة اليسرى (التالية). */
    fun edgeOf(x: Float, width: Int, fraction: Float = EDGE_FRACTION): Int {
        if (width <= 0) return 0
        val edge = width * fraction
        return when {
            x <= edge -> 1
            x >= width - edge -> -1
            else -> 0
        }
    }

    /**
     * نتيجة سحب بدأ من حافة: يرجّع اتجاه التقليب (‎-١‎ سابق، +١ تالي) أو ٠ لو الحركة
     * مش كفاية أو مش في الاتجاه الصح.
     */
    fun turnFor(edge: Int, dx: Float, width: Int, minFraction: Float = MIN_TURN_FRACTION): Int {
        if (edge == 0 || width <= 0) return 0
        val min = width * minFraction
        return when {
            edge == 1 && dx < -min -> 1      // سحب من اليسار لليسار = الصفحة التالية
            edge == -1 && dx > min -> -1     // سحب من اليمين لليمين = الصفحة السابقة
            else -> 0
        }
    }

    /** حجم الخط بعد القرص، محدود بين [MIN_SIZE] و[MAX_SIZE]. */
    fun sizeAfterPinch(base: Float, scale: Float): Float {
        if (base <= 0f || scale <= 0f || scale.isNaN()) return clampSize(base)
        return clampSize(base * scale)
    }

    fun clampSize(v: Float): Float = if (v.isNaN()) MIN_SIZE else v.coerceIn(MIN_SIZE, MAX_SIZE)

    /** دفء اللون بالحساس بيشتغل بس لو المستخدم مفعّله والوضع مش ساكن. */
    fun warmthEnabled(userEnabled: Boolean, still: Boolean): Boolean = userEnabled && !still

    /** إزاحة دفء اللون من قراءة الحساس: قيمتها بين ‎-١‎ و+١. */
    fun warmthOffset(lux: Float, targetLux: Float = 40f): Float {
        if (lux <= 0f || targetLux <= 0f) return 0f
        val ratio = (targetLux / lux).coerceIn(0.25f, 4f)
        return ((ratio - 1f) / 3f).coerceIn(-1f, 1f)
    }

    /** يدفّي لون الورق حسب قراءة الحساس: [offset] من ‎-١‎ (أبرد) إلى +١ (أدفأ). */
    fun warmPaper(base: Int, offset: Float): Int {
        val k = offset.coerceIn(-1f, 1f)
        val target = if (k >= 0f) AppColors.c_f3e3c8 else AppColors.c_f2f6fa
        val amount = kotlin.math.abs(k) * 0.22f
        fun ch(c: Int, t2: Int) = (c + (t2 - c) * amount).toInt().coerceIn(0, 255)
        return android.graphics.Color.rgb(
            ch(android.graphics.Color.red(base), android.graphics.Color.red(target)),
            ch(android.graphics.Color.green(base), android.graphics.Color.green(target)),
            ch(android.graphics.Color.blue(base), android.graphics.Color.blue(target))
        )
    }
}
