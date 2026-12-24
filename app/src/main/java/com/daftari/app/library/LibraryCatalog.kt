package com.daftari.app.library

import android.content.Context
import com.daftari.app.CrashGuard
import org.json.JSONObject

/**
 * كتالوج المكتبة (تصميم v4): ١٩ تصنيفًا و٩ كتب، وكل تصنيف بمصدره ورخصته وعدده.
 *
 * كل الأرقام **محسوبة من البيانات وقت العرض** — مفيش رقم مكتوب بالإيد في الكود.
 * «طب تراثي» اتشال من الفهرس (قرار صاحب المشروع ٢٠٢٦-١٢-١٢ ٢٣:١٧): الكتابان خارج الشحن،
 * فالتصنيف مش «لسه بيتجهّز»، هو **مش موجود**.
 */
data class LibraryCat(
    val n: Int,
    val name: String,
    /** عدد المداخل المعلن في الكتالوج. */
    val entries: Int,
    val source: String,
    /** مفتاح الرخصة: nc / pd / tz. */
    val licenceKey: String,
    val bookIds: List<String>,
    val notice: String,
    /**
     * علامة قصيرة جنب اسم التصنيف في القايمة (v5.5: «ليس دليل علاج»).
     * السطر الطويل (`notice`) مكانه شاشة التصنيف بس — الفصل مقصود عشان التحذير
     * ما يرجعش لغة داخلية على صف القايمة.
     */
    val flag: String,
    val state: String
) {
    val ready: Boolean get() = state == "ready"
}

data class Licence(val id: String, val ar: String, val tag: String, val url: String)

data class CatalogBook(
    val id: String,
    val title: String,
    val category: String,
    val author: String,
    val edition: String,
    val publisher: String,
    val digitization: String,
    val licenceKey: String,
    /** اسم ملف المتن المعلن في الكتالوج (`_file`)، أو "" لو الكتالوج مالوش متن. */
    val file: String = "",
    /** المتن موجود فعلًا في الحزمة؟ بيتقاس من الأصول، مش من فلاج مكتوب بالإيد. */
    val present: Boolean = false,
    /**
     * ٢٤ ديسمبر ٢٠٢٦ — **`id` الجوّه، اللي ساعات بيساوي معرّف الفهرس.**
     * الكتالوج بيستخدم **مفتاح** قصير (`qisas` · `shamail`) كمعرّف في التصنيفات،
     * وبعض المداخل معرّفها الجوّه هو معرّف الفهرس (`932_qisas-anbiya` · `23647_shamail`).
     * القارئ كان بياخد المفتاح، فـ`bookRecordCount("qisas")` = صفر، ومطابقة العنوان
     * الكاملة بتفشل لأن عنوان الفهرس أطول («قصص الأنبياء من البداية والنهاية - ت عبد الواحد»).
     * النتيجة: الكتاب يتلاقى في الرفّ ويفتح على صفر سجل. الحقل ده هو الطريق التاني.
     */
    val indexId: String = ""
)

data class LibraryCatalog(
    val categories: List<LibraryCat>,
    val books: List<CatalogBook>,
    val licences: Map<String, Licence>
) {
    /**
     * «١٩ تصنيفًا · ٩ كتب في الكتالوج» — الصيغ بالكلام زي باقي التطبيق.
     *
     * **«في الكتالوج» مش زينة:** رقم الكتالوج (كتب مختارة للعرض) مش رقم الفهرس
     * (كتب مقروءة وقابلة للبحث). قبل كده كان السطر يقول «٩ كتب» ورفّ المكتبة يقول
     * «٢٤ كتابًا» — رقمين لنفس السؤال. الرقمين بيفضلوا لأنهم بيقيسوا حاجتين،
     * بس كل واحد بقى مسمّى باسمه.
     */
    fun headerLine(): String = catsCount(categories.size) + " · " + booksCount(books.size) + " في الكتالوج"  // counts-ok: catsCount/booksCount بيرجّعوا الكلمة جوّاهم («٩ كتب»)

    companion object {
        private val words = arrayOf("", "واحد", "اثنان", "ثلاثة", "أربعة", "خمسة", "ستة", "سبعة", "ثمانية", "تسعة", "عشرة")

        fun catsCount(n: Int): String = when {
            n == 0 -> "لا تصنيفات"
            n == 1 -> "تصنيف واحد"
            n == 2 -> "تصنيفان"
            n in 3..10 -> words[n] + " تصنيفات"
            else -> AdhkarCounts.digits(n) + " تصنيفًا"
        }

        fun booksCount(n: Int): String = when {
            n == 0 -> "لا كتب"
            n == 1 -> "كتاب واحد"
            n == 2 -> "كتابان"
            n in 3..10 -> words[n] + " كتب"
            else -> AdhkarCounts.digits(n) + " كتابًا"
        }

        /** رفّ المكتبة: العدد من الفهرس المبني، والاسم بيقول مصدره عشان ما يتعارضش مع رقم الكتالوج. */
        fun shelfLine(n: Int): String = if (n <= 0) "" else booksCount(n) + " في المكتبة"

        /** عدّاد المداخل بالجمع الصح: مدخل / مدخلان / ٧ مداخل / ١١٢ مدخلًا. */
        fun entriesCount(n: Int): String = when {
            n == 0 -> "لا مداخل"
            n == 1 -> "مدخل واحد"
            n == 2 -> "مدخلان"
            n in 3..10 -> words[n] + " مداخل"
            else -> AdhkarCounts.digits(n) + " مدخلًا"
        }
    }
}

