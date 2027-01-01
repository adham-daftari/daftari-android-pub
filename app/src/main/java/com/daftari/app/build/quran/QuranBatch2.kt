package com.daftari.app.build.quran

import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.text.InputType
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONArray
import org.json.JSONObject

/** الدفعة ٢: QURAN-06 · QURAN-12 · QURAN-24 · QURAN-25 */

// ---------------------------------------------------------------- QURAN-06
class Quran06 : Fragment() {
    private lateinit var col: LinearLayout
    private val cats = listOf("قرآني", "حديثي", "فقهي", "شرعي عام")

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val st = Q.store(c, "q06"); val all = st.list()
        val sourced = all.count { it.optString("source").isNotBlank() }

        // ٢٦ ديسمبر ٢٠٢٦ — **صفر عريان = رسالة مطوّر.** الشاشة كانت بتقول «0 مصطلح».
        val s = Q.section(c, col, "المصطلحات",
            if (all.isEmpty()) "غير متاح في هذه النسخة"
            else com.daftari.app.U.digits(all.size.toString()) + " مصطلح", "▦")
        Q.kv(c, s, "بمصدر موثّق", com.daftari.app.U.digits(sourced.toString()), bold = true, color = B4.ok(c))
        Q.kv(c, s, "محتاج مصدر", com.daftari.app.U.digits((all.size - sourced).toString()), bold = true, color = B4.bad(c))
        Q.kv(c, s, "نسبة التوثيق", if (all.isEmpty()) "—" else Q.pct(c, sourced * 100.0 / all.size), bold = true)
        cats.forEach { cat ->
            Q.kv(c, s, cat, all.count { it.optString("cat") == cat }.toString())
        }
        Q.note(c, s, "كل تعريف هنا لازم يكون معاه مصدر مكتوب. المصطلح اللي بلا مصدر بيتعلّم «محتاج مصدر» ومش بيتعرض كتعريف معتمد.")

