package com.daftari.app

import com.daftari.app.ui.design.PackBootGuard
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ITM-0890 — التراجع للحزمة السابقة بيحصل عند فشل الإقلاع بس.
 *
 * الاختبار على **النداء** مش على وجود الدالة: بيعدّ مرات تنفيذ الـrollback في الحالتين.
 */
class PackBootGuardTest {

    @After
    fun clean() { PackBootGuard.reset() }

    @Test
    fun aNormalBootNeverRollsBack() {
        var called = 0
        val did = PackBootGuard.maybeRollback(false) { called++ }
        assertFalse(did)
        assertEquals("الإقلاع العادي ما بينادي التراجع ولا مرة", 0, called)
        assertEquals(0, PackBootGuard.rollbacks)
    }

    @Test
    fun aFailedBootRollsBackOnce() {
        var called = 0
        val did = PackBootGuard.maybeRollback(true) { called++ }
        assertTrue(did)
        assertEquals(1, called)
        assertEquals(1, PackBootGuard.rollbacks)
    }

    @Test
    fun aThrowInsideTheRollbackDoesNotCrashTheBoot() {
        val did = PackBootGuard.maybeRollback(true) { throw IllegalStateException("لا يوجد مخزن") }
        assertFalse("الفشل ما يسقّعش الإقلاع", did)
        assertEquals(0, PackBootGuard.rollbacks)
    }
}
