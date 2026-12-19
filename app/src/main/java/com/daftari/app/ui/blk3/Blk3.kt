package com.daftari.app.ui.blk3

import android.content.Context
import android.icu.util.IslamicCalendar
import android.view.View
import java.time.LocalDate
import java.time.ZoneId

/**
 * سجل شاشات النطاق 61–79، وأدوات التاريخ المشتركة بينها.
 *
 * الشاشات مبنية كدوال نقيّة `(Context) -> View` عشان تتّرسم وتتقارن بالتصميم بسهولة،
 * وكل واحدة ليها غلاف Fragment في `Blk3Screens.kt` لتركيبها في التطبيق.
 */
object Blk3 {

    private val HIJRI_MONTHS = arrayOf(
        "محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
        "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة"
    )
    private val WEEKDAYS = arrayOf("الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت")

    /** المدينة المعروضة في سطر التاريخ. */
    var city: String = "القاهرة"

    /** «الأحد 4 رجب 1448 هـ · القاهرة» — اليوم والشهر والسنة محسوبين من تاريخ الجهاز، مش مكتوبين. */
    fun dateLine(now: LocalDate = LocalDate.now()): String {
        val wd = WEEKDAYS[now.dayOfWeek.value % 7]
        var hd = 0; var hm = 0; var hy = 0
        try {
            val cal = IslamicCalendar()
            cal.time = java.util.Date.from(now.atStartOfDay(ZoneId.systemDefault()).toInstant())
            hd = cal.get(IslamicCalendar.DAY_OF_MONTH)
            hm = cal.get(IslamicCalendar.MONTH); hy = cal.get(IslamicCalendar.YEAR)
        } catch (e: Throwable) {
            // لو تقويم النظام مش متاح، منعرضش تاريخ هجري غلط
            return wd + " " + now.dayOfMonth + " · " + city
        }
        return wd + " " + hd + " " + HIJRI_MONTHS[hm] + " " + hy + " هـ · " + city
    }

    /** سطر تاريخ الشاشات، محسوب مرة واحدة لكل رسم. */
    fun date(ctx: Context): String = dateLine()

    /** كل شاشات النطاق: (المعرّف، العنوان، دالة البناء). */
    data class Screen(val id: String, val title: String, val build: (Context) -> View)

    val all: List<Screen> = listOf(
        Screen("61-review-more", "مراجعة المزيد") { c -> S61.build(c) },
        Screen("62-color-studio", "استوديو الألوان") { c -> S62.build(c) },
        Screen("63-type-styles", "الأنماط والخطوط") { c -> S63.build(c) },
        Screen("64-ui-packs", "حزم الواجهة") { c -> S64.build(c) },
        Screen("65-gallery", "المعرض") { c -> S65.build(c) },
        Screen("66-charts", "الرسوم") { c -> S66.build(c) },
        Screen("67-text-tools", "أدوات النص") { c -> S67.build(c) },
        Screen("68-my-tools", "أدواتي") { c -> S68.build(c) },
        Screen("69-goals", "أهدافي") { c -> S69.build(c) },
        Screen("70-weekly-faith", "أسبوعي الإيماني") { c -> S70.build(c) },
        Screen("71-fasting-days", "أيام الصيام") { c -> S71.build(c) },
        Screen("72-nearby-mosques", "أقرب المساجد") { c -> S72.build(c) },
        Screen("73-isnad", "الإسناد") { c -> S73.build(c) },
        Screen("74-fatawa", "الفتاوى") { c -> S74.build(c) },
        Screen("75-deeds", "الطاعات") { c -> S75.build(c) },
        Screen("76-license", "الرخصة") { c -> S76.build(c) },
        Screen("77-istiwa", "الاستواء") { c -> S77.build(c) },
        Screen("78-present-prayer", "الصلاة الحاضرة") { c -> S78.build(c) },
        Screen("79-printing", "الطباعة") { c -> S79.build(c) }
    )
}
