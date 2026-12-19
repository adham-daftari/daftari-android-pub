package com.daftari.app.ui.design

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * مكتبة الرسوم التوضيحية الهندسية (البند ٨ من ضياء).
 *
 * حوالي أربعين رسمًا تجريديًا (قباب، أقواس، نجوم ثمانية، فوانيس، كتب، أهلّة، نباتات
 * مجردة) لحالات الفراغ والترحيب والإنجازات. كلها مرسومة بالكود جوه التطبيق: مفيش
 * ملفات صور ولا ذوات أرواح، وكل رسم أقل من ٣ كيلوبايت من بيانات المسار.
 *
 * ولكل رسم سجل أصل (المصدر، الترخيص، إقرار بخلوّه من ذوات الأرواح)، وما لوش سجل
 * ما بيدخلش الحزمة ولا بيظهر في الشاشة.
 */
object Illustrations {

    data class Seg(val x1: Float, val y1: Float, val x2: Float, val y2: Float)

    /** سجل أصل الرسم: المصدر والترخيص وإقرار خلوّه من ذوات الأرواح. */
    data class Record(
        val id: String,
        val title: String,
        val group: String,
        val source: String,
        val license: String,
        val noLiving: Boolean
    )

    /** أقصى حجم مسموح لبيانات رسم واحد (٣ كيلوبايت). */
    const val MAX_BYTES = 3 * 1024

    private const val SOURCE = "رسم برمجي داخل التطبيق (مسارات محسوبة، بلا ملفات صور)"
    private const val LICENSE = "ملك المشروع — لا يعتمد على أي مصدر خارجي ولا يحتاج نسبة"

    private fun rec(id: String, title: String, group: String) =
        Record(id, title, group, SOURCE, LICENSE, noLiving = true)

    private fun line(x1: Float, y1: Float, x2: Float, y2: Float) = listOf(Seg(x1, y1, x2, y2))

    private fun poly(pts: List<Pair<Float, Float>>, close: Boolean = true): List<Seg> {
        if (pts.size < 2) return emptyList()
        val out = ArrayList<Seg>(pts.size)
        for (i in 0 until pts.size - 1) out.add(Seg(pts[i].first, pts[i].second, pts[i + 1].first, pts[i + 1].second))
        if (close) out.add(Seg(pts.last().first, pts.last().second, pts.first().first, pts.first().second))
        return out
    }

    private fun arc(cx: Float, cy: Float, r: Float, from: Float, to: Float, steps: Int = 18): List<Pair<Float, Float>> {
        val n = steps.coerceAtLeast(2)
        return (0..n).map { i ->
            val a = Math.toRadians((from + (to - from) * i / n).toDouble())
            ((cx + r * cos(a)).toFloat()) to ((cy + r * sin(a)).toFloat())
        }
    }

    private fun circlePts(cx: Float, cy: Float, r: Float, steps: Int = 20) = arc(cx, cy, r, 0f, 360f, steps)

    private fun star8(cx: Float, cy: Float, r: Float): List<Seg> {
        val out = ArrayList<Seg>(8)
        for (k in 0 until 2) {
            val pts = (0 until 4).map { i ->
                val a = Math.toRadians((i * 90 + k * 45).toDouble())
                ((cx + r * cos(a)).toFloat()) to ((cy + r * sin(a)).toFloat())
            }
            out.addAll(poly(pts))
        }
        return out
    }

    private fun nStar(cx: Float, cy: Float, r: Float, n: Int, step: Int): List<Seg> {
        val pts = (0 until n).map { i ->
            val a = 2.0 * PI * i / n - PI / 2
            ((cx + r * cos(a)).toFloat()) to ((cy + r * sin(a)).toFloat())
        }
        return poly((0 until n).map { i -> pts[(i * step) % n] })
    }

    // ————— الأشكال الأساسية —————

