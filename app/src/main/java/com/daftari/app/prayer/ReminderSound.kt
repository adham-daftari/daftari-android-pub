package com.daftari.app.prayer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.OpenableColumns
import androidx.core.app.NotificationCompat
import com.daftari.app.CrashGuard
import com.daftari.app.R
import com.daftari.app.data.Prefs
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar

/** عبارة ذكر قصيرة من القائمة الموثّقة. q = (سورة، آية) لو كان معها نص قرآني من بيانات Tanzil المضمّنة. */
data class Phrase(val id: String, val text: String, val book: String, val num: String, val q: Pair<Int, Int>?) {
    val ref get() = (if (book == "bukhari") "صحيح البخاري" else "صحيح مسلم") + "، رقم " + num + " (ترقيم مصدر البيانات)"
}

/**
 * صوت التنبيهات بأصوات بشرية فقط: ملف يختاره المستخدم من هاتفه لكل تنبيه (يُنسخ لتخزين التطبيق)،
 * وآية الصلاة على النبي (الأحزاب ٥٦) بصوت العفاسي من mp3quran (مقطع صغير يُخزَّن بعد أول تحميل).
 * بلا ملف: يعمل صوت الإشعار الافتراضي. لا نطق آلي في أي مكان.
 * القواعد: لا يُشغَّل الملف والهاتف على الصامت/الاهتزاز ولا في ساعات الهدوء، مع تركيز صوتي مؤقت يخفض الأصوات الأخرى.
 */
object ReminderSound {
    /** الأنواع الثابتة وأسماؤها */
    val KINDS = linkedMapOf("pre" to "قبل الأذان (الصلاة قريبة)", "iqama" to "قامت الصلاة", "dhikr" to "الذكر المتناوب", "jumuah" to "تذكير الجمعة", "fast" to "تذكير الصيام")
    const val CH_Q = "prayer_plus_quiet"
    const val SALAWAT = "salawat"
    private const val UA = "Daftari/3.5 (personal Android app; contact: owner)"
    private val ui = Handler(Looper.getMainLooper())
    @Volatile private var fetching = false

    // ---------- قوائم ومفاتيح ----------
    fun phrases(ctx: Context): List<Phrase> = try {
        val a = JSONObject(ctx.assets.open("dhikr_list.json").bufferedReader(Charsets.UTF_8).use { it.readText() }).getJSONArray("items")
        (0 until a.length()).map { val o = a.getJSONObject(it)
            Phrase(o.getString("id"), o.getString("t"), o.getString("k"), o.getString("n"), o.optJSONArray("q")?.let { q -> q.getInt(0) to q.getInt(1) }) }
    } catch (e: Throwable) { CrashGuard.log(e); emptyList() }
    fun key(kind: String) = if (kind in KINDS) kind else "p_$kind"
    fun phraseOn(p: Prefs, id: String) = p.getB("ph_on_$id", false)
    fun phraseInterval(p: Prefs, id: String) = p.getI("ph_int_$id", 60)
    fun alafasyOn(p: Prefs) = p.getB("ph_alafasy", false)

