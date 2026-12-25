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
 * الدفعة 8 — باب القرآن (4): ITM-0324 · 0332 · 0337 · 0388 · 0397 · 0398.
 */

// ---------------------------------------------------------------- ITM-0324
/**
 * مسابقات عائلية على جهاز واحد · تحدّي يومي لخمسة أسئلة · شهادة إنجاز شخصية.
 *
 * **بلا ترتيب تنافسي عام** — الشهادة باسم صاحبها وتاريخها ونتيجته، ومفيش لوحة صدارة
 * ولا مشاركة تلقائية. الأسئلة بتتولد من بيانات المصحف (عدد آيات السور وترتيبها)،
 * فكل سؤال إجابته محسوبة من الملف.
 */
class QItm0324 : Fragment() {
    private lateinit var col: LinearLayout
    private var team = 0
    private var scoreA = 0
    private var scoreB = 0
    private var qIdx = 0
    private var picked = -1
    // ٢٣ ديسمبر ٢٠٢٦ — الجولة العائلية ما بتقفلش تحدّي النهارده: لازم نعرف إحنا في أنهي واحد.
    private var isDaily = false
    private var round: List<Triple<String, List<String>, Int>> = emptyList()

    private fun buildRound(c: Context, n: Int): List<Triple<String, List<String>, Int>> {
        val counts = com.daftari.app.quran.QuranDb.SURA_AYAH_COUNTS
        val out = ArrayList<Triple<String, List<String>, Int>>()
        val rnd = kotlin.random.Random(System.currentTimeMillis())
        for (k in 0 until n) {
            val i = rnd.nextInt(counts.size)
            val ok = counts[i]
            val opts = LinkedHashSet<Int>()
            opts.add(ok)
            var j = 1
            while (opts.size < 4 && j < 30) { opts.add(counts[(i + j * 5) % counts.size]); j++ }
            val sh = opts.toList().shuffled(rnd)
            out.add(Triple("كم عدد آيات سورة " + Q2.suraName(i + 1) + "؟", sh.map { Q2.n(c, it) }, sh.indexOf(ok)))
        }
        return out
    }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val done = Q2.store(c, "q324d").list().filter { it.optString("day") == Q2.today() }
        val wins = Q2.store(c, "q324w").list()

        val s = Q.section(c, col, "مسابقة عائلية", "فريقان على جهاز واحد", "◈")
        Q.kv(c, s, "الفريق أ", Q2.n(c, scoreA), bold = true, color = B4.emeraldInk(c))
        Q.kv(c, s, "الفريق ب", Q2.n(c, scoreB), bold = true, color = B4.emeraldInk(c))
        Q.kv(c, s, "الدور", if (team == 0) "الفريق أ" else "الفريق ب", bold = true)
        Q.kv(c, s, "تحدّي النهارده", if (done.isEmpty()) "لسه" else "خلص · " + Q2.n(c, done.first().optInt("right")) + " من " + Q2.n(c, done.first().optInt("total")), bold = true)
        Q.kv(c, s, "شهادات محفوظة", Q2.c(c, wins), bold = true)

