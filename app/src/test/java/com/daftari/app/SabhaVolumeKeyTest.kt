package com.daftari.app

import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.FragmentActivity
import com.daftari.app.data.Prefs
import com.daftari.app.ui.misc.BeadRingView
import com.daftari.app.ui.misc.SabhaFragment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * DHIKR-12 — أزرار الصوت بتسبّح في شاشة السبحة.
 *
 * البند في خريطة التغطية بيقول إن السبحة الخفية «بأزرار الصوت» ناقصة. الاختبار ده
 * بيثبت السلوك نفسه: ضغطة صوت واحدة = تسبيحة واحدة في العدّاد المحفوظ، والصوت
 * مايتغيّرش (المفتاح بيتاكل). وبيتأكد إن باقي المفاتيح ما بتزوّدش العدّاد.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class SabhaVolumeKeyTest {

    private fun findRing(v: View?): BeadRingView? {
        if (v == null) return null
        if (v is BeadRingView) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) findRing(v.getChildAt(i))?.let { return it }
        return null
    }

    private fun open(): Triple<FragmentActivity, SabhaFragment, BeadRingView> {
        val activity = Robolectric.buildActivity(FragmentActivity::class.java).setup().get()
        val f = SabhaFragment()
        activity.supportFragmentManager.beginTransaction().add(android.R.id.content, f).commitNow()
        val ring = findRing(f.view) ?: throw IllegalStateException("BeadRingView not found")
        ring.requestFocus()
        return Triple(activity, f, ring)
    }

    @Test
    fun volumeUpCountsOneTasbiha() {
        val (activity, _, ring) = open()
        val before = Prefs(activity).sabhaCount
        ring.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_VOLUME_UP))
        ring.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_VOLUME_UP))
        assertEquals(before + 1, Prefs(activity).sabhaCount)
    }

    @Test
    fun volumeDownAlsoCounts() {
        val (activity, _, ring) = open()
        val before = Prefs(activity).sabhaCount
        ring.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_VOLUME_DOWN))
        assertEquals(before + 1, Prefs(activity).sabhaCount)
    }

    @Test
    fun otherKeysDoNotCount() {
        val (activity, _, ring) = open()
        val before = Prefs(activity).sabhaCount
        ring.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK))
        ring.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_A))
        assertEquals(before, Prefs(activity).sabhaCount)
    }

    @Test
    fun keyIsConsumedSoVolumeDoesNotChange() {
        val (_, _, ring) = open()
        val consumed = ring.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_VOLUME_UP))
        assertEquals(true, consumed)
        assertNotNull(ring)
    }
}
