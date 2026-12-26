package com.daftari.app.tasmee

import android.content.Context
import android.util.Log
import com.daftari.app.R
import com.daftari.app.quran.QuranDb
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineRecognizer
import com.k2fsa.sherpa.onnx.OnlineRecognizerConfig
import com.k2fsa.sherpa.onnx.OnlineZipformer2CtcModelConfig
import java.io.File
import java.util.Locale

/**
 * ٢٣ ديسمبر ٢٠٢٦ — **المحرك نفسه: صوت ← نص ← موضع في المصحف.**
 *
 * المدخل صوت، المخرج سطر واحد:
 *
 *     POSITION surah=108 from=1 to=3 ratio=0.84
 *
 * وده **الموضع بس** — كشف الغلط (سقط/تشويه) مش هنا ومش في نطاق الشغل ده دلوقتي.
 * الحكم على «فين بقرا» بيتاخد من [SurahPosition] اللي اتقاس على تسجيلات صاحب المشروع.
 *
 * **الموديل مش في الـAPK:** [TilawaModelInstaller] هو اللي بينزّله ويتحقق منه.
 * ملف التوكنات صغير (٢٫٣ ك.ب) فمركّب في `res/raw/tasmee_tokens.txt` ومابيتنزّلش.
 * **مفيش محرك بيشتغل على ملف ناقص:** أي شرط مش متحقق بيطبع `ok=false` مع السبب ويرجّع null.
 */
object TasmeeEngine {

    private const val TAG = "DAFTARI_TASMEE"
    const val SAMPLE_RATE = 16000
    private const val FEATURE_DIM = 80
    // ٢٣ ديسمبر ٢٠٢٦ — التوكنات في `res/raw` مش في `assets`: مجلد `assets` بيتفضّى
    // ويتنسخ من ريبو المحتوى في كل بناء (`.gitignore` بيمنع أي حاجة تتكمّد فيه)،
    // فأي ملف أحطه هناك بيختفي من الحزمة. `res/raw` جزء من الريبو وبيتشحن مع الـAPK.
    private const val TOKENS_RAW = R.raw.tasmee_tokens
    private const val TOKENS_NAME = "tokens.txt"

    fun dir(context: Context): File = File(context.filesDir, "tilawa").apply { mkdirs() }

    /** نفس الملف اللي المستودع نزّله — بنقراه من مكانه، مش بننسخه. */
    fun modelFile(context: Context): File = TilawaModelInstaller.modelFile(context)

    /** ملف التوكنات: بيتنسخ من `res/raw` أول مرة، وبعدها بيتقرا من القرص. */
    fun tokensFile(context: Context): File? {
        val f = File(dir(context), TOKENS_NAME)
        if (f.isFile && f.length() > 0) return f
        return try {
            context.resources.openRawResource(TOKENS_RAW).use { i ->
                f.outputStream().use { o -> i.copyTo(o) }
            }
            if (f.length() > 0) f else null
        } catch (e: Throwable) {
            Log.e(TAG, "TASMEE_TOKENS ok=false ${e.javaClass.simpleName}")
            null
        }
    }

    fun ready(context: Context): Boolean =
        TilawaModelInstaller.isReady(context) && tokensFile(context) != null

