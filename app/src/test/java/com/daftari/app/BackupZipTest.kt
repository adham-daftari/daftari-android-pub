package com.daftari.app

import android.content.Context
import com.daftari.app.ui.misc.BackupZip
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.json.JSONArray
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

/**
 * النسخة الاحتياطية: زيب فيه `backup.json` + `review.db` + `tasmee/` + قايمة تحقق.
 *
 * الاختبارات دي بتثبت **الرفض** مش النجاح بس: زيب تالف، مدخل بصمته غلط، قاعدة مراجعة مش
 * قاعدة بيانات، ومساحة خلصت في النص. كل واحدة منها كانت قبل الإصلاح بتعدّي كأنها نجحت.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class BackupZipTest {

    private fun ctx() = RuntimeEnvironment.getApplication()

    private fun sha(b: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { String.format("%02x", it) }

    private fun realSqlite(name: String): File {
        val app = ctx()
        val f = app.getDatabasePath(name)
        f.parentFile?.mkdirs()
        val db = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(f, null)
        try { db.execSQL("CREATE TABLE IF NOT EXISTS t(x INTEGER)") } finally { db.close() }
        return f
    }

    @Test
    fun zipRoundTripsJsonAndRecordings() {
        val app = ctx()
        val dir = com.daftari.app.tasmee.TasmeeStore(app).recordingsDir(app)
        dir.mkdirs()
        File(dir, "rec_1.m4a").writeBytes(byteArrayOf(1, 2, 3, 4))

        val json = """{"version":1,"prefs_all":{}}"""
        val out = ByteArrayOutputStream()
        val n = BackupZip.write(app, json, out)
        assertTrue("الزيب فيه backup.json والتسجيل والقايمة", n >= 3)
        val bytes = out.toByteArray()
        assertTrue(BackupZip.isZip(bytes))

        File(dir, "rec_1.m4a").delete()
        val text = BackupZip.read(app, bytes)
        assertEquals("نص backup.json لازم يرجع زي ما هو", json, text)
        val restored = File(dir, "rec_1.m4a")
        assertTrue("التسجيل رجع", restored.exists())
        assertEquals(4, restored.length().toInt())
        assertFalse("ملف .part ما بيفضلش", File(dir, "rec_1.m4a.part").exists())
    }

    @Test
    fun plainJsonBackupStillReads() {
        val app = ctx()
        val text = """{"version":1}"""
        assertEquals("نسخة JSON قديمة لازم تتقرا زي ما هي", text, BackupZip.read(app, text.toByteArray(Charsets.UTF_8)))
        assertFalse(BackupZip.isZip(text.toByteArray(Charsets.UTF_8)))
    }

    @Test
    fun manifestMismatchRejectsEverything() {
        val app = ctx()
        val payload = """{"version":1,"prefs_all":{}}""".toByteArray(Charsets.UTF_8)
        // قايمة بتقول بصمة غلط: لازم الزيب كله يترفض قبل أي كتابة
        val manifest = JSONObject().put("format", BackupZip.FORMAT)
            .put("entries", JSONArray().put(
                JSONObject().put("name", BackupZip.ENTRY_JSON).put("size", payload.size).put("sha256", sha("حاجة تانية".toByteArray()))
            ))
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z ->
            z.putNextEntry(ZipEntry(BackupZip.ENTRY_JSON)); z.write(payload); z.closeEntry()
            z.putNextEntry(ZipEntry(BackupZip.ENTRY_MANIFEST)); z.write(manifest.toString().toByteArray()); z.closeEntry()
        }
        try {
            BackupZip.read(app, out.toByteArray())
            fail("كان لازم يرفض الزيب")
        } catch (e: BackupZip.ZipFailed) {
            assertTrue("الرسالة بتقول إن النسخة مش سليمة", e.message!!.contains("مش سليمة"))
        }
    }

    @Test
    fun corruptZipIsRejected() {
        val app = ctx()
        val out = ByteArrayOutputStream()
        BackupZip.write(app, """{"version":1}""", out)
        val b = out.toByteArray()
        val mid = b.size / 2
        b[mid] = (b[mid].toInt() xor 0xFF).toByte()
        try {
            BackupZip.read(app, b)
            fail("كان لازم يرفض الزيب التالف")
        } catch (e: BackupZip.ZipFailed) {
            assertTrue(true)
        }
    }

    @Test
    fun writeFailsLoudlyWhenTheStreamDies() {
        val app = ctx()
        val failing = object : OutputStream() {
            private var n = 0
            override fun write(b: Int) { n++; if (n > 200) throw IOException("disk full") }
            override fun write(b: ByteArray, off: Int, len: Int) { n += len; if (n > 200) throw IOException("disk full") }
        }
        try {
            BackupZip.write(app, """{"version":1,"pad":"${"x".repeat(4000)}"}""", failing)
            fail("كان لازم يرمي بدل ما يقول تم")
        } catch (e: BackupZip.ZipFailed) {
            assertTrue("الرسالة بتقول إن النسخة ناقصة", e.message!!.contains("ناقصة"))
        }
    }

    @Test
    fun twoByteReviewDbIsRefusedAndTheRealOneSurvives() {
        val app = ctx()
        val real = realSqlite("review.db")
        val before = real.length()
        val stage = File(app.filesDir, "pending_restore").apply { mkdirs() }
        File(stage, "review.db").writeBytes(byteArrayOf(9, 9))
        assertFalse("ملف بايتين مش قاعدة بيانات", BackupZip.applyPendingReviewDb(app))
        assertTrue("القاعدة الحقيقية لازم تفضل", real.exists())
        assertEquals("وحجمها ما يتغيّرش", before, real.length())
    }

    @Test
    fun goodReviewDbIsSwappedAndTheOldOneKept() {
        val app = ctx()
        val real = realSqlite("review.db")
        val backup = File(app.cacheDir, "from-backup.db")
        backup.writeBytes(real.readBytes())
        val stage = File(app.filesDir, "pending_restore").apply { mkdirs() }
        File(stage, "review.db").writeBytes(backup.readBytes())

        assertTrue(BackupZip.applyPendingReviewDb(app))
        assertTrue("القاعدة القديمة محفوظة كـ.bak", File(real.path + ".bak").exists())
        assertFalse("الملف المستني اتشال", BackupZip.hasPendingReviewDb(app))
        assertTrue("القاعدة الجديدة سليمة", BackupZip.isSqlite(real))
    }
}
