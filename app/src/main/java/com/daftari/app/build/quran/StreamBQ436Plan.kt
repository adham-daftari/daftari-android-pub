package com.daftari.app.build.quran

/**
 * ITM-0436 — جدول «تشغيل الآية ثم صمت بمقدارها» بلا أندرويد.
 *
 * ليه الملف ده موجود: الشاشة كانت بتشغّل المقطع وتصمت طوله، بس مفيش حاجة بتقول
 * **الترتيب** قبل ما تشغّل: كام مرة، وفين الصمت، وطول الجلسة كلها. الخطة دي هي
 * اللي الشاشة بتعرضها والمحرّك بيمشي عليها.
 */
object Qa436Plan {

    data class Ayah(val aya: Int, val fromMs: Int, val toMs: Int) {
        val lengthMs: Int get() = (toMs - fromMs).coerceAtLeast(0)
    }

    enum class Kind { PLAY, SILENCE }

    /** خطوة: نوعها، الآية، من فين، طولها، ورقم التكرار (الصمت round = 0). */
    data class Step(val kind: Kind, val aya: Int, val fromMs: Int, val lengthMs: Int, val round: Int)

    /**
     * كل آية تتشغّل [repeat] مرة، وبعدها صمت بمقدار [silenceFactor] × طولها.
     * الآية اللي طولها صفر بتتخطى — مدة مش معروفة مش مدة.
     */
    fun steps(ayahs: List<Ayah>, repeat: Int, silenceFactor: Int): List<Step> {
        val reps = repeat.coerceIn(1, 20)
        val factor = silenceFactor.coerceIn(1, 4)
        val out = ArrayList<Step>()
        for (a in ayahs.sortedBy { it.aya }) {
            if (a.lengthMs <= 0) continue
            for (r in 1..reps) out.add(Step(Kind.PLAY, a.aya, a.fromMs, a.lengthMs, r))
            out.add(Step(Kind.SILENCE, a.aya, a.toMs, a.lengthMs * factor, 0))
        }
        return out
    }

    fun totalMs(steps: List<Step>): Int = steps.sumOf { it.lengthMs }

    fun playMs(steps: List<Step>): Int = steps.filter { it.kind == Kind.PLAY }.sumOf { it.lengthMs }

    fun silenceMs(steps: List<Step>): Int = steps.filter { it.kind == Kind.SILENCE }.sumOf { it.lengthMs }

    /** «٣:٠٥» — طول الجلسة للعرض. */
    fun clock(ms: Int): String {
        val total = (ms / 1000).coerceAtLeast(0)
        val m = total / 60
        val s = total % 60
        return m.toString() + ":" + (if (s < 10) "0" + s else s.toString())
    }
}
