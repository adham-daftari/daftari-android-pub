package com.daftari.app.library

import android.content.Context
import com.daftari.app.CrashGuard
import android.util.LruCache
import org.json.JSONArray
import org.json.JSONObject

/** صحيح البخاري ومسلم من بيانات fawazahmed0/hadith-api (ترخيص المستودع Unlicense). الترقيم كما في المصدر. */
object HadithStore {
    data class Sec(val sec: Int, val name: String, val file: String, val count: Int, val first: Double, val last: Double)
    data class Book(val key: String, val label: String, val secs: List<Sec>, val excluded: List<String>)
    private var books: Map<String, Book>? = null
    private val cache = LruCache<String, List<Pair<String, String>>>(4)

    val KEYS = listOf("bukhari", "muslim", "abudawud", "tirmidhi", "nasai", "ibnmajah", "malik")
    val LABELS = mapOf("bukhari" to "صحيح البخاري", "muslim" to "صحيح مسلم", "abudawud" to "سنن أبي داود", "tirmidhi" to "جامع الترمذي",
        "nasai" to "سنن النسائي", "ibnmajah" to "سنن ابن ماجه", "malik" to "موطأ مالك")
    fun label(key: String) = LABELS[key] ?: key
    /** كتب فيها الصحيح والضعيف، فالدرجة ضرورية */
    fun mixed(key: String) = key != "bukhari" && key != "muslim"
    private val gradeCache = LruCache<String, Map<String, List<Pair<String, String>>>>(4)

    /** درجات العلماء كما في المصدر لحديث بعينه (قد تكون فارغة) */
    @Synchronized fun grades(ctx: Context, file: String, num: String): List<Pair<String, String>> {
        var m = gradeCache.get(file)
        if (m == null) {
            // ٢٠ ديسمبر ٢٠٢٦ — assets.open بلا catch = كراش لو الملف مش في النسخة دي.
            // الفشل بيرجع خريطة فاضية (شارة الدرجة تختفي) وبيتسجل، مش بيوقّع القارئ.
            val mm = HashMap<String, List<Pair<String, String>>>()
            try {
                val js = JSONObject(ctx.assets.open(file).bufferedReader(Charsets.UTF_8).use { it.readText() })
                val g = js.optJSONObject("grades")
                if (g != null) for (k in g.keys()) { val a = g.getJSONArray(k); mm[k] = (0 until a.length()).map { a.getJSONArray(it).let { r -> r.getString(0) to r.getString(1) } } }
            } catch (e: Throwable) { CrashGuard.log(e) }
            m = mm; gradeCache.put(file, m)
        }
        return m[num] ?: emptyList()
    }
    /**
     * ٢٢ ديسمبر ٢٠٢٦ — **قواعد عرض الدرجة (قرارات صاحب التطبيق، نهائية).**
     *
     * ٠) **الحكم مربوط بترقيم النص اللي في الحزمة، مش بترقيم مصدر تاني.** الحزمة ٣٧١٢٥
     *    حديث بترقيم `fawazahmed0`، وسنّة.كوم بترقيم مختلف (بخاري ٧٢٧٧ مقابل ٧٥٨٠ ·
     *    مسلم ٧٤٥٩ مقابل ٧٣٦٠ · الترمذي ٤٠٥٣ مقابل ٥٠١٣). **حكم سنّة.كوم على ترقيم الحزمة
     *    هيلزق على حديث تاني — وده حكم شرعي على حديث مش بتاعه، مش غلط تنسيقي.**
     *    فمصدر العرض هو الحزمة نفسها.
     * ١) **بخاري ومسلم: مفيش سطر حكم على الحديث خالص** — لا درجة ولا «بلا حكم»
     *    («بلا حكم» على الصحيحين إهانة). الحكم على **مستوى الكتاب** في الترويسة:
     *    «من الصحيحين». وممنوع اسم شخص.
     * ٢) السنن: الدرجات من الحزمة زي ما هي، والمصحِّحين عرب حقيقيين.
     * ٣) **حديث بلا حكم: «بلا حكم» صريحة** — مش فاضي، ومش «صحيح» كافتراضي.
     *    العدد المقيس في الحزمة: **١٤٩** (الترمذي ٥٩ · النسائي ٨٨ · ابن ماجه ٢).
     * ٤) `Darussalam` **ممنوع يظهر كمصحِّح** بأي لغة — دي **دار نشر** طبعة الترجمة
     *    الإنجليزية مش عالم بيحكم. مش موجود في الحزمة، والفلتر هنا **حماية** لو دخل.
     * ٥) الحالات المركّبة `"1: Da'if<br>2: Sahih"`: **سطرين بالترتيب والنص بالحرف**،
     *    `<br>` كسر سطر، والترقيم `1:`/`2:` أرقام أحكام مش أرقام تتشال.
     */
    private val BANNED_GRADERS = listOf("darussalam", "dar us salam", "dar-al-salam", "دار السلام", "دارالسلام")

