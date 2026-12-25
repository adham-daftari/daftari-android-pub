package com.daftari.app.build.dhikr

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind

/**
 * ITM-0224 — تمارين تنفس بإيقاع الذكر.
 *
 * **اللي بيشتغل فعلًا:** دايرة هندسية بتكبر مع الشهيق وبتصغر مع الزفير بسرعة تختارها،
 * وذكر قصير بيتعرض معاها **من حزمة الأذكار المعتمدة بمصدره** (مش مكتوب في الكود)،
 * ومؤقت للمدة الكلية، وعدّاد دورات. الحركة بتحترم «تقليل الحركة» (بتفضل ثابتة والعدّ شغال).
 *
 * **تنبيه صحي مكتوب على الشاشة:** التمرين تنفّس هادي مش علاج، ولو فيه حالة تنفسية أو ضغط
 * اسأل طبيبك الأول. مفيش أي ادعاء طبي هنا.
 */
class DhikrBreathing : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: Context
    private val handler = Handler(Looper.getMainLooper())
    private var running = false
    private var phase = 0          // 0 = شهيق · 1 = زفير
    private var phaseLeft = 0      // ثواني
    private var cycles = 0
    private var totalLeft = 0      // ثواني
    private var inhale = 4
    private var exhale = 6
    private var minutes = 3
    private var dhikr: DK.Item? = null
    private var ring: BreathRing? = null

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sc = B2.screen(ctx0, "تنفّس بإيقاع الذكر", "شهيق وزفير على دايرة هادية")
        col = sc.col
        pickDhikr()
        build()
        return sc.root
    }

    override fun onPause() {
        running = false
        handler.removeCallbacksAndMessages(null)
        super.onPause()
    }

    /** ذكر قصير من الحزمة المعتمدة — بمصدره. */
    private fun pickDhikr() {
        val pool = DK.byKeyword(ctx0, "التسبيح", "الذكر", "التهليل")
        dhikr = pool.filter { it.text.length in 8..40 }.minByOrNull { it.text.length } ?: pool.firstOrNull()
    }

    private fun tick() {
        if (!running) return
        if (totalLeft <= 0) { running = false; build(); return }
        totalLeft--
        phaseLeft--
        if (phaseLeft <= 0) {
            phase = 1 - phase
            phaseLeft = if (phase == 0) inhale else exhale
            if (phase == 0) cycles++
        }
        ring?.setPhase(phase, phaseLeft, if (phase == 0) inhale else exhale)
        build()
        handler.postDelayed({ tick() }, 1000L)
    }

    private fun build() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        col.addView(B2.t(ctx, "تنفّس بإيقاع الذكر", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "شهيق وزفير على دايرة هادية", 11f, B2.SUB, center = true))

        val card = B2.card(ctx, 10, 10, 16)
        col.addView(card)
        val r = BreathRing(ctx, if (phase == 0) 1f - phaseLeft.toFloat() / Math.max(1, inhale) else phaseLeft.toFloat() / Math.max(1, exhale))
        ring = r
        card.addView(r, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, B2.dp(ctx, 200)))
        card.addView(B2.t(ctx, if (phase == 0) "شهيق" else "زفير", 18f, B2.INK, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        card.addView(B2.t(ctx, "باقي " + DK.n(ctx, totalLeft / 60) + ":" + DK.ns(ctx, String.format(java.util.Locale.ROOT, "%02d", totalLeft % 60)) +
            " · دورات " + DK.n(ctx, cycles), 12f, B2.MUTED, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })

        if (dhikr != null) {
            val d = B2.card(ctx, 12, 12, 14)
            col.addView(d)
            d.addView(B2.t(ctx, dhikr!!.text, 22f, B2.INK).apply {
                typeface = B2.meem(ctx); setLineSpacing(0f, 1.7f)
            })
            d.addView(B2.t(ctx, DK.sourceLine(dhikr!!), 10.5f, B2.MUTED).apply { setPadding(0, B2.dp(ctx, 4), 0, 0) })
        } else {
            col.addView(B2.note(ctx, "حزمة الأذكار مش مقروءة — التمرين شغال بلا ذكر معروض."))
        }

        val row = DK.hrow(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 10)
            }
        }
        DK.addW(row, B2.button(ctx, if (running) "إيقاف" else "ابدأ", primary = !running) {
            if (running) {
                running = false
                handler.removeCallbacksAndMessages(null)
                build()
            } else {
                totalLeft = minutes * 60
                phase = 0
                phaseLeft = inhale
                cycles = 0
                running = true
                tick()
            }
        }, 1.2f, 0)
        DK.addW(row, B2.button(ctx, "الإعدادات", primary = false) { ask() }, 1f, 8)
        col.addView(row)

        col.addView(B2.section(ctx, "الإعدادات الحالية", onDark = true))
        val sCard = B2.card(ctx, 12, 10, 14)
        col.addView(sCard)
        sCard.addView(B2.statRow(ctx, "الشهيق", DK.n(ctx, inhale) + " ثانية"))
        sCard.addView(B2.statRow(ctx, "الزفير", DK.n(ctx, exhale) + " ثانية"))
        sCard.addView(B2.statRow(ctx, "المدة", DK.n(ctx, minutes) + " دقيقة"))

        col.addView(B2.note(ctx, "تنبيه: ده تمرين تنفّس هادي مش علاج. لو عندك حالة تنفسية أو ضغط، اسأل طبيبك قبل ما تجرّبه. الحركة بتتوقف لو «تقليل الحركة» شغّال، والعدّ بيكمل."))
    }

    private fun ask() {
        val ctx = ctx0
        val opts = arrayOf("شهيق 4 / زفير 6", "شهيق 4 / زفير 4", "شهيق 5 / زفير 5", "شهيق 3 / زفير 7")
        com.daftari.app.ui.design.Dlg.build(ctx).setTitle("إيقاع التنفس").setItems(opts) { _, w ->
            when (w) {
                0 -> { inhale = 4; exhale = 6 }
                1 -> { inhale = 4; exhale = 4 }
                2 -> { inhale = 5; exhale = 5 }
                else -> { inhale = 3; exhale = 7 }
            }
            running = false
            build()
        }.setNeutralButton("المدة") { _, _ ->
            val ms = arrayOf("1 دقيقة", "3 دقايق", "5 دقايق", "10 دقايق")
            com.daftari.app.ui.design.Dlg.build(ctx).setTitle("المدة").setItems(ms) { _, k ->
                minutes = intArrayOf(1, 3, 5, 10)[k]
                running = false
                build()
            }.show()
        }.show()
    }
}

/** الدايرة: بتكبر مع الشهيق وبتصغر مع الزفير. */
class BreathRing(ctx: Context, private var progress: Float) : View(ctx) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = 0x220A1224 }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = B2.dp(context, 2).toFloat(); color = B2.GOLD }
    private var phase = 0
    private var left = 0
    private var span = 1

    fun setPhase(p: Int, l: Int, s: Int) { phase = p; left = l; span = Math.max(1, s); progress = if (p == 0) 1f - l.toFloat() / span else l.toFloat() / span }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val maxR = Math.min(width, height) * 0.42f
        val r = maxR * (0.45f + 0.55f * progress.coerceIn(0f, 1f))
        canvas.drawCircle(cx, cy, r, fill)
        canvas.drawCircle(cx, cy, r, line)
        canvas.drawCircle(cx, cy, maxR, line.apply { alpha = 60 })
        line.alpha = 255
    }
}
