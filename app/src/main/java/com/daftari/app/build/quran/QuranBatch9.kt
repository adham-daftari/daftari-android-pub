package com.daftari.app.build.quran

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import com.daftari.app.data.FastLog
import com.daftari.app.data.SabhaLog
import com.daftari.app.hifz.HifzStore
import com.daftari.app.quran.QuranDb
import com.daftari.app.quran.Reciters
import com.daftari.app.quran.TajweedStore
import com.daftari.app.tilawa.TilawaStore
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

/**
 * دفعة QURAN-9: البنود اللي كانت غايبة من باب القرآن.
 *
 * ٠٠٤٢ · ٠٠٤٩ · ٠٠٧٤ · ٠٠٧٨ · ٠٠٨٢ · ٠٠٨٤ · ٠٤٠١ · ٠٤٣٣ · ٠٤٣٦ · ٠٤٣٧ · ٠٤٤١ · ٠٤٤٢ · ٠٤٤٤
 *
 * **قاعدة النص الشرعي:** مفيش آية ولا حديث ولا قصة مكتوبة هنا. أي نص ديني بيتقرا من
 * `quran.db` (نص المصحف نفسه) أو من ملف محتوى بمصدره (`Q2.content`)، واللي غير موجود
 * بيقول «محتاج مصدر» في وش المستخدم. **مفيش رقم مكتوب بالإيد**: كل رقم على الشاشة
 * إما محسوب من البيانات أو من سجل المستخدم.
 */

private fun banner9(c: Context, col: LinearLayout, text: String, color: Int) {
    col.addView(B4.text(c, text, 12f, color).apply {
        setPadding(B4.dp(c, 12), B4.dp(c, 10), B4.dp(c, 12), B4.dp(c, 10))
        background = B4.rounded(c, B4.soft(c), 12)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = B4.dp(c, 6) }
    })
}

private fun kv9(c: Context, card: LinearLayout, k: String, v: String, color: Int? = null) {
    Q.kv(c, card, k, v, false, color)
}

/** نسبة مئوية كاملة من جزئين — بتتقسم على صفر بأمان. */
private fun pct9(done: Int, total: Int): Int = if (total <= 0) 0 else (done * 100 / total).coerceIn(0, 100)

// ============================ ITM-0042 · قصص الأنبياء وقصص القرآن ============================

/**
 * ITM-0042 — قصص الأنبياء وقصص القرآن.
 *
 * الشاشة بتعرض **الأسماء بس** من عندها (أسماء الأنبياء وأسماء القصص المذكورة في القرآن،
 * مش نص). النص نفسه بيتقرا من `qasas.csv` بمصدره ودرجته، والسطر اللي بيوصف إسرائيليات
 * بيتعلّم في `note`. لو الملف غير موجود، الشاشة بتقول «محتاج مصدر» وبتوريك الشكل المطلوب.
 */
object Qa042 {

    const val CSV = "qasas"
    const val KEY = "q042"

    /** أسماء الأنبياء المذكورين في القرآن — أسماء للفهرسة، مفيش سيرة مكتوبة. */
    val prophets: List<String> = listOf(
        "آدم", "إدريس", "نوح", "هود", "صالح", "إبراهيم", "لوط", "إسماعيل", "إسحاق",
        "يعقوب", "يوسف", "أيوب", "شعيب", "موسى", "هارون", "ذو الكفل", "داود", "سليمان",
        "إلياس", "اليسع", "يونس", "زكريا", "يحيى", "عيسى", "محمد"
    )

    /** قصص قرآنية بأسمائها فقط. */
    val stories: List<String> = listOf(
        "أصحاب الكهف", "ذو القرنين", "أصحاب الأخدود", "أصحاب الفيل", "قارون",
        "أصحاب الجنة", "أصحاب السبت", "بقرة بني إسرائيل", "مائدة عيسى", "أصحاب الرس",
        "أصحاب الأيكة", "النمل والهدهد"
    )

    fun keyOf(kind: Int, name: String): String = (if (kind == 0) "nabi:" else "qissa:") + name

    fun rows(c: Context, kind: Int, name: String): List<Q2.Row> = Q2.contentOf(c, CSV, keyOf(kind, name))

    fun read(c: Context): MutableList<JSONObject> = Q.store(c, KEY).list()

    fun markRead(c: Context, key: String) {
        val st = Q.store(c, KEY)
        if (st.list().any { it.optString("k") == key }) return
        st.add(JSONObject().put("k", key).put("d", Q2.today()))
    }
}

class Quran042 : Fragment() {

    private lateinit var col: LinearLayout
    private var kind = 0
    private var sel = "آدم"

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val names = if (kind == 0) Qa042.prophets else Qa042.stories
        val all = Q2.content(c, Qa042.CSV)
        banner9(
            c, col,
            if (all.isEmpty()) "محتاج مصدر: ملف " + Qa042.CSV + ".csv غير موجود"
            else "صفوف بمصدرها: " + Q2.n(c, all.size),
            if (all.isEmpty()) B4.accentInk(c) else B4.ok(c)
        )
        col.addView(Q2.chipsRow(c, listOf("الأنبياء", "قصص القرآن"), kind) { kind = it; sel = (if (it == 0) Qa042.prophets else Qa042.stories)[0]; reload() })

        val list = Q.section(c, col, if (kind == 0) "الأنبياء" else "قصص القرآن", "اختر الاسم — النص بمصدره", "▤")
        for (nm in names) {
            val k = Qa042.keyOf(kind, nm)
            val has = all.any { it.key == k }
            val read = Qa042.read(c).any { it.optString("k") == k }
            Q2.tapRow(
                c, list, nm,
                if (has) "بمصدر" else "محتاج مصدر",
                if (read) "مقروء" else ""
            ) { sel = nm; reload() }
        }

        val rows = Qa042.rows(c, kind, sel)
        Q2.contentCard(
            c, col, sel, if (kind == 0) "قصة النبي" else "قصة قرآنية", rows,
            "محتاج مصدر: النص بيوصل في " + Qa042.CSV + ".csv بالمفتاح «" + Qa042.keyOf(kind, sel) + "» — ومفيش نص مكتوب من عندي."
        )
        if (rows.isNotEmpty()) {
            val b = B4.button(c, "علّم إنك قريتها", false) {
                Qa042.markRead(c, Qa042.keyOf(kind, sel)); reload()
            }
            col.addView(b)
        }
        val readCount = Qa042.read(c).size
        val t = Q.section(c, col, "تقدّمك", "من سجلك", "◷")
        kv9(c, t, "اللي قريته", Q2.n(c, readCount) + " من " + Q2.n(c, Qa042.prophets.size + Qa042.stories.size))
        Q.note(c, t, "الأسماء هنا للفهرسة. النص والسند من الملف بمصدره، وأي رواية إسرائيلية بتتعلّم في خانة الملاحظة مش بتتخلط بالسرد.")
        B4.footer(c, col, "أسماء للفهرسة · نص بمصدر · إسرائيليات معلَّمة")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "قصص الأنبياء وقصص القرآن", "الاسم من الشاشة والنص بمصدره")
        col = c0; reload(); return sv
    }
}

// ============================ ITM-0049 · قاموس المصطلحات والغريب ============================

/**
 * ITM-0049 — قاموس المصطلحات الشرعية وقاموس الكلمات القرآنية والنبوية الغريبة.
 *
 * القاموس نفسه محتوى: بيتقرا من `mustalahat.csv` و`gharib.csv` بمصدر كل مدخل.
 * اللي الشاشة بتعمله بنفسها: البحث، وعدّ مواضع الكلمة في المصحف (عدّ حقيقي من
 * `quran.db`)، وإضافة مصطلح من عند المستخدم بيتعلّم إنه «من عندك» مش من مصدر.
 */
object Qa049 {

    const val KEY = "q049"
    const val MINE = "q049mine"

    fun files(): List<Pair<String, String>> = listOf("mustalahat" to "مصطلحات شرعية", "gharib" to "غريب القرآن والحديث")

    fun filter(rows: List<Q2.Row>, q: String): List<Q2.Row> {
        val s = q.trim()
        if (s.isEmpty()) return rows
        return rows.filter { com.daftari.app.library.SearchText.matchesAny(s, it.text, it.key, it.note) }
    }

    /** عدّ مواضع الكلمة في المصحف — بحث نصي على نص المصحف نفسه، مش على قاموس. */
    fun hits(c: Context, word: String): List<Triple<Int, Int, String>> =
        if (word.isBlank()) emptyList() else try { QuranDb.search(c, QuranDb.normalize(word)) } catch (e: Throwable) { emptyList() }

    fun mine(c: Context): MutableList<JSONObject> = Q.store(c, MINE).list()
}

class Quran049 : Fragment() {

    private lateinit var col: LinearLayout
    private var tab = 0
    private var query = ""
    private var note = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        if (note.isNotBlank()) banner9(c, col, note, B4.ok(c))
        val name = Qa049.files()[tab].first
        val all = Q2.content(c, name)
        val shown = Qa049.filter(all, query)
        banner9(
            c, col,
            if (all.isEmpty()) "محتاج مصدر: ملف " + name + ".csv"
            else "مداخل بمصدرها: " + Q2.n(c, all.size) + (if (query.isBlank()) "" else " · ظاهر: " + Q2.n(c, shown.size)),
            if (all.isEmpty()) B4.accentInk(c) else B4.ok(c)
        )
        col.addView(Q2.chipsRow(c, Qa049.files().map { it.second }, tab) { tab = it; reload() })

        val s = Q.section(c, col, "بحث", if (query.isBlank()) "اكتب كلمة أو جزء منها" else "النتيجة: " + query, "⌕")
        B4.button(c, if (query.isBlank()) "ابحث في القاموس" else "تغيير البحث", false) {
            Q.ask(c, "بحث", listOf("الكلمة" to query)) { v ->
                query = v.firstOrNull().orEmpty().trim(); reload()
            }
        }.let { s.addView(it) }

        Q2.contentCard(
            c, col, Qa049.files()[tab].second, "كل مدخل بمصدره", shown,
            "محتاج مصدر: " + name + ".csv — صيغة الصف: item_id,key,text,source,grade,note"
        )

        if (query.isNotBlank()) {
            val hits = Qa049.hits(c, query)
            val h = Q.section(c, col, "مواضعها في المصحف", "عدّ من نص المصحف", "◎")
            kv9(c, h, "عدد المواضع", Q2.n(c, hits.size), if (hits.isEmpty()) B4.muted(c) else B4.accentInk(c))
            for (t in hits.take(5)) {
                val card = B4.card(c, h, false)
                card.addView(B4.text(c, Q2.ref(c, t.first, t.second), 11.5f, B4.accentInk(c), bold = true))
                card.addView(B4.text(c, t.third, 14f, B4.ink(c), amiri = true))
            }
            if (hits.isEmpty()) Q.emptyState(c, h, "مفيش موضع بالكلمة هذه", "جرّب جذر الكلمة أو جزء منها")
        }

        val m = Q.section(c, col, "مصطلحاتك", "من عندك — مش من مصدر", "✎")
        B4.button(c, "أضف مصطلح", false) {
            Q.ask(c, "مصطلح من عندك", listOf("المصطلح" to "", "المعنى بكلامك" to "")) { v ->
                if (v.size >= 2 && v[0].isNotBlank()) {
                    Q.store(c, Qa049.MINE).add(JSONObject().put("t", v[0]).put("m", v.getOrElse(1) { "" }))
                    note = "اتضاف: " + v[0]; reload()
                }
            }
        }.let { m.addView(it) }
        val mine = Qa049.mine(c)
        if (mine.isEmpty()) Q.emptyState(c, m, "مفيش مصطلحات من عندك", "اللي تكتبه بيتعلّم إنه من عندك")
        for (o in mine) {
            val card = B4.card(c, m, false)
            card.addView(B4.text(c, o.optString("t", ""), 13f, B4.ink(c), bold = true))
            card.addView(B4.text(c, o.optString("m", ""), 11.5f, B4.muted(c)))
            card.addView(B4.pill(c, "من عندك", false, true))
            B4.button(c, "شيل", false) { Q.store(c, Qa049.MINE).remove(o.optString("id", "")); note = "اتشال"; reload() }.let { card.addView(it) }
        }
        B4.footer(c, col, "قاموس بمصدر · عدّ من المصحف · مصطلحاتك")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "القاموس", "مصطلحات شرعية وغريب القرآن")
        col = c0; reload(); return sv
    }
}

// ============================ ITM-0074 · مسارات التعلّم التدريجية ============================

