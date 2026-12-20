package com.daftari.app.build.quran

import kotlin.math.roundToInt

/**
 * ITM-0462 — أعمدة لوحات الإحصاء بلا أندرويد.
 *
 * ليه الملف ده موجود: العرض القديم كان `v * 10 / max` بقسمة صحيحة، فالقيمة الصغيرة
 * (١ من ٥٠) بتطلع **صفر عمود** — الرقم اللي عنده ١ بيبان زي اللي عنده صفر. هنا
 * التقريب للنص، وأي قيمة موجبة ليها عمود واحد على الأقل، والسالب بيتقصّ على صفر.
 */
object Qa462Bars {

    const val SCALE = 10

    /** عرض العمود من ٠ لـ[SCALE] — قيمة موجبة = عمود واحد على الأقل. */
    fun width(value: Int, max: Int, scale: Int = SCALE): Int {
        val s = scale.coerceAtLeast(1)
        if (value <= 0 || max <= 0) return 0
        val w = (value.toDouble() * s / max).roundToInt()
        return w.coerceIn(1, s)
    }

    /** صفوف العرض: (التسمية، الرقم، العمود). */
    fun bars(values: List<Pair<String, Int>>, scale: Int = SCALE): List<List<String>> {
        val max = values.maxOfOrNull { it.second } ?: 0
        return values.map { (k, v) ->
            listOf(k, v.toString(), "█".repeat(width(v, max, scale)))
        }
    }

    /** النسبة المئوية مقرّبة — للعرض جنب العمود. */
    fun percent(value: Int, max: Int): Int {
        if (value <= 0 || max <= 0) return 0
        return (value.toDouble() * 100 / max).roundToInt().coerceIn(0, 100)
    }
}
