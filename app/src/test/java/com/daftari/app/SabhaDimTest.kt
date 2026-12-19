package com.daftari.app

import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.fragment.app.FragmentActivity
import com.daftari.app.ui.misc.BeadRingView
import com.daftari.app.ui.misc.SabhaFragment
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

/**
 * DHIKR-12 — «الشاشة المعتمدة» في السبحة.
 *
 * القرار: التعتيم جزء من الفكرة مش إعداد. بيعمّق والشاشة مفتوحة، بيرجع أول ما تسيبها،
 * وأي لمسة ترجّع النور وبعد ٤ ثواني يخفت تاني. الاختبار بيقيس التلاتة على
 * window.attributes.screenBrightness نفسه، مش على متغير جوّه الشاشة.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class SabhaDimTest {

    private fun findRing(v: View?): BeadRingView? {
        if (v == null) return null
        if (v is BeadRingView) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) findRing(v.getChildAt(i))?.let { return it }
        return null
    }

    private fun brightness(a: FragmentActivity): Float = a.window.attributes.screenBrightness

    @Test
    fun screenDimsWhileTheSabhaIsOpen() {
        val controller = Robolectric.buildActivity(FragmentActivity::class.java).setup()
        val a = controller.get()
        a.supportFragmentManager.beginTransaction().add(android.R.id.content, SabhaFragment()).commitNow()
        assertEquals(0.12f, brightness(a), 0.001f)
    }

    @Test
    fun aTouchLightsItUpAndThenItDimsAgain() {
        val controller = Robolectric.buildActivity(FragmentActivity::class.java).setup()
        val a = controller.get()
        val f = SabhaFragment()
        a.supportFragmentManager.beginTransaction().add(android.R.id.content, f).commitNow()
        val ring = findRing(f.view) ?: throw IllegalStateException("BeadRingView not found")
        ring.performClick()
        assertEquals("اللمسة ترجّع النور", WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE, brightness(a), 0.001f)
        shadowOf(android.os.Looper.getMainLooper()).idleFor(4, TimeUnit.SECONDS)
        assertEquals("وبعد ٤ ثواني يخفت تاني", 0.12f, brightness(a), 0.001f)
    }

    @Test
    fun leavingTheScreenRestoresTheOriginalBrightness() {
        val controller = Robolectric.buildActivity(FragmentActivity::class.java).setup()
        val a = controller.get()
        a.supportFragmentManager.beginTransaction().add(android.R.id.content, SabhaFragment()).commitNow()
        assertEquals(0.12f, brightness(a), 0.001f)
        controller.pause()
        assertEquals("أول ما تسيب الشاشة الإضاءة ترجع زي ما كانت", WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE, brightness(a), 0.001f)
    }
}
