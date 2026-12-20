package com.daftari.app.ui.misc

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.daftari.app.CrashGuard
import com.daftari.app.review.db.ReviewDb
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import org.json.JSONArray
import org.json.JSONObject

/**
 * النسخة الاحتياطية: زيب واحد جواه `backup.json` + `review.db` + تسجيلات `tasmee/`
 * + **`manifest.json`** فيه حجم وSHA-256 لكل مدخل.
 *
 * قواعد صارمة، وكلها اتحطت بعد مراجعة وجدت إن غيابها بيمسح حفظ المستخدم:
 * ١) **الكتابة بترمي استثناء لو فشلت**، ما بتبلعش. والعدد النهائي بيتقارن بالمطلوب.
 * ٢) **القراءة بترفض الزيب كله** لو أي مدخل حجمه أو هاشه مختلف عن القايمة. مفيش «نرجّع اللي نقدر».
 * ٣) **قاعدة المراجعة بتتبدّل ذريًّا**: فحص هيدر `SQLite format 3`، ثم `PRAGMA quick_check`،
 *    ثم نسخ لـ`review.db.new`، ثم rename. والقديمة بتفضل `review.db.bak`.
 * ٤) **التسجيلات بتتكتب في ملفات `.part` وبعدين rename**، فما بتتمسحش وهي بتتقرأ.
 */
object BackupZip {

    const val ENTRY_JSON = "backup.json"
    const val ENTRY_REVIEW = "review.db"
    const val ENTRY_MANIFEST = "manifest.json"
    const val DIR_TASMEE = "tasmee/"
    const val FORMAT = "daftari-backup/2"
    private const val STAGE_DIR = "pending_restore"
    private const val SQLITE_MAGIC = "SQLite format 3\u0000"

    /** فشل مقروء للمستخدم: الرسالة بتوصل للشاشة زي ما هي. */
    class ZipFailed(message: String) : Exception(message)

    private fun tasmeeDir(ctx: Context) = com.daftari.app.tasmee.TasmeeStore(ctx).recordingsDir(ctx)

    // ---------------------------------------------------------------- كتابة