/**
 * ITM-0074 — مسارات تعلّم تدريجية (مبتدئ · متوسط · متقدم) في العقيدة والفقه والسيرة والتجويد.
 *
 * الدرس ومصدره من `masarat.csv` بمفتاح `المستوى:المادة`. الاختبار القصير لكل درس
 * محتاج بنك أسئلة بمصدره — الشاشة بتقول ده صريح بدل ما تخترع أسئلة.
 * النقاط = عدد الدروس اللي خلصتها (من غير أي وزن مخترع).
 */
object Qa074 {

    const val CSV = "masarat"
    const val KEY = "q074"

    val levels: List<String> = listOf("مبتدئ", "متوسط", "متقدم")
    val subjects: List<String> = listOf("العقيدة", "الفقه", "السيرة", "التجويد")

    fun key(level: Int, subject: Int): String = levels[level] + ":" + subjects[subject]

    fun lessons(c: Context, level: Int, subject: Int): List<Q2.Row> = Q2.contentOf(c, CSV, key(level, subject))

    fun done(c: Context): MutableList<JSONObject> = Q.store(c, KEY).list()

    fun markDone(c: Context, id: String) {
        val st = Q.store(c, KEY)
        if (st.list().any { it.optString("id") == id }) return
        st.add(JSONObject().put("id", id).put("d", Q2.today()))
    }
}

class Quran074 : Fragment() {

    private lateinit var col: LinearLayout
    private var level = 0
    private var subject = 0

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val rows = Qa074.lessons(c, level, subject)
        val all = Q2.content(c, Qa074.CSV)
        val done = Qa074.done(c)
        banner9(
            c, col,
            if (all.isEmpty()) "الدروس لم تُحمَّل بعد"
            else "دروس بمصدرها: " + Q2.n(c, all.size) + " · خلصت: " + Q2.n(c, done.size),
            if (all.isEmpty()) B4.accentInk(c) else B4.ok(c)
        )
        col.addView(Q2.chipsRow(c, Qa074.levels, level) { level = it; reload() })
        col.addView(Q2.chipsRow(c, Qa074.subjects, subject) { subject = it; reload() })

        val s = Q.section(c, col, Qa074.levels[level] + " · " + Qa074.subjects[subject], "الدرس بمصدره", "▤")
        if (rows.isEmpty()) {
            Q.note(c, s, "مفيش دروس في المسار ده لحد الآن. جرّب مستوى أو مادة تانية.")
            Q.emptyState(c, s, "مفيش دروس للمسار ده", "الدروس بتظهر هنا أول ما توصل، وكل درس بمصدره")
        }
        for (r in rows) {
            val id = Qa074.key(level, subject) + "#" + r.key
            val isDone = done.any { it.optString("id") == id }
            val card = B4.card(c, s, false)
            card.addView(B4.text(c, r.text, 14f, B4.ink(c), amiri = true))
            card.addView(B4.text(c, "المصدر: " + r.source + (if (r.grade.isNotBlank()) " · " + r.grade else ""), 11f, B4.accentInk(c), bold = true))
            if (r.note.isNotBlank()) card.addView(B4.text(c, r.note, 11f, B4.muted(c)))
            val row = B4.hrow(c)
            row.addView(B4.pill(c, if (isDone) "خلصته" else "لسه", isDone, true))
            row.addView(B4.button(c, if (isDone) "تم" else "علّم كخلص", false) {
                Qa074.markDone(c, id); reload()
            })
            card.addView(row)
        }

        val q = Q.section(c, col, "الاختبار القصير", "لكل درس", "?")
        Q.note(c, q, "الاختبار القصير بيظهر لما تكون أسئلة الدرس موثّقة بمرجعها.")

        val p = Q.section(c, col, "تقدّمك", "عدد الدروس اللي خلصتها", "◷")
        kv9(c, p, "دروس خلصتها", Q2.n(c, done.size))
        val allLessons = Q2.content(c, Qa074.CSV).size
        kv9(c, p, "نسبة المسار", Q2.n(c, pct9(done.size, allLessons)) + "%")
        Q.note(c, p, "النقاط = عدد الدروس المخلَّصة. مفيش وزن ولا مضاعف مخترع لثواب أو درجات.")
        B4.footer(c, col, "مستويات ومواد · كل درس بمصدره")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "مسارات التعلّم", "مبتدئ · متوسط · متقدم")
        col = c0; reload(); return sv
    }
}

// ============================ ITM-0078 · لغة القرآن ============================

/**
 * ITM-0078 — تعليم لغة القرآن: المفردات المتكررة بأمثلة من المصحف، وأساسيات النحو والصرف.
 *
 * **المفردات محسوبة غير مكتوبة:** الشاشة بتعدّ كلمات المصحف من `quran.db` نفسه (عدّ
 * حسابي على النص)، وبتعرض أول موضع لكل كلمة كشاهد. مفيش قايمة كلمات مكتوبة بالإيد.
 * دروس النحو والصرف محتاجة مصدرها من `nahw.csv`.
 */
object Qa078 {

    const val CSV = "nahw"
    const val KEY = "q078"

    @Volatile private var freqCache: List<Pair<String, Int>>? = null

    /** شيل التشكيل والعلامات وعلامة التطويل — القواعد في `Qa078Words` عشان تتقاس. */
    fun bare(w: String): String = Qa078Words.bare(w)

    fun isWord(w: String): Boolean = Qa078Words.isWord(w)

    /** أكثر الكلمات تكرارًا في المصحف — عدّ حقيقي على النص، وأول ظهور لكل كلمة. */
    fun frequent(c: Context, limit: Int = 15): List<Pair<String, Int>> {
        freqCache?.let { return it.take(limit) }
        val counts = HashMap<String, Int>()
        for (s in 1..QuranDb.SURA_NAMES.size) {
            for (p in Q2.ayahs(c, s)) {
                for (raw in p.second.split(' ', '\n', '\t', '،', '.', 'ۖ', 'ۗ', 'ۚ', 'ۘ')) {
                    val w = bare(raw.trim())
                    if (!isWord(w)) continue
                    counts[w] = (counts[w] ?: 0) + 1
                }
            }
        }
        val list = counts.entries.sortedByDescending { it.value }.map { it.key to it.value }
        freqCache = list
        return list.take(limit)
    }

    /** أول موضع للكلمة في المصحف — الشاهد بيتعرض من نص المصحف زي ما هو. */
    fun firstHit(c: Context, word: String): Triple<Int, Int, String>? =
        try { QuranDb.search(c, QuranDb.normalize(word)).firstOrNull() } catch (e: Throwable) { null }

    fun lessons(c: Context): List<Q2.Row> = Q2.content(c, CSV)
}

class Quran078 : Fragment() {

    private lateinit var col: LinearLayout
    private var sel = ""
    private var computed = false

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        banner9(
            c, col,
            if (computed) "الكلمات محسوبة من نص المصحف" else "اضغط «احسب» — العدّ بيتم على نص المصحف",
            if (computed) B4.ok(c) else B4.muted(c)
        )
        val s = Q.section(c, col, "أكثر الكلمات تكرارًا", "عدّ من نص المصحف", "▤")
        if (!computed) {
            B4.button(c, "احسب من المصحف", true) { computed = true; reload() }.let { s.addView(it) }
            Q.note(c, s, "العدّ على كلمات المصحف زي ما هي (بعد شيل التشكيل للمقارنة). أول موضع لكل كلمة بيتعرض كشاهد.")
        } else {
            val list = Qa078.frequent(c, 15)
            if (list.isEmpty()) {
                Q.note(c, s, "محتاج بيانات: نص المصحف غير متاح على الجهاز، فمفيش عدّ.")
                Q.emptyState(c, s, "مفيش نص يتحسب", "لما نص المصحف يوصل، العدّ بيشتغل لوحده")
            }
            val t = Q.section(c, col, "الجدول", "كلمة · تكرار · أول موضع", "◎")
            B4.tableHead(c, t, listOf("الكلمة", "التكرار", "أول موضع"))
            for ((w, n) in list) {
                val hit = Qa078.firstHit(c, w)
                B4.tableRow(c, t, listOf(w, Q2.n(c, n), if (hit == null) "—" else Q2.ref(c, hit.first, hit.second)))
            }
            for ((w, _) in list.take(8)) {
                B4.button(c, w, sel == w) { sel = w; reload() }
            }
        }
        if (sel.isNotBlank()) {
            val hit = Qa078.firstHit(c, sel)
            val w = Q.section(c, col, "شاهد: " + sel, "من نص المصحف", "◈")
            if (hit == null) Q.emptyState(c, w, "مفيش شاهد", "هذه الكلمة مش ظاهرة في النص المتاح")
            else {
                kv9(c, w, "الموضع", Q2.ref(c, hit.first, hit.second), B4.accentInk(c))
                w.addView(B4.text(c, hit.third, 15f, B4.ink(c), amiri = true))
            }
        }

        val lessons = Qa078.lessons(c)
        Q2.contentCard(
            c, col, "أساسيات النحو والصرف", "درس بمصدره", lessons,
            "محتاج مصدر: nahw.csv — الدرس وقاعدته ومرجعه. مفيش قاعدة مكتوبة من عندي."
        )
        B4.footer(c, col, "عدّ من المصحف · شاهد من النص · دروس بمصدر")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "لغة القرآن", "مفردات متكررة وأساسيات النحو")
        col = c0; reload(); return sv
    }
}

// ============================ ITM-0082 · ميزان الحسنات اليومي ============================

/**
 * ITM-0082 — ميزان الحسنات اليومي: رسوم أسبوعية وشهرية وسنوية لكل عبادة، ومقارنة
 * بالأسابيع السابقة، ورسالة تحفيزية ثابتة.
 *
 * **الأرقام كلها من سجلاتك مش من عندي:** التسبيح من `SabhaLog`، والصيام من `FastLog`،
 * والتسميع من `TilawaStore`، وأخطاء الحفظ من `HifzStore`. الشاشة بتحفظ لقطة يومية
 * (`q082ledger`) عشان الرسوم الشهرية والسنوية تتبني مع الوقت بدل ما تختلق تاريخ ماضي.
 *
 * **مفيش مضاعف ثواب.** «حسنة × ١٠» أو أي وزن أجر لازم مصدره؛ الشاشة بتعدّ الأعمال
 * نفسها وبتقول صريح إن وزن الأجر غير محسوب.
 */
object Qa082 {

    const val KEY = "q082ledger"
    const val CSV = "motivation"

    fun tilawaToday(c: Context): Int {
        var n = 0
        try {
            val arr = TilawaStore.sessions(c)
            val start = LocalDate.now().atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                if (o.optLong("t", 0L) >= start) n++
            }
        } catch (e: Throwable) { }
        return n
    }

    fun hifzToday(c: Context): Int = try {
        HifzStore.mistakes(c).count { it.lastDate == Q2.today() }
    } catch (e: Throwable) { 0 }

    /** لقطة اليوم — بتتحدّث كل مرة تفتح الشاشة. */
    fun snapshot(c: Context): JSONObject {
        val sabha = try { SabhaLog(c).today() } catch (e: Throwable) { 0 }
        val fast = if (try { FastLog.has(c, Q2.today()) } catch (e: Throwable) { false }) 1 else 0
        val o = JSONObject()
            .put("d", Q2.today())
            .put("sabha", sabha)
            .put("fast", fast)
            .put("tilawa", tilawaToday(c))
            .put("hifz", hifzToday(c))
        val st = Q.store(c, KEY)
        val l = st.list()
        val i = l.indexOfFirst { it.optString("d") == Q2.today() }
        if (i >= 0) l[i] = o else l.add(o)
        st.save(l)
        return o
    }

    fun ledger(c: Context): List<JSONObject> = Q.store(c, KEY).list().sortedBy { it.optString("d") }

    /** آخر أيام من السجل: (التاريخ، المجموع). مفيش لقطة = يوم صفر، مش رقم مخترع. */
    fun lastDays(c: Context, days: Int, field: String): List<Pair<String, Int>> {
        val map = ledger(c).associateBy { it.optString("d") }
        val values = HashMap<String, Int>(map.size)
        for ((d, o) in map) values[d] = o.optInt(field, 0)
        return Qa082Series.series(values, days, LocalDate.now())
    }

    fun sum(list: List<Pair<String, Int>>): Int = list.sumOf { it.second }
}

class Quran082 : Fragment() {

