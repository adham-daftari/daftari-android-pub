package com.daftari.app.mushaf.core

import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Cancellation for one decode or parse that has been superseded by a page turn.
 *
 * A listener registered here is how a running BitmapFactory.decodeStream is actually stopped:
 * the platform takes a CancellationSignal, so the decoder bridges this token to one. Without
 * that, a decode of a page the reader has already left would still finish and allocate.
 */
class CancelToken {
    private val cancelled = AtomicBoolean(false)
    private val listeners = java.util.concurrent.CopyOnWriteArrayList<() -> Unit>()
    val isCancelled: Boolean get() = cancelled.get()

    fun onCancel(block: () -> Unit) {
        listeners.add(block)
        // If cancel() already ran, this listener would never be called: run it once, here.
        if (cancelled.get() && listeners.remove(block)) block()
    }

    fun cancel() {
        if (cancelled.compareAndSet(false, true)) {
            for (block in listeners) block()
        }
    }
}

/**
 * Turns a page number into pixels. Called on the controller's worker; a blocking call is
 * expected. Returning null means "not available" (missing pack, unreadable file), not "try
 * again".
 */
interface PageDecoder {
    fun decode(page: Int, targetWidthPx: Int, cancel: CancelToken): DecodedPage?
}

/** Turns a page number into word geometry. Called on the controller's worker. */
interface WordSource {
    fun words(page: Int, cancel: CancelToken): PageWords?
}

/** Where callbacks are delivered: the main thread on a device, inline in a test. */
interface Dispatcher {
    fun dispatch(block: () -> Unit)
}

interface MushafListener {
    fun onPageReady(page: Int, millis: Long) {}
    fun onPageFailed(page: Int, reason: String) {}
    fun onWordsReady(page: Int, words: PageWords) {}
    fun onStateChanged(stats: CacheStats) {}
}

/**
 * Owns the page cache, the decode work and the prefetch policy.
 *
 * The load-bearing behaviour is what happens during a fast run of page turns. Every [show]
 * supersedes the previous request: queued work for pages that are no longer in the pinned
 * working set is cancelled before it starts, an in-flight decode is cancelled through its
 * token, and a decode that finishes after its page stopped being wanted is released instead
 * of entering the cache. So twenty turns in two seconds costs twenty cancellations and about
 * three decodes, not twenty decoded pages fighting for the heap.
 *
 * Public methods are called from one thread (the UI thread). Listener callbacks arrive through
 * the [Dispatcher].
 */
class MushafPageController(
    private val decoder: PageDecoder,
    private val executor: Executor,
    private val dispatcher: Dispatcher,
    private val budgetBytes: Long,
    val lastPage: Int,
    private val wordSource: WordSource? = null,
    private val prefetchRadius: Int = 1,
    private val minPages: Int = 1 + 2 * prefetchRadius,
    val metrics: MushafMetrics = MushafMetrics(),
    private val clock: () -> Long = { System.nanoTime() / 1_000_000L },
    private val wordsCacheSize: Int = 6
) {
    var listener: MushafListener? = null

    private val cache = PageCache(budgetBytes, minPages = minPages)
    private val words = object : LinkedHashMap<Int, PageWords>(wordsCacheSize, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, PageWords>?): Boolean =
            size > wordsCacheSize
    }
    private val pending = HashMap<Int, CancelToken>()
    // Pages that failed to decode. Prefetch must not keep retrying a broken page every time it
    // becomes a neighbour; an explicit visit to it clears the mark and tries once more.
    private val failedPages = java.util.Collections.synchronizedSet(HashSet<Int>())

    @Volatile
    private var wantedPages: Set<Int> = emptySet()

    var currentPage: Int = 1
        private set

    var targetWidthPx: Int = 0
        private set

    /** Show a page, prefetch its neighbours, and drop work for pages left behind. */
    fun show(page: Int, targetWidthPx: Int = this.targetWidthPx) {
        val clamped = page.coerceIn(1, lastPage)
        this.targetWidthPx = targetWidthPx
        currentPage = clamped
        failedPages.remove(clamped)
        val wanted = PageTurn.preloadPages(clamped, lastPage, prefetchRadius).toSet()
        wantedPages = wanted
        // Cancel work that is no longer part of the working set.
        val iterator = pending.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (entry.key !in wanted) {
                entry.value.cancel()
                iterator.remove()
                metrics.recordCancellation()
            }
        }
        cache.pin(wanted)
        for (pageNumber in PageTurn.preloadPages(clamped, lastPage, prefetchRadius)) {
            enqueue(pageNumber)
        }
        dispatchState()
    }

    /** Ask for the page in the direction of travel early, while the finger is still moving. */
    fun prefetchTowards(direction: Int) {
        if (direction == 0) return
        val page = (currentPage + direction).coerceIn(1, lastPage)
        wantedPages = wantedPages + page
        cache.pin(wantedPages)
        enqueue(page)
    }

    fun page(page: Int): DecodedPage? = cache.peek(page)

    fun wordsFor(page: Int): PageWords? = words[page]

    fun stats(): CacheStats = cache.stats()

    fun close() {
        for (token in pending.values) token.cancel()
        pending.clear()
        wantedPages = emptySet()
        cache.clear()
        words.clear()
        failedPages.clear()
    }

    private fun enqueue(page: Int) {
        if (cache.contains(page)) return
        if (page in failedPages) return
        if (pending.containsKey(page)) return
        val token = CancelToken()
        pending[page] = token
        executor.execute { load(page, token) }
    }

    private fun load(page: Int, token: CancelToken) {
        if (token.isCancelled || page !in wantedPages) {
            finish(page, token)
            metrics.recordCancellation()
            return
        }
        val started = clock()
        val decoded = try {
            decoder.decode(page, targetWidthPx, token)
        } catch (e: Throwable) {
            finish(page, token)
            if (!token.isCancelled) failedPages.add(page)
            metrics.recordFailure()
            dispatcher.dispatch { listener?.onPageFailed(page, e.message ?: e.javaClass.simpleName) }
            return
        }
        if (decoded == null) {
            finish(page, token)
            if (!token.isCancelled) {
                failedPages.add(page)
                metrics.recordFailure()
                dispatcher.dispatch { listener?.onPageFailed(page, "page $page could not be decoded") }
            }
            return
        }
        if (token.isCancelled || page !in wantedPages) {
            // The turn moved on while this page was decoding: give the pixels back rather than
            // keeping a page nobody is looking at.
            decoded.release()
            finish(page, token)
            metrics.recordCancellation()
            return
        }
        cache.put(page, decoded)
        val elapsed = clock() - started
        metrics.recordLoad(elapsed)

        val source = wordSource
        if (source != null && words[page] == null && !token.isCancelled) {
            val wordsStarted = clock()
            try {
                val parsed = source.words(page, token)
                if (parsed != null && !token.isCancelled) {
                    words[page] = parsed
                    metrics.recordWords(clock() - wordsStarted)
                    dispatcher.dispatch { listener?.onWordsReady(page, parsed) }
                }
            } catch (e: Throwable) {
                // A broken coordinate file must not stop the page from being readable.
                metrics.recordFailure()
            }
        }
        finish(page, token)
        dispatcher.dispatch { listener?.onPageReady(page, elapsed) }
        dispatchState()
    }

    private fun finish(page: Int, token: CancelToken) {
        synchronized(pending) {
            if (pending[page] === token) pending.remove(page)
        }
    }

    private fun dispatchState() {
        val stats = cache.stats()
        dispatcher.dispatch { listener?.onStateChanged(stats) }
    }
}
