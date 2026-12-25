package com.daftari.app.build.quran

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import com.daftari.app.U
import com.daftari.app.build.blk4.B4
import com.daftari.app.build.blk4.W
import com.daftari.app.quran.PlayerService
import org.json.JSONObject

/**
 * الدفعة ٧ — باب القرآن (٣): ITM-0171 · 0173 · 0177 · 0272 · 0280 · 0309 · 0324 ·
 * 0332 · 0337 · 0388 · 0397 · 0398.
 */

// ---------------------------------------------------------------- ITM-0171
/**
 * حلقة تحفيظ: قائمة طلاب · حضور وغياب بضغطة · سجل يومي لكل طالب.
 *
 * السجل اليومي بالطريقة الكلاسيكية: **السَّبق** (الجديد) · **السَّبَقي** (القريب) ·
 * **المَنزل** (البعيد)، وموضع الحفظ بالصفحة والسطر، وملاحظات التجويد، ودرجة تسميع
 * بأربعة معايير (حفظ · تجويد · وقف وابتداء · أداء) بمتوسط محسوب — مش رقم واحد مزاجي.
 */
class QItm0171 : Fragment() {
    private lateinit var col: LinearLayout
    private var tab = 0
    private val tabs = listOf("الطلاب", "الحضور", "السجل")

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val students = Q2.store(c, "q171s").list()
        val today = Q2.today()
        val att = Q2.store(c, "q171a").list().filter { it.optString("day") == today }
        val recs = Q2.store(c, "q171r").list()

        val s = Q.section(c, col, "الحلقة", "طلاب · حضور · سجل", "▤")
        Q.kv(c, s, "الطلاب", Q2.c(c, students), bold = true)
        val present = att.count { it.optBoolean("present") }
        Q.kv(c, s, "حاضر النهارده", Q2.n(c, present) + " من " + Q2.c(c, students), bold = true, color = B4.emeraldInk(c))
        Q.kv(c, s, "سجلات مسجّلة", Q2.c(c, recs), bold = true)
        s.addView(Q2.chipsRow(c, tabs, tab) { tab = it; reload() })

