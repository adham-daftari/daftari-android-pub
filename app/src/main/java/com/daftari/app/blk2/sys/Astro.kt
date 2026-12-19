package com.daftari.app.blk2.sys

import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * حساب حقيقي لموضع الشمس والقمر (لا رسم ثابت ولا قوس مزخرف).
 *
 * الشمس: معادلة الوقت والميل من تقريب NOAA القياسي (خطأ < ٠.٥°).
 * القمر: تقريب Meeus منخفض الدقة (خطأ في الطول السماوي ~٠.٣°)، مع نسبة الإضاءة من زاوية الاستطالة.
 *
 * كله رياضيات فلكية معروفة، ومفيش فيه أي محتوى ديني.
 */
object Astro {

    class Body(val altitudeDeg: Double, val azimuthDeg: Double, val aboveHorizon: Boolean)
    class Moon(val altitudeDeg: Double, val azimuthDeg: Double, val illumination: Double, val phaseName: String, val aboveHorizon: Boolean)

    private fun rad(d: Double) = Math.toRadians(d)
    private fun deg(r: Double) = Math.toDegrees(r)

    /** يوم السنة (١..٣٦٦). */
    private fun dayOfYear(dt: LocalDateTime): Int = dt.dayOfYear

    /** الشمس: ارتفاع وسمت بالدرجات. السمت من الشمال باتجاه عقارب الساعة. */
    fun sun(dtUtc: LocalDateTime, latDeg: Double, lonDeg: Double): Body {
        val n = dayOfYear(dtUtc)
        val hour = dtUtc.hour + dtUtc.minute / 60.0 + dtUtc.second / 3600.0
        val gamma = 2.0 * Math.PI / 365.0 * (n - 1 + (hour - 12) / 24.0)

        val eqTime = 229.18 * (0.000075 + 0.001868 * cos(gamma) - 0.032077 * sin(gamma)
            - 0.014615 * cos(2 * gamma) - 0.040849 * sin(2 * gamma))
        val decl = 0.006918 - 0.399912 * cos(gamma) + 0.070257 * sin(gamma)
            - 0.006758 * cos(2 * gamma) + 0.000907 * sin(2 * gamma)
            - 0.002697 * cos(3 * gamma) + 0.00148 * sin(3 * gamma)

        val timeOffset = eqTime + 4.0 * lonDeg
        val trueSolarTime = ((hour * 60.0 + timeOffset) % 1440.0 + 1440.0) % 1440.0
        val hourAngle = if (trueSolarTime / 4.0 < 0) trueSolarTime / 4.0 + 180 else trueSolarTime / 4.0 - 180

        val lat = rad(latDeg)
        val ha = rad(hourAngle)
        val cosZenith = sin(lat) * sin(decl) + cos(lat) * cos(decl) * cos(ha)
        val zenith = acos(cosZenith.coerceIn(-1.0, 1.0))
        val altitude = 90.0 - deg(zenith)

        val azimuth = azimuthFromNorth(latDeg, decl, hourAngle)

        return Body(altitude, azimuth, altitude > 0.0)
    }

    /** القمر: ارتفاع وسمت ونسبة إضاءة واسم الطور المحسوب من النسبة. */
    fun moon(dtUtc: LocalDateTime, latDeg: Double, lonDeg: Double): Moon {
        val jd = julianDay(dtUtc)
        val t = (jd - 2451545.0) / 36525.0

        // عناصر مدارية متوسطة (Meeus 47.1–47.5)
        val lp = 218.3164477 + 481267.88123421 * t
        val d = 297.8501921 + 445267.1114034 * t
        val m = 357.5291092 + 35999.0502909 * t
        val mp = 134.9633964 + 477198.8675055 * t
        val f = 93.2720950 + 483202.0175233 * t

        fun s(x: Double) = sin(rad(x))
        fun c(x: Double) = cos(rad(x))

        // أهم حدود الطول السماوي (درجات)
        val lambda = lp + 6.289 * s(mp) - 1.274 * s(2 * d - mp) + 0.658 * s(2 * d)
        val beta = 5.128 * s(f) + 0.281 * s(mp + f) - 0.278 * s(f - mp)

        val eps = 23.4392911 - 0.0130042 * t
        val ra = deg(atan2(s(lambda) * c(eps) - kotlin.math.tan(rad(beta)) * sin(rad(eps)), c(lambda)))
        val dec = deg(asin(s(beta) * c(eps) + c(beta) * s(eps) * s(lambda)))

        // الزمن النجمي المحلي
        val lst = (280.46061837 + 360.98564736629 * (jd - 2451545.0) + lonDeg) % 360.0
        val hourAngle = ((lst - ra) % 360.0 + 360.0) % 360.0

        val lat = rad(latDeg)
        val ha = rad(hourAngle)
        val decR = rad(dec)
        val cosZenith = sin(lat) * sin(decR) + cos(lat) * cos(decR) * cos(ha)
        val zenith = acos(cosZenith.coerceIn(-1.0, 1.0))
        val altitude = 90.0 - deg(zenith)
        val azimuth = azimuthFromNorth(latDeg, dec, hourAngle)

        // نسبة الإضاءة من استطالة القمر عن الشمس
        val sunLong = sunEclipticLongitude(dtUtc)
        val elongation = ((lambda - sunLong) % 360.0 + 360.0) % 360.0
        val illumination = (1 - cos(rad(elongation))) / 2.0

        return Moon(altitude, azimuth, illumination, phaseName(elongation), altitude > 0.0)
    }

