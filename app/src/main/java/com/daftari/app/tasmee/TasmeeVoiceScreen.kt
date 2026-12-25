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
// ٢٥ ديسمبر ٢٠٢٦ — ثابت على مستوى الملف، مش companion object.
// أول محاولة حطّته في private companion object جوّه الـFragment، وkapt وقع بـ
// duplicate class: TasmeeStore · TasmeeDrop · Prefs — فئات مالهاش علاقة.
private const val RC_MIC = 411

class TasmeeVoiceScreen : Fragment() {

    private lateinit var column: LinearLayout

    private lateinit var store: TasmeeStore

    /** بيسجّل دلوقتي؟ (الزرار بيقلب بين «ابدأ» و«إيقاف») */
    private var recording = false

    /** طلب إيقاف من الواجهة — حلقة التسجيل بتقراه وبتخرج. */
    private var stopAsked = false

    /** المحرك بيشتغل دلوقتي (تسجيل أو تحويل) — الزرار بيتقفل عشان مايتفتحش تسجيلين. */
    private var busy = false

    /** المحاولة الأخيرة فشلت — الزرار بيقول «جرّب تاني». */
    private var failed = false

    /** الجملة اللي المستخدم بيشوفها بعد التسجيل. */
    private var line: String? = null

    /** سطر توضيحي تحت الزرار (سبب الفشل أو حالة التنزيل) — بنص صريح، مش سكوت. */
    private var note: String? = null

    // ---- ٢٤ ديسمبر ٢٠٢٦: وضع الإخفاء (الكلمة اللي اتقالت تسقط) ----

    /** اختياري، والافتراضي مقفول — الاختيار محفوظ في [TasmeeStore.hideSaid]. */
    private var hideMode = false

    /** خطة العرض من آخر تسميع: كلمة بكلمة، اتقالت ولا لأ. `null` = مفيش نص نعرضه. */
    private var plan: TasmeeDrop.Plan? = null

    /** كام كلمة اتسقطت في العرض التدريجي (بتزيد واحدة كل [REVEAL_STEP_MS]). */
    private var shownDrops = 0

    /** النص اللي بيتحدّث في مكانه — مش بنعيد رسم الشاشة كل خطوة. */
    private var verseView: android.widget.TextView? = null

    /** عدّاد الإسقاط تحت النص. */
    private var countView: android.widget.TextView? = null

    /** الخطوة الجاية في العرض التدريجي — بتتشال مع الشاشة. */
    private var ticker: Runnable? = null

    private companion object {
        /** سرعة الإسقاط التدريجي. */
        const val REVEAL_STEP_MS = 180L

        /** ظل ذهبي خفيف على الكلمة الجاية — علامة موضع، **مش** علامة غلط. */
        const val CURSOR_TINT = 0x33C9A227
    }

