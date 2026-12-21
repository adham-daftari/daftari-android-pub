package com.daftari.app.build.quran

import kotlin.math.pow

/**
 * ITM-0014 — نسبة التباين (WCAG) بلا أندرويد.
 *
 * ليه الملف ده موجود: الشاشة بتقول «تباين ألوان كافٍ»، والقرار ده بيتاخد من رقم.
 * القواعد هنا هي معادلة WCAG الرسمية: قناة اللون بتتحوّل لخطّي، واللمعان نسبي،
 * والنسبة = (الأفتح + ٠٫٠٥) / (الأغمق + ٠٫٠٥). الحدود: ٤٫٥ للنص العادي و٣ للنص الكبير.
 */
object Qa014Contrast {

    const val AA_NORMAL = 4.5
    const val AA_LARGE = 3.0

    /** قناة لون (٠–٢٥٥) → قيمة خطّية زي ما WCAG بتقول. */
    fun channel(v: Int): Double {
        val s = v.coerceIn(0, 255) / 255.0
        return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
    }

    fun luminance(argb: Int): Double {
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        return 0.2126 * channel(r) + 0.7152 * channel(g) + 0.0722 * channel(b)
    }

    /** نسبة التباين من ١ لـ٢١. */
    fun ratio(fg: Int, bg: Int): Double {
        val a = luminance(fg)
        val b = luminance(bg)
        val hi = maxOf(a, b)
        val lo = minOf(a, b)
        return (hi + 0.05) / (lo + 0.05)
    }

    /** بيمرّ AA؟ النص الكبير (١٨pt أو ١٤pt عريض) حدّه ٣، والعادي ٤٫٥. */
    fun passesAA(fg: Int, bg: Int, largeText: Boolean = false): Boolean =
        ratio(fg, bg) >= (if (largeText) AA_LARGE else AA_NORMAL)

    /** النسبة بخانة عشرية واحدة للعرض. */
    fun label(fg: Int, bg: Int): String {
        val r = ratio(fg, bg)
        val rounded = (r * 10).toInt() / 10.0
        return rounded.toString() + ":1"
    }
}
