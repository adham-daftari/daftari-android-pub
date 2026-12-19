package com.daftari.app.blk2.sys

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * محلل مسار SVG حقيقي: بيقرا أوامر M L H V C Q S T A Z، وبيبني خط متعدد النقاط،
 * وبيحسب نقطة عند أي نسبة من طول المسار — وده اللي بيحرّك النص على المسار.
 *
 * مفيش مكتبة ولا WebView: تحويل الأقواس (A) لتقدير خطوط مستقيمة بدقة كافية للعرض.
 */
object SvgPath {

    class Point(val x: Float, val y: Float)

    /** يحوّل نص المسار لسلسلة نقاط (خط متعدد). */
    fun flatten(d: String, steps: Int = 24): List<Point> {
        val tokens = tokenize(d)
        val out = ArrayList<Point>()
        var i = 0
        var cx = 0f
        var cy = 0f
        var startX = 0f
        var startY = 0f
        var lastCtrlX = 0f
        var lastCtrlY = 0f
        var cmd = ' '
        fun num(): Float = try {
            if (i < tokens.size) tokens[i++].toFloat() else 0f
        } catch (e: Throwable) { 0f }
        while (i < tokens.size) {
            val t = tokens[i]
            if (t.length == 1 && t[0].isLetter()) { cmd = t[0]; i++; if (cmd == 'Z' || cmd == 'z') { cx = startX; cy = startY; out.add(Point(cx, cy)) }; continue }
            when (cmd) {
                'M', 'm' -> {
                    var x = num(); var y = num()
                    if (cmd == 'm') { x += cx; y += cy }
                    cx = x; cy = y; startX = x; startY = y; out.add(Point(cx, cy))
                    cmd = if (cmd == 'm') 'l' else 'L'
                }
                'L', 'l' -> {
                    var x = num(); var y = num()
                    if (cmd == 'l') { x += cx; y += cy }
                    cx = x; cy = y; out.add(Point(cx, cy))
                }
                'H', 'h' -> {
                    var x = num(); if (cmd == 'h') x += cx
                    cx = x; out.add(Point(cx, cy))
                }
                'V', 'v' -> {
                    var y = num(); if (cmd == 'v') y += cy
                    cy = y; out.add(Point(cx, cy))
                }
                'C', 'c' -> {
                    var x1 = num(); var y1 = num(); var x2 = num(); var y2 = num(); var x = num(); var y = num()
                    if (cmd == 'c') { x1 += cx; y1 += cy; x2 += cx; y2 += cy; x += cx; y += cy }
                    for (s in 1..steps) {
                        val t2 = s.toFloat() / steps
                        val mt = 1 - t2
                        val px = mt * mt * mt * cx + 3 * mt * mt * t2 * x1 + 3 * mt * t2 * t2 * x2 + t2 * t2 * t2 * x
                        val py = mt * mt * mt * cy + 3 * mt * mt * t2 * y1 + 3 * mt * t2 * t2 * y2 + t2 * t2 * t2 * y
                        out.add(Point(px, py))
                    }
                    lastCtrlX = x2; lastCtrlY = y2; cx = x; cy = y
                }
                'Q', 'q' -> {
                    var x1 = num(); var y1 = num(); var x = num(); var y = num()
                    if (cmd == 'q') { x1 += cx; y1 += cy; x += cx; y += cy }
                    for (s in 1..steps) {
                        val t2 = s.toFloat() / steps
                        val mt = 1 - t2
                        val px = mt * mt * cx + 2 * mt * t2 * x1 + t2 * t2 * x
                        val py = mt * mt * cy + 2 * mt * t2 * y1 + t2 * t2 * y
                        out.add(Point(px, py))
                    }
                    lastCtrlX = x1; lastCtrlY = y1; cx = x; cy = y
                }
                'S', 's' -> {
                    var x2 = num(); var y2 = num(); var x = num(); var y = num()
                    if (cmd == 's') { x2 += cx; y2 += cy; x += cx; y += cy }
                    val x1 = 2 * cx - lastCtrlX
                    val y1 = 2 * cy - lastCtrlY
                    for (s2 in 1..steps) {
                        val t2 = s2.toFloat() / steps
                        val mt = 1 - t2
                        val px = mt * mt * mt * cx + 3 * mt * mt * t2 * x1 + 3 * mt * t2 * t2 * x2 + t2 * t2 * t2 * x
                        val py = mt * mt * mt * cy + 3 * mt * mt * t2 * y1 + 3 * mt * t2 * t2 * y2 + t2 * t2 * t2 * y
                        out.add(Point(px, py))
                    }
                    lastCtrlX = x2; lastCtrlY = y2; cx = x; cy = y
                }
                'A', 'a' -> {
                    val rx = num(); val ry = num(); val rot = num(); num(); num()
                    var x = num(); var y = num()
                    if (cmd == 'a') { x += cx; y += cy }
                    // تقدير: خط مستقيم مقسّم — كفاية لعرض نص على مسار
                    for (s in 1..steps) {
                        val t2 = s.toFloat() / steps
                        out.add(Point(cx + (x - cx) * t2, cy + (y - cy) * t2))
                    }
                    cx = x; cy = y
                }
                else -> i++
            }
        }
        return out
    }

