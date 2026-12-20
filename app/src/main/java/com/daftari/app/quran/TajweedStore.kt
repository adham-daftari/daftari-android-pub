package com.daftari.app.quran

import com.daftari.app.ui.design.AppColors
import com.daftari.app.R
import android.content.Context

/**
 * مصحف التجويد الملون (حفص عن عاصم).
 * المصدر: نص Tanzil نسخة التجويد (CC BY 3.0) عبر مرآة GlobalQuran (Apache 2.0).
 * تطابق حروف النص مع نسخة Tanzil العثمانية المشحونة في التطبيق (فروق رسوم Unicode فقط).
 * مفتاح الألوان: الدليل الرسمي alquran.cloud/tajweed-guide.
 */
object TajweedStore {
    data class Span(val rule: Char, val start: Int, val end: Int)
    data class TajAyah(val text: String, val spans: List<Span>)

    // مفتاح الألوان الرسمي
    val RULES: Map<Char, Pair<String, Int>> = mapOf(
        'h' to ("همزة الوصل" to AppColors.c_aaaaaa),
        's' to ("حرف ساكن (لا ينطق)" to AppColors.c_aaaaaa),
        'l' to ("اللام الشمسية" to AppColors.c_aaaaaa),
        'n' to ("مد طبيعي (حركتان)" to AppColors.c_537fff),
        'p' to ("مد جائز (2/4/6)" to AppColors.c_4050ff),
        'm' to ("مد لازم (6 حركات)" to AppColors.c_000ebc),
        'q' to ("قلقلة" to AppColors.c_dd0008),
        'o' to ("مد واجب (4-5)" to AppColors.c_2144c1),
        'c' to ("إخفاء شفوي" to AppColors.c_d500b7),
        'f' to ("إخفاء" to AppColors.c_9400a8),
        'w' to ("إدغام شفوي" to AppColors.c_58b800),
        'i' to ("إقلاب" to AppColors.c_26bffd),
        'a' to ("إدغام بغنة" to AppColors.c_169777),
        'u' to ("إدغام بغير غنة" to AppColors.c_169200),
        'd' to ("إدغام متجانسين" to AppColors.c_a1a1a1),
        'b' to ("إدغام متقاربين" to AppColors.c_a1a1a1),
        'g' to ("غنة (حركتان)" to AppColors.c_ff7e1e)
    )

    private const val AYAH_COUNTS = "7,286,200,176,120,165,206,75,129,109,123,111,43,52,99,128,111,110,98,135,112,78,118,64,77,227,93,88,69,60,34,30,73,54,45,83,182,88,75,85,54,53,89,59,37,35,38,29,18,45,60,49,62,55,78,96,29,22,24,13,14,11,11,18,12,12,30,52,52,44,28,28,20,56,40,31,50,40,46,42,29,19,36,25,22,17,19,26,30,20,15,21,11,8,8,19,5,8,8,11,11,8,3,9,5,4,7,3,6,3,5,4,5,6"
    private val counts = AYAH_COUNTS.split(",").map { it.toInt() }

    fun parseLine(line: String): TajAyah {
        val tab = line.indexOf('\t')
        val text = if (tab >= 0) line.substring(0, tab) else line
        val spans = ArrayList<Span>()
        if (tab >= 0) for (tok in line.substring(tab + 1).split(',')) {
            if (tok.length < 5) continue
            val colon = tok.indexOf(':'); val dash = tok.indexOf('-')
            if (colon != 1 || dash <= colon) continue
            val a = tok.substring(colon + 1, dash).toIntOrNull() ?: continue
            val b = tok.substring(dash + 1).toIntOrNull() ?: continue
            if (b > a && b <= text.length) spans.add(Span(tok[0], a, b))
        }
        return TajAyah(text, spans)
    }
    /** من رقم الآية العام (من ٠) إلى (سورة، آية) */
    fun locate(global: Int): Pair<Int, Int> {
        var g = global
        for (i in counts.indices) { if (g < counts[i]) return (i + 1) to (g + 1); g -= counts[i] }
        return 114 to counts[113]
    }
    val TOTAL get() = counts.sum()
    @Volatile private var lines: Array<String>? = null
    private val suraCache = HashMap<Int, List<TajAyah>>()

    private fun allLines(ctx: Context): Array<String> = lines ?: synchronized(this) {
        // ٢٠ ديسمبر ٢٠٢٦ — assets.open بلا catch = كراش لو الملف مش في النسخة دي.
        // الفشل بيرجع مصفوفة فاضية وبيتسجل، فالتجويد بيختفي بدل ما الشاشة تقع.
        lines ?: (try {
            ctx.assets.open("tajweed_hafs.txt").bufferedReader(Charsets.UTF_8).use { it.readLines() }.toTypedArray()
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e); emptyArray<String>() }).also { lines = it }
    }

    fun sura(ctx: Context, suraNum: Int): List<TajAyah> = synchronized(this) {
        suraCache[suraNum] ?: run {
            val all = allLines(ctx)
            var offset = 0
            for (i in 0 until suraNum - 1) offset += counts[i]
            val n = counts[suraNum - 1]
            val out = ArrayList<TajAyah>(n)
            for (k in 0 until n) {
                val line = all[offset + k]
                val tab = line.indexOf('\t')
                val text = if (tab >= 0) line.substring(0, tab) else line
                val spans = ArrayList<Span>()
                if (tab >= 0) {
                    for (tok in line.substring(tab + 1).split(',')) {
                        if (tok.length < 5) continue
                        val colon = tok.indexOf(':'); val dash = tok.indexOf('-')
                        if (colon != 1 || dash <= colon) continue
                        spans.add(Span(tok[0], tok.substring(colon + 1, dash).toInt(), tok.substring(dash + 1).toInt()))
                    }
                }
                out.add(TajAyah(text, spans))
            }
            out.also { suraCache[suraNum] = it }
        }
    }
}