        cats.forEach { cat ->
            val list = all.filter { it.optString("cat") == cat }
            val card = Q.section(c, col, cat, com.daftari.app.U.digits(list.size.toString()) + " مصطلح", "◉")
            if (list.isEmpty()) Q.emptyState(c, card, "مفيش مصطلحات في «$cat».")
            list.forEach { o ->
                B4.hr(c, card, 5, 4)
                val h = B4.hrow(c)
                h.addView(B4.text(c, o.optString("term"), 14f, B4.ink(c), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
                h.addView(B4.text(c, if (o.optString("source").isNotBlank()) "موثّق" else "محتاج مصدر", 10.5f,
                    if (o.optString("source").isNotBlank()) B4.ok(c) else B4.bad(c), bold = true))
                card.addView(h)
                if (o.optString("def").isNotBlank()) card.addView(B4.text(c, o.optString("def"), 12f, B4.ink(c)))
                if (o.optString("source").isNotBlank()) card.addView(B4.text(c, "المصدر: " + o.optString("source"), 10.5f, B4.muted(c)))
                h.setOnClickListener {
                    Q.ask(requireContext(), "تعديل المصطلح", listOf("المصطلح" to o.optString("term"), "التعريف" to o.optString("def"),
                        "المصدر" to o.optString("source"))) { v ->
                        st.update(o.optString("id")) { it.put("term", v[0]).put("def", v[1]).put("source", v[2]) }; reload()
                    }
                }
                h.setOnLongClickListener {
                    Q.confirm(requireContext(), "تحذف «" + o.optString("term") + "»؟") { st.remove(o.optString("id")); reload() }; true
                }
            }
            col.addView(B4.button(c, "مصطلح في «$cat»") {
                Q.ask(requireContext(), "مصطلح $cat", listOf("المصطلح" to "", "التعريف" to "", "المصدر (كتاب/باب/صفحة)" to "")) { v ->
                    if (v[0].isNotBlank()) {
                        st.add(JSONObject().put("term", v[0]).put("def", v[1]).put("source", v[2]).put("cat", cat)); reload()
                    }
                }
            })
        }
        B4.footer(c, col, "الشاشة بتخزّن وتعرض — مفيش تعريف مكتوب من عندنا")
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "المصطلحات", "شرعية · حديثية · فقهية · قرآنية")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- QURAN-12
class Quran12 : Fragment() {
    private lateinit var col: LinearLayout
    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val cards = Q.store(c, "q33_cards"); val all = cards.list()

        val s = Q.section(c, col, "البطاقات", "تصدير واستيراد", "▤")
        Q.kv(c, s, "عدد البطاقات", com.daftari.app.U.digits(all.size.toString()), bold = true)
        Q.kv(c, s, "منها مستحقة أو متأخرة", all.count { o ->
            try { !java.time.LocalDate.parse(o.optString("due")).isAfter(java.time.LocalDate.now()) } catch (e: Throwable) { true }
        }.toString())
        Q.note(c, s, "التصدير نص JSON بيتنسخ للحافظة. الاستيراد بيلزق نص JSON ويدمج — البطاقة المكرّرة (نفس الوجه) بتتخطى.")

        col.addView(B4.button(c, "تصدير (نسخ للحافظة)") {
            val arr = JSONArray()
            all.forEach { o ->
                arr.put(JSONObject().put("front", o.optString("front")).put("back", o.optString("back"))
                    .put("ef", o.optDouble("ef", 2.5)).put("reps", o.optInt("reps", 0))
                    .put("interval", o.optInt("interval", 0)).put("due", o.optString("due")))
            }
            val text = arr.toString()
            try {
                val cm = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("daftari-cards", text))
                Q.info(requireContext(), "تم التصدير", "عدد البطاقات: " + com.daftari.app.U.digits(all.size.toString()) + "\nحجم النص: " + com.daftari.app.U.digits(text.length.toString()) + " حرف\n\nالنص اتنسخ للحافظة — الصقه في أي مكان تحبه.")
            } catch (e: Throwable) {
                Q.info(requireContext(), "تعذّر النسخ", "الحافظة غير متاحة على الجهاز ده.")
            }
        })

        col.addView(B4.button(c, "استيراد (لزق JSON)", filled = false) {
            val c2 = requireContext()
            val box = LinearLayout(c2).apply {
                orientation = LinearLayout.VERTICAL; setPadding(B4.dp(c2, 16), B4.dp(c2, 8), B4.dp(c2, 16), 0)
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            }
            val e = EditText(c2).apply {
                hint = "الصق نص JSON هنا"; textSize = 13f; minLines = 6
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            }
            box.addView(e, LinearLayout.LayoutParams(-1, -2))
            AlertDialog.Builder(c2).setTitle("استيراد بطاقات").setView(box)
                .setPositiveButton("استيراد") { _, _ ->
                    var added = 0; var skipped = 0; var bad = 0
                    try {
                        val arr = JSONArray(e.text.toString().trim())
                        val existing = cards.list().map { it.optString("front") }.toSet()
                        for (i in 0 until arr.length()) {
                            val o = arr.getJSONObject(i)
                            val front = o.optString("front")
                            if (front.isBlank()) { bad++; continue }
                            if (front in existing) { skipped++; continue }
                            cards.add(JSONObject().put("front", front).put("back", o.optString("back"))
                                .put("ef", o.optDouble("ef", 2.5)).put("reps", o.optInt("reps", 0))
                                .put("interval", o.optInt("interval", 0))
                                .put("due", o.optString("due", java.time.LocalDate.now().toString())))
                            added++
                        }
                    } catch (ex: Throwable) { bad++ }
                    Q.info(c2, "نتيجة الاستيراد", "أُضيف: $added\nمكرر واتخطى: $skipped\nسطر غير صالح: $bad")
                    reload()
                }
                .setNegativeButton("إلغاء", null).show()
        })
        B4.footer(c, col, "النقل يدوي بالحافظة — مفيش سيرفر ولا حساب")
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "تصدير واستيراد البطاقات", "JSON عبر الحافظة")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- QURAN-24
class Quran24 : Fragment() {
    private lateinit var col: LinearLayout
    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val st = Q.store(c, "q24"); val all = st.list()
        val pages = all.map { it.optString("page") }.filter { it.isNotBlank() }.distinct()
        val sourced = all.count { it.optString("source").isNotBlank() }

