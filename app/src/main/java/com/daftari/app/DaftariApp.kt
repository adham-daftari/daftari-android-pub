package com.daftari.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.media.AudioAttributes
import android.net.Uri

class DaftariApp : Application() {
    companion object {
        const val CH_FULL = "adhan_full"
        const val CH_SHORT = "adhan_short"
        const val CH_VIBRATE = "adhan_vibrate"
        /**
         * ITM-0202: قناة عالية الأهمية بلا اهتزاز. النمط المختلف لكل صلاة بيتبعت من
         * الـVibrator مباشرة، والقناة القديمة (CH_VIBRATE) بتهزّ اهتزاز عام — لو
         * استخدمناها مع النمط بيبقى المستخدم حاسس بزوزتين ورا بعض. فدي القناة اللي
         * بتيجي مع النمط، والنمط هو اللي بيهز لوحده.
         */
        const val CH_VIBRATE_PATTERN = "adhan_vibrate_pattern"
        const val CH_SILENT = "adhan_silent"
        const val CH_REMINDER = "prayer_reminders"
    }
    fun applyTheme(mode: Int) = androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(
        when (mode) { 1 -> androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO; 2 -> androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES
            else -> androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM })
    override fun onCreate() {
        super.onCreate()
        // ١٤ ديسمبر ٢٠٢٦: كل خطوة في الإقلاع مسجّلة ومعزولة. أي واحدة تفشل، تتكتب في السجل
        // والتطبيق يكمل — بدل ما العملية تموت قبل ما تترسم شاشة، والمستخدم يشوف «بيتوقف».
        try { CrashGuard.install(this) } catch (e: Throwable) { android.util.Log.w("DaftariBoot", "install: ${e.message}") }
        // ٢٤ ديسمبر ٢٠٢٦ — **الفهرس يتبني من الإقلاع، مش من أول شاشة تطلبه.**
        // كان بيبدأ من `LibraryFragment` أو `DownloadsCenter` أو القارئ، فأي مسار بيفتح
        // كتاب على طول (زي `LibBook:<id>`) بيوصل و`boot=NotStarted` — والقارئ يعرض ملف
        // الكتاب مباشرة بلا تلوين آيات ولا بحث. المقيس في جولة `sharh3`:
        // `READER_ID: not_indexed … index_built=0 boot=NotStarted`.
        // `start` نفسه آمن للنداء المتكرر (compareAndSet) وبيشتغل على خيط لوحده،
        // والفهرس بيتخزن فبعد أول مرة بيفتح فورًا. الفشل بيتسجل ومش بيوقف الإقلاع.
        // ٢٦ ديسمبر ٢٠٢٦ — **بناء الفهرس اتشال من الإقلاع.**
        // كان بيبدأ هنا في كل فتحة تطبيق. على جهاز بمذاكرة ضيقة (أوبو رينو · كولور أو إس)
        // البناء بيوصل ذروة ٥٠–٧٠ ميجا (أكبر كتاب واحد في الرام) فالـLMK بيقتل التطبيق
        // في نص البناء ⇒ `already=false` كل إقلاع ⇒ **إعادة بناء من الأول كل مرة**.
        // المستخدم وصفها: «تقيل قوي وبيطلع لوحده».
        // القاعدة الجديدة: **أي شاشة بتقرا الفهرس بتناديه بنفسها قبل ما تقرا.**
        // `LibraryFragment` · `BooksListScreen` · `LibraryCatsScreen` · `DownloadsCenter`.
        // القارئ المباشر (`BookReaderFragment` v9) **مش بيعتمد على الفهرس خالص**
        // (مكتوب في تعليقه: «مفيش أي اعتماد على LibraryBoot»)، فمسار `LibBook:<id>` سليم بلا بناء.
        // استرجاع قاعدة المراجعة من نسخة احتياطية: بتتنقل مكانها هنا، قبل أي حاجة تفتح القاعدة.
        // الكتابة فوق SQLite مفتوح بتخرّبه، فالنقل بيحصل مرة واحدة في أول الإقلاع.
        try { com.daftari.app.ui.misc.BackupZip.applyPendingReviewDb(this) } catch (e: Throwable) { CrashGuard.log(e) }
        // ITM-0890: الإقلاع المتكرر الفاشل يرجّع الحزمة للسابقة قبل أي شاشة تتبنى.
        // الشرط على safeMode بس (CrashGuard.kt:69) فالإقلاع العادي ما بينادي الـfallback ولا مرة.
        try {
            com.daftari.app.ui.design.PackBootGuard.maybeRollback(CrashGuard.safeMode(this)) {
                com.daftari.app.ui.design.UiPacks.fallback(this)
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
        try { com.daftari.app.review.LegacyImport.start(this) } catch (e: Throwable) { CrashGuard.log(e) }
        // ITM-0746: فحص سلامة ملف المصحف — على الخلفية دايمًا، مش على الـmain thread.
        // الفحص نفسه بيقرا حجم الأصل ومقارنته بالملف، والجدولة كل ٢٤ ساعة.
        try {
            com.daftari.app.mushaf.core.IntegrityScheduler.schedule(this)
            val app = applicationContext
            Thread {
                // ١٨ ديسمبر ٢٠٢٦: طبقة الحزم كانت مبنية ومختبرة ومش موصولة بأي مكان. هنا بتبدأ،
                // وأول حاجة على الخيط: كتالوج الحزم من الأصول (`assets/packs/catalog.json`)،
                // فهرس الحزم من القرص، والتزوّيج بالقرش. بعدها `QuranDb.get` بيلاقي مصدره
                // (ملف حزمة متنزّلة أو الأصل) جاهز، والفحص بيلاقي الحجم الصح للمقارنة.
                // فشل الحزم ما بيوقفش الإقلاع: بيدخل السجل والتطبيق بيكمل من الأصول.
                try { com.daftari.app.data.Packs.boot(app) } catch (e: Throwable) { CrashGuard.log(e) }
                try { com.daftari.app.mushaf.core.IntegrityCheck.checkOnAppOpen(app) } catch (e: Throwable) { CrashGuard.log(e) }
                // ١٤ ديسمبر ٢٠٢٦ — مراجعة أول إقلاع، بند ٢: نسخ quran.db (٣.١ ميجا) وفتحه بيحصلوا في
                // أول نداء، والرئيسية بتنادي من الـmain thread — يعني أول فتحة للرئيسية كانت بتدفع
                // نسخة ملف على خيط الواجهة. بنسخّنه هنا على نفس الخيط الخلفي، فأول نداء من الواجهة
                // بيلاقي القاعدة مفتوحة. `get` متزامنة، فلو الاتنين حصلوا مع بعض المستخدم بيستنى
                // النسخة الواحدة مش نسختين.
                try { com.daftari.app.quran.QuranDb.get(app) } catch (e: Throwable) { CrashGuard.log(e) }
            }.start()
        } catch (e: Throwable) { CrashGuard.log(e) }
        try {
            val bootPrefs = com.daftari.app.data.Prefs(this)
            applyTheme(bootPrefs.themeMode)
            // ٢٣ ديسمبر ٢٠٢٦ — `arabicMode` مابقاش بيتقرا من إعداد: التطبيق لاتيني دايمًا.
            U.hijriOffsetDays = bootPrefs.hijriOffset
        } catch (e: Throwable) { CrashGuard.log(e) }   // القيم الافتراضية بتفضل زي ما هي
        try {
        val nm = getSystemService(NotificationManager::class.java)
        val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build()
        fun soundUri(res: Int) = Uri.parse("android.resource://$packageName/$res")
        nm.createNotificationChannel(NotificationChannel(CH_FULL, "أذان كامل", NotificationManager.IMPORTANCE_HIGH).apply {
            setSound(soundUri(R.raw.adhan_full), attrs); enableVibration(true); description = "صوت الأذان الكامل عند دخول الوقت"
        })
        nm.createNotificationChannel(NotificationChannel(CH_SHORT, "إشعار قصير", NotificationManager.IMPORTANCE_HIGH).apply {
            setSound(soundUri(R.raw.adhan_short), attrs); description = "نغمة قصيرة عند دخول الوقت"
        })
        nm.createNotificationChannel(NotificationChannel(CH_VIBRATE, "اهتزاز فقط", NotificationManager.IMPORTANCE_HIGH).apply {
            setSound(null, null); enableVibration(true)
        })
        nm.createNotificationChannel(NotificationChannel(CH_VIBRATE_PATTERN, "اهتزاز بنمط لكل صلاة", NotificationManager.IMPORTANCE_HIGH).apply {
            setSound(null, null); enableVibration(false); description = "الإشعار يظهر بصوت قناة عالية، والاهتزاز نمطه من التطبيق حسب الصلاة"
        })
        nm.createNotificationChannel(NotificationChannel(CH_SILENT, "صامت", NotificationManager.IMPORTANCE_LOW).apply {
            setSound(null, null); enableVibration(false)
        })
        nm.createNotificationChannel(NotificationChannel(CH_REMINDER, "تذكيرات الصلاة", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "إشعار قبل الأذان وتذكيرات الضحى والأذكار"
        })
        } catch (e: Throwable) { CrashGuard.log(e) }   // قنوات ناقصة = إشعارات أقل، مش إقلاع واقع
    }
}
