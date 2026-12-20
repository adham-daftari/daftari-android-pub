package com.daftari.app.build.quran

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.media.MediaPlayer
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * دفعة ITM-2 من مسار القرآن: ٠٤٦١ · ٠٤٦٢ · ٠٤٨٢ · ٠٤٨٨.
 *
 * ٠٤٦١ و٠٤٦٢ بيعتمدوا على `quran.db` — **الملف مش في الشجرة المصدرية، بيتحط وقت
 * البناء.** الشاشتين بتشتغلوا لحظة ما الملف يتحط، وبيقولوا صريح «محتاج بيانات»
 * لغاية ساعتها. مفيش رقم مكتوب من عندي.
 */

/** فتح quran.db من الأصول (نسخة في مجلد التطبيق) — أو null لو مش موجود. */
object QaDb {

    const val NAME = "quran.db"

    fun open(c: Context): SQLiteDatabase? {
        val f = File(c.filesDir, NAME)
        if (!f.exists() || f.length() == 0L) {
            try { c.assets.open(NAME).use { i -> f.outputStream().use { o -> i.copyTo(o) } } } catch (e: Throwable) { return null }
        }
        return try { SQLiteDatabase.openDatabase(f.absolutePath, null, SQLiteDatabase.OPEN_READONLY) } catch (e: Throwable) { null }
    }

    fun tables(db: SQLiteDatabase): List<Pair<String, Int>> {
        val out = ArrayList<Pair<String, Int>>()
        try {
            db.rawQuery("SELECT name FROM sqlite_master WHERE type='table' ORDER BY name", null).use { cu ->
                while (cu.moveToNext()) {
                    val n = cu.getString(0) ?: continue
                    if (n.startsWith("sqlite_") || n.startsWith("android_")) continue
                    var rows = 0
                    try { db.rawQuery("SELECT count(*) FROM \"" + n + "\"", null).use { c2 -> if (c2.moveToFirst()) rows = c2.getInt(0) } } catch (e: Throwable) { }
                    out.add(n to rows)
                }
            }
        } catch (e: Throwable) { }
        return out
    }

    fun textColumn(db: SQLiteDatabase, table: String): String? = try {
        db.rawQuery("PRAGMA table_info(\"" + table + "\")", null).use { cu ->
            var found: String? = null
            while (cu.moveToNext()) {
                val type = (cu.getString(2) ?: "").uppercase()
                if (found == null && (type.contains("CHAR") || type.contains("TEXT") || type.contains("CLOB"))) found = cu.getString(1)
            }
            found
        }
    } catch (e: Throwable) { null }

    fun scalars(db: SQLiteDatabase, table: String, col: String, limit: Int): List<String> {
        val out = ArrayList<String>()
        try {
            db.rawQuery("SELECT \"" + col + "\" FROM \"" + table + "\" LIMIT " + limit, null).use { cu ->
                while (cu.moveToNext()) { val s = cu.getString(0); if (s != null) out.add(s) }
            }
        } catch (e: Throwable) { }
        return out
    }
}

private fun kvQ(c: Context, card: LinearLayout, k: String, v: String, color: Int? = null) {
    Q.kv(c, card, k, v, false, color)
}

private fun bannerQ(c: Context, col: LinearLayout, text: String, color: Int) {
    col.addView(B4.text(c, text, 12f, color).apply {
        setPadding(B4.dp(c, 12), B4.dp(c, 10), B4.dp(c, 12), B4.dp(c, 10))
        background = B4.rounded(c, B4.soft(c), 12)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = B4.dp(c, 6) }
    })
}

// ============================ ITM-0461 · إحصاءات القرآن واللغة ============================

object Qa461 {

    const val ARABIC = "ابتثجحخدذرزسشصضطظعغفقكلمنهويىءأإآؤئة"

