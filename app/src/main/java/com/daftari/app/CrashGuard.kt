package com.daftari.app

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import java.io.File
import java.lang.ref.WeakReference

/**
 * شبكة أمان: أي استثناء غير متوقع في الواجهة لا يغلق التطبيق؛ يُسجَّل محليًا فقط (بدون إرسال لأي جهة)
 * ثم يعود المستخدم لشاشة "يومي". الاستثناءات في الخيوط الخلفية تُسجَّل ولا تُسقط التطبيق.
 * حد أمان: لو تكرر الخطأ بسرعة (حلقة أعطال) نتوقف عن الابتلاع حتى لا يعلق التطبيق.
 */
object CrashGuard {
    private var activity: WeakReference<MainActivity>? = null
    private val recent = ArrayDeque<Long>()
    @Volatile private var installed = false
    lateinit var appCtx: Context

    fun attach(a: MainActivity) { activity = WeakReference(a) }

    fun log(t: Throwable) {
        // ١٨ ديسمبر ٢٠٢٦: إلغاء الـcoroutine لما الشاشة تتقفل مش وقوع — `lifecycleScope`
        // بيتلغي مع خروج الشاشة، و`JobCancellationException` بلا سبب هو ده بالظبط.
        // قبل كده كل مسار في الجولة كان بيسجّل «وقوع» وهمي، والوقوع الحقيقي يغرق فيهم.
        // **الحد:** لو حد عمل `cancel()` غلط على job شغّال، برضه مفيش سبب، فبيتسجل
        // هنا كسطر debug مش كوقوع. اللي معاه سبب (استثناء جوّه) بيتسجل وقوع عادي.
        if (t is kotlinx.coroutines.CancellationException && t.cause == null) {
            try { android.util.Log.d("DAFTARI_CRASH", "إلغاء عادي (خروج شاشة) · الشاشة: " + currentScreen()) } catch (e: Throwable) {}
            return
        }
        // ١٤ ديسمبر ٢٠٢٦: السجل بيتكتب في مكانين. `filesDir` هو الأساس، والتنزيلات نسخة
        // المستخدم يقدر يفتحها ويبعتها من غير ما يشغّل التطبيق. الكتابة في التنزيلات
        // محاولة زيادة: لو فشلت لأي سبب، `filesDir` زي ما هو والـlog ما بيرميش.
        val line = java.util.Date().toString() + " · الشاشة: " + currentScreen() + "\n" +
            android.util.Log.getStackTraceString(t) + "\n----\n"
        // ١٤ ديسمبر ٢٠٢٦ (تشخيص): نفس الـstack على logcat، مش في الملف بس.
        try { android.util.Log.e("DAFTARI_CRASH", line) } catch (e: Throwable) {}
        try {
            if (!::appCtx.isInitialized) return   // الإقلاع وقع قبل install: مفيش مسار نكتب فيه
            val f = File(appCtx.filesDir, "crash.log")
            if (f.length() > 100_000) f.delete()
            f.appendText(line)
        } catch (e: Throwable) { }
        try { writeToDownloads(line) } catch (e: Throwable) { }
    }

    /** اسم الملف في مجلد التنزيلات. */
    private const val DL_NAME = "daftari-crash.txt"

