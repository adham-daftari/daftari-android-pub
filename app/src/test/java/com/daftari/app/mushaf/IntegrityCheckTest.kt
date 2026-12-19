package com.daftari.app.mushaf

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.mushaf.core.IntegrityCheck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** ITM-0746: الفحص الدوري بيتخطّى لو آخر فحص كان قريب. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class IntegrityCheckTest {

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private val day = IntegrityCheck.INTERVAL_MS
    private val t0 = 1_000_000_000L

    @Test
    fun firstRunChecks() {
        var calls = 0
        assertTrue(IntegrityCheck.due(ctx, t0))
        assertTrue(IntegrityCheck.runIfDue(ctx, t0) { calls++; true })
        assertEquals(1, calls)
    }

    @Test
    fun recentCheckIsSkipped() {
        IntegrityCheck.runIfDue(ctx, t0) { true }
        var calls = 0
        val ran = IntegrityCheck.runIfDue(ctx, t0 + 60_000L) { calls++; true }
        assertFalse("مايصحّش يفحص تاني بعد دقيقة", ran)
        assertEquals("الدالة مااتندهتش خالص", 0, calls)
    }

    @Test
    fun checkRunsAgainAfterTheInterval() {
        IntegrityCheck.runIfDue(ctx, t0) { true }
        var calls = 0
        assertTrue(IntegrityCheck.runIfDue(ctx, t0 + day) { calls++; true })
        assertEquals(1, calls)
    }

    @Test
    fun resultIsRecorded() {
        IntegrityCheck.runIfDue(ctx, t0) { false }
        assertFalse(IntegrityCheck.lastResultOk(ctx))
        IntegrityCheck.runIfDue(ctx, t0 + day) { true }
        assertTrue(IntegrityCheck.lastResultOk(ctx))
    }

    @Test
    fun aThrowingVerifierDoesNotCrashAndCountsAsFailed() {
        assertTrue(IntegrityCheck.runIfDue(ctx, t0) { throw IllegalStateException("boom") })
        assertFalse(IntegrityCheck.lastResultOk(ctx))
    }
}
