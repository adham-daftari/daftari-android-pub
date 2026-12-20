package com.daftari.app.build.quran

/**
 * ITM-0280 — مقتطف نتيجة بحث الحديث بلا أندرويد.
 *
 * ليه الملف ده موجود: النتيجة كانت بتتعرض كنص الحديث كامل، فالباحث بيدوّر بعينه على
 * الكلمة اللي كتبها في نص طويل. المقتطف بيوريه الكلمة في سياقها: [window] كلمة
 * حواليها، و«…» على الطرف اللي اتقصّ.
 */
object Qa280Search {

    fun normalize(query: String): String = query.trim().replace(Regex("\\s+"), " ")

    /**
     * مقتطف حوالي أول ظهور لـ[query] (بمقارنة بسيطة بلا تشكيل)، بعدد [window] كلمة
     * على كل جنب. مفيش مطابقة → أول [window*2] كلمة. استعلام فاضي → نص فاضي.
     */
    fun snippet(text: String, query: String, window: Int = 8): String {
        val q = normalize(query)
        if (q.isEmpty()) return ""
        val words = text.split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty()) return ""
        val bare = Qa078Words.bare(q)
        var at = -1
        for (i in words.indices) {
            if (Qa078Words.bare(words[i]).contains(bare)) { at = i; break }
        }
        if (at < 0) return words.take((window * 2).coerceAtLeast(1)).joinToString(" ")
        val w = window.coerceAtLeast(0)
        val from = (at - w).coerceAtLeast(0)
        val to = (at + w).coerceAtMost(words.size - 1)
        val body = words.subList(from, to + 1).joinToString(" ")
        val head = if (from > 0) "… " else ""
        val tail = if (to < words.size - 1) " …" else ""
        return head + body + tail
    }
}
