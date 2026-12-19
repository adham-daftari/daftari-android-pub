package com.daftari.app

import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * مسح أعطال: بيفتح كل شاشة لوحدها في نشاط حقيقي (Robolectric) ويبلّغ عن **اسم الكلاس والسطر**
 * لأي استثناء. الفرق عن اختبار الرندر إن ده مش بيقيس شكل — بيسأل سؤال واحد: الشاشة بتفتح ولا بترمي؟
 *
 * النتيجة بتتكتب في `/downloads/crash-sweep.txt`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class CrashSweepTest {

    private data class Case(val name: String, val make: () -> Fragment)

    private fun cases(): List<Case> = buildList {
        // الوحدات المسجّلة في التطبيق نفسه
        for (m in com.daftari.app.ui.design.Modules.ALL) add(Case("module:" + m.label) { m.make() })
        // الشاشات اللي بيشك فيها
        add(Case("sabha") { com.daftari.app.ui.misc.SabhaFragment() })
        add(Case("adhkar2") { com.daftari.app.library.Adhkar2Screen() })
        add(Case("more") { com.daftari.app.ui.misc.MoreFragment() })
        add(Case("reviewed_more") { com.daftari.app.ui.misc.ReviewedMoreScreen() })
        // أدوات
        add(Case("surahs") { com.daftari.app.tools.SuraIndexScreen() })
        add(Case("location") { com.daftari.app.prayer.LocationScreen() })
        add(Case("notifications") { com.daftari.app.tools.NotificationsScreen() })
        add(Case("coverage") { com.daftari.app.tools.CoverageScreen() })
        add(Case("corrections") { com.daftari.app.tools.CorrectionsScreen() })
        add(Case("kanz") { com.daftari.app.tools.KanzScreen() })
        add(Case("deeds") { com.daftari.app.tools.DeedsScreen() })
        add(Case("khatma") { com.daftari.app.tools.KhatmaScreen() })
        add(Case("privacy") { com.daftari.app.tools.PrivacyScreen() })
        add(Case("timers") { com.daftari.app.tools.TimersScreen() })
        add(Case("muhasaba") { com.daftari.app.tools.MuhasabaScreen() })
        add(Case("traveler") { com.daftari.app.tools.TravelerScreen() })
        add(Case("dua") { com.daftari.app.tools.DuaScreen() })
        add(Case("community") { com.daftari.app.tools.CommunityScreen() })
        add(Case("qibla") { com.daftari.app.tools.QiblaScreen() })
        add(Case("tafsir3") { com.daftari.app.tools.Tafsir3Screen.of(1, 1) })
        add(Case("quran_index") { com.daftari.app.quran.QuranFragment() })
        add(Case("mushaf") { com.daftari.app.quran.MushafFragment() })
        add(Case("sura_reader") { com.daftari.app.quran.SuraReaderFragment.new(1, 1) })
        add(Case("prayer") { com.daftari.app.prayer.PrayerFragment() })
        add(Case("prayer_plus") { com.daftari.app.prayer.PrayerPlusFragment() })
        add(Case("adhan_settings") { com.daftari.app.prayer.AdhanSettingsFragment() })
        add(Case("settings") { com.daftari.app.ui.misc.SettingsScreen() })
        add(Case("tasbih_settings") { com.daftari.app.ui.misc.TasbihSettingsScreen() })
        add(Case("licenses") { com.daftari.app.ui.misc.LicensesScreen() })
        add(Case("crashlog") { com.daftari.app.ui.misc.CrashLogScreen() })
        add(Case("adhkar_settings") { com.daftari.app.ui.misc.AdhkarSettingsScreen() })
        add(Case("hadith2") { com.daftari.app.library.Hadith2Screen.of("bukhari") })
        add(Case("texts") { com.daftari.app.library.TextsScreen() })
        add(Case("search_all") { com.daftari.app.library.SearchAllScreen() })
        add(Case("lib_hub") { com.daftari.app.library.LibScreenFragment.make("hub") })
        add(Case("paths") { com.daftari.app.library.PathsScreen() })
        add(Case("hifz") { com.daftari.app.hifz.PracticeScreen.open(0) })
        add(Case("course") { com.daftari.app.course.CourseFragment() })
        add(Case("podcasts") { com.daftari.app.podcast.PodcastsFragment() })
        add(Case("fatawa") { com.daftari.app.fatawa.FatawaScreen() })
        // الشاشات الجديدة/الإدارية اللي مكانتش في المسح الأول
        add(Case("admin") { com.daftari.app.ui.misc.AdminFragment() })
        add(Case("themes") { com.daftari.app.tools.UiPackScreen() })
        add(Case("typography") { com.daftari.app.tools.TypographyScreen() })
        add(Case("gallery") { com.daftari.app.tools.IllustrationsScreen() })
        add(Case("color_studio") { com.daftari.app.tools.ColorStudioScreen() })
        add(Case("goals") { com.daftari.app.tools.WeeklyScreen() })
        add(Case("fasting") { com.daftari.app.tools.FastScreen() })
        add(Case("mosques") { com.daftari.app.tools.MosquesScreen() })
        add(Case("nahy") { com.daftari.app.tools.NahyScreen() })
        add(Case("rakaat") { com.daftari.app.tools.RakatScreen() })
        add(Case("print") { com.daftari.app.tools.TrimScreen() })
        add(Case("family") { com.daftari.app.tools.FamilyScreen() })
        add(Case("tools_settings") { com.daftari.app.tools.ToolsSettingsScreen() })
        add(Case("zakat") { com.daftari.app.ui.misc.ZakatFragment() })
        add(Case("inheritance") { com.daftari.app.tools.InheritScreen() })
        add(Case("tools_hub") { com.daftari.app.tools.ToolsHub() })
        add(Case("hijri_calendar") { com.daftari.app.ui.misc.HijriFragment() })
        add(Case("qada") { com.daftari.app.tools.QadaScreen() })
        add(Case("khushu") { com.daftari.app.tools.KhushuScreen() })
        add(Case("quiz") { com.daftari.app.tools.QuizScreen() })
        add(Case("knowledge_cards") { com.daftari.app.tools.KnowledgeCardsScreen() })
        add(Case("reviewers") { com.daftari.app.tools.ReviewersScreen() })
        add(Case("mihrab") { com.daftari.app.tools.MihrabScreen() })
        add(Case("what_now") { com.daftari.app.tools.WhatNowScreen() })
        add(Case("qr") { com.daftari.app.tools.QrScreen() })
        add(Case("ledger") { com.daftari.app.tools.LedgerScreen() })
        add(Case("journal") { com.daftari.app.tools.JournalScreen() })
        add(Case("cards") { com.daftari.app.tools.CardsScreen() })
        add(Case("greet") { com.daftari.app.tools.GreetScreen() })
        add(Case("licences_tool") { com.daftari.app.tools.LicencesScreen() })
        add(Case("changelog") { com.daftari.app.tools.ChangelogScreen() })
        add(Case("anaslim") { com.daftari.app.tools.AnaslimScreen("hub") })
    }

    private fun countViews(v: View): Int =
        if (v is ViewGroup) 1 + (0 until v.childCount).sumOf { countViews(v.getChildAt(it)) } else 1

    @Test
    fun sweep() {
        val lines = ArrayList<String>()
        var crashed = 0
        for (c in cases()) {
            val line = try {
                val ctl = Robolectric.buildActivity(MainActivity::class.java).setup()
                val a = ctl.get()
                a.supportFragmentManager.beginTransaction()
                    .replace(R.id.container, c.make()).commitNow()
                shadowOf(android.os.Looper.getMainLooper()).idle()
                val root = a.window.decorView
                root.measure(
                    View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(2340, View.MeasureSpec.EXACTLY)
                )
                root.layout(0, 0, 1080, 2340)
                shadowOf(android.os.Looper.getMainLooper()).idle()
                val n = countViews(root)
                String.format("%-22s OK      views=%d", c.name, n)
            } catch (e: Throwable) {
                crashed++
                val frame = (e.stackTrace ?: emptyArray()).firstOrNull { it.className.startsWith("com.daftari") }
                String.format(
                    "%-22s CRASH   %s: %s%n                          at %s.%s(%s:%d)",
                    c.name, e.javaClass.simpleName, (e.message ?: "").take(140),
                    frame?.className ?: "?", frame?.methodName ?: "?",
                    frame?.fileName ?: "?", frame?.lineNumber ?: 0
                )
            }
            lines.add(line)
        }
        val head = "مسح أعطال Robolectric — مش من جهاز\n" +
            "عدد الشاشات: ${lines.size} · أعطال: $crashed\n\n"
        File("/downloads/crash-sweep.txt").writeText(head + lines.joinToString("\n") + "\n")
    }
}
