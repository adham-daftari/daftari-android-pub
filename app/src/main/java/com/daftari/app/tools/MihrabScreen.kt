package com.daftari.app.tools

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.widget.LinearLayout
import com.daftari.app.CrashGuard
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.prayer.PrayerEngine
import com.daftari.app.ui.design.Ui
import com.daftari.app.ui.home.Mihrab
import com.daftari.app.ui.home.MihrabView
import java.time.LocalDate
import java.util.Date

/**
 * شاشة «المحراب» (البند ٢ من قسم «ضياء»، ملحق v14).
 *
 * قوس محراب بالمتجهات يمتلئ بالضوء كلما اقترب وقت الصلاة القادمة، والعدّ التنازلي
 * جواه، وبعد الأداء يستقر بلون هادئ. كل الأوقات محسوبة من محرّك الصلاة في التطبيق
 * نفسه — مفيش أي نص شرعي هنا ولا حكم.
 */
class MihrabScreen : ToolScreen() {
    override val screenTitle = "المحراب"

    private var handler: Handler? = null
    private var view: MihrabView? = null

    override fun render(ctx: Context, col: LinearLayout) {
        val prefs = Prefs(ctx)
        val still = prefs.reduceMotion || prefs.powerSaving

        col.addView(Ui.muted(ctx, "قوس المحراب يمتلئ بالضوء مع اقتراب وقت الصلاة القادمة، والعدّ التنازلي جواه. الأوقات كلها من مواقيت " + PrayerEngine.cityLabel(prefs) + ". " + (if (still) "الوضع الثابت مفعّل (تقليل الحركة أو توفير الطاقة)، فلا يتحرك الرسم." else "الرسم بيتحدّث كل ثانية.")))

        val card = Ui.card(ctx, true)
        val v = MihrabView(ctx)
        v.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (ctx.resources.displayMetrics.density * 240).toInt())
        card.addView(v)
        col.addView(card)
        view = v

        val info = Ui.body(ctx, "", 15f)
        col.addView(info)

        fun update() {
            try {
                val now = System.currentTimeMillis()
                val today = PrayerEngine.timesFor(prefs, LocalDate.now())
                val tomorrow = PrayerEngine.timesFor(prefs, LocalDate.now().plusDays(1))["الفجر"]
                val br = Mihrab.bracket(now, today, tomorrow)
                if (br == null) {
                    v.useScopedCountdownPalette = false
                    v.title = "لا توجد أوقات محسوبة"
                    v.countdown = ""
                    info.text = "ما قدرناش نحسب أوقات اليوم. راجع مدينة الصلاة في الإعدادات."
                    return
                }
                val (prayer, prev, next) = br
                val phase = Mihrab.phase(now, prev, next)
                v.useScopedCountdownPalette = phase == Mihrab.Phase.BEFORE
                // تسجيل الأداء هيتربط ببطاقة الرئيسية في الخطوة الجاية؛ هنا الحساب من الأوقات فقط
                val done = false
                val calm = phase == Mihrab.Phase.INSIDE && done
                v.calm = calm
                v.progress = if (calm) 1f else Mihrab.progress(now, prev, next)
                v.title = Mihrab.phaseAr(if (calm) Mihrab.Phase.DONE else phase, prayer)
                v.countdown = if (phase == Mihrab.Phase.INSIDE) "الوقت الآن" else Mihrab.countdownAr(next - now)
                val t = Date(next)
                info.text = "وقت " + prayer + ": " + U.digits(PrayerEngine.fmt(prefs, prayer, t)) +
                    " • " + (if (calm) "سجّلت أداءها" else if (done) "مسجّلة كأداء" else "لم تُسجّل بعد")
            } catch (e: Throwable) { CrashGuard.log(e) }
        }

        update()
        if (!still) {
            val h = Handler(Looper.getMainLooper())
            handler = h
            val tick = object : Runnable {
                override fun run() { update(); h.postDelayed(this, 1000) }
            }
            h.postDelayed(tick, 1000)
        }

    }

    override fun onDestroy() {
        handler?.removeCallbacksAndMessages(null)
        handler = null
        super.onDestroy()
    }
}
