package com.daftari.app

import android.view.View
import android.view.ViewGroup
import android.widget.ScrollView
import androidx.fragment.app.Fragment
import com.daftari.app.ui.design.ScrollKeeper
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * قاعدة حفظ الموضع (v8): الخروج من شاشة والرجوع لها يرجّعك لنفس النقطة.
 * بتتفحص على القوائم الطويلة: أدواتي، المكتبة (٢٧ مسارًا)، أقسام الأذكار، فهرس المصحف، الأبواب.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class ScrollKeeperTest {

    private fun findScroll(v: View): View? {
        if (v is ScrollView || v is androidx.core.widget.NestedScrollView || v is androidx.recyclerview.widget.RecyclerView) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) findScroll(v.getChildAt(i))?.let { return it }
        return null
    }

    private fun posOf(v: View?): Int = when (v) {
        null -> -1
        is ScrollView -> v.scrollY
        is androidx.core.widget.NestedScrollView -> v.scrollY
        is androidx.recyclerview.widget.RecyclerView -> (v.layoutManager as? androidx.recyclerview.widget.LinearLayoutManager)?.findFirstVisibleItemPosition() ?: -1
        else -> -1
    }

    private fun roundTrip(name: String, make: () -> Fragment) {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        fun show(f: Fragment) {
            a.supportFragmentManager.beginTransaction().replace(R.id.container, f).commitNow()
            repeat(6) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        }
        val first = make()
        show(first)
        val sv = findScroll(a.window.decorView)
        assertTrue("$name: مفيش تمرير في الشاشة", sv != null)
        val target: Int = when (sv!!) {
            is androidx.recyclerview.widget.RecyclerView -> {
                val rv = sv as androidx.recyclerview.widget.RecyclerView
                val lm = rv.layoutManager as? androidx.recyclerview.widget.LinearLayoutManager
                val n = lm?.itemCount ?: 0
                val t = if (n > 6) 4 else 0
                lm?.scrollToPositionWithOffset(t, 0); t
            }
            else -> {
                val max = ((sv as ViewGroup).getChildAt(0)?.height ?: 0) - sv.height
                val t = if (max > 200) minOf(700, max - 10) else 0
                when (sv) {
                    is ScrollView -> sv.scrollTo(0, t)
                    is androidx.core.widget.NestedScrollView -> sv.scrollTo(0, t)
                }
                t
            }
        }
        shadowOf(android.os.Looper.getMainLooper()).idle()
        ScrollKeeper.save(first)

        // نخرج لشاشة تانية ونرجع بشاشة جديدة من نفس النوع (زي الرجوع من تفصيل)
        show(com.daftari.app.ui.home.HomeFragment())
        val again = make()
        show(again)
        ScrollKeeper.bind(again)
        repeat(6) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        val sv2 = findScroll(a.window.decorView)
        val got = posOf(sv2)
        assertTrue("$name: الموضع رجع $got بدل $target", kotlin.math.abs(got - target) <= 24)
    }

    @Test fun toolsList() = roundTrip("أدواتي") { com.daftari.app.tools.ToolsHub() }
    @Test fun libraryList() = roundTrip("المكتبة") { com.daftari.app.library.LibScreenFragment.make("wb_list") }
    @Test fun adhkarSections() = roundTrip("الأذكار") { com.daftari.app.ui.adhkar.AdhkarFragment() }
    @Test fun mushafIndex() = roundTrip("فهرس المصحف") { com.daftari.app.quran.QuranFragment() }
    @Test fun doorsGrid() = roundTrip("الأبواب") { com.daftari.app.ui.doors.DoorsGridFragment() }
    @Test fun knowledgeDoor() = roundTrip("باب العلم") { com.daftari.app.ui.doors.DoorFragment.of("knowledge") }
}
