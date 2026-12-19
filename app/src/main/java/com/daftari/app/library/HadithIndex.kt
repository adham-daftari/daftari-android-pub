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

    /** باب واحد وعدد أحاديثه. */
    data class Bab(val name: String, val count: Int)

    /** كتاب بابي (kitab) وأبوابه. */
    data class Kitab(val name: String, val total: Int, val babs: List<Bab>)

    /** كتاب كامل (البخاري/مسلم) وكتبه البابية. */
    data class Book(val id: String, val total: Int, val kitabs: List<Kitab>)

    /** يبني الفهرس مرتّبًا: كتاب ← كتاب بابي ← باب، والأعداد محسوبة من السجلات. */
    fun build(recs: List<Hadith2.Rec>): List<Book> =
        recs.groupBy { it.book }
            .toSortedMap()
            .map { (book, bookRecs) ->
                val kitabs = bookRecs.groupBy { it.kitab.trim().ifEmpty { NO_BAB } }
                    .toSortedMap()
                    .map { (kitab, kitabRecs) ->
                        val babs = kitabRecs
                            .groupBy { it.bab?.trim()?.takeIf { b -> b.isNotEmpty() } ?: NO_BAB }
                            .map { (name, rs) -> Bab(name, rs.size) }
                            .sortedWith(compareBy({ it.name == NO_BAB }, { it.name }))
                        Kitab(kitab, kitabRecs.size, babs)
                    }
                Book(book, bookRecs.size, kitabs)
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
