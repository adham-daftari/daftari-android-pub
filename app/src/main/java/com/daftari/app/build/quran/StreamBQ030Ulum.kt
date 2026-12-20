package com.daftari.app.build.quran

/**
 * ITM-0030 — تصفية «علوم الآية» بلا أندرويد.
 *
 * ليه الملف ده موجود: الشاشة بتعرض خمسة أبواب وبتقول «محتاج مصدر» للسطر اللي بلا
 * مصدر. القاعدة دي (السطر بلا مصدر ما بيتعرضش كمعتمد) كانت جوّه الشاشة بلا قياس.
 */
object Qa030Ulum {

    /** الأبواب الخمسة بمفاتيحها — المفتاح الغلط ما بيدخلش أي باب. */
    val KEYS = listOf("gharib", "asbab", "makki", "nasikh", "waqf")

    data class Row(val key: String, val text: String, val source: String)

    fun validKey(key: String): Boolean = KEYS.contains(key.trim().lowercase())

    /** مواضع صفوف باب واحد في القايمة الأصلية — الشاشة بتستخدمها عشان تحافظ على ترتيبها. */
    fun byKeyIndex(rows: List<Row>, key: String): List<Int> {
        val k = key.trim().lowercase()
        if (!validKey(k)) return emptyList()
        val out = ArrayList<Int>()
        for (i in rows.indices) if (rows[i].key.trim().lowercase() == k) out.add(i)
        return out
    }

    /** صفوف باب واحد، ومفتاح غير معروف = قايمة فاضية (مش كل الصفوف). */
    fun byKey(rows: List<Row>, key: String): List<Row> = byKeyIndex(rows, key).map { rows[it] }

    /** الصفوف الموثّقة بس — دي اللي تتعدّ «بمصدر مكتوب». */
    fun sourced(rows: List<Row>): List<Row> = rows.filter { it.source.isNotBlank() }

    fun sourcedCount(rows: List<Row>): Int = sourced(rows).size

    /** كل الأبواب بصفوفها الموثّقة، بنفس ترتيب [KEYS]. */
    fun board(rows: List<Row>): List<Pair<String, List<Row>>> =
        KEYS.map { it to sourced(byKey(rows, it)) }
}
