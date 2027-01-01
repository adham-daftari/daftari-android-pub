package com.daftari.app.ui.misc

import android.app.AlertDialog
import android.content.Context
import android.widget.CheckBox
import android.widget.LinearLayout
import com.daftari.app.BuildConfig
import com.daftari.app.CrashGuard
import com.daftari.app.R
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.prayer.PrayerEngine
import com.daftari.app.tools.ToolScreen
import com.daftari.app.ui.design.Packs
import com.daftari.app.ui.design.ThemeStore
import com.daftari.app.ui.design.Ui

/**
 * «الإعدادات»: بوابة في شبكة الرئيسية بنفس شكل باقي البوابات.
 * الترتيب على نمط إعدادات المصلي: عامة، تصحيح المواقيت، الأذان والإقامة، التنبيهات، المظهر،
 * التسبيح، الأذكار، عام. إعدادات حقيقية فقط: كل صف بيفتح شاشة شغالة أو بيغيّر قيمة فعلية.
 * ممنوع أي بند داخلي أو تجريبي، وممنوع أي وحدة ليها أيقونة في الشبكة.
 */
class SettingsScreen : ToolScreen() {
    override val screenTitle = "الإعدادات"

    private fun restart() { try { requireActivity().recreate() } catch (e: Throwable) { CrashGuard.log(e) } }
    private fun openT(fr: androidx.fragment.app.Fragment) {
        try { parentFragmentManager.beginTransaction().replace(R.id.container, fr).addToBackStack("unit").commitAllowingStateLoss() }
        catch (e: Throwable) { CrashGuard.log(e) }
    }
    private fun apply() { try { com.daftari.app.prayer.AdhanScheduler.reschedule(requireContext()) } catch (e: Throwable) { CrashGuard.log(e) } }
    private fun toggle(ctx: Context, label: String, on: Boolean, f: (Boolean) -> Unit) = CheckBox(ctx).apply {
        text = label; textSize = 15f; isChecked = on
        setTextColor(ctx.resources.getColor(R.color.scoped_ink_on_surface, null))
        setOnCheckedChangeListener { _, c -> try { f(c) } catch (e: Throwable) { CrashGuard.log(e) } }
    }
    private fun choose(ctx: Context, title: String, labels: Array<String>, cur: Int, set: (Int) -> Unit) {
        try {
            AlertDialog.Builder(ctx).setTitle(title).setSingleChoiceItems(labels, cur) { d, w -> set(w); d.dismiss() }
                .setNegativeButton("إلغاء", null).show()
        } catch (e: Throwable) { CrashGuard.log(e) }
    }
    /** صف بشكل المصلي: عنوان، وقيمة على الشمال، وسهم لو بيفتح شاشة */
    private fun row(c: LinearLayout, ctx: Context, title: String, value: String?, open: (() -> Unit)?) {
        val box = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 18, 0, 18); gravity = android.view.Gravity.CENTER_VERTICAL }
        box.addView(android.widget.TextView(ctx).apply {
            text = title; textSize = 16f; setTextColor(ctx.resources.getColor(R.color.scoped_ink_on_surface, null))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        })
        if (!value.isNullOrBlank()) box.addView(android.widget.TextView(ctx).apply {
            text = value; textSize = 14f; setTextColor(ctx.resources.getColor(R.color.scoped_secondary_on_surface, null)); setPaddingRelative(0, 0, 10, 0)
        })
        if (open != null) {
            box.addView(android.widget.TextView(ctx).apply { text = "\u2039"; textSize = 20f; setTextColor(ctx.resources.getColor(R.color.scoped_gold, null)) })
            box.isClickable = true
            box.setOnClickListener { try { open() } catch (e: Throwable) { CrashGuard.log(e) } }
        }
        c.addView(box)
        c.addView(Ui.divider(ctx))
    }
    private fun group(ctx: Context, title: String, block: LinearLayout.() -> Unit) {
        val c = Ui.card(ctx); c.addView(Ui.heading(ctx, title))
        c.block()
        root?.addView(c)
    }
    private var root: LinearLayout? = null


    /** حالة العمل في الخلفية: هل التطبيق مستثنى من توفير البطارية، وهل مسموح له بالمنبّهات الدقيقة */
    private fun backgroundStatus(ctx: Context): String {
        val pm = ctx.getSystemService(android.os.PowerManager::class.java)
        val batteryOk = try { pm?.isIgnoringBatteryOptimizations(ctx.packageName) == true } catch (e: Throwable) { false }
        val alarmOk = try {
            if (android.os.Build.VERSION.SDK_INT >= 31) {
                val am = ctx.getSystemService(android.app.AlarmManager::class.java)
                am?.canScheduleExactAlarms() == true
            } else true
        } catch (e: Throwable) { false }
        return when {
            batteryOk && alarmOk -> "جاهز"
            !alarmOk && !batteryOk -> "يحتاج إذنين"
            !alarmOk -> "يحتاج إذن المنبّهات"
            else -> "يحتاج استثناء البطارية"
        }
    }

    /** فتح إعدادات النظام المطلوبة فعليًا (لا شيء شكلي: كل زر يفتح شاشة نظام حقيقية) */
    private fun backgroundHelp(ctx: Context) {
        try {
            val items = arrayOf("السماح بالمنبّهات الدقيقة", "استثناء من توفير البطارية")
            AlertDialog.Builder(ctx).setTitle("لكي تصل المواقيت في وقتها")
                .setItems(items) { _, w ->
                    try {
                        if (w == 0) {
                            if (android.os.Build.VERSION.SDK_INT >= 31) {
                                ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                    android.net.Uri.parse("package:" + ctx.packageName)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        } else {
                            ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    } catch (e: Throwable) {
                        CrashGuard.log(e)
                        try { ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_SETTINGS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e2: Throwable) { CrashGuard.log(e2) }
                    }
                }
                .setNegativeButton("إغلاق", null).show()
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    override fun render(ctx: Context, col: LinearLayout) {
        val p = Prefs(ctx); val st = ThemeStore(ctx); val ar = false
        root = col

        // ١) الإعدادات العامة
        group(ctx, "الإعدادات العامة") {
            row(this, ctx, "اللغة", if (ar) "عربية، أرقام عربية" else "عربية، أرقام لاتينية", null)
            // ٢٣ ديسمبر ٢٠٢٦ — توجل الأرقام اتشال: التطبيق لاتيني، والمصحف هندي بس.
            row(this, ctx, "تفعيل الإشعارات", if (p.dhikrOn || p.iqamaOn || p.jumuahOn || p.fastOn) "مفعّلة" else "موقوفة", { openT(com.daftari.app.prayer.PrayerPlusFragment()) })
            row(this, ctx, "نمط صوت الأذان", "مضمّن أو ملفك", { openT(com.daftari.app.prayer.AdhanSettingsFragment()) })
            row(this, ctx, "العمل في الخلفية والمنبّهات الدقيقة", backgroundStatus(ctx), { backgroundHelp(ctx) })
        }

        // ٢) تصحيح مواقيت الصلاة
        group(ctx, "تصحيح مواقيت الصلاة") {
            row(this, ctx, "طريقة الحساب", PrayerEngine.METHODS[p.method] ?: p.method, {
                val keys = PrayerEngine.METHODS.keys.toList()
                choose(ctx, "طريقة الحساب", PrayerEngine.METHODS.values.toTypedArray(), keys.indexOf(p.method)) { w -> p.method = keys[w]; p.methodManual = true; p.methodNeedsConfirm = false; apply(); restart() }
            })
            row(this, ctx, "المذهب / تصحيح صلاة العصر", if (p.madhhab == "HANAFI") "الحنفي" else "الجمهور", {
                choose(ctx, "مذهب العصر", arrayOf("الجمهور (الشافعي ومالك وأحمد)", "الحنفي"), if (p.madhhab == "HANAFI") 1 else 0) { w ->
                    p.madhhab = if (w == 1) "HANAFI" else "SHAFI"; apply(); restart()
                }
            })
            // تصحيح مواقيت الصلاة: دقائق تُضاف أو تُطرح لكل صلاة على حدة
            for (pr in PrayerEngine.FIVE) {
                val off = p.offset(pr)
                row(this, ctx, "تصحيح " + pr, if (off == 0) "بلا تصحيح" else (if (off > 0) "+" else "−") + U.digits(Math.abs(off).toString(), ar) + " دقيقة", {
                    val vals = IntArray(21) { it - 10 }
                    val labels = vals.map { v -> if (v == 0) "بلا تصحيح" else (if (v > 0) "+" else "−") + U.digits(Math.abs(v).toString(), ar) + " دقيقة" }.toTypedArray()
                    choose(ctx, "تصحيح " + pr, labels, vals.indexOf(off)) { w -> p.setOffset(pr, vals[w]); apply(); restart() }
                })
            }
            addView(Ui.muted(ctx, "التوقيت الصيفي بيجي تلقائيًا من المنطقة الزمنية المختارة (منطقة المدينة أو منطقة الجهاز)، فمفيش مفتاح يدوي له."))
        }

        // ٣) الموقع
        group(ctx, "التاريخ الهجري") {
            // ITM-0057: بداية الشهر مش واحدة في كل بلد، فالتصحيح بإيد المستخدم
            // مش فرض من التطبيق. التصحيح بيتطبّق على كل التواريخ المعروضة.
            row(this, ctx, "تصحيح التاريخ الهجري",
                if (p.hijriOffset == 0) "بلا تصحيح" else (if (p.hijriOffset > 0) "+" else "−") + U.digits(Math.abs(p.hijriOffset).toString(), ar) + " يوم", {
                    val vals = intArrayOf(-2, -1, 0, 1, 2)
                    val labels = vals.map { v ->
                        if (v == 0) "بلا تصحيح" else (if (v > 0) "+" else "−") + U.digits(Math.abs(v).toString(), ar) + " يوم"
                    }.toTypedArray()
                    choose(ctx, "تصحيح التاريخ الهجري", labels, vals.indexOf(p.hijriOffset)) { w ->
                        p.hijriOffset = vals[w]
                        com.daftari.app.U.hijriOffsetDays = p.hijriOffset
                        restart()
                    }
                })
            addView(Ui.muted(ctx, "التاريخ بيتحسب من تقويم أم القرى. لو أهل بلدك بدأوا الشهر يوم قبله أو بعده، صحّحه هنا."))
        }

        group(ctx, "الموقع") {
            row(this, ctx, "الموقع والمنطقة الزمنية", p.cityName.ifBlank { "غير محدد" }, { openT(com.daftari.app.prayer.LocationScreen()) })
        }

        // ٤) الأذان والإقامة
        group(ctx, "الأذان والإقامة") {
            row(this, ctx, "أصوات الأذان ومستوى الصوت", null, { openT(com.daftari.app.prayer.AdhanSettingsFragment()) })
            row(this, ctx, "تذكيرات الأذان والإقامة", null, { openT(com.daftari.app.prayer.PrayerPlusFragment()) })
        }

        // ٤) التنبيهات
        group(ctx, "التنبيهات") {
            row(this, ctx, "صوت التنبيه (مضمّن أو من هاتفك)", null, { openT(com.daftari.app.prayer.PrayerPlusFragment()) })
            row(this, ctx, "تذكيرات الصلاة: قبل الأذان، الإقامة، الجمعة، الصيام", null, { openT(com.daftari.app.prayer.PrayerPlusFragment()) })
            row(this, ctx, "تذكير التحفيظ اليومي", if (p.hifzRem < 0) "مغلق" else U.digits(String.format(java.util.Locale.ROOT, "%02d:%02d", p.hifzRem / 60, p.hifzRem % 60), ar), {
                val cur = if (p.hifzRem >= 0) p.hifzRem else 20 * 60
                try {
                    android.app.TimePickerDialog(ctx, { _, h, m -> p.hifzRem = h * 60 + m; apply() }, cur / 60, cur % 60, true).show()
                } catch (e: Throwable) { CrashGuard.log(e) }
            })
            // **`quietFrom`/`quietTo` دقايق من نص الليل، مش ساعات** (`Prefs.kt:410-414`: 1380 و240).
            // `"%02d:00"` عليهم كان بيطبع **«1380:00 - 240:00»** في قايمة الإعدادات.
            // الصيغة الصح موجودة في `PrayerPlusFragment.mm` و`NotificationsScreen:31`.
            row(this, ctx, "ساعات الهدوء", U.isolate(
                U.digits(String.format(java.util.Locale.ROOT, "%02d:%02d", p.quietFrom / 60, p.quietFrom % 60), ar) + " — " +
                U.digits(String.format(java.util.Locale.ROOT, "%02d:%02d", p.quietTo / 60, p.quietTo % 60), ar)
            ), { openT(com.daftari.app.prayer.PrayerPlusFragment()) })
        }

        // ٥) المظهر
        group(ctx, "المظهر") {
            row(this, ctx, "الثيم والألوان", Packs.nameOf(ctx, st.themeId), {
                try {
                    Packs.load(ctx); val packs = Packs.themes
                    if (packs.isNotEmpty()) choose(ctx, "الثيم", packs.map { it.name }.toTypedArray(), packs.indexOfFirst { it.id == st.themeId }) { w -> st.themeId = packs[w].id; restart() }
                } catch (e: Throwable) { CrashGuard.log(e) }
            })
            row(this, ctx, "الوضع", arrayOf("حسب النظام", "نهاري", "ليلي")[p.themeMode.coerceIn(0, 2)], {
                choose(ctx, "الوضع", arrayOf("حسب النظام", "نهاري", "ليلي"), p.themeMode.coerceIn(0, 2)) { w ->
                    p.themeMode = w
                    try { (ctx.applicationContext as com.daftari.app.DaftariApp).applyTheme(w) } catch (e: Throwable) { CrashGuard.log(e) }
                    restart()
                }
            })
            row(this, ctx, "حجم الخط", U.digits(p.readerSize.toInt().toString(), ar) + "%", {
                choose(ctx, "حجم الخط", arrayOf("14", "16", "18", "20", "22", "24", "26").map { U.digits(it, ar) }.toTypedArray(), 0) { w ->
                    p.readerSize = floatArrayOf(14f, 16f, 18f, 20f, 22f, 24f, 26f)[w]; restart()
                }
            })
            row(this, ctx, "الهيكل", arrayOf("مريح", "متوازن", "مضغوط")[st.skin.coerceIn(0, 2)], {
                choose(ctx, "الهيكل", arrayOf("مريح", "متوازن", "مضغوط"), st.skin.coerceIn(0, 2)) { st.skin = it; restart() }
            })
            addView(toggle(ctx, "تباين عالي", st.highContrast) { st.highContrast = it; restart() })
            addView(toggle(ctx, "ألوان مناسبة لعمى الألوان", st.colorblind) { st.colorblind = it; restart() })
            addView(toggle(ctx, "وضع القراءة (ورق دافئ)", st.reading) { st.reading = it; restart() })
            // 2026-12-12: مفاتيح كانت بتتحكم في السلوك من غير أي شاشة توصلها (docs/vanished-features.md)
            addView(toggle(ctx, "تقليل الحركة", p.reduceMotion) { p.reduceMotion = it; restart() })
            addView(toggle(ctx, "لمسات الأزرار", p.touchFx) { p.touchFx = it; restart() })
            addView(toggle(ctx, "إمالة الخلفية بحساس الحركة", p.meshTilt) { p.meshTilt = it; restart() })
        }

        // ٦) التسبيح
        group(ctx, "التسبيح") {
            row(this, ctx, "صوت التسبيح والاهتزاز وحجم الخط", null, { openT(com.daftari.app.ui.misc.TasbihSettingsScreen()) })
        }

        // ٧) الأذكار
        group(ctx, "الأذكار") {
            row(this, ctx, "أذكار الصباح والمساء والعداد والتشكيل", null, { openT(com.daftari.app.ui.misc.AdhkarSettingsScreen()) })
        }

        // ٨) المساعدة — سجل الأعطال
        group(ctx, "المساعدة") {
            row(this, ctx, "سجل الأعطال", null, { openT(CrashLogScreen()) })
        }

        // ٨.٥) النسخ الاحتياطي والاستعادة — قسم لوحده، مش مدفون في «عام».
        // ٢٦ ديسمبر ٢٠٢٦: ده كان مدخل ⋮ العايم على الرئيسية؛ الزرار اتشال والقسم فضل هنا.
        group(ctx, "النسخ الاحتياطي والاستعادة") {
            row(this, ctx, "نسخة احتياطية واستعادة", null, { openT(MoreFragment()) })
        }

        // ٩) عام
        group(ctx, "عام") {
            addView(toggle(ctx, "توفير البطارية (يوقف الحركة والخلفيات)", p.powerSaving) { p.powerSaving = it; restart() })
            row(this, ctx, "عن التطبيق", "الإصدار " + BuildConfig.VERSION_NAME, { openT(com.daftari.app.blk2.S54About()) })
        }
    }
}
