package com.daftari.app.library

/**
 * فهرس الأبواب والموضوعات (KNOW-37) — **متولّد من بيانات الحديث نفسها**، مش قائمة مكتوبة بإيد.
 *
 * الفهرس بيتحسب من `Hadith2.Rec` (كتاب · كتاب بابي · باب)، فلو البيانات اتغيرت الفهرس بيتغير
 * معاها. الباب اللي اسمه فاضي بيتسجّل في [NO_BAB] بدل ما يختفي، ومجموع أعداد الفهرس لازم
 * يساوي عدد السجلات — التست بيثبت الحاجتين.
 */
object HadithIndex {

    const val NO_BAB = "بلا باب"

    /**
     * ٢٠ ديسمبر ٢٠٢٦ — عنوان الباب اللي المصدر سايبه «باب» لوحده.
     * قرار صاحبه: **يتعرض، ويتكتب «بلا عنوان في المصدر»** — مش يختفي (٦ أحاديث بتختفي)
     * ومش يتألّه له عنوان. ده وصف للحالة مش عنوان مخترع.
     */
    const val BARE_BAB = "بلا عنوان في المصدر"

    private val TASHKEEL = Regex("[\u064B-\u065F\u0670\u06D6-\u06ED]")

    fun babLabel(name: String): String {
        val bare = TASHKEEL.replace(name, "").trim().trimEnd('.', '۔', ' ')
        return if (bare == "باب") BARE_BAB else name
    }

    /** باب واحد وعدد أحاديثه. */
    data class Bab(val name: String, val count: Int)

    /** كتاب بابي (kitab) وأبوابه. */
    data class Kitab(val name: String, val total: Int, val babs: List<Bab>)

    /** كتاب كامل (البخاري/مسلم) وكتبه البابية. */
    data class Book(val id: String, val total: Int, val kitabs: List<Kitab>)

    /** يبني الفهرس مرتّبًا: كتاب ← كتاب بابي ← باب، والأعداد محسوبة من السجلات. */
    fun build(recs: List<Hadith2.Rec>): List<Book> =
        // ٢٠ ديسمبر ٢٠٢٦ — الترتيب بترتيب `Hadith2.BOOKS` مش بأبجدية المعرّف الإنجليزي.
        // كان `toSortedMap()` على `id`، فالفهرس كان بيعرض: abudawud · bukhari · ibnmajah ·
        // malik · muslim · nasai — يعني البخاري مش الأول. ده ترتيب داخلي بان للمستخدم.
        recs.groupBy { it.book }
            .toList()
            .sortedBy { (id, _) -> Hadith2.BOOKS.indexOf(id).let { if (it < 0) Int.MAX_VALUE else it } }
            .map { (book, bookRecs) ->
                // ٢٠ ديسمبر ٢٠٢٦ — الترتيب بترتيب المصدر مش أبجديًا.
                // كان: الكتب البابية بـ`toSortedMap()` والأبواب بـ`compareBy { it.name }` —
                // يعني الفهرس كان بيرتّب عربي أبجديًا، والقرآن مش مرتّب كده. الأبواب بقت
                // بـ[Hadith2.Rec.seq] (ترتيب الحديث في المصدر)، والكتب البابية بترتيب ورودها.
                val kitabs = bookRecs.groupBy { it.kitab.trim().ifEmpty { NO_BAB } }
                    .map { (kitab, kitabRecs) -> Kitab(kitab, kitabRecs.size, babsOf(kitabRecs)) }
                Book(book, bookRecs.size, kitabs)
            }

    /**
     * أبواب كتاب بابي واحد مرتّبة بترتيب المصدر.
     * المفتاح = أول `seq` بيظهر فيه الباب؛ ولو السجل بلا `seq` (٦ بخاري · ١٦٥ مسلم)
     * بياخد أول رقم بعد جاره، فيفضل ملاصق لمكانه بدل ما ينطّ لآخر الكتاب.
     */
    private fun babsOf(recs: List<Hadith2.Rec>): List<Bab> {
        val order = LinkedHashMap<String, Int>()
        val counts = LinkedHashMap<String, Int>()
        var lastSeq = 0
        for (r in recs) {
            val name = r.bab?.trim()?.takeIf { b -> b.isNotEmpty() } ?: NO_BAB
            val s = r.seq
            if (s != null && s > lastSeq) lastSeq = s
            if (!order.containsKey(name)) order[name] = s ?: (lastSeq + 1)
            counts[name] = (counts[name] ?: 0) + 1
        }
        return counts.map { (name, c) -> Bab(name, c) }
            .sortedWith(compareBy({ it.name == NO_BAB }, { order[it.name] ?: 0 }, { it.name }))
    }

    /** مجموع الأحاديث في الفهرس — لازم يساوي عدد السجلات المدخلة. */
    fun total(index: List<Book>): Int = index.sumOf { b -> b.kitabs.sumOf { it.total } }

    /** أبواب كتاب واحد بترتيب كتبه البابية. */
    fun babsOf(index: List<Book>, book: String): List<Bab> =
        index.firstOrNull { it.id == book }?.kitabs?.flatMap { it.babs } ?: emptyList()

    /** كل الأبواب المتكررة باسم واحد في كتاب واحد — للتشخيص، مش للعرض. */
    fun duplicateBabNames(index: List<Book>): List<Pair<String, String>> =
        index.flatMap { b ->
            b.kitabs.flatMap { k -> k.babs.map { k.name to it.name } }
        }.groupBy { it }.filterValues { it.size > 1 }.keys.map { it }
}
