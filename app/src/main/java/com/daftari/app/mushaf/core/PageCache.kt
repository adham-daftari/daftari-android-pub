package com.daftari.app.mushaf.core

/**
 * A decoded page. The cache never touches pixels: it only needs the size, to account memory,
 * and a way to hand the pixels back. That is what lets the same cache run against a real
 * Bitmap on the device and against a plain byte array in a JVM test.
 */
interface DecodedPage {
    val width: Int
    val height: Int
    val byteSize: Long
    /** Free the pixels. Called exactly once, and never for a page that is still pinned. */
    fun release()
}

data class CacheStats(
    val entries: Int,
    val bytes: Long,
    val peakBytes: Long,
    val hits: Long,
    val misses: Long,
    val evictions: Long,
    val overBudget: Boolean,
    val budgetBytes: Long,
    /** Highest the retained pages reached. This is the number the budget governs. */
    val peakBytesAfterTrim: Long = peakBytes,
    /** Highest the process held including a page that was mid-insert. */
    val transientPeakBytes: Long = peakBytes
)

/**
 * A byte-budgeted LRU of decoded pages.
 *
 * Two rules carry the memory story:
 *
 * 1. A page in the pinned set is never evicted. The controller pins the visible page and its
 *    neighbours, which are exactly the pages the view may draw in the next frame. Recycling a
 *    bitmap that a View is about to draw is the classic crash in this kind of engine.
 * 2. The budget is a byte budget, not a page count, so a device with a small heap keeps fewer
 *    pages automatically and a tablet with a big heap keeps more, with no per-device tuning.
 *
 * When even the pinned pages exceed the budget the cache reports [CacheStats.overBudget]
 * instead of breaking the invariant: correctness first, and the metric makes it visible.
 */
class PageCache(
    private val budgetBytes: Long,
    private val minPages: Int = 3,
    private val maxPages: Int = 8
) {
    private val entries = LinkedHashMap<Int, DecodedPage>(maxPages, 0.75f, true)
    private var pinnedPages: Set<Int> = emptySet()
    private var bytes = 0L
    private var peakBytes = 0L
    private var transientPeak = 0L
    private var hits = 0L
    private var misses = 0L
    private var evictions = 0L

    fun pin(pages: Collection<Int>) {
        pinnedPages = pages.toSet()
        trim()
    }

    fun pinned(): Set<Int> = pinnedPages

    fun get(page: Int): DecodedPage? {
        val page_ = entries[page]
        if (page_ == null) {
            misses++
            return null
        }
        hits++
        return page_
    }

    /** Look up without touching LRU order or hit counters (used from onDraw). */
    fun peek(page: Int): DecodedPage? = entries[page]

    fun contains(page: Int): Boolean = entries.containsKey(page)

    fun put(page: Int, decoded: DecodedPage) {
        val previous = entries.remove(page)
        if (previous != null) {
            bytes -= previous.byteSize
            previous.release()
        }
        // Make room *before* taking the new page, so the peak is what the process really holds:
        // the incoming bitmap already exists by the time it reaches the cache, and trimming
        // afterwards would mean the budget was only ever true between frames.
        while (bytes + decoded.byteSize > budgetBytes && entries.size > minPages) {
            val victim = entries.keys.firstOrNull { it !in pinnedPages } ?: break
            remove(victim)
            evictions++
        }
        entries[page] = decoded
        bytes += decoded.byteSize
        // Two numbers, because they mean different things: the transient peak includes a page
        // that is on its way in and cannot be evicted yet, the retained peak is what the budget
        // actually governs once the turn has settled.
        if (bytes > transientPeak) transientPeak = bytes
        trim()
        if (bytes > peakBytes) peakBytes = bytes
    }

    fun remove(page: Int) {
        val previous = entries.remove(page) ?: return
        bytes -= previous.byteSize
        previous.release()
    }

    fun trim() {
        while ((bytes > budgetBytes || entries.size > maxPages) && entries.size > minPages) {
            val victim = entries.keys.firstOrNull { it !in pinnedPages } ?: break
            remove(victim)
            evictions++
        }
    }

    fun clear() {
        for (page in entries.values) page.release()
        entries.clear()
        bytes = 0
    }

    fun stats(): CacheStats = CacheStats(
        entries = entries.size,
        bytes = bytes,
        peakBytes = peakBytes,
        hits = hits,
        misses = misses,
        evictions = evictions,
        overBudget = bytes > budgetBytes,
        budgetBytes = budgetBytes,
        peakBytesAfterTrim = peakBytes,
        transientPeakBytes = transientPeak
    )
}

