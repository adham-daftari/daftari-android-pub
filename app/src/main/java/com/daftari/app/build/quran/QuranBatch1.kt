package com.daftari.app.build.quran

import android.content.Context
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
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

/** الدفعة ١: QURAN-01 · QURAN-26 · QURAN-27 · QURAN-33 */

/** خوارزمية SM-2 كما هي: (EF، التكرار، الفاصل) بعد تقييم ٠–٥. */
object Sm2 {
    fun next(ef: Double, reps: Int, interval: Int, q: Int): Triple<Double, Int, Int> {
        if (q < 3) return Triple(ef, 0, 1)
        val newReps = reps + 1
        val newInterval = when (newReps) {
            1 -> 1
            2 -> 6
            else -> (interval * ef).roundToInt().coerceAtLeast(1)
        }
        val d = (5 - q).toDouble()
        val newEf = (ef + (0.1 - d * (0.08 + d * 0.02))).coerceAtLeast(1.3)
        return Triple(newEf, newReps, newInterval)
    }
}

// ---------------------------------------------------------------- QURAN-33
// ---------------------------------------------------------------- QURAN-27
class Quran27 : Fragment() {
    private lateinit var col: LinearLayout
    // **الترتيب سبت أولًا — وفهرس القايمة دي هو اللي بيتحفظ في `chosen`.** أي حد بيغيّر الترتيب
    // بيغيّر معنى كل تفضيل محفوظ، فالسطر اللي تحت مربوط بيها بالحرف.
    private val days = listOf("السبت", "الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة")

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val st = Q.store(c, "q27"); val o = st.list().firstOrNull()
        val from = o?.optString("from")?.let { Q.num(it).toInt() } ?: 1
        val to = o?.optString("to")?.let { Q.num(it).toInt() } ?: 0
        val start = o?.optString("start", LocalDate.now().toString()) ?: LocalDate.now().toString()
        val chosen = try {
            val a = JSONArray(o?.optString("days", "[]") ?: "[]")
            (0 until a.length()).map { a.getInt(it) }.toSet()
        } catch (e: Throwable) { setOf(0, 1, 2, 3, 4, 5, 6) }

        val total = (to - from + 1).coerceAtLeast(0)
        val perDay = if (chosen.isEmpty() || total == 0) 0 else ceil(total.toDouble() / chosen.size).toInt()

