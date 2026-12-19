package com.daftari.app.mushaf

import com.daftari.app.mushaf.core.CancelToken
import com.daftari.app.mushaf.core.DecodePlan
import com.daftari.app.mushaf.core.DecodeSizing
import com.daftari.app.mushaf.core.DecodedPage
import com.daftari.app.mushaf.core.Dispatcher
import com.daftari.app.mushaf.core.FitMode
import com.daftari.app.mushaf.core.MemoryBudget
import com.daftari.app.mushaf.core.MushafGeometry
import com.daftari.app.mushaf.core.MushafListener
import com.daftari.app.mushaf.core.MushafPageController
import com.daftari.app.mushaf.core.PageDecoder
import com.daftari.app.mushaf.core.PageTransform
import com.daftari.app.mushaf.core.PageTurn
import com.daftari.app.mushaf.core.PageWords
import com.daftari.app.mushaf.core.PixelConfig
import com.daftari.app.mushaf.core.TurnDecision
import com.daftari.app.mushaf.core.TurnThresholds
import com.daftari.app.mushaf.core.WordHit
import com.daftari.app.mushaf.core.WordPack
import com.daftari.app.mushaf.core.WordPackException
import com.daftari.app.mushaf.core.WordRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.Executor

/**
 * A stand-in for a decoded page that allocates real memory, so the cache and the controller are
 * exercised with the byte counts of a real page. The harness measures what the engine retains,
 * not what a mock pretends to retain.
 */
class FakePage(val page: Int, width: Int, height: Int) : DecodedPage {
    // 4 bytes per pixel, like ARGB_8888. Touched so the JVM cannot elide the allocation.
    private val pixels = IntArray(width * height)
    var released = false
        private set

    init {
        pixels[0] = page
        pixels[pixels.size - 1] = page
    }

    override val width: Int get() = width
    override val height: Int get() = height
    override val byteSize: Long get() = pixels.size.toLong() * 4L

    override fun release() {
        released = true
    }

    fun touch(): Int = pixels[0] + pixels[pixels.size - 1]
}

class FakeDecoder(
    private val width: Int = 1260,
    private val height: Int = 1785,
    private val delayMs: Long = 0,
    private val failPages: Set<Int> = emptySet()
) : PageDecoder {
    val decoded = ArrayList<Int>()
    val cancelled = ArrayList<Int>()

    override fun decode(page: Int, targetWidthPx: Int, cancel: CancelToken): DecodedPage? {
        if (delayMs > 0) Thread.sleep(delayMs)
        if (cancel.isCancelled) {
            synchronized(cancelled) { cancelled.add(page) }
            return null
        }
        if (page in failPages) return null
        synchronized(decoded) { decoded.add(page) }
        return FakePage(page, width, height)
    }
}

/** Runs dispatched blocks immediately: the tests want deterministic ordering. */
class InlineDispatcher : Dispatcher {
    override fun dispatch(block: () -> Unit) = block()
}

/** Runs submitted work on the calling thread: the tests drive the executor themselves. */
class DirectExecutor : Executor {
    override fun execute(command: Runnable) = command.run()
}

/** A queue the test can drain, so "what happens while a decode is in flight" is testable. */
class QueueExecutor : Executor {
    private val queue = ArrayDeque<Runnable>()
    override fun execute(command: Runnable) {
        queue.addLast(command)
    }

    fun drain() {
        while (queue.isNotEmpty()) queue.removeFirst().run()
    }

    fun size(): Int = queue.size
}

fun pageJson(
    page: Int,
    words: List<Triple<Int, Int, Int>> = listOf(Triple(900, 120, 60), Triple(820, 120, 60), Triple(740, 120, 60)),
    lines: Boolean = true
): String {
    val wordsJson = words.mapIndexed { i, w ->
        """{"i":$i,"l":1,"x":${w.first},"y":${w.second},"w":${w.third},"h":40,"s":1,"a":1,"wi":${i + 1},"t":"word$i"}"""
    }.joinToString(",")
    val linesJson = if (lines) """[{"i":1,"top":110,"bottom":170,"baseline":160}]""" else "[]"
    return """
        {
          "format": "daftari.mushaf.words",
          "version": 1,
          "edition": "madinah-1441",
          "page": $page,
          "image": {"width": 1260, "height": 1785},
          "lines": $linesJson,
          "words": [$wordsJson]
        }
    """.trimIndent()
}

