package com.daftari.app.build.quran

/**
 * ITM-0388 — خطة الحفظ الكلاسيكية (سبق · سبقي · منزل) بلا أندرويد.
 *
 * ليه الملف ده موجود: المقادير اليومية كانت بتتقصّ في مكان وبتتجمع في مكان تاني،
 * والجدول سبعة أيام بيدور على اليوم الحالي. القواعد هنا: كل مقدار له حد أعلى،
 * والإجمالي مجموعهم، و«تم» بيتسجّل بمفتاح (اليوم|التاريخ) عشان أسبوع جديد ما يورّثش
 * علامات الأسبوع اللي قبله.
 */
object Qa388Plan {

    const val MAX_SABQ = 20
    const val MAX_SABQI = 40
    const val MAX_MANZIL = 200

    val DAYS = listOf("السبت", "الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة")

    fun sabq(v: Int): Int = v.coerceIn(0, MAX_SABQ)
    fun sabqi(v: Int): Int = v.coerceIn(0, MAX_SABQI)
    fun manzil(v: Int): Int = v.coerceIn(0, MAX_MANZIL)

    fun dailyTotal(sabq: Int, sabqi: Int, manzil: Int): Int =
        this.sabq(sabq) + this.sabqi(sabqi) + this.manzil(manzil)

    /** مفتاح اليوم في الجدول: (اسم اليوم|التاريخ) — أسبوع جديد = مفاتيح جديدة. */
    fun dayKey(day: String, date: String): String = day.trim() + "|" + date.trim()

    /**
     * ترتيب اليوم في الأسبوع اللي بيبدأ بالسبت.
     * java.time: الاثنين = ١ … الأحد = ٧ → السبت ٦ يصبح ٠، والأحد ٧ يصبح ١.
     */
    fun indexOf(dayOfWeekValue: Int): Int = if (dayOfWeekValue in 1..7) (dayOfWeekValue + 1) % 7 else 0

    /** نسبة إنجاز الأسبوع من الأيام المعلّمة. */
    fun weekPercent(doneKeys: Set<String>, date: String): Int {
        if (DAYS.isEmpty()) return 0
        val n = DAYS.count { doneKeys.contains(dayKey(it, date)) }
        return (n * 100) / DAYS.size
    }
}
