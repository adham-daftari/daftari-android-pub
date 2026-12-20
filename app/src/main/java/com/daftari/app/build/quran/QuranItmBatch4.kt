package com.daftari.app.build.quran

import android.content.Context
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONObject
import java.io.File

/**
 * دفعة ITM-4 من مسار القرآن: 0531 · 0532 · 0580.
 */

private fun banner4(c: Context, col: LinearLayout, text: String, color: Int) {
    col.addView(B4.text(c, text, 12f, color).apply {
        setPadding(B4.dp(c, 12), B4.dp(c, 10), B4.dp(c, 12), B4.dp(c, 10))
        background = B4.rounded(c, B4.soft(c), 12)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = B4.dp(c, 6) }
    })
}

private fun kv4(c: Context, card: LinearLayout, k: String, v: String, color: Int? = null) {
    Q.kv(c, card, k, v, false, color)
}

// ============================ ITM-0531 · جداول برايل من مصدر ============================

/**
 * ITM-0531 — جداول برايل العربي للقرآن تُستخدم **من مصدر موثّق الترخيص** يزوّده المستخدم.
 *
 * **ما فيش تحويل مكتوب هنا.** الشاشة بتقرا الجدول من ملف، وبتتحقق من كل صف
 * (حرف · نقاط · مصدر · رخصة)، ولو الملف مش موجود بتقول `محتاج بيانات` وبتعرض المخطط.
 * التحويل نفسه ([Qa531.cell]) بيتنفّذ على النقاط اللي في الجدول فقط.
 */
object Qa531 {

    const val DIR = "q531"
    const val FILE = "table.json"

    fun file(c: Context): File = File(File(c.filesDir, DIR).apply { mkdirs() }, FILE)

    fun raw(c: Context): JSONObject? = try {
        val f = file(c)
        if (!f.exists()) null else JSONObject(f.readText())
    } catch (e: Throwable) { null }

    class Row(val ch: String, val dots: String, val source: String, val licence: String) {
        val ok: Boolean get() = ch.isNotBlank() && dots.isNotBlank() && source.isNotBlank() && licence.isNotBlank()
    }

    fun rows(c: Context): List<Row> {
        val o = raw(c) ?: return emptyList()
        val a = o.optJSONArray("rows") ?: return emptyList()
        val out = ArrayList<Row>()
        for (i in 0 until a.length()) {
            val r = a.optJSONObject(i) ?: continue
            out.add(Row(r.optString("ch", ""), r.optString("dots", ""), r.optString("source", ""), r.optString("licence", "")))
        }
        return out
    }

    /** خلية برايل من النقاط (1..6) — التحويل رياضة Unicode، والنقاط من الجدول. */
    fun cell(dots: String): String {
        var bits = 0
        for (ch in dots) {
            when (ch) {
                '1' -> bits = bits or 0x01
                '2' -> bits = bits or 0x02
                '3' -> bits = bits or 0x04
                '4' -> bits = bits or 0x08
                '5' -> bits = bits or 0x10
                '6' -> bits = bits or 0x20
            }
        }
        return if (bits == 0) "" else String(Character.toChars(0x2800 + bits))
    }

    /** حرف → خلية، من الجدول المحمّل فقط. لو الحرف مش في الجدول بيرجع null. */
    fun of(c: Context, ch: String): String? {
        val r = rows(c).firstOrNull { it.ch == ch } ?: return null
        return cell(r.dots)
    }

    fun complete(c: Context): Boolean {
        val rs = rows(c)
        return rs.isNotEmpty() && rs.all { it.ok }
    }
}

class Quran531 : Fragment() {

    private lateinit var col: LinearLayout
    private var note = ""
    private var probe = "ب"

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        if (note.isNotBlank()) banner4(c, col, note, B4.ok(c))
        val rows = Qa531.rows(c)
        val ok = Qa531.complete(c)
        banner4(
            c, col,
            if (rows.isEmpty()) "محتاج بيانات: جدول برايل مش محمّل" else "صفوف: " + rows.size + (if (ok) " · كلها بمصدر ورخصة" else " · ناقصة مصدر/رخصة"),
            if (ok) B4.ok(c) else B4.gold(c)
        )

