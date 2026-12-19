package com.daftari.app

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.ui.day.DayFragment
import com.daftari.app.ui.design.GalleryScreen
import com.daftari.app.ui.design.NavMemo
import com.daftari.app.ui.design.ThemeStore
import com.daftari.app.ui.home.HomeFragment
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * P0 (جهاز المستخدم): التطبيق كان بيفتح على «معرض المكوّنات» ومش بيرجع للرئيسية.
 * السبب: NavMemo كان بيرجّع آخر شاشة بلا ما يحط الرئيسية تحتها، فزرار الرجوع كان بيقفل التطبيق.
 * الاختبار ده بيفتح التطبيق من الأيقونة (ACTION_MAIN + CATEGORY_LAUNCHER) زي ما النظام بيعمله، مش بـam start مباشر.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class LauncherStartTest {
    private fun ctx(): Context = ApplicationProvider.getApplicationContext()
    private fun idle() = shadowOf(android.os.Looper.getMainLooper()).idle()

    @Before fun setUp() {
        val st = ThemeStore(ctx()); st.tourSeen = true; st.newShape = true
        NavMemo.forget(ctx())
    }

    private fun launchFromIcon(): MainActivity {
        val i = Intent(ctx(), MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            addCategory(Intent.CATEGORY_LAUNCHER)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        return Robolectric.buildActivity(MainActivity::class.java, i).setup().get()
    }

    private fun container(a: MainActivity) = a.supportFragmentManager.findFragmentById(R.id.container)

    @Test fun coldStartWithNoMemoLandsOnHome() {
        val a = launchFromIcon(); idle()
        assertTrue("الإقلاع العادي بيفتح الرئيسية", container(a) is HomeFragment)
    }

    @Test fun staleGalleryMemoNoLongerTrapsTheUser() {
        NavMemo.remember(ctx(), GalleryScreen())
        val a = launchFromIcon(); idle()
        assertFalse("مش بيفتح على معرض المكوّنات", container(a) is GalleryScreen)
        assertTrue("بيفتح على الرئيسية", container(a) is HomeFragment)
    }

    @Test fun restoredScreenSitsOnTopOfHomeAndBackReturnsHome() {
        NavMemo.remember(ctx(), DayFragment())
        val a = launchFromIcon(); idle()
        assertTrue("آخر شاشة رجعت", container(a) is DayFragment)
        a.onBackPressedDispatcher.onBackPressed(); idle()
        assertTrue("الرجوع بيرجع للرئيسية", container(a) is HomeFragment)
    }
}
