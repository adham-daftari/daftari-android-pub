package com.daftari.app.build.quran

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import com.daftari.app.build.blk4.W
import org.json.JSONObject

/**
 * الدفعة ٥ — باب القرآن (١): QURAN-02 · QURAN-03 · QURAN-04 · QURAN-05 · QURAN-10
 * · QURAN-13 · QURAN-14 · QURAN-15 · QURAN-16 · QURAN-21.
 *
 * كل بند شاشة مستقلة بمساره، والبيانات في `daftari_quran` (نفس ملف تفضيلات الباب،
 * ومصنَّف في `SyncPolicy` — مش ملف جديد).
 */

// ---------------------------------------------------------------- QURAN-02
/**
 * مكتبة القرآن وعلومه — ٢٠ تصنيفًا.
 *
 * التصنيفات دي **تصنيف علمي** (أسماء أبواب علوم القرآن)، مش محتوى شرعي. المحتوى
 * نفسه مابيتكتبش هنا: كل تصنيف بيفتح شاشته لو موجودة، ولو مش موجودة بيقول للمستخدم
 * إن المحتوى محتاج مصدر. اللي بيضيفه المستخدم بنفسه لازم يكتب مصدره، وإلا الحفظ
 * بيترفض — نفس قاعدة التطبيق: الفراغ أهون من الاختراع.
 */
class Quran02 : Fragment() {
    private lateinit var col: LinearLayout

    private class Cat(val id: String, val name: String, val sub: String, val route: String?)

    private val cats = listOf(
        // ٢٣ ديسمبر ٢٠٢٦ — **العنوان الفرعي كان مكتوب بالإيد «الميسر · المختصر · الجلالين».**
        // المراجع البصري لقى ٣ أسماء في الـ٤٩٤، والحزمة فيها **٩ تفاسير** (`Tafsir3.BOOKS`:
        // طبري مش منهم، بس البغوي والقرطبي وابن كثير والوسيط والسعدي والتحرير والتنوير
        // موجودين وقارئهم شغال). الرقم والأسماء بيتحسبوا من القايمة نفسها في `reload`،
        // مش سطر ثابت بيتقادم — نفس قاعدة «مفيش رقم مكتوب بيقيس محتوى».
        Cat("tafsir", "التفسير", "", null),
        Cat("asbab", "أسباب النزول", "من كتب أسباب النزول الموثّقة", null),
        Cat("ulum", "علوم القرآن", "النزول · الجمع · القراءات · الإعجاز", null),
        Cat("tajwid", "التجويد", "أحكام النون · المدود · المخارج", "CourseFragment"),
        Cat("qiraat", "القراءات والأحرف السبعة", "الروايات المتواترة", null),
        Cat("mutashabih", "المتشابهات", "اللفظي · وجوه ونظائر", null),
        Cat("irab", "إعراب القرآن", "الوجوه الإعرابية", null),
        Cat("gharib", "غريب القرآن", "معاني الكلمات", null),
        Cat("nasikh", "الناسخ والمنسوخ", "من المصنّفات الموثّقة", null),
        Cat("amthal", "أمثال القرآن", "الأمثال وقصصها", null),
        Cat("qasas", "قصص القرآن", "أصحاب الكهف · ذو القرنين · الأخدود", null),
        Cat("fadail", "فضائل السور والآيات", "مع مصدر كل فضل", null),
        Cat("adab", "آداب التلاوة", "الطهارة · الاستعاذة · التدبر", null),
        Cat("rasm", "رسم المصحف", "الرسم العثماني والإملائي", "Quran29"),
        Cat("add", "عدّ الآي وفواصلها", "العدّ الكوفي وغيره", null),
        Cat("fihris", "فهرس السور والأجزاء", "114 سورة · 60 جزءًا", "B4SuraIndexLive"),
        Cat("mawduat", "موضوعات القرآن", "خريطة موضوعية", null),
        Cat("ijaz", "الإعجاز", "البياني · التشريعي · الغيبي", null),
        Cat("sawti", "المكتبة الصوتية", "تلاوات مرخّصة · بث لا تنزيل", "PlayerFragment"),
        Cat("khitat", "خطط التدبر", "مقاطع قصيرة بمصادر", "Quran442")
    )

    private fun entries(c: Context): List<JSONObject> = Q2.store(c, "q02").list()

    /** عدد التفاسير وأسماؤها من `Tafsir3.BOOKS` — مش سطر مكتوب بيتقادم. */
    private fun tafsirSub(c: Context): String {
        val books = com.daftari.app.library.Tafsir3.BOOKS
        return Q2.n(c, books.size) + " تفاسير · " + books.take(3).joinToString(" · ") { com.daftari.app.library.Tafsir3.label(c, it) } + " …"
    }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val all = entries(c)
        val byCat = HashMap<String, Int>()
        all.forEach { byCat[it.optString("cat")] = (byCat[it.optString("cat")] ?: 0) + 1 }

        val head = Q.section(c, col, "مكتبة القرآن وعلومه", "20 تصنيفًا · المحتوى بيتفتح من مصدره", "▤")
        Q.kv(c, head, "التصنيفات", Q2.c(c, cats), bold = true)
        Q.kv(c, head, "مدخلاتك المسجّلة", Q2.c(c, all), bold = true, color = B4.emeraldInk(c))
        Q.note(c, head, "التصنيف اللي من غير شاشة جاهزة بيقبل منك مدخلات: عنوان + مصدر. المصدر إجباري، لأن أي نص في الباب ده لازم يبان من أين جاء.")

        val box = Q.section(c, col, "التصنيفات", "اضغط أي تصنيف", "◫")
        cats.forEachIndexed { i, cat ->
            if (i > 0) B4.hr(c, box, 3, 3)
            val mine = byCat[cat.id] ?: 0
            val sub = if (cat.id == "tafsir") tafsirSub(c) else cat.sub
            Q2.tapRow(c, box, cat.name, sub, if (mine > 0) Q2.n(c, mine) else "", {
                if (cat.route != null) Q2.open(this, cat.route)
                else if (cat.id == "tafsir") showTafsirs(c)
                else askAdd(cat)
            })
        }

