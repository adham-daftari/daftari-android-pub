package com.daftari.app

import com.daftari.sync.HlcClock
import com.daftari.sync.MergeEngine
import com.daftari.sync.Restore
import com.daftari.sync.SyncPolicy
import com.daftari.sync.SyncWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ٢٠٢٦/١٢/٢٠ — `sync/Restore` كان **بلا أي تست**، وهو المسار اللي بيشتغل في اليوم اللي
 * المستخدم محتاج فيه النسخة الاحتياطية فعلًا. لو الاسترجاع بيفشل، هو مش هيعرف غير في اليوم ده.
 *
 * التست بيشتغل على الدورة كاملة مش على `opsFor` لوحدها:
 * **اكتب قيمة → امسح → اقرا المهملات → استرجع → قارن القيمة بالحرف.**
 * المهملات هنا منطقية (مشتقة من سجل العمليات)، فالمقارنة على `materialize()` — وهي اللي
 * الشاشات بتقرا منها.
 */
class SyncRestoreRoundTripTest {

    private fun writer(device: String = "devA"): SyncWriter {
        var t = 1_000L
        return SyncWriter(HlcClock(device) { t++ })
    }

    @Test
    fun deleteThenRestoreBringsTheExactSameValueBack() {
        val w = writer()
        val m = MergeEngine()
        val rec = "days:2026-12-20"
        assertTrue("السجل لازم يكون مسموح له يطلع من الجهاز", SyncPolicy.mayLeaveRecord(rec))

        assertTrue("الكتابة الأولى", w.set(rec, "note", "قيمة أصلية فيها عربي ٣"))
        m.applyAll(w.drain())
        assertEquals("قيمة أصلية فيها عربي ٣", m.materialize()[rec]?.fields?.get("note"))

        assertTrue("المسح", w.del(rec))
        m.applyAll(w.drain())
        assertNull("بعد المسح السجل مش موجود", m.materialize()[rec])

        val trash = m.trashEntries().firstOrNull { it.record == rec }
        assertNotNull("المهملات لازم فيها مدخل للسجل الممسوح", trash)

        val n = Restore.opsFor(trash!!, w)
        assertTrue("الاسترجاع لازم يكتب عمليات (كتب $n)", n > 0)
        m.applyAll(w.drain())

        val back = m.materialize()[rec]
        assertNotNull("السجل رجع بعد الاسترجاع", back)
        assertEquals("القيمة لازم ترجع بنفس الحروف", "قيمة أصلية فيها عربي ٣", back!!.fields["note"])
    }

    @Test
    fun restoreSurvivesASecondDeleteAfterwards() {
        // الدورة مرتين: مسح → استرجاع → مسح تاني → استرجاع تاني. لو الختم القديم بيسيطر،
        // الاسترجاع التاني بيرجع سجل ميت.
        val w = writer()
        val m = MergeEngine()
        val rec = "days:2026-12-21"
        w.set(rec, "note", "أ")
        m.applyAll(w.drain())

        repeat(2) { round ->
            w.del(rec)
            m.applyAll(w.drain())
            val trash = m.trashEntries().firstOrNull { it.record == rec }
            assertNotNull("جولة $round: مدخل مهملات", trash)
            assertTrue("جولة $round: عمليات استرجاع", Restore.opsFor(trash!!, w) > 0)
            m.applyAll(w.drain())
            assertNotNull("جولة $round: السجل رجع", m.materialize()[rec])
        }
    }

    @Test
    fun restoringASetRecordPutsEveryMemberBackOneByOne() {
        // المفاتيح من نوع «مجموعة» بتتخزن في المهملات كقيمة واحدة مفصولة بفاصلة،
        // والاسترجاع لازم يرجّعها عضو عضو (ADD) مش كسطر واحد.
        val w = writer()
        val m = MergeEngine()
        val rec = "prefs:bookmarks"
        assertTrue("bookmarks لازم تكون مسموحة", SyncPolicy.mayLeaveRecord(rec))
        val members = listOf("baqara:1", "kahf:10", "ikhlas:1")
        members.forEach { assertTrue("إضافة $it", w.add(rec, "value", it)) }
        m.applyAll(w.drain())

        w.del(rec)
        m.applyAll(w.drain())
        val trash = m.trashEntries().firstOrNull { it.record == rec }
        assertNotNull("مدخل مهملات للمجموعة", trash)

        val n = Restore.opsFor(trash!!, w)
        assertEquals("عضو لكل عملية", members.size, n)
        m.applyAll(w.drain())
        val back = m.materialize()[rec]
        assertNotNull("المجموعة رجعت", back)
        assertEquals("نفس الأعضاء", members.toSet(), (back!!.sets["value"] ?: emptyList()).toSet())
    }
}