    // ---------- القواعد (قابلة للاختبار) ----------
    fun ringerNormal(ctx: Context): Boolean = try { (ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager).ringerMode == AudioManager.RINGER_MODE_NORMAL } catch (e: Throwable) { true }
    fun inQuietNow(p: Prefs): Boolean { val c = Calendar.getInstance(); return PrayerPlus.inQuiet(c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE), p.quietFrom, p.quietTo) }
    fun allowedNow(ctx: Context): Boolean = ringerNormal(ctx) && !inQuietNow(Prefs(ctx))

    fun userFile(ctx: Context, kind: String): File? = Prefs(ctx).getS("rs_path_" + key(kind))?.let { File(it) }?.takeIf { it.exists() && it.length() > 0 }
    fun userName(ctx: Context, kind: String): String? = Prefs(ctx).getS("rs_name_" + key(kind))
    fun alafasyFile(ctx: Context) = File(File(ctx.filesDir, "rsound"), "alafasy_33_56.mp3")
    /** الملف الذي سيُشغَّل لهذا النوع الآن (بغض النظر عن القواعد): ملف المستخدم أولًا، ثم العفاسي لآية الصلاة على النبي */
    fun fileFor(ctx: Context, kind: String): File? {
        userFile(ctx, kind)?.let { return it }
        // ١٩ ديسمبر ٢٠٢٦: حزمة النوع المختارة — بعد ملف المستخدم وقبل المضمّن.
        SoundPacks.fileFor(ctx, kind)?.let { return it }
        chosenBundled(ctx, kind)?.let { return it }
        autoBundled(ctx, kind)?.let { return it }
        if (kind == SALAWAT && alafasyOn(Prefs(ctx))) alafasyFile(ctx).takeIf { it.exists() && it.length() > 1000 }?.let { return it }
        return bundled(ctx, kind)
    }
    /** الصوت الافتراضي المضمّن (صوت صاحب التطبيق نفسه): لقبل الأذان وللإقامة فقط */
    fun hasBundled(kind: String) = kind == "pre" || kind == "iqama"
    // ١٩ ديسمبر ٢٠٢٦ — مقاطع أذكار OpenDua (صوت محمد جمعة) اتشالت من الحزمة بقرار صاحبه:
    // «مش عاوز الشيخ ده خالص». الملفات والترخيص والإسناد خرجوا مع بعض — ملف مش موجود
    // مايحتاجش إسناد. اللي بيفضل: الإشعار بصوت الهاتف، أو ملف يختاره المستخدم بنفسه.
    /**
     * صوت كل نوع إشعار من مكتبة الأصوات المضمّنة.
     * 2026-12-13: القائمة بقت فاضية بقرار التراخيص — مكتبة `assets/sounds` كانت مسحوبة من تطبيق تجاري
     * (Madar Software) وخرجت من الحزمة. النتيجة: playAlert بيرجع false، والإشعار بيرجع لقناة النظام بصوتها الافتراضي.
     */
    val APP_ALERT: Map<String, String> = emptyMap()
    /** ملف صوت من المكتبة بعد نسخه من الأصول */
    fun libraryFile(ctx: Context, id: String): File? {
        return try {
            val snd = library(ctx).firstOrNull { it.id == id } ?: return null
            val out = File(File(ctx.filesDir, "rsound"), "lib_" + id + "." + snd.file.substringAfterLast("."))
            if (!out.exists() || out.length() < 500) {
                out.parentFile?.mkdirs()
                ctx.assets.open(snd.file).use { i -> out.outputStream().use { o -> i.copyTo(o) } }
            }
            out.takeIf { it.length() > 500 }
        } catch (e: Throwable) { null }
    }
    /** يشغّل صوتًا من المكتبة بالمعرّف (للتسبيح والتنبيهات القصيرة)، ويرجع true لو بدأ */
    fun playLibrary(ctx: Context, id: String): Boolean {
        return try {
            val f = libraryFile(ctx, id)
            // ITM-0158: القرار في مكان واحد — صوت بلا سطر ترخيص مايتشغّلش،
            // والمستخدم بيرجع لصوت النظام بدل الصمت.
            if (f == null || !SoundPolicy.mayPlay(id, true)) {
                com.daftari.app.tools.T.logEvent(ctx, "sound_refused", id + " — " + SoundPolicy.reason(id, f != null))
                return false
            }
            start(ctx, f)
        } catch (e: Throwable) { CrashGuard.log(e); false }
    }

    /** يشغّل صوت المكتبة لهذا النوع لو القواعد سمحت. يرجع true لو بدأ التشغيل (فيتسكّت صوت الإشعار). */
    fun playAlert(ctx: Context, kind: String): Boolean {
        return try {
            if (!allowedNow(ctx)) return false
            val id = APP_ALERT[kind] ?: return false
            val f = libraryFile(ctx, id)
            if (f == null || !SoundPolicy.mayPlay(id, true)) {
                com.daftari.app.tools.T.logEvent(ctx, "sound_refused", id + " — " + SoundPolicy.reason(id, f != null))
                return false
            }
            start(ctx, f)
        } catch (e: Throwable) { CrashGuard.log(e); false }
    }

    /** مكتبة الأصوات المضمّنة: تُقرأ من assets/sounds/sounds.json. 2026-12-13: المكتبة خرجت من الحزمة، فالقراءة بترجع فاضية بهدوء بدل ما ترمي استثناء كل مرة. */
    data class Snd(val id: String, val name: String, val file: String)
    // ٢٠ ديسمبر ٢٠٢٦ — السطر واحد والسبب بيتغيّر: `no_file` (الملف مش في الحزمة) ·
    // `zero_entries` (الملف موجود وفاضي) · `parse:<Exception>` (الملف تالف).
    // قبل كده كان بيتسجل في حالة `no_file` بس، وحالتين تانيين كانوا بيرجعوا فاضيين بالسكوت.
    private fun logEmpty(reason: String) {
        android.util.Log.i("DAFTARI_SOUND", "reminder_sound_library=empty reason=" + reason)
    }

    fun library(ctx: Context): List<Snd> = try {
        val raw = try { ctx.assets.open("sounds/sounds.json").bufferedReader(Charsets.UTF_8).use { it.readText() } }
                  catch (e: java.io.FileNotFoundException) { null }
        if (raw == null) { logEmpty("no_file"); emptyList() } else {
            val a = JSONObject(raw).getJSONArray("sounds")
            val out = (0 until a.length()).map { val o = a.getJSONObject(it); Snd(o.getString("id"), o.getString("name"), o.getString("file")) }
            if (out.isEmpty()) logEmpty("zero_entries")
            out
        }
    } catch (e: Throwable) { CrashGuard.log(e); logEmpty("parse:" + e.javaClass.simpleName); emptyList() }
    /** الصوت المضمّن المختار لهذا التنبيه (إن اختار المستخدم واحدًا من المكتبة) */
    fun chosenBundled(ctx: Context, kind: String): File? = Prefs(ctx).getS("rs_bid_" + key(kind))?.let { id ->
        try { val out = File(File(ctx.filesDir, "rsound"), "snd_" + id + "." + id.substringAfterLast(".")) ; library(ctx).firstOrNull { it.id == id }?.let { snd ->
            if (!out.exists() || out.length() < 500) { out.parentFile?.mkdirs(); ctx.assets.open(snd.file).use { i -> out.outputStream().use { o -> i.copyTo(o) } } }
            out.takeIf { it.length() > 500 }
        } } catch (e: Throwable) { null }
    }
    /** اسم الصوت المضمّن المختار — null لو الاختيار المحفوظ بقى بيشاور على صوت مش في المكتبة (بعد ما المكتبة خرجت). */
    fun chosenBundledName(ctx: Context, kind: String): String? = Prefs(ctx).getS("rs_bid_" + key(kind))
        ?.let { id -> library(ctx).firstOrNull { it.id == id }?.name }
    fun setBundled(ctx: Context, kind: String, id: String?) { Prefs(ctx).putS("rs_bid_" + key(kind), id) }
    /** الربط التلقائي من أول تشغيل: كل ذكر له مقطع مطابق بنصه في المكتبة يشغّله بلا أي إعداد من المستخدم */
    // 2026-12-13: المكتبة خرجت من الحزمة، فالمسار بيرجع null قبل أي قراءة لملف صوت مرفق.
    fun autoBundled(ctx: Context, kind: String): File? = if (library(ctx).isEmpty()) null else try {
        val a = JSONObject(ctx.assets.open("sounds/sounds.json").bufferedReader(Charsets.UTF_8).use { it.readText() }).getJSONArray("sounds")
        var file: String? = null
        for (i in 0 until a.length()) { val o = a.getJSONObject(i)
            val kinds = o.optJSONArray("for_kinds")
            val kindHit = o.optString("for_kind") == kind || (kinds != null && (0 until kinds.length()).any { kinds.optString(it) == kind })
            if (o.optString("for_phrase") == kind || kindHit) { file = o.getString("file"); break } }
        file?.let { f -> val out = File(File(ctx.filesDir, "rsound"), "auto_" + kind + "." + f.substringAfterLast("."))
            if (!out.exists() || out.length() < 500) { out.parentFile?.mkdirs(); ctx.assets.open(f).use { i -> out.outputStream().use { o -> i.copyTo(o) } } }
            out.takeIf { it.length() > 500 } }
    } catch (e: Throwable) { null }
    fun bundled(ctx: Context, kind: String): File? {
        if (!hasBundled(kind)) return null
        return try {
            val out = File(File(ctx.filesDir, "rsound"), "default_" + kind + ".mp3")
            val asset = "voice/${kind}_default.mp3"
            if (!out.exists() || out.length() < 1000) { out.parentFile?.mkdirs(); ctx.assets.open(asset).use { i -> out.outputStream().use { o -> i.copyTo(o) } } }
            out.takeIf { it.length() > 1000 }
        } catch (e: Throwable) { null }
    }
    /** هل سيُشغَّل ملف صوتي فعلًا الآن؟ (فيُسكَت صوت الإشعار حتى لا يتكرر) */
    fun willPlay(ctx: Context, kind: String): Boolean = allowedNow(ctx) && fileFor(ctx, kind) != null

    // ---------- الاختيار والحفظ ----------
    fun setFile(ctx: Context, kind: String, uri: Uri): Boolean = try {
        val dir = File(ctx.filesDir, "rsound"); dir.mkdirs()
        val out = File(dir, key(kind) + ".aud")
        ctx.contentResolver.openInputStream(uri)?.use { i -> out.outputStream().use { o -> i.copyTo(o) } } ?: throw IllegalStateException("no stream")
        var name = "ملف صوتي"
        try { ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) name = it.getString(0) ?: name } } catch (e: Throwable) {}
        val p = Prefs(ctx); p.putS("rs_path_" + key(kind), out.absolutePath); p.putS("rs_name_" + key(kind), name)
        // اختيار واحد لكل نوع: ملف شخصي بيصفّر حزمة النوع.
        SoundPacks.categoryOf(kind)?.let { SoundPacks.setChosen(ctx, it, null) }
        true
    } catch (e: Throwable) { CrashGuard.log(e); false }
    fun clear(ctx: Context, kind: String) {
        val p = Prefs(ctx); p.getS("rs_path_" + key(kind))?.let { try { File(it).delete() } catch (e: Throwable) {} }
        p.putS("rs_path_" + key(kind), null); p.putS("rs_name_" + key(kind), null)
    }

    // ---------- التشغيل ----------
    /** يشغّل صوت هذا النوع لو سمحت القواعد ووُجد ملف. يرجع true لو بدأ التشغيل. */
    /**
     * قاعدة الكتم (١٦ ديسمبر ٢٠٢٦) — «الأذان لا يُكتم في أي وضع إلا بقرار صريح من المستخدم»:
     * - **ساعات الهدوء** (`inQuietNow`) و**صامت الهاتف** (`ringerNormal`) بيكتموا **التنبيهات العادية**.
     * - **الأذان** (قرار صاحبه ١٩ ديسمبر ٢٠٢٦، وده بيلغي قاعدة ١٦ ديسمبر): **بيحترم الصامت
     *   وعدم الإزعاج**. الشاشة والإشعار بيوصلوا، والصوت بيتكتم. الحكم في `AdhanRing.mayRing`،
     *   والإعداد «الأذان يرن حتى لو الموبايل مكتوم» (افتراضي مقفول) هو الطريقة الوحيدة للتجاوز.
     * - **القرار الصريح الوحيد** اللي بنحترمه = كتم المستخدم بنفسه من شاشة «الصلاة قدامي»
     *   (`silenceMin`)، اللي بيحط فلتر المقاطعة على `INTERRUPTION_FILTER_ALARMS` — [explicitSilence].
     * - مسار السيارة (AdhanReceiver:39) ومسار DND مش بيتلمسوا هنا.
     * ⚠ اللي بيعدّل بعدين: متعكسش القاعدة — الهدوء للتنبيهات، مش للأذان.
     */
    fun play(ctx: Context, kind: String): Boolean {
        val isAdhan = kind == "adhan"
        if (!isAdhan && !allowedNow(ctx)) return false
        // مسار الأذان هنا مش مستخدم حاليًا (AdhanReceiver بينادي AdhanPlayService مباشرة)،
        // بس البوابة موجودة عشان أي مسار جديد ما يعدّيهاش.
        if (isAdhan && !AdhanRing.mayRingNow(ctx)) return false
        if (isAdhan && explicitSilence(ctx)) return false
        val f = fileFor(ctx, kind) ?: return false
        return start(ctx, f, isAdhan)
    }

    /** كتم صريح من المستخدم: فلتر المقاطعة على ALARMS (بيتظبط في PrayerPlus عند «كتم»). */
    fun explicitSilence(ctx: Context): Boolean = try {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.isNotificationPolicyAccessGranted && nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALARMS
    } catch (e: Throwable) { false }
    fun start(ctx: Context, f: File, alarm: Boolean = false): Boolean = try {
        androidx.core.content.ContextCompat.startForegroundService(
            ctx,
            Intent(ctx, SoundService::class.java).putExtra("f", f.absolutePath).putExtra("alarm", alarm)
        ); true
    } catch (e: Throwable) { CrashGuard.log(e); false }

    /** زر التجربة: يشغّل بصرف النظر عن الصامت وساعات الهدوء (ضغطه المستخدم) ويرجع رسالة للعرض */
    fun test(ctx: Context, kind: String, onMsg: (String) -> Unit) {
        val warn = if (!ringerNormal(ctx)) " (هاتفك على الصامت/الاهتزاز: التنبيهات الحقيقية لن تشغّل الملف وهو كذلك)" else ""
        val f = fileFor(ctx, kind)
        if (f != null) { onMsg(if (start(ctx, f)) "يعمل الصوت الآن$warn" else "تعذّر تشغيل الملف"); return }
        if (kind == SALAWAT && alafasyOn(Prefs(ctx))) {
            onMsg("جارٍ تحميل مقطع الآية من mp3quran (مرة واحدة)...")
            fetchAlafasy(ctx) { ok -> ui.post { val g = fileFor(ctx, kind); onMsg(if (ok && g != null && start(ctx, g)) "يعمل الصوت الآن$warn" else "تعذّر تحميل المقطع (تحقق من الإنترنت). عند عدم توفره يعمل صوت الإشعار.") } }
            return
        }
        onMsg("لم تختر ملفًا لهذا التنبيه: يعمل صوت الإشعار الافتراضي للهاتف. اختر ملفًا بصوت من تحب.")
    }
    fun stop(ctx: Context) { try { ctx.stopService(Intent(ctx, SoundService::class.java)) } catch (e: Throwable) {} }

    // ---------- العفاسي: الأحزاب ٥٦ من mp3quran ----------
    /** يحدد بايتات الآية من توقيتها: الملف CBR (١٢٨ كيلوبت). يرجع (من، إلى) أو null */
    fun byteRange(startMs: Int, endMs: Int, kbps: Int = 128): Pair<Long, Long> =
        (startMs.toLong() * kbps / 8) to ((endMs + 120).toLong() * kbps / 8)
    /** يحمّل مقطع الآية (نحو ٣٢٠ كيلوبايت) مرة واحدة بطلب Range، ويخزّنه. لا يعيد المحاولة الفاشلة قبل ٦ ساعات. */
    fun fetchAlafasy(ctx: Context, done: (Boolean) -> Unit = {}) {
        if (!com.daftari.app.build.sys.SysBOffline.allowed(ctx)) { done(false); return }
        val app = ctx.applicationContext; val p = Prefs(app)
        if (alafasyFile(app).let { it.exists() && it.length() > 1000 }) { done(true); return }
        if (fetching) { done(false); return }
        val fh = p.getI("af_fail_h", 0); val nowH = (System.currentTimeMillis() / 3600_000L).toInt()
        if (fh != 0 && nowH - fh < 6) { done(false); return }
        fetching = true
        Thread {
            var ok = false
            try {
                val t = get("https://mp3quran.net/api/v3/ayat_timing?surah=33&read=123", null)
                val a = JSONArray(String(t, Charsets.UTF_8)); var s = -1; var e = -1
                for (i in 0 until a.length()) { val o = a.getJSONObject(i); if (o.optInt("ayah") == 56) { s = o.getInt("start_time"); e = o.getInt("end_time") } }
                if (s >= 0 && e > s) {
                    val (from, to) = byteRange(s, e)
                    val bytes = get("https://cdn.mp3quran.net/audio/mishary-alafasy/r1/033.mp3", "bytes=$from-$to")
                    if (bytes.size > 50_000) { val dir = File(app.filesDir, "rsound"); dir.mkdirs(); val tmp = File(dir, "af.tmp"); tmp.writeBytes(bytes); ok = tmp.renameTo(alafasyFile(app)) }
                }
            } catch (x: Throwable) { CrashGuard.log(x) }
            p.putI("af_fail_h", if (ok) 0 else (System.currentTimeMillis() / 3600_000L).toInt())
            fetching = false; done(ok)
        }.start()
    }
    private fun get(url: String, range: String?): ByteArray {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10000; c.readTimeout = 20000; c.setRequestProperty("User-Agent", UA); if (range != null) c.setRequestProperty("Range", range)
        try { if (c.responseCode !in 200..299) throw java.io.IOException("HTTP " + c.responseCode); return c.inputStream.use { it.readBytes() } } finally { c.disconnect() }
    }
}