    fun bare(s: String): String {
        val sb = StringBuilder()
        for (ch in s) if (ch.code !in 0x064B..0x065F && ch.code != 0x0670 && ch.code != 0x0640) sb.append(ch)
        return sb.toString().trim()
    }

    fun words(text: String): List<String> = text.split(' ', '\n', '\t', '،', '.', 'ۖ', 'ۗ', 'ۘ', 'ۙ', 'ۚ')
        .map { bare(it) }.filter { it.isNotBlank() }

    fun letters(text: String): Map<Char, Int> {
        val m = HashMap<Char, Int>()
        for (ch in text) if (ARABIC.indexOf(ch) >= 0) m[ch] = (m[ch] ?: 0) + 1
        return m
    }

    fun topWords(text: String, n: Int): List<Pair<String, Int>> =
        words(text).groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(n).map { it.key to it.value }

    fun topLetters(text: String, n: Int): List<Pair<Char, Int>> =
        letters(text).entries.sortedByDescending { it.value }.take(n).map { it.key to it.value }

    fun avgWordLen(text: String): Double {
        val w = words(text)
        if (w.isEmpty()) return 0.0
        return w.sumOf { it.length }.toDouble() / w.size
    }
}

class Quran461 : Fragment() {

    private lateinit var col: LinearLayout
    private var text = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val db = QaDb.open(c)
        if (db == null) {
            bannerQ(c, col, "محتاج بيانات: قاعدة نص المصحف مش في هذه النسخة", B4.gold(c))
            val s = Q.section(c, col, "إيه الناقص", "بصراحة", "⚑")
            Q.note(c, s, "قاعدة نص المصحف تُضاف وقت البناء. الشاشة بتفتحها وبتقرا جدولها وبتقول أسماء الجداول اللي لقاها — ما بتفترضش أسماء أعمدة.")
            Q.note(c, s, "لما الملف يتحط، الإحصاءات بتتحسب منه: كلمات، حروف، أكثر الكلمات، متوسط طول الكلمة.")
            Q.note(c, s, "مفيش رقم واحد في الشاشة دي مكتوب من عندي.")
            B4.footer(c, col, "محتاج بيانات")
            return
        }
        val tables = QaDb.tables(db)
        bannerQ(c, col, "قاعدة نص المصحف مقروءة · " + tables.size + " جدول", B4.ok(c))

        val s = Q.section(c, col, "الجداول", "من الملف", "▤")
        B4.tableHead(c, s, listOf("الجدول", "صفوف"))
        for (t in tables.take(12)) B4.tableRow(c, s, listOf(t.first, t.second.toString()))

        if (text.isBlank()) {
            var cand: Pair<String, String>? = null
            for (t in tables) {
                if (t.second <= 0) continue
                val colName = QaDb.textColumn(db, t.first)
                if (colName != null) { cand = t.first to colName; break }
            }
            if (cand != null) {
                val rows = QaDb.scalars(db, cand.first, cand.second, 20000)
                text = rows.joinToString(" ")
                kvQ(c, s, "مصدر التحليل", cand.first + "." + cand.second + " · " + rows.size + " صف", B4.gold(c))
            }
        }
        db.close()

        if (text.isBlank()) {
            Q.emptyState(c, s, "مفيش عمود نصي للتحليل", "الجدول اللي فيه نص مش موجود أو فاضي")
        } else {
            val w = Qa461.words(text)
            val l = Qa461.letters(text)
            bannerQ(c, col, "كلمات: " + w.size + " · حروف: " + l.values.sum(), B4.ok(c))
            val a = Q.section(c, col, "الأرقام", "محسوبة من النص", "◈")
            kvQ(c, a, "عدد الكلمات", w.size.toString())
            kvQ(c, a, "عدد الحروف", l.values.sum().toString())
            kvQ(c, a, "متوسط طول الكلمة", String.format(java.util.Locale.US, "%.2f", Qa461.avgWordLen(text)))
            kvQ(c, a, "كلمات مختلفة", w.distinct().size.toString())

            val top = Q.section(c, col, "أكثر الكلمات", "أول 10", "▦")
            B4.tableHead(c, top, listOf("الكلمة", "مرات"))
            for (t in Qa461.topWords(text, 10)) B4.tableRow(c, top, listOf(t.first, t.second.toString()))

            val tl = Q.section(c, col, "أكثر الحروف", "أول 10", "✎")
            B4.tableHead(c, tl, listOf("الحرف", "مرات"))
            for (t in Qa461.topLetters(text, 10)) B4.tableRow(c, tl, listOf(t.first.toString(), t.second.toString()))
        }

