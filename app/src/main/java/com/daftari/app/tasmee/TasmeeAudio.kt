package com.daftari.app.tasmee

import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import java.io.File
import java.io.RandomAccessFile
import java.util.Locale

/**
 * ٢٣ ديسمبر ٢٠٢٦ — **الصوت اللي المحرك بيسمعه.** تسجيل ١٦ كيلو هرتز أحادي PCM16 في ملف WAV.
 *
 * ليه WAV على القرص مش بافر في الذاكرة: نفس الملف بيتقرا بعدين للمحرك، وبيتبعت في أي
 * بلاغ مشكلة زي ما هو. ولما التيست على الجهاز بياخد ملف جاهز، بيدخل من نفس الباب —
 * فمسار «سجّل» ومسار «ملف» بيتقاسوا بنفس الكود.
 *
 * **مفيش رقم سحري في المدة:** `maxMs` بتيجي من اللي بينادي، والسقف هنا ١٢٠ ثانية.
 */
object TasmeeAudio {

    private const val TAG = "DAFTARI_TASMEE"

    fun recFile(context: Context): File = File(TasmeeEngine.dir(context), "rec.wav")

    /**
     * بيسجّل لحد `maxMs` أو لحد ما [stop] ترجّع true.
     * بيرجّع الملف، أو null والسبب في اللوج (`TASMEE_MIC ok=false ...`).
     */
    /** أعلى سعة مقبولة كـ«مفيش صوت» في أول ٣ ثواني (PCM16: المدى ٣٢٧٦٧). */
    private const val QUIET_PEAK = 300

