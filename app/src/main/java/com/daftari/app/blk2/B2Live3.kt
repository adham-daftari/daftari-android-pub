package com.daftari.app.blk2

import com.daftari.app.ui.design.ScopedPalette

import android.content.Context
import android.content.Intent
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** ٥٨ · ٤٢ · ٤٧ · ٤٦ · ٥٧ · ٥٩ · ٦٠ — تغطية محسوبة، حديث من مخزن، وحالات حقيقية. */

/** مصدر التغطية: الأرقام بتيجي من المحتوى، مش من الشاشة. */
interface CoverageSource {
    fun pages(): Int
    fun hadith(): Int
    fun adhkar(): Int
}
object NoCoverage : CoverageSource { override fun pages() = 0; override fun hadith() = 0; override fun adhkar() = 0 }

/** ٥٨ — التغطية: صفر أرقام مكتوبة. اللي مش محسوب بيتكتب «مش محسوب».
 *  ٢٩ ديسمبر ٢٠٢٦ — مطابقة للتصميم المعتمد: شريط ٣ كروت فوق · كل صف سطرين بفاصل ·
 *  شارات «بند ٢/بند ٢/بند ٣» في هيدر الأقسام · شريط التقدم اتشال (التصميم مافيهوش). */
class S58Live : Fragment() {
    private var src: CoverageSource = NoCoverage
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: android.os.Bundle?): View {
        val ctx = requireContext()
        val sc = B2.screen(ctx, "التغطية", "المحتوى المراجع")
        val col = sc.col
        val pages = src.pages(); val had = src.hadith(); val adh = src.adhkar()
        val measured = pages > 0 || had > 0 || adh > 0
        fun px(v: Int) = (v * ctx.resources.displayMetrics.density).toInt()

        // ---- شريط الإحصاءات: ٣ خانات على عرض كامل (التصميم 1032×132px).
        val strip = B2.card(ctx, 0, 12, 14)
        val sr = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutDirection = android.view.View.LAYOUT_DIRECTION_RTL
        }
        fun statCell(value: String, label: String, big: Boolean) {
            val cell = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                layoutDirection = android.view.View.LAYOUT_DIRECTION_RTL
            }
            cell.addView(B2.t(ctx, value, if (big) 20f else 12.5f, B2.INK, bold = true, center = true))
            cell.addView(B2.t(ctx, label, 10.5f, B2.MUTED, center = true).apply { setPadding(0, px(2), 0, 0) })
            sr.addView(cell, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        fun statDivider() {
            sr.addView(android.view.View(ctx).apply { setBackgroundColor(0x1A000000) },
                LinearLayout.LayoutParams(px(1), px(44)).apply { gravity = Gravity.CENTER_VERTICAL })
        }
        // «حساب» مالوش مصدر بيانات عندنا، فبيتكتب «مش محسوب» زي باقي الشاشة — مش رقم مخترع.
        statCell("مش محسوب", "حساب", false)
        statDivider()
        statCell("604", "صفحة مصحف", true)
        statDivider()
        statCell("3", "أقسام محتوى", true)
        strip.addView(sr, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        col.addView(strip)

        // ---- صف بكارت: عنوان + سطر تحته، وبين كل صفين فاصل.
        fun cardRow(card: LinearLayout, title: String, sub: String, first: Boolean) {
            if (!first) card.addView(android.view.View(ctx).apply { setBackgroundColor(0x1A000000) },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, px(1)))
            val c2 = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL; layoutDirection = android.view.View.LAYOUT_DIRECTION_RTL
                setPadding(0, px(8), 0, px(8))
            }
            c2.addView(B2.t(ctx, title, 13f, B2.INK, bold = true))
            c2.addView(B2.t(ctx, sub, 10.5f, B2.MUTED).apply { setPadding(0, px(2), 0, 0) })
            card.addView(c2)
        }

        // ٢٩ ديسمبر ٢٠٢٦ — **شارة القسم بتتحسب من عدد بنوده الفعلي، مش رقم مكتوب من التصميم.**
        // قاعدة المستخدم: الشكل من التصميم، والعدد من المحتوى. أي بند يتضاف أو يتشال، الشارة تتبعه.
        fun sectionWith(title: String, rows: List<Pair<String, String>>) {
            col.addView(B2.section(ctx, title, "بند " + com.daftari.app.U.digits(rows.size.toString()), onDark = true))
            val card = B2.card(ctx, 12, 10, 14)
            rows.forEachIndexed { i, r -> cardRow(card, r.first, r.second, i == 0) }
            col.addView(card)
        }

        sectionWith("التغطية الإجمالية", listOf(
            (if (measured) "محسوبة من المحتوى المحمّل" else "مش محسوبة من المحتوى المحمّل") to
                "ولو مفيش مصدر بيانات بتقول مش محسوبة",
            "ومفيش رقم بيتعرض من غير حساب" to "اللي مش محسوب يتكتب «مش محسوب»"
        ))

        sectionWith("القرآن", listOf(
            "صفحات المصحف" to (if (pages > 0) "${com.daftari.app.U.digits(pages.toString())} من " + com.daftari.app.U.digits("604") + " صفحة" else "من " + com.daftari.app.U.digits("604") + " صفحة · مش محسوب"),
            "ونسبة التغطية" to (if (pages > 0) Ar.ratio(pages, 604) else "بالمية من المحتوى · مش محسوب")
        ))

        sectionWith("الحديث والأذكار", listOf(
            "الأحاديث" to (if (had > 0) com.daftari.app.U.digits(had.toString()) + " حديث" else "لا مصدر لحد ما يتربط"),
            "والأذكار" to (if (adh > 0) com.daftari.app.U.digits(adh.toString()) + " ذكر" else "نفس الحكاية: «مش محسوب» بدل رقم"),
            "ونسبة التغطية لكل باب" to (if (measured) "محسوبة من المحتوى المحمّل على الجهاز" else "من المحتوى المحقّل على الجهاز · مش محسوب")
        ))

        col.addView(B2.note(ctx, if (measured)
            "الأرقام محسوبة من المحتوى المحمّل على الجهاز. أي بند بلا مصدر بيتكتب «مش محسوب» بدل ما ياخد رقم."
        else
            "الشاشة دي مش بتدّعي تغطية. لحد ما يتربط مصدر المحتوى، كل بند بيقول «مش محسوب» — مفيش رقم ولا علامة «مكتمل» بتتعرض من غير حساب."))
        return sc.root
    }
}