    /** صوت ← نص. null مع `TASMEE_ENGINE ok=false <السبب>` لو أي حاجة ناقصة. */
    fun recognize(context: Context, wav: File): String? {
        val model = modelFile(context)
        val tokens = tokensFile(context)
        if (!model.isFile || model.length() != TilawaModelInstaller.MODEL_BYTES || tokens == null) {
            Log.e(TAG, "TASMEE_ENGINE ok=false model=${if (model.isFile) model.length() else -1} tokens=${tokens != null}")
            return null
        }
        val read = TasmeeAudio.readWav(wav)
        if (read == null || read.samples.isEmpty()) {
            Log.e(TAG, "TASMEE_WAV ok=false ${wav.name}")
            return null
        }
        val pcm = read.samples
        // ٢٣ ديسمبر ٢٠٢٦ — **بنفحص معدل الملف مش بنفترضه.** لو الملف ٤٤١٠٠ وإحنا بنمرّره
        // كـ١٦٠٠٠، الصوت بيبطأ والموضع بيزحف — غلط بيبان كإنه غلط في المحرك.
        if (read.rate != SAMPLE_RATE) {
            Log.e(TAG, "TASMEE_WAV ok=false rate=" + read.rate + " want=" + SAMPLE_RATE)
            return null
        }
        Log.i(TAG, String.format(Locale.US, "TASMEE_WAV ok=true sec=%.3f rate=%d samples=%d",
            pcm.size.toFloat() / SAMPLE_RATE, read.rate, pcm.size))
        // ٢٣ ديسمبر ٢٠٢٦ — أول جزء من الصوت: لو التسجيل بيبدأ مقطوع، الآية الأولى
        // بتسقط من المدى والتغطية بتنزل، والنتيجة تبان كإنها غلط في المحرك.
        val n10 = minOf(10, pcm.size)
        val first10 = (0 until n10).joinToString(",") { (pcm[it] * 32768f).toInt().toString() }
        Log.i(TAG, "TASMEE_SAMPLES first10=" + first10)
        fun rms(from: Int, to: Int): Double {
            val a = maxOf(0, from)
            val b = minOf(pcm.size, to)
            if (b <= a) return 0.0
            var acc = 0.0
            for (i in a until b) {
                val v = pcm[i] * 32768.0
                acc += v * v
            }
            return Math.sqrt(acc / (b - a))
        }
        val half = SAMPLE_RATE / 2
        Log.i(TAG, String.format(Locale.US, "TASMEE_RMS first500ms=%.0f last500ms=%.0f",
            rms(0, half), rms(pcm.size - half, pcm.size)))
        var mx = -32768
        var mn = 32767
        for (v in pcm) {
            val s = (v * 32768f).toInt()
            if (s > mx) mx = s
            if (s < mn) mn = s
        }
        Log.i(TAG, "TASMEE_PEAK max=" + mx + " min=" + mn)
        // ٢٦ ديسمبر ٢٠٢٦ — **إنشاء الإعدادات جوّه الـtry.** الإعدادات من كلاسات sherpa
        // نفسها، وأول لمسة لكلاس منهم بتشغّل تحميل المكتبة الأصلية. برّه الـtry كان أي
        // `UnsatisfiedLinkError` هيطلع **كراش** بدل `TASMEE_ENGINE ok=false` في اللوج —
        // وفي نسخة `mini` (بلا مكتبات أصلية) ده كان هيبقى كراش عند أول تسميع.
        return try {
            val config = OnlineRecognizerConfig(
                featConfig = FeatureConfig(sampleRate = SAMPLE_RATE, featureDim = FEATURE_DIM),
                modelConfig = OnlineModelConfig(
                    zipformer2Ctc = OnlineZipformer2CtcModelConfig(model = model.absolutePath),
                    tokens = tokens.absolutePath,
                    numThreads = 2,
                    modelType = "zipformer2_ctc"
                ),
                enableEndpoint = false,
                decodingMethod = "greedy_search"
            )
            val rec = OnlineRecognizer(assetManager = null, config = config)
            try {
                val stream = rec.createStream()
                stream.acceptWaveform(pcm, SAMPLE_RATE)
                stream.inputFinished()
                while (rec.isReady(stream)) rec.decode(stream)
                val text = rec.getResult(stream).text
                stream.release()
                // ٢٣ ديسمبر ٢٠٢٦ — أول ٤٠ حرف من النص في اللوج: لما الجهاز يطلع موضع
                // مختلف عن الساندبوكس، السطر ده بيقول إن الفرق في النص نفسه مش في القياس.
                val head = if (text.length > 40) text.substring(0, 40) else text
                Log.i(TAG, "TASMEE_ENGINE ok=true text_chars=" + text.length + " head=" + head)
                // ٢٤ ديسمبر ٢٠٢٦ — **النص الكامل، في debug بس.** قياس «إنذار غلط لكل كلمة»
                // على مصحف كامل محتاج النص اللي المحرك سمعه لكل ملف؛ من غير السطر ده
                // مفيش قياس، وأي رقم «لكل كلمة» يبقى مخترع. في الإصدار مش بيتطبع.
                // ٢٤ ديسمبر ٢٠٢٦ — **النص على أجزاء.** logcat بيقص الرسالة الطويلة عند
                // حدود ~٤ ك.ب، وسورة البقرة نصها أكبر من كده بكتير. مصحف كامل كان هيوصل
                // مقصوص والقياس يبقى غلط من غير ما حد يعرف. رقم الجزء في السطر والقارئ بيلمّهم.
                if (com.daftari.app.BuildConfig.DEBUG) {
                    val step = 3000
                    val parts = maxOf(1, (text.length + step - 1) / step)
                    for (k in 0 until parts) {
                        val from = k * step
                        val to = minOf(text.length, from + step)
                        Log.i(TAG, "TASMEE_TEXT " + (k + 1) + "/" + parts + " " + text.substring(from, to))
                    }
                }
                text
            } finally {
                rec.release()
            }
        } catch (e: Throwable) {
            Log.e(TAG, "TASMEE_ENGINE ok=false ${e.javaClass.simpleName}: ${e.message}")
            null
        }
    }

