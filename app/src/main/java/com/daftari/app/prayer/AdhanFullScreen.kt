package com.daftari.app.prayer

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.daftari.app.CrashGuard
import com.daftari.app.R
import com.daftari.app.data.Prefs
import java.time.LocalDate
import java.util.Locale

/**
 * ١٩ ديسمبر ٢٠٢٦ — شاشة الأذان الكاملة.
 *
 * الخلفية **حيّة**: مجموعة صور بتتبدّل بتلاشي مع كين برنز (`AdhanBackdrop`) طول ما الأذان شغال.
 * **النص ثابت مش بيتحرك**: اسم الصلاة والوقت والتاريخ مكانهم واحد من أول ثانية لآخر ثانية،
 * والتعتيم طبقة لوحدها فوق الصور فتباينه ثابت مع كل صورة.
 *
 * الأرقام **لاتينية** في كل الشاشة (قاعدة صاحبه)، والهجري **أم القرى** من `UmmAlQura`
 * — ولو التاريخ برّه المدى المدعوم بتظهر السطر الميلادي لوحده، مش تخمين.
 *
 * الشاشة دي بتظهر في الصامت وعدم الإزعاج برضه؛ اللي بيتكتم هو الصوت (`AdhanRing`).
 */
class AdhanFullScreen : Activity() {

    companion object {
        const val EXTRA_PRAYER = "prayer"
        const val EXTRA_TIME = "time"
        const val EXTRA_DURATION = "duration_ms"
        private val AR_DAYS = arrayOf("الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت", "الأحد")
        private val AR_MONTHS = arrayOf("يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
            "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر")

        fun intent(ctx: Context, prayer: String): Intent =
            Intent(ctx, AdhanFullScreen::class.java).putExtra(EXTRA_PRAYER, prayer)
    }

