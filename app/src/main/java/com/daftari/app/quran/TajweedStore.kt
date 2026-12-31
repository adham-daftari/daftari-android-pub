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
    data class TajAyah(val text: String, val spans: List<Span>, val basmala: Boolean = false)

    // مفتاح الألوان الرسمي
    val RULES: Map<Char, Pair<String, Int>> = mapOf(
        'h' to ("همزة الوصل" to AppColors.c_tj_silent),
        's' to ("حرف ساكن (لا ينطق)" to AppColors.c_tj_silent),
        'l' to ("اللام الشمسية" to AppColors.c_tj_silent),
        'n' to ("مد طبيعي (حركتان)" to AppColors.c_tj_madd),
        'p' to ("مد جائز (2/4/6)" to AppColors.c_tj_madd),
        'm' to ("مد لازم (6 حركات)" to AppColors.c_tj_madd),
        'q' to ("قلقلة" to AppColors.c_tj_qalaqah),
        'o' to ("مد واجب (4-5)" to AppColors.c_tj_madd),
        'c' to ("إخفاء شفوي" to AppColors.c_tj_ikhafaSh),
        'f' to ("إخفاء" to AppColors.c_tj_ikhafa),
        'w' to ("إدغام شفوي" to AppColors.c_tj_idgham),
        'i' to ("إقلاب" to AppColors.c_tj_iqlab),
        'a' to ("إدغام بغنة" to AppColors.c_tj_idgham),
        'u' to ("إدغام بغير غنة" to AppColors.c_tj_idgham),
        'd' to ("إدغام متجانسين" to AppColors.c_tj_idghamMut),
        'b' to ("إدغام متقاربين" to AppColors.c_tj_idghamMut),
        'g' to ("غنة (حركتان)" to AppColors.c_tj_ghunnah)
    )

    private const val AYAH_COUNTS = "7,286,200,176,120,165,206,75,129,109,123,111,43,52,99,128,111,110,98,135,112,78,118,64,77,227,93,88,69,60,34,30,73,54,45,83,182,88,75,85,54,53,89,59,37,35,38,29,18,45,60,49,62,55,78,96,29,22,24,13,14,11,11,18,12,12,30,52,52,44,28,28,20,56,40,31,50,40,46,42,29,19,36,25,22,17,19,26,30,20,15,21,11,8,8,19,5,8,8,11,11,8,3,9,5,4,7,3,6,3,5,4,5,6"
    private val counts = AYAH_COUNTS.split(",").map { it.toInt() }

    /**
     * ٢١ ديسمبر ٢٠٢٦ — المصدر بقى `quran-tajweed/quran-uthmani-tajweed.json` (٦٢٣٦ آية ·
     * ١٧ فئة · من quran.com API v4) بدل `tajweed_hafs.txt`.
     *
     * **القياس قبل التحويل**: مقارنة مجموعة الفئات لكل آية في الملفين = **٠ آية مختلفة
     * من ٦٢٣٦**. يعني ده تغيير صيغة مش تغيير حكم — والألوان هتفضل زي ما هي بالظبط،
     * لأن أسماء الفئات الـ١٧ واحدة في الاتنين، وبنترجمها لنفس حروف المفتاح القديم.
     */
    private val CLASS_TO_RULE: Map<String, Char> = mapOf(
        "ham_wasl" to 'h', "slnt" to 's', "laam_shamsiyah" to 'l',
        "madda_normal" to 'n', "madda_permissible" to 'p', "madda_necessary" to 'm',
        "qalaqah" to 'q', "madda_obligatory" to 'o', "ikhafa_shafawi" to 'c',
        "ikhafa" to 'f', "idgham_shafawi" to 'w', "iqlab" to 'i',
        "idgham_ghunnah" to 'a', "idgham_wo_ghunnah" to 'u',
        "idgham_mutajanisayn" to 'd', "idgham_mutaqaribayn" to 'b', "ghunnah" to 'g'
    )

    /** فكّ وسم `<tajweed class=x>` إلى نص نضيف + إزاحات. الوسم نفسه مش جزء من النص. */
    fun parseTagged(tagged: String): TajAyah {
        val sb = StringBuilder(tagged.length)
        val spans = ArrayList<Span>()
        var i = 0
        var openClass: Char? = null
        var openAt = 0
        while (i < tagged.length) {
            if (tagged.startsWith("<tajweed class=", i)) {
                val end = tagged.indexOf('>', i)
                if (end < 0) { sb.append(tagged, i, tagged.length); break }
                val cls = tagged.substring(i + 15, end).trim().trim('"', '\'')
                openClass = CLASS_TO_RULE[cls]
                openAt = sb.length
                i = end + 1
            } else if (tagged.startsWith("</tajweed>", i)) {
                val r = openClass
                if (r != null && sb.length > openAt) spans.add(Span(r, openAt, sb.length))
                openClass = null
                i += 10
            } else if (tagged[i] == '\u200c' || tagged[i] == '\u200d') {
                // ٢٧ ديسمبر ٢٠٢٦ — **ZWNJ/ZWJ بتقطّع الحروف.** نص quran.com فيه
                // `\u200c` بعد علامة الوقف، والخط بيرسمها فاصل يمنع اتصال الحرف
                // اللي بعدها — اللقطة طلعت فيها كلمات متقطعة حرف حرف. بنشيلها وهي
                // بتتبني، فإزاحات الـspans بتفضل صح لأننا مش بنزحزح النص بعدين.
                i++
            } else { sb.append(tagged[i]); i++ }
        }
        return TajAyah(sb.toString(), spans)
    }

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
    @Volatile private var ayahs: Array<TajAyah>? = null
    private val suraCache = HashMap<Int, List<TajAyah>>()

    /**
     * الملف الجديد: كائن JSON فيه `ayahs` بمفاتيح «سورة:آية»، والآية نص فيه وسوم
     * `<tajweed class=…>`. بنقراه مرة واحدة ونفكّ الوسوم لـ`TajAyah`.
     * لو الملف مش موجود: مصفوفة فاضية وبيتسجل — التجويد يختفي والشاشة ما تقعش.
     */
    private fun allAyahs(ctx: Context): Array<TajAyah> = ayahs ?: synchronized(this) {
        ayahs ?: (try {
            val raw = ctx.assets.open("quran-tajweed/quran-uthmani-tajweed.json")
                .bufferedReader(Charsets.UTF_8).use { it.readText() }
            val js = org.json.JSONObject(raw).getJSONObject("ayahs")
            val out = ArrayList<TajAyah>(TOTAL)
            for (s in 1..114) for (a in 1..counts[s - 1]) {
                val tagged = js.optString("$s:$a", "")
                out.add(if (tagged.isEmpty()) TajAyah("", emptyList()) else parseTagged(tagged))
            }
            out.toTypedArray()
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e); emptyArray<TajAyah>() }).also { ayahs = it }
    }

    /**
     * ٢٤ ديسمبر ٢٠٢٦ — آية واحدة بعلاماتها. محتاجة لقارئ الكتب: بيعرض آية مقتبسة
     * جوّه متن الكتاب بنفس نص المصحف وعلاماته، مش بنص محسوب من عنده.
     * [basmala] بتقول إن نص الآية شايل البسملة في أوله، عشان القارئ ما يضيفهاش
     * لكتاب ما كتبهاش.
     */
    fun ayah(ctx: Context, suraNum: Int, ayahNum: Int): TajAyah? {
        val list = sura(ctx, suraNum)
        if (ayahNum < 1 || ayahNum > list.size) return null
        val a = list[ayahNum - 1]
        if (a.text.isEmpty()) return null
        return a.copy(basmala = startsWithBasmala(a.text))
    }

    private val BASMALA_WORDS = arrayOf("بسم", "الله", "الرحمن", "الرحيم")

    private fun startsWithBasmala(text: String): Boolean {
        var i = 0
        var w = 0
        val sb = StringBuilder()
        while (i < text.length && w < 4) {
            val ch = text[i]
            val c = ch.code
            val skip = (c in 0x0610..0x061A) || (c in 0x064B..0x065F) || c == 0x0670 ||
                c == 0x0640 || (c in 0x06D6..0x06ED)
            if (skip) { i++; continue }
            if (ch.isWhitespace()) {
                if (sb.isNotEmpty()) {
                    if (!matchBasmalaWord(sb.toString(), w)) return false
                    sb.setLength(0); w++
                }
                i++; continue
            }
            sb.append(foldChar(ch)); i++
        }
        if (w < 4 && sb.isNotEmpty()) { if (!matchBasmalaWord(sb.toString(), w)) return false; w++ }
        return w >= 4
    }

    private fun foldChar(ch: Char): Char = when (ch) {
        'أ', 'إ', 'آ', 'ٱ', 'ٲ', 'ٳ' -> 'ا'
        'ى', 'ی' -> 'ي'
        'ة', 'ۀ' -> 'ه'
        else -> ch
    }

    private fun matchBasmalaWord(w: String, idx: Int): Boolean =
        idx in BASMALA_WORDS.indices && w == BASMALA_WORDS[idx]

    fun sura(ctx: Context, suraNum: Int): List<TajAyah> = synchronized(this) {
        suraCache[suraNum] ?: run {
            val all = allAyahs(ctx)
            var offset = 0
            for (i in 0 until suraNum - 1) offset += counts[i]
            val n = counts[suraNum - 1]
            if (all.size < offset + n) { suraCache[suraNum] = emptyList(); return@synchronized emptyList() }
            all.copyOfRange(offset, offset + n).toList().also { suraCache[suraNum] = it }
        }
    }
}
