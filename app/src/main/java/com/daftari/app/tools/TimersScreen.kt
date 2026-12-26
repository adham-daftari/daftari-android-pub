package com.daftari.app.tools

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import com.daftari.app.CrashGuard
import com.daftari.app.R
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.prayer.PrayerEngine
import com.daftari.app.ui.design.Ui
import java.time.LocalDate
import java.util.Date

/**
 * وحدة «المؤقتات»: عدّاد تنازلي للصلاة القادمة، وقايمة المواقيت الستة مع الوقت المتبقي لكل واحد،
 * وزر «إيقاف كل المؤقتات» بيلغي إشعار الشريط المستمر فعلًا (مش زر شكلي).
 * كل الأوقات من PrayerEngine (حساب فلكي محلي)، ومفيش أي حكم شرعي هنا.
 */
class TimersScreen : ToolScreen() {
    override val screenTitle = "المؤقتات"

    private val handler = Handler(Looper.getMainLooper())
    private var tick: Runnable? = null
    private var bigTv: TextView? = null
    private var nextTv: TextView? = null
    private val rowTvs = LinkedHashMap<String, TextView>()

    override fun render(ctx: Context, col: LinearLayout) {
        this.col = col
        col.addView(Ui.muted(ctx, "عدّاد للصلاة القادمة ووقت متبقٍّ لكل ميقات، محسوبة من مواقيتك المحفوظة على الجهاز. الإيقاف بيلغي إشعار الشريط المستمر."))

        val card = Ui.card(ctx, true)
        card.gravity = Gravity.CENTER_HORIZONTAL
        bigTv = Ui.heading(ctx, "—").apply {
            textSize = 34f
            gravity = Gravity.CENTER
        }
        nextTv = Ui.muted(ctx, "—").apply { gravity = Gravity.CENTER }
        card.addView(nextTv)
        card.addView(bigTv)
        col.addView(card)

        val list = Ui.card(ctx)
        list.addView(Ui.heading(ctx, "المواقيت · " + PrayerEngine.cityLabel(Prefs(ctx))))
        for (k in ORDER) {
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, T.dp(ctx, 8), 0, T.dp(ctx, 8))
            }
            row.addView(Ui.body(ctx, k, 15f), LinearLayout.LayoutParams(0, -2, 1f))
            val left = Ui.muted(ctx, "—")
            rowTvs[k] = left
            row.addView(left)
            list.addView(row)
            list.addView(Ui.divider(ctx))
        }
        col.addView(list)

        col.addView(Ui.buttonSecondary(ctx, "إيقاف كل المؤقتات") {
            try {
                handler.removeCallbacksAndMessages(null)
                ctx.getSystemService(android.app.NotificationManager::class.java)
                    .cancel(com.daftari.app.prayer.PrayerPlus.NID_BAR)
                val p = Prefs(ctx); p.barOn = false
                T.toast(ctx, "اتوقّف العدّاد وإشعار الشريط المستمر.")
                refresh()
            } catch (e: Throwable) { CrashGuard.log(e); T.toast(ctx, "تعذّر الإيقاف الآن.") }
        })

        start()
    }

    // ٢٦ ديسمبر ٢٠٢٦ — **التحديث كل دقيقة مش كل ثانية.** العرض بدقايق (`h:mm`)، فالتحديث
    // كل ثانية بيعيد كتابة نفس النص في ٨ TextViews من غير ما الحاجة المعروضة تتغيّر.
    // والأهم: `uiautomator dump` بيستنى نافذة ساكنة، والنافذة دي ما بتسكنش — جولة r618s
    // (شارد ٣) فشلت ٧ محاولات بـ«ERROR: could not get idle state» والشجرة ما اتاخدتش
    // خالص، وتجميد العملية (SIGSTOP) فشل برضه لأن الـdump محتاج التطبيق يرد. الدليل في
    // `dump-errors.txt` جوه آرتيفاكت الشارد. التحديث بقى على أول الدقيقة الجاية، فباقي
    // الدقيقة النافذة ساكنة والقياس ممكن.
    private fun start() {
        stop()
        val r = object : Runnable {
            override fun run() {
                refresh()
                handler.postDelayed(this, msToNextMinute())
            }
        }
        tick = r
        handler.post(r)
    }

    /** الميلي ثانية الباقية لأول الدقيقة الجاية (+ هامش صغير عشان ما نصحاش قبل الحد). */
    private fun msToNextMinute(): Long {
        val now = System.currentTimeMillis()
        return 60_000L - (now % 60_000L) + 250L
    }

    private fun stop() { tick?.let { handler.removeCallbacks(it) }; tick = null }

    private fun refresh() {
        val ctx = context ?: return
        try {
            val prefs = Prefs(ctx)
            val today = LocalDate.now()
            val times = PrayerEngine.timesFor(prefs, today)
            val tomorrow = PrayerEngine.timesFor(prefs, today.plusDays(1))
            val now = Date().time
            var nextName: String? = null
            var nextAt = 0L
            for (k in ORDER) {
                val d = times[k] ?: continue
                val at = if (k == "الشروق") d.time else PrayerEngine.dateWithOffset(prefs, k, d).time
                val left = at - now
                rowTvs[k]?.text = if (left > 0) fmtLeft(left) else "دخل"
                if (left > 0 && (nextName == null || at < nextAt)) { nextName = k; nextAt = at }
            }
            if (nextName == null) {
                // كله عدّى: الفجر بكرة هو القادم
                tomorrow["الفجر"]?.let { nextName = "الفجر (بكرة)"; nextAt = it.time }
            }
            if (nextAt > 0) {
                nextTv?.text = "القادم: " + (nextName ?: "")
                bigTv?.text = fmtLeft(nextAt - now)
            } else {
                bigTv?.text = "—"
                nextTv?.text = "تعذّر حساب الميقات"
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    /** الوقت المتبقي بأرقام معزولة (LRI/PDI) عشان ما تتقلبش داخل النص العربي. */
    private fun fmtLeft(ms: Long): String {
        val total = ms / 60_000L
        val h = total / 60
        val m = total % 60
        fun n(v: Long) = "\u2066" + U.digits("$v") + "\u2069"
        return when {
            h > 0 && m > 0 -> n(h) + ":" + (if (m < 10) "0" else "") + n(m)
            h > 0 -> n(h) + ":00"
            else -> "0:" + (if (m < 10) "0" else "") + n(m)
        }
    }

    override fun onDestroyView() { stop(); super.onDestroyView() }

    companion object {
        val ORDER = listOf("الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء")
    }
}
