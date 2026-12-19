package com.daftari.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * حارس شاشة الإعدادات: إعدادات حقيقية بس، بترتيب مجموعات المصلي، وممنوع أي بند داخلي أو تجريبي،
 * وممنوع أي صف بيفتح وحدة ليها أيقونة في الشبكة (التكرار ممنوع).
 * (قرار المستخدم ١٠ ديسمبر ٢٠٢٦.)
 */
class SettingsGateTest {
    private val src = File("src/main/java/com/daftari/app/ui/misc/SettingsScreen.kt").readText(Charsets.UTF_8)

    @Test fun noInternalOrDemoItems() {
        for (t in listOf("معرض المكوّنات", "ما الجديد", "أين ذهب", "العودة للشكل القديم", "الشكل الجديد", "لوحة الإدارة", "دورة التجويد", "البودكاست", "أدواتي")) {
            assertFalse("بند داخلي/تجريبي في الإعدادات: $t", src.contains(t))
        }
    }

    @Test fun noGridUnitScreensOpened() {
        // شاشات وحدات الشبكة: ممنوع تفتح من الإعدادات
        for (cls in listOf("SuraIndexScreen", "AdhkarFragment", "SabhaFragment", "QiblaScreen", "LibScreenFragment",
                           "DayFragment", "TimersScreen", "DeedsScreen", "HifzFragment", "CommunityScreen", "DuaScreen",
                           "TravelerScreen", "MuhasabaScreen", "KanzScreen", "NotificationsScreen", "CourseFragment", "PodcastsFragment")) {
            assertFalse("وحدة شبكة مكررة في الإعدادات: $cls", src.contains(cls))
        }
    }

    @Test fun hasTheRealGroupsInOrder() {
        val order = listOf("الإعدادات العامة", "تصحيح مواقيت الصلاة", "الموقع", "الأذان والإقامة", "التنبيهات", "المظهر", "التسبيح", "الأذكار", "عام")
        var last = -1
        for (g in order) {
            val at = src.indexOf("group(ctx, \"" + g + "\"")
            assertTrue("قسم ناقص: $g", at > 0)
            assertTrue("ترتيب الأقسام غلط عند: $g", at > last)
            last = at
        }
    }
}
