package com.daftari.app.review

import android.content.Context
import android.content.SharedPreferences
import androidx.sqlite.db.SupportSQLiteDatabase
import android.util.Log
import com.daftari.app.data.Prefs
import com.daftari.app.hifz.HifzStore
import com.daftari.app.library.KhatmaStore
import com.daftari.app.review.db.ReviewDb
import org.json.JSONArray
import java.time.LocalDate

/**
 * ترحيل بيانات الحفظ القديمة إلى review.db — مرة واحدة، وخارج الخيط الرئيسي، وبمعاملة واحدة.
 *
 * المصادر الثلاثة الموجودة فعلًا في الشجرة:
 * ١) SharedPreferences «daftari_hifz»: reviews · mistakes · khatmas · plans (HifzStore)
 * ٢) SharedPreferences «daftari_khatma»: plan_days · start_epoch_day · done_pages (KhatmaStore)
 * ٣) Prefs.khatmaDays/khatmaStart/khatmaDone — الإصدار الأول، يُقرأ فقط لو (١) فارغ
 *
 * لا يمسح المصدر القديم: لو فشل الترحيل، المستخدم لم يفقد شيئًا ويُعاد المحاولة في الإقلاع التالي.
 * العلمان import.daftari_hifz.v1 و import.daftari_khatma.v1 في جدول setting يمنعان التكرار.
 */
object LegacyImport {

    private const val TAG = "LegacyImport"
    private const val KEY_HIFZ = "import.daftari_hifz.v1"
    private const val KEY_KHATMA = "import.daftari_khatma.v1"
    private const val PAGES_TOTAL = com.daftari.app.library.Khatma.TOTAL_PAGES

    /** يبدأ الترحيل في خيط خلفي. لا يرمي استثناءً إلى الإقلاع. */
    fun start(ctx: Context) {
        val app = ctx.applicationContext
        Thread({
            try {
                run(app)
            } catch (t: Throwable) {
                Log.w(TAG, "legacy import failed: ${t.message}")
            }
        }, "review-legacy-import").start()
    }

    private fun run(ctx: Context) {
        val hifzPrefs = ctx.getSharedPreferences("daftari_hifz", Context.MODE_PRIVATE)
        val khatmaPrefs = ctx.getSharedPreferences("daftari_khatma", Context.MODE_PRIVATE)
        val pages = HifzPages(ctx)
        val sql = ReviewDb.get(ctx).openHelper.writableDatabase
        val now = System.currentTimeMillis()

        sql.beginTransaction()
        try {
            if (flag(sql, KEY_HIFZ) != "1") {
                if (importHifz(sql, hifzPrefs, pages, now)) setValue(sql, KEY_HIFZ, "1")
            }
            if (flag(sql, KEY_KHATMA) != "1") {
                if (importKhatma(sql, khatmaPrefs, ctx, now)) setValue(sql, KEY_KHATMA, "1")
            }
            sql.setTransactionSuccessful()
        } finally {
            sql.endTransaction()
        }
    }

