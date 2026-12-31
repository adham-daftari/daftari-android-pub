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

/**
 * دفعة ITM-1 من مسار القرآن: ٠٤٤٦ · ٠٤٤٩ · ٠٤٥٦ · ٠٤٦٦.
 *
 * الأسماء مختلفة عن `QuranBatch1-8.kt` عن قصد: مسار تاني شغال على نفس المجلد،
 * والاسم المتكرر معناه الكتابة فوق شغل حد. **مفيش ملف حد اتلمس.**
 */

/** لافتة صغيرة أعلى الشاشة — محلية للملف عشان ما تعتمدش على مسار تاني. */
private fun banner(c: Context, col: LinearLayout, text: String, color: Int) {
    col.addView(B4.text(c, text, 12f, color).apply {
        setPadding(B4.dp(c, 12), B4.dp(c, 10), B4.dp(c, 12), B4.dp(c, 10))
        background = B4.rounded(c, B4.soft(c), 12)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = B4.dp(c, 6) }
    })
}

// ============================ ITM-0446 · قارئ الشاشة ============================

/**
 * ITM-0446 — تحسين قارئ الشاشة: وصف الأزرار والأقسام، وتسمية الآيات بأرقامها،
 * والتنقل بالإيماءات.
 */
object Qa446 {

    const val KEY = "q446"

    /** (العنصر، الوصف) */
    val labels: List<List<String>> = listOf(
        listOf("زر القائمة", "يفتح فهرس السور"),
        listOf("زر التالي", "الآية اللي بعدها"),
        listOf("زر السابق", "الآية اللي قبلها"),
        listOf("زر التشغيل", "يبدأ التلاوة من الآية الحالية"),
        listOf("زر العلامة", "يحفظ موضعك في السورة"),
        listOf("قسم التفسير", "تفسير الآية الحالية"),
        listOf("قسم الملاحظات", "ملاحظاتك على الآية")
    )

    /** وصف آية: الرقم بالعربي جوّه الوصف. */
    fun ayahLabel(c: Context, sura: String, n: Int, text: String): String {
        val ar = try { false } catch (e: Throwable) { true }
        return Qa446A11y.label(sura, n, text, ar)
    }

    fun gesturesOn(c: Context): Boolean = try {
        Q.store(c, KEY).list().firstOrNull()?.optBoolean("g", true) ?: true
    } catch (e: Throwable) { true }

    fun setGestures(c: Context, on: Boolean) {
        val st = Q.store(c, KEY)
        val o = st.list().firstOrNull() ?: JSONObject().put("id", "cfg")
        o.put("g", on)
        st.clear(); st.add(o)
    }

    /** إيماءة → إجراء. */
    fun gesture(dx: Float): String = Qa446A11y.gesture(dx)
}

class Quran446 : Fragment() {

    private lateinit var col: LinearLayout
    private var note = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        if (note.isNotBlank()) banner(c, col, note, B4.ok(c))
        val on = Qa446.gesturesOn(c)
        banner(c, col, if (on) "التنقل بالإيماءات: مفعّل" else "التنقل بالإيماءات: مقفول", B4.accentInk(c))

        val s = Q.section(c, col, "وصف الأزرار", "كل وصف وسببه", "◎")
        B4.tableHead(c, s, listOf("العنصر", "الوصف"))
        for (r in Qa446.labels) B4.tableRow(c, s, r)

        val a = Q.section(c, col, "تسمية الآية", "الرقم بالعربي جوّه الوصف", "❖")
        val label = Qa446.ayahLabel(c, "الطلاق", 2, "وَمَن يَتَّقِ اللَّهَ يَجْعَل لَّهُ مَخْرَجًا")
        a.addView(B4.text(c, label, 12.5f, B4.ink(c)))
        SB_kv(c, a, "وصف الزر التالي", "الآية اللي بعدها — آية 3", B4.accentInk(c))