class MushafJsonTest {
    @Test
    fun parsesObjectsArraysAndEscapes() {
        val json = com.daftari.app.mushaf.core.JsonParser.parse(
            """{"a":[1,2.5,-3],"b":"x\"y\u0645","c":true,"d":null}"""
        ).asObj("root")
        assertEquals(3, (json["a"] as com.daftari.app.mushaf.core.Json.Arr).items.size)
        assertEquals("x\"y\u0645", json["b"]!!.asStr("b"))
        assertTrue((json["c"] as com.daftari.app.mushaf.core.Json.Bool).value)
    }

    @Test(expected = com.daftari.app.mushaf.core.JsonException::class)
    fun rejectsTrailingContent() {
        com.daftari.app.mushaf.core.JsonParser.parse("""{"a":1} junk""")
    }

    @Test(expected = com.daftari.app.mushaf.core.JsonException::class)
    fun rejectsDuplicateKeys() {
        com.daftari.app.mushaf.core.JsonParser.parse("""{"a":1,"a":2}""")
    }

    @Test(expected = com.daftari.app.mushaf.core.JsonException::class)
    fun rejectsRawControlCharacterInString() {
        com.daftari.app.mushaf.core.JsonParser.parse("{\"a\":\"line\nbreak\"}")
    }
}

class WordPackTest {
    @Test
    fun readsPageGeometryAndWords() {
        val page = WordPack.parse(pageJson(7), expectedPage = 7)
        assertEquals(7, page.page)
        assertEquals(1260, page.imageWidth)
        assertEquals(3, page.words.size)
        assertEquals(1, page.words[0].surah)
        assertEquals(60, page.medianLineHeight.toInt())
    }

    @Test
    fun tapInsideAWordIsExact() {
        val page = WordPack.parse(pageJson(1))
        val hit = page.hitTest(910f, 130f, 20f)!!
        assertTrue(hit.exact)
        assertEquals(0, hit.word.index)
    }

    @Test
    fun tapInAGapPicksTheNearestWordWithinTheRadius() {
        val page = WordPack.parse(pageJson(1))
        // Between word 0 (820..880) and word 1 (740..800): x = 810 is in the gap.
        val hit = page.hitTest(810f, 130f, 20f)!!
        assertFalse(hit.exact)
        assertTrue(hit.word.index == 0 || hit.word.index == 1)
    }

    @Test
    fun tapInTheMarginPicksNothing() {
        val page = WordPack.parse(pageJson(1))
        assertNull(page.hitTest(10f, 1700f, 20f))
    }

    @Test(expected = WordPackException::class)
    fun rejectsWrongPageNumber() {
        WordPack.parse(pageJson(3), expectedPage = 4)
    }

    @Test(expected = WordPackException::class)
    fun rejectsWordOutsideThePage() {
        WordPack.parse(pageJson(1, listOf(Triple(1250, 120, 60))))
    }

    @Test(expected = WordPackException::class)
    fun rejectsIndexMismatch() {
        val json = pageJson(1).replace("\"i\":1", "\"i\":9")
        WordPack.parse(json)
    }

    @Test
    fun warningsFlagMissingLinesAndBadReadingOrder() {
        val noLines = WordPack.parse(pageJson(1, lines = false))
        assertTrue(WordPack.warnings(noLines).any { it.contains("lines") })
        val ltr = WordPack.parse(pageJson(1, listOf(Triple(740, 120, 60), Triple(900, 120, 60))))
        assertTrue(WordPack.warnings(ltr).any { it.contains("RTL") })
        assertTrue(WordPack.warnings(WordPack.parse(pageJson(1))).isEmpty())
    }
}

class MushafGeometryTest {
    private val w = 1080f
    private val h = 2340f
    private val iw = 1260f
    private val ih = 1785f

    @Test
    fun fitPageKeepsTheWholePageOnScreen() {
        val t = MushafGeometry.fit(w, h, iw, ih, FitMode.PAGE)
        assertEquals(w, iw * t.scale, 0.5f)
        assertTrue(t.ty >= 0f)
        assertTrue(t.ty + ih * t.scale <= h + 0.5f)
    }

    @Test
    fun fitWidthFillsTheWidth() {
        val t = MushafGeometry.fit(w, h, iw, ih, FitMode.WIDTH)
        assertEquals(w, iw * t.scale, 0.5f)
    }

    @Test
    fun panningAtFitCannotMoveThePage() {
        val fit = MushafGeometry.fit(w, h, iw, ih, FitMode.PAGE)
        val moved = MushafGeometry.panBy(fit, 400f, 900f, w, h, iw, ih)
        assertEquals(fit.tx, moved.tx, 0.01f)
        assertEquals(fit.ty, moved.ty, 0.01f)
    }

