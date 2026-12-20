package com.daftari.app.fatawa

import com.daftari.app.ui.design.Kb
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import com.daftari.app.CrashGuard
import com.daftari.app.R
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.quran.QuranDb
import com.daftari.app.tools.T
import com.daftari.app.tools.ToolScreen
import com.daftari.app.ui.design.Ui

/**
 * قسم الفتاوى.
 *
 * المصدر: تطبيقان للمطوّر com.mfk4apps (فتاوى ابن باز / فتاوى المرأة) فكّكناهما وأخذنا نصوصهما كما هي،
 * بقرار المستخدم إن التطبيقين «دول كويسين». النص بينعرض حرفيًا بدون أي تعديل أو اختصار أو إعادة صياغة،
 * ومفيش أي رابط أو تعليق بيتحشر جوه نص الفتوى — كل التوثيق في دايرة «!».
 * الصفوف اللي بلا مفتي وبلا مرجع (137 صف) مستبعدة من الملف أصلًا بقرار المستخدم.
 * أي آية داخل فتوى بتترسم بخط المصحف بعد التحقق إنها موجودة فعلًا في نص القرآن المخزّن (quran.db)،
 * مش بالتخمين.
 */
data class Fatwa(
    val id: String, val g: String, val sec: String, val q: String,
    val a: String, val mufti: String, val src: String, val ref: String
) {
    /** عنوان مقروء للسطر في القائمة: أول جملة قصيرة من الجواب. */
    fun preview(n: Int = 190): String {
        val t = a.replace('\u2028', ' ').trim()
        if (t.length <= n) return t
        val cut = t.substring(0, n)
        val sp = cut.lastIndexOf(' ')
        val body = if (sp > n / 2) cut.substring(0, sp) else cut
        return body.trimEnd().trimEnd('،', '.', '؛', ':') + "…"
    }
    fun sourceLine(): String {
        val parts = mutableListOf<String>()
        // ١٩ ديسمبر ٢٠٢٦ — الاسم المعروض للمفتي بيتفلتر: تصنيف زي «فتاوى المرأة»
        // مش اسم عالم، والفاضي بيتكتب «من فتاوى أهل العلم» بدل ما يفضل سطر فاضي.
        val who = FatawaAuthors.display(mufti)
        if (who.isNotBlank()) parts.add(who)
        if (src.isNotBlank()) parts.add(src)
        if (ref.isNotBlank()) parts.add(ref)
        if (parts.isEmpty()) return "بدون مفتي أو مرجع مذكور في المصدر"
        // المرجع ناقص في المصدر: بنقولها صريح بدل ما نخترع جزء وصفحة
        if (ref.isBlank()) parts.add("بدون جزء وصفحة")
        return parts.joinToString(" — ")
    }
}

/** حدّ عرض نتائج البحث في الفتاوى — مكانه الوحيد هنا، والشرط والنص بيقروا منه. */
/**
 * الاسم اللي بيتعرض كمفتي. المصدر فيه قيم **مش أسماء علما**:
 * - «فتاوى المرأة» تصنيف (بيتحط في `g`)، مش مؤلف — ما تتعرضش كاسم أبدًا.
 * - «اللجنة الدائمة» **هيئة** مش شخص — تتعرض باسمها الكامل بلا لقب «الشيخ».
 * - الفاضي: «من فتاوى أهل العلم» (نص نهائي، مفيش اسم عالم بيتحط بدله).
 * النص الأصلي في `mufti` ما بيتغيّرش — ده عرض بس، والمصدر بيفضل في مكانه.
 */
object FatawaAuthors {
    const val UNKNOWN = "من فتاوى أهل العلم"
    private val CATEGORIES = setOf("فتاوى المرأة", "فتاوى المراة", "المرأة", "النساء")
    fun display(mufti: String): String {
        val m = mufti.trim()
        if (m.isEmpty() || m in CATEGORIES) return UNKNOWN
        if (m.startsWith("اللجنة")) return "اللجنة الدائمة للبحوث العلمية والإفتاء"
        return m
    }
}

private const val SEARCH_LIMIT = 40

object FatawaRepo {
    private var cache: List<Fatwa>? = null

