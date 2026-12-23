package com.daftari.app.build.quran

/**
 * QURAN-03 — من «ضغطة مطوّلة على كلمة» لحد «آية جاهزة للحفظ كاقتباس»، بلا أندرويد.
 *
 * ليه الملف ده موجود: الشاشة بتحفظ اقتباس بإدخال يدوي، والتحديد من المصحف مش موجود.
 * التوصيل نفسه في ملفات المصحف (شغل الباني)، لكن **القرار** اللي جواه هو ده:
 * ضغطة على إحداثي → كلمة → آية → نص. القرار ده قابل للقياس، وعشان كده هو هنا.
 *
 * تخطيط السطر عربي (من اليمين للشمال)، فالمسافة بتتقاس من **الحرف الأخير**:
 * الكلمة الأولى هي اللي على أقصى اليمين.
 */
object Qa003Select {

    data class WordRef(val line: Int, val index: Int, val aya: Int)

    /**
     * رقم الكلمة اللي تحت الإحداثي [x] في سطر عرضه الكلي [totalWidth] وعرض كل كلمة
     * في [widths] (بالترتيب من اليمين). `-1` = الضغطة على الفراغ جنب السطر.
     */
    fun wordAt(x: Float, widths: FloatArray, totalWidth: Float): Int {
        if (widths.isEmpty() || totalWidth <= 0f) return -1
        if (x < 0f || x > totalWidth) return -1
        val fromRight = totalWidth - x
        var acc = 0f
        for (i in widths.indices) {
            acc += widths[i].coerceAtLeast(0f)
            if (fromRight <= acc) return i
        }
        return -1
    }

    /** رقم الآية للكلمة، أو null لو الكلمة علامة/زخرفة (رقمها -1 في بيانات الصفحة). */
    fun ayaAt(pageAyahs: List<List<Int>>, line: Int, index: Int): Int? {
        val a = pageAyahs.getOrNull(line)?.getOrNull(index) ?: return null
        return if (a >= 1) a else null
    }

    /** نص الآية كامل من كلمات الصفحة (الكلمات موزّعة على سطور). */
    fun ayaText(pageWords: List<List<String>>, pageAyahs: List<List<Int>>, aya: Int): String {
        val out = ArrayList<String>()
        for (l in pageWords.indices) {
            val words = pageWords[l]
            val ayahs = pageAyahs.getOrNull(l) ?: continue
            for (i in words.indices) if (ayahs.getOrNull(i) == aya) out.add(words[i])
        }
        return out.joinToString(" ")
    }

    /**
     * تحديد من كلمة لكلمة (بأي اتجاه): نص الآيات الممتدة بينهم.
     * كلمة واحدة = آيتها بس. ضغطة على غير آية = نص فاضي (مفيش اقتباس من غير آية).
     */
    fun selection(pageWords: List<List<String>>, pageAyahs: List<List<Int>>, from: WordRef, to: WordRef): String {
        val a = from.aya
        val b = to.aya
        if (a < 1 || b < 1) return ""
        val lo = minOf(a, b)
        val hi = maxOf(a, b)
        val parts = ArrayList<String>()
        for (n in lo..hi) {
            val t = ayaText(pageWords, pageAyahs, n)
            if (t.isNotBlank()) parts.add(t)
        }
        return parts.joinToString(" ")
    }

    /** «سورة:آية» — المرجع اللي بيتحفظ مع الاقتباس. */
    fun ref(sura: Int, aya: Int): String = sura.toString() + ":" + aya

    /**
     * ٢٣ ديسمبر ٢٠٢٦ — تحقق واحد للموضع، بتستخدمه شاشة الاقتباسات (`Quran03`).
     * بيرجّع رسالة الخطأ، أو `null` لو الموضع صالح. السورة ١–١١٤ والآية ≥ ١.
     */
    fun validate(sura: Int, aya: Int): String? = when {
        sura !in 1..114 -> "السورة من 1 إلى 114."
        aya < 1 -> "رقم الآية لازم يكون 1 أو أكبر."
        else -> null
    }
}