        val g = Q.section(c, col, "الإيماغات", "يمين = السابق · شمال = التالي", "⇄")
        val row = B4.hrow(c)
        row.addView(B4.button(c, "مفعّل", on) { Qa446.setGestures(c, true); note = "الإيماءات اتفعّلت"; reload() })
        row.addView(B4.button(c, "مقفول", !on) { Qa446.setGestures(c, false); note = "الإيماءات اتقفلت"; reload() })
        g.addView(row)
        SB_kv(c, g, "عتبة الإيماءة", "60 نقطة")
        Q.note(c, g, "الإيماءة على مستوى الآية، والقارئ بيعلن الآية الجديدة برقمها — مش «عنصر».")

        val t = Q.section(c, col, "الحد", "بصراحة", "⚑")
        Q.note(c, t, "الأوصاف هنا هي المصدر. ربطها في شاشة القراءة نفسها لسه ما اتعملش — ومش بعدّل ملفات حد.")
        B4.footer(c, col, "أوصاف · أرقام عربية · إيماءات")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "قارئ الشاشة للقرآن", "أوصاف وأرقام وتنقل بالإيماءات")
        col = c0; reload(); return sv
    }
}

/** اختصار: مفتاح وقيمة في بطاقة. */
private fun SB_kv(c: Context, card: LinearLayout, k: String, v: String, color: Int? = null) {
    Q.kv(c, card, k, v, false, color)
}

// ============================ ITM-0449 · التظليل والملاحظات ============================

/**
 * ITM-0449 — أربعة ألوان تظليل، وملاحظة على كل تظليل، ووسوم ومجموعات دراسة،
 * وبطاقات مراجعة من التظليل.
 */
object Qa449 {

    const val H = "q449h"
    const val SETS = "q449s"
    const val CARDS = "q449c"

    /** (المعرّف، الاسم، المعنى) */
    val colors: List<List<String>> = listOf(
        listOf("gold", "ذهبي", "آية أتوقف عندها"),
        listOf("green", "أخضر", "معنى فهمته"),
        listOf("blue", "أزرق", "سؤال لسه"),
        listOf("rose", "وردي", "دعاء أو ذكر")
    )

    fun colorOf(c: Context, id: String): Int = when (id) {
        "green" -> B4.ok(c)
        "blue" -> B4.blue(c)
        "rose" -> B4.bad(c)
        else -> B4.accentInk(c)
    }

    fun add(c: Context, sura: String, aya: Int, text: String, color: String, note: String, tags: List<String>): JSONObject {
        val o = JSONObject()
        o.put("id", "h" + System.currentTimeMillis())
        o.put("sura", sura)
        o.put("aya", aya)
        o.put("text", text)
        o.put("color", color)
        o.put("note", note)
        val a = JSONArray(); tags.forEach { a.put(it) }
        o.put("tags", a)
        o.put("set", "")
        o.put("at", System.currentTimeMillis())
        return Q.store(c, H).add(o)
    }

    fun list(c: Context): MutableList<JSONObject> = Q.store(c, H).list()

    fun byColor(c: Context): Map<String, Int> = list(c).groupingBy { it.optString("color", "gold") }.eachCount()

    fun sets(c: Context): MutableList<JSONObject> = Q.store(c, SETS).list()

    fun addSet(c: Context, name: String) {
        Q.store(c, SETS).add(JSONObject().put("id", "s" + System.currentTimeMillis()).put("name", name))
    }

    /** تظليل → بطاقة: الظهر = الملاحظة، ولو مفيش: مكان الآية. */
    fun toCard(c: Context, h: JSONObject): JSONObject {
        val front = h.optString("text", "").take(120)
        val note = h.optString("note", "")
        val back = Qa449Highlights.cardBack(note, h.optString("sura", ""), h.optInt("aya", 0))
        val card = JSONObject()
        card.put("id", "c" + System.currentTimeMillis())
        card.put("front", front)
        card.put("back", back)
        card.put("from", h.optString("id", ""))
        card.put("interval", 1)
        card.put("ease", 2.5)
        card.put("due", System.currentTimeMillis())
        return Q.store(c, CARDS).add(card)
    }

    fun cards(c: Context): MutableList<JSONObject> = Q.store(c, CARDS).list()
}

class Quran449 : Fragment() {

