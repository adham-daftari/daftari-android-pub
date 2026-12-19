package com.daftari.app.tools

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * حساب القبلة: الزاوية من الشمال الحقيقي والمسافة بالكيلومتر إلى الكعبة.
 * دالة نقية على إحداثيات المكان المختار — مفيش أي قيمة محفوظة في الكود غير إحداثيات الكعبة.
 */
object QiblaMath {
    const val KAABA_LAT = 21.4225
    const val KAABA_LON = 39.8262

    /** الزاوية بالدرجات من الشمال الحقيقي (٠ … ٣٦٠) */
    fun bearing(lat: Double, lon: Double): Double {
        val p1 = Math.toRadians(lat)
        val p2 = Math.toRadians(KAABA_LAT)
        val dl = Math.toRadians(KAABA_LON - lon)
        val y = sin(dl)
        val x = cos(p1) * Math.tan(p2) - sin(p1) * cos(dl)
        var deg = Math.toDegrees(atan2(y, x))
        if (deg < 0) deg += 360
        return deg
    }

    /** المسافة على سطح كروي (هافرساين) بالكيلومتر */
    fun distanceKm(lat: Double, lon: Double): Double {
        val r = 6371.0088
        val p1 = Math.toRadians(lat)
        val p2 = Math.toRadians(KAABA_LAT)
        val dp = p2 - p1
        val dl = Math.toRadians(KAABA_LON - lon)
        val a = sin(dp / 2) * sin(dp / 2) + cos(p1) * cos(p2) * sin(dl / 2) * sin(dl / 2)
        return r * 2 * atan2(sqrt(a), sqrt(1 - a))
    }
}