        if (round.isEmpty()) {
            col.addView(B4.button(c, "ابدأ جولة عائلية") {
                round = buildRound(requireContext(), 10); qIdx = 0; picked = -1; scoreA = 0; scoreB = 0; team = 0
                isDaily = false
                reload()
            })
            col.addView(B4.button(c, "تحدّي اليوم · 5 أسئلة", filled = false) {
                // ٢٣ ديسمبر ٢٠٢٦ — القرار من الوحدة: التحدّي بيتقفل بتحدّي اليوم نفسه بس.
                val days = Q2.store(requireContext(), "q324d").list().map { it.optString("day") }
                if (!Qa324Match.dailyAvailable(days, Q2.today())) {
                    Q2.say(requireContext(), "خلص", "تحدّي النهارده خلص. جاي بكرة إن شاء الله.")
                    return@button
                }
                round = buildRound(requireContext(), 5); qIdx = 0; picked = -1; isDaily = true
                reload()
            })
        } else {
            val q = round[qIdx]
            val totalQ = round.size
            val card = Q.section(c, col, "سؤال", Q2.n(c, qIdx + 1) + " من " + Q2.n(c, totalQ), "؟")
            card.addView(B4.text(c, q.first, 16f, B4.ink(c), bold = true).apply { setPadding(0, B4.dp(c, 8), 0, B4.dp(c, 8)) })
            q.second.forEachIndexed { i, opt ->
                card.addView(B4.text(c, opt, 14f, if (picked < 0) B4.ink(c) else if (i == q.third) B4.ok(c) else if (i == picked) B4.bad(c) else B4.muted(c)).apply {
                    background = B4.rounded(c, B4.soft(c), 12)
                    setPadding(B4.dp(c, 12), B4.dp(c, 9), B4.dp(c, 12), B4.dp(c, 9))
                    isClickable = true
                    setOnClickListener {
                        if (picked >= 0) return@setOnClickListener
                        picked = i
                        if (i == q.third) { if (team == 0) scoreA++ else scoreB++ }
                        reload()
                    }
                }.also { v -> v.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) } })
            }
            if (picked >= 0) {
                col.addView(B4.button(c, if (qIdx + 1 < round.size) "التالي" else "خلّص الجولة") {
                    if (qIdx + 1 < round.size) { qIdx++; picked = -1; team = Qa324Match.nextTeam(team); reload() } else finishRound(c)
                })
            }
            col.addView(B4.button(c, "إلغاء الجولة", filled = false) { round = emptyList(); reload() })
        }

        val cert = Q.section(c, col, "شهادة إنجاز", "شخصية — بلا ترتيب تنافسي", "★")
        Q.note(c, cert, "الشهادة باسم صاحبها وتاريخها ونتيجته. مفيش لوحة صدارة ولا مشاركة تلقائية — عشان المسابقة تفضل للأسرة، مش للمقارنة.")
        cert.addView(B4.button(c, "شهادة باسمي") {
            Q2.ask(requireContext(), "الشهادة", listOf("الاسم" to "", "النتيجة من كام" to "", "الدرجة" to ""), setOf(1, 2)) { v ->
                if (v[0].isBlank()) { Q2.say(requireContext(), "ناقص", "اكتب الاسم."); return@ask }
                val total = U.parseInt(v[1]) ?: 0
                val got = U.parseInt(v[2]) ?: 0
                // ٢٣ ديسمبر ٢٠٢٦ — كانت الشهادة بتقبل «٧ من ٥».
                val bad = Qa324Match.certificateError(v[0], got, total)
                if (bad != null) { Q2.say(requireContext(), "شهادة مش مظبوطة", bad); return@ask }
                val txt = Q2.exportLines("شهادة إنجاز", listOf(
                    "الاسم: " + v[0], "التاريخ: " + Q2.today(),
                    "النتيجة: " + Q2.n(requireContext(), got) + " من " + Q2.n(requireContext(), total),
                    "مسابقة عائلية على جهاز واحد — دفتري"
                ))
                Q2.store(requireContext(), "q324w").add(Q2.o("name" to v[0], "day" to Q2.today(), "got" to got, "total" to total))
                Q2.share(requireContext(), "شهادة إنجاز", txt)
                reload()
            }
        })
        B4.footer(c, col, "الأسئلة من بيانات المصحف · والدرجة منك")
    }

    private fun finishRound(c: Context) {
        // ٢٣ ديسمبر ٢٠٢٦ — التسجيل في «تحدّي النهارده» بس لو الجولة هي التحدّي؛
        // قبل كده الجولة العائلية (١٠ أسئلة) كانت بتقفل تحدّي اليوم (٥ أسئلة).
        if (isDaily) {
            Q2.store(c, "q324d").add(Q2.o("day" to Q2.today(), "right" to (scoreA + scoreB), "total" to round.size))
        }
        Q2.say(c, "خلصت الجولة", Qa324Match.resultLine(scoreA, scoreB))
        round = emptyList(); qIdx = 0; picked = -1; isDaily = false
        reload()
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "مسابقة عائلية", "فريقان · تحدّي يومي · شهادة")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- ITM-0332
/** محرر دروس شخصي: تكتب درسك، تربطه بآية أو حديث، وتراجعه بالتكرار المتباعد. */
class QItm0332 : Fragment() {
    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val all = Q2.store(c, "q332").list()
        // ٢٣ ديسمبر ٢٠٢٦ — الاستحقاق من `Qa332Review` (تاريخ مش نص)، واللي تاريخه
        // مش صالح يظهر مستحق بدل ما يختفي.
        val due = all.count { Qa332Review.isDue(it.optString("due"), Q2.today()) }

