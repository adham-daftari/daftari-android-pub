package com.daftari.app.prayer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.AttributeSet
import android.util.Log
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.FrameLayout
import android.view.View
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

        /** سطر القياس اللي الـCI بيقراه. رقم مش مقاس = مش موجود. */
        const val TAG = "DAFTARI_ADHAN"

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

    // ١٩ ديسمبر ٢٠٢٦: الخلفيات زخرفية — بتتعلّم للوصول ككده بدل ما تتقري كصور بلا وصف.
    private var front = ImageView(c).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    private var back = ImageView(c).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP; alpha = 0f
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    private val h = Handler(Looper.getMainLooper())
    private var files: List<Int> = emptyList()
    private var at = 0
    private var running = false
    private var tick: Runnable? = null
    private var t0 = 0L
    private var swaps = 0
    private var firstLogged = false
    private var liveBytes = 0L
    private val bytesOf = HashMap<ImageView, Long>()
    /** فكّ الترميز بره الخيط الرئيسي. صف واحد: الترتيب مضمون ومفيش تنافس على الذاكرة. */
    private val dec = java.util.concurrent.Executors.newSingleThreadExecutor { r ->
        Thread(r, "adhan-decode").apply { isDaemon = true; priority = Thread.NORM_PRIORITY - 1 }
    }
    /** الصور الجاهزة قبل ميعادها: المفتاح رقم الشريحة. */
    private val ready = HashMap<Int, Bitmap>()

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
        swaps = 0
        firstLogged = false
        liveBytes = 0L
        t0 = SystemClock.elapsedRealtime()
        running = true
        // ١٩ ديسمبر ٢٠٢٦: الصورة الأولى كانت بتتفكّ على الخيط الرئيسي (٤٣ مللي) — بالظبط
        // في اللحظة اللي الشاشة لازم تبان فيها سلسة. بقت تتفكّ بره، والحركة والتبديل
        // بيبدأوا أول ما توصل، والـ٩ ثواني بعدها بتتفكّ فيها اللي بعدها قبل ميعادها.
        decodeAsync(0) { bmp, ms ->
            if (!running) return@decodeAsync
            val t = SystemClock.elapsedRealtime()
            show(front, bmp)
            Log.i(TAG, "slot=0 decode_ms=$ms main_ms=" + (SystemClock.elapsedRealtime() - t) +
                    " bytes=$liveBytes size=" + width + "x" + height)
            kenBurns(front, 0)
            prefetch(1)
            schedule()
        }
    }

    /** بتفكّ صورة الشريحة دي بره الخيط الرئيسي وبتنادي على الرئيسي لما تخلص. */
    private fun decodeAsync(slot: Int, then: (Bitmap?, Long) -> Unit) {
        if (files.isEmpty()) return
        val i = ((slot % files.size) + files.size) % files.size
        val resId = files[i]
        try {
            dec.execute {
                val t = SystemClock.elapsedRealtime()
                val bmp = decode(resId)
                val ms = SystemClock.elapsedRealtime() - t
                Log.i(TAG, "decode slot=" + slot + " ms=" + ms)
                h.post { then(bmp, ms) }
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    /** بتحضّر صورة الشريحة الجاية بدري — الشريحة ٩ ثواني، فالفكّ بيخلص قبل ميعادها بكتير. */
    private fun prefetch(slot: Int) {
        if (!running || files.isEmpty()) return
        val i = ((slot % files.size) + files.size) % files.size
        if (ready.containsKey(i)) return
        decodeAsync(slot) { bmp, _ ->
            if (!running || bmp == null) return@decodeAsync
            ready[i] = bmp
        }
    }

    /** بينده من الشاشة أول ما أول إطار يتصوّر فعلًا. */
    fun markFirstFrame() {
        if (firstLogged) return
        firstLogged = true
        if (t0 > 0) Log.i(TAG, "first_frame_ms=" + (SystemClock.elapsedRealtime() - t0))
    }

    fun stop() {
        running = false
        tick?.let { h.removeCallbacks(it) }
        tick = null
        try { front.animate().cancel(); back.animate().cancel() } catch (e: Throwable) {}
        front.setImageDrawable(null)
        back.setImageDrawable(null)
        back.alpha = 0f
        for (b in ready.values) try { b.recycle() } catch (e: Throwable) {}
        ready.clear()
        try { (dec as? java.util.concurrent.ThreadPoolExecutor)?.queue?.clear() } catch (e: Throwable) {}
        bytesOf.clear()
        liveBytes = 0L
    }

    private fun schedule() {
        val r = Runnable { if (running) step() }
        tick = r
        h.postDelayed(r, SLOT_MS)
    }

    private fun step() {
        if (!running || files.isEmpty()) return
        val idx = (at + 1) % files.size
        val bmp = ready.remove(idx)
        if (bmp == null) {
            // مش جاهزة؟ بنستنى شوية **من غير** ما نفكّ على الرئيسي. الصورة الحالية
            // فاضلة معروضة، فمفيش فراغ ولا تقطيع.
            prefetch(at + 1)
            tick?.let { h.removeCallbacks(it) }
            val r = Runnable { if (running) step() }
            tick = r
            h.postDelayed(r, 150)
            return
        }
        val t = SystemClock.elapsedRealtime()
        show(back, bmp)
        swaps++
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
                liveBytes -= (bytesOf[old] ?: 0L)
                bytesOf[old] = 0L
                at = (at + 1) % files.size
            }
            .start()
        Log.i(TAG, "swap=" + swaps + " main_ms=" + (SystemClock.elapsedRealtime() - t) +
                " bytes=" + liveBytes + " ready_bytes=" + readyBytes() +
                " at_ms=" + (t - t0) + " prefetched=true")
        prefetch(at + 2)
        schedule()
    }

    /** حركة بطيئة: تكبير لو الصورة الزوجية، تصغير لو الفردية — ومش بتتكرر. */
    private fun kenBurns(v: ImageView, idx: Int) {
        // الصورة الأولى بتتحرك قبل ما الـlayout يخلص، فالعرض لسه صفر و pivot بيروح
        // على الركن الشمال. بنستنى القياس الأول عشان الحركة تطلع من نص الصورة.
        if (v.width == 0) { v.post { kenBurns(v, idx) }; return }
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

    /** فكّ الترميز — بيتنادى من خيط الخلفية بس. */
    private fun decode(resId: Int): Bitmap? = try {
        val w = if (width > 0) width else resources.displayMetrics.widthPixels
        var sample = 1
        while (w > 0 && 1080 / (sample * 2) >= w) sample *= 2
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565   // صورة خلفية: نصف الذاكرة، ومفيش شفافية
        }
        BitmapFactory.decodeResource(resources, resId, opts)
    } catch (e: Throwable) { CrashGuard.log(e); null }

    /** بايتات الصور المحضّرة اللي لسه في الذاكرة (مش معروضة). */
    private fun readyBytes(): Long {
        var n = 0L
        for (b in ready.values) n += b.allocationByteCount.toLong()
        return n
    }

    /** تركيب صورة على View — الخيط الرئيسي بس. */
    private fun show(v: ImageView, bmp: Bitmap?) {
        v.setImageBitmap(bmp)
        val b = (bmp?.allocationByteCount ?: 0).toLong()
        liveBytes -= (bytesOf[v] ?: 0L)
        bytesOf[v] = b
        liveBytes += b
    }

    override fun onDetachedFromWindow() {
        stop()
        super.onDetachedFromWindow()
    }
}