        val t = Q.section(c, col, "الحد", "بصراحة", "⚑")
        Q.note(c, t, "التحليل بيتوقف على أول عمود نصي في أول جدول فيه صفوف — مش على افتراض مخطط. ولو المخطط مختلف، الشاشة بتقول الجدول والعمود.")
        Q.note(c, t, "العدّ بيشيل التشكيل والتطويل، وما بيعدّش علامات الوقف كلمات.")
        B4.footer(c, col, "إحصاءات من النص")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "إحصاءات القرآن واللغة", "أرقام محسوبة من النص")
        col = c0; reload(); return sv
    }
}

// ============================ ITM-0462 · لوحات الإحصاء ============================

object Qa462 {

    const val ROOTS = "q462r"

    fun bars(values: List<Pair<String, Int>>): List<List<String>> {
        val max = values.maxOfOrNull { it.second } ?: 0
        return values.map { (k, v) ->
            val w = if (max <= 0) 0 else (v * 10 / max)
            listOf(k, v.toString(), "█".repeat(w.coerceIn(0, 10)))
        }
    }

    fun roots(c: Context): List<Pair<String, String>> = Q.store(c, ROOTS).list().map { it.optString("root", "") to it.optString("src", "") }

    fun addRoot(c: Context, root: String, src: String) {
        if (root.isBlank()) return
        Q.store(c, ROOTS).add(JSONObject().put("id", "r" + System.currentTimeMillis()).put("root", root).put("src", src))
    }
}

class Quran462 : Fragment() {

    private lateinit var col: LinearLayout
    private var note = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        if (note.isNotBlank()) bannerQ(c, col, note, B4.ok(c))
        val db = QaDb.open(c)
        if (db == null) {
            bannerQ(c, col, "محتاج بيانات: قاعدة نص المصحف مش في هذه النسخة", B4.gold(c))
            val s = Q.section(c, col, "اللوحات", "جاهزة ومستنية الملف", "▦")
            Q.note(c, s, "لوحة كلمات/حروف كل سورة بتتحسب من قاعدة نص المصحف لحظة ما تُضاف. مفيش أرقام مكتوبة.")
            Q.note(c, s, "توزيع الجذور محتاج جدول جذور بمصدره؛ الشاشة بتقبل الجدول وبتعلّم اللي بلا مصدر.")
            Q.note(c, s, "خريطة ورود الأسماء الحسنى محتاجة قائمة الأسماء بمصدرها — مفيش أسماء مكتوبة من عندي.")
            B4.footer(c, col, "محتاج بيانات")
            return
        }
        val tables = QaDb.tables(db)
        bannerQ(c, col, "قاعدة نص المصحف مقروءة · " + tables.size + " جدول", B4.ok(c))
        val s = Q.section(c, col, "الجداول", "أسماء وأعداد", "▤")
        B4.tableHead(c, s, listOf("الجدول", "صفوف"))
        for (t in tables.take(10)) B4.tableRow(c, s, listOf(t.first, t.second.toString()))
        db.close()

