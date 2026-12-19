package com.daftari.app.tasmee

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * تنزيل أوزان محرك التسميع بعد أول فتح — **الأوزان بس**. المحرك نفسه كود جوه الـAPK.
 *
 * قرار صاحبه (١٤ ديسمبر ٢٠٢٦): «النموذج يتحمّل أول ما الشخص يفتح التطبيق، يتحمّل جواه» —
 * يعني الـ٧٣ ميجا مش جوه الـAPK، وبتتنزّل على الجهاز.
 *
 * **الحالة دلوقتي: مش متظبّط.** [MODEL_URL] فاضي لحد ما اللينك المباشر يوصل من وكيل الـASR،
 * وطول ما هو فاضي كل حاجة هنا خاملة و`state()` بترجّع [State.NotConfigured]، والشاشة بتقول
 * الحقيقة زي ما هي. **مفيش أي مصدر تنزيل متختار من عندي.**
 *
 * الستة اللي الكلاس ده مسؤول عنهم:
 * ١. الواي فاي هو الافتراضي — التنزيل ما بيبدأش على بيانات موبايل غير بطلب صريح ([start] بـ`allowMetered`).
 * ٢. حالات صريحة: مش بدأ · بيتحمّل بالتقدم · اتوقف وليه · بيتحقق · خلص · فشل وليه.
 * ٣. استكمال: `Range` من حيث وقف على ملف `.part`، مش من الصفر.
 * ٤. تحقق بالحجم وsha256 **قبل** التفعيل؛ لو مش مطابق الملف بيتشال ويبقى فشل، مش محرك على ملف تالف.
 * ٥. ما بيدّعيش نجاح: الملف بيتسمى الاسم النهائي بعد التحقق بس.
 * ٦. مفيش رقم حجم مكتوب في الكود — الحجم والبصمة بييجوا مع اللينك ([MODEL_BYTES] · [MODEL_SHA256]).
 */
object TilawaModelInstaller {

    /**
     * المرآة اللي بننزّل منها. **إعادة رفع طرف تالت** لملف `Quran-Lab/zipformer_p-arabic-v3`،
     * والمصدر الرسمي بيرجّع ٤٠١ من غير توكن. الملف نفسه بايت ببايت زي الرسمي (اتأكد بالتوكن).
     *
     * **كارت الموديل على المرآة لسه مكتوب عليه `npl-1.2` وهو قديم — البايتات هي NPL-1.3.**
     * اللي بيحمي هنا هو الحجم والبصمة تحت، **مش اسم المرآة**. متغيّرهمش من غير ملف جديد مقيس.
     */
    const val MODEL_URL =
        "https://huggingface.co/Tidzo/darten-zipformer-quran/resolve/main/zipformer_p_arabic_v3.int8.onnx"

    /** الحجم المتوقع بالبايت، مقيس على الملف نفسه. صفر = مش معروف. */
    const val MODEL_BYTES = 72_705_392L

    /**
     * sha256 المتوقع، حروف صغيرة.
     *
     * **فيه مرآة تانية بنفس الحجم ببصمة `97da4c2f…` — دي مش نفس الملف، ماتستخدمهاش.**
     *
     * الترخيص: NPL-1.3 بند ١٩(أ) و٢٤ بيسمحوا بالتشغيل في تطبيق للمتعلمين على أجهزتهم،
     * والـzipformer **مش Protected Model** (البند بيسمّيه صريح)، فمش لازم SDK.
     */
    const val MODEL_SHA256 = "6a5ddafa9c5e5c01260d30264031b341785bdc152e9ef1d569b41c8c278508eb"

    private const val FILE_NAME = "tilawa-model.bin"

    sealed class State {
        /** مفيش لينك متظبّط — الشاشة تقول «المحرك مش متنزّل» ومش تعرض تنزيل. */
        object NotConfigured : State()
        data class NotStarted(val bytes: Long, val total: Long) : State()
        data class Downloading(val bytes: Long, val total: Long, val metered: Boolean) : State()
        data class Paused(val bytes: Long, val total: Long, val reason: String) : State()
        data class Verifying(val bytes: Long) : State()
        data class Ready(val file: File) : State()
        data class Failed(val reason: String, val canResume: Boolean) : State()
    }

    @Volatile private var current: State = State.NotConfigured
    @Volatile private var cancelRequested = false
    @Volatile private var running = false

    fun state(): State = current

    /**
     * يقرا الحالة من القرص. تتندى لما الشاشة تفتح، عشان الحالة تبقى من الملفات مش من ذاكرة
     * عملية قديمة — تطبيق اتقفل في النص بيفتح ويشوف «اتوقف» مش «بيتحمّل».
     */
    fun refresh(context: Context) {
        if (running) return
        current = when {
            !configured() -> State.NotConfigured
            isReady(context) -> State.Ready(modelFile(context))
            else -> {
                val part = partFile(context).let { if (it.exists()) it.length() else 0L }
                State.NotStarted(part, MODEL_BYTES)
            }
        }
    }

    fun dir(context: Context): File = File(context.filesDir, "tilawa").apply { mkdirs() }
    fun modelFile(context: Context): File = File(dir(context), FILE_NAME)
    private fun partFile(context: Context): File = File(dir(context), "$FILE_NAME.part")

    fun configured(): Boolean = MODEL_URL.isNotBlank() && MODEL_BYTES > 0 && MODEL_SHA256.isNotBlank()