    private fun dome(cx: Float, baseY: Float, r: Float, rings: Int): List<Seg> {
        val out = ArrayList<Seg>()
        out.addAll(poly(arc(cx, baseY, r, 180f, 360f)))
        out.add(Seg(cx - r, baseY, cx + r, baseY))
        for (i in 1..rings) {
            val k = r * i / (rings + 1)
            out.addAll(poly(arc(cx, baseY, k, 180f, 360f), close = false))
        }
        return out
    }

    private fun arch(x: Float, baseY: Float, w: Float, h: Float): List<Seg> {
        val out = ArrayList<Seg>()
        val half = w / 2f
        out.addAll(poly(listOf(x to baseY, x to (baseY - h * 0.55f)) + arc(x + half, baseY - h * 0.55f, half, 180f, 360f) + listOf((x + w) to (baseY - h * 0.55f), (x + w) to baseY), close = false))
        return out
    }

    /** فانوس: [cap] 0 = قبة مدببة، 1 = قبة مسطحة، [bands] عدد الأشرطة، [baseW] نسبة عرض القاعدة. */
    private fun lantern(cx: Float, topY: Float, w: Float, h: Float, cap: Int = 0, bands: Int = 1, baseW: Float = 1f): List<Seg> {
        val out = ArrayList<Seg>()
        val half = w / 2f
        val baseHalf = half * baseW
        out.add(Seg(cx, topY, cx, topY + h * 0.08f))
        if (cap == 0) {
            out.addAll(poly(arc(cx, topY + h * 0.16f, half * 0.75f, 180f, 360f, 12), close = false))
        } else {
            out.add(Seg(cx - half * 0.75f, topY + h * 0.16f, cx + half * 0.75f, topY + h * 0.16f))
        }
        out.addAll(poly(listOf(
            (cx - half) to (topY + h * 0.26f), (cx - baseHalf) to (topY + h * 0.86f),
            (cx + baseHalf) to (topY + h * 0.86f), (cx + half) to (topY + h * 0.26f)
        )))
        for (b in 1..bands) {
            val y = topY + h * (0.26f + 0.6f * b / (bands + 1))
            val halfAt = half + (baseHalf - half) * (0.26f + 0.6f * b / (bands + 1) - 0.26f) / 0.6f
            out.add(Seg(cx - halfAt, y, cx + halfAt, y))
        }
        out.add(Seg(cx - baseHalf, topY + h * 0.86f, cx + baseHalf, topY + h * 0.86f))
        out.add(Seg(cx, topY + h * 0.86f, cx, topY + h * 0.96f))
        return out
    }

    private fun lanternOld(cx: Float, topY: Float, w: Float, h: Float): List<Seg> {
        val out = ArrayList<Seg>()
        val half = w / 2f
        out.add(Seg(cx, topY, cx, topY + h * 0.08f))
        out.addAll(poly(listOf((cx - half * 0.5f) to (topY + h * 0.08f), (cx + half * 0.5f) to (topY + h * 0.08f))))
        out.addAll(poly(listOf(
            (cx - half) to (topY + h * 0.2f), (cx - half * 0.7f) to (topY + h * 0.85f),
            (cx + half * 0.7f) to (topY + h * 0.85f), (cx + half) to (topY + h * 0.2f)
        )))
        out.addAll(poly(arc(cx, topY + h * 0.2f, half, 180f, 360f), close = false))
        out.add(Seg(cx, topY + h * 0.85f, cx, topY + h * 0.95f))
        return out
    }