        if (rows.isEmpty()) {
            val s = Q.section(c, col, "الملف المطلوب", "بمصدره ورخصته", "⠷")
            Q.note(c, s, "الجدول محفوظ على الجهاز.")
            Q.note(c, s, "الشكل: { rows: [ { ch, dots, source, licence } ] } — dots أرقام النقاط 1..6 زي «12».")
            Q.note(c, s, "**مفيش جدول مكتوب جوّه التطبيق.** الجدول اللي بترخيصه هو اللي بيتحمّل، واللي بلا مصدر أو رخصة بيترفض.")
            Q.note(c, s, "التحويل لخلية Unicode رياضة (U+2800 + مجموع النقاط) — مش اختراع لجدول.")
            B4.footer(c, col, "محتاج بيانات")
            return
        }

        val s = Q.section(c, col, "الجدول", "حرف ← نقاط ← خلية", "⠷")
        B4.tableHead(c, s, listOf("الحرف", "النقاط", "الخلية", "الحالة"))
        for (r in rows.take(60)) {
            B4.tableRow(c, s, listOf(r.ch, r.dots, Qa531.cell(r.dots), if (r.ok) "بمصدر" else "المحتوى لسه مش موثّق"))
        }
        val bad = rows.filter { !it.ok }
        if (bad.isNotEmpty()) {
            Q.note(c, s, "صفوف مرفوضة: " + bad.size + " — كل واحد لازم مصدر ورخصة.")
        }

        val p = Q.section(c, col, "جرّب حرف", "من الجدول فقط", "◈")
        val cell = Qa531.of(c, probe)
        kv4(c, p, "الحرف", probe)
        kv4(c, p, "الخلية", if (cell == null) "مش في الجدول" else cell, if (cell == null) B4.bad(c) else B4.ok(c))
        val row = B4.hrow(c)
        for (ch in listOf("ا", "ب", "ت", "م", "ن")) {
            row.addView(B4.button(c, ch, probe == ch) { probe = ch; reload() })
        }
        p.addView(row)

        val t = Q.section(c, col, "الحد", "بصراحة", "⚑")
        Q.note(c, t, "الجدول بيتحمّل من ملفك. لو الترخيص ما بيسمحش بإعادة التوزيع، الملف بيفضل على الجهاز — ما بيتحطش في الأصول.")
        Q.note(c, t, "ما فيش تحويل حروف من عندي: أي حرف مش في الجدول بيظهر «مش في الجدول».")
        B4.footer(c, col, "جدول بمصدر · تحويل Unicode")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "جداول برايل للقرآن", "من مصدر مرخّص، مش مخترع")
        col = c0; reload(); return sv
    }
}

// ============================ ITM-0532 · تنقل صوتي ============================

/**
 * ITM-0532 — وضع تنقل صوتي: يعتمد على قارئ الشاشة المدمج، بأوصاف دقيقة للأزرار،
 * وتجربة كاملة من غير ما تبص على الشاشة.
 *
 * الشاشة بتعرض جدول الأوصاف والإيماءات، وبتديك قايمة تجربها باللمس (كل صف له وصف
 * مقروء + إجراء)، والإعداد محفوظ.
 */
object Qa532 {

    const val KEY = "q532"

    /** (الإيماءة، الإجراء، الوصف المسموع) */
    val gestures: List<List<String>> = listOf(
        listOf("سحب لليمين", "السابق", "انتقل للآية السابقة"),
        listOf("سحب لليسار", "التالي", "انتقل للآية التالية"),
        listOf("سحب لأعلى", "القسم السابق", "انتقل للقسم السابق"),
        listOf("سحب لأسفل", "القسم التالي", "انتقل للقسم التالي"),
        listOf("ضغطتان", "تشغيل/إيقاف", "شغّل أو أوقف التلاوة"),
        listOf("ثلاث ضغطات", "الموضع", "أين أنا الآن: السورة ورقم الآية")
    )

