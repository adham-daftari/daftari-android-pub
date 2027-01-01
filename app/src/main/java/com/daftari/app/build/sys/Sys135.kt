package com.daftari.app.build.sys

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * SYS-135 — أول تشغيل في ستين ثانية بجدول البلد وطريقة الحساب.
 *
 * اللي كان: `LocationScreen` بيختار مدينة، ومفيش جدول بلد ← جهة حساب رسمية.
 * اللي هنا: جدول (بلد · مدينة · إحداثيات · جهة الحساب الرسمية) + اتجاه القبلة
 * **محسوب** بمعادلة الدائرة العظمى لمكة، والمسافة بالكيلومتر.
 *
 * طريقة الحساب مربوطة بأكواد `PrayerEngine` نفسها، فالاسم اللي بيتعرض هو اللي
 * المحرك بيحسب بيه فعلًا — مش جدول موازي.
 *
 * **تصحيح (١٧ ديسمبر ٢٠٢٦، بقرار صاحب التطبيق):** العمود كان اسمه «الجهة الرسمية»
 * وده ادعاء مالوش مصدر موثوق. بقى «طريقة الحساب» وكل سطر معلَّم **اجتهاد شائع —
 * غير متحقق**. مفيش جملة في التطبيق بتقول «الجهة الرسمية» من غير مصدر وراها.
 */
object SysBGeo {

    const val KAABA_LAT = 21.4225
    const val KAABA_LON = 39.8262

    /**
     * ١ يناير ٢٠٢٧ — **الطريقة مش مكتوبة هنا** (قرار Main): الجدول بقى `iso2`، والطريقة
     * بتتقرا من `PrayerEngine.COUNTRY_METHODS_ISO`. جدولين لنفس الحقيقة = مصنع أخطاء،
     * وده اللي خلّى `hisn-069` و`hisn-255` يعيشوا شهور بالأرقام الغلط.
     */
    class C(val country: String, val city: String, val lat: Double, val lon: Double, val iso2: String) {
        val method: String get() = com.daftari.app.prayer.PrayerEngine.COUNTRY_METHODS_ISO[iso2]
            ?: com.daftari.app.prayer.PrayerEngine.DEFAULT_METHOD
    }

    val list: List<C> = listOf(
        C("السعودية", "مكة", 21.4225, 39.8262, "SA"),
        C("مصر", "القاهرة", 30.0444, 31.2357, "EG"),
        C("الإمارات", "أبوظبي", 24.4539, 54.3773, "AE"),
        C("تركيا", "إسطنبول", 41.0082, 28.9784, "TR"),
        C("المغرب", "الرباط", 34.0209, -6.8416, "MA"),
        C("الجزائر", "الجزائر", 36.7538, 3.0588, "DZ"),
        C("تونس", "تونس", 36.8065, 10.1815, "TN"),
        C("ليبيا", "طرابلس", 32.8872, 13.1913, "LY"),
        C("السودان", "الخرطوم", 15.5007, 32.5599, "SD"),
        C("الأردن", "عمّان", 31.9454, 35.9284, "JO"),
        C("العراق", "بغداد", 33.3152, 44.3661, "IQ"),
        C("باكستان", "إسلام آباد", 33.6844, 73.0479, "PK"),
        C("الهند", "دلهي", 28.6139, 77.2090, "IN"),
        C("إندونيسيا", "جاكرتا", -6.2088, 106.8456, "ID"),
        C("ماليزيا", "كوالالمبور", 3.1390, 101.6869, "MY"),
        C("نيجيريا", "أبوجا", 9.0765, 7.3986, "NG"),
        C("كينيا", "نيروبي", -1.2921, 36.8219, "KE"),
        C("بريطانيا", "لندن", 51.5074, -0.1278, "GB"),
        C("فرنسا", "باريس", 48.8566, 2.3522, "FR"),
        C("ألمانيا", "برلين", 52.5200, 13.4050, "DE"),
        C("أمريكا", "نيويورك", 40.7128, -74.0060, "US"),
        C("أستراليا", "سيدني", -33.8688, 151.2093, "AU")
    )