    /** كتاب: [style] 0 = مفتوح، 1 = بصفحتين مزدوجتين، 2 = بقاعدة، 3 = مغلق بخط عنوان. */
    private fun book(cx: Float, cy: Float, w: Float, h: Float, style: Int = 0): List<Seg> {
        val out = ArrayList<Seg>()
        val half = w / 2f
        when (style) {
            0 -> {
                out.addAll(poly(listOf((cx - half) to (cy - h * 0.35f)) + arc(cx, cy, half, 180f, 360f, 12) + listOf((cx + half) to (cy + h * 0.35f), (cx - half) to (cy + h * 0.35f))))
                out.add(Seg(cx, cy - h * 0.35f, cx, cy + h * 0.35f))
            }
            1 -> {
                out.addAll(poly(listOf((cx - half) to (cy - h * 0.3f), (cx - half * 0.1f) to (cy - h * 0.4f), (cx - half * 0.1f) to (cy + h * 0.3f), (cx - half) to (cy + h * 0.2f))))
                out.addAll(poly(listOf((cx + half) to (cy - h * 0.3f), (cx + half * 0.1f) to (cy - h * 0.4f), (cx + half * 0.1f) to (cy + h * 0.3f), (cx + half) to (cy + h * 0.2f))))
            }
            2 -> {
                out.addAll(poly(listOf((cx - half) to (cy - h * 0.4f), (cx + half) to (cy - h * 0.4f), (cx + half) to (cy + h * 0.25f), (cx - half) to (cy + h * 0.25f))))
                out.add(Seg(cx - half * 1.1f, cy + h * 0.25f, cx + half * 1.1f, cy + h * 0.25f))
                out.add(Seg(cx - half * 1.1f, cy + h * 0.25f, cx - half * 1.1f, cy + h * 0.4f))
                out.add(Seg(cx + half * 1.1f, cy + h * 0.25f, cx + half * 1.1f, cy + h * 0.4f))
            }
            else -> {
                out.addAll(poly(listOf((cx - half) to (cy - h * 0.45f), (cx + half) to (cy - h * 0.45f), (cx + half) to (cy + h * 0.45f), (cx - half) to (cy + h * 0.45f))))
                out.add(Seg(cx - half * 0.5f, cy - h * 0.15f, cx + half * 0.5f, cy - h * 0.15f))
                out.add(Seg(cx - half * 0.5f, cy + h * 0.1f, cx + half * 0.2f, cy + h * 0.1f))
            }
        }
        return out
    }

    private fun bookOld(cx: Float, cy: Float, w: Float, h: Float): List<Seg> {
        val out = ArrayList<Seg>()
        val half = w / 2f
        out.addAll(poly(listOf((cx - half) to (cy - h * 0.35f)) + arc(cx, cy, half, 180f, 360f, 12) + listOf((cx + half) to (cy + h * 0.35f), (cx - half) to (cy + h * 0.35f))))
        out.add(Seg(cx, cy - h * 0.35f, cx, cy + h * 0.35f))
        return out
    }

    private fun crescent(cx: Float, cy: Float, r: Float, open: Float): List<Seg> {
        val out = ArrayList<Seg>()
        out.addAll(poly(arc(cx, cy, r, 40f, 320f, 20), close = false))
        out.addAll(poly(arc(cx + open, cy, r, 300f, 60f, 20), close = false))
        return out
    }

    private fun plant(cx: Float, baseY: Float, h: Float, leaves: Int): List<Seg> {
        val out = ArrayList<Seg>()
        out.add(Seg(cx, baseY, cx, baseY - h))
        for (i in 1..leaves) {
            val y = baseY - h * i / (leaves + 1)
            val side = if (i % 2 == 0) 1f else -1f
            out.addAll(poly(arc(cx + side * h * 0.18f, y, h * 0.16f, if (side > 0) 200f else 20f, if (side > 0) 340f else 160f, 10), close = false))
        }
        return out
    }

    private fun tower(x: Float, baseY: Float, w: Float, h: Float, tiers: Int): List<Seg> {
        val out = ArrayList<Seg>()
        val cx = x + w / 2f
        out.addAll(poly(listOf(x to baseY, x to (baseY - h * 0.7f), cx to (baseY - h), (x + w) to (baseY - h * 0.7f), (x + w) to baseY), close = false))
        for (i in 1..tiers) {
            val y = baseY - h * 0.7f * i / (tiers + 1)
            out.add(Seg(x - w * 0.12f, y, x + w * 1.12f, y))
        }
        return out
    }

