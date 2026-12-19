package com.daftari.app

import android.view.View
import android.widget.LinearLayout
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.ui.design.UnitGrid
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * شكل الشبكة: 16 وحدة على 3 أعمدة = 5 صفوف كاملة ووحدة واحدة في الآخر.
 * القاعدة: الوحدة اليتيمة تتفرش بعرض الصف كله، مفيش خانتين فاضيين جنبها.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "ar-w360dp-h760dp-xxhdpi")
class UnitGridShapeTest {
    private val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun units(n: Int) = (1..n).map { UnitGrid.Unit("وحدة $it", "library") { androidx.fragment.app.Fragment() } }

    @Test fun sixteenUnitsGiveFiveFullRowsPlusOneWideCard() {
        val grid = UnitGrid.build(ctx, units(16), 3) { } as LinearLayout
        assertEquals("5 صفوف + كارت عريض", 6, grid.childCount)
        for (i in 0 until 5) assertEquals("الصف $i فيه 3 خانات", 3, (grid.getChildAt(i) as LinearLayout).childCount)
        val last = grid.getChildAt(5)
        assertEquals("الكارت اليتيم بعرض الصف كله", LinearLayout.LayoutParams.MATCH_PARENT, last.layoutParams.width)
        assertTrue("الكارت اليتيم قابل للضغط", last.isClickable)
        assertEquals("الكارت العريض فيه أيقونة واسم", 2, (last as LinearLayout).childCount)
    }

    @Test fun fifteenUnitsHaveNoOrphanRow() {
        val grid = UnitGrid.build(ctx, units(15), 3) { } as LinearLayout
        assertEquals("5 صفوف بس", 5, grid.childCount)
    }

    @Test fun seventeenUnitsKeepThreeColumnsAndOneWide() {
        val grid = UnitGrid.build(ctx, units(17), 3) { } as LinearLayout
        assertEquals("5 صفوف كاملة + صف فيه 2 (مفيش كارت عريض لأن الباقي 2)", 6, grid.childCount)
        assertEquals("الصف الأخير فيه وحدتين + خانة فاضية تحفظ الشبكة", 3, (grid.getChildAt(5) as LinearLayout).childCount)
    }

    @Test fun wideCardIsClickableAndOpens() {
        var opened = false
        val grid = UnitGrid.build(ctx, units(16), 3) { opened = true } as LinearLayout
        val card = grid.getChildAt(5)
        assertTrue("الكارت العريض قابل للضغط", card.isClickable)
        card.performClick()
        assertTrue("الضغط فتح الوحدة", opened)
    }
}