    /**
     * نص ← موضع. بيطبع سطر `POSITION` ويرجّع [SurahPosition.Hit].
     * `null` معناه النص ما وصلش لتغطية أي سورة — وده بيبان كـ`POSITION none`، مش سكوت.
     */
    fun position(context: Context, text: String): SurahPosition.Hit? {
        if (text.isBlank()) {
            Log.i(TAG, "POSITION none reason=empty_text")
            return null
        }
        val units = (1..114).map { listOf(it) }
        val cache = HashMap<Int, List<String>>()
        fun ayahsOf(s: Int): List<String> = cache.getOrPut(s) {
            try {
                // البسملة في أول آية من قاعدة التطبيق مش جزء من السورة (شوف stripBasmala)
                QuranDb.ayahs(context, s).map { SurahPosition.stripBasmala(s, it.second) }
            } catch (e: Throwable) {
                Log.e(TAG, "TASMEE_QURAN ok=false sura=$s ${e.javaClass.simpleName}")
                emptyList()
            }
        }
        val hit = SurahPosition.locate(text, units) { s -> ayahsOf(s) }
        if (hit == null) {
            Log.i(TAG, "POSITION none reason=no_coverage text_chars=${text.length}")
            return null
        }
        Log.i(TAG, String.format(Locale.US, "POSITION surah=%s from=%d to=%d ratio=%.2f",
            hit.unit.joinToString("+"), hit.fromAyah, hit.toAyah, hit.ratio))
        return hit
    }

    /**
     * ٢٤ ديسمبر ٢٠٢٦ — **النص والموضع مع بعض.**
     * وضع الإخفاء محتاج نص المحرك نفسه مش الموضع بس: الإسقاط بيتقرر من محاذاة النص
     * المسمع مع كلمات الآية. `run` بترجّع الموضع بس، فكان لازم مسار بيرجّع الاتنين
     * من غير ما يتشغّل المحرك مرتين (التشغيل تقيل: ١١ ثانية لسورة كاملة في الساندبوكس).
     */
    data class Outcome(val text: String, val hit: SurahPosition.Hit?)

    /** نص المحرك + الموضع. `null` معناه إن المحرك ما اشتغلش (سبب في اللوج). */
    fun runOutcome(context: Context, wav: File): Outcome? {
        val text = recognize(context, wav) ?: return null
        return Outcome(text, position(context, text))
    }

    /** المسار كامل: ملف صوت ← نص ← `POSITION`. */
    fun run(context: Context, wav: File): SurahPosition.Hit? = runOutcome(context, wav)?.hit
}