        val s = Q.section(c, col, "الورد", "من صفحة · إلى صفحة · أيام الأسبوع", "⚙")
        Q.kv(c, s, "المدى", if (total > 0) "من $from إلى $to" else "حدّد المدى", bold = true)
        Q.kv(c, s, "عدد الصفحات", total.toString(), bold = true)
        Q.kv(c, s, "أيام الورد", if (chosen.isEmpty()) "مفيش" else chosen.sorted().joinToString(" · ") { days[it] })
        Q.kv(c, s, "لكل يوم", if (perDay > 0) "$perDay صفحة" else "—", bold = true, color = B4.gold(c))
        val row = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) } }
        days.forEachIndexed { i, d ->
            row.addView(Q.chip(c, d, i in chosen) {
                val n = if (i in chosen) chosen - i else chosen + i
                st.clear(); st.add(JSONObject().put("from", from).put("to", to).put("start", start)
                    .put("days", JSONArray(n.sorted().toList()))); reload()
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = B4.dp(c, 4) })
        }
        s.addView(row)
        col.addView(B4.button(c, "تعديل المدى", filled = false) {
            Q.ask(requireContext(), "مدى الورد", listOf("من صفحة" to from.toString(), "إلى صفحة" to to.toString(),
                "تاريخ البداية" to start), setOf(0, 1)) { v ->
                st.clear(); st.add(JSONObject().put("from", v[0]).put("to", v[1]).put("start", v[2])
                    .put("days", JSONArray(chosen.sorted().toList()))); reload()
            }
        })

        if (total > 0 && perDay > 0) {
            val plan = Q.section(c, col, "التقسيم", "يوم بيوم من تاريخ البداية", "▦")
            var cur = from
            var d = try { LocalDate.parse(start) } catch (e: Throwable) { LocalDate.now() }
            var guard = 0
            while (cur <= to && guard < 400) {
                // **فهرس اليوم جوّه `days` (سبت = ٠).** ISO: الاثنين ١ … الأحد ٧.
                // كان `when (value % 7) { 1->0; … 6->5; else->6 }` — يعني **اثنين = ٠**، وده فهرس
                // **السبت** في القايمة فوق. فاختيار «الاثنين» كان بيقسّم ورد **الأربعاء**،
                // والجدول بيعرض اسم اليوم الحقيقي من `getDisplayName` — فالغلط مش باين في الجدول،
                // باين في الأيام اللي اتختارت. عبادة بتتحسب على يوم تاني.
                // `(value + 1) % 7`: السبت ٦ → ٠ · الأحد ٧ → ١ · الاثنين ١ → ٢ ✔
                val key = (d.dayOfWeek.value + 1) % 7
                if (key in chosen) {
                    val end = (cur + perDay - 1).coerceAtMost(to)
                    B4.tableRow(c, plan, listOf(d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale("ar")), d.toString(), "$cur – $end"))
                    cur = end + 1
                }
                d = d.plusDays(1); guard++
            }
            Q.note(c, plan, "التقسيم محسوب: ceil(عدد الصفحات ÷ عدد الأيام المختارة). لو الصفحات ما اتقسمتش بالتساوي، آخر يوم بياخد الباقي.")
        }
        B4.footer(c, col, "الخطة محسوبة على الجهاز من المدى والأيام")
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "تقسيم الورد", "الورد على أيام الأسبوع")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- QURAN-01
class Quran01 : Fragment() {
    private lateinit var col: LinearLayout
    private val catalogue = listOf("المواقيت", "المصحف", "الأذكار", "السبحة", "المزيد")

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val st = Q.store(c, "q01"); val all = st.list()
        val active = all.firstOrNull { it.optBoolean("active") }

        val s = Q.section(c, col, "التخطيطات", com.daftari.app.ArCount.count(all.size.toLong(), "تخطيط واحد", "تخطيطان", "تخطيطات", "تخطيطًا", com.daftari.app.U.arabicMode), "▦")
        Q.kv(c, s, "المفعّل دلوقتي", active?.optString("name") ?: "مفيش", bold = true, color = B4.gold(c))
        Q.note(c, s, "التخطيط = اسم + ترتيب أقسام الرئيسية. الأقسام المتاحة: " + catalogue.joinToString(" · "))
        if (all.isEmpty()) Q.emptyState(c, s, "مفيش تخطيطات. اعمل تخطيط جديد.")

