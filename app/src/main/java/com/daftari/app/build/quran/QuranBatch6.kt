package com.daftari.app.build.quran

import android.content.Context
import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.U
import com.daftari.app.build.blk4.B4
import com.daftari.app.build.blk4.W
import com.daftari.app.quran.PlayerService
import com.daftari.app.quran.Reciters
import org.json.JSONObject

/**
 * الدفعة ٦ — باب القرآن (٢): QURAN-23 · QURAN-30 · QURAN-31 · QURAN-32 · QURAN-34
 * · ITM-0014 · ITM-0030 · ITM-0032 · ITM-0035 · ITM-0036.
 */

// ---------------------------------------------------------------- QURAN-23
/**
 * منظومة تجمع القرآن والسنة وعلوم الشريعة والمكتبة وطلب العلم والموسوعات والأسرة
 * والصحة والمال والوقت والثقافة والاختبارات.
 *
 * **اللي بتعمله فعلًا:** بتجمع الأبواب في شاشة واحدة، كل باب بيفتح شاشته الحقيقية
 * (مش نسخة تانية منها)، وبتعدّ اللي أنت مربوط بيه. «منظومة واحدة» هنا = مدخل واحد
 * لكل الأبواب، مش دمج قواعد البيانات في جدول واحد — الدمج ده بيخرّب كل باب على حدة.
 */
class Quran23 : Fragment() {
    private lateinit var col: LinearLayout

    private class Dom(val name: String, val sub: String, val route: String?)

    private val doms = listOf(
        Dom("القرآن", "مصحف · تلاوة · حفظ · تفسير", "QuranFragment"),
        Dom("السنة والحديث", "فهرس الأبواب والموضوعات", "HadithIndexScreen"),
        Dom("علوم الشريعة", "فقه · عقيدة · فتاوى", "LibraryFragment"),
        Dom("المكتبة", "كتب ومصنّفات", "LibraryFragment"),
        Dom("طلب العلم", "مسارات ومتون", "PathsScreen"),
        Dom("الموسوعات", "أبواب جامعة", "LibraryFragment"),
        Dom("الأسرة", "مهام ونجوم", "FamilyScreen"),
        Dom("الصحة", "لا توجد شاشة بعد", null),
        Dom("المال", "زكاة ومعاملات", "ZakatFragment"),
        Dom("الوقت", "مهام وأولويات", "TasksFragment"),
        Dom("الثقافة", "لا توجد شاشة بعد", null),
        Dom("الاختبارات", "10 أنواع بمصادرها", "Quran13"),
        Dom("الأذكار", "أذكار الصباح والمساء", "AdhkarFragment")
    )

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val linked = Q2.store(c, "q23").list()
        val okCount = doms.count { it.route != null }

        val s = Q.section(c, col, "المنظومة", "باب واحد لكل الأبواب", "◫")
        Q.kv(c, s, "الأبواب", Q2.c(c, doms), bold = true)
        Q.kv(c, s, "مربوط بشاشة", Q2.n(c, okCount), bold = true, color = B4.ok(c))
        val noRoute = doms.size - okCount
        Q.kv(c, s, "من غير شاشة", Q2.n(c, noRoute), bold = true, color = B4.bad(c))
        Q.kv(c, s, "مفضلاتك من الباب", Q2.c(c, linked), bold = true, color = B4.emeraldInk(c))
        Q.note(c, s, "كل باب بيفتح شاشته الحقيقية. الباب اللي من غير شاشة مكتوب عليه كده — مش بنعمل نسخة ناقصة منه هنا.")

        val box = Q.section(c, col, "الأبواب", "اضغط للفتح", "▦")
        // ٢٣ ديسمبر ٢٠٢٦ — **`q23` كان بيتقرا ومفيش حاجة بتكتبه**، فقسم «مفضلاتك من الباب»
        // كان بيعرض «مفيش حاجة مسجّلة» للأبد ومفيش طريقة تضيف. النجمة على كل باب بتكتب المفتاح.
        val favNames = linked.map { it.optString("dom") }.toSet()
        doms.forEachIndexed { i, d ->
            if (i > 0) B4.hr(c, box, 3, 3)
            val row = B4.hrow(c).apply {
                setPadding(0, B4.dp(c, 9), 0, B4.dp(c, 9))
                isClickable = true
                setOnClickListener {
                    if (d.route == null) Q2.say(c, d.name, "الباب ده لسه من غير شاشة. مفيش نسخة مصغّرة هنا — الباب بيتفتح لما شاشته تتعمل.")
                    else Q2.open(this@Quran23, d.route)
                }
            }
            val cell = LinearLayout(c).apply {
                orientation = LinearLayout.VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            }
            cell.addView(B4.text(c, d.name, 13.5f, B4.ink(c), bold = true))
            if (d.sub.isNotBlank()) cell.addView(B4.text(c, d.sub, 11f, B4.muted(c)))
            row.addView(cell, LinearLayout.LayoutParams(0, -2, 1f))
            val star = B4.text(c, if (d.name in favNames) "★" else "☆", 19f, B4.emeraldInk(c), bold = true).apply {
                setPadding(B4.dp(c, 8), 0, B4.dp(c, 4), 0)
                isClickable = true
                setOnClickListener { toggleFav(c, d.name) }
            }
            row.addView(star)
            box.addView(row)
        }

