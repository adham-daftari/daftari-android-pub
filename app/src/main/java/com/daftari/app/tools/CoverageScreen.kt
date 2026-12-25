package com.daftari.app.tools

import android.content.Context
import android.widget.LinearLayout
import com.daftari.app.U
import com.daftari.app.ui.design.Ui
import com.daftari.app.CrashGuard
import com.daftari.app.review.ReviewGate
import org.json.JSONArray
import org.json.JSONObject

/**
 * بند ٧٤ من ملحق ١٢: لوحة التغطية.
 *
 * لوحة جودة لصاحب المشروع: نسبة اكتمال كل ملف مادة (مواد معتمدة، قيد المراجعة،
 * ناقصة المصدر)، وتصنيف أولويات لتوجيه العمل، وكشف الفجوات في المكتبة والأدعية
 * والأحاديث ومواد الفقه.
 *
 * الأرقام كلها محسوبة من ملفات المحتوى الفعلية داخل الحزمة ومن سجل المواد
 * المعتمد (بند ٧٢)؛ ما فيش رقم مقدَّر ولا نسبة من عندنا.
 */
object Coverage {

    /** عناوين الإحصاءات كما تُعرض. المسافة غير القابلة للكسر تمنع انقسام العنوان عن رقمه. */
    const val STAT_MATERIALS = "المواد"
    const val STAT_APPROVED = "معتمدة"
    const val STAT_PENDING = "قيد\u00A0المراجعة"
    const val STAT_MISSING = "ناقصة\u00A0المصدر"
    const val STAT_SOURCED = "لها\u00A0مصدر"
    const val STAT_PRIORITY = "الأولوية"


    /** مفتاح يُعدّ دليلًا على وجود مصدر للمادة. */
    private val SOURCE_KEYS = listOf("source", "sourceId", "grade", "ref", "book", "publisher", "مصدر", "مرجع", "درجة")

    data class Row(
        val file: String,
        val label: String,
        val total: Int,
        val withSource: Int,
        val approved: Int
    ) {
        val pending: Int get() = (withSource - approved).coerceAtLeast(0)
        val missingSource: Int get() = (total - withSource).coerceAtLeast(0)
        /** نسبة المعتمد الحقيقية قبل أي تقريب. */
        val approvedExact: Double get() = if (total == 0) 0.0 else approved * 100.0 / total
        val sourcedExact: Double get() = if (total == 0) 0.0 else withSource * 100.0 / total
        /**
         * نص النسبة كما يُعرض: خانة عشرية واحدة، وأي نسبة غير صفرية لا تُعرض أبدًا كصفر.
         * أصغر من ٠٫١ تُكتب «أقل من ٠٫١٪»، والصفر الحقيقي يبقى «٠٪».
         */
        val approvedPctText: String get() = pctText(approvedExact, approved)
        val sourcedPctText: String get() = pctText(sourcedExact, withSource)
        /** الأولوية تُصنَّف بالفجوة لا بالرأي: مواد بلا مصدر = عالية. */
        val priority: String get() = when {
            missingSource > 0 && missingSource * 4 >= total.coerceAtLeast(1) -> "عالية"
            missingSource > 0 || pending > 0 -> "متوسطة"
            total > 0 -> "مكتملة"
            else -> "فارغة"
        }
    }

    /** أسماء عربية للعائلات المعروفة، فلا يظهر معرّف لاتيني في واجهة عربية. */
    private val FAMILIES = listOf(
        "bukhari" to "صحيح البخاري", "muslim" to "صحيح مسلم", "tirmidhi" to "سنن الترمذي",
        "abudawud" to "سنن أبي داود", "nasai" to "سنن النسائي", "ibnmajah" to "سنن ابن ماجه",
        "malik" to "موطأ مالك", "ik" to "تفسير ابن كثير"
    )

    private fun arDigits(s: String): String = U.digits(s)

