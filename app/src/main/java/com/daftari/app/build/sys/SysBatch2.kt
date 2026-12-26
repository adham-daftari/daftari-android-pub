package com.daftari.app.build.sys

import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONObject
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime

/** الدفعة ٢: SYS-30 · SYS-34 · SYS-52 · SYS-99 */

// ---------------------------------------------------------------- SYS-30
class Sys30 : Fragment() {
    private lateinit var col: LinearLayout
    private val sections = listOf("الأرقام والتواريخ", "الروابط", "النص المختلط", "أسماء الكتب", "الأرقام الهندية")
    private val dirs = listOf("تلقائي", "من اليمين", "من الشمال")

    private fun reload() {
        val c = requireContext(); col.removeNewViewsIfAny()
        val st = S.store(c, "s30")
        val map = st.list().associateBy { it.optString("section") }
        val s = S.section(c, col, "اتجاهات العرض", "لكل نوع نص", "▦")
        sections.forEach { sec ->
            val cur = map[sec]?.optInt("dir", 0) ?: 0
            B4.hr(c, s, 4, 4)
            s.addView(B4.text(c, sec, 13.5f, B4.ink(c), bold = true))
            s.addView(S.seg(c, dirs, cur) { pick ->
                val o = map[sec]
                if (o == null) st.add(JSONObject().put("section", sec).put("dir", pick))
                else st.update(o.optString("id")) { it.put("dir", pick) }
                reload()
            })
        }
        val ltr = st.list().count { it.optInt("dir", 0) == 2 }
        val rtl = st.list().count { it.optInt("dir", 0) == 1 }
        S.kv(c, s, "أقسام على «من الشمال»", ltr.toString(), bold = true)
        S.kv(c, s, "أقسام على «من اليمين»", rtl.toString(), bold = true)
        S.note(c, s, "«تلقائي» = التطبيق بيحدد حسب المحتوى. الاختيار اليدوي بيتقدّم عليه.")

        val prev = S.section(c, col, "معاينة", "نفس الاختيار على نص فعلي", "◉")
        val samples = mapOf(
            "الأرقام والتواريخ" to "12:36 · 2026-12-13",
            // ٢٦ ديسمبر ٢٠٢٦ — كان ده رابط على مضيف بتاعنا (files.instinct.com). المضيف
            // ده بنية تحتية داخلية، ومش حاجة المستخدم يشوفها. المعاينة محتاجة شكل رابط
            // طويل بس، فبنتخدم نطاق محجوز للتوثيق (example.com) — مش مضيف حقيقي.
            "الروابط" to "example.com/daftari/1234",
            "النص المختلط" to "سورة الملك page 562",
            "أسماء الكتب" to "فتح الباري — Ibn Hajar",
            "الأرقام الهندية" to "1234567890"
        )
        sections.forEach { sec ->
            val d = map[sec]?.optInt("dir", 0) ?: 0
            val tv = B4.text(c, samples[sec] ?: "", 13f, B4.ink(c)).apply {
                textDirection = when (d) { 1 -> View.TEXT_DIRECTION_RTL; 2 -> View.TEXT_DIRECTION_LTR; else -> View.TEXT_DIRECTION_FIRST_STRONG }
                setPadding(0, B4.dp(c, 6), 0, B4.dp(c, 6))
            }
            prev.addView(B4.text(c, sec, 10.5f, B4.muted(c)))
            prev.addView(tv)
        }
        B4.footer(c, col, "الاتجاه محفوظ لكل نوع نص — مش إعداد عام واحد")
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "اتجاهات العرض", "SYS-30 · لكل نوع نص")
        col = c0; reload(); return sv
    }
}

private fun LinearLayout.removeNewViewsIfAny() { removeAllViews() }

// ---------------------------------------------------------------- SYS-34
class Sys34 : Fragment() {
    private lateinit var col: LinearLayout
    // ١٦ ديسمبر ٢٠٢٦: محرر النص الحر اتشال — السبيك بيطلب «قوالب ثابتة… دون ذكاء اصطناعي»
    // والتطبيق هو اللي بيملا العلامات. المحرك في prayer/NotifTemplates، ومستهلكه الحقيقي
    // هو AdhanReceiver اللي بيبني نص الإشعار من المفتاحين s34_title/s34_body.
    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val t = com.daftari.app.prayer.NotifTemplates

