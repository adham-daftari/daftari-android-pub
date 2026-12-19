package com.daftari.app.mushaf.core

import android.content.Context
import com.daftari.app.data.Prefs
import java.io.File

/**
 * ITM-0746 — فحص دوري هادئ لسلامة ملفات المصحف.
 *
 * الفحص نفسه كان موجود عند الطلب بس (QuranDb.get: مقارنة الحجم وفتح القاعدة)، فكان بيحصل
 * أول ما حد يفتح المصحف. هنا بقى فيه جدولة: الفحص بيتنفّذ لو عدّت المدة من آخر فحص،
 * وبيتخطّى لو آخر فحص كان قريب — عشان ما نستهلكش بطارية مقابل صفر.
 */
object IntegrityCheck {

    /** فحص مرة كل ٢٤ ساعة كفاية: الملفات محلية ومابتتغيّرش من غير تثبيت حزمة. */
    const val INTERVAL_MS: Long = 24L * 60L * 60L * 1000L

    private const val KEY_LAST = "integrity_last_ms"
    private const val KEY_RESULT = "integrity_last_ok"

    fun lastCheckMs(ctx: Context): Long = Prefs(ctx).getI(KEY_LAST, 0).toLong()

    /** آخر نتيجة: true سليمة، false اتلفت واستُعيدت. */
    fun lastResultOk(ctx: Context): Boolean = Prefs(ctx).getB(KEY_RESULT, true)

    /** هل حان وقت الفحص؟ */
    fun due(ctx: Context, now: Long, intervalMs: Long = INTERVAL_MS): Boolean {
        val last = lastCheckMs(ctx)
        return last <= 0L || now - last >= intervalMs
    }

    /**
     * ينفّذ [verify] لو حان الوقت، ويرجّع true لو اتنفّذ فعلًا.
     * لو لسه بدري، بيرجع false من غير ما ينده على [verify] خالص.
     */
    fun runIfDue(ctx: Context, now: Long, intervalMs: Long = INTERVAL_MS, verify: () -> Boolean): Boolean {
        if (!due(ctx, now, intervalMs)) return false
        val ok = try { verify() } catch (e: Throwable) { false }
        Prefs(ctx).putI(KEY_LAST, now.toInt())
        Prefs(ctx).putB(KEY_RESULT, ok)
        return true
    }

    /** الفحص الافتراضي: وجود ملف قاعدة المصحف ومطابقة حجمه للمصدر الحالي (حزمة أو أصل). */
    fun verifyMushafDb(ctx: Context): Boolean {
        return try {
            val f = File(ctx.getDatabasePath("quran.db").path)
            // لسه ما اتنسخش: `QuranDb.get` بينسخه من المصدر أول ما يتفتح، فغيابه دلوقتي
            // مش تلف — و«مش سليمة» مسجّلة غلط بتبقى حقيقة بعد أسبوع لما حد يبني عليها.
            if (!f.exists()) true
            else {
                // ١٨ ديسمبر ٢٠٢٦: الحجم اللي بنقارن بيه بقى حجم المصدر اللي النص اتنسخ منه.
                // قبل كده كان طول الأصل في الـAPK دايمًا، فأول ما نص المصحف يجي من حزمة
                // متنزّلة الفحص كان هيقول «تالف» كل يوم على ملف سليم.
                val src = com.daftari.app.data.Packs.source(ctx, com.daftari.app.quran.QuranDb.PACK, com.daftari.app.quran.QuranDb.ASSET)
                val sourceSize = when (src) {
                    is com.daftari.app.data.Packs.Source.Installed -> src.file.length()
                    is com.daftari.app.data.Packs.Source.Bundled -> ctx.assets.openFd(src.assetPath).use { it.length }
                    is com.daftari.app.data.Packs.Source.Missing -> return false
                }
                f.length() == sourceSize
            }
        } catch (e: Throwable) { false }
    }

    /** يُستدعى عند فتح التطبيق: فحص هادئ، وبيسكت تمامًا لو لسه بدري أو لو حصل خطأ. */
    fun checkOnAppOpen(ctx: Context, now: Long = System.currentTimeMillis()) {
        try { runIfDue(ctx, now) { verifyMushafDb(ctx) } } catch (e: Throwable) { }
    }
}