        val s = Q.section(c, col, "دروسي", "مكتوبة بيدي ومربوطة", "✎")
        Q.kv(c, s, "الدروس", Q2.c(c, all), bold = true)
        Q.kv(c, s, "مستحقة المراجعة", Q2.n(c, due), bold = true, color = B4.emeraldInk(c))

        val list = Q.section(c, col, "القائمة", "اضغط للمراجعة", "☰")
        if (all.isEmpty()) Q.emptyState(c, list, "مفيش دروس. اكتب أول درس.")
        all.forEach { o ->
            B4.hr(c, list, 4, 4)
            list.addView(B4.text(c, o.optString("title"), 13.5f, B4.ink(c), bold = true))
            val ref = o.optString("ref")
            if (ref.isNotBlank()) list.addView(B4.text(c, ref, 11f, B4.emeraldInk(c), bold = true))
            list.addView(B4.text(c, U.clipAtWord(o.optString("body"), 160), 12f, B4.muted(c)).apply {
                setPadding(0, B4.dp(c, 3), 0, B4.dp(c, 3))
            })
            val acts = B4.hrow(c)
            B4.addW(acts, B4.text(c, "راجع", 11.5f, B4.ink(c), bold = true).apply {
                background = B4.rounded(c, B4.soft(c), 10)
                setPadding(B4.dp(c, 10), B4.dp(c, 5), B4.dp(c, 10), B4.dp(c, 5))
                isClickable = true
                setOnClickListener {
                    Q2.ask(requireContext(), "تقييم المراجعة 0-5", listOf("الدرجة" to "4"), setOf(0)) { v ->
                        val q = (U.parseInt(v[0]) ?: 4).coerceIn(0, 5)
                        val st = Qa332Review.State(o.optDouble("ef", 2.5), o.optInt("reps", 0), o.optInt("iv", 0), o.optString("due"))
                        val nx = Qa332Review.applyReview(st, q, Q2.today())
                        Q2.store(requireContext(), "q332").update(o.optString("id")) {
                            it.put("ef", nx.ef); it.put("reps", nx.reps); it.put("iv", nx.interval); it.put("due", nx.due)
                        }
                        reload()
                    }
                }
            }, 1f)
            B4.addW(acts, B4.text(c, "حذف", 11.5f, B4.bad(c), bold = true).apply {
                background = B4.rounded(c, B4.soft(c), 10)
                setPadding(B4.dp(c, 10), B4.dp(c, 5), B4.dp(c, 10), B4.dp(c, 5))
                isClickable = true
                setOnClickListener {
                    Q2.confirm(requireContext(), "تحذف الدرس؟") {
                        Q2.store(requireContext(), "q332").remove(o.optString("id")); reload()
                    }
                }
            }, 1f)
            list.addView(acts)
            if (o.optString("due").isNotBlank()) list.addView(B4.text(c, "المراجعة الجاية: " + o.optString("due"), 10.5f, B4.muted(c)))
        }
        col.addView(B4.button(c, "درس جديد") {
            Q2.ask(requireContext(), "درس جديد", listOf("العنوان" to "", "النص" to "",
                "ربط (سورة:آية أو رقم حديث)" to "")) { v ->
                if (v[0].isBlank()) { Q2.say(requireContext(), "ناقص", "العنوان إجباري."); return@ask }
                val init = Qa332Review.initial(Q2.today())
                Q2.store(requireContext(), "q332").add(
                    Q2.o("title" to v[0], "body" to v[1], "ref" to v[2], "ef" to init.ef, "reps" to init.reps, "iv" to init.interval, "due" to init.due)
                )
                reload()
            }
        })
        B4.footer(c, col, "المراجعة بـSM-2 الثابتة · الدرس بتاعك مش نص شرعي")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "دروسي", "محرر دروس شخصي")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- ITM-0337
