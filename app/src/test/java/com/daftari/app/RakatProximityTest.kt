package com.daftari.app

import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.FragmentActivity
import com.daftari.app.data.Prefs
import com.daftari.app.tools.RakatScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * ITM-0137 — عدّاد الركعات بحساس القرب.
 *
 * الحساس كان موصول بالعدّاد بالفعل؛ الناقص كان إن الشاشة **بتقول** حالة الجهاز:
 * جهاز بلا حساس كان بياخد توست بيطير، وبعدها الشاشة ساكتة كأن كل حاجة تمام.
 * الاختبار بيثبت إن السطر بيظهر، وإن الإعداد بيفضل محفوظ.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class RakatProximityTest {

    private fun texts(v: View?, out: MutableList<String> = mutableListOf()): List<String> {
        if (v is TextView) out.add(v.text?.toString() ?: "")
        if (v is ViewGroup) for (i in 0 until v.childCount) texts(v.getChildAt(i), out)
        return out
    }

    @Test
    fun aDeviceWithoutAProximitySensorSaysSoOnTheScreen() {
        val activity = Robolectric.buildActivity(FragmentActivity::class.java).setup().get()
        val f = RakatScreen()
        activity.supportFragmentManager.beginTransaction().add(android.R.id.content, f).commitNow()
        val all = texts(f.view)
        assertTrue("لازم سطر يوضّح إن الجهاز بلا حساس: $all", all.any { it.contains("بلا حساس قرب") })
        assertTrue("والعدّ باللمس لازم يفضل مذكور", all.any { it.contains("باللمس") })
    }

    @Test
    fun theProximityPreferenceIsRemembered() {
        val ctx = RuntimeEnvironment.getApplication()
        val p = Prefs(ctx)
        p.rakatProximity = true
        assertEquals(true, Prefs(ctx).rakatProximity)
        p.rakatProximity = false
        assertEquals(false, Prefs(ctx).rakatProximity)
    }
}