    private fun bannedGrader(name: String): Boolean {
        val n = name.trim().lowercase().replace("\u200f", "").replace("\u200e", "")
        return n.isEmpty() || BANNED_GRADERS.any { n == it || n.contains(it) }
    }

    /**
     * ٢٢ ديسمبر ٢٠٢٦ — **جدول ترجمة مقفول لمصطلحات الدرجات** (موافقة صاحب التطبيق، ٨:٢٦ص).
     * المصدر: توزيع النصوص اللاتينية في الحزمة نفسها — **٢٦ كلمة مختلفة بس في ١٥٥٢٣ نص**،
     * والجدول ده بيغطيها **١٠٠٪ (صفر نص لاتيني فاضل)**، والأرقام اللي جوّه النصوص
     * (`Sahih Bukhari (1023)`) بتفضل زي ما هي.
     *
     * **العبارات بتتقدّم على الكلمة‑بالكلمة دايماً** — «Isnaad Hasan» ← «إسناده حسن»
     * مش «الإسناد حسن»، و«Sahih - Bukhari And Muslim» تتحوّل بالعبارة مش بتلات كلمات ملزوقة.
     *
     * **والكلمات المفردة قطع غيار جوه العبارات، مش ترجمات مستقلة:** «مسلم» ← «(مسلم)»
     * و«و» ← «و» — لو أي واحدة طلعت **نص درجة كامل**، الشاشة هتعرض «(مسلم)» أو «و».
     * فبعد الترجمة فيه **تحقق**: لو الناتج مفيهوش أي كلمة حكم حقيقية، **يتعرض الأصل
     * + «(غير مترجم)»** — مش اختراع ومش قوس لوحده.
     */
    private val GRADE_PHRASES = listOf(
        "Sahih - Bukhari And Muslim" to "صحيح (البخاري ومسلم)",
        "Sahih - Agreed Upon" to "صحيح (متفق عليه)",
        "Sahih Lighairihi" to "صحيح لغيره",
        "Hasan Sahih" to "حسن صحيح",
        "Isnaad Hasan" to "إسناده حسن",
        "Isnaad Sahih" to "إسناده صحيح",
        "Daif Isnaad" to "ضعيف الإسناد",
        "Sahih Isnaad" to "إسناده صحيح",
        "Very Daif" to "ضعيف جدًا",
        "Sahih Bukhari" to "صحيح (البخاري)",
        "Sahih Muslim" to "صحيح (مسلم)"
    )
    private val GRADE_TERMS = listOf(
        "Sahih" to "صحيح", "Hasan" to "حسن", "Daif" to "ضعيف",
        "Muslim" to "(مسلم)", "Bukhari" to "(البخاري)", "Isnaad" to "الإسناد",
        "Agreed Upon" to "(متفق عليه)", "And" to "و", "Very" to "جدًا",
        "Maqtu" to "مقطوع", "Lighairihi" to "لغيره", "Munkar" to "منكر",
        "After" to "بعد", "Mawdu" to "موضوع", "Shadh" to "شاذ",
        "Muquf" to "موقوف", "Mauquf" to "موقوف", "Hadith" to "حديث",
        "Mursal" to "مرسل", "Mutawatir" to "متواتر", "Matn" to "المتن",
        "Mukhtasar" to "مختصر", "Malool" to "معلول", "Batil" to "باطل",
        "Through" to "عن", "Last" to "آخر", "Witness" to "شاهد"
    )
    /** كلمات الحكم الحقيقية — وجود واحدة منها يعني النص درجة، مش قوس ولا حرف ربط. */
    private val GRADE_WORDS = listOf("صحيح", "حسن", "ضعيف", "موضوع", "شاذ", "منكر",
        "موقوف", "مقطوع", "مرسل", "متواتر", "معلول", "باطل", "شاهد", "مختصر")

