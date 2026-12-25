package com.daftari.app.build.pray

import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind
import java.time.LocalDate

/**
 * ITM-0227 — إنتاجية على إيقاع الصلاة.
 *
 * الشاشة بتقرا نافذة الصلاة الحالية من محرك المواقيت، وبتقترح جلسة عمل **جوّه النافذة**
 * (٢٥ دقيقة كحد أقصى، وآخرها ٥ دقايق قبل خروج الوقت)، وبتعدّ تنازلي حقيقي بالمؤقت،
 * وبتسجّل الجلسات اللي خلصت في دفتر اليوم باسم الصلاة اللي كانت شغّالة وقتها.
 *
 * **اللي ما بتعملهوش:** ما بتقفلش التطبيقات التانية ولا بتمنعك من حاجة، والمؤقت بيقف
 * لو سبت الشاشة (مفيش خدمة في الخلفية). مفيش أي وعد بمنع المشتتات.
 */
class PrayRhythm : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: Context
    private val handler = Handler(Looper.getMainLooper())
    private var running = false
    private var leftSec = 0
    private var sessionMin = 25
    private var windowPrayer = ""

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sc = B2.screen(ctx0, "إنتاجية على إيقاع الصلاة", "جلسة عمل جوّه نافذة الصلاة")
        col = sc.col
        build()
        return sc.root
    }

    override fun onPause() {
        handler.removeCallbacksAndMessages(null)
        running = false
        super.onPause()
    }

    /** الصلاة اللي إحنا جوّه نافذتها دلوقتي، والدقايق الباقية فيها. */
    private fun current(): Triple<String, Int, Int>? {
        val now = System.currentTimeMillis()
        for (p in PK.FIVE) {
            val w = PK.window(ctx0, p, LocalDate.now()) ?: continue
            if (now in w.first..w.second) {
                return Triple(p, PK.minutes(ctx0, w.first), ((w.second - now) / 60000L).toInt())
            }
        }
        return null
    }

    private fun tick() {
        if (!running) return
        if (leftSec <= 0) {
            running = false
            finishSession()
            return
        }
        leftSec--
        build()
        handler.postDelayed({ tick() }, 1000L)
    }

    private fun finishSession() {
        val p = windowPrayer.ifBlank { "—" }
        PK.addRow(ctx0, "focus", org.json.JSONObject()
            .put("d", LocalDate.now().toString()).put("p", p).put("m", sessionMin))
        try {
            com.daftari.app.tools.T.logAction(ctx0, "focus", sessionMin)
        } catch (e: Throwable) { CrashGuard.log(e) }
        com.daftari.app.tools.T.toast(ctx0, "خلصت جلسة " + PK.n(ctx0, sessionMin) + " دقيقة")
        build()
    }

    private fun build() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        col.addView(B2.t(ctx, "إنتاجية على إيقاع الصلاة", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "جلسة عمل جوّه نافذة الصلاة", 11f, B2.SUB, center = true))
        col.addView(B2.t(ctx, B2.dateLine(ctx), 11f, B2.SUB, center = true))

        val cur = current()
        val card = B2.card(ctx, 12, 12, 14)
        col.addView(card)
        if (cur == null) {
            card.addView(B2.t(ctx, "مفيش نافذة صلاة شغّالة دلوقتي", 15f, B2.INK, bold = true, center = true).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            })
            val next = com.daftari.app.prayer.PrayerEngine.nextPrayer(com.daftari.app.data.Prefs(ctx))
            if (next != null) card.addView(B2.t(ctx, "القادمة: " + next.first + " " + PK.time(ctx, next.second.time), 12f, B2.MUTED, center = true).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            })
        } else {
            windowPrayer = cur.first
            card.addView(B2.t(ctx, cur.first, 20f, B2.INK, bold = true, center = true).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            })
            card.addView(B2.t(ctx, "باقي " + PK.dur(ctx, cur.third) + " على خروج الوقت", 12f, B2.MUTED, center = true).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            })
            val maxFit = Math.max(5, cur.third - 5)
            if (sessionMin > maxFit) sessionMin = maxFit
            card.addView(B2.t(ctx, "الجلسة المقترحة: " + PK.n(ctx, sessionMin) + " دقيقة (بسيب 5 دقايق قبل النهاية)", 11.5f, B2.INK, center = true).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            })
            card.addView(B2.segments(ctx, 12, (leftSec * 12 / Math.max(1, sessionMin * 60)).coerceIn(0, 12), 5))
            card.addView(B2.t(ctx, if (running) fmt(leftSec) else "لسه ما بدأتش", 40f, B2.INK, bold = true, center = true).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                setPadding(0, B2.dp(ctx, 6), 0, 0)
            })
            val row = PK.hrow(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = B2.dp(ctx, 8)
                }
            }
            PK.addW(row, B2.button(ctx, if (running) "إيقاف" else "ابدأ الجلسة", primary = !running) {
                if (running) {
                    running = false
                    handler.removeCallbacksAndMessages(null)
                    build()
                } else {
                    leftSec = sessionMin * 60
                    running = true
                    tick()
                }
            }, 1.2f, 0)
            PK.addW(row, B2.button(ctx, "المدة", primary = false) {
                val opts = intArrayOf(10, 15, 25, 40, 50)
                com.daftari.app.ui.design.Dlg.build(ctx).setTitle("مدة الجلسة")
                    .setItems(opts.map { PK.n(ctx, it) + " دقيقة" }.toTypedArray()) { _, w ->
                        sessionMin = opts[w]; running = false; leftSec = 0; build()
                    }.show()
            }, 1f, 8)
            card.addView(row)
        }

        col.addView(B2.section(ctx, "جلسات النهارده", onDark = true))
        val today = LocalDate.now().toString()
        val list = PK.rows(ctx, "focus").filter { it.optString("d") == today }
        val total = list.sumOf { it.optInt("m", 0) }
        val sCard = B2.card(ctx, 12, 10, 13)
        col.addView(sCard)
        sCard.addView(B2.statRow(ctx, "عدد الجلسات", PK.n(ctx, list.size), big = true))
        sCard.addView(B2.statRow(ctx, "إجمالي الدقايق", PK.dur(ctx, total)))
        for (r in list.takeLast(6).reversed()) {
            sCard.addView(B2.row(ctx, GlyphKind.CHECK, "جلسة " + PK.dur(ctx, r.optInt("m", 0)), "بعد " + r.optString("p", "—")))
        }

        col.addView(B2.note(ctx, "المؤقت بيقف لو سبت الشاشة، ومفيش خدمة في الخلفية. الجلسة بتتسجّل في دفترك بس — مش إنجاز مقدّس ولا بديل عن الصلاة نفسها."))
    }

    private fun fmt(sec: Int): String {
        val m = sec / 60
        val s = sec % 60
        return PK.ns(ctx0, String.format(java.util.Locale.ROOT, "%02d:%02d", m, s))
    }
}