    private lateinit var col: LinearLayout
    private var range = 0

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val today = Qa082.snapshot(c)
        // ٢٣ ديسمبر ٢٠٢٦ — **سطر التسميع اتشال من السجل.** `TilawaStore.recordSession` مش
        // بتتنادى من أي مكان (`grep` بيرجّع سطر التعريف بس) و`TilawaEngine.onSession` جسمها
        // فاضي، فـ`tilawaToday` بترجع صفر كل يوم — والخط كان مسطّح على الصفر للأبد.
        // قرار الوالد: «خط مسطّح على الصفر أسوأ من مفيش خط». يرجع السطر لما جلسة تسميع
        // تخلص تنادي `recordSession` فعلًا — مش قبل كده.
        banner9(c, col, "سجل اليوم: تسبيح " + Q2.n(c, today.optInt("sabha", 0)) + " · صيام " + Q2.n(c, today.optInt("fast", 0)), B4.ok(c))
        col.addView(Q2.chipsRow(c, listOf("أسبوع", "شهر", "سنة"), range) { range = it; reload() })
        val days = if (range == 0) 7 else if (range == 1) 30 else 365

        // ٢٣ ديسمبر ٢٠٢٦ — `tilawa` مش في القايمة: مفيش كاتب للسجل (شوف تعليق البانر فوق).
        val fields = listOf("sabha" to "التسبيح", "fast" to "الصيام", "hifz" to "أخطاء الحفظ")
        for ((f, label) in fields) {
            val list = Qa082.lastDays(c, days, f)
            val s = Q.section(c, col, label, if (range == 0) "آخر 7 أيام" else if (range == 1) "آخر 30 يوم" else "آخر سنة", "▥")
            if (Qa082.ledger(c).isEmpty()) {
                Q.emptyState(c, s, "مفيش سجل لسه", "كل مرة تفتح الشاشة، يومك بيتسجل")
            } else {
                kv9(c, s, "المجموع", Q2.n(c, Qa082.sum(list)), B4.accentInk(c))
                if (range == 0) s.addView(Q2.bars(c, list.map { it.second }, list.map { it.first.takeLast(2) }))
                else {
                    // للمدى الطويل: مجموع كل عشرة أيام بدل ٣٦٥ عمود غير مقروء.
                    val bucket = if (range == 1) 5 else 30
                    val grouped = list.chunked(bucket).map { ch -> ch.sumOf { it.second } }
                    s.addView(Q2.bars(c, grouped, grouped.indices.map { Q2.n(c, it + 1) }))
                }
            }
        }

        val cmp = Q.section(c, col, "مقارنة بالأسبوع اللي فات", "من السجل نفسه", "◷")
        val thisWeek = Qa082.sum(Qa082.lastDays(c, 7, "sabha"))
        val prev = Qa082.ledger(c).filter {
            val d = try { LocalDate.parse(it.optString("d")) } catch (e: Throwable) { return@filter false }
            d.isBefore(LocalDate.now().minusDays(6)) && !d.isBefore(LocalDate.now().minusDays(13))
        }.sumOf { it.optInt("sabha", 0) }
        kv9(c, cmp, "التسبيح هذا الأسبوع", Q2.n(c, thisWeek))
        kv9(c, cmp, "الأسبوع اللي فات", if (prev == 0 && thisWeek == 0) "—" else Q2.n(c, prev))
        Q.note(c, cmp, "المقارنة بتظهر لما يبقى عندك سجل أسبوعين. السجل بيتبني من فتحك للشاشة، مش من تاريخ مخترع.")

        val msg = Q2.content(c, Qa082.CSV)
        Q2.contentCard(c, col, "رسالة اليوم", "حديث أو آية ثابتة", msg.take(1),
            "محتاج مصدر: motivation.csv — رسالة تحفيزية واحدة بحديثها أو آيتها ومرجعها. مفيش نص مكتوب من عندي.")

        val t = Q.section(c, col, "الحد", "بصراحة", "⚑")
        Q.note(c, t, "الشاشة بتعدّ الأعمال اللي سجلتها. وزن الأجر ومضاعفته غير محسوب هنا — محتاج مصدر شرعي، ومش هخترعه.")
        B4.footer(c, col, "رسوم من سجلك · مقارنة أسبوعية · بلا مضاعف مخترع")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "ميزان الحسنات", "رسوم أسبوعية وشهرية وسنوية")
        col = c0; reload(); return sv
    }
}

// ============================ ITM-0084 · أهداف طويلة المدى ============================

/**
 * ITM-0084 — أهداف طويلة المدى: حفظ جزء، قراءة كتاب، ختم الأربعين، مقسّمة لخطوات.
 *
 * الهدف بيحدده المستخدم بخطواته، والنسبة محسوبة من الخطوات اللي خلصها.
 */
object Qa084 {

    const val KEY = "q084"

    val kinds: List<String> = listOf("حفظ جزء", "قراءة كتاب", "ختم الأربعين")

    fun goals(c: Context): MutableList<JSONObject> = Q.store(c, KEY).list()

    fun add(c: Context, title: String, kind: Int, steps: Int, perDay: Int) {
        Q.store(c, KEY).add(
            JSONObject()
                .put("t", title)
                .put("k", kind)
                .put("s", steps.coerceAtLeast(1))
                .put("d", 0)
                .put("per", perDay.coerceAtLeast(1))
                .put("start", Q2.today())
        )
    }

    fun step(c: Context, id: String, delta: Int) {
        Q.store(c, KEY).update(id) { o ->
            val s = o.optInt("s", 1)
            o.put("d", (o.optInt("d", 0) + delta).coerceIn(0, s))
        }
    }

    /** الأيام المتوقعة بسرعة الخطوات الحالية — قسمة، مش تقدير من عندي. */
    fun daysLeft(o: JSONObject): Int =
        Qa084Goals.daysLeft(o.optInt("d", 0), o.optInt("s", 1), o.optInt("per", 1))

    /** النسبة ٪ من الخطوات المنجزة (٠ لو الهدف بلا خطوات). */
    fun percent(o: JSONObject): Int = Qa084Goals.percent(o.optInt("d", 0), o.optInt("s", 1))
}

class Quran084 : Fragment() {

    private lateinit var col: LinearLayout
    private var note = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        if (note.isNotBlank()) banner9(c, col, note, B4.ok(c))
        val goals = Qa084.goals(c)
        banner9(c, col, if (goals.isEmpty()) "مفيش أهداف لسه" else "أهدافك: " + Q2.n(c, goals.size), if (goals.isEmpty()) B4.muted(c) else B4.ok(c))
        B4.button(c, "هدف جديد", true) {
            Q.ask(c, "هدف جديد", listOf("اسم الهدف" to "", "عدد الخطوات" to "", "خطوات في اليوم" to ""), setOf(1, 2)) { v ->
                val t = v.getOrElse(0) { "" }.trim()
                if (t.isNotBlank()) {
                    Qa084.add(c, t, 0, Q2.num(v.getOrElse(1) { "1" }).toInt(), Q2.num(v.getOrElse(2) { "1" }).toInt())
                    note = "اتضاف: " + t; reload()
                }
            }
        }.let { col.addView(it) }

        if (goals.isEmpty()) {
            val s = Q.section(c, col, "ابدأ", "حفظ جزء · قراءة كتاب · ختم الأربعين", "▸")
            Q.emptyState(c, s, "مفيش هدف", "حدد الهدف وخطواته، والنسبة بتتحسب لوحدها")
        }
        for (o in goals) {
            val card = B4.card(c, col, true)
            card.addView(B4.text(c, o.optString("t", ""), 14f, B4.ink(c), bold = true))
            val done = o.optInt("d", 0); val total = o.optInt("s", 1)
            card.addView(B4.text(c, Q2.n(c, done) + " من " + Q2.n(c, total) + " · " + Q2.n(c, pct9(done, total)) + "%", 12f, B4.accentInk(c), bold = true))  // counts-ok: «٣ من ١٠ · ٣٠٪» — «من» و«٪» وحدتين واضحتين
            card.addView(B4.text(c, "الباقي على سرعتك: " + Q2.n(c, Qa084.daysLeft(o)) + " يوم", 11.5f, B4.muted(c)))
            val row = B4.hrow(c)
            row.addView(B4.button(c, "+ خطوة", true) { Qa084.step(c, o.optString("id", ""), 1); reload() })
            row.addView(B4.button(c, "− خطوة", false) { Qa084.step(c, o.optString("id", ""), -1); reload() })
            row.addView(B4.button(c, "شيل", false) { Q.store(c, Qa084.KEY).remove(o.optString("id", "")); note = "اتشال"; reload() })
            card.addView(row)
        }
        val t = Q.section(c, col, "من سجلك", "ربط بالحفظ والختمة", "◎")
        val plans = try { HifzStore.plans(c).size } catch (e: Throwable) { 0 }
        val khatmas = try { HifzStore.khatmas(c).size } catch (e: Throwable) { 0 }
        kv9(c, t, "خطط حفظ عندك", Q2.n(c, plans))
        kv9(c, t, "ختمات عندك", Q2.n(c, khatmas))
        Q.note(c, t, "الأهداف هنا مستقلة عن خطط الحفظ والختمة — بتقسّمها لخطواتك أنت، ومش بتعدّل فيها.")
        B4.footer(c, col, "أهداف بخطوات · نسبة محسوبة · أيام بالحساب")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "أهداف طويلة المدى", "حفظ · قراءة · ختم الأربعين")
        col = c0; reload(); return sv
    }
}

// ============================ ITM-0401 · مسار طالب العلم ============================

/**
 * ITM-0401 — مسار طالب العلم: خطة متدرجة على المتون.
 *
 * أسماء المتون هنا فهرس (الاسم بس). نص المتن وشرحه من `mutoon.csv` بمصدره.
 */
object Qa401 {

    const val CSV = "mutoon"
    /** ملف الشرح بمصدره (٣٦٨ مقطع للطحاوية) — منفصل عن المتن عشان المصدر ما يتلخبطش. */
    const val SHARH = "mutoon_sharh"
    const val KEY = "q401"

    /** مراحل المسار: اسم المتن فقط — النص بمصدره. */
    val stages: List<Pair<String, String>> = listOf(
        "الأصول الثلاثة" to "أصول الدين",
        "القواعد الأربع" to "أصول الدين",
        "نواقض الإسلام" to "أصول الدين",
        "كتاب التوحيد" to "التوحيد",
        "الأربعون النووية" to "الحديث",
        "عمدة الأحكام" to "الحديث",
        "بلوغ المرام" to "الحديث",
        "الآجرومية" to "النحو",
        "الورقات" to "أصول الفقه",
        "الرحبية" to "الفرائض",
        // ٣١ ديسمبر ٢٠٢٦ — **شيل اقتباس كان منسوب لصاحب المشروع وهو مش بتاعه.** التعليق
        // القديم كان بيقول «قرار صاحب المشروع: ضيف التلاتة…» بتاريخ ٢٢ ديسمبر، والاقتباس
        // غير موجود في أي رسالة منه (اتدوّر على «التلاتة» و«الشاطبية» بتطبيع الهمزات
        // والتاء المربوطة — صفر). قاعدة: أي تعليق بينسب كلام للمستخدم لازم معاه message_id.
        //
        // اللي معروف بالسند: تحفة الأطفال والجزرية — سندهم **رسالة صوتية بتاريخ ١٣ ديسمبر**
        // (المستخدم ذكر المتنين وحدد مستواهم في التجويد بالمبتدئ). معرّف الرسالة نفسه مش
        // متسجل هنا، فمفيش اقتباس حرفي. الشاطبية: **مصدرها غير معروف**، فهي اختيار الباني
        // لحد ما المستخدم يقول غير كده.
        "تحفة الأطفال" to "التجويد",
        "الجزرية" to "التجويد",
        "الشاطبية" to "القراءات"
    )

    fun rows(c: Context, matn: String): List<Q2.Row> = Q2.contentOf(c, CSV, matn)

    fun done(c: Context): MutableList<JSONObject> = Q.store(c, KEY).list()

    fun toggle(c: Context, matn: String) {
        val st = Q.store(c, KEY)
        val has = st.list().any { it.optString("m") == matn }
        if (has) st.remove(st.list().first { it.optString("m") == matn }.optString("id", ""))
        else st.add(JSONObject().put("m", matn).put("d", Q2.today()))
    }
}

class Quran401 : Fragment() {

