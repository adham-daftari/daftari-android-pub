package com.daftari.app.build.quran

/**
 * ٢٣ ديسمبر ٢٠٢٦ — مراجعة الدروس (`QItm0332`).
 *
 * المحرّك `Sm2` موجود من الأول وطلع صح (الاختبارات بتثبّت قيمه المعروفة)، فالعيب مش فيه.
 * العيب في **قاعدة الاستحقاق**: الشاشة كانت بتقارن نصوص مباشرة
 * (`it.optString("due","9999") <= Q2.today()`)، والدرس الجديد بيتحفظ بتاريخ النهارده،
 * فسطر «مستحقة المراجعة» بيعتمد على ترتيب نصي مش على تاريخ، وأي قيمة مش تاريخ
 * (فاضي، «قريب»، تاريخ بصيغة تانية) بتتحوّل لـ«مستحق» أو «مش مستحق» بالصدفة.
 */
object Qa332Review {

    /** تاريخ ISO صالح؟ */
    fun isDate(s: String): Boolean = try {
        java.time.LocalDate.parse(s.trim()); true
    } catch (e: Throwable) { false }

    /**
     * الدرس مستحق؟ تاريخ غير صالح أو فاضي = **مستحق** (أحسن ما يختفي من المراجعة).
     */
    fun isDue(due: String, today: String): Boolean {
        if (!isDate(today)) return false
        val d = due.trim()
        if (d.isEmpty() || !isDate(d)) return true
        return java.time.LocalDate.parse(d) <= java.time.LocalDate.parse(today)
    }

    data class State(val ef: Double, val reps: Int, val interval: Int, val due: String)

    /** مراجعة بدرجة ٠–٥: المحرّك `Sm2` هو اللي بيحسب، والتاريخ بيتحسب هنا. */
    fun applyReview(state: State, quality: Int, today: String): State {
        val q = quality.coerceIn(0, 5)
        val (ef, reps, iv) = Sm2.next(state.ef, state.reps, state.interval, q)
        val base = if (isDate(today)) java.time.LocalDate.parse(today) else java.time.LocalDate.now()
        val due = base.plusDays(iv.toLong().coerceAtLeast(1)).toString()
        return State(ef, reps, iv, due)
    }

    /** درس جديد: مستحق من النهارده، مش بعد سنة. */
    fun initial(today: String): State = State(2.5, 0, 0, if (isDate(today)) today else java.time.LocalDate.now().toString())
}