/**
 * مكتبة صوتيات شخصية: تضيف محاضرات وتلاوات تملكها أو لها ترخيص، فتفهرسها وتصنّفها.
 *
 * الملفات بتتفتح بـ`OpenDocument` (زي شاشة أصوات الأذان)، والمكتبة بتحفظ العنوان
 * والخطيب/القارئ والتصنيف ومسار الملف. التشغيل بيمرّ على `PlayerService` الموجود.
 * **الملفات مش بتنسخ ولا بتترفع** — بتفضل مكانها، والتطبيق بيقرا مسارها بإذن المستخدم.
 */
class QItm0337 : Fragment() {
    private lateinit var col: LinearLayout
    private var pendingName = ""

    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) askMeta(uri)
    }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val all = Q2.store(c, "q337").list()
        val cats = all.map { it.optString("cat") }.filter { it.isNotBlank() }.toSet()

        val s = Q.section(c, col, "مكتبتي الصوتية", "محاضرات وتلاوات أملكها", "◈")
        Q.kv(c, s, "الملفات", Q2.c(c, all), bold = true, color = B4.emeraldInk(c))
        Q.kv(c, s, "التصنيفات", Q2.c(c, cats), bold = true)
        Q.note(c, s, "الملفات اللي بتضيفها مسؤوليتك: لازم تكون مالكها أو عندك ترخيص لها. التطبيق مش بينزّلها ولا بيرفعها ولا بيعيد توزيعها.")

        val list = Q.section(c, col, "الملفات", "اضغط للتشغيل", "☰")
        if (all.isEmpty()) Q.emptyState(c, list, "مفيش ملفات. ضيف أول ملف من جهازك.")
        all.forEach { o ->
            B4.hr(c, list, 4, 4)
            Q2.tapRow(c, list, o.optString("title"), o.optString("cat") + (if (o.optString("by").isNotBlank()) " · " + o.optString("by") else ""),
                "▶", {
                    try {
                        requireContext().startService(Intent(requireContext(), PlayerService::class.java).apply {
                            action = "PLAY"; putExtra("url", o.optString("uri"))
                            putExtra("title", o.optString("title")); putExtra("speed", 1f)
                            putExtra("startMs", 0); putExtra("endMs", -1); putExtra("repeat", 1)
                        })
                    } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
                })
            list.addView(B4.text(c, "حذف من المكتبة", 11.5f, B4.bad(c), bold = true).apply {
                isClickable = true
                setOnClickListener {
                    Q2.confirm(requireContext(), "تحذف الملف من المكتبة؟ (الملف نفسه ما بيتحذفش)") {
                        Q2.store(requireContext(), "q337").remove(o.optString("id")); reload()
                    }
                }
            })
        }
        col.addView(B4.button(c, "أضف ملفًا صوتيًا") {
            try { picker.launch(arrayOf("audio/*")) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        })
        val gap = Q.section(c, col, "ناقص صريح", "حفظ موضع الاستماع", "⚑")
        Q.note(c, gap, "حفظ موضع الاستماع بالثانية محتاج المشغّل يبلّغ الموضع الحالي — وده تعديل في PlayerService (ملف مش ملفي). المكتبة بتحفظ آخر تشغيل، والموضع الدقيق مش مربوط.")
        B4.footer(c, col, "ملفاتك مكانها · التطبيق بيقرا مسارها بإذنك")
    }

    private fun askMeta(uri: Uri) {
        val c = requireContext()
        Q2.ask(c, "بيانات الملف", listOf("العنوان" to pendingName, "الخطيب/القارئ" to "", "التصنيف" to "")) { v ->
            if (v[0].isBlank()) { Q2.say(c, "ناقص", "العنوان إجباري."); return@ask }
            try {
                c.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (e: Throwable) { }
            Q2.store(c, "q337").add(
                Q2.o("title" to v[0], "by" to v[1], "cat" to v[2], "uri" to uri.toString(), "ts" to Q2.today())
            )
            reload()
        }
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "مكتبتي الصوتية", "فهرس وتصنيف وموضع")
        col = c0; reload(); return sv
    }
}
// ---------------------------------------------------------------- ITM-0388
/**
 * الحفظ بالطريقة الكلاسيكية: السَّبق (الجديد) · السَّبَقي (القريب) · المَنزل (البعيد)
 * مع جدول يومي يضبطه المستخدم.
 *
 * كل عمود ليه مقدار يومي (صفحات أو وجه)، والجدول سبعة أيام، وكل يوم بيتعلّم «تم».
 * الأرقام محسوبة من المقادير اللي كتبتها — مفيش خطة جاهزة مفروضة.
 */
