package com.daftari.app.tools

import android.app.AlertDialog
import android.content.Context
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import com.daftari.app.CrashGuard
import com.daftari.app.R
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.quran.JuzTable
import com.daftari.app.quran.QuranDb
import com.daftari.app.ui.design.Ui
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

object Hijri {
    /** (شهر 0-11، يوم) */
    fun fields(d: LocalDate): Pair<Int, Int> {
        // **مصدر واحد.** `IslamicCalendar()` الافتراضي جدولي وبيطلع يوم قبل أم القرى،
        // والشاشات دي بتغذّي القضاء والصيام والمواريث — فالتاريخ كان بيغيّر منطق الشاشة.
        // `U.hijriFields` بتحترم تصحيح الهلال اللي المستخدم بيختاره كمان.
        val (_, m, dd) = com.daftari.app.U.hijriFields(d)
        return (m - 1) to dd   // ٠..١١ زي ما الكود اللي بيستخدمها متوقع
    }
}

// ---------------- الميراث ----------------
class InheritScreen : ToolScreen() {
    override val screenTitle = "حاسبة المواريث"
    private var husband = false; private var wives = 0; private var father = false; private var mother = false; private var sons = 0; private var daughters = 0
    private var estate = ""
    private var showProof = false
    override fun render(ctx: Context, col: LinearLayout) {
        col.addView(Ui.muted(ctx, "تحسب هذه الشاشة الحالات البسيطة فقط: زوج أو زوجات، أب، أم، أبناء، بنات. لا تشمل الإخوة ولا الأجداد ولا أبناء الأبناء ولا غيرهم، فإن كان في الورثة أحد منهم فاسأل جهة مختصة. وهي مساعدة حسابية وليست فتوى."))
        val c = Ui.card(ctx)
        c.addView(Ui.heading(ctx, "الورثة"))
        c.addView(Ui.check(ctx, "زوج (المتوفاة امرأة)", husband) { husband = it; if (it) wives = 0; draw() })
        c.addView(stepper(ctx, "عدد الزوجات (المتوفى رجل)", wives, 0, 4) { wives = it; if (it > 0) husband = false; draw() })
        c.addView(Ui.check(ctx, "أب", father) { father = it })
        c.addView(Ui.check(ctx, "أم", mother) { mother = it })
        c.addView(stepper(ctx, "عدد الأبناء", sons, 0, 20) { sons = it })
        c.addView(stepper(ctx, "عدد البنات", daughters, 0, 20) { daughters = it })
        col.addView(c)
        col.addView(Ui.button(ctx, "احسب") { showProof = false; calc(ctx) })
        col.addView(Ui.button(ctx, "مبلغ التركة (اختياري)" + (if (estate.isNotBlank()) ": $estate" else "")) {
            form("مبلغ التركة بعد سداد الديون والوصية والتجهيز", listOf("المبلغ"), listOf(estate), numeric = setOf(0)) { estate = it[0]; draw() } })
        resultBox = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }; col.addView(resultBox)
    }
    private var resultBox: LinearLayout? = null
    private fun calc(ctx: Context) {
        val box = resultBox ?: return; box.removeAllViews()
        try {
            val r = Inherit.compute(Inherit.Input(husband, wives, father, mother, sons, daughters))
            val amt = estate.toDoubleOrNull()
            val card = Ui.card(ctx, true)
            card.addView(Ui.heading(ctx, "النتيجة"))
            var total = Frac.ZERO
            r.shares.forEach { s ->
                total = total + s.total
                val pct = String.format(java.util.Locale.ROOT, "%.2f", s.total.toDouble() * 100)
                var line = s.who + (if (s.count > 1) " (${s.count})" else "") + ": " + s.total.text() + "  =  " + pct + "%"
                if (amt != null) line += "  =  " + T.fmtMoney(amt * s.total.toDouble()) + (if (s.count > 1) " (لكل فرد " + T.fmtMoney(amt * s.each.toDouble()) + ")" else "")
                card.addView(Ui.body(ctx, line, 15f)); card.addView(Ui.muted(ctx, s.basis))
                card.addView(Ui.divider(ctx))
            }
            if (r.leftover > Frac.ZERO) card.addView(Ui.body(ctx, "باقٍ بلا وارث في هذه الحاسبة: " + r.leftover.text(), 14f))
            r.notes.forEach { card.addView(Ui.muted(ctx, it)) }
            card.addView(Ui.muted(ctx, "التحقق: مجموع الأنصبة = " + total.text() + (if (r.leftover > Frac.ZERO) " (والباقي مذكور أعلاه)" else "")))
            box.addView(card)
            box.addView(Ui.button(ctx, if (showProof) "إخفاء الأدلة" else "أدلة الفروض من القرآن (نص Tanzil)") { showProof = !showProof; calc(ctx) })
            if (showProof) {
                val p = Ui.card(ctx)
                p.addView(Ui.heading(ctx, "سورة النساء 11 و12 و176"))
                for ((a, b) in listOf(11 to 11, 12 to 12, 176 to 176)) {
                    val t = try { QuranDb.ayahs(ctx, 4).firstOrNull { it.first == a }?.second ?: "" } catch (e: Throwable) { "" }
                    if (t.isNotBlank()) p.addView(Ui.quran(ctx, "﴿$t﴾", 17f)).also { p.addView(Ui.divider(ctx)) }
                }
                p.addView(Ui.muted(ctx, "الأنصبة في هذه الشاشة محسوبة بقواعد الفرائض المعروفة عند أهل العلم (الفروض، التعصيب، العول، الرد، العمرية). لم نكتب شرحًا من عندنا. المصدر الشرعي للاعتماد: كتب الفرائض وأهل الاختصاص."))
                box.addView(p)
            }
        } catch (e: IllegalArgumentException) {
            box.addView(Ui.card(ctx).also { it.addView(Ui.body(ctx, e.message ?: "مدخلات غير صالحة", 15f)) })
        }
    }
}

