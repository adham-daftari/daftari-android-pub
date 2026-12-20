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
    fun gradeLine(g: List<Pair<String, String>>) = if (g.isEmpty()) "" else "الدرجة كما في المصدر: " + g.joinToString(" | ") { it.second + " (" + it.first + ")" }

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
    fun find(ctx: Context, key: String, num: String): Pair<Sec, String>? {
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