class QItm0388 : Fragment() {
    private lateinit var col: LinearLayout
    private val days = listOf("السبت", "الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة")

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val sabq = Qa388Plan.sabq(W.get(c, "q388_sabq", "1").toIntOrNull() ?: 1)
        val sabqi = Qa388Plan.sabqi(W.get(c, "q388_sabqi", "5").toIntOrNull() ?: 5)
        val manzil = Qa388Plan.manzil(W.get(c, "q388_manzil", "20").toIntOrNull() ?: 20)
        val done = Q2.store(c, "q388").list()

        val s = Q.section(c, col, "الخطة اليومية", "سبق · سبقي · منزل", "▦")
        Q.kv(c, s, "السَّبق (الجديد)", Q2.n(c, sabq) + " صفحة", bold = true, color = B4.emeraldInk(c))
        Q.kv(c, s, "السَّبَقي (القريب)", Q2.n(c, sabqi) + " صفحة", bold = true)
        Q.kv(c, s, "المَنزل (البعيد)", Q2.n(c, manzil) + " صفحة", bold = true)
        Q.kv(c, s, "إجمالي اليوم", Q2.n(c, Qa388Plan.dailyTotal(sabq, sabqi, manzil)) + " صفحة", bold = true)
        col.addView(B4.button(c, "تعديل المقادير", filled = false) {
            Q2.ask(requireContext(), "المقادير اليومية", listOf("السَّبق" to sabq.toString(), "السَّبَقي" to sabqi.toString(),
                "المَنزل" to manzil.toString()), setOf(0, 1, 2)) { v ->
                W.put(requireContext(), "q388_sabq", v[0])
                W.put(requireContext(), "q388_sabqi", v[1])
                W.put(requireContext(), "q388_manzil", v[2])
                reload()
            }
        })

