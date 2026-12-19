package com.daftari.app.ui.day

/**
 * ITM-0327 — اليوم كخط زمني.
 *
 * الشاشة كانت بتعرض تلات قوايم جنب بعض (مهام · صلوات · ساعات)، والمستخدم هو اللي بيوصّل بينهم.
 * الموديل ده بيحوّل يومه لخط واحد: محطات لها مواضع على الخط، ومؤشر «إنت هنا» بيتحرك مع الوقت
 * الحقيقي. الحساب هنا مفيش فيه أندرويد، عشان الاختبار يقدر يقيسه على الجافا.
 *
 * حدود اليوم: من الفجر إلى العشاء. وقت النوم مش معروف للتطبيق، فمش بنخترع وقت؛
 * [endsAtSleep] بتفضل false والشاشة بتكتب الحد بالاسم.
 */
object DayLine {

    /** أسماء الصلوات بترتيبها في اليوم، زي ما محرك المواقيت بيرجّعها. */
    val ORDER = listOf("الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء")

    /** محطة على الخط: اسمها، وقتها، وموضعها من ٠ لـ١. */
    data class Stop(val label: String, val at: Long, val fraction: Float, val done: Boolean = false)

    /** الخط كله: محطاته بالترتيب، وموضع الوقت الحالي عليه. */
    data class Line(
        val stops: List<Stop>,
        val start: Long,
        val end: Long,
        val nowFraction: Float,
        val phase: Phase,
        val endsAtSleep: Boolean = false
    )

    enum class Phase { BEFORE, INSIDE, AFTER }

    /**
     * يبني الخط من مواقيت اليوم.
     * @param times وقت كل صلاة بالميلي ثانية بمفاتيح [ORDER]
     * @param done الصلوات اللي اتعلّمت كمُصلّاة
     */
    fun build(times: Map<String, Long>, now: Long, done: Set<String> = emptySet()): Line? {
        val present = ORDER.filter { times[it] != null }
        if (present.size < 2) return null
        val start = times[present.first()]!!
        val end = times[present.last()]!!
        if (end <= start) return null
        val span = (end - start).toFloat()
        val stops = present.map { name ->
            val at = times[name]!!
            Stop(name, at, ((at - start) / span).coerceIn(0f, 1f), name in done)
        }
        val phase = when {
            now < start -> Phase.BEFORE
            now > end -> Phase.AFTER
            else -> Phase.INSIDE
        }
        return Line(stops, start, end, ((now - start) / span).coerceIn(0f, 1f), phase)
    }

    /** المحطة الجاية بعد الوقت الحالي، أو null لو خلص اليوم. */
    fun next(line: Line, now: Long): Stop? = line.stops.firstOrNull { it.at > now }

    /** الوقت المتبقي للمحطة الجاية بالميلي ثانية، أو -1 لو مفيش. */
    fun remainingToNext(line: Line, now: Long): Long = next(line, now)?.let { it.at - now } ?: -1L

    /** نص الحالة: المستخدم يشوف هو فين، بدل ما يحسب بنفسه. */
    fun phaseText(line: Line, now: Long, digits: (String) -> String = { it }): String {
        val nxt = next(line, now)
        return when {
            line.phase == Phase.BEFORE && nxt != null -> "اليوم لسه ما بدأش · الفجر " + digits(clock(nxt.at))
            line.phase == Phase.AFTER -> "خلص اليوم · العشاء كان " + digits(clock(line.end))
            nxt == null -> "آخر محطة في اليوم"
            else -> "الجاية: " + nxt.label + " · فاضل " + digits(hoursMinutes(nxt.at - now))
        }
    }

    /**
     * ITM-0229 — نوافذ اليوم: الفراغات بين الصلوات، كل واحدة بوقتها وبالمتبقي منها.
     *
     * النافذة هي المساحة اللي يقدر المستخدم يحط فيها مهمة قبل ما يدخل وقت الصلاة الجاية.
     * التطبيق مبيخترعش طول مهمة ولا بيوزّعها لوحده: بيوريه الفراغ الحقيقي، والتوزيع محتاج
     * طول للمهمة مش موجود في الجدول.
     */
    data class Window(val from: String, val to: String, val start: Long, val end: Long) {
        val ms: Long get() = end - start
        fun remaining(now: Long): Long = (end - now).coerceAtLeast(0L)
        fun open(now: Long): Boolean = now in start until end
        fun ahead(now: Long): Boolean = start > now
    }

    /** كل نوافذ اليوم بترتيبها. */
    fun windows(line: Line): List<Window> =
        line.stops.zipWithNext().map { (a, b) -> Window(a.label, b.label, a.at, b.at) }

    /** النافذة اللي إحنا جواها دلوقتي، أو null. */
    fun currentWindow(line: Line, now: Long): Window? = windows(line).firstOrNull { it.open(now) }

    /** أقرب نافذة جاية، أو null لو خلص اليوم. */
    fun nextWindow(line: Line, now: Long): Window? = windows(line).firstOrNull { it.ahead(now) }

    /** جملة النافذة: «نافذة بعد الظهر · فاضل منها ساعتين». */
    fun windowText(line: Line, now: Long, digits: (String) -> String = { it }): String {
        val cur = currentWindow(line, now)
        if (cur != null) return "نافذة بعد " + cur.from + " · فاضل منها " + digits(hoursMinutes(cur.remaining(now)))
        val nxt = nextWindow(line, now) ?: return ""
        return "بعد " + nxt.from + " نافذة " + digits(hoursMinutes(nxt.ms))
    }

    /** ساعة:دقيقة بساعة الجهاز. */
    fun clock(at: Long): String {
        val c = java.util.Calendar.getInstance()
        c.timeInMillis = at
        val h = c.get(java.util.Calendar.HOUR_OF_DAY)
        val m = c.get(java.util.Calendar.MINUTE)
        return (if (h < 10) "0$h" else "$h") + ":" + (if (m < 10) "0$m" else "$m")
    }

    /** مدة بصيغة «٢ س ١٥ د» بأرقام لاتينية — التحويل بيحصل في الشاشة. */
    fun hoursMinutes(ms: Long): String {
        if (ms <= 0) return "0 د"
        val totalMin = ms / 60000
        val h = totalMin / 60
        val m = totalMin % 60
        return when {
            h == 0L -> "$m د"
            m == 0L -> "$h س"
            else -> "$h س $m د"
        }
    }
}
