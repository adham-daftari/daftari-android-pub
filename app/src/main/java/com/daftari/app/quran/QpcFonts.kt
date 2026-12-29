package com.daftari.app.quran

import android.content.Context
import com.daftari.app.CrashGuard
import java.io.File
import java.util.zip.ZipInputStream

/**
 * ٢٩ ديسمبر ٢٠٢٦ — **حزمة خطوط صفحات المصحف (٦٠٤ خط)**.
 *
 * ليه: التطبيق بيشحن ١٠ خطوط صفحات بس (١–٥، ٣٠٠، ٣٠١، ٥٠٠، ٦٠٣، ٦٠٤)، وباقي
 * **٥٩٤ صفحة** بتطلع حروفها مقطّعة لأن خط الصفحة مش موجود. الحزمة الكاملة ~٢٠٨ ميجا،
 * فمش بتتشحن مع الـAPK — بتتنزّل مرة واحدة من إصدار عام على GitHub وتفك في
 * `filesDir/qpc-fonts/p<N>.ttf`.
 *
 * الصفحة اللي خطها مش موجود **بترجع للمصحف النصي** (مش بتعرض حروف مكسّرة).
 */
object QpcFonts {

    const val TOTAL = 604

    /** رابط الإصدار العام — مش محتاج توكن، وأي حد يقدر ينزّله. */
    const val URL =
        "https://github.com/adham-daftari/daftari-android-pub/releases/download/qpc-fonts-v1/qpc-fonts-604.zip"

    fun dir(ctx: Context): File = File(ctx.filesDir, "qpc-fonts")

    fun fontFile(ctx: Context, page: Int): File = File(dir(ctx), "p$page.ttf")

    /** عدد الخطوط اللي فعلاً على الجهاز (مش رقم من الكتالوج). */
    fun installed(ctx: Context): Int = try {
        val d = dir(ctx)
        if (!d.isDirectory) 0
        else (d.listFiles() ?: emptyArray()).count { it.name.startsWith("p") && it.name.endsWith(".ttf") && it.length() > 50_000 }
    } catch (e: Throwable) { CrashGuard.log(e); 0 }

    fun isComplete(ctx: Context): Boolean = installed(ctx) >= TOTAL

    /**
     * تنزيل الحزمة وفكّها. بيمشي في ثريد منفصل (المستخدم بيشوف تقدّم، مش شاشة واقفة).
     * `onProgress` بياخد (نسبة ٠–١٠٠، نص الحالة)، و`onDone` بياخد (نجح؟، رسالة).
     */
    fun download(ctx: Context, onProgress: (Int, String) -> Unit, onDone: (Boolean, String) -> Unit) {
        val app = ctx.applicationContext
        Thread {
            val tmp = File(app.cacheDir, "qpc-fonts-604.zip")
            try {
                onProgress(0, "بيتنزّل…")
                val c = java.net.URL(URL).openConnection() as java.net.HttpURLConnection
                c.instanceFollowRedirects = true
                c.connectTimeout = 30_000
                c.readTimeout = 60_000
                c.setRequestProperty("User-Agent", "daftari-android")
                c.connect()
                val total = c.contentLengthLong.coerceAtLeast(1L)
                c.inputStream.use { inp ->
                    tmp.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        var done = 0L
                        var last = -1
                        while (true) {
                            val n = inp.read(buf)
                            if (n <= 0) break
                            out.write(buf, 0, n)
                            done += n
                            val pct = (done * 100 / total).toInt().coerceIn(0, 100)
                            if (pct != last) { last = pct; onProgress(pct, "بيتنزّل… " + pct + "٪") }
                        }
                    }
                }
                onProgress(100, "بيفكّ…")
                val out = dir(app).apply { mkdirs() }
                ZipInputStream(tmp.inputStream().buffered()).use { zin ->
                    while (true) {
                        val e = zin.nextEntry ?: break
                        val name = e.name.substringAfterLast('/')
                        if (!name.endsWith(".ttf")) continue
                        File(out, name).outputStream().use { fo -> zin.copyTo(fo) }
                    }
                }
                tmp.delete()
                val n = installed(app)
                onDone(n > 0, "اتنزّل " + n + " خط")
            } catch (e: Throwable) {
                CrashGuard.log(e)
                tmp.delete()
                onDone(false, "التنزيل ما كمّلش — جرّب تاني")
            }
        }.start()
    }
}