    private fun dp(v: Int) = Sys.dp(requireContext(), v)

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        store = TasmeeStore(ctx)
        hideMode = store.hideSaid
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
        stopReveal()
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
                    failed -> "جرّب تاني"
                    else -> "ابدأ التسميع"
                }, !recording) {
                if (busy) return@pill
                if (recording) { stopAsked = true; note = "بيوقف ويحوّل…"; draw() }
                else start()
            })
        }
        column.addView(card)

        // ---- وضع الإخفاء: زرار مستقل، والافتراضي مقفول ----
        // ٢٤ ديسمبر ٢٠٢٦ — القرار: الوضع **اختياري**. اللي بيفتح الشاشة أول مرة مش لازم
        // يتفاجئ بشاشة بتفضى؛ ولو حبّه، بيفتحه بضغطة ويفضل مفتوح زي ما سابه.
        val toggle = pill(ctx, if (hideMode) "وضع الإخفاء: مفتوح" else "وضع الإخفاء: مقفول", false) {
            hideMode = !hideMode
            store.hideSaid = hideMode
            if (!hideMode) { stopReveal(); shownDrops = 0 }
            draw()
        }
        toggle.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(8) }
        column.addView(toggle)

        // ---- الآية: الكلمة اللي اتقالت سقطت، والجاية عليها علامة ----
        val p = plan
        if (hideMode && p != null && p.total > 0) {
            column.addView(Sys.section(ctx, "الآية — اللي اتقال سقط"))
            val card2 = Sys.card(ctx)
            val b2 = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(12), dp(12), dp(12))
            }
            // النص بيتحط مرة واحدة، وبعد كده بيتحدّث في مكانه — إعادة رسم الشاشة كل
            // خطوة كانت هتزحزح السكرول وتقطع الإسقاط.
            val tv = Sys.text(ctx, "", 18f, DesignTokens.INK).apply {
                setLineSpacing(Sys.dpf(ctx, 8f), 1f)
                textDirection = View.TEXT_DIRECTION_RTL
            }
            verseView = tv
            b2.addView(tv)
            val cnt = Sys.text(ctx, "", 9.5f, Sys.INK, bold = true).apply { setPadding(0, dp(8), 0, 0) }
            countView = cnt
            b2.addView(cnt)
            b2.addView(Sys.text(ctx,
                "اللي اختفى = المحرك أكد إنك قلته. اللي عليه ظل ذهبي = الكلمة اللي جاية تقراها. " +
                    "الكلمة اللي المحرك مش واثق فيها بتفضل ظاهرة — الإخفاء الغلط يخلّيك تفتكر إنك غلط وإنت صح.",
                9f, Sys.INK2).apply { setPadding(0, dp(6), 0, 0) })
            // حدود الوضع مكتوبة على الشاشة، مش في التوثيق: الإخفاء بيتمشي **بعد** التسجيل
            // بترتيب اللي اتسمع، مش لحظة بلحظة (المحرك بيحلل بعد ما توقف).
            b2.addView(Sys.text(ctx,
                "الإخفاء بيمشي بترتيب اللي اتسمع بعد ما التسجيل يخلص — مش لحظة بلحظة.",
                8.5f, Sys.SUB).apply { setPadding(0, dp(4), 0, 0) })
            card2.addView(b2)
            column.addView(card2)
            renderVerse()
        } else {
            verseView = null
            countView = null
        }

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

    /** نتيجة طلب إذن الميك: موافقة ⇒ يبدأ فورًا · رفض ⇒ رسالة وطريق. */
    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != RC_MIC) return
        if (grantResults.isNotEmpty() &&
            grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            failed = false
            start()
        } else {
            note = "إذن الميك مرفوض. من إعدادات التطبيق ← الأذونات، فعّل الميك، وبعدين اضغط «جرّب تاني»."
            failed = true
            draw()
        }
    }

    private fun start() {
        val ctx = requireContext()
        if (!TasmeeEngine.ready(ctx)) { note = "المحرك مش جاهز."; draw(); return }
        // ٢٥ ديسمبر ٢٠٢٦ — إذن الميك كان مش متطلوب خالص في الشاشة دي. الحزمة بتعلن
        // RECORD_AUDIO لكن الشاشة مكانتش بتطلبه ولا بتفحصه، فلو المستخدم ما وافقش من
        // شاشة تانية، AudioRecord بيرمي SecurityException والتطبيق يقول «حصلت مشكلة في
        // التسجيل» — رسالة عامة مابتقولش السبب ولا بتوري طريق.
        if (androidx.core.content.ContextCompat.checkSelfPermission(
                ctx, android.Manifest.permission.RECORD_AUDIO
            ) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            note = "محتاج إذن الميك عشان أسمعك. اضغط «سماح» في الطلب اللي ظهر."
            failed = true
            draw()
            requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), RC_MIC)
            return
        }
        recording = true
        busy = true
        stopAsked = false
        failed = false
        line = null
        // تسميع جديد = خطة جديدة؛ عرض قديم بيفضل على الشاشة يبقى كدب.
        stopReveal()
        plan = null
        shownDrops = 0
        note = "بيسمعك… الحد الأقصى دقيقتين."
        draw()
        val act = activity
        thread(name = "tasmee-voice") {
            var msg: String? = null
            var out: String? = null
            var nextPlan: TasmeeDrop.Plan? = null
            try {
                // ٢٥ ديسمبر ٢٠٢٦ — كاشف السكوت: أول ٣ ثواني من غير صوت مسموع ⇒
                // «الميك مش سامع حاجة» فورًا. المستخدم مش محتاج مهلة أقصر، محتاج يعرف
                // بسرعة إن الميك مش شغال بدل ما يستنى ويطلع له «ما سمعتش آية».
                var silent = false
                val wav = TasmeeAudio.record(ctx, 120_000, { stopAsked }, 3_000) {
                    silent = true
                    stopAsked = true
                }
                if (silent) {
                    msg = "الميك مش سامع حاجة — اتأكد إنه مش مكتوم أو مشغول بتطبيق تاني، وجرّب تاني."
                } else if (wav == null) {
                    msg = "مفيش تسجيل — الميك ما اتفتحش. اتأكد إن فيه مايك وإن الإذن مفعّل، وجرّب تاني."
                } else if (wav.length() < 1024L) {
                    // ملف فاضي مش زي ملف مش موجود: قبل كده كان بيكمّل للمحرك ويرجع
                    // «ما سمعتش آية معروفة» — رسالة بتلوم القارئ على ميك ساكت.
                    msg = "مفيش صوت اتسجل. اتأكد إن الميك مش مشغول بتطبيق تاني وجرّب تاني."
                } else {
                    recording = false
                    val outcome = TasmeeEngine.runOutcome(ctx, wav)
                    if (outcome == null || outcome.hit == null) {
                        msg = "ما سمعتش آية معروفة. اقرا أقرب للميك وجرّب تاني."
                    } else {
                        out = sentence(outcome.hit)
                        // ٢٤ ديسمبر ٢٠٢٦ — الخطة بتتحسب هنا، على الخيط الجانبي: قاعدة المصحف
                        // والمحاذاة مش شغل واجهة. الواجهة بتستقبلها جاهزة.
                        nextPlan = buildPlan(ctx, outcome.hit, outcome.text)
                    }
                }
            } catch (e: Throwable) {
                CrashGuard.log(e)
                msg = if (e is SecurityException)
                    "إذن الميك مرفوض. من إعدادات التطبيق ← الأذونات، فعّل الميك، وبعدين اضغط «جرّب تاني»."
                else "حصلت مشكلة في التسجيل. جرّب تاني."
            } finally {
                recording = false
                busy = false
                stopAsked = false
                val finMsg = msg
                val finOut = out
                val finPlan = nextPlan
                act?.runOnUiThread {
                    if (isAdded) {
                        line = finOut
                        note = finMsg
                        if (finMsg != null) failed = true
                        plan = finPlan
                        shownDrops = 0
                        draw()
                        if (hideMode && finPlan != null) startReveal()
                    }
                }
            }
        }
    }

    /**
     * ٢٤ ديسمبر ٢٠٢٦ — **خطة الإخفاء من اللي المحرك سمعه.**
     *
     * بناخد كلمات **الآيات اللي الموضع وقف عليها** زي ما هي في القاعدة (بالتشكيل) ونحاذيها
     * مع نص المحرك. كلمات برّه المدى مابتتعرضش أصلًا، فمفيش كلمة "ساقطة" في مكان ما
     * اتقراش. البسملة بتتشال من أول آية بنفس دالة الموضع (`SurahPosition.stripBasmala`)
     * — وإلا حروفها الزايدة بتنزّل تغطية أول كلمة والحكم عليها بيبقى غلط.
     */
    private fun buildPlan(ctx: Context, hit: SurahPosition.Hit, heard: String): TasmeeDrop.Plan? {
        val sura = hit.unit.firstOrNull() ?: return null
        val ayahs = try {
            QuranDb.ayahs(ctx, sura)
        } catch (e: Throwable) {
            CrashGuard.log(e)
            return null
        }
        val words = ArrayList<String>()
        for (row in ayahs) {
            val num = row.first
            if (num < hit.fromAyah || num > hit.toAyah) continue
            val text = if (num == hit.fromAyah) SurahPosition.stripBasmala(sura, row.second) else row.second
            for (w in text.split(' ')) if (w.isNotBlank()) words.add(w.trim())
        }
        if (words.isEmpty()) return null
        return TasmeeDrop.plan(words, heard)
    }

    /**
     * رسم النص. **الكلمة بتتحط كاملة بحركاتها** — التقطيع على المسافات بس، فالكلمة وحدة
     * واحدة ومفيش قصّ جوّه الكلمة ولا حركات بتسيب الجذر. الإخفاء لون شفاف على مدى
     * الكلمة كلها، والمسافة بتفضل في مكانها فالسطر مايتزحزحش والمستخدم مايضيعش.
     */
    private fun renderVerse() {
        val tv = verseView ?: return
        val p = plan ?: return
        val order = p.dropOrder()
        val upto = shownDrops.coerceIn(0, order.size)
        val dropped = HashSet<Int>(upto * 2 + 1)
        for (k in 0 until upto) dropped.add(order[k])
        val sb = android.text.SpannableStringBuilder()
        for ((i, w) in p.words.withIndex()) {
            val start = sb.length
            sb.append(w.text)
            val end = sb.length
            if (dropped.contains(i)) {
                sb.setSpan(
                    android.text.style.ForegroundColorSpan(0x00000000), start, end,
                    android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            } else if (i == p.cursor) {
                sb.setSpan(
                    android.text.style.BackgroundColorSpan(CURSOR_TINT), start, end,
                    android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }
            if (i < p.words.size - 1) sb.append(" ")
        }
        tv.text = sb
        countView?.text = "اتسقط " + dropped.size + " من " + p.total + " كلمة"
    }

    /** الإسقاط التدريجي: كلمة كل [REVEAL_STEP_MS]، بترتيب اللي اتسمع. */
    private fun startReveal() {
        val p = plan ?: return
        stopReveal()
        shownDrops = 0
        renderVerse()
        val order = p.dropOrder()
        if (order.isEmpty()) return
        val v = view ?: return
        val r = object : Runnable {
            override fun run() {
                if (!isAdded) return
                shownDrops = (shownDrops + 1).coerceAtMost(order.size)
                renderVerse()
                if (shownDrops < order.size) v.postDelayed(this, REVEAL_STEP_MS)
            }
        }
        ticker = r
        v.postDelayed(r, REVEAL_STEP_MS)
    }

    private fun stopReveal() {
        val r = ticker ?: return
        view?.removeCallbacks(r)
        ticker = null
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