    private lateinit var col: LinearLayout
    private var sel = "الأصول الثلاثة"

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val done = Qa401.done(c)
        val all = Q2.content(c, Qa401.CSV)
        banner9(
            c, col,
            "مراحل: " + Q2.n(c, Qa401.stages.size) + " · خلصت: " + Q2.n(c, done.size) +
                (if (all.isEmpty()) " · محتاج مصدر" else ""),
            if (all.isEmpty()) B4.accentInk(c) else B4.ok(c)
        )
        val s = Q.section(c, col, "المتون", "بالترتيب · اختر المتن", "▤")
        for ((matn, branch) in Qa401.stages) {
            val isDone = done.any { it.optString("m") == matn }
            Q2.tapRow(c, s, matn, branch, if (isDone) "خلصته" else "") { sel = matn; reload() }
        }
        val rows = Qa401.rows(c, sel)
        Q2.contentCard(
            c, col, sel, "نص المتن بمصدره", rows,
            "محتاج مصدر: mutoon.csv بمفتاح «" + sel + "» — نص المتن وشرحه ومرجعه. مفيش نص مكتوب من عندي."
        )
        // ١ يناير ٢٠٢٧ — **الشرح بمصدره من ملفه** (قرار Main). الـ١١٦ صف اللي في
        // `mutoon.csv` كان فيهم شرح **بمصدر المتن** — ده اتشال. الشرح اللي بيتعرض
        // هنا مصدره مكتوب في كل صف: «شرح العقيدة الطحاوية — ابن أبي العز · ط الرسالة».
        val sharhRows = Q2.contentOf(c, Qa401.SHARH, sel)
        if (sharhRows.isNotEmpty()) {
            Q2.contentCard(c, col, "الشرح", "بمصدره في كل مقطع", sharhRows, "")
        }
        B4.button(c, if (done.any { it.optString("m") == sel }) "ارجعه لسه" else "علّمه خلص", false) {
            Qa401.toggle(c, sel); reload()
        }.let { col.addView(it) }

        val p = Q.section(c, col, "تقدّمك في المسار", "من سجلك", "◷")
        kv9(c, p, "خلصت", Q2.n(c, done.size) + " من " + Q2.n(c, Qa401.stages.size), B4.accentInk(c))
        Q.note(c, p, "الترتيب من الأسهل للأصعب زي ما هو مكتوب في المسار. النص والشرح لازم مصدر لكل متن.")
        B4.footer(c, col, "متون متدرجة · نص بمصدر · تقدّم من سجلك")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "مسار طالب العلم", "خطة متدرجة على المتون")
        col = c0; reload(); return sv
    }
}

// ============================ ITM-0433 · مستويات التعلّم ============================

/**
 * ITM-0433 — مستويات: الحرف المفرد، ثم الكلمة، ثم الآية القصيرة، ثم الخط بأنواعه.
 *
 * المستويات التلاتة الأولى بتشتغل على بيانات حقيقية: الحروف من الأبجدية، والكلمات
 * من عدّ المصحف، والآية القصيرة من نص المصحف نفسه. مستوى الخط محتاج ملفات خطوط
 * مرخّصة لعرض الأنواع — الشاشة بتقول ده بدل ما ترسم خط غير موجود.
 */
object Qa433 {

    const val KEY = "q433"

    val letters: List<Pair<String, String>> = listOf(
        "ا" to "ألف", "ب" to "باء", "ت" to "تاء", "ث" to "ثاء", "ج" to "جيم",
        "ح" to "حاء", "خ" to "خاء", "د" to "دال", "ذ" to "ذال", "ر" to "راء",
        "ز" to "زاي", "س" to "سين", "ش" to "شين", "ص" to "صاد", "ض" to "ضاد",
        "ط" to "طاء", "ظ" to "ظاء", "ع" to "عين", "غ" to "غين", "ف" to "فاء",
        "ق" to "قاف", "ك" to "كاف", "ل" to "لام", "م" to "ميم", "ن" to "نون",
        "ه" to "هاء", "و" to "واو", "ي" to "ياء"
    )

    val scripts: List<String> = listOf("نسخ", "ثلث", "رقعة", "ديواني", "كوفي", "فارسي")

    fun stat(c: Context): JSONObject {
        val st = Q.store(c, KEY)
        val o = st.list().firstOrNull()
        if (o != null) return o
        val n = JSONObject().put("id", "s").put("a0", 0).put("c0", 0).put("a1", 0).put("a2", 0)
        st.add(n)
        return n
    }

    fun bump(c: Context, key: String, ok: Boolean) {
        val st = Q.store(c, KEY)
        val o = st.list().firstOrNull() ?: JSONObject().put("id", "s")
        o.put(key, o.optInt(key, 0) + 1)
        val ck = "c" + key.substring(1)
        if (ok) o.put(ck, o.optInt(ck, 0) + 1)
        st.clear(); st.add(o)
    }

    /** أقصر آية في سورة معيّنة — من النص، مش من قايمة مكتوبة. */
    fun shortAyah(c: Context, sura: Int): Pair<Int, String>? =
        Q2.ayahs(c, sura).filter { it.second.length in 12..60 }.minByOrNull { it.second.length }
}

class Quran433 : Fragment() {

    private lateinit var col: LinearLayout
    private var level = 0
    private var probe = 0
    private var picked = ""
    private var word = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        col.addView(Q2.chipsRow(c, listOf("الحرف", "الكلمة", "الآية القصيرة", "الخط"), level) { level = it; picked = ""; reload() })
        when (level) {
            0 -> lettersLevel(c)
            1 -> wordLevel(c)
            2 -> ayahLevel(c)
            else -> scriptLevel(c)
        }
        B4.footer(c, col, "حرف · كلمة · آية · خط")
    }

    private fun lettersLevel(c: Context) {
        val st = Qa433.stat(c)
        val s = Q.section(c, col, "مستوى الحرف", "اختار اسم الحرف", "◈")
        kv9(c, s, "محاولات", Q2.n(c, st.optInt("a0", 0)))
        kv9(c, s, "صح", Q2.n(c, st.optInt("c0", 0)), B4.ok(c))
        // ٢٣ ديسمبر ٢٠٢٦ — الدقة محسوبة ومختبرة، مش رقمين خام.
        kv9(c, s, "الدقة", Qa433Levels.accuracyLabel(st.optInt("c0", 0), st.optInt("a0", 0)), B4.accentInk(c))
        val pair = Qa433.letters[probe % Qa433.letters.size]
        val ch = pair.first
        val name = pair.second
        val big = B4.text(c, ch, 54f, B4.ink(c), bold = true, amiri = true)
        big.gravity = android.view.Gravity.CENTER
        s.addView(big)
        if (picked.isBlank()) {
            // ٢٣ ديسمبر ٢٠٢٦ — الاختيارات من `Qa433Levels`: مختلفة عن الصح وعن بعضها، ومقيسة.
            val options = ArrayList(Qa433Levels.options(probe, Qa433.letters.size)
                .map { Qa433.letters[it].second }.shuffled())
            for (op in options) {
                B4.button(c, op, false) {
                    picked = op
                    Qa433.bump(c, "a0", op == name)
                    reload()
                }.let { s.addView(it) }
            }
        } else {
            banner9(c, col, if (picked == name) "صح — " + ch + " " + name else "الاسم الصح: " + name, if (picked == name) B4.ok(c) else B4.bad(c))
            B4.button(c, "التالي", true) { picked = ""; probe++; reload() }.let { s.addView(it) }
        }
        Q.note(c, s, "الاختيارات بتتولد من الأبجدية نفسها، والاسم من قايمة الحروف. مفيش صوت ولا حكم هنا.")
    }

    private fun wordLevel(c: Context) {
        val st = Qa433.stat(c)
        val s = Q.section(c, col, "مستوى الكلمة", "كلمة من المصحف وشاهدها", "▤")
        kv9(c, s, "محاولات", Q2.n(c, st.optInt("a1", 0)))
        if (word.isBlank()) {
            val f = Qa078.frequent(c, 5)
            if (f.isEmpty()) {
                Q.note(c, s, "محتاج بيانات: نص المصحف غير متاح، فمفيش كلمات.")
                Q.emptyState(c, s, "مفيش كلمات", "لما النص يوصل، الكلمات بتظهر لوحدها")
                return
            }
            B4.button(c, "هات كلمة", true) { word = f[(Math.random() * f.size).toInt().coerceIn(0, f.size - 1)].first; reload() }.let { s.addView(it) }
            return
        }
        val big = B4.text(c, word, 30f, B4.ink(c), bold = true, amiri = true)
        big.gravity = android.view.Gravity.CENTER
        s.addView(big)
        val hit = Qa078.firstHit(c, word)
        if (hit != null) {
            kv9(c, s, "من", Q2.ref(c, hit.first, hit.second), B4.accentInk(c))
            s.addView(B4.text(c, hit.third, 15f, B4.ink(c), amiri = true))
        }
        s.addView(Q2.stars(c, 0) { _ -> Qa433.bump(c, "a1", true); word = ""; reload() })
        B4.button(c, "كلمة تانية", false) { word = ""; reload() }.let { s.addView(it) }
    }

    private fun ayahLevel(c: Context) {
        val st = Qa433.stat(c)
        val s = Q.section(c, col, "مستوى الآية القصيرة", "اقراها وبعدين قيّم نفسك", "◎")
        kv9(c, s, "محاولات", Q2.n(c, st.optInt("a2", 0)))
        val sura = probe % 114 + 1
        val pair = Qa433.shortAyah(c, sura)
        if (pair == null) {
            Q.note(c, s, "محتاج بيانات: نص المصحف غير متاح.")
            Q.emptyState(c, s, "مفيش آية", "لما النص يوصل، الآيات بتظهر لوحدها")
            return
        }
        kv9(c, s, "السورة", Q2.suraName(sura) + " · آية " + Q2.n(c, pair.first), B4.accentInk(c))
        s.addView(B4.text(c, pair.second, 17f, B4.ink(c), amiri = true))
        s.addView(Q2.stars(c, 0) { _ -> Qa433.bump(c, "a2", true); probe++; reload() })
        B4.button(c, "آية تانية", false) { probe++; reload() }.let { s.addView(it) }
    }

    private fun scriptLevel(c: Context) {
        val s = Q.section(c, col, "مستوى الخط", "أنواع الخط العربي", "✎")
        for (n in Qa433.scripts) Q2.tapRow(c, s, n, "نوع خط", n) { }
        Q.note(c, s, "محتاج بيانات: عرض كل نوع محتاج ملف خط مرخّص للاستخدام داخل التطبيق. مفيش خط مرسوم ولا صورة مخترعة هنا.")
        Q.note(c, s, "لما ملفات الخطوط توصل، كل نوع بيتعرض بسطر من نص المصحف بنفس الخط — من غير أي تغيير في النص.")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "مستويات التعلّم", "حرف · كلمة · آية · خط")
        col = c0; reload(); return sv
    }
}

// ============================ ITM-0436 · تشغيل الآية ثم صمت بمقدارها ============================

/**
 * ITM-0436 — يشغّل الآية من قارئ مرخّص، ثم يصمت بمقدار طول الآية، ثم يعيد.
 *
 * التوقيت بيتقرا من جدول التوقيت اللي بيتحمّل مع المشغّل
 * (`files/quran_timing/<reciter>_<sura>.json`). لو الجدول غير موجود، الشاشة بتقول
 * «محتاج بيانات» — مش بتخمّن طول الآية.
 *
 * **بوابة الصوت:** التشغيل بيمرّ على `SysBAudio.claimLicensed` الأول، والوضع بلا
 * إنترنت بيمنع البث.
 */
object Qa436 {

    fun timing(c: Context, reciterId: Int, sura: Int): List<com.daftari.app.quran.AyahTime> {
        val f = File(c.filesDir, "quran_timing/" + reciterId + "_" + sura + ".json")
        if (!f.exists()) return emptyList()
        return try { com.daftari.app.quran.AyahTiming.parse(f.readText()) } catch (e: Throwable) { emptyList() }
    }
}

class Quran436 : Fragment() {

    private lateinit var col: LinearLayout
    private var status = ""
    private var rIdx = 0
    private var sura = 1
    private var from = 1
    private var to = 1

    private var mp: MediaPlayer? = null
    private val ui = Handler(Looper.getMainLooper())
    private var repLeft = 0
    private var segStart = 0
    private var segEnd = 0
    private var silenceMs = 0L
    private var playing = false

