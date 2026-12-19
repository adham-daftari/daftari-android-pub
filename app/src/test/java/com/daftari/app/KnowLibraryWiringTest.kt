package com.daftari.app

import android.content.Context
import androidx.fragment.app.Fragment
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.ui.doors.Placement
import com.daftari.app.ui.doors.Routes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * شاشات مكتبة blk2/know: كانت مكتوبة و**صفر إشارة** ليها في الشجرة.
 * التست بيثبت التلاتة مع بعض: اسم عربي · فرع في Routes.open · إدخال في باب knowledge.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class KnowLibraryWiringTest {

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    private val ids = listOf(
        "K12AgeFit", "K17Fatwa", "K20Seerah", "K22Companions",
        "K26Research", "K29Articles", "K32References", "K34History", "K35Culture",
        "K41Epub", "K46Progress", "K50Scholars", "K28Khutab"
    )

    @Test
    fun everyKnowLibraryScreenOpensFromRoutes() {
        for (id in ids) {
            val f: Fragment? = Routes.open(id)
            assertNotNull("Routes.open(\"$id\") رجّع null", f)
            assertEquals("com.daftari.app.blk2.know.$id", f!!::class.java.name)
        }
    }

    @Test
    fun everyKnowLibraryScreenHasLabelAndPlacement() {
        val placed = Placement.items(ctx).filter { it.door == "knowledge" }.map { it.id }.toSet()
        for (id in ids) {
            assertTrue("مفيش اسم عربي لـ$id", Routes.label(id) != id && Routes.label(id).isNotBlank())
            assertTrue("$id مش في خريطة التموضع تحت knowledge", id in placed)
        }
    }
}
