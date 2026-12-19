package com.daftari.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.ui.design.Packs
import com.daftari.app.ui.design.ThemeStore
import com.daftari.app.ui.design.Themer
import com.daftari.app.ui.onboarding.TourFragment
import com.daftari.app.ui.onboarding.Where
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * v8: الثيمات الاثنا عشر والهيكل وعلم الشكل الجديد وجولة ما الجديد و«أين ذهب...؟».
 * التباين محسوب هنا فعليًا (AA على الأقل) وليس وعدًا في وثيقة.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class UiV8Test {
    private fun ctx(): Context = ApplicationProvider.getApplicationContext()

    @Before fun clean() {
        ctx().getSharedPreferences("daftari_ui", Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun lum(c: Int): Double {
        fun f(v: Int): Double { val x = v / 255.0; return if (x <= 0.03928) x / 12.92 else Math.pow((x + 0.055) / 1.055, 2.4) }
        return 0.2126 * f((c shr 16) and 0xFF) + 0.7152 * f((c shr 8) and 0xFF) + 0.0722 * f(c and 0xFF)
    }
    private fun contrast(a: Int, b: Int): Double {
        val la = lum(a); val lb = lum(b)
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05)
    }

    @Test fun twelveThemesExistAndAreDistinct() {
        Packs.load(ctx())
        assertEquals(12, Packs.themes.size)
        assertEquals(12, Packs.themes.map { it.id }.distinct().size)
        assertEquals(12, Packs.themes.map { it.name }.distinct().size)
        assertTrue(Packs.themes.all { it.light.size >= 11 && it.night.size >= 11 })
        assertEquals(Packs.DEFAULT, Packs.themes.first().id)
    }

    @Test fun everyThemePassesContrastRulesInBothModes() {
        Packs.load(ctx())
        val light = listOf("ink" to "bg", "ink" to "card", "muted" to "card", "primary" to "card", "onAccent" to "accent")
        val night = listOf("ink" to "bg", "ink" to "card", "muted" to "card", "accent" to "card", "onAccent" to "accent")
        Packs.themes.forEach { p ->
            light.forEach { (a, b) ->
                val c = contrast(p.light.getValue(a), p.light.getValue(b))
                assertTrue("تباين ضعيف: ${p.id} فاتح $a/$b = $c", c >= 4.5)
            }
            night.forEach { (a, b) ->
                val c = contrast(p.night.getValue(a), p.night.getValue(b))
                assertTrue("تباين ضعيف: ${p.id} ليلي $a/$b = $c", c >= 4.5)
            }
        }
    }

    @Test fun variantsChangeColors() {
        Packs.load(ctx())
        val base = Packs.colors(ctx(), "aqsa", false, false, false, false)
        val hc = Packs.colors(ctx(), "aqsa", false, true, false, false)
        val rd = Packs.colors(ctx(), "aqsa", false, false, false, true)
        val cb = Packs.colors(ctx(), "aqsa", false, false, true, false)
        assertNotEquals(base["ink"], hc["ink"])
        assertNotEquals(base["bg"], rd["bg"])
        assertNotEquals(base["gold"], cb["gold"])
        // وضع القراءة ورقي دافئ
        assertTrue(lum(rd.getValue("bg")) > 0.6)
    }

    @Test fun storeDefaultsAndPersistence() {
        val st = ThemeStore(ctx())
        assertEquals(Packs.DEFAULT, st.themeId)
        assertEquals(1, st.skin)
        assertEquals(1f, st.densityFactor(), 0.001f)
        assertTrue(st.newShape)
        assertTrue(!st.tourSeen)
        assertTrue(!st.customized(ctx()))

        st.themeId = "makkah"; st.skin = 0; st.tourSeen = true; st.reading = true
        val st2 = ThemeStore(ctx())
        assertEquals("makkah", st2.themeId)
        assertEquals(0, st2.skin)
        assertEquals(1.06f, st2.densityFactor(), 0.001f)
        assertTrue(st2.tourSeen)
        assertTrue(st2.reading)
        assertTrue(st2.customized(ctx()))
        st.skin = 2
        assertEquals(0.92f, ThemeStore(ctx()).densityFactor(), 0.001f)
    }

    @Test fun legacyColorNamesFollowTheChosenPack() {
        val st = ThemeStore(ctx())
        st.themeId = "aqsa"
        val wrapped = Themer.wrap(ctx())
        val aqsa = Packs.byId(ctx(), "aqsa")
        assertEquals(aqsa.light.getValue("primary"), wrapped.resources.getColor(R.color.navy, null))
        assertEquals(aqsa.light.getValue("accent"), wrapped.resources.getColor(R.color.gold, null))
        assertEquals(aqsa.light.getValue("bg"), wrapped.resources.getColor(R.color.cream, null))
        assertEquals(aqsa.light.getValue("ink"), wrapped.resources.getColor(R.color.ink, null))
        // الثيم الافتراضي لا يغيّر شيئًا: نفس قيم التطبيق الأصلية
        st.themeId = Packs.DEFAULT
        val plain = Themer.wrap(ctx())
        assertEquals(0xFF12402F.toInt(), plain.resources.getColor(R.color.navy, null))
    }

    @Test fun skinScalesDensity() {
        val st = ThemeStore(ctx())
        st.themeId = "taif"
        st.skin = 0
        val comfortable = Themer.wrap(ctx()).resources.displayMetrics.density
        st.skin = 2
        val compact = Themer.wrap(ctx()).resources.displayMetrics.density
        assertTrue("الهيكل المريح أكبر من المضغوط", comfortable > compact)
        assertEquals(1.06f / 0.92f, comfortable / compact, 0.01f)
    }

    @Test fun whereFindsOldNamesAndNewScreens() {
        val mashaf = Where.search(ctx(), "المصحف")
        assertTrue("بحث المصحف", mashaf.any { it.doorId == "quran" })
        val zakat = Where.search(ctx(), "الزكاة")
        assertTrue("بحث الزكاة", zakat.any { it.doorId == "money" })
        val sabha = Where.search(ctx(), "السبحة")
        assertTrue("بحث السبحة", sabha.any { it.doorId == "dhikr" })
        assertTrue("حرف واحد لا يبحث", Where.search(ctx(), "ز").isEmpty())
        assertTrue("كل شاشة لها باب", Where.all(ctx()).isNotEmpty())
        assertTrue(Where.all(ctx()).all { it.doorId.isNotEmpty() && it.doorLabel.isNotEmpty() })
    }

    /**
     * @Ignore: الجولة اتشالت بقرار المستخدم بتاريخ ٢٠٢٦-١٢-١٠، والقرار مكتوب في الكود نفسه:
     * `MainActivity.kt:103` — «الجولة اتشالت بقرار المستخدم (١٠ ديسمبر ٢٠٢٦): مفيش شكل قديم ولا معرض مكوّنات»،
     * وفرع الجولة بقى `false -> {}` فالمسار بيفتح MoslayHomeFragment دايمًا.
     * الفشل المقيس (2026-12-12): الاختبار بيتوقع TourFragment أول تشغيل، والكود بيفتح الرئيسية.
     * الاختبار محفوظ كما هو؛ محدش يرجّع الجولة من غير قرار جديد من المستخدم.
     */
    @org.junit.Ignore("الجولة اتشالت بقرار المستخدم 2026-12-10 — MainActivity.kt:103")
    @Test fun tourAppearsOnceThenHome() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        shadowOf(android.os.Looper.getMainLooper()).idle()
        val first = a.supportFragmentManager.findFragmentById(R.id.container)
        assertTrue("أول تشغيل بعد التحديث يفتح جولة ما الجديد", first is TourFragment)

        ThemeStore(ctx()).tourSeen = true
        val b = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        shadowOf(android.os.Looper.getMainLooper()).idle()
        val second = b.supportFragmentManager.findFragmentById(R.id.container)
        assertTrue("بعد مشاهدة الجولة يفتح الرئيسية", second is com.daftari.app.ui.home.HomeFragment)
    }

    /**
     * @Ignore: كان يختبر قائمة الشريط السفلي القديم.
     * الشريط السفلي اتشال بقرار المستخدم بتاريخ 2026-12-10 («عايزها واجهة واحدة»).
     * البديل المعتمد: الرئيسية شاشة واحدة طويلة، والدخول على أي وحدة بـMainActivity.openUnit
     * والرجوع منها بيرجّع للرئيسية. محدش يرجّع الشريط من غير قرار جديد من المستخدم.
     */
    @org.junit.Ignore("الشريط السفلي اتشال بقرار المستخدم 2026-12-10")
    @Test fun oldShapeRestoresOldNavigation() {
        ThemeStore(ctx()).newShape = false
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertNull(a.window.decorView.findViewWithTag<android.view.View>("bottom_nav"))
    }

    /** الشكل الجديد بيفتح شبكة الأبواب من غير شريط: بنفتحها مباشرة زي ما الوحدة بتعمل. */
    @Test fun newShapeOpensDoorsGridFromMore() {
        ThemeStore(ctx()).newShape = true
        ThemeStore(ctx()).tourSeen = true
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        shadowOf(android.os.Looper.getMainLooper()).idle()
        a.openUnit(com.daftari.app.ui.doors.DoorsGridFragment())
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertTrue("المزيد يفتح شبكة الأبواب", a.supportFragmentManager.findFragmentById(R.id.container) is com.daftari.app.ui.doors.DoorsGridFragment)
    }

    @Test fun changingAppearanceKeepsUserData() {
        // بيانات مزروعة كما لو كانت من نسخة سابقة
        val prefs = com.daftari.app.data.Prefs(ctx())
        prefs.arabicDigits = false
        prefs.themeMode = 2
        prefs.startHour = 4
        prefs.cityName = "السويس"
        prefs.lastReadSura = 18
        prefs.lastReadAyah = 10
        prefs.saveBookmarks(setOf("2:255", "18:10"))
        ctx().getSharedPreferences("daftari", Context.MODE_PRIVATE).edit().putInt("font_pct", 130).commit()
        val dao = com.daftari.app.data.AppDb.get(ctx()).dao()
        kotlinx.coroutines.runBlocking { dao.saveDay(com.daftari.app.data.DayEntry("2026-12-09", "نية", 0, "١", "", "", "", "", "", 3, "", 50, 1L)) }

        // تغيير الشكل: ثيم وهيكل ومتغيرات
        val st = ThemeStore(ctx())
        st.themeId = "rabee"; st.skin = 0; st.highContrast = true; st.reading = true
        Themer.wrap(ctx())

        val p2 = com.daftari.app.data.Prefs(ctx())
        assertEquals(false, p2.arabicDigits)
        assertEquals(2, p2.themeMode)
        assertEquals(4, p2.startHour)
        assertEquals("السويس", p2.cityName)
        assertEquals(18, p2.lastReadSura)
        assertEquals(10, p2.lastReadAyah)
        assertEquals(setOf("2:255", "18:10"), p2.bookmarks())
        assertEquals(130, ctx().getSharedPreferences("daftari", Context.MODE_PRIVATE).getInt("font_pct", 0))
        val days = kotlinx.coroutines.runBlocking { dao.allDays() }
        assertTrue("سجل اليوم موجود كما هو", days.any { it.date == "2026-12-09" && it.stars == 3 })
    }

    @Test fun legacyScreensFollowTheChosenPack() {
        // إعادة تلبيس الوحدات القديمة: نفس الشاشة القديمة تتبع الثيم بلا تعديل كودها
        val st = ThemeStore(ctx())
        st.themeId = "makkah"
        val wrapped = Themer.wrap(ctx())
        val makkah = Packs.byId(ctx(), "makkah")
        assertEquals(makkah.light.getValue("bg"), wrapped.resources.getColor(R.color.cream, null))
        assertEquals(makkah.light.getValue("card"), wrapped.resources.getColor(R.color.card, null))
        assertEquals(makkah.light.getValue("line"), wrapped.resources.getColor(R.color.line, null))
        assertEquals(makkah.light.getValue("muted"), wrapped.resources.getColor(R.color.muted, null))
        st.reading = true
        val reading = Themer.wrap(ctx())
        assertNotEquals(makkah.light.getValue("bg"), reading.resources.getColor(R.color.cream, null))
    }

    @Test fun upgradeFromOlderVersionKeepsEverythingAndDefaultsToNewShape() {
        // بيانات نسخة سابقة مزروعة على نطاق أوسع: تفضيلات الأدوات، الأذكار، الختمة، الإدارة، المفضلة
        val ctx = ctx()
        val sp = ctx.getSharedPreferences("daftari", Context.MODE_PRIVATE)
        sp.edit().putBoolean("arabicDigits", true).putInt("themeMode", 1).putInt("startHour", 5)
            .putInt("font_pct", 120).putInt("khatmaDays", 30).putString("khatmaStart", "2026-11-01")
            .putBoolean("app_lock", true).putInt("preReminderMin", 20).putInt("qada_count", 7)
            .putStringSet("bookmarks", setOf("2:255", "36:1", "112:1")).commit()
        val tools = ctx.getSharedPreferences("daftari_tools", Context.MODE_PRIVATE)
        tools.edit().putInt("counter_tasbih", 33).putString("last_tool", "mawarith").commit()
        val dao = com.daftari.app.data.AppDb.get(ctx).dao()
        kotlinx.coroutines.runBlocking {
            dao.saveDay(com.daftari.app.data.DayEntry("2026-12-08", "نية قديمة", 2, "١", "٢", "", "", "", "", 5, "ساعة", 80, 2L))
            dao.saveTask(com.daftari.app.data.FixedTask(99L, "ورد يومي", 1, true))
        }
        // التحديث: أول تشغيل بعد v8 — لا فقد، والافتراضي هو الشكل الجديد مع الجولة
        val st = ThemeStore(ctx)
        assertTrue(st.newShape)
        assertTrue(!st.tourSeen)
        assertTrue(!st.customized(ctx))
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        shadowOf(android.os.Looper.getMainLooper()).idle()
        // الجولة اتشالت بقرار المستخدم ٢٠٢٦-١٢-١٠ (MainActivity.kt:103)، فأول تشغيل بيفتح الرئيسية.
        // الغرض الأصلي للاختبار (مافيش فقد بيانات عند التحديث) زي ما هو تحت.
        assertTrue(a.supportFragmentManager.findFragmentById(R.id.container) is com.daftari.app.ui.home.MoslayHomeFragment)
        // بعد التحديث: كل التفضيلات والبيانات كما هي
        val p2 = com.daftari.app.data.Prefs(ctx)
        assertEquals(1, p2.themeMode)
        assertEquals(5, p2.startHour)
        assertEquals(120, ctx.getSharedPreferences("daftari", Context.MODE_PRIVATE).getInt("font_pct", 0))
        assertEquals(30, p2.khatmaDays)
        assertEquals("2026-11-01", p2.khatmaStart)
        assertEquals(20, p2.preReminderMin)
        assertEquals(setOf("2:255", "36:1", "112:1"), p2.bookmarks())
        assertEquals(33, ctx.getSharedPreferences("daftari_tools", Context.MODE_PRIVATE).getInt("counter_tasbih", 0))
        assertEquals("mawarith", ctx.getSharedPreferences("daftari_tools", Context.MODE_PRIVATE).getString("last_tool", null))
        val days = kotlinx.coroutines.runBlocking { dao.allDays() }
        assertTrue(days.any { it.date == "2026-12-08" && it.stars == 5 && it.intention == "نية قديمة" })
        val tasks = kotlinx.coroutines.runBlocking { dao.allTasks() }
        assertTrue(tasks.any { it.id == 99L && it.title == "ورد يومي" })
    }
}
