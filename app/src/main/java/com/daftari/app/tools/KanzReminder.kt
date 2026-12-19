package com.daftari.app.tools

import java.util.Calendar
import java.util.TimeZone

/**
 * حساب وقت التذكير اليومي لورد «الكنز».
 * الدالة نقية (بلا أندرويد) عشان تتختبر، والجدولة نفسها في AdhanScheduler مع باقي التذكيرات
 * فتُعاد تلقائيًا بعد إعادة تشغيل الجهاز وتغيير التوقيت.
 * نص الإشعار عام وبلا حكم شرعي، زي باقي إشعارات التطبيق.
 */
object KanzReminder {
    /** مقفول: مفيش تذكير. أي قيمة تانية = دقايق من بداية اليوم (٠..١٤٣٩). */
    const val OFF = -1

    fun valid(minutesOfDay: Int): Boolean = minutesOfDay in 0..1439

    /** أقرب وقت قادم: النهاردة لو الساعة لسه ما عدّتش، وإلا بكرة. */
    fun nextFire(nowMillis: Long, minutesOfDay: Int, zone: TimeZone = TimeZone.getDefault()): Long {
        val h = minutesOfDay / 60
        val m = minutesOfDay % 60
        val cal = Calendar.getInstance(zone)
        cal.timeInMillis = nowMillis
        cal.set(Calendar.HOUR_OF_DAY, h)
        cal.set(Calendar.MINUTE, m)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        if (cal.timeInMillis <= nowMillis) cal.add(Calendar.DAY_OF_YEAR, 1)
        return cal.timeInMillis
    }

    /** «٠٦:٣٠» بأرقام غربية أو عربية. الدالة مستقلة عن أي حالة عامة عشان تفضل ثابتة في الاختبار وفي الشاشة. */
    fun label(minutesOfDay: Int, arabic: Boolean): String {
        val h = minutesOfDay / 60
        val m = minutesOfDay % 60
        val s = String.format(java.util.Locale.ROOT, "%02d:%02d", h, m)
        if (!arabic) return s
        val ar = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')
        val sb = StringBuilder(s.length)
        for (c in s) sb.append(if (c in '0'..'9') ar[c - '0'] else c)
        return sb.toString()
    }
}
