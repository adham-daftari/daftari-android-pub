package com.daftari.app.tasmee

import android.app.Activity
import android.os.Bundle
import android.util.Log
import java.io.File
import kotlin.concurrent.thread

/**
 * ٢٣ ديسمبر ٢٠٢٦ — **باب التيست على الجهاز للتسميع، في `debug` بس.**
 *
 * ليه موجود: الإيموليتور مالهوش ميكروفون حقيقي، فمسار «سجّل من الميك» مايتقاسش في CI.
 * النشاط ده بيدخل من نفس الكود بالظبط، بس بملف WAV جاهز:
 *
 *     adb shell am start -n com.daftari.app/.tasmee.TasmeeProbeActivity --es wav /sdcard/daftari/tasmee.wav
 *
 * من غير `--es wav` بيسجّل من الميك ٨ ثواني ويمشي على نفس المسار.
 * اللي بيتطبع: `TASMEE_*` و`POSITION` — نفس السطور اللي على الجهاز الحقيقي.
 */
class TasmeeProbeActivity : Activity() {

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val ctx = this
        val path = intent?.getStringExtra("wav")
        thread(name = "tasmee-probe") {
            try {
                val file = if (path != null && File(path).isFile) {
                    Log.i("DAFTARI_TASMEE", "TASMEE_SRC=file " + File(path).name)
                    File(path)
                } else {
                    Log.i("DAFTARI_TASMEE", "TASMEE_SRC=mic")
                    TasmeeAudio.record(ctx, 8000)
                }
                if (file == null) {
                    Log.e("DAFTARI_TASMEE", "POSITION none reason=no_audio")
                } else {
                    TasmeeEngine.run(ctx, file)
                }
            } catch (e: Throwable) {
                Log.e("DAFTARI_TASMEE", "POSITION none reason=" + e.javaClass.simpleName)
            } finally {
                runOnUiThread { finish() }
            }
        }
    }
}
