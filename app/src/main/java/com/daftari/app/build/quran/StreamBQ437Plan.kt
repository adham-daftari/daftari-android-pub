package com.daftari.app.build.quran

/**
 * ITM-0437 — خطة التشغيل (تكرار · صمت · تقسيم · تدريج) بلا أندرويد، عشان تتّختبر على الـJVM.
 *
 * ليه الملف ده موجود: الشاشة كانت بتحسب **الحلقات** بس وتقول «المحرّك بينفّذ».
 * التكرار والصمت كانوا أرقام معروضة ومش داخلين أي حساب، فمفيش حاجة تقول للمحرّك
 * هيعمل إيه بالترتيب. [plan] هي الخطة كاملة: كل حلقة تتكرر، وبعدها صمت بمقدارها.
 */
object Qa437Plan {

    data class Cfg(val rep: Int, val silence: Int, val seg: Int, val ladder: Boolean)

    enum class Kind { PLAY, SILENCE }

    /** خطوة واحدة في التشغيل. `silenceFactor` = الصمت ده كام ضعف طول الحلقة (لخطوات الصمت). */
    data class Step(val kind: Kind, val from: Int, val to: Int, val round: Int, val silenceFactor: Int)

    /** حدود الشاشة نفسها: تكرار ١–٢٠ · صمت ١–٤ · مقطع ١–٥ آيات. */
    fun clamp(cfg: Cfg): Cfg = Cfg(
        rep = cfg.rep.coerceIn(1, 20),
        silence = cfg.silence.coerceIn(1, 4),
        seg = cfg.seg.coerceIn(1, 5),
        ladder = cfg.ladder
    )

    /**
     * الحلقات: [من, إلى] لكل حلقة. التدريج مفعّل: الحلقة الأولى آية، والتانية آيتين،
     * وهكذا لحد حجم المقطع وبعدها يفضل على حجم المقطع. التدريج مقفول: كل حلقة بحجم المقطع.
     */
    fun loops(from: Int, to: Int, seg: Int, graded: Boolean): List<Pair<Int, Int>> {
        val out = ArrayList<Pair<Int, Int>>()
        if (to < from) return out
        val size = seg.coerceAtLeast(1)
        var a = from
        var step = if (graded) 1 else size
        while (a <= to) {
            val b = (a + step - 1).coerceAtMost(to)
            out.add(a to b)
            a = b + 1
            if (graded && step < size) step++
        }
        return out
    }

    /** الخطة كاملة: كل حلقة [rep] مرات تشغيل، وبعدها خطوة صمت واحد بمقدار [Cfg.silence]. */
    fun plan(from: Int, to: Int, cfg: Cfg): List<Step> {
        val c = clamp(cfg)
        val out = ArrayList<Step>()
        for (loop in loops(from, to, c.seg, c.ladder)) {
            for (r in 1..c.rep) out.add(Step(Kind.PLAY, loop.first, loop.second, r, 0))
            out.add(Step(Kind.SILENCE, loop.first, loop.second, 0, c.silence))
        }
        return out
    }

    fun playCount(from: Int, to: Int, cfg: Cfg): Int = plan(from, to, cfg).count { it.kind == Kind.PLAY }

    /** طول الخطة كلها بالخطوات — اللي الشاشة بتعرضه قبل ما تشغّل. */
    fun totalSteps(from: Int, to: Int, cfg: Cfg): Int = plan(from, to, cfg).size
}