// ---------------- دفتر الصدقات والديون ----------------
class LedgerScreen : ToolScreen() {
    private val hidden get() = arguments?.getBoolean("h") ?: false
    override val screenTitle get() = if (hidden) "خزانة الصدقة الخفية" else ToolTitles.LEDGER
    override fun needsLock() = hidden
    companion object {
        val TYPES = linkedMapOf("sadaqa" to "صدقة", "debt_me" to "دين لي عند غيري", "debt_owe" to "دين عليّ", "kaffara" to "كفارة", "nadhr" to "نذر")
        const val HIDDEN = "hidden"
        fun make(hidden: Boolean) = LedgerScreen().apply { arguments = android.os.Bundle().apply { putBoolean("h", hidden) } }
    }
    private fun store(ctx: Context) = T.Store(ctx, "ledger")
    override fun render(ctx: Context, col: LinearLayout) {
        val all = store(ctx).list().filter { (it.optString("type") == HIDDEN) == hidden }
        if (hidden) {
            col.addView(Ui.muted(ctx, "سجل خاص لا يظهر في بقية الدفتر ولا في تقرير الأسبوع باسمه. التذكير يظهر بلا تفاصيل. الدخول بقفل جهازك."))
            val rem = T.sp(ctx).getInt("hidden_rem", 0)
            col.addView(Ui.button(ctx, "تذكير الصدقة الخفية: " + arrayOf("بلا تذكير", "كل يوم 8 مساءً", "كل جمعة 8 مساءً")[rem]) {
                AlertDialog.Builder(ctx).setItems(arrayOf("بلا تذكير", "كل يوم 8 مساءً", "كل جمعة 8 مساءً")) { _, w ->
                    T.sp(ctx).edit().putInt("hidden_rem", w).apply(); ToolsScheduler.schedule(ctx); draw() }.show() })
        }
        col.addView(Ui.button(ctx, "+ إضافة") { add(ctx) })
        val sum = Ui.card(ctx, true)
        if (hidden) {
            val t = all.sumOf { it.optDouble("amount", 0.0) }
            sum.addView(Ui.heading(ctx, "مجموع ما سجّلته"))
            sum.addView(Ui.body(ctx, T.fmtMoney(t) + "   (" + all.size + " عملية)", 18f))
        } else {
            sum.addView(Ui.heading(ctx, "الإجمالي"))
            for ((k, n) in TYPES) {
                val l = all.filter { it.optString("type") == k }
                val t = l.sumOf { it.optDouble("amount", 0.0) }
                val open = l.filter { !it.optBoolean("done") }.sumOf { it.optDouble("amount", 0.0) }
                sum.addView(Ui.body(ctx, n + ": " + T.fmtMoney(t) + (if (k != "sadaqa") "  (المتبقي " + T.fmtMoney(open) + ")" else ""), 14f))
            }
        }
        col.addView(sum)
        if (all.isEmpty()) col.addView(Ui.muted(ctx, "لا شيء بعد. اضغط إضافة."))
        all.sortedByDescending { it.optString("date") }.forEach { e ->
            val typeName = if (hidden) "صدقة خفية" else TYPES[e.optString("type")] ?: ""
            val due = e.optString("due")
            val sub = typeName + " • " + T.fmtMoney(e.optDouble("amount", 0.0)) + (if (due.isNotBlank()) " • الموعد $due" else "") + " • " + e.optString("date") + (if (e.optBoolean("done")) " • ✓ تم" else "") +
                (if (e.optString("note").isNotBlank()) "\n" + e.optString("note") else "")
            col.addView(lineRow(ctx, e.optString("title").ifBlank { typeName }, sub, { act(ctx, e) }))
        }
    }
    private fun add(ctx: Context) {
        fun go(type: String) = form("إضافة", listOf("العنوان", "المبلغ", "الموعد (سنة-شهر-يوم، اختياري)", "ملاحظة"), numeric = setOf(1)) { v ->
            val due = v[2]
            if (due.isNotBlank()) try { LocalDate.parse(due) } catch (e: Exception) { T.toast(ctx, "صيغة الموعد: 2026-12-31"); return@form }
            store(ctx).add(JSONObject().put("type", type).put("title", if (hidden) "" else v[0]).put("amount", v[1].toDoubleOrNull() ?: 0.0).put("due", due).put("note", v[3]).put("done", false).put("date", T.today()))
            ToolsScheduler.schedule(ctx); draw()
        }
        if (hidden) go(HIDDEN) else AlertDialog.Builder(ctx).setTitle("النوع").setItems(TYPES.values.toTypedArray()) { _, w -> go(TYPES.keys.toList()[w]) }.show()
    }
    private fun act(ctx: Context, e: JSONObject) {
        val id = e.optString("id")
        AlertDialog.Builder(ctx).setItems(arrayOf(if (e.optBoolean("done")) "إلغاء علامة «تم»" else "تم", "حذف")) { _, w ->
            if (w == 0) { store(ctx).update(id) { it.put("done", !it.optBoolean("done")) }; if (!e.optBoolean("done")) T.logAction(ctx, "ledger") }
            else store(ctx).remove(id)
            ToolsScheduler.schedule(ctx); draw()
        }.show()
    }
}