    /** يرجع true لو تمّت المحاولة كاملة (بما فيها حالة «لا يوجد ما يُرحّل»). */
    private fun importHifz(sql: SupportSQLiteDatabase, prefs: SharedPreferences, pages: HifzPages, now: Long): Boolean {
        val reviews = json(prefs, "reviews")
        val mistakes = json(prefs, "mistakes")
        val khatmas = json(prefs, "khatmas")

        // المراجعات: كل عنصر نطاق آيات ← بطاقة لكل صفحة يلمسها النطاق.
        if (reviews.length() > 0) {
            if (!pages.available) return false // بلا خريطة الصفحات لا يمكن الترقيم: نعيد المحاولة لاحقًا
            for (i in 0 until reviews.length()) {
                val o = reviews.getJSONObject(i)
                val sura = o.optInt("sura", 0)
                val from = o.optInt("from", 0)
                val to = o.optInt("to", from)
                if (sura !in 1..114 || from < 1 || to < from) continue
                val stage = o.optInt("stage", 0).coerceIn(0, HifzStore.REVIEW_STAGES.size - 1)
                val interval = HifzStore.REVIEW_STAGES[stage]
                val due = o.optString("nextDue", "").takeIf { it.length == 10 } ?: LocalDate.now().toString()
                for (page in pages.pagesFor(sura, from, to)) {
                    if (hasActiveSlice(sql, page)) continue
                    sql.execSQL(
                        "INSERT INTO srs_card(page_no, frac_from, frac_to, created_at, stability, difficulty, ease, " +
                            "interval_days, lapses, reps, phase, due_on) VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",
                        arrayOf<Any?>(page, 0.0, 1.0, now, interval.toDouble(), 5.0, 2.5, interval.toDouble(), 0, stage + 1, "review", due)
                    )
                }
            }
        }

        // الأخطاء: النص الخام محفوظ كما هو، وصف بلا كلمة يُسجّل بـword_global = 0 (وسم legacy).
        if (mistakes.length() > 0) {
            for (i in 0 until mistakes.length()) {
                val o = mistakes.getJSONObject(i)
                val sura = o.optInt("sura", 0)
                val ayah = o.optInt("ayah", 0)
                if (sura !in 1..114 || ayah < 1) continue
                sql.execSQL(
                    "INSERT INTO error_position(card_id, page_no, surah, ayah_no, word_global, word_in_ayah, ayah_words, source, created_at) " +
                        "VALUES(NULL, ?, ?, ?, 0, 0, 0, 'legacy', ?)",
                    arrayOf<Any?>(pages.pageOf(sura, ayah) ?: 0, sura, ayah, now)
                )
            }
            setValue(sql, "import.daftari_hifz.mistakes", mistakes.toString())
        }

        // الختمات القديمة (HifzStore) — بلا اسم: جدول khatma في المواصفة لا يحمل عمود اسم.
        if (khatmas.length() > 0 && activeKhatmaCount(sql) == 0) {
            for (i in 0 until khatmas.length()) {
                val o = khatmas.getJSONObject(i)
                val days = o.optInt("days", 0)
                if (days !in 1..PAGES_TOTAL) continue
                val start = o.optString("startDate", "").takeIf { it.length == 10 } ?: LocalDate.now().toString()
                val donePages = o.optInt("donePages", 0).coerceIn(0, PAGES_TOTAL)
                insertKhatma(sql, start, days, donePages, now)
            }
            setValue(sql, "import.daftari_hifz.khatmas", khatmas.toString())
        }
        return true
    }

    private fun importKhatma(
        sql: SupportSQLiteDatabase,
        khatmaPrefs: SharedPreferences,
        ctx: Context,
        now: Long
    ): Boolean {
        if (activeKhatmaCount(sql) > 0) return true
        val planDays = khatmaPrefs.getInt("plan_days", 0)
        if (planDays in 1..PAGES_TOTAL) {
            val epochDay = khatmaPrefs.getLong("start_epoch_day", 0L)
            val start = if (epochDay > 0L) LocalDate.ofEpochDay(epochDay).toString() else LocalDate.now().toString()
            val done = KhatmaStore.decode(khatmaPrefs.getString("done_pages", "") ?: "")
            insertKhatmaWithPages(sql, start, planDays, done, now)
            return true
        }
        // الإصدار الأول من Prefs
        val prefs = Prefs(ctx)
        val legacyDays = prefs.khatmaDays
        if (legacyDays in 1..PAGES_TOTAL) {
            val start = prefs.khatmaStart?.takeIf { it.length == 10 } ?: LocalDate.now().toString()
            insertKhatma(sql, start, legacyDays, prefs.khatmaDone.coerceIn(0, PAGES_TOTAL), now)
        }
        return true
    }

