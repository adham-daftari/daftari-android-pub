package com.daftari.app.library

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.daftari.app.CrashGuard
import java.io.File

/**
 * خريطة صفحات المصحف الرسمية: assets/pages/quran_page_map.sqlite3
 * صف لكل آية (6236) مع الصفحة والجزء والربع والحزب.
 *
 * قاعدة أساسية: ayah_juz للتنقّل والحساب، وpage_labeled_juz لعنوان الصفحة.
 * الاتنين مختلفين في 9 آيات على 4 صفحات، والفرق مقصود (طبعة المدينة).
 */
object PageMap {

    private var db: SQLiteDatabase? = null
    private var startsCache: List<Pair<Int, Int>>? = null
    private val labeledJuz = HashMap<Int, Int>()
    private val ayahJuz = HashMap<Int, Int>()

    private const val ASSET = "pages/quran_page_map.sqlite3"

    /**
     * حجم الأصل بالبايت. `openFd` بيقرا الوصف بس (مش الملف)، لكنه بيرفض الملف
     * المضغوط، فبنرجع للقراءة التدريجية في الحالة دي بس — نفس نمط
     * S149Assets.kt:86-91. من غير الـtry/catch ده الاستثناء كان بيتقفل على
     * الملف كله وترجع الخريطة فاضية في صمت.
     */
    private fun assetLength(ctx: Context): Long = try {
        ctx.assets.openFd(ASSET).use { it.length }
    } catch (e: Throwable) {
        try { ctx.assets.open(ASSET).use { it.available().toLong() } } catch (e2: Throwable) { -1L }
    }

    private fun open(ctx: Context): SQLiteDatabase? {
        // ٢٣ ديسمبر ٢٠٢٦ — **الكاش بيتفحص إنه لسه مفتوح** (نفس عيب `QuranDb.get`):
        // مرجع اتصال مقفول بيفضل في `db`، وترجيعه بلا فحص = `connection pool has been closed`.
        db?.takeIf { it.isOpen }?.let { return it }
        db = null
        return try {
            val f = File(ctx.filesDir, "quran_page_map.sqlite3")
            val want = assetLength(ctx)
            val needCopy = want < 0 || !f.exists() || f.length() != want
            if (needCopy) {
                ctx.assets.open(ASSET).use { input -> f.outputStream().use { out -> input.copyTo(out) } }
            }
            val d = SQLiteDatabase.openDatabase(f.path, null, SQLiteDatabase.OPEN_READONLY)
            db = d
            d
        } catch (e: Throwable) { CrashGuard.log(e); null }
    }

    fun available(ctx: Context): Boolean = open(ctx) != null

    /** بداية كل صفحة: (سورة، آية) */
    fun starts(ctx: Context): List<Pair<Int, Int>> {
        startsCache?.let { return it }
        val d = open(ctx) ?: return emptyList()
        val out = ArrayList<Pair<Int, Int>>(604)
        try {
            d.rawQuery(
                "select surah, ayah from quran_page_map where global_ayah = page_start_ayah order by page", null
            ).use { c ->
                while (c.moveToNext()) out.add(c.getInt(0) to c.getInt(1))
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
        startsCache = out
        return out
    }

    /** جزء العنوان: ما يُعرض في هيدر الصفحة */
    fun labeledJuz(ctx: Context, page: Int): Int {
        labeledJuz[page]?.let { return it }
        val d = open(ctx) ?: return 1
        var v = 1
        try {
            d.rawQuery("select page_labeled_juz from quran_page_map where page = ? limit 1", arrayOf(page.toString())).use { c ->
                if (c.moveToNext()) v = c.getInt(0)
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
        labeledJuz[page] = v
        return v
    }

    /** جزء الآية: للتنقّل والحساب */
    fun ayahJuz(ctx: Context, sura: Int, ayah: Int): Int {
        val k = sura * 10000 + ayah
        ayahJuz[k]?.let { return it }
        val d = open(ctx) ?: return 1
        var v = 1
        try {
            d.rawQuery("select ayah_juz from quran_page_map where surah = ? and ayah = ? limit 1", arrayOf(sura.toString(), ayah.toString())).use { c ->
                if (c.moveToNext()) v = c.getInt(0)
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
        ayahJuz[k] = v
        return v
    }

    fun rub(ctx: Context, page: Int): Int {
        val d = open(ctx) ?: return 1
        var v = 1
        try {
            d.rawQuery("select rub from quran_page_map where page = ? limit 1", arrayOf(page.toString())).use { c -> if (c.moveToNext()) v = c.getInt(0) }
        } catch (e: Throwable) { CrashGuard.log(e) }
        return v
    }
}