    /** تحميل مرة واحدة لكل تشغيل: ملف مسطّح مفصول بحروف تحكّم أسرع بكتير من JSON. */
    fun all(ctx: Context): List<Fatwa> {
        cache?.let { return it }
        val out = ArrayList<Fatwa>(1900)
        try {
            val sb = StringBuilder(1_600_000)
            ctx.assets.open("fatawa/fatawa.dat").bufferedReader(Charsets.UTF_8).use { r ->
                val buf = CharArray(1 shl 15)
                while (true) {
                    val n = r.read(buf)
                    if (n <= 0) break
                    sb.append(buf, 0, n)
                }
            }
            val raw = sb.toString()
            var i = 0
            while (i < raw.length) {
                val j = raw.indexOf('\u0001', i)
                if (j < 0) break
                val rec = raw.substring(i, j)
                if (rec.isNotEmpty()) {
                    val p = rec.split('\u0002')
                    if (p.size >= 8) out.add(Fatwa(p[0], p[1], p[2], p[3], p[4], p[5], p[6], p[7]))
                }
                i = j + 1
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
        cache = out
        return out
    }

    fun groups(ctx: Context): List<Pair<String, Int>> {
        val names = mapOf("baz" to "فتاوى ابن باز", "women" to "فتاوى المرأة")
        val counts = LinkedHashMap<String, Int>()
        for (f in all(ctx)) counts[f.g] = (counts[f.g] ?: 0) + 1
        return counts.entries.sortedByDescending { it.value }
            .map { (names[it.key] ?: it.key) to it.value }
    }

    fun sections(ctx: Context, g: String): List<Pair<String, Int>> {
        val counts = LinkedHashMap<String, Int>()
        for (f in all(ctx)) if (f.g == g) counts[f.sec] = (counts[f.sec] ?: 0) + 1
        return counts.entries.sortedByDescending { it.value }.map { it.key to it.value }
    }

    fun inSection(ctx: Context, g: String, sec: String): List<Fatwa> =
        all(ctx).filter { it.g == g && it.sec == sec }

    fun search(ctx: Context, q: String): List<Fatwa> {
        val n = q.trim()
        if (n.length < 2) return emptyList()
        return all(ctx).filter { com.daftari.app.library.SearchText.matchesAny(n, it.a, it.q, it.mufti) }
    }

    fun byIndex(ctx: Context, i: Int): Fatwa? = all(ctx).getOrNull(i)

    fun indexOf(ctx: Context, f: Fatwa): Int = all(ctx).indexOfFirst { it === f || (it.id == f.id && it.a === f.a) }

    // ---- تحقق الآيات ----
    private var corpus: String? = null

    private fun flat(s: String): String = QuranDb.normalize(s).replace(" ", "").replace("ـ", "")

    private fun corpus(ctx: Context): String {
        corpus?.let { return it }
        val sb = StringBuilder(1_000_000)
        try {
            val cur = QuranDb.get(ctx).rawQuery("SELECT text FROM ayahs", null)
            while (cur.moveToNext()) { sb.append(flat(cur.getString(0))).append('\n') }
            cur.close()
        } catch (e: Throwable) { CrashGuard.log(e) }
        val s = sb.toString()
        corpus = s
        return s
    }

    /** هل المقطع ده نص قرآني فعلًا؟ بنقارنه بالقرآن المخزّن بعد تجريد الضبط والمسافات. */
    fun isQuran(ctx: Context, seg: String): Boolean {
        val n = flat(seg)
        if (n.length < 12) return false
        return try { corpus(ctx).contains(n) } catch (e: Throwable) { false }
    }

    /**
     * تقسيم نص الفتوى لمقاطع: (هل هي آية؟, النص). الآيات بس اللي بينفع تترسم بخط المصحف،
     * وبنعتمد على التحقق من نص القرآن مش على علامات الترقيم.
     */
    /** علامات الاقتباس في نصوص المصدر: «…» أو {…} أو ﴿…﴾ */
    private val QUOTE by lazy { Regex("«([^»]{5,})»|\\{([^{}]{5,})\\}|﴿([^﴾]{5,})﴾") }

    fun pieces(ctx: Context, para: String): List<Pair<Boolean, String>> {
        val out = ArrayList<Pair<Boolean, String>>()
        var last = 0
        for (m in QUOTE.findAll(para)) {
            if (m.range.first > last) out.add(false to para.substring(last, m.range.first))
            val inner = m.groupValues.drop(1).firstOrNull { it.isNotEmpty() } ?: ""
            val quran = isQuran(ctx, inner)
            out.add(quran to (if (quran) "﴿" + inner + "﴾" else m.value))
            last = m.range.last + 1
        }
        if (last < para.length) out.add(false to para.substring(last))
        return out.filter { it.second.isNotBlank() }
    }
}

/** دايرة «!» صغيرة: كل التوثيق بتاع المحتوى جواها، ومفيش أي حاجة مكتوبة جوه نص الفتوى نفسه. */
fun infoDot(ctx: Context, onClick: () -> Unit): TextView = TextView(ctx).apply {
    text = "!"
    contentDescription = "مصدر الفتوى والتوثيق"
    textSize = 13f
    gravity = Gravity.CENTER
    setTextColor(ctx.resources.getColor(R.color.masjid_deep, null))
    val d = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setStroke(T.dp(ctx, 1), ctx.resources.getColor(R.color.masjid_mid, null))
        setColor(Color.TRANSPARENT)
    }
    val s = T.dp(ctx, 26)
    background = d
    layoutParams = LinearLayout.LayoutParams(s, s)
    setOnClickListener { try { onClick() } catch (e: Throwable) { CrashGuard.log(e) } }
}

fun fatawaDocs(ctx: Context) {
    val box = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(T.dp(ctx, 18), T.dp(ctx, 8), T.dp(ctx, 18), T.dp(ctx, 8))
    }
    val text = """
        المصدر: جُمعت نصوص الفتاوى من مصادرها المنشورة، ومنها تطبيقات جامعة لنصوص الفتاوى. وجهة الفتوى مكتوبة تحت كل فتوى كما في المصدر.

        النص المعروض هو نص المصدر حرفيًا: بلا تعديل، بلا اختصار، بلا إعادة صياغة، وبلا أي رابط أو تعليق محشور داخل الفتوى.

        سطر المصدر تحت كل فتوى يذكر المفتي والمرجع كما هما في المصدر. والصفوف التي كان فيها المفتي والمرجع ناقصين (137 صفًا) مستبعدة من التطبيق بقرار المستخدم، والصفوف التي فيها مفتي بلا جزء وصفحة تُعرض بعبارة «بدون جزء وصفحة» بدل ما نخترع مرجع.

        الآيات داخل الفتاوى تُرسم بخط المصحف بعد التحقق من مطابقتها لنص القرآن المخزّن في التطبيق. وأي مقطع غير متحقق منه يبقى بخط النص العادي.

    """.trimIndent()
    box.addView(Ui.body(ctx, text, 13f))
    com.daftari.app.ui.design.Dlg.build(ctx)
        .setTitle("توثيق الفتاوى")
        .setView(android.widget.ScrollView(ctx).apply {
            // مساحة سفلية: من غير clipToPadding=false الحشو بيتقص مع الـclip وآخر سطر بيغرق تحت شريط التابات.
            clipToPadding = false
            setPadding(paddingLeft, paddingTop, paddingRight, (26 * resources.displayMetrics.density + 0.5f).toInt()); addView(box) })
        .setPositiveButton("تمام", null)
        .show()
}