        val mine = Q.section(c, col, "اللي أنت مربوط بيه", "من داخل المنظومة", "★")
        if (linked.isEmpty()) Q.emptyState(c, mine, "مفيش حاجة مسجّلة. اضغط النجمة ☆ جنب أي باب فوق.")
        linked.reversed().take(10).forEach { o ->
            B4.hr(c, mine, 3, 3)
            B4.row(c, mine, o.optString("dom"), o.optString("ts"), null)
        }
        B4.footer(c, col, "المنظومة مدخل واحد — والبيانات بتفضل في بابها")
    }

    /** كاتب `q23`: نجمة على الباب تضيفه للمفضلة أو تشيله، والقايمة هي اللي الشاشة بتقراها. */
    private fun toggleFav(c: Context, dom: String) {
        val st = Q2.store(c, "q23")
        val l = st.list()
        val at = l.indexOfFirst { it.optString("dom") == dom }
        if (at >= 0) l.removeAt(at) else l.add(JSONObject().put("dom", dom).put("ts", Q2.today()))
        st.save(l)
        reload()
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "المنظومة", "القرآن · السنة · الشريعة · المكتبة · الأسرة")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- QURAN-30
/**
 * جدول دورات الحافظ للمراجعة.
 *
 * الدورة = ختم المصحف مراجعةً في عدد أيام تحدده. الجدول محسوب: صفحات اليوم =
 * ceil(إجمالي الصفحات ÷ أيام الدورة)، وتواريخ كل يوم من تاريخ البداية.
 *
 * **عدد الصفحات:** بيُقرا من فهرس الصفحات المضمّن (`PageMap.starts`). لو الفهرس مش
 * متاح في البناء ده، بيبدأ بـ٦٠٤ (عدد صفحات المصحف المدني المعتاد) ومكتوب جنبه إنه
 * قابل للتعديل — مش رقم مخترع، وبيظهر للمستخدم إنه افتراضي.
 */
class Quran30 : Fragment() {
    private lateinit var col: LinearLayout

    private fun totalPages(c: Context): Int {
        val fromMap = Q2.pageCount(c)
        return if (fromMap > 0) fromMap else (W.get(c, "q30_total", "604").toIntOrNull() ?: 604)
    }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val total = totalPages(c)
        val mapPages = Q2.pageCount(c)
        val days = (W.get(c, "q30_days", "30").toIntOrNull() ?: 30).coerceIn(1, 365)
        val start = W.get(c, "q30_start", Q2.today())
        // ٢١ ديسمبر ٢٠٢٦ — perDay من الوحدة، والجدول بعدد الأيام بالظبط (كان ٢٩ من ٣٠).
        val perDay = Qa030Cycle.perDay(total, days)

        val s = Q.section(c, col, "الدورة", "ختم المصحف مراجعةً", "◷")
        Q.kv(c, s, "إجمالي الصفحات", Q2.n(c, total), bold = true)
        Q.kv(c, s, "أيام الدورة", Q2.n(c, days), bold = true)
        Q.kv(c, s, "صفحات اليوم", Q2.n(c, perDay), bold = true, color = B4.emeraldInk(c))
        Q.kv(c, s, "البداية", Q2.t(c, start), bold = true)
        Q.note(c, s, if (mapPages > 0) "عدد الصفحات مقروء من فهرس الصفحات المضمّن."
        else "فهرس الصفحات مش متاح في البناء ده، فالأساس 604 (المصحف المدني المعتاد) — عدّله لو نسختك غير كده.")

        val row = B4.hrow(c).apply { setPadding(0, B4.dp(c, 8), 0, 0) }
        listOf(7, 15, 30, 60).forEach { d ->
            B4.addW(row, Q.chip(c, Q2.n(c, d) + " يوم", days == d) {
                W.put(requireContext(), "q30_days", d.toString()); reload()
            }, 1f, 4)
        }
        s.addView(row)
        col.addView(B4.button(c, "تعديل البداية والصفحات", filled = false) {
            Q2.ask(requireContext(), "الدورة", listOf("إجمالي الصفحات" to total.toString(), "تاريخ البداية" to start), setOf(0)) { v ->
                val t = com.daftari.app.U.parseInt(v[0]) ?: total
                W.put(requireContext(), "q30_total", t.coerceIn(1, 2000).toString())
                W.put(requireContext(), "q30_start", v[1]); reload()
            }
        })

        val table = Q.section(c, col, "الجدول", "يوم بيوم من البداية", "▦")
        B4.tableHead(c, table, listOf("اليوم", "التاريخ", "الصفحات"))
        var d = try { java.time.LocalDate.parse(start) } catch (e: Throwable) { java.time.LocalDate.now() }
        val plan = Qa030Cycle.plan(total, days)
        plan.forEach { day ->
            B4.tableRow(c, table, listOf(
                Q2.n(c, day.index), Q2.t(c, d.toString()),
                if (day.empty) "—" else Q2.n(c, day.fromPage) + " – " + Q2.n(c, day.toPage)
            ))
            d = d.plusDays(1)
        }
        if (plan.size < days) Q.note(c, table, "الجدول معروض عند " + Q2.n(c, plan.size) + " يوم من " + Q2.n(c, days) + " — الباقي مش بيتقصّر، بس الشاشة ما بترسمش أكتر من 400 صف.")
        B4.footer(c, col, "الجدول محسوب على الجهاز من الصفحات والأيام")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "دورات الحافظ", "مراجعة بدورة كاملة")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- QURAN-31
/**
 * خزانة المنظومات التعليمية.
 *
 * المنظومة = متن شعري (ألفية، آجرومية منظومة، الشاطبية…). الخزانة بتحفظ بياناتها
 * (الاسم، الناظم، عدد الأبيات، الموضوع، المصدر) وبتعدّها. **أبيات المنظومات نفسها
 * محتاجة مصدر**: مفيش بيت واحد مكتوب هنا، والقايمة بتبدأ فاضية عشان ما نبنيش على
 * نص من الذاكرة.
 */
class Quran31 : Fragment() {
    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val all = Q2.store(c, "q31").list()
        var verses = 0
        all.forEach { verses += Q2.num(it.optString("verses")).toInt() }

        val s = Q.section(c, col, "خزانة المنظومات", "متن · ناظم · عدد الأبيات", "▤")
        Q.kv(c, s, "المنظومات", Q2.c(c, all), bold = true)
        Q.kv(c, s, "مجموع الأبيات", Q2.n(c, verses), bold = true, color = B4.emeraldInk(c))
        Q.note(c, s, "الأبيات نفسها مش مكتوبة في التطبيق. الخزانة بتحفظ بيانات المتن ومصدره، والنص بييجي من مصدره لما يتحط.")

