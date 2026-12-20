package com.daftari.app.build.money

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** الدفعة ٢: MONEY-13 · MONEY-14 · MONEY-15 · MONEY-16 */

private val MONTHS = listOf("يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
    "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر")

// ---------------------------------------------------------------- MONEY-13
class Money13 : Fragment() {
    private lateinit var col: LinearLayout
    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val st = M.store(c, "m13"); val all = st.list()
        val recv = all.filter { it.optString("dir") == "in" }.sumOf { M.num(it.optString("amount")) }
        val given = all.filter { it.optString("dir") == "out" }.sumOf { M.num(it.optString("amount")) }

        val tot = M.section(c, col, "الملخص", "وارد · صادر · الصافي", "◉")
        M.kv(c, tot, "إجمالي الوارد (نقوط وهدايا جاتلك)", M.money(c, recv), bold = true, color = B4.ok(c))
        M.kv(c, tot, "إجمالي الصادر (اللي إنت دفعته)", M.money(c, given), bold = true, color = B4.bad(c))
        M.kv(c, tot, "الصافي", M.money(c, recv - given), bold = true, color = if (recv - given >= 0) B4.ok(c) else B4.bad(c))
        M.kv(c, tot, "عدد القيود", com.daftari.app.U.digits(all.size.toString()))

        val perPerson = all.groupBy { it.optString("person") }.mapValues { (_, v) ->
            v.sumOf { if (it.optString("dir") == "in") M.num(it.optString("amount")) else -M.num(it.optString("amount")) }
        }.filterKeys { it.isNotBlank() }
        if (perPerson.isNotEmpty()) {
            val pp = M.section(c, col, "الرصيد لكل شخص", "وارد ناقص صادر", "☰")
            perPerson.entries.sortedByDescending { it.value }.forEach { e ->
                M.kv(c, pp, e.key, M.money(c, e.value), bold = true,
                    color = if (e.value >= 0) B4.ok(c) else B4.bad(c))
            }
            M.note(c, pp, "الرصيد الموجب معناه إن اللي جالك منه أكتر من اللي دفعته له — للعلم بس، مش دين مستحق.")
        }

        val list = M.section(c, col, "القيود", "الأحدث الأول", "▤")
        if (all.isEmpty()) M.emptyState(c, list, "مفيش قيود. اضغط «قيد جديد».")
        all.sortedByDescending { it.optString("date") }.forEach { o ->
            B4.hr(c, list, 6, 4)
            val head = B4.hrow(c)
            val dirIn = o.optString("dir") == "in"
            head.addView(B4.text(c, (if (dirIn) "وارد · " else "صادر · ") + o.optString("person"), 14f, B4.ink(c, B4.Pal.NEW), bold = true),
                LinearLayout.LayoutParams(0, -2, 1f))
            head.addView(B4.text(c, M.money(c, M.num(o.optString("amount"))), 14f, if (dirIn) B4.ok(c) else B4.bad(c), bold = true))
            list.addView(head)
            list.addView(B4.text(c, o.optString("occasion") + " · " + o.optString("date"), 11f, B4.muted(c, B4.Pal.NEW)))
            head.setOnLongClickListener {
                M.confirm(requireContext(), "تحذف القيد؟") { st.remove(o.optString("id")); reload() }; true
            }
        }
        col.addView(B4.button(c, "قيد جديد") {
            M.ask(requireContext(), "قيد جديد", listOf("وارد أم صادر؟ (وارد/صادر)" to "وارد", "الشخص" to "",
                "المناسبة" to "", "المبلغ" to "", "التاريخ (سنة-شهر-يوم)" to LocalDate.now().toString()), setOf(3)) { v ->
                if (v[1].isNotBlank() && M.num(v[3]) > 0) {
                    st.add(JSONObject().put("dir", if (v[0].contains("صادر")) "out" else "in")
                        .put("person", v[1]).put("occasion", v[2]).put("amount", v[3]).put("date", v[4])); reload()
                }
            }
        })
        B4.footer(c, col, "دفتر محلي: مجموع الوارد والصادر ورصيد كل شخص")
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = M.page(c, "دفتر النقوط والهدايا", "MONEY-13 · وارد وصادر لكل شخص")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- MONEY-14
class Money14 : Fragment() {
    private lateinit var col: LinearLayout
    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val st = M.store(c, "m14"); val o = st.list().firstOrNull()
        val n = o?.optString("n")?.let { M.num(it).toInt() } ?: 0
        val share = o?.optString("share")?.let { M.num(it) } ?: 0.0
        // `?: ""` كان بيغلب الافتراضي لما مفيش سجل أصلًا، فالشاشة بتفتح على شهر فاضي.
        val start = o?.optString("start", LocalDate.now().toString().substring(0, 7))
            ?: LocalDate.now().toString().substring(0, 7)
        val pos = o?.optString("pos")?.let { M.num(it).toInt() } ?: 1

