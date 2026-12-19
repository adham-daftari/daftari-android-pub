package com.daftari.app.prayer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import com.daftari.app.CrashGuard
import com.daftari.app.R
import java.util.Random

/**
 * ١٩ ديسمبر ٢٠٢٦ — خلفية شاشة الأذان: **مجموعة صور بتتحرك**، مش صورة ساكنة.
 *
 * قرار صاحبه: «مجموعة صور كده لكنها بتتحرك… في كل فرد مجموعة صور مختلفة مع بعض لحد ما
 * الأذان يخلص». فالتنفيذ:
 *  - ٤ صور لكل أذان، بتتبدّل بتلاشي متبادل كل ٩ ثواني.
 *  - كل صورة عليها حركة **كين برنز** بطيئة (تكبير/تصغير ٩٪ على مدى الشريحة كلها) —
 *    حركة واحدة بطول عمر الصورة، مش حركة سريعة بتتكرر.
 *  - الترتيب بيتغير لكل صلاة ولكل يوم (بذرة = يوم السنة + اسم الصلاة).
 *
 * الذاكرة: بندوّر على المقاس اللي هيرسم بيه فعلًا (`inSampleSize`)، وبنسيب صورتين
 * مش أكتر في الذاكرة، واللي بيخرج بيتشال. الأذان بيشتغل على خدمة أمامية، والخلفية دي
 * مش المفروض تكون سبب في تقطيع على موبايل ٢ جيجا.
 *
 * اللي **مش** بيتحرك: التعتيم والنص. التعتيم طبقة لوحدها فوق الصور (في الشاشة)، فتباين
 * النص ثابت من أول ثانية لآخر ثانية.
 */
class AdhanBackdrop @JvmOverloads constructor(c: Context, a: AttributeSet? = null) : FrameLayout(c, a) {

    companion object {
        const val SLOT_MS = 9000L
        const val FADE_MS = 1200L
        const val ZOOM = 0.09f

        /**
         * الصور المتاحة. مكانها `res/drawable-nodpi` مش `assets`: البناء بيمسح
         * `assets` ويحطّ محتوى ريبو `daftari-data` مكانه، فصور الخلفية كانت هتتمسح.
         * رخصها ومصادرها في `res/raw/adhan_bg_manifest.json`.
         */
        val ALL = listOf(
            R.drawable.adhan_bg_dunes_utah,
            R.drawable.adhan_bg_dunes_sunset,
            R.drawable.adhan_bg_dunes_morocco,
            R.drawable.adhan_bg_dunes_jaisalmer,
            R.drawable.adhan_bg_sea_llanddwyn,
            R.drawable.adhan_bg_sea_golden,
            R.drawable.adhan_bg_sky_atacama,
            R.drawable.adhan_bg_cliffs_apostles
        )

        /**
         * مجموعة الصور لكل أذان: مختلفة لكل صلاة، ومختلفة من يوم ليوم.
         * البذرة ثابتة لنفس اليوم والصلاة (فمفيش عشوائية بتغيّر الشاشة وهي مفتوحة)،
         * لكنها بتتغير مع اليوم.
         */
        fun pickFor(prayer: String, dayOfYear: Int, n: Int = 4): List<Int> {
            val seed = dayOfYear.toLong() * 131L + prayer.hashCode().toLong() * 17L
            val rnd = Random(seed)
            val pool = ArrayList(ALL)
            val out = ArrayList<Int>(n)
            while (out.size < n && pool.isNotEmpty()) out.add(pool.removeAt(rnd.nextInt(pool.size)))
            return out
        }
    }

    private var front = ImageView(c).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
    private var back = ImageView(c).apply { scaleType = ImageView.ScaleType.CENTER_CROP; alpha = 0f }
    private val h = Handler(Looper.getMainLooper())
    private var files: List<Int> = emptyList()
    private var at = 0
    private var running = false
    private var tick: Runnable? = null

    init {
        addView(front, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(back, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    /** يبدأ العرض. بينتهي عند `stop()` أو عند خروج الشاشة. */
    fun start(list: List<Int>) {
        if (list.isEmpty()) return
        stop()
        files = list
        at = 0
        running = true
        load(front, files[0])
        kenBurns(front, 0)
        schedule()
    }

    fun stop() {
        running = false
        tick?.let { h.removeCallbacks(it) }
        tick = null
        try { front.animate().cancel(); back.animate().cancel() } catch (e: Throwable) {}
        front.setImageDrawable(null)
        back.setImageDrawable(null)
        back.alpha = 0f
    }

    private fun schedule() {
        val r = Runnable { if (running) step() }
        tick = r
        h.postDelayed(r, SLOT_MS)
    }

    private fun step() {
        if (!running || files.isEmpty()) return
        val next = files[(at + 1) % files.size]
        load(back, next)
        back.alpha = 0f
        kenBurns(back, at + 1)
        back.animate().alpha(1f).setDuration(FADE_MS)
            .setInterpolator(AccelerateDecelerateInterpolator())
            .withEndAction {
                if (!running) return@withEndAction
                // الصورة اللي خرجت بتتشال من الذاكرة فورًا.
                val old = front
                front = back
                back = old
                back.alpha = 0f
                back.setImageDrawable(null)
                at = (at + 1) % files.size
            }
            .start()
        schedule()
    }

    /** حركة بطيئة: تكبير لو الصورة الزوجية، تصغير لو الفردية — ومش بتتكرر. */
    private fun kenBurns(v: ImageView, idx: Int) {
        try {
            v.animate().cancel()
            val zoomIn = idx % 2 == 0
            v.pivotX = v.width * if (idx % 4 < 2) 0.45f else 0.55f
            v.pivotY = v.height * 0.5f
            v.scaleX = if (zoomIn) 1f else 1f + ZOOM
            v.scaleY = if (zoomIn) 1f else 1f + ZOOM
            v.animate()
                .scaleX(if (zoomIn) 1f + ZOOM else 1f)
                .scaleY(if (zoomIn) 1f + ZOOM else 1f)
                .setDuration(SLOT_MS + FADE_MS)
                .setInterpolator(android.view.animation.LinearInterpolator())
                .start()
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    private fun load(v: ImageView, resId: Int) {
        try {
            val w = if (width > 0) width else resources.displayMetrics.widthPixels
            var sample = 1
            while (w > 0 && 1080 / (sample * 2) >= w) sample *= 2
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.RGB_565   // صورة خلفية: نصف الذاكرة، ومفيش شفافية
            }
            val bmp: Bitmap? = BitmapFactory.decodeResource(resources, resId, opts)
            v.setImageBitmap(bmp)
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    override fun onDetachedFromWindow() {
        stop()
        super.onDetachedFromWindow()
    }
}