// ---------------- الصيام والأيام الفاضلة ----------------
class FastScreen : ToolScreen() {
    override val screenTitle = "صيام التطوع والأيام الفاضلة"
    override fun render(ctx: Context, col: LinearLayout) {
        val ar = Prefs(ctx).arabicDigits
        val today = LocalDate.now()
        col.addView(Ui.muted(ctx, "تواريخ الأيام المعروفة محسوبة بالتقويم الهجري (أم القرى)، وقد يختلف يوم الرؤية الفعلي بيوم. لا نكتب فضائل من عندنا. ما لا يُصام (العيدان وأيام التشريق) نشير إليه بلا اقتراح."))
        val c = Ui.card(ctx, true); c.addView(Ui.heading(ctx, "الأيام الفاضلة القادمة"))
        for ((name, f) in listOf<Pair<String, (Pair<Int, Int>) -> Boolean>>(
            "بداية رمضان" to { h -> h.first == 8 && h.second == 1 }, "أول عشر ذي الحجة" to { h -> h.first == 11 && h.second == 1 },
            "يوم عرفة" to { h -> h.first == 11 && h.second == 9 }, "يوم عاشوراء" to { h -> h.first == 0 && h.second == 10 },
            // ٢٠ ديسمبر ٢٠٢٦ — ١٣ ذي الحجة من أيام التشريق (صيامها محرّم)، فمش «أول الأيام البيض».
            "أول الأيام البيض (13)" to { h -> com.daftari.app.prayer.FastDays.isWhiteDay(h.first, 13) })) {
            var d = today; var n = 0
            while (n < 400 && !f(Hijri.fields(d))) { d = d.plusDays(1); n++ }
            if (n < 400) c.addView(Ui.body(ctx, name + ": " + (if (n == 0) "اليوم" else if (n == 1) "غدًا" else "بعد $n يومًا") + "  (" + U.gregorian(d, ar) + ")", 14f))
        }
        col.addView(c)
        val log = T.Store(ctx, "fastlog")
        val done = com.daftari.app.data.FastLog.days(ctx)
        col.addView(Ui.card(ctx).also { s -> s.addView(Ui.heading(ctx, "سجلي")); s.addView(Ui.body(ctx, "أيام سجّلتُ صيامها: " + done.size + "   •   آخر 30 يومًا: " + done.count { runCatching { LocalDate.parse(it).isAfter(today.minusDays(31)) }.getOrDefault(false) }, 14f)) })
        col.addView(Ui.heading(ctx, "الأيام القادمة (اضغط على اليوم لتسجيل صيامه)"))
        for (i in 0 until 45) {
            val d = today.plusDays(i.toLong()); val day = FastPlan.labels(d, Hijri.fields(d))
            if (day.labels.isEmpty() && !day.banned) continue
            val iso = d.toString(); val on = iso in done
            val sub = if (day.banned) "لا يُصام هذا اليوم" else day.labels.joinToString("، ") + (if (on) "  ✓ سجّلتُ صيامه" else "")
            col.addView(lineRow(ctx, U.gregorian(d, ar) + "  •  " + U.hijri(d, ar), sub, if (day.banned) null else {
                { if (on) log.save(log.list().filter { it.optString("d") != iso }) else { log.add(JSONObject().put("d", iso)); T.logAction(ctx, "fast") }; draw() } }))
        }
    }
}