    private fun rosette(cx: Float, cy: Float, r: Float, petals: Int): List<Seg> {
        val out = ArrayList<Seg>()
        out.addAll(poly(circlePts(cx, cy, r, 24), close = false))
        out.addAll(poly(circlePts(cx, cy, r * 0.45f, 18), close = false))
        for (i in 0 until petals) {
            val a = 2.0 * PI * i / petals
            out.add(Seg((cx + r * 0.45f * cos(a)).toFloat(), (cy + r * 0.45f * sin(a)).toFloat(),
                (cx + r * cos(a)).toFloat(), (cy + r * sin(a)).toFloat()))
        }
        return out
    }

    private fun mashrabiya(x: Float, y: Float, w: Float, h: Float, cols: Int): List<Seg> {
        val out = ArrayList<Seg>()
        out.addAll(poly(listOf(x to y, (x + w) to y, (x + w) to (y + h), x to (y + h))))
        for (c in 1 until cols) out.add(Seg(x + w * c / cols, y, x + w * c / cols, y + h))
        out.add(Seg(x, y + h / 2f, x + w, y + h / 2f))
        out.addAll(star8(x + w / 2f, y + h / 2f, minOf(w, h) * 0.18f))
        return out
    }

    // ————— الفهرس: ٤٠ رسمًا —————

    private val defs: List<Pair<Record, List<Seg>>> by lazy {
        val list = ArrayList<Pair<Record, List<Seg>>>()
        fun add(id: String, title: String, group: String, segs: List<Seg>) { list.add(rec(id, title, group) to segs) }

        for (i in 1..4) add("dome-$i", "قبة ${listOf("مفردة", "بحلقتين", "بثلاث حلقات", "بأربع حلقات")[i - 1]}", "قباب", dome(50f, 78f, 20f + i * 4f, i))
        for (i in 1..4) add("arch-$i", "قوس ${listOf("ضيق", "متوسط", "عريض", "عريض بقاعدة")[i - 1]}", "أقواس", arch(50f - 12f - i * 4f, 80f, 24f + i * 8f, 40f + i * 6f))
        add("star-1", "نجمة ثمانية مفردة", "نجوم", star8(50f, 50f, 22f))
        add("star-2", "نجمة بحلقة داخلية", "نجوم", star8(50f, 50f, 30f) + poly(circlePts(50f, 50f, 11f, 18), close = false))
        add("star-3", "نجمة بمثمّن", "نجوم", star8(50f, 50f, 34f) + poly(arc(50f, 50f, 15f, 0f, 360f, 8)))
        add("star-4", "نجمتان متداخلتان", "نجوم", star8(50f, 50f, 36f) + star8(50f, 50f, 19f))
        add("star-5", "نجمة على حلقتين", "نجوم", star8(50f, 50f, 26f) + poly(circlePts(50f, 50f, 33f, 24), close = false) + poly(circlePts(50f, 50f, 40f, 28), close = false))
        add("lantern-1", "فانوس بقبة مدببة", "فوانيس", lantern(50f, 20f, 24f, 58f, cap = 0, bands = 1))
        add("lantern-2", "فانوس بقبة مسطحة", "فوانيس", lantern(50f, 20f, 24f, 58f, cap = 1, bands = 1))
        add("lantern-3", "فانوس بشريطين", "فوانيس", lantern(50f, 20f, 24f, 58f, cap = 0, bands = 2))
        add("lantern-4", "فانوس بقاعدة عريضة", "فوانيس", lantern(50f, 20f, 22f, 58f, cap = 1, bands = 2, baseW = 1.5f))
        add("book-1", "كتاب مفتوح", "كتب", book(50f, 55f, 46f, 30f, style = 0))
        add("book-2", "كتاب بصفحتين", "كتب", book(50f, 55f, 46f, 30f, style = 1))
        add("book-3", "كتاب على قاعدة", "كتب", book(50f, 50f, 40f, 30f, style = 2))
        add("book-4", "كتاب مغلق بعنوان", "كتب", book(50f, 50f, 36f, 40f, style = 3))
        add("moon-1", "هلال رفيع", "أهلّة", crescent(48f, 50f, 24f, 7f))
        add("moon-2", "هلال عريض", "أهلّة", crescent(48f, 50f, 28f, 14f))
        add("moon-3", "هلالان متداخلان", "أهلّة", crescent(48f, 50f, 30f, 9f) + crescent(38f, 50f, 16f, 6f))
        for (i in 1..4) add("plant-$i", "نبات بـ" + com.daftari.app.U.digits(listOf("3", "4", "5", "6")[i - 1]) + " ورقات", "نباتات", plant(50f, 84f, 40f + i * 8f, 2 + i))
        for (i in 1..3) add("tower-$i", "مئذنة بـ" + com.daftari.app.U.digits(listOf("شرفتين", "3 شرفات", "4 شرفات")[i - 1]), "معمار", tower(38f, 84f, 24f, 50f + i * 8f, i + 1))
        for (i in 1..5) add("rosette-$i", "وردة " + com.daftari.app.U.digits("${listOf(6, 8, 10, 12, 16)[i - 1]}"), "وردات", rosette(50f, 50f, 18f + i * 4f, listOf(6, 8, 10, 12, 16)[i - 1]))
        for (i in 1..4) add("mashrabiya-$i", "مشربية بـ" + com.daftari.app.U.digits(listOf("3 أعمدة", "4 أعمدة", "5 أعمدة", "6 أعمدة")[i - 1]), "مشربية", mashrabiya(24f, 24f, 52f, 52f, 2 + i))
        list
    }

