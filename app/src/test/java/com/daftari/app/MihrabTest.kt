package com.daftari.app

import androidx.test.core.app.ApplicationProvider
import android.content.Context
import com.daftari.app.ui.home.Mihrab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Date

/** البند ٢ من قسم «ضياء»: المحراب — الحساب والرسم والشاشة. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class MihrabTest {

    @Test
    fun progressAndPhaseFollowTheClock() {
        val prev = 0L; val next = 1000L
        assertEquals(0f, Mihrab.progress(0, prev, next), 0.001f)
        assertEquals(0.5f, Mihrab.progress(500, prev, next), 0.001f)
        assertEquals(1f, Mihrab.progress(1500, prev, next), 0.001f) // ما يتجاوزش ١
        assertEquals(0f, Mihrab.progress(-50, prev, next), 0.001f)  // ولا يقل عن ٠
        // داخل وقت الصلاة: في أول ٢٠ دقيقة بعد الأذان
        assertEquals(Mihrab.Phase.INSIDE, Mihrab.phase(5 * 60_000L, 0, 10_000_000L))
        // بعيد عن الأذان: منتظر
        assertEquals(Mihrab.Phase.BEFORE, Mihrab.phase(30 * 60_000L, 0, 10_000_000L))
        // بعد الوقت القادم: داخل وقته
        assertEquals(Mihrab.Phase.INSIDE, Mihrab.phase(11_000, 0, 10_000))
    }

    @Test
    fun countdownUsesArabicWords() {
        // الأرقام غربية بقرار المستخدم، والعزل LRI/PDI بيشيله الاختبار قبل المقارنة لأنه حرف تحكم مش نص
        fun clean(x: String) = x.replace("\u2066", "").replace("\u2069", "")
        assertEquals("باقي ساعتان", clean(Mihrab.countdownAr(2 * 3600_000L)))
        assertEquals("باقي 3 ساعات و5 دقائق", clean(Mihrab.countdownAr((3 * 60 + 5) * 60_000L)))
        assertEquals("باقي دقيقة", clean(Mihrab.countdownAr(60_000L)))
        assertEquals("أقل من دقيقة", clean(Mihrab.countdownAr(30_000L)))
        assertEquals("الوقت دخل", clean(Mihrab.countdownAr(0)))
        for (ms in listOf(90_000L, 3_600_000L, 7_200_000L, 25_000_000L)) {
            val s = Mihrab.countdownAr(ms)
            // قرار المستخدم (10 ديسمبر 2026): «الأرقام تبقى 11:42 و1448 … مش ١١:٤٢» — الأرقام الغربية هي الافتراضي، فالحارس هنا بقى يمنع الهندية بدل ما يمنع اللاتينية.
            assertTrue("نص فيه أرقام هندية: $s", !Regex("[\u0660-\u0669]").containsMatchIn(s))
        }
    }

    @Test
    fun bracketPicksSurroundingPrayers() {
        val today = mapOf(
            "الفجر" to Date(1000), "الظهر" to Date(5000), "العصر" to Date(9000), "المغرب" to Date(13000), "العشاء" to Date(17000)
        )
        val r = Mihrab.bracket(6000, today, Date(20000))!!
        assertEquals("العصر", r.first)
        assertEquals(5000L, r.second)
        assertEquals(9000L, r.third)
        // بعد العشاء: القادم فجر بكرة
        val late = Mihrab.bracket(18000, today, Date(20000))!!
        assertEquals("الفجر", late.first)
        assertEquals(17000L, late.second)
    }

    @Test
    fun viewAndScreenRenderWithoutCrashing() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val v = com.daftari.app.ui.home.MihrabView(ctx)
        v.progress = 0.5f; v.title = "الصلاة القادمة: العصر"; v.countdown = "باقي ساعة"
        v.measure(android.view.View.MeasureSpec.makeMeasureSpec(720, android.view.View.MeasureSpec.EXACTLY),
                  android.view.View.MeasureSpec.makeMeasureSpec(800, android.view.View.MeasureSpec.EXACTLY))
        v.layout(0, 0, 720, 800)
        val bmp = android.graphics.Bitmap.createBitmap(720, 800, android.graphics.Bitmap.Config.ARGB_8888)
        v.draw(android.graphics.Canvas(bmp))
        assertTrue("الرسم ما طلعش أي بكسلة", bmp.getPixel(360, 400) != 0)

        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val f = com.daftari.app.tools.MihrabScreen()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, f).commitNow()
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        val texts = ArrayList<String>()
        fun walk(x: android.view.View) {
            if (x is android.widget.TextView) texts.add(x.text?.toString() ?: "")
            if (x is android.view.ViewGroup) for (i in 0 until x.childCount) walk(x.getChildAt(i))
        }
        walk(f.view!!)
        assertTrue(texts.any { it.contains("المحراب") })
        assertTrue("شاشة المحراب فيها أرقام هندية", texts.none { Regex("[\u0660-\u0669]").containsMatchIn(it) })
    }

    @Test
    fun homeShowsTheMihrabCardWhenChosen() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        ctx.getSharedPreferences("daftari", Context.MODE_PRIVATE).edit().putString("home_hero", "mihrab").commit()
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val f = com.daftari.app.ui.day.DayFragment()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, f).commitNow()
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        var hero: com.daftari.app.ui.home.MihrabView? = null
        fun walk(v: android.view.View) {
            if (v is com.daftari.app.ui.home.MihrabView) hero = v
            if (v is android.view.ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(f.view!!)
        assertTrue("بطاقة المحراب مش ظاهرة في الرئيسية", hero != null)
        assertTrue("عنوان البطاقة فاضي", hero!!.title.isNotEmpty())
        // والوضع «بدون» بيشيلها
        ctx.getSharedPreferences("daftari", Context.MODE_PRIVATE).edit().putString("home_hero", "off").commit()
        val f2 = com.daftari.app.ui.day.DayFragment()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, f2).commitNow()
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        var hero2: com.daftari.app.ui.home.MihrabView? = null
        fun walk2(v: android.view.View) {
            if (v is com.daftari.app.ui.home.MihrabView) hero2 = v
            if (v is android.view.ViewGroup) for (i in 0 until v.childCount) walk2(v.getChildAt(i))
        }
        walk2(f2.view!!)
        assertTrue("المحراب لازم يختفي لما الاختيار «بدون»", hero2 == null)
        ctx.getSharedPreferences("daftari", Context.MODE_PRIVATE).edit().putString("home_hero", "mihrab").commit()
    }
}
