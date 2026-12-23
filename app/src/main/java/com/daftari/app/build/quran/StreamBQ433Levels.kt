package com.daftari.app.build.quran

/**
 * ٢٣ ديسمبر ٢٠٢٦ — مستويات التعلّم (`Quran433`).
 *
 * الشاشة كانت بتعرض «محاولات» و«صح» كأرقام خام، ومفيش دقة محسوبة، والخيارات كانت
 * بتتولد بـ`(probe + k*7) % size` من غير أي ضمان إنها مختلفة عن الإجابة الصح
 * ولا عن بعضها. الوحدة دي بتضمن التلاتة (مختلفة، وجوّه الحدود) وبتطلع الدقة.
 */
object Qa433Levels {

    /** دقة ٠–١٠٠ — بلا قسمة على صفر. */
    fun accuracy(correct: Int, attempts: Int): Int =
        if (attempts <= 0) 0 else (correct.coerceIn(0, attempts) * 100 / attempts)

    fun accuracyLabel(correct: Int, attempts: Int): String =
        if (attempts <= 0) "لسه" else accuracy(correct, attempts).toString() + "%"

    /**
     * فهارس الاختيارات الغلط: [count] فهرس مختلف عن [probe] وعن بعضه، جوّه ٠..[size].
     * لو [size] صغير ومايكفيش، بيرجّع اللي يقدر عليه بلا تكرار.
     */
    fun distractors(probe: Int, size: Int, count: Int = 2, step: Int = 7): List<Int> {
        if (size <= 1) return emptyList()
        val out = ArrayList<Int>()
        var k = 1
        while (out.size < count && k <= size * 2) {
            val idx = ((probe + k * step) % size + size) % size
            if (idx != probe && !out.contains(idx)) out.add(idx)
            k++
        }
        return out
    }

    /** الاختيارات كلها: الصح + الغلط، بترتيب ثابت مش عشوائي (الاختبار محتاج يبقى مقيس). */
    fun options(probe: Int, size: Int, count: Int = 2): List<Int> =
        listOf(probe) + distractors(probe, size, count)

    fun nextProbe(probe: Int, size: Int): Int = if (size <= 0) 0 else (probe + 1) % size
}