    private var backdrop: AdhanBackdrop? = null
    private val h = Handler(Looper.getMainLooper())
    private var ticker: Runnable? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            // setShowWhenLocked/setTurnScreenOn من API 27؛ minSdk عندنا 26 فالحراسة لازمة.
            if (android.os.Build.VERSION.SDK_INT >= 27) {
                setShowWhenLocked(true)
                setTurnScreenOn(true)
            } else {
                @Suppress("DEPRECATION")
                window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
            }
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            window.statusBarColor = Color.BLACK
            window.navigationBarColor = Color.BLACK
        } catch (e: Throwable) { CrashGuard.log(e) }

        val prayer = intent?.getStringExtra(EXTRA_PRAYER) ?: "الصلاة"
        val ctx = this
        val root = FrameLayout(ctx)

        // ١) الخلفية المتحركة
        val bg = AdhanBackdrop(ctx)
        backdrop = bg
        root.addView(bg, FrameLayout.LayoutParams(-1, -1))

        // ٢) التعتيم — طبقة ثابتة فوق الصور، مش بتتحرك ولا بتتلاشى معاها.
        val scrim = View(ctx).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xC0000000.toInt(), 0x00000000, 0x00000000, 0x70000000, 0xF0000000.toInt()))
        }
        root.addView(scrim, FrameLayout.LayoutParams(-1, -1))

        // ٣) النص — ثابت في مكانه
        val block = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), 0, dp(24), dp(56))
        }
        val time = intent?.getStringExtra(EXTRA_TIME) ?: timeOf(prayer)
        block.addView(label(ctx, prayer, 46f, 0xFFF7F4ED.toInt(), bold = true, face = R.font.amiri_bold))
        block.addView(label(ctx, time, 22f, 0xFFD8B23A.toInt(), face = R.font.cairo))
        block.addView(label(ctx, "حان الآن وقت صلاة " + prayer, 17f, 0xFFEDE9E0.toInt(), face = R.font.cairo, top = 6))
        val today = LocalDate.now()
        block.addView(label(ctx, gregorian(today), 15f, 0xFFD2CEC6.toInt(), face = R.font.cairo, top = 10))
        val hij = UmmAlQura.formatAr(today.toEpochDay())
        if (hij.isNotEmpty()) block.addView(label(ctx, hij, 15f, 0xFFD2CEC6.toInt(), face = R.font.cairo, top = 2))
        root.addView(block, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))

        // ٤) إيقاف — الشاشة مش بتقفل الأذان، بس بتسمح بإنهائه
        val stop = TextView(ctx).apply {
            text = "إيقاف"
            textSize = 15f
            setTextColor(0xFFEDE9E0.toInt())
            setPadding(dp(18), dp(10), dp(18), dp(10))
            setOnClickListener { finish() }
        }
        root.addView(stop, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END).apply {
            topMargin = dp(28); marginEnd = dp(18)
        })

        setContentView(root)

        // قياس أول إطار معروض فعلًا. «الـonCreate خلص» مش دليل إن حاجة اترسمت.
        try {
            root.viewTreeObserver.addOnDrawListener(
                object : android.view.ViewTreeObserver.OnDrawListener {
                    override fun onDraw() {
                        bg.markFirstFrame()
                        root.post {
                            try { root.viewTreeObserver.removeOnDrawListener(this) } catch (e: Throwable) {}
                        }
                    }
                })
        } catch (e: Throwable) { CrashGuard.log(e) }

        val list = AdhanBackdrop.pickFor(prayer, today.dayOfYear, 4)
        bg.post { bg.start(list) }

        // ٥) تقفل لما الأذان يخلص (أو بعد سقف زمني) — الشاشة بتتبع الصوت مش الساعة.
        // المدة: من الـintent لو جاية، وإلا من اللي المشغّل كتبه لما بدأ (المسار الحقيقي).
        var planned = intent?.getLongExtra(EXTRA_DURATION, 0L) ?: 0L
        if (planned <= 0L) planned = try { Prefs(this).lastAdhanDurMs } catch (e: Throwable) { 0L }
        // سطر القياس: المدة اللي وصلت فعلًا. من غير السطر ده بنخمّن ليه الشاشة قفلت.
        android.util.Log.i(AdhanBackdrop.TAG, "screen_start prayer=" + prayer + " duration_ms=" + planned)
        val started = System.currentTimeMillis()
        val capMs = 10 * 60_000L
        ticker = object : Runnable {
            override fun run() {
                try {
                    val elapsed = System.currentTimeMillis() - started
                    // لو المدة معلومة (طول ملف الأذان) الشاشة بتقفل عندها. غير كده بتتبع
                    // الصوت: بتقفل بعد ما التشغيل يخلص، مش بعد الساعة.
                    // لو المشغّل كتب المدة بعد ما الشاشة فتحت، بنقراها دلوقتي (سباق طبيعي:
                    // الشاشة بتفتح مع بداية التشغيل).
                    if (planned <= 0L) planned = try { Prefs(this@AdhanFullScreen).lastAdhanDurMs } catch (e: Throwable) { 0L }
                    val done = if (planned > 0) elapsed > planned + 2_000L
                               else (!AdhanPlayService.isPlaying() && elapsed > 6_000L) || elapsed > capMs
                    if (done) {
                        android.util.Log.i(AdhanBackdrop.TAG, "screen_close elapsed_ms=" + elapsed + " planned=" + planned)
                        finish(); return
                    }
                } catch (e: Throwable) { CrashGuard.log(e) }
                h.postDelayed(this, 1_000L)
            }
        }
        ticker?.let { h.postDelayed(it, 1_000L) }
    }

    override fun onDestroy() {
        ticker?.let { h.removeCallbacks(it) }
        ticker = null
        try { backdrop?.stop() } catch (e: Throwable) { CrashGuard.log(e) }
        super.onDestroy()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun label(c: Context, t: String, size: Float, color: Int,
                      bold: Boolean = false, face: Int? = null, top: Int = 0): TextView =
        TextView(c).apply {
            text = t
            textSize = size
            setTextColor(color)
            gravity = Gravity.CENTER
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            textDirection = View.TEXT_DIRECTION_RTL
            if (top > 0) setPadding(0, dp(top), 0, 0)
            try {
                if (face != null) typeface = resources.getFont(face)
                else if (bold) setTypeface(typeface, Typeface.BOLD)
            } catch (e: Throwable) { CrashGuard.log(e) }
        }

    /** «السبت 19 ديسمبر 2026» — أرقام لاتينية. */
    private fun gregorian(d: LocalDate): String {
        val day = AR_DAYS[d.dayOfWeek.value - 1]
        return day + " " + d.dayOfMonth + " " + AR_MONTHS[d.monthValue - 1] + " " + d.year
    }

    /** وقت الصلاة بأرقام لاتينية من محرّك المواقيت؛ لو مش متاح، سلسلة فاضية مش رقم مخترع. */
    private fun timeOf(prayer: String): String = try {
        val t = PrayerEngine.timesFor(Prefs(this), LocalDate.now())[prayer]
        if (t == null) "" else {
            val c = java.util.Calendar.getInstance().apply { time = t }
            val hh = c.get(java.util.Calendar.HOUR_OF_DAY)
            val mm = c.get(java.util.Calendar.MINUTE)
            val suffix = if (hh < 12) "ص" else "م"
            val h12 = if (hh % 12 == 0) 12 else hh % 12
            String.format(Locale.ROOT, "%d:%02d %s", h12, mm, suffix)
        }
    } catch (e: Throwable) { CrashGuard.log(e); "" }
}
