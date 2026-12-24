package com.daftari.app.tasmee

import android.content.Context
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.U
import com.daftari.app.quran.QuranDb
import com.daftari.app.ui.design.DesignTokens
import com.daftari.app.ui.design.Sys
import java.util.Locale
import kotlin.concurrent.thread

/**
 * ٢٣ ديسمبر ٢٠٢٦ — **«سمّع بالصوت»: سطح مستقل، مش جزء من `TasmeeScreen`.**
 *
 * السبب قرارات مسجّلة لصاحب المشروع، مش رأي:
 *  - ١٥ ديسمبر: التسجيل اتشال من شاشة التسميع اليدوي عن قصد — التسميع اليدوي هو الميزة هناك.
 *  - ١٤ ديسمبر: التسميع بالصوت داخل نطاق العمل (اقرا وتوصل لموضعك).
 *  - ١٩–٢٠ ديسمبر: الميك **مقفول افتراضيًا** وبيتفتح لما المستخدم يختاره.
 *
 * فاللي هنا: زرار واحد بيفتح الميك، والتطبيق يقول للمستخدم هو عند أنهي آية. **مفيش حكم على
 * التلاوة** (كشف الغلط مش في النطاق)، ومفيش كلام قبل ما يسمع فعلًا.
 *
 * **اللي بيظهر للمستخدم جملة واحدة** — «إنت عند الآية ١ من سورة الكوثر». سطر `POSITION`
 * الخام بيفضل في اللوج للقياس، مش على الشاشة.
 */
class TasmeeVoiceScreen : Fragment() {

    private lateinit var column: LinearLayout

    /** بيسجّل دلوقتي؟ (الزرار بيقلب بين «ابدأ» و«إيقاف») */
    private var recording = false

    /** طلب إيقاف من الواجهة — حلقة التسجيل بتقراه وبتخرج. */
    private var stopAsked = false

    /** المحرك بيشتغل دلوقتي (تسجيل أو تحويل) — الزرار بيتقفل عشان مايتفتحش تسجيلين. */
    private var busy = false

    /** الجملة اللي المستخدم بيشوفها بعد التسجيل. */
    private var line: String? = null

    /** سطر توضيحي تحت الزرار (سبب الفشل أو حالة التنزيل) — بنص صريح، مش سكوت. */
    private var note: String? = null

