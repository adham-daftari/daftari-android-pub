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

/** الدفعة ٣: MONEY-22 · MONEY-23 · MONEY-26 · MONEY-27 */

/**
 * مصدر الباركود. الكاميرا محتاجة CameraX + إذن CAMERA في المانيفست (ملف مشترك، مش من نطاقي)،
 * فالتنفيذ الحالي بيقول صريح إن الكاميرا مش مربوطة، والواجهة جاهزة للربط بعد الدمج.
 */
interface BarcodeSource {
    val available: Boolean
    fun scan(onCode: (String) -> Unit)
}

object NoCameraBarcode : BarcodeSource {
    override val available = false
    override fun scan(onCode: (String) -> Unit) { }
}

// ---------------------------------------------------------------- MONEY-22
class Money22 : Fragment() {
    private lateinit var col: LinearLayout
    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val st = M.store(c, "m22"); val all = st.list()

        val head = M.section(c, col, "الماسح", if (NoCameraBarcode.available) "الكاميرا جاهزة" else "الكاميرا مش مربوطة", "▤")
        head.addView(B4.text(c, if (NoCameraBarcode.available) "وجّه الكاميرا على الباركود."
        else "قراءة الباركود بالكاميرا محتاجة إذن الكاميرا وربطها في المانيفست — مش من نطاق الوحدة دي. الإدخال اليدوي والبحث في دفترك شغالين دلوقتي.",
            11.5f, B4.ink(c, B4.Pal.NEW)))
        val r = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) } }
        B4.addW(r, B4.button(c, "أدخل الباركود يدويًا") {
            M.ask(requireContext(), "باركود", listOf("رقم الباركود" to ""), setOf(0)) { v ->
                if (v[0].isNotBlank()) lookup(v[0])
            }
        }, 1f, 0)
        B4.addW(r, B4.button(c, "مسح بالكاميرا", filled = false) {
            NoCameraBarcode.scan { code -> lookup(code) }
            if (!NoCameraBarcode.available) M.confirm(requireContext(), "الكاميرا مش مربوطة في الوحدة دي. تسجّل منتج يدوي بدل كده؟") {
                addProduct("")
            }
        }, 1f, 8)
        head.addView(r)

        val list = M.section(c, col, "دفتر الأسعار", com.daftari.app.ArCount.count(all.size.toLong(), "منتج واحد", "منتجان", "منتجات", "منتجًا", com.daftari.app.U.arabicMode), "◉")
        if (all.isEmpty()) M.emptyState(c, list, "مفيش منتجات. سجّل أول منتج بباركوده وسعره.")
        all.sortedBy { it.optString("name") }.forEach { o ->
            B4.hr(c, list, 5, 4)
            val h = B4.hrow(c)
            h.addView(B4.text(c, o.optString("name"), 14f, B4.ink(c, B4.Pal.NEW), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            h.addView(B4.text(c, M.money(c, M.num(o.optString("price"))), 14f, B4.ink(c, B4.Pal.NEW), bold = true))
            list.addView(h)
            list.addView(B4.text(c, "باركود " + o.optString("code") + " · " + o.optString("store"), 11f, B4.muted(c, B4.Pal.NEW)))
            h.setOnLongClickListener {
                M.confirm(requireContext(), "تحذف «" + o.optString("name") + "»؟") { st.remove(o.optString("id")); reload() }; true
            }
        }
        col.addView(B4.button(c, "منتج جديد") { addProduct("") })
        B4.footer(c, col, "دفتر أسعار محلي بالباركود — مفيش بحث على الإنترنت")
    }

    private fun lookup(code: String) {
        val c = requireContext(); val st = M.store(c, "m22")
        val hits = st.list().filter { it.optString("code").trim() == code.trim() }
        if (hits.isEmpty()) {
            M.confirm(c, "الباركود $code مش في دفترك. تسجّله؟") { addProduct(code) }
            return
        }
        val prices = hits.map { M.num(it.optString("price")) }
        M.confirm(c, "«" + hits.first().optString("name") + "»\nأقل سعر: " + M.money(c, prices.minOrNull() ?: 0.0) +
            "\nأعلى سعر: " + M.money(c, prices.maxOrNull() ?: 0.0) +
            "\nمتوسط: " + M.money(c, prices.average()) + "\nعدد التسجيلات: " + hits.size, { })
    }

    private fun addProduct(code: String) {
        val c = requireContext(); val st = M.store(c, "m22")
        M.ask(c, "منتج", listOf("الباركود" to code, "الاسم" to "", "السعر" to "", "المحل" to ""), setOf(2)) { v ->
            if (v[1].isNotBlank()) {
                st.add(JSONObject().put("code", v[0]).put("name", v[1]).put("price", v[2])
                    .put("store", v[3]).put("date", LocalDate.now().toString())); reload()
            }
        }
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = M.page(c, "ماسح الباركود", "MONEY-22 · دفتر أسعار محلي")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- MONEY-23
class Money23 : Fragment() {
    private lateinit var col: LinearLayout
    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val st = M.store(c, "m23"); val o = st.list().firstOrNull()
        val kind = o?.optString("kind", "أضحية") ?: "أضحية"
        val animals = o?.optString("animals")?.let { M.num(it).toInt() } ?: 1
        val price = o?.optString("price")?.let { M.num(it) } ?: 0.0
        val heads = o?.optString("heads")?.let { M.num(it).toInt() } ?: 1

        val inp = M.section(c, col, "الخطة", "النوع · العدد · السعر · عدد المستفيدين", "⚙")
        M.kv(c, inp, "النوع", kind)
        M.kv(c, inp, "عدد الأنعام", com.daftari.app.U.digits("$animals"))
        M.kv(c, inp, "سعر الواحد", M.money(c, price))
        M.kv(c, inp, "عدد المستفيدين من التوزيع", com.daftari.app.U.digits("$heads"))
        M.kv(c, inp, "إجمالي التكلفة", M.money(c, animals * price), bold = true)
        col.addView(B4.button(c, "تعديل الخطة", filled = false) {
            M.ask(requireContext(), "الخطة", listOf("النوع (أضحية/عقيقة)" to kind, "عدد الأنعام" to animals.toString(),
                "سعر الواحد" to price.toString(), "عدد المستفيدين" to heads.toString()), setOf(1, 2, 3)) { v ->
                st.clear(); st.add(JSONObject().put("kind", v[0]).put("animals", v[1]).put("price", v[2]).put("heads", v[3])); reload()
            }
        })

        val total = animals * price
        val res = M.section(c, col, "التوزيع", "ثلاثة أثلاث", "▦")
        val third = total / 3.0
        M.kv(c, res, "ثلث للأكل", M.money(c, third), bold = true)
        M.kv(c, res, "ثلث هدية", M.money(c, third), bold = true)
        M.kv(c, res, "ثلث صدقة", M.money(c, third), bold = true, color = B4.ok(c))
        M.kv(c, res, "مجموع الأثلاث", M.money(c, third * 3), bold = true)
        if (heads > 0) M.kv(c, res, "نصيب كل مستفيد من ثلث الصدقة", M.money(c, third / heads), bold = true)
        M.note(c, res, "القسمة أثلاث محسوبة على المبلغ. عدد الأنعام اللي بتدخله هو اللي بيتحسب — الشاشة مش بتحدد عدد رؤوس الأضحية أو العقيقة، لأن الحكم في ده محتاج مصدر معتمد.")

        val plan = M.section(c, col, "خطوات التنفيذ", "بالترتيب", "☰")
        val steps = listOf("تحديد النوع والعدد والسعر", "حساب التكلفة الكلية", "تقسيم الأثلاث",
            "تحديد المستفيدين من الصدقة", "تنفيذ الذبح والتوزيع", "تسجيل ما تم فعليًا")
        steps.forEachIndexed { n, s -> plan.addView(B4.text(c, "${n + 1} · $s", 12f, B4.ink(c, B4.Pal.NEW)).apply { setPadding(0, B4.dp(c, 5), 0, 0) }) }
        B4.footer(c, col, "مخطط حسابي — التنفيذ الشرعي محتاج مصدر ومراجعة")
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = M.page(c, "الأضحية والعقيقة", "MONEY-23 · الخطة والتوزيع")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- MONEY-26
class Money26 : Fragment() {
    private lateinit var col: LinearLayout
    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val st = M.store(c, "m26"); val all = st.list().sortedByDescending { it.optString("date") }
        val month = LocalDate.now().toString().substring(0, 7)
        val thisMonth = all.filter { it.optString("date").startsWith(month) }
        val spent = thisMonth.sumOf { M.num(it.optString("amount")) }
        val visits = thisMonth.count { it.optString("kind") == "زيارة" }
        val lastVisit = all.firstOrNull { it.optString("kind") == "زيارة" }?.optString("date")?.takeIf { it.isNotBlank() }

        val sum = M.section(c, col, "هذا الشهر", "المصروف والزيارات", "◉")
        M.kv(c, sum, "مصروف الشهر", M.money(c, spent), bold = true)
        M.kv(c, sum, "عدد الزيارات", com.daftari.app.U.digits("$visits"), bold = true)
        M.kv(c, sum, "عدد القيود", com.daftari.app.U.digits(thisMonth.size.toString()))
        if (lastVisit != null) {
            val days = try { ChronoUnit.DAYS.between(LocalDate.parse(lastVisit), LocalDate.now()) } catch (e: Throwable) { 0L }
            M.kv(c, sum, "آخر زيارة", "بقالها " + com.daftari.app.U.digits("$days") + " يوم", bold = true, color = if (days >= 7) B4.bad(c) else B4.ok(c))
        } else M.note(c, sum, "مفيش زيارة مسجّلة لسه.")

        val list = M.section(c, col, "السجل", "الأحدث الأول", "▤")
        if (all.isEmpty()) M.emptyState(c, list, "مفيش قيود.")
        all.take(30).forEach { o ->
            B4.hr(c, list, 5, 4)
            val h = B4.hrow(c)
            h.addView(B4.text(c, o.optString("kind"), 13.5f, B4.ink(c, B4.Pal.NEW), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            val amt = M.num(o.optString("amount"))
            if (amt > 0) h.addView(B4.text(c, M.money(c, amt), 13.5f, B4.ink(c, B4.Pal.NEW), bold = true))
            list.addView(h)
            list.addView(B4.text(c, o.optString("date") + (if (o.optString("note").isNotBlank()) " · " + o.optString("note") else ""), 11f, B4.muted(c, B4.Pal.NEW)))
            h.setOnLongClickListener {
                M.confirm(requireContext(), "تحذف القيد؟") { st.remove(o.optString("id")); reload() }; true
            }
        }
        col.addView(B4.button(c, "قيد جديد") {
            M.ask(requireContext(), "قيد رعاية", listOf("النوع (زيارة/مصروف/دواء/اتصال)" to "زيارة", "التاريخ" to LocalDate.now().toString(),
                "المبلغ (اختياري)" to "", "ملاحظة" to ""), setOf(2)) { v ->
                st.add(JSONObject().put("kind", v[0]).put("date", v[1]).put("amount", v[2]).put("note", v[3])); reload()
            }
        })
        B4.footer(c, col, "سجل محلي لمتابعة الرعاية — مش تقييم ولا حكم على أحد")
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = M.page(c, "رعاية الوالدين", "MONEY-26 · الزيارات والمصروف")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- MONEY-27
class Money27 : Fragment() {
    private lateinit var col: LinearLayout
    private fun nextDue(last: String, freq: String): LocalDate? = try {
        val d = LocalDate.parse(last)
        when (freq) {
            "ربع سنوي" -> d.plusMonths(3)
            "نصف سنوي" -> d.plusMonths(6)
            "سنوي" -> d.plusYears(1)
            else -> d.plusMonths(1)
        }
    } catch (e: Throwable) { null }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val st = M.store(c, "m27"); val all = st.list()
        val monthly = all.filter { it.optString("freq", "شهري") == "شهري" }.sumOf { M.num(it.optString("amount")) }

        val sum = M.section(c, col, "الالتزام", "الكفالات النشطة", "◉")
        M.kv(c, sum, "عدد المكفولين", com.daftari.app.U.digits(all.size.toString()), bold = true)
        M.kv(c, sum, "الإلتزام الشهري", M.money(c, monthly), bold = true)
        M.kv(c, sum, "الإلتزام السنوي التقديري", M.money(c, monthly * 12), bold = true)
        M.kv(c, sum, "إجمالي المدفوع", M.money(c, M.sum(all, "paid")), bold = true, color = B4.ok(c))

        val list = M.section(c, col, "الدفتر", "لكل مكفول", "▤")
        if (all.isEmpty()) M.emptyState(c, list, "مفيش كفالات مسجّلة.")
        all.forEach { o ->
            val due = nextDue(o.optString("last"), o.optString("freq", "شهري"))
            B4.hr(c, list, 6, 4)
            val h = B4.hrow(c)
            h.addView(B4.text(c, o.optString("name"), 14f, B4.ink(c, B4.Pal.NEW), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            h.addView(B4.text(c, M.money(c, M.num(o.optString("amount"))), 14f, B4.ink(c, B4.Pal.NEW), bold = true))
            list.addView(h)
            val sub = B4.hrow(c)
            sub.addView(B4.text(c, o.optString("freq", "شهري") + " · مدفوع: " + M.money(c, M.num(o.optString("paid"))), 11f, B4.muted(c, B4.Pal.NEW)),
                LinearLayout.LayoutParams(0, -2, 1f))
            if (due != null) {
                val days = ChronoUnit.DAYS.between(LocalDate.now(), due)
                sub.addView(B4.text(c, if (days < 0) "متأخر " + com.daftari.app.ArCount.count(-days, "يوم", "يومين", "أيام", "يومًا") else "بعد " + com.daftari.app.ArCount.count(days, "يوم", "يومين", "أيام", "يومًا"),
                    11f, if (days < 0) B4.bad(c) else B4.muted(c, B4.Pal.NEW)))
            }
            list.addView(sub)
            val actions = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 4) } }
            B4.addW(actions, B4.text(c, "سجّل دفعة", 11.5f, B4.gold(c), bold = true).apply {
                background = B4.rounded(c, B4.soft(c, B4.Pal.NEW), 10); setPadding(B4.dp(c, 10), B4.dp(c, 5), B4.dp(c, 10), B4.dp(c, 5))
                isClickable = true
                setOnClickListener {
                    M.ask(requireContext(), "دفعة", listOf("المبلغ" to o.optString("amount"), "تاريخ الدفع" to LocalDate.now().toString()), setOf(0)) { v ->
                        st.update(o.optString("id")) {
                            it.put("paid", (M.num(it.optString("paid")) + M.num(v[0])).toString())
                            it.put("last", v[1])
                        }
                        reload()
                    }
                }
            }, 1f, 0)
            B4.addW(actions, B4.text(c, "حذف", 11.5f, B4.bad(c), bold = true).apply {
                background = B4.rounded(c, B4.soft(c, B4.Pal.NEW), 10); setPadding(B4.dp(c, 10), B4.dp(c, 5), B4.dp(c, 10), B4.dp(c, 5))
                isClickable = true
                setOnClickListener { M.confirm(requireContext(), "تحذف «" + o.optString("name") + "»؟") { st.remove(o.optString("id")); reload() } }
            }, 1f, 8)
            list.addView(actions)
        }
        col.addView(B4.button(c, "مكفول جديد") {
            M.ask(requireContext(), "كفالة", listOf("الاسم" to "", "المبلغ" to "", "التكرار (شهري/ربع سنوي/نصف سنوي/سنوي)" to "شهري",
                "آخر دفعة (سنة-شهر-يوم)" to LocalDate.now().toString()), setOf(1)) { v ->
                if (v[0].isNotBlank()) {
                    st.add(JSONObject().put("name", v[0]).put("amount", v[1]).put("freq", v[2])
                        .put("last", v[3]).put("paid", "0")); reload()
                }
            }
        })
        B4.footer(c, col, "دفتر كفالة محلي — الدفع نفسه بره التطبيق")
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = M.page(c, "الكفالة الدورية", "MONEY-27 · دفتر المكفولين")
        col = c0; reload(); return sv
    }
}