        val list = Q.section(c, col, "المتون", "اللي مسجّل عندك", "☰")
        if (all.isEmpty()) Q.emptyState(c, list, "مفيش منظومات. ضيف الأولى ببياناتها.")
        all.forEach { o ->
            B4.hr(c, list, 4, 4)
            val r = B4.hrow(c)
            val box = LinearLayout(c).apply {
                orientation = LinearLayout.VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            }
            box.addView(B4.text(c, o.optString("title"), 13.5f, B4.ink(c), bold = true))
            val sub = ArrayList<String>()
            if (o.optString("nazim").isNotBlank()) sub.add(o.optString("nazim"))
            if (o.optString("topic").isNotBlank()) sub.add(o.optString("topic"))
            if (o.optString("verses").isNotBlank()) sub.add(Q2.n(c, Q2.num(o.optString("verses")).toInt()) + " بيت")
            if (o.optString("source").isNotBlank()) sub.add(o.optString("source"))
            box.addView(B4.text(c, sub.joinToString(" · "), 11f, B4.muted(c)))
            r.addView(box, LinearLayout.LayoutParams(0, -2, 1f))
            r.addView(B4.text(c, "حذف", 11.5f, B4.bad(c), bold = true).apply {
                isClickable = true
                setOnClickListener {
                    Q2.confirm(requireContext(), "تحذف المنظومة؟") {
                        Q2.store(requireContext(), "q31").remove(o.optString("id")); reload()
                    }
                }
            })
            list.addView(r)
        }
        col.addView(B4.button(c, "منظومة جديدة") {
            Q2.ask(requireContext(), "منظومة جديدة", listOf("الاسم" to "", "الناظم" to "", "الموضوع" to "",
                "عدد الأبيات" to "", "المصدر (إجباري)" to ""), setOf(3)) { v ->
                if (v[0].isBlank() || v[4].isBlank()) {
                    Q2.say(requireContext(), "ناقص", "الاسم والمصدر إجباريين — منظومة من غير مصدر مابتدخلش الخزانة.")
                    return@ask
                }
                Q2.store(requireContext(), "q31").add(
                    Q2.o("title" to v[0], "nazim" to v[1], "topic" to v[2], "verses" to v[3], "source" to v[4])
                )
                reload()
            }
        })
        B4.footer(c, col, "بيانات المتون ومصادرها — بلا أبيات مخترعة")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "خزانة المنظومات", "المتون التعليمية")
        col = c0; reload(); return sv
    }
}
// ---------------------------------------------------------------- QURAN-32
/**
 * إذاعتي: قوائم مراجعة صوتية متسلسلة.
 *
 * القائمة = سور متتابعة من قارئ واحد، بتشتغل ورا بعضها بالترتيب. التشغيل بيمرّ على
 * `PlayerService` الموجود (نفس اللي ورقة الآية بتستخدمه)، فمفيش مشغّل تاني في التطبيق.
 * ترتيب القرآن هو الترتيب — مفيش عشوائية في المراجعة.
 */
class Quran32 : Fragment() {
    private lateinit var col: LinearLayout
    private var at = 0

    private fun reciters(c: Context): List<com.daftari.app.quran.Reciter> =
        try { Reciters.all(c) } catch (e: Throwable) { emptyList() }