        if (all.isNotEmpty()) {
            val list = Q.section(c, col, "مدخلاتي", "مصدرها مكتوب معاها", "✎")
            all.forEach { o ->
                if (o !== all.first()) B4.hr(c, list, 3, 3)
                val h = B4.hrow(c)
                val box2 = LinearLayout(c).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutDirection = View.LAYOUT_DIRECTION_RTL
                }
                box2.addView(B4.text(c, o.optString("title"), 13.5f, B4.ink(c), bold = true))
                box2.addView(B4.text(c, o.optString("source"), 11f, B4.muted(c)))
                h.addView(box2, LinearLayout.LayoutParams(0, -2, 1f))
                h.addView(B4.text(c, "حذف", 11.5f, B4.bad(c), bold = true).apply {
                    isClickable = true
                    setOnClickListener {
                        Q2.confirm(c, "تحذف المدخل؟") {
                            Q2.store(requireContext(), "q02").remove(o.optString("id")); reload()
                        }
                    }
                })
                list.addView(h)
            }
        }
        B4.footer(c, col, "التصنيفات ثابتة · المحتوى من المصادر ومن إدخالك")
    }

    /** كل التفاسير اللي في الحزمة، بأسمائها — من `Tafsir3.BOOKS` نفسه.
     *  قبل كده العنوان الفرعي كان بيقول ٣ أسماء والباقي **مش بيتشاف** من الشاشة دي أصلًا. */
    private fun showTafsirs(c: Context) {
        val books = com.daftari.app.library.Tafsir3.BOOKS
        val body = books.mapIndexed { i, id -> Q2.n(c, i + 1) + ". " + com.daftari.app.library.Tafsir3.label(c, id) }
            .joinToString("\n") +
            "\n\nكل تفسير بيقرا من ملفه وبمصدره في السجل. القايمة محسوبة من Tafsir3.BOOKS مش مكتوبة بالإيد."
        Q2.say(c, Q2.n(c, books.size) + " تفاسير", body)
    }

    private fun askAdd(cat: Cat) {
        val c = requireContext()
        Q2.ask(c, cat.name, listOf("العنوان" to "", "المصدر (إجباري)" to "")) { v ->
            if (v[1].isBlank()) {
                Q2.say(c, "مصدر مطلوب", "المدخل ماتحفظش: مفيش مصدر مكتوب. اكتب المصدر (كتاب/طبعة/رابط) وأعد المحاولة.")
            } else {
                Q2.store(c, "q02").add(Q2.o("cat" to cat.id, "title" to v[0], "source" to v[1], "ts" to Q2.today()))
                reload()
            }
        }
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "مكتبة القرآن وعلومه", "20 تصنيفًا")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- QURAN-03
/**
 * تحديد النصوص وحفظ الاقتباسات.
 *
 * الحفظ والنسخ والمشاركة شغّالين من هنا. **التحديد جوّه شاشة القراءة** مش مربوط:
 * بيحتاج تعديل `quran/MushafFragment.kt` وهو ملف مش ملفي. الحل اللي سلّمته:
 * [Q3Quote.save] — نداء واحد من شاشة القراءة يحفظ المقتبس بنفس الشكل ده.
 */
object Q3Quote {
    fun save(c: Context, text: String, sura: Int, ayah: Int, note: String): JSONObject =
        Q2.store(c, "q03").add(
            Q2.o(
                "text" to text, "sura" to sura, "ayah" to ayah,
                "ref" to Q2.ref(c, sura, ayah), "note" to note, "ts" to Q2.today()
            )
        )
}

class Quran03 : Fragment() {
    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val all = Q2.store(c, "q03").list()

        val s = Q.section(c, col, "اقتباساتي", "نص محفوظ + موضعه", "❝")
        Q.kv(c, s, "عدد الاقتباسات", Q2.c(c, all), bold = true, color = B4.emeraldInk(c))
        Q.note(c, s, "كل اقتباس بيحمل موضعه (سورة:آية) — الاقتباس من غير موضعه بيضلّ صاحبه.")
        if (all.isEmpty()) Q.emptyState(c, s, "مفيش اقتباسات محفوظة. ضيف أول واحد بالزر تحت.")

        all.reversed().forEach { o ->
            B4.hr(c, s, 6, 6)
            s.addView(B4.text(c, o.optString("text"), 14f, B4.ink(c), amiri = true).apply {
                setPadding(0, B4.dp(c, 4), 0, B4.dp(c, 4))
            })
            s.addView(B4.text(c, o.optString("ref") + " · " + o.optString("ts"), 11f, B4.emeraldInk(c), bold = true))
            if (o.optString("note").isNotBlank())
                s.addView(B4.text(c, o.optString("note"), 11.5f, B4.muted(c)).apply { setPadding(0, B4.dp(c, 3), 0, 0) })
            val acts = B4.hrow(c).apply { setPadding(0, B4.dp(c, 6), 0, 0) }
            acts.addView(B4.text(c, "نسخ", 11.5f, B4.ink(c), bold = true).apply {
                background = B4.rounded(c, B4.soft(c), 10); setPadding(B4.dp(c, 10), B4.dp(c, 5), B4.dp(c, 10), B4.dp(c, 5))
                isClickable = true
                setOnClickListener { Q2.copy(requireContext(), o.optString("text") + " — " + o.optString("ref")) }
            })
            B4.addW(acts, B4.text(c, "مشاركة", 11.5f, B4.ink(c), bold = true).apply {
                background = B4.rounded(c, B4.soft(c), 10); setPadding(B4.dp(c, 10), B4.dp(c, 5), B4.dp(c, 10), B4.dp(c, 5))
                isClickable = true
                setOnClickListener { Q2.share(requireContext(), "اقتباس", o.optString("text") + "\n" + o.optString("ref")) }
            }, 1f)
            B4.addW(acts, B4.text(c, "حذف", 11.5f, B4.bad(c), bold = true).apply {
                background = B4.rounded(c, B4.soft(c), 10); setPadding(B4.dp(c, 10), B4.dp(c, 5), B4.dp(c, 10), B4.dp(c, 5))
                isClickable = true
                setOnClickListener {
                    Q2.confirm(requireContext(), "تحذف الاقتباس؟") {
                        Q2.store(requireContext(), "q03").remove(o.optString("id")); reload()
                    }
                }
            }, 1f)
            s.addView(acts)
        }

        col.addView(B4.button(c, "اقتباس جديد") { askNew() })
        val how = Q.section(c, col, "التحديد من شاشة القراءة", "محتاج ربط", "⚑")
        Q.note(c, how, "التحديد بالضغط المطوّل جوّه المصحف لسه مش مربوط بالشاشة دي: بيحتاج سطرين في MushafFragment (ملف مش ملفي). الدالة الجاهزة للربط: Q3Quote.save(ctx, text, sura, ayah, note).")
    }

    private fun askNew() {
        val c = requireContext()
        Q2.ask(c, "اقتباس جديد", listOf("النص" to "", "رقم السورة" to "", "رقم الآية" to "", "ملاحظة" to ""), setOf(1, 2)) { v ->
            val sura = com.daftari.app.U.parseInt(v[1]) ?: 0
            val ayah = com.daftari.app.U.parseInt(v[2]) ?: 0
            if (v[0].isBlank()) { Q2.say(c, "نص فاضي", "اكتب النص المقتبس أول."); return@ask }
            // ٢٣ ديسمبر ٢٠٢٦ — التحقق من `Qa003Select` (وحدة مقيسة) بدل شرط مكتوب في الشاشة.
            val bad = Qa003Select.validate(sura, ayah)
            if (bad != null) {
                Q2.say(c, "موضع غير صحيح", bad + " الاقتباس من غير موضعه بيضلّ.")
                return@ask
            }
            Q3Quote.save(c, v[0], sura, ayah, v[3]); reload()
        }
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "الاقتباسات", "تحديد وحفظ")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- QURAN-04
/**
 * دفتر الأسرة: مهام · مناسبات · مشتريات · ميزانية · قراءة · حفظ.
 *
 * الستة أقسام في دفتر واحد، وكل قسم بياخد حقوله: المهام والمناسبات تاريخ،
 * المشتريات والميزانية مبلغ، والقراءة والحفظ صفحات/مقاطع. الإجماليات محسوبة.
 */
class Quran04 : Fragment() {
    private lateinit var col: LinearLayout
    private var sec = 0
    private val secs = listOf("مهام", "مناسبات", "مشتريات", "ميزانية", "قراءة", "حفظ")

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val all = Q2.store(c, "q04").list()
        val name = secs[sec]
        val mine = all.filter { it.optString("kind") == name }

