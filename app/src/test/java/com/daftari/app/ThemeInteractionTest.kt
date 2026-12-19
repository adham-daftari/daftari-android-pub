package com.daftari.app

import android.app.AlertDialog
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog
import com.daftari.app.data.Prefs
import com.daftari.app.ui.design.Packs
import com.daftari.app.ui.design.ThemeStore

/**
 * اختبار تفاعل حقيقي للسمات: بنضغط على صف الثيم، وبنختار «ذهبي مكة» من الورقة،
 * وبعدين بنتحقق إن (١) الاختيار اتحفظ، (٢) الألوان اللي بترجع من الموارد اتغيرت فعلًا،
 * (٣) سمة تانية بترجع ألوانًا مختلفة. ده الفرق بين «الشاشة اتعرضت» و«الحالة اتغيرت».
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class ThemeInteractionTest {

    private fun idle() = repeat(20) { shadowOf(android.os.Looper.getMainLooper()).idle() }

    private fun newActivity(): MainActivity {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        ThemeStore(a).tourSeen = true
        Prefs(a).welcomed = true
        idle()
        return a
    }

    private fun clickableWithText(root: View, prefix: String): View? {
        if (root is TextView && root.text?.toString()?.startsWith(prefix) == true) {
            var v: View? = root
            while (v != null && !v.isClickable) v = v.parent as? View
            return v ?: root
        }
        if (root is ViewGroup) for (i in 0 until root.childCount) clickableWithText(root.getChildAt(i), prefix)?.let { return it }
        return null
    }

    private fun accent(a: MainActivity) = a.resources.getColor(R.color.accent, null)
    private fun page(a: MainActivity) = a.resources.getColor(R.color.cream, null)

    @Test fun choosingCityThemePersistsAndChangesRealColours() {
        val a = newActivity()
        val accentBefore = accent(a)
        val pageBefore = page(a)

        // اختيار الثيم انتقل من شاشة المزيد القديمة إلى الإعدادات ← المظهر ← «الثيم والألوان»
        // (فهرس «المزيد» الجديد ١٩ صف بقى فهرس وحدات، والثيم مكانه الإعدادات).
        val f = com.daftari.app.ui.misc.SettingsScreen()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, f).commitNow()
        idle()

        val row = clickableWithText(a.window.decorView, "الثيم والألوان")
        assertNotNull("صف «الثيم والألوان» مش موجود في الإعدادات", row)
        row!!.performClick()
        idle()

        val d = ShadowAlertDialog.getLatestAlertDialog() as? AlertDialog
        assertNotNull("ورقة اختيار السمات ما فتحتش بالضغط", d)
        Packs.load(a)
        val idx = Packs.themes.indexOfFirst { it.id == "makkah" }
        assertNotEquals("سمة «ذهبي مكة» مش في القائمة", -1, idx)
        d!!.listView.performItemClick(null, idx, d.listView.adapter.getItemId(idx))
        idle()

        assertEquals("الاختيار ما اتحفظش في التخزين", "makkah", ThemeStore(a).themeId)

        val a2 = newActivity()
        assertEquals("السمة ما فضلتش بعد إعادة البناء", "makkah", ThemeStore(a2).themeId)
        val accentAfter = accent(a2)
        val pageAfter = page(a2)
        assertNotEquals(
            "لون التمييز ما اتغيّرش بعد اختيار «ذهبي مكة»: ${Integer.toHexString(accentAfter)}",
            accentBefore, accentAfter
        )
        assertNotEquals(
            "خلفية الصفحة ما اتغيرتش بعد اختيار «ذهبي مكة»: ${Integer.toHexString(pageAfter)}",
            pageBefore, pageAfter
        )

        ThemeStore(a2).themeId = "istanbul"
        val a3 = newActivity()
        assertNotEquals(
            "«ذهبي مكة» و«فيروزي إسطنبول» بيرجعوا نفس اللون",
            accentAfter, accent(a3)
        )
    }

    @Test fun nightAndDayAreDifferentForTheSameTheme() {
        ThemeStore(org.robolectric.RuntimeEnvironment.getApplication()).themeId = "makkah"
        val day = newActivity()
        val dayPage = page(day)
        org.robolectric.RuntimeEnvironment.setQualifiers("+night")
        val night = newActivity()
        val nightPage = page(night)
        assertNotEquals(
            "الوضع الليلي ما غيّرش خلفية الصفحة لنفس السمة",
            dayPage, nightPage
        )
        val dl = androidx.core.graphics.ColorUtils.calculateLuminance(dayPage)
        val nl = androidx.core.graphics.ColorUtils.calculateLuminance(nightPage)
        assertTrue("خلفية الليل مش أغمق من النهار: $dl مقابل $nl", nl < dl)
    }
}
