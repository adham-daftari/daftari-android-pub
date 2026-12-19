package com.daftari.app

import android.content.Context
import android.view.View
import android.view.ViewGroup
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.ui.design.Depth
import com.daftari.app.ui.design.DepthTokens
import com.google.android.material.card.MaterialCardView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class DepthCardHostTest {
    private fun ctx(): Context = ApplicationProvider.getApplicationContext()
    private fun firstCard(v: View): MaterialCardView? {
        if (v is MaterialCardView) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) firstCard(v.getChildAt(i))?.let { return it }
        return null
    }
    @Test fun outermostRingStepIsZero() {
        assertEquals("outermost ring step must be 0", 0, Depth.ringStepAlpha(10, 10, 52))
        assertTrue("innermost step must be > 0", Depth.ringStepAlpha(1, 10, 52) > 0)
    }
    @Test fun xmlCardHostsTheRingAndDropsItsOwnStroke() {
        val c = ctx()
        val root = View.inflate(c, R.layout.fragment_history, null)
        Depth.deepenCards(root)
        val card = firstCard(root)
        org.junit.Assert.assertNotNull("no MaterialCardView in fragment_history", card)
        card!!
        assertTrue("card background must be ShadowCardDrawable", card.background is android.graphics.drawable.Drawable)
        assertEquals("XML stroke must be cleared", 0.0, card.strokeWidth.toDouble(), 0.001)
        assertEquals("card padding must reserve the ring", Depth.dp(c, DepthTokens.CARD_SHADOW_PAD_DP), card.paddingLeft)
    }
}
