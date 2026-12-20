/*
 * UNUSED — image-page engine, superseded by QPC text page. Kept for possible printed-page
 * replicas; revisit after editions ship.
 *
 * ٢٠ ديسمبر ٢٠٢٦ — القرار: **مش كود منسي، ده محرك راسم اتغيّر.** بيرسم صفحة مصحف كصورة
 * (bitmap) بسحب وتكبير ولف وكاش وحدود صفحة ما تخرجش، وفوقه `mushaf/core/` (١١ ملف:
 * MushafGeometry · PageTransform · PageTurn · WordHit · PageCache · MemoryBudget · IntegrityCheck).
 * التطبيق مشى على صفحة QPC النصية، فالمحرك ده مش موصول. **ما يتحذفش**: بند «مصاحف متعددة»
 * لسه مفتوح، ولو احتجنا صفحة مطبوعة كصورة (مصحف ممسوح) ده اللي بيرسمها. الحذف قرار بعد
 * ما تنزل الطبعات.
 */
package com.daftari.app.mushaf

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Handler
import android.os.Looper
import android.os.Parcel
import android.os.Parcelable
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.VelocityTracker
import android.view.View
import android.view.animation.DecelerateInterpolator
import com.daftari.app.mushaf.core.CacheStats
import com.daftari.app.mushaf.core.Dispatcher
import com.daftari.app.mushaf.core.FitMode
import com.daftari.app.mushaf.core.MemoryBudget
import com.daftari.app.mushaf.core.MushafGeometry
import com.daftari.app.mushaf.core.MushafListener
import com.daftari.app.mushaf.core.MushafPageController
import com.daftari.app.mushaf.core.PageTransform
import com.daftari.app.mushaf.core.PageTurn
import com.daftari.app.mushaf.core.PageWords
import com.daftari.app.mushaf.core.TurnDecision
import com.daftari.app.mushaf.core.TurnThresholds
import com.daftari.app.mushaf.core.WordHit
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.max

/** Posts controller callbacks to the main thread. */
class HandlerDispatcher(private val handler: Handler = Handler(Looper.getMainLooper())) : Dispatcher {
    override fun dispatch(block: () -> Unit) {
        if (Looper.myLooper() == handler.looper) block() else handler.post(block)
    }
}

/**
 * The mushaf page surface: one printed page, full-bleed, turned by a horizontal swipe, zoomable.
 *
 * It owns no colours, no type and no chrome: it draws page bitmaps and nothing else, so the
 * design system can change underneath it without touching this file. The caller sets
 * [letterboxColor] to whatever the page should sit on, and [pageDescription] to whatever the
 * accessibility label should say.
 *
 * Layout: the page is drawn through one [PageTransform]. Fit, pan clamping and zoom anchoring
 * all live in [MushafGeometry], so "the page never leaves the screen" is one function, tested
 * on the JVM, not a property of each gesture branch.
 */
class MushafView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr), MushafListener {

    // ---- configuration (no design values in this file) ----

    var rtl: Boolean = true
    var fitMode: FitMode = FitMode.PAGE
    var letterboxColor: Int = Color.BLACK
    var zoomMaxOfFit: Float = 3f
    var allowZoomBeyondNatural: Boolean = true
    var doubleTapZoomOfFit: Float = 2.5f
    var pageGapPx: Float = 0f
    var turnThresholds: TurnThresholds = TurnThresholds()
    var pageDescription: (Int) -> String = { it.toString() }

    var onPageChanged: ((Int) -> Unit)? = null
    var onWordTapped: ((WordHit, Int) -> Unit)? = null
    var onPageTap: ((Int) -> Unit)? = null
    var onLoadState: ((CacheStats) -> Unit)? = null

    // ---- engine ----

    private var source: MushafPageSource? = null
    private var controller: MushafPageController? = null
    private var decoder: MushafBitmapDecoder? = null
    private var executor: ExecutorService? = null

    private var pageWidthPx: Int = 1260
    private var pageHeightPx: Int = 1785