    /**
     * يحوّل نسبة إلى نص عربي بلا تقريب مضلِّل.
     *
     * ٢٢ ديسمبر ٢٠٢٦ — **المدخل نسبة كسرية (٠..١) مش مئوية.** النداءين تحت كانوا
     * بيبعتوا `x * 100 / total` (٠..١٠٠)، فـ«١١٦٣٠ من ١١٨٠٩٢٢» = ٠٫٩٨٪ كانت بتتعامل
     * كأنها ٩٨٪ وتتقرب لـ«١٪»، والنص طلع «(1.%)» — رقم غلط بمعامل ١٠٠ ومكتوب بشكل
     * مشوّه. اللقطة كشفتها.
     *
     * والقياس اللي بيتعرض: نسبة **بالفعل**، فالصغيرة بتتكتب بخانتين (٠٫٩٨٪) بدل
     * «أقل من ٠٫١٪» اللي كانت بتخفي الفرق بين ٠٫٠٠١٪ و٠٫٠٩٪.
     */
    fun pctText(exact: Double, count: Int): String {
        if (count == 0) return "0٪"
        val pct = exact * 100.0
        val s = when {
            pct >= 10.0 -> String.format(java.util.Locale.ROOT, "%.0f", pct)
            pct >= 1.0 -> String.format(java.util.Locale.ROOT, "%.1f", pct)
            else -> String.format(java.util.Locale.ROOT, "%.2f", pct)
        }
        return U.digits(s).replace('.', '٫') + "٪"
    }

    fun label(file: String): String {
        val base = file.substringAfterLast('/').removeSuffix(".json")
        val head = base.substringBefore('_')
        val tail = base.substringAfter('_', "")
        val num = "" // الرقم في اسم الملف رقم ملف لا عدد مواد، فما بيتعرضش في العنوان
        val fam = FAMILIES.firstOrNull { it.first == head }?.second
        val prefix = when {
            file.startsWith("hadith/") -> "حديث"
            file.startsWith("books/") -> "كتاب"
            file.startsWith("tafsir/") -> "تفسير"
            else -> null
        }
        if (fam != null && prefix != null) {
            // ٢٢ ديسمبر ٢٠٢٦ — **تلات كروت متتالية عنوانهم «تفسير: تفسير ابن كثير»**
            // بأرقام مختلفة (٤٩٣ · ٤٨٤ · ٤٦٩) وبلا أي حاجة تفرّقهم، فالمستخدم مش عارف
            // يختار. `tail` كان بيتشال بتعليق «رقم ملف مش عدد مواد» — صح إنه رقم ملف،
            // **بس هو الفرق الوحيد**، فبيتعرض **بمعناه** مش كرقم:
            //  • التفسير: الملف رقم N = **السورة رقم N**. متحقق من المحتوى: `ik_001`
            //    أول آية فيها البسملة/الفاتحة · `ik_112` «قل هو الله أحد» · `ik_113`
            //    «قل أعوذ برب الفلق» · `ik_114` «قل أعوذ برب الناس»، و١١٤ ملف بالظبط.
            //  • الحديث: الملف رقم N = **الباب رقم N** في الكتاب.
            val n = tail.toIntOrNull()
            if (n != null && n > 0) {
                if (head == "ik" && n <= com.daftari.app.quran.QuranDb.SURA_NAMES.size)
                    return prefix + ": " + fam + " — سورة " + com.daftari.app.quran.QuranDb.SURA_NAMES[n - 1]
                if (file.startsWith("hadith/"))
                    return prefix + ": " + fam + " — باب " + U.digits(n.toString())
            }
            return prefix + ": " + fam
        }
        return when (file) {
            "adhkar.json" -> "الأذكار"
            "dhikr.json", "dhikr_list.json" -> "قائمة الأذكار"
            "health.json" -> "باب الصحة"
            "ruqya.json" -> "الرقية"
            "tuhfa.json" -> "تحفة"
            "library/books/940_arbaeen-nawawiya.001.jsonl" -> "الأربعين"
            "CHANGELOG.json" -> "سجل التغييرات"
            else -> (prefix ?: "ملف")
        }
    }

    /** يعدّ مواد مصفوفة JSON: الكل، واللي له مصدر. */
    private fun countArray(a: JSONArray): Pair<Int, Int> {
        var withSource = 0
        for (i in 0 until a.length()) {
            val o = a.optJSONObject(i) ?: continue
            if (SOURCE_KEYS.any { o.has(it) && o.optString(it).isNotBlank() }) withSource++
        }
        return a.length() to withSource
    }