    /**
     * نسخة السجل في مجلد التنزيلات باسم ثابت [DL_NAME]، ملحقة مش مستبدلة.
     *
     * أندرويد ١٠+ (API 29): `MediaStore.Downloads` — مفيش صلاحية مطلوبة. بندوّر على الملف
     * بالاسم: لو موجود بنلحق عليه، ولو لأ بننشئه مرة واحدة. على ٩ وأقل: المسار العام
     * المباشر، وبس لو `WRITE_EXTERNAL_STORAGE` ممنوح — غير كده بنسكت.
     */
    private fun writeToDownloads(line: String) {
        try {
            if (android.os.Build.VERSION.SDK_INT >= 29) {
                val resolver = appCtx.contentResolver
                val col = android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI
                var id = -1L
                try {
                    resolver.query(
                        col, arrayOf(android.provider.MediaStore.MediaColumns._ID),
                        android.provider.MediaStore.MediaColumns.DISPLAY_NAME + "=?",
                        arrayOf(DL_NAME), null
                    )?.use { c -> if (c.moveToFirst()) id = c.getLong(0) }
                } catch (e: Throwable) { id = -1L }
                val uri = if (id > 0) android.content.ContentUris.withAppendedId(col, id)
                else resolver.insert(col, android.content.ContentValues().apply {
                    put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, DL_NAME)
                    put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "text/plain")
                    put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS)
                })
                uri?.let { resolver.openOutputStream(it, "wa")?.use { os -> os.write(line.toByteArray()) } }
            } else {
                val ok = try {
                    appCtx.checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
                        android.content.pm.PackageManager.PERMISSION_GRANTED
                } catch (e: Throwable) { false }
                if (!ok) return
                val dir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
                dir?.mkdirs()
                File(dir, DL_NAME).appendText(line)
            }
        } catch (e: Throwable) { }
    }

    /** اسم الشاشة اللي كانت مفتوحة — بيتكتب في أول كل مدخل عشان نعرف العطل فين. */
    fun currentScreen(): String = try {
        val a = activity?.get()
        val f = a?.supportFragmentManager?.findFragmentById(R.id.container)
        f?.javaClass?.simpleName ?: a?.javaClass?.simpleName ?: "غير معروف"
    } catch (e: Throwable) { "غير معروف" }

    /** نص ملف الأعطال كامل، أو نص فاضي لو مفيش أعطال. */
    fun readLog(): String = try {
        val f = File(appCtx.filesDir, "crash.log")
        if (f.exists()) f.readText() else ""
    } catch (e: Throwable) { "" }

    /**
     * نسخة من ملف الأعطال جوه cache/shares للمشاركة عبر FileProvider.
     * ملفات التطبيق الخاصة مش بتتقري من تطبيقات تانية، فالمشاركة محتاجة نسخة في مكان مسموح.
     */
    fun shareCopy(ctx: Context): File? = try {
        val src = File(appCtx.filesDir, "crash.log")
        if (!src.exists()) null else {
            val dir = File(ctx.cacheDir, "shares"); dir.mkdirs()
            val out = File(dir, "crash.log")
            out.writeText(src.readText())
            out
        }
    } catch (e: Throwable) { log(e); null }

    /** يرجع true لو ينفع نكمل (مش حلقة أعطال) */
    fun allow(): Boolean {
        val now = System.currentTimeMillis()
        recent.addLast(now)
        while (recent.size > 0 && now - recent.first() > 3000) recent.removeFirst()
        return recent.size <= 5
    }

    /** عدّاد الانهيارات المتتالية: علامة «يعمل» تُرفع عند الإقلاع وتُزال بعد دقيقة استقرار */
    fun streak(ctx: Context): Int = ctx.getSharedPreferences("daftari_crash", Context.MODE_PRIVATE).getInt("streak", 0)
    fun safeMode(ctx: Context): Boolean = streak(ctx) >= 3
    fun resetStreak(ctx: Context) { ctx.getSharedPreferences("daftari_crash", Context.MODE_PRIVATE).edit().putInt("streak", 0).putBoolean("running", false).apply() }

    fun install(ctx: Context) {
        appCtx = ctx.applicationContext
        if (installed) return
        installed = true
        try {
            val sp = ctx.getSharedPreferences("daftari_crash", Context.MODE_PRIVATE)
            val streak = if (sp.getBoolean("running", false)) sp.getInt("streak", 0) + 1 else 0
            sp.edit().putInt("streak", streak).putBoolean("running", true).apply()
            Handler(Looper.getMainLooper()).postDelayed({ try { resetStreak(ctx) } catch (e: Throwable) {} }, 60_000)
        } catch (e: Throwable) {}
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { th, t ->
            log(t)
            if (th !== Looper.getMainLooper().thread && allow()) return@setDefaultUncaughtExceptionHandler // خيط خلفي: نكمل
            previous?.uncaughtException(th, t)
        }
        if (android.os.Build.FINGERPRINT == "robolectric") return
        Handler(Looper.getMainLooper()).post {
            while (true) {
                try { Looper.loop() } catch (t: Throwable) {
                    log(t)
                    if (!allow()) throw t
                    recover()
                }
            }
        }
    }

    private fun recover() {
        val a = activity?.get() ?: return
        if (android.os.Build.FINGERPRINT == "robolectric") return
        Handler(Looper.getMainLooper()).post {
            try {
                Toast.makeText(a, "حدثت مشكلة في هذه الشاشة، وأعدناك إلى شاشة يومي", Toast.LENGTH_LONG).show()
                a.goHomeSafely()
            } catch (e: Throwable) { log(e) }
        }
    }
}