/** الحديث: المحتوى في مخزن، مش في الشاشة. */
/**
 * ٢٢ ديسمبر ٢٠٢٦ — `kind` = نوع المتن لما ميبقاش حديثًا نبويًا (`مقطوع` مثلًا).
 * سببه: النسائي ٣٩٣٨ **قول تابعي مش قول النبي ﷺ**، وعرضه في نفس القائمة بلا تمييز
 * بيخلي القارئ يفهمه غلط. قرار صاحب المشروع: «ده كلام ديني مش تنسيق.»
 * المصدر: `daftari-data/hadith/nasai_36.json` · الحقل `kinds` · المفتاح `"3938"`.
 */
data class Hadith(val book: String, val chapter: String, val number: Int, val text: String, val narrator: String, val takhreej: String, val kind: String = "")
interface HadithSource {
    fun get(book: String, index: Int): Hadith?
    /** (مفتاح الحزمة، العنوان العربي) — الشاشة بتبني منها التابات، مش من أسماء مكتوبة في الكود. */
    fun books(): List<Pair<String, String>>
    /** إجمالي أحاديث الكتاب — الرقم اللي بيتكتب «س من ص» لازم يتحسب، مش يتكتب. */
    fun total(book: String): Int
}
object NoHadith : HadithSource {
    override fun get(book: String, index: Int): Hadith? = null
    override fun books(): List<Pair<String, String>> = emptyList()
    override fun total(book: String): Int = 0
}

/**
 * **مصدر الحديث من `assets/hadith`** — ٣٨٤ ملف باب + `index.json` فيه لكل كتاب عنوانه العربي
 * وأبوابه وأعدادها. قبل كده `S42Live` كان واخد `NoHadith`، يعني الشاشة بتقول «مفيش أحاديث محمّلة»
 * والتطبيق شايل ٣٨٤ ملف.
 *
 * **واللي مش في الحزمة مبيتخترعش:** الحزمة مفيهاش حقل راوٍ منفصل، فالحقل بيفضل فاضي والشاشة
 * مش بتعرض سطره. وأسماء الأبواب في الحزمة **إنجليزية**، فالشاشة بتعرض «باب N» بالرقم المحسوب
 * بدل ما تحط إنجليزي في واجهة عربية.
 */