// ---------------- القضاء ----------------
class QadaScreen : ToolScreen() {
    override val screenTitle = "سجل القضاء"
    private fun st(ctx: Context): JSONObject = try { JSONObject(T.sp(ctx).getString("qada_state", "{}")!!) } catch (e: Exception) { JSONObject() }
    private fun save(ctx: Context, o: JSONObject) { T.sp(ctx).edit().putString("qada_state", o.toString()).apply() }
    override fun render(ctx: Context, col: LinearLayout) {
        val o = st(ctx)
        col.addView(Ui.muted(ctx, "سجّل عدد ما عليك من صلوات وأيام صيام، وقلّله كلما قضيت. الأعداد من إدخالك أنت. لا نحدّد لك حكمًا ولا عددًا؛ لحالتك الخاصة اسأل أهل العلم."))
        val cats = PrayerNames.FIVE + listOf("أيام الصيام")
        var total = 0
        cats.forEach { name ->
            val n = o.optInt(name, 0); total += n
            val c = Ui.card(ctx)
            c.addView(Ui.body(ctx, "$name: $n", 17f))
            val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(Ui.button(ctx, "قضيتُ واحدة") { if (n > 0) { o.put(name, n - 1); save(ctx, o); T.logAction(ctx, "qada"); draw() } }, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(Ui.button(ctx, "تعديل العدد") { form("عدد ما عليّ: $name", listOf("العدد"), listOf("$n"), numeric = setOf(0)) { v -> o.put(name, (v[0].toDoubleOrNull() ?: 0.0).toInt().coerceIn(0, 99999)); save(ctx, o); draw() } }, LinearLayout.LayoutParams(0, -2, 1f))
            c.addView(row); col.addView(c)
        }
        val per = o.optInt("perDay", 0)
        val p = Ui.card(ctx, true)
        p.addView(Ui.heading(ctx, "خطة السداد"))
        p.addView(Ui.body(ctx, "المتبقي الكلي: $total"))
        p.addView(Ui.button(ctx, "عدد ما أقضيه يوميًا: " + (if (per == 0) "لم أحدد" else "$per")) {
            form("كم تقضي كل يوم؟", listOf("العدد"), listOf("$per"), numeric = setOf(0)) { v -> o.put("perDay", (v[0].toDoubleOrNull() ?: 0.0).toInt().coerceIn(0, 999)); save(ctx, o); draw() } })
        if (per > 0 && total > 0) {
            val days = (total + per - 1) / per
            p.addView(Ui.body(ctx, "بهذا المعدّل تنتهي بعد نحو $days يومًا، أي في " + LocalDate.now().plusDays(days.toLong()), 14f))
        } else if (total == 0) p.addView(Ui.muted(ctx, "لا شيء عليك مسجّل."))
        col.addView(p)
    }
}
object PrayerNames { val FIVE = listOf("الفجر", "الظهر", "العصر", "المغرب", "العشاء") }

// ---------------- بطاقات المراجعة (لايتنر) ----------------
class CardsScreen : ToolScreen() {
    override val screenTitle = "بطاقات حفظ المتون"
    data class Card(val id: String, val group: String, val prompt: String, val answer: String)
    private var queue: MutableList<Card> = ArrayList(); private var shown = false; private var started = false; private var known = 0; private var total = 0
    private fun state(ctx: Context) = try { JSONObject(T.sp(ctx).getString("cards_state", "{}")!!) } catch (e: Exception) { JSONObject() }
    fun load(ctx: Context): List<Card> {
        val out = ArrayList<Card>()
        try {
            // من ملف المكتبة نفسه (مصدر واحد) — مش من arbaeen.json منفصل.
            when (val arb = com.daftari.app.library.Arbaeen.load(ctx)) {
                is com.daftari.app.library.Arbaeen.Load.Ok -> arb.items.forEachIndexed { i, it ->
                    out.add(Card("a$i", "الأربعون النووية", it.title + "\nابدأ الحديث: " + it.text.split(" ").take(7).joinToString(" ") + " …", it.text))
                }
                // المصدر مش موجود: كارت واحد بيقول السبب بدل ما الـ٤٢ كارت يختفوا في سكوت.
                is com.daftari.app.library.Arbaeen.Load.Missing -> out.add(
                    Card("a-missing", "الأربعون النووية", arb.reason, arb.reason)
                )
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
        try {
            val secs = JSONObject(ctx.assets.open("tuhfa.json").bufferedReader(Charsets.UTF_8).use { it.readText() }).getJSONArray("sections")
            for (s in 0 until secs.length()) { val so = secs.getJSONObject(s); val v = so.getJSONArray("verses")
                for (k in 0 until v.length()) { val p = v.getJSONArray(k); out.add(Card("t${s}_$k", "تحفة الأطفال: " + so.optString("title"), p.getString(0) + "  …", p.getString(0) + "\n" + p.getString(1))) } }
        } catch (e: Throwable) { CrashGuard.log(e) }
        return out
    }
    override fun render(ctx: Context, col: LinearLayout) {
        val st = state(ctx); val today = LocalDate.now()
        if (!started) {
            val all = load(ctx)
            val due = all.filter { val o = st.optJSONObject(it.id); o != null && !LocalDate.parse(o.getString("due")).isAfter(today) }
            val fresh = all.filter { st.optJSONObject(it.id) == null }.take(10)
            col.addView(Ui.muted(ctx, "تُعرض عليك بداية المتن فتحاول استحضار الباقي، ثم تكشف الإجابة وتقيّم نفسك. ما لم تحفظه يعود غدًا، وما حفظته يتباعد (1، 2، 4، 8، 16 يومًا). النصوص من الأربعين النووية وتحفة الأطفال (ويكي مصدر، CC BY-SA 4.0)."))
            val c = Ui.card(ctx, true); c.addView(Ui.heading(ctx, "اليوم")); c.addView(Ui.body(ctx, "للمراجعة: " + com.daftari.app.U.digits(due.size.toString()) + "   •   جديدة: " + com.daftari.app.U.digits("${fresh.size}") + "   •   في المجموع: " + com.daftari.app.U.digits("${all.size}") + " بطاقة"))
            col.addView(c)
            col.addView(Ui.button(ctx, "ابدأ الجلسة") { queue = (due + fresh).toMutableList(); total = queue.size; known = 0; started = true; shown = false; draw() })
            return
        }
        if (queue.isEmpty()) {
            col.addView(Ui.card(ctx, true).also { it.addView(Ui.heading(ctx, "انتهت الجلسة")); it.addView(Ui.body(ctx, "حفظتَ $known من $total في هذه الجلسة.")) })
            col.addView(Ui.button(ctx, "رجوع") { started = false; draw() }); return
        }
        val c = queue[0]
        val card = Ui.card(ctx, true)
        card.addView(Ui.muted(ctx, c.group + "   •   المتبقي " + queue.size))
        card.addView(Ui.body(ctx, if (shown) c.answer else c.prompt, 19f).also { it.setLineSpacing(0f, 1.3f) })
        col.addView(card)
        if (!shown) col.addView(Ui.button(ctx, "أظهر الإجابة") { shown = true; draw() })
        else {
            col.addView(Ui.button(ctx, "حفظتها") { grade(ctx, c, true) })
            col.addView(Ui.button(ctx, "ما حفظتها بعد") { grade(ctx, c, false) })
        }
    }
    private fun grade(ctx: Context, c: Card, ok: Boolean) {
        val st = state(ctx); val box = st.optJSONObject(c.id)?.optInt("box", 0) ?: 0
        st.put(c.id, JSONObject().put("box", Leitner.next(box, ok)).put("due", Leitner.due(LocalDate.now(), box, ok).toString()))
        T.sp(ctx).edit().putString("cards_state", st.toString()).apply()
        queue.removeAt(0); if (ok) known++ else queue.add(c)
        shown = false; if (ok) T.logAction(ctx, "cards"); draw()
    }
}

// ---------------- اختبار المصحف ----------------
class QuizScreen : ToolScreen() {
    override val screenTitle = "اختبر معلوماتك عن المصحف"
    private val rng = java.util.Random()
    private var q: QuizGen.Q? = null; private var n = 0; private var score = 0; private var picked = -1; private var running = false
    override fun render(ctx: Context, col: LinearLayout) {
        val best = T.sp(ctx).getInt("quiz_best", 0)
        if (!running) {
            col.addView(Ui.muted(ctx, "عشرة أسئلة تُولَّد من بيانات المصحف نفسها: عدد آيات السورة، وترتيبها، والجزء الذي تبدأ فيه. لا نملك بنك أسئلة شرعية موثّقًا، فلم نكتب أسئلة من عندنا. يمكنك إضافة أسئلة بنفسك من لوحة الإدارة."))
            col.addView(Ui.card(ctx, true).also { it.addView(Ui.body(ctx, "أفضل نتيجة لك: $best من 10", 16f)) })
            col.addView(Ui.button(ctx, "ابدأ") { running = true; n = 0; score = 0; next(); draw() }); return
        }
        val cur = q ?: return
        val c = Ui.card(ctx, true)
        c.addView(Ui.muted(ctx, "السؤال ${com.daftari.app.U.digits(n.toString())} من ${com.daftari.app.U.digits("10")}   •   الدرجة ${com.daftari.app.U.digits(score.toString())}"))
        c.addView(Ui.body(ctx, cur.text, 19f)); col.addView(c)
        cur.options.forEachIndexed { i, o ->
            val label = if (picked < 0) o else if (i == cur.answer) "✓ $o" else if (i == picked) "✗ $o" else o
            col.addView(Ui.button(ctx, label) { if (picked < 0) { picked = i; if (i == cur.answer) score++; draw() } })
        }
        if (picked >= 0) {
            col.addView(Ui.muted(ctx, cur.explain))
            col.addView(Ui.button(ctx, if (n >= 10) "النتيجة" else "التالي") {
                if (n >= 10) { running = false; if (score > best) T.sp(ctx).edit().putInt("quiz_best", score).apply(); T.logAction(ctx, "quiz"); T.toast(ctx, "نتيجتك $score من 10") } else next()
                draw() })
        }
    }
    private fun next() { n++; picked = -1; q = QuizGen.make(rng, QuranDb.SURA_NAMES, QuranDb.SURA_AYAH_COUNTS) { s -> JuzTable.juzOf(s, 1) } }
}
