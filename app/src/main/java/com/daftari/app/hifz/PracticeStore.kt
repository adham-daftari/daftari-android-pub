package com.daftari.app.hifz

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.daftari.app.CrashGuard
import com.daftari.app.library.KhatmaStore
import org.json.JSONArray
import org.json.JSONObject
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId

/** A transaction writes the progress and its audit event together. No Quran text enters this DB. */
internal class PracticeStore(private val app: Context, private val clock: Clock = Clock.systemUTC()) :
    SQLiteOpenHelper(app.applicationContext, DB_NAME, null, 1) {
    data class Ref(val sura: Int, val ayah: Int) { val key get() = "$sura:$ayah" }
    data class Plan(val id: String, val sura: Int, val target: Int, val zone: ZoneId, val start: LocalDate)
    data class Review(val ref: Ref, val zone: ZoneId, val due: LocalDate, val interval: Int, val deferred: LocalDate?, val rated: LocalDate?)
    data class Reading(val edition: String, val zone: ZoneId, val start: LocalDate, val end: LocalDate, val last: Int)
    data class Day<T>(val date: LocalDate, val original: List<T>, val pending: List<T>)
    companion object { const val DB_NAME = "quran-practice.db" }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE active(id INTEGER PRIMARY KEY CHECK(id=1), state TEXT NOT NULL)")
        db.execSQL("CREATE TABLE events(id TEXT PRIMARY KEY, kind TEXT NOT NULL, scope TEXT NOT NULL, utc TEXT NOT NULL, day TEXT NOT NULL, before TEXT, after TEXT)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = error("Missing practice DB migration $oldVersion to $newVersion")

    init { try { migrateUnion() } catch (e: Throwable) { CrashGuard.log(e) } }

    /**
     * ترحيل مرة واحدة: توحيد المخزنين — صفحات الختمة = المعلّمة ∪ (1..آخر صفحة مقروءة بالترتيب).
     * `decode` الأول (عن طريق `donePages`) وبعدين الاتحاد، عشان الصيغة النصية تتفك قبل ما تتجمع.
     */
    private fun migrateUnion() {
        val k = KhatmaStore(app)
        if (k.migrated) return
        val r = reading()
        val n = (r?.last ?: 0).coerceIn(0, com.daftari.app.library.Khatma.TOTAL_PAGES)
        if (n > 0) k.setAll(k.donePages() + (1..n).toSet())
        k.migrated = true
    }

    /**
     * المرآة: `last` بتتحسب من المجموعة بعد كل كتابة، ومحدش بيقراها بعد الترحيل.
     * مفيش حدث هنا — دي مش تصرف مستخدم، دي انعكاس لتصرف حصل في مكان تاني.
     */
    fun mirrorLast(last: Int) = tx { db, s -> s.optJSONObject("reading")?.let { it.put("last", last); save(db, s) } }

    /**
     * تصفير المرآة **والورد المؤقّت**: بعد «مسح كل الصفحات» الورد المحسوب لليوم بيبقى غلط
     * (كان متحسب على مؤشر قديم)، فلازم يتشال ويتحسب تاني. الخطة نفسها (start/end) بتفضل.
     */
    fun resetMirror() = tx { db, s -> s.remove("readingWird"); s.optJSONObject("reading")?.let { it.put("last", 0); save(db, s) } }

    private fun read(db: SQLiteDatabase = readableDatabase): JSONObject =
        db.rawQuery("SELECT state FROM active WHERE id=1", null).use { c -> if (c.moveToFirst()) JSONObject(c.getString(0)) else JSONObject() }
    private fun save(db: SQLiteDatabase, state: JSONObject) {
        db.insertWithOnConflict("active", null, ContentValues().apply { put("id", 1); put("state", state.toString()) }, SQLiteDatabase.CONFLICT_REPLACE).also { check(it != -1L) }
    }
    private fun <T> tx(action: (SQLiteDatabase, JSONObject) -> T): T {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val result = action(db, read(db))
            db.setTransactionSuccessful()
            return result
        } finally { db.endTransaction() }
    }
    private fun seen(db: SQLiteDatabase, id: String) = db.rawQuery("SELECT 1 FROM events WHERE id=?", arrayOf(id)).use { it.moveToFirst() }
    private fun event(db: SQLiteDatabase, id: String, kind: String, scope: String, day: LocalDate, before: JSONObject?, after: JSONObject?) {
        db.insertOrThrow("events", null, ContentValues().apply {
            put("id", id); put("kind", kind); put("scope", scope); put("utc", clock.instant().toString()); put("day", day.toString())
            put("before", before?.toString()); put("after", after?.toString())
        })
    }
    private fun obj(s: JSONObject, key: String): JSONObject = s.optJSONObject(key) ?: JSONObject().also { s.put(key, it) }
    private fun day(value: String?) = value?.takeIf { it.isNotBlank() }?.let(LocalDate::parse)
    private fun today(s: JSONObject, zone: ZoneId, scope: String): LocalDate {
        val actual = LocalDate.now(clock.withZone(zone))
        val saved = day(s.optJSONObject("days")?.optString(scope))
        return if (saved != null && saved.isAfter(actual)) saved else actual
    }
    private fun markDay(s: JSONObject, scope: String, date: LocalDate) { obj(s, "days").put(scope, date.toString()) }
    private fun plan(s: JSONObject) = s.optJSONObject("plan")?.let {
        Plan(it.getString("id"), it.getInt("sura"), it.getInt("target"), ZoneId.of(it.getString("zone")), LocalDate.parse(it.getString("start")))
    }
    fun plan(): Plan? = plan(read())
    fun startPlan(id: String, sura: Int, target: Int, zone: ZoneId, refs: List<Ref>) = tx { db, s ->
        require(sura in 1..114 && target > 0 && refs.isNotEmpty() && refs.all { it.sura == sura } && refs.distinct() == refs)
        if (!seen(db, id)) {
            val date = today(s, zone, "plan:$id")
            val p = JSONObject().put("id", id).put("sura", sura).put("target", target).put("zone", zone.id).put("start", date.toString()).put("refs", JSONArray(refs.map { it.ayah }))
            event(db, id, "plan", "plan:$id", date, s.optJSONObject("plan"), p)
            s.put("plan", p); s.remove("wird"); markDay(s, "plan:$id", date); save(db, s)
        }
    }
    fun changeTarget(id: String, target: Int) = tx { db, s ->
        require(target > 0)
        if (!seen(db, id)) {
            val p = plan(s) ?: error("No plan")
            val row = s.getJSONObject("plan"); val before = JSONObject(row.toString())
            row.put("target", target)
            val date = today(s, p.zone, "plan:${p.id}")
            event(db, id, "target", p.id, date, before, row); save(db, s)
        }
    }
    private fun ints(arr: JSONArray): List<Int> = (0 until arr.length()).map(arr::getInt)
    fun planRemaining(): List<Ref> {
        val s = read(); val p = plan(s) ?: return emptyList()
        return ints(s.getJSONObject("plan").getJSONArray("refs")).map { Ref(p.sura, it) }.filterNot { s.optJSONObject("memorized")?.has(it.key) == true }
    }
    private fun wird(s: JSONObject, p: Plan, date: LocalDate): List<Ref> {
        val existing = s.optJSONObject("wird")
        if (existing?.optString("day") == date.toString()) return ints(existing.getJSONArray("items")).map { Ref(p.sura, it) }
        val original = ints(s.getJSONObject("plan").getJSONArray("refs")).map { Ref(p.sura, it) }
            .filterNot { s.optJSONObject("memorized")?.has(it.key) == true }.take(p.target)
        s.put("wird", JSONObject().put("day", date.toString()).put("items", JSONArray(original.map { it.ayah })))
        markDay(s, "plan:${p.id}", date)
        return original
    }
    fun planDay(): Day<Ref>? = tx { db, s ->
        val p = plan(s) ?: return@tx null
        val date = today(s, p.zone, "plan:${p.id}")
        val stale = s.optJSONObject("wird")?.optString("day") != date.toString()
        val list = wird(s, p, date)
        if (stale) save(db, s)
        Day(date, list, list.filterNot { s.optJSONObject("memorized")?.has(it.key) == true })
    }
    fun memorize(id: String, planId: String, date: LocalDate, refs: List<Ref>): Boolean = tx { db, s ->
        if (seen(db, id)) return@tx false
        val p = plan(s) ?: error("No plan")
        check(p.id == planId && today(s, p.zone, "plan:${p.id}") == date)
        val mem = obj(s, "memorized"); val cards = obj(s, "reviews")
        require(refs.isNotEmpty() && wird(s, p, date).filterNot { mem.has(it.key) }.take(refs.size) == refs)
        for (ref in refs) {
            mem.put(ref.key, JSONObject().put("utc", clock.instant().toString()).put("origin", p.id))
            if (!cards.has(ref.key)) cards.put(ref.key, JSONObject().put("zone", p.zone.id).put("due", date.plusDays(1).toString()).put("interval", 1))
        }
        event(db, id, "memorize", p.id, date, null, JSONObject().put("refs", JSONArray(refs.map { it.key })))
        save(db, s); true
    }
    private fun review(key: String, o: JSONObject): Review {
        val parts = key.split(':'); val ref = Ref(parts[0].toInt(), parts[1].toInt())
        return Review(ref, ZoneId.of(o.getString("zone")), LocalDate.parse(o.getString("due")), o.getInt("interval"), day(o.optString("deferred")), day(o.optString("rated")))
    }
    private fun reviewToday(s: JSONObject, card: Review) = today(s, card.zone, "review:${card.zone.id}")
    private fun eligible(s: JSONObject, card: Review): Boolean {
        val d = reviewToday(s, card)
        return card.due <= d && (card.deferred == null || card.deferred <= d) && card.rated != d
    }
    /** أقرب موعد مراجعة قادم — من البطاقات المسجّلة، ومفيش موعد = null (مش تاريخ مخترع). */
    fun nextDue(): LocalDate? {
        val s = read(); val rows = s.optJSONObject("reviews") ?: return null
        return rows.keys().asSequence().map { review(it, rows.getJSONObject(it)) }.map { it.due }.minOrNull()
    }

    fun dueReviews(): List<Review> {
        val s = read(); val rows = s.optJSONObject("reviews") ?: return emptyList()
        return rows.keys().asSequence().map { review(it, rows.getJSONObject(it)) }.filter { eligible(s, it) }
            .sortedWith(compareBy({ it.due }, { it.ref.sura }, { it.ref.ayah })).toList()
    }
    fun rate(id: String, ref: Ref, rating: PracticeRules.Rating?): Review? = tx { db, s ->
        if (seen(db, id)) return@tx null
        val row = s.getJSONObject("reviews").getJSONObject(ref.key)
        val card = review(ref.key, row)
        check(eligible(s, card))
        val date = reviewToday(s, card); val before = JSONObject(row.toString())
        if (rating == null) row.put("deferred", date.plusDays(1).toString()) else {
            val nextInterval = PracticeRules.interval(card.interval, rating)
            row.put("interval", nextInterval).put("due", date.plusDays(nextInterval.toLong()).toString()).put("rated", date.toString()).put("rating", rating.name)
            row.remove("deferred")
        }
        markDay(s, "review:${card.zone.id}", date)
        event(db, id, if (rating == null) "defer" else "rate", ref.key, date, before, row)
        save(db, s); review(ref.key, row)
    }
    private fun reading(s: JSONObject) = s.optJSONObject("reading")?.let {
        Reading(it.getString("edition"), ZoneId.of(it.getString("zone")), LocalDate.parse(it.getString("start")), LocalDate.parse(it.getString("end")), it.getInt("last"))
    }
    fun reading(): Reading? = reading(read())
    fun readingToday(r: Reading) = today(read(), r.zone, "read:${r.edition}")
    fun setDeadline(id: String, edition: PracticeEdition, zone: ZoneId, days: Int) = tx { db, s ->
        require(days > 0)
        if (!seen(db, id)) {
            val r = reading(s)
            check(r == null || r.edition == edition.id)
            val date = today(s, r?.zone ?: zone, "read:${edition.id}")
            val row = JSONObject().put("edition", edition.id).put("zone", (r?.zone ?: zone).id).put("start", (r?.start ?: date).toString())
                .put("end", date.plusDays(days.toLong() - 1).toString()).put("last", PracticeRanges.seededLast(r?.last ?: 0, KhatmaStore(app).donePages()))
            event(db, id, "deadline", edition.id, date, s.optJSONObject("reading"), row)
            s.put("reading", row); s.remove("readingWird"); markDay(s, "read:${edition.id}", date); save(db, s)
        }
    }
    fun readingDay(edition: PracticeEdition): Day<Int>? = tx { db, s ->
        val r = reading(s) ?: return@tx null
        // المؤشر المرتّب بيتحسب من المجموعة مش من المرآة: أطول بادئة معلّمة 1..n.
        val cursor = KhatmaStore.prefix(KhatmaStore(app).donePages())
        check(r.edition == edition.id && cursor in 0..edition.pages)
        val date = today(s, r.zone, "read:${edition.id}")
        val days = PracticeRules.daysLeft(date, r.end)
        val existing = s.optJSONObject("readingWird")
        val first: Int; val last: Int
        if (existing?.optString("day") == date.toString()) {
            first = existing.getInt("first"); last = existing.getInt("last")
        } else {
            first = cursor + 1
            last = cursor + if (days == 0) 0 else PracticeRules.quota(edition.pages - cursor, days, 1)
            s.put("readingWird", JSONObject().put("day", date.toString()).put("first", first).put("last", last))
            markDay(s, "read:${edition.id}", date); save(db, s)
        }
        val original = (first..last).toList()
        Day(date, original, original.filter { it > cursor })
    }
    fun confirmReading(id: String, edition: PracticeEdition, expectedLast: Int, last: Int): Boolean {
        val k = KhatmaStore(app)
        val cursor = KhatmaStore.prefix(k.donePages())
        val ok = tx { db, s ->
            if (seen(db, id)) return@tx false
            val r = reading(s) ?: error("No reading plan")
            val date = today(s, r.zone, "read:${edition.id}")
            check(r.edition == edition.id && cursor == expectedLast && last in (cursor + 1)..edition.pages && date <= r.end)
            val row = s.getJSONObject("reading"); val before = JSONObject(row.toString()); row.put("last", last)
            event(db, id, "read", edition.id, date, before, row)
            markDay(s, "read:${edition.id}", date); save(db, s); true
        }
        // الصفحات بتتعلّم بعد ما الحركة تنجح — لو رجعت false مفيش صفحة بتتضاف.
        if (ok) k.setDone(PracticeRanges.pagesAddedByRead(cursor, last).toList(), true)
        return ok
    }
    fun undo(id: String, eventId: String): Boolean {
        // اللي «تأكيد القراءة» ضافه هو اللي بيتشال — مش كل حاجة في المجموعة.
        // الصفحات دي مش مخزّنة في الحدث: بتتستخرج من `last` قبل وبعد.
        var addedByRead: IntRange? = null
        val ok = tx { db, s ->
            if (seen(db, id)) return@tx false
            val action = db.rawQuery("SELECT rowid,kind,scope,day,before,after FROM events WHERE id=? AND kind IN ('rate','read')", arrayOf(eventId)).use { c ->
                if (!c.moveToFirst()) return@tx false
                listOf(c.getString(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4), c.getString(5))
            }
            val kind = action[1]; val scope = action[2]
            val relevant = if (kind == "rate") "('rate','defer','undo_rate')" else "('read','deadline','undo_read')"
            if (db.rawQuery("SELECT 1 FROM events WHERE rowid>? AND scope=? AND kind IN $relevant LIMIT 1", arrayOf(action[0], scope)).use { it.moveToFirst() }) return@tx false
            val before = JSONObject(action[4]); val after = JSONObject(action[5])
            val date = if (kind == "rate") {
                val cards = s.getJSONObject("reviews"); val card = review(scope, cards.getJSONObject(scope)); cards.put(scope, before)
                reviewToday(s, card)
            } else {
                val r = reading(s) ?: return@tx false
                check(r.edition == scope)
                addedByRead = PracticeRanges.pagesAddedByUndo(before.optInt("last"), after.optInt("last"))
                s.put("reading", before)
                today(s, r.zone, "read:$scope")
            }
            event(db, id, "undo_$kind", scope, date, after, JSONObject(before.toString()).put("reverts", eventId))
            save(db, s); true
        }
        val range = addedByRead
        if (ok && range != null && !range.isEmpty()) KhatmaStore(app).setDone(range.toList(), false)
        return ok
    }
}