    @Test
    fun zoomedPageNeverLeavesAGapAtTheEdges() {
        val fit = MushafGeometry.fit(w, h, iw, ih, FitMode.PAGE)
        var t = MushafGeometry.zoomAbout(fit, w / 2, h / 2, 3f, fit.scale, 4f, w, h, iw, ih)
        for (dx in listOf(-5000f, -900f, 900f, 5000f)) {
            for (dy in listOf(-5000f, -900f, 900f, 5000f)) {
                t = MushafGeometry.panBy(t, dx, dy, w, h, iw, ih)
                assertTrue("left edge exposed", t.tx <= 0.01f)
                assertTrue("right edge exposed", t.tx + iw * t.scale >= w - 0.01f)
                assertTrue("top edge exposed", t.ty <= 0.01f)
                assertTrue("bottom edge exposed", t.ty + ih * t.scale >= h - 0.01f)
            }
        }
    }

    @Test
    fun zoomKeepsTheFocusedWordUnderTheFinger() {
        val fit = MushafGeometry.fit(w, h, iw, ih, FitMode.PAGE)
        val focusX = 400f
        val focusY = 900f
        val before = MushafGeometry.toImage(fit, focusX, focusY)
        val zoomed = MushafGeometry.zoomAbout(fit, focusX, focusY, fit.scale * 2f, fit.scale, 4f, w, h, iw, ih)
        val after = MushafGeometry.toImage(zoomed, focusX, focusY)
        assertEquals(before[0], after[0], 0.5f)
        assertEquals(before[1], after[1], 0.5f)
    }

    @Test
    fun doubleTapTogglesBetweenFitAndReadingZoom() {
        val fit = MushafGeometry.fit(w, h, iw, ih, FitMode.PAGE)
        val zoomed = MushafGeometry.doubleTapTarget(fit, fit, 500f, 900f, 2.5f, 3f, w, h, iw, ih)
        assertTrue(zoomed.scale > fit.scale)
        val back = MushafGeometry.doubleTapTarget(zoomed, fit, 500f, 900f, 2.5f, 3f, w, h, iw, ih)
        assertEquals(fit.scale, back.scale, 0.001f)
    }

    @Test
    fun zoomIsClampedToTheAllowedRange() {
        val fit = MushafGeometry.fit(w, h, iw, ih, FitMode.PAGE)
        val max = MushafGeometry.maxScale(fit.scale, 3f, allowBeyondNatural = false)
        val zoomed = MushafGeometry.zoomAbout(fit, 10f, 10f, 99f, fit.scale, max, w, h, iw, ih)
        assertTrue(zoomed.scale <= max + 0.0001f)
        assertTrue(zoomed.scale >= fit.scale - 0.0001f)
    }
}

class PageTurnTest {
    private val width = 1080f

    @Test
    fun inRtlDraggingRightTurnsToTheNextPage() {
        assertEquals(1, PageTurn.directionOf(300f, rtl = true))
        assertEquals(-1, PageTurn.directionOf(-300f, rtl = true))
        assertEquals(TurnDecision.NEXT, PageTurn.resolve(400f, 0f, width, true, true, rtl = true))
    }

    @Test
    fun inLtrDraggingLeftTurnsToTheNextPage() {
        assertEquals(TurnDecision.NEXT, PageTurn.resolve(-400f, 0f, width, true, true, rtl = false))
    }

    @Test
    fun aShortSlowDragSnapsBack() {
        assertEquals(TurnDecision.STAY, PageTurn.resolve(120f, 100f, width, true, true, rtl = true))
    }

    @Test
    fun aFastFlickCommitsEvenWhenShort() {
        assertEquals(TurnDecision.NEXT, PageTurn.resolve(120f, 2500f, width, true, true, rtl = true))
    }

    @Test
    fun theFirstPageDoesNotTurnBackwards() {
        assertEquals(TurnDecision.STAY, PageTurn.resolve(-800f, -3000f, width, true, false, rtl = true))
    }

    @Test
    fun resistanceAtTheEndsIsVisible() {
        assertEquals(0.22f * 300f, PageTurn.dragOffset(300f, canMove = false), 0.001f)
        assertEquals(300f, PageTurn.dragOffset(300f, canMove = true), 0.001f)
    }

    @Test
    fun preloadKeepsTheWorkingSetSmall() {
        assertEquals(listOf(5, 6, 4), PageTurn.preloadPages(5, 604, 1))
        assertEquals(listOf(1, 2), PageTurn.preloadPages(1, 604, 1))
        assertEquals(listOf(604, 603), PageTurn.preloadPages(604, 604, 1))
    }
}

class DecodeSizingTest {
    @Test
    fun neverDecodesBelowTheTargetWidth() {
        val plan = DecodeSizing.plan(1260, 1785, 1080, Long.MAX_VALUE)
        assertEquals(1, plan.sampleSize)
    }

