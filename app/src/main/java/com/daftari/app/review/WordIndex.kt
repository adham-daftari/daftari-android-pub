package com.daftari.app.review

import com.daftari.app.mushaf.core.PageWords
import com.daftari.app.quran.QuranDb
import com.daftari.app.review.db.ReviewDb
import com.daftari.app.review.db.SettingEntity
import org.json.JSONArray

/**
 * فهرس كلمات المصحف: يحوّل (سورة، آية، رقم الكلمة في الآية) إلى word_global (١-based).
 *
 * المصدر هو حزم المصحف نفسها التي يرسم منها القارئ (WordRect.wordInAyah)،
 * ولا يبني مصدرًا بنفسه: المُنادي يمرّر دالة قراءة الصفحة، لأن أسماء مجلدات
 * الحزم غير موجودة في الشجرة التي وصلتني (انظر «مش موجود»).
 *
 * يُبنى مرة واحدة ويُخزَّن في setting باسم quran.ayah_words (عدد كلمات كل آية بترتيب المصحف).
 */
object WordIndex {

    private const val KEY = "quran.ayah_words"

    private val AYAH_TOTAL: Int = QuranDb.SURA_AYAH_COUNTS.sum()

    @Volatile private var counts: IntArray? = null
    @Volatile private var prefix: IntArray? = null

    /** يبني الفهرس إن لم يكن مبنيًا. يرجع false لو تعذّر (حزمة ناقصة أو صفحة بلا كلمات). */
    suspend fun ensure(db: ReviewDb, pageCount: Int, wordsOfPage: (Int) -> PageWords?): Boolean {
        if (load(db)) return true
        if (pageCount < 1) return false
        val acc = IntArray(AYAH_TOTAL)
        for (page in 1..pageCount) {
            val pageWords = wordsOfPage(page) ?: return false
            for (w in pageWords.words) {
                val i = ayahIndex(w.surah, w.ayah) ?: continue
                if (w.wordInAyah > acc[i]) acc[i] = w.wordInAyah
            }
        }
        if (acc.all { it == 0 }) return false
        val arr = JSONArray()
        for (v in acc) arr.put(v)
        db.dao().putSetting(SettingEntity(KEY, arr.toString()))
        counts = acc
        prefix = buildPrefix(acc)
        return true
    }

    /** word_global (١-based)، أو null لو الفهرس غير مبني أو الموضع غير صالح. */
    suspend fun wordGlobal(db: ReviewDb, surah: Int, ayah: Int, wordInAyah: Int): Int? {
        if (wordInAyah < 1) return null
        if (!load(db)) return null
        val i = ayahIndex(surah, ayah) ?: return null
        val p = prefix ?: return null
        val total = counts?.get(i) ?: 0
        if (total in 1..(wordInAyah - 1)) return null
        return p[i] + wordInAyah
    }

    /** عدد كلمات الآية كما في حزم المصحف، أو null لو الفهرس غير مبني. */
    suspend fun ayahWords(db: ReviewDb, surah: Int, ayah: Int): Int? {
        if (!load(db)) return null
        val i = ayahIndex(surah, ayah) ?: return null
        return counts?.get(i)?.takeIf { it > 0 }
    }

    private fun buildPrefix(c: IntArray): IntArray {
        val p = IntArray(c.size)
        var sum = 0
        for (i in c.indices) {
            p[i] = sum
            sum += c[i]
        }
        return p
    }

    private suspend fun load(db: ReviewDb): Boolean {
        if (prefix != null && counts != null) return true
        val raw = db.dao().setting(KEY) ?: return false
        return try {
            val arr = JSONArray(raw)
            if (arr.length() != AYAH_TOTAL) return false
            val c = IntArray(arr.length()) { arr.getInt(it) }
            counts = c
            prefix = buildPrefix(c)
            true
        } catch (e: Exception) {
            false
        }
    }

    /** فهرس الآية في ترتيب المصحف (٠-based)، أو null لو السورة/الآية خارج النطاق. */
    private fun ayahIndex(surah: Int, ayah: Int): Int? {
        val perSura = QuranDb.SURA_AYAH_COUNTS
        if (surah !in 1..114) return null
        if (ayah < 1 || ayah > perSura[surah - 1]) return null
        var offset = 0
        for (s in 1 until surah) offset += perSura[s - 1]
        return offset + ayah - 1
    }
}
