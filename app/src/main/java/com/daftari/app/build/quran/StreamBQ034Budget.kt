package com.daftari.app.build.quran

/**
 * ٢١ ديسمبر ٢٠٢٦ — ميزانية الحفظ (`Quran34`).
 *
 * العيب اللي الوحدة دي بتقفله: الشاشة كانت بتحسب الطاقة ثم تاخد كل نسبة بقسمة صحيحة
 * لوحدها (`total * pct / 100`)، فالباقي كان بيضيع. مثال مقيس: ٧ دقايق × ٣ آيات = ٢١ آية،
 * ٤٠٪ + ٤٠٪ + ٢٠٪ = ٨ + ٨ + ٤ = **٢٠** — يعني «طاقة اليوم ٢١» وجدولها ٢٠.
 * وكمان لو المستخدم دخل نسب مجموعها أكبر من ١٠٠، «البعيد» كان بيبقى صفر والنسب المعروضة
 * تفضل ١٢٠٪.
 *
 * القاعدة هنا: **مجموع الأقسام = الطاقة بالظبط**، والنسب بتتطبيع قبل القسمة.
 */
object Qa034Budget {

    data class Split(val newAyahs: Int, val nearAyahs: Int, val farAyahs: Int) {
        val total: Int get() = newAyahs + nearAyahs + farAyahs
    }

    /**
     * نسب مقيسة: كل نسبة محصورة ٠–١٠٠، ولو المجموع > ١٠٠ بتتطبيع بنسبة بعضها،
     * ولو الاتنين صفر النتيجة ١٠٠٪ جديد (مفيش مراجعة بلا حفظ جديد).
     */
    fun normalize(newPct: Int, nearPct: Int): Triple<Int, Int, Int> {
        val n = newPct.coerceIn(0, 100)
        val r = nearPct.coerceIn(0, 100)
        val sum = n + r
        if (sum == 0) return Triple(100, 0, 0)
        if (sum > 100) {
            val nn = n * 100 / sum
            val rr = r * 100 / sum
            return Triple(nn, rr, 100 - nn - rr)
        }
        return Triple(n, r, 100 - sum)
    }

    /**
     * قسمة الطاقة على الأقسام التلاتة. الباقي من القسمة الصحيحة بيروح للبعيد،
     * فمجموع التلاتة = `totalAyahs` دايمًا.
     */
    fun split(totalAyahs: Int, newPct: Int, nearPct: Int): Split {
        val t = totalAyahs.coerceAtLeast(0)
        val (n, r, _) = normalize(newPct, nearPct)
        val nw = t * n / 100
        val nr = t * r / 100
        return Split(nw, nr, t - nw - nr)
    }

    /** كام يوم يخلّص جزء (٢٠٠ آية تقديرًا) بالحفظ الجديد اليومي. صفر = مفيش حفظ جديد. */
    fun daysPerJuz(juzAyahs: Int, newAyahs: Int): Int =
        if (newAyahs <= 0) 0 else (juzAyahs.coerceAtLeast(1) + newAyahs - 1) / newAyahs
}