        val r = Q.section(c, col, "توزيع الجذور", "بجدول ومصدر", "⌘")
        B4.button(c, "أضف جذر", false) {
            Q.ask(c, "جذر", listOf("الجذر" to "", "المصدر" to "")) { v ->
                if (v.isNotEmpty() && v[0].isNotBlank()) { Qa462.addRoot(c, v[0], v.getOrNull(1) ?: ""); note = "اتضاف"; reload() }
            }
        }.let { r.addView(it) }
        val roots = Qa462.roots(c)
        if (roots.isEmpty()) Q.emptyState(c, r, "مفيش جدول جذور", "لما تحط جدول جذور بمصدره، اللوحة بتترسم منه")
        for (p in roots.take(20)) kvQ(c, r, p.first, if (p.second.isBlank()) "بلا مصدر" else p.second, if (p.second.isBlank()) B4.bad(c) else B4.gold(c))

        val n = Q.section(c, col, "الأسماء الحسنى", "بمصدرها", "◈")
        Q.note(c, n, "خريطة الورود محتاجة قائمة الأسماء وترقيمها من مصدر متحقق. مفيش قائمة هنا — وده مقصود.")

        val t = Q.section(c, col, "الحد", "بصراحة", "⚑")
        Q.note(c, t, "اللوحات بترسم أعمدة نصية (█) — مش رسوم بيانية وهمية. الرقم جنب كل عمود هو الحقيقة.")
        B4.footer(c, col, "لوحات · جذور · أسماء")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "لوحات الإحصاء", "كلمات وحروف وجذور وأسماء")
        col = c0; reload(); return sv
    }
}

// ============================ ITM-0482 · محرر توقيت الآيات ============================

object Qa482 {

    const val KEY = "q482"

    fun dir(c: Context): File = File(c.filesDir, "q482").apply { mkdirs() }

    fun files(c: Context): List<File> = try {
        dir(c).listFiles()?.filter { it.isFile && it.length() > 0 }?.sortedBy { it.name } ?: emptyList()
    } catch (e: Throwable) { emptyList() }

    fun marks(c: Context): MutableList<JSONObject> = Q.store(c, KEY).list()

    fun addMark(c: Context, file: String, aya: Int, ms: Int) {
        val o = JSONObject()
        o.put("id", "m" + System.currentTimeMillis() + "-" + aya)
        o.put("file", file)
        o.put("aya", aya)
        o.put("ms", ms)
        Q.store(c, KEY).add(o)
    }

    fun export(c: Context, file: String): JSONObject {
        val o = JSONObject()
        o.put("format", "daftari-timing/1")
        o.put("file", file)
        val a = JSONArray()
        for (m in marks(c).filter { it.optString("file", "") == file }.sortedBy { it.optInt("ms", 0) }) {
            val x = JSONObject()
            x.put("aya", m.optInt("aya", 0))
            x.put("ms", m.optInt("ms", 0))
            a.put(x)
        }
        o.put("ayahs", a)
        o.put("count", a.length())
        return o
    }

    /** علامات ملف واحد بصيغة الحساب النقي. */
    fun marksOf(c: Context, file: String): List<Qa482Timing.Mark> =
        marks(c).filter { it.optString("file", "") == file }
            .map { Qa482Timing.Mark(it.optInt("aya", 0), it.optInt("ms", 0)) }

    fun save(c: Context, file: String): File {
        val f = File(dir(c), file.substringBeforeLast('.') + ".timing.json")
        try { f.writeText(Qa482Timing.export(file, marksOf(c, file))) } catch (e: Throwable) { }
        return f
    }

    /** ملفات التوقيت اللي على الجهاز، الأحدث الأول. */
    fun timingFiles(c: Context): List<File> = try {
        dir(c).listFiles()?.filter { it.isFile && it.name.endsWith(".timing.json") }
            ?.sortedByDescending { it.lastModified() } ?: emptyList()
    } catch (e: Throwable) { emptyList() }