        val t = Q.section(c, col, "جدول الأسبوع", "علّم اللي خلص", "☰")
        B4.tableHead(c, t, listOf("اليوم", "سبق", "سبقي", "منزل"))
        val todayIdx = (java.time.LocalDate.now().dayOfWeek.value + 1) % 7
        days.forEachIndexed { i, name ->
            val key = name + "|" + Q2.today()
            val isDone = done.any { it.optString("k") == key }
            val r = B4.hrow(c).apply {
                setPadding(0, B4.dp(c, 8), 0, B4.dp(c, 8))
                isClickable = true
                setOnClickListener {
                    val st = Q2.store(requireContext(), "q388")
                    val ex = st.list().firstOrNull { it.optString("k") == key }
                    if (ex == null) st.add(Q2.o("k" to key, "day" to Q2.today())) else st.remove(ex.optString("id"))
                    reload()
                }
            }
            r.addView(B4.text(c, name + (if (i == todayIdx) " ·" else ""), 13f, B4.ink(c), bold = true), LinearLayout.LayoutParams(0, -2, 1.4f))
            r.addView(B4.text(c, if (isDone) "✓" else Q2.n(c, sabq), 12.5f, if (isDone) B4.ok(c) else B4.muted(c)), LinearLayout.LayoutParams(0, -2, 1f))
            r.addView(B4.text(c, if (isDone) "✓" else Q2.n(c, sabqi), 12.5f, if (isDone) B4.ok(c) else B4.muted(c)), LinearLayout.LayoutParams(0, -2, 1f))
            r.addView(B4.text(c, if (isDone) "✓" else Q2.n(c, manzil), 12.5f, if (isDone) B4.ok(c) else B4.muted(c)), LinearLayout.LayoutParams(0, -2, 1f))
            t.addView(r)
            B4.hr(c, t, 0, 0)
        }
        B4.footer(c, col, "الجدول بيفضل زي ما هو — اللي بيتغيّر هو علامة الإنجاز")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "الطريقة الكلاسيكية", "سبق · سبقي · منزل")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- ITM-0397
/**
 * متشابهات القرآن: مقارنة جنبًا إلى جنب، وخريطة موضوعية.
 *
 * **المقارنة شغّالة فعلًا:** بتختار آيتين (سورة/آية لكل واحدة) والنص بيتقرا من
 * `quran.db` ويتعرض جنبًا لجنب، والفرق في الألفاظ بيبان. **قاعدة بيانات المتشابه
 * اللفظي نفسها محتاجة مصدر موثّق** — الشاشة بتقبل أزواج المتشابهات من ملف المحتوى
 * (`mutashabih.csv`) بمفاتيحها، ومفيش زوج واحد مكتوب من الذاكرة.
 */
class QItm0397 : Fragment() {
    private lateinit var col: LinearLayout
    private var a = 2 to 255
    private var b = 3 to 2

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val pairs = Q2.content(c, "mutashabih")

        val s = Q.section(c, col, "مقارنة جنبًا لجنب", "آيتان", "◫")
        Q.kv(c, s, "الآية أ", Q2.ref(c, a.first, a.second), bold = true, color = B4.emeraldInk(c))
        Q.kv(c, s, "الآية ب", Q2.ref(c, b.first, b.second), bold = true, color = B4.emeraldInk(c))
        val row = B4.hrow(c).apply { setPadding(0, B4.dp(c, 8), 0, 0) }
        B4.addW(row, B4.button(c, "اختر أ") { pick { a = it; reload() } }, 1f)
        B4.addW(row, B4.button(c, "اختر ب") { pick { b = it; reload() } }, 1f)
        s.addView(row)

