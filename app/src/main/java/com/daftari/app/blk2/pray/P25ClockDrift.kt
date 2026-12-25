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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * PRAY-25 — مصحح انحراف الساعة.
 *
 * **اللي بيقيسه فعلًا:** الفرق بين ساعة الجهاز والساعة الذرية للجهاز (`elapsedRealtime`) —
 * يعني انحراف *معدّل* الساعة (ppm) من عيّنتين على الأقل، مش تصحيح مطلق لوقت GMT.
 * الحساب: (Δساعة النظام − Δالزمن الرتيب) ÷ Δالزمن الرتيب × 1,000,000.
 *
 * التصحيح المطلق محتاج مصدر وقت شبكي (NTP) — مفيش في التطبيق، والوحدة ما بتدّعيش إنها بتعمله.
 */
class P25ClockDrift : Fragment() {

    private var firstWall = 0L
    private var firstElapsed = 0L
    private var lastWall = 0L
    private var lastElapsed = 0L
    private var ppm = 0.0
    private var readout: ((String) -> Unit)? = null

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = PStore(ctx)
        val sc = B2.screen(ctx, "مصحح انحراف الساعة", "بيقيس معدّل انحراف ساعة الجهاز")
        val col = sc.col

        val card = B2.card(ctx, 12, 14, 14)
        card.addView(B2.t(ctx, if (ppm == 0.0) "—" else String.format(Locale.US, "%+.2f", ppm) + " ppm", 24f, B2.INK, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        card.addView(B2.t(ctx, "انحراف معدّل الساعة (جزء في المليون)", 11f, B2.MUTED, center = true))
        col.addView(card)

        col.addView(B2.section(ctx, "القياس", onDark = true))
        val text = B2.t(ctx, "لسه ما اتقاسش", 12f, B2.INK).apply {
            background = B2.round(ctx, B2.CARD_IN, 8)
            setPadding(B2.dp(ctx, 10), B2.dp(ctx, 8), B2.dp(ctx, 10), B2.dp(ctx, 8))
        }
        col.addView(text)
        readout = { v -> text.text = v }

        val buttons = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
        }
        val begin = B2.button(ctx, "ابدأ القياس")
        val check = B2.button(ctx, "اقرأ الفرق", primary = false)
        begin.setOnClickListener {
            firstWall = System.currentTimeMillis()
            firstElapsed = SystemClock.elapsedRealtime()
            lastWall = firstWall
            lastElapsed = firstElapsed
            ppm = 0.0
            // ٢٣ ديسمبر ٢٠٢٦ — `drift_start` كان بيتقرا («نقطة البداية») ومفيش حاجة بتكتبه،
            // فالشاشة كانت بتعرض «—» للأبد. دلوقتي بيتكتب لحظة بدء القياس نفسها.
            val started = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(firstWall))
            store.set("drift_start", started)
            readout?.invoke("بدأ القياس في " + started)
        }
        check.setOnClickListener {
            if (firstElapsed == 0L) {
                readout?.invoke("ابدأ القياس الأول.")
                return@setOnClickListener
            }
            val wall = System.currentTimeMillis()
            val elapsed = SystemClock.elapsedRealtime()
            val dWall = wall - lastWall
            val dElapsed = elapsed - lastElapsed
            lastWall = wall
            lastElapsed = elapsed
            val total = elapsed - firstElapsed
            if (total < 60_000L) {
                readout?.invoke("محتاج دقيقة على الأقل بين القياسين، اتقضى " + (total / 1000) + " ثانية.")
                return@setOnClickListener
            }
            if (dElapsed > 0) ppm = (dWall - dElapsed).toDouble() / dElapsed.toDouble() * 1_000_000.0
            readout?.invoke("مضى " + (total / 1000) + " ثانية · فرق الساعة " + dWall + " م.ث عن الزمن الرتيب · الانحراف " +
                String.format(Locale.US, "%+.2f", ppm) + " ppm")
            recreate()
        }
        buttons.addView(begin, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        buttons.addView(check, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = B2.dp(ctx, 8)
        })
        col.addView(buttons)

        col.addView(B2.section(ctx, "إيه اللي بيتقاس", onDark = true))
        col.addView(B2.statRow(ctx, "نقطة البداية", store.s("drift_start", "—")))
        col.addView(B2.t(ctx, "•  الانحراف الموجب معناه ساعة الجهاز بتسبق الزمن الحقيقي، والسالب بتتأخر.\n•  1,000,000 ppm = ساعة كاملة في اليوم. الانحراف الطبيعي أقل من 50 ppm.", 11f, B2.SUB).apply {
            setLineSpacing(0f, 1.5f)
        })
        col.addView(B2.note(ctx, "الوحدة ما بتصححش الوقت المطلق. اللي بتقدمه إنك تعرف ساعة جهازك بتزيد ولا بتقل وقد إيه."))
        return sc.root
    }

    private fun recreate() {
        try { parentFragmentManager.beginTransaction().detach(this).attach(this).commit() } catch (e: Throwable) {}
    }
}
