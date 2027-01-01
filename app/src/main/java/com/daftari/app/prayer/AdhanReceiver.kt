package com.daftari.app.prayer

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.daftari.app.DaftariApp
import com.daftari.app.MainActivity
import com.daftari.app.R
import com.daftari.app.data.Prefs

class AdhanReceiver : BroadcastReceiver() {

    /** وضع السيارة مفعّل؟ الاختيار مخزّن في S154Car عبر SysStore. */
    private fun carModeOn(ctx: Context): Boolean = try {
        com.daftari.app.blk2.sys.SysStore(ctx).b("mode_car", false)
    } catch (e: Throwable) { false }

    private fun hm(ms: Long): String {
        val c = java.util.Calendar.getInstance(); c.timeInMillis = ms
        return com.daftari.app.U.digits(String.format(java.util.Locale.ROOT, "%02d:%02d", c.get(java.util.Calendar.HOUR_OF_DAY), c.get(java.util.Calendar.MINUTE)))
    }

    override fun onReceive(ctx: Context, intent: Intent) {
        com.daftari.app.tools.T.logEvent(ctx, "adhan", "fired")
        val prayer = intent.getStringExtra(AdhanScheduler.EXTRA_PRAYER) ?: return
        val kind = intent.getStringExtra(AdhanScheduler.EXTRA_KIND) ?: "adhan"
        // PRAY-23 — حراسة الأذان: «ضرب» بيتسجل هنا من الريسيفر نفسه، ولو التأخير عدّى نافذة
        // التعويض (١٥ دقيقة) بنبعت تنبيه بدل صوت متأخر: أذان الفجر بعد ساعتين مش أذان.
        if (kind == "adhan") {
            val lateMin = AdhanGuard.markFired(ctx, prayer, System.currentTimeMillis())
            if (lateMin != null) {
                AdhanGuard.alertLate(ctx, prayer, lateMin)
                AdhanScheduler.reschedule(ctx)
                return
            }
        }
        val prefs = Prefs(ctx)
        // ١٩ ديسمبر ٢٠٢٦ — مسار فحص: بنجدول منبّه حقيقي بعد ثواني ونرجّع.
        // ليه: `am broadcast` من الشل مابيديش استثناء بدء خدمة أمامية، فالفحص كان
        // بيقول «الصوت ممنوع» بسبب الهارنس مش بسبب التطبيق. المنبّه بيدي الاستثناء.
        if (kind == "schedtest") {
            // ١٩ ديسمبر ٢٠٢٦: `cmd audio set-ringer-mode silent` من الشل مش بيتطبّق
            // على الإيموليتور (الرنّر فضل NORMAL)، فالحالة المسماة «صامت» كانت بتتقاس
            // وهي مش مكتومة. بنضبط الرنّر من التطبيق نفسه عشان القياس يبقى حقيقي.
            try {
                when (intent.getStringExtra("ringer")) {
                    "silent" -> (ctx.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager).ringerMode = android.media.AudioManager.RINGER_MODE_SILENT
                    "normal" -> (ctx.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager).ringerMode = android.media.AudioManager.RINGER_MODE_NORMAL
                }
            } catch (e: Throwable) { android.util.Log.i("DAFTARI_ADHAN", "ringer set failed=" + e) }
            try {
                val secs = intent.getIntExtra("secs", 8).coerceIn(3, 60)
                val pi = PendingIntent.getBroadcast(ctx, 9001,
                    Intent(ctx, AdhanReceiver::class.java)
                        .putExtra(AdhanScheduler.EXTRA_PRAYER, prayer)
                        .putExtra(AdhanScheduler.EXTRA_KIND, "adhan"),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                val am = ctx.getSystemService(android.app.AlarmManager::class.java)
                val at = System.currentTimeMillis() + secs * 1000L
                try { am.setExactAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, at, pi) }
                catch (e: Throwable) { am.set(android.app.AlarmManager.RTC_WAKEUP, at, pi) }
                android.util.Log.i("DAFTARI_ADHAN", "schedtest at=+" + secs + "s")
            } catch (e: Throwable) { android.util.Log.i("DAFTARI_ADHAN", "schedtest failed=" + e) }
            return
        }
        if (kind in listOf(PrayerPlus.K_IQAMA, PrayerPlus.K_RESTORE, PrayerPlus.K_DHIKR, PrayerPlus.K_PHRASE, PrayerPlus.K_JUMUAH, PrayerPlus.K_FAST, PrayerPlus.K_BAR)) {
            try { PrayerPlus.handle(ctx, kind, prayer, prefs) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
            return
        }
        // DHIKR-04 (باتش): أنواع إشعارات الأذكار الجديدة (مراجعة · قراءة · مهام · مناسبات ·
        // مواعيد · أهداف · دروس · اختبارات) بقت تتعرض. الشاشة بتجدولها بالفعل من الكود بتاعنا؛
        // السطر ده هو اللي بيخلي الـreceiver يعرضها.
        if (com.daftari.app.build.dhikr.DhikrNotifs.handle(ctx, kind, prayer)) return
        // وضع السيارة (S154): الأذان بس هو اللي بيضرب، والباقي بيتكبّت.
        // «فاكر تحفظ صفحة ٣» مش مفيد وهو سايق؛ الأذان هو اللي يهم. مش كتم كامل — الأذان بيفضل.
        // سطرين في مكان واحد بدل ما كل مُرسِل يفتكر يفلتر بنفسه.
        if (kind != "adhan" && carModeOn(ctx)) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val openPi = PendingIntent.getActivity(ctx, 1, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val builder: NotificationCompat.Builder
        if (kind == AdhanScheduler.KIND_NAHY) {
            val start = intent.getLongExtra(AdhanScheduler.EXTRA_NAHY_START, 0L)
            val end = intent.getLongExtra(AdhanScheduler.EXTRA_NAHY_END, 0L)
            if (ReminderSound.inQuietNow(prefs)) return
            val label = when (prayer) {
                AdhanScheduler.NAHY_FAJR -> "من الفجر إلى الشروق"
                AdhanScheduler.NAHY_ISTIWA -> "وقت الاستواء"
                AdhanScheduler.NAHY_ASR -> "من العصر إلى المغرب"
                else -> ""
            }
            val span = if (start > 0 && end > 0) " (" + hm(start) + " – " + hm(end) + ")" else ""
            val nb = NotificationCompat.Builder(ctx, DaftariApp.CH_REMINDER)
                .setContentTitle("وقت نهي عن الصلاة")
                .setContentText(label + span + " — الحكم الشرعي لهذا الوقت: لم يُضف بعد، يحتاج مراجع.")
                .setStyle(NotificationCompat.BigTextStyle().bigText(label + span + " — الحكم الشرعي لهذا الوقت: لم يُضف بعد، يحتاج مراجع. التطبيق يعرض الوقت فقط ولا يفتي."))
                .setSmallIcon(R.drawable.ic_prayer)
                .setContentIntent(openPi).setAutoCancel(true)
            try { nm.notify(900000 + prayer.hashCode(), nb.build()) } catch (e: SecurityException) {}
            return
        }
        if (kind == AdhanScheduler.KIND_EXIT) {
            val end = intent.getLongExtra(AdhanScheduler.EXTRA_WINDOW_END, 0L)
            val mins = if (end > 0) ((end - System.currentTimeMillis()) / 60_000L).coerceAtLeast(0L) else 0L
            val nb = NotificationCompat.Builder(ctx, DaftariApp.CH_REMINDER)
                .setContentTitle("باقي على خروج وقت " + prayer)
                .setContentText("باقي " + com.daftari.app.U.digits(mins.toString()) + " دقيقة على خروج وقت " + prayer)
                .setSmallIcon(R.drawable.ic_prayer)
                .setContentIntent(openPi).setAutoCancel(true)
            try { nm.notify(910000 + prayer.hashCode(), nb.build()) } catch (e: SecurityException) {}
            return
        }
        // ١٩ ديسمبر ٢٠٢٦ — التصريحات مرفوعة فوق سلسلة الإشعارات عشان قسم الصوت
        // تحت يقرا نتيجة محاولة التشغيل والقناة اللي اتنشرت بيها.
        var custom: String? = null
        var playOk = false
        var playErr: String? = null
        var ch: String = DaftariApp.CH_FULL

        if (kind == "reminder") {
            // وقت الأذان الفعلي للصلاة هذه + اسم المدينة، عشان {الوقت} و{المدينة} يتملوا بقيم حقيقية.
            val adhanTime = try {
                val t = com.daftari.app.prayer.PrayerEngine.timesFor(prefs, java.time.LocalDate.now())[prayer]
                if (t != null) hm(t.time) else ""
            } catch (e: Throwable) { "" }
            val city = try { prefs.cityName } catch (e: Throwable) { "" }
            val own = ReminderSound.play(ctx, "pre")
            builder = NotificationCompat.Builder(ctx, if (own) ReminderSound.CH_Q else DaftariApp.CH_REMINDER)
                // نص الإشعار بقى من القوالب المعتمدة (NotifTemplates) — المفتاحين
                // s34_title/s34_body بقى لهم قارئ حقيقي هنا، ومفيش محرر نص حر.
                .setContentTitle(com.daftari.app.prayer.NotifTemplates.render(
                    com.daftari.app.prayer.NotifTemplates.title(ctx), prayer, adhanTime, city))
                .setContentText(com.daftari.app.prayer.NotifTemplates.render(
                    com.daftari.app.prayer.NotifTemplates.body(ctx), prayer, adhanTime, city))
                .setSmallIcon(R.drawable.ic_prayer)
                .setContentIntent(openPi).setAutoCancel(true)
        } else if (kind == "todo") {
            val own = ReminderSound.playAlert(ctx, "todo")
            builder = NotificationCompat.Builder(ctx, if (own) ReminderSound.CH_Q else DaftariApp.CH_REMINDER)
                .setContentTitle("تذكير بمهمة")
                .setContentText(prayer)
                .setSmallIcon(R.drawable.ic_adhkar)
                .setContentIntent(openPi).setAutoCancel(true)
            try { nm.notify(prayer.hashCode() + 700000, builder.build()) } catch (e: SecurityException) {}
            return
        } else if (kind == AdhanScheduler.KIND_MED) {
            // تذكير جرعة دواء (P12). قناة التذكيرات، وبلا صوت أذان، وبلا إعادة جدولة بعده.
            val medId = intent.getStringExtra(AdhanScheduler.EXTRA_MED_ID) ?: prayer
            val at = intent.getStringExtra(AdhanScheduler.EXTRA_MED_TIME) ?: ""
            val body = (if (at.isBlank()) "وقت الجرعة." else "الجرعة المجدولة الساعة " + at + ".") +
                " الإشعار تذكير مش سجل — التطبيق مش بيسجّل إنك أخدت الجرعة."
            builder = NotificationCompat.Builder(ctx, DaftariApp.CH_REMINDER)
                .setContentTitle("جرعة: " + prayer)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setSmallIcon(R.drawable.ic_adhkar)
                .setContentIntent(openPi).setAutoCancel(true)
            try { nm.notify(800000 + (medId.hashCode() and 0xFFFFFF), builder.build()) } catch (e: SecurityException) {}
            return
        } else if (kind == "kanz") {
            val ownKanz = ReminderSound.playAlert(ctx, "kanz")
            val body = "وقت ورد الكنز الذي اخترته. افتح الكنز وأكمل عدّاد اليوم. هذا الإشعار تذكير بالوقت فقط وبلا حكم شرعي."
            builder = NotificationCompat.Builder(ctx, if (ownKanz) ReminderSound.CH_Q else DaftariApp.CH_REMINDER)
                .setContentTitle("تذكير بورد الكنز")
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setSmallIcon(R.drawable.ic_adhkar)
                .setContentIntent(openPi).setAutoCancel(true)
        } else if (kind == "hifz") {
            val ownHifz = ReminderSound.playAlert(ctx, "hifz")
            val body = "وقت ورد التحفيظ اليومي. افتح التحفيظ وكمّل المراجعة. الإشعار تذكير بالوقت فقط."
            builder = NotificationCompat.Builder(ctx, if (ownHifz) ReminderSound.CH_Q else DaftariApp.CH_REMINDER)
                .setContentTitle("تذكير بالتحفيظ")
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setSmallIcon(R.drawable.ic_adhkar)
                .setContentIntent(openPi).setAutoCancel(true)
        } else if (kind == "adhkar") {
            val ownAdh = ReminderSound.playAlert(ctx, "adhkar")
            builder = NotificationCompat.Builder(ctx, if (ownAdh) ReminderSound.CH_Q else DaftariApp.CH_REMINDER)
                .setContentTitle(prayer)
                .setContentText("وقت " + prayer + "، افتح دفتري واقرأها بعدّاد")
                .setSmallIcon(R.drawable.ic_adhkar)
                .setContentIntent(openPi).setAutoCancel(true)
        } else {
            custom = try { AdhanStore.fileFor(ctx, prayer) } catch (e: Throwable) { null }
            val choice = prefs.adhanChoice(prayer)
            // ١٩ ديسمبر ٢٠٢٦ (قرار صاحبه): الصوت بيتجرب **قبل** اختيار القناة. لو الخدمة
            // ما قدرتش تبدأ (ForegroundServiceStartNotAllowed على أندرويد ١٤) الإشعار
            // ما ينفعش يطلع ساكت — ينشر على قناة بصوت ويتكتب `fallback_channel`.
            val ringNow = if (kind == "adhan" && choice != "silent") AdhanRing.mayRingNow(ctx) else false
            playOk = false
            playErr = null
            if (kind == "adhan" && ringNow && custom != null) {
                try {
                    AdhanPlayService.play(ctx, custom, "صلاة " + prayer)
                    playOk = true
                } catch (e: Throwable) {
                    playErr = e.javaClass.simpleName + ": " + e.message
                    com.daftari.app.CrashGuard.log(e)
                }
            }
            // ٢٠٢٦/١٢/٢٠ — التسمية كانت بتوهم: `play ok=true` معناها **الخدمة قبلت الطلب**،
            // مش إن الصوت طلع. الدليل الوحيد على الصوت هو سطر `ADHAN_PLAY state=started`
            // من الخدمة نفسها + `dumpsys audio`. السطر ده اتسمّى باسمه.
            android.util.Log.i("DAFTARI_ADHAN", "service_start accepted=" + playOk + " err=[" + (playErr ?: "none") + "] — مش دليل صوت؛ الدليل ADHAN_PLAY")
            // «اهتزاز» بيستخدم القناة اللي من غير اهتزاز، لأن النمط المخصص لكل صلاة
            // هو اللي بيهزّ (ITM-0202). لو الاتنين اشتغلوا مع بعض، المستخدم بيحس بزوزتين.
            // `adhanChoice` مابياخدش غير "default" و"silent" ومعرّفات الشيوخ — حوار الإعدادات
            // (`AdhanSettingsFragment.choose`) مابيعرضش «اهتزاز» أصلًا، و`setAdhanChoice` مابيتنادى
            // من مكان تاني غير التصفير. فالفرع ده كان مستحيل يتحقق. الاهتزاز الحقيقي في `adhanMode`.
            // القناة الساكتة مسموحة بس لما الصوت اشتغل فعلًا من الخدمة — مفيش صوت مزدوج،
            // ومفيش إشعار ساكت لما الصوت فشل.
            ch = if (choice == "silent") DaftariApp.CH_SILENT else if (custom != null && playOk) DaftariApp.CH_VIBRATE else if (custom != null) (if (prefs.adhanMode(prayer) == "vibrate") DaftariApp.CH_VIBRATE_PATTERN else DaftariApp.CH_FULL) else if (custom == null && prefs.adhanMode(prayer) == "vibrate") DaftariApp.CH_VIBRATE_PATTERN else when (prefs.adhanMode(prayer)) {
                "short" -> DaftariApp.CH_SHORT
                "silent" -> DaftariApp.CH_SILENT
                else -> DaftariApp.CH_FULL
            }
            // ITM-0129 (باتش): أذان الفجر بيفتح شاشة المهمة بدل الرئيسية العامة،
            // والباقي زي ما هو. الشاشة موجودة: build/pray/PrayFajrMission.kt.
            // ٢٥ ديسمبر ٢٠٢٦ — **`FajrMissionActivity` كان مبني ومتسجّل في المانيفست
            // ومحدش بينشئه.** الإشعار كان بيفتح `MainActivity` بتاب `fajr_mission`، يعني
            // المهمة بتظهر **جوه التطبيق** — واللي بيفرق في المنبّه إنها تطلع **فوق شاشة
            // القفل** من غير ما المستخدم يفتح حاجة (`showWhenLocked` + `turnScreenOn`).
            // الشاشتين بيعرضوا نفس `PrayFajrMission`؛ الفرق إن النشاط بيطلع لوحده.
            // المنبّه بلا مهمة = منبّه عادي، وده اللي المستخدم طلبه غير موجود.
            val adhanPi = if (prayer == AdhanHaptics.FAJR) PendingIntent.getActivity(ctx, 2,
                Intent(ctx, com.daftari.app.build.pray.FajrMissionActivity::class.java)
                    .putExtra(com.daftari.app.build.pray.FajrMissionActivity.EXTRA_FROM_ALARM, true),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE) else openPi
            builder = NotificationCompat.Builder(ctx, ch)
                .setContentTitle("حان الآن وقت صلاة " + prayer)
                .setContentText(if (prayer == AdhanHaptics.FAJR) "اضغط للمهمة قبل ما تسكّت المنبّه" else "اضغط لفتح دفتري")
                .setSmallIcon(R.drawable.ic_prayer)
                .setContentIntent(adhanPi).setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
            // ١٩ ديسمبر ٢٠٢٦ (قرار صاحبه): الشاشة الكاملة بتظهر في الصامت وعدم الإزعاج برضه —
            // السياسة الجديدة بتكتم **الصوت** بس، مش الشاشة. من أندرويد ١٤ لازم المستخدم
            // يمنح استخدام الشاشة الكاملة؛ لو ما منحهاش بنسيب الإشعار العالي بدل ما نفشل بصمت.
            try {
                // compileSdk عندنا ٣٣، فـ`canUseFullScreenIntent` (API 34) مش في الـSDK.
                // بنسألها بالانعكاس؛ لو غير موجودة (نسخة أقدم) السلوك الافتراضي هو السماح.
                val canFsi = if (android.os.Build.VERSION.SDK_INT >= 34) {
                    try { nm.javaClass.getMethod("canUseFullScreenIntent").invoke(nm) as? Boolean ?: true }
                    catch (x: Throwable) { true }
                } else true
                if (canFsi) {
                    val fsPi = PendingIntent.getActivity(ctx, 3, AdhanFullScreen.intent(ctx, prayer),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                    builder.setFullScreenIntent(fsPi, true)
                }
                else com.daftari.app.tools.T.logEvent(ctx, "adhan_fsi_denied", "صلاحية الشاشة الكاملة مش ممنوحة")
            } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        }
        try { nm.notify(prayer.hashCode() + (if (kind == "reminder") 500000 else 0), builder.build()) } catch (e: SecurityException) {}
        // ITM-0202: نمط اهتزاز مختلف لكل صلاة. في وضع «اهتزاز» الإشعار بيروح على
        // CH_VIBRATE_PATTERN اللي من غير اهتزاز، فالنمط ده هو اللي بيهزّ — مرة واحدة.
        if (kind == "adhan" && prefs.adhanMode(prayer) == "vibrate") {
            AdhanHaptics.vibrate(ctx, prayer)
        }
        // ITM-0202 (باتش): وميض الكاميرا كإشارة بصرية مع الأذان. نفس شرط الاهتزاز،
        // و٣ ومضات. لو الجهاز بلا كاميرا أو الإذن مقفول، الدالة بترجع false بهدوء.
        if (kind == "adhan" && prefs.adhanMode(prayer) == "vibrate") {
            try { com.daftari.app.build.pray.FlashSignal.flash(ctx, 3) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        }
        // ١٩ ديسمبر ٢٠٢٦ (قرار صاحبه): الأذان بيحترم الصامت وعدم الإزعاج.
        // الشاشة والإشعار بيفضلوا زي ما هما — الصوت بس هو اللي بيتكتم.
        // السبب: واحد في اجتماع أو جنبه حد نايم؛ الأذان اللي بيرنّ عليه مش رحمة.
        if (kind == "adhan" && prefs.adhanChoice(prayer) != "silent") {
            // ١٩ ديسمبر ٢٠٢٦: سطر قرار واحد يتقرا من اللوج في كل حالة (رفض/قبول/صامت/DND/override).
            // القنوات بتتزامن من هنا، مش من شاشة الإعداد بس — الـoverride ممكن يتغيّر من غيرها.
            val chSynced = AdhanRing.syncChannels(ctx)
            val ring = AdhanRing.mayRingNow(ctx)
            if (custom != null && !playOk) android.util.Log.i("DAFTARI_ADHAN", "fallback_channel=" + ch + " err=[" + (playErr ?: "none") + "]")
            android.util.Log.i("DAFTARI_ADHAN", "decide prayer=" + prayer + " mayRing=" + ring +
                " ringer=" + AdhanRing.ringerOf(ctx) + " filter=" + AdhanRing.filterOf(ctx) +
                " override=" + AdhanRing.bypassOn(prefs) + " channels=" + chSynced +
                " reason=[" + AdhanRing.reason(ctx) + "] choice=" + prefs.adhanChoice(prayer))
            if (ring) {
                android.util.Log.i("DAFTARI_ADHAN", "file=" + (custom ?: "none"))
            } else {
                // مش صمت أعمى: بيتسجل في اللوج بسبب واضح، عشان يبان في التشخيص ليه ما رِنّش.
                com.daftari.app.tools.T.logEvent(ctx, "adhan_muted", prayer + " — " + AdhanRing.reason(ctx))
            }
        }
        AdhanScheduler.reschedule(ctx)
    }
}
