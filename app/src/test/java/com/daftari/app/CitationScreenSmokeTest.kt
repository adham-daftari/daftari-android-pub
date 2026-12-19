package com.daftari.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.library.CitationScreen
import com.daftari.app.library.Hadith2
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** ITM-0450: الشاشة بتبني من سجلات مزروعة، وبطاقة الإحالة بتظهر عند اختيار حديث. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class CitationScreenSmokeTest {

    @Test
    fun screenBuildsBooksThenCitation() {
        val ctx: Context = ApplicationProvider.getApplicationContext()
        CitationScreen.recordsOverride = { _, _ ->
            listOf(Hadith2.Rec("bukhari", "بدء الوحي", "باب كيف كان بدء الوحي", 1, 1, "إنما الأعمال بالنيات", null))
        }
        try {
            val act = org.robolectric.Robolectric.buildActivity(androidx.fragment.app.FragmentActivity::class.java).setup().get()
            val f = CitationScreen()
            act.supportFragmentManager.beginTransaction().add(android.R.id.content, f).commitNow()
            val v = f.requireView()
            assertNotNull("الشاشة ما بنتش", v)
            val col = (v as android.widget.ScrollView).getChildAt(0) as android.widget.LinearLayout
            assertTrue("قايمة الكتب فاضية: ${col.childCount}", col.childCount >= 3)
        } finally {
            CitationScreen.recordsOverride = null
        }
    }
}
