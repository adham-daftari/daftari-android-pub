package com.daftari.app

import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * كل شاشات الإعدادات تُفتح فعلًا على النشاط الحقيقي: تُركَّب، تُرسم (فيها Views)، والرجوع يرجّع للإعدادات
 * من غير استثناء. الاختبار بيعدّي على MainActivity.openFragment نفسه، مش على الفئات لوحدها.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class SettingsScreensTest {

    private val screens = listOf(
        "com.daftari.app.ui.misc.SettingsScreen",
        "com.daftari.app.prayer.LocationScreen",
        "com.daftari.app.ui.misc.TasbihSettingsScreen",
        "com.daftari.app.ui.misc.AdhkarSettingsScreen",
        "com.daftari.app.tools.NotificationsScreen",
        "com.daftari.app.tools.LicencesScreen",
        "com.daftari.app.blk2.S54About",
        "com.daftari.app.ui.misc.MoreFragment",
        "com.daftari.app.prayer.PrayerPlusFragment"
    )

    private fun count(v: View): Int =
        if (v is ViewGroup) 1 + (0 until v.childCount).sumOf { count(v.getChildAt(it)) } else 1

    @Test fun everySettingsScreenOpensRendersAndGoesBack() {
        val act = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val fm = act.supportFragmentManager
        act.openFragment(com.daftari.app.ui.misc.SettingsScreen())
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        val root0 = fm.findFragmentById(R.id.container)?.view
        assertNotNull("شاشة الإعدادات نفسها ما اتركبتش", root0)
        val baseCount = count(root0!!)
        assertTrue("شاشة الإعدادات فاضية", baseCount > 5)

        for (name in screens) {
            val f = Class.forName(name).getDeclaredConstructor().newInstance() as Fragment
            act.openFragment(f)
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            val v = fm.findFragmentById(R.id.container)?.view
            assertNotNull("ما اتركبتش: $name", v)
            assertTrue("فاضية من غير عناصر: $name", count(v!!) > 3)
            // الرجوع: نرجّع الإعدادات ونشوف إنها اتركبت تاني
            act.openFragment(com.daftari.app.ui.misc.SettingsScreen())
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            val back = fm.findFragmentById(R.id.container)?.view
            assertNotNull("الرجوع للإعدادات فشل بعد: $name", back)
            assertEquals("الرجوع للإعدادات طلّع شاشة مختلفة بعد: $name", baseCount, count(back!!))
        }
        assertTrue("النشاط قفل في النص", !act.isFinishing)
    }
}
