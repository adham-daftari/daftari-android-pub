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
import java.time.temporal.ChronoUnit
import kotlin.math.pow
import kotlin.math.round

/** الدفعة ١: MONEY-04 · MONEY-17 · MONEY-18 · MONEY-21 */

private fun M.Store.rowOf(c: Context, card: LinearLayout, title: String, sub: String, value: String, onLong: () -> Unit) {
    B4.hr(c, card, 4, 4)
    val v = B4.text(c, value, 14f, B4.ink(c, B4.Pal.NEW), bold = true)
    B4.row(c, card, title, sub, v)
    card.getChildAt(card.childCount - 1).setOnLongClickListener { onLong(); true }
}

// ---------------------------------------------------------------- MONEY-04
class Money04 : Fragment() {
    private lateinit var col: LinearLayout
    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val goals = M.store(c, "m04_goals"); val exp = M.store(c, "m04_exp"); val buys = M.store(c, "m04_buy")
        val income = M.store(c, "m04_income").list().firstOrNull()?.optString("income")?.let { M.num(it) } ?: 0.0

        val g = M.section(c, col, "أهداف الادخار", "الهدف · المدخر · المتبقي", "◉")
        val gl = goals.list()
        if (gl.isEmpty()) M.emptyState(c, g, "مفيش أهداف لسه. اضغط «هدف جديد».")
        gl.forEach { o ->
            val target = M.num(o.optString("target")); val saved = M.num(o.optString("saved"))
            val ratio = if (target > 0) (saved / target).toFloat() else 0f
            B4.hr(c, g, 6, 4)
            val head = B4.hrow(c)
            head.addView(B4.text(c, o.optString("name"), 14f, B4.ink(c, B4.Pal.NEW), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            head.addView(B4.text(c, M.money(c, saved) + " من " + M.money(c, target), 11.5f, B4.muted(c, B4.Pal.NEW)))
            g.addView(head)
            g.addView(B4.bar(c, ratio), LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) })
            val foot = B4.hrow(c)
            foot.addView(B4.text(c, "المتبقي " + M.money(c, target - saved), 11f, B4.muted(c, B4.Pal.NEW)), LinearLayout.LayoutParams(0, -2, 1f))
            foot.addView(B4.text(c, M.pct(c, ratio * 100.0), 11f, B4.gold(c), bold = true))
            g.addView(foot)
            head.setOnLongClickListener {
                M.confirm(requireContext(), "تحذف هدف «" + o.optString("name") + "»؟") { goals.remove(o.optString("id")); reload() }; true
            }
            head.setOnClickListener {
                M.ask(requireContext(), "تعديل الهدف", listOf("الاسم" to o.optString("name"), "المبلغ المطلوب" to o.optString("target"), "المدخر لحد الآن" to o.optString("saved")), setOf(1, 2)) { v ->
                    goals.update(o.optString("id")) { it.put("name", v[0]); it.put("target", v[1]); it.put("saved", v[2]) }
                    reload()
                }
            }
        }
        col.addView(B4.button(c, "هدف جديد") {
            M.ask(requireContext(), "هدف ادخار جديد", listOf("الاسم" to "", "المبلغ المطلوب" to "", "المدخر لحد الآن" to "0"), setOf(1, 2)) { v ->
                if (v[0].isNotBlank() && M.num(v[1]) > 0) {
                    goals.add(JSONObject().put("name", v[0]).put("target", v[1]).put("saved", v[2])); reload()
                }
            }
        })