        val s = Q.section(c, col, "دفتر الأسرة", "ستة أقسام في دفتر واحد", "▤")
        Q.kv(c, s, "القسم", name, bold = true, color = B4.emeraldInk(c))
        Q.kv(c, s, "عناصر القسم", Q2.c(c, mine), bold = true)
        Q.kv(c, s, "إجمالي الدفتر", Q2.c(c, all))
        if (name == "ميزانية" || name == "مشتريات") {
            var sum = 0.0
            mine.forEach { sum += Q.num(it.optString("amount")) }
            Q.kv(c, s, "الإجمالي", Q.money(c, sum), bold = true, color = B4.emeraldInk(c))
        }
        if (name == "قراءة" || name == "حفظ") {
            var pages = 0
            mine.forEach { pages += Q.num(it.optString("amount")).toInt() }
            Q.kv(c, s, "الصفحات/المقاطع", Q2.n(c, pages), bold = true, color = B4.emeraldInk(c))
        }
        s.addView(Q2.chipsRow(c, secs, sec) { sec = it; reload() })

        val list = Q.section(c, col, name, "اللي في القسم ده", "☰")
        if (mine.isEmpty()) Q.emptyState(c, list, "مفيش عناصر في القسم ده.")
        mine.forEach { o ->
            B4.hr(c, list, 4, 4)
            val r = B4.hrow(c)
            val box = LinearLayout(c).apply {
                orientation = LinearLayout.VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            }
            box.addView(B4.text(c, o.optString("title"), 13.5f, B4.ink(c), bold = true))
            val sub = ArrayList<String>()
            if (o.optString("when").isNotBlank()) sub.add(o.optString("when"))
            if (o.optString("amount").isNotBlank()) sub.add(Q.money(c, Q.num(o.optString("amount"))))
            if (o.optString("note").isNotBlank()) sub.add(o.optString("note"))
            if (sub.isNotEmpty()) box.addView(B4.text(c, sub.joinToString(" · "), 11f, B4.muted(c)))
            r.addView(box, LinearLayout.LayoutParams(0, -2, 1f))
            r.addView(B4.text(c, if (o.optBoolean("done")) "تم" else "حذف", 11.5f,
                if (o.optBoolean("done")) B4.ok(c) else B4.bad(c), bold = true).apply {
                isClickable = true
                setOnClickListener {
                    if (o.optBoolean("done")) {
                        Q2.confirm(requireContext(), "تحذف العنصر؟") {
                            Q2.store(requireContext(), "q04").remove(o.optString("id")); reload()
                        }
                    } else {
                        Q2.store(requireContext(), "q04").update(o.optString("id")) { it.put("done", true) }; reload()
                    }
                }
            })
            list.addView(r)
        }
        col.addView(B4.button(c, "إضافة إلى " + name) { askAdd(name) })
        B4.footer(c, col, "الدفتر محلي على الجهاز — بيتزامن مع النسخة الاحتياطية")
    }

    private fun askAdd(name: String) {
        val c = requireContext()
        val fields = when (name) {
            "مهام", "مناسبات" -> listOf("العنوان" to "", "التاريخ (سنة-شهر-يوم)" to "", "ملاحظة" to "")
            "مشتريات", "ميزانية" -> listOf("البيان" to "", "المبلغ" to "", "ملاحظة" to "")
            else -> listOf("البيان" to "", "الصفحات/المقاطع" to "", "ملاحظة" to "")
        }
        val numeric: Set<Int> = if (name == "مشتريات" || name == "ميزانية" || name == "قراءة" || name == "حفظ") setOf(1) else emptySet()
        Q2.ask(c, "إضافة · " + name, fields, numeric) { v ->
            if (v[0].isBlank()) { Q2.say(c, "بيان فاضي", "اكتب البيان الأول."); return@ask }
            Q2.store(c, "q04").add(
                Q2.o(
                    "kind" to name, "title" to v[0],
                    "when" to if (name == "مهام" || name == "مناسبات") v[1] else "",
                    "amount" to if (name != "مهام" && name != "مناسبات") v[1] else "",
                    "note" to v[2], "done" to false, "ts" to Q2.today()
                )
            )
            reload()
        }
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "دفتر الأسرة", "مهام · مناسبات · مشتريات · ميزانية · قراءة · حفظ")
        col = c0; reload(); return sv
    }
}
// ---------------------------------------------------------------- QURAN-05
/**
 * مؤقت التركيز وجلسات الدراسة/القراءة/الحفظ/المراجعة.
 *
 * المؤقت بيعدّ بالثانية على الخيط الرئيسي بـHandler، والجلسة بتتحفظ لما تخلص
 * (نوع + ثواني + يوم). الإجماليات من الجلسات المحفوظة، مش من عدّاد في الذاكرة.
 */
class Quran05 : Fragment() {
    private lateinit var col: LinearLayout
    private var kind = 0
    private val kinds = listOf("دراسة", "قراءة", "حفظ", "مراجعة")
    private val h = android.os.Handler(android.os.Looper.getMainLooper())
    private var running = false
    // ٢١ ديسمبر ٢٠٢٦ — الحساب بالملي ثانية في `Qa005Timer`: الإيقاف كان بيقرّب لثانية
    // كاملة فتضيع كسور كل مرة، والساعة لما ترجع لورا كانت بتخلي المؤقت سالب.
    private var baseMs = 0L
    private var startedAt = 0L
    private var clock: android.widget.TextView? = null

    private fun elapsed(): Long =
        Qa005Timer.elapsedMs(baseMs, startedAt, System.currentTimeMillis(), running)

    private fun tick() {
        val tv = clock ?: return
        tv.text = Q2.t(tv.context, Qa005Timer.format(elapsed()))
    }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val all = Q2.store(c, "q05").list()
        val today = Q2.today()
        val todayList = all.filter { it.optString("day") == today }
        var todaySec = 0L
        todayList.forEach { todaySec += Q.num(it.optString("sec")).toLong() }
        val days = all.map { it.optString("day") }.toSet()

        val s = Q.section(c, col, "مؤقت التركيز", "جلسة واحدة بتركيز واحد", "◷")
        val clockView = B4.text(c, Q2.t(c, "00:00"), 40f, B4.emeraldInk(c), bold = true).apply {
            gravity = android.view.Gravity.CENTER
            setPadding(0, B4.dp(c, 10), 0, B4.dp(c, 10))
        }
        clock = clockView
        s.addView(clockView)
        s.addView(Q2.chipsRow(c, kinds, kind) { kind = it; reload() })
        val row = B4.hrow(c).apply { setPadding(0, B4.dp(c, 10), 0, 0) }
        B4.addW(row, B4.button(c, if (running) "إيقاف مؤقت" else "ابدأ") {
            if (running) {
                baseMs = elapsed(); running = false; h.removeCallbacksAndMessages(null); reload()
            } else {
                startedAt = System.currentTimeMillis(); running = true; schedule(); reload()
            }
        }, 1f)
        B4.addW(row, B4.button(c, "إنهاء وتسجيل", filled = false) {
            val ms = elapsed()
            if (!Qa005Timer.saveable(ms)) { Q2.say(requireContext(), "جلسة قصيرة", "أقل من 5 ثواني مش جلسة. ابدأ من جديد."); return@button }
            Q2.store(requireContext(), "q05").add(
                Q2.o("kind" to kinds[kind], "sec" to Qa005Timer.savedSeconds(ms), "day" to Q2.today())
            )
            running = false; baseMs = 0L; startedAt = 0L; h.removeCallbacksAndMessages(null); reload()
        }, 1f)
        s.addView(row)

