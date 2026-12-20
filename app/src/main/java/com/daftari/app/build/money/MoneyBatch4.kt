package com.daftari.app.build.money

import android.app.AlertDialog
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** الدفعة ٤: MONEY-28 · MONEY-29 · MONEY-30 · MONEY-09 */

// ---------------------------------------------------------------- MONEY-28
class Money28 : Fragment() {
    private lateinit var col: LinearLayout
    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val st = M.store(c, "m28"); val all = st.list()
        val mine = all.filter { it.optString("dir") == "mine" && !it.optBoolean("done") }
        val theirs = all.filter { it.optString("dir") == "theirs" && !it.optBoolean("done") }

        val sum = M.section(c, col, "الملخص", "الأمانات المفتوحة", "◉")
        M.kv(c, sum, "أمانات عندي (لازم أرجّعها)", M.money(c, mine.sumOf { M.num(it.optString("amount")) }), bold = true, color = B4.bad(c))
        M.kv(c, sum, "أمانات عند غيري (ليا)", M.money(c, theirs.sumOf { M.num(it.optString("amount")) }), bold = true, color = B4.ok(c))
        M.kv(c, sum, "عدد المفتوح", com.daftari.app.U.digits((mine.size + theirs.size).toString()), bold = true)
        M.kv(c, sum, "عدد المسلَّم", com.daftari.app.U.digits("${all.count { it.optBoolean("done") }}"))
        M.note(c, sum, "المبالغ اللي مش محددة بمبلغ (أغراض) بتتسجل بوصفها وبتتحسب صفر في المجاميع.")

        val list = M.section(c, col, "الأمانات", "المفتوح الأول", "▤")
        if (all.isEmpty()) M.emptyState(c, list, "مفيش أمانات مسجّلة.")
        all.sortedBy { it.optBoolean("done") }.forEach { o ->
            val done = o.optBoolean("done")
            B4.hr(c, list, 5, 4)
            val h = B4.hrow(c)
            h.addView(B4.text(c, (if (o.optString("dir") == "mine") "عندي ← " else "عند غيري ← ") + o.optString("person"),
                13.5f, if (done) B4.muted(c, B4.Pal.NEW) else B4.ink(c, B4.Pal.NEW), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            val amt = M.num(o.optString("amount"))
            if (amt > 0) h.addView(B4.text(c, M.money(c, amt), 13.5f, if (done) B4.muted(c, B4.Pal.NEW) else B4.ink(c, B4.Pal.NEW), bold = true))
            list.addView(h)
            val days = try { ChronoUnit.DAYS.between(LocalDate.parse(o.optString("date")), LocalDate.now()) } catch (e: Throwable) { 0L }
            list.addView(B4.text(c, o.optString("desc") + " · من $days يوم" + (if (done) " · مسلَّمة" else ""), 11f,
                if (done) B4.ok(c) else B4.muted(c, B4.Pal.NEW)))
            val acts = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 4) } }
            B4.addW(acts, B4.text(c, if (done) "رجّعها للمفتوح" else "تم التسليم", 11.5f, B4.gold(c), bold = true).apply {
                background = B4.rounded(c, B4.soft(c, B4.Pal.NEW), 10); setPadding(B4.dp(c, 10), B4.dp(c, 5), B4.dp(c, 10), B4.dp(c, 5)); isClickable = true
                setOnClickListener { st.update(o.optString("id")) { it.put("done", !done) }; reload() }
            }, 1f, 0)
            B4.addW(acts, B4.text(c, "حذف", 11.5f, B4.bad(c), bold = true).apply {
                background = B4.rounded(c, B4.soft(c, B4.Pal.NEW), 10); setPadding(B4.dp(c, 10), B4.dp(c, 5), B4.dp(c, 10), B4.dp(c, 5)); isClickable = true
                setOnClickListener { M.confirm(requireContext(), "تحذف الأمانة؟") { st.remove(o.optString("id")); reload() } }
            }, 1f, 8)
            list.addView(acts)
        }
        col.addView(B4.button(c, "أمانة جديدة") {
            M.ask(requireContext(), "أمانة", listOf("عندي أم عند غيري؟ (عندي/غيري)" to "عندي", "الشخص" to "", "الوصف" to "",
                "المبلغ (اختياري)" to "", "التاريخ" to LocalDate.now().toString()), setOf(3)) { v ->
                if (v[1].isNotBlank()) {
                    st.add(JSONObject().put("dir", if (v[0].contains("غيري")) "theirs" else "mine").put("person", v[1])
                        .put("desc", v[2]).put("amount", v[3]).put("date", v[4]).put("done", false)); reload()
                }
            }
        })
        B4.footer(c, col, "دفتر تذكير محلي — مش إثبات قانوني")
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = M.page(c, "دفتر الأمانات", "MONEY-28 · اللي عندي واللي عند غيري")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- MONEY-29
class Money29 : Fragment() {
    private lateinit var col: LinearLayout
    private fun monthsBetween(due: String): Long = try {
        val d = LocalDate.parse(due + "-01")
        val now = LocalDate.now().withDayOfMonth(1)
        val m = ChronoUnit.MONTHS.between(now, d)
        if (m < 0) 0 else m
    } catch (e: Throwable) { 0L }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val items = M.store(c, "m29_items")
        val saved = M.store(c, "m29_saved").list().firstOrNull()?.optString("saved")?.let { M.num(it) } ?: 0.0
        val all = items.list()
        val total = M.sum(all, "amount")