class FileHadith(private val ctx: Context) : HadithSource {
    /**
     * ٢١ ديسمبر ٢٠٢٦ — `get()` كان بيفتح ملف الباب ويقراه من أوله **لكل حديث**. في قارئ متصل
     * (٥٢٧٢ حديث في أبو داود) ده يعني قراءة نفس الملف عشرات المرات. الكاش بيحتفظ بآخر ٣ أبواب
     * بس — الذاكرة محدودة، والقراءة المتتالية جوّه الباب نفسه هي الحالة الغالبة.
     */
    private val fileCache = object : LinkedHashMap<String, JSONObject>(4, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, JSONObject>?): Boolean = size > 3
    }

    private val idx: JSONObject? by lazy {
        try { JSONObject(ctx.assets.open("hadith/index.json").bufferedReader(Charsets.UTF_8).use { it.readText() }) }
        catch (e: Throwable) { CrashGuard.log(e); null }
    }
    override fun books(): List<Pair<String, String>> {
        val o = idx ?: return emptyList()
        val out = ArrayList<Pair<String, String>>()
        val it = o.keys()
        while (it.hasNext()) {
            val k = it.next()
            val label = o.optJSONObject(k)?.optString("label").orEmpty()
            out.add(k to label.ifBlank { k })
        }
        return out
    }
    // **جسم بلوك مش تعبيري:** `return` جوه `= try { … }` مش مسموح في كوتلن.
    //
    // ٢٢ ديسمبر ٢٠٢٦ — **العدّاد بيعدّ اللي محمّل، مش اللي مكتوب في الفهرس.**
    // قرار صاحب المشروع: «ممنوع يعرض رقم أكبر من اللي موجود فعلًا… الرقم اللي المستخدم
    // بيشوفه لازم يكون حقيقة الشاشة، مش حقيقة الملف.»
    // والحقيقة المقيسة على الحزمة: النسائي الفهرس بيقول ٥٧٦٠ والـ`items` فيها ٥٨١٤
    // (لأن `nasai_36.json` الفهرس بيقول ٢٧ والملف فيه ٨١) — فالعدّاد القديم كان بيوري
    // رقم أصغر من الموجود. بيعدّ من `items.length()` في كل ملف باب، وبيطبع الاتنين
    // عشان الجولة تقيس الفرق.
    private val totals = HashMap<String, Int>()
    override fun total(book: String): Int = totals.getOrPut(book) {
        try {
            val secs = idx?.optJSONObject(book)?.optJSONArray("sections") ?: return@getOrPut 0
            var n = 0
            var idxSum = 0
            // ٢٢ ديسمبر ٢٠٢٦ — **ملف واحد ممكن يخدم أكتر من قسم، فما يتعدّش مرتين.**
            // المقيس: `nasai_36.json` بيخدم القسم ٣٦ (٨١ حديثًا) والقسم ٣٧ (٢٧) — عدّ
            // الملف مرتين بيطلع ٥٨١٤ بدل ٥٧٦٠. العدّ بيتحسب لكل ملف مرة واحدة.
            val seen = HashSet<String>()
            for (i in 0 until secs.length()) {
                val s = secs.getJSONObject(i)
                idxSum += s.optInt("count")
                val f = s.optString("file")
                if (f.isBlank() || !seen.add(f)) continue
                n += try {
                    val arr = JSONObject(ctx.assets.open(f).bufferedReader(Charsets.UTF_8).use { it.readText() })
                    arr.optJSONArray("items")?.length() ?: 0
                } catch (e: Throwable) { CrashGuard.log(e); 0 }
            }
            android.util.Log.i("DAFTARI", "DAFTARI_HADITH_TOTAL book=" + book +
                " index_sum=" + idxSum + " counted=" + n + " diff=" + (n - idxSum))
            n
        } catch (e: Throwable) { CrashGuard.log(e); 0 }
    }
    // **جسم بلوك:** الدالة فيها خمس `return` داخلية.
    override fun get(book: String, index: Int): Hadith? {
        return try {
            val b = idx?.optJSONObject(book) ?: return null
            val secs = b.optJSONArray("sections") ?: return null
            var sec: JSONObject? = null
            for (i in 0 until secs.length()) {
                val s = secs.getJSONObject(i)
                if (index in s.optInt("first")..s.optInt("last")) { sec = s; break }
            }
            if (sec == null && secs.length() > 0) sec = secs.optJSONObject(0)
            val s = sec ?: return null
            val fname = s.optString("file")
            val arr = fileCache.getOrPut(fname) {
                JSONObject(ctx.assets.open(fname).bufferedReader(Charsets.UTF_8).use { it.readText() })
            }
            val items = arr.optJSONArray("items") ?: return null
            var pick: JSONArray? = null
            for (i in 0 until items.length()) {
                val a = items.optJSONArray(i) ?: continue
                if (a.optInt(0) == index) { pick = a; break }
            }
            if (pick == null) pick = items.optJSONArray(0)
            val p = pick ?: return null
            val num = p.optInt(0)
            val grades = arr.optJSONObject("grades")?.optJSONArray(num.toString())
            // ٢٢ ديسمبر ٢٠٢٦ — **السطر ده كان بيبني التخريج بنفسه، فقواعد الوالد ما وصلتوش.**
            // بقى بيمر على `HadithStore.gradeLine` عشان مصدر واحد للحكم في التطبيق:
            // الصحيحان بلا سطر حكم، و«بلا حكم» للـ١٤٩ اللي مالهاش حكم، وجدول الترجمة
            // المقفول، وفاصل « · »، وسطرين فوق ٣ درجات.
            val pairs = ArrayList<Pair<String, String>>()
            if (grades != null) for (i in 0 until grades.length()) {
                val g = grades.optJSONArray(i) ?: continue
                pairs.add(g.optString(0) to g.optString(1))
            }
            val takhreej = com.daftari.app.library.HadithStore.gradeLine(pairs, book)
            Hadith(
                book = b.optString("label").ifBlank { book },
                chapter = "باب " + s.optInt("sec"),
                number = num,
                text = p.optString(1),
                narrator = "",
                takhreej = takhreej,
                // ٢٢ ديسمبر ٢٠٢٦ — نوع المتن من البيانات (`kinds`)، مش مخمّن في الكود.
                kind = arr.optJSONObject("kinds")?.optString(num.toString()).orEmpty()
            )
        } catch (e: Throwable) { CrashGuard.log(e); null }
    }
}