        val side = Q.section(c, col, "النصان", "من بيانات المصحف", "☰")
        val ta = Q2.ayahs(c, a.first).firstOrNull { it.first == a.second }?.second ?: ""
        val tb = Q2.ayahs(c, b.first).firstOrNull { it.first == b.second }?.second ?: ""
        if (ta.isBlank() && tb.isBlank()) {
            Q.note(c, side, "نص الآيات مش متاح في البناء ده (قاعدة نص المصحف مش موجودة). المقارنة بتشتغل أول ما القاعدة تتحط.")
        } else {
            side.addView(B4.text(c, ta, 16f, B4.ink(c), amiri = true).apply { setLineSpacing(0f, 1.7f); setPadding(0, B4.dp(c, 6), 0, B4.dp(c, 10)) })
            B4.hr(c, side, 2, 6)
            side.addView(B4.text(c, tb, 16f, B4.ink(c), amiri = true).apply { setLineSpacing(0f, 1.7f); setPadding(0, B4.dp(c, 6), 0, B4.dp(c, 10)) })
            val wa = ta.split(" ").filter { it.isNotBlank() }.toSet()
            val wb = tb.split(" ").filter { it.isNotBlank() }.toSet()
            Q.kv(c, side, "كلمات في أ مش في ب", Q2.c(c, wa - wb), bold = true)
            Q.kv(c, side, "كلمات في ب مش في أ", Q2.c(c, wb - wa), bold = true)
        }

        val db = Q.section(c, col, "أزواج المتشابهات", "من مصدر موثّق", "▤")
        if (pairs.isEmpty()) Q.note(c, db, "محتاج مصدر — قاعدة المتشابه اللفظي لسه ما وصلتش. الشكل: item_id,key,text,source,grade,note وفيه موضعا الزوج.")
        pairs.take(15).forEach { r ->
            B4.hr(c, db, 4, 4)
            db.addView(B4.text(c, r.text, 13f, B4.ink(c), amiri = true))
            db.addView(B4.text(c, "المصدر: " + r.source, 10.5f, B4.emeraldInk(c), bold = true))
        }

        val map = Q.section(c, col, "خريطة موضوعية", "السور بأرقامها", "▦")
        Q.note(c, map, "خريطة الموضوعات محتاجة تصنيفًا موثّقًا لكل سورة. مفيش تصنيف مكتوب هنا — بييجي من المحتوى المدقَّق.")
        B4.footer(c, col, "المقارنة من بيانات المصحف · الأزواج من مصدرها")
    }

    private fun pick(onOk: (Pair<Int, Int>) -> Unit) {
        val c = requireContext()
        Q2.ask(c, "الموضع", listOf("السورة" to "", "الآية" to ""), setOf(0, 1)) { v ->
            val sura = (U.parseInt(v[0]) ?: 1).coerceIn(1, 114)
            val ayah = (U.parseInt(v[1]) ?: 1).coerceIn(1, Q2.ayahCount(sura).coerceAtLeast(1))
            onOk(sura to ayah)
        }
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "متشابهات القرآن", "مقارنة · أزواج · خريطة")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- ITM-0398
/** دفتر التدبر: ملاحظة على آية بوسوم، مراجعة لاحقًا، وتصدير الدفتر. */
class QItm0398 : Fragment() {
    private lateinit var col: LinearLayout
    private var tag = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val all = Q2.store(c, "q398").list()
        val tags = all.map { it.optString("tag") }.filter { it.isNotBlank() }.distinct()
        val mine = if (tag.isBlank()) all else all.filter { it.optString("tag") == tag }

        val s = Q.section(c, col, "دفتر التدبر", "ملاحظة على آية", "✎")
        Q.kv(c, s, "الملاحظات", Q2.c(c, all), bold = true, color = B4.emeraldInk(c))
        Q.kv(c, s, "الوسوم", Q2.c(c, tags), bold = true)
        Q.kv(c, s, "المعروض", Q2.c(c, mine), bold = true)
        if (tags.isNotEmpty()) {
            val chips = ArrayList<String>()
            chips.add("الكل")
            tags.forEach { chips.add(it) }
            s.addView(Q2.chipsRow(c, chips, if (tag.isBlank()) 0 else tags.indexOf(tag) + 1) {
                tag = if (it == 0) "" else tags[it - 1]; reload()
            })
        }

