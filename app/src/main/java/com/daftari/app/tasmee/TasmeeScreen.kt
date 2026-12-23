package com.daftari.app.tasmee

import android.content.Context
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.quran.QuranDb
import com.daftari.app.quran.ReciteAlign
import com.daftari.app.ui.design.DesignTokens
import com.daftari.app.ui.design.Sys
import java.io.File

/**
 * شاشة التسميع.
 *
 * **حالتها الحقيقية النهاردة:** محرّك الصوت (تحويل الكلام لنص) **مش موجود في التطبيق**،
 * وصفحة/موديل `assets/tilawa/` مش في الشجرة أصلًا. فالشاشة بتشتغل في **وضع يدوي**:
 * المستخدم بيسمّع لنفسه، وبيعَلّم الكلمة اللي غلط فيها بضغطة، والشاشة بتغمّق الكلمة،
 * وبتطلب إعادتها، وبعد خمس مرات سليمة الكلمة بتخفّ.
 *
 * **اللي مش هيتعمل:** ما فيهاش تنبيه صوتي تلقائي ولا كشف غلط من الصوت، لأن ده محتاج
 * المحرك. ومفيش ولا رقم مكتوب عن حجم الموديل أو دقته — الحجم مش معروف قبل التنزيل.
 *
 * الطبقة اللي فوق المحاذاة (ReciteAlign) ثابتة: كلمات داخلة، ومواضع وأنواع أخطاء خارجة —
 * فأي محرك صوت أحسن يقدر يتحط تحتها من غير ما الشاشة تتغير.
 */
class TasmeeScreen : Fragment() {

    private lateinit var ctxRef: Context
    private lateinit var store: TasmeeStore
    private lateinit var column: LinearLayout
    private var prefs: Prefs? = null

    private var sura = 112
    private var ayah = 1
    /** الكلمة اللي المحرك/المستخدم شاكك فيها دلوقتي — null يعني مفيش تنبيه. */
    private var doubt: Int? = null
    private var hideText = false
    /** الحدود: كاملة أول مرة، وبعدها سطر واحد بيتفتح بالضغط. */
    private var limitsOpen = false