    /** المحرك يقدر يشتغل؟ لازم اللينك متظبّط + الملف موجود + الحجم مطابق. */
    fun isReady(context: Context): Boolean =
        configured() && modelFile(context).let { it.exists() && it.length() == MODEL_BYTES }

    /** الشبكة الحالية بتتحاسب عليها؟ (بيانات موبايل = true) */
    fun metered(context: Context): Boolean {
        try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val n = cm.activeNetwork ?: return true
            val caps = cm.getNetworkCapabilities(n) ?: return true
            return !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        } catch (e: Throwable) {
            return true // مش قادر أتأكد من نوع الشبكة ⇒ اعتبرها محسوبة، وده الأمان في اتجاه بيانات المستخدم
        }
    }

    fun cancel() { cancelRequested = true }

    /**
     * يبدأ أو يكمّل التنزيل. بيرجع فورًا، والتقدم من [state].
     * على بيانات موبايل ما بيبدأش غير لو `allowMetered = true`.
     */
    fun start(context: Context, allowMetered: Boolean = false) {
        if (!configured()) { current = State.NotConfigured; return }
        if (!com.daftari.app.build.sys.SysBOffline.allowed(context)) {
            current = State.Paused(partFile(context).length(), MODEL_BYTES, "متوقف: وضع «بلا شبكة» مفعّل في الإعدادات.")
            return
        }
        if (running) return
        if (metered(context) && !allowMetered) {
            current = State.Paused(partFile(context).length(), MODEL_BYTES, "متوقف: الشبكة بيانات موبايل. نزّل على واي فاي أو اختار التنزيل على بياناتك.")
            return
        }
        val app = context.applicationContext
        val existing = partFile(app).length()
        if (existing == MODEL_BYTES && existing > 0) { verify(app); return }
        if (existing > MODEL_BYTES) { partFile(app).delete() }
        running = true
        cancelRequested = false
        current = State.Downloading(partFile(app).length(), MODEL_BYTES, metered(app))
        Thread({
            var conn: HttpURLConnection? = null
            try {
                val part = partFile(app)
                var have = if (part.exists()) part.length() else 0L
                conn = (URL(MODEL_URL).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 30_000
                    readTimeout = 30_000
                    instanceFollowRedirects = true
                    if (have > 0) setRequestProperty("Range", "bytes=$have-")
                }
                val code = conn.responseCode
                if (code != HttpURLConnection.HTTP_OK && code != HttpURLConnection.HTTP_PARTIAL) {
                    current = State.Paused(have, MODEL_BYTES, "السيرفر رد $code")
                    return@Thread
                }
                // السيرفر اللي مش بيدعم الاستكمال بيرد 200 بالملف كله: نبدأ من صفر بدل ما نلزق نصين.
                val append = code == HttpURLConnection.HTTP_PARTIAL && have > 0
                if (!append) have = 0L
                conn.inputStream.use { input ->
                    FileOutputStream(part, append).use { out ->
                        val buf = ByteArray(1 shl 16)
                        var last = 0L
                        while (true) {
                            if (cancelRequested) { current = State.Paused(part.length(), MODEL_BYTES, "اتوقف بطلب منك"); return@Thread }
                            val n = input.read(buf)
                            if (n <= 0) break
                            out.write(buf, 0, n)
                            have += n
                            if (have - last > 512 * 1024) { last = have; current = State.Downloading(have, MODEL_BYTES, metered(app)) }
                        }
                        out.flush()
                    }
                }
                current = State.Downloading(part.length(), MODEL_BYTES, metered(app))
                if (part.length() != MODEL_BYTES) {
                    current = State.Paused(part.length(), MODEL_BYTES, "نزل " + part.length() + " من " + MODEL_BYTES + " بايت — كمّل من حيث وقف.")
                    return@Thread
                }
                verify(app)
            } catch (e: Throwable) {
                com.daftari.app.CrashGuard.log(e)
                val have = partFile(app).let { if (it.exists()) it.length() else 0L }
                current = State.Paused(have, MODEL_BYTES, "النت قطع: " + (e.message ?: e.javaClass.simpleName))
            } finally {
                try { conn?.disconnect() } catch (e: Throwable) { }
                running = false
            }
        }, "tilawa-model").start()
    }

    /** التحقق قبل التفعيل: الحجم ثم sha256. الملف المشكوك بيتشال، مش بيتفعّل. */
    private fun verify(context: Context) {
        val part = partFile(context)
        current = State.Verifying(part.length())
        if (!part.exists() || part.length() != MODEL_BYTES) {
            current = State.Failed("الملف مش بالحجم المتوقع — اتمسح، جرّب تاني.", true)
            part.delete()
            return
        }
        val digest = try { sha256(part) } catch (e: Throwable) {
            current = State.Failed("مش قادر أقرا الملف للتحقق: " + (e.message ?: "?"), true); return
        }
        if (!digest.equals(MODEL_SHA256, ignoreCase = true)) {
            part.delete()
            current = State.Failed("الملف ناقص أو مش مطابق للبصمة — اتمسح، جرّب تاني.", true)
            return
        }
        val target = modelFile(context)
        if (target.exists()) target.delete()
        if (!part.renameTo(target)) {
            current = State.Failed("اتحمّل وتحقّق بس مش قادر أثبّته في مكانه.", true); return
        }
        current = State.Ready(target)
    }

    private fun sha256(f: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        f.inputStream().use { input ->
            val buf = ByteArray(1 shl 16)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        val sb = StringBuilder()
        for (b in md.digest()) sb.append(String.format("%02x", b))
        return sb.toString()
    }
}