        val e = M.section(c, col, "المصروفات المنزلية", "الشهري · مجموع البنود", "▤")
        val el = exp.list()
        if (el.isEmpty()) M.emptyState(c, e, "مفيش بنود مصروف.")
        el.forEach { o ->
            exp.rowOf(c, e, o.optString("name"), "", M.money(c, M.num(o.optString("amount"))), {
                M.confirm(requireContext(), "تحذف «" + o.optString("name") + "»؟") { exp.remove(o.optString("id")); reload() }
            })
        }
        val expTotal = M.sum(el, "amount")
        M.kv(c, e, "إجمالي المصروفات", M.money(c, expTotal), bold = true)
        if (income > 0) {
            M.kv(c, e, "الدخل الشهري", M.money(c, income))
            M.kv(c, e, "المتبقي بعد المصروفات", M.money(c, income - expTotal), bold = true,
                color = if (income - expTotal >= 0) B4.ok(c) else B4.bad(c))
            M.kv(c, e, "نسبة المصروفات من الدخل", M.pct(c, if (income > 0) expTotal / income * 100 else 0.0))
        } else M.note(c, e, "حدّد الدخل الشهري عشان تظهر نسبة المصروفات والمتبقي.")
        col.addView(B4.button(c, "بند مصروف") {
            M.ask(requireContext(), "بند مصروف", listOf("الاسم" to "", "المبلغ الشهري" to ""), setOf(1)) { v ->
                if (v[0].isNotBlank()) { exp.add(JSONObject().put("name", v[0]).put("amount", v[1])); reload() }
            }
        })
        col.addView(B4.button(c, if (income > 0) "تعديل الدخل الشهري (" + M.money(c, income) + ")" else "حدّد الدخل الشهري", filled = false) {
            M.ask(requireContext(), "الدخل الشهري", listOf("الصافي الشهري" to (if (income > 0) M.money(c, income) else "")), setOf(0)) { v ->
                val s = M.store(requireContext(), "m04_income"); s.clear(); s.add(JSONObject().put("income", v[0])); reload()
            }
        })

        val b = M.section(c, col, "المشتريات", "قائمة الرغبات · بالأسعار", "◆")
        val bl = buys.list()
        if (bl.isEmpty()) M.emptyState(c, b, "مفيش مشتريات مسجّلة.")
        bl.forEach { o ->
            buys.rowOf(c, b, o.optString("name"), "أولوية: " + o.optString("priority"), M.money(c, M.num(o.optString("price"))), {
                M.confirm(requireContext(), "تحذف «" + o.optString("name") + "»؟") { buys.remove(o.optString("id")); reload() }
            })
        }
        val buyTotal = M.sum(bl, "price")
        M.kv(c, b, "إجمالي المشتريات", M.money(c, buyTotal), bold = true)
        if (income > 0) {
            val surplus = income - expTotal
            M.kv(c, b, "الفايض بعد الأساسيات", M.money(c, surplus), bold = true, color = if (surplus >= 0) B4.ok(c) else B4.bad(c))
            M.kv(c, b, "المتبقي بعد لو اشتريت الكل", M.money(c, surplus - buyTotal), bold = true,
                color = if (surplus - buyTotal >= 0) B4.ok(c) else B4.bad(c))
        }
        col.addView(B4.button(c, "مشترى جديد") {
            M.ask(requireContext(), "مشترى جديد", listOf("الاسم" to "", "السعر" to "", "الأولوية (1 أعلى)" to "1"), setOf(1, 2)) { v ->
                if (v[0].isNotBlank()) { buys.add(JSONObject().put("name", v[0]).put("price", v[1]).put("priority", v[2])); reload() }
            }
        })
        B4.footer(c, col, "كل الحسابات على الجهاز: مجموع البنود والنِسب والمتبقي")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = M.page(c, "الادخار والمصروفات", "MONEY-04 · أهداف · مصروفات منزلية · مشتريات")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- MONEY-17
class Money17 : Fragment() {
    private lateinit var col: LinearLayout

    private fun compute(amount: Double, down: Double, annual: Double, months: Int, equal: Boolean): Triple<Double, Double, List<DoubleArray>> {
        val p = (amount - down).coerceAtLeast(0.0)
        val r = annual / 1200.0
        val rows = ArrayList<DoubleArray>()
        var total = 0.0
        if (months <= 0 || p <= 0) return Triple(0.0, down, rows)
        if (equal) {
            val pay = if (r > 0) p * r / (1 - (1 + r).pow(-months.toDouble())) else p / months
            var bal = p
            for (k in 1..months) {
                val profit = bal * r
                val prin = pay - profit
                bal -= prin
                rows.add(doubleArrayOf(k.toDouble(), pay, prin, profit, bal.coerceAtLeast(0.0)))
                total += pay
            }
            return Triple(pay, total + down, rows)
        } else {
            val prin = p / months
            var bal = p
            for (k in 1..months) {
                val profit = bal * r
                val pay = prin + profit
                bal -= prin
                rows.add(doubleArrayOf(k.toDouble(), pay, prin, profit, bal.coerceAtLeast(0.0)))
                total += pay
            }
            return Triple(rows.first()[1], total + down, rows)
        }
    }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val st = M.store(c, "m17")
        val o = st.list().firstOrNull()
        val amount = o?.optString("amount")?.let { M.num(it) } ?: 0.0
        val down = o?.optString("down")?.let { M.num(it) } ?: 0.0
        val annual = o?.optString("annual")?.let { M.num(it) } ?: 0.0
        val months = o?.optString("months")?.let { M.num(it).toInt() } ?: 0
        val equal = o?.optString("mode", "equal") == "equal"