    private fun dp(v: Int) = Sys.dp(requireContext(), v)

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        column = Sys.scrollColumn(ctx, 26).apply { Sys.paintScreen(this) }
        draw()
        return ScrollView(ctx).apply {
            clipToPadding = false
            setPadding(paddingLeft, paddingTop, paddingRight,
                (26 * resources.displayMetrics.density + 0.5f).toInt())
            Sys.paintScreen(this)
            addView(column)
        }
    }

    /**
     * الميك يتقفل مع الشاشة: بنطلب من حلقة التسجيل تخرج، وهي بتعمل `stop()` و`release()`
     * في `finally` جوّه [TasmeeAudio.record]. مفيش تسجيل بيفضل شغال في الخلفية.
     */
    override fun onDestroyView() {
        stopAsked = true
        recording = false
        super.onDestroyView()
    }

    private fun draw() {
        val ctx = requireContext()
        column.removeAllViews()
        column.addView(Sys.header(ctx, "سمّع بالصوت",
            "اقرا والتطبيق يسمعك ويقولك إنت عند أنهي آية. الميك بيتفتح لما تضغط «ابدأ التسميع»، " +
                "وبيقفل لما تسيب الشاشة."))

        // ٢٤ ديسمبر ٢٠٢٦ — قرار صاحب المشروع ١٠:١٦: التسميع ينزل في ٢٧ **موسوم «تجريبي»**،
        // وحدوده على الشاشة نفسها مش في التوثيق. السطر ده ثابت (مش كارت بيتطوى): المستخدم
        // لازم يعرف إن التطبيق بيحكم على **الموضع** بس، قبل ما يقرا كلمة واحدة.
        column.addView(Sys.text(
            ctx,
            "تسميع تجريبي — بيتابع موضعك، ومش بيحكم على التجويد.",
            9.5f, Sys.SUB, gravity = Gravity.CENTER
        ).apply { setPadding(0, dp(2), 0, dp(6)) })

        val ready = TasmeeEngine.ready(ctx)
        val card = Sys.card(ctx)
        // `Sys.card` بيرجّع الكارت من غير حشو داخلي (زي `TasmeeScreen`)، فالمحتوى بيتحط في صندوق بحشو.
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        card.addView(box)

        if (!ready) {
            // ١٤ ديسمبر — قرار صاحب المشروع: «المحرك مش جاهز» بالنص، وزرار تنزيل. مش نتظاهر بالسمع.
            box.addView(Sys.text(ctx, "المحرك مش جاهز", 12f, Sys.INK, bold = true))
            box.addView(Sys.text(ctx,
                "محرّك التسميع بيتنزّل مرة واحدة أول استخدام، وبعدها بيشتغل من غير إنترنت.",
                9.5f, Sys.INK2).apply { setPadding(0, dp(4), 0, dp(8)) })
            box.addView(pill(ctx, "نزّل المحرك", true) { download() })
        } else {
            box.addView(Sys.text(ctx, "المحرك جاهز", 12f, Sys.INK, bold = true))
            box.addView(Sys.text(ctx,
                if (recording) "بيسمعك دلوقتي… اضغط «إيقاف» لما تخلص."
                else "اضغط «ابدأ التسميع» واقرا. أول ما توقف، بيقولك إنت عند أنهي آية.",
                9.5f, Sys.INK2).apply { setPadding(0, dp(4), 0, dp(8)) })
            box.addView(pill(ctx,
                when {
                    busy && !recording -> "بيحوّل الصوت…"
                    recording -> "إيقاف"
                    else -> "ابدأ التسميع"
                }, !recording) {
                if (busy) return@pill
                if (recording) { stopAsked = true; note = "بيوقف ويحوّل…"; draw() }
                else start()
            })
        }
        column.addView(card)

        val l = line
        if (l != null) {
            column.addView(Sys.card(ctx).apply {
                addView(LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(14), dp(12), dp(14), dp(12))
                    addView(Sys.text(ctx, l, 15f, Sys.INK, bold = true, gravity = Gravity.CENTER)
                        .apply { setPadding(0, dp(4), 0, dp(4)) })
                    addView(Sys.text(ctx, "الموضع من اللي المحرك سمعه. لو مش دقيق، أعد التسجيل في مكان أهدى.",
                        9f, Sys.SUB, gravity = Gravity.CENTER))
                })
            })
        }

        val n = note
        if (n != null) {
            column.addView(Sys.text(ctx, n, 9.5f, Sys.SUB, gravity = Gravity.CENTER)
                .apply { setPadding(0, dp(6), 0, 0) })
        }
    }

    private fun start() {
        val ctx = requireContext()
        if (!TasmeeEngine.ready(ctx)) { note = "المحرك مش جاهز."; draw(); return }
        recording = true
        busy = true
        stopAsked = false
        line = null
        note = "بيسمعك… الحد الأقصى دقيقتين."
        draw()
        val act = activity
        thread(name = "tasmee-voice") {
            var msg: String? = null
            var out: String? = null
            try {
                val wav = TasmeeAudio.record(ctx, 120_000) { stopAsked }
                if (wav == null) {
                    msg = "مفيش تسجيل — الميك ما اتفتحش. اتأكد من إذن الميك في الإعدادات."
                } else {
                    recording = false
                    val hit = TasmeeEngine.run(ctx, wav)
                    if (hit == null) {
                        msg = "ما سمعتش آية معروفة. اقرا أقرب للميك وجرّب تاني."
                    } else {
                        out = sentence(hit)
                    }
                }
            } catch (e: Throwable) {
                CrashGuard.log(e)
                msg = "حصلت مشكلة في التسجيل."
            } finally {
                recording = false
                busy = false
                stopAsked = false
                val finMsg = msg
                val finOut = out
                act?.runOnUiThread {
                    if (isAdded) {
                        line = finOut
                        note = finMsg
                        draw()
                    }
                }
            }
        }
    }

    /** الجملة اللي المستخدم بيشوفها — سورة بالاسم ومدى الآيات. */
    private fun sentence(hit: SurahPosition.Hit): String {
        val ar = false
        val names = hit.unit.joinToString(" و ") { QuranDb.SURA_NAMES[it - 1] }
        val from = U.digits("${hit.fromAyah}", ar)
        val to = U.digits("${hit.toAyah}", ar)
        val range = if (hit.fromAyah == hit.toAyah) "الآية $from" else "الآيات $from–$to"
        return String.format(Locale.US, "إنت عند %s من سورة %s", range, names)
    }

    private fun download() {
        val ctx = requireContext()
        if (!TilawaModelInstaller.configured()) {
            note = "لينك المحرك مش متظبّط في النسخة دي، فمفيش تنزيل."
            draw()
            return
        }
        note = "بيبدأ التنزيل على الواي فاي…"
        draw()
        try {
            TilawaModelInstaller.start(ctx, allowMetered = false)
        } catch (e: Throwable) {
            CrashGuard.log(e)
            note = "التنزيل ما بدأش."
            draw()
            return
        }
        // بنقرا الحالة من المستودع نفسه، مش من تخمين: الشاشة بتتحدّث لما الملف يبقى جاهز.
        val act = activity
        thread(name = "tasmee-download") {
            var waited = 0
            while (waited < 600 && !TasmeeEngine.ready(ctx)) {
                Thread.sleep(2000)
                waited += 2
            }
            act?.runOnUiThread {
                if (isAdded) {
                    note = if (TasmeeEngine.ready(ctx)) null else "التنزيل لسه شغال — سيب الشاشة وارجع لها بعد شوية."
                    draw()
                }
            }
        }
    }

    private fun pill(ctx: Context, label: String, primary: Boolean, onClick: () -> Unit): View =
        // ٢٣ ديسمبر ٢٠٢٦ — **النص على الزر الذهبي حبر غامق، مش كريمي.** المراجع البصري
        // قاس `CREAM` على `GOLD` = ٢٫١٥:١ (المطلوب ٤٫٥)، و`INK` على نفس الذهبي = ٧٫٧٢:١.
        // نفس القاعدة اللي اتطبقت في مربّع التاب النشط.
        Sys.text(ctx, label, 10.5f, DesignTokens.INK,
            bold = true, gravity = Gravity.CENTER).apply {
            setPadding(dp(14), dp(7), dp(14), dp(7))
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = Sys.dpf(ctx, 18f)
                setColor(if (primary) DesignTokens.GOLD else DesignTokens.CREAM2)
            }
            isClickable = true
            setOnClickListener { try { onClick() } catch (e: Throwable) { CrashGuard.log(e) } }
        }
}