        val s = S.section(c, col, "نص الإشعار", "قوالب ثابتة", "◉")
        S.kv(c, s, "قوالب معتمدة", com.daftari.app.U.digits(t.APPROVED.size.toString()), bold = true)
        S.kv(c, s, "علامات مسموحة", t.ALLOWED.joinToString(" · ") { "{$it}" }) // digits-ok: أسماء علامات نصية مش أرقام
        S.note(c, s, "العلامات بتتملا من التطبيق. أي قالب فيه علامة مش في القايمة بيترفض، والإشعار بيرجع للقالب الافتراضي.")
        val chosen = S.prefs(c).get("s34_body", "")
        t.APPROVED.forEach { tpl ->
            B4.hr(c, s, 5, 4)
            val why = t.rejectReason(tpl)
            val on = chosen == tpl.body
            val r = B4.hrow(c)
            r.addView(B4.text(c, tpl.id, 12f, if (on) B4.accentInk(c) else B4.ink(c), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            r.addView(B4.text(c, if (why != null) "مرفوض" else if (on) "المختار" else "معتمد", 10.5f,
                if (why != null) B4.bad(c) else if (on) B4.accentInk(c) else B4.ok(c), bold = true))
            s.addView(r)
            s.addView(B4.text(c, tpl.body, 11.5f, B4.ink(c)).apply { setPadding(0, B4.dp(c, 4), 0, 0) })
            // المصدر مع المعاينة (مش في الإشعار نفسه — طويل) زي ما أمر مدقق المحتوى.
            if (tpl.source.isNotBlank()) s.addView(B4.text(c, "المصدر: " + tpl.source, 10f, B4.muted(c)))
            if (tpl.whenTo.isNotBlank()) s.addView(B4.text(c, "الوقت: " + tpl.whenTo, 10f, B4.muted(c)))
            if (why != null) s.addView(B4.text(c, why, 10.5f, B4.bad(c)))
            if (why == null && !on) {
                val pick = B4.text(c, "استخدم القالب ده", 11f, B4.blue(c), bold = true).apply {
                    isClickable = true
                    setPadding(0, B4.dp(c, 6), 0, 0)
                    setOnClickListener {
                        S.prefs(c).put("s34_title", tpl.title); S.prefs(c).put("s34_body", tpl.body); reload()
                    }
                }
                s.addView(pick)
            }
        }

        val prev = S.section(c, col, "المعاينة", "بقيم تجريبية", "▤")
        val sampleTime = com.daftari.app.U.digits("3:20 م")
        prev.addView(B4.text(c, t.render(t.title(c), "العصر", sampleTime, "القاهرة"), 15f, B4.ink(c), bold = true))
        prev.addView(B4.text(c, t.render(t.body(c), "العصر", sampleTime, "القاهرة"), 12.5f, B4.muted(c)).apply {
            setPadding(0, B4.dp(c, 4), 0, 0)
        })
        S.note(c, prev, "المعاينة بقيم تجريبية. الإشعار الفعلي بياخد الوقت والمدينة من مواقيت الصلاة ومن إعداداتك.")
        B4.footer(c, col, "مفيش محرر نص حر — القوالب معتمدة من التطبيق، وأي قالب جديد محتاج اعتماد")
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "نص الإشعار", "SYS-34 · قوالب بعلامات")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- SYS-52
class Sys52 : Fragment() {
    private lateinit var col: LinearLayout
    private val sections = listOf("الرئيسية", "المصحف", "الأذكار", "السبحة", "المزيد")

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val st = S.store(c, "s52")
        val order = st.list().sortedBy { it.optInt("pos", 0) }.map { it.optString("name") }.ifEmpty { sections }
        val keys = st.list().associate { it.optString("name") to it.optString("key") }
        val dup = keys.values.filter { it.isNotBlank() }.groupBy { it }.filter { it.value.size > 1 }.keys

        val s = S.section(c, col, "التنقل بلوحة المفاتيح", "الترتيب والاختصارات", "⌨")
        S.kv(c, s, "عناصر في المسار", com.daftari.app.U.digits(order.size.toString()), bold = true)
        S.kv(c, s, "اختصارات متعارضة", if (dup.isEmpty()) "مفيش" else dup.joinToString(" · "), bold = true,
            color = if (dup.isEmpty()) B4.ok(c) else B4.bad(c))
        S.note(c, s, "المسار = ترتيب التنقل بالتاب. الاختصار = مفتاح يوديك للقسم على طول. لو مفتاحين لنفس الحرف، الشاشة بتعلّمهم بالأحمر.")

        order.forEachIndexed { i, name ->
            B4.hr(c, s, 4, 4)
            val r = B4.hrow(c)
            r.addView(B4.text(c, "${i + 1}. $name", 13.5f, B4.ink(c), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            // كان بيلزق «Alt+» وبعدها فاضي لما المفتاح مش مضبوط، فيطلع سطر مالوش معنى.
            r.addView(B4.text(c, keys[name]?.takeIf { it.isNotBlank() }?.let { "Alt+" + it } ?: "لم يُضبط", 11f, B4.muted(c)))
            s.addView(r)
            val acts = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 4) } }
            B4.addW(acts, B4.text(c, "↑", 14f, B4.ink(c), bold = true).apply {
                contentDescription = "تحريك لأعلى"
                background = B4.rounded(c, B4.soft(c), 10); setPadding(B4.dp(c, 12), B4.dp(c, 4), B4.dp(c, 12), B4.dp(c, 4)); isClickable = true
                setOnClickListener { move(st, order, i, -1) }
            }, 1f, 0)
            B4.addW(acts, B4.text(c, "↓", 14f, B4.ink(c), bold = true).apply {
                contentDescription = "تحريك لأسفل"
                background = B4.rounded(c, B4.soft(c), 10); setPadding(B4.dp(c, 12), B4.dp(c, 4), B4.dp(c, 12), B4.dp(c, 4)); isClickable = true
                setOnClickListener { move(st, order, i, 1) }
            }, 1f, 8)
            B4.addW(acts, B4.text(c, "مفتاح", 11.5f, B4.accentInk(c), bold = true).apply {
                background = B4.rounded(c, B4.soft(c), 10); setPadding(B4.dp(c, 10), B4.dp(c, 5), B4.dp(c, 10), B4.dp(c, 5)); isClickable = true
                setOnClickListener {
                    S.ask(requireContext(), "اختصار $name", listOf("الحرف/الرقم" to (keys[name] ?: ""))) { v ->
                        val o = st.list().firstOrNull { it.optString("name") == name }
                        if (o != null) st.update(o.optString("id")) { it.put("key", v[0].take(1)) }
                        else st.add(JSONObject().put("name", name).put("pos", i).put("key", v[0].take(1)))
                        reload()
                    }
                }
            }, 1f, 8)
            s.addView(acts)
        }
        col.addView(B4.button(c, "رجّع الترتيب الافتراضي", filled = false) {
            S.confirm(requireContext(), "ترجّع الترتيب والاختصارات؟") { st.clear(); reload() }
        })
        B4.footer(c, col, "الترتيب والاختصارات محفوظين — التطبيق الفعلي عند الدمج")
    }