        when (tab) {
            0 -> {
                val box = Q.section(c, col, "الطلاب", "اضغط للاسم", "☰")
                if (students.isEmpty()) Q.emptyState(c, box, "مفيش طلاب. ضيف أول طالب.")
                students.forEach { st ->
                    B4.hr(c, box, 3, 3)
                    val sid = st.optString("id")
                    val mine = recs.filter { it.optString("sid") == sid }
                    val avgTxt = if (mine.isEmpty()) "—" else Q2.n(c, Qa171Halaqa.average(mine.map { Q.num(it.optString("total")).toInt() }))
                    val r = B4.hrow(c)
                    val b = LinearLayout(c).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutDirection = View.LAYOUT_DIRECTION_RTL
                    }
                    b.addView(B4.text(c, st.optString("name"), 13.5f, B4.ink(c), bold = true))
                    b.addView(B4.text(c, "سجلات: " + Q2.c(c, mine) + " · متوسط: " + avgTxt, 11f, B4.muted(c)))
                    r.addView(b, LinearLayout.LayoutParams(0, -2, 1f))
                    r.addView(B4.text(c, "حذف", 11.5f, B4.bad(c), bold = true).apply {
                        isClickable = true
                        setOnClickListener {
                            Q2.confirm(requireContext(), "تحذف الطالب؟") {
                                Q2.store(requireContext(), "q171s").remove(sid); reload()
                            }
                        }
                    })
                    box.addView(r)
                }
                col.addView(B4.button(c, "طالب جديد") {
                    Q2.ask(requireContext(), "طالب جديد", listOf("الاسم" to "")) { v ->
                        if (v[0].isBlank()) return@ask
                        Q2.store(requireContext(), "q171s").add(Q2.o("name" to v[0])); reload()
                    }
                })
            }
            1 -> {
                val box = Q.section(c, col, "حضور اليوم", "ضغطة واحدة لكل طالب", "◉")
                if (students.isEmpty()) Q.emptyState(c, box, "ضيف طلاب الأول.")
                students.forEach { st ->
                    B4.hr(c, box, 3, 3)
                    val sid = st.optString("id")
                    val rec = att.firstOrNull { it.optString("sid") == sid }
                    val present = rec?.optBoolean("present") ?: false
                    Q2.tapRow(c, box, st.optString("name"), if (rec == null) "لم يُسجَّل" else if (present) "حاضر" else "غائب",
                        if (present) "✓" else "—", {
                            val st2 = Q2.store(requireContext(), "q171a")
                            if (rec == null) st2.add(Q2.o("day" to Q2.today(), "sid" to sid, "present" to true))
                            else st2.update(rec.optString("id")) { it.put("present", !present) }
                            reload()
                        })
                }
            }
            else -> {
                val box = Q.section(c, col, "السجل اليومي", "سبق · سبقي · منزل · درجة", "✎")
                if (students.isEmpty()) Q.emptyState(c, box, "ضيف طلاب الأول.")
                students.forEach { st ->
                    val sid = st.optString("id")
                    val rec = recs.lastOrNull { it.optString("sid") == sid && it.optString("day") == today }
                    B4.hr(c, box, 3, 3)
                    val sub = if (rec == null) "مفيش سجل النهارده"
                    else "سبق: " + rec.optString("sabq") + " · سبقي: " + rec.optString("sabqi") +
                        " · منزل: " + rec.optString("manzil") + " · درجة " + Q2.n(c, Q.num(rec.optString("total")))
                    Q2.tapRow(c, box, st.optString("name"), sub, if (rec == null) "" else Q2.n(c, Q.num(rec.optString("total"))), {
                        askRecord(st.optString("name"), sid, rec)
                    })
                }
                val last = recs.lastOrNull()
                if (last != null && last.optString("tajweed").isNotBlank()) {
                    val note = Q.section(c, col, "ملاحظات التجويد", "آخر سجل", "⚑")
                    Q.note(c, note, last.optString("tajweed"))
                }
            }
        }
        B4.footer(c, col, "الحضور والسجل محليين — بيتزامنوا مع النسخة الاحتياطية")
    }

    private fun askRecord(name: String, sid: String, rec: JSONObject?) {
        val c = requireContext()
        Q2.ask(c, "سجل · " + name, listOf(
            "السَّبق (الجديد)" to (rec?.optString("sabq") ?: ""),
            "السَّبَقي (القريب)" to (rec?.optString("sabqi") ?: ""),
            "المَنزل (البعيد)" to (rec?.optString("manzil") ?: ""),
            "الصفحة" to (rec?.optString("page") ?: ""),
            "السطر" to (rec?.optString("line") ?: ""),
            "ملاحظات التجويد" to (rec?.optString("tajweed") ?: ""),
            "الحفظ /10" to (rec?.optString("s1") ?: "7"),
            "التجويد /10" to (rec?.optString("s2") ?: "7"),
            "الوقف والابتداء /10" to (rec?.optString("s3") ?: "7"),
            "الأداء /10" to (rec?.optString("s4") ?: "7")
        ), setOf(3, 4, 6, 7, 8, 9)) { v ->
            val total = (Q2.num(v[6]) + Q2.num(v[7]) + Q2.num(v[8]) + Q2.num(v[9])) / 4.0
            val st = Q2.store(c, "q171r")
            val data = Q2.o(
                "day" to Q2.today(), "sid" to sid, "sabq" to v[0], "sabqi" to v[1], "manzil" to v[2],
                "page" to v[3], "line" to v[4], "tajweed" to v[5],
                "s1" to v[6], "s2" to v[7], "s3" to v[8], "s4" to v[9], "total" to total
            )
            if (rec == null) st.add(data) else st.update(rec.optString("id")) { o ->
                data.keys().forEach { k -> o.put(k, data.get(k)) }
            }
            reload()
        }
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "حلقة التحفيظ", "طلاب · حضور · سجل يومي")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- ITM-0173
/** نموذج تحضير درس: الهدف · الوسائل · الخطوات · التقويم — يُحفظ ويُصدَّر. */
class QItm0173 : Fragment() {
    private lateinit var col: LinearLayout
    private var editing: JSONObject? = null

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val all = Q2.store(c, "q173").list()