/** ٤٢ — الحديث (من المخزن) */
class S42Live : Fragment() {
    private var src: HadithSource = NoHadith
    private var book = 0
    private var books: List<Pair<String, String>> = emptyList()
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: android.os.Bundle?): View {
        val ctx = requireContext()
        val sc = B2.screen(ctx, "الحديث")
        val col = sc.col
        // التابات من الحزمة نفسها — كانت أربعة أسماء مكتوبة في الكود، واحد منها («الأربعون»)
        // مش موجود في `assets/hadith` أصلًا.
        src = FileHadith(ctx)
        books = src.books()
        if (books.isEmpty()) {
            col.addView(B2.emptyState(ctx, GlyphKind.BOOK, "مفيش أحاديث محمّلة على الجهاز لسه",
                "الأحاديث بتتقرأ من مصدرها، والشاشة بتعرضه من غير ما تغيّره.", null))
            return sc.root
        }
        // ٢١ ديسمبر ٢٠٢٦ — هوك فحص: `--es book abudawud` يفتح الكتاب ده بدل البخاري.
        // ليه: لقطة «أبو داود بنصه ودرجته» كانت بتدوس على تاب في الشريط، والدوسة طلعت
        // لشاشة تانية (اللوج ورّى سطر التاريخ في الرئيسية بدل الحديث). الهوك بيشيل الدوس.
        try {
            val want = requireActivity().intent?.getStringExtra("book")
            if (!want.isNullOrBlank()) {
                val idx = books.indexOfFirst { it.first == want }
                if (idx >= 0) book = idx
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
        if (book !in books.indices) book = 0
        // ٢١ ديسمبر ٢٠٢٦ — `tabbar` بتقسّم العرض بالتساوي، فسبعة أسماء كتب طلّعت بدايات:
        // «سنن أبي» · «سنن» · «سنن ابن» · «صحيح». الشريط بقى بيتسحب أفقيًا وكل اسم بعرضه.
        val tabs = B2.tabbarScroll(ctx, books.map { it.second }, book)
        col.addView(tabs)

        // ٢١ ديسمبر ٢٠٢٦ — **قرار المستخدم: كتاب متصل، مش عارض شرائح.**
        // كان: حديث واحد في الشاشة + «١ من ٥٢٧٢» + فراغ ٦٠٪ تحت الكارت. الكارت بيلتف حول
        // نصه، فالباقي فاضي، والشاشة كانت بتقرا كأنها بطاقة واحدة من ٥٢٧٢.
        // بقى: عمود واحد بيتنزّل — الباب كله ورا بعضه، والنص بيتنزّل زي أي كتاب، والنافذة
        // ٢٤ حديث وبتزيد لما تقرب من الآخر. مؤشر الموضع سطر صغير فوق بيتحدّث مع التحميل.
        val key = books[book].first
        // ٢٢ ديسمبر ٢٠٢٦ — **قرار الوالد: الحكم على مستوى الكتاب، مرة واحدة في أوله.**
        // الصحيحان مالهمش سطر حكم على الحديث، فلازم الشاشة تقول ليه — وإلا المستخدم
        // بيفتكر إن الدرجة ناقصة. سطر هادي مرة واحدة تحت اسم الكتاب، مش مع كل حديث.
        if (key == "bukhari" || key == "muslim") {
            col.addView(B2.t(ctx, "أحاديث هذا الكتاب من الصحيحين — الحكم على مستوى الكتاب",
                10.5f, B2.MUTED).apply {
                setPadding(B2.dp(ctx, 10), B2.dp(ctx, 2), B2.dp(ctx, 10), B2.dp(ctx, 2))
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            })
        }
        val total = src.total(key)
        val pos = B2.t(ctx, "", 10.5f, B2.SUB).apply {
            setPadding(B2.dp(ctx, 6), B2.dp(ctx, 4), B2.dp(ctx, 6), 0)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        col.addView(pos)

        var next = 1               // أرقام الأحاديث في المصدر تبدأ من ١
        var lastChapter = ""
        var done = false
        var drawn = 0

        fun appendWindow() {
            if (done) return
            var added = 0
            while (added < WINDOW && next <= total) {
                val h = src.get(key, next) ?: break
                next++
                added++
                if (h.chapter.isNotBlank() && h.chapter != lastChapter) {
                    lastChapter = h.chapter
                    col.addView(B2.section(ctx, h.chapter, "حديث " + Ar.n(h.number)))
                }
                // ٢٢ ديسمبر ٢٠٢٦ — **شارة النوع قبل المتن.** حديث ٣٩٣٨ (النسائي) قول
                // تابعي «مقطوع»، وعرضه في نفس القائمة بلا تمييز بيخلي القارئ يفهمه
                // كأنه قول النبي ﷺ. الشارة بتتكتب من البيانات، وبتختفي لو `kind` فاضي.
                if (h.kind.isNotBlank()) {
                    col.addView(B2.t(ctx, "\u26A0 " + h.kind + " — " + (if (h.kind == "مقطوع") "قول تابعي، مش حديث نبوي" else "مش حديث نبوي"),
                        11f, B2.SUB).apply {
                        setPadding(B2.dp(ctx, 14), B2.dp(ctx, 2), B2.dp(ctx, 14), B2.dp(ctx, 4))
                        includeFontPadding = true
                    })
                }
                val card = B2.card(ctx, 12, 12, 14)
                card.addView(B2.quran(ctx, h.text, 15f))
                col.addView(card)
                // سطر الدرجة تحت الكارت بسطر مستقل — الكارت بيتقاس على سطر واحد، والتفاف
                // السطر التاني بيحصل وقت الرسم، فالنص كان بيطلع بره خلفيته (مقيس بالبكسل).
                // ٢١ ديسمبر ٢٠٢٦ — **التباين مقيس، مش بالعين.** سطر الدرجة كان بـ`MUTED`
                // (#545B68) على خلفية الصفحة (#0A1224) = **2.73:1** — أقل من 4.5:1 بكتير.
                // بقى `SUB` (#9FB6C2) = **8.84:1**.
                if (h.takhreej.isNotBlank()) col.addView(B2.t(ctx, h.takhreej, 10.5f, B2.SUB).apply {
                    includeFontPadding = true
                    setPadding(B2.dp(ctx, 14), B2.dp(ctx, 6), B2.dp(ctx, 14), B2.dp(ctx, 10))
                    setLineSpacing(0f, 1.45f)
                })
                drawn++
            }
            if (added == 0) done = true
            // ٢٢ ديسمبر ٢٠٢٦ — **العدّاد كان مقلوب على الشاشة: «3924 / 24» بدل «24 / 3924».**
            // السبب bidi: الرقمين منفصلين بـ«/» محايد، وفي سياق عربي بيتقلب ترتيبهم
            // فيُقرا الإجمالي الأول. الحل **عزل LTR** (LRI…PDI) حوالين العدّاد كله،
            // فبيتقري بالترتيب المنطقي «الحديث الحالي / الإجمالي» جوه أي اتجاه.
            pos.text = "\u2066" + Ar.n(next - 1) + " / " + Ar.n(total) + "\u2069"
            // اللوج بيقول النافذة اترسم منها كام — «٥٢٧٢ حديث» على الشريط ومفيش سطر مرسوم
            // كان بيعدّي في سكوت قبل كده.
            android.util.Log.e("HADITH_WINDOW", "book=" + key + " next=" + next + " total=" + total +
                " added=" + added + " drawn=" + drawn)
        }

        appendWindow()
        if (drawn == 0) {
            android.util.Log.e("HADITH_EMPTY", "book=" + key + " total=" + total)
            col.addView(B2.emptyState(ctx, GlyphKind.BOOK, "مفيش أحاديث محمّلة على الجهاز لسه",
                "الأحاديث بتتقرأ من مصدرها، والشاشة بتعرضه من غير ما تغيّره.", null))
            return sc.root
        }
        sc.sv.setOnScrollChangeListener { _, _, y, _, _ ->
            try {
                val child = sc.sv.getChildAt(0) ?: return@setOnScrollChangeListener
                if (y >= child.height - sc.sv.height - B2.dp(ctx, 600)) appendWindow()
            } catch (e: Throwable) { CrashGuard.log(e) }
        }
        return sc.root
    }

    companion object {
        /** نافذة الرسم: ٢٤ حديث في المرة، والتالي بيتحمّل لما تقرب من آخر الشاشة. */
        private const val WINDOW = 24
    }
}

/** ٤٧ — البودكاست (مضاف ومحفوظ) */
class S47Live : Fragment() {
    private fun render(f: Fragment): View {
        val ctx = f.requireContext()
        val sc = B2.screen(ctx, "البودكاست")
        val col = sc.col
        val st = L.store(ctx, "s47_podcasts")
        val all = st.list()
        val addEpisode: () -> Unit = {
            L.ask(ctx, "حلقة", listOf("العنوان" to "", "اللينك" to "")) { v ->
                if (v[0].isNotBlank() && v[1].startsWith("http")) {
                    st.add(JSONObject().put("title", v[0]).put("url", v[1]))
                    (f.view as? ViewGroup)?.let { r -> r.removeAllViews(); r.addView(render(f)) }
                }
            }
        }
        col.addView(B2.section(ctx, "قائمة الاستماع", Ar.count(all.size, "حلقة"), onDark = true))
        if (all.isEmpty()) {
            sc.root.setBackgroundColor(ScopedPalette.NAVY)
            val empty = B2.emptyState(ctx, GlyphKind.SPEAKER, "مفيش بودكاست", "ضيف حلقة بلينك، وهتتفتح في مشغل الجهاز", "إضافة +", onAction = addEpisode)
            (empty.getChildAt(0) as? android.widget.FrameLayout)?.apply {
                (background as? android.graphics.drawable.GradientDrawable)?.setStroke(B2.dp(ctx, 1), ScopedPalette.GOLD)
                getChildAt(0)?.let { glyph ->
                    val layer = android.graphics.Paint().apply {
                        colorFilter = android.graphics.PorterDuffColorFilter(ScopedPalette.GOLD, android.graphics.PorterDuff.Mode.SRC_IN)
                    }
                    glyph.setLayerType(View.LAYER_TYPE_HARDWARE, layer)
                }
            }
            for (index in 1..2) (empty.getChildAt(index) as? android.widget.TextView)?.setTextColor(ScopedPalette.CREAM)
            (empty.getChildAt(3) as? android.widget.TextView)?.apply {
                setTextColor(ScopedPalette.CREAM)
                (background as? android.graphics.drawable.GradientDrawable)?.apply {
                    setColor(ScopedPalette.NAVY); setStroke(B2.dp(ctx, 1), ScopedPalette.GOLD)
                }
            }
            col.addView(empty)
        }
        all.forEach { o ->
            col.addView(B2.row(ctx, GlyphKind.SPEAKER, o.optString("title"), o.optString("url"), chevron = true).apply {
                isClickable = true
                setOnClickListener {
                    try {
                        ctx.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(o.optString("url")))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    } catch (e: Throwable) { L.say(ctx, "مفيش مشغل", "مفيش تطبيق يفتح اللينك ده.") }
                }
                setOnLongClickListener {
                    L.confirm(ctx, "تحذف الحلقة؟") {
                        st.remove(o.optString("id"))
                        (f.view as? ViewGroup)?.let { r -> r.removeAllViews(); r.addView(render(f)) }
                    }
                    true
                }
            })
        }
        if (all.isNotEmpty()) col.addView(B2.button(ctx, "إضافة حلقة +", onClick = addEpisode))
        return sc.root
    }
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: android.os.Bundle?): View = render(this)
}

