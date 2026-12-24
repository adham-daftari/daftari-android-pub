package com.daftari.app.library

import android.content.Context
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan
import com.daftari.app.CrashGuard
import com.daftari.app.R
import com.daftari.app.quran.QuranDb

/**
 * ٢٠٢٦/١٢/٢٠ — نوع نص الكتاب: آية · حديث · متن، واللون من النوع مش من شكل السطر.
 *
 * **المصدر الوحيد للآية هو `quran.db`** (جدول `ayahs`): مفيش آية مكتوبة بالإيد ولا
 * نص محفوظ في ملف الكتاب. المقارنة على نص **مُطبَّع** (بلا تشكيل ولا علامات ولا فروق
 * همزات/ياء) عشان الكتاب بيكتب الآية أحيانًا بلا تشكيل.
 *
 * اللي مش معروف نوعه بياخد **لون المتن** — مفيش لون عشوائي.
 */
object TextKinds {

    enum class Kind { AYAH, HADITH, MATN }

    private val PROPHET_FORMS = arrayOf(
        "صلى الله عليه وسلم", "ﷺ", "صلي الله عليه وسلم", "عليه الصلاة والسلام")

    private val HADITH_MARKS = arrayOf(
        "قال رسول الله", "حدثنا", "حدثني", "أخبرنا", "عن النبي", "أن رسول الله",
        "رواه البخاري", "رواه مسلم", "أخرجه", "رضي الله عنه")

    private const val MIN_KEY = 24

    @Volatile private var byPrefix: HashMap<String, MutableList<IntArray>>? = null

    private fun index(ctx: Context): HashMap<String, MutableList<IntArray>> {
        byPrefix?.let { return it }
        synchronized(this) {
            byPrefix?.let { return it }
            val m = HashMap<String, MutableList<IntArray>>(8192)
            try {
                QuranDb.get(ctx).rawQuery("SELECT sura, ayah, text FROM ayahs", null).use { c ->
                    while (c.moveToNext()) {
                        val s = c.getString(0)?.toIntOrNull() ?: continue
                        val a = c.getString(1)?.toIntOrNull() ?: continue
                        val t = c.getString(2) ?: continue
                        val n = normalize(t)
                        if (n.length < MIN_KEY) continue
                        m.getOrPut(n.substring(0, MIN_KEY)) { ArrayList(2) }.add(intArrayOf(s, a, n.length))
                    }
                }
            } catch (e: Throwable) { CrashGuard.log(e) }
            byPrefix = m
            return m
        }
    }

    private fun isMark(ch: Char): Boolean {
        val c = ch.code
        return (c in 0x0610..0x061A) || (c in 0x064B..0x065F) || c == 0x0670 ||
            (c in 0x06D6..0x06ED) || c == 0x0640
    }

    private fun fold(ch: Char): Char = when (ch) {
        'أ', 'إ', 'آ', 'ٱ', 'ٲ', 'ٳ' -> 'ا'
        'ى', 'ي' -> 'ي'
        'ؤ' -> 'و'
        'ئ' -> 'ي'
        'ة' -> 'ه'
        else -> ch
    }

    /** تطبيع + خريطة رجوع لمواضع النص الأصلي. */
    fun normalizeWithMap(s: String): Pair<String, IntArray> {
        val sb = StringBuilder(s.length)
        val map = IntArray(s.length)
        var k = 0
        for (i in s.indices) {
            val ch = s[i]
            if (isMark(ch)) continue
            if (ch.isWhitespace()) {
                if (k > 0 && sb[k - 1] == ' ') continue
                sb.append(' '); map[k] = i; k++
                continue
            }
            sb.append(fold(ch)); map[k] = i; k++
        }
        var end = k
        while (end > 0 && sb[end - 1] == ' ') end--
        return sb.substring(0, end) to map.copyOf(k)
    }

    fun normalize(s: String): String = normalizeWithMap(s).first

    fun kindOf(ctx: Context, text: String): Kind {
        val (n, _) = normalizeWithMap(text)
        if (n.isEmpty()) return Kind.MATN
        val hit = index(ctx)[n.take(MIN_KEY)]
        if (hit != null) for (h in hit) if (h[2] == n.length) return Kind.AYAH
        for (m in HADITH_MARKS) if (n.contains(m)) return Kind.HADITH
        return Kind.MATN
    }

    /**
     * النص بصبغة الأنواع: الآية اللي جوّه الحديث أو المتن بتتلوّن بلون الآية،
     * واسم النبي ﷺ بلونه. الباقي بيفضل بلون الأساس اللي الشاشة حاطّاه.
     */
    fun marked(ctx: Context, text: String, baseColor: Int): CharSequence {
        val (n, map) = normalizeWithMap(text)
        if (n.isEmpty() || map.isEmpty()) return text
        val sb = SpannableStringBuilder(text)
        val ayah = ctx.getColor(R.color.reader_ayah)
        val idx = index(ctx)
        var ayahSpans = 0
        var i = 0
        while (i <= n.length - MIN_KEY) {
            val cands = idx[n.substring(i, i + MIN_KEY)]
            if (cands == null) { i++; continue }
            var best = -1
            for (h in cands) {
                val len = h[2]
                if (i + len <= n.length && len > best) best = len
            }
            if (best > 0) {
                val from = map[i]
                val last = (i + best - 1).coerceAtMost(map.size - 1)
                val to = (map[last] + 1).coerceAtMost(text.length)
                sb.setSpan(ForegroundColorSpan(ayah), from, to, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                ayahSpans++
                i += best
            } else i++
        }
        val prophet = ctx.getColor(R.color.reader_prophet)
        var prophetSpans = 0
        for (f in PROPHET_FORMS) {
            var at = text.indexOf(f)
            while (at >= 0) {
                sb.setSpan(ForegroundColorSpan(prophet), at, at + f.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                prophetSpans++
                at = text.indexOf(f, at + f.length)
            }
        }
        // ٢٤ ديسمبر ٢٠٢٦ — **عداد اللون نفسه، في اللوج مش في الصورة.**
        // لقطة الطحاوية طلعت كلها بلون واحد (`#0A1224` للحرفين) وصفر بكسل أزرق،
        // ومحدش يعرف من الصورة إذا كان السبب إن `quran.db` مش مقروء ولا إن المطابقة
        // فشلت. السطر ده بيقول العدد الحقيقي: آيات اتلوّنت + حجم فهرس الآيات.
        // **العدّ منفصل:** لو جمعت الاتنين في رقم واحد، `spans=3` ممكن تكون ٣ أسماء نبي
        // وصفر آيات، وأنا أقراها «التلوين شغال». الرقم اللي بيحكم على الآيات لازم يكون الآيات بس.
        android.util.Log.i("READER_MARKS", "ayah=" + ayahSpans + " prophet=" + prophetSpans +
            " idx=" + idx.size + " textlen=" + text.length)
        return sb
    }
}