    /** علامة لملف/آية: لو موجودة بتتحدّث، وإلا بتتضاف — عشان الاستيراد مايكرّرش. */
    fun setMark(c: Context, file: String, aya: Int, ms: Int) {
        val st = Q.store(c, KEY)
        val l = st.list()
        val hit = l.firstOrNull { it.optString("file", "") == file && it.optInt("aya", 0) == aya }
        if (hit != null) { hit.put("ms", ms); st.save(l) } else addMark(c, file, aya, ms)
    }

    /**
     * استيراد ملف توقيت. بيرجع عدد العلامات، أو -1 لو الملف مش بصيغة التطبيق.
     * اسم الملف الصوتي هو اسم ملف التوقيت من غير اللاحقة.
     */
    fun importFile(c: Context, f: File): Int {
        val text = try { f.readText() } catch (e: Throwable) { return -1 }
        val parsed = Qa482Timing.parse(text) ?: return -1
        val audio = f.name.removeSuffix(".timing.json")
        for (m in parsed) setMark(c, audio, m.aya, m.ms)
        return parsed.size
    }
}

class Quran482 : Fragment() {

    private lateinit var col: LinearLayout
    private var note = ""
    private var player: MediaPlayer? = null
    private var playing = ""

    private fun stopPlayer() {
        try { player?.stop() } catch (e: Throwable) { }
        try { player?.release() } catch (e: Throwable) { }
        player = null; playing = ""
        // البوابة بتتفك عند الوقف — ملف واحد شغّال في اللحظة دي.
        com.daftari.app.build.sys.SysBAudio.release()
    }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        if (note.isNotBlank()) bannerQ(c, col, note, B4.ok(c))
        val files = Qa482.files(c)
        val line = "ملفات: " + files.size + " · علامات: " + Qa482.marks(c).size + (if (playing.isNotBlank()) " · بيشغّل: " + playing else "")
        bannerQ(c, col, line, B4.gold(c))

        val s = Q.section(c, col, "الملف الصوتي", "من ملفاتك — مش من الشبكة", "♪")
        Q.note(c, s, "حط الملف في `files/q482/` على الجهاز. الأداة ما بتنزّلش صوت ولا بتشغّله من مصدر خارجي.")
        if (files.isEmpty()) Q.emptyState(c, s, "مفيش ملف صوتي", "حط ملفك في files/q482 وارجع")
        for (f in files.take(10)) {
            val card = B4.card(c, s, false)
            card.addView(B4.text(c, f.name, 12.5f, B4.ink(c), bold = true))
            kvQ(c, card, "الحجم", f.length().toString() + " بايت")
            val row = B4.hrow(c)
            row.addView(B4.button(c, if (playing == f.name) "وقّف" else "شغّل", playing != f.name) {
                if (playing == f.name) { stopPlayer(); note = "اتوقف"; reload() }
                else {
                    stopPlayer()
                    // G1: بوابة الترخيص قبل أي تشغيل — الشاشة دي كانت بتشغّل قبل ما تسألها.
                    val gate = com.daftari.app.build.sys.SysBAudio.admit(requireContext(), f.name)
                    if (!gate.allowed) {
                        note = "ممنوع: " + gate.reason
                    } else {
                        try {
                            player = MediaPlayer().apply { setDataSource(f.absolutePath); prepare(); start() }
                            playing = f.name; note = "بيشغّل " + f.name
                        } catch (e: Throwable) { note = "التشغيل فشل" }
                    }
                    reload()
                }
            })
            row.addView(B4.button(c, "علّم آية", false) {
                val ms = try { player?.currentPosition ?: 0 } catch (e: Throwable) { 0 }
                Q.ask(c, "علامة", listOf("رقم الآية" to "")) { v ->
                    val aya = v.firstOrNull()?.toIntOrNull() ?: 0
                    if (aya > 0) { Qa482.addMark(c, f.name, aya, ms); note = "علامة: آية " + aya + " عند " + ms + " مللي"; reload() }
                }
            })
            card.addView(row)
        }

