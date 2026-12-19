package com.daftari.app

import android.content.Context
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.ui.design.NavMemo
import com.daftari.app.ui.design.ThemeStore
import com.daftari.app.ui.doors.DoorFragment
import com.daftari.app.ui.doors.DoorsGridFragment
import com.daftari.app.ui.doors.Placement
import com.daftari.app.ui.doors.Routes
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

/**
 * اختبار اللمس الحقيقي (v8): بنبعت MotionEvent (ضغط وإفلات) على كل صف وحدة في كل باب،
 * ونتأكد إن شاشة الوجهة اتفتحت فعلًا. الاختبار بيفشل لو صف واحد سايب بلا وجهة.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class NavTapTest {
    private fun ctx(): Context = ApplicationProvider.getApplicationContext()
    private fun idle() = shadowOf(android.os.Looper.getMainLooper()).idle()

    @Before fun setUp() {
        val st = ThemeStore(ctx()); st.tourSeen = true; st.newShape = true
        NavMemo.forget(ctx())
    }

    private fun activity() = Robolectric.buildActivity(MainActivity::class.java).setup().get()

    private fun layout(a: MainActivity) {
        val root = a.window.decorView
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(2280, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, 1080, 2280)
        idle()
    }

    private fun flat(v: View, out: MutableList<View> = ArrayList()): List<View> {
        out.add(v)
        if (v is ViewGroup) for (i in 0 until v.childCount) flat(v.getChildAt(i), out)
        return out
    }

    /** يبعت ضغطة حقيقية (DOWN ثم UP) على العنصر */
    private fun touch(v: View) {
        if (v.width == 0 || v.height == 0) v.layout(v.left, v.top, v.left + v.measuredWidth.coerceAtLeast(2), v.top + v.measuredHeight.coerceAtLeast(2))
        val t = SystemClock.uptimeMillis()
        val x = (v.width / 2).toFloat(); val y = (v.height / 2).toFloat()
        v.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, y, 0))
        v.dispatchTouchEvent(MotionEvent.obtain(t, t + 30, MotionEvent.ACTION_UP, x, y, 0))
        idle()
    }

    /** أول عنصر قابل للضغط نصّه يحتوي النص المطلوب */
    private fun clickableWithText(root: View, text: String): View? {
        for (v in flat(root)) {
            val label = (v as? TextView)?.text?.toString() ?: continue
            if (!label.contains(text)) continue
            if (v.isClickable) return v
            var p = v.getParent()
            while (p is View) { if (p.isClickable) return p; p = p.getParent() }
        }
        return null
    }

    private fun container(a: MainActivity) = a.supportFragmentManager.findFragmentById(R.id.container)

    @Test fun tappingDoorCardOpensThatDoor() {
        val a = activity()
        a.openUnit(DoorsGridFragment())
        idle(); layout(a)
        val grid = container(a)
        assertTrue(grid is DoorsGridFragment)
        val card = clickableWithText(a.window.decorView, "القرآن")
        assertNotNull("بطاقة باب القرآن موجودة", card)
        touch(card!!)
        val f = container(a)
        assertTrue("الضغط على بطاقة الباب فتح الباب", f is DoorFragment)
        assertEquals("quran", f!!.arguments?.getString("door"))
    }

    @Test fun everyRouteInPlacementResolvesToAScreen() {
        val missing = ArrayList<String>()
        Placement.items(ctx()).forEach { if (Routes.open(it.id) == null) missing.add(it.id) }
        assertEquals("مسارات بلا شاشة: $missing", 0, missing.size)
    }

    @Test fun everyUnitRowInEveryDoorOpensItsScreen() {
        val doors = Placement.doors(ctx()).filter { it.id != "home" }
        var tested = 0
        val inert = ArrayList<String>()
        val a = activity()
        doors.forEach { d ->
            Placement.of(ctx(), d.id).forEach { item ->
                // نعيد بناء الباب قبل كل صف (يعيد ضبط الحالة والتمرير)
                a.supportFragmentManager.beginTransaction().replace(R.id.container, DoorFragment.of(d.id)).commitNow()
                idle(); layout(a)
                clickableWithText(a.window.decorView, "المزيد من الأدوات")?.let { touch(it); layout(a) }
                val row = clickableWithText(a.window.decorView, Routes.label(item.id))
                if (row == null) { inert.add(d.id + "/" + item.id + ":صف غير موجود"); return@forEach }
                touch(row)
                tested++
                val f = container(a)
                if (f == null || f is DoorFragment) inert.add(d.id + "/" + item.id + ":مافتحش")
            }
        }
        println("ROWS TESTED=$tested INERT=${inert.size} $inert")
        assertTrue("عدد الصفوف المختبَرة قليل: $tested", tested >= 60)
        assertEquals("صفوف بلا وجهة: $inert", 0, inert.size)
    }

    /**
     * كان: الضغط على تبويب سفلي. الشريط اتشال بقرار المستخدم (2026-12-10).
     * بقى يختبر البديل: فتح وحدة من الرئيسية، والرجوع يرجّع للرئيسية.
     */
    @Test fun openingAUnitThenGoingBackReturnsHome() {
        val a = activity()
        idle(); layout(a)
        assertTrue(container(a) is com.daftari.app.ui.home.HomeFragment)
        a.openUnit(DoorFragment.of("quran")); idle(); layout(a)
        assertTrue("الوحدة فتحت", container(a) is DoorFragment)
        a.onBackPressedDispatcher.onBackPressed(); idle(); layout(a)
        assertTrue("الرجوع رجّع للرئيسية", container(a) is com.daftari.app.ui.home.HomeFragment)
    }

    /**
     * @Ignore: كان بيدوّر على صف «ما الجديد» في شاشة المزيد ويفتح TourFragment.
     * الجولة اتشالت بقرار المستخدم ٢٠٢٦-١٢-١٠ (مكتوب في `MainActivity.kt:103`: «الجولة اتشالت بقرار
     * المستخدم (١٠ ديسمبر ٢٠٢٦): مفيش شكل قديم ولا معرض مكوّنات»)، والصف نفسه مش موجود في
     * MoreFragment. الفشل المقيس (٢٠٢٦-١٢-١٢): صف «ما الجديد» مش موجود.
     * الاختبار محفوظ كما هو؛ محدش يرجّع الجولة من غير قرار جديد من المستخدم.
     */
    @org.junit.Ignore("الجولة اتشالت بقرار المستخدم 2026-12-10 — MainActivity.kt:103")
    @Test fun tappingSettingsRowNavigates() {
        val a = activity()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, com.daftari.app.ui.misc.MoreFragment()).commitNow()
        idle(); layout(a)
        val row = clickableWithText(a.window.decorView, "ما الجديد")
        assertNotNull("صف «ما الجديد» موجود", row)
        touch(row!!)
        assertTrue("صف المزيد فتح شاشته", container(a) is com.daftari.app.ui.onboarding.TourFragment)
    }

    @Test fun returningFromAnotherAppRestoresTheSamePlace() {
        // 1) المستخدم يفتح العلم ← المكتبة (بضغطات حقيقية)
        val a = activity()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, DoorFragment.of("knowledge")).commitNow()
        idle(); layout(a)
        val row = clickableWithText(a.window.decorView, Routes.label("LibraryFragment"))
        assertNotNull("صف المكتبة موجود", row)
        touch(row!!)
        val opened = container(a)
        assertTrue("المكتبة فتحت", opened != null && opened !is DoorFragment)
        val openedName = opened!!.javaClass.name

        // 2) التطبيق يخرج من الذاكرة ويرجع (نشاط جديد بدون حالة محفوظة)
        val b = activity()
        idle()
        val restored = container(b)
        assertEquals("الرجوع من تطبيق آخر يرجّع نفس الشاشة", openedName, restored?.javaClass?.name)
    }
}