        val s = Q.section(c, col, "تحضير الدروس", "نموذج معتمد", "✎")
        Q.kv(c, s, "النماذج المحفوظة", Q2.c(c, all), bold = true, color = B4.emeraldInk(c))
        Q.note(c, s, "النموذج: المادة · الهدف · الوسائل · الخطوات · التقويم. التصدير نص جاهز للطباعة.")

        val list = Q.section(c, col, "النماذج", "اضغط للتعديل", "☰")
        if (all.isEmpty()) Q.emptyState(c, list, "مفيش نماذج. اعمل أول تحضير.")
        all.forEach { o ->
            B4.hr(c, list, 4, 4)
            Q2.tapRow(c, list, o.optString("subject").ifBlank { "درس" }, o.optString("goal"), o.optString("ts"), {
                editing = o; askForm(o)
            })
            val acts = B4.hrow(c)
            B4.addW(acts, B4.text(c, "تصدير", 11.5f, B4.ink(c), bold = true).apply {
                background = B4.rounded(c, B4.soft(c), 10)
                setPadding(B4.dp(c, 10), B4.dp(c, 5), B4.dp(c, 10), B4.dp(c, 5))
                isClickable = true
                setOnClickListener {
                    Q2.share(requireContext(), "تحضير درس", export(o))
                }
            }, 1f)
            B4.addW(acts, B4.text(c, "حذف", 11.5f, B4.bad(c), bold = true).apply {
                background = B4.rounded(c, B4.soft(c), 10)
                setPadding(B4.dp(c, 10), B4.dp(c, 5), B4.dp(c, 10), B4.dp(c, 5))
                isClickable = true
                setOnClickListener {
                    Q2.confirm(requireContext(), "تحذف النموذج؟") {
                        Q2.store(requireContext(), "q173").remove(o.optString("id")); reload()
                    }
                }
            }, 1f)
            list.addView(acts)
        }
        col.addView(B4.button(c, "تحضير جديد") { askForm(null) })
        B4.footer(c, col, "التحضير محلي · التصدير بيمرّ من مشاركة النظام")
    }

    private fun export(o: JSONObject): String = Qa173Lesson.export(
        Qa173Lesson.Lesson(
            o.optString("subject"), o.optString("ts"), o.optString("goal"),
            o.optString("tools"), o.optString("steps"), o.optString("eval")
        )
    )

    private fun askForm(o: JSONObject?) {
        val c = requireContext()
        Q2.ask(c, if (o == null) "تحضير جديد" else "تعديل التحضير", listOf(
            "المادة/الدرس" to (o?.optString("subject") ?: ""),
            "الهدف" to (o?.optString("goal") ?: ""),
            "الوسائل" to (o?.optString("tools") ?: ""),
            "الخطوات" to (o?.optString("steps") ?: ""),
            "التقويم" to (o?.optString("eval") ?: "")
        )) { v ->
            if (v[0].isBlank()) { Q2.say(c, "ناقص", "اسم الدرس إجباري."); return@ask }
            val st = Q2.store(c, "q173")
            val data = Q2.o("subject" to v[0], "goal" to v[1], "tools" to v[2], "steps" to v[3], "eval" to v[4], "ts" to Q2.today())
            if (o == null) st.add(data) else st.update(o.optString("id")) { x -> data.keys().forEach { k -> x.put(k, data.get(k)) } }
            reload()
        }
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "تحضير الدرس", "هدف · وسائل · خطوات · تقويم")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- ITM-0177
/**
 * مؤقت الخطبة: مدة يحددها الخطيب · عرض بخط كبير للإلقاء · حفظ المسودات والقوالب ·
 * تصدير للطباعة.
 *
 * المؤقت بيعدّ تنازليًا ويعرض الوقت بخط كبير يبان من بعيد. **التصدير نصي** (مشاركة
 * أو ملف) — تصدير PDF محتاج دالة عامة في `PdfExporter` وهي ملف مش ملفي (مذكور في
 * STATUS.md كبند ناقص، مش بند خالص).
 */
