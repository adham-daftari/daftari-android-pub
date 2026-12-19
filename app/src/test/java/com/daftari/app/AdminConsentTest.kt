package com.daftari.app

import android.app.AlertDialog
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.ui.misc.AdminConsent
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog

/** ITM-0956: مفيش إضافة قبل إقرار، والإقرار مرة واحدة. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class AdminConsentTest {

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    @Test
    fun firstTimeAsksAndOnlyAcceptsOnConfirmation() {
        ctx.getSharedPreferences("daftari", Context.MODE_PRIVATE).edit().clear().commit()
        assertFalse(AdminConsent.granted(ctx))

        var proceeded = false
        AdminConsent.ask(ctx) { proceeded = true }
        val d: AlertDialog? = ShadowAlertDialog.getLatestAlertDialog()
        assertNotNull("مفيش إقرار قبل الإضافة", d)
        assertFalse("مشى من غير موافقة", proceeded)
        assertFalse("اتسجّل إقرار من غير موافقة", AdminConsent.granted(ctx))

        // زرار «أقرّ وأكمل» بيندب accept — وده اللي بنختبره هنا (الضغط نفسه مش موثوق في Robolectric)
        AdminConsent.accept(ctx) { proceeded = true }
        assertTrue("الموافقة ما نفّذتش الإضافة", proceeded)
        assertTrue("الإقرار ما اتسجّلش", AdminConsent.granted(ctx))
    }

    @Test
    fun secondTimeDoesNotAskAgain() {
        ctx.getSharedPreferences("daftari", Context.MODE_PRIVATE).edit().clear().commit()
        AdminConsent.grant(ctx)
        ShadowAlertDialog.reset()
        var proceeded = false
        AdminConsent.ask(ctx) { proceeded = true }
        assertTrue(proceeded)
        assertNull("سأل تاني رغم إن الإقرار متسجّل", ShadowAlertDialog.getLatestAlertDialog())
    }
}