// ---------------------------------------------------------------- الشاشة الرئيسية

class FatawaScreen : ToolScreen() {
    override val screenTitle = "الفتاوى"
    private var group = "baz"
    private var query = ""
    private var holder: LinearLayout? = null

    override fun render(ctx: Context, col: LinearLayout) {
        this.col = col
        val prefs = Prefs(ctx)
        val ar = prefs.arabicDigits

        // سطر التعريف + دايرة التوثيق (العنوان فوقه من إطار الشاشة، مش مكرر)
        val head = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(Ui.muted(ctx, "نصوص فتاوى منقولة حرفيًا من المصدر، بمفتيها ومرجعها."), LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(infoDot(ctx) { fatawaDocs(ctx) })
        col.addView(head)

        // تبويب المجموعتين
        val chips = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(0, T.dp(ctx, 8), 0, T.dp(ctx, 4))
        }
        for ((name, count) in FatawaRepo.groups(ctx)) {
            val key = if (name.contains("ابن باز")) "baz" else "women"
            chips.addView(chip(ctx, name + " (" + U.digits("$count", ar) + ")", key == group) {
                group = key; query = ""; draw()
            }, LinearLayout.LayoutParams(-2, -2).apply { setMargins(0, 0, T.dp(ctx, 8), 0) })
        }
        col.addView(chips)

        // البحث
        val search = EditText(ctx).apply {
            hint = "ابحث في نص الفتاوى"
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
            setOnEditorActionListener { v, _, _ -> Kb.hide(v); true }
            textSize = 14f
            setSingleLine(true)
            setTextColor(ctx.resources.getColor(R.color.ink, null))
            setHintTextColor(ctx.resources.getColor(R.color.muted, null))
            setPadding(T.dp(ctx, 12), T.dp(ctx, 10), T.dp(ctx, 12), T.dp(ctx, 10))
            background = GradientDrawable().apply {
                cornerRadius = T.dp(ctx, 12).toFloat()
                setColor(Color.WHITE)
                setStroke(T.dp(ctx, 1), ctx.resources.getColor(R.color.line, null))
            }
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    query = s?.toString() ?: ""
                    fill()
                }
            })
        }
        col.addView(search, LinearLayout.LayoutParams(-1, -2).apply { topMargin = T.dp(ctx, 8) })

        val h = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        holder = h
        col.addView(h)
        fill()
    }

    private fun chip(ctx: Context, label: String, on: Boolean, f: () -> Unit): TextView = TextView(ctx).apply {
        text = label
        textSize = 13f
        setPadding(T.dp(ctx, 14), T.dp(ctx, 8), T.dp(ctx, 14), T.dp(ctx, 8))
        setTextColor(ctx.resources.getColor(if (on) R.color.masjid_on else R.color.ink, null))
        background = GradientDrawable().apply {
            cornerRadius = T.dp(ctx, 20).toFloat()
            setColor(ctx.resources.getColor(if (on) R.color.masjid_deep else R.color.paper, null))
            setStroke(T.dp(ctx, 1), ctx.resources.getColor(R.color.line, null))
        }
        setOnClickListener { try { f() } catch (e: Throwable) { CrashGuard.log(e) } }
    }

    private fun fill() {
        val ctx = context ?: return
        val h = holder ?: return
        h.removeAllViews()
        val ar = Prefs(ctx).arabicDigits
        try {
            if (query.trim().length >= 2) {
                val res = FatawaRepo.search(ctx, query)
                h.addView(Ui.muted(ctx, if (res.isEmpty()) "لا نتيجة مطابقة." else "النتايج: " + U.digits("${res.size}", ar)))
                for (f in res.take(SEARCH_LIMIT)) h.addView(row(ctx, f))
                if (res.size > SEARCH_LIMIT) h.addView(Ui.muted(ctx, "يظهر أول " + U.digits("$SEARCH_LIMIT", ar) + " نتيجة. ضيّق البحث."))
            } else {
                h.addView(Ui.muted(ctx, "اختار باب:"))
                for ((sec, count) in FatawaRepo.sections(ctx, group)) {
                    h.addView(sectionRow(ctx, sec, count, ar))
                }
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    private fun sectionRow(ctx: Context, sec: String, count: Int, ar: Boolean): View =
        LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            gravity = Gravity.CENTER_VERTICAL
            background = ctx.resources.getDrawable(R.drawable.bg_card, null)
            elevation = T.dp(ctx, 2).toFloat()
            setPadding(T.dp(ctx, 14), T.dp(ctx, 12), T.dp(ctx, 14), T.dp(ctx, 12))
            setOnClickListener {
                try { T.push(this@FatawaScreen, FatawaListFragment.make(group, sec)) } catch (e: Throwable) { CrashGuard.log(e) }
            }
            addView(TextView(ctx).apply {
                text = sec; textSize = 15f
                setTextColor(ctx.resources.getColor(R.color.ink, null))
                try { typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL) } catch (e: Throwable) {}
            }, LinearLayout.LayoutParams(0, -2, 1f))
            addView(TextView(ctx).apply {
                text = U.digits("$count", ar) + " فتوى"
                textSize = 12f
                setTextColor(ctx.resources.getColor(R.color.muted, null))
            })
        }

    private fun row(ctx: Context, f: Fatwa): View = Ui.card(ctx).apply {
        setOnClickListener {
            try { T.push(this@FatawaScreen, FatawaReaderFragment.make(FatawaRepo.indexOf(ctx, f))) } catch (e: Throwable) { CrashGuard.log(e) }
        }
        addView(Ui.body(ctx, f.preview(), 13f))
        addView(Ui.source(ctx, f.sourceLine()))
    }
}

