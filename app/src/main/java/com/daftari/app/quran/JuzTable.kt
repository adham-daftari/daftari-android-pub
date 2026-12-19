package com.daftari.app.quran

/** حدود الأجزاء الثلاثين — مصدرها api.alquran.cloud (بيانات Tanzil)، اتُّحقق منها يوم البناء. */
object JuzTable {
    // (الجزء، السورة، الآية) لبداية كل جزء
    val STARTS = listOf(
        Triple(1, 1, 1), Triple(2, 2, 142), Triple(3, 2, 253), Triple(4, 3, 93),
        Triple(5, 4, 24), Triple(6, 4, 148), Triple(7, 5, 82), Triple(8, 6, 111),
        Triple(9, 7, 88), Triple(10, 8, 41), Triple(11, 9, 93), Triple(12, 11, 6),
        Triple(13, 12, 53), Triple(14, 15, 1), Triple(15, 17, 1), Triple(16, 18, 75),
        Triple(17, 21, 1), Triple(18, 23, 1), Triple(19, 25, 21), Triple(20, 27, 56),
        Triple(21, 29, 46), Triple(22, 33, 31), Triple(23, 36, 28), Triple(24, 39, 32),
        Triple(25, 41, 47), Triple(26, 46, 1), Triple(27, 51, 31), Triple(28, 58, 1),
        Triple(29, 67, 1), Triple(30, 78, 1)
    )
    fun start(juz: Int): Pair<Int, Int> { val t = STARTS[juz - 1]; return t.second to t.third }
    fun juzOf(sura: Int, ayah: Int): Int {
        var j = 1
        for (t in STARTS) if (sura > t.second || (sura == t.second && ayah >= t.third)) j = t.first
        return j
    }
}
