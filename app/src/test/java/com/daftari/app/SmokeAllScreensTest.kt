package com.daftari.app

import android.app.Activity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.data.Prefs
import com.daftari.app.quran.Khatma
import com.daftari.app.ui.design.NavMemo
import com.daftari.app.ui.design.ThemeStore
import com.daftari.app.ui.home.MoslayHomeFragment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * بوابة الاختبار قبل أي تسليم: تفتح الرئيسية، تدوس كل بلاطة، تدوس كل تاب،
 * وتتأكد إن الآية عند فتح الموبايل (ورد الختمة) بتتقدم ومحفوظة.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h640dp-xhdpi")
class SmokeAllScreensTest {

    private lateinit var app: DaftariApp

    @Before fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        val st = ThemeStore(app)
        st.tourSeen = true
        st.newShape = true
        NavMemo.forget(app)
    }

    private fun idle(times: Int = 12) {
        repeat(times) { shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(20) }
    }

    private fun collectClickables(v: View, out: MutableList<View>) {
        if (v is ViewGroup) for (i in 0 until v.childCount) collectClickables(v.getChildAt(i), out)
        if (v.isClickable && v !is LinearLayout) out.add(v)
    }

    /**
     * **سجل التغيير (٢٠٢٦-١٢-١٣ ٠٠:٢٠، قرار مالك المشروع):** الرئيسية هي **لوحة الأسترلاب**
     * (`selectTab(0)` → `AstrolabePrayerPanel.open(false)`)، و`MoslayHomeFragment` هي شاشة
     * النجاة اللي بتفتح من `goHomeSafely()` بعد خطأ — شاشة نجاة مش وجهة.
     * التست القديم كان بيفترض إن الرئيسية `MoslayHomeFragment` وبيدور على `mh_grid`،
     * فبقى بيفشل بـ NullPointerException. اتحدّث ليفتح التاب الأول ويلمس كل عنصر قابل
     * للضغط في اللوحة، واتضاف تست تاني للنجاة.
     */
    @Test fun everyTileOpensWithoutCrash() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        idle(20)
        val home = a.supportFragmentManager.findFragmentById(R.id.container)
        // ٣٠ ديسمبر ٢٠٢٦ — **قرار المستخدم اتغيّر، والتست بيمشي وراه.**
        // الرئيسية بقت **دايرة الأبواب** (`MoslayHomeFragment`) — التصميم المعتمد اللي
        // المستخدم بعته بنفسه، و`AstrolabePrayerPanel` فضلت للـdeep link `prayer` بس.
        // التست كان بيثبّت القرار القديم (١٣ ديسمبر)، فبقى بيفشل على الصح.
        assertTrue(
            "الرئيسية لازم تكون دايرة الأبواب (كانت ${home?.javaClass?.simpleName})",
            home is com.daftari.app.ui.home.MoslayHomeFragment)
        val root = home!!.view!!
        val tiles = ArrayList<View>()
        collectClickables(root, tiles)
        // ٣٠ ديسمبر ٢٠٢٦ — **التست كان flaky، مش بيقيس حاجة غلط.** ساعات الهيدر بيتضاف
        // بعد `post` (تحميل بيانات) و`idle(20)` بيخلص قبلها ⇒ «لقينا ٠» على شاشة سليمة.
        // الحل انتظار محدود لحد ما الشجرة تستقر — **نفس الاشتراط زي ما هو**، مش تخفيف:
        // لو العناصر ما ظهرتش بعد ١٥ محاولة، التست بيفشل برضه.
        var tries = 0
        while (tiles.isEmpty() && tries < 15) {
            idle(10)
            tiles.clear()
            collectClickables(root, tiles)
            tries++
        }
        // ٣٠ ديسمبر ٢٠٢٦ — **العدّاد القديم (≥٤) كان بيعدّ بلاطات لوحة الأسترلاب**، ودي
        // اتشالت من الرئيسية. الرئيسية الجديدة (دايرة الأبواب) بتستقبل اللمس جوه الـView
        // نفسه (`DoorDialView.onTouchEvent`) فمش بتطلّع أزرار في الشجرة — اللي في الشجرة
        // ٣ عناصر تحكّم في الهيدر. فبدل ما ننزّل الرقم وخلاص، بنشترط حاجة أقوى مكانها:
        // **الدولاب نفسه موجود وأبعاده موجبة**، وبنلمس كل العناصر اللي في الشجرة.
        val dial = root.findViewWithTag<View>("door-dial")
        assertTrue("لازم دايرة الأبواب تتركّب في الرئيسية (tag=door-dial)", dial != null)
        assertTrue("لازم الدولاب ياخد مساحة (w=${dial?.width} h=${dial?.height})",
            (dial?.width ?: 0) > 0 && (dial?.height ?: 0) > 0)
        assertTrue("لازم نلاقي عناصر قابلة للضغط في الرئيسية (لقينا ${tiles.size})", tiles.size >= 1)

        val failures = ArrayList<String>()
        var idx = 0
        for (t in tiles) {
            idx++
            val label = t.contentDescription?.toString()?.takeIf { it.isNotBlank() } ?: ("#" + idx)
            try {
                t.performClick()
                idle(10)
                val opened = a.supportFragmentManager.findFragmentById(R.id.container)
                assertTrue("العنصر $label مفتحش شاشة", opened != null)
                a.openDayTab(); idle(8)
            } catch (e: Throwable) {
                failures.add("$label: " + (e.message ?: e.javaClass.simpleName))
            }
        }
        assertEquals("عناصر وقعت: $failures", 0, failures.size)
    }

    /** شاشة النجاة: لو اللوحة وقعت، `goHomeSafely()` لازم تفتح `MoslayHomeFragment` مش شاشة بيضا. */
    @Test fun safeHomeOpensWhenPanelFails() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        idle(20)
        a.goHomeSafely()
        idle(12)
        val f = a.supportFragmentManager.findFragmentById(R.id.container)
        assertTrue("شاشة النجاة لازم تكون MoslayHomeFragment (كانت ${f?.javaClass?.simpleName})",
            f is MoslayHomeFragment)
        assertNotNull("شاشة النجاة بلا واجهة", f!!.view)
    }

    @Test fun everyTabOpensWithoutCrash() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        idle(20)
        val bar = a.findViewById<LinearLayout>(R.id.mh_tabbar)
        assertTrue("شريط التنقل لازم يكون موجود", bar != null)
        assertEquals("خمس تابات", 5, bar.childCount)
        val failures = ArrayList<String>()
        for (i in 0 until bar.childCount) {
            try {
                bar.getChildAt(i).performClick()
                idle(10)
                assertTrue("التاب $i مفتحش شاشة", a.supportFragmentManager.findFragmentById(R.id.container) != null)
            } catch (e: Throwable) {
                failures.add("tab$i: " + (e.message ?: e.javaClass.simpleName))
            }
        }
        assertEquals("تابات وقعت: $failures", 0, failures.size)
    }

    @Test fun khatmaAyahAdvancesAndIsRemembered() {
        val p = Prefs(app)
        p.khatmaOn = true
        Khatma.ensure(app)
        val before = p.khatmaSura to p.khatmaAyah
        val shown1 = Khatma.onUnlock(app, advance = true)
        val after1 = p.khatmaSura to p.khatmaAyah
        assertTrue("الآية لازم تتقدم بعد الفتح", after1 != before)
        // المحفوظ يفضل بعد إعادة القراءة — نقارن فورًا قبل أي تقدّم تاني
        shadowOf(android.os.Looper.getMainLooper()).idle()
        val p2 = Prefs(app)
        assertEquals("الموضع محفوظ — المخزَّن: " + after1 + " والمقروء: " + (p2.khatmaSura to p2.khatmaAyah),
            after1, p2.khatmaSura to p2.khatmaAyah)
        val shown2 = Khatma.onUnlock(app, advance = true)
        assertTrue("الآية التانية لازم تختلف عن الأولى", shown2 != shown1)
        // وتقدر تلف المصحف كله من غير ما تقع
        repeat(5) { Khatma.onUnlock(app, advance = true) }
        assertTrue("الختمة عندها عدد آيات معروف", Khatma.TOTAL > 6000)
    }

    @Test fun lastScreenIsRemembered() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        idle(20)
        a.openUnit(com.daftari.app.ui.misc.SabhaFragment())
        idle(10)
        val back = NavMemo.restore(app)
        assertTrue("آخر شاشة لازم تكون محفوظة", back != null)
        assertTrue("الرجوع يفتح السبحة", back is com.daftari.app.ui.misc.SabhaFragment)
    }
}
