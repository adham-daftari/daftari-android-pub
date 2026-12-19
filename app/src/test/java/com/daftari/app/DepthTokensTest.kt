package com.daftari.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.ui.design.Depth
import com.daftari.app.ui.design.DepthTokens
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * فحص التطابق بين أرقام الطبقة في الكوتلن والنسخة الـXML.
 *
 * السبب: `DepthTokens` (كوتلن) و`design_tokens.xml` نفس القيم مكتوبة مرتين، والشاشات
 * المبنية بالكود بتقرا من الأولى والشاشات المبنية بـXML من التانية. من غير الفحص ده،
 * أي تبديل في واحدة بيسيب التانية قديمة — وبعدها شاشتين من نفس التطبيق بيبقى لهم
 * إطارين بسماكتين مختلفتين ومحدش يعرف ليه.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class DepthTokensTest {

    private fun ctx(): Context = ApplicationProvider.getApplicationContext()

    @Test fun colorsMatchTheXmlTwins() {
        val c = ctx()
        assertEquals("c_card_top", Depth.CARD_TOP, c.getColor(R.color.c_card_top))
        assertEquals("c_card_bottom", Depth.CARD_BOTTOM, c.getColor(R.color.c_card_bottom))
        assertEquals("c_card_light_top", Depth.CARD_LIGHT_TOP, c.getColor(R.color.c_card_light_top))
        assertEquals("c_card_light_bottom", Depth.CARD_LIGHT_BOTTOM, c.getColor(R.color.c_card_light_bottom))
        assertEquals("c_bg_top", Depth.BG_TOP, c.getColor(R.color.c_bg_top))
        assertEquals("c_bg_bottom", Depth.BG_BOTTOM, c.getColor(R.color.c_bg_bottom))
        assertEquals("c_ring_core", Depth.RING_CORE, c.getColor(R.color.c_ring_core))
        assertEquals("c_ring_light", Depth.RING_LIGHT, c.getColor(R.color.c_ring_light))
    }

    @Test fun dimensionsMatchTheXmlTwins() {
        val c = ctx()
        val r = c.resources
        assertEquals("d_frame_inset", Depth.dp(c, DepthTokens.FRAME_INSET_DP), r.getDimensionPixelSize(R.dimen.d_frame_inset))
        assertEquals("d_frame_radius", Depth.dp(c, DepthTokens.FRAME_RADIUS_DP), r.getDimensionPixelSize(R.dimen.d_frame_radius))
        assertEquals("d_card_radius", Depth.dp(c, DepthTokens.CARD_RADIUS_DP), r.getDimensionPixelSize(R.dimen.d_card_radius))
        assertEquals("d_shadow_contact", Depth.dp(c, DepthTokens.SHADOW_CONTACT_DP), r.getDimensionPixelSize(R.dimen.d_shadow_contact))
        assertEquals("d_shadow_mid", Depth.dp(c, DepthTokens.SHADOW_MID_DP), r.getDimensionPixelSize(R.dimen.d_shadow_mid))
        assertEquals("d_shadow_ambient", Depth.dp(c, DepthTokens.SHADOW_AMBIENT_DP), r.getDimensionPixelSize(R.dimen.d_shadow_ambient))
        assertEquals("d_shadow_dy", Depth.dp(c, DepthTokens.SHADOW_DY_DP), r.getDimensionPixelSize(R.dimen.d_shadow_dy))
        assertEquals("d_badge", Depth.dp(c, DepthTokens.BADGE_DP), r.getDimensionPixelSize(R.dimen.d_badge))
        assertEquals("d_star", Depth.dp(c, DepthTokens.STAR_DP), r.getDimensionPixelSize(R.dimen.d_star))
        assertEquals("d_card_shadow_pad", Depth.dp(c, DepthTokens.CARD_SHADOW_PAD_DP), r.getDimensionPixelSize(R.dimen.d_card_shadow_pad))
        assertEquals("d_card_shadow_pad_top", Depth.dp(c, DepthTokens.CARD_SHADOW_PAD_TOP_DP), r.getDimensionPixelSize(R.dimen.d_card_shadow_pad_top))
        assertEquals("d_card_shadow_pad_bottom", Depth.dp(c, DepthTokens.CARD_SHADOW_PAD_BOTTOM_DP), r.getDimensionPixelSize(R.dimen.d_card_shadow_pad_bottom))
        assertEquals("d_bevel", Depth.dp(c, DepthTokens.BEVEL_DP), r.getDimensionPixelSize(R.dimen.d_bevel))
        assertEquals("d_frame_light", Depth.dp(c, DepthTokens.FRAME_LIGHT_DP), r.getDimensionPixelSize(R.dimen.d_frame_light))
        assertEquals("d_frame_dark", Depth.dp(c, DepthTokens.FRAME_DARK_DP), r.getDimensionPixelSize(R.dimen.d_frame_dark))
    }

    /**
     * «مفيش لون خامس»: كل لون في الطبقة لازم يكون **حرفيًا** مزج بين اتنين من الأربعة
     * المعتمدين (أو بين واحد منهم والأبيض/الأسود). الفحص بيولّد كل المزائج الممكنة
     * ويطابق القيمة — فأي لون بيتحسب بطريقة تانية، أو يتكتب بالإيد، بيفشل هنا.
     */
    @Test fun derivedColorsAreOnlyBlendsOfTheFour() {
        val four = listOf(
            com.daftari.app.ui.design.DesignTokens.BG,
            com.daftari.app.ui.design.DesignTokens.CREAM,
            com.daftari.app.ui.design.DesignTokens.GOLD,
            com.daftari.app.ui.design.DesignTokens.LAPIS,
            android.graphics.Color.WHITE,
            android.graphics.Color.BLACK
        )
        val allowed = HashSet<Int>()
        for (a in four) for (b in four) for (i in 0..100) {
            allowed.add(androidx.core.graphics.ColorUtils.blendARGB(a, b, i / 100f))
        }
        for ((name, c) in listOf(
            "CARD_TOP" to Depth.CARD_TOP,
            "CARD_BOTTOM" to Depth.CARD_BOTTOM,
            "CARD_LIGHT_TOP" to Depth.CARD_LIGHT_TOP,
            "CARD_LIGHT_BOTTOM" to Depth.CARD_LIGHT_BOTTOM,
            "WARM_SHADE" to Depth.WARM_SHADE,
            "BG_TOP" to Depth.BG_TOP,
            "BG_BOTTOM" to Depth.BG_BOTTOM,
            "RING_CORE" to Depth.RING_CORE,
            "RING_LIGHT" to Depth.RING_LIGHT,
            "GOLD_HI" to Depth.GOLD_HI,
            "GOLD_LO" to Depth.GOLD_LO
        )) {
            org.junit.Assert.assertTrue(
                "$name = #%08X مش مزج بين اتنين من الأربعة أو أبيض/أسود".format(c),
                allowed.contains(c)
            )
        }
    }
}
