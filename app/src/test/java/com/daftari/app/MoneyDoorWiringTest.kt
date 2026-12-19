package com.daftari.app

import androidx.fragment.app.Fragment
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import com.daftari.app.ui.doors.Placement
import com.daftari.app.ui.doors.Routes
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * باب المال (MONEY-04…30): الوصل مش «سطر import» — التست ده بيثبت إن فيه طريق
 * من جدول المسارات للكلاس، وإن الكلاس نفسه بيتفتح كـFragment، وإن الشاشة لها
 * مدخل في خريطة التموضع تحت باب `money` (اللي المستخدم بيشوفه).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class MoneyDoorWiringTest {

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    private val ids = listOf(
        "Money04", "Money09", "Money13", "Money14", "Money15", "Money16", "Money17", "Money18",
        "Money21", "Money22", "Money23", "Money26", "Money27", "Money28", "Money29", "Money30"
    )

    @Test
    fun everyMoneyScreenOpensFromRoutes() {
        for (id in ids) {
            val f: Fragment? = Routes.open(id)
            assertNotNull("Routes.open(\"$id\") رجّع null — الشاشة مش موصولة", f)
            assertTrue("Routes.open(\"$id\") رجّع ${f!!::class.java.name} مش الكلاس المتوقع",
                f::class.java.name == "com.daftari.app.build.money.$id")
        }
    }

    @Test
    fun everyMoneyScreenHasARealArabicLabel() {
        for (id in ids) {
            val label = Routes.label(id)
            assertTrue("مفيش اسم عربي لـ$id (رجع الـid نفسه)", label != id && label.isNotBlank())
        }
    }

    @Test
    fun everyMoneyScreenIsPlacedInTheMoneyDoor() {
        val placed = Placement.items(ctx).filter { it.door == "money" }.map { it.id }.toSet()
        val missing = ids.filter { it !in placed }
        assertTrue("شاشات مش موجودة في design/placement.json تحت باب money: $missing", missing.isEmpty())
    }
}