// ---------------------------------------------------------------- قائمة فتاوى الباب

class FatawaListFragment : ToolScreen() {
    override val screenTitle: String
        get() = arguments?.getString("sec") ?: "الفتاوى"

    companion object {
        fun make(g: String, sec: String) = FatawaListFragment().apply {
            arguments = android.os.Bundle().apply { putString("g", g); putString("sec", sec) }
        }
    }

    override fun render(ctx: Context, col: LinearLayout) {
        this.col = col
        val g = arguments?.getString("g") ?: "baz"
        val sec = arguments?.getString("sec") ?: ""
        val ar = Prefs(ctx).arabicDigits
        val list = FatawaRepo.inSection(ctx, g, sec)
        val head = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(Ui.muted(ctx, U.digits("${list.size}", ar) + " فتوى في هذا الباب. اضغط على أي واحدة لقراءتها كاملة."), LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(infoDot(ctx) { fatawaDocs(ctx) })
        col.addView(head)
        for (f in list) {
            val i = FatawaRepo.indexOf(ctx, f)
            col.addView(Ui.card(ctx).apply {
                setOnClickListener {
                    try { T.push(this@FatawaListFragment, FatawaReaderFragment.make(i)) } catch (e: Throwable) { CrashGuard.log(e) }
                }
                addView(Ui.body(ctx, f.preview(), 13f))
                addView(Ui.source(ctx, f.sourceLine()))
            })
        }
    }
}

// ---------------------------------------------------------------- قارئ الفتوى

class FatawaReaderFragment : ToolScreen() {
    override val screenTitle = "الفتوى"