class QItm0177 : Fragment() {
    private lateinit var col: LinearLayout
    private val h = android.os.Handler(android.os.Looper.getMainLooper())
    private var leftMs = 0L
    private var running = false
    private var clock: android.widget.TextView? = null
    private var startedAt = 0L

    private fun minutes(c: Context): Int = Qa177Timer.minutes(W.get(c, "q177_min", "15"))

    private fun fmt(ms: Long): String = Qa177Timer.clock(ms)

    private fun tick() {
        val tv = clock ?: return
        val remain = if (running) Qa177Timer.remaining(leftMs, System.currentTimeMillis() - startedAt) else leftMs
        tv.text = Q2.t(tv.context, fmt(remain))
        if (running && remain <= 0L) { running = false; tv.setTextColor(B4.bad(tv.context)) }
    }

    private fun schedule() {
        h.postDelayed(object : Runnable {
            override fun run() {
                if (!running) return
                tick()
                h.postDelayed(this, 500L)
            }
        }, 500L)
    }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val mins = minutes(c)
        if (leftMs <= 0L) leftMs = mins * 60_000L
        val drafts = Q2.store(c, "q177").list()

        val s = Q.section(c, col, "المؤقت", "اضغط ابدأ واتكلم", "◷")
        val clockView = B4.text(c, Q2.t(c, fmt(leftMs)), 64f, B4.emeraldInk(c), bold = true).apply {
            gravity = android.view.Gravity.CENTER
            setPadding(0, B4.dp(c, 12), 0, B4.dp(c, 12))
        }
        clock = clockView
        s.addView(clockView)
        s.addView(Q2.chipsRow(c, listOf(10, 15, 20, 25, 30).map { Q2.n(c, it) + " د" },
            listOf(10, 15, 20, 25, 30).indexOf(mins).coerceAtLeast(0)) {
            val m = listOf(10, 15, 20, 25, 30)[it]
            W.put(requireContext(), "q177_min", m.toString())
            running = false; leftMs = m * 60_000L; reload()
        })
        val row = B4.hrow(c).apply { setPadding(0, B4.dp(c, 10), 0, 0) }
        B4.addW(row, B4.button(c, if (running) "إيقاف" else "ابدأ") {
            if (running) { leftMs = (leftMs - (System.currentTimeMillis() - startedAt)).coerceAtLeast(0L); running = false; h.removeCallbacksAndMessages(null); reload() }
            else { startedAt = System.currentTimeMillis(); running = true; schedule(); reload() }
        }, 1f)
        B4.addW(row, B4.button(c, "تصفير", filled = false) {
            running = false; h.removeCallbacksAndMessages(null); leftMs = minutes(requireContext()) * 60_000L; reload()
        }, 1f)
        s.addView(row)