/** ٤٦ — المجتمع (مشاركة فعلية + عدّاد) */
class S46Live : Fragment() {
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: android.os.Bundle?): View {
        val ctx = requireContext()
        val sc = B2.screen(ctx, "المجتمع")
        val col = sc.col
        // السبيك: «مشاركة ملف التطبيق وحزم المحتوى… مع عرض البصمة للتحقق من سلامة الملف».
        // كان بيشارك نص بس. دلوقتي بيشارك الـAPK نفسه + بصمة SHA-256 معروضة على الشاشة.
        val apk = java.io.File(ctx.applicationInfo.sourceDir)
        val fp: String = try { sha256(apk) } catch (e: Throwable) { "—" }
        val share: () -> Unit = {
            try {
                val dir = java.io.File(ctx.cacheDir, "shares").apply { mkdirs() }
                val vn = try { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName } catch (e: Throwable) { "app" }
                val out = java.io.File(dir, "daftari-" + vn + ".apk")
                if (!out.exists() || out.length() != apk.length()) apk.copyTo(out, overwrite = true)
                val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", out)
                val i2 = Intent(Intent.ACTION_SEND).setType("application/vnd.android.package-archive")
                    .putExtra(Intent.EXTRA_STREAM, uri)
                    .putExtra(Intent.EXTRA_TEXT, "دفتري — بصمة الملف SHA-256:\n" + fp)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                ctx.startActivity(Intent.createChooser(i2, "شارك").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e: Throwable) { L.say(ctx, "تعذّر", "مفيش تطبيق مشاركة أو الملف مش متاح.") }
        }
        // الحالة هنا مش قائمة فاضية، دي شرح دائم. الفعل الوحيد هو الزرار العريض تحت،
        // فمفيش زرار جوه الحالة (كان بيطلع زرارين لبعض).
        col.addView(B2.emptyState(ctx, GlyphKind.SHARE, "شارك التطبيق",
            "المشاركة بتفتح واتساب أو أي تطبيق عندك — مفيش سيرفر ولا حساب."))
        col.addView(B2.button(ctx, "مشاركة", onClick = share))
        col.addView(B2.card(ctx, 12, 12, 14).apply {
            addView(B2.t(ctx, "بصمة الملف (SHA-256)", 10f, B2.SUB))
            addView(B2.t(ctx, fp, 9.5f, B2.MUTED).apply {
                setTextIsSelectable(true)
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B2.dp(ctx, 6) }
            })
        })
        return sc.root
    }
    private fun sha256(f: java.io.File): String {
        val md = java.security.MessageDigest.getInstance("SHA-256")
        f.inputStream().use { ins ->
            val buf = ByteArray(1 shl 16)
            while (true) { val n = ins.read(buf); if (n <= 0) break; md.update(buf, 0, n) }
        }
        return md.digest().joinToString("") { String.format("%02x", it) }
    }
}

