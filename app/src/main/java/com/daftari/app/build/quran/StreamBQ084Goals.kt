package com.daftari.app.build.quran

/**
 * ITM-0084 — أهداف طويلة المدى بلا أندرويد.
 *
 * ليه الملف ده موجود: النسبة والأيام المتبقية كانت بتتحسب جوّه الشاشة، والقسمة على
 * «خطوات في اليوم» ممكن تكون على صفر لو الإعداد اتخرّب. القواعد: الخطوة محصورة بين
 * ٠ والعدد الكلي، والنسبة ٪، والأيام المتبقية تقريب لأعلى (نص يوم = يوم).
 */
object Qa084Goals {

    fun clampDone(done: Int, steps: Int): Int = done.coerceIn(0, steps.coerceAtLeast(0))

    fun percent(done: Int, steps: Int): Int {
        if (steps <= 0) return 0
        return (clampDone(done, steps) * 100) / steps
    }

    /** أيام متبقية بسرعة [perDay] خطوة في اليوم — تقريب لأعلى، وصفر لو خلص. */
    fun daysLeft(done: Int, steps: Int, perDay: Int): Int {
        val left = steps.coerceAtLeast(0) - clampDone(done, steps)
        if (left <= 0) return 0
        val per = perDay.coerceAtLeast(1)
        return (left + per - 1) / per
    }

    fun finished(done: Int, steps: Int): Boolean = steps > 0 && clampDone(done, steps) >= steps
}
