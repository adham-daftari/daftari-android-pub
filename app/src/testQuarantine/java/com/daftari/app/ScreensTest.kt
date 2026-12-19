package com.daftari.app

import com.daftari.app.tools.QiblaScreen
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import com.daftari.app.course.CourseFragment
import com.daftari.app.hifz.HifzFragment
import com.daftari.app.library.LibraryFragment
import com.daftari.app.library.LibScreenFragment
import com.daftari.app.podcast.PodcastsFragment
import com.daftari.app.prayer.PrayerFragment
import com.daftari.app.quran.*
import com.daftari.app.ui.adhkar.AdhkarFragment
import com.daftari.app.ui.adhkar.AdhkarSectionFragment
import com.daftari.app.ui.day.DayFragment
import com.daftari.app.ui.history.HistoryFragment
import com.daftari.app.ui.misc.*
import com.daftari.app.ui.tasks.TasksFragment
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** يفتح كل شاشة في بيئة Robolectric (ليست جهازًا حقيقيًا) ويتأكد أنها تُبنى بلا استثناء. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar")
class ScreensTest {
    private fun host() = Robolectric.buildActivity(MainActivity::class.java).setup().get()

    private fun open(a: MainActivity, f: Fragment, name: String) {
        a.supportFragmentManager.beginTransaction().replace(R.id.container, f).commitNow()
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertTrue("$name لم تُنشأ واجهتها", f.view != null)
        val bad = findText(f.view!!, "تعذّر")
        assertNull("$name أظهرت رسالة خطأ: $bad", bad)
    }