    private fun move(st: S.Store, order: List<String>, i: Int, delta: Int) {
        val j = i + delta
        if (j < 0 || j >= order.size) return
        val list = order.toMutableList()
        val t = list[i]; list[i] = list[j]; list[j] = t
        val existing = st.list().associateBy { it.optString("name") }
        st.clear()
        list.forEachIndexed { n, name ->
            val o = JSONObject().put("name", name).put("pos", n)
            o.put("key", existing[name]?.optString("key") ?: "")
            st.add(o)
        }
        reload()
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "التنقل بلوحة المفاتيح", "SYS-52 · المسار والاختصارات")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- SYS-99
class Sys99 : Fragment() {
    private lateinit var col: LinearLayout
    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        // `s99_side` · `s99_size` · `s99_hide` · `s99_target` اتشالوا (١٦ ديسمبر ٢٠٢٦): السبيك بيطلب
        // الزر نفسه («زر دائري فوق الشريط السفلي… يفتح شاشة ماذا أفعل الآن؟ ويتغير لونه وأيقونته»)
        // ومبيذكرش قطر ولا جهة ولا إخفاء ولا وقت مستهدف. الزر يفضل؛ الأربعة إعدادات اتشالوا.
        val barH = 64
        val margin = 16
        val btn = 56

        val s = S.section(c, col, "زر «الآن»", "فوق الشريط", "◉")
        S.kv(c, s, "قطر الزر", "$btn dp", bold = true)
        S.kv(c, s, "ارتفاع الشريط", "$barH dp")
        S.kv(c, s, "المسافة من أسفل", "$(barH + margin) dp", bold = true, color = B4.accentInk(c))
        S.kv(c, s, "المسافة من الحرف", "$margin dp")

        val prev = S.section(c, col, "المعاينة", "موضع الزر فوق الشريط", "▦")
        val stage = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            background = B4.rounded(c, B4.soft(c), 14)
            layoutParams = LinearLayout.LayoutParams(-1, B4.dp(c, barH + margin + btn + 20))
        }
        val row = B4.hrow(c).apply {
            // موضع فيزيائي ثابت (يمين) — كان بيتاخد من `s99_side` اللي اتشال.
            gravity = Gravity.BOTTOM or Gravity.RIGHT
            setPadding(B4.dp(c, margin), 0, B4.dp(c, margin), B4.dp(c, margin))
            layoutParams = LinearLayout.LayoutParams(-1, B4.dp(c, btn + margin))
        }
        row.addView(B4.text(c, "الآن", 13f, B4.fgOn(c, B4.navy(c), B4.cream(c)), bold = true).apply {
            gravity = Gravity.CENTER
            background = B4.rounded(c, B4.blue(c), btn / 2)
            layoutParams = LinearLayout.LayoutParams(B4.dp(c, btn), B4.dp(c, btn))
        })
        stage.addView(row)
        stage.addView(View(c).apply {
            background = B4.rounded(c, B4.navy(c), 0)
            layoutParams = LinearLayout.LayoutParams(-1, B4.dp(c, barH))
        })
        prev.addView(stage)
        B4.footer(c, col, "القياسات محسوبة من الاختيار — الزر نفسه بيتطبق عند الدمج")
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "زر «الآن»", "SYS-99 · عائم فوق الشريط")
        col = c0; reload(); return sv
    }
}