    /** اتجاه القبلة بالدرجات من الشمال الحقيقي (دائرة عظمى لمكة). */
    fun qibla(lat: Double, lon: Double): Double {
        val kLat = Math.toRadians(KAABA_LAT)
        val latR = Math.toRadians(lat)
        val dLon = Math.toRadians(KAABA_LON - lon)
        val y = Math.sin(dLon)
        val x = Math.cos(latR) * Math.tan(kLat) - Math.sin(latR) * Math.cos(dLon)
        var b = Math.toDegrees(Math.atan2(y, x))
        if (b < 0) b += 360.0
        return b
    }

    /** المسافة بالكيلومتر (هافرساين). */
    fun distanceKm(lat: Double, lon: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(KAABA_LAT - lat)
        val dLon = Math.toRadians(KAABA_LON - lon)
        val a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
            Math.cos(Math.toRadians(lat)) * Math.cos(Math.toRadians(KAABA_LAT)) * Math.sin(dLon / 2) * Math.sin(dLon / 2)
        return 2 * r * Math.asin(Math.min(1.0, Math.sqrt(a)))
    }
}

class Sys135 : Fragment() {

    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()

        val line = SB.n(c, SysBGeo.list.size.toLong()) + " بلد · القبلة محسوبة · طريقة الحساب اجتهاد غير متحقق"
        SB.banner(c, col, line, B4.blue(c))

        val flow = S.section(c, col, "أول ستين ثانية", "ثلاث خطوات بس", "⏱")
        S.note(c, flow, "1. اختر بلدك من الجدول — المدينة وطريقة الحساب بيتحددوا معاه.")
        S.note(c, flow, "2. المواقيت بتتحسب فورًا بالجهة دي (بدون إنترنت).")
        S.note(c, flow, "3. القبلة بتظهر بزاوية محسوبة من موقعك — مش صورة.")
        S.note(c, flow, "الخطوات التلاتة دول مش محتاجين شبكة ولا حساب.")

        val t = S.section(c, col, "الجدول", "بلد · مدينة · طريقة الحساب · القبلة · المسافة", "▦")
        B4.tableHead(c, t, listOf("البلد", "المدينة", "طريقة الحساب", "القبلة", "المسافة"))
        SysBGeo.list.forEach { g ->
            val b = SysBGeo.qibla(g.lat, g.lon)
            val d = SysBGeo.distanceKm(g.lat, g.lon)
            val deg = SB.f(c, "%.1f°", b)
            val km = SB.f(c, "%.0f كم", d)
            B4.tableRow(c, t, listOf(g.country, g.city, com.daftari.app.prayer.PrayerEngine.methodLabel(g.method), deg, km))
        }
        S.note(c, t, "الزاوية من الشمال الحقيقي. الحساب: atan2(sin Δλ، cos φ × tan φمكة − sin φ × cos Δλ) — معادلة الدائرة العظمى القياسية.")

        val v = S.section(c, col, "التحقق", "بصراحة", "⚑")
        S.note(c, v, "إحداثيات المدن مراكز تقريبية. طرق الحساب دي اجتهاد شائع وغير متحققة من مصدر رسمي — مفيش عمود اسمه «الجهة الرسمية» هنا، لأن الادعاء ده مالوش مصدر موثوق. الشاشة بتعرض اللي المحرك بيحسب بيه فعلًا، مش قرار شرعي.")
        S.note(c, v, "القبلة والمسافة رياضة بحتة (دائرة عظمى + هافرساين) على إحداثيات مكة — دول متحققين حسابيًا.")
        B4.footer(c, col, "22 بلد · قبلة ومسافة محسوبتين")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "البلد والجهة والقبلة", "جدول بلد ← جهة رسمية + قبلة محسوبة")
        col = c0; reload(); return sv
    }
}
