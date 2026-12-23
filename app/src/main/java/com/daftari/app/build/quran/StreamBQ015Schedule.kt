package com.daftari.app.build.quran

import java.time.LocalDate
import java.time.LocalDateTime

/**
 * ٢٣ ديسمبر ٢٠٢٦ — مواعيد الدروس (`Quran15`).
 *
 * العيوب المقيسة في الشاشة:
 * ١) الترتيب كان `sortedBy { it.optString("time") }` — ترتيب نصي، فـ«8:30» بيجي **بعد**
 *    «20:00» لأن '8' أكبر من '2'. الجدول بيطلع مش مرتب.
 * ٢) الوقت كان بيتحفظ زي ما المستخدم كتبه: «25:99» بيتحفظ، وبعدين `nextLesson` بيحصره
 *    لـ23:59 بصمت — يعني الموعد اللي شايفه مش الموعد اللي بيتحسب.
 * ٣) «الدرس الجاي» كان بيتحسب بـ`substringBefore(":")` — أي صيغة تانية (نقطة، مسافة)
 *    بتتخطى الموعد بصمت من غير أي رسالة.
 *
 * الوحدة دي بتتحقق من الصيغة، وبتطبّعها، وبتختار الموعد الجاي من تاريخ معلن.
 */
object Qa015Schedule {

    /** أيام الأسبوع بترتيب الشاشة: السبت ٠ … الجمعة ٦ (مش ترتيب ISO). */
    val DAY_NAMES = listOf("السبت", "الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة")

    /** فهرس اليوم في ترتيب الشاشة. */
    fun dayIndex(d: LocalDate): Int = (d.dayOfWeek.value + 1) % 7

    /**
     * يقرأ «20:30» · «8:5» · «8» ويرجّع (ساعة، دقيقة) بعد التحقق، أو `null` لو مش وقت صالح.
     * الأرقام العربية الهندية مقبولة كمان (٨:٣٠).
     */
    fun parseTime(raw: String): Pair<Int, Int>? {
        val s = raw.trim()
        if (s.isEmpty()) return null
        val norm = StringBuilder()
        for (ch in s) {
            val i = "٠١٢٣٤٥٦٧٨٩".indexOf(ch)
            norm.append(if (i >= 0) ('0' + i) else ch)
        }
        val parts = norm.toString().split(":")
        if (parts.size > 2) return null
        val hh = parts[0].toIntOrNull() ?: return null
        val mm = if (parts.size == 2) (parts[1].toIntOrNull() ?: return null) else 0
        if (hh !in 0..23 || mm !in 0..59) return null
        return hh to mm
    }

    /** «20:30» — شكل التخزين والعرض الموحّد. `null` لو الوقت مش صالح. */
    fun normalize(raw: String): String? {
        val t = parseTime(raw) ?: return null
        return two(t.first) + ":" + two(t.second)
    }

    private fun two(n: Int): String = if (n < 10) "0" + n else n.toString()

    /** مفتاح ترتيب رقمي (دقايق من منتصف الليل) — بدل الترتيب النصي. */
    fun minutesOfDay(raw: String): Int? {
        val t = parseTime(raw) ?: return null
        return t.first * 60 + t.second
    }

    /** يرتّب المواعيد نصًّا صحيحًا: الأوقات غير الصالحة في الآخر بترتيب ظهورها. */
    fun sortTimes(times: List<String>): List<String> =
        times.sortedWith(compareBy({ minutesOfDay(it) ?: Int.MAX_VALUE }, { it }))

    /**
     * أول مرة يجي فيها هذا الموعد بعد [now]، خلال [daysAhead] يوم.
     * بيرجّع `null` لو الوقت مش صالح أو اليوم خارج ٠–٦.
     */
    fun nextOccurrence(now: LocalDateTime, dayIdx: Int, time: String, daysAhead: Int = 8): LocalDateTime? {
        if (dayIdx !in 0..6) return null
        val t = parseTime(time) ?: return null
        for (add in 0..daysAhead.coerceAtLeast(0)) {
            val d = now.toLocalDate().plusDays(add.toLong())
            if (dayIndex(d) != dayIdx) continue
            val at = d.atTime(t.first, t.second)
            if (at.isAfter(now)) return at
        }
        return null
    }
}