        val inp = M.section(c, col, "الجمعية", "عدد المشاركين · قيمة السهم · الشهر", "⚙")
        M.kv(c, inp, "عدد المشاركين", com.daftari.app.U.digits("$n"))
        M.kv(c, inp, "قيمة السهم الشهري", M.money(c, share))
        M.kv(c, inp, "الوعاء الشهري", M.money(c, n * share), bold = true)
        M.kv(c, inp, "شهر البداية", start)
        // «دورك: ١ من ٠» مش جملة — مفيش جمعية من صفر مشاركين.
        M.kv(c, inp, "دورك", if (n <= 0) "حدّد عدد المشاركين الأول" else com.daftari.app.U.digits(pos.toString()) + " من " + com.daftari.app.U.digits(n.toString()))
        col.addView(B4.button(c, "تعديل بيانات الجمعية", filled = false) {
            M.ask(requireContext(), "بيانات الجمعية", listOf("عدد المشاركين" to n.toString(), "قيمة السهم" to share.toString(),
                "شهر البداية (سنة-شهر)" to start, "دورك (رقم)" to pos.toString()), setOf(0, 1, 3)) { v ->
                st.clear(); st.add(JSONObject().put("n", v[0]).put("share", v[1]).put("start", v[2]).put("pos", v[3])); reload()
            }
        })

        val res = M.section(c, col, "النتيجة", "من الأرقام اللي فوق", "▦")
        val pool = n * share
        M.kv(c, res, "المبلغ اللي هتستلمه", M.money(c, pool), bold = true, color = B4.ok(c))
        M.kv(c, res, "إجمالي اللي هتدفعه", M.money(c, share * n), bold = true)
        M.kv(c, res, "الفرق بين المستلم والمدفوع", M.money(c, pool - share * n), bold = true)
        if (start.length >= 7 && n > 0) {
            val parts = start.split("-")
            val base = try { LocalDate.of(parts[0].toInt(), parts[1].toInt(), 1) } catch (e: Throwable) { LocalDate.now().withDayOfMonth(1) }
            val mine = base.plusMonths((pos - 1).coerceAtLeast(0).toLong())
            M.kv(c, res, "شهر استلامك", MONTHS[mine.monthValue - 1] + " " + mine.year, bold = true, color = B4.ok(c))
            M.kv(c, res, "آخر شهر في الدورة", MONTHS[base.plusMonths((n - 1).toLong()).monthValue - 1] + " " + base.plusMonths((n - 1).toLong()).year)
        }
        M.note(c, res, "الجمعية دوّارة: كل شهر الكل بيدفع السهم، وواحد بياخد الوعاء كله. مجموع اللي بتدفعه = مجموع اللي بتاخده، فالفرق صفر بالتصميم — القيمة إنك بتاخد مبلغ كبير بدري.")

        if (n in 1..60) {
            val t = M.section(c, col, "الدورة", "مين بياخد في كل شهر", "▤")
            B4.tableHead(c, t, listOf("الشهر", "الدور", "المستلم"))
            for (k in 1..n) {
                val d = (try {
                    val parts = start.split("-")
                    LocalDate.of(parts[0].toInt(), parts[1].toInt(), 1)
                } catch (e: Throwable) { LocalDate.now().withDayOfMonth(1) }).plusMonths((k - 1).toLong())
                B4.tableRow(c, t, listOf(MONTHS[d.monthValue - 1] + " " + d.year, k.toString(),
                    if (k == pos) "إنت" else "مشارك " + com.daftari.app.U.digits("$k")))
            }
        }
        B4.footer(c, col, "الحساب على الجهاز: الوعاء والدورة وتاريخ دورك")
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = M.page(c, "الجمعية الأسرية", "MONEY-14 · الدوّارة الشهرية")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- MONEY-15
class Money15 : Fragment() {
    private lateinit var col: LinearLayout
    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val items = M.store(c, "m15_items"); val cfg = M.store(c, "m15_cfg").list().firstOrNull()
        val cash = cfg?.optString("cash")?.let { M.num(it) } ?: 0.0
        val recv = cfg?.optString("recv")?.let { M.num(it) } ?: 0.0
        val debt = cfg?.optString("debt")?.let { M.num(it) } ?: 0.0
        val silverGram = cfg?.optString("silver")?.let { M.num(it) } ?: 0.0