/** خدمة قصيرة تشغّل ملف التنبيه بتركيز صوتي مؤقت، ثم تتوقف (حد أقصى ٦٠ ثانية) */
class SoundService : Service() {
    private var mp: MediaPlayer? = null; private var am: AudioManager? = null; private var focus: AudioFocusRequest? = null
    private val ui = Handler(Looper.getMainLooper())
    private val cap = Runnable { nextOrFinish() }
    /** طابور الأصوات: تنبيه جديد ما بيسكّتش اللي شغّال، بيستنى دوره */
    private val q = java.util.ArrayDeque<String>()
    /** الأذان بيتشغّل على USAGE_ALARM — لكن **بعد** بوابة `AdhanRing`، فمش تجاوز للصامت. */
    private var alarmMode = false
    override fun onBind(i: Intent?): IBinder? = null

    private fun finish() {
        ui.removeCallbacks(cap)
        q.clear()
        stopCurrent()
        try { if (Build.VERSION.SDK_INT >= 26) focus?.let { am?.abandonAudioFocusRequest(it) } } catch (e: Throwable) {}
        try { stopForeground(true) } catch (e: Throwable) {}; stopSelf()
    }
    private fun stopCurrent() {
        try { mp?.stop() } catch (e: Throwable) {}; try { mp?.release() } catch (e: Throwable) {}; mp = null
        com.daftari.app.build.sys.SysBAudio.release()
    }
    /** بعد انتهاء صوت: شغّل اللي في الطابور، ولو مفيش اقفل الخدمة */
    private fun nextOrFinish() {
        ui.removeCallbacks(cap)
        stopCurrent()
        if (!playNext()) finish()
    }
    private fun playNext(): Boolean {
        val path = q.pollFirst() ?: return false
        if (!File(path).exists()) return playNext()
        // البوابة: الترخيص + منع التشغيل المزدوج. الممنوع بيتخطّى للي بعده.
        val gate = com.daftari.app.build.sys.SysBAudio.claim(this, File(path).name)
        if (!gate.allowed) { CrashGuard.log(IllegalStateException("audio blocked: " + gate.reason)); return playNext() }
        return try {
            am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val usage = if (alarmMode) AudioAttributes.USAGE_ALARM else AudioAttributes.USAGE_MEDIA
            val attrs = AudioAttributes.Builder().setUsage(usage).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
            if (Build.VERSION.SDK_INT >= 26) {
                if (focus == null) { focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(attrs).build() }
                am?.requestAudioFocus(focus!!)
            }
            val m = MediaPlayer(); mp = m
            m.setAudioAttributes(attrs); m.setDataSource(path)
            m.setOnCompletionListener { nextOrFinish() }
            m.setOnErrorListener { _, _, _ -> nextOrFinish(); true }
            m.setOnPreparedListener { try { it.start() } catch (e: Throwable) { CrashGuard.log(e); nextOrFinish() } }
            m.prepareAsync(); ui.postDelayed(cap, 60_000)
            true
        } catch (e: Throwable) { CrashGuard.log(e); stopCurrent(); playNext() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // إيقاف صريح من إشعار التشغيل.
        if (intent?.action == "stop") { finish(); return START_NOT_STICKY }
        alarmMode = intent?.getBooleanExtra("alarm", false) ?: false
        try {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel("rsound", "تشغيل صوت تذكير", NotificationManager.IMPORTANCE_MIN).apply { setSound(null, null) })
            // زرار إيقاف: صوت الأذان بيشتغل رغم الصامت، فلازم المستخدم يقدر يوقفه بنفسه.
            val stopPi = PendingIntent.getService(
                this, 5602,
                Intent(this, SoundService::class.java).setAction("stop"),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val n: Notification = NotificationCompat.Builder(this, "rsound")
                .setSmallIcon(R.drawable.ic_prayer).setContentTitle("صوت التنبيه")
                .setPriority(NotificationCompat.PRIORITY_MIN)
                .addAction(0, "إيقاف الصوت", stopPi)
                .build()
            startForeground(5602, n)
        } catch (e: Throwable) { CrashGuard.log(e) }
        val path = intent?.getStringExtra("f")
        if (path == null || !File(path).exists()) { if (mp == null) finish(); return START_NOT_STICKY }
        q.addLast(path)
        if (mp == null) playNext()
        return START_NOT_STICKY
    }
    override fun onDestroy() { ui.removeCallbacks(cap); stopCurrent(); try { if (Build.VERSION.SDK_INT >= 26) focus?.let { am?.abandonAudioFocusRequest(it) } } catch (e: Throwable) {}; super.onDestroy() }
}