        val stat = Q.section(c, col, "إحصاءات", "من الجلسات المحفوظة", "▦")
        Q.kv(c, stat, "جلسات النهارده", Q2.c(c, todayList), bold = true)
        Q.kv(c, stat, "دقايق النهارده", Q2.n(c, todaySec / 60), bold = true, color = B4.emeraldInk(c))
        Q.kv(c, stat, "إجمالي الجلسات", Q2.c(c, all), bold = true)
        Q.kv(c, stat, "سلسلة الأيام", Q2.n(c, Q2.streak(days)), bold = true, color = B4.emeraldInk(c))
        kinds.forEach { k ->
            var sec = 0L
            todayList.filter { it.optString("kind") == k }.forEach { sec += Q.num(it.optString("sec")).toLong() }
            Q.kv(c, stat, k, Q2.n(c, sec / 60) + " دقيقة")
        }

        val hist = Q.section(c, col, "آخر الجلسات", "أحدث 10", "☰")
        if (all.isEmpty()) Q.emptyState(c, hist, "مفيش جلسات بعد.")
        all.reversed().take(10).forEach { o ->
            B4.hr(c, hist, 3, 3)
            B4.row(c, hist, o.optString("kind"), o.optString("day"),
                B4.text(c, Q2.n(c, Q.num(o.optString("sec")).toLong() / 60) + " دقيقة", 12f, B4.ink(c), bold = true))
        }
        B4.footer(c, col, "المؤقت بيوقف لما تسيب الشاشة — الجلسة بتتحفظ بإنهاء صريح")
    }

    private fun schedule() {
        h.postDelayed(object : Runnable {
            override fun run() {
                if (!running) return
                tick()
                h.postDelayed(this, 1000L)
            }
        }, 1000L)
        tick()
    }

    override fun onDestroyView() {
        running = false
        h.removeCallbacksAndMessages(null)
        clock = null
        super.onDestroyView()
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "مؤقت التركيز", "دراسة · قراءة · حفظ · مراجعة")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- QURAN-10
/**
 * تصنيف البطاقات ومجموعات خاصة.
 *
 * المجموعات بتتسمّى من المستخدم، والبطاقة بتنتمي لمجموعة واحدة أو «بلا مجموعة».
 * البطاقة = وجه + ظهر. التصنيف بيحسب العدد في كل مجموعة.
 */
class Quran10 : Fragment() {
    private lateinit var col: LinearLayout
    private var group = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val groups = Q2.store(c, "q10g").list()
        val cards = Q2.store(c, "q10c").list()
        val names = ArrayList<String>()
        groups.forEach { names.add(it.optString("name")) }

        val s = Q.section(c, col, "مجموعاتي", "تصنيف البطاقات", "▤")
        Q.kv(c, s, "المجموعات", Q2.c(c, groups), bold = true)
        Q.kv(c, s, "البطاقات", Q2.c(c, cards), bold = true, color = B4.emeraldInk(c))
        val loose = cards.count { it.optString("group").isBlank() }
        Q.kv(c, s, "بلا مجموعة", Q2.n(c, loose))
        if (groups.isEmpty()) Q.emptyState(c, s, "مفيش مجموعات. اعمل مجموعة الأول.")
        groups.forEach { g ->
            B4.hr(c, s, 3, 3)
            val nm = g.optString("name")
            val cnt = cards.count { it.optString("group") == nm }
            Q2.tapRow(c, s, nm, if (nm == group) "معروضة تحت" else "اضغط للعرض", Q2.n(c, cnt), {
                group = if (group == nm) "" else nm; reload()
            })
        }
        col.addView(B4.button(c, "مجموعة جديدة") {
            Q2.ask(requireContext(), "مجموعة جديدة", listOf("اسم المجموعة" to "")) { v ->
                if (v[0].isBlank()) return@ask
                Q2.store(requireContext(), "q10g").add(Q2.o("name" to v[0])); reload()
            }
        })

        val title = if (group.isBlank()) "بلا مجموعة" else group
        val list = Q.section(c, col, title, "وجه · ظهر", "☰")
        val mine = cards.filter { it.optString("group") == group }
        if (mine.isEmpty()) Q.emptyState(c, list, "مفيش بطاقات هنا.")
        mine.forEach { o ->
            B4.hr(c, list, 4, 4)
            val r = B4.hrow(c)
            val box = LinearLayout(c).apply {
                orientation = LinearLayout.VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            }
            box.addView(B4.text(c, o.optString("front"), 13.5f, B4.ink(c), bold = true))
            box.addView(B4.text(c, o.optString("back"), 11.5f, B4.muted(c)))
            r.addView(box, LinearLayout.LayoutParams(0, -2, 1f))
            r.addView(B4.text(c, "حذف", 11.5f, B4.bad(c), bold = true).apply {
                isClickable = true
                setOnClickListener {
                    Q2.confirm(requireContext(), "تحذف البطاقة؟") {
                        Q2.store(requireContext(), "q10c").remove(o.optString("id")); reload()
                    }
                }
            })
            list.addView(r)
        }
        col.addView(B4.button(c, "بطاقة جديدة") {
            Q2.ask(requireContext(), "بطاقة جديدة", listOf("الوجه" to "", "الظهر" to "")) { v ->
                if (v[0].isBlank()) return@ask
                Q2.store(requireContext(), "q10c").add(Q2.o("group" to group, "front" to v[0], "back" to v[1]))
                reload()
            }
        })
        B4.footer(c, col, "المجموعات بتتفلتر فورًا — العدد من البطاقات نفسها")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "تصنيف البطاقات", "مجموعات خاصة")
        col = c0; reload(); return sv
    }
}
// ---------------------------------------------------------------- QURAN-13
/**
 * ١٠ أنواع اختبارات: قرآن · تجويد · عقيدة · حديث · فقه · سيرة · لغة · ثقافة · عامة · أطفال.
 *
 * **من أين تجي الأسئلة:** نوع «قرآن» بيتولّد من بيانات المصحف المضمّنة (عدد آيات كل سورة
 * وترتيبها) — إجابة كل سؤال محسوبة من الملف، مش مكتوبة بيدي. باقي التسعة أنواع محتاجة
 * بنك أسئلة بمصادره: الشاشة بتقرا البنك اللي المستخدم بيضيفه، وبتقول صريح إنه فاضي.
 * مش بنخترع سؤال في العقيدة ولا في السيرة.
 */
class Quran13 : Fragment() {
    private lateinit var col: LinearLayout
    private var type = 0
    private val types = listOf("قرآن", "تجويد", "عقيدة", "حديث", "فقه", "سيرة", "لغة", "ثقافة", "عامة", "أطفال")

    private class Item(val q: String, val opts: List<String>, val ok: Int, val src: String)

    // حالة الجولة
    private var items: List<Item> = emptyList()
    private var at = 0
    private var right = 0
    private var picked = -1
    private var over = false
    // ٢١ ديسمبر ٢٠٢٦ — «الوقت» و«مراجعة الغلط» كانوا بيتحفظوا وما بيتطبّقوش.
    private var roundStart = 0L
    private var ticker: android.os.Handler? = null
    private val wrongQs = ArrayList<Item>()

    private fun countSetting(c: Context): Int = W.get(c, "q14_count", "10").toIntOrNull() ?: 10
    private fun secsSetting(c: Context): Int = W.get(c, "q14_secs", "0").toIntOrNull() ?: 0
    private fun passSetting(c: Context): Int = W.get(c, "q14_pass", "50").toIntOrNull() ?: 50