    private lateinit var col: LinearLayout
    private var note = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        if (note.isNotBlank()) banner(c, col, note, B4.ok(c))
        val all = Qa449.list(c)
        banner(c, col, "تظليلات: " + all.size + " · بطاقات: " + Qa449.cards(c).size + " · مجموعات: " + Qa449.sets(c).size, B4.accentInk(c))

        val s = Q.section(c, col, "الألوان الأربعة", "كل لون ومعناه", "◈")
        val byColor = Qa449.byColor(c)
        for (row in Qa449.colors) {
            val id = row[0]
            val card = B4.card(c, s, false)
            val head = B4.hrow(c)
            head.addView(B4.text(c, row[1], 13f, Qa449.colorOf(c, id), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            head.addView(B4.pill(c, (byColor[id] ?: 0).toString(), true))
            card.addView(head)
            card.addView(B4.text(c, row[2], 11.5f, B4.muted(c)))
            colourButton(c, card, "ظلّل بلون " + row[1], id)
        }

        val l = Q.section(c, col, "التظليلات", "بالملاحظة والوسوم", "▤")
        if (all.isEmpty()) Q.emptyState(c, l, "مفيش تظليلات. أول تظليل بيبدأ من الأزرار فوق.")
        for (h in all.take(20)) {
            val card = B4.card(c, l, false)
            val head = B4.hrow(c)
            head.addView(B4.text(c, h.optString("sura", "") + " · " + h.optInt("aya", 0), 12f, Qa449.colorOf(c, h.optString("color", "gold")), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            card.addView(head)
            card.addView(B4.text(c, h.optString("text", "").take(140), 12.5f, B4.ink(c)))
            if (h.optString("note", "").isNotBlank()) SB_kv(c, card, "ملاحظة", h.optString("note", ""))
            val tags = h.optJSONArray("tags")
            if (tags != null && tags.length() > 0) {
                val r = B4.hrow(c)
                for (i in 0 until tags.length()) r.addView(B4.pill(c, tags.optString(i), false, true))
                card.addView(r)
            }
            B4.button(c, "بطاقة مراجعة", false) {
                Qa449.toCard(c, h); note = "اتعملت بطاقة"; reload()
            }.let { card.addView(it) }
        }

        val st = Q.section(c, col, "مجموعات الدراسة", "وسوم ومجموعات", "▦")
        B4.button(c, "مجموعة جديدة", false) {
            Q.ask(c, "مجموعة", listOf("الاسم" to "")) { v ->
                if (v.isNotEmpty() && v[0].isNotBlank()) { Qa449.addSet(c, v[0]); note = "اتعملت المجموعة"; reload() }
            }
        }.let { st.addView(it) }
        for (g in Qa449.sets(c)) SB_kv(c, st, g.optString("name", ""), "مجمّع")

        val t = Q.section(c, col, "الحد", "بصراحة", "⚑")
        Q.note(c, t, "التظليل بيربط بـ(سورة، رقم آية) — مش بإزاحة نص. لو النص اتغيّر، التظليل بيفضل على مكانه.")
        Q.note(c, t, "البطاقات في مسار القرآن (q449c) وبتظهر في المراجعة.")
        B4.footer(c, col, "4 ألوان · ملاحظات · وسوم · مجموعات · بطاقات")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "التظليل والملاحظات", "أربعة ألوان ومجموعات دراسة")
        col = c0; reload(); return sv
    }
}

/** زر «ظلّل بلون» بيسأل عن الآية والملاحظة. */
private fun colourButton(c: Context, card: LinearLayout, label: String, colorId: String) {
    B4.button(c, label, false) {
        Q.ask(c, label, listOf("السورة" to "", "رقم الآية" to "", "النص" to "", "الملاحظة" to "", "وسوم بفاصلة" to "")) { v ->
            if (v.size > 2 && v[2].isNotBlank()) {
                val tags = if (v.size > 4 && v[4].isNotBlank()) v[4].split(",").map { it.trim() }.filter { it.isNotBlank() } else emptyList()
                Qa449.add(c, if (v[0].isNotBlank()) v[0] else "—", v.getOrNull(1)?.toIntOrNull() ?: 0, v[2], colorId, v.getOrNull(3) ?: "", tags)
                card.removeAllViews()
                card.addView(B4.text(c, "اتضاف — اقفل وارجع", 12f, B4.ok(c)))
            }
        }
    }.let { card.addView(it) }
}

// ============================ ITM-0456 · كلماتي الجديدة ============================

/** ITM-0456 — سجل «كلماتي الجديدة»: كل كلمة تنقر عليها بتتحفظ وتبقى بطاقة. */
object Qa456 {

    const val KEY = "q456"

    fun add(c: Context, word: String, sura: String, aya: Int): JSONObject? {
        val w = word.trim()
        if (w.isBlank()) return null
        val st = Q.store(c, KEY)
        // نفس قواعد الوحدة (تطبيع + عدّاد + مفيش تكرار) — المقارنة على المفتاح المطبَّع.
        val exists = st.list().firstOrNull { Qa456Words.key(it.optString("w", "")) == Qa456Words.key(w) }
        if (exists != null) {
            Q.store(c, KEY).update(exists.optString("id", "")) { it.put("hits", it.optInt("hits", 1) + 1) }
            return exists
        }
        val o = JSONObject()
        o.put("id", "w" + System.currentTimeMillis())
        o.put("w", w)
        o.put("sura", sura)
        o.put("aya", aya)
        o.put("hits", 1)
        o.put("at", System.currentTimeMillis())
        return Q.store(c, KEY).add(o)
    }

    fun list(c: Context): MutableList<JSONObject> = Q.store(c, KEY).list()

    fun toCard(c: Context, o: JSONObject) {
        val card = JSONObject()
        card.put("id", "c" + System.currentTimeMillis())
        card.put("front", o.optString("w", ""))
        card.put("back", o.optString("sura", "") + " · آية " + o.optInt("aya", 0))
        card.put("from", o.optString("id", ""))
        card.put("interval", 1)
        card.put("ease", 2.5)
        card.put("due", System.currentTimeMillis())
        Q.store(c, Qa449.CARDS).add(card)
    }
}

class Quran456 : Fragment() {

    private lateinit var col: LinearLayout
    private var note = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        if (note.isNotBlank()) banner(c, col, note, B4.ok(c))
        val all = Qa456.list(c)
        banner(c, col, "كلمات محفوظة: " + all.size, B4.accentInk(c))

        val s = Q.section(c, col, "كلمة جديدة", "النقر على أي كلمة بيحفظها", "✎")
        B4.button(c, "أضف كلمة", true) {
            Q.ask(c, "كلمة", listOf("الكلمة" to "", "السورة" to "", "رقم الآية" to "")) { v ->
                if (v.isNotEmpty() && v[0].isNotBlank()) {
                    Qa456.add(c, v[0], v.getOrNull(1) ?: "", v.getOrNull(2)?.toIntOrNull() ?: 0)
                    note = "اتحفظت: " + v[0]
                    reload()
                }
            }
        }.let { s.addView(it) }

        val l = Q.section(c, col, "السجل", "الأكتر تكرارًا فوق", "▤")
        if (all.isEmpty()) Q.emptyState(c, l, "مفيش كلمات لسه. أي كلمة تنقر عليها بتظهر هنا.")
        for (o in all.sortedByDescending { it.optInt("hits", 1) }.take(30)) {
            val card = B4.card(c, l, false)
            val head = B4.hrow(c)
            head.addView(B4.text(c, o.optString("w", ""), 15f, B4.ink(c), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            head.addView(B4.pill(c, "×" + o.optInt("hits", 1), true))
            card.addView(head)
            SB_kv(c, card, "المكان", o.optString("sura", "") + " · آية " + o.optInt("aya", 0))
            B4.button(c, "بطاقة مراجعة", false) { Qa456.toCard(c, o); note = "اتعملت بطاقة"; reload() }.let { card.addView(it) }
        }

        val t = Q.section(c, col, "الحد", "بصراحة", "⚑")
        Q.note(c, t, "السجل بيحفظ الكلمة ومكانها، مش معناها. المعنى محتاج معجم — ومفيش معجم متضمَّن في الشجرة.")
        B4.footer(c, col, "سجل كلمات · بطاقات")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "كلماتي الجديدة", "كل كلمة نقرت عليها، وبطاقتها")
        col = c0; reload(); return sv
    }
}

// ============================ ITM-0466 · الألغاز ============================

/**
 * ITM-0466 — ألغاز من مفردات القرآن. المحرك بيشتغل على أي قائمة كلمات بمصدرها؛
 * مفيش قائمة مكتوبة من عندي.
 */
object Qa466 {

    const val WORDS = "q466w"

    fun words(c: Context): List<String> = Q.store(c, WORDS).list().map { it.optString("w", "") }.filter { it.isNotBlank() }

    fun addWord(c: Context, w: String, source: String, ayah: String = "") {
        if (w.isBlank()) return
        // ٣١ ديسمبر ٢٠٢٦ — **الكلمة في الشبكة بلا تشكيل بشرط اللغز، لكن الكلمة لوحدها
        // منزوعة التشكيل تبدو كأنها نص قرآني محرَّف.** فالآية اللي الكلمة جاية منها
        // بتتخزن **بتشكيلها الكامل زي ما المستخدم كتبها** وبتتعرض جنبها كمرجع.
        Q.store(c, WORDS).add(
            JSONObject().put("id", "x" + System.currentTimeMillis())
                .put("w", w.trim()).put("src", source).put("ayah", ayah.trim())
        )
    }

    fun grid(words: List<String>, size: Int, seed: Long): Array<Array<Char>> {
        val g = Array(size) { Array(size) { ' ' } }
        val rnd = java.util.Random(seed)
        for (w in words) {
            if (w.length > size) continue
            var placed = false
            var tries = 0
            while (!placed && tries < 40) {
                tries++
                val horiz = rnd.nextBoolean()
                val r = rnd.nextInt(if (horiz) size else size - w.length + 1)
                val cIdx = rnd.nextInt(if (horiz) size - w.length + 1 else size)
                var ok = true
                for (i in w.indices) {
                    val rr = if (horiz) r else r + i
                    val cc = if (horiz) cIdx + i else cIdx
                    if (rr >= size || cc >= size) { ok = false; break }
                    val cur = g[rr][cc]
                    if (cur != ' ' && cur != w[i]) { ok = false; break }
                }
                if (ok) {
                    for (i in w.indices) {
                        val rr = if (horiz) r else r + i
                        val cc = if (horiz) cIdx + i else cIdx
                        g[rr][cc] = w[i]
                    }
                    placed = true
                }
            }
        }
        val filler = "ابتثجحخدذرزسشصضطظعغفقكلمنهوي"
        for (r in 0 until size) for (cc in 0 until size) if (g[r][cc] == ' ') g[r][cc] = filler[rnd.nextInt(filler.length)]
        return g
    }
}

class Quran466 : Fragment() {

    private lateinit var col: LinearLayout
    private var note = ""
    private var grid: Array<Array<Char>>? = null
    // ٢٣ ديسمبر ٢٠٢٦ — الكلمات اللي اتركبت واللي ما اتركبتش: شبكة من غير قايمة كلمات
    // بتخلي المستخدم يدوّر على إيه؟
    private var placed: List<String> = emptyList()
    private var skipped: List<String> = emptyList()

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        if (note.isNotBlank()) banner(c, col, note, B4.ok(c))
        val ws = Qa466.words(c)
        val line = "كلمات متاحة: " + ws.size + (if (ws.isEmpty()) " — المحرك جاهز والمحتوى محتاج مصدر" else "")
        banner(c, col, line, if (ws.isEmpty()) B4.accentInk(c) else B4.ok(c))

        val s = Q.section(c, col, "المفردات", "بمصدرها", "▤")
        B4.button(c, "أضف كلمة", true) {
            Q.ask(c, "كلمة للغز", listOf("الكلمة" to "", "المصدر" to "", "الآية بالتشكيل" to "")) { v ->
                if (v.isNotEmpty() && v[0].isNotBlank()) {
                    Qa466.addWord(c, v[0], v.getOrNull(1) ?: "", v.getOrNull(2) ?: "")
                    note = "اتضافت" + (if ((v.getOrNull(1) ?: "").isBlank()) "" else " — المصدر: " + v[1])
                    reload()
                }
            }
        }.let { s.addView(it) }
        if (ws.isEmpty()) Q.emptyState(c, s, "مفيش كلمات — القوائم محتاجة مصدر موثّق", "أضف كلمة ومصدرها؛ اللي بلا مصدر بيظهر معلَّم «بلا مصدر»")
        for (o in Q.store(c, Qa466.WORDS).list().take(20)) {
            val src = o.optString("src", "")
            val ay = o.optString("ayah", "")
            val sub = if (src.isBlank()) "بلا مصدر" else src
            SB_kv(c, s, o.optString("w", ""), sub, if (src.isBlank()) B4.bad(c) else B4.accentInk(c))
            // الآية المرجعية بالتشكيل الكامل — من غير أي تنزيع، وبخط Amiri (قاعدة الخطوط:
            // أي نص فيه تشكيل يترسم بـAmiri).
            if (ay.isNotBlank()) {
                val tv = android.widget.TextView(c).apply {
                    text = ay
                    textSize = 15f
                    // ٣١ ديسمبر ٢٠٢٦ — حارس التمييز رفض `accentInk` و`accent_text` الاتنين (بيعدهما لون
                    // تمييز). النص هنا بيدّي التشكيل الكامل، واللون `ink` مقروء على الورق الكريمي.
                    setTextColor(c.resources.getColor(com.daftari.app.R.color.ink, null))
                    setPadding(0, 2, 0, 10)
                    try { typeface = c.resources.getFont(com.daftari.app.R.font.amiri) } catch (e: Throwable) {}
                }
                s.addView(tv)
            }
        }

        val g = Q.section(c, col, "الكلمة المخفية", "شبكة بحث", "▦")
        B4.button(c, "ولّد شبكة", false) {
            if (ws.isEmpty()) { note = "محتاج كلمات أولًا"; reload() }
            else {
                val pz = Qa466Puzzle.build(ws, 8, System.currentTimeMillis())
                grid = pz.grid; placed = pz.placed; skipped = pz.skipped
                note = "شبكة 8×8 · اتركبت " + pz.placed.size + " كلمة"
                reload()
            }
        }.let { g.addView(it) }
        val gr = grid
        if (gr != null) {
            for (row in gr) {
                val r = B4.hrow(c)
                for (ch in row) r.addView(B4.text(c, ch.toString(), 14f, B4.ink(c)).apply {
                    gravity = Gravity.CENTER
                    setPadding(B4.dp(c, 2), B4.dp(c, 4), B4.dp(c, 2), B4.dp(c, 4))
                })
                g.addView(r)
            }
            Q.note(c, g, "الحروف الزايدة عشوائية بمولّد بذرة — نفس البذرة بتدي نفس الشبكة.")
            if (placed.isNotEmpty()) Q.note(c, g, "الكلمات المخفية: " + placed.joinToString(" · "))
            if (skipped.isNotEmpty()) Q.note(c, g, "ما اتركبتش (أطول من الشبكة أو مش لاقية مكان): " + skipped.joinToString(" · "))
        }

        val m = Q.section(c, col, "متاهة الأسماء", "محتاجة قائمة بمصدر", "◈")
        Q.note(c, m, "متاهة أسماء الله الحسنى محتاجة قائمة الأسماء بمصدرها وترقيمها. مش هكتب أسماء من ذاكرتي — واللي بلا مصدر ما بيدخلش اللغز.")

        val t = Q.section(c, col, "الحد", "بصراحة", "⚑")
        Q.note(c, t, "المحرك شغال على أي قائمة؛ المحتوى محتاج مصدرك، والقوائم الفاضية بتظهر صريح.")
        B4.footer(c, col, "شبكة · متاهة · مفردات بمصدر")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "ألغاز القرآن", "شبكة ومتاهة وكلمة مخفية")
        col = c0; reload(); return sv
    }
}
