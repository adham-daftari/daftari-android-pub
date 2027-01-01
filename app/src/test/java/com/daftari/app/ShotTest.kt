package com.daftari.app

import com.daftari.app.tools.QiblaScreen
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.fragment.app.Fragment
import com.daftari.app.library.LibScreenFragment
import com.daftari.app.prayer.PrayerFragment
import com.daftari.app.quran.*
import com.daftari.app.ui.adhkar.AdhkarFragment
import com.daftari.app.ui.day.DayFragment
import com.daftari.app.ui.misc.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * لقطات الشاشات للمراجعة البصرية.
 *
 * الاختبار كان دالة واحدة بتصوّر ٥٥ شاشة، وده بياخد أكتر من نافذة تشغيل واحدة هنا،
 * فاتقسّم على مجموعات صغيرة. التغطية زي ما هي: نفس عدد الشاشات ونفس أسماء الملفات،
 * و[shotsCoverEveryScreen] بيفشل بصوت عالي لو مجموعة ضاعت أو اتكررت أو اتغيّر عددها.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class ShotTest {

    /** الشاشات كلها بترتيبها الأصلي، بنفس الأسماء اللي كانت بتطلع قبل التقسيم. */
    private val SCREENS: List<Pair<String, () -> Fragment>> = listOf(
        "tour" to { com.daftari.app.ui.onboarding.TourFragment() },
        "where" to { com.daftari.app.ui.onboarding.WhereFragment() },
        "day" to { DayFragment() },
        "tasks" to { com.daftari.app.ui.tasks.TasksFragment() },
        "prayer" to { PrayerFragment() },
        "qibla" to { QiblaScreen() },
        "adhan2" to { com.daftari.app.prayer.AdhanSettingsFragment() },
        "quran" to { QuranFragment() },
        "hifz" to { com.daftari.app.hifz.HifzFragment() },
        "adhkar" to { AdhkarFragment() },
        "zakat" to { com.daftari.app.ui.misc.ZakatFragment() },
        "hijri" to { com.daftari.app.ui.misc.HijriFragment() },
        "ramadan" to { com.daftari.app.ui.misc.RamadanFragment() },
        "sabha" to { com.daftari.app.ui.misc.SabhaFragment() },
        "more" to { MoreFragment() },
        "reviewers" to { com.daftari.app.tools.ReviewersScreen() },
        "coverage" to { com.daftari.app.tools.CoverageScreen() },
        "corrections" to { com.daftari.app.tools.CorrectionsScreen() },
        "uipacks" to { com.daftari.app.tools.UiPackScreen() },
        "mihrab" to { com.daftari.app.tools.MihrabScreen() },
        "typography" to { com.daftari.app.tools.TypographyScreen() },
        "mushaf2" to { MushafFragment.new(2) },
        "mushaf50" to { MushafFragment.new(50) },
        "hub" to { LibScreenFragment.make("hub") },
        "hdsec" to { LibScreenFragment.make("hd_sec", 0, "") },
        "wblist" to { LibScreenFragment.make("wb_list") },
        "wbtoc" to { LibScreenFragment.make("wb_book", 0, "wabil") },
        "wbbook" to { LibScreenFragment.make("wb_sec", 1, "wabil") },
        "health" to { LibScreenFragment.make("health_hub") },
        "admin" to { AdminFragment() },
        "khatma" to { KhatmaFragment() },
        "pdf" to { PdfMushafFragment() },
        "plus" to { com.daftari.app.prayer.PrayerPlusFragment() },
        "adhan" to { com.daftari.app.prayer.AdhanSettingsFragment() },
        "home" to { com.daftari.app.ui.home.HomeFragment() },
        "toolshub" to { com.daftari.app.tools.ToolsHub() },
        "whatnow" to { com.daftari.app.tools.WhatNowScreen() },
        "weekly" to { com.daftari.app.tools.WeeklyScreen() },
        "inherit" to { com.daftari.app.tools.InheritScreen() },
        "rakat" to { com.daftari.app.tools.RakatScreen() },
        "khushu" to { com.daftari.app.tools.KhushuScreen() },
        "traveler" to { com.daftari.app.tools.TravelerScreen() },
        "mosques" to { com.daftari.app.tools.MosquesScreen() },
        "licences" to { com.daftari.app.tools.LicencesScreen() },
        "qada" to { com.daftari.app.blk2.pray.P22Qada() },
        "journal" to { com.daftari.app.tools.JournalScreen.make("dua") },
        "family" to { com.daftari.app.tools.FamilyScreen() },
        "privacy" to { com.daftari.app.tools.PrivacyScreen() },
        "gallery" to { com.daftari.app.ui.design.GalleryScreen() },
        "doors" to { com.daftari.app.ui.doors.DoorsGridFragment() },
        "door_worship" to { com.daftari.app.ui.doors.DoorFragment.of("worship") },
        "door_knowledge" to { com.daftari.app.ui.doors.DoorFragment.of("knowledge") },
        "door_quran" to { com.daftari.app.ui.doors.DoorFragment.of("quran") },
        "nahy" to { com.daftari.app.tools.NahyScreen() },
        "elderly" to { com.daftari.app.ui.home.HomeFragment() },
    )












    private val GROUP_A = listOf("tour", "where", "day", "tasks", "prayer")

    private val GROUP_B = listOf("qibla", "adhan2", "quran", "hifz", "adhkar")

    private val GROUP_C = listOf("zakat", "hijri", "ramadan", "sabha", "more")

    private val GROUP_D = listOf("reviewers", "coverage", "corrections", "uipacks", "mihrab")

    private val GROUP_E = listOf("typography", "mushaf2", "mushaf50", "hub", "hdsec")

    private val GROUP_F = listOf("wblist", "wbtoc", "wbbook", "health", "admin")

    private val GROUP_G = listOf("khatma", "pdf", "plus", "adhan", "home")

    private val GROUP_H = listOf("toolshub", "whatnow", "weekly", "inherit", "rakat")

    private val GROUP_I = listOf("khushu", "traveler", "mosques", "licences", "qada")

    private val GROUP_J = listOf("journal", "family", "privacy", "gallery", "doors")

    private val GROUP_K = listOf("door_worship", "door_knowledge", "door_quran", "nahy", "elderly")

    @Test fun shotsA() { runGroup("shotsA", GROUP_A) }

    @Test fun shotsB() { runGroup("shotsB", GROUP_B) }

    @Test fun shotsC() { runGroup("shotsC", GROUP_C) }

    @Test fun shotsD() { runGroup("shotsD", GROUP_D) }

    @Test fun shotsE() { runGroup("shotsE", GROUP_E) }

    @Test fun shotsF() { runGroup("shotsF", GROUP_F) }

    @Test fun shotsG() { runGroup("shotsG", GROUP_G) }

    @Test fun shotsH() { runGroup("shotsH", GROUP_H) }

    @Test fun shotsI() { runGroup("shotsI", GROUP_I) }

    @Test fun shotsJ() { runGroup("shotsJ", GROUP_J) }

    @Test fun shotsK() { runGroup("shotsK", GROUP_K) }

    private fun shot(a: MainActivity, f: Fragment, name: String) {
        a.supportFragmentManager.beginTransaction().replace(R.id.container, f).commitNow()
        shadowOf(android.os.Looper.getMainLooper()).idle()
        val root = a.window.decorView
        val w = 1080; val h = 2280
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs()
        File("/tmp/shots/$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    /** نسيج المشربية (البند ٣ من ضياء): طبقة الخلفية لوحدها، بإزاحة تمرير وميل. */
    @Test
    fun shotMesh() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val v = com.daftari.app.ui.design.MeshDrawable(a)
        val host = android.widget.FrameLayout(a).apply { setBackgroundColor(0xFFFBF7EF.toInt()); background = v }
        a.setContentView(host)
        val w = 1080; val h = 900
        host.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        host.layout(0, 0, w, h)
        shadowOf(android.os.Looper.getMainLooper()).idle()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        host.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs()
        File("/tmp/shots/mesh.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun settle() { repeat(25) { shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(80) } }
    private fun go(a: MainActivity, f: Fragment, name: String) {
        a.supportFragmentManager.beginTransaction().replace(R.id.container, f).commitNow()
        settle()
        val root = a.window.decorView
        val w = 1080; val h = 2280
        repeat(2) {
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            root.layout(0, 0, w, h); settle()
        }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs()
        File("/tmp/shots/$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun cardShot(name: String, s: Int, a: Int, t: String) {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val v = com.daftari.app.quran.AyahCard.build(ctx, s, a, t, 1) {}
        v.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(2280, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, 1080, 2280)
        val bmp = Bitmap.createBitmap(1080, 2280, Bitmap.Config.ARGB_8888); v.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs(); File("/tmp/shots/$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun iconSheet() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val col = android.widget.LinearLayout(ctx).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(40, 40, 40, 40); setBackgroundColor(0xFFFAF7F1.toInt())
        }
        col.addView(com.daftari.app.ui.design.Ui.heading(ctx, "أيقونات الأبواب الثمانية"))
        var pair: android.widget.LinearLayout? = null
        com.daftari.app.ui.design.DoorIcons.ids.forEachIndexed { i, id ->
            if (i % 2 == 0) { pair = android.widget.LinearLayout(ctx).apply { orientation = android.widget.LinearLayout.HORIZONTAL; layoutParams = android.widget.LinearLayout.LayoutParams(-1, -2) }; col.addView(pair) }
            val t = com.daftari.app.ui.design.DoorIcons.tile(ctx, id, 0xFF12402F.toInt(), 96)
            t.layoutParams = android.widget.LinearLayout.LayoutParams(0, -2, 1f)
            pair?.addView(t)
        }
        col.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        col.layout(0, 0, 1080, col.measuredHeight)
        val bmp = Bitmap.createBitmap(1080, col.measuredHeight, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp); cv.drawColor(0xFFFAF7F1.toInt()); col.draw(cv)
        File("/tmp/shots").mkdirs()
        File("/tmp/shots/icons.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun galleryBottom() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, com.daftari.app.ui.design.GalleryScreen()).commitNow()
        settle()
        fun findScroll(v: View): android.widget.ScrollView? {
            if (v is android.widget.ScrollView) return v
            if (v is android.view.ViewGroup) for (i in 0 until v.childCount) findScroll(v.getChildAt(i))?.let { return it }
            return null
        }
        val sv = findScroll(a.window.decorView) ?: return
        val root = a.window.decorView
        val w = 1080; val h = 2280
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, w, h); settle()
        sv.scrollTo(0, sv.getChildAt(0).height)
        settle()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs()
        File("/tmp/shots/gallery_bottom.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** يشغّل مجموعة شاشات ويؤكد إن كل لقطة اتكتبت فعلًا. */
    private fun runGroup(group: String, names: List<String>) {
        val night = System.getenv("NIGHT") == "1"
        if (night) org.robolectric.RuntimeEnvironment.setQualifiers("+night")
        val font = System.getenv("FONT")?.toIntOrNull()
        if (font != null) androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
            .getSharedPreferences("daftari", android.content.Context.MODE_PRIVATE).edit().putInt("font_pct", font).commit()
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val tag = (if (night) "n_" else "") + (if (font != null) "f$font" else "")
        val only = (System.getenv("SHOTS") ?: "").split(",").filter { it.isNotBlank() }
        val byName = SCREENS.toMap()
        for (n in names) {
            if (only.isNotEmpty() && n !in only) continue
            val f = byName[n]?.invoke() ?: throw AssertionError("شاشة غير معروفة في $group: $n")
            try {
                go(a, f, tag + n)
            } catch (e: Throwable) {
                File("/tmp/shots").mkdirs(); File("/tmp/shots/ERR_$n.txt").writeText(e.toString())
            }
            val out = File("/tmp/shots/${tag}$n.png")
            assertTrue("لقطة «$n» في $group ما اتكتبتش", out.exists() && out.length() > 1000L)
        }
    }

    @Test
    fun shotsCoverEveryScreen() {
        val all = SCREENS.map { it.first }
        assertEquals("عدد الشاشات لازم يفضل ٥٥ زي قبل التقسيم", 55, all.size)
        assertEquals("فيه اسم شاشة متكرر", all.size, all.toSet().size)
        val groups = listOf(GROUP_A, GROUP_B, GROUP_C, GROUP_D, GROUP_E, GROUP_F, GROUP_G, GROUP_H, GROUP_I, GROUP_J, GROUP_K)
        assertEquals("مجموع أجزاء اللقطات لازم يساوي عدد الشاشات", all.size, groups.sumOf { it.size })
        assertEquals("الأجزاء لازم تغطي الشاشات كلها بنفس الأسماء", all.toSet(), groups.flatten().toSet())
        groups.forEach { g -> assertEquals("فيه شاشة في أكتر من جزء", g.size, g.toSet().size) }
    }

    /** لقطات اختيارية مشغّلة بمتغيرات بيئة (SHOTS)، بتتحفظ بنفس أسمائها القديمة. */
    @Test
    fun shotExtras() {
        if (System.getenv("SHOTS")?.split(",")?.contains("gallerybottom") == true) galleryBottom()
        if (System.getenv("SHOTS")?.split(",")?.contains("icons") == true) iconSheet()
        if (System.getenv("SHOTS")?.split(",")?.contains("card") == true) {
            cardShot("card", 2, 255, "اللَّهُ لَآ إِلَٰهَ إِلَّا هُوَ ٱلْحَىُّ ٱلْقَيُّومُ لَا تَأْخُذُهُۥ سِنَةٞ وَلَا نَوْمٞ لَّهُۥ مَا فِى ٱلسَّمَٰوَٰتِ وَمَا فِى ٱلْأَرْضِ")
            cardShot("card_short", 112, 1, "قُلْ هُوَ ٱللَّهُ أَحَدٌ")
        }
    }

    /** كارت الآية الكبير + ورقة التفسير، بنفس اسم ملف «sheet» القديم. */
    @Test
    fun shotSheet() {
        val night = System.getenv("NIGHT") == "1"
        if (night) org.robolectric.RuntimeEnvironment.setQualifiers("+night")
        val font = System.getenv("FONT")?.toIntOrNull()
        val tag = (if (night) "n_" else "") + (if (font != null) "f$font" else "")
        val only = (System.getenv("SHOTS") ?: "").split(",").filter { it.isNotBlank() }
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        if (only.isEmpty() || "sheet" in only) try {
            File("/tmp/shots").mkdirs(); File("/tmp/shots/mu.txt").writeText((AyahSheet.muyassar(a, 2, 255) ?: "NULL").take(200))
            AyahSheet.show(a, 2, 255); settle()
            val d = org.robolectric.shadows.ShadowDialog.getLatestDialog()
            val sv = run {
                fun find(v: View): android.widget.ScrollView? { if (v is android.widget.ScrollView && v.childCount == 1 && (v.getChildAt(0) as? android.widget.LinearLayout)?.childCount ?: 0 > 3) return v
                    if (v is android.view.ViewGroup) for (i in 0 until v.childCount) find(v.getChildAt(i))?.let { return it }; return null }
                find(d.window!!.decorView) }
            val root: View = sv!!.getChildAt(0)
            repeat(2) { root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)); root.layout(0, 0, 1080, root.measuredHeight); settle() }
            val bmp = Bitmap.createBitmap(1080, root.measuredHeight, Bitmap.Config.ARGB_8888); val cv = Canvas(bmp); cv.drawColor(0xFFFBF6E9.toInt()); root.draw(cv)
            File("/tmp/shots").mkdirs(); File("/tmp/shots/${tag}sheet.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        } catch (e: Throwable) { File("/tmp/shots").mkdirs(); File("/tmp/shots/ERR_sheet.txt").writeText(e.toString() + e.stackTraceToString().take(800)) }
    }
}