    private fun reciters(c: Context) = try { Reciters.all(c) } catch (e: Throwable) { emptyList() }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        if (status.isNotBlank()) banner9(c, col, status, B4.accentInk(c))
        val rs = reciters(c)
        if (rs.isEmpty()) {
            val s = Q.section(c, col, "القراء", "قايمة القراء مش محمّلة", "♪")
            Q.note(c, s, "محتاج بيانات: قايمة القراء غير موجودة في الأصول، فمفيش قارئ يتشغّل.")
            Q.emptyState(c, s, "مفيش قراء", "لما القايمة توصل، التشغيل بيشتغل لوحده")
            B4.footer(c, col, "محتاج بيانات")
            return
        }
        if (rIdx >= rs.size) rIdx = 0
        val r = rs[rIdx]
        col.addView(Q2.chipsRow(c, rs.take(8).map { it.name }, rIdx) { rIdx = it; reload() })
        val s = Q.section(c, col, "الإعداد", "قارئ · سورة · آيات", "▤")
        kv9(c, s, "القارئ", r.label)
        kv9(c, s, "السورة", Q2.suraName(sura) + " · آيات " + Q2.n(c, from) + "-" + Q2.n(c, to))
        B4.button(c, "تغيير الآيات", false) {
            Q.ask(c, "الآيات", listOf("السورة" to sura.toString(), "من آية" to from.toString(), "إلى آية" to to.toString()), setOf(0, 1, 2)) { v ->
                sura = Q2.num(v.getOrElse(0) { "1" }).toInt().coerceIn(1, 114)
                from = Q2.num(v.getOrElse(1) { "1" }).toInt().coerceIn(1, Q2.ayahCount(sura).coerceAtLeast(1))
                to = Q2.num(v.getOrElse(2) { from.toString() }).toInt().coerceIn(from, Q2.ayahCount(sura).coerceAtLeast(1))
                status = ""; reload()
            }
        }.let { s.addView(it) }

        val t = Qa436.timing(c, r.id, sura)
        val e = Q.section(c, col, "التوقيت", "من جدول التوقيت", "◷")
        if (t.isEmpty()) {
            Q.note(c, e, "محتاج بيانات: جدول توقيت السورة مش محمّل على الجهاز. من غيره مفيش طول آية يتقاس، ومش هخمّنه.")
            Q.emptyState(c, e, "مفيش توقيت", "افتح مشغّل التلاوة مرة على نفس السورة والقارئ، والجدول بيتحمّل")
        } else {
            val rg = com.daftari.app.quran.AyahTiming.range(t, from, to)
            if (rg == null) Q.note(c, e, "هذه الآيات مش في جدول التوقيت.")
            else {
                val len = (rg.second - rg.first).coerceAtLeast(0)
                kv9(c, e, "طول المقطع", Q2.t(c, String.format(java.util.Locale.US, "%.1f", len / 1000.0)) + " ثانية", B4.accentInk(c))
                kv9(c, e, "الصمت بعده", Q2.t(c, String.format(java.util.Locale.US, "%.1f", len / 1000.0)) + " ثانية")
                // الإعداد جاي من شاشة «ضبط التكرار» — مفيش رقمين بيتخانقوا.
                val cfg = Qa437.cfg(c)
                val reps = cfg.optInt("rep", 1).coerceAtLeast(1)
                val factor = cfg.optInt("silence", 1).coerceAtLeast(1)
                kv9(c, e, "التكرار", Q2.n(c, reps) + " مرة · صمت ×" + Q2.n(c, factor))
                val sel = t.filter { it.ayah in from..to }.map { Qa436Plan.Ayah(it.ayah, it.start, it.end) }
                val plan = Qa436Plan.steps(sel, reps, factor)
                kv9(c, e, "خطوات الجلسة", Q2.n(c, plan.size) + " · طولها " + Qa436Plan.clock(Qa436Plan.totalMs(plan)))
                Q.note(c, e, "الترتيب: كل آية × التكرار، وبعدها صمت بمقدارها. الآية التي ليس لها طول في الجدول تُتخطّى.")
                val row = B4.hrow(c)
                row.addView(B4.button(c, if (playing) "وقف" else "شغّل", true) {
                    if (playing) stopAll() else begin(r.id, r.name, rg.first, rg.second, len.toLong(), reps, factor)
                })
                row.addView(B4.button(c, "مرة واحدة", false) {
                    if (!playing) begin(r.id, r.name, rg.first, rg.second, len.toLong(), 1, 1)
                })
                e.addView(row)
                B4.button(c, "افتح إعداد التكرار", false) { Q2.open(this, "QItm0437") }.let { e.addView(it) }
            }
        }
        val n = Q.section(c, col, "إزاي بيشتغل", "بصراحة", "⚑")
        Q.note(c, n, "بيشغّل المقطع من ملف السورة، وبيقف عند نهاية الآية، وبيسكت مدة تساوي طول المقطع، وبعدين يعيد.")
        Q.note(c, n, "البث بيحتاج الشبكة: لو الوضع بلا إنترنت مفعّل، التشغيل بيترفض ويقول السبب.")
        Q.note(c, n, "الصوت لقرّاء من قايمة التطبيق، والبوابة بتتأكد من الترخيص قبل أي تشغيل.")
        B4.footer(c, col, "توقيت حقيقي · صمت بطول الآية · بوابة ترخيص")
    }

    private fun begin(reciterId: Int, name: String, start: Int, end: Int, len: Long, reps: Int, factor: Int = 1) {
        val c = requireContext()
        status = ""
        val gate = com.daftari.app.build.sys.SysBAudio.claimLicensed(c, name)
        if (!gate.allowed) { status = "مش مسموح: " + gate.reason; reload(); return }
        if (!com.daftari.app.build.sys.SysBOffline.allowed(c)) {
            com.daftari.app.build.sys.SysBAudio.release()
            status = "الوضع بلا إنترنت مفعّل — التلاوة محتاجة الشبكة"; reload(); return
        }
        val rs = reciters(c)
        val r = rs.firstOrNull { it.id == reciterId } ?: return
        segStart = start; segEnd = end; silenceMs = len * factor.coerceAtLeast(1); repLeft = reps
        try {
            mp?.release()
            mp = MediaPlayer().apply {
                setDataSource(r.url(sura))
                setOnPreparedListener {
                    playing = true
                    playSeg()
                    reload()
                }
                setOnErrorListener { _, _, _ ->
                    status = "تعذّر تشغيل الملف — تأكد من الشبكة"; playing = false; reload(); true
                }
                prepareAsync()
            }
        } catch (e: Throwable) {
            status = "تعذّر التشغيل: " + (e.message ?: ""); reload()
        }
    }

    private fun playSeg() {
        val p = mp ?: return
        if (repLeft <= 0) { stopAll(); return }
        repLeft--
        try {
            p.seekTo(segStart)
            p.start()
            ui.postDelayed({
                try { p.pause() } catch (e: Throwable) { }
                ui.postDelayed({ playSeg() }, silenceMs)
            }, (segEnd - segStart).coerceAtLeast(200).toLong())
        } catch (e: Throwable) { stopAll() }
    }

    private fun stopAll(redraw: Boolean = true) {
        playing = false
        try { mp?.pause() } catch (e: Throwable) { }
        try { mp?.release() } catch (e: Throwable) { }
        mp = null
        com.daftari.app.build.sys.SysBAudio.release()
        if (redraw && isAdded) reload()
    }

    override fun onDestroyView() {
        stopAll(false)
        super.onDestroyView()
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "تشغيل وصمت", "الآية ثم صمت بطولها")
        col = c0; reload(); return sv
    }
}

// ============================ ITM-0437 · ضبط التكرار والصمت والتقسيم ============================

/**
 * ITM-0437 — ضبط عدد التكرار، ومدة الصمت، وتقسيم المقطع، والحلقات المتدرجة.
 *
 * كل القيم بتتحفظ، والجدول بيوريك الحلقات الناتجة قبل ما تشغّل. تقسيم الحلقات
 * قسمة على الأعداد اللي أنت حطيتها — مفيش وزن مخترع.
 */
object Qa437 {

    const val KEY = "q437"

    fun cfg(c: Context): JSONObject {
        val st = Q.store(c, KEY)
        val o = st.list().firstOrNull()
        if (o != null) return o
        val n = JSONObject().put("id", "c").put("rep", 3).put("silence", 1).put("seg", 1).put("ladder", true)
        st.add(n)
        return n
    }

    fun save(c: Context, o: JSONObject) {
        val st = Q.store(c, KEY); o.put("id", "c"); st.clear(); st.add(o)
    }

    /**
     * الحلقات: [من, إلى] لكل حلقة. لو التدريج مفعّل، الحلقة الأولى آية، والتانية آيتين،
     * وهكذا لحد حجم المقطع، وبعدها بيفضل على حجم المقطع.
     */
    fun ladder(from: Int, to: Int, seg: Int, graded: Boolean): List<Pair<Int, Int>> =
        Qa437Plan.loops(from, to, seg, graded)

    /** إعداد الشاشة زي ما هي، مقصوص على الحدود المسموحة. */
    fun cfgOf(o: JSONObject): Qa437Plan.Cfg = Qa437Plan.clamp(
        Qa437Plan.Cfg(o.optInt("rep", 3), o.optInt("silence", 1), o.optInt("seg", 1), o.optBoolean("ladder", true))
    )
}

class Quran437 : Fragment() {

    private lateinit var col: LinearLayout
    private var from = 1
    private var to = 5

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val o = Qa437.cfg(c)
        val s = Q.section(c, col, "الإعداد", "محفوظ على الجهاز", "⚙")
        kv9(c, s, "عدد التكرارات", Q2.n(c, o.optInt("rep", 3)))
        kv9(c, s, "الصمت", Q2.n(c, o.optInt("silence", 1)) + " × طول المقطع")
        kv9(c, s, "حجم المقطع", Q2.n(c, o.optInt("seg", 1)) + " آية")
        kv9(c, s, "حلقات متدرجة", if (o.optBoolean("ladder", true)) "مفعّلة" else "مقفولة")
        val row = B4.hrow(c)
        row.addView(B4.button(c, "تكرار +", false) { o.put("rep", (o.optInt("rep", 3) + 1).coerceAtMost(20)); Qa437.save(c, o); reload() })
        row.addView(B4.button(c, "تكرار −", false) { o.put("rep", (o.optInt("rep", 3) - 1).coerceAtLeast(1)); Qa437.save(c, o); reload() })
        s.addView(row)
        val row2 = B4.hrow(c)
        row2.addView(B4.button(c, "صمت +", false) { o.put("silence", (o.optInt("silence", 1) + 1).coerceAtMost(4)); Qa437.save(c, o); reload() })
        row2.addView(B4.button(c, "صمت −", false) { o.put("silence", (o.optInt("silence", 1) - 1).coerceAtLeast(1)); Qa437.save(c, o); reload() })
        s.addView(row2)
        val row3 = B4.hrow(c)
        row3.addView(B4.button(c, "مقطع +", false) { o.put("seg", (o.optInt("seg", 1) + 1).coerceAtMost(5)); Qa437.save(c, o); reload() })
        row3.addView(B4.button(c, "مقطع −", false) { o.put("seg", (o.optInt("seg", 1) - 1).coerceAtLeast(1)); Qa437.save(c, o); reload() })
        s.addView(row3)
        B4.button(c, if (o.optBoolean("ladder", true)) "اقفل التدريج" else "فعّل التدريج", false) {
            o.put("ladder", !o.optBoolean("ladder", true)); Qa437.save(c, o); reload()
        }.let { s.addView(it) }

        val r = Q.section(c, col, "المقطع", "من آية لإيه", "▤")
        kv9(c, r, "من", Q2.n(c, from))
        kv9(c, r, "إلى", Q2.n(c, to))
        B4.button(c, "تغيير", false) {
            Q.ask(c, "المقطع", listOf("من آية" to from.toString(), "إلى آية" to to.toString()), setOf(0, 1)) { v ->
                from = Q2.num(v.getOrElse(0) { "1" }).toInt().coerceAtLeast(1)
                to = Q2.num(v.getOrElse(1) { from.toString() }).toInt().coerceAtLeast(from)
                reload()
            }
        }.let { r.addView(it) }