        val inp = M.section(c, col, "بيانات التمويل", "المبلغ · الدفعة الأولى · المدة · النسبة السنوية", "⚙")
        M.kv(c, inp, "قيمة الشيء", M.money(c, amount))
        M.kv(c, inp, "الدفعة الأولى", M.money(c, down))
        M.kv(c, inp, "المبلغ المموّل", M.money(c, (amount - down).coerceAtLeast(0.0)), bold = true)
        M.kv(c, inp, "المدة", com.daftari.app.U.digits("$months") + " شهر")
        // **تنسيق واحد للأرقام على نفس الشاشة:** كانت `annual.toString()` (يعني «12.0» و«12.25»
        // و«12» في نفس المكان)، وباقي الشاشة بتنسّق بـ`M.money`/`M.pct`. بقت `M.pct`.
        M.kv(c, inp, "النسبة السنوية المعلنة", M.pct(c, annual))
        M.kv(c, inp, "طريقة السداد", if (equal) "أقساط متساوية" else "أصل ثابت + ربح متناقص")
        val btns = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) } }
        B4.addW(btns, B4.button(c, "تعديل البيانات", filled = false) {
            M.ask(requireContext(), "بيانات التمويل", listOf("قيمة الشيء" to amount.toString(), "الدفعة الأولى" to down.toString(),
                "المدة بالأشهر" to months.toString(), "النسبة السنوية %" to annual.toString()), setOf(0, 1, 2, 3)) { v ->
                st.clear(); st.add(JSONObject().put("amount", v[0]).put("down", v[1]).put("months", v[2])
                    .put("annual", v[3]).put("mode", if (equal) "equal" else "declining")); reload()
            }
        }, 1f, 0)
        B4.addW(btns, B4.button(c, if (equal) "بدّل لمتناقص" else "بدّل لمتساوي", filled = false) {
            st.update(o?.optString("id") ?: "") { it.put("mode", if (equal) "declining" else "equal") }; reload()
        }, 1f, 8)
        col.addView(btns)

        val (pay, total, rows) = compute(amount, down, annual, months, equal)
        val res = M.section(c, col, "النتيجة", "محسوبة من البيانات فوق", "▦")
        M.kv(c, res, if (equal) "القسط الشهري (متساوي)" else "أول قسط (متناقص)", M.money(c, pay), bold = true)
        M.kv(c, res, "إجمالي المسدَّد", M.money(c, total), bold = true)
        M.kv(c, res, "إجمالي الزيادة على قيمة الشيء", M.money(c, total - amount), bold = true,
            color = if (total - amount > 0) B4.bad(c) else B4.ok(c))
        M.kv(c, res, "نسبة الزيادة", M.pct(c, if (amount > 0) (total - amount) / amount * 100 else 0.0))
        M.note(c, res, "الحساب: القسط = المموّل × النسبة الشهرية ÷ (1 − (1+النسبة)^−المدة). المتناقص: أصل ثابت + ربح على المتبقي.")

        if (rows.isNotEmpty()) {
            val t = M.section(c, col, "جدول السداد", "أول 6 أشهر من " + months, "▤")
            B4.tableHead(c, t, listOf("الشهر", "القسط", "من الأصل", "من الربح", "المتبقي"))
            rows.take(6).forEach { r ->
                B4.tableRow(c, t, listOf(r[0].toInt().toString(), M.money(c, r[1]), M.money(c, r[2]), M.money(c, r[3]), M.money(c, r[4])))
            }
        }
        val ex = M.section(c, col, "هيكلة التمويل", "من وين بييجي الرقم", "☰")
        ex.addView(B4.text(c, "قيمة الشيء = دفعة أولى + مبلغ مموّل. المبلغ المموّل بيتقسم على الأقساط، وكل قسط فيه جزء من الأصل وجزء ربح على المتبقي. الإجمالي اللي بتدفعه = الأقساط + الدفعة الأولى.", 11.5f, B4.ink(c, B4.Pal.NEW)))
        // سطر الحدود بقى مركزي في `M.page` (تذييل كل شاشة مال) — مش نسخة هنا كمان.
        B4.footer(c, col, "الحساب محلي بالكامل، مفيش بيانات بتطلع من الجهاز")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = M.page(c, "محاكاة السداد", "MONEY-17 · هيكلة التمويل وحساب الأقساط")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- MONEY-18
