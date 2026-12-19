package com.daftari.app.ui.onboarding

import android.content.Context
import com.daftari.app.ui.doors.Placement
import com.daftari.app.ui.doors.Routes

/**
 * «أين ذهب...؟» — خريطة بحث تدل على موضع كل ميزة قديمة في التقسيم الجديد.
 * المصدر: خريطة التموضع (placement.json) + جدول أسماء قديمة معروفة.
 */
object Where {
    /** title: ما يُعرض، doorId: الباب، doorLabel: اسم الباب، route: الشاشة، level: مستواها */
    data class Hit(val title: String, val doorId: String, val doorLabel: String, val route: String, val level: String)

    /** أسماء قديمة كما يعرفها المستخدم، وهدفها في التقسيم الجديد: الاسم، الباب، الشاشة */
    val aliases: List<Triple<String, String, String>> = listOf(
        Triple("المصحف", "quran", "القرآن"),
        Triple("التلاوات", "quran", "القرآن"),
        Triple("الختمة", "quran", "القرآن"),
        Triple("الحفظ", "quran", "القرآن"),
        Triple("التجويد", "quran", "القرآن"),
        Triple("المواقيت", "worship", "العبادة اليومية"),
        Triple("الأذان", "worship", "العبادة اليومية"),
        Triple("القبلة", "worship", "العبادة اليومية"),
        Triple("الأذكار", "dhikr", "الأذكار والدعاء"),
        Triple("السبحة", "dhikr", "الأذكار والدعاء"),
        Triple("الرقية", "dhikr", "الأذكار والدعاء"),
        Triple("المكتبة", "knowledge", "العلم"),
        Triple("التفسير", "knowledge", "العلم"),
        Triple("الحديث", "knowledge", "العلم"),
        Triple("البودكاست", "knowledge", "العلم"),
        Triple("التقويم", "seasons", "المواسم والسفر"),
        Triple("رمضان", "seasons", "المواسم والسفر"),
        Triple("الحج", "seasons", "المواسم والسفر"),
        Triple("الزكاة", "money", "المال والأمانة"),
        Triple("الميراث", "money", "المال والأمانة"),
        Triple("الصدقات", "money", "المال والأمانة"),
        Triple("الأطفال", "family", "الأسرة والأطفال"),
        Triple("الختمة العائلية", "family", "الأسرة والأطفال"),
        Triple("المهام", "life", "حياتي"),
        Triple("العادات", "life", "حياتي"),
        Triple("التقارير", "life", "حياتي"),
        Triple("الإعدادات", "system", "النظام"),
        Triple("النسخ الاحتياطي", "system", "النظام"),
        Triple("التراخيص", "system", "النظام"),
        Triple("ما الجديد", "system", "النظام")
    )

    fun all(ctx: Context): List<Hit> {
        val doors = Placement.doors(ctx).associate { it.id to it.label }
        return Placement.items(ctx).map { it ->
            Hit(Routes.label(it.id), it.door, doors[it.door] ?: it.door, it.id, it.level)
        }
    }

    /** بحث نصي: يطابق اسم الشاشة أو الاسم القديم المعروف */
    fun search(ctx: Context, q: String, limit: Int = 40): List<Hit> {
        val query = q.trim()
        if (query.length < 2) return emptyList()
        val out = ArrayList<Hit>()
        aliases.filter { com.daftari.app.library.SearchText.matches(it.first, query) }.forEach {
            out.add(Hit(it.first + " ← " + it.third, it.second, it.third, it.first, "alias"))
        }
        all(ctx).filter { com.daftari.app.library.SearchText.matches(it.title, query) }.forEach { out.add(it) }
        return out.distinctBy { it.title to it.doorId }.take(limit)
    }
}