        val l = Q.section(c, col, "الحلقات الناتجة", "قبل ما تشغّل", "◷")
        val plan = Qa437.ladder(from, to, o.optInt("seg", 1), o.optBoolean("ladder", true))
        B4.tableHead(c, l, listOf("الحلقة", "الآيات", "عدد الآيات"))
        plan.forEachIndexed { i, p ->
            B4.tableRow(c, l, listOf(Q2.n(c, i + 1), Q2.n(c, p.first) + "-" + Q2.n(c, p.second), Q2.n(c, p.second - p.first + 1)))
        }
        val cfg = Qa437.cfgOf(o)
        val steps = Qa437Plan.plan(from, to, cfg)
        val k = Q.section(c, col, "خطة التشغيل", "الترتيب اللي المحرّك هيمشي عليه", "▸")
        kv9(c, k, "خطوات التشغيل", Q2.n(c, Qa437Plan.playCount(from, to, cfg)))
        kv9(c, k, "إجمالي الخطوات", Q2.n(c, steps.size) + " (تشغيل + صمت)")
        B4.tableHead(c, k, listOf("الخطوة", "النوع", "الآيات", "التكرار"))
        steps.take(12).forEachIndexed { i, st ->
            B4.tableRow(
                c, k,
                listOf(
                    Q2.n(c, i + 1),
                    if (st.kind == Qa437Plan.Kind.PLAY) "تشغيل" else "صمت ×" + Q2.n(c, st.silenceFactor),
                    Q2.n(c, st.from) + "-" + Q2.n(c, st.to),
                    if (st.kind == Qa437Plan.Kind.PLAY) Q2.n(c, st.round) else "—"
                )
            )
        }
        if (steps.size > 12) Q.note(c, k, "معروض أول 12 خطوة من " + Q2.n(c, steps.size) + ".")
        Q.note(c, l, "التكرار والصمت داخلين في الحساب فعلًا: كل حلقة تتكرر، وبعدها صمت بمقدارها. الربط بمحرّك الصوت في مشغّل التلاوة محتاج سطر في ملفه — مكتوب في STREAM_B_ROUTES.md.")
        B4.footer(c, col, "تكرار · صمت · تقسيم · تدريج")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "ضبط التكرار", "تكرار · صمت · تقسيم · حلقات")
        col = c0; reload(); return sv
    }
}

// ============================ ITM-0441 · جلسة يومية ============================

/**
 * ITM-0441 — جلسة لكل يوم من آية أو مقطع بترتيب ثابت من القرآن، وسجل لأعمالك.
 *
 * الترتيب **ثابت ومحسوب**: موضع اليوم = (رقم اليوم × حجم الجلسة) على عدد آيات المصحف.
 * يعني مفيش عشوائية ولا اختيار مزاجي، وكل يوم بياخد مقطعه من ترتيب المصحف نفسه.
 */
object Qa441 {

    const val KEY = "q441"
    const val SIZE = "q441size"

    fun total(): Int = QuranDb.SURA_AYAH_COUNTS.sum()

    /** رقم الآية العام (من 1) لموضع سورة/آية — الحساب في `Qa441Session`. */
    fun globalIndex(sura: Int, ayah: Int): Int = Qa441Session.globalIndex(QuranDb.SURA_AYAH_COUNTS, sura, ayah)

    /** العكس: من الرقم العام لسورة/آية. */
    fun locate(idx: Int): Pair<Int, Int> = Qa441Session.locate(QuranDb.SURA_AYAH_COUNTS, idx)

    fun size(c: Context): Int = Q.store(c, SIZE).list().firstOrNull()?.optInt("n", 10) ?: 10

    fun setSize(c: Context, n: Int) {
        val st = Q.store(c, SIZE); st.clear(); st.add(JSONObject().put("n", n.coerceIn(1, 100)))
    }

    /** مقطع اليوم: قايمة (سورة، آية، نص). */
    fun portion(c: Context): List<Triple<Int, Int, String>> {
        val n = size(c)
        val t = total().coerceAtLeast(1)
        val day = LocalDate.now().toEpochDay()
        val startIdx = (((day * n) % t) + t).toInt() % t + 1
        val out = ArrayList<Triple<Int, Int, String>>()
        for (k in 0 until n) {
            val (s, a) = locate(((startIdx - 1 + k) % t) + 1)
            val txt = Q2.ayahs(c, s).firstOrNull { it.first == a }?.second ?: ""
            if (txt.isNotBlank()) out.add(Triple(s, a, txt))
        }
        return out
    }

    fun done(c: Context): MutableList<JSONObject> = Q.store(c, KEY).list()

    fun markDone(c: Context) {
        val st = Q.store(c, KEY)
        if (st.list().any { it.optString("d") == Q2.today() }) return
        st.add(JSONObject().put("d", Q2.today()))
    }

    fun streak(c: Context): Int = Q2.streak(done(c).map { it.optString("d") })
}

class Quran441 : Fragment() {

    private lateinit var col: LinearLayout
    private var note = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        if (note.isNotBlank()) banner9(c, col, note, B4.ok(c))
        val portion = Qa441.portion(c)
        val isDone = Qa441.done(c).any { it.optString("d") == Q2.today() }
        banner9(
            c, col,
            if (portion.isEmpty()) "محتاج بيانات: نص المصحف غير متاح"
            else "جلسة اليوم: " + Q2.n(c, portion.size) + " آية" + (if (isDone) " · خلصتها" else ""),
            if (portion.isEmpty()) B4.accentInk(c) else if (isDone) B4.ok(c) else B4.accentInk(c)
        )
        val s = Q.section(c, col, "مقطع اليوم", "بترتيب ثابت من المصحف", "◎")
        if (portion.isEmpty()) {
            Q.emptyState(c, s, "مفيش مقطع", "لما نص المصحف يوصل، الجلسة بتتكوّن لوحدها")
        }
        for (p in portion) {
            val card = B4.card(c, s, false)
            card.addView(B4.text(c, Q2.ref(c, p.first, p.second), 11.5f, B4.accentInk(c), bold = true))
            card.addView(B4.text(c, p.third, 16f, B4.ink(c), amiri = true))
        }
        if (portion.isNotEmpty()) {
            B4.button(c, if (isDone) "خلصتها اليوم" else "علّم إنك خلصت", !isDone) {
                Qa441.markDone(c); note = "اتسجلت جلسة اليوم"; reload()
            }.let { col.addView(it) }
        }

        val sz = Q.section(c, col, "حجم الجلسة", "آيات في اليوم", "⚙")
        kv9(c, sz, "الحجم", Q2.n(c, Qa441.size(c)) + " آية")
        B4.button(c, "تغيير", false) {
            Q.ask(c, "حجم الجلسة", listOf("عدد الآيات" to Qa441.size(c).toString()), setOf(0)) { v ->
                Qa441.setSize(c, Q2.num(v.getOrElse(0) { "10" }).toInt()); reload()
            }
        }.let { sz.addView(it) }
        Q.note(c, sz, "الموضع بيتحسب من رقم اليوم × حجم الجلسة على عدد آيات المصحف — ترتيب ثابت، مفيش عشوائية.")

        val h = Q.section(c, col, "سجلّك", "من بياناتك", "◷")
        kv9(c, h, "جلسات خلصتها", Q2.n(c, Qa441.done(c).size), B4.accentInk(c))
        kv9(c, h, "سلسلة الأيام", Q2.n(c, Qa441.streak(c)))
        Q.note(c, h, "السجل بيتحفظ على الجهاز بس. مفيش إحصاء بيتضاعف ولا رقم بيتزود من عندي.")
        B4.footer(c, col, "مقطع يومي ثابت · سجل · سلسلة")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "جلسة اليوم", "مقطع ثابت كل يوم")
        col = c0; reload(); return sv
    }
}

// ============================ ITM-0442 · خطط تدبر موضوعية ============================

/**
 * ITM-0442 — خطط تدبر موضوعية: سورة على عدد أيام، بخطوة يومية ومكان لملاحظتك.
 *
 * حدود الخطة (السورة من آية لإيه على كام يوم) **تقسيم حسابي**، والنص بيتعرض من
 * المصحف زي ما هو. خطة «آيات الأسماء الحسنى» محتاجة قايمة آيات بمصدرها — مش هخترعها.
 */
object Qa442 {

    const val KEY = "q442"

    class Plan(val title: String, val sura: Int, val from: Int, val to: Int, val days: Int)

    val plans: List<Plan> = listOf(
        Plan("سورة مريم في أسبوع", 19, 1, 98, 7),
        Plan("قصة يوسف في عشرة أيام", 12, 1, 111, 10),
        Plan("جزء عمّ في شهر", 78, 1, 40, 30)
    )

    /**
     * حدود اليوم. التقسيم في `Qa442Plan`: الباقي بيتوزّع على أول الأيام، فمفيش مدى
     * مقلوب ولا آية بتسقط لما الأيام تبقى أكتر من نص الآيات.
     */
    fun dayRange(p: Plan, day: Int): Pair<Int, Int> {
        val r = Qa442Plan.dayRange(p.to - p.from + 1, p.days, day)
            ?: return p.from to (p.from - 1)
        return (p.from + r.first - 1) to (p.from + r.last - 1)
    }

    fun notes(c: Context): MutableList<JSONObject> = Q.store(c, KEY).list()

    fun noteOf(c: Context, plan: String, day: Int): String =
        notes(c).firstOrNull { it.optString("p") == plan && it.optInt("d") == day }?.optString("t").orEmpty()

    fun saveNote(c: Context, plan: String, day: Int, text: String) {
        val st = Q.store(c, KEY)
        val o = st.list().firstOrNull { it.optString("p") == plan && it.optInt("d") == day }
        if (o == null) st.add(JSONObject().put("p", plan).put("d", day).put("t", text).put("at", Q2.today()))
        else st.update(o.optString("id")) { it.put("t", text) }
    }
}

class Quran442 : Fragment() {

    private lateinit var col: LinearLayout
    private var plan = 0
    private var day = 0
    private var note = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        if (note.isNotBlank()) banner9(c, col, note, B4.ok(c))
        val p = Qa442.plans[plan]
        col.addView(Q2.chipsRow(c, Qa442.plans.map { it.title }, plan) { plan = it; day = 0; reload() })
        banner9(c, col, p.title + " · " + Q2.n(c, p.days) + " يوم · " + Q2.suraName(p.sura), B4.accentInk(c))

        val d = Q.section(c, col, "أيام الخطة", "اختر اليوم", "▤")
        for (i in 0 until p.days) {
            val r = Qa442.dayRange(p, i)
            val has = Qa442.noteOf(c, p.title, i).isNotBlank()
            Q2.tapRow(c, d, "اليوم " + Q2.n(c, i + 1), Q2.n(c, r.first) + "-" + Q2.n(c, r.second) + " · " + Q2.suraName(p.sura), if (has) "فيه ملاحظة" else "") { day = i; reload() }
        }

        val rg = Qa442.dayRange(p, day)
        val s = Q.section(c, col, "اليوم " + Q2.n(c, day + 1), Q2.suraName(p.sura) + " · " + Q2.n(c, rg.first) + "-" + Q2.n(c, rg.second), "◎")  // digits-ok: نفس السبب — مدى «١-٥» مش عدّين متجاورين · counts-ok: مدى «١-٥» — الشرطة وحدة، الرقمين مش عدّين متجاورين
        val ayahs = Q2.ayahs(c, p.sura).filter { it.first in rg.first..rg.second }
        if (ayahs.isEmpty()) {
            Q.note(c, s, "محتاج بيانات: نص السورة غير متاح على الجهاز.")
            Q.emptyState(c, s, "مفيش نص", "لما نص المصحف يوصل، المقطع بيظهر لوحده")
        }
        for (a in ayahs) {
            val card = B4.card(c, s, false)
            card.addView(B4.text(c, Q2.ref(c, p.sura, a.first), 11f, B4.accentInk(c), bold = true))
            card.addView(B4.text(c, a.second, 15.5f, B4.ink(c), amiri = true))
        }
        val saved = Qa442.noteOf(c, p.title, day)
        if (saved.isNotBlank()) {
            val n2 = B4.card(c, s, true)
            n2.addView(B4.text(c, "ملاحظتك: " + saved, 12f, B4.muted(c)))
        }
        B4.button(c, if (saved.isBlank()) "اكتب ملاحظتك" else "عدّل ملاحظتك", false) {
            Q.ask(c, "ملاحظة اليوم", listOf("الملاحظة" to saved)) { v ->
                val t = v.firstOrNull().orEmpty().trim()
                if (t.isNotBlank()) { Qa442.saveNote(c, p.title, day, t); note = "اتحفظت"; reload() }
            }
        }.let { s.addView(it) }

        val x = Q.section(c, col, "تصدير", "ملاحظاتك بس", "⇪")
        B4.button(c, "شارك ملاحظات الخطة", false) {
            val rows = ArrayList<String>()
            for (i in 0 until p.days) {
                val t = Qa442.noteOf(c, p.title, i)
                if (t.isNotBlank()) rows.add("اليوم " + (i + 1) + ": " + t)
            }
            if (rows.isEmpty()) note = "مفيش ملاحظات تتصدّر" else Q2.share(c, p.title, Q2.exportLines(p.title, rows))
            reload()
        }.let { x.addView(it) }
        Q.note(c, x, "الملاحظات بتاعتك، ومش بتتشارك غير لما أنت تضغط. الخطة نفسها تقسيم آيات، مفيش تفسير مكتوب هنا.")
        B4.footer(c, col, "خطط بالسورة · مقطع يومي · ملاحظتك")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "خطط التدبر", "سورة على عدد أيام")
        col = c0; reload(); return sv
    }
}

