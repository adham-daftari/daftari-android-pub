package com.daftari.app.tasmee

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.R
import com.daftari.app.tilawa.TilawaEngine
import com.daftari.app.tilawa.TilawaListener
import com.daftari.app.tilawa.TilawaPassage
import com.daftari.app.tilawa.TilawaSessionSummary
import com.daftari.app.tilawa.TilawaStore
import com.daftari.app.ui.design.Ui

/**
 * ٢٠ ديسمبر ٢٠٢٦ — شاشة التسميع بالصوت.
 *
 * ليه: `TilawaEngine` (محرك الصوت) كان مبنيًا ومفيش شاشة بتركّبه، و`TasmeeScreen` بيشتغل
 * على **نص** مش صوت. يعني «التسميع» اللي المستخدم فاكره شغال ماكانش موجود في الشاشة.
 * الشاشة دي بتستضيف المحرك وبتخزّن الجلسة في `TilawaStore` (نفس مخزن سجل التسميع)،
 * والفرق بين الجلسات بقى في حقل `kind` (صوت / نص) مش في مكانها.
 *
 * الصلاحية: المحرك بيطلب `RECORD_AUDIO` بنفسه من الـActivity وقت ما الصفحة تطلب الميكروفون.
 * لكن الشاشة بتقول للمستخدم مقدّمًا إن الصلاحية مطلوبة، ولو رفض بتقول إيه اللي ناقص
 * وإزاي يفتحها من الإعدادات — مش شاشة فاضية.
 */
class TilawaScreen : Fragment() {

    private var engine: TilawaEngine? = null
    private var host: FrameLayout? = null
    private var status: TextView? = null
    private var startBtn: TextView? = null
    private var passage = TilawaPassage(1, 1, 7)
    private var started = false

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(24))
            setBackgroundColor(ctx.resources.getColor(R.color.paper, null))
        }
        col.addView(Ui.title(ctx, "التسميع بالصوت"))
        col.addView(Ui.muted(ctx, "سمّع من المصحف، والتطبيق يسمعك ويعلّم الكلمات اللي فيها شك. الجلسة بتتخزن في سجل التسميع."))

        status = TextView(ctx).apply {
            text = "المقطع: الفاتحة " + com.daftari.app.U.digits("1–7") + ". اضغط «ابدأ التسميع» واسمح بالميكروفون."
            textSize = 13f
            setLineSpacing(0f, 1.4f)
            setTextColor(ctx.resources.getColor(R.color.ink, null))
            setPadding(0, dp(8), 0, dp(8))
        }
        col.addView(status)

        startBtn = Ui.button(ctx, "ابدأ التسميع") {
            try { begin() } catch (e: Throwable) { CrashGuard.log(e); say("تعذّر بدء الجلسة. جرّب تاني.") }
        }
        col.addView(startBtn)
        col.addView(Ui.buttonSecondary(ctx, "وقّف") {
            try { engine?.stopSession(); say("وقفت الجلسة.") } catch (e: Throwable) { CrashGuard.log(e) }
        })

        host = FrameLayout(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(420))
        }
        col.addView(host)

        val sv = ScrollView(ctx).apply { addView(col) }
        return sv
    }

    private fun say(t: String) {
        status?.text = t
    }

    private fun hasMic(): Boolean = try {
        requireContext().checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    } catch (e: Throwable) { CrashGuard.log(e); false }

    private fun begin() {
        if (!hasMic()) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), MIC_CODE)
            say("محتاجين إذن الميكروفون عشان نسمعك. لو رفضت، افتحه من: الإعدادات ← التطبيقات ← دفتري ← الأذونات ← الميكروفون.")
            return
        }
        val e = engine ?: buildEngine().also { engine = it; host?.addView(it) }
        if (!started) {
            say("بنجهّز المحرك…")
            e.load(passage)
        } else {
            e.startSession(passage)
        }
    }

    private fun buildEngine(): TilawaEngine {
        val e = TilawaEngine(requireContext())
        e.listener = object : TilawaListener {
            override fun onReady(createMs: Long, tier: String?, backend: String?) {
                say("المحرك جاهز. بنسمعك من «${passage.surah}:${passage.fromAyah}».")
                started = true
                try { e.startSession(passage) } catch (x: Throwable) { CrashGuard.log(x) }
            }

            override fun onStarted(p: TilawaPassage) {
                say("بدأت الجلسة: السورة ${p.surah}، من ${p.fromAyah} إلى ${p.toAyah}.")
            }

            override fun onSession(summary: TilawaSessionSummary, warningsJson: String) {
                try {
                    TilawaStore.recordSession(requireContext(), passage, summary, warningsJson)
                } catch (x: Throwable) { CrashGuard.log(x) }
                val w = summary.warnings
                say(
                    "خلصت الجلسة: سمعنا ${summary.words} كلمة في ${"%.0f".format(summary.audioSeconds)} ثانية، " +
                        "وفيها $w موضع شك. اتخزنت في سجل التسميع."
                )
                started = false
            }

            override fun onSlowDevice(keepUp: Double) {
                say("الجهاز مش لاحق على التحليل (سرعة ${"%.2f".format(keepUp)}×). الجلسة اتوقفت لوحدها — جرّب مقطع أقصر.")
                started = false
            }

            override fun onError(stage: String, message: String) {
                say("ما تمّش: $stage — $message. جرّب تاني، ولو فضلت المشكلة قول لنا.")
                started = false
            }
        }
        return e
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        if (requestCode == MIC_CODE) {
            if (hasMic()) { try { begin() } catch (e: Throwable) { CrashGuard.log(e) } }
            else say("من غير إذن الميكروفون مش هنقدر نسمعك. الصلاحية من: الإعدادات ← التطبيقات ← دفتري ← الأذونات ← الميكروفون.")
            return
        }
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
    }

    override fun onDestroyView() {
        try { engine?.destroySafely() } catch (e: Throwable) { CrashGuard.log(e) }
        engine = null
        host = null
        status = null
        startBtn = null
        super.onDestroyView()
    }

    companion object {
        private const val MIC_CODE = 91
    }
}