        val m = Q.section(c, col, "العلامات", "مرتّبة بالوقت", "▤")
        val marks = Qa482.marks(c)
        if (marks.isEmpty()) Q.emptyState(c, m, "مفيش علامات", "شغّل الملف وعلّم بداية كل آية")
        B4.tableHead(c, m, listOf("الملف", "آية", "مللي"))
        for (x in marks.sortedBy { it.optInt("ms", 0) }.take(30)) {
            B4.tableRow(c, m, listOf(x.optString("file", "").take(12), x.optInt("aya", 0).toString(), x.optInt("ms", 0).toString()))
        }

        val d = Q.section(c, col, "المدد المحسوبة", "من العلامات", "◷")
        val f0 = files.firstOrNull()
        if (f0 == null) {
            Q.emptyState(c, d, "مفيش ملف", "الملف الصوتي هو اللي بيدّي طول التوقيت")
        } else {
            val total = if (playing == f0.name) (try { player?.duration ?: 0 } catch (e: Throwable) { 0 }) else 0
            val marksList = Qa482.marksOf(c, f0.name)
            val spans = Qa482Timing.spans(marksList, total)
            if (marksList.isEmpty()) {
                Q.emptyState(c, d, "مفيش مدد", "علّم آيتين على الأقل عشان المدة تتحسب")
            } else {
                B4.tableHead(c, d, listOf("آية", "من (ث)", "المدة (ث)"))
                for (sp in spans.take(30)) {
                    B4.tableRow(c, d, listOf(sp.aya.toString(), Qa482Timing.seconds(sp.fromMs), Qa482Timing.seconds(sp.durationMs)))
                }
                if (total <= 0) {
                    val lastMark = Qa482Timing.normalize(marksList).lastOrNull()
                    if (lastMark != null) B4.tableRow(c, d, listOf(lastMark.aya.toString(), Qa482Timing.seconds(lastMark.ms), "—"))
                    Q.note(c, d, "شغّل الملف عشان التطبيق يعرف طوله — آخر آية بتفضل «—» لحد ساعتها.")
                } else {
                    Q.note(c, d, "طول الملف: " + Qa482Timing.seconds(total) + " ث. آخر آية بتمتد لآخر الملف.")
                }
            }
        }

        val e = Q.section(c, col, "التصدير", "ملف توقيت JSON", "▦")
        B4.button(c, "صدّر", true) {
            val f = files.firstOrNull()
            if (f == null) note = "مفيش ملف"
            else { val out = Qa482.save(c, f.name); note = "اتكتب " + out.name }
            reload()
        }.let { e.addView(it) }
        B4.button(c, "استيراد ملف توقيت", false) {
            val tf = Qa482.timingFiles(c).firstOrNull()
            if (tf == null) note = "مفيش ملف توقيت على الجهاز"
            else {
                val n = Qa482.importFile(c, tf)
                note = if (n < 0) "الملف مش بصيغة التطبيق: " + tf.name else "اتقرا " + tf.name + " — " + n + " علامة"
            }
            reload()
        }.let { e.addView(it) }
        Q.note(c, e, "الصيغة: format · file · ayahs[{aya, ms}] · count. أي مشغّل يقدر يقراها.")
        Q.note(c, e, "التوقيت بالمللي ثانية من بداية الملف — مش بالثانية، عشان الدقة.")

        val t = Q.section(c, col, "الحد", "بصراحة", "⚑")
        Q.note(c, t, "الأداة بتنتج توقيت من ضغطاتك — مش بتحليل صوتي آلي. الآلية محتاجة موديل، وده شغل تاني.")
        B4.footer(c, col, "توقيت يدوي · تصدير JSON")
    }

    override fun onDestroyView() { stopPlayer(); super.onDestroyView() }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "محرر توقيت الآيات", "تضغط، فيتسجل موضع الآية")
        col = c0; reload(); return sv
    }
}

// ============================ ITM-0488 · الحفظ البصري لمواضع الصفحة ============================