    private fun sunEclipticLongitude(dtUtc: LocalDateTime): Double {
        val n = dayOfYear(dtUtc)
        val hour = dtUtc.hour + dtUtc.minute / 60.0
        val gamma = 2.0 * Math.PI / 365.0 * (n - 1 + (hour - 12) / 24.0)
        // الميل والانحراف بيرجعوا منه الطول التقريبي
        val decl = deg(0.006918 - 0.399912 * cos(gamma) + 0.070257 * sin(gamma)
            - 0.006758 * cos(2 * gamma) + 0.000907 * sin(2 * gamma)
            - 0.002697 * cos(3 * gamma) + 0.00148 * sin(3 * gamma))
        val eps = 23.4392911
        val sinDec = sin(rad(decl))
        val sinEps = sin(rad(eps))
        val sinLong = (sinDec / sinEps).coerceIn(-1.0, 1.0)
        val base = deg(asin(sinLong))
        return if (base < 0) base + 360.0 else base
    }

    /** اسم الطور من زاوية الاستطالة — تسمية وصفية للنسبة، مش حكم. */
    fun phaseName(elongationDeg: Double): String = when {
        elongationDeg < 20 || elongationDeg > 340 -> "محاق"
        elongationDeg < 70 -> "هلال متزايد"
        elongationDeg < 110 -> "تربيع أول"
        elongationDeg < 160 -> "أحدب متزايد"
        elongationDeg < 200 -> "بدر"
        elongationDeg < 250 -> "أحدب متناقص"
        elongationDeg < 290 -> "تربيع أخير"
        else -> "هلال متناقص"
    }

    /**
     * السمت من الشمال باتجاه عقارب الساعة (صيغة NOAA):
     * زاوية من الجنوب غربًا = atan2(sin HA, cos HA · sin φ − tan δ · cos φ)، ثم + ١٨٠.
     */
    private fun azimuthFromNorth(latDeg: Double, declRad: Double, hourAngleDeg: Double): Double {
        val lat = rad(latDeg)
        val ha = rad(hourAngleDeg)
        val south = deg(atan2(sin(ha), cos(ha) * sin(lat) - kotlin.math.tan(declRad) * cos(lat)))
        return ((south + 180.0) % 360.0 + 360.0) % 360.0
    }

    fun julianDay(dtUtc: LocalDateTime): Double {
        val epoch = LocalDateTime.of(2000, 1, 1, 12, 0).toInstant(ZoneOffset.UTC).toEpochMilli() / 86400000.0
        val thisOne = dtUtc.toInstant(ZoneOffset.UTC).toEpochMilli() / 86400000.0
        return 2451545.0 + (thisOne - epoch)
    }

    /** نصف قطر القبة السماوية على الشاشة لنقطة بارتفاع/سمت — إسقاط سمتي بسيط. */
    fun project(altitudeDeg: Double, azimuthDeg: Double): Pair<Double, Double> {
        val r = (90.0 - altitudeDeg).coerceIn(0.0, 90.0) / 90.0   // ٠ عند السمت، ١ عند الأفق
        val a = rad(azimuthDeg)
        return Pair(r * sin(a), -r * cos(a))
    }

    /** مسافة زاوية بين جسمين — مستخدمة في اختبارات التناسق. */
    fun separation(a1: Double, z1: Double, a2: Double, z2: Double): Double {
        val r1 = rad(90 - a1); val r2 = rad(90 - a2)
        val d = acos((sin(r1) * sin(r2) + cos(r1) * cos(r2) * cos(rad(z1 - z2))).coerceIn(-1.0, 1.0))
        return deg(d)
    }

    fun sqrtSafe(v: Double) = sqrt(v.coerceAtLeast(0.0))
}