    private var currentPage: Int = 1
    private var lastDrawnPage: Int = 0
    private var transform: PageTransform = PageTransform(1f, 0f, 0f)
    private var fitTransform: PageTransform = PageTransform(1f, 0f, 0f)
    private var dragOffset: Float = 0f
    private var animator: ValueAnimator? = null
    private var turning: Boolean = false

    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG).apply {
        isAntiAlias = false
    }

    private enum class DragMode { NONE, PAN, TURN }

    private var dragMode = DragMode.NONE
    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var velocity: VelocityTracker? = null
    private var handoverPx = 0f
    private var edgeAccum = 0f

    private val scaleDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
            cancelAnimator()
            dragMode = DragMode.NONE
            dragOffset = 0f
            invalidate()
            return true
        }

        override fun onScale(detector: ScaleGestureDetector): Boolean {
            val target = transform.scale * detector.scaleFactor
            transform = MushafGeometry.zoomAbout(
                transform, detector.focusX, detector.focusY, target,
                fitTransform.scale, maxScale(), width.toFloat(), height.toFloat(),
                pageWidthPx.toFloat(), pageHeightPx.toFloat()
            )
            invalidate()
            return true
        }
    })

    private val gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent): Boolean = true

        override fun onSingleTapUp(e: MotionEvent): Boolean {
            handleTap(e.x, e.y)
            performClick()
            return true
        }

        override fun onDoubleTap(e: MotionEvent): Boolean {
            val target = MushafGeometry.doubleTapTarget(
                transform, fitTransform, e.x, e.y, doubleTapZoomOfFit, maxScale(),
                width.toFloat(), height.toFloat(), pageWidthPx.toFloat(), pageHeightPx.toFloat()
            )
            animateTransform(target, 220L)
            return true
        }
    })

    init {
        isClickable = true
        isFocusable = true
        handoverPx = 24f * resources.displayMetrics.density
    }

    // ---- lifecycle ----

    /**
     * Attach a pack and start showing [startPage].
     *
     * The decode thread is a single low-priority thread: pages decode in the order they were
     * asked for, and a background decode can never outrun the page the reader is on.
     */
    fun attach(source: MushafPageSource, startPage: Int = 0) {
        detach()
        this.source = source
        val variant = source.variants().lastOrNull()
        if (variant != null && variant.widthPx > 0 && variant.heightPx > 0) {
            pageWidthPx = variant.widthPx
            pageHeightPx = variant.heightPx
        }
        val exec = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "mushaf-decode").apply { priority = Thread.NORM_PRIORITY - 1 }
        }
        executor = exec
        val pageBytes = pageWidthPx.toLong() * pageHeightPx.toLong() * 4L
        val plan = MemoryBudget.planFor(Runtime.getRuntime().maxMemory(), pageBytes)
        val bitmapDecoder = MushafBitmapDecoder(source, plan.perPageBudgetBytes)
        decoder = bitmapDecoder
        val newController = MushafPageController(
            decoder = bitmapDecoder,
            executor = exec,
            dispatcher = HandlerDispatcher(),
            budgetBytes = plan.budgetBytes,
            lastPage = source.pageCount,
            wordSource = source as? com.daftari.app.mushaf.core.WordSource,
            prefetchRadius = plan.prefetchRadius,
            minPages = plan.minPages
        )
        newController.listener = this
        controller = newController
        // ITM-0488: من غير صفحة صريحة، نرجع لآخر موضع حفظه المستخدم.
        val start = if (startPage > 0) startPage else com.daftari.app.mushaf.core.MushafPosition.restore(context, source.pageCount)
        currentPage = start.coerceIn(1, source.pageCount)
        com.daftari.app.mushaf.core.MushafPosition.save(context, currentPage)
        requestPage(currentPage)
        contentDescription = pageDescription(currentPage)
        invalidate()
    }

    fun detach() {
        cancelAnimator()
        controller?.close()
        controller = null
        decoder?.releasePool()
        decoder = null
        executor?.shutdownNow()
        executor = null
        source = null
        dragOffset = 0f
        turning = false
        dragMode = DragMode.NONE
    }

    override fun onDetachedFromWindow() {
        detach()
        super.onDetachedFromWindow()
    }

    fun showPage(page: Int, animate: Boolean = false) {
        val target = page.coerceIn(1, source?.pageCount ?: page)
        if (target == currentPage && dragOffset == 0f) return
        currentPage = target
        com.daftari.app.mushaf.core.MushafPosition.save(context, target)
        dragOffset = 0f
        requestPage(target)
        resetToFit()
        contentDescription = pageDescription(target)
        onPageChanged?.invoke(target)
        if (animate) animateTransform(fitTransform, 180L) else invalidate()
    }

    fun currentPageNumber(): Int = currentPage

    fun metricsSummary(): String = controller?.metrics?.summary(controller?.stats()) ?: "no engine attached"

    // ---- measuring ----

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        fitTransform = MushafGeometry.fit(
            w.toFloat(), h.toFloat(), pageWidthPx.toFloat(), pageHeightPx.toFloat(), fitMode
        )
        transform = MushafGeometry.clampPan(
            transform.takeIf { it.scale > 0f } ?: fitTransform,
            w.toFloat(), h.toFloat(), pageWidthPx.toFloat(), pageHeightPx.toFloat()
        )
        if (w > 0) requestPage(currentPage)
        invalidate()
    }

    private fun maxScale(): Float = MushafGeometry.maxScale(fitTransform.scale, zoomMaxOfFit, allowZoomBeyondNatural)

    private fun resetToFit() {
        if (width == 0) return
        fitTransform = MushafGeometry.fit(
            width.toFloat(), height.toFloat(), pageWidthPx.toFloat(), pageHeightPx.toFloat(), fitMode
        )
        transform = fitTransform
    }

    private fun requestPage(page: Int) {
        if (width <= 0) return
        controller?.show(page, width)
    }

    // ---- drawing ----

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(letterboxColor)
        val stride = width + pageGapPx

        if (dragOffset != 0f) {
            val neighbour = neighbourPage(dragOffset)
            val neighbourOffset = if (dragOffset > 0f) dragOffset - stride else dragOffset + stride
            drawPage(canvas, neighbour, neighbourOffset)
            drawPage(canvas, currentPage, dragOffset)
        } else {
            drawPage(canvas, currentPage, 0f)
        }
    }

    private fun drawPage(canvas: Canvas, page: Int, offsetX: Float) {
        if (page < 1 || page > (source?.pageCount ?: 0)) return
        val bitmap = (controller?.page(page) as? BitmapPage)?.bitmap
        if (bitmap == null || bitmap.isRecycled) {
            // Nothing decoded yet for this page: keep showing the page that was on screen
            // (it is still in the cache) instead of flashing a blank sheet.
            val fallback = (controller?.page(lastDrawnPage) as? BitmapPage)?.bitmap
            if (fallback != null && !fallback.isRecycled && page == currentPage) {
                drawBitmapPage(canvas, fallback, 0f)
            }
            return
        }
        lastDrawnPage = page
        drawBitmapPage(canvas, bitmap, offsetX)
    }

    private fun drawBitmapPage(canvas: Canvas, bitmap: Bitmap, offsetX: Float) {
        canvas.save()
        canvas.translate(transform.tx + offsetX, transform.ty)
        canvas.scale(transform.scale, transform.scale)
        canvas.drawBitmap(bitmap, 0f, 0f, paint)
        canvas.restore()
    }

    private fun neighbourPage(offset: Float): Int {
        // For an Arabic book the next page lies to the left of the current one, so dragging the
        // page to the right reveals the next page. [rtl] flips the mapping for a Latin reader.
        return if (rtl) {
            if (offset > 0f) currentPage + 1 else currentPage - 1
        } else {
            if (offset > 0f) currentPage - 1 else currentPage + 1
        }
    }

    // ---- touch ----

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (source == null) return false
        scaleDetector.onTouchEvent(event)
        gestureDetector.onTouchEvent(event)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                cancelAnimator()
                velocity = VelocityTracker.obtain().also { it.addMovement(event) }
                downX = event.x
                downY = event.y
                lastX = event.x
                lastY = event.y
                dragMode = DragMode.NONE
                dragOffset = 0f
                edgeAccum = 0f
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                dragOffset = 0f
                dragMode = DragMode.NONE
            }

            MotionEvent.ACTION_MOVE -> {
                velocity?.addMovement(event)
                if (scaleDetector.isInProgress) return true
                if (event.pointerCount > 1) return true

                val dx = event.x - lastX
                val dy = event.y - lastY
                val totalDx = event.x - downX
                val totalDy = event.y - downY

                if (dragMode == DragMode.NONE) {
                    if (abs(totalDx) < touchSlop() || abs(totalDx) < abs(totalDy)) {
                        lastX = event.x
                        lastY = event.y
                        return true
                    }
                    dragMode = if (transform.scale > fitTransform.scale * 1.001f) DragMode.PAN else DragMode.TURN
                }

                when (dragMode) {
                    DragMode.PAN -> {
                        val before = transform
                        transform = MushafGeometry.panBy(
                            transform, dx, dy, width.toFloat(), height.toFloat(),
                            pageWidthPx.toFloat(), pageHeightPx.toFloat()
                        )
                        // Pushing past the edge of a zoomed page hands the gesture to a page turn,
                        // so a reader never has to zoom out to reach the next page. The pan is
                        // clamped, so the page itself stays put while the accumulated push grows.
                        val clampedHorizontally = abs(transform.tx - before.tx) < 0.5f
                        if (clampedHorizontally && abs(dx) > 0.5f) {
                            edgeAccum += dx
                            if (abs(edgeAccum) > handoverPx) {
                                dragMode = DragMode.TURN
                                downX = event.x - edgeAccum
                                dragOffset = 0f
                            }
                        } else {
                            edgeAccum = 0f
                        }
                        invalidate()
                    }
                    DragMode.TURN -> {
                        val canMove = canTurnTowards(totalDx)
                        dragOffset = PageTurn.dragOffset(totalDx, canMove)
                        controller?.prefetchTowards(if (PageTurn.directionOf(totalDx, rtl) > 0) 1 else -1)
                        invalidate()
                    }
                    DragMode.NONE -> Unit
                }
                lastX = event.x
                lastY = event.y
            }

            MotionEvent.ACTION_UP -> {
                velocity?.computeCurrentVelocity(1000)
                val vx = velocity?.xVelocity ?: 0f
                velocity?.recycle()
                velocity = null
                if (dragMode == DragMode.TURN) {
                    val decision = PageTurn.resolve(
                        dragOffset, vx, width.toFloat(),
                        canGoNext = currentPage < (source?.pageCount ?: currentPage),
                        canGoPrevious = currentPage > 1,
                        rtl = rtl, thresholds = turnThresholds
                    )
                    settleTurn(decision)
                } else {
                    dragOffset = 0f
                    dragMode = DragMode.NONE
                    invalidate()
                }
            }

            MotionEvent.ACTION_CANCEL -> {
                velocity?.recycle()
                velocity = null
                dragOffset = 0f
                dragMode = DragMode.NONE
                invalidate()
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun touchSlop(): Float = 8f * resources.displayMetrics.density

    private fun canTurnTowards(totalDx: Float): Boolean {
        val direction = PageTurn.directionOf(totalDx, rtl)
        val pageCount = source?.pageCount ?: 1
        return when {
            direction > 0 -> currentPage < pageCount
            direction < 0 -> currentPage > 1
            else -> false
        }
    }

    private fun settleTurn(decision: TurnDecision) {
        val stride = width + pageGapPx
        val target = when (decision) {
            TurnDecision.STAY -> 0f
            TurnDecision.NEXT -> if (rtl) stride else -stride
            TurnDecision.PREVIOUS -> if (rtl) -stride else stride
        }
        if (decision == TurnDecision.STAY) {
            animateOffset(target, 180L) { dragMode = DragMode.NONE }
            return
        }
        turning = true
        animateOffset(target, 200L) {
            val next = when (decision) {
                TurnDecision.NEXT -> (currentPage + 1).coerceAtMost(source?.pageCount ?: currentPage)
                else -> (currentPage - 1).coerceAtLeast(1)
            }
            currentPage = next
            com.daftari.app.mushaf.core.MushafPosition.save(context, next)
            dragOffset = 0f
            dragMode = DragMode.NONE
            turning = false
            requestPage(next)
            resetToFit()
            contentDescription = pageDescription(next)
            onPageChanged?.invoke(next)
            invalidate()
        }
    }

    private fun animateOffset(target: Float, durationMs: Long, onEnd: () -> Unit) {
        cancelAnimator()
        val start = dragOffset
        animator = ValueAnimator.ofFloat(start, target).apply {
            duration = durationMs
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                dragOffset = it.animatedValue as Float
                invalidate()
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    onEnd()
                }
            })
            start()
        }
    }

    private fun animateTransform(target: PageTransform, durationMs: Long) {
        cancelAnimator()
        val start = transform
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = durationMs
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                val f = it.animatedFraction
                transform = PageTransform(
                    start.scale + (target.scale - start.scale) * f,
                    start.tx + (target.tx - start.tx) * f,
                    start.ty + (target.ty - start.ty) * f
                )
                invalidate()
            }
            start()
        }
    }

    private fun cancelAnimator() {
        animator?.cancel()
        animator = null
    }

    private fun handleTap(x: Float, y: Float) {
        val words: PageWords = controller?.wordsFor(currentPage) ?: return
        val bitmap = (controller?.page(currentPage) as? BitmapPage)?.bitmap
        val point = MushafGeometry.toImage(transform, x, y)
        // The decoded bitmap may be sampled smaller than the pack's declared page; the pack's
        // coordinates are always in declared image pixels.
        val factor = if (bitmap != null && bitmap.width > 0) {
            words.imageWidth.toFloat() / bitmap.width.toFloat()
        } else {
            1f
        }
        val hit = words.hitTest(
            point[0] * factor,
            point[1] * factor,
            maxDistancePx = max(6f, words.medianLineHeight * 0.6f)
        )
        if (hit != null) onWordTapped?.invoke(hit, currentPage) else onPageTap?.invoke(currentPage)
    }

    // ---- engine callbacks (already on the main thread via HandlerDispatcher) ----

    override fun onPageReady(page: Int, millis: Long) {
        if (page == currentPage || abs(page - currentPage) == 1) invalidate()
    }

    override fun onPageFailed(page: Int, reason: String) {
        if (page == currentPage) invalidate()
    }

    override fun onWordsReady(page: Int, words: PageWords) {
        if (page == currentPage) invalidate()
    }

    override fun onStateChanged(stats: CacheStats) {
        onLoadState?.invoke(stats)
    }

    // ---- state ----

    override fun onSaveInstanceState(): Parcelable {
        return SavedState(super.onSaveInstanceState(), currentPage)
    }

    override fun onRestoreInstanceState(state: Parcelable?) {
        if (state is SavedState) {
            super.onRestoreInstanceState(state.superState)
            showPage(state.page)
        } else {
            super.onRestoreInstanceState(state)
        }
    }

    private class SavedState : BaseSavedState {
        val page: Int

        constructor(superState: Parcelable?, page: Int) : super(superState) {
            this.page = page
        }

        constructor(source: Parcel) : super(source) {
            page = source.readInt()
        }

        override fun writeToParcel(out: Parcel, flags: Int) {
            super.writeToParcel(out, flags)
            out.writeInt(page)
        }

        companion object {
            @JvmField
            val CREATOR = object : Parcelable.Creator<SavedState> {
                override fun createFromParcel(source: Parcel) = SavedState(source)
                override fun newArray(size: Int) = arrayOfNulls<SavedState>(size)
            }
        }
    }

}
