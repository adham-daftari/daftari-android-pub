package com.daftari.app

import com.daftari.app.library.PackUpdate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ITM-0604: تحقق قبل، نسخة قبل، تحقق بعد، وتراجع لو أي خطوة فشلت. */
class PackUpdateTest {

    /** مخزن مزيّف: بنزرع فيه الفشل في الخطوة اللي عايزينها. */
    private class Fake(
        var stored: String? = "old",
        var failVerifyFor: String? = null,
        var failWrite: Boolean = false,
        var ignoreWrite: Boolean = false,
        var writeVerifiedOnly: String? = null
    ) : PackUpdate.Io {
        val log = ArrayList<String>()
        override fun current(): String? = stored
        override fun verify(id: String): String? {
            log.add("verify:$id")
            if (id == failVerifyFor) return "بصمة ملف مش مطابقة"
            if (writeVerifiedOnly != null && id == writeVerifiedOnly && !log.contains("wrote:$id")) return "الحزمة مش موجودة"
            return null
        }
        override fun write(id: String) {
            log.add("wrote:$id")
            if (failWrite) throw IllegalStateException("القرص ممتلئ")
            if (!ignoreWrite) stored = id
        }
        override fun restore(id: String?) { log.add("restore:$id"); stored = id }
    }

    @Test
    fun happyPathSwitchesAfterVerifying() {
        val io = Fake()
        val r = PackUpdate.apply("new", io)
        assertTrue("النتيجة مش Applied: $r", r is PackUpdate.Result.Applied)
        assertEquals("new", io.stored)
        // التحقق قبل الكتابة، مش بعدها بس
        assertTrue("مفيش تحقق قبل الكتابة: ${io.log}", io.log.indexOf("verify:new") < io.log.indexOf("wrote:new"))
    }

    @Test
    fun brokenPackIsRejectedBeforeAnyWrite() {
        val io = Fake(failVerifyFor = "new")
        val r = PackUpdate.apply("new", io)
        assertTrue("لازم Rejected: $r", r is PackUpdate.Result.Rejected)
        assertEquals("الحزمة الشغالة اتغيرت رغم إن الحزمة الجديدة مش سليمة", "old", io.stored)
        assertTrue("فيه كتابة حصلت قبل التحقق: ${io.log}", io.log.none { it.startsWith("wrote:") })
    }

    @Test
    fun writeFailureRestoresPreviousPack() {
        val io = Fake(failWrite = true)
        val r = PackUpdate.apply("new", io)
        assertTrue("لازم RolledBack: $r", r is PackUpdate.Result.RolledBack)
        assertEquals("old", io.stored)
        assertTrue("مفيش تراجع: ${io.log}", io.log.contains("restore:old"))
    }

    @Test
    fun silentWriteThatDoesNotStickIsRolledBack() {
        // الكتابة رجعت بنجاح لكن الحالة ما اتغيرتش — لازم يتلقط، مش يتقبل
        val io = Fake(ignoreWrite = true)
        val r = PackUpdate.apply("new", io)
        assertTrue("حالة ما اتغيرتش واتقبلت: $r", r is PackUpdate.Result.RolledBack)
        assertEquals("old", io.stored)
    }

    @Test
    fun postSwitchVerifyFailureRollsBack() {
        // الحزمة بتفشل في التحقق بعد التبديل: بنخلي verify ينجح قبل الكتابة ويفشل بعدها
        val io = object : PackUpdate.Io {
            var stored: String? = "old"
            var wrote = false
            override fun current(): String? = stored
            override fun verify(id: String): String? = if (wrote) "مش مقروءة بعد التبديل" else null
            override fun write(id: String) { wrote = true; stored = id }
            override fun restore(id: String?) { stored = id }
        }
        val r = PackUpdate.apply("new", io)
        assertTrue("لازم RolledBack: $r", r is PackUpdate.Result.RolledBack)
        assertEquals("old", io.stored)
    }

    @Test
    fun noCurrentPackStillWorksAndRollsBackToNothing() {
        val io = Fake(stored = null, failWrite = true)
        val r = PackUpdate.apply("new", io)
        assertTrue(r is PackUpdate.Result.RolledBack)
        assertNull("مفيش حزمة سابقة، فالمفروض يفضل فاضي", io.stored)
    }

    @Test
    fun verifyIsCalledExactlyTwiceOnSuccess() {
        val io = Fake()
        PackUpdate.apply("new", io)
        assertEquals("التحقق مش مرتين (قبل وبعد): ${io.log}", 2, io.log.count { it == "verify:new" })
    }
}
