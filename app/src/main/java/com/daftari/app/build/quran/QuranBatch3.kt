package com.daftari.app.build.quran

import com.daftari.app.ui.design.ScopedPalette

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import kotlin.random.Random

/** الدفعة ٣: QURAN-28 · QURAN-29 · QURAN-35 · QURAN-37 */

/** رسم تخطيطي مجرّد لمناطق النطق: أشرطة مسمّاة، بلا أي صورة أو شكل لصاحب نطق. */
class MakhrajDiagram(c: Context, private val zones: List<String>) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    override fun onMeasure(w: Int, h: Int) {
        val ww = MeasureSpec.getSize(w).takeIf { it > 0 } ?: B4.dp(context, 320)
        setMeasuredDimension(ww, B4.dp(context, 40 * zones.size + 40))
    }
    override fun onDraw(canvas: Canvas) {
        val pad = B4.dp(context, 12).toFloat()
        val h = (height - 2 * pad) / zones.size
        zones.forEachIndexed { i, name ->
            val top = pad + i * h
            p.style = Paint.Style.FILL; p.color = if (i % 2 == 0) B4.soft(context) else B4.cream(context)
            canvas.drawRoundRect(RectF(pad, top + 4, width - pad, top + h - 4), B4.dp(context, 12).toFloat(), B4.dp(context, 12).toFloat(), p)
            p.style = Paint.Style.STROKE; p.strokeWidth = B4.dp(context, 1).toFloat(); p.color = B4.goldFill(context)
            canvas.drawRoundRect(RectF(pad, top + 4, width - pad, top + h - 4), B4.dp(context, 12).toFloat(), B4.dp(context, 12).toFloat(), p)
            t.textSize = B4.dp(context, 14).toFloat(); t.color = B4.ink(context)
            canvas.drawText(name, width / 2f, top + h / 2f + B4.dp(context, 5), t)
        }
    }
}

// ---------------------------------------------------------------- QURAN-28
class Quran28 : Fragment() {
    private lateinit var col: LinearLayout
    private val zones = listOf("الجوف", "الحلق", "اللسان", "الشفتان", "الخيشوم")

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val st = Q.store(c, "q28"); val all = st.list()
        val covered = all.map { it.optString("zone") }.distinct().size