        all.forEach { o ->
            B4.hr(c, s, 6, 4)
            val items = try {
                val a = JSONArray(o.optString("items", "[]")); (0 until a.length()).map { a.getString(it) }
            } catch (e: Throwable) { emptyList<String>() }
            val h = B4.hrow(c)
            h.addView(B4.text(c, o.optString("name"), 14f, B4.ink(c, B4.Pal.NEW), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            if (o.optBoolean("active")) h.addView(B4.text(c, "مفعّل", 10.5f, B4.gold(c), bold = true))
            s.addView(h)
            s.addView(B4.text(c, items.joinToString(" ← "), 11f, B4.muted(c, B4.Pal.NEW)))
            val acts = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) } }
            B4.addW(acts, B4.text(c, "تفعيل", 11.5f, B4.gold(c), bold = true).apply {
                background = B4.rounded(c, B4.soft(c, B4.Pal.NEW), 10); setPadding(B4.dp(c, 10), B4.dp(c, 5), B4.dp(c, 10), B4.dp(c, 5)); isClickable = true
                setOnClickListener {
                    st.list().forEach { x -> st.update(x.optString("id")) { it.put("active", x.optString("id") == o.optString("id")) } }
                    reload()
                }
            }, 1f, 0)
            B4.addW(acts, B4.text(c, "ترتيب", 11.5f, B4.ink(c, B4.Pal.NEW), bold = true).apply {
                background = B4.rounded(c, B4.soft(c, B4.Pal.NEW), 10); setPadding(B4.dp(c, 10), B4.dp(c, 5), B4.dp(c, 10), B4.dp(c, 5)); isClickable = true
                setOnClickListener { edit(o.optString("id")) }
            }, 1f, 8)
            B4.addW(acts, B4.text(c, "حذف", 11.5f, B4.bad(c), bold = true).apply {
                background = B4.rounded(c, B4.soft(c, B4.Pal.NEW), 10); setPadding(B4.dp(c, 10), B4.dp(c, 5), B4.dp(c, 10), B4.dp(c, 5)); isClickable = true
                setOnClickListener { Q.confirm(requireContext(), "تحذف «" + o.optString("name") + "»؟") { st.remove(o.optString("id")); reload() } }
            }, 1f, 8)
            s.addView(acts)
        }
        col.addView(B4.button(c, "تخطيط جديد") {
            Q.ask(requireContext(), "تخطيط جديد", listOf("الاسم" to "")) { v ->
                if (v[0].isNotBlank()) {
                    st.add(JSONObject().put("name", v[0]).put("items", JSONArray(catalogue))
                        .put("active", st.list().isEmpty())); reload()
                }
            }
        })
        B4.footer(c, col, "الحفظ محلي — التخطيط المفعّل هو اللي يتطبق على الرئيسية")
    }

    private fun edit(id: String) {
        val c = requireContext(); val st = Q.store(c, "q01")
        val o = st.list().firstOrNull { it.optString("id") == id } ?: return
        val items = try {
            val a = JSONArray(o.optString("items", "[]")); (0 until a.length()).map { a.getString(it) }.toMutableList()
        } catch (e: Throwable) { mutableListOf<String>() }
        val options = ArrayList<String>()
        options.add("+ إضافة قسم")
        items.forEachIndexed { n, s -> options.add("↑ $s") ; if (n < items.size - 1) options.add("↓ $s") ; options.add("✕ $s") }
        com.daftari.app.ui.design.Dlg.build(c).setTitle("ترتيب: " + o.optString("name"))
            .setItems(options.toTypedArray()) { _, which ->
                if (which == 0) {
                    val missing = catalogue.filter { it !in items }
                    if (missing.isEmpty()) { Q.info(c, "كل الأقسام مضافة", "مفيش قسم ناقص في التخطيط ده."); return@setItems }
                    com.daftari.app.ui.design.Dlg.build(c).setTitle("أضف قسم")
                        .setItems(missing.toTypedArray()) { _, w ->
                            items.add(missing[w])
                            st.update(id) { it.put("items", JSONArray(items)) }; edit(id)
                        }.setNegativeButton("إلغاء", null).show()
                } else {
                    var k = which - 1
                    var n = 0
                    while (n < items.size && k > 0) { k -= if (n < items.size - 1) 3 else 2; n++ }
                    val idx = n.coerceIn(0, items.size - 1)
                    val isUp = options[which].startsWith("↑"); val isDown = options[which].startsWith("↓")
                    if (isUp && idx > 0) { val t = items[idx]; items[idx] = items[idx - 1]; items[idx - 1] = t }
                    if (isDown && idx < items.size - 1) { val t = items[idx]; items[idx] = items[idx + 1]; items[idx + 1] = t }
                    if (options[which].startsWith("✕")) items.removeAt(idx)
                    st.update(id) { it.put("items", JSONArray(items)) }; edit(id)
                }
            }.setNegativeButton("خلاص", null).show()
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "تخطيطات الرئيسية", "أكثر من تخطيط محفوظ")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- QURAN-26
class Quran26 : Fragment() {
    private lateinit var col: LinearLayout
    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val st = Q.store(c, "q26"); val all = st.list().sortedByDescending { it.optString("date") }
        val month = LocalDate.now().toString().substring(0, 7)
        val thisMonth = all.filter { it.optString("date").startsWith(month) }