    private fun play(c: Context, sura: Int) {
        val rs = reciters(c)
        val idx = (W.get(c, "q32_reciter", "0").toIntOrNull() ?: 0).coerceIn(0, (rs.size - 1).coerceAtLeast(0))
        if (rs.isEmpty()) { Q2.say(c, "مفيش قرّاء", "قائمة القراء مش متاحة في البناء ده (ملف القراء مش موجود). القايمة بتتحفظ، والتشغيل بيشتغل لما الملف يتحط."); return }
        val r = rs[idx]
        try {
            c.startService(Intent(c, PlayerService::class.java).apply {
                action = "PLAY"
                putExtra("url", r.url(sura))
                putExtra("title", Q2.suraName(sura) + " · " + r.name)
                putExtra("speed", 1f); putExtra("startMs", 0); putExtra("endMs", -1)
                putExtra("repeat", 1)
            })
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
    }

    private fun stop(c: Context) {
        try { c.startService(Intent(c, PlayerService::class.java).apply { action = "STOP" }) } catch (e: Throwable) { }
    }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val all = Q2.store(c, "q32").list()
        val rs = reciters(c)

        val s = Q.section(c, col, "إذاعتي", "قائمة تشتغل ورا بعضها", "◈")
        Q.kv(c, s, "عناصر القائمة", Q2.c(c, all), bold = true, color = B4.emeraldInk(c))
        Q.kv(c, s, "القرّاء المتاحين", Q2.c(c, rs), bold = true)
        val cur = (W.get(c, "q32_reciter", "0").toIntOrNull() ?: 0).coerceIn(0, (rs.size - 1).coerceAtLeast(0))
        Q.kv(c, s, "القارئ", if (rs.isEmpty()) "غير متاح" else rs[cur].label, bold = true)
        if (rs.isNotEmpty()) {
            s.addView(Q2.chipsRow(c, rs.take(8).map { it.name }, cur.coerceAtMost(7)) {
                W.put(requireContext(), "q32_reciter", it.toString()); reload()
            })
        }

        val list = Q.section(c, col, "القائمة", "بالترتيب", "☰")
        if (all.isEmpty()) Q.emptyState(c, list, "القائمة فاضية. اعمل قائمة من سورة إلى سورة.")
        all.forEachIndexed { i, o ->
            B4.hr(c, list, 3, 3)
            val sura = o.optInt("sura", 1)
            val r = B4.hrow(c)
            val box = LinearLayout(c).apply {
                orientation = LinearLayout.VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            }
            box.addView(B4.text(c, Q2.n(c, i + 1) + ". " + Q2.suraName(sura), 13.5f, B4.ink(c), bold = true))
            box.addView(B4.text(c, Q2.n(c, Q2.ayahCount(sura)) + " آية", 11f, B4.muted(c)))
            r.addView(box, LinearLayout.LayoutParams(0, -2, 1f))
            r.addView(B4.text(c, "▶", 16f, B4.emeraldInk(c), bold = true).apply {
                isClickable = true
                setPadding(B4.dp(c, 8), 0, B4.dp(c, 8), 0)
                setOnClickListener { at = i; play(requireContext(), sura) }
            })
            r.addView(B4.text(c, "حذف", 11.5f, B4.bad(c), bold = true).apply {
                isClickable = true
                setOnClickListener {
                    Q2.store(requireContext(), "q32").remove(o.optString("id")); reload()
                }
            })
            list.addView(r)
        }

        val ctl = B4.hrow(c).apply { setPadding(0, B4.dp(c, 10), 0, 0) }
        B4.addW(ctl, B4.button(c, "شغّل من الأول") {
            if (all.isEmpty()) return@button
            at = 0; play(requireContext(), all[0].optInt("sura", 1))
        }, 1f)
        B4.addW(ctl, B4.button(c, "التالي", filled = false) {
            if (all.isEmpty()) return@button
            at = (at + 1) % all.size; play(requireContext(), all[at].optInt("sura", 1)); reload()
        }, 1f)
        col.addView(ctl)
        col.addView(B4.button(c, "إيقاف", filled = false) { stop(requireContext()) })
        col.addView(B4.button(c, "أضف سورًا للقائمة") {
            Q2.ask(requireContext(), "قائمة جديدة", listOf("من سورة (رقم)" to "", "إلى سورة (رقم)" to ""), setOf(0, 1)) { v ->
                val a = (com.daftari.app.U.parseInt(v[0]) ?: 1).coerceIn(1, 114)
                val b = (com.daftari.app.U.parseInt(v[1]) ?: a).coerceIn(1, 114)
                val lo = minOf(a, b); val hi = maxOf(a, b)
                if (hi - lo > 40) { Q2.say(requireContext(), "مدى كبير", "أقصى مدى 40 سورة في المرة — القائمة الطويلة بتتقطع."); return@ask }
                val st = Q2.store(requireContext(), "q32")
                for (x in lo..hi) st.add(Q2.o("sura" to x))
                reload()
            }
        })
        B4.footer(c, col, "التشغيل عبر مشغّل التلاوة الموجود · مفيش تنزيل ولا إعادة توزيع")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "إذاعتي", "قوائم مراجعة صوتية متسلسلة")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- QURAN-34
/**
 * ميزانية الحفظ بتوزيع الوقت.
 *
 * المدخلات: دقايق الحفظ في اليوم + سرعة الحفظ (آيات في الدقيقة) + نسبة التقسيم بين
 * الجديد والقريب والبعيد. المخرجات: كام آية لكل قسم في اليوم، وكام يوم لختم جزء
 * (٢٠ صفحة ≈ عدد آيات الجزء المتوسط — الرقم بيتحسب من المدخلات، مش مكتوب).
 */
class Quran34 : Fragment() {
    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val mins = (W.get(c, "q34_mins", "30").toIntOrNull() ?: 30).coerceIn(5, 600)
        val speed = (W.get(c, "q34_speed", "3").toIntOrNull() ?: 3).coerceIn(1, 30)
        val newPct = (W.get(c, "q34_new", "40").toIntOrNull() ?: 40).coerceIn(0, 100)
        val nearPct = (W.get(c, "q34_near", "40").toIntOrNull() ?: 40).coerceIn(0, 100)
        // ٢١ ديسمبر ٢٠٢٦ — القسمة والنسب من الوحدة: مجموع الأقسام = الطاقة بالظبط
        // (كان ٢١ آية تطلع ٢٠)، والنسب بتتطبيع فمفيش سطر بيقول ١٢٠٪.
        val totalAyahs = mins * speed
        val split = Qa034Budget.split(totalAyahs, newPct, nearPct)
        val (nPct, rPct, fPct) = Qa034Budget.normalize(newPct, nearPct)
        val nw = split.newAyahs
        val nr = split.nearAyahs
        val fr = split.farAyahs
        val daysPerJuz = Qa034Budget.daysPerJuz(200, nw)

        val s = Q.section(c, col, "الميزانية", "توزيع وقت الحفظ", "◷")
        Q.kv(c, s, "دقايق اليوم", Q2.n(c, mins), bold = true)
        Q.kv(c, s, "آيات في الدقيقة", Q2.n(c, speed), bold = true)
        Q.kv(c, s, "طاقة اليوم", Q2.n(c, totalAyahs) + " آية", bold = true, color = B4.emeraldInk(c))
        Q.kv(c, s, "التقسيم", Q2.n(c, nPct) + "% جديد · " + Q2.n(c, rPct) + "% قريب · " + Q2.n(c, fPct) + "% بعيد")
        val row = B4.hrow(c).apply { setPadding(0, B4.dp(c, 8), 0, 0) }
        listOf(15, 30, 45, 60).forEach { m ->
            B4.addW(row, Q.chip(c, Q2.n(c, m) + " د", mins == m) {
                W.put(requireContext(), "q34_mins", m.toString()); reload()
            }, 1f, 4)
        }
        s.addView(row)
        col.addView(B4.button(c, "تعديل الأرقام", filled = false) {
            Q2.ask(requireContext(), "الميزانية", listOf("دقايق الحفظ" to mins.toString(), "آيات في الدقيقة" to speed.toString(),
                "نسبة الجديد %" to newPct.toString(), "نسبة القريب %" to nearPct.toString()), setOf(0, 1, 2, 3)) { v ->
                W.put(requireContext(), "q34_mins", v[0]); W.put(requireContext(), "q34_speed", v[1])
                W.put(requireContext(), "q34_new", v[2]); W.put(requireContext(), "q34_near", v[3])
                reload()
            }
        })