/**
 * كتابة تقدّم الختمة من أي شاشة: المصدر الوحيد `donePages`، والمرآة `last` بتتحسب منه بعد الكتابة.
 * **مش بتتزوّد** — بتتحسب من الأول، عشان فك التعليم والتراجع ينزّلوا بيها لتحت كمان.
 */
internal fun markKhatmaPages(ctx: Context, pages: Collection<Int>, done: Boolean) {
    val k = KhatmaStore(ctx)
    k.setDone(pages, done)
    mirrorKhatma(ctx, KhatmaStore.prefix(k.donePages()))
}

/** مسح كل الصفحات المعلّمة — والمرآة والورد المؤقّت بيرجعوا معاها. */
internal fun clearKhatmaPages(ctx: Context) {
    val k = KhatmaStore(ctx)
    // ختمة كاملة = كل صفحات المصحف معلّمة. العدّاد بيزيد **قبل** المسح — بعده مفيش أثر.
    if (k.donePages().size >= com.daftari.app.library.Khatma.TOTAL_PAGES) k.pagesDone = k.pagesDone + 1
    k.reset()
    try {
        val st = PracticeStore(ctx)
        try { st.resetMirror() } finally { st.close() }
    } catch (e: Throwable) { CrashGuard.log(e) }
}

private fun mirrorKhatma(ctx: Context, last: Int) {
    try {
        val st = PracticeStore(ctx)
        try { st.mirrorLast(last) } finally { st.close() }
    } catch (e: Throwable) { CrashGuard.log(e) }
}
