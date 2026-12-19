package com.daftari.app.mushaf

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.mushaf.core.MushafPosition
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** ITM-0488: موضع المصحف بيرجع بعد إعادة الفتح. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class MushafPositionTest {

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    @Test
    fun firstRunStartsAtFirstPage() {
        assertEquals(1, MushafPosition.restore(ctx, 604))
    }

    @Test
    fun savedPageComesBack() {
        MushafPosition.save(ctx, 42)
        assertEquals(42, MushafPosition.restore(ctx, 604))
    }

    @Test
    fun savedPageIsClampedToThePack() {
        MushafPosition.save(ctx, 999)
        assertEquals(604, MushafPosition.restore(ctx, 604))
    }

    @Test
    fun zeroAndNegativePagesAreNotSaved() {
        MushafPosition.save(ctx, 7)
        MushafPosition.save(ctx, 0)
        MushafPosition.save(ctx, -3)
        assertEquals(7, MushafPosition.restore(ctx, 604))
    }
}