    fun voiceOn(c: Context): Boolean = try { Q.store(c, KEY).list().firstOrNull()?.optBoolean("on", true) ?: true } catch (e: Throwable) { true }

    fun setVoice(c: Context, on: Boolean) {
        val st = Q.store(c, KEY)
        val o = st.list().firstOrNull() ?: JSONObject().put("id", "c")
        o.put("on", on)
        st.clear(); st.add(o)
    }

    /** وصف جاهز للقارئ — بيتحط في contentDescription. */
    fun describe(step: Int, total: Int, sura: String, aya: Int, playing: Boolean): String {
        return "الخطوة " + step + " من " + total + " · سورة " + sura + " · آية " + aya + " · " + (if (playing) "التلاوة شغالة" else "التلاوة واقفة")
    }
}

class Quran532 : Fragment() {

    private lateinit var col: LinearLayout
    private var note = ""
    private var spoken = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        if (note.isNotBlank()) banner4(c, col, note, B4.ok(c))
        val on = Qa532.voiceOn(c)
        banner4(c, col, if (on) "التنقل الصوتي: مفعّل" else "التنقل الصوتي: مقفول", if (on) B4.ok(c) else B4.muted(c))

        val g = Q.section(c, col, "الإيماءات", "كل إيماءة ووصفها", "☰")
        B4.tableHead(c, g, listOf("الإيماءة", "الإجراء", "الوصف المسموع"))
        for (r in Qa532.gestures) B4.tableRow(c, g, r)

        val s = Q.section(c, col, "جرّب من غير ما تبص", "دوس على أي صف — الوصف بيتقرا", "◈")
        val steps = listOf(
            "1 · فتح المصحف" to "افتح شاشة المصحف — فهرس السور",
            "2 · اختيار سورة" to "اختار سورة — القايمة بتقرا الاسم ورقم السورة",
            "3 · موضعك" to "ثلاث ضغطات بتقول السورة ورقم الآية",
            "4 · التلاوة" to "ضغطتان بتشغّل التلاوة أو توقفها",
            "5 · التنقل" to "سحب لليمين أو لليسار للآية السابقة أو التالية"
        )
        for ((title, desc) in steps) {
            val card = B4.card(c, s, false)
            card.addView(B4.text(c, title, 13f, B4.ink(c), bold = true))
            card.addView(B4.text(c, desc, 11.5f, B4.muted(c)))
            card.contentDescription = title + ". " + desc
            card.setOnClickListener { spoken = desc; reload() }
        }
        if (spoken.isNotBlank()) {
            banner4(c, col, "اتقرا: " + spoken, B4.gold(c))
        }

        val row = B4.hrow(c)
        row.addView(B4.button(c, "مفعّل", on) { Qa532.setVoice(c, true); note = "اتفعّل"; reload() })
        row.addView(B4.button(c, "مقفول", !on) { Qa532.setVoice(c, false); note = "اتقفل"; reload() })
        s.addView(row)

        val t = Q.section(c, col, "الحد", "بصراحة", "⚑")
        Q.note(c, t, "الوضع بيعتمد على TalkBack بتاع النظام — مش قارئ صوتي خاص بالتطبيق. الأوصاف هي اللي بنتحكم فيها.")
        Q.note(c, t, "كل عنصر هنا له وصف مقروء، والصفوف نفسها بتوصف نفسها — مش «زر» وخلاص.")
        Q.note(c, t, "الربط في شاشة القراءة الفعلية لسه ما اتعملش — الشاشة دي بتعرض التجربة والأوصاف.")
        B4.footer(c, col, "TalkBack · أوصاف دقيقة · تجربة كاملة")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "التنقل الصوتي", "تجربة كاملة من غير نظر")
        col = c0; reload(); return sv
    }
}

// ============================ ITM-0580 · تابع من حيث توقفت ============================