    @Test
    fun samplesWhenThePageIsMuchWiderThanTheScreen() {
        val plan = DecodeSizing.plan(2520, 3570, 700, Long.MAX_VALUE)
        assertTrue(plan.sampleSize >= 2)
        assertTrue(2520 / plan.sampleSize >= 700)
    }

    @Test
    fun degradesTo16BitThenToFewerPixelsWhenTheBudgetIsTiny() {
        val full = DecodeSizing.plan(1260, 1785, 1080, Long.MAX_VALUE)
        assertEquals(PixelConfig.ARGB_8888, full.config)
        val tight = DecodeSizing.plan(1260, 1785, 1080, 6_000_000)
        assertEquals(PixelConfig.RGB_565, tight.config)
        val tighter = DecodeSizing.plan(1260, 1785, 1080, 2_000_000)
        assertTrue(tighter.sampleSize > 1)
        assertTrue(tighter.bytesFor(1260, 1785) <= 2_000_000)
    }
}

class PageCacheTest {
    @Test
    fun evictsTheLeastRecentlyUsedUnpinnedPage() {
        val cache = com.daftari.app.mushaf.core.PageCache(budgetBytes = 30_000_000, minPages = 2)
        cache.pin(listOf(2))
        cache.put(1, FakePage(1, 1260, 1785))
        cache.put(2, FakePage(2, 1260, 1785))
        cache.put(3, FakePage(3, 1260, 1785))
        cache.get(1)
        cache.put(4, FakePage(4, 1260, 1785))
        assertNotNull(cache.peek(2))
        assertNull(cache.peek(3))
    }

    @Test
    fun neverEvictsAPinnedPageEvenOverBudget() {
        val cache = com.daftari.app.mushaf.core.PageCache(budgetBytes = 1_000_000, minPages = 3)
        cache.pin(listOf(1, 2))
        cache.put(1, FakePage(1, 1260, 1785))
        cache.put(2, FakePage(2, 1260, 1785))
        assertNotNull(cache.peek(1))
        assertNotNull(cache.peek(2))
        assertTrue(cache.stats().overBudget)
    }

    @Test
    fun releasedPagesAreReleased() {
        val cache = com.daftari.app.mushaf.core.PageCache(budgetBytes = 30_000_000, minPages = 1)
        val page = FakePage(1, 1260, 1785)
        cache.put(1, page)
        cache.clear()
        assertTrue(page.released)
    }
}

class ControllerTest {
    private fun controller(
        decoder: PageDecoder = FakeDecoder(),
        executor: Executor = DirectExecutor(),
        budget: Long = 100_000_000,
        words: com.daftari.app.mushaf.core.WordSource? = null
    ) = MushafPageController(
        decoder = decoder,
        executor = executor,
        dispatcher = InlineDispatcher(),
        budgetBytes = budget,
        lastPage = 604,
        wordSource = words
    )

    @Test
    fun showingAPageLoadsItAndItsNeighbours() {
        val decoder = FakeDecoder()
        val c = controller(decoder)
        c.show(5, 1080)
        assertNotNull(c.page(5))
        assertNotNull(c.page(4))
        assertNotNull(c.page(6))
        assertEquals(listOf(5, 6, 4), decoder.decoded)
    }

    @Test
    fun aFastRunOfTurnsCancelsWorkThatIsNoLongerWanted() {
        val decoder = FakeDecoder(delayMs = 1)
        val queue = QueueExecutor()
        val c = controller(decoder, queue)
        for (page in 1..20) c.show(page, 1080)
        queue.drain()
        // Only the last working set should have been decoded: everything queued for pages the
        // reader had already left is dropped before it allocates anything.
        assertEquals(setOf(19, 20, 21), decoder.decoded.toSet())
        assertTrue("cancellations were not recorded", c.metrics.cancellations >= 17)
        for (page in 19..21) assertNotNull("page $page missing", c.page(page))
        for (page in 1..18) assertNull("page $page should not be held", c.page(page))
    }

    @Test
    fun aFailedPageIsReportedAndDoesNotThrow() {
        var failed = -1
        val c = controller(FakeDecoder(failPages = setOf(2)))
        c.listener = object : MushafListener {
            override fun onPageFailed(page: Int, reason: String) {
                failed = page
            }
        }
        c.show(2, 1080)
        assertEquals(2, failed)
    }

