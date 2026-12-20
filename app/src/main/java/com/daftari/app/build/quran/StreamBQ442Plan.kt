package com.daftari.app.build.quran

/**
 * ITM-0442 — تقسيم خطة القراءة على الأيام بلا أندرويد.
 *
 * ليه الملف ده موجود: القسمة القديمة كانت `ceil(count / days)` وتضربها في رقم اليوم،
 * فلما الأيام تبقى أكتر من نص الآيات (٤٠ آية على ٣٠ يوم) اليوم ٢١ بيطلع «٥١ إلى ٤٠» —
 * مدى مقلوب، وأيام مالهاش آيات. التقسيم هنا بيوزّع الباقي على أول الأيام: كل يوم
 * بياخد `floor` أو `floor+1`، والمديات متلاصقة وبتغطي السورة كلها مرة واحدة.
 */
object Qa442Plan {

    /** عدد آيات كل يوم، بالترتيب. مجموعها = عدد الآيات دايمًا. */
    fun perDay(count: Int, days: Int): List<Int> {
        if (count <= 0 || days <= 0) return emptyList()
        val base = count / days
        val extra = count % days
        val out = ArrayList<Int>(days)
        for (d in 0 until days) out.add(if (d < extra) base + 1 else base)
        return out
    }

    /** مدى اليوم (يبدأ من ١) أو null لو اليوم برّه الخطة أو مالهوش آيات. */
    fun dayRange(count: Int, days: Int, day: Int): IntRange? {
        if (day < 0 || day >= days) return null
        var start = 1
        for (d in 0 until day) start += perDay(count, days).getOrElse(d) { 0 }
        val len = perDay(count, days).getOrElse(day) { 0 }
        if (len <= 0) return null
        return start..(start + len - 1)
    }

    /** كل أيام الخطة مرة واحدة — للمعاينة قبل ما تبدأ. */
    fun allRanges(count: Int, days: Int): List<IntRange?> = (0 until days).map { dayRange(count, days, it) }

    /** هل التقسيم سليم: متلاصق، بلا فجوات، وبيغطي ١..count. */
    fun isComplete(count: Int, days: Int): Boolean {
        if (count <= 0 || days <= 0) return false
        val r = allRanges(count, days).filterNotNull()
        if (r.isEmpty()) return false
        if (r.first().first != 1 || r.last().last != count) return false
        for (i in 1 until r.size) if (r[i].first != r[i - 1].last + 1) return false
        return true
    }
}
