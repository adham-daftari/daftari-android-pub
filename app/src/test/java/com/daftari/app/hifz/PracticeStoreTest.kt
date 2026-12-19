package com.daftari.app.hifz

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[33])
class PracticeStoreTest {
    private val cairo = ZoneId.of("Africa/Cairo")
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private fun open(utc: String) = PracticeStore(context,Clock.fixed(Instant.parse(utc),ZoneOffset.UTC))
    private val edition = PracticeEdition("verified-test-edition",604)
    private val refs = (1..7).map { PracticeStore.Ref(1,it) }

    @Test fun partialHifzAndRatingSurviveDatabaseCloseAndReopen() {
        open("2026-12-12T20:00:00Z").use { db ->
            db.startPlan("p",1,3,cairo,refs)
            val today = db.planDay()!!
            assertEquals(refs.take(3),today.pending)
            assertTrue(db.memorize("m","p",today.date,refs.take(1)))
            assertFalse(db.memorize("m","p",today.date,refs.take(1)))
            db.changeTarget("goal",2)
            assertEquals(refs.subList(1,3),db.planDay()!!.pending)
            assertTrue(db.dueReviews().isEmpty())
        }
        open("2026-12-13T00:01:00Z").use { db ->
            assertEquals(refs.drop(1),db.planRemaining())
            assertEquals(refs.subList(1,3),db.planDay()!!.pending)
            val card = db.dueReviews().single()
            val result = db.rate("r",card.ref,PracticeRules.Rating.SOLID)!!
            assertEquals(LocalDate.parse("2026-12-15"),result.due)
            assertNull(db.rate("r",card.ref,PracticeRules.Rating.SOLID))
        }
        open("2026-12-15T00:01:00Z").use { db ->
            val card = db.dueReviews().single()
            assertEquals(refs.first(),card.ref); assertEquals(2,card.interval)
            assertTrue(db.undo("undo-r","r")); assertEquals(1,db.dueReviews().single().interval)
        }
    }

    @Test fun khatmaKeepsConfirmationAfterRestartAndDoesNotInflateTodayQuota() {
        open("2026-12-12T20:00:00Z").use { db ->
            db.setDeadline("k",edition,cairo,30)
            assertEquals((1..21).toList(),db.readingDay(edition)!!.pending)
            assertEquals(0,db.reading()!!.last)
            assertTrue(db.confirmReading("c",edition,0,13))
            assertFalse(db.confirmReading("c",edition,0,13))
        }
        open("2026-12-12T21:59:59Z").use { db ->
            assertEquals(13,db.reading()!!.last)
            assertEquals((14..21).toList(),db.readingDay(edition)!!.pending)
            assertTrue(db.undo("undo-c","c"))
            assertEquals(0,db.reading()!!.last)
            assertFalse(db.undo("again","c"))
        }
        open("2026-12-12T22:00:01Z").use { db ->
            assertEquals(LocalDate.parse("2026-12-13"),db.readingDay(edition)!!.date)
        }
        open("2026-12-12T21:00:00Z").use { db ->
            assertEquals(LocalDate.parse("2026-12-13"),db.readingDay(edition)!!.date)
        }
    }

    @Test fun lateReturnOnlyRedistributesUnconfirmedPagesAndDeferralPreservesOriginalDue() {
        open("2026-12-12T20:00:00Z").use { db ->
            db.setDeadline("k",edition,cairo,30)
            db.startPlan("p",1,3,cairo,refs)
            val today=db.planDay()!!
            db.memorize("m","p",today.date,refs.take(1))
            db.confirmReading("c",edition,0,101)
        }
        open("2026-12-27T10:00:00Z").use { db ->
            assertEquals((102..135).toList(),db.readingDay(edition)!!.pending)
            val before = db.dueReviews().single()
            val deferred = db.rate("d",before.ref,null)!!
            assertEquals(before.due,deferred.due);assertEquals(before.interval,deferred.interval)
            assertTrue(db.dueReviews().isEmpty())
            assertEquals(refs.subList(1,4),db.planDay()!!.pending)
        }
    }
}
