package com.daftari.app.ui.home

import java.util.Calendar
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

/**
 * موضع الشمس والقمر لقرص السماء في الرئيسية.
 *
 * المواقيت نفسها مش بتتحسب هنا — بتتاخد من PrayerEngine عشان تحترم طريقة الحساب
 * والمذهب اللي المستخدم مختارهم. اللي هنا بس هندسة فلكية مستقلة عن الطريقة:
 * ميل الشمس، موضع الشمس، موضع القمر وطوره.
 */
object HomeAstro {

    private const val D2R = PI / 180.0
    private const val R2D = 180.0 / PI

    data class AltAz(val alt: Double, val az: Double)
    data class Moon(val alt: Double, val az: Double, val illum: Double, val tilt: Double)

    /** اليوم اليولياني. h بالساعات (١٢ − المنطقة الزمنية زي التصميم). */
    fun julianDay(year: Int, month: Int, day: Int, h: Double): Double {
        var y = year
        var m = month
        if (m <= 2) { y -= 1; m += 12 }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + h / 24 + b - 1524.5
    }

    /**
     * ١٥ ديسمبر ٢٠٢٦: الساعة كانت ثابتة على ١٢٫٠ (ظهر محلي) — وده صح للشمس وغلط للقمر.
     * القرص بيرسم الشمس بموضع الساعة الحالية، والقمر كان بيترسم بموضع الظهر، على نفس القرص
     * وفي نفس اللحظة. القمر عند الظهر ممكن يبقى فوق الأفق، ففرع «تحت الأفق» في drawMoon
     * ما كانش بيتنفّذ أبدًا.
     *
     * الافتراضي ١٢٫٠ مقصود: declination حقيقة عن اليوم مش عن اللحظة، فبتفضل على الظهر.
     * اللي عايز موضع لحظة معيّنة (زي القمر) لازم يبعت hourLocal.
     */
    private fun julianFor(dateUtcMillis: Long, tzHours: Double, hourLocal: Double = 12.0): Double {
        val c = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        c.timeInMillis = dateUtcMillis
        return julianDay(
            c.get(Calendar.YEAR),
            c.get(Calendar.MONTH) + 1,
            c.get(Calendar.DAY_OF_MONTH),
            hourLocal - tzHours
        )
    }

    /** ميل الشمس بالدرجات. */
    fun declination(dateUtcMillis: Long, tzHours: Double): Double {
        val n = julianFor(dateUtcMillis, tzHours) - 2451545.0
        val l = (280.460 + 0.9856474 * n) % 360.0
        val g = (357.528 + 0.9856003 * n) * D2R
        val lam = (l + 1.915 * sin(g) + 0.020 * sin(2 * g)) * D2R
        val eps = (23.439 - 0.0000004 * n) * D2R
        return asin(sin(eps) * sin(lam)) * R2D
    }

    /**
     * ارتفاع الشمس وسمتها.
     * h ساعة اليوم بالساعات، noon ساعة الزوال الشمسي، dec ميل الشمس بالدرجات.
     * السمت من الشمال مع عقارب الساعة.
     */
    fun sunPos(h: Double, noon: Double, dec: Double, lat: Double): AltAz {
        val hourAngle = (h - noon) * 15.0 * D2R
        val d = dec * D2R
        val f = lat * D2R
        val xEast = -cos(d) * sin(hourAngle)
        val yNorth = sin(d) * cos(f) - cos(d) * sin(f) * cos(hourAngle)
        val zUp = sin(d) * sin(f) + cos(d) * cos(f) * cos(hourAngle)
        return AltAz(
            alt = asin(zUp.coerceIn(-1.0, 1.0)) * R2D,
            az = atan2(xEast, yNorth) * R2D
        )
    }

    /** موضع القمر وطوره. زاوية الهلال tilt بالدرجات. */
    /** موضع القمر في اللحظة hourLocal (ساعة محلية كسرية). الظهر افتراضي لأي كولر قديم. */
    fun moonPos(dateUtcMillis: Long, lat: Double, lon: Double, tzHours: Double, hourLocal: Double = 12.0): Moon {
        val j = julianFor(dateUtcMillis, tzHours, hourLocal)
        val t = (j - 2451545.0) / 36525.0

        val lp = 218.3164477 + 481267.88123421 * t
        val dd = 297.8501921 + 445267.1114034 * t
        val mm = 357.5291092 + 35999.0502909 * t
        val mp = 134.9633964 + 477198.8675055 * t
        val ff = 93.2720950 + 483202.0175233 * t

        val lamDeg = lp +
            6.288774 * sin(mp * D2R) +
            1.274027 * sin((2 * dd - mp) * D2R) +
            0.658314 * sin(2 * dd * D2R) +
            0.213618 * sin(2 * mp * D2R) -
            0.185116 * sin(mm * D2R) -
            0.114332 * sin(2 * ff * D2R)

        val betDeg = 5.128122 * sin(ff * D2R) +
            0.280602 * sin((mp + ff) * D2R) +
            0.277693 * sin((mp - ff) * D2R) +
            0.173237 * sin((2 * dd - ff) * D2R)

        val eps = (23.439 - 0.0000004 * (j - 2451545.0)) * D2R
        val lamR = lamDeg * D2R
        val betR = betDeg * D2R

        val raMoon = atan2(sin(lamR) * cos(eps) - tan(betR) * sin(eps), cos(lamR))
        val decMoon = asin(sin(betR) * cos(eps) + cos(betR) * sin(eps) * sin(lamR))

        val ls = (280.460 + 0.9856474 * (j - 2451545.0)) % 360.0
        val gs = (357.528 + 0.9856003 * (j - 2451545.0)) * D2R
        val lamSun = (ls + 1.915 * sin(gs) + 0.020 * sin(2 * gs)) * D2R
        val raSun = atan2(cos(eps) * sin(lamSun), cos(lamSun))
        val decSun = asin(sin(eps) * sin(lamSun))

        val gmst = 280.46061837 + 360.98564736629 * (j - 2451545.0)
        val lst = (((gmst + lon) % 360.0) + 360.0) % 360.0 * D2R
        val hourAngleMoon = lst - raMoon

        val f = lat * D2R
        val alt = asin(sin(decMoon) * sin(f) + cos(decMoon) * cos(f) * cos(hourAngleMoon)) * R2D
        val azRaw = atan2(
            -cos(decMoon) * sin(hourAngleMoon),
            sin(decMoon) * cos(f) - cos(decMoon) * sin(f) * cos(hourAngleMoon)
        ) * R2D

        val dRa = raSun - raMoon
        val cosElong = sin(decSun) * sin(decMoon) + cos(decSun) * cos(decMoon) * cos(dRa)
        val illum = (1.0 - cosElong) / 2.0

        val chi = atan2(
            cos(decSun) * sin(dRa),
            sin(decSun) * cos(decMoon) - cos(decSun) * sin(decMoon) * cos(dRa)
        ) * R2D

        val q = atan2(
            sin(hourAngleMoon),
            tan(f) * cos(decMoon) - sin(decMoon) * cos(hourAngleMoon)
        ) * R2D

        return Moon(
            alt = alt,
            az = ((azRaw % 360.0) + 360.0) % 360.0,
            illum = illum.coerceIn(0.0, 1.0),
            tilt = (((chi - q) % 360.0) + 360.0) % 360.0
        )
    }
}
