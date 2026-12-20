package com.daftari.app.build.sys

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONObject

/**
 * ITM-0439 — جلسة التدبر الموجَّهة (خمس دقائق).
 *
 * الخطوات **إرشاد جلسة** مش تفسير: اقرأ · توقّف · اسأل · اكتب · ادعُ. واللي يكتبه المستخدم
 * هو اللي بيتحفظ. **مفيش تفسير مخترع** — لو عايز تفسير، المصحف في التطبيق بمصدره.
 */
class Sys439 : Fragment() {
    private lateinit var col: LinearLayout
    private var left = 300
    private var running = false
    private val h = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            if (!running) return
            left--
            if (left <= 0) { left = 0; running = false; reload() }
            else { reload(); h.postDelayed(this, 1000) }
        }
    }

    private val steps = listOf(
        0 to "اقرأ الآيات بتمهّل (دقيقة)",
        60 to "توقّف عند كلمة لفتت نظرك (دقيقة)",
        120 to "اسأل: إيه اللي الآية بتقوله ليّا النهارده؟ (دقيقة)",
        180 to "اكتب اللي فهمته بكلماتك (دقيقة)",
        240 to "ادعُ بما فهمت (دقيقة)"
    )

    override fun onDestroyView() {
        running = false
        h.removeCallbacks(tick)
        super.onDestroyView()
    }

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        val s = S.section(c, col, "جلسة تدبر", "خمس دقايق موجَّهة", "◈")
        val m = left / 60
        val sec = left % 60
        S.kv(c, s, "الوقت الباقي", S2.n(m) + ":" + (if (sec < 10) "0" else "") + S2.n(sec), bold = true,
            color = if (left == 0) B4.ok(c) else B4.gold(c))
        S.kv(c, s, "الحالة", if (running) "شغالة" else if (left == 0) "خلصت" else "واقفة", bold = true)
        S.note(c, s, "الخطوات إرشاد جلسة، مش تفسير. التفسير بيرجع للمصحف بمصدره — مفيش تفسير مخترع هنا.")

        val st = B4.card(c, col)
        B4.cardHead(c, st, "الخطوات", "كل خطوة دقيقة", "◇")
        for (p in steps) {
            val active = left <= 300 - p.first && (steps.indexOf(p) == steps.size - 1 || left > 300 - steps[steps.indexOf(p) + 1].first)
            st.addView(B4.text(c, (if (active) "▶ " else "· ") + p.second, 13f, if (active) B4.ink(c, B4.Pal.NEW) else B4.muted(c, B4.Pal.NEW), bold = active))
        }

        val row = B4.hrow(c)
        row.addView(B4.button(c, if (running) "وقّف" else "ابدأ الجلسة") {
            running = !running
            if (running && left == 0) left = 300
            if (running) h.postDelayed(tick, 1000)
            reload()
        }, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(B4.button(c, "من الأول", filled = false) {
            running = false; left = 300; reload()
        }, LinearLayout.LayoutParams(0, -2, 1f))
        col.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) })

        val notes = B4.card(c, col)
        B4.cardHead(c, notes, "اللي كتبته", "محفوظ على جهازك", "◇")
        val list = S.store(c, "s439").list()
        if (list.isEmpty()) S.empty(c, notes, "مفيش خواطر محفوظة")
        for (o in list.reversed().take(10)) {
            S.kv(c, notes, o.optString("d"), o.optString("txt"))
        }
        notes.addView(B4.button(c, "اكتب خاطرة الجلسة") {
            S.ask(requireContext(), "خاطرة الجلسة", listOf("اللي فهمته" to "")) { v ->
                if (v[0].isNotBlank()) {
                    val o = JSONObject()
                    o.put("d", java.time.LocalDate.now().toString())
                    o.put("txt", v[0])
                    S.store(requireContext(), "s439").add(o)
                    reload()
                }
            }
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) })

        col.addView(B4.button(c, "افتح المصحف", filled = false) {
            val f = com.daftari.app.ui.doors.Routes.open("MushafFragment")
            if (f == null) S.info(requireContext(), "مش متاح", "المصحف مش مربوط في Routes.")
            else S2.go(f)
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 10) })

        B4.footer(c, col, "جلسة محلية · مفيش تفسير مخترع")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "جلسة تدبر", "ITM-0439 · خمس دقائق")
        col = c0
        reload()
        return sv
    }
}