    private fun translateGrade(raw: String): String {
        var t = raw.replace("(كما في المصدر بالإنجليزية)", "").trim()
        if (!t.any { it in 'a'..'z' || it in 'A'..'Z' }) return t
        for ((en, ar) in GRADE_PHRASES) t = t.replace(en, ar, ignoreCase = true)
        for ((en, ar) in GRADE_TERMS) {
            t = Regex("(?<![A-Za-z])" + Regex.escape(en) + "(?![A-Za-z])", RegexOption.IGNORE_CASE).replace(t, ar)
        }
        t = t.replace(Regex("\\s+"), " ").trim()
        // التحقق: لو مفيش كلمة حكم، ده مش درجة — نعرض الأصل ونقول إنه غير مترجم.
        if (GRADE_WORDS.none { t.contains(it) }) return raw.trim() + " (غير مترجم)"
        return t
    }

    fun gradeLine(g: List<Pair<String, String>>, book: String = ""): String {
        // ١) الصحيحان: مفيش سطر حكم لكل حديث. الحكم على مستوى الكتاب.
        if (book == "bukhari" || book == "muslim") return ""
        if (g.isEmpty()) return "بلا حكم — المصدر ماذكرش حكمًا لهذا الحديث"
        val grades = ArrayList<String>()
        val graders = ArrayList<String>()
        for (pair in g) {
            val grade = pair.second.replace("\r", "")
            if (grade.isBlank()) continue
            val parts = grade.split("<br>", "<br/>", "<BR>").map { it.trim() }.filter { it.isNotEmpty() }
            for (part in parts) {
                val t = translateGrade(part)
                if (t.isBlank()) continue
                grades.add(t)
                if (!bannedGrader(pair.first)) graders.add(pair.first.trim())
            }
        }
        if (grades.isEmpty()) return "بلا حكم — المصدر ماذكرش حكمًا لهذا الحديث"
        // ٢٢ ديسمبر ٢٠٢٦ — الفاصل « · » مش «|» (شكل كود مش شكل عربي).
        //
        // ٢٢ ديسمبر ٢٠٢٦ (تاني) — **الحكم بيتعرض دايمًا جنب صاحبه، مهما كان العدد.**
        // كانت القاعدة: لو الدرجات ≤ ٣ نقرن، وأكتر من كده نفصلهم سطرين. والنتيجة على
        // سنن أبي داود (٤ مُقيِّمين) كانت:
        //   «الدرجة كما في المصدر: حسن صحيح · حسن صحيح · صحيح لغيره · إسناده حسن»
        //   «المصحِّحون: الألباني · محمد محيي الدين عبد الحميد · شعيب الأرنؤوط · زبير علي زئي»
        // وده غلط من ناحيتين: (١) القارئ لازم يعدّ على سطرين عشان يعرف مين قال إيه —
        // والقاعدة «الحكم مع مُقيِّمه»؛ (٢) كلمة «المصحِّحون» نفسها كذب على الحديث اللي
        // فيه «ضعيف» — زبير علي زئي قال ضعيف ومش مصحِّح.
        // فبقى: **كل درجة جنب صاحبها**، في عقدة واحدة. المصدر: `hadith/abudawud_01.json`
        // · `grades["1"]` = [["الألباني","حسن صحيح"], …] — أزواج جاهزة، والنص بيتعرض زي ما هو.
        if (graders.size == grades.size) {
            // ١ يناير ٢٠٢٧ (قرار Main) — **الاسم الفاضى ما يطبعش فاصل.** البخارى ومسلم
            // مفيهمش محكّم فى المصدر (درجتهم «صحيح» من الكتاب نفسه)، فالشكل بيجى
            // `[["","صحيح"]]`. قبل كده كان بيطلع « — صحيح» بنقطة وشرطة على الفاضى.
            return "الدرجة كما في المصدر: " +
                grades.indices.joinToString(" · ") {
                    if (graders[it].isBlank()) grades[it] else graders[it] + " — " + grades[it]
                }
        }
        // لو الأعداد مش متساوية (درجة واحدة بلا مُقيِّم، أو العكس) — منخترعش قرين.
        // الدرجات كلها تتعرض، والمُقيِّمون في سطر تحته بلقب محايد: «المُقيِّمون» مش «المصحِّحون».
        val l1 = "الدرجة كما في المصدر: " + grades.joinToString(" · ")
        if (graders.isEmpty()) return l1
        return l1 + "\n" + "المُقيِّمون: " + graders.distinct().joinToString(" · ")
    }

