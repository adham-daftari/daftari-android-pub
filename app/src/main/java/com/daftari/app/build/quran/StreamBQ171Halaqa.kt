package com.daftari.app.build.quran

/**
 * ITM-0171 — حسابات حلقة التحفيظ بلا أندرويد: الدرجة والمتوسط والحضور.
 *
 * ليه الملف ده موجود: متوسط الطالب كان بيتجمع جوّه الشاشة على كل السجلات، ودرجة
 * التسميع بأربعة معايير (حفظ · تجويد · وقف وابتداء · أداء). القواعد هنا: الدرجة
 * من ٠ لـ١٠٠، والمتوسط تقريب لخانة واحدة، والحضور نسبة من عدد الطلاب.
 */
object Qa171Halaqa {

    const val CRITERIA = 4

    /** درجة معيار واحدة: مقصوصة على ٠–١٠٠، وأي قيمة مش رقم = صفر. */
    fun score(v: Int): Int = v.coerceIn(0, 100)

    /** درجة التسميع = متوسط المعايير الأربعة (ناقص = صفر). */
    fun total(haifz: Int, tajweed: Int, waqf: Int, ada: Int): Int {
        val s = score(haifz) + score(tajweed) + score(waqf) + score(ada)
        return s / CRITERIA
    }

    /** متوسط مجموعة سجلات — صفر لو مفيش سجلات (مش قسمة على صفر). */
    fun average(totals: List<Int>): Double {
        if (totals.isEmpty()) return 0.0
        var sum = 0
        for (t in totals) sum += score(t)
        return (sum.toDouble() / totals.size * 10).toInt() / 10.0
    }

    /** نسبة الحضور ٪ — صفر لو مفيش طلاب. */
    fun attendance(present: Int, students: Int): Int {
        if (students <= 0) return 0
        val p = present.coerceIn(0, students)
        return (p * 100) / students
    }
}