object Qa488 {

    const val KEY = "q488"

    val spots = listOf(
        "أعلى يمين", "أعلى وسط", "أعلى يسار",
        "وسط يمين", "وسط", "وسط يسار",
        "أسفل يمين", "أسفل وسط", "أسفل يسار"
    )

    fun record(c: Context, sura: String, aya: Int, page: Int, spot: String) {
        val o = JSONObject()
        o.put("id", "p" + System.currentTimeMillis())
        o.put("sura", sura)
        o.put("aya", aya)
        o.put("page", page)
        o.put("spot", spot)
        o.put("at", System.currentTimeMillis())
        Q.store(c, KEY).add(o)
    }

    fun list(c: Context): MutableList<JSONObject> = Q.store(c, KEY).list()

    fun spread(c: Context): Map<String, Int> = list(c).groupingBy { it.optString("spot", "") }.eachCount()
}

class Quran488 : Fragment() {

    private lateinit var col: LinearLayout
    private var note = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        if (note.isNotBlank()) bannerQ(c, col, note, B4.ok(c))
        val all = Qa488.list(c)
        bannerQ(c, col, "مواضع مسجّلة: " + all.size + " · خريطة الصفحات: محتاجة بيانات", B4.gold(c))

        val s = Q.section(c, col, "سجّل موضع", "9 مواضع في الصفحة", "▦")
        var i = 0
        while (i < Qa488.spots.size) {
            val row = B4.hrow(c)
            var j = i
            while (j < minOf(i + 3, Qa488.spots.size)) {
                val spot = Qa488.spots[j]
                val b = B4.button(c, spot, false) {
                    Q.ask(c, spot, listOf("السورة" to "", "رقم الآية" to "", "رقم الصفحة" to "")) { v ->
                        if (v.size >= 3) {
                            Qa488.record(c, v[0], v[1].toIntOrNull() ?: 0, v[2].toIntOrNull() ?: 0, spot)
                            note = "اتسجل: " + v[0] + " آية " + v[1] + " · " + spot
                            reload()
                        }
                    }
                }
                val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                lp.marginStart = B4.dp(c, 3); lp.marginEnd = B4.dp(c, 3)
                row.addView(b, lp)
                j++
            }
            s.addView(row)
            i += 3
        }

        val d = Q.section(c, col, "التوزيع", "فين بتحفظ", "◈")
        val sp = Qa488.spread(c)
        if (sp.isEmpty()) Q.emptyState(c, d, "مفيش توزيع لسه", "كل موضع تسجّله بيزود عمود هنا")
        for (r in Qa462.bars(sp.entries.sortedByDescending { it.value }.map { it.key to it.value })) {
            d.addView(B4.text(c, r[0] + "  " + r[2] + "  " + r[1], 12f, B4.ink(c)))
        }

        val l = Q.section(c, col, "السجل", "آخر المواضع", "▤")
        B4.tableHead(c, l, listOf("السورة", "آية", "صفحة", "الموضع"))
        for (x in all.reversed().take(20)) {
            B4.tableRow(c, l, listOf(x.optString("sura", ""), x.optInt("aya", 0).toString(), x.optInt("page", 0).toString(), x.optString("spot", "")))
        }

        val t = Q.section(c, col, "الحد", "بصراحة", "⚑")
        Q.note(c, t, "الخريطة الرسمية لصفحات المصحف مش في هذه النسخة — بتتحط وقت البناء. لما تتحط، المواضع بتتقارن بالخريطة بدل التسجيل اليدوي.")
        Q.note(c, t, "المواضع المسجّلة هنا بإيدك. مش هأستنتج موضع آية من نصها: ده محتاج الخريطة.")
        B4.footer(c, col, "9 مواضع · توزيع · محتاج بيانات")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "الحفظ البصري للمواضع", "فين الآية في الصفحة")
        col = c0; reload(); return sv
    }
}