/**
 * How many decoded pages the heap can hold, and how to degrade when it cannot hold three at
 * full resolution.
 */
object MemoryBudget {
    const val DEFAULT_FRACTION = 0.25f
    const val MIN_PAGES = 3
    const val MAX_PAGES = 8

    /**
     * What the heap allows, in pages.
     *
     * A quarter of the app's heap, never less than one page. The working set is the current page
     * plus both neighbours, so the neighbour prefetch is only kept when three pages actually fit:
     * on a small heap the engine holds one page at a time rather than promising a prefetch it
     * cannot afford and then thrashing (or being killed) during a fast run of turns.
     */
    data class MemoryPlan(
        val budgetBytes: Long,
        val pages: Int,
        val prefetchRadius: Int,
        val perPageBudgetBytes: Long,
        val minPages: Int
    )

    fun planFor(maxHeapBytes: Long, pageBytes: Long, fraction: Float = DEFAULT_FRACTION): MemoryPlan {
        val budget = maxOf((maxHeapBytes * fraction).toLong(), pageBytes)
        val pages = if (pageBytes <= 0) MAX_PAGES else (budget / pageBytes).toInt().coerceIn(1, MAX_PAGES)
        val radius = if (pages >= 3) 1 else 0
        return MemoryPlan(
            budgetBytes = budget,
            pages = pages,
            prefetchRadius = radius,
            perPageBudgetBytes = budget / pages,
            minPages = 1 + 2 * radius
        )
    }

    fun budgetBytes(maxHeapBytes: Long, pageBytes: Long, fraction: Float = DEFAULT_FRACTION): Long =
        planFor(maxHeapBytes, pageBytes, fraction).budgetBytes
}

/** Pixel layout of a decoded page. */
enum class PixelConfig { ARGB_8888, RGB_565 }

data class DecodePlan(val sampleSize: Int, val config: PixelConfig) {
    fun bytesFor(width: Int, height: Int): Long {
        val perPixel = if (config == PixelConfig.ARGB_8888) 4L else 2L
        return (width.toLong() / sampleSize) * (height.toLong() / sampleSize) * perPixel
    }
}

object DecodeSizing {

    /**
     * Pick the decode plan for a page.
     *
     * `sampleSize` is a power of two because that is the only downscale BitmapFactory does
     * exactly: any other factor resamples with a kernel we do not control, which is where
     * soft, slightly wrong Arabic letterforms come from. So the decode never lands below the
     * size we intend to draw; the remaining fractional fit is done by the GPU's bilinear
     * filter, once per frame, from a bitmap that is at least as detailed as the screen.
     *
     * If a full-resolution page would not fit the per-page share of the budget, the plan
     * degrades: first to a sampled decode, then to 16-bit colour. A sampled page is slightly
     * softer; a 565 page loses the subtle tint of the tajweed palette but stays readable, and
     * both are better than a page that fails to open.
     */
    fun plan(
        nativeWidth: Int,
        nativeHeight: Int,
        targetWidthPx: Int,
        perPageBudgetBytes: Long
    ): DecodePlan {
        if (nativeWidth <= 0 || nativeHeight <= 0) return DecodePlan(1, PixelConfig.ARGB_8888)
        val target = if (targetWidthPx <= 0) nativeWidth else minOf(targetWidthPx, nativeWidth)
        var sample = 1
        while (sample * 2 <= 8 && nativeWidth / (sample * 2) >= target) sample *= 2
        var plan = DecodePlan(sample, PixelConfig.ARGB_8888)
        if (perPageBudgetBytes <= 0 || plan.bytesFor(nativeWidth, nativeHeight) <= perPageBudgetBytes) return plan
        // Degrade: 16-bit first (same geometry, half the bytes), then halve the sample.
        plan = plan.copy(config = PixelConfig.RGB_565)
        if (plan.bytesFor(nativeWidth, nativeHeight) <= perPageBudgetBytes) return plan
        while (sample < 8 && plan.bytesFor(nativeWidth, nativeHeight) > perPageBudgetBytes) {
            sample *= 2
            plan = DecodePlan(sample, PixelConfig.RGB_565)
        }
        return plan
    }
}