// ============================ ITM-0444 · ألوان تجويد بديلة ============================

/**
 * ITM-0444 — نظام ألوان تجويد بديل آمن لعمى الألوان، ورموز صغيرة فوق النص.
 *
 * **مفتاح الألوان الرسمي ما بيتلمسش** (استثناء لوحة الألوان: أحكام التجويد سبعة عشر
 * حكمًا بألوانها المتعارف عليها). الشاشة بتقدّم عرض بديل: رموز، أو عرض أحادي بلا لون،
 * والألوان الرسمية تفضل زي ما هي في وضع «ألوان».
 */
object Qa444 {

    const val KEY = "q444"

    /** رمز لكل حكم — الجدول في `Qa444Tajweed` عشان يتقاس. */
    val SYMBOLS: Map<Char, String> = Qa444Tajweed.SYMBOLS

    fun mode(c: Context): Int = Qa444Tajweed.mode(Q.store(c, KEY).list().firstOrNull()?.optInt("m", 0) ?: 0)

    fun setMode(c: Context, m: Int) {
        val st = Q.store(c, KEY); st.clear(); st.add(JSONObject().put("m", m))
    }

    fun ruleName(ch: Char): String = TajweedStore.RULES[ch]?.first ?: ""

    fun ruleColor(ch: Char): Int? = TajweedStore.RULES[ch]?.second
}

class Quran444 : Fragment() {

    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val m = Qa444.mode(c)
        col.addView(Q2.chipsRow(c, listOf("ألوان", "رموز", "أحادي"), m) { Qa444.setMode(c, it); reload() })
        banner9(
            c, col,
            when (m) {
                0 -> "وضع الألوان الرسمي — مفتاح الأحكام زي ما هو"
                1 -> "وضع الرموز — رمز فوق كل حكم بدل اللون"
                else -> "وضع أحادي — بلا ألوان، الحكم بالرمز والاسم"
            },
            B4.accentInk(c)
        )
        val ayah = try { TajweedStore.sura(c, 1).firstOrNull() } catch (e: Throwable) { null }
        val s = Q.section(c, col, "معاينة", "من أول المصحف", "◈")
        if (ayah == null) {
            Q.note(c, s, "محتاج بيانات: ملف أحكام التجويد مش محمّل على الجهاز.")
            Q.emptyState(c, s, "مفيش معاينة", "لما ملف الأحكام يوصل، المعاينة بتشتغل لوحدها")
        } else {
            val tv = B4.text(c, ayah.text, 18f, B4.ink(c), amiri = true)
            when (m) {
                0 -> {
                    val sb = SpannableStringBuilder(ayah.text)
                    for (sp in ayah.spans) {
                        val col2 = Qa444.ruleColor(sp.rule)
                        if (col2 != null && sp.start in 0..sb.length && sp.end in sp.start..sb.length) {
                            sb.setSpan(ForegroundColorSpan(col2), sp.start, sp.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        }
                    }
                    tv.text = sb
                }
                1, 2 -> {
                    val sb = StringBuilder()
                    var at = 0
                    for (sp in ayah.spans.sortedBy { it.start }) {
                        if (sp.start > at) sb.append(ayah.text.substring(at, sp.start.coerceAtMost(ayah.text.length)))
                        val end = sp.end.coerceAtMost(ayah.text.length)
                        if (sp.start < end) sb.append(ayah.text.substring(sp.start, end))
                        sb.append(Qa444.SYMBOLS[sp.rule] ?: "؟")
                        at = end
                    }
                    if (at < ayah.text.length) sb.append(ayah.text.substring(at))
                    tv.text = sb.toString()
                }
            }
            s.addView(tv)
            kv9(c, s, "عدد الأحكام في الآية", Q2.n(c, ayah.spans.size))
        }

        val l = Q.section(c, col, "المفتاح", "الحكم · رمزه · لونه الرسمي", "▤")
        B4.tableHead(c, l, listOf("الحكم", "الرمز", "اللون"))
        for ((k, v) in TajweedStore.RULES) {
            B4.tableRow(c, l, listOf(v.first, Qa444.SYMBOLS[k] ?: "", if (m == 0) "●" else "—"))
        }
        val t = Q.section(c, col, "الحد", "بصراحة", "⚑")
        Q.note(c, t, "الألوان الرسمية للأحكام ما اتغيّرتش ولا هتتغيّر — هي مصطلح متعارف عليه. اللي بيتغيّر هو طريقة العرض لما الألوان ما تنفعش.")
        Q.note(c, t, "الرموز عرض بديل مقروء، مش بديل للحكم نفسه: اسم الحكم بيتكتب جنب الرمز في المفتاح.")
        B4.footer(c, col, "ألوان رسمية · رموز بديلة · عرض أحادي")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "ألوان التجويد البديلة", "رموز وعرض أحادي بلا تغيير الحكم")
        col = c0; reload(); return sv
    }
}

// ============================ ITM-0115 · البث من المصادر ============================

/**
 * ITM-0115 — بث صوتي من مصادر تسمح بالبث للتطبيقات.
 *
 * **قاعدة صاحب التطبيق:** بثّ من مصدر عنده إذن بالبث، **وممنوع التحميل وإعادة التوزيع
 * نهائيًا**، ومفيش تخزين للملف على الجهاز. التطبيق بيشغّل من الرابط وقت الطلب بس.
 *
 * عشان القاعدة تتنفّذ مش تتكتب: المصدر ما بيتشغّلش غير لما يكون **سجل شروطه** متسجل
 * (الرابط + الحالة). المصدر اللي حالته غير مسجّلة أو «بث ممنوع» **بيترفض**، ومفيش
 * زر تشغيل أصلًا.
 */
object Qa115 {

    const val KEY = "q115terms"
    const val ALLOW = "بث مسموح"
    const val DENY = "بث ممنوع"

    /** المصادر اللي في قايمة القراء، بلا تكرار، ومعاها مضيفها. */
    fun hosts(c: Context): List<String> {
        val out = LinkedHashSet<String>()
        for (r in try { Reciters.all(c) } catch (e: Throwable) { emptyList() }) {
            val h = try { java.net.URI(r.url(1)).host ?: "" } catch (e: Throwable) { "" }
            if (h.isNotBlank()) out.add(h)
        }
        return out.toList()
    }

    fun terms(c: Context, host: String): JSONObject? =
        Q.store(c, KEY).list().firstOrNull { it.optString("h") == host }

    fun state(c: Context, host: String): String = terms(c, host)?.optString("s").orEmpty()

    fun allows(c: Context, host: String): Boolean = state(c, host) == ALLOW

    fun save(c: Context, host: String, url: String, state: String) {
        val st = Q.store(c, KEY)
        val o = st.list().firstOrNull { it.optString("h") == host }
        if (o == null) st.add(JSONObject().put("h", host).put("u", url).put("s", state).put("d", Q2.today()))
        else st.update(o.optString("id")) { it.put("u", url).put("s", state).put("d", Q2.today()) }
    }

    fun recitersOf(c: Context, host: String): List<com.daftari.app.quran.Reciter> =
        try { Reciters.all(c).filter { r -> (try { java.net.URI(r.url(1)).host ?: "" } catch (e: Throwable) { "" }) == host } }
        catch (e: Throwable) { emptyList() }
}

class Quran115 : Fragment() {

    private lateinit var col: LinearLayout
    private var status = ""
    private var host = ""
    private var rIdx = 0
    private var playing = false
    private var mp: MediaPlayer? = null

    private fun stop() {
        try { mp?.stop() } catch (e: Throwable) { }
        try { mp?.release() } catch (e: Throwable) { }
        mp = null; playing = false
        com.daftari.app.build.sys.SysBAudio.release()
    }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        if (status.isNotBlank()) banner9(c, col, status, B4.accentInk(c))
        banner9(c, col, "بث فقط · مفيش تحميل · مفيش تخزين على الجهاز", B4.ok(c))
        val hosts = Qa115.hosts(c)
        val s = Q.section(c, col, "المصادر", "كل مصدر بشروطه", "☁")
        if (hosts.isEmpty()) {
            Q.note(c, s, "محتاج بيانات: قايمة القراء مش محمّلة، فمفيش مصدر يتعرض.")
            Q.emptyState(c, s, "مفيش مصادر", "لما القايمة توصل، المصادر بتظهر بشروطها")
            B4.footer(c, col, "محتاج بيانات")
            return
        }
        if (host.isBlank()) host = hosts[0]
        col.addView(Q2.chipsRow(c, hosts, hosts.indexOf(host)) { host = hosts[it]; rIdx = 0; reload() })

        val st = Qa115.state(c, host)
        val card = Q.section(c, col, host, "حالة شروط المصدر", "⚖")
        kv9(c, card, "الشروط", if (st.isBlank()) "غير مسجّلة" else st, if (st == Qa115.ALLOW) B4.ok(c) else B4.accentInk(c))
        kv9(c, card, "رابط الشروط", Qa115.terms(c, host)?.optString("u").orEmpty().ifBlank { "—" })
        kv9(c, card, "آخر مراجعة", Qa115.terms(c, host)?.optString("d").orEmpty().ifBlank { "—" })
        B4.button(c, "سجّل شروط المصدر", false) {
            Q.ask(c, "شروط المصدر", listOf("رابط الشروط" to Qa115.terms(c, host)?.optString("u").orEmpty(), "الحالة (بث مسموح / بث ممنوع)" to st)) { v ->
                val url = v.getOrElse(0) { "" }.trim()
                val s2 = v.getOrElse(1) { "" }.trim()
                if (url.isNotBlank() && (s2 == Qa115.ALLOW || s2 == Qa115.DENY)) {
                    Qa115.save(c, host, url, s2); status = "اتسجلت شروط " + host; reload()
                } else status = "لازم رابط الشروط وحالة واضحة"
                reload()
            }
        }.let { card.addView(it) }

        val list = Qa115.recitersOf(c, host)
        val r = list.getOrNull(rIdx.coerceIn(0, (list.size - 1).coerceAtLeast(0)))
        val p = Q.section(c, col, "البث", "من الرابط وقت الطلب", "▸")
        if (r == null) {
            Q.emptyState(c, p, "مفيش قارئ", "المصدر ده مفيهوش قراء في القايمة")
        } else {
            p.addView(Q2.chipsRow(c, list.take(10).map { it.name }, rIdx.coerceIn(0, (list.size - 1).coerceAtLeast(0))) { rIdx = it; reload() })
            kv9(c, p, "القارئ", r.label)
            kv9(c, p, "الرواية", r.rewaya)
            kv9(c, p, "رابط المصدر", host, B4.accentInk(c))
            if (!Qa115.allows(c, host)) {
                Q.note(c, p, "المصدر ده ما بيتشغّلش: شروطه غير مسجّلة أو البث ممنوع. سجّل شروطه الأول — القاعدة مش شكليات.")
            } else {
                B4.button(c, if (playing) "وقف" else "شغّل بث", true) {
                    if (playing) { stop(); status = "اتوقف"; reload() } else start(r)
                }.let { p.addView(it) }
            }
        }
        val n = Q.section(c, col, "الحد", "بصراحة", "⚑")
        Q.note(c, n, "مفيش تحميل ومفيش تخزين: التشغيل من الرابط وقت الطلب، وأول ما تقف الصوت بيقف.")
        Q.note(c, n, "اسم القارئ ورابط المصدر ظاهرين مع الصوت — نسبة للمصدر زي ما الشروط بتطلب.")
        Q.note(c, n, "لو مصدر قال «البث مسموح والتحميل ممنوع»، ده اللي بيتنفّذ حرفيًا: مفيش نسخة على الجهاز.")
        B4.footer(c, col, "بث فقط · شروط مسجّلة · بلا تحميل")
    }

    private fun start(r: com.daftari.app.quran.Reciter) {
        val c = requireContext()
        val gate = com.daftari.app.build.sys.SysBAudio.claimLicensed(c, r.name)
        if (!gate.allowed) { status = "مش مسموح: " + gate.reason; reload(); return }
        if (!com.daftari.app.build.sys.SysBOffline.allowed(c)) {
            com.daftari.app.build.sys.SysBAudio.release()
            status = "الوضع بلا إنترنت مفعّل — البث محتاج الشبكة"; reload(); return
        }
        try {
            stop()
            com.daftari.app.build.sys.SysBAudio.claimLicensed(c, r.name)
            mp = MediaPlayer().apply {
                setDataSource(r.url(1))
                setOnPreparedListener { playing = true; start(); reload() }
                setOnErrorListener { _, _, _ -> status = "تعذّر البث — تأكد من الشبكة"; playing = false; reload(); true }
                prepareAsync()
            }
        } catch (e: Throwable) {
            status = "تعذّر البث: " + (e.message ?: ""); reload()
        }
    }

    override fun onDestroyView() {
        stop(); super.onDestroyView()
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "البث من المصادر", "بث بشروط واضحة، بلا تحميل")
        col = c0; reload(); return sv
    }
}

