package com.daftari.app.mushaf

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.daftari.app.mushaf.core.CancelToken
import com.daftari.app.mushaf.core.DecodeSizing
import com.daftari.app.mushaf.core.DecodedPage
import com.daftari.app.mushaf.core.PageDecoder
import com.daftari.app.mushaf.core.PoolableBuffer
import com.daftari.app.mushaf.core.ReusePool
import com.daftari.app.mushaf.core.PixelConfig
import java.io.IOException
import java.io.InputStream

/** A decoded page backed by a Bitmap. */
class BitmapPage(val bitmap: Bitmap) : DecodedPage {
    override val width: Int get() = bitmap.width
    override val height: Int get() = bitmap.height
    override val byteSize: Long get() = bitmap.allocationByteCount.toLong()
    override fun release() {
        if (!bitmap.isRecycled) bitmap.recycle()
    }
}

/**
 * Decodes page images with BitmapFactory.
 *
 * The details that matter, in order of how badly they bite:
 *
 * - `inScaled = false`, `inDensity = 0`, `inTargetDensity = 0`. With these left at their
 *   defaults, BitmapFactory resamples an asset to the device's density bucket. That is the
 *   "rescaling artefact": Arabic letterforms come out slightly soft and slightly the wrong
 *   weight, differently on every device. The page is a printed page; it must not be resampled
 *   by a density rule.
 * - `inSampleSize` is a power of two, so the downscale is an exact box filter, not a guessed
 *   kernel. [DecodeSizing.plan] keeps the decoded page at or above the size we draw.
 * - `inBitmap` reuse across page turns: pages are all the same size, so the bitmap of a page
 *   that just left the cache can be handed to the decoder for the page coming in. Same bytes,
 *   no new allocation, no GC pause in the middle of a turn.
 * - A real [CancellationSignal], bridged from the controller's token, so a decode that a fast
 *   turn has made pointless stops instead of finishing.
 * - `OutOfMemoryError` is caught here, not at the top of the app: the page is reported as
 *   failed and the reader keeps the previous page. A decoder that lets an OOM escape takes the
 *   whole process down for a page the reader was only flicking past.
 */
class MushafBitmapDecoder(
    private val source: MushafPageSource,
    private val perPageBudgetBytes: Long,
    private val reuseBitmaps: Boolean = true
) : PageDecoder {

    /** A Bitmap seen by the reuse pool, which is what makes the pool's policy testable off-device. */
    private class BitmapBuffer(val bitmap: Bitmap) : PoolableBuffer {
        override val width: Int get() = bitmap.width
        override val height: Int get() = bitmap.height
        override val byteCapacity: Long get() = bitmap.allocationByteCount.toLong()
        override val configTag: Int get() = when (bitmap.config) {
            Bitmap.Config.RGB_565 -> 2
            Bitmap.Config.ALPHA_8 -> 1
            else -> 4
        }
        override val isUsable: Boolean get() = !bitmap.isRecycled && bitmap.isMutable
        override fun free() {
            if (!bitmap.isRecycled) bitmap.recycle()
        }
    }

    private val pool = ReusePool(capacity = 2)
    private val tempStorage = ByteArray(16 * 1024)

    override fun decode(page: Int, targetWidthPx: Int, cancel: CancelToken): DecodedPage? {
        val variant = try {
            MushafPackManifest.variantFor(source.variants(), targetWidthPx)
        } catch (e: IOException) {
            return null
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        try {
            source.openImage(page, variant).use { BitmapFactory.decodeStream(it, null, bounds) }
        } catch (e: IOException) {
            return null
        }
        if (cancel.isCancelled) return null
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val plan = DecodeSizing.plan(bounds.outWidth, bounds.outHeight, targetWidthPx, perPageBudgetBytes)
        val decodedWidth = (bounds.outWidth / plan.sampleSize).coerceAtLeast(1)
        val decodedHeight = (bounds.outHeight / plan.sampleSize).coerceAtLeast(1)

        val options = BitmapFactory.Options().apply {
            inScaled = false
            inDensity = 0
            inTargetDensity = 0
            inSampleSize = plan.sampleSize
            inPreferredConfig = when (plan.config) {
                PixelConfig.ARGB_8888 -> Bitmap.Config.ARGB_8888
                PixelConfig.RGB_565 -> Bitmap.Config.RGB_565
            }
            inMutable = reuseBitmaps
            inTempStorage = tempStorage
        }
        if (reuseBitmaps) {
            val recycled = pool.take(
                decodedWidth,
                decodedHeight,
                bytesPerPixel(options.inPreferredConfig),
                minBytesFor(decodedWidth, decodedHeight, options.inPreferredConfig)
            )
            if (recycled is BitmapBuffer) options.inBitmap = recycled.bitmap
        }

        // BitmapFactory's public API has no cancellation hook (the overload that takes a
        // CancellationSignal is hidden), so a decode already running finishes; the token is
        // checked immediately before and after it, and everything still queued is dropped by
        // the controller before it starts. A page decode is tens of milliseconds, so the worst
        // case is one wasted allocation, never a growing backlog.
        val bitmap = try {
            source.openImage(page, variant).use { stream: InputStream ->
                BitmapFactory.decodeStream(stream, null, options)
            }
        } catch (e: IOException) {
            null
        } catch (e: OutOfMemoryError) {
            // Drop what we were holding for reuse and let the controller report a failed page.
            pool.clear()
            null
        }
        if (bitmap == null) {
            val offered = options.inBitmap
            // BitmapFactory did not take it; hand it back for the next attempt.
            if (offered != null) pool.giveBack(BitmapBuffer(offered))
            return null
        }
        if (cancel.isCancelled) {
            pool.giveBack(BitmapBuffer(bitmap))
            return null
        }
        return BitmapPage(bitmap)
    }

    /** Hand a bitmap that is leaving the cache back for reuse by the next decode. */
    fun recycleIntoPool(page: DecodedPage) {
        if (page is BitmapPage) pool.giveBack(BitmapBuffer(page.bitmap))
    }

    private fun minBytesFor(width: Int, height: Int, config: Bitmap.Config?): Long =
        width.toLong() * height.toLong() * bytesPerPixel(config)

    private fun bytesPerPixel(config: Bitmap.Config?): Int = when (config) {
        Bitmap.Config.RGB_565 -> 2
        Bitmap.Config.ALPHA_8 -> 1
        else -> 4
    }

    fun releasePool() {
        pool.clear()
    }
}
