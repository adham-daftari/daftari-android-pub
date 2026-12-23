package com.daftari.app.build.quran

/**
 * ٢٣ ديسمبر ٢٠٢٦ — ألغاز الكلمات (`Quran466`).
 *
 * العيب المقيس: `Qa466.grid` بترجّع الشبكة بس. يعني **المستخدم بيشوف حروف مش عارف
 * يدوّر على إيه**، والكلمات اللي فشلت في التركيب (بعد ٤٠ محاولة) بتختفي بصمت —
 * فالشبكة ممكن تكون ناقصة كلمة والمستخدم يفضل يدوّر عليها.
 *
 * الوحدة دي بترجّع الشبكة + الكلمات اللي اتركبت + اللي ما اتركبتش، عشان الشاشة
 * تقول الاتنين.
 */
object Qa466Puzzle {

    data class Puzzle(
        val grid: Array<Array<Char>>,
        val placed: List<String>,
        val skipped: List<String>,
        val size: Int
    ) {
        /** الكلمة موجودة في الشبكة فعلًا؟ (بحث أفقي أو رأسي — الشبكة صغيرة.) */
        fun contains(word: String): Boolean {
            if (word.isEmpty() || word.length > size) return false
            for (r in 0 until size) {
                val row = (0 until size).map { grid[r][it] }.joinToString("")
                if (row.contains(word) || row.reversed().contains(word)) return true
            }
            for (c in 0 until size) {
                val col = (0 until size).map { grid[it][c] }.joinToString("")
                if (col.contains(word) || col.reversed().contains(word)) return true
            }
            return false
        }
    }

    /** نفس بذرة `Qa466.grid` لكن مع تسجيل اللي اتركب واللي ما اتركبش. */
    fun build(words: List<String>, size: Int, seed: Long): Puzzle {
        val sz = size.coerceAtLeast(2)
        val g = Array(sz) { Array(sz) { ' ' } }
        val rnd = java.util.Random(seed)
        val placed = ArrayList<String>()
        val skipped = ArrayList<String>()
        for (raw in words) {
            val w = raw.trim()
            if (w.isEmpty()) continue
            if (w.length > sz) { skipped.add(w); continue }
            var ok = false
            var tries = 0
            while (!ok && tries < 40) {
                tries++
                val horiz = rnd.nextBoolean()
                val r = rnd.nextInt(if (horiz) sz else sz - w.length + 1)
                val cIdx = rnd.nextInt(if (horiz) sz - w.length + 1 else sz)
                var fits = true
                for (i in w.indices) {
                    val rr = if (horiz) r else r + i
                    val cc = if (horiz) cIdx + i else cIdx
                    if (rr >= sz || cc >= sz) { fits = false; break }
                    val cur = g[rr][cc]
                    if (cur != ' ' && cur != w[i]) { fits = false; break }
                }
                if (fits) {
                    for (i in w.indices) {
                        val rr = if (horiz) r else r + i
                        val cc = if (horiz) cIdx + i else cIdx
                        g[rr][cc] = w[i]
                    }
                    ok = true
                }
            }
            if (ok) placed.add(w) else skipped.add(w)
        }
        val filler = "ابتثجحخدذرزسشصضطظعغفقكلمنهوي"
        for (r in 0 until sz) for (c in 0 until sz) if (g[r][c] == ' ') g[r][c] = filler[rnd.nextInt(filler.length)]
        return Puzzle(g, placed, skipped, sz)
    }
}