/** ٥٧ — التصحيحات (سجل حقيقي) */
class S57Live : Fragment() {
    private fun render(f: Fragment): View {
        val ctx = f.requireContext()
        val sc = B2.screen(ctx, "التصحيحات")
        val col = sc.col
        val st = L.store(ctx, "s57_fixes")
        val all = st.list().sortedByDescending { it.optString("date") }
        val open = all.count { !it.optBoolean("done") }
        // العنوان جزئين (عدد · حالة). لما العدد صفر الجزئين بيبقوا «مفيش · مفيش»،
        // وده مش كلام. فبنقول الحالة مرة واحدة.
        col.addView(B2.section(ctx, "السجل",
            if (all.isEmpty()) "السجل فاضي" else Ar.count(all.size, "تصحيح") + " · " + Ar.count(open, "مفتوح"), onDark = true))
        // زر واحد بس: في الحالة الفاضية الزر جوه emptyState، وبره منها زر أسفل القائمة.
        val addFix: () -> Unit = {
            L.ask(ctx, "تصحيح", listOf("الخطأ" to "", "المصدر" to "")) { v ->
                if (v[0].isNotBlank()) {
                    st.add(JSONObject().put("what", v[0]).put("source", v[1])
                        .put("date", Ar.date(LocalDate.now())).put("done", false))
                    (f.view as? ViewGroup)?.let { r -> r.removeAllViews(); r.addView(render(f)) }
                }
            }
        }
        if (all.isEmpty()) col.addView(B2.emptyState(ctx, GlyphKind.REFRESH, "مفيش تصحيحات", "سجّل أي خطأ في المحتوى ومصدره", "تصحيح جديد +", onAction = addFix))
        all.forEach { o ->
            col.addView(B2.row(ctx, GlyphKind.REFRESH, o.optString("what"), o.optString("date") + " · " + o.optString("source"),
                chip = if (o.optBoolean("done")) "اتصلّح" else "مفتوح", chipDark = o.optBoolean("done")).apply {
                isClickable = true
                setOnClickListener {
                    st.update(o.optString("id")) { it.put("done", !o.optBoolean("done")) }
                    (f.view as? ViewGroup)?.let { r -> r.removeAllViews(); r.addView(render(f)) }
                }
                setOnLongClickListener {
                    L.confirm(ctx, "تحذف التصحيح؟") {
                        st.remove(o.optString("id"))
                        (f.view as? ViewGroup)?.let { r -> r.removeAllViews(); r.addView(render(f)) }
                    }
                    true
                }
            })
        }
        if (all.isNotEmpty()) col.addView(B2.button(ctx, "تصحيح جديد +", onClick = addFix))
        return sc.root
    }
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: android.os.Bundle?): View = render(this)
}