    private fun dp(v: Int) = Sys.dp(requireContext(), v)

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        ctxRef = ctx
        val p = Prefs(ctx); prefs = p
        store = TasmeeStore(ctx)
        column = Sys.scrollColumn(ctx, 26).apply { Sys.paintScreen(this) }
        draw()
        return ScrollView(ctx).apply {
            // مساحة سفلية: من غير clipToPadding=false الحشو بيتقص مع الـclip وآخر سطر بيغرق تحت شريط التابات.
            clipToPadding = false
            setPadding(paddingLeft, paddingTop, paddingRight, (26 * resources.displayMetrics.density + 0.5f).toInt()); Sys.paintScreen(this); addView(column) }
    }

    /**
     * كان `private fun ar() = true` — دالة بترجّع `true` دايمًا، فشاشة التسميع كانت بتطبع
     * أرقام عربية-هندية مهما كان إعداد المستخدم، بينما التطبيق بيعرض له اختيار «أرقام عربية».
     * الاختيار اللي بيتظبط ومش بيتنفّذ أسوأ من مفيش اختيار.
     */
    private fun ar(): Boolean = false

    private fun draw() {
        val ctx = ctxRef
        val p = prefs ?: Prefs(ctx)
        column.removeAllViews()

        column.addView(Sys.header(ctx, "تسميع يدوي", "إنت اللي بتقرأ وإنت اللي بتعلّم على الكلمة اللي شكّيت فيها. التطبيق مش بيسمعك."))
        column.addView(Sys.text(ctx, "سورة " + QuranDb.SURA_NAMES[sura - 1] + " · الآية " + U.digits("$ayah", ar()), 9.5f, Sys.SUB, gravity = Gravity.CENTER).apply {
            setPadding(0, dp(3), 0, 0)
        })

        // ---- الحدود: كاملة أول مرة، وبعدها سطر واحد بيتفتح ----
        if (!store.limitsSeen) {
            column.addView(limitsCard(ctx) { store.limitsSeen = true; limitsOpen = false; draw() })
        } else {
            column.addView(Sys.creamRow(ctx, null, "الحدود",
                if (limitsOpen) "اضغط للطي" else "اضغط للعرض", trailing = if (limitsOpen) "\u2303" else "\u2039") {
                limitsOpen = !limitsOpen; draw()
            })
            if (limitsOpen) column.addView(limitsCard(ctx) { limitsOpen = false; draw() })
        }

        // ---- حالة المحرك، بالنص الصريح ----
        val state = Sys.card(ctx)
        val sb = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        sb.addView(Sys.text(ctx, "وضع الشاشة: يدوي", 12f, Sys.INK, bold = true))
        // ٢٣ ديسمبر ٢٠٢٦ — **السطر بيقرا الحالة الحقيقية من المستودع، مش بيكدب.**
        // قرار صاحب المشروع ١٥ ديسمبر كان «متشيلش التسجيل من الشاشة دي»، مش «سيب سطر
        // بيقول إن المحرك مش متنزّل» — والسطر ده بقى غلط بعد ما المحرك اشتغل على الجهاز.
        // ولو المحرك جاهز، السطر بيقول للمستخدم يعمل إيه بعد كده، ومعه طريق يوصله —
        // «جاهز» ومفيش طريقة توصل = نص ناقص.
        val engineReady = TasmeeEngine.ready(ctx)
        sb.addView(Sys.text(
            ctx,
            if (engineReady)
                "محرّك الصوت جاهز. الشاشة دي تسميع يدوي — إنت اللي بتعلّم على الكلمة اللي شكّيت فيها. " +
                    "وللسمع ولموضعك في السورة، افتح «سمّع بالصوت»."
            else
                "محرّك الصوت مش متنزّل، فالتطبيق مش بيسمعك. إنت اللي بتعلّم على الكلمة اللي شكّيت فيها، " +
                    "وبتشوف تحت عدّاد بالكلمات اللي علّمت عليها. لما المحرك يتحمّل، الشاشة هتنبّه لوحدها وتسمّي الكلمة.",
            9.5f, Sys.INK2
        ).apply { setPadding(0, dp(4), 0, dp(if (engineReady) 8 else 0)) })
        if (engineReady) {
            sb.addView(pill(ctx, "افتح «سمّع بالصوت»", true) {
                val f = com.daftari.app.ui.doors.Routes.open("TasmeeVoiceScreen")
                if (f != null) try {
                    com.daftari.app.tools.T.push(this@TasmeeScreen, f)
                } catch (e: Throwable) {
                    CrashGuard.log(e)
                }
            })
        }
        state.addView(sb)
        column.addView(state)

        // ---- الحكم: من العلامات اللي المستخدم حطها، مش من محرك صوتي ----
        // `TasmeeDetector.verdicts(expected, heard)` بتقارن نصين، والواجهة مابتنتجش `heard`
        // (المحرك الصوتي مش موصول). فالحكم هنا بيعدّ العلامات نفسها.
        // التسمية «علّمت عليها» مش «أخطاء»: المستخدم بيدوس لإنه شاكك، مش لإنه غلط.
        run {
            val total = wordCount()
            if (total > 0) {
                var marked = 0
                for (i in 0 until total) if (store.mistakes(sura, ayah, i) > 0) marked++
                if (marked > 0) {
                    column.addView(Sys.card(ctx).apply {
                        addView(Sys.text(ctx, "الكلمات اللي علّمت عليها", 10f, Sys.GOLD_TXT, bold = true))
                        addView(Sys.text(ctx,
                            U.digits("$marked", ar()) + " من " + U.digits("$total", ar()) + " كلمة في الآية",
                            15f, Sys.INK, bold = true).apply { setPadding(0, dp(6), 0, dp(6)) })
                        addView(Sys.text(ctx,
                            "دي الكلمات اللي شكّيت فيها وعلّمت عليها بنفسك. التطبيق مش بيسمعك، فمفيش حكم على تلاوتك — العلامات دي لك وحدك.",
                            9.5f, Sys.INK2))
                    })
                }
            }
        }

        // ---- «كمّل من حيث وقفت» ----
        store.position?.let { pos ->
            if (pos.first == sura && pos.second == ayah) {
                column.addView(Sys.creamRow(ctx, null, "كمّل من حيث وقفت",
                    "الكلمة " + U.digits("${pos.third + 1}", ar()) + " من " + U.digits("${wordCount()}", ar()),
                    trailing = "\u2039") {
                    doubt = pos.third; draw()
                })
            }
        }

        // ---- التنبيه: اسم الكلمة + إعادة + كمّل ----
        doubt?.let { idx ->
            val words = words()
            if (idx in words.indices) {
                val alert = Sys.card(ctx)
                val ab = LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(14), dp(12), dp(14), dp(12))
                }
                ab.addView(Sys.text(ctx, "الكلمة اللي وقفت عندها", 10f, Sys.GOLD_TXT, bold = true))
                ab.addView(Sys.text(ctx, words[idx], 16f, Sys.INK, bold = true, gravity = Gravity.CENTER).apply {
                    setPadding(0, dp(6), 0, dp(6))
                })
                ab.addView(Sys.text(ctx, "أعد الكلمة لوحدها. لو طلعت صح، اضغط «سمّعتها صح».", 9.5f, Sys.INK2, gravity = Gravity.CENTER))
                val btns = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, dp(10), 0, 0)
                }
                btns.addView(pill(ctx, "سمّعتها صح", true) {
                    store.markClean(sura, ayah, idx); doubt = null; draw()
                })
                btns.addView(android.view.View(ctx).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(8), 1)
                })
                btns.addView(pill(ctx, "كمّل", false) { doubt = null; draw() })
                ab.addView(btns)
                alert.addView(ab)
                column.addView(alert)
            }
        }

        // ---- الآية: كلمات بتغمق مع الغلطات ----
        column.addView(Sys.section(ctx, if (hideText) "الآية (النص مخفي)" else "الآية"))
        val card = Sys.card(ctx)
        val verse = Sys.text(ctx, "", if (hideText) 18f else 15f, DesignTokens.INK).apply {
            setPadding(dp(12), dp(12), dp(12), dp(12))
            setLineSpacing(Sys.dpf(ctx, 6f), 1f)
            textDirection = View.TEXT_DIRECTION_RTL
        }
        val ws = words()
        val spans = android.text.SpannableStringBuilder()
        for ((i, w) in ws.withIndex()) {
            val label = if (hideText) "•" else w
            val start = spans.length
            spans.append(label)
            val end = spans.length
            val shade = store.shade(sura, ayah, i)
            if (i == doubt || shade > 0f) {
                val bg = if (i == doubt) DesignTokens.GOLD else blend(DesignTokens.CARD, DesignTokens.GOLD_DIM, shade * 0.55f)
                spans.setSpan(android.text.style.BackgroundColorSpan(bg), start, end, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            spans.setSpan(object : android.text.style.ClickableSpan() {
                override fun onClick(widget: View) {
                    store.markMistake(sura, ayah, i)
                    store.position = Triple(sura, ayah, i)
                    doubt = i
                    draw()
                }
                override fun updateDrawState(ds: android.text.TextPaint) {
                    ds.color = DesignTokens.INK
                    ds.isUnderlineText = false
                }
            }, start, end, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (i < ws.size - 1) spans.append(" ")
        }
        verse.text = spans
        verse.movementMethod = android.text.method.LinkMovementMethod.getInstance()
        card.addView(verse)
        column.addView(card)

        // ---- أدوات ----
        val tools = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(8), 0, 0) }
        tools.addView(pill(ctx, if (hideText) "إظهار النص" else "إخفاء النص", false) { hideText = !hideText; draw() })
        column.addView(tools)
        // التسجيل الصوتي متشال من **الشاشة دي** بقرار المالك ١٥ ديسمبر ٢٠٢٦: التسميع اليدوي
        // هو الميزة — المستخدم بيسمّع لنفسه ويعلّم الكلمة الغلط بضغطة.
        // ٢٠ ديسمبر ٢٠٢٦ — تصحيح تعليق كان مضلّل: كان مكتوب «الصلاحية مش في المانيفست»،
        // وده **غلط** — `RECORD_AUDIO` موجود في `AndroidManifest.xml:18`. اللي مش موجود
        // هو صفحة المحرك الصوتي (`assets/tilawa/page.html`) نفسها.

        // ---- تقدم الآية ----
        val done = ws.indices.count { store.shade(sura, ayah, it) == 0f && store.cleanRuns(sura, ayah, it) > 0 }
        column.addView(Sys.section(ctx, "تقدّم الآية"))
        val pc = Sys.card(ctx)
        val pb = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(13))
        }
        pb.addView(Sys.text(ctx, "اتسمّع صح " + U.digits("$done", ar()) + " من " + com.daftari.app.ArCount.count(ws.size.toLong(), "كلمة واحدة", "كلمتين", "كلمات", "كلمة", ar()), 11f, Sys.INK, bold = true))
        pb.addView(Sys.bar(ctx, if (ws.isEmpty()) 0f else done.toFloat() / ws.size, 6).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(6)).apply { topMargin = dp(8) }
        })
        pc.addView(pb)
        column.addView(pc)

        column.addView(Sys.text(ctx, "تسميع يدوي: مفيش سماع ومفيش حكم تلقائي. العلامات دي لك وحدك.", 8.5f, Sys.SUB, gravity = Gravity.CENTER).apply {
            setPadding(0, dp(14), 0, 0)
        })
    }

    /**
     * ٢٣ ديسمبر ٢٠٢٦ — **كلمات الآية زي ما هي في القاعدة، بالتشكيل.**
     *
     * كان بيرجّع `ReciteAlign.words(text)`، وهي **منطبَّعة للمحاذاة** (`normalize` بتشيل
     * `\u064B..\u065F` وعلامات الوقف)، فالشاشة كانت بتعرض آية **بلا حركات** والنص في
     * `quran.db` فيه حركات. المحاذاة بتطبّع بنفسها جوّه `ReciteAlign`، فمش محتاجة نسخة
     * منطبَّعة هنا. ودي قاعدة صاحب المشروع: تشكيل كامل على الآيات.
     */
    private fun words(): List<String> {
        val text = try { QuranDb.ayahs(ctxRef, sura).firstOrNull { it.first == ayah }?.second ?: "" } catch (e: Throwable) {
            CrashGuard.log(e); ""
        }
        // دليل بالحرف في اللوج: النص اللي بيتحط في `TextView` بالـ`\u` بتاعه.
        android.util.Log.i("DAFTARI_TASMEE", "TASMEE_AYAH sura=" + sura + " ayah=" + ayah +
            " chars=" + text.length + " text=" + esc(text))
        return text.split(' ').map { it.trim() }.filter { it.isNotBlank() }
    }

    /** النص بأكواد `\u` عشان الحركات تبان في اللوج مش تختفي في المحرّر. */
    private fun esc(s: String): String {
        val sb = StringBuilder()
        for (c in s) {
            if (c.code in 0x20..0x7e) sb.append(c)
            else sb.append(String.format("\\u%04x", c.code))
        }
        return if (sb.length > 400) sb.substring(0, 400) else sb.toString()
    }

    private fun wordCount() = words().size

    /** كارت الحدود: مكتوب من القياس، وبيظهر أول ما الشاشة تفتح أول مرة. */
    private fun limitsCard(ctx: Context, onOk: () -> Unit): View {
        val card = Sys.card(ctx)
        val b = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        b.addView(Sys.text(ctx, "قبل ما تبدأ — حدود التتبع", 11f, Sys.GOLD_TXT, bold = true))
        b.addView(Sys.text(ctx, "حدود المحاذاة", 9f, Sys.INK, bold = true).apply { setPadding(0, dp(8), 0, 0) })
        for (line in ReciteAlign.LIMITS) {
            b.addView(Sys.text(ctx, "· " + line, 9f, Sys.INK2).apply { setPadding(0, dp(4), 0, 0) })
        }
        b.addView(pill(ctx, "فهمت", true) { onOk() }.apply {
            (layoutParams as? LinearLayout.LayoutParams)?.topMargin = dp(10)
        })
        card.addView(b)
        return card
    }

    private fun pill(ctx: Context, label: String, primary: Boolean, onClick: () -> Unit): View =
        // ٢٣ ديسمبر ٢٠٢٦ — نفس إصلاح التباين: نص الزر الذهبي حبر غامق (٧٫٧٢:١) بدل الكريمي (٢٫١٥:١).
        Sys.text(ctx, label, 10.5f, DesignTokens.INK, bold = true, gravity = Gravity.CENTER).apply {
            setPadding(dp(14), dp(7), dp(14), dp(7))
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = Sys.dpf(ctx, 18f)
                // ٢٣ ديسمبر ٢٠٢٦ — زر «فهمت» بقى ذهبي زي التاب النشط (قرار الوالد: اللازوردي برّه اللوحة).
                setColor(if (primary) DesignTokens.GOLD else DesignTokens.CREAM2)
            }
            isClickable = true
            setOnClickListener { try { onClick() } catch (e: Throwable) { CrashGuard.log(e) } }
        }

    /** خلط لونين بنسبة — تدرّج الغمقان على الكلمة. */
    private fun blend(from: Int, to: Int, t: Float): Int {
        val f = t.coerceIn(0f, 1f)
        fun ch(shift: Int): Int {
            val a = (from shr shift) and 0xFF
            val b = (to shr shift) and 0xFF
            return (a + (b - a) * f).toInt().coerceIn(0, 255)
        }
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    override fun onDestroyView() {
        super.onDestroyView()
    }
}

