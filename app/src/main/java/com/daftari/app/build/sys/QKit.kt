package com.daftari.app.build.sys

import android.content.Context
import com.daftari.app.quran.QuranDb

/**
 * عدة بنود القرآن في الباب: قراءة من `quran.db` بس.
 *
 * **قاعدة:** النص المعروض دايمًا من `QuranDb.ayahs` زي ما هو (بتشكيله). تجريد التشكيل
 * بيحصل في نسخة منفصلة للحساب والبحث بس، وما بيترجعش للشاشة كنص آية.
 */
object QKit {

    class Ayah(val sura: Int, val ayah: Int, val text: String) {
        val suraName: String get() = QuranDb.SURA_NAMES.getOrNull(sura - 1) ?: ("سورة " + sura)
    }

    /** قاعدة المصحف موجودة في الحزمة؟ لو مش موجودة، الشاشة بتقول الحقيقة بدل ما تبان فاضية. */
    fun available(c: Context): Boolean = try { QuranDb.get(c); true } catch (e: Throwable) { false }

    fun all(c: Context): List<Ayah> {
        val out = ArrayList<Ayah>(6236)
        for (s in 1..114) {
            try { QuranDb.ayahs(c, s).forEach { p -> out.add(Ayah(s, p.first, p.second)) } } catch (e: Throwable) { }
        }
        return out
    }

    fun ofSura(c: Context, sura: Int): List<Ayah> = try {
        QuranDb.ayahs(c, sura).map { p -> Ayah(sura, p.first, p.second) }
    } catch (e: Throwable) { emptyList() }

    /** نص بلا تشكيل — للحساب والبحث بس، مش للعرض. */
    fun bare(t: String): String = try {
        t.replace(Regex("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u08D3-\\u08FF\\uFEFF]"), "")
    } catch (e: Throwable) { t }

    fun words(t: String): List<String> = bare(t).split(' ', '\u00A0').filter { it.isNotBlank() }

    fun letters(t: String): Int = bare(t).count { it.isLetter() }

    fun allWords(c: Context): List<String> {
        val out = ArrayList<String>(80000)
        for (s in 1..114) {
            try { QuranDb.ayahs(c, s).forEach { p -> out.addAll(words(p.second)) } } catch (e: Throwable) { }
        }
        return out
    }

    fun ayah(c: Context, sura: Int, n: Int): Ayah? = try {
        QuranDb.ayahs(c, sura).firstOrNull { it.first == n }?.let { Ayah(sura, it.first, it.second) }
    } catch (e: Throwable) { null }

    fun suraName(sura: Int): String = QuranDb.SURA_NAMES.getOrNull(sura - 1) ?: ("سورة " + sura)
}