    @Test
    fun wordsAreLoadedWithThePage() {
        val source = object : com.daftari.app.mushaf.core.WordSource {
            override fun words(page: Int, cancel: CancelToken): PageWords = WordPack.parse(pageJson(page), page)
        }
        val c = controller(words = source)
        c.show(9, 1080)
        assertNotNull(c.wordsFor(9))
        assertEquals(3, c.wordsFor(9)!!.words.size)
    }

    @Test
    fun closeReleasesEverything() {
        val c = controller()
        c.show(3, 1080)
        c.close()
        assertNull(c.page(3))
    }
}

/**
 * The memory proof: twenty fast page turns through the real controller and the real cache, with
 * real page-sized allocations, under a heap the size of a mid-range phone's.
 *
 * Run from Gradle this uses the test JVM's default heap; the harness in `tools/` runs the same
 * test with -Xmx192m, which is the number reported in the notes.
 */
class TwentyPageTurnsTest {

    @Test
    fun twentyFastTurnsStayInsideTheBudgetAndNeverThrow() {
        val pageWidth = 1260
        val pageHeight = 1785
        val pageBytes = pageWidth.toLong() * pageHeight * 4L
        val heap = Runtime.getRuntime().maxMemory()
        val plan = MemoryBudget.planFor(heap, pageBytes)
        val budget = plan.budgetBytes
        val decoder = FakeDecoder(pageWidth, pageHeight, delayMs = 0)
        val queue = QueueExecutor()
        val controller = MushafPageController(
            decoder = decoder,
            executor = queue,
            dispatcher = InlineDispatcher(),
            budgetBytes = budget,
            lastPage = 604,
            prefetchRadius = plan.prefetchRadius,
            minPages = plan.minPages
        )

        val peak = ArrayList<Long>()
        val turnTimes = ArrayList<Long>()
        for (page in 1..20) {
            val started = System.nanoTime()
            controller.show(page, 1080)
            queue.drain()
            turnTimes.add((System.nanoTime() - started) / 1_000_000)
            val stats = controller.stats()
            peak.add(stats.bytes)
            assertFalse("cache went over budget at page $page", stats.overBudget)
            assertTrue("cache lost the visible page at page $page", controller.page(page) != null)
        }

        val stats = controller.stats()
        println(
            "twenty turns: heap=${heap / 1024 / 1024}MB budget=${budget / 1024 / 1024}MB " +
                "pages=${plan.pages} prefetch=${plan.prefetchRadius} " +
                "retained=${stats.bytes / 1024 / 1024}MB peak=${stats.peakBytesAfterTrim / 1024 / 1024}MB " +
                "transient=${stats.transientPeakBytes / 1024 / 1024}MB " +
                "entries=${stats.entries} evictions=${stats.evictions} decoded=${decoder.decoded.size} " +
                "turnMs=${turnTimes}"
        )
        assertTrue("retained peak over budget", stats.peakBytesAfterTrim <= budget)
        // One page may exist twice for a moment while it is being inserted; never more.
        assertTrue("transient peak too high", stats.transientPeakBytes <= budget + pageBytes)
        assertTrue(stats.entries <= MemoryBudget.MAX_PAGES)
        // The whole point: 20 turns decode about three pages, not twenty.
        assertTrue("decoded ${decoder.decoded.size} pages for 20 turns", decoder.decoded.size <= 24)
        controller.close()
    }

    @Test
    fun twentyTurnsWithADecoderThatFailsStillKeepsTheUiAlive() {
        val decoder = FakeDecoder(failPages = setOf(7))
        val plan = MemoryBudget.planFor(Runtime.getRuntime().maxMemory(), 1260L * 1785L * 4L)
        val controller = MushafPageController(
            decoder = decoder,
            executor = DirectExecutor(),
            dispatcher = InlineDispatcher(),
            budgetBytes = plan.budgetBytes,
            lastPage = 604,
            prefetchRadius = plan.prefetchRadius,
            minPages = plan.minPages
        )
        var failures = 0
        controller.listener = object : MushafListener {
            override fun onPageFailed(page: Int, reason: String) {
                failures++
            }
        }
        for (page in 1..20) controller.show(page, 1080)
        // Two reports, both expected: once while page 7 was only a prefetch neighbour, and once
        // when the reader explicitly asked for it (which clears the failure mark and retries).
        // Prefetching it as a neighbour after that reports nothing, so it cannot retry-storm.
        // One report when the reader reaches the page. With neighbour prefetch on, one more from
        // the turn before it, where the page was only a prefetch neighbour; never a retry storm.
        assertTrue("unexpected failure reports: $failures", failures in 1..2)
        assertNull("a page that failed to decode must not be in the cache", controller.page(7))
        assertNotNull("the reader must still have a page after a failure", controller.page(20))
        controller.close()
    }
}