/** ٥٩ — سجل الأعطال (من مصدر، بلا أرقام مكتوبة) */
interface CrashSource { fun count(): Int; fun last(): String }
object NoCrash : CrashSource { override fun count() = 0; override fun last() = "" }

/**
 * **سجل الأعطال الحقيقي** — نفس الملف اللي `PrivacyScreen` بيقراه: `filesDir/crash.log`.
 * قبل كده الشاشة كانت واخدة `NoCrash`، فبتعرض «٠» ثابت، و`PrivacyScreen` بيعرض الرقم الحقيقي
 * من نفس الملف — **شاشتين لنفس الحقيقة، واحدة بتقرا وواحدة بتكدب.**
 *
 * العدّ بنفس صيغة `Privacy` (`readLines().size`) عشان الرقمين يتطابقوا بالظبط.
 */
class FileCrash(private val ctx: Context) : CrashSource {
    // ١ يناير ٢٠٢٧ — **غياب الملف مش عطل.** الكود كان بيعمل `readLines()` على ملف مش موجود،
    // والاستثناء بيتلقط ويتكتب في السجل — فالتطبيق **بيخترع عطل وهمي** أول ما الشاشة تفتح
    // على جهاز نضيف، والعطل الوهمي ده بيظهر بعدها في شاشة سجل الأعطال نفسها.
    // لقط المسح الكامل: `FileNotFoundException: .../files/crash.log` مسجّل على `S59Live`.
    // القاعدة: **ملف مش موجود = صفر أعطال، بلا تسجيل**. التسجيل للحالات غير المتوقعة بس.
    private fun all(): List<String> {
        val f = java.io.File(ctx.filesDir, "crash.log")
        if (!f.exists()) return emptyList()
        return try { f.readLines() } catch (e: Throwable) { CrashGuard.log(e); emptyList() }
    }
    // `all()` بترجّع أسطر الملف. العطل الواحد = سطر تاريخ + stack trace + سطر `----`،
    // فـ`all().size` كان بيعدّ الـstack كأنه أعطال — عطل واحد كان بيتقري ٣٠–٦٠ عطل.
    // العدّ على الفاصل، ونفس الصيغة في `Privacy`: التطابق بقى على العدّ الصح مش على الغلط.
    override fun count(): Int = all().count { it.trim() == "----" }
    override fun last(): String {
        val lines = all().filter { it.isNotBlank() }
        if (lines.isEmpty()) return ""
        return com.daftari.app.U.clipAtWord(lines[lines.size - 1], 120)
    }
}