object LibraryCatalogLoader {

    const val ASSET = "library2/catalog.json"

    fun load(ctx: Context): LibraryCatalog? = try {
        val js = JSONObject(ctx.assets.open(ASSET).bufferedReader(Charsets.UTF_8).use { it.readText() })
        val lic = HashMap<String, Licence>()
        js.optJSONObject("licenses")?.let { lo ->
            for (k in lo.keys()) {
                val o = lo.optJSONObject(k) ?: continue
                lic[k] = Licence(o.optString("id"), o.optString("ar"), o.optString("tag"), o.optString("url"))
            }
        }
        val cats = ArrayList<LibraryCat>()
        js.optJSONArray("categories")?.let { ca ->
            for (i in 0 until ca.length()) {
                val o = ca.optJSONObject(i) ?: continue
                val ids = ArrayList<String>()
                o.optJSONArray("books")?.let { ba -> for (j in 0 until ba.length()) ids.add(ba.optString(j)) }
                cats.add(
                    LibraryCat(
                        n = o.optInt("n", i + 1),
                        name = o.optString("name"),
                        entries = o.optInt("entries"),
                        source = o.optString("source"),
                        licenceKey = o.optString("license"),
                        bookIds = ids,
                        notice = o.optString("notice"),
                        flag = o.optString("flag"),
                        state = o.optString("state", "preparing")
                    )
                )
            }
        }
        val books = ArrayList<CatalogBook>()
        js.optJSONObject("books")?.let { bo ->
            for (id in bo.keys()) {
                val o = bo.optJSONObject(id) ?: continue
                // ٢٣ ديسمبر ٢٠٢٦ — **الكتالوج بيكتب اسم الملف في `file`، والكود كان بيقرا `_file`.**
                // المقيس: ٢٤ كتاب عندهم `file` و٨ عندهم `_file` — يعني ٢٤ كتاب كانوا بيتقروا
                // كأنهم «مش في الحزمة»: التصنيف يفضل «قيد التجهيز» ومتنهم موجود، والقارئ
                // مايلاقيش ملفه. بنقرا الاتنين، والـ`_file` الأول زي ما كان.
                // ٢٣ ديسمبر ٢٠٢٦ — **`_file` الأول كان بيكسر ٨ كتب.** التمانية القدامى عندهم
                // `_file` بيشاور على ملف Shamela `.json` مش في الحزمة، و`file` بيشاور على
                // المتن الحقيقي. القراءة `_file` الأول معناها `textExists=false`، فالتصنيف
                // «قيد التجهيز» والقارئ يفتح على «فهرس 0». المقيس في جولة اللقطات
                // (`51276717759`): `usd` · `nasikh` · `tafsir` · `shamail` · `qisas` ·
                // `cuyun` · `qudsi` كلهم طلعوا «فهرس | 0».
                // القاعدة: **الملف اللي موجود فعلًا** هو اللي يتقرا — `file` الأول، وبعده
                // `_file`، والاتنين بيتأكدوا من الحزمة قبل الاختيار.
                val wanted = listOf(o.optString("file"), o.optString("_file")).filter { it.isNotBlank() }
                val file = wanted.firstOrNull { textExists(ctx, it) } ?: wanted.firstOrNull().orEmpty()
                books.add(
                    CatalogBook(
                        id = id,
                        title = o.optString("title"),
                        category = o.optString("category"),
                        author = o.optString("author"),
                        edition = o.optString("edition"),
                        publisher = o.optString("publisher"),
                        digitization = o.optString("digitization_source"),
                        licenceKey = o.optString("license"),
                        file = file,
                        present = file.isNotBlank() && textExists(ctx, file),
                        indexId = o.optString("id").trim().takeIf { it.isNotBlank() && it != id }.orEmpty()
                    )
                )
            }
        }
        // **حالة التصنيف بتتحسب من وجود المتن، مش من فلاج مكتوب بالإيد.**
        // كان فيه تصنيف مكتوب عليه ready وملف متنه مش في الحزمة، فالشاشة بتقول
        // «جاهز» لكتاب مفيش له نص. الحساب هنا بيخلّي الحالة تفضل صح لو أي كتاب
        // اتضاف أو اتشال بعدين.
        val byId = books.associateBy { it.id }
        val fixed = cats.map { c ->
            val owned = c.bookIds.mapNotNull { byId[it] }
            val state = if (owned.isNotEmpty() && owned.all { it.present }) "ready" else "preparing"
            if (state == c.state) c else c.copy(state = state)
        }
        LibraryCatalog(fixed.sortedBy { it.n }, books, lic)
    } catch (e: Throwable) {
        CrashGuard.log(e); null
    }

    /**
     * هل ملف المتن موجود في الحزمة؟ بيدوّر في المجلدات اللي الكتب بتتشحن فيها.
     * الفحص بـassets.open نفسه (بيرمي استثناء لو الملف مش موجود) — مش قائمة
     * أسماء مكتوبة بالإيد.
     */
    private fun textExists(ctx: Context, name: String): Boolean {
        val clean = name.trim().removePrefix("/")
        val candidates = if (clean.contains("/")) listOf(clean)
        else listOf("library2/$clean", "books/$clean", "library/$clean", "library/books/$clean")
        for (path in candidates) {
            try {
                ctx.assets.open(path).use { return true }
            } catch (e: Throwable) {
                // جرّب اللي بعده
            }
        }
        return false
    }
}