    private fun findText(v: android.view.View, needle: String): String? {
        if (v is android.widget.TextView && v.text.toString().contains(needle)) return v.text.toString()
        if (v is androidx.recyclerview.widget.RecyclerView) {
            val ad = v.adapter
            if (ad != null) { v.measure(android.view.View.MeasureSpec.makeMeasureSpec(1000, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(2000, android.view.View.MeasureSpec.EXACTLY)); v.layout(0, 0, 1000, 2000) }
        }
        if (v is android.view.ViewGroup) for (i in 0 until v.childCount) findText(v.getChildAt(i), needle)?.let { return it }
        return null
    }

    /**
     * كان: التنقل بين خمسة تبويبات. الشريط السفلي اتشال بقرار المستخدم (2026-12-10،
     * «عايزها واجهة واحدة»)، فالاختبار بقى يتأكد من العكس: مفيش شريط، والرئيسية هي الجذر.
     */
    @Test fun mainActivityOpensWithoutBottomBar() {
        val a = host()
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertNotNull(a.supportFragmentManager.findFragmentById(R.id.container)?.view)
        assertNull("الشريط السفلي اتشال خالص",
            a.window.decorView.findViewWithTag<android.view.View>("bottom_nav"))
    }

    @Test fun everyScreenOpens() {
        val a = host()
        val screens: List<Pair<String, () -> Fragment>> = listOf(
            "Day" to { DayFragment() }, "Prayer" to { PrayerFragment() }, "Quran" to { QuranFragment() },
            "Adhkar" to { AdhkarFragment() }, "More" to { MoreFragment() }, "History" to { HistoryFragment() },
            "Hifz" to { HifzFragment() }, "Tasks" to { TasksFragment() }, "Podcasts" to { PodcastsFragment() },
            "Course" to { CourseFragment() }, "Library" to { LibraryFragment() },
            "Hub" to { LibScreenFragment.make("hub") }, "TafsirList" to { LibScreenFragment.make("tafsir_list") },
            "Tafsir1" to { LibScreenFragment.make("tafsir_sura", 1) }, "Tafsir2" to { LibScreenFragment.make("tafsir_sura", 2) },
            "Tafsir5" to { LibScreenFragment.make("tafsir_sura", 5) }, "Tafsir114" to { LibScreenFragment.make("tafsir_sura", 114) },
            "Adab" to { LibScreenFragment.make("adab") }, "AdabCh" to { LibScreenFragment.make("adab_ch", 3) },
            "Usul" to { LibScreenFragment.make("usul") }, "Qawaid" to { LibScreenFragment.make("qawaid") },
            "Player" to { PlayerFragment.new(1) }, "Player114" to { PlayerFragment.new(114) },
            "Reader1" to { SuraReaderFragment.new(1, 1) }, "Reader2" to { SuraReaderFragment.new(2, 255) },
            "Reader114" to { SuraReaderFragment.new(114, 1) },
            "Mushaf" to { MushafFragment.new(1) }, "Mushaf2" to { MushafFragment.new(2) }, "Mushaf50" to { MushafFragment.new(50) }, "Mushaf604" to { MushafFragment.new(604) },
            "HdSecsB" to { LibScreenFragment.make("hd_secs", 0, "bukhari") }, "HdSecsM" to { LibScreenFragment.make("hd_secs", 0, "muslim") },
            "HdSecB0" to { LibScreenFragment.make("hd_sec", 0, "bukhari") }, "HdSecB96" to { LibScreenFragment.make("hd_sec", 96, "bukhari") },
            "HdSecM0" to { LibScreenFragment.make("hd_sec", 0, "muslim") }, "HdSecM56" to { LibScreenFragment.make("hd_sec", 56, "muslim") },
            "HdOne" to { LibScreenFragment.make("hd_one", 0, "bukhari#5017") }, "HdOneMissing" to { LibScreenFragment.make("hd_one", 0, "muslim#3") },
            "MuList" to { LibScreenFragment.make("mu_list") }, "Mu1" to { LibScreenFragment.make("mu_sura", 1) }, "Mu2" to { LibScreenFragment.make("mu_sura", 2) }, "Mu114" to { LibScreenFragment.make("mu_sura", 114) },
            "QisasList" to { LibScreenFragment.make("qisas_list") }, "Qisas0" to { LibScreenFragment.make("qisas_sec", 0) }, "Qisas84" to { LibScreenFragment.make("qisas_sec", 84) },
            "HealthHub" to { LibScreenFragment.make("health_hub") }, "Habits" to { LibScreenFragment.make("health_cat", 0, "habits") },
            "Exercises" to { LibScreenFragment.make("health_cat", 0, "exercises") }, "Recipes" to { LibScreenFragment.make("health_cat", 0, "recipes") },
            "Ruqya" to { LibScreenFragment.make("ruqya") }, "Routine" to { LibScreenFragment.make("routine") }, "Bookmarks" to { LibScreenFragment.make("bookmarks") },
            "TajLegend" to { LibScreenFragment.make("taj_legend") }, "WbList" to { LibScreenFragment.make("wb_list") },
            "Wb1" to { LibScreenFragment.make("wb_book", 0, "wabil") }, "Wb2" to { LibScreenFragment.make("wb_sec", 1, "wabil") },
            "Wb3" to { LibScreenFragment.make("wb_book", 0, "tadmuriyya") }, "Wb4" to { LibScreenFragment.make("wb_book", 0, "lumat") },
            "UserMissing" to { LibScreenFragment.make("user_entry", 0, "nope") },
            "Khatma" to { KhatmaFragment() }, "PdfIntro" to { PdfMushafFragment() }, "PrayerPlus" to { com.daftari.app.prayer.PrayerPlusFragment() },
            "Wzad1" to { LibScreenFragment.make("wb_book", 0, "zad1") }, "Wzad5" to { LibScreenFragment.make("wb_sec", 1, "zad5") },
            "Wighatha" to { LibScreenFragment.make("wb_book", 0, "ighatha") }, "Wfawaid" to { LibScreenFragment.make("wb_book", 0, "fawaid") },
            "Widdat" to { LibScreenFragment.make("wb_book", 0, "iddat") }, "Wtariq" to { LibScreenFragment.make("wb_book", 0, "tariq") },
            "Wiqtida" to { LibScreenFragment.make("wb_book", 0, "iqtida") }, "Wfurqan" to { LibScreenFragment.make("wb_book", 0, "furqan") },
            "Wtahawi" to { LibScreenFragment.make("wb_book", 0, "tahawi") },
            "Admin" to { AdminFragment() }, "AdhanSettings" to { com.daftari.app.prayer.AdhanSettingsFragment() },
            "Sabha" to { SabhaFragment() }, "Hijri" to { HijriFragment() }, "Zakat" to { ZakatFragment() },
            "Qibla" to { QiblaScreen() }, "Ramadan" to { RamadanFragment() },
            "AdhkarSection1" to { AdhkarSectionFragment.new(1) }
        )
        val fails = ArrayList<String>()
        for ((n, mk) in screens) {
            try { open(a, mk(), n) } catch (t: Throwable) { fails.add("$n: ${t.javaClass.simpleName} ${t.message?.take(200)}") }
        }
        assertTrue("شاشات فشل فتحها:\n" + fails.joinToString("\n"), fails.isEmpty())
    }

    @Test fun ayahSheetOpensWithTafsir() {
        val a = host()
        for ((su, ay) in listOf(1 to 1, 2 to 255, 114 to 6)) {
            AyahSheet.show(a, su, ay); shadowOf(android.os.Looper.getMainLooper()).idle()
            val d = org.robolectric.shadows.ShadowDialog.getLatestDialog()
            assertNotNull(d); assertTrue(d.isShowing)
            assertNull("sheet $su:$ay", findText(d.window!!.decorView, "تعذّر"))
            assertNull("sheet $su:$ay muyassar missing", findText(d.window!!.decorView, "لا يتوفر نص التفسير الميسر"))
            d.dismiss()
        }
    }

    @Test fun emptyDataDoesNotCrash() {
        val a = host()
        // بدون أي بيانات محفوظة: المهام، البودكاست، الحفظ
        open(a, TasksFragment(), "Tasks-empty")
        open(a, HifzFragment(), "Hifz-empty")
    }
}