    fun fmt(d: Double) = if (d == Math.floor(d)) d.toLong().toString() else d.toString()

    @Synchronized fun book(ctx: Context, key: String): Book? {
        if (books == null) {
            // ٢٠ ديسمبر ٢٠٢٦ — فهرس الحديث مقروء من غير catch = كراش. الفشل بيرجع خريطة
            // فاضية، والشاشة بتقول «مش مقروء من النسخة دي» بدل ما تقع.
            val m = HashMap<String, Book>()
            val js = try { JSONObject(ctx.assets.open("hadith/index.json").bufferedReader(Charsets.UTF_8).use { it.readText() }) }
                     catch (e: Throwable) { CrashGuard.log(e); JSONObject() }
            for (k in KEYS) {
                val o = js.optJSONObject(k) ?: continue
                val a = o.getJSONArray("sections")
                val secs = (0 until a.length()).map { val s = a.getJSONObject(it)
                    // ١٨ ديسمبر ٢٠٢٦: `name` بقى عربي في الكتالوج، والإنجليزي محفوظ في `name_en`.
                    // الترتيب: العربي، فالإنجليزي، فاسم مصنوع من الرقم — عشان باب ناقص الاسم
                    // ما يبقاش سطر فاضي في الشاشة، وما يوقعش القارئ كله.
                    val secName = s.optString("name").takeIf { it.isNotBlank() }
                        ?: s.optString("name_en").takeIf { it.isNotBlank() }
                        ?: ("باب " + s.optInt("sec"))
                    Sec(s.getInt("sec"), secName, s.getString("file"), s.getInt("count"), s.getDouble("first"), s.getDouble("last")) }
                val ex = ArrayList<String>()
                for (f in listOf("excluded_empty", "excluded_garbled")) { val e = o.optJSONArray(f); if (e != null) for (i in 0 until e.length()) ex.add(e.get(i).toString()) }
                m[k] = Book(k, o.optString("label"), secs, ex)
            }
            books = m
        }
        return books!![key]
    }

    @Synchronized fun items(ctx: Context, file: String): List<Pair<String, String>> {
        cache.get(file)?.let { return it }
        // ٢٠ ديسمبر ٢٠٢٦ — فشل قراءة ملف الباب بيرجع قايمة فاضية ومش بيتكاش (عشان إعادة
        // الفتح تنجح بعد ما الملف يتصلح)، والكراش بيتشال من المعادلة.
        val out = ArrayList<Pair<String, String>>()
        try {
            val js = JSONObject(ctx.assets.open(file).bufferedReader(Charsets.UTF_8).use { it.readText() })
            val a: JSONArray = js.getJSONArray("items")
            for (i in 0 until a.length()) { val r = a.getJSONArray(i); out.add(fmt(r.getDouble(0)) to r.getString(1)) }
            cache.put(file, out)
        } catch (e: Throwable) { CrashGuard.log(e) }
        return out
    }