        val s = Q.section(c, col, "ساحة المخارج", "رسم مجرّد للمناطق", "▦")
        s.addView(MakhrajDiagram(c, zones), LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 10) })
        Q.kv(c, s, "مناطق فيها بيانات", covered.toString() + " من " + zones.size, bold = true)
        Q.kv(c, s, "نسبة التغطية", Q.pct(c, covered * 100.0 / zones.size), bold = true, color = B4.accentInk(c))
        Q.note(c, s, "الرسم مجرّد: أشرطة مسمّاة بلا أي شكل لصاحب نطق. تفاصيل كل منطقة وحروفها غير مكتوبة هنا — محتاجة مصدر تجويد معتمد، واللي يتضاف بيتكتب بمصدره.")

        zones.forEach { z ->
            val items = all.filter { it.optString("zone") == z }
            val card = Q.section(c, col, z, com.daftari.app.ArCount.count(items.size.toLong(), "مدخل واحد", "مدخلان", "مدخلات", "مدخلًا", com.daftari.app.U.arabicMode), "◉")
            if (items.isEmpty()) Q.emptyState(c, card, "مفيش تفاصيل موثّقة لمنطقة «$z».")
            items.forEach { o ->
                B4.hr(c, card, 4, 4)
                val r = B4.hrow(c)
                r.addView(B4.text(c, o.optString("letters"), 13f, B4.ink(c), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
                r.addView(B4.text(c, if (o.optString("source").isNotBlank()) "موثّق" else "محتاج مصدر", 10f,
                    if (o.optString("source").isNotBlank()) B4.ok(c) else B4.bad(c), bold = true))
                card.addView(r)
                if (o.optString("note").isNotBlank()) card.addView(B4.text(c, o.optString("note"), 11f, B4.muted(c)))
                if (o.optString("source").isNotBlank()) card.addView(B4.text(c, "المصدر: " + o.optString("source"), 10f, B4.muted(c)))
                r.setOnLongClickListener {
                    Q.confirm(requireContext(), "تحذف المدخل؟") { st.remove(o.optString("id")); reload() }; true
                }
            }
            col.addView(B4.button(c, "مدخل في «$z»") {
                Q.ask(requireContext(), "مدخل $z", listOf("الحروف/التفصيل" to "", "ملاحظة" to "", "المصدر" to "")) { v ->
                    if (v[0].isNotBlank()) { st.add(JSONObject().put("zone", z).put("letters", v[0]).put("note", v[1]).put("source", v[2])); reload() }
                }
            })
        }
        B4.footer(c, col, "رسم + تخزين بمصادر — مفيش محتوى تجويد مكتوب من عندنا")
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "ساحة المخارج", "رسم تخطيطي مجرّد")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- QURAN-29
class Quran29 : Fragment() {
    private lateinit var col: LinearLayout
    private fun pairs() = Q.store(requireContext(), "q29_pairs")
    private fun stats() = Q.store(requireContext(), "q29_stats")

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val st = pairs(); val all = st.list()
        val s0 = stats().list().firstOrNull()
        val rounds = s0?.optInt("rounds", 0) ?: 0
        val right = s0?.optInt("right", 0) ?: 0
        val wrong = s0?.optInt("wrong", 0) ?: 0
        val streak = s0?.optInt("streak", 0) ?: 0

        val s = Q.section(c, col, "اللعبة", "عثماني ↔ إملائي", "◉")
        Q.kv(c, s, "أزواج جاهزة", com.daftari.app.U.digits(all.size.toString()), bold = true, color = if (all.size >= 4) B4.ok(c) else B4.bad(c))
        Q.kv(c, s, "جولات", rounds.toString())
        Q.kv(c, s, "صحيح / خطأ", "$right / $wrong", bold = true)
        Q.kv(c, s, "الدقة", if (right + wrong == 0) "—" else Q.pct(c, right * 100.0 / (right + wrong)), bold = true)
        Q.kv(c, s, "أفضل تتابع", streak.toString(), bold = true, color = B4.accentInk(c))
        if (all.size < 4) Q.note(c, s, "اللعبة محتاجة 4 أزواج على الأقل. مفيش زوج واحد مكتوب من عندنا — كل زوج (عثماني/إملائي) بيتضاف بمصدره، لأن ضبط الرسم من غير مصدر غلط.")
        else col.addView(B4.button(c, "ابدأ جولة (4 أسئلة)") { play() })

        val l = Q.section(c, col, "الأزواج", com.daftari.app.U.digits(all.size.toString()) + " زوج", "▤")
        if (all.isEmpty()) Q.emptyState(c, l, "مفيش أزواج.")
        all.forEach { o ->
            B4.hr(c, l, 4, 4)
            val h = B4.hrow(c)
            h.addView(B4.text(c, o.optString("uthmani"), 14f, B4.ink(c), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            h.addView(B4.text(c, o.optString("imlai"), 12.5f, B4.muted(c)))
            l.addView(h)
            if (o.optString("source").isNotBlank()) l.addView(B4.text(c, "المصدر: " + o.optString("source"), 10f, B4.muted(c)))
            h.setOnLongClickListener { Q.confirm(requireContext(), "تحذف الزوج؟") { st.remove(o.optString("id")); reload() }; true }
        }
        col.addView(B4.button(c, "زوج جديد") {
            Q.ask(requireContext(), "زوج", listOf("بالرسم العثماني" to "", "بالإملائي" to "", "المصدر" to "")) { v ->
                if (v[0].isNotBlank() && v[1].isNotBlank()) {
                    st.add(JSONObject().put("uthmani", v[0]).put("imlai", v[1]).put("source", v[2])); reload()
                }
            }
        })
        col.addView(B4.button(c, "تصفير الإحصاء", filled = false) {
            Q.confirm(requireContext(), "تصفّر الجولات والدقة؟") { stats().clear(); reload() }
        })
        B4.footer(c, col, "محرّك لعبة حقيقي — المحتوى بمصادره")
    }

    private fun play() {
        val c = requireContext(); val st = pairs(); val all = st.list()
        var asked = 0; var right = 0; var wrong = 0
        fun round() {
            if (asked >= 4) {
                val s = stats(); val o = s.list().firstOrNull()
                if (o == null) s.add(JSONObject().put("rounds", 1).put("right", right).put("wrong", wrong).put("streak", right))
                else s.update(o.optString("id")) {
                    it.put("rounds", o.optInt("rounds", 0) + 1)
                    it.put("right", o.optInt("right", 0) + right)
                    it.put("wrong", o.optInt("wrong", 0) + wrong)
                    it.put("streak", maxOf(o.optInt("streak", 0), right))
                }
                Q.info(c, "خلصت الجولة", "صح: $right\nغلط: $wrong\nالدقة: " + (if (right + wrong > 0) Q.pct(c, right * 100.0 / (right + wrong)) else "—"))
                reload(); return
            }
            val target = all[Random.nextInt(all.size)]
            val options = (all.shuffled().map { it.optString("imlai") }.distinct().take(4)).toMutableList()
            if (target.optString("imlai") !in options) options[options.size - 1] = target.optString("imlai")
            com.daftari.app.ui.design.Dlg.build(c)
                .setTitle("إيه الإملائي لـ: " + target.optString("uthmani") + "؟")
                .setItems(options.toTypedArray()) { _, which ->
                    asked++
                    if (options[which] == target.optString("imlai")) right++ else wrong++
                    round()
                }
                .setNegativeButton("وقف", null).show()
        }
        round()
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "الرسم العثماني والإملائي", "لعبة أزواج")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- QURAN-35
class Quran35 : Fragment() {
    private lateinit var col: LinearLayout
    /**
     * أول مرة: بنملأ أسماء السور من بيانات المصحف نفسها (`QuranDb.SURA_NAMES` — ١١٤ اسم)
     * بدل ما نطلب من المستخدم يكتبهم بإيده. الشاشة كانت ميتة وبقت شغالة بسطر واحد.
     */
    private fun data() = Q.store(requireContext(), "q35_names").also { st ->
        if (st.list().isEmpty()) {
            com.daftari.app.quran.QuranDb.SURA_NAMES.forEachIndexed { i, n ->
                st.add(JSONObject().put("name", n).put("order", i + 1))
            }
        }
    }
    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val st = data(); val names = st.list().map { it.optString("name") }
        val s = Q.section(ScopedPalette.b4(c), col, "بيانات السور", "الترتيب المستخدم في التدريب", "▦")
        Q.kv(ScopedPalette.b4(c), s, "عدد السور المسجّلة", names.size.toString() + " من 114", bold = true,
            color = if (names.size == 114) B4.ok(ScopedPalette.b4(c)) else B4.bad(ScopedPalette.b4(c)))
        Q.note(ScopedPalette.b4(c), s, "أسماء السور الـ114 بتتعبّى تلقائيًا من بيانات المصحف اللي في التطبيق. لو حبيت تغيّر ترتيب التدريب، عدّل هنا؛ اللي تعدّله بيفضل زي ما هو.")
        col.addView(B4.button(ScopedPalette.b4(c), "لزق أسماء السور (سطر لكل سورة)") {
            val c2 = requireContext()
            val e = android.widget.EditText(c2).apply { hint = "اسم السورة في كل سطر…"; minLines = 8; textSize = 13f }
            com.daftari.app.ui.design.Dlg.build(c2).setTitle("أسماء السور").setView(e)
                .setPositiveButton("حفظ") { _, _ ->
                    val lines = e.text.toString().split("\n").map { it.trim() }.filter { it.isNotBlank() }
                    if (lines.size == 114) {
                        st.clear(); lines.forEachIndexed { i, n -> st.add(JSONObject().put("name", n).put("order", i + 1)) }
                        reload()
                    } else Q.info(c2, "عدد غير مكتمل", "لازم 114 سطر بالضبط. اللي لزقته: " + lines.size)
                }.setNegativeButton("إلغاء", null).show()
        })
        if (names.size == 114) {
            col.addView(B4.button(ScopedPalette.b4(c), "ابدأ تدريب (10 أسئلة)") { play(names) })
            val l = Q.section(ScopedPalette.b4(c), col, "آخر النتيجة", "", "◉")
            val s0 = Q.store(c, "q35_stats").list().firstOrNull()
            Q.kv(ScopedPalette.b4(c), l, "أفضل نتيجة", com.daftari.app.U.digits((s0?.optInt("best", 0) ?: 0).toString() + " / 10"), bold = true, color = ScopedPalette.NAVY)
            Q.kv(ScopedPalette.b4(c), l, "عدد المحاولات", com.daftari.app.U.digits((s0?.optInt("tries", 0) ?: 0).toString()))
        }
        B4.footer(ScopedPalette.b4(c), col, "الترتيب من البيانات — مفيش قائمة مكتوبة في الكود")
    }

    private fun play(names: List<String>) {
        val c = requireContext()
        var asked = 0; var right = 0
        fun q() {
            if (asked >= 10) {
                val s = Q.store(c, "q35_stats"); val o = s.list().firstOrNull()
                if (o == null) s.add(JSONObject().put("best", right).put("tries", 1))
                else s.update(o.optString("id")) { it.put("best", maxOf(o.optInt("best", 0), right)); it.put("tries", o.optInt("tries", 0) + 1) }
                Q.info(c, "خلصت", "نتيجتك: $right من 10"); reload(); return
            }
            val idx = Random.nextInt(0, 113)
            val answer = names[idx + 1]
            val opts = (listOf(answer) + names.filter { it != answer }.shuffled().take(3)).shuffled()
            com.daftari.app.ui.design.Dlg.build(c).setTitle("إيه السورة اللي بعد «" + names[idx] + "»؟")
                .setItems(opts.toTypedArray()) { _, which ->
                    asked++; if (opts[which] == answer) right++
                    q()
                }.setNegativeButton("وقف", null).show()
        }
        q()
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(ScopedPalette.b4(c), "ترتيب السور", "تدريب على الترتيب")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- QURAN-37
class Quran37 : Fragment() {
    private lateinit var col: LinearLayout
    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val st = Q.store(c, "q37"); val all = st.list()
        val sourced = all.count { it.optString("source").isNotBlank() }
        val s = Q.section(c, col, "تمارين النحو", "على نصوص القرآن", "◉")
        // ٢٦ ديسمبر ٢٠٢٦ — «عدد التمارين: 0» رقم بيقول للمستخدم إن التطبيق بايظ.
        Q.kv(c, s, "عدد التمارين",
            if (all.isEmpty()) "غير متاح في هذه النسخة"
            else com.daftari.app.U.digits(all.size.toString()), bold = true)
        Q.kv(c, s, "بمصدر موثّق", sourced.toString(), bold = true, color = B4.ok(c))
        Q.kv(c, s, "محتاج مصدر", (all.size - sourced).toString(), bold = true, color = B4.bad(c))
        Q.note(c, s, "مفيش إعراب مكتوب من عندنا ولا تحليل آلي للآيات. كل تمرين بيتكتب بنصّه (الآية/الجزء + السؤال + الجواب + المصدر). التمارين بلا مصدر مش بتدخل التدريب.")

        if (sourced > 0) col.addView(B4.button(c, "ابدأ التدريب (على الموثّق فقط)") { play(all.filter { it.optString("source").isNotBlank() }) })
        val l = Q.section(c, col, "التمارين", com.daftari.app.U.digits(all.size.toString()), "▤")
        if (all.isEmpty()) Q.emptyState(c, l, "مفيش تمارين.")
        all.forEach { o ->
            B4.hr(c, l, 5, 4)
            val h = B4.hrow(c)
            h.addView(B4.text(c, o.optString("q"), 13f, B4.ink(c), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            h.addView(B4.text(c, if (o.optString("source").isNotBlank()) "موثّق" else "محتاج مصدر", 10f,
                if (o.optString("source").isNotBlank()) B4.ok(c) else B4.bad(c), bold = true))
            l.addView(h)
            l.addView(B4.text(c, o.optString("ref"), 10.5f, B4.muted(c)))
            if (o.optString("source").isNotBlank()) l.addView(B4.text(c, "المصدر: " + o.optString("source"), 10f, B4.muted(c)))
            h.setOnLongClickListener { Q.confirm(requireContext(), "تحذف التمرين؟") { st.remove(o.optString("id")); reload() }; true }
        }
        col.addView(B4.button(c, "تمرين جديد") {
            Q.ask(requireContext(), "تمرين نحوي", listOf("الآية/الموضع" to "", "السؤال" to "", "الجواب" to "", "المصدر" to "")) { v ->
                if (v[0].isNotBlank() && v[1].isNotBlank()) {
                    st.add(JSONObject().put("ref", v[0]).put("q", v[1]).put("a", v[2]).put("source", v[3])); reload()
                }
            }
        })
        B4.footer(c, col, "محرّك تدريب فقط — مفيش تحليل لغوي مولّد")
    }

    private fun play(items: List<JSONObject>) {
        val c = requireContext(); var asked = 0; var right = 0
        fun q() {
            if (asked >= items.size || asked >= 10) {
                Q.info(c, "خلصت", "صح: $right من $asked"); return
            }
            val o = items[asked]
            com.daftari.app.ui.design.Dlg.build(c).setTitle(o.optString("ref") + "\n" + o.optString("q"))
                .setMessage("الإجابة: " + o.optString("a") + "\n\nالمصدر: " + o.optString("source"))
                .setPositiveButton("عرفت") { _, _ -> asked++; right++; q() }
                .setNegativeButton("لأ") { _, _ -> asked++; q() }
                .show()
        }
        q()
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "تدريب النحو", "على نصوص القرآن")
        col = c0; reload(); return sv
    }
}
