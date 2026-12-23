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
        val pcm = TasmeeAudio.readWav(wav)
        if (pcm == null || pcm.isEmpty()) {
            Log.e(TAG, "TASMEE_WAV ok=false ${wav.name}")
            return null
        }
        Log.i(TAG, String.format(Locale.US, "TASMEE_WAV ok=true sec=%.1f samples=%d",
            pcm.size.toFloat() / SAMPLE_RATE, pcm.size))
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
        return try {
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
                QuranDb.ayahs(context, s).map { it.second }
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

    /** المسار كامل: ملف صوت ← نص ← `POSITION`. */
    fun run(context: Context, wav: File): SurahPosition.Hit? {
        val text = recognize(context, wav) ?: return null
        return position(context, text)
    }
}