/**
 * ITM-0580 — صف «تابع من حيث توقفت» وصف للاختصارات المثبّتة يحدده المستخدم.
 */
object Qa580 {

    const val LAST = "q580last"
    const val PINS = "q580pins"

    /**
     * **مصدر واحد للحقيقة:** `Prefs.lastReadSura/lastReadAyah` — قارئ السورة
     * (`SuraReaderFragment`) بيكتبهم عند التمرير. مفيش سجل تاني بيتخانق معاهم.
     * السجل المحلي (`q580last`) بيفضل للاختبار اليدوي بس.
     */
    fun last(c: Context): JSONObject? {
        try {
            val p = com.daftari.app.data.Prefs(c)
            if (p.lastReadSura > 0 && p.lastReadAyah > 0) {
                val name = com.daftari.app.quran.QuranDb.SURA_NAMES.getOrNull(p.lastReadSura - 1) ?: ("سورة " + p.lastReadSura)
                return JSONObject().put("id", "prefs").put("sura", name).put("suraNo", p.lastReadSura)
                    .put("aya", p.lastReadAyah).put("at", 0L)
            }
        } catch (e: Throwable) { }
        return Q.store(c, LAST).list().firstOrNull()
    }

    fun setLast(c: Context, sura: String, aya: Int, suraNo: Int = 0) {
        val st = Q.store(c, LAST)
        st.clear()
        st.add(
            JSONObject().put("id", "l").put("sura", sura).put("suraNo", suraNo)
                .put("aya", aya).put("at", System.currentTimeMillis())
        )
    }

    /** رقم السورة لموضع محفوظ: من الرقم المخزّن، وإلا من اسم السورة في بيانات المصحف. */
    fun suraNo(o: JSONObject): Int {
        val n = o.optInt("suraNo", 0)
        if (n in 1..Qa580Nav.SURAS) return n
        val i = com.daftari.app.quran.QuranDb.SURA_NAMES.indexOf(o.optString("sura", ""))
        return if (i >= 0) i + 1 else 0
    }

    fun pins(c: Context): MutableList<JSONObject> = Q.store(c, PINS).list()

    fun pin(c: Context, label: String, route: String) {
        if (label.isBlank() || route.isBlank()) return
        Q.store(c, PINS).add(JSONObject().put("id", "p" + System.currentTimeMillis()).put("label", label).put("route", route))
    }

    fun unpin(c: Context, id: String) { Q.store(c, PINS).remove(id) }
}

class Quran580 : Fragment() {

    private lateinit var col: LinearLayout
    private var note = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        if (note.isNotBlank()) banner4(c, col, note, B4.ok(c))
        val last = Qa580.last(c)
        val pins = Qa580.pins(c)
        banner4(
            c, col,
            if (last == null) "مفيش موضع سابق" else "آخر موضع: " + last.optString("sura", "") + " · آية " + last.optInt("aya", 0),
            if (last == null) B4.muted(c) else B4.ok(c)
        )

        val s = Q.section(c, col, "تابع من حيث توقفت", "صف واحد فوق", "▸")
        if (last == null) {
            Q.emptyState(c, s, "مفيش موضع محفوظ", "أول ما تقرا، الصف ده بيظهر لوحده")
            B4.button(c, "سجّل موضع دلوقتي", false) {
                Q.ask(c, "الموضع", listOf("السورة" to "", "رقم الآية" to "")) { v ->
                    if (v.size >= 2) {
                        val no = com.daftari.app.quran.QuranDb.SURA_NAMES.indexOf(v[0].trim()) + 1
                        Qa580.setLast(c, v[0].trim(), v[1].toIntOrNull() ?: 0, no)
                        note = if (no > 0) "اتسجل الموضع" else "اسم السورة مش معروف — اتسجل بالاسم بس"
                        reload()
                    }
                }
            }.let { s.addView(it) }
        } else {
            val card = B4.card(c, s, true)
            card.addView(B4.text(c, "تابع: " + last.optString("sura", "") + " · آية " + last.optInt("aya", 0), 14f, B4.ink(c), bold = true))
            card.addView(B4.text(c, "اضغط لترجع لنفس الموضع", 11.5f, B4.muted(c)))
            B4.button(c, "افتح الموضع", true) {
                val t = Qa580Nav.target(Qa580.suraNo(last), last.optInt("aya", 0)) { s ->
                    com.daftari.app.quran.QuranDb.SURA_AYAH_COUNTS.getOrNull(s - 1) ?: 0
                }
                if (t == null) { note = "الموضع المحفوظ مش صالح للفتح"; reload() }
                else {
                    note = if (t.clamped) "الآية اتقصّت لآخر السورة (" + t.lastAyah + ")" else ""
                    openSura(t.sura, t.ayah)
                }
            }.let { card.addView(it) }
        }

