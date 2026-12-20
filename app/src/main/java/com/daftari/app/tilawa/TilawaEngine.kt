package com.daftari.app.tilawa

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.AssetManager
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONObject
import java.io.IOException

/** المقطع المطلوب تسميعه. */
data class TilawaPassage(val surah: Int, val fromAyah: Int, val toAyah: Int)

/** ملخص جلسة تسميع واحدة، جاي من الصفحة بعد ما المستخدم يوقف. */
data class TilawaSessionSummary(
    val audioSeconds: Double,
    val wallSeconds: Double,
    val keepUp: Double,
    val words: Int,
    val lastWord: String?,
    val warnings: Int,
    val maxBlockMs: Int,
    val peakHeapMb: Int?,
    val latencyMs: Int?,
    val abortedSlowDevice: Boolean,
)

interface TilawaListener {
    /** المحرك جهز وبياخد أول ٧ ثواني تقريبًا. */
    fun onReady(createMs: Long, tier: String?, backend: String?) {}
    fun onStarted(passage: TilawaPassage) {}
    /** warningsJson: مصفوفة JSON عناصرها {"cls","at","conf"}، وat بصيغة "surah:ayah:word". */
    fun onSession(summary: TilawaSessionSummary, warningsJson: String) {}
    /** الجهاز مش لاحق: keepUp أقل من ٠.٨٥، والجلسة اتلغت لوحدها. */
    fun onSlowDevice(keepUp: Double) {}
    /**
     * ٢٠ ديسمبر ٢٠٢٦ — **مكانك الحالي وهو بيسمّع.** بيتنادى كل ما الصفحة تعرف موقعها،
     * بـ{@code surah, ayah, wordIndex, wordText, confidence}. من غيره وضع الإخفاء
     * بيخفي النص وما فيه مؤشر بيتحرك.
     */
    fun onProgress(surah: Int, ayah: Int, wordIndex: Int, wordText: String, confidence: Double) {}
    fun onError(stage: String, message: String) {}
}

/**
 * محرك التلاوة كـView: WebView بيخدم صفحة المحرك من assets على أورجين https خاص
 * (https://tilawa.local) عن طريق اعتراض الطلبات، فالميكروفون بيشتغل لأن الأورجين secure
 * ومفيش أي طلب بيطلع من الجهاز.
 *
 * الاستخدام من أي شاشة:
 *   val engine = TilawaEngine(context)
 *   container.addView(engine)                       // أي ViewGroup
 *   engine.listener = ...
 *   engine.load(TilawaPassage(1, 1, 7))             // يجهّز المحرك (٧ ثواني)
 *   engine.startSession(TilawaPassage(1, 1, 7))     // من ضغطة المستخدم
 *   engine.onHostPause() / engine.destroySafely()
 */
class TilawaEngine(context: Context) : WebView(context) {

    var listener: TilawaListener? = null

    private val handler = Handler(Looper.getMainLooper())
    private var pendingPermission: PermissionRequest? = null
    private var pendingPassage: TilawaPassage = TilawaPassage(1, 1, 7)
    private var loaded = false

