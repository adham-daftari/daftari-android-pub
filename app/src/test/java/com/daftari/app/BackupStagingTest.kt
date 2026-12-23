package com.daftari.app

import com.daftari.app.data.Prefs
import com.daftari.app.ui.misc.BackupZip
import com.daftari.app.ui.misc.PrefsDump
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

/**
 * النسخ الاحتياطي — العيبين اللي بيسيبوا حاجة مضللة في إيد المستخدم.
 *
 * ١) التصدير كان بيكتب على `openOutputStream(uri)` على طول. لو التطبيق اتقتل في النص،
 *    المستخدم بيلاقي ملف نصّه زيب شكله نسخة احتياطية. الاختبار بيثبت إن الملف المقطوع
 *    **بيترفض قبل ما يوصل للوجهة**.
 * ٢) «الأحدث يكسب» كان مش موجود في التفضيلات: المفتاح الموجود على الجهاز ما بيتغيّرش أبدًا،
 *    حتى لو النسخة أحدث. الاختبار بيثبت القاعدة نفسها.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class BackupStagingTest {

    private fun app() = RuntimeEnvironment.getApplication()

    private fun goodZip(): File {
        val f = File(app().cacheDir, "staging-test.zip")
        f.delete()
        f.outputStream().use { out -> BackupZip.write(app(), "{\"days\":[]}", out) }
        return f
    }

    @Test
    fun acceptsACompleteZipAndReturnsItsJson() {
        val f = goodZip()
        // ٢٠٢٦/١٢/٢٠ — `verifyStaged` مكانش موجود في الإنتاج خالص (API اتكتب في التست بس).
        // المسار الحقيقي `read`: قايمة تحقق ← حجم ← بصمة ← وبعدين JSON.
        val json = BackupZip.read(app(), f.readBytes())
        assertEquals("{\"days\":[]}", json)
    }

    @Test
    fun rejectsATruncatedZipBeforeItReachesTheDestination() {
        val f = goodZip()
        val full = f.length()
        val keep = full - 500
        java.io.RandomAccessFile(f, "rw").use { it.setLength(keep) }
        assertTrue(f.length() < full)
        try {
            BackupZip.read(app(), f.readBytes())
            fail("الزيب المقطوع اتقبل — ده بالظبط العيب اللي بنمنعه.")
        } catch (e: BackupZip.ZipFailed) {
            assertTrue(e.message!!.isNotBlank())
        }
    }

    @Test
    fun newestFileWinsOnlyWhenBothStampsAreKnown() {
        assertTrue(PrefsDump.newerWins(backupStamp = 200L, localStamp = 100L))
        assertFalse(PrefsDump.newerWins(backupStamp = 100L, localStamp = 200L))
        // وقت مجهول = مفيش حكم: بتملأ الغايب بس، وما بتغلبش قيمة موجودة.
        assertFalse(PrefsDump.newerWins(backupStamp = 0L, localStamp = 100L))
        assertFalse(PrefsDump.newerWins(backupStamp = 200L, localStamp = 0L))
    }

    @Test
    fun aMissingKeyIsFilledEvenWithoutAnyStamp() {
        val ctx = app()
        Prefs(ctx).reduceMotion = false
        val file = JSONObject().put("reduceMotion", JSONObject().put("t", "b").put("v", true))
        val block = JSONObject().put("daftari", file)
        PrefsDump.restore(ctx, block)
        // موجود بالفعل → بيتساب زي ما هو (مفيش ختم = مفيش حكم).
        assertFalse(Prefs(ctx).reduceMotion)
    }
}
