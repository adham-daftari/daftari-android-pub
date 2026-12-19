package com.daftari.app.mushaf.core

/**
 * A buffer the decoder can hand back for reuse by the next page.
 *
 * The decoder's own buffer is a Bitmap, which needs Android to exist. The pool only needs these
 * five facts, so the policy — including what happens when the pool is full — is testable on the
 * JVM instead of only on a device.
 */
interface PoolableBuffer {
    val width: Int
    val height: Int
    /** How much memory this buffer can hold, which may exceed width*height*bytes after reuse. */
    val byteCapacity: Long
    /** Pixel layout identity: two buffers can be swapped only when this matches. */
    val configTag: Int
    /** False once the buffer has been freed; a dead buffer must never be handed out. */
    val isUsable: Boolean
    fun free()
}

/**
 * A tiny pool of page-sized buffers, so a page turn reuses the buffer of the page that just left
 * instead of allocating a new one in the middle of the gesture.
 *
 * Two things make this worth its own tested unit rather than two private methods inside the
 * decoder:
 *
 * - **The overflow branch.** When the pool is already full, the buffer handed back is freed
 *   rather than kept. That branch is the one that leaks memory if it is wrong (buffer neither
 *   pooled nor freed) or crashes if it is wrong the other way (a freed buffer handed out again
 *   later). It never runs in ordinary use, which is exactly why it needs a test.
 * - **The dead-buffer branch.** A buffer can be freed by someone else (the cache evicting a
 *   page, an OOM clear). [take] drops dead buffers instead of returning them, so a recycled
 *   bitmap cannot reach `BitmapFactory.Options.inBitmap`.
 */
class ReusePool(
    val capacity: Int = 2,
    private val onFreed: ((PoolableBuffer) -> Unit)? = null
) {
    private val items = ArrayList<PoolableBuffer>(capacity)

    fun size(): Int = synchronized(items) { items.size }

    /**
     * Take a buffer that can hold at least [width] x [height] in the given [configTag] and at
     * least [minBytes] of memory. Dead buffers met on the way are dropped.
     */
    fun take(width: Int, height: Int, configTag: Int, minBytes: Long): PoolableBuffer? {
        synchronized(items) {
            val iterator = items.iterator()
            while (iterator.hasNext()) {
                val candidate = iterator.next()
                if (!candidate.isUsable) {
                    iterator.remove()
                    continue
                }
                if (candidate.width == width &&
                    candidate.height == height &&
                    candidate.configTag == configTag &&
                    candidate.byteCapacity >= minBytes
                ) {
                    iterator.remove()
                    return candidate
                }
            }
        }
        return null
    }

    /**
     * Hand a buffer back.
     *
     * @return true when the buffer was kept for reuse, false when it was freed (pool full) or
     *   ignored (already dead). The value is diagnostic: no caller makes a decision on it.
     */
    fun giveBack(buffer: PoolableBuffer): Boolean {
        synchronized(items) {
            if (!buffer.isUsable) return false
            if (items.size >= capacity) {
                buffer.free()
                onFreed?.invoke(buffer)
                return false
            }
            items.add(buffer)
            return true
        }
    }

    /** Free everything held. Safe to call while decodes are in flight. */
    fun clear() {
        synchronized(items) {
            for (buffer in items) buffer.free()
            items.clear()
        }
    }
}