    /**
     * بيكتب الزيب ويرجّع عدد المداخل (مع `backup.json` و`manifest.json`).
     * **بيرمي `ZipFailed` لو حصل أي خطأ** — مساحة خلصت، ملف اتقفل، أي حاجة.
     */
    fun write(ctx: Context, json: String, out: OutputStream): Int {
        val entries = LinkedHashMap<String, ByteArray>()
        entries[ENTRY_JSON] = json.toByteArray(Charsets.UTF_8)

        checkpointReviewDb(ctx)
        val dbFile = ctx.getDatabasePath(ReviewDb.NAME)
        if (dbFile.exists()) {
            if (!isSqlite(dbFile)) throw ZipFailed("قاعدة المراجعة على الجهاز مش ملف SQLite سليم، فوقفت التصدير.")
            entries[ENTRY_REVIEW] = dbFile.readBytes()
        }

        val dir = tasmeeDir(ctx)
        dir.listFiles()?.sortedBy { it.name }?.forEach { f ->
            if (f.isFile) entries[DIR_TASMEE + f.name] = f.readBytes()
        }

        val manifest = JSONObject().put("format", FORMAT).put("created", System.currentTimeMillis())
        val arr = JSONArray()
        for ((name, bytes) in entries) {
            arr.put(JSONObject().put("name", name).put("size", bytes.size).put("sha256", sha256(bytes)))
        }
        manifest.put("entries", arr)

        var written = 0
        try {
            ZipOutputStream(out).use { zip ->
                for ((name, bytes) in entries) {
                    zip.putNextEntry(ZipEntry(name))
                    zip.write(bytes)
                    zip.closeEntry()
                    written++
                }
                zip.putNextEntry(ZipEntry(ENTRY_MANIFEST))
                zip.write(manifest.toString().toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                written++
                zip.finish()
            }
        } catch (e: Throwable) {
            CrashGuard.log(e)
            throw ZipFailed("التصدير وقف في النص: " + (e.message ?: "خطأ غير معروف") + ". النسخة ناقصة، ماتعتمدهاش.")
        }
        val expected = entries.size + 1
        if (written != expected) throw ZipFailed("اتكتب " + written + " من " + expected + " مدخل. النسخة ناقصة.")
        return written
    }

    private fun checkpointReviewDb(ctx: Context) {
        try { ReviewDb.get(ctx).query("PRAGMA wal_checkpoint(FULL)", null).use { it.moveToFirst() } } catch (e: Throwable) { CrashGuard.log(e) }
    }

    // ---------------------------------------------------------------- قراءة

    /**
     * بيقرا النسخة. لو مش زيب (نسخة JSON قديمة) بيرجّع النص زي ما هو.
     * لو زيب: بيتحقق من القايمة الأول، **وما بيكتبش أي حاجة** لو فيه أي اختلاف.
     * بيرمي `ZipFailed` برسالة عربية مفهومة.
     */
    fun read(ctx: Context, bytes: ByteArray): String {
        if (!isZip(bytes)) return bytes.toString(Charsets.UTF_8)

        val manifest = readManifest(bytes)
            ?: throw ZipFailed("الملف زيب بس مش نسخة من دفتري (مفيش قايمة تحقق جواه).")
        val expected = LinkedHashMap<String, Pair<Long, String>>()
        val arr = manifest.optJSONArray("entries") ?: throw ZipFailed("قايمة التحقق في النسخة تالفة.")
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val name = o.optString("name")
            if (name.isBlank()) continue
            expected[name] = o.optLong("size", -1) to o.optString("sha256")
        }
        if (expected.isEmpty()) throw ZipFailed("قايمة التحقق فاضية.")

        // مرور أول: قراءة كل المداخل في الذاكرة والتحقق منها. مفيش كتابة قبل التحقق.
        val blobs = LinkedHashMap<String, ByteArray>()
        val problems = ArrayList<String>()
        ZipInputStream(bytes.inputStream()).use { zis ->
            var e: ZipEntry? = zis.nextEntry
            while (e != null) {
                val name = e.name
                if (name != ENTRY_MANIFEST) {
                    val data = try { zis.readBytes() } catch (x: Throwable) { throw ZipFailed("الزيب اتقطع وأنا بقراه: " + (x.message ?: "")) }
                    val want = expected[name]
                    if (want == null) problems.add(name + " (مش في القايمة)")
                    else {
                        if (data.size.toLong() != want.first) problems.add(name + " (حجمه " + data.size + " بدل " + want.first + ")")
                        else if (sha256(data) != want.second) problems.add(name + " (بصمته مختلفة)")
                        else blobs[name] = data
                    }
                }
                zis.closeEntry()
                e = zis.nextEntry
            }
        }
        val missing = expected.keys.filter { !blobs.containsKey(it) && it != ENTRY_MANIFEST }
        if (problems.isNotEmpty() || missing.isNotEmpty()) {
            // أسماء المداخل بتتسجل في سجل الأعطال للمتابعة، والرسالة للمستخدم بأعداد —
            // مفيش أسماء ملفات ولا مسارات على الشاشة.
            CrashGuard.log(IllegalStateException("backup mismatch: bad=" + problems.joinToString(",") + " missing=" + missing.joinToString(",")))
            val parts = ArrayList<String>()
            if (problems.isNotEmpty()) parts.add("فيه " + com.daftari.app.ArCount.count(problems.size.toLong(), "ملف تالف واحد", "ملفان تالفان", "ملفات تالفة", "ملفًا تالفًا", com.daftari.app.U.arabicMode))
            if (missing.isNotEmpty()) parts.add("ناقص " + com.daftari.app.ArCount.count(missing.size.toLong(), "ملف واحد", "ملفان", "ملفات", "ملفًا", com.daftari.app.U.arabicMode))
            throw ZipFailed("النسخة مش سليمة (" + parts.joinToString(" و") + ")، ومحدش اتكتب على جهازك.")
        }

        // مرور تاني: الكتابة بعد ما اتأكدنا إن كل حاجة سليمة.
        var json = ""
        for ((name, data) in blobs) {
            when {
                name == ENTRY_JSON -> json = data.toString(Charsets.UTF_8)
                name == ENTRY_REVIEW -> stageReviewDb(ctx, data)
                name.startsWith(DIR_TASMEE) -> writeRecording(ctx, name.removePrefix(DIR_TASMEE), data)
            }
        }
        if (json.isBlank()) throw ZipFailed("النسخة مفيهاش ملف البيانات جواها.")
        return json
    }

    private fun readManifest(bytes: ByteArray): JSONObject? {
        // ٢٠٢٦/١٢/٢٠ — عيب حقيقي اتكشف لما رجّعنا `BackupStagingTest` من الحجر: زيب مقطوع كان
        // بيرمي `java.io.EOFException` من `closeEntry` **بره** أي معالجة، بدل `ZipFailed`.
        // يعني المستخدم اللي بيختار ملف ناقص كان بياخد استثناء مش مفهوم بدل
        // «النسخة مش سليمة، ومحدش اتكتب على جهازك». التست كان بيطلب `ZipFailed` والكود ماكانش بيديه.
        return try {
            ZipInputStream(bytes.inputStream()).use { zis ->
                var e: ZipEntry? = zis.nextEntry
                while (e != null) {
                    if (e.name == ENTRY_MANIFEST) {
                        return try { JSONObject(zis.readBytes().toString(Charsets.UTF_8)) } catch (x: Throwable) { null }
                    }
                    zis.closeEntry()
                    e = zis.nextEntry
                }
            }
            null
        } catch (x: Throwable) {
            throw ZipFailed("النسخة مقطوعة أو مش زيپ سليم: " + (x.message ?: ""))
        }
    }