    /** أسئلة القرآن: كل إجابة مقروءة من `SURA_AYAH_COUNTS`، والاختيارات من نفس الجدول. */
    private fun quranBank(c: Context, n: Int): List<Item> {
        val counts = com.daftari.app.quran.QuranDb.SURA_AYAH_COUNTS
        val out = ArrayList<Item>()
        for (i in counts.indices) {
            val okA = counts[i]
            val opts = LinkedHashSet<Int>()
            opts.add(okA)
            var k = 1
            while (opts.size < 4 && k < 40) {
                opts.add(counts[(i + k * 7) % counts.size]); k++
            }
            val shuffled = opts.toList().shuffled(kotlin.random.Random(i.toLong() * 31 + 5))
            out.add(
                Item(
                    "كم عدد آيات سورة " + Q2.suraName(i + 1) + "؟",
                    shuffled.map { Q2.n(c, it) }, shuffled.indexOf(okA),
                    "بيانات المصحف المضمّنة"
                )
            )
            val rankOpts = LinkedHashSet<Int>()
            rankOpts.add(i + 1)
            var j = 1
            while (rankOpts.size < 4 && j < 20) { rankOpts.add(((i + j * 3) % 114) + 1); j++ }
            val sh2 = rankOpts.toList().shuffled(kotlin.random.Random(i.toLong() * 17 + 3))
            out.add(
                Item(
                    "ما ترتيب سورة " + Q2.suraName(i + 1) + " في المصحف؟",
                    sh2.map { Q2.n(c, it) }, sh2.indexOf(i + 1),
                    "بيانات المصحف المضمّنة"
                )
            )
        }
        return out.shuffled(kotlin.random.Random(System.currentTimeMillis())).take(n)
    }

    /** بنك المستخدم لنوع معيّن — كل سؤال بمصدره. */
    private fun userBank(c: Context, name: String, n: Int): List<Item> {
        val out = ArrayList<Item>()
        Q2.store(c, "q13bank").list().filter { it.optString("type") == name }.forEach { o ->
            val opts = listOf(o.optString("o1"), o.optString("o2"), o.optString("o3"), o.optString("o4"))
            if (opts.any { it.isBlank() }) return@forEach
            out.add(Item(o.optString("q"), opts, o.optInt("ok", 0).coerceIn(0, 3), o.optString("src")))
        }
        return out.shuffled(kotlin.random.Random(System.currentTimeMillis())).take(n)
    }

    private fun start(c: Context) {
        val n = countSetting(c)
        val bank = if (type == 0) quranBank(c, n) else userBank(c, types[type], n)
        if (bank.isEmpty()) {
            Q2.say(c, "البنك فاضي", "مفيش أسئلة في النوع ده. أضف أسئلة بمصدرها، أو اختار نوع «قرآن» — أسئلته بتتولد من بيانات المصحف.")
            return
        }
        items = bank; at = 0; right = 0; picked = -1; over = false
        wrongQs.clear(); roundStart = System.currentTimeMillis()
        reload()
    }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val s = Q.section(c, col, "أنواع الاختبارات", "عشرة أنواع", "✎")
        Q.kv(c, s, "النوع المختار", types[type], bold = true, color = B4.emeraldInk(c))
        Q.kv(c, s, "الأسئلة", Q2.n(c, countSetting(c)))
        Q.kv(c, s, "الوقت", if (secsSetting(c) == 0) "بدون حد" else Q2.n(c, secsSetting(c)) + " ثانية")
        Q.kv(c, s, "النجاح من", Q2.n(c, passSetting(c)) + "%")
        s.addView(Q2.chipsRow(c, types, type) { type = it; items = emptyList(); over = false; reload() })
        col.addView(B4.button(c, "ابدأ الجولة") { start(c) })