// ============================ ITM-0435 · وضع الصدى ============================

/**
 * ITM-0435 — وضع الصدى للحفظ: تسمع الآية، تسجّل صوتك، تسمع نفسك، وتقارن.
 *
 * **قرار صاحب التطبيق (١٨ ديسمبر):** الصلاحية `RECORD_AUDIO` مسموحة، بشرط:
 *  · التسجيل في مخزن التطبيق الخاص بس (`filesDir`) — مش الذاكرة المشتركة.
 *  · بيتمسح لما الجلسة تخلص، ولو خرج من غير ما يخلص أقصى عمر 7 أيام وبعدها يتمسح.
 *  · مفيش رفع ولا مشاركة ولا تحليل — الصوت بيقعد على الجهاز وبس.
 *  · لو الصلاحية مرفوضة، الشاشة تقول إن وضع الصدى محتاج الميكروفون — مش تفشل بصمت.
 */
object Qa435 {

    const val DIR = "q435"
    const val MAX_AGE_DAYS = 7L

    fun dir(c: Context): File = File(c.filesDir, DIR).apply { mkdirs() }

    fun files(c: Context): List<File> = try {
        dir(c).listFiles()?.filter { it.isFile && it.length() > 0 }?.sortedByDescending { it.lastModified() } ?: emptyList()
    } catch (e: Throwable) { emptyList() }

    /** بيمسح أي تسجيل أقدم من 7 أيام — بيتنادى كل مرة تفتح الشاشة. */
    fun cleanup(c: Context): Int {
        val now = System.currentTimeMillis()
        var n = 0
        for (f in files(c)) if (Qa435Retention.isExpired(f.lastModified(), now)) { if (f.delete()) n++ }
        return n
    }

    fun wipe(c: Context): Int {
        var n = 0
        for (f in files(c)) if (f.delete()) n++
        return n
    }

    fun hasMic(c: Context): Boolean = try {
        c.checkSelfPermission("android.permission.RECORD_AUDIO") == android.content.pm.PackageManager.PERMISSION_GRANTED
    } catch (e: Throwable) { false }
}

class Quran435 : Fragment() {

    private lateinit var col: LinearLayout
    private var status = ""
    private var rec: android.media.MediaRecorder? = null
    private var recording = false
    private var playing = false
    // ٢٣ ديسمبر ٢٠٢٦ — **أعلى سعة اتقاست أثناء التسجيل** (`MediaRecorder.maxAmplitude`، من ٠ لـ٣٢٧٦٧).
    // السبب: تسجيلات وصلت ستيريو والقناة الشمال شبه فاضية، والأداة قالت «مفيش كلام» على
    // ملف فيه ٢٧ ثانية كلام. الرقم ده بيخلّي التطبيق يقول للمستخدم «قرّب من الميكروفون»
    // بدل ما يسيب ملف واطي يمشي. الحد ٢٥٠٠ ≈ ٧٫٦٪ من المدى الكامل — تحت كده الإشارة
    // بعيدة عن الميكروفون، مش ساكتة.
    private var peak = 0
    private var peakTick: Runnable? = null
    private var mp: MediaPlayer? = null
    private var lastFile = ""

    private fun stopRec() {
        try { rec?.maxAmplitude?.let { if (it > peak) peak = it } } catch (e: Throwable) { }
        try { rec?.stop() } catch (e: Throwable) { }
        try { rec?.release() } catch (e: Throwable) { }
        rec = null; recording = false
        peakTick?.let { android.os.Handler(android.os.Looper.getMainLooper()).removeCallbacks(it) }
        peakTick = null
    }

    /**
     * ٢٣ ديسمبر ٢٠٢٦ — **«مفيش كلام» مش تشخيص.** الأداة قالت «مفيش كلام» على تسجيل فيه
     * ٢٧ ثانية كلام، والسبب إن الإشارة واطية مش ساكتة. الرسالة اللي بتوصل للمستخدم
     * لازم تفرّق بين الحالتين: تحت [LOW_PEAK] = قرّب من الميكروفون، وفوقه = تمام.
     */
    private fun peakHint(): String = when {
        peak <= 0 -> "مفيش إشارة من الميكروفون — اتأكد إن الميك مش مشغول أو مسدود"
        peak < LOW_PEAK -> "الصوت واطي (الذروة " + com.daftari.app.U.digits("$peak") + " من " + com.daftari.app.U.digits("32767") + ") — قرّب من الميكروفون"
        else -> "خلصت التسجيل — اسمعه وقارن"
    }

    companion object {
        /** ذروة أقل من كده = الميك بعيد. ٢٥٠٠ من ٣٢٧٦٧ ≈ ٧٫٦٪ من المدى. */
        private const val LOW_PEAK = 2500
    }

    private fun stopPlay() {
        try { mp?.stop() } catch (e: Throwable) { }
        try { mp?.release() } catch (e: Throwable) { }
        mp = null; playing = false
        com.daftari.app.build.sys.SysBAudio.release()
    }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        if (status.isNotBlank()) banner9(c, col, status, B4.accentInk(c))
        val mic = Qa435.hasMic(c)
        banner9(c, col, if (mic) "الميكروفون مسموح" else "وضع الصدى محتاج الميكروفون", if (mic) B4.ok(c) else B4.bad(c))

        if (!mic) {
            val p = Q.section(c, col, "الصلاحية", "مطلوبة لوضع الصدى بس", "🎙")
            Q.note(c, p, "وضع الصدى بيسجّل صوتك عشان تسمعه وتقارن — من غير الميكروفون مش هيشتغل.")
            B4.button(c, "اسمح بالميكروفون", true) {
                try { requestPermissions(arrayOf("android.permission.RECORD_AUDIO"), 435) }
                catch (e: Throwable) { status = "تعذّر طلب الصلاحية"; reload() }
            }.let { p.addView(it) }
            Q.note(c, p, "لو رفضتها من إعدادات النظام، ارجع للشاشة هذه وبعدين فعّلها من إعدادات التطبيق.")
            B4.footer(c, col, "محتاج صلاحية الميكروفون")
            return
        }

        val s = Q.section(c, col, "الجلسة", "اسمع · سجّل · قارن", "◉")
        val row = B4.hrow(c)
        row.addView(B4.button(c, if (recording) "وقّف التسجيل" else "سجّل صوتك", !recording) {
            if (recording) {
                stopRec(); status = peakHint(); reload()
            } else {
                try {
                    val f = File(Qa435.dir(c), "echo_" + System.currentTimeMillis() + ".m4a")
                    rec = android.media.MediaRecorder().apply {
                        setAudioSource(android.media.MediaRecorder.AudioSource.MIC)
                        setOutputFormat(android.media.MediaRecorder.OutputFormat.MPEG_4)
                        setAudioEncoder(android.media.MediaRecorder.AudioEncoder.AAC)
                        // ٢٣ ديسمبر ٢٠٢٦ — **الإعدادات كانت ضمنية.** الكود كان بيحدد المصدر
                        // والوعاء والمشفّر بس، فمعدل العينات وعدد القنوات كانوا بتيجي من
                        // الجهاز: أغلب الأجهزة بتطلع ٤٤٫١/٤٨ كيلو هرتز، وبعضها **ستيريو**.
                        // والتسجيلات اللي وصلت كانت ستيريو والقناة الشمال شبه فاضية.
                        // المطلوب صريح: مونو · ١٦ كيلو هرتز · ١٦ بت (AAC ٣٢ كيلو بت/ث).
                        setAudioSamplingRate(16000)
                        setAudioChannels(1)
                        setAudioEncodingBitRate(32000)
                        setOutputFile(f.absolutePath)
                        prepare()
                        start()
                    }
                    recording = true; peak = 0; lastFile = f.name; status = "بيسجّل…"; reload()
                    // قياس السعة كل ٢٠٠ مللي ثانية — `maxAmplitude` بترجع أعلى قيمة من آخر
                    // نداء، فالتقاطها بانتظام هو اللي بيطلّع الذروة الحقيقية.
                    val h = android.os.Handler(android.os.Looper.getMainLooper())
                    peakTick = object : Runnable {
                        override fun run() {
                            try { val a = rec?.maxAmplitude ?: 0; if (a > peak) peak = a } catch (e: Throwable) { }
                            if (recording) h.postDelayed(this, 200)
                        }
                    }
                    h.postDelayed(peakTick!!, 200)
                } catch (e: Throwable) {
                    stopRec(); status = "تعذّر التسجيل: " + (e.message ?: ""); reload()
                }
            }
        })
        row.addView(B4.button(c, if (playing) "وقف السماع" else "اسمع نفسك", false) {
            if (playing) { stopPlay(); status = "اتوقف"; reload() } else playLast(c)
        })
        s.addView(row)

        val files = Qa435.files(c)
        kv9(c, s, "تسجيلات الجلسة", Q2.n(c, files.size))
        if (files.isEmpty()) Q.emptyState(c, s, "مفيش تسجيل", "اضغط «سجّل صوتك» — الصوت بيقعد على جهازك بس")
        B4.button(c, "امسح تسجيلات الجلسة", false) {
            stopRec(); stopPlay()
            status = "اتمسح " + Q2.n(c, Qa435.wipe(c)) + " تسجيل"
            lastFile = ""; reload()
        }.let { s.addView(it) }

        val r = Q.section(c, col, "قواعد التسجيل", "مكتوبة مش مضمرة", "⚑")
        Q.note(c, r, "التسجيل في مخزن التطبيق الخاص بس (files) — مش في الذاكرة المشتركة، ومش بيظهر في تطبيق تاني.")
        Q.note(c, r, "بيتمسح لما الجلسة تخلص (قفل الشاشة أو «امسح تسجيلات الجلسة»)، وأي تسجيل قديم أقدم من 7 أيام بيتمسح تلقائي.")
        Q.note(c, r, "مفيش رفع ولا مشاركة ولا تحليل: هذه الشاشة مبتعملش أي اتصال بالشبكة. الصوت بتاعك ومش بيتسيب.")
        Q.note(c, r, "التسجيل للمقارنة بس — مفيش تصحيح آلي ولا حكم على التلاوة.")
        B4.footer(c, col, "ميكروفون بإذنك · مخزن خاص · مسح تلقائي")
    }

    private fun playLast(c: Context) {
        val f = Qa435.files(c).firstOrNull { it.name == lastFile } ?: Qa435.files(c).firstOrNull()
        if (f == null) { status = "مفيش تسجيل يتسمع"; reload(); return }
        // بوابة الصوت: ملف المستخدم نفسه، والوجود بيتأكد من المسار.
        val gate = com.daftari.app.build.sys.SysBAudio.claim(c, f.absolutePath)
        if (!gate.allowed) { status = "مش مسموح: " + gate.reason; reload(); return }
        try {
            stopPlay()
            com.daftari.app.build.sys.SysBAudio.claim(c, f.absolutePath)
            mp = MediaPlayer().apply {
                setDataSource(f.absolutePath)
                setOnPreparedListener { playing = true; start(); reload() }
                setOnCompletionListener { stopPlay(); status = "خلص التسجيل"; if (isAdded) reload() }
                setOnErrorListener { _, _, _ -> status = "تعذّر تشغيل التسجيل"; playing = false; reload(); true }
                prepareAsync()
            }
        } catch (e: Throwable) { status = "تعذّر التشغيل: " + (e.message ?: ""); reload() }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        status = if (Qa435.hasMic(requireContext())) "الميكروفون اتفعّل" else "الصلاحية لسه مرفوضة"
        if (isAdded) reload()
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "وضع الصدى", "اسمع · سجّل · قارن")
        col = c0
        // التنضيف بيتعمل أول ما الشاشة تفتح — أقدم من 7 أيام يمسح.
        Qa435.cleanup(c)
        reload(); return sv
    }

    override fun onDestroyView() {
        stopRec(); stopPlay()
        // نهاية الجلسة = مسح تسجيلاتها. اللي أقدم من 7 أيام بيتشال في الفتحة الجاية كمان.
        try { Qa435.wipe(requireContext()) } catch (e: Throwable) { }
        super.onDestroyView()
    }
}
