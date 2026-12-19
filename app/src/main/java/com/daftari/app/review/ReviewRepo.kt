package com.daftari.app.review

import android.content.Context
import androidx.room.withTransaction
import com.daftari.app.hifz.PracticeRules
import com.daftari.app.review.db.ErrorPositionEntity
import com.daftari.app.review.db.KhatmaDayEntity
import com.daftari.app.review.db.KhatmaEntity
import com.daftari.app.review.db.ReviewDb
import com.daftari.app.review.db.ReviewLogEntity
import com.daftari.app.review.db.SessionCursorEntity
import com.daftari.app.review.db.SrsCardEntity
import com.daftari.app.review.fsrs.Fsrs6
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * طبقة استخدام قاعدة review.db — كلها دوال suspend، بلا أي واجهة ولا نص جاهز للعرض.
 * الشاشات تُنادى عليها لاحقًا؛ هذا الملف لا يعرف شيئًا عن الألوان ولا التخطيط.
 */
class ReviewRepo(ctx: Context) {

    private val appCtx = ctx.applicationContext
    private val db = ReviewDb.get(appCtx)
    private val dao = db.dao()
    private val settings = SrsSettings(db)
    private val pages by lazy { HifzPages(appCtx) }

    /** طابور اليوم: المستحق مرتّبًا بتصاعد R ثم الجديد بترتيب المصحف (§٥.٥). */
    data class Queue(val due: List<SrsCardEntity>, val fresh: List<SrsCardEntity>)

    suspend fun todayQueue(day: LocalDate): Queue {
        val w = settings.params()
        val due = dao.dueCards(day.toString())
            .map { it to retrievability(it, day, w) }
            .sortedBy { it.second }
            .take(settings.reviewCap())
            .map { it.first }
        val fresh = dao.freshCards().take(settings.freshPerDay())
        return Queue(due, fresh)
    }

    /** احتمال الاسترجاع اليوم؛ null لبطاقة بلا تقييم. */
    fun retrievability(card: SrsCardEntity, day: LocalDate, w: DoubleArray = Fsrs6.DEFAULT_W): Double {
        if (card.stability < Fsrs6.S_MIN || card.lastReviewDay == null) return 1.0
        val elapsed = ChronoUnit.DAYS.between(LocalDate.parse(card.lastReviewDay), day).toDouble()
        return Fsrs6.retrievability(elapsed, card.stability, w)
    }

    /** تقييم واحد: يحدّث البطاقة ويكتب سجلًا لا يُعدّل (§٤). */
    suspend fun rate(
        cardId: Long,
        rating: Fsrs6.Rating,
        day: LocalDate,
        revealedWords: Int = 0,
        sessionId: String? = null,
        now: Long = System.currentTimeMillis()
    ): SrsCardEntity? = db.withTransaction {
        val card = dao.card(cardId) ?: return@withTransaction null
        val w = settings.params()
        val elapsed = card.lastReviewDay
            ?.let { ChronoUnit.DAYS.between(LocalDate.parse(it), day).toDouble() }
            ?: 0.0
        val current = if (card.reps == 0 && card.stability < Fsrs6.S_MIN) null
        else Fsrs6.State(card.stability, card.difficulty)
        val next = Fsrs6.review(current, rating, elapsed, settings.retention(), settings.maxInterval(), w)
        val due = settings.nextReviewDay(day.plusDays(next.intervalDays.toLong()))
        val phase = when {
            card.reps == 0 && rating == Fsrs6.Rating.AGAIN -> SrsCardEntity.Phase.LEARNING
            card.reps == 0 -> SrsCardEntity.Phase.REVIEW
            rating == Fsrs6.Rating.AGAIN -> SrsCardEntity.Phase.RELEARNING
            else -> SrsCardEntity.Phase.REVIEW
        }
        val updated = card.copy(
            stability = next.state.stability,
            difficulty = next.state.difficulty,
            intervalDays = next.intervalDays.toDouble(),
            lapses = card.lapses + if (next.lapsed) 1 else 0,
            reps = card.reps + 1,
            phase = phase,
            dueOn = due.toString(),
            lastReviewDay = day.toString(),
            lastReviewAt = now
        )
        dao.updateCard(updated)
        dao.insertLog(
            ReviewLogEntity(
                cardId = card.id,
                reviewedAt = now,
                localDay = day.toString(),
                rating = rating.code,
                elapsedDays = elapsed,
                scheduledDays = card.intervalDays,
                sBefore = card.stability,
                dBefore = card.difficulty,
                sAfter = next.state.stability,
                dAfter = next.state.difficulty,
                revealedWords = revealedWords,
                sessionId = sessionId
            )
        )
        updated
    }

