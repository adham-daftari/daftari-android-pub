package com.daftari.app.blk2.pray

import android.os.Bundle
import android.os.SystemClock
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind

/**
 * PRAY-08 — مدرّب الطهارة بمؤقت وخطوات.
 *
 * **المؤقت حقيقي:** بينتقل خطوة خطوة بزمن تختاره لكل خطوة، وبيتحسب بالـ`elapsedRealtime`.
 * **الخطوات نفسها مش مكتوبة:** ترتيب الوضوء وفرائضه وسننه حكم شرعي، ومحتاج مصدر لكل خطوة.
 * الوحدة بتشغّل مؤقت على خطوات **يسمّيها المستخدم** بنفسه لحد ما المحتوى المعتمد يوصل.
 */
class P08Wudu : Fragment() {

    private var startedAt = 0L
    private var stepIndex = 0
    private var ticker: ((String) -> Unit)? = null

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = PStore(ctx)
        val sc = B2.screen(ctx, "مدرّب الطهارة", "مؤقت على خطواتك")
        val col = sc.col

        val steps = store.list("wudu_steps")
        val stepSeconds = store.i("wudu_step_sec", 20)

        val card = B2.card(ctx, 12, 14, 14)
        card.addView(B2.t(ctx, if (steps.isEmpty()) "مفيش خطوات" else "خطوة " + com.daftari.app.U.digits("${stepIndex + 1}") + " من " + com.daftari.app.U.digits("${steps.size}"),
            15f, B2.INK, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        card.addView(B2.t(ctx, if (steps.isEmpty()) "ضيف خطواتك تحت" else steps.getOrElse(stepIndex) { "" }, 11f, B2.MUTED, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 4)
            }
        })
        col.addView(card)

        col.addView(B2.section(ctx, "المؤقت", onDark = true))
        val readout = B2.t(ctx, "مدة الخطوة: " + stepSeconds + " ثانية", 12f, B2.INK).apply {
            background = B2.round(ctx, B2.CARD_IN, 8)
            setPadding(B2.dp(ctx, 10), B2.dp(ctx, 8), B2.dp(ctx, 10), B2.dp(ctx, 8))
        }
        col.addView(readout)
        // ٢٣ ديسمبر ٢٠٢٦ — **مدة الخطوة كانت ٢٠ ثانية للأبد.** المفتاح `wudu_step_sec` كان
        // بيتقرا ومفيش كنترول بيكتبه، فالمستخدم بيشوف «٢٠ ثانية» ومش قادر يغيّرها.
        // القيم دي اختيار المستخدم، والافتراضي ٢٠ زي ما كان.
        val secsRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 6)
            }
        }
        for (sec in listOf(10, 20, 30, 45, 60)) {
            val b = B2.button(ctx, com.daftari.app.U.digits("$sec") + "ث", primary = sec == stepSeconds)
            b.setOnClickListener { store.setI("wudu_step_sec", sec); recreate() }
            secsRow.addView(b, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = B2.dp(ctx, 4)
            })
        }
        col.addView(secsRow)
        ticker = { msg -> readout.text = msg }

        val buttons = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
        }
        val start = B2.button(ctx, "ابدأ الخطوة")
        val next = B2.button(ctx, "الخطوة اللي بعدها", primary = false)
        start.setOnClickListener {
            if (steps.isEmpty()) {
                ticker?.invoke("مفيش خطوات — ضيف خطواتك الأول.")
                return@setOnClickListener
            }
            startedAt = SystemClock.elapsedRealtime()
            ticker?.invoke("الخطوة " + (stepIndex + 1) + ": " + steps.getOrElse(stepIndex) { "" } + " — جاري العد")
            val target = stepSeconds * 1000L
            view?.postDelayed({
                if (startedAt > 0L) {
                    val elapsed = SystemClock.elapsedRealtime() - startedAt
                    ticker?.invoke(if (elapsed >= target) "خلصت الخطوة (" + (elapsed / 1000) + " ثانية)"
                    else "الوقت خلص قبل " + (target / 1000) + " ثانية")
                }
            }, target)
        }
        next.setOnClickListener {
            if (steps.isNotEmpty()) {
                stepIndex = (stepIndex + 1) % steps.size
                startedAt = 0L
                recreate()
            }
        }
        buttons.addView(start, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        buttons.addView(next, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = B2.dp(ctx, 8)
        })
        col.addView(buttons)

        col.addView(B2.section(ctx, "خطواتي", onDark = true))
        if (steps.isEmpty()) col.addView(B2.note(ctx, "مفيش خطوات مسجّلة."))
        for ((index, st) in steps.withIndex()) {
            col.addView(B2.row(ctx, if (index == stepIndex) GlyphKind.CHECK else GlyphKind.TARGET, st,
                if (index == stepIndex) "الخطوة الحالية" else null))
        }

        col.addView(B2.section(ctx, "الخطوات المعتمدة", onDark = true))
        col.addView(B2.t(ctx, "محتاج مصدر", 12f, B2.INK, bold = true).apply {
            background = B2.round(ctx, B2.CARD_IN, 8)
            setPadding(B2.dp(ctx, 10), B2.dp(ctx, 10), B2.dp(ctx, 10), B2.dp(ctx, 10))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        col.addView(B2.note(ctx, "ترتيب الوضوء وفرائضه وسننه مش مكتوب هنا: كل خطوة محتاجة نصها ومصدرها. المؤقت شغال على أي خطوات تسمّيها إنت."))
        return sc.root
    }

    private fun recreate() {
        try { parentFragmentManager.beginTransaction().detach(this).attach(this).commit() } catch (e: Throwable) {}
    }
}
