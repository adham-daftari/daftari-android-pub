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
 * KNOW-28: مكتبة الخطب والمواعظ — الكلاس كان مكتوب وصفر إشارة ليه.
 * التست بيثبت إن فيه طريق من جدول المسارات ليه، وإنه متسجّل في باب المعرفة،
 * وإن الشاشة بتتفتح كـFragment — مش إن الكلاس موجود.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class KhutabWiringTest {

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    @Test
    fun khutabOpensFromRoutes() {
        val f: Fragment? = Routes.open("K28Khutab")
        assertNotNull("Routes.open(\"K28Khutab\") رجّع null — الشاشة مش موصولة", f)
        assertEquals("com.daftari.app.blk2.know.K28Khutab", f!!::class.java.name)
    }

    @Test
    fun khutabHasArabicLabelAndIsPlacedInKnowledgeDoor() {
        assertTrue("مفيش اسم عربي", Routes.label("K28Khutab") != "K28Khutab")
        val placed = Placement.items(ctx).filter { it.door == "knowledge" }.map { it.id }
        assertTrue("مش متسجّلة في خريطة التموضع تحت باب knowledge: $placed", "K28Khutab" in placed)
    }
}
