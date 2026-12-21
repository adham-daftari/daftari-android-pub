package com.daftari.app.ort

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import ai.onnxruntime.OnnxJavaType
import ai.onnxruntime.TensorInfo
import android.app.Activity
import android.os.Bundle
import android.util.Log
import java.io.File
import java.nio.FloatBuffer
import java.nio.LongBuffer

/**
 * ٢١ ديسمبر ٢٠٢٦ — مجس تشغيل حقيقي للموديل على أندرويد (مش فحص عُقد).
 *
 * السؤال الوحيد اللي بيجاوب عليه: ORT Mobile بيحمّل الملف ده ويشغّل inference
 * على الجهاز ولا لأ، وكام مللي. كل سطر بيبدأ بـ`ORTPROBE_` عشان الوركفلو
 * يقراه من اللوج بدون تخمين. الشاشة مش بتعرض حاجة — الشغل كله في اللوج.
 *
 * الملف ده في `src/debug` بس: مش بيدخل نسخة الـrelease.
 */
class OrtProbeActivity : Activity() {

    private fun log(s: String) = Log.i("ORTPROBE", s)

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Thread {
            try { run() } catch (t: Throwable) { log("EXCEPTION ${t.javaClass.name}: ${t.message}") }
            finally { runOnUiThread { finish() } }
        }.start()
    }

    private fun run() {
        val dir = File(getExternalFilesDir(null) ?: filesDir, "tilawa")
        var f = TilawaModelStore.target(dir)
        if (!f.isFile) {
            val pushed = File("/sdcard/Download/${TilawaModelStore.FILE}")
            if (pushed.isFile) { dir.mkdirs(); pushed.copyTo(f, overwrite = true) }
        }
        if (!f.isFile) { log("MODEL_MISSING ${f.absolutePath}"); return }
        log("MODEL_BYTES ${f.length()}")
        val bad = TilawaModelStore.whyNotUsable(f)
        log("MODEL_VERIFY " + (bad ?: "ok"))
        // تحقق سلبي: نسخة متلفة لازم تترفض، وإلا الفحص مش بيفحص.
        val corrupt = File(dir, "corrupt.bin")
        f.inputStream().use { i -> corrupt.outputStream().use { o -> i.copyTo(o) } }
        val bytes = corrupt.readBytes()
        if (bytes.isNotEmpty()) bytes[bytes.size / 2] = (bytes[bytes.size / 2] + 1).toByte()
        corrupt.writeBytes(bytes)
        log("MODEL_VERIFY_CORRUPT " + (TilawaModelStore.whyNotUsable(corrupt) ?: "ACCEPTED_BAD_FILE"))
        corrupt.delete()
        if (bad != null) return

        val env = OrtEnvironment.getEnvironment()
        log("ORT_VERSION " + (OrtEnvironment::class.java.`package`?.implementationVersion ?: "unknown"))
        val opts = OrtSession.SessionOptions().apply { setIntraOpNumThreads(1) }
        val t0 = System.nanoTime()
        val session = try { env.createSession(f.absolutePath, opts) } catch (t: Throwable) {
            log("SESSION_FAIL ${t.javaClass.name}: ${t.message}"); return
        }
        log("SESSION_OK ms=" + (System.nanoTime() - t0) / 1_000_000)
        val feeds = HashMap<String, OnnxTensor>()
        for (name in session.inputNames) {
            val info = session.inputInfo[name]?.info as? TensorInfo
            if (info == null) { log("INPUT $name ?"); continue }
            val dims = info.shape.copyOf()
            for (i in dims.indices) if (dims[i] < 0) dims[i] = if (i == 2 && dims.size == 3) 121 else 1
            log("INPUT $name type=${info.type} shape=${dims.joinToString("x")} raw=${info.shape.joinToString("x")}")
            val n = dims.fold(1L) { a, b -> a * b }
            feeds[name] = when (info.type) {
                OnnxJavaType.FLOAT -> OnnxTensor.createTensor(env, FloatBuffer.allocate(n.toInt()), dims)
                OnnxJavaType.INT64 -> OnnxTensor.createTensor(env, LongBuffer.allocate(n.toInt()), dims)
                else -> { log("INPUT_UNSUPPORTED $name ${info.type}"); return }
            }
        }
        val t1 = System.nanoTime()
        val out = try { session.run(feeds) } catch (t: Throwable) {
            log("RUN_FAIL ${t.javaClass.name}: ${t.message}")
            feeds.values.forEach { it.close() }; session.close(); return
        }
        val ms = (System.nanoTime() - t1) / 1_000_000
        log("RUN_OK ms=$ms outputs=" + out.size())
        for (i in 0 until out.size()) {
            val o = out[i]
            log("OUTPUT $i " + (o?.let { (it.info as? TensorInfo)?.shape?.joinToString("x") } ?: "null"))
        }
        out.close(); feeds.values.forEach { it.close() }; session.close()
    }
}
