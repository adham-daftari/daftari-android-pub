package com.daftari.app.tools

import com.daftari.app.ui.design.AppColors
import com.daftari.app.R
import android.content.Context
import android.graphics.Bitmap
import android.widget.LinearLayout
import com.daftari.app.CrashGuard
import com.daftari.app.ui.design.Ui
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter

/** توليد رموز QR محليًا بمكتبة ZXing Core (Apache-2.0). لا كاميرا ولا إنترنت. */
object Qr {
    fun make(text: String, size: Int = 512): Bitmap {
        val hints = mapOf(com.google.zxing.EncodeHintType.CHARACTER_SET to "UTF-8")
        val m = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints)
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        for (y in 0 until size) for (x in 0 until size) bmp.setPixel(x, y, if (m.get(x, y)) AppColors.c_1a1a2e else AppColors.c_fbf6e9)
        return bmp
    }
}

/** قصّاصة الصوت: قص ملف صوتي من جهازك إلى مقطع جديد بنطاق زمني، عبر MediaExtractor/MediaMuxer (بلا إعادة ترميز). */
object AudioTrim {
    data class Bounds(val fromMs: Long, val toMs: Long)
    /** تحقق النطاق قبل القص */
    fun validate(fromMs: Long, toMs: Long, durationUs: Long): Bounds {
        val durMs = durationUs / 1000
        require(fromMs >= 0) { "البداية قبل الصفر" }
        require(toMs > fromMs) { "النهاية يجب أن تكون بعد البداية" }
        require(fromMs < durMs) { "البداية بعد نهاية الملف" }
        return Bounds(fromMs, minOf(toMs, durMs))
    }
    /** يقص أول مسار صوتي. يرمي استثناءً برسالة عربية عند أي فشل، ولا يعدّل الأصل. */
    fun trim(ctx: android.content.Context, src: android.net.Uri, dst: java.io.File, fromMs: Long, toMs: Long) {
        val ex = android.media.MediaExtractor()
        try {
            ex.setDataSource(ctx, src, null)
            var track = -1; var format: android.media.MediaFormat? = null
            for (i in 0 until ex.trackCount) { val f = ex.getTrackFormat(i)
                if (f.getString(android.media.MediaFormat.KEY_MIME)?.startsWith("audio/") == true) { track = i; format = f; break } }
            if (track < 0 || format == null) throw IllegalStateException("لا مسار صوتيًا في هذا الملف")
            val dur = if (format.containsKey(android.media.MediaFormat.KEY_DURATION)) format.getLong(android.media.MediaFormat.KEY_DURATION) else Long.MAX_VALUE
            val b = validate(fromMs, toMs, dur)
            ex.selectTrack(track)
            ex.seekTo(b.fromMs * 1000, android.media.MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            val mux = android.media.MediaMuxer(dst.absolutePath, android.media.MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val outTrack = mux.addTrack(format)
            mux.start()
            val buf = java.nio.ByteBuffer.allocate(512 * 1024); val info = android.media.MediaCodec.BufferInfo()
            val t0 = ex.sampleTime
            while (true) {
                info.size = ex.readSampleData(buf, 0)
                if (info.size < 0) break
                info.presentationTimeUs = ex.sampleTime - t0
                if (ex.sampleTime > b.toMs * 1000) break
                info.flags = ex.sampleFlags
                mux.writeSampleData(outTrack, buf, info)
                if (!ex.advance()) break
            }
            mux.stop(); mux.release()
        } finally { try { ex.release() } catch (e: Throwable) {} }
    }
}

/** «ما الجديد»: CHANGELOG مضمّن يُحدَّث مع كل ميزة (حارس الجودة v3) */
class ChangelogScreen : ToolScreen() {
    override val screenTitle = "ما الجديد"
    override fun render(ctx: Context, col: LinearLayout) {
        // ٢٨ ديسمبر ٢٠٢٦ — **النسخة اللي على الجهاز بتيجي من البناء مش من نص مكتوب**
        // (طلب Main ١:١٩). كان المستخدم بيفتح «ما الجديد» فيلاقي 3.9.1 وهو مسطّب
        // 3.66.0 — لأن السطور جاية من `CHANGELOG.json` اللي في المحتوى. السطر ده
        // بيقرأ `BuildConfig` نفسه، فمستحيل يتأخر عن النسخة المسطّبة.
        col.addView(Ui.card(ctx).apply {
            addView(Ui.heading(ctx, "النسخة المسطّبة: " + com.daftari.app.BuildConfig.VERSION_NAME))
            addView(Ui.body(ctx, "رقم البناء " + com.daftari.app.BuildConfig.VERSION_CODE.toString() + " · ده اللي على جهازك دلوقتي", 14f))
        })
        try {
            val js = org.json.JSONObject(ctx.assets.open("CHANGELOG.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
            val a = js.getJSONArray("entries")
            for (i in 0 until a.length()) {
                val e = a.getJSONObject(i); val c = Ui.card(ctx)
                c.addView(Ui.heading(ctx, "النسخة " + e.getString("v")))
                val items = e.getJSONArray("items")
                for (k in 0 until items.length()) c.addView(Ui.body(ctx, "• " + items.getString(k), 14f))
                col.addView(c)
            }
        } catch (e: Throwable) { CrashGuard.log(e); col.addView(Ui.muted(ctx, "تعذّر قراءة السجل.")) }
    }
}

/** توليد رمز QR لنص تكتبه أو لإنجازك، يُحفظ كصورة */
class QrScreen : ToolScreen() {
    override val screenTitle = "رمز QR"
    override fun render(ctx: Context, col: LinearLayout) {
        col.addView(Ui.muted(ctx, "اكتب نصًا (رابط أو عبارة أو ملخص إنجاز) فيتحوّل إلى رمز QR على جهازك، واحفظه صورة. لا كاميرا ولا إنترنت. المكتبة: ZXing Core برخصة Apache-2.0."))
        val input = android.widget.EditText(ctx).apply { hint = "النص"; setTextSize(16f) }
        col.addView(input)
        val img = android.widget.ImageView(ctx)
        img.contentDescription = "رمز QR للنص المكتوب"
        var bmp: android.graphics.Bitmap? = null
        col.addView(Ui.button(ctx, "ولّد الرمز") {
            val t = input.text.toString().trim()
            if (t.isEmpty()) { T.toast(ctx, "اكتب نصًا أولًا"); return@button }
            try { bmp = Qr.make(t); img.setImageBitmap(bmp) } catch (e: Throwable) { CrashGuard.log(e); T.toast(ctx, "تعذّر التوليد: النص طويل جدًا") }
        })
        col.addView(img, LinearLayout.LayoutParams(T.dp(ctx, 260), T.dp(ctx, 260)).apply { gravity = android.view.Gravity.CENTER; topMargin = T.dp(ctx, 10) })
        // **الملف بيتحفظ في مكان محدش بيشوفه، والتوست كان بيقول الاسم وبس.**
        // `getExternalFilesDir` مجلد خاص بالتطبيق — مفيش طريق من الشاشة لفتحه ولا مشاركته.
        // فبقى: الحفظ زي ما هو، ومعه **زرار مشاركة فعلي** عبر الـFileProvider الموجود،
        // والتوست بيقول مكانه الحقيقي بدل ما يوعد بمسار مش موجود.
        var saved: java.io.File? = null
        col.addView(Ui.button(ctx, "احفظ كصورة") {
            val b = bmp ?: run { T.toast(ctx, "ولّد الرمز أولًا"); return@button }
            try {
                val f = java.io.File(ctx.getExternalFilesDir(null), "qr_" + System.currentTimeMillis() + ".png")
                f.outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                saved = f
                T.toast(ctx, "حُفظ في مجلد التطبيق — تقدر تشاركه من الزرار اللي تحته")
            } catch (e: Throwable) { CrashGuard.log(e); T.toast(ctx, "تعذّر الحفظ") }
        })
        col.addView(Ui.buttonSecondary(ctx, "شارك الصورة") {
            val b = bmp ?: run { T.toast(ctx, "ولّد الرمز أولًا"); return@buttonSecondary }
            try {
                // الـFileProvider بيفتح `cache/shares/` بس (`res/xml/file_paths.xml`)،
                // فبنكتب نسخة هناك ونشاركها. نفس مسار `CrashGuard.shareCopy`.
                val dir = java.io.File(ctx.cacheDir, "shares").apply { mkdirs() }
                val out = java.io.File(dir, "qr_" + System.currentTimeMillis() + ".png")
                out.outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", out)
                val i = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "image/png"; putExtra(android.content.Intent.EXTRA_STREAM, uri)
                    addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                ctx.startActivity(android.content.Intent.createChooser(i, "شارك"))
            } catch (e: Throwable) { CrashGuard.log(e); T.toast(ctx, "تعذّرت المشاركة") }
        })
    }
}

/** قصّاصة الصوت من ملفاتك */
class TrimScreen : ToolScreen() {
    override val screenTitle = "قصّاصة الصوت"
    private var src: android.net.Uri? = null
    private var name = ""
    private val pick = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()) { u ->
        if (u != null) { src = u; name = u.lastPathSegment ?: "ملف"; draw() } }
    override fun render(ctx: Context, col: LinearLayout) {
        col.addView(Ui.muted(ctx, "تقص مقطعًا من ملف صوتي عندك (مثلًا لتصنع إشعارًا قصيرًا من تسجيل تملكه) بلا رفع ولا إنترنت. المقطع الجديد بيتحفظ في «ملفاتك المستوردة» جوه التطبيق، والأصل ما بيتلمسش."))
        col.addView(Ui.button(ctx, if (src == null) "اختر ملفًا صوتيًا" else "الملف: " + name.takeLast(40)) { pick.launch("audio/*") })
        val from = android.widget.EditText(ctx).apply { hint = "من (ثانية)"; inputType = android.text.InputType.TYPE_CLASS_NUMBER }
        val to = android.widget.EditText(ctx).apply { hint = "إلى (ثانية)"; inputType = android.text.InputType.TYPE_CLASS_NUMBER }
        col.addView(from); col.addView(to)
        col.addView(Ui.button(ctx, "اقصص واحفظ") {
            val u = src ?: run { T.toast(ctx, "اختر ملفًا أولًا"); return@button }
            val f = from.text.toString().toLongOrNull() ?: run { T.toast(ctx, "أدخل رقم البداية"); return@button }
            val t = to.text.toString().toLongOrNull() ?: run { T.toast(ctx, "أدخل رقم النهاية"); return@button }
            // **الترتيب بيتشاف قبل القص.** «من» بعد «من» أو صفر أو مقلوب كان بيمرّ للـ`AudioTrim`
            // زي ما هو، والنتيجة مقطع فاضي أو خطأ غامض. الرسالة بتقول المشكلة نفسها.
            if (f < 0 || t < 0) { T.toast(ctx, "الأرقام بالثواني ومش سالبة"); return@button }
            if (t <= f) { T.toast(ctx, "«إلى» لازم يكون بعد «من»"); return@button }
            if (t - f < 1) { T.toast(ctx, "المقطع أقل من ثانية"); return@button }
            try {
                // **في `admin_audio` مش في جذر `filesDir`.** التوست بيقول «تجده في ملفاتك المستوردة»،
                // والشاشة دي (`Screens2.kt:403`) بتقرا `filesDir/admin_audio` بس — فالمقطع كان
                // بيتحفظ ومحدش بيشوفه أبدًا. الوعد يتحقق، مش يتشال.
                val dir = java.io.File(ctx.filesDir, "admin_audio").apply { mkdirs() }
                val dst = java.io.File(dir, "trim_" + System.currentTimeMillis() + ".m4a")
                AudioTrim.trim(ctx, u, dst, f * 1000, t * 1000)
                T.toast(ctx, "حُفظ المقطع (" + (dst.length() / 1024) + " ك.ب) — تجده في ملفاتك المستوردة")
            } catch (e: Throwable) { CrashGuard.log(e); T.toast(ctx, e.message ?: "تعذّر القص") }
        })
    }
}
