package com.daftari.app.ui.design

import androidx.fragment.app.Fragment

/**
 * فهرس وحدات التطبيق — مصدر واحد لشبكة الرئيسية ولصفوف «المزيد».
 * قاعدة المستخدم (١١ ديسمبر ٢٠٢٦): كل وحدة موجودة لازم تتفتح من «المزيد» كمان، مش من الرئيسية بس.
 * مفيش أي وحدة جديدة هنا: دي نفس شاشات شبكة الرئيسية بالحرف.
 */
object Modules {
    class Mod(val label: String, val icon: String, val make: () -> Fragment)

    val ALL: List<Mod> = listOf(
        Mod("المصحف", "quran") { com.daftari.app.tools.SuraIndexScreen() },
        Mod("الأذكار", "adhkar2") { com.daftari.app.library.Adhkar2Screen() },
        Mod("السبحة", "sabha") { com.daftari.app.ui.misc.SabhaFragment() },
        Mod("القبلة", "qibla") { com.daftari.app.tools.QiblaScreen() },
        Mod("الحديث (الصحيحان)", "hadith2") { com.daftari.app.library.Hadith2Screen.of("bukhari") },
        Mod("البحث", "searchall") { com.daftari.app.library.SearchAllScreen() },
        Mod("عن النصوص", "texts") { com.daftari.app.library.TextsScreen() },
        Mod("التفسير", "tafsir3") { com.daftari.app.tools.Tafsir3Screen.of(1, 1) },
        Mod("المكتبة", "library") { com.daftari.app.library.LibScreenFragment.make("hub") },
        Mod("مهامي", "day") { com.daftari.app.ui.day.DayFragment() },
        Mod("المؤقتات", "stats") { com.daftari.app.tools.TimersScreen() },
        Mod("الطاعات", "khatma") { com.daftari.app.tools.DeedsScreen() },
        Mod("التحفيظ", "hifz") { com.daftari.app.hifz.PracticeScreen.open(0) },
        Mod("المجتمع", "community") { com.daftari.app.tools.CommunityScreen() },
        Mod("الدعاء والرقية", "dua") { com.daftari.app.tools.DuaScreen() },
        Mod("الفتاوى", "fatwa") { com.daftari.app.fatawa.FatawaScreen() },
        Mod("المسافر", "travel") { com.daftari.app.tools.TravelerScreen() },
        Mod("ورد المحاسبة", "muhasaba") { com.daftari.app.tools.MuhasabaScreen() },
        Mod("الكنز", "kanz") { com.daftari.app.tools.KanzScreen() },
        Mod("الإشعارات", "bell") { com.daftari.app.tools.NotificationsScreen() },
        Mod("دورة التجويد", "course") { com.daftari.app.course.CourseFragment() },
        Mod("البودكاست", "podcast") { com.daftari.app.podcast.PodcastsFragment() },
        // «الإعدادات» اتشالت من هنا: ليها صف في مجموعة «التطبيق» في `MoreFragment.kt:279`،
        // والقايمة دي بتتعرض تحتها في نفس الشاشة — فكانت بتظهر مرتين. ومكانها الطبيعي
        // مع إعدادات التطبيق، مش في «كل الوحدات».
    )
}