        val sum = M.section(c, col, "الصندوق", "المطلوب مقابل المدخر", "◉")
        M.kv(c, sum, "إجمالي المطلوب", M.money(c, total), bold = true)
        M.kv(c, sum, "المدخر حاليًا", M.money(c, saved), bold = true, color = B4.ok(c))
        M.kv(c, sum, "المتبقي", M.money(c, total - saved), bold = true, color = if (total - saved > 0) B4.bad(c) else B4.ok(c))
        M.kv(c, sum, "نسبة التغطية", M.pct(c, if (total > 0) saved / total * 100 else 0.0))
        sum.addView(B4.bar(c, if (total > 0) (saved / total).toFloat() else 0f), LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) })

        val list = M.section(c, col, "البنود الموسمية", "لكل بند: المبلغ والشهر", "▤")
        if (all.isEmpty()) M.emptyState(c, list, "مفيش بنود. ضيف مصروف موسمي (مدارس، عيد، مصيف…).")
        all.sortedBy { it.optString("due") }.forEach { o ->
            val m = monthsBetween(o.optString("due"))
            val amt = M.num(o.optString("amount"))
            B4.hr(c, list, 5, 4)
            val h = B4.hrow(c)
            h.addView(B4.text(c, o.optString("name"), 14f, B4.ink(c, B4.Pal.NEW), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            h.addView(B4.text(c, M.money(c, amt), 14f, B4.ink(c, B4.Pal.NEW), bold = true))
            list.addView(h)
            list.addView(B4.text(c, "استحقاق " + o.optString("due") + " · باقي $m شهر · محتاج " +
                M.money(c, com.daftari.app.build.money.MoneyMath.monthlyNeeded(amt, m.toInt(), com.daftari.app.build.money.MoneyMath.savedShare(saved, amt, total))) + " شهريًا", 11f, B4.muted(c, B4.Pal.NEW)))
            h.setOnLongClickListener {
                M.confirm(requireContext(), "تحذف «" + o.optString("name") + "»؟") { items.remove(o.optString("id")); reload() }; true
            }
        }
        col.addView(B4.button(c, "بند موسمي جديد") {
            M.ask(requireContext(), "بند موسمي", listOf("الاسم" to "", "المبلغ" to "", "شهر الاستحقاق (سنة-شهر)" to ""), setOf(1)) { v ->
                if (v[0].isNotBlank() && v[2].length >= 7) {
                    items.add(JSONObject().put("name", v[0]).put("amount", v[1]).put("due", v[2])); reload()
                }
            }
        })
        col.addView(B4.button(c, "تحديث المدخر (" + M.money(c, saved) + ")", filled = false) {
            M.ask(requireContext(), "المدخر في الصندوق", listOf("المبلغ المدخر" to saved.toString()), setOf(0)) { v ->
                val s = M.store(requireContext(), "m29_saved"); s.clear(); s.add(JSONObject().put("saved", v[0])); reload()
            }
        })
        B4.footer(c, col, "الادخار الشهري = المبلغ ÷ عدد الشهور الباقية")
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = M.page(c, "صندوق النفقات الموسمية", "MONEY-29 · ادخار شهري لمصروف جاي")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- MONEY-30
class Money30 : Fragment() {
    private lateinit var col: LinearLayout
    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val st = M.store(c, "m30"); val all = st.list()
        val monthly = all.sumOf { o ->
            val a = M.num(o.optString("amount"))
            if (o.optString("cycle") == "سنوي") a / 12.0 else a
        }
        val yearly = monthly * 12
        val soon = all.mapNotNull { o ->
            try {
                val d = LocalDate.parse(o.optString("next"))
                o to ChronoUnit.DAYS.between(LocalDate.now(), d)
            } catch (e: Throwable) { null }
        }.sortedBy { it.second }

        val sum = M.section(c, col, "الإجمالي", "الشهري والسنوي", "◉")
        M.kv(c, sum, "عدد الاشتراكات", com.daftari.app.U.digits(all.size.toString()), bold = true)
        M.kv(c, sum, "المكافئ الشهري", M.money(c, monthly), bold = true)
        M.kv(c, sum, "الإجمالي السنوي", M.money(c, yearly), bold = true, color = B4.bad(c))
        M.note(c, sum, "الاشتراك السنوي بيتحول لمكافئ شهري (المبلغ ÷ 12) عشان تقارن صح.")

        val list = M.section(c, col, "الاشتراكات", "بترتيب التجديد", "▤")
        if (all.isEmpty()) M.emptyState(c, list, "مفيش اشتراكات مسجّلة.")
        soon.forEach { (o, days) ->
            B4.hr(c, list, 5, 4)
            val h = B4.hrow(c)
            h.addView(B4.text(c, o.optString("name"), 14f, B4.ink(c, B4.Pal.NEW), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            h.addView(B4.text(c, M.money(c, M.num(o.optString("amount"))) + (if (o.optString("cycle") == "سنوي") " / سنة" else " / شهر"),
                13.5f, B4.ink(c, B4.Pal.NEW), bold = true))
            list.addView(h)
            list.addView(B4.text(c, "التجديد " + o.optString("next") + " · " +
                (if (days < 0) "فات " + com.daftari.app.ArCount.count(-days, "يوم", "يومين", "أيام", "يومًا") else "باقي " + com.daftari.app.ArCount.count(days, "يوم", "يومين", "أيام", "يومًا")), 11f,
                if (days <= 7) B4.bad(c) else B4.muted(c, B4.Pal.NEW)))
            val acts = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 4) } }
            B4.addW(acts, B4.text(c, "جدّد", 11.5f, B4.gold(c), bold = true).apply {
                background = B4.rounded(c, B4.soft(c, B4.Pal.NEW), 10); setPadding(B4.dp(c, 10), B4.dp(c, 5), B4.dp(c, 10), B4.dp(c, 5)); isClickable = true
                setOnClickListener {
                    try {
                        val d = LocalDate.parse(o.optString("next"))
                        val nd = if (o.optString("cycle") == "سنوي") d.plusYears(1) else d.plusMonths(1)
                        st.update(o.optString("id")) { it.put("next", nd.toString()) }; reload()
                    } catch (e: Throwable) { }
                }
            }, 1f, 0)
            B4.addW(acts, B4.text(c, "حذف", 11.5f, B4.bad(c), bold = true).apply {
                background = B4.rounded(c, B4.soft(c, B4.Pal.NEW), 10); setPadding(B4.dp(c, 10), B4.dp(c, 5), B4.dp(c, 10), B4.dp(c, 5)); isClickable = true
                setOnClickListener { M.confirm(requireContext(), "تحذف «" + o.optString("name") + "»؟") { st.remove(o.optString("id")); reload() } }
            }, 1f, 8)
            list.addView(acts)
        }
        col.addView(B4.button(c, "اشتراك جديد") {
            M.ask(requireContext(), "اشتراك", listOf("الاسم" to "", "المبلغ" to "", "الدورة (شهري/سنوي)" to "شهري",
                "التجديد القادم (سنة-شهر-يوم)" to LocalDate.now().plusMonths(1).toString()), setOf(1)) { v ->
                if (v[0].isNotBlank()) {
                    st.add(JSONObject().put("name", v[0]).put("amount", v[1])
                        .put("cycle", if (v[2].contains("سنوي")) "سنوي" else "شهري").put("next", v[3])); reload()
                }
            }
        })
        B4.footer(c, col, "الشاشة بتعدّ وتنبّه — الإلغاء نفسه من المتجر")
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = M.page(c, "حارس الاشتراكات", "MONEY-30 · التجديدات والتكلفة السنوية")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- MONEY-09
class Money09 : Fragment() {
    /** أسماء الأبواب (تصنيفات معروفة في كتب المعاملات) — مفيش فيها حكم ولا نص */
    private val chapters = listOf("البيع", "الإجارة", "السلم", "المرابحة", "الشركة", "المضاربة",
        "الرهن", "الضمان", "الكفالة", "الحوالة", "الوكالة", "الوديعة", "العارية", "القرض", "الصرف")

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, col) = M.page(c, "المعاملات المالية", "MONEY-09 · 15 بابًا")
        val warn = B4.card(c, col, goldBorder = true)
        warn.addView(B4.text(c, "15 بابًا بدون نص", 16f, B4.ink(c, B4.Pal.NEW), bold = true))
        warn.addView(B4.text(c, "الشاشة دي هيكل أبواب بس. مفيش فيها حكم ولا تعريف ولا شرط مكتوب من عندي — كل باب محتاج مصدر معتمد يتحط بنصّه. لحد ما المصدر يوصل، الباب بيفتح على «محتاج مصدر».", 11.5f, B4.ink(c, B4.Pal.NEW)).apply { setPadding(0, B4.dp(c, 6), 0, 0) })
        M.note(c, warn, "اللي أقدر أعمله من غير مصدر: الفهرس والبحث والتنقّل. اللي مش هعمله: أي نص شرعي بالتأليف.")

        val card = M.section(c, col, "الأبواب", com.daftari.app.ArCount.count(chapters.size.toLong(), "باب واحد", "بابان", "أبواب", "بابًا", com.daftari.app.U.arabicMode), "▤")
        chapters.forEachIndexed { n, title ->
            B4.hr(c, card, 5, 4)
            val r = B4.hrow(c).apply { setPadding(0, B4.dp(c, 8), 0, B4.dp(c, 8)); isClickable = true }
            r.addView(B4.text(c, "${n + 1}. $title", 14f, B4.ink(c, B4.Pal.NEW), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            r.addView(B4.text(c, "محتاج مصدر", 10.5f, B4.gold(c), bold = true).apply {
                background = B4.rounded(c, B4.soft(c, B4.Pal.NEW), 10); setPadding(B4.dp(c, 8), B4.dp(c, 4), B4.dp(c, 8), B4.dp(c, 4))
            })
            r.setOnClickListener {
                AlertDialog.Builder(requireContext())
                    .setTitle(title)
                    .setMessage("الباب ده محتاج مصدر معتمد.\n\nمفيش نص مكتوب هنا عن حكم ولا شروط ولا تعريف — مش هنكتب من عندنا. لما يوصل المصدر اللي تعتمده، النص هيتحط بنصّه مع المرجع (الكتاب/الباب/الصفحة).")
                    .setPositiveButton("تمام", null)
                    .show()
            }
            card.addView(r)
        }
        B4.footer(c, col, "هيكل فقط — مفيش محتوى شرعي بالتأليف")
        return sv
    }
}
