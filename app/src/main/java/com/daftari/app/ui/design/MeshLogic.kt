package com.daftari.app.ui.design

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * نسيج «المشربية الحية» (البند ٣ من ضياء) — المنطق الخالص، بلا اعتماديات أندرويد،
 * عشان يُختبر على الـJVM.
 *
 * الوحدة الهندسية هي وحدة الأنماط (v5): مثمّن منتظم ونجمة ثمانية جواه وحلقة داخلية،
 * كلها محسوبة بالدوال المثلثية — مفيش صور ولا ذوات أرواح.
 *
 * الحركة خفيفة وقائمة على التمرير وميل الجهاز، ومحدودة بسقف صغير، والحارس
 * ([FrameGuard]) بيوقفها عند أي تراجع في معدل الإطارات. وفي وضع تقليل الحركة أو
 * توفير الطاقة الرسم بيترسم مرة واحدة ساكنًا، وبنفس الشفافية — فتباين النص ما بيتغيرش.
 */
object MeshLogic {

    /** قطعة خط في وحدة النسيج، بإحداثيات نسبية جوه خلية واحدة (0..1). */
    data class Seg(val x1: Float, val y1: Float, val x2: Float, val y2: Float)

    private const val N = 8
    private const val CX = 0.5f
    private const val CY = 0.5f
    private const val R = 0.42f

    /** شفافية خطوط النسيج: واحدة في الوضعين (متحرك وساكن) عشان تباين النص يفضل زي ما هو. */
    const val STROKE_ALPHA = 26

    /** مقاس تكرار النسيج: نفس مقاس خلفية التطبيق القديمة (٦٤ نقطة) عشان الشكل ما يتغيرش. */
    const val CELL_DP = 64f

    fun strokeAlpha(): Int = STROKE_ALPHA

    private fun ring(r: Float): List<Pair<Float, Float>> = (0 until N).map { k ->
        val a = 2.0 * PI * k / N - PI / 2.0
        ((CX + r * cos(a)).toFloat()) to ((CY + r * sin(a)).toFloat())
    }

    /**
     * الوحدة الهندسية (v5): نجمة ثمانية من مربعين متقاطعين — نفس وحدة الأنماط
     * اللي كانت في خلفيات التطبيق، عشان النسيج يبقى عنصر واحد بنفس الشكل في كل الشاشات.
     */
    val unit: List<Seg> by lazy {
        val outer = ring(R)
        (0 until N).map { i ->
            val a = outer[i]
            val b = outer[(i + 1) % N]
            Seg(a.first, a.second, b.first, b.second)
        }
    }

    /** تكرار الوحدة على شبكة، مع إزاحة البداية. */
    fun lattice(cols: Int, rows: Int, cell: Float, ox: Float, oy: Float): List<Seg> {
        if (cols <= 0 || rows <= 0 || cell <= 0f) return emptyList()
        val out = ArrayList<Seg>(unit.size * cols * rows)
        for (c in 0 until cols) {
            for (r in 0 until rows) {
                val dx = ox + c * cell
                val dy = oy + r * cell
                for (s in unit) {
                    out.add(Seg(dx + s.x1 * cell, dy + s.y1 * cell, dx + s.x2 * cell, dy + s.y2 * cell))
                }
            }
        }
        return out
    }

    /** إزاحة النسيج: جزء صغير من التمرير + ميل الجهاز، محدودة بسقف صغير عشان الرسم ما يتحركش كتير. */
    fun offset(scrollPx: Float, tiltX: Float, tiltY: Float, cell: Float, maxFactor: Float = 0.32f): Pair<Float, Float> {
        if (cell <= 0f) return 0f to 0f
        val cap = cell * maxFactor
        val ox = (scrollPx * 0.06f + tiltX * cell * 0.25f).coerceIn(-cap, cap)
        val oy = (tiltY * cell * 0.25f).coerceIn(-cap, cap)
        return ox to oy
    }

    /** الوضع الساكن: تقليل الحركة أو توفير الطاقة — الرسم بيتوقف كليًا. */
    fun still(reduceMotion: Boolean, powerSaving: Boolean): Boolean = reduceMotion || powerSaving

    /**
     * حارس معدل الإطارات: بيراقب مدة الإطار، ولو المتوسط تعدّى الميزانية أو ظهر إطار
     * طويل جدًا بعد فترة تسخين، بيوقف الحركة نهائيًا (والتوقف ما بيترجعش لوحده).
     */
    class FrameGuard(
        private val budgetMs: Double = 22.0,
        private val warmup: Int = 10,
        private val window: Int = 30
    ) {
        private val samples = ArrayDeque<Double>()
        private var seen = 0

        var stopped: Boolean = false
            private set
        var reason: String = ""
            private set

        /** يرجّع true لو لازم الحركة تقف. */
        fun sample(frameMs: Double): Boolean {
            if (stopped) return true
            seen++
            if (seen <= warmup) return false
            samples.addLast(frameMs)
            while (samples.size > window) samples.removeFirst()
            if (frameMs > budgetMs * 3.0) {
                stop("إطار طويل جدًا (${frameMs.toInt()} مللي)")
                return true
            }
            if (samples.size >= window) {
                val avg = samples.average()
                if (avg > budgetMs) {
                    stop("متوسط الإطار ${avg.toInt()} مللي فوق الميزانية")
                    return true
                }
            }
            return false
        }

        private fun stop(why: String) {
            stopped = true
            reason = why
        }

        fun reset() {
            stopped = false
            reason = ""
            samples.clear()
            seen = 0
        }
    }
}