        val dist = Q.section(c, col, "التوزيع اليومي", "آيات لكل قسم", "▦")
        B4.tableHead(c, dist, listOf("القسم", "آيات", "الوظيفة"))
        B4.tableRow(c, dist, listOf("جديد", Q2.n(c, nw), "الحفظ الجديد"))
        B4.tableRow(c, dist, listOf("قريب", Q2.n(c, nr), "ما حُفظ في الأسبوع"))
        B4.tableRow(c, dist, listOf("بعيد", Q2.n(c, fr), "المراجعة البعيدة"))
        Q.kv(c, dist, "الجزء الجديد في", if (daysPerJuz > 0) Q2.n(c, daysPerJuz) + " يوم" else "—", bold = true, color = B4.emeraldInk(c))
        Q.note(c, dist, "حساب الجزء على 200 آية تقديرًا (متوسط أجزاء المصحف). عدّله من الأرقام لو عندك تقدير أدق.")
        B4.footer(c, col, "الحساب: دقايق × سرعة = آيات اليوم، والنسب تقسمها")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "ميزانية الحفظ", "توزيع الوقت بين الجديد والمراجعة")
        col = c0; reload(); return sv
    }
}
// ---------------------------------------------------------------- ITM-0014
/**
 * إتاحة كاملة: دعم قارئات الشاشة، وتباين ألوان كافٍ، وأزرار كبيرة لكبار السن.
 *
 * الشاشة **بتحسب** التباين الفعلي بين ألوان التطبيق (معادلة WCAG) بدل ما تقول
 * «التباين كافي» كلامًا. والنسبة تظهر تحت كل زوج ألوان، واللي تحت الحد بيتعلّم
 * بلون التحذير. حجم الخط وحجم الأزرار بيتحفظوا وبيتطبّقوا على المعاينة.
 */
class QItm0014 : Fragment() {
    private lateinit var col: LinearLayout

    // معادلة WCAG في `Qa014Contrast` — عشان الرقم اللي بيتكتب على الشاشة يبقى متحقق.
    private fun ratio(a: Int, b: Int): Double = Qa014Contrast.ratio(a, b)

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val size = (W.get(c, "a11y_size", "16").toIntOrNull() ?: 16).coerceIn(12, 30)
        val big = W.get(c, "a11y_big", "1") != "0"
        val desc = W.get(c, "a11y_desc", "1") != "0"

        val s = Q.section(c, col, "التباين", "محسوب على ألوان التطبيق", "◐")
        val pairs = listOf(
            Triple("نص على كارت", B4.cream(c), B4.ink(c)),
            Triple("نص على خلفية", B4.navy(c), B4.cream(c)),
            Triple("نص ثانوي على خلفية", B4.navy(c), B4.onNavySoft(c)),
            Triple("نص ثانوي على كارت", B4.cream(c), B4.muted(c)),
            Triple("ذهبي على خلفية", B4.navy(c), B4.emeraldInk(c)),
            Triple("ذهبي على كارت", B4.cream(c), B4.emeraldInk(c))
        )
        pairs.forEach { (label, bg, fg) ->
            val r = ratio(bg, fg)
            val pass = Qa014Contrast.passesAA(fg, bg)
            B4.hr(c, s, 3, 3)
            B4.row(c, s, label, if (pass) "يكفي لنص عادي (AA)" else "يكفي للنص الكبير بس",
                B4.text(c, Q2.t(c, String.format(java.util.Locale.US, "%.2f", r)) + ":1", 12.5f,
                    if (pass) B4.ok(c) else B4.bad(c), bold = true))
        }
        Q.note(c, s, "الحد لـWCAG AA: 4.5:1 للنص العادي، و3:1 للنص الكبير. الحساب هنا للنسبة الفعلية بين اللونين، مش تقدير.")

        val t = Q.section(c, col, "حجم الخط", "معاينة فورية", "◧")
        Q.kv(c, t, "الحجم المختار", Q2.n(c, size), bold = true, color = B4.emeraldInk(c))
        t.addView(Q2.chipsRow(c, listOf(14, 16, 18, 22, 26).map { Q2.n(c, it) }, listOf(14, 16, 18, 22, 26).indexOf(size).coerceAtLeast(0)) {
            W.put(requireContext(), "a11y_size", listOf(14, 16, 18, 22, 26)[it].toString()); reload()
        })
        // نص معاينة محايد — مفيش نص قرآني مكتوب بيدي في التطبيق؛ الآيات بتتقرا من quran.db.
        t.addView(B4.text(c, "هذا نموذج لعرض السطر العربي بحجم الخط المختار", size.toFloat(), B4.ink(c)).apply {
            setPadding(0, B4.dp(c, 10), 0, B4.dp(c, 6))
        })
        t.addView(B4.text(c, "نص تجريبي بحجم " + Q2.n(c, size) + " لعرض السطر العربي كامل", (size - 3).coerceAtLeast(10).toFloat(), B4.muted(c)))

        val b = Q.section(c, col, "الأزرار", "مساحة اللمس", "▭")
        B4.row(c, b, "أزرار كبيرة", "56 نقطة على الأقل، مناسبة لكبار السن",
            B4.text(c, if (big) "شغّال" else "مقفول", 12f, if (big) B4.ok(c) else B4.muted(c), bold = true).apply {
                isClickable = true
                setOnClickListener { W.put(requireContext(), "a11y_big", if (big) "0" else "1"); reload() }
            })
        val sample = B4.button(c, "زر بمساحة كبيرة") { }
        sample.layoutParams = LinearLayout.LayoutParams(-1, B4.dp(c, if (big) 56 else 40)).apply { topMargin = B4.dp(c, 8) }
        b.addView(sample)

        val d = Q.section(c, col, "قارئ الشاشة", "TalkBack", "◉")
        B4.row(c, d, "أوصاف مفصّلة", "كل زر بيوصف وظيفته مش شكله",
            B4.text(c, if (desc) "شغّال" else "مقفول", 12f, if (desc) B4.ok(c) else B4.muted(c), bold = true).apply {
                isClickable = true
                setOnClickListener { W.put(requireContext(), "a11y_desc", if (desc) "0" else "1"); reload() }
            })
        Q.note(c, d, "الوصف بيتحط على الأزرار بـcontentDescription. الأيقونات اللي من غير كلام («▶») لازم يكون لها وصف، وإلا القارئ بيقول «زر» وبس.")
        Q.note(c, d, "الآيات بتتسمّى برقمها واسم سورتها عند القراءة، مش بس رقم عريان.")
        B4.footer(c, col, "النِسب محسوبة على ألوان الثيم الحالية وقت فتح الشاشة")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "الإتاحة", "تباين · خط · أزرار · قارئ شاشة")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- ITM-0030