        val inv = M.section(c, col, "جرد البضاعة", "الكمية × سعر التكلفة", "▤")
        val list = items.list()
        if (list.isEmpty()) M.emptyState(c, inv, "مفيش أصناف. اضغط «صنف جديد».")
        list.forEach { o ->
            val val0 = M.num(o.optString("qty")) * M.num(o.optString("cost"))
            B4.hr(c, inv, 4, 4)
            val head = B4.hrow(c)
            head.addView(B4.text(c, o.optString("name"), 14f, B4.ink(c, B4.Pal.NEW), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            head.addView(B4.text(c, M.money(c, val0), 14f, B4.ink(c, B4.Pal.NEW), bold = true))
            inv.addView(head)
            inv.addView(B4.text(c, o.optString("qty") + " × " + M.money(c, M.num(o.optString("cost"))), 11f, B4.muted(c, B4.Pal.NEW)))
            head.setOnLongClickListener {
                M.confirm(requireContext(), "تحذف «" + o.optString("name") + "»؟") { items.remove(o.optString("id")); reload() }; true
            }
        }
        val invTotal = list.sumOf { M.num(it.optString("qty")) * M.num(it.optString("cost")) }
        M.kv(c, inv, "قيمة البضاعة", M.money(c, invTotal), bold = true)
        col.addView(B4.button(c, "صنف جديد") {
            M.ask(requireContext(), "صنف", listOf("الاسم" to "", "الكمية" to "", "سعر التكلفة للوحدة" to ""), setOf(1, 2)) { v ->
                if (v[0].isNotBlank()) { items.add(JSONObject().put("name", v[0]).put("qty", v[1]).put("cost", v[2])); reload() }
            }
        })

        val other = M.section(c, col, "النقد والديون", "مع البضاعة في الوعاء", "◉")
        M.kv(c, other, "نقد ومدخرات", M.money(c, cash))
        M.kv(c, other, "ديون لك مرجوة السداد", M.money(c, recv))
        M.kv(c, other, "ديون عليك (تُخصم)", M.money(c, debt), color = B4.bad(c))
        col.addView(B4.button(c, "تعديل النقد والديون", filled = false) {
            M.ask(requireContext(), "النقد والديون", listOf("نقد" to cash.toString(), "ديون لك" to recv.toString(),
                "ديون عليك" to debt.toString(), "سعر جرام الفضة" to silverGram.toString()), setOf(0, 1, 2, 3)) { v ->
                cfgStore(v)
            }
        })

        val pool = invTotal + cash + recv - debt
        val nisab = 595.0 * silverGram
        val res = M.section(c, col, "الوعاء الزكوي", "الحساب", "▦")
        M.kv(c, res, "الوعاء الزكوي", M.money(c, pool), bold = true)
        M.kv(c, res, "نصاب الفضة (595 جم × السعر)", M.money(c, nisab), bold = true)
        M.kv(c, res, "بلغ النصاب؟", if (silverGram > 0) (if (pool >= nisab) "نعم" else "لأ") else "حدّد سعر الفضة",
            bold = true, color = if (silverGram > 0 && pool >= nisab) B4.ok(c) else B4.muted(c, B4.Pal.NEW))
        // بلوغ النصاب لوحده مش سبب وجوب: الزكاة بتلزم بعد حول قمري كامل. الشاشة كانت بتطلع
        // الرقم بمجرد بلوغ النصاب، والتحذير في نوته تحت — والمستخدم بياخد الرقم كأنه واجب عليه.
        val hawlSet = com.daftari.app.build.blk4.W.get(c, "m15_hawl", "")
        val hawl = hawlSet == "1"
        M.kv(c, res, "المال عدّى عليه حول قمري؟", if (hawlSet.isBlank()) "حدّد" else if (hawl) "نعم" else "لأ",
            bold = true, color = if (hawl) B4.ok(c) else B4.muted(c, B4.Pal.NEW))
        col.addView(B4.button(c, if (hawl) "الحول كمّل — اضغط لو لسه ما كملش" else "الحول ما كملش — اضغط لو كمّل", filled = false) {
            com.daftari.app.build.blk4.W.put(requireContext(), "m15_hawl", if (hawl) "0" else "1"); reload()
        })
        M.kv(c, res, "الزكاة المستحقة (2.5%)", when {
            silverGram <= 0 || pool < nisab -> "—"
            !hawl -> "لسه ما وجبتش — الحول ما كملش"
            else -> M.money(c, pool * 0.025)
        }, bold = true, color = if (silverGram > 0 && pool >= nisab && hawl) B4.gold(c) else B4.muted(c, B4.Pal.NEW))
        M.note(c, res, "النصاب 595 جم فضة أو 85 جم ذهب، وقيمته تتحدد بسعر يوم الحول. الشاشة بتحسب على سعر الفضة اللي تدخله. والزكاة بتظهر بعد شرطين مع بعض: بلوغ النصاب، ومرور حول قمري على المال.")
        B4.footer(c, col, "تقدير حسابي للعرض — مش فتوى")
    }
    private fun cfgStore(v: List<String>) {
        val c = requireContext(); val cfg = M.store(c, "m15_cfg"); cfg.clear()
        cfg.add(JSONObject().put("cash", v[0]).put("recv", v[1]).put("debt", v[2]).put("silver", v[3])); reload()
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = M.page(c, "جرد عروض التجارة", "MONEY-15 · وعاء الزكاة التجاري")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- MONEY-16
class Money16 : Fragment() {
    private lateinit var col: LinearLayout
    /** بنود إجرائية عامة لتنظيم العقد — مفيش فيها حكم شرعي ولا فتوى */
    private val items = listOf(
        "أسماء الأطراف كاملة ومكتوبة",
        "صفة كل طرف (بائع/مشتري/مؤجر/مستأجر)",
        "محل العقد محدد وموصوف",
        "الثمن/الأجرة مكتوب رقمًا وكتابة",
        "طريقة السداد ومواعيده",
        "المدة (لو العقد مؤقت)",
        "تاريخ التحرير ومكانه",
        "شروط إضافية مكتوبة صريحة",
        "آلية فض النزاع",
        "نسخة لكل طرف موقّعة",
        "ملاحق أو كشوف مرتبطة بالعقد",
        "توقيع الشهود (لو موجودين)"
    )
    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val st = M.store(c, "m16"); val checked = st.list().map { it.optString("item") }.toSet()
        val head = M.section(c, col, "قائمة تحقق العقد", com.daftari.app.U.digits(checked.size.toString()) + " من " + com.daftari.app.U.digits(items.size.toString()), "▦")
        head.addView(B4.bar(c, checked.size.toFloat() / items.size), LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) })
        items.forEach { s ->
            B4.hr(c, head, 4, 4)
            val r = B4.hrow(c).apply { setPadding(0, B4.dp(c, 8), 0, B4.dp(c, 8)); isClickable = true }
            r.addView(B4.text(c, s, 13f, B4.ink(c, B4.Pal.NEW)), LinearLayout.LayoutParams(0, -2, 1f))
            r.addView(B4.text(c, if (s in checked) "☑" else "☐", 18f,
                if (s in checked) B4.ok(c) else B4.muted(c, B4.Pal.NEW)))
            r.setOnClickListener {
                if (s in checked) st.list().filter { it.optString("item") == s }.forEach { st.remove(it.optString("id")) }
                else st.add(JSONObject().put("item", s))
                reload()
            }
            head.addView(r)
        }
        val gap = M.section(c, col, "البنود الشرعية", "محتاج مصدر", "⚖")
        gap.addView(B4.text(c, "الشاشة دي قائمة تنظيم إجرائي بس: بنود العقد وشروطه الظاهرة. البنود اللي فيها حكم شرعي — الغرر، الشروط الفاسدة، الربا، الخيارات — مش مكتوبة هنا لأنها محتاجة مصدر فقهي معتمد ومراجعة من أهل العلم.", 11.5f, B4.ink(c, B4.Pal.NEW)))
        M.note(c, gap, "البنود دي مش متاحة في النسخة دي.")
        col.addView(B4.button(c, "تصفير القائمة", filled = false) {
            M.confirm(requireContext(), "تصفّر كل العلامات؟") { st.clear(); reload() }
        })
        B4.footer(c, col, "قائمة تنظيمية — مش بديل عن مراجعة العقد من مختص")
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = M.page(c, "قوائم تحقق العقود", "MONEY-16 · بنود إجرائية")
        col = c0; reload(); return sv
    }
}