    private fun insertKhatma(sql: SupportSQLiteDatabase, startedOn: String, days: Int, donePages: Int, now: Long) {
        sql.execSQL(
            "INSERT INTO khatma(started_on, days, pages_total, base_per_day, extra_days, active) VALUES(?,?,?,?,?,1)",
            arrayOf<Any?>(startedOn, days, PAGES_TOTAL, PAGES_TOTAL / days, PAGES_TOTAL % days)
        )
        val id = sql.query("SELECT last_insert_rowid()", emptyArray()).use { if (it.moveToFirst()) it.getLong(0) else 0L }
        if (id <= 0L) return
        val start = LocalDate.parse(startedOn)
        var page = 1
        for (j in 1..days) {
            val quota = com.daftari.app.hifz.PracticeRules.quota(PAGES_TOTAL, days, j)
            val from = page
            val to = (page + quota - 1).coerceAtMost(PAGES_TOTAL)
            page = to + 1
            val read = if (to <= donePages) (to - from + 1) else 0
            sql.execSQL(
                "INSERT OR REPLACE INTO khatma_day(khatma_id, day_no, plan_date, page_from, page_to, read, read_at) VALUES(?,?,?,?,?,?,?)",
                arrayOf<Any?>(id, j, start.plusDays((j - 1).toLong()).toString(), from, to, read, if (read > 0) now else null)
            )
        }
    }

    /** ختمة من مجموعة صفحات مقروءة صريحة (KhatmaStore). */
    private fun insertKhatmaWithPages(sql: SupportSQLiteDatabase, startedOn: String, days: Int, done: Set<Int>, now: Long) {
        sql.execSQL(
            "INSERT INTO khatma(started_on, days, pages_total, base_per_day, extra_days, active) VALUES(?,?,?,?,?,1)",
            arrayOf<Any?>(startedOn, days, PAGES_TOTAL, PAGES_TOTAL / days, PAGES_TOTAL % days)
        )
        val id = sql.query("SELECT last_insert_rowid()", emptyArray()).use { if (it.moveToFirst()) it.getLong(0) else 0L }
        if (id <= 0L) return
        val start = LocalDate.parse(startedOn)
        var page = 1
        for (j in 1..days) {
            val quota = com.daftari.app.hifz.PracticeRules.quota(PAGES_TOTAL, days, j)
            val from = page
            val to = (page + quota - 1).coerceAtMost(PAGES_TOTAL)
            page = to + 1
            var read = 0
            for (p in from..to) if (done.contains(p)) read++
            sql.execSQL(
                "INSERT OR REPLACE INTO khatma_day(khatma_id, day_no, plan_date, page_from, page_to, read, read_at) VALUES(?,?,?,?,?,?,?)",
                arrayOf<Any?>(id, j, start.plusDays((j - 1).toLong()).toString(), from, to, read, if (read > 0) now else null)
            )
        }
    }

    private fun hasActiveSlice(sql: SupportSQLiteDatabase, page: Int): Boolean =
        sql.query(
            "SELECT 1 FROM srs_card WHERE archived_at IS NULL AND page_no = ? AND frac_from = 0.0 AND frac_to = 1.0 LIMIT 1",
            arrayOf(page.toString())
        ).use { it.moveToFirst() }

    private fun activeKhatmaCount(sql: SupportSQLiteDatabase): Int =
        sql.query("SELECT COUNT(*) FROM khatma WHERE active = 1", emptyArray()).use { if (it.moveToFirst()) it.getInt(0) else 0 }

    private fun flag(sql: SupportSQLiteDatabase, key: String): String? =
        sql.query("SELECT v FROM setting WHERE k = ?", arrayOf(key)).use { if (it.moveToFirst()) it.getString(0) else null }

    private fun setValue(sql: SupportSQLiteDatabase, key: String, value: String) {
        sql.execSQL("INSERT OR REPLACE INTO setting(k, v) VALUES(?, ?)", arrayOf<Any?>(key, value))
    }

    private fun json(prefs: SharedPreferences, key: String): JSONArray = try {
        JSONArray(prefs.getString(key, "[]") ?: "[]")
    } catch (e: Exception) {
        JSONArray()
    }
}