class Money18 : Fragment() {
    private lateinit var col: LinearLayout
    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val st = M.store(c, "m18"); val o = st.list().firstOrNull()
        val capA = o?.optString("capA")?.let { M.num(it) } ?: 0.0
        val capB = o?.optString("capB")?.let { M.num(it) } ?: 0.0
        val effortB = o?.optBoolean("effortB", false) ?: false
        val shareA = o?.optString("shareA")?.let { M.num(it) } ?: 50.0
        val profit = o?.optString("profit")?.let { M.num(it) } ?: 0.0
        val totalCap = capA + (if (effortB) 0.0 else capB)

        val inp = M.section(c, col, "الشراكة", "رأس المال ونسبة الربح المتفق عليها", "⚙")
        M.kv(c, inp, "رأس مال الطرف أ", M.money(c, capA))
        M.kv(c, inp, "رأس مال الطرف ب", if (effortB) "بلا مال (عمل فقط)" else M.money(c, capB))
        M.kv(c, inp, "إجمالي رأس المال", M.money(c, totalCap), bold = true)
        M.kv(c, inp, "نسبة الطرف أ من الربح", com.daftari.app.U.digits(shareA.toString()) + "%")
        M.kv(c, inp, "نسبة الطرف ب من الربح", com.daftari.app.U.digits((100 - shareA).toString()) + "%")
        M.kv(c, inp, "الربح الفعلي المحقق", M.money(c, profit), bold = true)
        val b = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) } }
        B4.addW(b, B4.button(c, "تعديل", filled = false) {
            M.ask(requireContext(), "بيانات الشراكة", listOf("رأس مال أ" to capA.toString(), "رأس مال ب" to capB.toString(),
                "نسبة أ من الربح %" to shareA.toString(), "الربح المحقق" to profit.toString()), setOf(0, 1, 2, 3)) { v ->
                st.clear(); st.add(JSONObject().put("capA", v[0]).put("capB", v[1]).put("shareA", v[2])
                    .put("profit", v[3]).put("effortB", effortB)); reload()
            }
        }, 1f, 0)
        B4.addW(b, B4.button(c, if (effortB) "ب بمبلغ" else "ب بالعمل فقط", filled = false) {
            st.clear(); st.add(JSONObject().put("capA", capA).put("capB", capB).put("shareA", shareA)
                .put("profit", profit).put("effortB", !effortB)); reload()
        }, 1f, 8)
        col.addView(b)

        val pA = if (profit > 0) profit * shareA / 100.0 else profit * shareA / 100.0
        val pB = profit - pA
        val res = M.section(c, col, "توزيع الربح", "حسب النسبة المتفق عليها", "▦")
        M.kv(c, res, "نصيب الطرف أ", M.money(c, pA), bold = true, color = B4.ok(c))
        M.kv(c, res, "نصيب الطرف ب", M.money(c, pB), bold = true, color = B4.ok(c))
        M.kv(c, res, "مجموع الأنصبة", M.money(c, pA + pB), bold = true)
        if (capA > 0) M.kv(c, res, "عائد أ على رأس ماله", M.pct(c, pA / capA * 100))
        if (!effortB && capB > 0) M.kv(c, res, "عائد ب على رأس ماله", M.pct(c, pB / capB * 100))
        if (totalCap > 0) {
            M.kv(c, res, "حصة أ من رأس المال", M.pct(c, capA / totalCap * 100))
            M.kv(c, res, "حصة ب من رأس المال", M.pct(c, if (effortB) 0.0 else capB / totalCap * 100))
        }
        M.note(c, res, "التوزيع هنا على الربح بس، بالنسبة اللي تدخلها. لو الربح سالب أو فيه خسارة: قواعد الخسارة في المضاربة (مين يتحملها وبأي نسبة) محتاجة مصدر فقهي معتمد — الشاشة مش بتحسبها ومش بتفتي فيها.")
        B4.footer(c, col, "الشاشة حاسبة نسب: مفيش حكم شرعي فيها")
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = M.page(c, "المضاربة والشراكة", "MONEY-18 · توزيع الربح على الأنصبة")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- MONEY-21
class Money21 : Fragment() {
    private lateinit var col: LinearLayout
    private fun nextDue(day: Int): LocalDate {
        val t = LocalDate.now()
        val d = day.coerceIn(1, 28)
        var due = t.withDayOfMonth(d)
        if (due.isBefore(t)) due = due.plusMonths(1)
        return due
    }
    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val st = M.store(c, "m21"); val items = st.list()
        val card = M.section(c, col, "الالتزامات الشهرية", com.daftari.app.ArCount.count(items.size.toLong(), "التزام واحد", "التزامان", "التزامات", "التزامًا", com.daftari.app.U.arabicMode), "▤")
        if (items.isEmpty()) M.emptyState(c, card, "مفيش التزامات مسجّلة. اضغط «التزام جديد».")
        val sorted = items.sortedBy { M.num(it.optString("day")).toInt() }
        sorted.forEach { o ->
            val day = M.num(o.optString("day")).toInt().coerceIn(1, 28)
            val due = nextDue(day)
            val days = ChronoUnit.DAYS.between(LocalDate.now(), due)
            B4.hr(c, card, 6, 4)
            val head = B4.hrow(c)
            head.addView(B4.text(c, o.optString("name"), 14f, B4.ink(c, B4.Pal.NEW), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            head.addView(B4.text(c, M.money(c, M.num(o.optString("amount"))), 14f, B4.ink(c, B4.Pal.NEW), bold = true))
            card.addView(head)
            val sub = B4.hrow(c)
            sub.addView(B4.text(c, "يوم " + day + " من الشهر", 11f, B4.muted(c, B4.Pal.NEW)), LinearLayout.LayoutParams(0, -2, 1f))
            sub.addView(B4.text(c, "بعد $days يوم · " + due.toString(), 11f, if (days <= 3) B4.bad(c) else B4.muted(c, B4.Pal.NEW)))
            card.addView(sub)
            head.setOnLongClickListener {
                M.confirm(requireContext(), "تحذف «" + o.optString("name") + "»؟") { st.remove(o.optString("id")); reload() }; true
            }
        }
        val total = M.sum(items, "amount")
        M.kv(c, card, "إجمالي الشهري", M.money(c, total), bold = true)
        M.kv(c, card, "إجمالي السنوي", M.money(c, total * 12), bold = true)
        M.note(c, card, "التاريخ بيتحسب من يوم الاستحقاق اللي بتدخله، وآخر يوم مقبول 28 عشان الشهور القصيرة.")
        col.addView(B4.button(c, "التزام جديد") {
            M.ask(requireContext(), "التزام شهري", listOf("الاسم" to "", "المبلغ" to "", "يوم الاستحقاق (1–28)" to "1"), setOf(1, 2)) { v ->
                if (v[0].isNotBlank()) { st.add(JSONObject().put("name", v[0]).put("amount", v[1]).put("day", v[2])); reload() }
            }
        })
        B4.footer(c, col, "الدفع نفسه مش بيتنفّذ من التطبيق — الدفتر بيحسب ويذكّر بس")
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = M.page(c, "الالتزامات الشهرية", "MONEY-21 · دفتر الالتزامات والاستحقاقات")
        col = c0; reload(); return sv
    }
}