        if (items.isEmpty()) {
            val how = Q.section(c, col, "البنك", "من أين تجي الأسئلة", "⚑")
            Q.note(c, how, "«قرآن»: الأسئلة بتتولد من عدد آيات السور وترتيبها في بيانات المصحف المضمّنة — مفيش سؤال مكتوب بيدي.")
            Q.note(c, how, "التسعة التانية: محتاجة بنك أسئلة بمصادره. البنك فاضي دلوقتي، والشاشة مش هتخترع سؤال في العقيدة أو السيرة.")
            col.addView(B4.button(c, "أضف سؤال للبنك", filled = false) { askAdd(c) })
        } else {
            val q = items[at]
            val card = Q.section(c, col, "السؤال", "سؤال " + Q2.n(c, at + 1) + " من " + Q2.c(c, items), "؟")
            card.addView(B4.text(c, q.q, 16f, B4.ink(c), bold = true).apply {
                setPadding(0, B4.dp(c, 8), 0, B4.dp(c, 8))
            })
            // ٢١ ديسمبر ٢٠٢٦ — عدّاد ظاهر: خيار «الوقت» كان في الإعدادات وما كانش بيتطبّق.
            val limit = secsSetting(c)
            if (limit > 0) {
                val tv = B4.text(c, "", 13f, B4.muted(c))
                card.addView(tv)
                startTicker(c, limit, tv)
            } else stopTicker()
            q.opts.forEachIndexed { i, opt ->
                val isOk = i == q.ok
                val col2 = when {
                    picked < 0 -> B4.ink(c)
                    isOk -> B4.ok(c)
                    i == picked -> B4.bad(c)
                    else -> B4.muted(c)
                }
                card.addView(B4.text(c, opt, 14f, col2, bold = isOk && picked >= 0).apply {
                    background = B4.rounded(c, B4.soft(c), 12)
                    setPadding(B4.dp(c, 12), B4.dp(c, 9), B4.dp(c, 12), B4.dp(c, 9))
                    isClickable = true
                    setOnClickListener {
                        if (picked >= 0) return@setOnClickListener
                        picked = i
                        if (isOk) right++ else wrongQs.add(q)
                        reload()
                    }
                }.also { v -> v.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) } })
            }
            if (picked >= 0) {
                Q.kv(c, card, "الإجابة", if (picked == q.ok) "صح" else "غلط", bold = true,
                    color = if (picked == q.ok) B4.ok(c) else B4.bad(c))
                if (W.get(c, "q14_ref", "1") != "0") Q.note(c, card, "المصدر: " + q.src)
                col.addView(B4.button(c, if (at + 1 < items.size) "السؤال اللي بعده" else "خلّص الجولة") {
                    if (at + 1 < items.size) { at++; picked = -1; reload() } else finish(c)
                })
            }
        }
        if (over) {
            val total = items.size
            // ٢١ ديسمبر ٢٠٢٦ — النسبة بتقريب نص-لفوق، والنجاح على عدد الإجابات المطلوب
            // (`Qa014Quiz`)، مش على النسبة المعروضة بعد التقريب لتحت.
            val pct = Qa014Quiz.percent(right, total)
            val passed = Qa014Quiz.isPass(right, total, passSetting(c))
            val res = Q.section(c, col, "النتيجة", "من الجولة الأخيرة", "★")
            Q.kv(c, res, "صح", Q2.n(c, right), bold = true, color = B4.ok(c))
            Q.kv(c, res, "من", Q2.n(c, total), bold = true)
            Q.kv(c, res, "النسبة", Q2.n(c, pct) + "%", bold = true, color = B4.emeraldInk(c))
            Q.kv(c, res, "المطلوب", Q2.n(c, Qa014Quiz.neededCorrect(total, passSetting(c))) + " صح من " + Q2.n(c, total), bold = true)
            if (W.get(c, "q14_review", "1") != "0") {
                if (wrongQs.isEmpty()) Q.note(c, res, "مفيش غلط في الجولة دي.")
                else {
                    Q.note(c, res, "راجع الغلط (" + Q2.n(c, wrongQs.size) + "):")
                    wrongQs.forEach { w ->
                        Q.note(c, res, "• " + w.q + " — الصح: " + w.opts[w.ok] + " · المصدر: " + w.src)
                    }
                }
            }
            Q.kv(c, res, "النجاح", if (passed) "ناجح" else "محتاج مراجعة", bold = true,
                color = if (passed) B4.ok(c) else B4.bad(c))
        }
        val log = Q.section(c, col, "السجل", "آخر الجولات", "☰")
        val hist = Q2.store(c, "q13log").list()
        if (hist.isEmpty()) Q.emptyState(c, log, "مفيش جولات مسجّلة.")
        hist.reversed().take(8).forEach { o ->
            B4.hr(c, log, 3, 3)
            B4.row(c, log, o.optString("type"), o.optString("day"),
                B4.text(c, Q2.n(c, o.optInt("right")) + "/" + Q2.n(c, o.optInt("total")), 12f, B4.ink(c), bold = true))
        }
        B4.footer(c, col, "الأسئلة من بيانات المصحف أو من بنكك — والإجابة الصح معلَّمة بمصدرها")
    }

    /** عدّاد ظاهر كل ثانية، ولما يخلص الوقت الجولة بتتقفل وبتتحسب. */
    private fun startTicker(c: Context, limitSec: Int, tv: android.widget.TextView) {
        stopTicker()
        val h = android.os.Handler(android.os.Looper.getMainLooper())
        ticker = h
        val run = object : Runnable {
            override fun run() {
                val el = ((System.currentTimeMillis() - roundStart) / 1000L).toInt()
                val left = Qa014Quiz.remainingSec(limitSec, el) ?: 0
                tv.text = Q2.t(tv.context, "الباقي " + Q2.n(tv.context, left) + " ثانية")
                if (Qa014Quiz.expired(limitSec, el)) { stopTicker(); finish(c); return }
                h.postDelayed(this, 1000L)
            }
        }
        h.post(run)
    }

    private fun stopTicker() {
        ticker?.removeCallbacksAndMessages(null)
        ticker = null
    }

    private fun finish(c: Context) {
        over = true
        stopTicker()
        // ٢١ ديسمبر ٢٠٢٦ — مفتاح «السجل» في خصائص الاختبار كان بيتحفظ وما بيتقراش،
        // فكل جولة كانت بتتسجل رغم إن المستخدم قافله.
        if (W.get(c, "q14_log", "1") != "0") {
            Q2.store(c, "q13log").add(Q2.o("type" to types[type], "right" to right, "total" to items.size, "day" to Q2.today()))
        }
        reload()
    }

    private fun askAdd(c: Context) {
        Q2.ask(c, "سؤال · " + types[type], listOf("السؤال" to "", "اختيار 1" to "", "اختيار 2" to "",
            "اختيار 3" to "", "اختيار 4" to "", "رقم الصح (1-4)" to "", "المصدر (إجباري)" to ""), setOf(5)) { v ->
            if (v[0].isBlank() || v[6].isBlank()) {
                Q2.say(c, "ناقص", "السؤال والمصدر إجباريين. سؤال من غير مصدر مابيدخلش البنك.")
                return@ask
            }
            val ok = (com.daftari.app.U.parseInt(v[5]) ?: 1) - 1
            Q2.store(c, "q13bank").add(
                Q2.o(
                    "type" to types[type], "q" to v[0], "o1" to v[1], "o2" to v[2], "o3" to v[3],
                    "o4" to v[4], "ok" to ok.coerceIn(0, 3), "src" to v[6]
                )
            )
            Q2.say(c, "اتحفظ", "السؤال دخل البنك بمصدره."); reload()
        }
    }

    override fun onDestroyView() {
        stopTicker()
        super.onDestroyView()
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "الاختبارات", "10 أنواع")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- QURAN-14
/** خصائص الاختبار: صعوبة · عدد · وقت · نسبة نجاح · مراجعة الغلط · التفسير · المرجع · السجل. */
class Quran14 : Fragment() {
    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val s = Q.section(c, col, "خصائص الاختبار", "بتتطبّق على شاشة الاختبارات", "⚙")
        val diffs = listOf("سهل", "متوسط", "صعب")
        val diff = W.get(c, "q14_diff", "متوسط")
        Q.kv(c, s, "الصعوبة", diff, bold = true, color = B4.emeraldInk(c))
        s.addView(Q2.chipsRow(c, diffs, diffs.indexOf(diff).coerceAtLeast(0)) {
            W.put(requireContext(), "q14_diff", diffs[it]); reload()
        })
        val counts = listOf(5, 10, 20, 30)
        val cnt = W.get(c, "q14_count", "10").toIntOrNull() ?: 10
        Q.kv(c, s, "عدد الأسئلة", Q2.n(c, cnt), bold = true)
        s.addView(Q2.chipsRow(c, counts.map { Q2.n(c, it) }, counts.indexOf(cnt).coerceAtLeast(0)) {
            W.put(requireContext(), "q14_count", counts[it].toString()); reload()
        })
        val secs = listOf(0, 300, 600, 900)
        val sec = W.get(c, "q14_secs", "0").toIntOrNull() ?: 0
        Q.kv(c, s, "الوقت", if (sec == 0) "بدون حد" else Q2.n(c, sec / 60) + " دقيقة", bold = true)
        s.addView(Q2.chipsRow(c, listOf("بدون", "5 د", "10 د", "15 د"), secs.indexOf(sec).coerceAtLeast(0)) {
            W.put(requireContext(), "q14_secs", secs[it].toString()); reload()
        })
        val pass = W.get(c, "q14_pass", "50").toIntOrNull() ?: 50
        Q.kv(c, s, "النجاح من", Q2.n(c, pass) + "%", bold = true)
        s.addView(Q2.chipsRow(c, listOf("50", "60", "70", "80"), listOf(50, 60, 70, 80).indexOf(pass).coerceAtLeast(0)) {
            W.put(requireContext(), "q14_pass", listOf(50, 60, 70, 80)[it].toString()); reload()
        })

        val t = Q.section(c, col, "المراجعة والشرح", "بتظهر بعد كل سؤال", "☑")
        toggle(c, t, "مراجعة الغلط", "q14_review", "بعد الجولة تتعرض الأسئلة الغلط مع الصح والمصدر")
        // ٢١ ديسمبر ٢٠٢٦ — «شرح الإجابة» اتشال: البنك مفيهوش نص شرح لكل سؤال، فالمفتاح
        // كان بيوعد بحاجة الشاشة ما تقدرش تعملها. اللي مش موجود ما بيتوعّدش بيه.
        Q.note(c, t, "شرح الإجابة مش في البنك (مفيش نص شرح لكل سؤال)، فالمفتاح اتشال بدل ما يفضل بيوعد.")
        toggle(c, t, "المرجع", "q14_ref", "مصدر كل سؤال يظهر تحت إجابته")
        toggle(c, t, "السجل", "q14_log", "كل جولة تتحفظ في سجل النتائج")

        val sum = Q.section(c, col, "الملخص", "اللي هيتطبّق", "▦")
        Q.kv(c, sum, "الجولة", Q2.n(c, cnt) + " سؤال · " + diff, bold = true)
        Q.kv(c, sum, "النجاح", Q2.n(c, pass) + "%", bold = true, color = B4.emeraldInk(c))
        Q.note(c, sum, "الشاشة دي بتكتب إعداداتها في نفس الملف اللي شاشة الاختبارات بتقرا منه.")
    }

    private fun toggle(c: Context, card: LinearLayout, title: String, key: String, sub: String) {
        val on = W.get(c, key, "1") != "0"
        B4.hr(c, card, 3, 3)
        Q2.tapRow(c, card, title, sub, if (on) "شغّال" else "مقفول", {
            W.put(requireContext(), key, if (on) "0" else "1"); reload()
        })
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "خصائص الاختبار", "صعوبة · عدد · وقت · نجاح")
        col = c0; reload(); return sv
    }
}
// ---------------------------------------------------------------- QURAN-15
/** مواعيد الدروس والحفظ والقراءة: جدول أسبوعي + الدرس الجاي محسوب من الوقت الحالي. */
class Quran15 : Fragment() {
    private lateinit var col: LinearLayout
    private val days = listOf("السبت", "الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة")

