package com.daftari.app.library

import android.content.Context
import com.daftari.app.CrashGuard
import org.json.JSONObject

/**
 * الحديث: البخاري ومسلم من حزمة المكتبة.
 * سجلات قليلة موسومة بأنها مستبعدة (ملاحظات قصيرة أو نص مقطوع في المصدر) ولا تُعرض إطلاقًا.
 * التنبيهات (display_note) تُعرض في سطر مستقل بعد النص، لا تُدمج في المتن.
 */
object Hadith2 {

    data class Rec(
        val book: String,
        val kitab: String,
        val bab: String?,
        val number: Int,
        val variant: Int,
        val text: String,
        val displayNote: String?,
        /**
         * ٢٠ ديسمبر ٢٠٢٦ — ترتيب الحديث جوه كتابه في المصدر (من `library2/<book>_bab.json`).
         * `babNo` مش صالح للترتيب: بيتصفّر في كتب كتير (كتاب التفسير بيرقّم لكل سورة)،
         * فترتيب الأبواب بيه كان بيعمل انقلابات. `seq` بيزيد مع المصدر.
         */
        val seq: Int? = null
    )

    // ٢٠ ديسمبر ٢٠٢٦ — الخمسة الباقيين اتوصلوا: كانوا في `hadith/` ومفيش `library2/<id>.json`
    // ولا معرّف في القايمة دي، فالقارئ ما كانش بيشوفهم خالص (٢١٬٠٤٢ حديث بلا قارئ).
    val BOOKS = listOf("bukhari", "muslim", "abudawud", "tirmidhi", "nasai", "ibnmajah", "malik")

    // خريطة صريحة: المعرّف غير المعروف بيرجّع نص صريح، مش اسم كتاب تاني.
    // قبل كده `else` كان بيرجّع «صحيح مسلم» لأي معرّف مش bukhari — يعني أول كتاب جديد
    // كان هيظهر باسم كتاب تاني. مصدر الحديث ميتخمّنش.
    private val TITLES = mapOf(
        "bukhari" to "صحيح البخاري",
        "muslim" to "صحيح مسلم",
        "abudawud" to "سنن أبي داود",
        "tirmidhi" to "جامع الترمذي",
        "nasai" to "سنن النسائي",
        "ibnmajah" to "سنن ابن ماجه",
        "malik" to "موطأ مالك"
    )
    // 19 ديسمبر 2026: `Rec.book` بقى المعرّف (`bukhari`) مش الاسم. قبل كده كان بيتحوّل هنا
    // لاسم، وبعدين الشاشات بتنادي `bookTitle` عليه تاني → «كتاب غير معروف». التحويل مرة واحدة.
    // الاختبارات كانت أصلًا بتبني `Rec("bukhari", …)` بالمعرّف، فالكود هو اللي كان شاذ.
    fun bookTitle(id: String): String = TITLES[id] ?: "كتاب غير معروف"

    /** ٣١ ديسمبر ٢٠٢٦ — **«كتاب غير معروف» مش رد مقبول.** القايمة دي بتخلي الشاشة
     *  تعرض الكتب المتاحة للاختيار بدل ما تقول للمستخدم إن حاجة مش معروفة. */
    fun books(): List<Pair<String, String>> = TITLES.entries.map { it.key to it.value }

    /**
     * ١٩ ديسمبر ٢٠٢٦ — حالة اكتمال الكتاب من `library2/flags.json` → `book_status`.
     * النص المعروض هو `notice` نفسه، فبيتغيّر من البيانات من غير كود.
     * الكتاب اللي مالهوش مدخل بيرجّع null، والشاشة ما بتضيفش سطر.
     */
    data class Status(val complete: Boolean, val notice: String, val missing: Int, val total: Int)

    private var statusCache: Map<String, Status>? = null

