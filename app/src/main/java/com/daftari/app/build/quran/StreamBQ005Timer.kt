package com.daftari.app.build.quran

/**
 * ٢١ ديسمبر ٢٠٢٦ — مؤقت التركيز (`Quran05`).
 *
 * عيبان مقيسان في الشاشة:
 * ١) «إيقاف مؤقت» كان بيحفظ `baseSec = elapsed()` **بثواني صحيحة**، فالكسور بتضيع مع
 *    كل إيقاف: عشر إيقافات = لحد ١٠ ثواني مش مسجّلة في جلسة ساعتين.
 * ٢) لو ساعة الجهاز رجعت لورا (مزامنة وقت، تغيير يدوي)، `now - startedAt` بيبقى سالب
 *    فالمؤقت بيعرض سالب والجلسة بتتحفظ بالسالب.
 *
 * الوحدة دي بتحسب بالملي ثانية، وبتحصر الناتج عند صفر.
 */
object Qa005Timer {

    /** أقل مدة تتحفظ كجلسة — ٥ ثواني (نفس شرط الشاشة). */
    const val MIN_SESSION_MS: Long = 5_000L

    /**
     * الزمن المتراكم. [baseMs] المتراكم قبل آخر تشغيل، [startedAtMs] لحظة آخر تشغيل،
     * [nowMs] دلوقتي. الناتج دايمًا ≥ ٠.
     */
    fun elapsedMs(baseMs: Long, startedAtMs: Long, nowMs: Long, running: Boolean): Long {
        val base = baseMs.coerceAtLeast(0L)
        if (!running) return base
        val delta = nowMs - startedAtMs
        if (delta <= 0L) return base
        return base + delta
    }

    /** `mm:ss`، والساعات بتتحوّل لدقايق (`75:03`) — نفس شكل الشاشة. */
    fun format(ms: Long): String {
        val total = ms.coerceAtLeast(0L) / 1000L
        val mm = total / 60
        val ss = total % 60
        return (if (mm < 10) "0" else "") + mm + ":" + (if (ss < 10) "0" else "") + ss
    }

    /** الثواني الكاملة المحفوظة — التقريب لتحت عن قصد (ما نزوّدش وقت مش متقرأ). */
    fun savedSeconds(ms: Long): Long = ms.coerceAtLeast(0L) / 1000L

    /** جلسة تستاهل تتسجل؟ */
    fun saveable(ms: Long): Boolean = ms >= MIN_SESSION_MS
}