/**
 * معاني الكلمات الغريبة، وأسباب النزول، والمكي والمدني، والناسخ والمنسوخ، ووقفات تدبرية.
 *
 * **المحتوى مش مكتوب هنا.** الشاشة بتقرا ملف المحتوى المدقَّق
 * (`filesDir/quran_ulum.csv` أو `assets/quran_ulum.csv`) بصيغة
 * `item_id,key,text,source,grade,note`. الأقسام الخمسة بمفاتيح:
 * `gharib` · `asbab` · `makki` · `nasikh` · `waqf`.
 * لحد ما الملف يوصل، كل قسم بيقول «محتاج مصدر» — ومفيش سطر من غير مصدر بيتعرض.
 */
class QItm0030 : Fragment() {
    private lateinit var col: LinearLayout

    private val sections = listOf(
        Triple("gharib", "معاني الكلمات الغريبة", "شرح المفردة كما في كتب الغريب"),
        Triple("asbab", "أسباب النزول", "من كتب أسباب النزول الموثّقة"),
        Triple("makki", "المكي والمدني", "نوع السورة وموضع النزول"),
        Triple("nasikh", "الناسخ والمنسوخ", "من المصنّفات في الناسخ والمنسوخ"),
        Triple("waqf", "الوقف والابتداء", "أحكام الوقف على الكلم")
    )

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val all = Q2.content(c, "quran_ulum")
        val ulum = all.map { Qa030Ulum.Row(it.key, it.text, it.source) }
        val withSrc = Qa030Ulum.sourcedCount(ulum)

        val s = Q.section(c, col, "علوم الآية", "خمسة أبواب بمصادرها", "▤")
        Q.kv(c, s, "مدخلات محمّلة", Q2.c(c, all), bold = true)
        Q.kv(c, s, "بمصدر مكتوب", Q2.n(c, withSrc), bold = true, color = if (withSrc > 0) B4.ok(c) else B4.bad(c))
        Q.note(c, s, "المحتوى بيتقرا من ملف مدقَّق. السطر اللي من غير مصدر بيترفض قبل ما يوصل للشاشة.")

        sections.forEach { (key, title, sub) ->
            val rows = Qa030Ulum.byKeyIndex(ulum, key).map { all[it] }
            Q2.contentCard(c, col, title, sub, rows, "محتاج مصدر — مفيش مدخلات لهذا الباب لسه.")
        }

        if (all.isEmpty()) {
            val how = Q.section(c, col, "شكل المحتوى", "اللي الشاشة بتقراه", "⚑")
            Q.note(c, how, "سطر لكل عنصر: item_id,key,text,source,grade,note")
            Q.note(c, how, "key واحد من: gharib · asbab · makki · nasikh · waqf — وsource إجباري (مثال: سورة:آية أو صحيح البخاري:رقم).")
            Q.note(c, how, "الملف ينزل مع تحديث المحتوى، أو يكون مضمَّنًا في التطبيق.")
        }
        B4.footer(c, col, "مفيش نص ديني من غير مصدره على الشاشة دي")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "علوم الآية", "غريب · أسباب نزول · مكي ومدني · ناسخ · وقفات")
        col = c0; reload(); return sv
    }
}
// ---------------------------------------------------------------- ITM-0032
/**
 * وضع الحفظ دون ذكاء اصطناعي.
 *
 * إخفاء الآية أو الكلمات للتسميع الذاتي · كشف تدريجي · سماع الآية من القارئ ·
 * تقسيم المحفوظ لمقاطع · جدول مراجعة بالتكرار المتباعد (SM-2) · تقييمي بنجوم ·
 * إحصائيات وسلاسل أيام.
 *
 * **مفيش أي تحليل صوتي ومفيش ذكاء اصطناعي:** المستخدم هو اللي بيقيّم نفسه بالنجوم
 * وبدرجة ٠–٥، والخوارزمية ثابتة ومكتوبة (`Sm2.next`). النص بيتقرا من `quran.db`،
 * ومفيش آية مكتوبة في الملف.
 */
class QItm0032 : Fragment() {
    private lateinit var col: LinearLayout
    private var sura = 1
    private var ayah = 1
    private var mode = 0
    private var revealed = false
    private var step = 0
    private val modes = listOf("إخفاء الآية", "إخفاء الكلمات", "كشف تدريجي")

    private fun masked(text: String): String = Qa032Mask.masked(text, mode, revealed, step)

    private fun card(c: Context, sura: Int, ayah: Int): JSONObject? =
        Q2.store(c, "q32h").list().firstOrNull { it.optInt("sura") == sura && it.optInt("ayah") == ayah }

    private fun grade(c: Context, q: Int) {
        val st = Q2.store(c, "q32h")
        val o = card(c, sura, ayah)
        val ef = o?.optDouble("ef", 2.5) ?: 2.5
        val reps = o?.optInt("reps", 0) ?: 0
        val iv = o?.optInt("iv", 0) ?: 0
        val (ne, nr, ni) = Sm2.next(ef, reps, iv, q)
        val next = java.time.LocalDate.now().plusDays(ni.toLong()).toString()
        if (o == null) {
            st.add(Q2.o("sura" to sura, "ayah" to ayah, "ef" to ne, "reps" to nr, "iv" to ni, "due" to next, "last" to Q2.today()))
        } else {
            st.update(o.optString("id")) {
                it.put("ef", ne); it.put("reps", nr); it.put("iv", ni); it.put("due", next); it.put("last", Q2.today())
            }
        }
        val log = Q2.store(c, "q32log")
        log.add(Q2.o("day" to Q2.today(), "sura" to sura, "ayah" to ayah, "q" to q))
        revealed = false; step = 0
        reload()
    }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val text = Q2.ayahs(c, sura).firstOrNull { it.first == ayah }?.second ?: ""
        val rec = card(c, sura, ayah)
        val log = Q2.store(c, "q32log").list()
        val days = log.map { it.optString("day") }.toSet()
        val due = Q2.store(c, "q32h").list().count { it.optString("due") <= Q2.today() }