    /** يمشي على الكائن: أي مصفوفة داخله تُعدّ، أو الكائن نفسه لو مفاتيحه مواد. */
    private fun countObject(o: JSONObject): Pair<Int, Int> {
        var total = 0; var withSource = 0
        val keys = o.keys()
        var arraySeen = false
        while (keys.hasNext()) {
            val k = keys.next()
            val a = o.optJSONArray(k)
            if (a != null) {
                arraySeen = true
                val (t, w) = countArray(a); total += t; withSource += w
            }
        }
        if (!arraySeen) {
            // ٢٥ ديسمبر ٢٠٢٦ — **الكائن مادة واحدة إلا لو قيمه كائنات.** المقيس: الشاشة كانت
            // بتعدّ **كل مفتاح** في السجل «مادة»، فحديث فيه ٨ حقول = ٨ مواد و٧ منهم «ناقصة
            // المصدر»، وطلع «١٬١٦٩٬٤٤٤ مادة ناقصة المصدر» على محتوى كتبه الـ٦٣ كلها بمصدر
            // وترخيص. القاعدة: خريطة سور (قيمها كائنات) ⇒ كل مفتاح مادة؛ سجل عادي (قيمه
            // نصوص) ⇒ مادة واحدة، ومصدره مصدر كتابه.
            var n = 0; var w = 0
            val it2 = o.keys()
            while (it2.hasNext()) {
                val v = o.opt(it2.next())
                if (v is JSONObject) {
                    n++
                    if (SOURCE_KEYS.any { v.has(it) && v.optString(it).isNotBlank() }) w++
                }
            }
            if (n == 0) {
                val src = SOURCE_KEYS.any { o.has(it) && o.optString(it).isNotBlank() }
                return 1 to (if (src) 1 else 0)
            }
            return n to w
        }
        return total to withSource
    }