    fun status(ctx: Context, id: String): Status? {
        val c = statusCache
        if (c != null) return c[id]
        val m = HashMap<String, Status>()
        try {
            val js = JSONObject(ctx.assets.open("library2/flags.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
            val o = js.optJSONObject("book_status")
            if (o != null) for (k in o.keys()) {
                val b = o.optJSONObject(k) ?: continue
                m[k] = Status(
                    complete = b.optBoolean("complete", true),
                    notice = b.optString("notice"),
                    missing = b.optInt("missing_count"),
                    total = b.optInt("source_total")
                )
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
        statusCache = m
        return m[id]
    }

    // ٢٠ ديسمبر ٢٠٢٦ — كان `HashMap` بلا حد: كل كتاب حديث بيفتح بيتحجز ١٠–١٤ ميجا
    // في الجلسة للأبد (حتى ٣٨٤ كتاب). نفس نمط `HadithStore.kt:13`: LruCache محدود.
    private val cache = android.util.LruCache<String, List<Rec>>(3)
    private val excluded = HashMap<String, Set<String>>()
    // ٢٠ ديسمبر ٢٠٢٦ — الفشل كان بيتحوّل لقايمة فاضية، والشاشة كانت بتقول
    // «لا توجد أحاديث معروضة في هذا الكتاب» — يعني بتلوم المحتوى على ملف ناقص.
    // دلوقتي الفشل بيتسجّل، والشاشة بتفرّق بينه وبين كتاب مفيهوش أحاديث.
    private val failed = HashSet<String>()
    fun missing(id: String): Boolean = failed.contains(id)

    private fun key(kitab: String, number: Int, variant: Int) = "$kitab|$number|$variant"

    private fun exclusions(ctx: Context): Set<String> {
        excluded["all"]?.let { return it }
        val out = HashSet<String>()
        try {
            val js = JSONObject(ctx.assets.open("library2/flags.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
            for (k in listOf("removed_headings", "removed_notes", "cut_at_next_chapter")) {
                val a = js.optJSONArray(k) ?: continue
                for (i in 0 until a.length()) {
                    val o = a.optJSONObject(i) ?: continue
                    out.add(key(o.optString("kitab"), o.optInt("number"), o.optInt("variant", 1)))
                }
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
        excluded["all"] = out
        return out
    }

    fun records(ctx: Context, id: String): List<Rec> {
        cache.get(id)?.let { return it }
        val skip = exclusions(ctx)
        // ٢٠ ديسمبر ٢٠٢٦ — الأبواب وأرقام سنّة.كوم من `HadithMap` (مصدرها `daftari-data`).
        // السجلات في الحزمة `bab = null` لكل الـ٧٥٨٠، فالفهرس كان بيعرض «بلا باب» لكل كتاب بابي.
        val map = HadithMap.entries(ctx, id)
        var filledBab = 0
        val out = ArrayList<Rec>()
        try {
            val js = JSONObject(ctx.assets.open("library2/$id.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
            val arr = js.optJSONArray("records") ?: return emptyList()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val kitab = o.optString("kitab")
                val number = o.optInt("number")
                val variant = o.optInt("variant", 1)
                if (skip.contains(key(kitab, number, variant))) continue
                val note = o.optString("display_note").takeIf { it.isNotBlank() }
                val ownBab = o.optString("bab").takeIf { it.isNotBlank() && it != "null" }
                // ٢٠ ديسمبر ٢٠٢٦ — ترتيب المصدر: بيحدد ترتيب الأبواب في الفهرس.
                val ownSeq = o.optInt("seq", 0).takeIf { it > 0 }
                val mapBab = if (ownBab == null) map[number]?.bab else null
                if (ownBab == null && mapBab != null) filledBab++
                out.add(
                    Rec(
                        book = id,
                        kitab = kitab,
                        bab = ownBab ?: mapBab,
                        number = number,
                        variant = variant,
                        text = o.optString("text"),
                        displayNote = note,
                        seq = ownSeq
                    )
                )
            }
        } catch (e: Throwable) { CrashGuard.log(e); failed.add(id) }
        // ٢٣ ديسمبر ٢٠٢٦ — **رقم التغطية لازم يطلع من التشغيل مش من تقرير.** المدير عايز
        // `BAB_COVERAGE bukhari=7574/7580 muslim=7195/7360` بالحرف، ومعاه إثبات إن الترتيب
        // بـ`seq` مش بـ`bab_no`. الاتنين بقوا سطر واحد لكل كتاب.
        val covered = out.count { it.bab != null }
        android.util.Log.e(
            "HADITH_MAP",
            "book=" + id + " map_entries=" + map.size + " records=" + out.size + " babs_from_map=" + filledBab +
                " available=" + HadithMap.available(ctx, id)
        )
        android.util.Log.e(
            "BAB_COVERAGE",
            "book=" + id + " covered=" + covered + "/" + out.size + " order=seq"
        )
        // تحميل فاشل ما بيتخزّنش: لو الملف اتصلّح أو الحزمة نزلت، إعادة الفتح بتقرا تاني.
        if (!failed.contains(id)) cache.put(id, out)
        return out
    }

    /** الأبواب بترتيب ورودها، وعدد أحاديث كل باب */
    fun kitabs(ctx: Context, id: String): List<Pair<String, Int>> {
        val count = LinkedHashMap<String, Int>()
        val first = HashMap<String, Int>()
        for (r in records(ctx, id)) {
            count[r.kitab] = (count[r.kitab] ?: 0) + 1
            val f = first[r.kitab]
            if (f == null || r.number < f) first[r.kitab] = r.number
        }
        // ترتيب الكتاب الأصلي: أقل رقم حديث في الباب، مش ترتيب أبجدي
        return count.keys.sortedBy { first[it] ?: Int.MAX_VALUE }.map { it to (count[it] ?: 0) }
    }

    /** العدد المعروض فعلًا، محسوبًا من السجلات بعد الاستبعاد */
    fun displayCount(ctx: Context, id: String): Int = records(ctx, id).size
}
