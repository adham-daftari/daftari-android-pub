package com.daftari.app.mushaf.core

import kotlin.math.max
import kotlin.math.min

/**
 * How the page is laid on the screen: scale plus the top-left of the page in view pixels.
 *
 * All of this is plain arithmetic so it can be tested without a device. The view only ever
 * draws through a [PageTransform] produced here, which is what makes the "the page can
 * never leave the screen" promise a property of one function ([clampPan]) instead of a
 * property of every gesture handler.
 */
data class PageTransform(val scale: Float, val tx: Float, val ty: Float) {
    fun widthOf(imageWidth: Int): Float = imageWidth * scale
    fun heightOf(imageHeight: Int): Float = imageHeight * scale
}

/**
 * PAGE   the whole page fits, letterboxed on the axis that does not bind (default)
 * WIDTH  the page fills the width; if it is taller than the view the extra is pannable
 * COVER  the page fills the view and the overflow is cropped (immersive reading)
 */
enum class FitMode { PAGE, WIDTH, COVER }

object MushafGeometry {

    fun fitScale(viewWidth: Float, viewHeight: Float, imageWidth: Float, imageHeight: Float, mode: FitMode): Float {
        if (viewWidth <= 0f || viewHeight <= 0f || imageWidth <= 0f || imageHeight <= 0f) return 1f
        val byWidth = viewWidth / imageWidth
        val byHeight = viewHeight / imageHeight
        return when (mode) {
            FitMode.PAGE -> min(byWidth, byHeight)
            FitMode.WIDTH -> byWidth
            FitMode.COVER -> max(byWidth, byHeight)
        }
    }

    /** The resting transform for a page: centred on the axis that does not bind. */
    fun fit(
        viewWidth: Float,
        viewHeight: Float,
        imageWidth: Float,
        imageHeight: Float,
        mode: FitMode
    ): PageTransform {
        val scale = fitScale(viewWidth, viewHeight, imageWidth, imageHeight, mode)
        return clampPan(
            PageTransform(scale, (viewWidth - imageWidth * scale) / 2f, (viewHeight - imageHeight * scale) / 2f),
            viewWidth, viewHeight, imageWidth, imageHeight
        )
    }

    /**
     * The rule that keeps the page on screen.
     *
     * If the scaled page is smaller than the view on an axis, it is centred on that axis, so
     * it cannot be dragged towards an edge. If it is larger, the translation is clamped so the
     * page always covers the view on that axis: no gap can appear between a page edge and the
     * screen edge. Together these mean a pan can never reveal the letterbox or push the page
     * out of sight, whatever the gesture did.
     */
    fun clampPan(
        transform: PageTransform,
        viewWidth: Float,
        viewHeight: Float,
        imageWidth: Float,
        imageHeight: Float
    ): PageTransform {
        val scaledWidth = imageWidth * transform.scale
        val scaledHeight = imageHeight * transform.scale
        val tx = if (scaledWidth <= viewWidth) {
            (viewWidth - scaledWidth) / 2f
        } else {
            transform.tx.coerceIn(viewWidth - scaledWidth, 0f)
        }
        val ty = if (scaledHeight <= viewHeight) {
            (viewHeight - scaledHeight) / 2f
        } else {
            transform.ty.coerceIn(viewHeight - scaledHeight, 0f)
        }
        return PageTransform(transform.scale, tx, ty)
    }

    fun panBy(
        transform: PageTransform,
        dx: Float,
        dy: Float,
        viewWidth: Float,
        viewHeight: Float,
        imageWidth: Float,
        imageHeight: Float
    ): PageTransform = clampPan(
        PageTransform(transform.scale, transform.tx + dx, transform.ty + dy),
        viewWidth, viewHeight, imageWidth, imageHeight
    )

    /**
     * Zoom while keeping the page point under the pinch focus still.
     *
     * @param newScale requested scale; clamped into [minScale]..[maxScale] first.
     */
    fun zoomAbout(
        transform: PageTransform,
        focusX: Float,
        focusY: Float,
        newScale: Float,
        minScale: Float,
        maxScale: Float,
        viewWidth: Float,
        viewHeight: Float,
        imageWidth: Float,
        imageHeight: Float
    ): PageTransform {
        val scale = newScale.coerceIn(minScale, maxScale)
        if (transform.scale <= 0f) return transform
        val ratio = scale / transform.scale
        val tx = focusX - (focusX - transform.tx) * ratio
        val ty = focusY - (focusY - transform.ty) * ratio
        return clampPan(PageTransform(scale, tx, ty), viewWidth, viewHeight, imageWidth, imageHeight)
    }

    /**
     * Largest useful scale. Beyond 1:1 of the source image every extra pixel is invented, so
     * [naturalScale] (the scale at which one image pixel is one screen pixel) is the honest
     * limit; the setting is allowed to go past it only when the user asked for a bigger
     * multiplier, and the view reports that it is magnifying when it does.
     */
    fun maxScale(fitScale: Float, zoomMaxOfFit: Float, allowBeyondNatural: Boolean): Float {
        val bySetting = fitScale * zoomMaxOfFit
        return if (allowBeyondNatural) bySetting else max(fitScale, min(bySetting, 1f))
    }

    /** Scale at which the page is drawn 1:1 with its own pixels. */
    fun naturalScale(): Float = 1f

    /** View point to image point (the inverse of the draw transform). */
    fun toImage(transform: PageTransform, viewX: Float, viewY: Float): FloatArray {
        if (transform.scale <= 0f) return floatArrayOf(0f, 0f)
        return floatArrayOf((viewX - transform.tx) / transform.scale, (viewY - transform.ty) / transform.scale)
    }

    /** Image point to view point. */
    fun toView(transform: PageTransform, imageX: Float, imageY: Float): FloatArray =
        floatArrayOf(imageX * transform.scale + transform.tx, imageY * transform.scale + transform.ty)

    fun isAtFit(transform: PageTransform, fit: PageTransform, tolerance: Float = 0.001f): Boolean =
        kotlin.math.abs(transform.scale - fit.scale) <= tolerance * max(1f, fit.scale)

    /**
     * Double-tap target: from fit, go to a comfortable reading zoom; from anything zoomed,
     * come back to fit. The anchor is the tapped point, so the word under the finger stays
     * under the finger.
     */
    fun doubleTapTarget(
        current: PageTransform,
        fit: PageTransform,
        tapX: Float,
        tapY: Float,
        zoomOfFit: Float,
        maxScale: Float,
        viewWidth: Float,
        viewHeight: Float,
        imageWidth: Float,
        imageHeight: Float
    ): PageTransform {
        return if (isAtFit(current, fit)) {
            zoomAbout(current, tapX, tapY, fit.scale * zoomOfFit, fit.scale, maxScale, viewWidth, viewHeight, imageWidth, imageHeight)
        } else {
            fit
        }
    }
}