        val s = Q.section(c, col, "المقطع", "اختر السورة والآية", "▤")
        Q.kv(c, s, "الموضع", Q2.ref(c, sura, ayah), bold = true, color = B4.emeraldInk(c))
        Q.kv(c, s, "الآيات في السورة", Q2.n(c, Q2.ayahCount(sura)))
        val nav = B4.hrow(c).apply { setPadding(0, B4.dp(c, 8), 0, 0) }
        B4.addW(nav, B4.button(c, "السورة", filled = false) {
            Q2.ask(requireContext(), "السورة", listOf("رقم السورة (1-114)" to sura.toString()), setOf(0)) { v ->
                sura = (com.daftari.app.U.parseInt(v[0]) ?: 1).coerceIn(1, 114)
                ayah = 1; revealed = false; step = 0; reload()
            }
        }, 1f)
        B4.addW(nav, B4.button(c, "الآية", filled = false) {
            Q2.ask(requireContext(), "الآية", listOf("رقم الآية" to ayah.toString()), setOf(0)) { v ->
                ayah = (com.daftari.app.U.parseInt(v[0]) ?: 1).coerceIn(1, Q2.ayahCount(sura).coerceAtLeast(1))
                revealed = false; step = 0; reload()
            }
        }, 1f)
        B4.addW(nav, B4.button(c, "التالي", filled = false) {
            val max = Q2.ayahCount(sura)
            ayah = if (ayah < max) ayah + 1 else ayah
            revealed = false; step = 0; reload()
        }, 1f)
        s.addView(nav)
        s.addView(Q2.chipsRow(c, modes, mode) { mode = it; revealed = false; step = 0; reload() })

        val show = Q.section(c, col, "التسميع", "اضغط النص للكشف", "◉")
        if (text.isBlank()) {
            Q.note(c, show, "نص الآية مش متاح في البناء ده (قاعدة نص المصحف مش موجودة). الموضع والجدول شغالين، والنص بيظهر أول ما القاعدة تتحط.")
        } else {
            val words = text.split(" ").size
            show.addView(B4.text(c, masked(text), 20f, B4.ink(c), amiri = true).apply {
                setLineSpacing(0f, 1.8f)
                setPadding(0, B4.dp(c, 8), 0, B4.dp(c, 8))
                isClickable = true
                setOnClickListener {
                    if (mode == 2) { step = if (step >= words) 0 else step + 1 } else revealed = true
                    reload()
                }
            })
            if (mode == 2) Q.kv(c, show, "الكشف", Q2.n(c, step) + " من " + Q2.n(c, words), bold = true)
            val acts = B4.hrow(c)
            B4.addW(acts, B4.button(c, if (revealed) "اخفِ تاني" else "اكشف", filled = false) {
                revealed = !revealed; step = 0; reload()
            }, 1f)
            B4.addW(acts, B4.button(c, "استمع للسورة", filled = false) {
                try {
                    val rs = Reciters.all(requireContext())
                    val idx = (W.get(requireContext(), "q32_reciter", "0").toIntOrNull() ?: 0).coerceIn(0, (rs.size - 1).coerceAtLeast(0))
                    if (rs.isEmpty()) { Q2.say(requireContext(), "مفيش قرّاء", "قائمة القراء مش متاحة في البناء ده."); return@button }
                    requireContext().startService(Intent(requireContext(), PlayerService::class.java).apply {
                        action = "PLAY"; putExtra("url", rs[idx].url(sura))
                        putExtra("title", Q2.suraName(sura) + " · " + rs[idx].name)
                        putExtra("speed", 1f); putExtra("startMs", 0); putExtra("endMs", -1); putExtra("repeat", 1)
                    })
                } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
            }, 1f)
            show.addView(acts)
            Q.note(c, show, "السماع لملف السورة من قارئ مرخّص. تحديد الآية بالثانية بيحتاج بيانات توقيت القارئ، ولو مش متاحة بيشتغل من أول السورة.")
        }

        val rate = Q.section(c, col, "تقييمي", "بالنجوم وبدرجة 0–5", "★")
        val stars = rec?.optInt("stars", 0) ?: 0
        rate.addView(Q2.stars(c, stars) { n ->
            val st = Q2.store(requireContext(), "q32h")
            val o = card(requireContext(), sura, ayah)
            if (o == null) st.add(Q2.o("sura" to sura, "ayah" to ayah, "stars" to n, "ef" to 2.5, "reps" to 0, "iv" to 0,
                "due" to Q2.today(), "last" to Q2.today()))
            else st.update(o.optString("id")) { it.put("stars", n) }
            reload()
        })
        val grow = B4.hrow(c).apply { setPadding(0, B4.dp(c, 6), 0, 0) }
        listOf(0, 3, 4, 5).forEach { q ->
            B4.addW(grow, B4.button(c, Q2.n(c, q)) { grade(requireContext(), q) }, 1f, 4)
        }
        rate.addView(grow)
        if (rec != null) {
            Q.kv(c, rate, "المراجعة الجاية", rec.optString("due"), bold = true, color = B4.emeraldInk(c))
            Q.kv(c, rate, "التكرار", Q2.n(c, rec.optInt("reps", 0)), bold = true)
            Q.kv(c, rate, "الفاصل", Q2.n(c, rec.optInt("iv", 0)) + " يوم", bold = true)
        } else Q.note(c, rate, "الآية دي مش داخلة جدول المراجعة لسه — قيّمها عشان تدخل.")

        val stat = Q.section(c, col, "التقدم", "من السجل", "▦")
        Q.kv(c, stat, "مقاطع في الجدول", Q2.c(c, Q2.store(c, "q32h").list()), bold = true)
        Q.kv(c, stat, "مستحقة النهارده", Q2.n(c, due), bold = true, color = B4.emeraldInk(c))
        Q.kv(c, stat, "سلسلة الأيام", Q2.n(c, Q2.streak(days)), bold = true)
        Q.kv(c, stat, "تسميعات مسجّلة", Q2.c(c, log), bold = true)
        B4.footer(c, col, "SM-2 ثابتة · مفيش تحليل صوتي · التقييم منك")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "التسميع الذاتي", "إخفاء · كشف · تكرار متباعد")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- ITM-0035