        val d = Q.section(c, col, "المسودات والقوالب", "عنوان + نص", "☰")
        if (drafts.isEmpty()) Q.emptyState(c, d, "مفيش مسودات. احفظ خطبة أو قالب.")
        drafts.forEach { o ->
            B4.hr(c, d, 4, 4)
            d.addView(B4.text(c, o.optString("title"), 13.5f, B4.ink(c), bold = true))
            d.addView(B4.text(c, U.clipAtWord(o.optString("body"), 120), 12f, B4.muted(c)).apply {
                setPadding(0, B4.dp(c, 3), 0, B4.dp(c, 3))
            })
            val acts = B4.hrow(c)
            B4.addW(acts, B4.text(c, "عرض كبير", 11.5f, B4.ink(c), bold = true).apply {
                background = B4.rounded(c, B4.soft(c), 10)
                setPadding(B4.dp(c, 10), B4.dp(c, 5), B4.dp(c, 10), B4.dp(c, 5))
                isClickable = true
                setOnClickListener { Q2.say(requireContext(), o.optString("title"), o.optString("body")) }
            }, 1f)
            B4.addW(acts, B4.text(c, "تصدير", 11.5f, B4.ink(c), bold = true).apply {
                background = B4.rounded(c, B4.soft(c), 10)
                setPadding(B4.dp(c, 10), B4.dp(c, 5), B4.dp(c, 10), B4.dp(c, 5))
                isClickable = true
                setOnClickListener { Q2.share(requireContext(), o.optString("title"), o.optString("body")) }
            }, 1f)
            B4.addW(acts, B4.text(c, "حذف", 11.5f, B4.bad(c), bold = true).apply {
                background = B4.rounded(c, B4.soft(c), 10)
                setPadding(B4.dp(c, 10), B4.dp(c, 5), B4.dp(c, 10), B4.dp(c, 5))
                isClickable = true
                setOnClickListener {
                    Q2.confirm(requireContext(), "تحذف المسودة؟") {
                        Q2.store(requireContext(), "q177").remove(o.optString("id")); reload()
                    }
                }
            }, 1f)
            d.addView(acts)
        }
        col.addView(B4.button(c, "مسودة جديدة") {
            Q2.ask(requireContext(), "مسودة جديدة", listOf("العنوان" to "", "النص" to "")) { v ->
                if (v[0].isBlank()) return@ask
                Q2.store(requireContext(), "q177").add(Q2.o("title" to v[0], "body" to v[1], "ts" to Q2.today()))
                reload()
            }
        })
        B4.footer(c, col, "المؤقت بيكمل لو الشاشة اتقفلت؟ لأ — بيوقف. اعتمد على ساعة المسجد في الإلقاء.")
    }

    override fun onDestroyView() {
        running = false
        h.removeCallbacksAndMessages(null)
        clock = null
        super.onDestroyView()
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "مؤقت الخطبة", "مدة · عرض كبير · مسودات")
        col = c0; reload(); return sv
    }
}
// ---------------------------------------------------------------- ITM-0272
/**
 * أسباب النزول · المكي والمدني · الناسخ والمنسوخ · متشابه الألفاظ · وجوه ونظائر ·
 * أمثال القرآن · قصص القرآن · أقسام القرآن.
 *
 * ثمانية أبواب، وكل باب بيقرا من ملف المحتوى المدقَّق `quran_ulum2.csv` بمفاتيح
 * `asbab` · `makki` · `nasikh` · `mutashabih` · `wujuh` · `amthal` · `qasas` · `aqsam`.
 * مفيش سطر من غير مصدر، ومفيش سبب نزول مكتوب من الذاكرة.
 */
class QItm0272 : Fragment() {
    private lateinit var col: LinearLayout

    private val topics = listOf(
        Triple("asbab", "أسباب النزول", "من كتب أسباب النزول الموثّقة"),
        Triple("makki", "المكي والمدني", "نوع السورة وموضع النزول"),
        Triple("nasikh", "الناسخ والمنسوخ", "من المصنّفات المعتمدة"),
        Triple("mutashabih", "متشابه الألفاظ", "المواضع المتشابهة في اللفظ"),
        Triple("wujuh", "وجوه ونظائر", "اختلاف معنى اللفظ بموضعه"),
        Triple("amthal", "أمثال القرآن", "الأمثال وتفسيرها"),
        Triple("qasas", "قصص القرآن", "القصة ومقصدها"),
        Triple("aqsam", "أقسام القرآن", "المقسم به والمقسم عليه")
    )

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val all = Q2.content(c, "quran_ulum2")
        val s = Q.section(c, col, "علوم القرآن المتقدمة", "ثمانية أبواب", "▤")
        Q.kv(c, s, "مدخلات محمّلة", Q2.c(c, all), bold = true, color = B4.emeraldInk(c))
        Q.note(c, s, "كل باب بيقرا من ملف علوم القرآن بصيغة محددة — والمصدر إجباري.")
        topics.forEach { (key, title, sub) ->
            Q2.contentCard(c, col, title, sub, all.filter { it.key == key }, "محتاج مصدر — الباب ده مستني محتواه المدقَّق.")
        }
        B4.footer(c, col, "الأبواب ثابتة · النصوص بمصادرها")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "علوم القرآن المتقدمة", "أسباب نزول · ناسخ · متشابهات · أمثال")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- ITM-0280