    /**
     * يسجّل موضع خطأ بالكلمة. يرجع false لو تعذّر تحديد word_global (فهرس غير مبني):
     * الشاشة تُظهر بانر «لم يُسجَّل» ولا تُفقد تقدّمًا (§٣.٦).
     */
    suspend fun recordError(
        cardId: Long?,
        page: Int,
        surah: Int,
        ayah: Int,
        wordInAyah: Int,
        source: String,
        now: Long = System.currentTimeMillis()
    ): Boolean {
        val global = WordIndex.wordGlobal(db, surah, ayah, wordInAyah) ?: return false
        val words = WordIndex.ayahWords(db, surah, ayah) ?: 0
        dao.insertError(
            ErrorPositionEntity(
                cardId = cardId,
                pageNo = page,
                surah = surah,
                ayahNo = ayah,
                wordGlobal = global,
                wordInAyah = wordInAyah,
                ayahWords = words,
                source = source,
                createdAt = now
            )
        )
        return true
    }

    /** بطاقة الصفحة الكاملة، تُنشأ مرة واحدة (§٤: 0.0 → 1.0). */
    suspend fun ensurePageCard(page: Int): SrsCardEntity = db.withTransaction {
        dao.activeCardsOnPage(page).firstOrNull()
            ?: dao.card(
                dao.insertCard(
                    SrsCardEntity(
                        pageNo = page,
                        fracFrom = 0.0,
                        fracTo = 1.0,
                        createdAt = System.currentTimeMillis()
                    )
                )
            )!!
    }

    /** أرشيف بطاقة: يحذف سجلها صراحةً قبل الأرشفة (لا نعتمد على الحذف المتسلسل وحده). */
    suspend fun archiveCard(cardId: Long, now: Long = System.currentTimeMillis()) = db.withTransaction {
        dao.deleteLogsFor(cardId)
        dao.clearCursor(cardId)
        dao.archiveCard(cardId, now)
    }

    suspend fun card(id: Long): SrsCardEntity? = dao.card(id)

    fun tag(card: SrsCardEntity): Fsrs6.Tag = Fsrs6.tag(card.stability, card.lapses)

    fun startOfPage(page: Int): Pair<Int, Int>? = pages.startOf(page)

    fun endOfPage(page: Int): Pair<Int, Int>? = pages.endOf(page)

    // ---------- مؤشر الجلسة ----------
    suspend fun cursor(cardId: Long): SessionCursorEntity? = dao.cursor(cardId)

    suspend fun saveCursor(cursor: SessionCursorEntity) = dao.putCursor(cursor)

    // ---------- الختمة ----------
    private fun dayNoOf(k: KhatmaEntity, day: LocalDate): Int =
        (ChronoUnit.DAYS.between(LocalDate.parse(k.startedOn), day).toInt() + 1)
            .coerceIn(1, k.days)

    suspend fun activeKhatma(): KhatmaEntity? = dao.activeKhatma()

    suspend fun khatmaToday(day: LocalDate): KhatmaDayEntity? {
        val k = dao.activeKhatma() ?: return null
        return dao.day(k.id, dayNoOf(k, day))
    }

    /** ختمة جديدة: يوزّع pagesTotal على days بمقسوم صحيح (PracticeRules.quota). */
    suspend fun startKhatma(day: LocalDate, days: Int, pagesTotal: Int = 604): KhatmaEntity = db.withTransaction {
        require(days in 1..pagesTotal)
        val id = dao.insertKhatma(
            KhatmaEntity(
                startedOn = day.toString(),
                days = days,
                pagesTotal = pagesTotal,
                basePerDay = pagesTotal / days,
                extraDays = pagesTotal % days
            )
        )
        val rows = ArrayList<KhatmaDayEntity>(days)
        var page = 1
        for (j in 1..days) {
            val q = PracticeRules.quota(pagesTotal, days, j)
            val from = page
            val to = (page + q - 1).coerceAtMost(pagesTotal)
            page = to + 1
            rows.add(KhatmaDayEntity(id, j, day.plusDays((j - 1).toLong()).toString(), from, to))
        }
        dao.insertDays(rows)
        dao.khatma(id)!!
    }