    fun record(
        context: Context,
        maxMs: Int = 120_000,
        stop: () -> Boolean = { false },
        quietAfterMs: Int = 3_000,
        onQuiet: (() -> Unit)? = null,
    ): File? {
        val rate = TasmeeEngine.SAMPLE_RATE
        val min = AudioRecord.getMinBufferSize(
            rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
        )
        if (min <= 0) {
            Log.e(TAG, "TASMEE_MIC ok=false min=$min")
            return null
        }
        val rec = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                rate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                min * 2
            )
        } catch (e: Throwable) {
            Log.e(TAG, "TASMEE_MIC ok=false ${e.javaClass.simpleName}")
            return null
        }
        if (rec.state != AudioRecord.STATE_INITIALIZED) {
            Log.e(TAG, "TASMEE_MIC ok=false state=${rec.state}")
            rec.release()
            return null
        }
        val out = recFile(context)
        val buf = ShortArray(min)
        var bytes = 0
        try {
            rec.startRecording()
            RandomAccessFile(out, "rw").use { f ->
                f.setLength(0)
                f.write(wavHeader(0))
                val started = System.currentTimeMillis()
                // ٢٥ ديسمبر ٢٠٢٦ — كاشف سكوت: المستخدم يعرف إن الميك مش شغال في ٣ ثواني،
                // مش في دقيقتين. طلب الوالد. قبل كده الميك المكتوم كان بيخلّي التسجيل
                // يكمّل الدقيقتين وبعدها «ما سمعتش آية معروفة» — رسالة بتلوم القارئ على
                // ميك ساكت. القاعدة: أعلى سعة في أول ٣ ثواني تحت الحد ⇒ بلّغ.
                var peak = 0
                var quietTold = false
                while (!stop() && System.currentTimeMillis() - started < maxMs) {
                    val n = rec.read(buf, 0, buf.size)
                    if (n <= 0) break
                    for (i in 0 until n) {
                        val a = kotlin.math.abs(buf[i].toInt())
                        if (a > peak) peak = a
                    }
                    if (!quietTold && onQuiet != null &&
                        System.currentTimeMillis() - started >= quietAfterMs &&
                        peak < QUIET_PEAK
                    ) {
                        quietTold = true
                        Log.i(TAG, "TASMEE_MIC quiet=true peak=" + peak + " ms=" + quietAfterMs)
                        onQuiet()
                    }
                    val b = ByteArray(n * 2)
                    for (i in 0 until n) {
                        val v = buf[i].toInt()
                        b[i * 2] = (v and 0xff).toByte()
                        b[i * 2 + 1] = ((v shr 8) and 0xff).toByte()
                    }
                    f.write(b)
                    bytes += b.size
                }
                f.seek(0)
                f.write(wavHeader(bytes))
            }
        } catch (e: Throwable) {
            Log.e(TAG, "TASMEE_MIC ok=false ${e.javaClass.simpleName}: ${e.message}")
            return null
        } finally {
            try {
                rec.stop()
            } catch (e: Throwable) {
                // مش مشكلة: لو التسجيل ما بدأش أصلًا، `stop` بيرمي — مش عايزين نضيّع الملف
            }
            rec.release()
        }
        Log.i(TAG, String.format(Locale.US, "TASMEE_MIC ok=true bytes=%d sec=%.1f",
            bytes, bytes / 2f / rate))
        return out
    }

    /** هيدر WAV ٤٤ بايت: PCM16 أحادي بـ[TasmeeEngine.SAMPLE_RATE]. */
    private fun wavHeader(dataBytes: Int): ByteArray {
        val rate = TasmeeEngine.SAMPLE_RATE
        val b = ByteArray(44)
        fun ascii(at: Int, s: String) {
            for (i in s.indices) b[at + i] = s[i].code.toByte()
        }
        fun le32(at: Int, v: Int) {
            b[at] = (v and 0xff).toByte()
            b[at + 1] = ((v shr 8) and 0xff).toByte()
            b[at + 2] = ((v shr 16) and 0xff).toByte()
            b[at + 3] = ((v shr 24) and 0xff).toByte()
        }
        fun le16(at: Int, v: Int) {
            b[at] = (v and 0xff).toByte()
            b[at + 1] = ((v shr 8) and 0xff).toByte()
        }
        ascii(0, "RIFF")
        le32(4, 36 + dataBytes)
        ascii(8, "WAVE")
        ascii(12, "fmt ")
        le32(16, 16)
        le16(20, 1)              // PCM
        le16(22, 1)              // أحادي
        le32(24, rate)
        le32(28, rate * 2)       // بايت/ثانية
        le16(32, 2)              // محاذاة الكتلة
        le16(34, 16)             // بت/عيّنة
        ascii(36, "data")
        le32(40, dataBytes)
        return b
    }

    /**
     * بيقرا WAV ويرجّع عيّنات float في [-1, 1]. بيتخطّى أي شانك مش `data`،
     * عشان ملف اتولد بأداة تانية (ffmpeg مثلًا) يشتغل من غير تحويل يدوي.
     */
    /** عيّنات + معدل الملف زي ما هو مكتوب في الهيدر (مش بنعيد تشكيل). */
    class Wav(val samples: FloatArray, val rate: Int)

    fun readWav(f: File): Wav? {
        if (!f.isFile || f.length() < 44) return null
        val bytes = f.readBytes()
        if (bytes.size < 44) return null
        if (String(bytes, 0, 4, Charsets.US_ASCII) != "RIFF") return null
        var pos = 12
        var dataAt = -1
        var dataLen = 0
        var rate = 0
        while (pos + 8 <= bytes.size) {
            val id = String(bytes, pos, 4, Charsets.US_ASCII)
            val len = (bytes[pos + 4].toInt() and 0xff) or
                ((bytes[pos + 5].toInt() and 0xff) shl 8) or
                ((bytes[pos + 6].toInt() and 0xff) shl 16) or
                ((bytes[pos + 7].toInt() and 0xff) shl 24)
            if (id == "fmt " && len >= 8) {
                rate = (bytes[pos + 12].toInt() and 0xff) or
                    ((bytes[pos + 13].toInt() and 0xff) shl 8) or
                    ((bytes[pos + 14].toInt() and 0xff) shl 16) or
                    ((bytes[pos + 15].toInt() and 0xff) shl 24)
            }
            if (id == "data") {
                dataAt = pos + 8
                dataLen = minOf(len, bytes.size - dataAt)
                break
            }
            pos += 8 + len + (len and 1)
        }
        if (dataAt < 0 || dataLen <= 0) return null
        val n = dataLen / 2
        val out = FloatArray(n)
        for (i in 0 until n) {
            val lo = bytes[dataAt + i * 2].toInt() and 0xff
            val hi = bytes[dataAt + i * 2 + 1].toInt()
            val v = (hi shl 8) or lo
            out[i] = v / 32768f
        }
        return Wav(out, rate)
    }
}
