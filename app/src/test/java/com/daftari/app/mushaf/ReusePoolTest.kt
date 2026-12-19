package com.daftari.app.mushaf

import com.daftari.app.mushaf.core.PoolableBuffer
import com.daftari.app.mushaf.core.ReusePool
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** A buffer that records whether it was freed, standing in for a Bitmap. */
class FakeBuffer(
    override val width: Int,
    override val height: Int,
    override val configTag: Int = 4,
    private val capacity: Long = width.toLong() * height * 4
) : PoolableBuffer {
    var freed = false
        private set

    override val byteCapacity: Long get() = capacity
    override val isUsable: Boolean get() = !freed
    override fun free() {
        freed = true
    }
}

/**
 * The decoder's buffer-reuse policy, tested without a device.
 *
 * The two branches that matter are the ones ordinary use never reaches: a pool that is already
 * full, and a buffer that was freed by someone else.
 */
class ReusePoolTest {

    @Test
    fun takesBackTheSameShapeAndConfig() {
        val pool = ReusePool(capacity = 2)
        val buffer = FakeBuffer(1260, 1785)
        assertTrue(pool.giveBack(buffer))
        val taken = pool.take(1260, 1785, configTag = 4, minBytes = 1260L * 1785L * 4L)
        assertSame(buffer, taken)
        assertEquals("taking removes it from the pool", 0, pool.size())
    }

    @Test
    fun refusesADifferentShapeOrConfig() {
        val pool = ReusePool(capacity = 2)
        pool.giveBack(FakeBuffer(1260, 1785, configTag = 4))
        assertNull("different pixel layout must not be reused", pool.take(1260, 1785, 2, 0))
        assertNull("different page size must not be reused", pool.take(1080, 1530, 4, 0))
        assertEquals("a refused buffer stays in the pool", 1, pool.size())
    }

    @Test
    fun refusesABufferThatIsTooSmall() {
        val pool = ReusePool(capacity = 2)
        pool.giveBack(FakeBuffer(630, 892, capacity = 630L * 892L * 4L))
        assertNull(pool.take(630, 892, 4, minBytes = 1260L * 1785L * 4L))
    }

    /** The uncovered path: pool full means the handed-back buffer is freed, not leaked. */
    @Test
    fun whenThePoolIsFullTheExtraBufferIsFreed() {
        val freed = ArrayList<PoolableBuffer>()
        val pool = ReusePool(capacity = 2, onFreed = { freed.add(it) })
        val first = FakeBuffer(1260, 1785)
        val second = FakeBuffer(1260, 1785)
        val third = FakeBuffer(1260, 1785)

        assertTrue(pool.giveBack(first))
        assertTrue(pool.giveBack(second))
        assertEquals(2, pool.size())

        assertFalse("a full pool does not keep a third buffer", pool.giveBack(third))
        assertTrue("the extra buffer must be freed, not dropped", third.freed)
        assertEquals("the pool stays at capacity", 2, pool.size())
        assertEquals(1, freed.size)
        assertFalse("the kept buffers must not be freed", first.freed || second.freed)
        assertTrue(pool.take(1260, 1785, 4, 0) != null)
    }

    @Test
    fun neverHandsBackARecycledBuffer() {
        val pool = ReusePool(capacity = 2)
        val buffer = FakeBuffer(1260, 1785)
        pool.giveBack(buffer)
        buffer.free() // someone else freed it while it sat in the pool
        assertNull("a freed buffer must not be handed out", pool.take(1260, 1785, 4, 0))
        assertEquals("and it is dropped from the pool", 0, pool.size())
    }

    @Test
    fun givingBackADeadBufferDoesNotPoolIt() {
        val pool = ReusePool(capacity = 2)
        val buffer = FakeBuffer(1260, 1785)
        buffer.free()
        assertFalse(pool.giveBack(buffer))
        assertEquals(0, pool.size())
    }

    @Test
    fun clearFreesEverything() {
        val pool = ReusePool(capacity = 2)
        val first = FakeBuffer(1260, 1785)
        val second = FakeBuffer(1260, 1785)
        pool.giveBack(first)
        pool.giveBack(second)
        pool.clear()
        assertTrue(first.freed && second.freed)
        assertEquals(0, pool.size())
        assertNull(pool.take(1260, 1785, 4, 0))
    }

    /**
     * Twenty turns through the policy: one buffer is reused over and over, and the pool never
     * grows past its capacity, which is the property that keeps a fast run of turns flat in
     * memory instead of allocating a page per turn.
     */
    @Test
    fun twentyTurnsReuseOneBufferAndStayAtCapacity() {
        val pool = ReusePool(capacity = 2)
        var allocations = 0
        repeat(20) {
            val taken = pool.take(1260, 1785, 4, 1260L * 1785L * 4L)
            val buffer = if (taken == null) {
                allocations++
                FakeBuffer(1260, 1785)
            } else {
                taken as FakeBuffer
            }
            assertNotNull(buffer)
            pool.giveBack(buffer)
            assertTrue(pool.size() <= 2)
        }
        assertEquals("one buffer, reused twenty times", 1, allocations)
    }
}