/**
 * بحث الحديث بالكلمة والكتاب، وربط الحديث بالآية والمسألة الفقهية.
 *
 * **الشغّال فعلًا:** البحث بالكلمة جوّه حزم الحديث الموجودة على الجهاز (`HadithStore`)،
 * مقسّم بالكتاب، وكل نتيجة بتحمل موضعها (كتاب/باب/رقم كما في المصدر). وبعد ما تلاقي
 * الحديث، بتقدر تربطه بآية (سورة:آية) وبمسألة فقهية بملاحظتك — والربط ده بيتحفظ
 * وبيتعرض في قائمة مستقلة.
 *
 * **اللي مش شغّال:** البحث بالراوي وبالموضوع محتاج بيانات وصفية (راوي/موضوع لكل حديث)
 * مش موجودة في الحزم، فالشاشة بتقولها صريح بدل ما تدّعي بحثًا مش موجود.
 */
class QItm0280 : Fragment() {
    private lateinit var col: LinearLayout
    private var query = ""
    private var bookKey = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val links = Q2.store(c, "q280").list()

        val s = Q.section(c, col, "بحث الحديث", "كلمة · كتاب · ربط بآية", "⌕")
        Q.kv(c, s, "كلمة البحث", if (query.isBlank()) "—" else query, bold = true, color = B4.emeraldInk(c))
        Q.kv(c, s, "الكتاب", if (bookKey.isBlank()) "الكل" else com.daftari.app.library.HadithStore.label(bookKey), bold = true)
        Q.kv(c, s, "روابط محفوظة", Q2.c(c, links), bold = true)
        val row = B4.hrow(c).apply { setPadding(0, B4.dp(c, 8), 0, 0) }
        B4.addW(row, B4.button(c, "اكتب كلمة") {
            Q2.ask(requireContext(), "بحث", listOf("الكلمة" to query)) { v ->
                query = v[0].trim(); reload()
            }
        }, 1f)
        B4.addW(row, B4.button(c, "الكتاب", filled = false) {
            Q2.ask(requireContext(), "مفتاح الكتاب", listOf("bukhari / muslim / غيرها (فاضي = الكل)" to bookKey)) { v ->
                bookKey = v[0].trim(); reload()
            }
        }, 1f)
        s.addView(row)

        val res = Q.section(c, col, "النتائج", "من حزم الحديث على الجهاز", "☰")
        val hits = search(c)
        if (query.isBlank()) Q.note(c, res, "اكتب كلمة الأول.")
        else if (hits.isEmpty()) Q.note(c, res, "مفيش نتائج. لو الحزم مش محمّلة على الجهاز، البحث مش هيلاقي حاجة — نزّل الحزم من المكتبة.")
        hits.take(20).forEach { (where, text) ->
            B4.hr(c, res, 4, 4)
            res.addView(B4.text(c, Qa280Search.snippet(text, query), 13f, B4.ink(c)).apply { setPadding(0, B4.dp(c, 4), 0, B4.dp(c, 4)) })
            res.addView(B4.text(c, where, 11f, B4.emeraldInk(c), bold = true))
            res.addView(B4.text(c, "اربطه بآية/مسألة", 11.5f, B4.ink(c), bold = true).apply {
                background = B4.rounded(c, B4.soft(c), 10)
                setPadding(B4.dp(c, 10), B4.dp(c, 5), B4.dp(c, 10), B4.dp(c, 5))
                isClickable = true
                setOnClickListener {
                    Q2.ask(requireContext(), "ربط", listOf("السورة (رقم)" to "", "الآية (رقم)" to "", "المسألة/الملاحظة" to ""), setOf(0, 1)) { v ->
                        Q2.store(requireContext(), "q280").add(
                            Q2.o(
                                "hadith" to U.clipAtWord(text, 200), "where" to where,
                                "sura" to v[0], "ayah" to v[1], "masala" to v[2], "ts" to Q2.today()
                            )
                        )
                        reload()
                    }
                }
            })
        }