    /** «سجّلت القراءة» أو «قرأت أقل من ذلك» — pages قد تكون سالبة. */
    suspend fun markKhatmaRead(
        khatmaId: Long,
        dayNo: Int,
        pages: Int,
        now: Long = System.currentTimeMillis()
    ): KhatmaDayEntity? = db.withTransaction {
        val row = dao.day(khatmaId, dayNo) ?: return@withTransaction null
        val total = (row.pageTo - row.pageFrom + 1).coerceAtLeast(0)
        val read = (row.read + pages).coerceIn(0, total)
        val updated = row.copy(read = read, readAt = if (read >= total && total > 0) now else null)
        dao.updateDay(updated)
        val k = dao.khatma(khatmaId)
        if (k != null) {
            val all = dao.daysOf(khatmaId)
            val done = all.isNotEmpty() && all.all { it.read >= (it.pageTo - it.pageFrom + 1) }
            if (done) dao.updateKhatma(k.copy(active = 0, closedAt = now))
        }
        updated
    }

    /** «وزّعها على الباقي»: الصفحات غير المقروءة تُوزّع من اليوم على الأيام الباقية. يرجع الصفحات الباقية. */
    suspend fun redistribute(khatmaId: Long, day: LocalDate): Int = db.withTransaction {
        val k = dao.khatma(khatmaId) ?: return@withTransaction 0
        val todayNo = dayNoOf(k, day)
        val days = dao.daysOf(khatmaId)
        val readBefore = days.filter { it.dayNo < todayNo && it.read > 0 }
            .sumOf { it.read }
        val remaining = (k.pagesTotal - readBefore).coerceAtLeast(0)
        val left = (k.days - todayNo + 1).coerceAtLeast(0)
        if (remaining == 0 || left == 0) return@withTransaction remaining
        var page = readBefore + 1
        for (i in 1..left) {
            val dayNo = todayNo + i - 1
            val row = days.firstOrNull { it.dayNo == dayNo } ?: continue
            val q = PracticeRules.quota(remaining, left, i)
            val from = page
            val to = (page + q - 1).coerceAtMost(k.pagesTotal)
            page = to + 1
            dao.updateDay(row.copy(pageFrom = from, pageTo = to, read = 0, readAt = null))
        }
        remaining
    }

    /** «مدّ الختمة يومين»: يضيف أيامًا ويعيد التوزيع من اليوم. */
    suspend fun extend(khatmaId: Long, extraDays: Int, day: LocalDate): Boolean = db.withTransaction {
        if (extraDays < 1) return@withTransaction false
        val k = dao.khatma(khatmaId) ?: return@withTransaction false
        val todayNo = dayNoOf(k, day)
        val newDays = k.days + extraDays
        val rows = ArrayList<KhatmaDayEntity>(extraDays)
        for (dayNo in (k.days + 1)..newDays) {
            rows.add(
                KhatmaDayEntity(
                    khatmaId = khatmaId,
                    dayNo = dayNo,
                    planDate = LocalDate.parse(k.startedOn).plusDays((dayNo - 1).toLong()).toString(),
                    pageFrom = 0,
                    pageTo = 0
                )
            )
        }
        dao.insertDays(rows)
        val readBefore = dao.daysOf(khatmaId).filter { it.dayNo < todayNo && it.read > 0 }.sumOf { it.read }
        val remaining = (k.pagesTotal - readBefore).coerceAtLeast(0)
        val left = (newDays - todayNo + 1).coerceAtLeast(1)
        val updated = k.copy(
            days = newDays,
            basePerDay = if (left > 0) remaining / left else k.basePerDay,
            extraDays = if (left > 0) remaining % left else k.extraDays
        )
        dao.updateKhatma(updated)
        var page = readBefore + 1
        val all = dao.daysOf(khatmaId)
        for (i in 1..left) {
            val dayNo = todayNo + i - 1
            val row = all.firstOrNull { it.dayNo == dayNo } ?: continue
            val q = PracticeRules.quota(remaining, left, i)
            val from = page
            val to = (page + q - 1).coerceAtMost(k.pagesTotal)
            page = to + 1
            dao.updateDay(row.copy(pageFrom = from, pageTo = to, read = 0, readAt = null))
        }
        true
    }
}
