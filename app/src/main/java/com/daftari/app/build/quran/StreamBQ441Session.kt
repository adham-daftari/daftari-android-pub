package com.daftari.app.build.quran

/**
 * ITM-0441 — موضع اليوم في «جلسة اليوم» بلا أندرويد.
 *
 * ليه الملف ده موجود: الترتيب اليومي محسوب من عدد آيات المصحف، والحساب كان جوّه
 * الشاشة بلا قياس. الخطأ اللي بيتقاس هنا: سورة/آية برّه الحدود، وموضع عام أكبر من
 * المصحف، وقسمة على صفر لو البيانات ناقصة.
 */
object Qa441Session {

    /** رقم الآية العام (يبدأ من ١) لموضع سورة/آية. برّه الحدود → ٠. */
    fun globalIndex(counts: IntArray, sura: Int, ayah: Int): Int {
        if (counts.isEmpty()) return 0
        if (sura < 1 || sura > counts.size) return 0
        if (ayah < 1 || ayah > counts[sura - 1]) return 0
        var n = 0
        for (i in 0 until sura - 1) n += counts[i]
        return n + ayah
    }

    /** العكس: من الرقم العام لسورة/آية. برّه الحدود → (١، ١). */
    fun locate(counts: IntArray, idx: Int): Pair<Int, Int> {
        if (counts.isEmpty()) return 1 to 1
        val total = counts.sum()
        val i = idx.coerceIn(1, total.coerceAtLeast(1))
        var left = i
        for (s in counts.indices) {
            if (left <= counts[s]) return (s + 1) to left
            left -= counts[s]
        }
        return counts.size to counts.last()
    }

    /**
     * أول آية في جلسة اليوم: (رقم اليوم × حجم الجلسة) على عدد آيات المصحف.
     * الترتيب ثابت ودوري — نفس اليوم بيدي نفس المقطع دايمًا.
     */
    fun dayStart(day: Int, size: Int, total: Int): Int {
        if (total <= 0 || size <= 0) return 0
        val d = day.coerceAtLeast(0)
        return ((d.toLong() * size) % total).toInt() + 1
    }

    /** مدى جلسة اليوم [من، إلى] — بيتلف على آخر المصحف لو المقطع طلع برّه. */
    fun dayRange(day: Int, size: Int, total: Int): Pair<Int, Int> {
        val start = dayStart(day, size, total)
        if (start <= 0) return 0 to 0
        val n = size.coerceAtMost(total)
        val end = start + n - 1
        return start to if (end > total) end - total else end
    }
}
