package com.daftari.app.build.quran

/**
 * ITM-0435 — سياسة عمر تسجيلات «وضع الصدى» بلا أندرويد.
 *
 * ليه الملف ده موجود: القرار (١٨ ديسمبر) إن التسجيل يمسح لما الجلسة تخلص، وأي تسجيل
 * فاضل يتمسح بعد ٧ أيام. القاعدة دي كانت جوّه الشاشة بلا قياس، والفرق بين «٧ أيام»
 * و«٨ أيام» مش بيتشاف بالعين.
 */
object Qa435Retention {

    const val MAX_AGE_DAYS = 7L
    private const val DAY_MS = 24L * 60L * 60L * 1000L

    /** حدّ العمر: أي ملف آخر تعديل له قبل اللحظة دي لازم يتمسح. */
    fun cutoff(now: Long): Long = now - MAX_AGE_DAYS * DAY_MS

    /** الملفات المنتهية (بالمواضع) من قايمة أوقات آخر تعديل. */
    fun expiredIndexes(mtimes: List<Long>, now: Long): List<Int> {
        val limit = cutoff(now)
        val out = ArrayList<Int>()
        for (i in mtimes.indices) if (mtimes[i] < limit) out.add(i)
        return out
    }

    fun expiredCount(mtimes: List<Long>, now: Long): Int = expiredIndexes(mtimes, now).size

    /** ملف عمره بالظبط ٧ أيام لسه جوه الحد (بيتمسح بعد كده)، والساعة الغلط في المستقبل ما بتخلصوش. */
    fun isExpired(mtime: Long, now: Long): Boolean = mtime < cutoff(now)
}