class S59Live : Fragment() {
    private var src: CrashSource = NoCrash
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: android.os.Bundle?): View {
        val ctx = requireContext()
        val sc = B2.screen(ctx, "سجل الأعطال")
        val col = sc.col
        src = FileCrash(ctx)
        val n = src.count()
        col.addView(B2.row(ctx, GlyphKind.SHIELD, "عدد الأعطال المسجّلة", Ar.count(n)))
        col.addView(B2.row(ctx, GlyphKind.CLOCK, "آخر عطل", src.last().ifBlank { "—" }))
        col.addView(B2.note(ctx, if (n == 0)
            "السجل بيعرض الأعطال اللي اتسجلت على جهازك. مفيش أحداث مكتوبة من عندنا — ولو مفيش سجل، الشاشة بتقول مفيش."
        else "الأرقام من سجل الأعطال الحقيقي."))
        return sc.root
    }
}

/** ٦٠ — الأدمن (أرقام محسوبة من المخازن) */
class S60Live : Fragment() {
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: android.os.Bundle?): View {
        val ctx = requireContext()
        val sc = B2.screen(ctx, "الأدمن")
        val col = sc.col
        val tasks = L.store(ctx, "s48_tasks").list()
        val cards = L.store(ctx, "s45_cards").list()
        val lessons = L.store(ctx, "s43_lessons").list()
        val paths = L.store(ctx, "s44_paths").list()
        val fixes = L.store(ctx, "s57_fixes").list()
        val openFixes = fixes.count { !it.optBoolean("done") }
        col.addView(B2.section(ctx, "أرقام المحتوى", onDark = true))
        col.addView(B2.row(ctx, GlyphKind.CHECK, "مهام", Ar.count(tasks.size)))
        col.addView(B2.row(ctx, GlyphKind.TARGET, "بطاقات ممارسة", Ar.count(cards.size)))
        col.addView(B2.row(ctx, GlyphKind.BOOK, "دروس", Ar.count(lessons.size)))
        col.addView(B2.row(ctx, GlyphKind.LINES, "مسارات", Ar.count(paths.size)))
        col.addView(B2.section(ctx, "طابور المراجعة", Ar.count(openFixes, "مفتوح"), onDark = true))
        col.addView(B2.row(ctx, GlyphKind.REFRESH, "تصحيحات مفتوحة", Ar.count(openFixes), chevron = false))
        col.addView(B2.note(ctx, "كل رقم هنا محسوب من المخازن المحلية — مفيش رقم مكتوب في الشاشة."))
        return sc.root
    }
}