    /** يرجع نص الحديث بالرقم كما في المصدر أو null */
    /**
     * ١ يناير ٢٠٢٧ — **المحتوى بترقيم سنّة.كوم والملفات المشحونة بترقيم المصدر.**
     * `muslim.json` مثلًا ترقيمه متسلسل ١..٧٥٦٣، وسنّة.كوم مقسّم على الروايات (لحد ٣٠٣٣).
     * فإحالة مكتوبة برقم سنّة.كوم كانت بتفتح حديثًا تاني خالص — ٦٩ إحالة غلط في الأذكار لوحدها.
     * الحل هنا مرة واحدة: لو البحث المباشر فشل، نحوّل الرقم بخريطة الكتاب ونجرّب تاني.
     * `library2/muslim_map.json` (٧٥٦٣ مدخل) لمسلم، و`library2/<book>.json` عمود `sunnah` لباقي الكتب.
     */
    private val sunnahMap = HashMap<String, Map<String, String>>()

    @Synchronized
    private fun mapFor(ctx: Context, key: String): Map<String, String> {
        sunnahMap[key]?.let { return it }
        val out = HashMap<String, String>()
        try {
            if (key == "muslim") {
                val a = JSONArray(ctx.assets.open("library2/muslim_map.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
                for (i in 0 until a.length()) {
                    val o = a.optJSONObject(i) ?: continue
                    val app = o.optInt("app_num", -1)
                    if (app <= 0) continue
                    val ref = HadithMap.numberPart(o.optString("sunnah_ref")) ?: continue
                    // ١ يناير ٢٠٢٧ — **المتغيّر الأقرب هو الصح.** `Sahih Muslim 8` = app_num 8
                    // و`Sahih Muslim 8 a` = app_num 93 (حديث جبريل). لو الرقم المجرّد بياخد
                    // آخر مطابقة أعمى، «8 a» هيودّي لحديث تاني خالص. فالمجرّد بياخد أول
                    // مطابقة **مجردة** بس (`putIfAbsent`)، والمتغيّر بيفضل محفوظ بنصه.
                    if (!ref.contains(' ')) out[ref] = app.toString()
                    out.putIfAbsent(ref.substringBefore(' ').trim(), app.toString())
                }
            }
            // ١ يناير ٢٠٢٧ — **مفيش تحويل لأي كتاب تاني** (قرار Main ٩:٢٩ص): باقي الكتب
            // أرقامها سنّة.كوم أصلًا، والتحويل كان هيبوّظ ٤٩ إحالة مكتوبة بترقيم التطبيق.
        } catch (e: Throwable) { CrashGuard.log(e) }
        sunnahMap[key] = out
        return out
    }

    fun find(ctx: Context, key: String, num: String): Pair<Sec, String>? {
        search(ctx, key, num)?.let { return it }
        val m = mapFor(ctx, key)
        val digits = num.trim().substringBefore(' ').trim()
        val mapped = m[num.trim()] ?: m[digits]
        if (mapped != null && mapped != num.trim()) search(ctx, key, mapped)?.let { return it }
        return null
    }

    private fun search(ctx: Context, key: String, num: String): Pair<Sec, String>? {
        val b = book(ctx, key) ?: return null
        val d = num.toDoubleOrNull() ?: return null
        // الأبواب متداخلة في الترقيم (القدر ٢١٣٣–٢٢٩٨ والفتن ٢١٥٨–٢٢٦٩ جوّاه)، فأول باب
        // نطاقه بيلمس الرقم مش بالضرورة صاحبه. الاعتماد على النطاق كان بيرجّع «لا يوجد
        // حديث بهذا الرقم» لحديث موجود. الحكم على `items` نفسها، والنطاق مجرد مرشّح.
        for (s in b.secs) {
            if (d < s.first || d > s.last + 0.999) continue
            val t = items(ctx, s.file).firstOrNull { it.first == num || it.first.toDoubleOrNull() == d }
            if (t != null) return s to t.second
        }
        return null
    }
}
