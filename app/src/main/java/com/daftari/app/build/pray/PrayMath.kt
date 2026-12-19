package com.daftari.app.build.pray

import java.time.LocalDate

/**
 * حساب صافي — **مفيش أي اعتماد على أندرويد**، عشان يتكومبايل ويتشغّل لوحده:
 * `kotlinc PrayMath.kt DhikrMath.kt VerifyPure.kt -include-runtime -d v.jar && java -jar v.jar`
 *
 * كل دالة هنا كانت جوه `build()` في شاشة، واتنقلت عشان تبقى قابلة للاختبار الحقيقي
 * مش بالقراية.
 */
object PrayMath {

    /** المقاطع الفاضية جوّه نافذة، مرتّبة من الأطول. المدخل مقاطع مشغولة بالدقايق. */
    fun gaps(busy: List<Pair<Int, Int>>, startMin: Int, endMin: Int): List<Pair<Int, Int>> {
        val b = busy.map { (a, bb) -> if (bb > a) a to bb else a to (a + 60) }.sortedBy { it.first }
        var cur = startMin
        val out = ArrayList<Pair<Int, Int>>()
        for ((a, bb) in b) {
            if (bb <= cur || a >= endMin) continue
            if (a > cur) out.add(cur to Math.min(a, endMin))
            cur = Math.max(cur, bb)
            if (cur >= endMin) break
        }
        if (cur < endMin) out.add(cur to endMin)
        return out.filter { it.second - it.first >= 10 }.sortedByDescending { it.second - it.first }
    }

    /** سلسلة أيام متصلة مع سماح غياب: [grace] يوم مسموح قبل ما السلسلة تتكسر. */
    fun streakDays(done: Set<String>, today: LocalDate, grace: Int): Int {
        var n = 0
        var used = 0
        var d = today
        for (step in 0 until 400) {
            if (done.contains(d.toString())) n++ else if (used < grace) used++ else break
            d = d.minusDays(1)
        }
        return n
    }

    /** سلسلة أيام متصلة مع أيام عذر: العذر بيحفظ السلسلة من غير ما يزوّد عدد الأيام المنجزة. */
    fun streakOrPaused(logged: Set<String>, isPaused: (LocalDate) -> Boolean, today: LocalDate): Int {
        var n = 0
        var d = today
        for (step in 0 until 400) {
            if (logged.contains(d.toString()) || isPaused(d)) n++ else break
            d = d.minusDays(1)
        }
        return n
    }

    /** فهرس حلقة السيرة (0-based) من يوم السنة، أو null لو المحتوى أقل من ٣٦٥ حلقة. */
    fun episodeIndex(dayOfYear: Int, size: Int): Int? =
        if (size >= 365) (dayOfYear - 1).coerceIn(0, 364) else null
}