        val s = Q.section(c, col, "الخريطة", "معاني الصفحات", "◉")
        Q.kv(c, s, "صفحات فيها مدخلات", com.daftari.app.U.digits(pages.size.toString()) + " من " + com.daftari.app.U.digits("604"), bold = true)
        Q.kv(c, s, "نسبة التغطية", Q.pct(c, pages.size * 100.0 / 604.0), bold = true, color = B4.accentInk(c))
        Q.kv(c, s, "مدخلات موثّقة", com.daftari.app.U.digits(sourced.toString()), bold = true, color = B4.ok(c))
        Q.kv(c, s, "مدخلات محتاجة مصدر", com.daftari.app.U.digits((all.size - sourced).toString()), bold = true, color = B4.bad(c))
        s.addView(B4.bar(c, pages.size / 604f), LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) })
        Q.note(c, s, "مفيش معنى مكتوب هنا من عندنا. كل مدخل بيتكتب بمصدره (تفسير/كتاب)، واللي بلا مصدر بيتعلّم «محتاج مصدر».")

        val byPage = all.groupBy { it.optString("page") }.toList().sortedBy { it.first.toIntOrNull() ?: 9999 }
        val list = Q.section(c, col, "المدخلات", com.daftari.app.ArCount.count(all.size.toLong(), "مدخل واحد", "مدخلان", "مدخلات", "مدخلًا", com.daftari.app.U.arabicMode), "▤")
        if (all.isEmpty()) Q.emptyState(c, list, "مفيش مدخلات. ابدأ بصفحة من المصحف.")
        byPage.forEach { (page, items) ->
            B4.hr(c, list, 6, 4)
            list.addView(B4.text(c, "صفحة " + com.daftari.app.U.digits("$page"), 14f, B4.ink(c), bold = true))
            items.forEach { o ->
                val r = B4.hrow(c).apply { setPadding(0, B4.dp(c, 4), 0, B4.dp(c, 4)) }
                r.addView(B4.text(c, o.optString("meaning"), 12.5f, B4.ink(c)), LinearLayout.LayoutParams(0, -2, 1f))
                r.addView(B4.text(c, if (o.optString("source").isNotBlank()) "موثّق" else "محتاج مصدر", 10f,
                    if (o.optString("source").isNotBlank()) B4.ok(c) else B4.bad(c), bold = true))
                r.setOnLongClickListener {
                    Q.confirm(requireContext(), "تحذف المدخل؟") { st.remove(o.optString("id")); reload() }; true
                }
                list.addView(r)
                if (o.optString("source").isNotBlank()) list.addView(B4.text(c, "المصدر: " + o.optString("source"), 10f, B4.muted(c)))
            }
        }
        col.addView(B4.button(c, "مدخل جديد") {
            Q.ask(requireContext(), "مدخل صفحة", listOf("رقم الصفحة (1–604)" to "", "المعنى/الموضوع" to "", "المصدر" to ""), setOf(0)) { v ->
                val p = Q.num(v[0]).toInt()
                if (p in 1..604 && v[1].isNotBlank()) {
                    st.add(JSONObject().put("page", p.toString()).put("meaning", v[1]).put("source", v[2])); reload()
                }
            }
        })
        B4.footer(c, col, "تغطية محسوبة من 604 صفحة — المحتوى كله بمصادره")
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "خريطة معاني الصفحات", "صفحة بصفحة")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- QURAN-25
class Quran25 : Fragment() {
    private lateinit var col: LinearLayout
    private val marks = listOf("َ" to "فتحة", "ُ" to "ضمة", "ِ" to "كسرة", "ْ" to "سكون",
        "ّ" to "شدة", "ً" to "تنوين فتح", "ٌ" to "تنوين ضم", "ٍ" to "تنوين كسر")

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, col0) = B4.screen(c, "شريط التشكيل", "تشكيل سريع للنص")
        col = col0
        val card = Q.section(c, col, "النص", "اكتب وبعدها اضغط العلامة", "▤")
        val edit = EditText(c).apply {
            hint = "اكتب هنا…"
            textSize = 20f
            minLines = 4
            gravity = Gravity.TOP or Gravity.START
            setTextDirection(View.TEXT_DIRECTION_RTL)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        }
        card.addView(edit, LinearLayout.LayoutParams(-1, -2))
        val bar = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 10) } }
        marks.forEach { (ch, name) ->
            bar.addView(B4.text(c, ch, 20f, B4.ink(c), bold = true).apply {
                gravity = Gravity.CENTER
                background = B4.rounded(c, B4.soft(c), 10)
                setPadding(B4.dp(c, 8), B4.dp(c, 6), B4.dp(c, 8), B4.dp(c, 6))
                contentDescription = name
                isClickable = true
                setOnClickListener {
                    val at = edit.selectionStart.coerceAtLeast(0)
                    edit.text.insert(at, ch)
                }
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = B4.dp(c, 4) })
        }
        card.addView(bar)
        val acts = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) } }
        B4.addW(acts, B4.button(c, "إزالة التشكيل", filled = false) {
            edit.setText(edit.text.toString().replace(Regex("[\\u064B-\\u0652\\u0670]" ), ""))
            edit.setSelection(edit.text.length)
        }, 1f, 0)
        B4.addW(acts, B4.button(c, "نسخ النص") {
            try {
                val cm = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("daftari-text", edit.text.toString()))
                Q.info(requireContext(), "تم النسخ", "النص اتنسخ للحافظة.")
            } catch (e: Throwable) { }
        }, 1f, 8)
        card.addView(acts)
        val info = Q.section(c, col, "إزاي بيشتغل", "", "☰")
        info.addView(B4.text(c, "العلامة بتتحط عند مكان المؤشر جوّه النص. «إزالة التشكيل» بتشيل علامات التشكيل (U+064B–U+0652 و U+0670) وبتحافظ على الحروف. الشريط ده مجرد إدخال رموز — مفيش تصحيح تلقائي ولا حكم على النص.", 11.5f, B4.ink(c)))
        B4.footer(c, col, "إدخال رموز فقط — مفيش تحليل ولا تصحيح آلي")
        return sv
    }
}
