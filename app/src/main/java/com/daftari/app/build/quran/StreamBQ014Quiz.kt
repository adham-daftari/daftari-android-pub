package com.daftari.app.build.quran

/**
 * ٢١ ديسمبر ٢٠٢٦ — نتيجة الاختبار (`Quran13`) وخصائصه (`Quran14`).
 *
 * العيوب المقيسة:
 * ١) النسبة كانت `right * 100 / total` (تقريب لتحت)، فـ٢٩ من ٤٠ كانت بتتعرض **٧٢٪**
 *    وهي ٧٢٫٥ — والفرق بيبان عند حد النجاح.
 * ٢) حكم النجاح ماكانش له تعريف واحد: الشاشة بتقارن النسبة المعروضة بالنسبة المطلوبة.
 *    الصح: **عدد الإجابات الصح المطلوب** = سقف(total × نسبة / ١٠٠)، والحكم عليه.
 * ٣) «وقت» الاختبار كان بيتعرض في الإعدادات وما بيتطبّقش في الجولة — الوحدة دي بتعطي
 *    `remainingSec` و`expired` عشان الشاشة تقدر تطبّقه.
 */
object Qa014Quiz {

    /** أقل عدد إجابات صح للنجاح: سقف(total × pct / ١٠٠). */
    fun neededCorrect(total: Int, passPct: Int): Int {
        if (total <= 0) return 0
        val p = passPct.coerceIn(0, 100)
        return (total * p + 99) / 100
    }

    fun isPass(right: Int, total: Int, passPct: Int): Boolean {
        if (total <= 0) return false
        return right.coerceAtLeast(0) >= neededCorrect(total, passPct)
    }

    /** النسبة بتقريب نص-لفوق (٢٩/٤٠ = ٧٢٫٥ → ٧٣)، وبلا قسمة على صفر. */
    fun percent(right: Int, total: Int): Int {
        if (total <= 0) return 0
        val r = right.coerceIn(0, total)
        return (r * 200 + total) / (total * 2)
    }

    /** ثواني فاضلة من حد زمني. `limitSec = 0` يعني بلا حد → `null`. */
    fun remainingSec(limitSec: Int, elapsedSec: Int): Int? {
        if (limitSec <= 0) return null
        return (limitSec - elapsedSec.coerceAtLeast(0)).coerceAtLeast(0)
    }

    fun expired(limitSec: Int, elapsedSec: Int): Boolean =
        limitSec > 0 && elapsedSec.coerceAtLeast(0) >= limitSec

    /** فهارس الأسئلة الغلط — لـ«مراجعة الغلط». */
    fun wrongIndices(picked: List<Int>, ok: List<Int>): List<Int> {
        val n = minOf(picked.size, ok.size)
        val out = ArrayList<Int>()
        for (i in 0 until n) if (picked[i] != ok[i]) out.add(i)
        return out
    }
}