    /** فهرس اليوم في القايمة فوق: السبت ٠ (نفس ترتيب `Quran27`، مش ترتيب ISO). */
    private fun todayIdx(): Int = Qa015Schedule.dayIndex(java.time.LocalDate.now())

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val all = Q2.store(c, "q15").list()

        val s = Q.section(c, col, "الجدول الأسبوعي", "دروس · حفظ · قراءة", "▦")
        Q.kv(c, s, "المواعيد", Q2.c(c, all), bold = true, color = B4.emeraldInk(c))
        val byDay = HashMap<Int, MutableList<JSONObject>>()
        all.forEach { o ->
            val d = o.optInt("day", 0).coerceIn(0, 6)
            byDay.getOrPut(d) { ArrayList() }.add(o)
        }
        days.forEachIndexed { i, name ->
            val list = byDay[i] ?: return@forEachIndexed
            val line = ArrayList<String>()
            // ٢٣ ديسمبر ٢٠٢٦ — ترتيب رقمي: «8:30» كان بيجي بعد «20:00» بالترتيب النصي.
            list.sortedWith(compareBy { Qa015Schedule.minutesOfDay(it.optString("time")) ?: Int.MAX_VALUE })
                .forEach { line.add(it.optString("time") + " " + it.optString("subject")) }
            B4.hr(c, s, 3, 3)
            B4.row(c, s, name, line.joinToString(" · "),
                B4.text(c, if (i == todayIdx()) "النهارده" else "", 10.5f, B4.emeraldInk(c), bold = true))
        }
        if (all.isEmpty()) Q.emptyState(c, s, "مفيش مواعيد. ضيف أول موعد.")

        val next = Q.section(c, col, "الدرس الجاي", "محسوب من الساعة الحالية", "◷")
        val n = nextLesson(all)
        if (n == null) {
            Q.note(c, next, "مفيش موعد قادم في الأسبوع.")
        } else {
            val (whenTxt, o) = n
            Q.kv(c, next, "الدرس", o.optString("subject"), bold = true, color = B4.emeraldInk(c))
            Q.kv(c, next, "الوقت", whenTxt, bold = true)
            if (o.optString("place").isNotBlank()) Q.kv(c, next, "المكان", o.optString("place"))
        }

        val list = Q.section(c, col, "المواعيد", "احذف اللي مش محتاجه", "☰")
        all.forEach { o ->
            B4.hr(c, list, 3, 3)
            val r = B4.hrow(c)
            val box = LinearLayout(c).apply {
                orientation = LinearLayout.VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            }
            box.addView(B4.text(c, o.optString("subject"), 13.5f, B4.ink(c), bold = true))
            box.addView(B4.text(c, days[o.optInt("day", 0).coerceIn(0, 6)] + " · " + o.optString("time") +
                (if (o.optString("place").isNotBlank()) " · " + o.optString("place") else ""), 11f, B4.muted(c)))
            r.addView(box, LinearLayout.LayoutParams(0, -2, 1f))
            r.addView(B4.text(c, "حذف", 11.5f, B4.bad(c), bold = true).apply {
                isClickable = true
                setOnClickListener {
                    Q2.confirm(requireContext(), "تحذف الموعد؟") {
                        Q2.store(requireContext(), "q15").remove(o.optString("id")); reload()
                    }
                }
            })
            list.addView(r)
        }
        col.addView(B4.button(c, "موعد جديد") { askAdd(c) })
        B4.footer(c, col, "الترتيب: السبت أول الأسبوع (نفس ترتيب باقي الشاشات)")
    }

    private fun nextLesson(all: List<JSONObject>): Pair<String, JSONObject>? {
        if (all.isEmpty()) return null
        // ٢٣ ديسمبر ٢٠٢٦ — الحساب في `Qa015Schedule`: الوقت غير الصالح بيرجع `null`
        // بدل ما يتخطّى بصمت، والنتيجة أقرب موعد حقيقي.
        val now = java.time.LocalDateTime.now()
        var best: Pair<java.time.LocalDateTime, JSONObject>? = null
        for (o in all) {
            val at = Qa015Schedule.nextOccurrence(now, o.optInt("day", 0), o.optString("time")) ?: continue
            if (best == null || at.isBefore(best!!.first)) best = at to o
        }
        val b = best ?: return null
        val d = b.first
        val txt = Qa015Schedule.DAY_NAMES[Qa015Schedule.dayIndex(d.toLocalDate())] + " " +
            Q2.t(requireContext(), String.format(java.util.Locale.US, "%02d:%02d", d.hour, d.minute))
        return txt to b.second
    }

    private fun askAdd(c: Context) {
        Q2.ask(c, "موعد جديد", listOf("الدرس/الورد" to "", "اليوم (1 السبت … 7 الجمعة)" to "",
            "الساعة (20:30)" to "", "المكان" to ""), setOf(1)) { v ->
            if (v[0].isBlank()) return@ask
            val d = (com.daftari.app.U.parseInt(v[1]) ?: 1) - 1
            // ٢٣ ديسمبر ٢٠٢٦ — الوقت بيتحقق ويتطبّع قبل التخزين؛ «25:99» كان بيتحفظ
            // وبعدين بيتحصر بصمت لـ23:59، فالموعد المعروض مش المحسوب.
            val rawTime = v[2].ifBlank { "20:00" }
            val time = Qa015Schedule.normalize(rawTime)
            if (time == null) {
                Q2.say(c, "وقت غير صحيح", "اكتب الوقت بصيغة 20:30 — الساعة من 0 لـ23 والدقيقة من 0 لـ59.")
                return@ask
            }
            Q2.store(c, "q15").add(
                Q2.o("subject" to v[0], "day" to d.coerceIn(0, 6), "time" to time, "place" to v[3])
            )
            reload()
        }
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "مواعيد الدروس", "دروس · حفظ · قراءة")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- QURAN-16
/**
 * إنجازات القراءة والحفظ والمراجعة وإكمال الكتب والدورات والمسارات والاختبارات.
 *
 * كل وسام ليه هدف رقمي، والتقدّم محسوب من السجلات اللي المستخدم بيسجّلها بنفسه في
 * التطبيق (جلسات، اقتباسات، اختبارات، مواعيد). مفيش رقم مزوّق: الوسام بيتفتح لما
 * العدّاد يوصل الهدف فعلًا.
 */
class Quran16 : Fragment() {
    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val sessions = Q2.store(c, "q05").list()
        val quotes = Q2.store(c, "q03").list()
        val quizzes = Q2.store(c, "q13log").list()
        val lessons = Q2.store(c, "q15").list()
        val goals = Q2.store(c, "q84").list()
        val days = sessions.map { it.optString("day") }.toSet()

        val s = Q.section(c, col, "إنجازاتي", "كل وسام ليه هدف رقمي", "★")
        Q.kv(c, s, "جلسات مسجّلة", Q2.c(c, sessions), bold = true)
        Q.kv(c, s, "سلسلة الأيام", Q2.n(c, Qa016Badges.streak(days, Q2.today())), bold = true, color = B4.emeraldInk(c))

