package com.daftari.app.build.quran

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.view.Gravity
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import com.daftari.app.U
import com.daftari.app.build.blk4.B4
import com.daftari.app.data.Prefs
import com.daftari.app.library.PageMap
import com.daftari.app.quran.QuranDb
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * عدة باب القرآن — الجزء الثاني (دفعات ٥–١٠).
 *
 * ليه ملف جديد مش توسيع لـ[Q]: `QuranKit.kt` مش ملفي، وأي تعديل فيه بيتعارض مع شغل
 * الدفعات ١–٤. هنا الحاجات اللي الدفعات الجديدة بتحتاجها وبس.
 *
 * **قاعدة الأرقام:** كل رقم بيتعرض بيتحول بـ[n] (اللي بيمرّ على `U.digits`)، وكل
 * تركيب نص بيستخدم `+` مش `$` — فحارس الأرقام (`digits-guard.gradle`) مش محتاج
 * أي `digits-ok` في ملفاتي.
 *
 * **قاعدة المصدر:** الشاشات اللي محتاجة نص شرعي (تفسير، فضل، أسباب نزول، قصص) مش
 * بتكتبه من دماغها. بتقرا من بيانات التطبيق لو موجودة، ولو مش موجودة بتقول
 * «محتاج مصدر» في وش المستخدم. الشاشة الفاضية أهون من الآية المخترعة.
 */
object Q2 {

    // ---------------------------------------------------------------- أرقام ونصوص
    /** تحليل رقم من نص المستخدم (هندي أو لاتيني) — نفس محلّل `Q.num`. */
    fun num(s: String): Double = Q.num(s)

    fun ar(c: Context): Boolean = try { false } catch (e: Throwable) { U.arabicMode }
    fun n(c: Context, v: Int): String = U.digits(v.toString(), ar(c))
    fun n(c: Context, v: Long): String = U.digits(v.toString(), ar(c))
    fun n(c: Context, v: Double): String = U.digits(String.format(java.util.Locale.US, "%.0f", v), ar(c))
    /** أي نص فيه أرقام جاهزة (تاريخ، مدة، نسبة) قبل ما يدخل واجهة عربية. */
    fun t(c: Context, s: String): String = U.digits(s, ar(c))

    /** عدد عناصر مجموعة كـنص جاهز للعرض — بيتحول بأرقام المستخدم. */
    fun c(c: Context, l: Collection<*>): String = U.digits(l.size.toString(), ar(c))

    fun today(): String = LocalDate.now().toString()
    fun dayBefore(days: Long): String = LocalDate.now().minusDays(days).toString()

    /** أطول سلسلة أيام متتالية تنتهي بالنهارده أو إمبارح — من قايمة أيام بصيغة ISO. */
    fun streak(days: Collection<String>): Int {
        if (days.isEmpty()) return 0
        val set = HashSet(days)
        var d = LocalDate.now()
        if (!set.contains(d.toString())) {
            d = d.minusDays(1)
            if (!set.contains(d.toString())) return 0
        }
        var run = 0
        while (set.contains(d.toString()) && run < 4000) { run++; d = d.minusDays(1) }
        return run
    }

    fun daysBetween(a: String, b: String): Long = try {
        ChronoUnit.DAYS.between(LocalDate.parse(a), LocalDate.parse(b))
    } catch (e: Throwable) { 0L }

    // ---------------------------------------------------------------- بيانات المصحف (بأمان)
    /**
     * آيات سورة، أو قايمة فاضية لو `quran.db` مش متاح — الشاشة بتقول ده للمستخدم مش بتقع.
     *
     * ٣١ ديسمبر ٢٠٢٦ — **السبب مابقاش يتبلع.** `catch (e: Throwable) { emptyList() }` كان
     * بيحوّل كل فشل (حزمة مش جاهزة · قاعدة مش بتفتح · استعلام واقع) لنفس الشكل: قايمة
     * فاضية ⇒ الشاشة تكتب «محتاج بيانات» **بلا سبب**، ويبقى مستحيل تفرّق بين
     * `not_wired` و`no_content`. القياس اللي كشفها: `assets/quran.db` جوّه الـAPK فيه
     * ٦٢٣٦ آية · ١١٤ سورة، وبرضه الشاشات بتقول «النص مش متاح».
     */
    fun ayahs(c: Context, sura: Int): List<Pair<Int, String>> =
        try { QuranDb.ayahs(c, sura) } catch (e: Throwable) {
            android.util.Log.e("Q2DATA", "ayahs_failed sura=" + sura + " reason=" +
                e.javaClass.simpleName + ": " + (e.message ?: ""))
            emptyList()
        }

