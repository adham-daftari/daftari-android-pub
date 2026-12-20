package com.daftari.app.build.quran

/**
 * ITM-0177 — حساب مؤقت الخطبة بلا أندرويد.
 *
 * ليه الملف ده موجود: المؤقت بيعدّ من وقت البدء (مش من عدّاد بيتنقص كل نص ثانية)،
 * عشان ما يتأخرش لو الجهاز نام. القواعد: الوقت المتبقي = المدة − (الآن − وقت البدء)،
 * مش بيبقى سالب، والإيقاف بيحفظ المتبقي، والاستكمال بيبدأ من جديد.
 */
object Qa177Timer {

    /** «05:30» — دقايق:ثواني بخانتين. */
    fun clock(ms: Long): String {
        val s = (ms / 1000L).coerceAtLeast(0L)
        val mm = s / 60
        val ss = s % 60
        return (if (mm < 10) "0" else "") + mm + ":" + (if (ss < 10) "0" else "") + ss
    }

    /** المتبقي وقت التشغيل: المدة ناقص اللي عدّى، وبحد أدنى صفر. */
    fun remaining(leftMs: Long, elapsedMs: Long): Long =
        (leftMs - elapsedMs.coerceAtLeast(0L)).coerceAtLeast(0L)

    /** خلص؟ (المتبقي صفر) */
    fun finished(leftMs: Long, elapsedMs: Long): Boolean = remaining(leftMs, elapsedMs) <= 0L

    /** مدة بالدقايق مقصوصة على حدود الشاشة ١–١٨٠. */
    fun minutes(raw: Int): Int = raw.coerceIn(1, 180)

    /** نص المدة اللي بيتحفظ (بيدعم الإدخال العربي). */
    fun minutes(raw: String): Int = minutes(raw.trim().toIntOrNull() ?: 15)
}