    val ALL: List<Record> get() = defs.map { it.first }

    /** السجل مقبول للعرض: لازم مصدر وترخيص وإقرار خلوّه من ذوات الأرواح. */
    fun usable(r: Record): Boolean =
        r.id.isNotBlank() && r.title.isNotBlank() && r.source.isNotBlank() && r.license.isNotBlank() && r.noLiving &&
        fitsBudget(r.id)

    /** الرسوم اللي ليها سجل صالح بس — اللي مالوش سجل ما بيدخلش الحزمة. */
    val shipped: List<Record> get() = ALL.filter { usable(it) }

    fun segments(id: String): List<Seg> = defs.firstOrNull { it.first.id == id }?.second ?: emptyList()

    /** بيانات المسار كنص (تُستخدم في قياس الحجم وفي الرسم). */
    fun pathData(id: String): String {
        val sb = StringBuilder()
        for (s in segments(id)) {
            sb.append("M").append(s.x1.toInt()).append(',').append(s.y1.toInt())
                .append("L").append(s.x2.toInt()).append(',').append(s.y2.toInt())
        }
        return sb.toString()
    }

    /** حجم بيانات المسار بالبايت (UTF-8) — لازم أقل من [MAX_BYTES]. */
    fun bytes(id: String): Int = pathData(id).toByteArray(Charsets.UTF_8).size

    fun fitsBudget(id: String): Boolean = bytes(id) < MAX_BYTES

    /** يرسم الرسم داخل مستطيل، بمقياس من مساحة ١٠٠×١٠٠. */
    fun draw(canvas: Canvas, id: String, box: RectF, paint: Paint) {
        val segs = segments(id)
        if (segs.isEmpty() || box.width() <= 0f || box.height() <= 0f) return
        val sx = box.width() / 100f
        val sy = box.height() / 100f
        for (s in segs) {
            canvas.drawLine(box.left + s.x1 * sx, box.top + s.y1 * sy, box.left + s.x2 * sx, box.top + s.y2 * sy, paint)
        }
    }
}