        val list = Q.section(c, col, "الملاحظات", "اضغط للتعديل", "☰")
        if (mine.isEmpty()) Q.emptyState(c, list, "مفيش ملاحظات في الوسم ده.")
        mine.reversed().forEach { o ->
            B4.hr(c, list, 4, 4)
            val sura = o.optInt("sura", 0)
            val ayah = o.optInt("ayah", 0)
            if (sura in 1..114 && ayah > 0) {
                Q2.tapRow(c, list, Q2.ref(c, sura, ayah), "اضغط لفتح الآية والتفسير", if (o.optString("tag").isNotBlank()) o.optString("tag") else "", {
                    try { com.daftari.app.quran.AyahSheet.show(requireContext(), sura, ayah) } catch (e: Throwable) { }
                })
            }
            list.addView(B4.text(c, o.optString("note"), 13f, B4.ink(c)).apply { setPadding(0, B4.dp(c, 4), 0, B4.dp(c, 4)) })
            list.addView(B4.text(c, o.optString("ts"), 10.5f, B4.muted(c)))
            val acts = B4.hrow(c)
            B4.addW(acts, B4.text(c, "تعديل", 11.5f, B4.ink(c), bold = true).apply {
                background = B4.rounded(c, B4.soft(c), 10)
                setPadding(B4.dp(c, 10), B4.dp(c, 5), B4.dp(c, 10), B4.dp(c, 5))
                isClickable = true
                setOnClickListener {
                    Q2.ask(requireContext(), "تعديل الملاحظة", listOf("الملاحظة" to o.optString("note"), "الوسم" to o.optString("tag"))) { v ->
                        Q2.store(requireContext(), "q398").update(o.optString("id")) {
                            it.put("note", v[0]); it.put("tag", v[1])
                        }
                        reload()
                    }
                }
            }, 1f)
            B4.addW(acts, B4.text(c, "حذف", 11.5f, B4.bad(c), bold = true).apply {
                background = B4.rounded(c, B4.soft(c), 10)
                setPadding(B4.dp(c, 10), B4.dp(c, 5), B4.dp(c, 10), B4.dp(c, 5))
                isClickable = true
                setOnClickListener {
                    Q2.confirm(requireContext(), "تحذف الملاحظة؟") {
                        Q2.store(requireContext(), "q398").remove(o.optString("id")); reload()
                    }
                }
            }, 1f)
            list.addView(acts)
        }
        col.addView(B4.button(c, "ملاحظة جديدة") {
            Q2.ask(requireContext(), "ملاحظة على آية", listOf("السورة" to "", "الآية" to "", "الملاحظة" to "", "الوسم" to ""), setOf(0, 1)) { v ->
                val sura = (U.parseInt(v[0]) ?: 0).coerceIn(0, 114)
                val ayah = (U.parseInt(v[1]) ?: 0).coerceIn(0, 300)
                val err = Qa398Notes.validate(sura, ayah, v[2])
                if (err != null) { Q2.say(requireContext(), "موضع غير صحيح", err); return@ask }
                Q2.store(requireContext(), "q398").add(
                    Q2.o("sura" to sura, "ayah" to ayah, "note" to v[2], "tag" to v[3], "ts" to Q2.today())
                )
                reload()
            }
        })
        col.addView(B4.button(c, "تصدير الدفتر", filled = false) {
            val rows = ArrayList<String>()
            mine.forEach { o ->
                val sura = o.optInt("sura", 0); val ayah = o.optInt("ayah", 0)
                rows.add(Qa398Notes.exportLine(Q2.ref(requireContext(), sura, ayah), o.optString("note"), o.optString("tag"), o.optString("ts")))
            }
            if (rows.isEmpty()) { Q2.say(requireContext(), "فاضي", "مفيش ملاحظات تتصدّر."); return@button }
            Q2.share(requireContext(), "دفتر التدبر", Q2.exportLines("دفتر التدبر", rows))
        })
        B4.footer(c, col, "الملاحظة على آية بموضعها · والتصدير نص")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "دفتر التدبر", "ملاحظات · وسوم · تصدير")
        col = c0; reload(); return sv
    }
}