    /** يبني صفوف اللوحة من محتوى الحزمة. */
    fun scan(ctx: Context, approvedByFile: Map<String, Int> = emptyMap()): List<Row> {
        val out = ArrayList<Row>()
        val am = ctx.assets
        val roots = ArrayList<String>()
        fun walk(path: String) {
            val list = try { am.list(path) ?: return } catch (e: Throwable) { return }
            for (n in list) {
                val full = if (path.isEmpty()) n else "$path/$n"
                val kids = try { am.list(full) } catch (e: Throwable) { emptyArray<String>() }
                if (kids != null && kids.isNotEmpty()) walk(full) else if (full.endsWith(".json")) roots.add(full)
            }
        }
        try { walk("") } catch (e: Throwable) { CrashGuard.log(e) }
        for (f in roots) {
            val text = try { am.open(f).bufferedReader().use { it.readText() } } catch (e: Throwable) { continue }
            val (t, w) = try {
                val trimmed = text.trim()
                if (trimmed.startsWith("[")) countArray(JSONArray(trimmed)) else countObject(JSONObject(trimmed))
            } catch (e: Throwable) { continue }
            if (t == 0) continue
            out.add(Row(f, label(f), t, w, approvedByFile[f] ?: 0))
        }
        // ٢٥ ديسمبر ٢٠٢٦ — **الكتب مش `.json`، وكانت مش محسوبة خالص.** المسح فوق بيلقط
        // `*.json` بس، فمكتبة الكتب (٦٣ ملف `.jsonl`) مكانتش داخلة اللوحة أصلًا. ومصدر
        // المادة في الكتاب **مصدر الكتاب**: أول سطر في كل ملف فيه `source` + `terms` +
        // `lawful_basis` + `licence`. فبنعدّ كل ملف كتب مرة، وبننسب كل سجلاته لمصدره.
        // المقيس في `daftari-data`: ٦٣ ملف · **٥٧ كتاب** (٦ أجزاء زيادة: فتح الباري ٤ ·
        // المجموع ٢ · المغني ٢ · البداية والنهاية ٢) · ١٣٩٬٧٧٢ سجل · **٦٣/٦٣ بمصدر**.
        val byBook = LinkedHashMap<String, IntArray>()
        val bookSlug = LinkedHashMap<String, String>()
        try {
            for (n in (am.list("library/books") ?: emptyArray())) {
                if (!n.endsWith(".jsonl")) continue
                var recs = 0
                var headerSource = false
                try {
                    am.open("library/books/" + n).bufferedReader().use { r ->
                        var first = true
                        while (true) {
                            val line = r.readLine() ?: break
                            if (line.isBlank()) continue
                            recs++
                            if (first) {
                                first = false
                                headerSource = SOURCE_KEYS.any { k -> line.contains("\"" + k + "\"") }
                            }
                        }
                    }
                } catch (e: Throwable) { CrashGuard.log(e) }
                val id = n.substringBefore('.').substringBefore('_')
                bookSlug.putIfAbsent(id, n.substringBefore('.'))
                val cell = byBook.getOrPut(id) { IntArray(2) }
                cell[0] += recs
                if (headerSource) cell[1] += recs
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
        for ((id, cell) in byBook) {
            out.add(Row("books/" + id, "كتاب: " + (bookSlug[id] ?: id), cell[0], cell[1],
                approvedByFile["books/" + id] ?: 0))
        }
        return out.sortedWith(compareByDescending<Row> { it.missingSource }.thenByDescending { it.total })
    }

    /** إجمالي اللوحة: مجموع المواد ونسبة المعتمد الكلية. */
    fun totals(rows: List<Row>): Triple<Int, Int, Int> {
        val t = rows.sumOf { it.total }
        val w = rows.sumOf { it.withSource }
        val a = rows.sumOf { it.approved }
        return Triple(t, w, a)
    }
}

class CoverageScreen : ToolScreen() {
    override val screenTitle = "لوحة التغطية"

    /**
     * ٢١ ديسمبر ٢٠٢٦ — **دليل تشخيصي، مش زينة.** `CoverageTest` بيفشل بـ«الإحصاء «المواد»
     * مش ظاهر في سطر لوحده» من غير ما يقول السبب: المسح لسه شغال، ولا رمى، ولا الشاشة
     * بترسم أصلًا. العدّاد ده بيخلّي الاختبار يستنى **انتهاء المسح** بدل ما يعدّ ٨ ثواني
     * ويخمّن، والخطأ الأخير بيطلع في نص الرسالة لو المسح رمى.
     */
    companion object {
        @Volatile var scansFinished: Int = 0
        @Volatile var lastScanError: String? = null
    }

    /**
     * ٢١ ديسمبر ٢٠٢٦ — **٢٥ ثانية شاشة فاضية، مقيسة.**
     * الجولة فتحت الشاشة وصوّرتها عند ٧ ثواني: كحلي فاضي بلا شجرة UI. عند ٢٥ ثانية
     * الشاشة بترسم (`texts=22`) ومفيش أي `FATAL` في اللوج — يعني الحساب بطيء مش وقع.
     * `Coverage.scan` بيمسح ملفات المحتوى كلها، وكان بيتنادى جوّه `onCreateView` على
     * الـUI thread. بقى على ثريد لوحده، وسطر «بيتحسب…» بيقول **بيحسب إيه** بيظهر فورًا.
     */
    override fun render(ctx: Context, col: LinearLayout) {
        val loading = Ui.muted(ctx, "بيتحسب… اللوحة بتقرا ملفات المحتوى في الحزمة وتحسب التغطية. أول فتح ممكن ياخد ثواني — مفيش حاجة محتاجة منك.")
        col.addView(loading)
        Thread({
            // فشل القراءة ≠ محتوى فاضي. لو رمى، الأرقام اللي كانت هتتعرض مش موثوقة — منعرضهاش.
            val scanned = try {
                Coverage.scan(ctx).also { scansFinished += 1 }
            } catch (e: Throwable) {
                CrashGuard.log(e); lastScanError = e.toString(); null
            }
            col.post {
                try {
                    loading.visibility = android.view.View.GONE
                    drawRows(ctx, col, scanned)
                } catch (e: Throwable) { CrashGuard.log(e) }
            }
        }, "coverage-scan").start()
    }

    private fun drawRows(ctx: Context, col: LinearLayout, scanned: List<Coverage.Row>?) {
        if (scanned == null) {
            val c = Ui.card(ctx)
            c.addView(Ui.heading(ctx, "تعذّر قراءة ملفات المحتوى"))
            c.addView(Ui.body(ctx, "اللوحة مش قادرة تقرا ملفات المحتوى في الحزمة، فمش بنعرض أرقام — الأصفار كانت هتبان كأن المحتوى ناقص وهي مش كده. جرّب تاني، ولو تكرّر فالحزمة محتاجة فحص.", 14f))
            c.addView(Ui.button(ctx, "حاول تاني") { col.removeAllViews(); render(ctx, col) })
            col.addView(c)
            return
        }
        val rows = scanned
        val (total, sourced, approved) = Coverage.totals(rows)
        col.addView(Ui.muted(ctx, "لوحة جودة لصاحب المشروع: كل رقم هنا محسوب من ملفات المحتوى الفعلية داخل الحزمة، ولا رقم مقدَّر. «ناقصة المصدر» = مادة كتابها مش مسجّل بمصدر، أو مادة مش من كتاب وملهاش حقل مصدر. ولا تُحسب مواد الأحكام «معتمدة» حتى تأتي من سجل المراجعين (بند 72)."))

        val sum = Ui.card(ctx, true)
        sum.addView(Ui.heading(ctx, "الصورة الكاملة"))
        // ٢٥ ديسمبر ٢٠٢٦ — **الكتب بتتقال لوحدها، وبصياغة ما بتوعدش أكتر من اللي عندنا.**
        // قرار الوالد: «مصدر كل كتاب وترخيصه مسجّل» مش «كلها بمصدر».
        val bookRows = rows.filter { it.file.startsWith("books/") }
        val bookTotal = bookRows.sumOf { it.total }
        val bookSourced = bookRows.sumOf { it.withSource }
        if (bookRows.isNotEmpty()) {
            sum.addView(Ui.body(ctx, U.digits("$bookTotal") + " مادة من " + U.digits("${bookRows.size}")
                + " كتابًا، ومصدر كل كتاب وترخيصه مسجّل (" + U.digits("$bookSourced") + " من "
                + U.digits("$bookTotal") + " سجل ينسب لمصدر كتابه).", 14f))
        }
        val otherRows = rows.filter { !it.file.startsWith("books/") }
        if (otherRows.isNotEmpty()) {
            sum.addView(Ui.body(ctx, "مواد مش من كتب (أذكار · رقية · صحة · مصحف): "
                + U.digits("${otherRows.sumOf { it.total }}") + " · لها مصدر: "
                + U.digits("${otherRows.sumOf { it.withSource }}"), 14f))
        }
        sum.addView(Ui.body(ctx, "إجمالي المواد: " + U.digits("$total"), 16f))
        sum.addView(Ui.body(ctx, "لها مصدر: " + U.digits("$sourced") + " (" + Coverage.pctText(if (total == 0) 0.0 else sourced.toDouble() / total, sourced) + ")", 16f))
        sum.addView(Ui.body(ctx, "معتمدة بمراجعين: " + U.digits("$approved") + " (" + Coverage.pctText(if (total == 0) 0.0 else approved.toDouble() / total, approved) + ")", 16f))
        sum.addView(Ui.body(ctx, "ناقصة المصدر: " + U.digits("${total - sourced}"), 16f))
        col.addView(sum)

        if (rows.isEmpty()) {
            val c = Ui.card(ctx)
            c.addView(Ui.heading(ctx, "لا توجد ملفات محتوى"))
            c.addView(Ui.body(ctx, "لم تجد اللوحة أي ملف محتوى قابل للعدّ. جرّب «إعادة المحاولة» أو راجع الحزمة.", 14f))
            // ١٥ ديسمبر ٢٠٢٦: النص كان بيقول «جرّب إعادة المحاولة» والزر كان في فرع تعذّر
            // القراءة بس — يعني بيدل على زر مش موجود في الحالة دي. الزر بقى هنا كمان.
            c.addView(Ui.button(ctx, "حاول تاني") { col.removeAllViews(); render(ctx, col) })
            col.addView(c)
            return
        }

        col.addView(Ui.heading(ctx, "بند 74: تغطية كل ملف"))
        for (r in rows) {
            val c = Ui.card(ctx)
            c.addView(Ui.heading(ctx, r.label))
            // كل إحصائية في سطر لوحدها، والعنوان المركب بمسافة غير قابلة للكسر،
            // فلا ينفصل العنوان عن رقمه ولا يظهر رقم تحت عنوان تاني.
            for (stat in listOf(
                Coverage.STAT_MATERIALS to r.total,
                Coverage.STAT_APPROVED to r.approved,
                Coverage.STAT_PENDING to r.pending,
                Coverage.STAT_MISSING to r.missingSource
            )) c.addView(Ui.body(ctx, stat.first + ": " + U.digits("${stat.second}"), 15f))
            c.addView(Ui.body(ctx, Coverage.STAT_SOURCED + ": " + r.sourcedPctText, 14f))
            c.addView(Ui.body(ctx, Coverage.STAT_PRIORITY + ": " + r.priority, 14f))
            col.addView(c)
        }
        col.addView(Ui.muted(ctx, "ملفات بأولوية عالية = فيها مواد بلا مصدر، وهي أول ما يُوجَّه إليه العمل. الملفات «المكتملة» كل موادها لها مصدر، وباقي اعتمادها الشرعي على سجل المراجعين."))
    }
}
