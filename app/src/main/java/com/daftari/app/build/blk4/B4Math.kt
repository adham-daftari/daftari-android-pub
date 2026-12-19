package com.daftari.app.build.blk4

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** حسابات خالصة (بلا أندرويد) — عشان تبقى قابلة للاختبار على الـJVM. */

/** تقييم تعبير حسابي: + − × ÷ ٪ وأقواس، بأسبقية الضرب والقسمة. */
object CalcMath {
    private var src = ""
    private var pos = 0

    fun eval(text: String): Double? {
        src = text.replace("×", "*").replace("÷", "/").replace("−", "-").replace("٪", "%").replace(" ", "")
        pos = 0
        if (src.isBlank()) return null
        return try { val v = pExpr(); if (v.isNaN()) null else v } catch (e: Throwable) { null }
    }
    private fun pExpr(): Double {
        var v = pTerm()
        while (pos < src.length && (src[pos] == '+' || src[pos] == '-')) {
            val op = src[pos]; pos++; val r = pTerm()
            v = if (op == '+') v + r else v - r
        }
        return v
    }
    private fun pTerm(): Double {
        var v = pFactor()
        while (pos < src.length && (src[pos] == '*' || src[pos] == '/' || src[pos] == '%')) {
            val op = src[pos]; pos++; val r = pFactor()
            v = when (op) { '*' -> v * r; '/' -> if (r == 0.0) Double.NaN else v / r; else -> v % r }
        }
        return v
    }
    private fun pFactor(): Double {
        if (pos < src.length && src[pos] == '(') { pos++; val v = pExpr(); if (pos < src.length && src[pos] == ')') pos++; return v }
        var neg = false
        while (pos < src.length && src[pos] == '-') { neg = !neg; pos++ }
        val st = pos
        while (pos < src.length && (src[pos].isDigit() || src[pos] == '.')) pos++
        val n = if (pos > st) src.substring(st, pos).toDoubleOrNull() ?: 0.0 else 0.0
        return if (neg) -n else n
    }
}

/** اتجاه القبلة والمسافة للكعبة (دائرة عظمى). */
object GeoMath {
    const val KAABA_LAT = 21.4224779
    const val KAABA_LON = 39.8251832

    fun bearing(lat: Double, lon: Double): Double {
        val p1 = Math.toRadians(lat); val p2 = Math.toRadians(KAABA_LAT)
        val dl = Math.toRadians(KAABA_LON - lon)
        val y = sin(dl) * cos(p2)
        val x = cos(p1) * sin(p2) - sin(p1) * cos(p2) * cos(dl)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }
    fun distanceKm(lat: Double, lon: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(KAABA_LAT - lat); val dLon = Math.toRadians(KAABA_LON - lon)
        val a = sin(dLat / 2) * sin(dLat / 2) + cos(Math.toRadians(lat)) * cos(Math.toRadians(KAABA_LAT)) * sin(dLon / 2) * sin(dLon / 2)
        return 2 * r * atan2(sqrt(a), sqrt(1 - a))
    }
}