    /** التسجيل بيتكتب في `.part` وبعدين rename — الملف الأصلي ما بيتمسحش وهو بيتقرأ. */
    private fun writeRecording(ctx: Context, fileName: String, data: ByteArray) {
        if (fileName.isBlank() || fileName.contains('/')) return
        val dir = tasmeeDir(ctx)
        try { dir.mkdirs() } catch (e: Throwable) {}
        val tmp = File(dir, fileName + ".part")
        val target = File(dir, fileName)
        try {
            tmp.writeBytes(data)
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) throw IllegalStateException("rename failed")
        } catch (e: Throwable) { CrashGuard.log(e); try { tmp.delete() } catch (x: Throwable) {} }
    }

    fun isZip(b: ByteArray): Boolean = b.size > 3 && b[0] == 0x50.toByte() && b[1] == 0x4B.toByte()

    private fun sha256(b: ByteArray): String = try {
        MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { String.format("%02x", it) }
    } catch (e: Throwable) { "" }

    // ---------------------------------------------------------------- قاعدة المراجعة

    private fun stageDir(ctx: Context) = File(ctx.filesDir, STAGE_DIR).apply { mkdirs() }

    private fun stageReviewDb(ctx: Context, data: ByteArray) {
        try { File(stageDir(ctx), ENTRY_REVIEW).writeBytes(data) } catch (e: Throwable) { CrashGuard.log(e) }
    }

    fun hasPendingReviewDb(ctx: Context): Boolean = File(ctx.filesDir, "$STAGE_DIR/$ENTRY_REVIEW").exists()

    /** أول ١٦ بايت من ملف SQLite: `SQLite format 3\0`. */
    fun isSqlite(f: File): Boolean = try {
        if (!f.exists() || f.length() < 16) false
        else f.inputStream().use { i ->
            val head = ByteArray(16)
            var read = 0
            while (read < 16) { val n = i.read(head, read, 16 - read); if (n <= 0) break; read += n }
            read == 16 && String(head, Charsets.ISO_8859_1) == SQLITE_MAGIC
        }
    } catch (e: Throwable) { false }

    /** فحص سلامة للقراءة بس. بيرجّع true لو القاعدة سليمة. */
    fun quickCheck(f: File): Boolean = try {
        val db = SQLiteDatabase.openDatabase(f.path, null, SQLiteDatabase.OPEN_READONLY)
        try {
            db.rawQuery("PRAGMA quick_check", null).use { c -> c.moveToFirst() && c.getString(0).equals("ok", ignoreCase = true) }
        } finally { try { db.close() } catch (e: Throwable) {} }
    } catch (e: Throwable) { CrashGuard.log(e); false }

    /**
     * بتتنادى من `DaftariApp.onCreate` قبل أي حاجة تفتح قاعدة المراجعة
     * (السطر ٣٤، و`LegacyImport.start` السطر ٤٢).
     *
     * الترتيب: هيدر → `quick_check` → نسخ لـ`.new` → الاحتفاظ بالقديمة `.bak` → rename ذري.
     * **ما بتمسحش القاعدة الحالية غير بعد ما الجديدة تثبت إنها سليمة.**
     */
    fun applyPendingReviewDb(ctx: Context): Boolean {
        val staged = File(ctx.filesDir, "$STAGE_DIR/$ENTRY_REVIEW")
        if (!staged.exists()) return false
        val target = ctx.getDatabasePath(ReviewDb.NAME)
        return try {
            if (!isSqlite(staged)) { staged.delete(); return false }
            if (!quickCheck(staged)) { staged.delete(); return false }
            target.parentFile?.mkdirs()
            val fresh = File(target.path + ".new")
            staged.copyTo(fresh, overwrite = true)
            if (!isSqlite(fresh)) { fresh.delete(); staged.delete(); return false }
            if (target.exists()) {
                val bak = File(target.path + ".bak")
                bak.delete()
                target.copyTo(bak, overwrite = true)
            }
            File(target.path + "-wal").delete()
            File(target.path + "-shm").delete()
            if (!fresh.renameTo(target)) throw IllegalStateException("rename failed")
            staged.delete()
            true
        } catch (e: Throwable) { CrashGuard.log(e); false }
    }
}