        // ٢٣ ديسمبر ٢٠٢٦ — الفتح والتقدّم بقوا من `Qa016Badges`: شرط واحد، وبلا قسمة على صفر.
        val rows = listOf(
            Qa016Badges.Badge("read", "قارئ منتظم", "15 جلسة قراءة", sessions.count { it.optString("kind") == "قراءة" }, 15),
            Qa016Badges.Badge("hifz", "حافظ مجتهد", "20 جلسة حفظ", sessions.count { it.optString("kind") == "حفظ" }, 20),
            Qa016Badges.Badge("muraja", "مراجع وفي", "20 جلسة مراجعة", sessions.count { it.optString("kind") == "مراجعة" }, 20),
            Qa016Badges.Badge("streak", "مثابر", "سلسلة 7 أيام", Qa016Badges.streak(days, Q2.today()), 7),
            Qa016Badges.Badge("quotes", "مدوّن الفوائد", "10 اقتباسات محفوظة", quotes.size, 10),
            Qa016Badges.Badge("quiz", "ممتحن", "5 جولات اختبار", quizzes.size, 5),
            Qa016Badges.Badge("lessons", "طالب منتظم", "3 دروس في الجدول", lessons.size, 3),
            Qa016Badges.Badge("goal", "صاحب هدف", "هدف مكتمل واحد", goals.count { it.optBoolean("done") }, 1)
        )
        val grid = Q.section(c, col, "الأوسمة", "مفتوح / مقفول", "◫")
        rows.forEach { b ->
            B4.hr(c, grid, 3, 3)
            B4.row(c, grid, b.title, b.target,
                B4.text(c, if (b.unlocked) "مفتوح" else Q2.n(c, b.have) + "/" + Q2.n(c, b.need), 12f,
                    if (b.unlocked) B4.ok(c) else B4.muted(c), bold = true))
            grid.addView(B4.bar(c, b.progress, 5).apply {
                layoutParams = LinearLayout.LayoutParams(-1, B4.dp(c, 5)).apply { topMargin = B4.dp(c, 4) }
            })
        }
        // ٢٣ ديسمبر ٢٠٢٦ — **`q84` كان بيتقرا ومفيش حاجة بتكتبه**، فوسام «صاحب هدف» كان
        // مقفول للأبد (`goals.count { done }` على قايمة فاضية). القسم ده بيكتب المفتاح:
        // ضيف هدف، وعلّم عليه لما يخلص — والوسام بيتحسب من نفس البيانات.
        val goalsBox = Q.section(c, col, "أهدافي", "الهدف اللي بيخلص بيفتح وسام «صاحب هدف»", "◎")
        if (goals.isEmpty()) Q.emptyState(c, goalsBox, "مفيش أهداف لسه", "ضيف هدف واحد وامشِ عليه")
        goals.forEach { g ->
            B4.hr(c, goalsBox, 3, 3)
            Q2.tapRow(c, goalsBox, g.optString("title"),
                if (g.optBoolean("done")) "خلص ✓ — اضغط للرجوع" else "لسه — اضغط لما يخلص", "", {
                    Q2.store(c, "q84").update(g.optString("id")) { it.put("done", !it.optBoolean("done")) }
                    reload()
                })
        }
        goalsBox.addView(B4.button(c, "هدف جديد") { askGoal(c) })

        val openCount = Qa016Badges.unlockedCount(rows)
        val sum = Q.section(c, col, "الحصيلة", "المفتوح من الأوسمة", "▦")
        Q.kv(c, sum, "أوسمة مفتوحة", Q2.n(c, openCount) + " من " + Q2.c(c, rows), bold = true, color = B4.emeraldInk(c))
        Q.note(c, sum, "التقدّم بيتحسب من سجلاتك: الجلسات والاقتباسات والاختبارات والمواعيد. مفيش رقم بيتزوّد لوحده.")
        B4.footer(c, col, "الأوسمة محلية — مش ترتيب تنافسي ولا مشاركة")
    }

    /** كاتب `q84` — هدف واحد بسطر، والحالة (`done`) بتتغيّر بالضغط على السطر. */
    private fun askGoal(c: Context) {
        Q2.ask(c, "هدف جديد", listOf("الهدف" to ""), setOf(1)) { v ->
            if (v[0].isBlank()) { Q2.say(c, "هدف فاضي", "اكتب الهدف الأول."); return@ask }
            Q2.store(c, "q84").add(JSONObject().put("title", v[0].trim()).put("done", false).put("ts", Q2.today()))
            reload()
        }
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "الإنجازات", "قراءة · حفظ · مراجعة · اختبارات")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- QURAN-21
/** مركز المحتوى المفضل: آيات · أحاديث · كتب · دروس · فوائد · صفحات · اختبارات · خطط. */
class Quran21 : Fragment() {
    private lateinit var col: LinearLayout
    private var kind = 0
    private val kinds = listOf("آيات", "أحاديث", "كتب", "دروس", "فوائد", "صفحات", "اختبارات", "خطط")

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val all = Q2.store(c, "q21").list()
        val name = kinds[kind]
        val mine = all.filter { it.optString("kind") == name }

        val s = Q.section(c, col, "المفضلة", "ثمانية أنواع", "★")
        Q.kv(c, s, "النوع", name, bold = true, color = B4.emeraldInk(c))
        Q.kv(c, s, "في النوع", Q2.c(c, mine), bold = true)
        Q.kv(c, s, "الإجمالي", Q2.c(c, all))
        s.addView(Q2.chipsRow(c, kinds, kind) { kind = it; reload() })

        val list = Q.section(c, col, name, "اللي حفظته", "☰")
        if (mine.isEmpty()) Q.emptyState(c, list, "مفيش عناصر في النوع ده.")
        mine.forEach { o ->
            B4.hr(c, list, 4, 4)
            val r = B4.hrow(c)
            val box = LinearLayout(c).apply {
                orientation = LinearLayout.VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            }
            box.addView(B4.text(c, o.optString("title"), 13.5f, B4.ink(c), bold = true))
            if (o.optString("ref").isNotBlank()) box.addView(B4.text(c, o.optString("ref"), 11f, B4.emeraldInk(c)))
            if (o.optString("note").isNotBlank()) box.addView(B4.text(c, o.optString("note"), 11f, B4.muted(c)))
            r.addView(box, LinearLayout.LayoutParams(0, -2, 1f))
            r.addView(B4.text(c, "حذف", 11.5f, B4.bad(c), bold = true).apply {
                isClickable = true
                setOnClickListener {
                    Q2.confirm(requireContext(), "تحذف العنصر؟") {
                        Q2.store(requireContext(), "q21").remove(o.optString("id")); reload()
                    }
                }
            })
            list.addView(r)
        }
        col.addView(B4.button(c, "إضافة إلى " + name) {
            Q2.ask(requireContext(), "إضافة · " + name, listOf("العنوان" to "", "الموضع/المرجع" to "", "ملاحظة" to "")) { v ->
                if (v[0].isBlank()) return@ask
                Q2.store(requireContext(), "q21").add(
                    Q2.o("kind" to name, "title" to v[0], "ref" to v[1], "note" to v[2], "ts" to Q2.today())
                )
                reload()
            }
        })
        B4.footer(c, col, "المفضلة بتتفلتر بالنوع — والعدد من العناصر نفسها")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "المفضلة", "مركز المحتوى المفضل")
        col = c0; reload(); return sv
    }
}