        val p = Q.section(c, col, "الاختصارات المثبّتة", "أنت اللي تحددها", "★")
        B4.button(c, "ثبّت اختصار", false) {
            Q.ask(c, "اختصار", listOf("الاسم" to "", "المسار (معرّف الشاشة)" to "")) { v ->
                val route = Qa580Nav.pinRoute(v.getOrElse(1) { "" })
                if (v.isNotEmpty() && v[0].isNotBlank() && route != null) {
                    Qa580.pin(c, v[0], route); note = "اتثبّت: " + v[0]; reload()
                } else if (v.isNotEmpty() && v[0].isNotBlank()) {
                    note = "المسار فاضي — الاختصار ماتثبتش"
                    reload()
                }
            }
        }.let { p.addView(it) }
        if (pins.isEmpty()) Q.emptyState(c, p, "مفيش اختصارات مثبّتة", "ثبّت اللي بتستخدمه كل يوم — الصف بيعرضه فوق")
        for (o in pins) {
            val card = B4.card(c, p, false)
            val head = B4.hrow(c)
            head.addView(B4.text(c, o.optString("label", ""), 13f, B4.ink(c), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            head.addView(B4.pill(c, o.optString("route", ""), false, true))
            card.addView(head)
            val row = B4.hrow(c)
            row.addView(B4.button(c, "افتح", true) {
                val f = com.daftari.app.ui.doors.Routes.open(o.optString("route", ""))
                if (f == null) { note = "المسار مش معروف: " + o.optString("route", ""); reload() } else openFragment(f, "pin")
            })
            row.addView(B4.button(c, "شيل", false) { Qa580.unpin(c, o.optString("id", "")); note = "اتشال"; reload() })
            card.addView(row)
        }

        val t = Q.section(c, col, "الحد", "بصراحة", "⚑")
        Q.note(c, t, "الصفوف دي بتعرض اللي أنت حددته — مفيش ترتيب آلي ولا «مقترحات» بتتغيّر لوحدها.")
        Q.note(c, t, "«افتح الموضع» بيفتح قارئ السورة على نفس الآية. الموضع اللي برّه حدود السورة ما بيفتحش — بيقول إنه مش صالح.")
        B4.footer(c, col, "تابع من حيث توقفت · اختصاراتك")
    }

    /** فتح قارئ السورة على آية محددة — نفس المسار اللي بيستخدمه التطبيق (R.id.container). */
    private fun openSura(sura: Int, ayah: Int) {
        openFragment(com.daftari.app.quran.SuraReaderFragment.new(sura, ayah), "sura" + sura)
    }

    private fun openFragment(f: Fragment, tag: String) {
        try {
            parentFragmentManager.beginTransaction()
                .replace(com.daftari.app.R.id.container, f)
                .addToBackStack(tag)
                .commitAllowingStateLoss()
        } catch (e: Throwable) {
            com.daftari.app.CrashGuard.log(e)
            note = "مش قادر أفتح الشاشة"
            reload()
        }
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "الأحدث والمثبّت", "تابع من حيث توقفت واختصاراتك")
        col = c0; reload(); return sv
    }
}