    companion object {
        fun make(index: Int) = FatawaReaderFragment().apply {
            arguments = android.os.Bundle().apply { putInt("i", index) }
        }
    }

    override fun render(ctx: Context, col: LinearLayout) {
        this.col = col
        val i = arguments?.getInt("i") ?: 0
        val f = FatawaRepo.byIndex(ctx, i)
        if (f == null) { col.addView(Ui.muted(ctx, "الفتوى غير موجودة.")); return }
        val ar = Prefs(ctx).arabicDigits

        val head = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(Ui.muted(ctx, f.sec.ifBlank { "فتوى" }), LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(infoDot(ctx) { fatawaDocs(ctx) })
        col.addView(head)

        // نص الفتوى: كل فقرة لوحدها، والآيات المتأكد منها بخط المصحف
        val body = Ui.card(ctx)
        for (para in f.a.split('\u2028')) {
            val p = para.trim()
            if (p.isEmpty()) continue
            for ((isQuran, seg) in FatawaRepo.pieces(ctx, p)) {
                if (isQuran) body.addView(Ui.quran(ctx, seg, 19f).apply {
                    setPadding(0, T.dp(ctx, 6), 0, T.dp(ctx, 6))
                })
                else body.addView(Ui.body(ctx, seg, 15f).apply {
                    setLineSpacing(0f, 1.5f)
                    setPadding(0, T.dp(ctx, 4), 0, T.dp(ctx, 4))
                    // محاذاة يمين عادية: مفيش شد سطور ولا مسافات كلمات واسعة
                    if (android.os.Build.VERSION.SDK_INT >= 26) justificationMode = android.text.Layout.JUSTIFICATION_MODE_NONE
                    setHorizontallyScrolling(false)
                    breakStrategy = android.text.Layout.BREAK_STRATEGY_SIMPLE
                })
            }
        }
        col.addView(body)

        // بطاقة التوثيق
        val src = Ui.card(ctx, true)
        src.addView(Ui.body(ctx, "المصدر", 13f))
        src.addView(Ui.source(ctx, f.sourceLine()))
        if (f.mufti.isNotBlank() && (f.src.isBlank() || f.ref.isBlank())) {
            src.addView(Ui.muted(ctx, "المرجع في المصدر ناقص جزء أو صفحة، فبنكتب «بدون جزء وصفحة» وما بنخترعش مرجعًا."))
        }
        src.addView(Ui.muted(ctx, "رقم الفتوى في قاعدة البيانات المنقول منها: " + U.digits(f.id, ar)))
        col.addView(src)

        col.addView(Ui.muted(ctx, "النص منقول حرفيًا من المصدر بلا تعديل. راجع المطبوع عند الحاجة."))
    }
}