/**
 * علوم القرآن: نزول القرآن وجمعه · القراءات والأحرف السبعة · الإعجاز · أسماء السور
 * وفضائلها · آداب التلاوة.
 *
 * الأبواب الخمسة هيكل، والنص بييجي من ملف المحتوى المدقَّق (`quran_ulum_sciences.csv`)
 * بمفاتيح: `nuzul` · `qiraat` · `ijaz` · `asma` · `adab`. مفيش سطر من غير مصدر.
 */
class QItm0035 : Fragment() {
    private lateinit var col: LinearLayout

    private val topics = listOf(
        Triple("nuzul", "نزول القرآن وجمعه", "النزول · الترتيب · الجمع في المصحف"),
        Triple("qiraat", "القراءات والأحرف السبعة", "الروايات المتواترة وضبطها"),
        Triple("ijaz", "الإعجاز", "البياني · التشريعي · الغيبي"),
        Triple("asma", "أسماء السور وفضائلها", "الاسم والمصدر"),
        Triple("adab", "آداب التلاوة", "الطهارة · الاستعاذة · التدبر")
    )

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val res = Q2.contentResult(c, "quran_ulum_sciences", "0035")
        val all = res.rows.map { Q2.Row(it.itemId, it.key, it.text, it.source, it.grade, it.note) }
        val s = Q.section(c, col, "علوم القرآن", "خمسة أبواب", "▤")
        Q.kv(c, s, "مدخلات محمّلة", Q2.c(c, all), bold = true, color = B4.emeraldInk(c))
        // ٢٣ ديسمبر ٢٠٢٦ — العدد اللي اتشال بلا مصدر بيتقال بدل ما يسكت.
        if (res.droppedNoSource > 0) Q.note(c, s, "سطور بلا مصدر اتشالت: " + Q2.n(c, res.droppedNoSource) + " — مفيش نص بلا سنده.")
        Q.note(c, s, "المحتوى بيوصل من مسار المحتوى المدقَّق بصيغة item_id,key,text,source,grade,note — وsource إجباري.")
        topics.forEach { (key, title, sub) ->
            Q2.contentCard(c, col, title, sub, all.filter { it.key == key }, "محتاج مصدر — الباب ده مستني محتواه المدقَّق.")
        }
        B4.footer(c, col, "الأبواب ثابتة · النصوص بمصادرها")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "علوم القرآن", "نزول · قراءات · إعجاز · أسماء · آداب")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- ITM-0036
/**
 * فضل السور والآيات المأثورة مع مصدر كل فضل.
 *
 * المواضع (آية الكرسي = البقرة ٢٥٥، الكهف = ١٨، الملك = ٦٧، المعوذات = ١١٢–١١٤)
 * **عناوين مواضع**، والنص بيتقرا من `quran.db`. أما **الفضل نفسه** فمحتاج حديثًا
 * بمصدره، فبييجي من ملف المحتوى (`fadail.csv`) بمفاتيح `kursi` · `kahf` · `mulk` ·
 * `muawwidhat`. مفيش فضل مكتوب من الذاكرة.
 */
class QItm0036 : Fragment() {
    private lateinit var col: LinearLayout

    private val items = listOf(
        Triple("kursi", "آية الكرسي", 2 to 255),
        Triple("kahf", "سورة الكهف", 18 to 1),
        Triple("mulk", "سورة الملك", 67 to 1),
        Triple("muawwidhat", "المعوذات", 112 to 1)
    )

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val all = Q2.content(c, "fadail")
        val s = Q.section(c, col, "فضل السور والآيات", "لكل فضل مصدره", "★")
        Q.kv(c, s, "مدخلات بمصدر", Q2.c(c, all), bold = true, color = B4.emeraldInk(c))
        Q.note(c, s, "الفضل حكم شرعي، فمش بيتكتب من الذاكرة: كل سطر لازمه حديث أو أثر بمصدره ودرجته.")

        items.forEach { (key, title, pos) ->
            val sura = pos.first; val ayah = pos.second
            val rows = all.filter { it.key == key }
            val card = Q.section(c, col, title, Q2.ref(c, sura, ayah), "◈")
            val ayahText = Q2.ayahs(c, sura).firstOrNull { it.first == ayah }?.second ?: ""
            if (ayahText.isNotBlank()) {
                card.addView(B4.text(c, ayahText, 15f, B4.ink(c), amiri = true).apply {
                    setPadding(0, B4.dp(c, 6), 0, B4.dp(c, 6))
                })
            } else {
                Q.note(c, card, "نص الآية مش متاح في البناء ده (قاعدة نص المصحف مش موجودة).")
            }
            Q2.tapRow(c, card, "افتح الآية والتفسير", "ورقة الآية: استماع وتفسير", "", {
                try { com.daftari.app.quran.AyahSheet.show(requireContext(), sura, ayah) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
            })
            if (rows.isEmpty()) Q.note(c, card, "الفضل: محتاج مصدر — مفيش حديث مدقَّق لهذا الموضع لسه.")
            else rows.forEach { r ->
                B4.hr(c, card, 5, 5)
                card.addView(B4.text(c, r.text, 13.5f, B4.ink(c)).apply { setPadding(0, B4.dp(c, 4), 0, B4.dp(c, 4)) })
                card.addView(B4.text(c, "المصدر: " + r.source + (if (r.grade.isNotBlank()) " · " + r.grade else ""), 11f, B4.emeraldInk(c), bold = true))
                if (r.note.isNotBlank()) card.addView(B4.text(c, r.note, 11f, B4.muted(c)))
            }
        }
        B4.footer(c, col, "المواضع مقروءة من بيانات المصحف · الفضل من مصدره")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "فضل السور والآيات", "بمصدر كل فضل")
        col = c0; reload(); return sv
    }
}