        val s = Q.section(c, col, "السجل", "سجدة التلاوة وسجدة الشكر", "◉")
        Q.kv(c, s, "إجمالي السجدات", com.daftari.app.U.digits(all.size.toString()), bold = true)
        Q.kv(c, s, "هذا الشهر", com.daftari.app.U.digits(thisMonth.size.toString()), bold = true)
        Q.kv(c, s, "سجدات التلاوة", all.count { it.optString("kind") == "تلاوة" }.toString())
        Q.kv(c, s, "سجدات الشكر", all.count { it.optString("kind") == "شكر" }.toString())
        val last = all.firstOrNull()?.optString("date")
        if (last != null) {
            val days = try { ChronoUnit.DAYS.between(LocalDate.parse(last), LocalDate.now()) } catch (e: Throwable) { 0L }
            Q.kv(c, s, "آخر سجدة", "بقالها $days يوم", bold = true)
        }
        // ١٥ ديسمبر ٢٠٢٦: الجملة كانت بتوصف بيانات الشاشة مش بتقراها. بقت الشاشة تقرا
        // `khatma/sajda.json` (نفس مصدر المصحف) وتعرض المواضع منه، والجملة بتقول اللي بيحصل.
        val sajdas = com.daftari.app.library.Sajda.all(c)
        Q.note(c, s, if (sajdas.isEmpty())
            "الشاشة بتسجّل اللي إنت تدخله. مواضع السجود مش مقروءة دلوقتي."
        else
            "الشاشة بتسجّل اللي إنت تدخله. المواضع تحت مقروءة من بيانات المصحف اللي في التطبيق.")
        if (sajdas.isNotEmpty()) {
            val ref = Q.section(c, col, "مواضع السجود في المصحف",
                com.daftari.app.ArCount.count(sajdas.size.toLong(), "موضع واحد", "موضعان", "مواضع", "موضعًا"), "◉")
            sajdas.forEach { sa ->
                val name = com.daftari.app.quran.QuranDb.SURA_NAMES.getOrElse(sa.surah - 1) { "" }
                Q.kv(c, ref, "سورة " + name + " · آية " + sa.ayah, "ص " + sa.page)
            }
        }

        val l = Q.section(c, col, "القيود", com.daftari.app.ArCount.count(all.size.toLong(), "قيد واحد", "قيدان", "قيود", "قيدًا", com.daftari.app.U.arabicMode), "▤")
        if (all.isEmpty()) Q.emptyState(c, l, "مفيش قيود لسه.")
        all.take(40).forEach { o ->
            B4.hr(c, l, 5, 4)
            val h = B4.hrow(c)
            h.addView(B4.text(c, o.optString("kind") + " · " + o.optString("ref"), 13.5f, B4.ink(c, B4.Pal.NEW), bold = true),
                LinearLayout.LayoutParams(0, -2, 1f))
            h.addView(B4.text(c, o.optString("date"), 11f, B4.muted(c, B4.Pal.NEW)))
            l.addView(h)
            if (o.optString("note").isNotBlank()) l.addView(B4.text(c, o.optString("note"), 11f, B4.muted(c, B4.Pal.NEW)))
            h.setOnLongClickListener {
                Q.confirm(requireContext(), "تحذف القيد؟") { st.remove(o.optString("id")); reload() }; true
            }
        }
        col.addView(B4.button(c, "سجدة جديدة") {
            Q.ask(requireContext(), "سجدة", listOf("النوع (تلاوة/شكر)" to "تلاوة", "الموضع (سورة:آية أو سبب)" to "",
                "التاريخ" to LocalDate.now().toString(), "ملاحظة" to "")) { v ->
                st.add(JSONObject().put("kind", if (v[0].contains("شكر")) "شكر" else "تلاوة")
                    .put("ref", v[1]).put("date", v[2]).put("note", v[3])); reload()
            }
        })
        B4.footer(c, col, "سجل شخصي للمتابعة — مش إحصاء عبادي")
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "سجل السجدات", "التلاوة والشكر")
        col = c0; reload(); return sv
    }
}