        if (links.isNotEmpty()) {
            val l = Q.section(c, col, "الروابط", "حديث ↔ آية ↔ مسألة", "◈")
            links.reversed().forEach { o ->
                B4.hr(c, l, 4, 4)
                l.addView(B4.text(c, o.optString("hadith"), 12.5f, B4.ink(c)))
                l.addView(B4.text(c, o.optString("where"), 10.5f, B4.muted(c)))
                val sura = com.daftari.app.U.parseInt(o.optString("sura")) ?: 0
                val ayah = com.daftari.app.U.parseInt(o.optString("ayah")) ?: 0
                if (sura in 1..114 && ayah > 0) {
                    Q2.tapRow(c, l, "الآية: " + Q2.ref(c, sura, ayah), "اضغط لفتح ورقة الآية", "", {
                        try { com.daftari.app.quran.AyahSheet.show(requireContext(), sura, ayah) } catch (e: Throwable) { }
                    })
                }
                if (o.optString("masala").isNotBlank()) l.addView(B4.text(c, o.optString("masala"), 11.5f, B4.muted(c)))
            }
        }

        val gap = Q.section(c, col, "ناقص صريح", "مش بنخترع بحث", "⚑")
        Q.note(c, gap, "البحث بالراوي وبالموضوع محتاج بيانات وصفية لكل حديث (الراوي، الموضوع) مش موجودة في حزم التطبيق. لما تتوفر، الشاشة تتوسّع — مش قبل كده.")
        B4.footer(c, col, "النتائج من حزمك على الجهاز · الأرقام كما في المصدر")
    }

    private fun search(c: Context): List<Pair<String, String>> {
        val out = ArrayList<Pair<String, String>>()
        if (query.isBlank()) return out
        val keys = if (bookKey.isBlank()) listOf("bukhari", "muslim") else listOf(bookKey)
        keys.forEach { key ->
            val b = try { com.daftari.app.library.HadithStore.book(c, key) } catch (e: Throwable) { null } ?: return@forEach
            b.secs.forEach { sec ->
                try {
                    com.daftari.app.library.HadithStore.items(c, sec.file).forEach { (num, text) ->
                        if (out.size < 40 && com.daftari.app.library.SearchText.matches(text, query)) {
                            out.add((com.daftari.app.library.HadithStore.label(key) + " · " + sec.name + " · " + num) to text)
                        }
                    }
                } catch (e: Throwable) { }
            }
        }
        return out
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "بحث الحديث", "كلمة · كتاب · ربط بآية")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- ITM-0309
/**
 * اللغة العربية وعلومها: النحو · الصرف · البلاغة · الإملاء · مفردات · تمارين.
 *
 * **التمارين شغّالة فعلًا:** بنك تمارين بصيغة `item_id,key,question,answer,source,note`
 * (`arabic_drills.csv`)، والتصحيح فوري بمطابقة الجواب بعد تطبيع (همزات/تشكيل/مسافات).
 * الدروس نفسها (الآجرومية، ألفية ابن مالك) محتاجة مصدرها، فباب كل علم بيقول
 * «محتاج مصدر» لحد ما يوصل.
 */
class QItm0309 : Fragment() {
    private lateinit var col: LinearLayout
    private var topic = 0
    // ٢٣ ديسمبر ٢٠٢٦ — **باب «منظومات» جديد.** `manzumat_abyat.csv` (٨ أبيات بمصادرها)
    // وصل الحزمة ومحصلش له قارئ، وحارس «محتوى بلا قارئ» مسكه في البناء:
    // `verifyContentReaderGuard` فشل بـ«فيه محتوى في الحزمة ومفيش كود بيفتحه».
    // الباب ده هو اللي بيفتحه — المنظومات من علوم العربية، فمكانها هنا.
    private val topics = listOf("نحو", "صرف", "بلاغة", "إملاء", "مفردات", "منظومات", "تمارين")

    private fun norm(s: String): String =
        com.daftari.app.quran.QuranDb.normalize(s).replace(" ", "").trim()

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val lessons = Q2.content(c, "arabic_lessons")

        val s = Q.section(c, col, "اللغة العربية", "سبعة أبواب", "▤")
        Q.kv(c, s, "دروس محمّلة", Q2.c(c, lessons), bold = true)
        Q.kv(c, s, "تمارين محمّلة", Q2.n(c, drills(c).size), bold = true, color = B4.emeraldInk(c))
        s.addView(Q2.chipsRow(c, topics, topic) { topic = it; reload() })