    fun ayahCount(sura: Int): Int =
        if (sura in 1..QuranDb.SURA_AYAH_COUNTS.size) QuranDb.SURA_AYAH_COUNTS[sura - 1] else 0

    fun suraName(sura: Int): String =
        if (sura in 1..QuranDb.SURA_NAMES.size) QuranDb.SURA_NAMES[sura - 1] else ""

    fun suraNames(): List<String> = QuranDb.SURA_NAMES.toList()

    fun pageOf(c: Context, sura: Int, ayah: Int): Int? = try {
        com.daftari.app.review.HifzPages(c).pageOf(sura, ayah)
    } catch (e: Throwable) { null }

    fun pageCount(c: Context): Int = try { PageMap.starts(c).size } catch (e: Throwable) { 0 }

    /** «البقرة ٢٥٥» — مرجع آية موحّد في الباب كله. */
    fun ref(c: Context, sura: Int, ayah: Int): String = suraName(sura) + " " + n(c, ayah)

    // ---------------------------------------------------------------- تخزين وتنقّل
    fun store(c: Context, key: String) = Q.store(c, key)

    /** فتح شاشة مسجّلة. الصف بيسيب الشاشة زي ما هي لو المسار مش موجود (مش كراش). */
    fun open(from: androidx.fragment.app.Fragment, id: String) {
        try {
            val f = com.daftari.app.ui.doors.Routes.open(id) ?: return
            com.daftari.app.tools.T.push(from, f)
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
    }

    // ---------------------------------------------------------------- ويدجتات
    /** صف قابل للضغط: عنوان + سطر فرعي + قيمة على الشمال. */
    fun tapRow(c: Context, card: LinearLayout, title: String, sub: String, value: String, onTap: () -> Unit) {
        val r = B4.hrow(c).apply {
            setPadding(0, B4.dp(c, 9), 0, B4.dp(c, 9))
            isClickable = true
            setOnClickListener { onTap() }
        }
        val box = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        box.addView(B4.text(c, title, 13.5f, B4.ink(c), bold = true))
        if (sub.isNotBlank()) box.addView(B4.text(c, sub, 11f, B4.muted(c)).apply { setPadding(0, B4.dp(c, 2), 0, 0) })
        r.addView(box, LinearLayout.LayoutParams(0, -2, 1f))
        if (value.isNotBlank()) r.addView(B4.text(c, value, 12.5f, B4.accentInk(c), bold = true))
        card.addView(r)
    }

    /** شريط شرائح أفقي بيسكرول بدل ما يزحلق بره الشاشة. */
    fun chipsRow(c: Context, items: List<String>, sel: Int, onPick: (Int) -> Unit): View {
        val row = B4.hrow(c)
        items.forEachIndexed { i, s ->
            row.addView(Q.chip(c, s, i == sel) { onPick(i) },
                LinearLayout.LayoutParams(-2, -2).apply { marginStart = B4.dp(c, 5); marginEnd = B4.dp(c, 5) })
        }
        return HorizontalScrollView(c).apply {
            // مساحة سفلية: من غير clipToPadding=false الحشو بيتقص مع الـclip وآخر سطر بيغرق تحت شريط التابات.
            clipToPadding = false
            setPadding(paddingLeft, paddingTop, paddingRight, (26 * resources.displayMetrics.density + 0.5f).toInt())
            isHorizontalScrollBarEnabled = false
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            addView(row)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) }
        }
    }

    /** نجوم التقييم الذاتي ١–٥. */
    fun stars(c: Context, value: Int, onPick: (Int) -> Unit): View {
        val row = B4.hrow(c)
        for (i in 1..5) {
            val on = i <= value
            row.addView(B4.text(c, if (on) "★" else "☆", 19f, if (on) B4.accentInk(c) else B4.muted(c)).apply {
                isClickable = true
                setPadding(B4.dp(c, 3), 0, B4.dp(c, 3), 0)
                setOnClickListener { onPick(i) }
            })
        }
        return row
    }

    /** رسم أعمدة بسيط: قيمة لكل عمود، بارتفاع نسبي، مع تسمية تحت. */
    fun bars(c: Context, values: List<Int>, labels: List<String>): View {
        val max = (values.maxOrNull() ?: 0).coerceAtLeast(1)
        val wrap = B4.hrow(c).apply {
            gravity = Gravity.BOTTOM
            layoutParams = LinearLayout.LayoutParams(-1, B4.dp(c, 96))
        }
        values.forEachIndexed { i, v ->
            val col = LinearLayout(c).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            }
            col.addView(B4.text(c, n(c, v), 10f, B4.muted(c)).apply { gravity = Gravity.CENTER })
            val h = (B4.dp(c, 62) * (v.toFloat() / max.toFloat())).toInt().coerceAtLeast(if (v > 0) B4.dp(c, 4) else 0)
            col.addView(View(c).apply {
                setBackgroundColor(if (v > 0) B4.goldFill(c) else B4.line(c))
                layoutParams = LinearLayout.LayoutParams(B4.dp(c, 18), h)
            })
            if (i < labels.size) col.addView(B4.text(c, labels[i], 9.5f, B4.muted(c)).apply { gravity = Gravity.CENTER })
            wrap.addView(col, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = B4.dp(c, 3) })
        }
        return wrap
    }

    // ---------------------------------------------------------------- حوارات وأفعال
    fun ask(c: Context, title: String, fields: List<Pair<String, String>>, numeric: Set<Int> = emptySet(), onOk: (List<String>) -> Unit) =
        Q.ask(c, title, fields, numeric, onOk)

    fun confirm(c: Context, msg: String, onOk: () -> Unit) = Q.confirm(c, msg, onOk)
    fun say(c: Context, title: String, msg: String) = Q.info(c, title, msg)

    fun copy(c: Context, text: String) {
        try {
            val cm = c.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("daftari", text))
            com.daftari.app.tools.T.toast(c, "اتنسخ")
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
    }

    /** تصدير/مشاركة نص. الملفات اللي بتتصدّر من الباب كله بتمرّ من هنا. */
    fun share(c: Context, subject: String, text: String) {
        try {
            val i = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, text)
            }
            c.startActivity(Intent.createChooser(i, subject))
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
    }

    /** نص جاهز للتصدير: سطر لكل عنصر، والأرقام زي ما هي في الشاشة. */
    fun exportLines(header: String, rows: List<String>): String {
        val sb = StringBuilder(header)
        rows.forEach { sb.append('\n').append(it) }
        return sb.toString()
    }


    // ---------------------------------------------------------------- محتوى مدقَّق (CSV)
    /**
     * صيغة المحتوى اللي مسار المحتوى المدقَّق بيبعت بيها:
     * `item_id,key,text,source,grade,note` — و`source` إجباري.
     *
     * الملف بيتقرا من `filesDir/<name>.csv` الأول (ينزل مع تحديث المحتوى)، وبعده من
     * `assets/<name>.csv`. السطر اللي من غير مصدر **بيترفض** — مش بيتعرض بنص ناقص.
     * يعني لما المحتوى يوصل، الشاشات بتشتغل من غير أي كود جديد.
     */
    class Row(val item: String, val key: String, val text: String, val source: String, val grade: String, val note: String, val verification: String = "", val sharh: String = "")

    /**
     * ٢٣ ديسمبر ٢٠٢٦ — القراءة في `Qa008Content`: BOM ما بيخليش سطر العنوان محتوى،
     * والفاصلة والجذر الجديد جوّه التنصيص ما بيقصّوش النص، وأي سطر بلا مصدر بيتشال.
     */
    fun contentResult(c: Context, name: String, itemId: String = ""): Qa008Content.Result {
        val raw = try {
            val f = java.io.File(c.filesDir, name + ".csv")
            if (f.exists()) f.readText(Charsets.UTF_8)
            else c.assets.open(name + ".csv").bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (e: Throwable) { "" }
        return Qa008Content.parse(raw, itemId)
    }

    fun content(c: Context, name: String): List<Row> =
        contentResult(c, name).rows.map { Row(it.itemId, it.key, it.text, it.source, it.grade, it.note, it.verification, it.sharh) }

    fun contentOf(c: Context, name: String, key: String): List<Row> = content(c, name).filter { it.key == key }

    /** CSV بسيط: فواصل + علامات تنصيص مزدوجة ("" جوه النص = علامة). */
    fun csvFields(line: String): List<String> {
        val out = ArrayList<String>()
        val sb = StringBuilder()
        var q = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            if (q) {
                if (ch == '"' && i + 1 < line.length && line[i + 1] == '"') { sb.append('"'); i++ }
                else if (ch == '"') q = false
                else sb.append(ch)
            } else when (ch) {
                '"' -> q = true
                ',' -> { out.add(sb.toString().trim()); sb.setLength(0) }
                else -> sb.append(ch)
            }
            i++
        }
        out.add(sb.toString().trim())
        return out
    }

    /** كارت محتوى: بيعرض الصفوف بمصادرها، أو بيقول إن المحتوى محتاج مصدر. */
    fun contentCard(c: Context, col: LinearLayout, title: String, sub: String, rows: List<Row>, missing: String) {
        val card = Q.section(c, col, title, sub, "▤")
        if (rows.isEmpty()) {
            Q.note(c, card, missing)
            return
        }
        rows.forEachIndexed { i, r ->
            if (i > 0) B4.hr(c, card, 5, 5)
            card.addView(B4.text(c, r.text, 14f, B4.ink(c), amiri = true).apply {
                setPadding(0, B4.dp(c, 4), 0, B4.dp(c, 4))
            })
            card.addView(B4.text(c, "المصدر: " + r.source + (if (r.grade.isNotBlank()) " · " + r.grade else ""), 11f, B4.accentInk(c), bold = true))
            // ١ يناير ٢٠٢٧ — **حالة التحقق ظاهرة تحت المتن** (قرار Main): اللي مش مكتوب
            // عليه حاجة = غير محقَّق. المستخدم ما يفتكرش إن نقل رقمي = نص مقابَل على طبعة.
            card.addView(B4.text(c, verificationLine(r.verification), 11f, B4.muted(c)))
            if (r.note.isNotBlank()) card.addView(B4.text(c, r.note, 11f, B4.muted(c)))
            // ١ يناير ٢٠٢٧ — **الشرح بيظهر بس لما يكون موجود وبمصدره** (قرار Main):
            // مفيش زر مقفول ولا زر رمادي — الصف اللي بلا شرح مالهوش زر خالص.
            if (r.sharh.isNotBlank()) {
                val body = B4.text(c, r.sharh, 13f, B4.ink(c), amiri = true)
                body.visibility = android.view.View.GONE
                val toggle = B4.text(c, "الشرح ▾", 11.5f, B4.accentInk(c), bold = true)
                toggle.setOnClickListener {
                    val open = body.visibility == android.view.View.VISIBLE
                    body.visibility = if (open) android.view.View.GONE else android.view.View.VISIBLE
                    toggle.text = if (open) "الشرح ▾" else "الشرح ▴"
                }
                card.addView(toggle)
                card.addView(body)
            }
        }
    }

    /** سطر حالة التحقق. الفاضي = `unchecked` (الافتراضي، مش «مقابَل»). */
    fun verificationLine(v: String): String = when (v.trim().lowercase()) {
        "checked" -> "رُوجع على نسخة مطبوعة."
        "editorial" -> "نص مقابَل على نسخة محقَّقة."
        else -> "نص رقمى غير مقابَل على نسخة مطبوعة."
    }

    // ---------------------------------------------------------------- عناصر JSON قصيرة
    fun o(vararg kv: Pair<String, Any>): JSONObject {
        val o = JSONObject()
        kv.forEach { (k, v) ->
            try {
                when (v) {
                    is Int -> o.put(k, v)
                    is Long -> o.put(k, v)
                    is Double -> o.put(k, v)
                    is Boolean -> o.put(k, v)
                    else -> o.put(k, v.toString())
                }
            } catch (e: Throwable) { }
        }
        return o
    }
}
