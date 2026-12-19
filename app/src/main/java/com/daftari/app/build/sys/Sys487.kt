package com.daftari.app.build.sys

import android.media.MediaPlayer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * ITM-0487 — وضع «أعد هذه الكلمة».
 *
 * بيكرّر مقطعًا من **ملف صوتي عند المستخدم** بين بداية ونهاية بالمللي ثانية، بعدد وسرعة
 * يحددهم هو. **مفيش صوت مولَّد (TTS) هنا** — تلاوة مولَّدة آليًا مش تلاوة، ومش هخترعها.
 */
class Sys487 : Fragment() {
    private lateinit var col: LinearLayout
    private var uri: android.net.Uri? = null
    private var startMs = 0
    private var endMs = 0
    private var times = 3
    private var speed = 1.0f
    private var played = 0
    private var player: MediaPlayer? = null
    private var running = false
    private val h = Handler(Looper.getMainLooper())

    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        if (u != null) { uri = u; played = 0; reload() }
    }

    private val watcher = object : Runnable {
        override fun run() {
            val p = player ?: return
            if (!running) return
            try {
                if (p.currentPosition >= endMs || !p.isPlaying) {
                    played++
                    if (played >= times) { stop(); return }
                    p.seekTo(startMs)
                    p.start()
                }
            } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e); stop(); return }
            h.postDelayed(this, 120)
        }
    }

    private fun stop() {
        running = false
        h.removeCallbacks(watcher)
        try { player?.stop(); player?.release() } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        player = null
        com.daftari.app.build.sys.SysBAudio.release()
        reload()
    }

    private fun play() {
        val u = uri ?: return
        if (endMs <= startMs) { S.info(requireContext(), "المقطع مش محدد", "حدد بداية ونهاية بالمللي ثانية."); return }
        val gate = com.daftari.app.build.sys.SysBAudio.claimUri(requireContext(), u, u.lastPathSegment ?: "ملف المستخدم")
        if (!gate.allowed) { S.info(requireContext(), "مش هيتشغّل", gate.reason); return }
        try {
            player?.release()
            val p = MediaPlayer()
            p.setDataSource(requireContext(), u)
            p.prepare()
            p.seekTo(startMs)
            if (speed != 1.0f) {
                try { p.playbackParams = p.playbackParams.setSpeed(speed) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
            }
            p.start()
            player = p
            played = 1
            running = true
            h.postDelayed(watcher, 200)
        } catch (e: Throwable) {
            com.daftari.app.CrashGuard.log(e)
            S.info(requireContext(), "ما اشتغلش", "الملف مش صوت مقروء.")
        }
        reload()
    }

    override fun onDestroyView() {
        running = false
        h.removeCallbacks(watcher)
        try { player?.release() } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        player = null
        super.onDestroyView()
    }

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        val s = S.section(c, col, "أعد هذه الكلمة", "مقطع من ملفك · بعدد وسرعة", "◈")
        S.kv(c, s, "الملف", if (uri == null) "لسه ما اخترتش" else "متحدد", bold = true)
        S.kv(c, s, "المقطع", S2.n(startMs) + " → " + S2.n(endMs) + " م.ث", bold = true)
        S.kv(c, s, "التكرار", S2.n(times) + " مرة", bold = true)
        S.kv(c, s, "السرعة", S.fmt(c, "%.1f", speed.toDouble()) + "×", bold = true)
        S.kv(c, s, "اتكرّر لحد الآن", S2.n(played), bold = true)
        S.note(c, s, "الصوت من ملفك أنت. مفيش تلاوة مولَّدة آليًا في التطبيق.")

        val card = B4.card(c, col)
        B4.cardHead(c, card, "الإعداد", "ملف · مقطع · عدد · سرعة", "◇")
        card.addView(B4.button(c, "اختار ملف صوتي") {
            try { picker.launch(arrayOf("audio/*")) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        }, LinearLayout.LayoutParams(-1, -2))
        card.addView(B4.button(c, "حدد المقطع", filled = false) {
            S.ask(requireContext(), "المقطع",
                listOf("البداية (م.ث)" to startMs.toString(), "النهاية (م.ث)" to endMs.toString()), setOf(0, 1)) { v ->
                startMs = S.num(v[0]).toInt()
                endMs = S.num(v[1]).toInt()
                reload()
            }
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) })
        card.addView(B4.button(c, "عدد التكرار", filled = false) {
            S.ask(requireContext(), "عدد التكرار", listOf("مرات" to times.toString()), setOf(0)) { v ->
                times = S.num(v[0]).toInt().coerceIn(1, 50)
                reload()
            }
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) })
        card.addView(B4.button(c, "السرعة", filled = false) {
            S.ask(requireContext(), "السرعة", listOf("مثال 0.75 أو 1.0" to speed.toString()), setOf(0)) { v ->
                speed = S.num(v[0]).toFloat().coerceIn(0.5f, 2.0f)
                reload()
            }
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) })

        val row = B4.hrow(c)
        row.addView(B4.button(c, if (running) "شغّال…" else "ابدأ التكرار") { play() },
            LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(B4.button(c, "وقّف", filled = false) { stop() },
            LinearLayout.LayoutParams(0, -2, 1f))
        col.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) })

        B4.footer(c, col, "صوت من ملفك · بلا توليد آلي")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "أعد هذه الكلمة", "ITM-0487 · تكرار مقطع")
        col = c0
        reload()
        return sv
    }
}