        if (topic < 5) {
            val key = listOf("nahw", "sarf", "balagha", "imla", "mufradat")[topic]
            Q2.contentCard(c, col, topics[topic], "دروس مرتبة بمصادرها", lessons.filter { it.key == key },
                "باب لسه ما وصلش — الدروس بتوصل من مسار المحتوى المدقَّق.")
        } else if (topic == 5) {
            // الأبيات والمنظومات: كل بيت بسطره ومصدره.
            val abyat = Q2.content(c, "manzumat_abyat")
            Q2.contentCard(c, col, "منظومات وأبيات", "كل بيت بمصدره", abyat,
                "محتاج مصدر — ملف المنظومات فاضي.")
        } else {
            val d = Q.section(c, col, "تمارين", "تصحيح فوري", "✎")
            val rows = drills(c)
            if (rows.isEmpty()) {
                Q.note(c, d, "محتاج مصدر — بنك التمارين فاضي. الشكل: item_id,key,question,answer,source,note.")
            } else {
                // ٢٤ ديسمبر ٢٠٢٦ — **`take(10)` كان بيقطع ٢٨ تمرين من ٣٨ بلا أي إشارة.**
                // بنك التمارين كله بيتعرض، والسطر ده بيقول العدد الحقيقي في اللوج — الشاشة
                // اللي بتخفي صفوف من غير ما تقول مش «تصميم»، هي محتوى ناقص شكله تمام.
                android.util.Log.i("Q0309_DRILLS", "drills=" + rows.size + " shown=" + rows.size)
                rows.forEachIndexed { i, r ->
                    B4.hr(c, d, 5, 5)
                    d.addView(B4.text(c, Q2.n(c, i + 1) + ". " + r[2], 13.5f, B4.ink(c), bold = true))
                    val row = B4.hrow(c).apply { setPadding(0, B4.dp(c, 6), 0, 0) }
                    B4.addW(row, B4.button(c, "جاوب") {
                        Q2.ask(requireContext(), "إجابتك", listOf("الإجابة" to "")) { v ->
                            if (norm(v[0]) == norm(r[3])) Q2.say(requireContext(), "صح", "إجابة صحيحة.")
                            else Q2.say(requireContext(), "راجع", "الإجابة مختلفة. المصدر: " + r[4])
                        }
                    }, 1f)
                    d.addView(row)
                    if (r[4].isNotBlank()) d.addView(B4.text(c, "المصدر: " + r[4], 10.5f, B4.muted(c)))
                }
            }
        }
        B4.footer(c, col, "الدروس والتمارين من ملفات المحتوى المدقَّق")
    }

    /**
     * تمارين بصيغة `item_id,key,question,answer,source,note`.
     * ١٨ ديسمبر ٢٠٢٦: الرسم كان بيقرا `r[1]`/`r[2]`/`r[3]` (key/question/answer) بدل
     * question/answer/source — فكان بيعرض «drill» مكان السؤال، ويصحّح على السؤال،
     * ويكتب الجواب في سطر «المصدر». اتصلّح على فهارس الأعمدة الصح.
     */
    private fun drills(c: Context): List<List<String>> {
        val raw = try {
            val f = java.io.File(c.filesDir, "arabic_drills.csv")
            if (f.exists()) f.readText(Charsets.UTF_8)
            else c.assets.open("arabic_drills.csv").bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (e: Throwable) { "" }
        if (raw.isBlank()) return emptyList()
        val out = ArrayList<List<String>>()
        raw.split('\n').forEach { line ->
            val t = line.trim()
            if (t.isEmpty() || t.startsWith("#")) return@forEach
            val f = Q2.csvFields(t)
            if (f.size < 5) return@forEach
            if (f[0].equals("item_id", true)) return@forEach
            if (f[2].isBlank() || f[3].isBlank() || f[4].isBlank()) return@forEach
            out.add(f)
        }
        return out
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "اللغة العربية", "نحو · صرف · بلاغة · إملاء · مفردات")
        col = c0; reload(); return sv
    }
}