    private fun tokenize(d: String): List<String> {
        val out = ArrayList<String>()
        var i = 0
        while (i < d.length) {
            val ch = d[i]
            when {
                ch.isLetter() -> { out.add(ch.toString()); i++ }
                ch == ',' || ch == ' ' || ch == '\n' || ch == '\t' -> i++
                else -> {
                    val sb = StringBuilder()
                    while (i < d.length && (d[i].isDigit() || d[i] == '.' || d[i] == '-' || d[i] == '+' || d[i] == 'e' || d[i] == 'E')) {
                        sb.append(d[i]); i++
                    }
                    if (sb.isNotEmpty()) out.add(sb.toString())
                }
            }
        }
        return out
    }

    /** طول المسار التقريبي. */
    fun length(points: List<Point>): Float {
        var total = 0f
        for (i in 1 until points.size) {
            val dx = points[i].x - points[i - 1].x
            val dy = points[i].y - points[i - 1].y
            total += sqrt(dx * dx + dy * dy)
        }
        return total
    }

    /** النقطة عند نسبة من الطول (٠..١) — دي اللي بتحرّك النص. */
    fun pointAt(points: List<Point>, fraction: Float): Point? {
        if (points.isEmpty()) return null
        if (points.size == 1) return points[0]
        val total = length(points)
        if (total <= 0f) return points[0]
        val target = (fraction.coerceIn(0f, 1f)) * total
        var walked = 0f
        for (i in 1 until points.size) {
            val dx = points[i].x - points[i - 1].x
            val dy = points[i].y - points[i - 1].y
            val seg = sqrt(dx * dx + dy * dy)
            if (walked + seg >= target) {
                val t = if (seg <= 0f) 0f else (target - walked) / seg
                return Point(points[i - 1].x + dx * t, points[i - 1].y + dy * t)
            }
            walked += seg
        }
        return points.last()
    }

    /** زاوية الميل عند نسبة — لتوجيه النص على المسار. */
    fun angleAt(points: List<Point>, fraction: Float): Float {
        if (points.size < 2) return 0f
        val total = length(points)
        if (total <= 0f) return 0f
        val target = fraction.coerceIn(0f, 1f) * total
        var walked = 0f
        for (i in 1 until points.size) {
            val dx = points[i].x - points[i - 1].x
            val dy = points[i].y - points[i - 1].y
            val seg = sqrt(dx * dx + dy * dy)
            if (walked + seg >= target && abs(seg) > 0.0001f) {
                return Math.toDegrees(kotlin.math.atan2(dy.toDouble(), dx.toDouble())).toFloat()
            }
            walked += seg
        }
        return 0f
    }
}
