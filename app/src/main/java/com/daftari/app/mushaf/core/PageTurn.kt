package com.daftari.app.mushaf.core

import kotlin.math.abs
import kotlin.math.sign

/**
 * Page-turn decisions for a fixed printed layout.
 *
 * The mushaf is turned page by page, not scrolled: a printed page is a unit with its own
 * margins, line count, page number and surah headers, and the app's navigation (juz, hizb,
 * khatma progress, bookmark) is expressed in pages. Continuous scroll would turn the page
 * into a slice of a long strip: the hit-test would have to know where the page boundary is
 * inside the strip, zoom anchoring would drift at the seams, and the cache would have to hold
 * either one enormous texture or a stream of partial decodes. Horizontal paging keeps the
 * working set at three pages and keeps every gesture in page coordinates.
 *
 * Direction is RTL: in an Arabic book the next page is the one on the left, so dragging to the
 * right brings it in. [rtl] flips this, and the whole engine reads the direction from here.
 */
data class TurnThresholds(
    /** Fraction of the view width a drag must cross to commit a turn. */
    val commitFraction: Float = 0.3f,
    /** A flick faster than this commits even when the drag is short. */
    val flingVelocityPxPerSecond: Float = 900f
)

enum class TurnDecision { STAY, NEXT, PREVIOUS }

object PageTurn {

    /** +1 means the next page, -1 the previous one. */
    fun directionOf(dragDx: Float, rtl: Boolean): Int {
        if (dragDx == 0f) return 0
        val towardsNext = if (rtl) dragDx > 0f else dragDx < 0f
        return if (towardsNext) 1 else -1
    }

    /**
     * @param dragDx total horizontal drag of the gesture, in view pixels
     * @param velocityX velocity at release, view pixels per second, same sign convention as dragDx
     */
    fun resolve(
        dragDx: Float,
        velocityX: Float,
        viewWidth: Float,
        canGoNext: Boolean,
        canGoPrevious: Boolean,
        rtl: Boolean,
        thresholds: TurnThresholds = TurnThresholds()
    ): TurnDecision {
        if (viewWidth <= 0f) return TurnDecision.STAY
        val direction = directionOf(dragDx, rtl)
        if (direction == 0) return TurnDecision.STAY
        val allowed = if (direction > 0) canGoNext else canGoPrevious
        if (!allowed) return TurnDecision.STAY

        val pastCommit = abs(dragDx) >= viewWidth * thresholds.commitFraction
        val flicked = abs(velocityX) >= thresholds.flingVelocityPxPerSecond &&
            sign(velocityX) == sign(dragDx)
        if (!pastCommit && !flicked) return TurnDecision.STAY
        return if (direction > 0) TurnDecision.NEXT else TurnDecision.PREVIOUS
    }

    /**
     * Resistance at the first and last page, so the gesture reports that there is nothing
     * there instead of pretending a turn is coming.
     */
    fun rubberBand(dragDx: Float, canMove: Boolean, resistance: Float = 0.22f): Float =
        if (canMove) dragDx else dragDx * resistance

    /**
     * Where the outgoing page sits while the user drags: 0 at rest, ±viewWidth when the turn
     * is complete. The neighbour is drawn at `offset ∓ stride`.
     */
    fun dragOffset(dragDx: Float, canMove: Boolean, resistance: Float = 0.22f): Float =
        rubberBand(dragDx, canMove, resistance)

    /** True when the page shown under the finger has moved far enough to be replaced on release. */
    fun commitsOnRelease(offset: Float, viewWidth: Float, thresholds: TurnThresholds = TurnThresholds()): Boolean =
        viewWidth > 0f && abs(offset) >= viewWidth * thresholds.commitFraction

    /**
     * Pages to keep decoded around the current page. The neighbour in the direction of travel
     * is the one that matters, but both are cheap enough to hold and the back-and-forth reading
     * pattern (checking a word against the previous page) makes the trailing one worth it.
     */
    fun preloadPages(current: Int, lastPage: Int, radius: Int, towards: Int = 0): List<Int> {
        val out = ArrayList<Int>(radius * 2 + 1)
        for (distance in 0..radius) {
            if (distance == 0) {
                if (current in 1..lastPage) out.add(current)
                continue
            }
            val forward = current + distance * (if (towards < 0) -1 else 1)
            val backward = current - distance * (if (towards < 0) -1 else 1)
            if (forward in 1..lastPage) out.add(forward)
            if (backward in 1..lastPage) out.add(backward)
        }
        return out
    }

    fun nextPage(current: Int, lastPage: Int, rtl: Boolean): Int = (current + 1).coerceAtMost(lastPage)

    fun previousPage(current: Int): Int = (current - 1).coerceAtLeast(1)
}
