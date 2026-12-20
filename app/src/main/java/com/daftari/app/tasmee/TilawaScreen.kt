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
import com.daftari.app.quran.QuranDb
import com.daftari.app.quran.ReciteAlign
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

    // ٢٠ ديسمبر ٢٠٢٦ — **وضع الإخفاء في الشاشة الحيّة** (قرار المالك): النص يتخفي،
    // والمكان الحالي يظهر، والغلط اللي اتقبض عليه يظهر، وزرار الإظهار في أي لحظة.
    // القيد الواقعي: المحرك مبيبلّغش عن كلمة-بكلمة — الـbridge فيه ready/started/slow/
    // session/error بس. فالمكان بيجي من `lastWord` في ملخص الجلسة، والغلط من
    // `warningsJson` (كل عنصر فيه `at` بصيغة "surah:ayah:word"). مفيش ادّعاء بتتبّع لحظي.
    private var verseView: android.widget.TextView? = null
    private var toggleView: android.widget.TextView? = null
    private var posView: android.widget.TextView? = null
    private var hideText = false
    private var lastWord: String? = null
    private var warnWords: MutableSet<String> = HashSet()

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

        // ---- نص المقطع + وضع الإخفاء ----
        val verseCard = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        posView = TextView(ctx).apply {
            text = "مكانك: —"
            textSize = 11f
            gravity = Gravity.CENTER
            setTextColor(ctx.resources.getColor(R.color.muted, null))
        }
        verseView = TextView(ctx).apply {
            textSize = 16f
            setLineSpacing(dp(4).toFloat(), 1f)
            textDirection = View.TEXT_DIRECTION_RTL
            setTextColor(ctx.resources.getColor(R.color.ink, null))
        }
        verseCard.addView(posView)
        verseCard.addView(verseView)
        val toggle = Ui.button(ctx, "إخفاء النص") {
            hideText = !hideText
            toggleView?.text = if (hideText) "إظهار النص" else "إخفاء النص"
            renderVerse()
        }
        toggleView = toggle
        verseCard.addView(toggle)
        col.addView(verseCard)
        renderVerse()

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
                // وضع الإخفاء: المكان من ملخص الجلسة، والغلط من مواضع الشك.
                lastWord = summary.lastWord
                warnWords = parseWarnWords(warningsJson)
                try { renderVerse() } catch (x: Throwable) { CrashGuard.log(x) }
            }

            override fun onProgress(surah: Int, ayah: Int, wordIndex: Int, wordText: String, confidence: Double) {
                // المكان اللحظي: بنعرض الكلمة اللي المحرك واقف عندها دلوقتي.
                if (wordText.isNotBlank()) {
                    lastWord = wordText
                    try { renderVerse() } catch (x: Throwable) { CrashGuard.log(x) }
                }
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

    /** كلمات المقطع من نفس مصدر نص باقي الشاشات (`QuranDb` + `ReciteAlign`). */
    private fun passageWords(): List<String> = try {
        val text = QuranDb.ayahs(requireContext(), passage.surah)
            .filter { it.first in passage.fromAyah..passage.toAyah }
            .joinToString(" ") { it.second }
        ReciteAlign.words(text)
    } catch (e: Throwable) { CrashGuard.log(e); emptyList() }

    private fun renderVerse() {
        val v = verseView ?: return
        val ws = passageWords()
        if (ws.isEmpty()) { v.text = ""; return }
        val sb = android.text.SpannableStringBuilder()
        for ((i, w) in ws.withIndex()) {
            val start = sb.length
            // المخفي: نقط. الظاهر: مكانك الحالي، أو الكلمة اللي عليها غلط، أو كل حاجة لو النص مكشوف.
            val shown = !hideText || w == lastWord || warnWords.contains(w)
            sb.append(if (shown) w else "•")
            if (shown && warnWords.contains(w)) {
                sb.setSpan(android.text.style.BackgroundColorSpan(
                    requireContext().resources.getColor(R.color.gold, null)),
                    start, sb.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            if (i < ws.size - 1) sb.append(" ")
        }
        v.text = sb
        posView?.text = when {
            lastWord.isNullOrBlank() -> "مكانك: — (لسه ما بدأش)"
            else -> "مكانك: «" + lastWord + "» من " + com.daftari.app.U.digits("${ws.size}") + " كلمة"
        }
    }

    /** مواضع الشك من `warningsJson` — عناصر {"cls","at","conf"} و`at` = "surah:ayah:word". */
    private fun parseWarnWords(json: String): MutableSet<String> {
        val out = HashSet<String>()
        try {
            val arr = org.json.JSONArray(json)
            for (i in 0 until arr.length()) {
                val at = arr.optJSONObject(i)?.optString("at").orEmpty()
                val w = at.split(':').getOrNull(2)?.trim().orEmpty()
                if (w.isNotEmpty()) out.add(w)
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
        return out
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