    init {
        @SuppressLint("SetJavaScriptEnabled")
        val s = settings
        s.javaScriptEnabled = true
        s.domStorageEnabled = true
        // الـAudioContext لازم يشتغل من غير جيستة إضافية بعد ضغطة «سمّع».
        s.mediaPlaybackRequiresUserGesture = false
        s.allowFileAccess = false
        s.allowContentAccess = false
        s.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        s.cacheMode = WebSettings.LOAD_DEFAULT
        s.setSupportMultipleWindows(false)
        setBackgroundColor(0xFF0F1115.toInt())

        webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                serveAsset(request.url?.path)

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val url = request.url ?: return true
                if (url.host.equals(PAGE_HOST, ignoreCase = true)) return false
                // أي لينك بره الصفحة (نسبة/مصادر) يتفتح بره.
                val scheme = url.scheme
                if (scheme == "https" || scheme == "http") {
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, url).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    } catch (e: ActivityNotFoundException) {
                        // مفيش متصفح: مش مشكلة، بنسكت.
                    }
                }
                return true
            }
        }

        webChromeClient = object : WebChromeClient() {
            override fun onPermissionRequest(request: PermissionRequest) {
                val ownOrigin = request.origin?.host?.equals(PAGE_HOST, ignoreCase = true) == true
                val wantsAudio = request.resources?.contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE) == true
                if (!ownOrigin || !wantsAudio) {
                    request.deny()
                    return
                }
                if (hasRecordPermission()) {
                    request.grant(arrayOf(PermissionRequest.RESOURCE_AUDIO_CAPTURE))
                    return
                }
                // نطلب الصلاحية ونستنى قرار المستخدم، من غير أي ربط بالـActivity.
                pendingPermission = request
                askRecordPermission()
                waitForPermission(0)
            }

            override fun onPermissionRequestCanceled(request: PermissionRequest) {
                if (pendingPermission === request) pendingPermission = null
            }
        }

        addJavascriptInterface(TilawaBridge { kind, payload -> onBridgeEvent(kind, payload) }, BRIDGE_NAME)
    }

    /** يفتح الصفحة ويبدأ تجهيز المحرك. النداء آمن أكتر من مرة (بيتجاهل التكرار). */
    fun load(passage: TilawaPassage = TilawaPassage(1, 1, 7), tier: String = "lite") {
        if (loaded) {
            setPassage(passage)
            return
        }
        loaded = true
        pendingPassage = passage
        val url = "https://$PAGE_HOST/page.html" +
            "?embed=1" +
            "&tier=" + encodeQuery(tier) +
            "&telemetry=0" +
            "&autostart=1" +
            "&surah=" + passage.surah +
            "&from=" + passage.fromAyah +
            "&to=" + passage.toAyah +
            "&base=" + encodeQuery("https://$PAGE_HOST/v3/")
        loadUrl(url)
    }

    fun setPassage(passage: TilawaPassage) {
        pendingPassage = passage
        evaluateJavascript(
            "(function(){var t=window.TilawaPage;if(!t)return;t.setPassage({surah:${passage.surah},fromAyah:${passage.fromAyah},toAyah:${passage.toAyah}});})()",
            null,
        )
    }

    /** يبدأ جلسة تسميع + المايك. لازم يتنادى من ضغطة مستخدم. */
    fun startSession(passage: TilawaPassage = pendingPassage) {
        pendingPassage = passage
        evaluateJavascript(
            "(function(){var t=window.TilawaPage;if(!t)return;" +
                "t.setPassage({surah:${passage.surah},fromAyah:${passage.fromAyah},toAyah:${passage.toAyah}});" +
                "t.start();})()",
            null,
        )
    }

    /** يوقف الجلسة المفتوحة. نادِها من onPause — مايك شغال في الخلفية مش مقبول. */
    fun stopSession() {
        evaluateJavascript("window.TilawaPage&&window.TilawaPage.stop();", null)
    }

    /** يقرا ملخص الجلسة الحالية كـJSON (للتشخيص). */
    fun readSummary(callback: (String) -> Unit) {
        evaluateJavascript("JSON.stringify(window.TilawaPage?window.TilawaPage.summary():{})") { json ->
            callback(json ?: "{}")
        }
    }

    /** بيفك المحرك من الذاكرة (~٢٧٠ ميجا). ناديه عند الخروج من الشاشة. */
    fun release() {
        evaluateJavascript("window.TilawaPage&&window.TilawaPage.release();", null)
    }

    fun onHostPause() {
        stopSession()
        onPause()
    }

    fun onHostResume() {
        onResume()
    }

    fun destroySafely() {
        handler.removeCallbacksAndMessages(null)
        pendingPermission = null
        stopSession()
        loadUrl("about:blank")
        removeJavascriptInterface(BRIDGE_NAME)
        destroy()
    }

    // ---------- داخلي ----------

    private fun onBridgeEvent(kind: String, payload: String) {
        val l = listener ?: return
        when (kind) {
            "ready" -> {
                val o = runCatching { JSONObject(payload) }.getOrNull()
                l.onReady(o?.optLong("createMs", 0L) ?: 0L, o?.optString("tier"), o?.optString("backend"))
            }
            "started" -> l.onStarted(pendingPassage)
            // ٢٠٢٦/١٢/٢٠ — حدث المكان اللحظي. الصفحة بتبعت {surah,ayah,wordIndex,wordText,confidence}.
            "progress" -> {
                val o = runCatching { JSONObject(payload) }.getOrNull() ?: return
                l.onProgress(
                    o.optInt("surah", 0),
                    o.optInt("ayah", 0),
                    o.optInt("wordIndex", -1),
                    o.optString("wordText").orEmpty(),
                    o.optDouble("confidence", 0.0),
                )
            }
            "slow" -> {
                val o = runCatching { JSONObject(payload) }.getOrNull()
                l.onSlowDevice(o?.optDouble("ratio", 0.0) ?: 0.0)
            }
            "session" -> {
                val o = runCatching { JSONObject(payload) }.getOrNull() ?: return
                val warnings = o.optJSONArray("warnings")
                val summary = TilawaSessionSummary(
                    audioSeconds = o.optDouble("audioSec", 0.0),
                    wallSeconds = o.optDouble("wallSec", 0.0),
                    keepUp = o.optDouble("keepUp", 0.0),
                    words = o.optInt("words", 0),
                    lastWord = if (o.isNull("lastWord")) null else o.optString("lastWord"),
                    warnings = warnings?.length() ?: 0,
                    maxBlockMs = o.optInt("maxBlockMs", 0),
                    peakHeapMb = if (o.isNull("peakHeapMB")) null else o.optInt("peakHeapMB"),
                    latencyMs = if (o.isNull("latMedianMs")) null else o.optInt("latMedianMs"),
                    abortedSlowDevice = o.optBoolean("slow", false),
                )
                l.onSession(summary, warnings?.toString() ?: "[]")
            }
            "error" -> {
                val o = runCatching { JSONObject(payload) }.getOrNull()
                l.onError(o?.optString("stage") ?: "?", o?.optString("message") ?: "")
            }
        }
    }

    private fun serveAsset(path: String?): WebResourceResponse? {
        val clean = (path ?: return null).trimStart('/')
        if (clean.isEmpty() || clean.contains("..")) return null
        val stream = try {
            context.assets.open("tilawa/$clean", AssetManager.ACCESS_STREAMING)
        } catch (e: IOException) {
            // **الأوزان مش جوه الـAPK** (قرار صاحبه ١٤ ديسمبر ٢٠٢٦): بتنزّل بعد أول فتح.
            // فالصفحة تطلب أي `.onnx` وبنرد عليها من الملف المتنزّل والموثّق. أي حاجة تانية
            // مش موجودة في الأصول = null (404)، مش رد وهمي.
            if (clean.endsWith(".onnx")) {
                val model = com.daftari.app.tasmee.TilawaModelInstaller.modelFile(context)
                if (model.exists() && model.length() > 0) return fileResponse(model, clean)
            }
            return null
        }
        val headers = HashMap<String, String>()
        headers["Cache-Control"] = "no-transform"
        return WebResourceResponse(mimeOf(clean), null, 200, "OK", headers, stream)
    }

    /** رد على ملف من التخزين الداخلي (الأوزان المتنزّلة) بنفس شكل ردود الأصول. */
    private fun fileResponse(f: java.io.File, path: String): WebResourceResponse? = try {
        val headers = HashMap<String, String>()
        headers["Cache-Control"] = "no-transform"
        headers["Content-Length"] = f.length().toString()
        headers["Accept-Ranges"] = "none"
        WebResourceResponse(mimeOf(path), null, 200, "OK", headers, java.io.FileInputStream(f))
    } catch (e: Throwable) {
        com.daftari.app.CrashGuard.log(e)
        null
    }

    private fun mimeOf(path: String): String = when {
        path.endsWith(".html") -> "text/html"
        path.endsWith(".js") || path.endsWith(".mjs") -> "text/javascript"
        path.endsWith(".wasm") -> "application/wasm"
        path.endsWith(".json") -> "application/json"
        path.endsWith(".onnx") -> "application/octet-stream"
        else -> "application/octet-stream"
    }

    private fun hasRecordPermission(): Boolean =
        context.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun askRecordPermission() {
        val activity = context.findActivity() ?: return
        activity.requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), RECORD_AUDIO_CODE)
    }

    private fun waitForPermission(attempt: Int) {
        val request = pendingPermission ?: return
        if (hasRecordPermission()) {
            request.grant(arrayOf(PermissionRequest.RESOURCE_AUDIO_CAPTURE))
            pendingPermission = null
            return
        }
        if (attempt >= PERMISSION_POLLS) {
            request.deny()
            pendingPermission = null
            return
        }
        handler.postDelayed({ waitForPermission(attempt + 1) }, PERMISSION_POLL_MS)
    }

    private fun encodeQuery(value: String): String = java.net.URLEncoder.encode(value, "UTF-8")

    private fun Context.findActivity(): android.app.Activity? {
        var ctx = this
        while (ctx is ContextWrapper) {
            if (ctx is android.app.Activity) return ctx
            ctx = ctx.baseContext
        }
        return null
    }

    class TilawaBridge(private val sink: (String, String) -> Unit) {
        @JavascriptInterface
        fun onEvent(kind: String, payloadJson: String) {
            sink(kind, payloadJson)
        }
    }

    companion object {
        private const val PAGE_HOST = "tilawa.local"
        private const val BRIDGE_NAME = "TilawaAndroid"
        private const val RECORD_AUDIO_CODE = 0x7A12
        private const val PERMISSION_POLL_MS = 250L
        private const val PERMISSION_POLLS = 120
    }
}
