package com.daftari.app.ui.home

import com.daftari.app.tools.T
import com.daftari.app.ui.design.ScopedPalette

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.content.Context
import android.graphics.LinearGradient
import android.graphics.Shader
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.daftari.app.CrashGuard
import com.daftari.app.MainActivity
import com.daftari.app.R
import com.daftari.app.U
import com.daftari.app.data.AppDb
import com.daftari.app.data.Prefs
import com.daftari.app.data.TodoStore
import com.daftari.app.library.HadithStore
import com.daftari.app.prayer.PrayerEngine
import com.daftari.app.quran.QuranDb
import com.daftari.app.ui.design.PrayerCard
import com.daftari.app.ui.design.Ui
import com.daftari.app.ui.day.DayFragment
import com.daftari.app.quran.KhatmaFragment
import com.daftari.app.quran.MushafFragment
import com.daftari.app.library.Adhkar2Screen
import com.daftari.app.ui.doors.DoorsGridFragment
import com.daftari.app.ui.misc.MoreFragment
import com.daftari.app.ui.misc.SabhaFragment
import com.daftari.app.ui.misc.ZakatFragment
import com.daftari.app.ui.tasks.TasksFragment
import com.daftari.app.hifz.HifzFragment
import com.daftari.app.library.LibraryFragment
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import android.animation.AnimatorSet

/**
 * الرئيسية بالشكل الجديد: هيدر المصلي (لون + زخرفة + رسمة المسجد) + بطاقة المواقيت + شريط التاريخ
 * + شبكة الوحدات. الأصول كلها من ملفات المصلي، والأرقام كلها من محرك المواقيت عندنا.
 */
class MoslayHomeFragment : HomeFragment() {

    private val handler = Handler(Looper.getMainLooper())
    private var tick: Runnable? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val ctx = requireContext()
        return try {
            val root = inflater.inflate(R.layout.home_moslay, container, false)
            bind(root)
            // ٢٦ ديسمبر ٢٠٢٦ — **كارت «أهلًا بك في دفتري» اتشال من الرئيسية.**
            // المرجع مفيهوش، وكان واخد نص الشاشة فوق المحتوى. الترحيب مكانه شاشة أول
            // تشغيل (`TourFragment` بخطواتها التلاتة)، فالميزة موجودة ومش مقطوعة.
            root
        } catch (e: Throwable) {
            CrashGuard.log(e)
            TextView(ctx).apply {
                text = "تعذّر فتح الرئيسية: " + (e.message ?: "")
                gravity = Gravity.CENTER
            }
        }
    }

    // ٢٦ ديسمبر ٢٠٢٦ — `welcomeIfFirstRun` اتشال من هنا. كارت «أهلًا بك في دفتري» مكانه
    // شاشة أول تشغيل (`TourFragment`: تلات خطوات + «أين ذهب...؟»)، ومش الرئيسية. المرجع
    // مفيهوش الكارت، وكان واخد نص الشاشة فوق المحتوى وبيدفع المواقيت تحت الطية.

    override fun onDestroyView() {
        tick?.let { handler.removeCallbacks(it) }
        tick = null
        prayerCard = null
        super.onDestroyView()
    }

    override fun onResume() {
        super.onResume()
        // التسجيل ممكن يكون حصل من «دفتر اليوم» — الدايرة تتحدّث أول ما نرجع للرئيسية
        refreshPrayerCard()
    }

    private fun bind(root: View) {
        val ctx = requireContext()
        val prefs = Prefs(ctx)
        // Seasons.today() بترجّع التاريخ المحقون في الاختبارات، وLocalDate.now() في التطبيق
        val today = try { com.daftari.app.ui.design.Seasons.today() } catch (e: Throwable) { LocalDate.now() }

        // حالة التحميل (٣) أول حاجة: هيكل الشاشة بيترسم قبل ما مواقيت اليوم تتوفر،
        // والحساب بيروح على خيط تاني. الشاشة بتتحدث كل ثانية فالعدّاد ما بيتأثرش —
        // اللي بيتغير إن أول إطار بقى «بيتم تحميل المواقيت» بدل أرقام ناقصة.
        showLoading(root, prefs)
        // ٢٦ ديسمبر ٢٠٢٦ — **دايرة الأبواب ما بتستناش المواقيت.** كانت بتتركب جوّه
        // `bindLoaded`، فلو الحساب اتأخر (أو فشل) الشاشة كانت بتقف على سكيلتون وقرص
        // فلكي. الأبواب محتاجة `placement.json` بس، وهو محلي — تتركب فورًا، والقرص
        // يتعبّى لما المواقيت توصل.
        try { installDoorDial(root) } catch (e: Throwable) { CrashGuard.log(e) }
        lifecycleScope.launch {
            val data = try {
                withContext(Dispatchers.Default) { computeData(prefs, today) }
            } catch (e: Throwable) { CrashGuard.log(e); HomeData(today, null, e.message ?: "خطأ") }
            if (!isAdded || view == null) return@launch
            bindLoaded(root, prefs, today, data)
        }
    }

    /** بيانات أول رسم: الصلاة القادمة، أو الخطأ اللي منعها. */
    private class HomeData(val today: LocalDate, val next: Pair<String, Date>?, val error: String?)

    private fun computeData(prefs: Prefs, today: LocalDate): HomeData = try {
        val t = PrayerEngine.timesFor(prefs, today)
        if (t.isEmpty()) HomeData(today, null, "المواقيت رجعت فاضية") else HomeData(today, PrayerEngine.nextPrayer(prefs), null)
    } catch (e: Throwable) { HomeData(today, null, e.message ?: "خطأ في حساب المواقيت") }

    private fun bindLoaded(root: View, prefs: Prefs, today: LocalDate, data: HomeData) {
        val ctx = requireContext()
        dayTimes = try { PrayerEngine.timesFor(prefs, today) } catch (e: Throwable) { CrashGuard.log(e); emptyMap() }
        val error = data.error
        if (error != null) {
            CrashGuard.log(IllegalStateException("home times: " + error))
            showError(root, prefs)
        } else hideStates(root)

        // ---- الهيدر: سطر اليوم + المدينة ----
        val next = data.next
        val weekdayName = U.weekday(today)
        val cityName = prefs.cityName.ifBlank { "لم تُحدَّد مدينة" }
        // ٢٧ ديسمبر ٢٠٢٦ — «القاهرة» لوحدها في الكورنر (الموك أب)، و«الأحد» بيروح مع سطر التاريخ.
        root.findViewById<TextView>(R.id.mh_sub)?.text = cityName
        // ٢٧ ديسمبر ٢٠٢٦ — **الترس اتشال من الهيدر** (قرار الوالد): الإعدادات بابها
        // المستقل في الحلقة، والكورنر الشمال للشمس بس. مفيش مدخل مكرر.
        // ٣١ ديسمبر ٢٠٢٦ — **الشمس بقت مدخل الإعدادات.** الموكاب المعتمد (٢٨ ديسمبر) مافيهوش
        // ترس، والترس اتشال بقرار الوالد، فالسؤال كان: الشمس بتعمل إيه؟ اتفحص الكود:
        // `mh_sun` مالها أي `setOnClickListener` — كانت زينة بس (اللون بيتغيّر من
        // `setIconTint` في السطر اللي تحت). فبقت بتفتح الإعدادات بدل ما تفضل زينة،
        // من غير ترس جديد ومن غير كسر قرار أو موكاب.

        // ---- كارت الصلاة القادمة + قرص السماء ----
        val nextNameView = root.findViewById<TextView>(R.id.mh_next_name)
        val nextInView = root.findViewById<TextView>(R.id.mh_next_in)
        val plate = root.findViewById<SkyPlateView>(R.id.mh_plate)

        var cachedNext: Pair<String, Date>? = next
        var cachedAt = 0L
        var lastPlate = 0L

        fun refresh() {
            val now = System.currentTimeMillis()
            val cached = cachedNext
            if (now - cachedAt > 20_000L || cached == null || cached.second.time - now <= 0) {
                cachedNext = try { PrayerEngine.nextPrayer(prefs) } catch (e: Throwable) { CrashGuard.log(e); cachedNext }
                cachedAt = now
            }
            val t = cachedNext
            if (t == null) { nextNameView?.text = "—"; nextInView?.text = ""; return }
            nextNameView?.text = t.first
            val left = t.second.time - now
            val remain = remainText(left)
            nextInView?.text = remain
            // القرص الذهبي في قلب الدايرة — نفس أرقام الكارت، مصدر واحد.
            // ٢٦ ديسمبر ٢٠٢٦ — **مُنسِّق واحد.** القرص كان بيرسم بـ`hhmm()` والشريط بـ
            // `PrayerEngine.fmt()`، فاللقطة nav12 طلعت الفجر 05:17 في القرص و05:16 في الشريط.
            // الرقم واحد لأي شاشة بتعرض نفس الصلاة: نفس الدالة.
            val discTime = try { PrayerEngine.fmt(prefs, t.first, t.second) } catch (e: Throwable) { hhmm(t.second, prefs) }
            doorDial?.setCenter(t.first, discTime, remainOnDisc(left))
            if (plate != null && now - lastPlate > 30_000L) {
                lastPlate = now
                plate.setData(plateTimes(prefs, today), hourNow(prefs))
            }
        }
        refresh()

        tick = object : Runnable {
            override fun run() {
                try { refresh() } catch (e: Throwable) { CrashGuard.log(e) }
                // كل ثانية: نصّ الحالة بس بيتغيّر. إعادة رسم الكارت بتحصل لما الحالة نفسها تتغيّر.
                try { updateAdhan(root, prefs, false) } catch (e: Throwable) { CrashGuard.log(e) }
                try { applyPalette(root, prefs, today) } catch (e: Throwable) { CrashGuard.log(e) }
                handler.postDelayed(this, 1000L)
            }
        }
        // ٢٤ ديسمبر ٢٠٢٦ — **خطاف اللقطات: العدّاد الحيّ بيتوقف لما الهارنس يطلبه.**
        // العدّاد بيسيب نافذة الأندرويد متغيّرة، و`uiautomator dump` بيستنى نافذة ساكنة،
        // فالشاشة دي ما طلّعتش شجرة في ٦ جولات — وكل حارس بيقرا الشجرة كان أعمى على أول شاشة.
        // الإطار الأول كامل قبل السطر ده (`refresh()` + `updateAdhan(force=true)`)، فاللقطة
        // هي نفس اللي المستخدم بيشوفها أول لحظة، بس مش بتتحدّث. سلوك المستخدم ما بيتغيّرش.
        val noTick = com.daftari.app.ui.design.ShotMode.on(activity)
        if (noTick) {
            android.util.Log.i("DAFTARI_HOME", "no_tick=true — العدّاد الحيّ متوقف للقطعة")
        } else {
            handler.postDelayed(tick!!, 1000L)
        }

        // ---- بطاقة المواقيت وشريط التاريخ (تتحرك مع سهمَي اليوم) ----
        renderDay(root, prefs, today, 0, next?.first)
        root.findViewById<ImageView>(R.id.mh_prev_day)?.setOnClickListener {
            dayOffset -= 1; rerenderDay(root, prefs, today)
        }
        root.findViewById<ImageView>(R.id.mh_next_day)?.setOnClickListener {
            dayOffset += 1; rerenderDay(root, prefs, today)
        }
        root.findViewById<TextView>(R.id.mh_back_today)?.setOnClickListener {
            dayOffset = 0; rerenderDay(root, prefs, today)
        }

        // ---- شبكة الوحدات ----
        val grid = root.findViewById<LinearLayout>(R.id.mh_grid)
        if (grid != null) {
            // ٢٦ ديسمبر ٢٠٢٦ — **الشبكة اتشالت من العرض.** المرجع المعتمد للرئيسية
            // دايرة أبواب (`DoorDialView`)، والوحدات بتتوصل من الفهرس والشريط.
            // الكود فضل هنا (buildGrid) عشان الاختبارات والرجوع، بس مش بيترسم.
            // buildGrid(grid)
            // ٣٠ ديسمبر ٢٠٢٦ — **الشبكة القديمة كانت لسه بتترسم** رغم تعطيل buildGrid:
            // `mh_grid` في الـXML فيه ٥ خانات، واللقطة ورّت ٥ قباب رمادية مقطوعة تحت
            // الشاشة (الشجرة: mh_grid [2153→2208] وجواه ٥ LinearLayout + View).
            // المستخدم شافها وقال «خمس فجوات رمادية». بتتشال من الشجرة خلاص.
            grid.visibility = View.GONE
            try {
                installDoorDial(root)
                installMosqueBackdrop(root)
                padScrollForTabBar(root)
                // القرص بيتعبّى هنا كمان: اللقطة بتوقف النبضة (`ShotMode`)، فلو استنى
                // `tick` القرص هيطلع فاضي في الصورة — والقرص هو اللي بيتم الحكم عليه.
                next?.let { n ->
                    val dt = try { PrayerEngine.fmt(prefs, n.first, n.second) } catch (e: Throwable) { hhmm(n.second, prefs) }
                    val leftMs = n.second.time - System.currentTimeMillis()
                    doorDial?.setCenter(n.first, dt, remainOnDisc(leftMs))
                }
            } catch (e: Throwable) { CrashGuard.log(e) }
            // الأقسام اللي كانت في الرئيسية القديمة ورجعت ٢٠٢٦-١٢-١٢ (docs/vanished-features.md §٦)
            try { restoreLegacySections(root, grid, prefs, today, error != null) } catch (e: Throwable) { CrashGuard.log(e) }
            // شيب الموسم (بند ٣٧٨): زي المصلي — يبان بس في رمضان والحج، وبلا أي أرقام.
            try {
                val season = com.daftari.app.ui.design.Seasons.current(today)
                if (season.id != com.daftari.app.ui.design.Seasons.DEFAULT.id) {
                    val chip = TextView(requireContext()).apply {
                        text = season.label
                        textSize = 12.5f
                        gravity = Gravity.CENTER
                        setTypeface(typeface, android.graphics.Typeface.BOLD)
                        setTextColor(android.graphics.Color.WHITE)
                        setPadding(dp(14), dp(5), dp(14), dp(5))
                        // ١٦ ديسمبر ٢٠٢٦: سادة بلون واحد من الموارد — التدرّج كان بيحط النص الأبيض على ٢.٤٢.
                        background = android.graphics.drawable.GradientDrawable().apply {
                            cornerRadius = dp(14).toFloat()
                            setColor(androidx.core.content.ContextCompat.getColor(requireContext(), season.colorRes))
                        }
                        tag = "mh_season"
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(6) }
                    }
                    grid.addView(chip, 0)
                }
            } catch (e: Throwable) { CrashGuard.log(e) }
        }

        // اللوحة اللي تخص الوقت الحالي + حالة الأذان + شريط الأوفلاين: مرة واحدة عند الرسم،
        // وبعد كده التستة بتحدّثهم بس لما يتغيّروا فعلاً.
        try { applyPalette(root, prefs, today) } catch (e: Throwable) { CrashGuard.log(e) }
        try { updateAdhan(root, prefs, true) } catch (e: Throwable) { CrashGuard.log(e) }
        try { showOfflineIfNeeded(root) } catch (e: Throwable) { CrashGuard.log(e) }
    }

    /** إزاحة اليوم المختار بسهمَي شريط التاريخ: ٠ = اليوم، -١ = أمس، +١ = غدًا. */
    private var dayOffset = 0

    private fun rerenderDay(root: View, prefs: Prefs, today: LocalDate) {
        try {
            val nextName = if (dayOffset == 0) PrayerEngine.nextPrayer(prefs)?.first else null
            renderDay(root, prefs, today, dayOffset, nextName)
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    /**
     * مواقيت اليوم المعروض + تاريخه الهجري والميلادي + منتصف الليل والثلث الأخير.
     * كل الأرقام من PrayerEngine لنفس الموقع المحفوظ؛ مفيش أي رقم مكتوب بالإيد.
     * لما تعرض يوم غير اليوم: العدّاد (اللي بيعدّ لصلاة النهارده) بيتشال،
     * ويظهر سطر «عرض يوم آخر — ارجع لليوم» عشان ما يبقاش فيه تناقض بين الكارت والعدّاد.
     */
    private fun renderDay(root: View, prefs: Prefs, today: LocalDate, offset: Int, nextName: String?) {
        val day = today.plusDays(offset.toLong())
        val times = try { PrayerEngine.timesFor(prefs, day) } catch (e: Throwable) { CrashGuard.log(e); emptyMap<String, Date>() }

        val row = root.findViewById<LinearLayout>(R.id.mh_times_row)
        if (row != null) {
            row.removeAllViews()
            val nowH = hourNow(prefs)
            for (name in listOf("الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء")) {
                val at = times[name]
                // **الشروق مش صلاة.** كان بياخد نفس معاملة الصلوات: `bold` ولون «الجاية» لو
                // كان هو التالي، وشفافية ٠٫٤٥ لو عدّى. الشروق علامة وقت، مش وقت صلاة يتصلّى
                // عليه، فتمييزه بالطريقة دي بيوهم المستخدم إنه صلاة — والتظليل بيتقري كأنه
                // «الصلاة الجاية» وهي مش صلاة.
                val isPrayer = name != "الشروق"
                row.addView(astroCell(name, at, prefs, isNext = isPrayer && nextName == name,
                    past = isPrayer && offset == 0 && at != null && nowH > hourOf(at, prefs)))
            }
        }

        try {
            val maghrib = times["المغرب"]?.time
            val fajr = PrayerEngine.timesFor(prefs, day.plusDays(1))["الفجر"]?.time
            if (maghrib != null && fajr != null && fajr > maghrib) {
                val span = fajr - maghrib
                root.findViewById<TextView>(R.id.mh_midnight)?.text = hhmm(Date(maghrib + span / 2), prefs)
                root.findViewById<TextView>(R.id.mh_last_third)?.text = hhmm(Date(maghrib + (span * 2) / 3), prefs)
            }
            val rise = times["الشروق"]?.time
            if (rise != null && maghrib != null && maghrib > rise) {
                val len = maghrib - rise
                root.findViewById<TextView>(R.id.mh_daylen)?.text =
                    U.digits((len / 3_600_000L).toString()) + " س " +
                        U.digits(((len % 3_600_000L) / 60_000L).toString()) + " د"
            }
        } catch (e: Throwable) { CrashGuard.log(e) }

        // ٢٧ ديسمبر ٢٠٢٦ — سطر التاريخ تحت الحلقة بيبدأ باليوم: «الأحد · ١٨ رجب … · ٢٧ ديسمبر …»
        root.findViewById<TextView>(R.id.mh_date)?.text =
            U.weekday(day) + "  ·  " + U.hijri(day, false) + "  ·  " + U.gregorian(day, false)

        val otherDay = offset != 0
        root.findViewById<View>(R.id.mh_next_name)?.visibility = if (otherDay) View.GONE else View.VISIBLE
        root.findViewById<View>(R.id.mh_next_in)?.visibility = if (otherDay) View.GONE else View.VISIBLE
        root.findViewById<TextView>(R.id.mh_back_today)?.let {
            it.visibility = if (otherDay) View.VISIBLE else View.GONE
        }
    }

    private fun hourOf(d: Date, prefs: Prefs): Double {
        val zt = d.toInstant().atZone(PrayerEngine.zoneOf(prefs))
        return zt.hour + zt.minute / 60.0 + zt.second / 3600.0
    }

    private fun hourNow(prefs: Prefs): Double {
        val zt = java.time.ZonedDateTime.now(PrayerEngine.zoneOf(prefs))
        return zt.hour + zt.minute / 60.0 + zt.second / 3600.0
    }

    private fun plateTimes(prefs: Prefs, day: LocalDate): SkyPlateView.PlateTimes? = try {
        val t = PrayerEngine.timesFor(prefs, day)
        val z = PrayerEngine.zoneOf(prefs)
        fun h(n: String): Double? = t[n]?.let { d ->
            val zt = d.toInstant().atZone(z)
            zt.hour + zt.minute / 60.0
        }
        val fajr = h("الفجر")
        val rise = h("الشروق")
        val asr = h("العصر")
        val maghrib = h("المغرب")
        val isha = h("العشاء")
        if (fajr == null || rise == null || asr == null || maghrib == null || isha == null) {
            null
        } else {
            val off = z.rules.getOffset(java.time.Instant.now()).totalSeconds / 3600.0
            SkyPlateView.PlateTimes(
                lat = prefs.lat, lon = prefs.lon, tzHours = off,
                fajr = fajr, rise = rise,
                noon = (rise + maghrib) / 2.0,
                asr = asr, maghrib = maghrib, isha = isha,
                declination = HomeAstro.declination(System.currentTimeMillis(), off),
                dateUtcMillis = System.currentTimeMillis()
            )
        }
    } catch (e: Throwable) { CrashGuard.log(e); null }

    private fun astroCell(name: String, at: Date?, prefs: Prefs, isNext: Boolean, past: Boolean): View {
        val ctx = requireContext()
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        // ٢٦ ديسمبر ٢٠٢٦ — **الشريط بقى كحلي، فأحباره بقت من السطح.** الأحبار القديمة
        // (`cardAccent`/`cardMuted`/`cardInk`) كانت للكريمي؛ على الكحلي كانت هتبقى غير مقروءة.
        // ٢٧ ديسمبر ٢٠٢٦ — **الصلاة الجاية ذهبي على الكحلي، مش كحلي.** العمود ده كان
        // `NAVY` لأنه كان بيتحط على شيب ذهبي في التصميم القديم (الكارت الكريمي). على
        // الشريط الكحلي بقى كحلي على كحلي: جولة nav17 طلعت عمود «الظهر 11:57» موجود
        // في الشجرة وصفر حبر في اللقطة — العمود الوحيد الناقص، وهو الصلاة القادمة.
        // ٢٧ ديسمبر ٢٠٢٦ — **الخلية زي الموك أب بالترتيب:** أيقونة · الوقت · الاسم.
        // كانت الاسم فوق والوقت تحت، والموك أب المعتمد عكسها. والوقت هو اللي بيتقرا
        // في لمحة، فبيبقى فوق الاسم وبخط أكبر منه.
        // **والوقت الحالي (الصلاة الجاية) في خلية ذهبية كاملة** — نص كحلي على ذهب،
        // مش نص ذهبي على كحلي زي قبل كده (nav28).
        // ٢٧ ديسمبر ٢٠٢٦ — **الشريط بقى كارت كريمي (لوحة الـ٧٤):** الحبر كحلي جوّاه،
        // والخلية الحالية ذهب مصمت بحبر كحلي، والباقي كحلي على كريمي.
        val ink = 0xFF0D172C.toInt()
        if (isNext) {
            col.setBackgroundResource(R.drawable.bg_times_cell_now)
            col.setPadding(dp(2), dp(2), dp(2), dp(2))
        }
        // ٣١ ديسمبر ٢٠٢٦ — **الأيقونات كانت مقلوبة عن اللوحة المعتمدة** (مراجعة بصرية):
        // الفجر كان سحابة+هلال واللوحة شمس · المغرب كان سحابة+شمس واللوحة هلال.
        // المطلوب: الفجر شمس · الشروق شمس · الظهر/العصر شمس · المغرب هلال · العشاء هلال.
        val icon = when (name) {
            "الفجر" -> R.drawable.ic_pray_sun
            "المغرب" -> R.drawable.ic_pray_moon
            "العشاء" -> R.drawable.ic_pray_moon
            else -> R.drawable.ic_pray_sun
        }
        // الأيقونة في **دايرة كحلي بحد ذهبي** والعلامة ذهبية — مش علامة كحلية على كريمي.
        col.addView(ImageView(ctx).apply {
            setImageResource(icon)
            contentDescription = null
            setColorFilter(ScopedPalette.GOLD)
            setBackgroundResource(R.drawable.bg_icon_circle_navy)
            val pad = dp(3)
            setPadding(pad, pad, pad, pad)
            layoutParams = LinearLayout.LayoutParams(dp(17), dp(17))
        })
        col.addView(TextView(ctx).apply {
            // ٢٧ ديسمبر ٢٠٢٦ — **مُنسِّق واحد مع القرص.** `hhmm` بيطبع الوقت الخام،
            // و`PrayerEngine.fmt` بيزوّد تعديل الوالد لكل صلاة (offset). فالقرص كان بيقول
            // ٠٥:١٧ والشريط ٠٥:١٦ لنفس الصلاة. الرقم واحد لأي سطح بيعرض نفس الصلاة.
            text = if (at != null) PrayerEngine.fmt(prefs, name, at) else "—"
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(ink)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, dp(2), 0, 0)
        })
        col.addView(TextView(ctx).apply {
            text = name
            textSize = 10f
            gravity = Gravity.CENTER
            setTextColor(ink)
        })
        // ٢١ ديسمبر ٢٠٢٦ — الشفافية ٠٫٤٥ على الكحلي كانت بتوصل ١٫٤٥:١ (أسوأ رقم في
        // مسح التباين). اتشالت، والتمييز بلون صلب #A8B0C4 (٨٫٦٠:١).
        if (past && !isNext) {
            // ٢٧ ديسمبر ٢٠٢٦ — **الحبر الباهت بقى من سطح الكحلي، مش من الكارت الكريمي.**
            // ٢٧ ديسمبر ٢٠٢٦ — الخلية «الفاتت» على كريمي: #6E5F3A (٥٫٥:١ على #F8F1E0)،
            // وهو اللون اللي الورقة بتسمّيه للنص الثانوي على الكريمي.
            col.alpha = 1f
            for (i in 0 until col.childCount) {
                (col.getChildAt(i) as? TextView)?.setTextColor(0xFF6E5F3A.toInt())
            }
        }
        return col
    }

    /**
     * الأقسام اللي كانت على الرئيسية القديمة (HomeFragment.draw) واختفت لما الرئيسية بقت MoslayHomeFragment:
     * بطاقة «صلوات اليوم» (٢/٥ + علامة لكل صلاة + صوت)، «آية اليوم» بمصدرها، «حديث اليوم» بمصدره،
     * «إنجاز اليوم» (صلوات + مهام + سبحة)، سطر وضع كبار السن، ووضع كبار السن نفسه.
     * مش تصميم جديد: نفس الدوال ونفس المصادر، عشان اللي كان موجود يفضل موجود.
     */
    private fun restoreLegacySections(root: View, grid: LinearLayout, prefs: Prefs, today: LocalDate, errorMode: Boolean = false) {
        val ctx = requireContext()
        val col = grid.parent as? LinearLayout ?: return
        val elderly = try { com.daftari.app.tools.T.sp(ctx).getBoolean("elderly", false) } catch (e: Throwable) { false }
        if (elderly) {
            grid.visibility = View.GONE
            addElderly(col)
            return
        }
        // حالة الخطأ (٤): كارت المواقيت وإنجاز اليوم بيقعوا، والشبكة وآية/حديث اليوم بيفضلوا
        if (errorMode) {
            try { addDailyAyahAndHadith(col, prefs, today.dayOfYear) } catch (e: Throwable) { CrashGuard.log(e) }
            return
        }
        // ١٥ ديسمبر ٢٠٢٦ — عيب مُقاس: من غير مدينة محددة كانت المواقيت بتتحسب على افتراضيات
        // القاهرة (Prefs.kt:96/99) وتُعرض بساعة الجهاز، فالفجر يطلع ٢٢:١١ على جهاز في أتلانتا.
        // القاعدة: ما نعرضش مواقيت لمدينة ما اختارهاش المستخدم، ونقول الحالة ونسيب طريق للتحديد.
        val locationKnown = prefs.locationSet
        val order = listOf("الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء")
        // المواقيت بتتحسب دايمًا: بمدينة المستخدم لو موجودة، وبالافتراضي غير كده —
        // والكارت بيقول أي حالة هو فيها. إخفاؤها كان بيخلي الشاشة تناقض المنبّهات.
        val tms: Map<String, Date> = try { PrayerEngine.timesFor(prefs, today) } catch (e: Throwable) { CrashGuard.log(e); emptyMap() }

        // ١) بطاقة صلوات اليوم
        var holder: PrayerCard.Holder? = null
        try {
            if (!locationKnown) {
                // ٣١ ديسمبر ٢٠٢٦ — **الشريط الأزرق اتشال** (مراجعة الوالد على الفيديو: «شريط
                // أزرق فاتح مكتوب عليه مواقيت افتراضية، ده مش من الأربعة ألوان»). كان كارت
                // كامل بخلفية زرقاء بيقعد في آخر الصفحة ويبان كعنصر غريب. بقى **سطر نص عادي**
                // على كحلي الصفحة بنفس اللون الذهبي الخافت، وبيعمل نفس الحاجة (يفتح تحديد المدينة).
                val warn = TextView(ctx).apply {
                    text = "مواقيت افتراضية — مش موقعك · حدد مدينتك"
                    textSize = 12.5f
                    setTextColor(com.daftari.app.ui.design.DesignTokens.GOLD_ON_DARK)
                    gravity = android.view.Gravity.CENTER
                    setPadding(dp(6), dp(10), dp(6), dp(10))
                    isClickable = true
                    setOnClickListener {
                        try { (activity as? MainActivity)?.openUnit(com.daftari.app.prayer.LocationScreen()) } catch (e: Throwable) { CrashGuard.log(e) }
                    }
                }
                col.addView(warn, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
            } else {
                val rows = order.mapNotNull { k -> tms[k]?.let { d ->
                    PrayerCard.Row(k, PrayerEngine.fmt(prefs, k, d), false, if (k == "الشروق") "sunrise" else "prayer") } } +
                    nightRows(tms, prefs)
                // قرار المستخدم ١٥ ديسمبر ٢٠٢٦: اسم المدينة تحت المواقيت — لو الكارت بيقول «القاهرة»
                // مفيش لبس مهما كانت ساعة الجهاز. الاسم من البيانات، مش مكتوب في الشاشة.
                holder = PrayerCard.build(ctx, "صلّ في الوقت مع تذكيرات دقيقة", "مواقيت اليوم · " + prefs.cityName, rows, 0, 5) { name -> logPrayer(name) }
                prayerCard = holder
                col.addView(holder.view, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
            }
        } catch (e: Throwable) { CrashGuard.log(e) }

        // ٢) الآية في فاصل تحت المواقيت مباشرةً (مكانها في المرجع)، وحديث اليوم في الكارت
        try {
            val host = root.findViewById<LinearLayout>(R.id.mh_after_card)
            if (host != null) {
                if (host.childCount == 0) {
                    addAyahStrip(host, prefs, today.dayOfYear)
                    // ٢٧ ديسمبر ٢٠٢٦ — **مفيش فشل صامت.** كان `addAdhkarCard` جوّه try واحد
                    // مع الآية، ولو وقع كان بيسجّل في `CrashGuard` بس: الكارت يختفي من الشاشة
                    // ومحدش يعرف. دلوقتي لو وقع، بيتكتب في اللوج بوسم `MH_ADHKAR` (اللي
                    // بيتسحب في جولة اللقطات) **وبيتحط سطر ظاهر** مكان الكارت.
                    try {
                        addAdhkarCard(host)
                    } catch (e: Throwable) {
                        CrashGuard.log(e)
                        android.util.Log.e("MH_ADHKAR", "addAdhkarCard failed: " + e, e)
                        host.addView(TextView(ctx).apply {
                            text = "تعذّر عرض كارت الأذكار"
                            textSize = 12f
                            gravity = android.view.Gravity.CENTER
                            setTextColor(0xFFA8B0C4.toInt())
                            setPadding(0, dp(8), 0, dp(8))
                        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
                    }
                }
            } else addDailyAyahAndHadith(col, prefs, today.dayOfYear)
        } catch (e: Throwable) { CrashGuard.log(e) }
        try { addDailyAyahAndHadith(col, prefs, today.dayOfYear) } catch (e: Throwable) { CrashGuard.log(e) }

        // ٣) إنجاز اليوم
        val pr = Ui.card(ctx)
        pr.addView(Ui.heading(ctx, "إنجاز اليوم"))
        // قاعدة التصميم: لو الرقم مش متاح لحظة الرسم، اعرض الحالة مش صفر كأنه الحقيقة
        val prayersTv = Ui.body(ctx, ctx.getString(R.string.mh_prayers_pending), 14f); pr.addView(prayersTv)
        val bar = ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal).apply { max = 5; progress = 0 }
        pr.addView(bar, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
        val todos = try { TodoStore.all(ctx) } catch (e: Throwable) { CrashGuard.log(e); mutableListOf() }
        val doneT = todos.count { it.done }
        // «فاضل» أنفع من «عملت» — الرقم اللي بيفيد القرار هو الباقي مش المنجَز
        val tasksLine = if (todos.isEmpty()) "المهام: لا مهام مضافة"
            else "فاضل " + U.digits((todos.size - doneT).toLong().toString()) + " مهام"
        pr.addView(Ui.muted(ctx, tasksLine + "   •   السبحة: " + U.digits(prefs.sabhaCount.toLong().toString())))
        col.addView(pr, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                // Room بترمي IllegalStateException لو اتقرت من الخيط الرئيسي (مفيش allowMainThreadQueries)،
                // وlifecycleScope.launch بيشتغل على Main — فالقراءة تروح IO.
                val states = withContext(Dispatchers.IO) { AppDb.get(ctx).dao().prayerStates(today.toString()) }
                val done = states.count { it.done }
                if (!isAdded) return@launch
                prayersTv.text = "الصلوات المسجّلة: " + U.digits(done.toLong().toString()) +
                    " من " + U.digits("${com.daftari.app.prayer.PrayerEngine.FIVE.size}")
                bar.progress = done
                val doneKeys = states.filter { it.done }.map { it.prayer }
                // بلا مدينة محددة مفيش صفوف مواقيت تتحدّث — الكارت بيفضل على حالة «حدد مدينتك»
                if (locationKnown) {
                    val rows = order.mapNotNull { k -> tms[k]?.let { d ->
                        PrayerCard.Row(k, PrayerEngine.fmt(prefs, k, d), doneKeys.contains(k), if (k == "الشروق") "sunrise" else "prayer") } } +
                        nightRows(tms, prefs)
                    holder?.update(rows, doneKeys.size)
                }
            } catch (e: Throwable) {
                CrashGuard.log(e)
                if (isAdded) prayersTv.text = "الصلوات: سجّلها من شاشة الصلاة"
            }
        }
    }

    /**
     * ٢٦ ديسمبر ٢٠٢٦ — **الآية في فاصل مزخرف تحت المواقيت** (المرجع: شريط آية بين
     * فاصلين، مش كارت). المصدر نفسه اللي كان في كارت «آية اليوم»: `QuranDb`، ونفس
     * اختيار اليوم (`dayOfYear`) — مفيش آية مكتوبة في الكود.
     */
    private fun addAyahStrip(host: LinearLayout, prefs: Prefs, dayOfYear: Int) {
        val ctx = requireContext()
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_card_cream_depth)
            // ٢٧ ديسمبر ٢٠٢٦ — الهوامش نزلت من ١١dp لـ٦dp: الشريط كان آخر حاجة في أول
            // شاشة، وحدوده السفلية = حدّ الـScrollView بالظبط، فسطر «سورة طه · الآية ٥٢»
            // كان بيتقص برّه الـviewport (مش في الشجرة أصلًا في رن 52059958757).
            setPadding(dp(14), dp(5), dp(14), dp(5))
        }
        // حارس اللوحة: الأربعة وبس. الكريمي بشفافية = نفس اللون، مش لون تاني.
        val gold = com.daftari.app.ui.design.Tokens.GOLD
        val muted = 0xFF6E5F3A.toInt()   // نص ثانوي على كريمي (الورقة: #6E5F3A أو أغمق)
        // الفاصل المزخرف: خط ذهبي — معيّن — خط ذهبي
        fun hairline() = View(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(1), 1f).apply {
                gravity = android.view.Gravity.CENTER_VERTICAL
            }
            setBackgroundColor(gold)
            alpha = 0.55f
        }
        box.addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            addView(hairline())
            addView(TextView(ctx).apply {
                text = "\u2756"
                textSize = 9f
                // gold-ok: المعيّن «❖» زخرفة على شريط كحلي في تصميم الرئيسية المعتمد — مش نص مقروء
                setTextColor(gold)
                setPadding(dp(8), 0, dp(8), 0)
            })
            addView(hairline())
        })
        try {
            val sura = (dayOfYear % 114) + 1
            val ayahs = QuranDb.ayahs(ctx, sura)
            val pick = ayahs[(dayOfYear / 7) % ayahs.size]
            box.addView(TextView(ctx).apply {
                text = "\uFD3F" + pick.second + "\uFD3E"
                textSize = 19f
                gravity = android.view.Gravity.CENTER
                // ١٫٧٥ كان بياخد ١٠٥px لسطر واحد؛ ١٫٥ بيدي مساحة لسطر المصدر تحته.
                setLineSpacing(0f, 1.5f)
                setTextColor(0xFF0D172C.toInt())
                setPadding(0, dp(4), 0, dp(2))
                try { typeface = ctx.resources.getFont(R.font.kfgqpc_hafs) } catch (e: Throwable) {}
            })
            box.addView(TextView(ctx).apply {
                text = "سورة " + QuranDb.SURA_NAMES[sura - 1] + " · الآية " + U.digits(pick.first.toString())
                textSize = 11f
                gravity = android.view.Gravity.CENTER
                setTextColor(muted)
            })
        } catch (e: Throwable) {
            // غياب القياس ≠ صفر: بنقول الحالة بدل ما الشريط يطلع فاضي
            CrashGuard.log(e)
            box.addView(TextView(ctx).apply {
                text = "تعذّر عرض آية اليوم."
                textSize = 12f
                gravity = android.view.Gravity.CENTER
                setTextColor(muted)
            })
        }
        host.addView(box, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(6); marginStart = dp(9); marginEnd = dp(9)
        })
    }

    /**
     * ٢٦ ديسمبر ٢٠٢٦ — **كارت «أذكار النهاردة»** تحت الآية، بشريط تقدّم.
     *
     * الرقم من `AdhkarWard.today()` — نفس الدالة اللي شاشة الأذكار بتقرا منها، فمستحيل
     * يعرضوا رقمين مختلفين لنفس اليوم. لو الحزمة مش مقروءة، الكارت بيقول الحالة
     * («تعذّر قراءة…») بدل ما يرسم «٠ من ٤٥» كأنه إنجاز حقيقي.
     */
    private fun addAdhkarCard(host: LinearLayout) {
        val ctx = requireContext()
        val gold = com.daftari.app.ui.design.Tokens.GOLD
        val cream = 0xFF0D172C.toInt()      // نص الكارت الكريمي = كحلي
        val muted = 0xFF6E5F3A.toInt()      // ثانوي على كريمي
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_card_cream_depth)
            // ٢٧ ديسمبر ٢٠٢٦ — الهوامش نزلت ١١/١٢ → ٦/٦: آخر سطر «افتح الأذكار ›» كان عند
            // حدّ الـScrollView بالظبط (٢٠٣٩) في لقطة nav26 — مقصوص.
            setPadding(dp(14), dp(4), dp(14), dp(4))
        }
        val w = try {
            com.daftari.app.ui.adhkar.AdhkarWard.today(ctx)
        } catch (e: Throwable) {
            CrashGuard.log(e)
            com.daftari.app.ui.adhkar.AdhkarWard.Wird(0, 0, "تعذّر قراءة حزمة الأذكار")
        }
        // سطر العنوان + الرقم
        box.addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            addView(TextView(ctx).apply {
                text = "أذكار النهاردة"
                textSize = 15f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(cream)
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            })
            addView(TextView(ctx).apply {
                text = if (w.error != null) "—"
                       else U.digits(w.done.toString()) + " من " + U.digits(w.total.toString())
                textSize = 13f
                // ٢٧ ديسمبر ٢٠٢٦ — الكارت بقى كريمي، والذهب ممنوع كنص على الكريمي (٢٫٣:١).
                // العدّاد كحلي عريض زي باقي أرقام الكارت.
                setTextColor(if (w.error != null) muted else 0xFF0D172C.toInt())
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            })
        })
        if (w.error != null) {
            box.addView(TextView(ctx).apply {
                text = w.error
                textSize = 12f
                setTextColor(muted)
                setPadding(0, dp(4), 0, 0)
            })
        } else if (w.total > 0) {
            // شريط التقدّم: مسار باهت + ملى ذهبي بنسبة الإنجاز (مفيش رقم مخترع)
            val bar = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(-1, dp(6)).apply { topMargin = dp(9) }
            }
            val doneW = w.done.coerceIn(0, w.total)
            val restW = w.total - doneW
            if (doneW > 0) bar.addView(View(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(0, -1, doneW.toFloat())
                setBackgroundColor(gold)
            })
            if (restW > 0) bar.addView(View(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(0, -1, restW.toFloat())
                // المسار = نفس الذهبي بشفافية (حارس اللوحة: الشفافية على لون من الأربعة مسموحة)
                setBackgroundColor(gold)
                alpha = 0.22f
            })
            box.addView(bar)
        }
        // ٢٧ ديسمبر ٢٠٢٦ — **الكارت كله هو الزرار، مش سطر «افتح الأذكار ›» تحته.**
        // السطر ده كان بياخد ~٧٠px وآخره عند حدّ الـScrollView بالظبط (٢٠٣٩) فكان بيتقص
        // تحت التاب بار في nav26 وnav27. والموك أب المعتمد مفيهوش السطر ده أصلًا:
        // كارت فيه الاسم والعدّاد وشريط التقدّم وأيقونة باب — والكارت نفسه بيتفتح.
        box.isClickable = true
        box.setOnClickListener {
            try { open(com.daftari.app.library.Adhkar2Screen()) } catch (e: Throwable) { CrashGuard.log(e) }
        }
        host.addView(box, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(6); marginStart = dp(9); marginEnd = dp(9)
        })
    }

    /** آية اليوم وحديث اليوم بمصدرهم — نفس كود HomeFragment.draw، مفصول في دالة لوحده. */
    private fun addDailyAyahAndHadith(col: LinearLayout, prefs: Prefs, dayOfYear: Int) {
        val ctx = requireContext()
        val ac = Ui.card(ctx)
        // ٢٦ ديسمبر ٢٠٢٦ — الآية طلعت من الكارت ده لشريط مزخرف تحت المواقيت مباشرةً.
        // لو فضلت هنا كمان كانت هتظهر مرتين في نفس الشاشة في نفس اليوم.
        ac.addView(Ui.heading(ctx, "حديث اليوم"))
        try {
            val bk = HadithStore.book(ctx, "bukhari") ?: throw IllegalStateException("no bukhari")
            val pool = ArrayList<Pair<String, String>>()
            for (sec in bk.secs) {
                if (pool.size > 600) break
                try { pool.addAll(HadithStore.items(ctx, sec.file)) } catch (e: Throwable) { CrashGuard.log(e) }
            }
            val anomaly = Regex("(قَالَ|قَالَتْ|قَالُوا|قَالَت)\\s*،")
            val items = pool.filter { it.second.length in 40..220 }
                .filter { !anomaly.containsMatchIn(it.second) }
                .filter { it.second.count { c -> c == '"' } % 2 == 0 }
            if (items.isEmpty()) throw IllegalStateException("no short hadith")
            val h = items[dayOfYear % items.size]
            ac.addView(Ui.body(ctx, h.second, 14f))
            ac.addView(Ui.source(ctx, "صحيح البخاري، رقم " + U.digits(h.first.substringBefore('.'))))
        } catch (e: Throwable) { CrashGuard.log(e); ac.addView(Ui.muted(ctx, "تعذّر عرض حديث اليوم.")) }
        col.addView(ac, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
    }

    /** منتصف الليل والثلث الأخير من مغرب اليوم لفجر الغد — نفس حساب HomeFragment. */
    private fun nightRows(tms: Map<String, Date>, prefs: Prefs): List<PrayerCard.Row> {
        return try {
            val maghrib = tms["المغرب"]?.time ?: return emptyList()
            val today = com.daftari.app.ui.design.Seasons.today()
            val fajr = PrayerEngine.timesFor(prefs, today.plusDays(1))["الفجر"]?.time ?: return emptyList()
            if (fajr <= maghrib) return emptyList()
            val span = fajr - maghrib
            listOf(
                PrayerCard.Row("منتصف الليل", hhmm(Date(maghrib + span / 2), prefs), false, "extra"),
                PrayerCard.Row("الثلث الأخير", hhmm(Date(maghrib + span * 2 / 3), prefs), false, "extra")
            )
        } catch (e: Throwable) { CrashGuard.log(e); emptyList() }
    }

    /** وضع كبار السن: شاشة مبسّطة — الصلاة القادمة وأربعة أزرار كبيرة فقط (زي HomeFragment.drawElderly). */
    private fun addElderly(col: LinearLayout) {
        val ctx = requireContext()
        fun big(title: String, f: () -> Fragment): TextView = TextView(ctx).apply {
            text = title; textSize = 24f; setTypeface(typeface, android.graphics.Typeface.BOLD); gravity = Gravity.CENTER
            setTextColor(ContextCompat.getColor(ctx, R.color.ink))
            background = ctx.resources.getDrawable(R.drawable.bg_card, null)
            // الظل بيفصل، والإطار زينة: الفرق اللوني بين paper وcard2 = 1.03 فمش بيفصل
            elevation = dp(4).toFloat()
            setPadding(0, dp(26), 0, dp(26))
            isClickable = true
            setOnClickListener { open(f()) }
        }
        col.addView(big("المصحف") { MushafFragment.new(1) }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        col.addView(big("الأذكار") { Adhkar2Screen() }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        col.addView(big("القبلة") { com.daftari.app.tools.QiblaScreen() }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        col.addView(big("دفتر اليوم") { DayFragment() }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        col.addView(Ui.muted(ctx, "وضع كبار السن مفعّل: شاشة مبسّطة وخط كبير. يُدار من أدواتي ← إعدادات الأدوات."))
    }

    private fun timeColumn(name: String, icon: Int, at: Date?, prefs: Prefs, isNext: Boolean, key: String): View {
        val ctx = requireContext()
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setPadding(0, dp(1), 0, dp(1))
        }
        if (isNext) col.setBackgroundResource(R.drawable.bg_time_pill)
        col.addView(TextView(ctx).apply {
            text = name
            textSize = 10.5f
            gravity = Gravity.CENTER
            setTypeface(typeface, if (isNext) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
            // ٢٦ ديسمبر ٢٠٢٦ — الشريط بقى كحلي: النص كريمي، وخانة الصلاة الجاية ذهبي بنص كحلي.
            setTextColor(if (isNext) ScopedPalette.NAVY else ScopedPalette.CREAM)
        })
        col.addView(ImageView(ctx).apply {
            setImageResource(icon)
            contentDescription = null
            layoutParams = LinearLayout.LayoutParams(dp(17), dp(17)).apply { topMargin = dp(1); bottomMargin = dp(1) }
            // الأيقونة بتاخد نفس حبر النص، وإلا بتفضل غامقة على كحلي = مش باينة
            setColorFilter(if (isNext) ScopedPalette.NAVY else ScopedPalette.CREAM)
        })
        col.addView(TextView(ctx).apply {
            text = at?.let { hhmm(it, prefs) } ?: "--:--"
            textSize = 12.5f
            gravity = Gravity.CENTER
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(if (isNext) ScopedPalette.NAVY else ScopedPalette.CREAM)
        })
        col.tag = key
        return col
    }

    /**
     * ٢٦ ديسمبر ٢٠٢٦ — **دايرة الأبواب فوق كل حاجة في الرئيسية.**
     * المكوّن بياخد مربع بعرض الشاشة، والقرص (كارت الصلاة) بيتحط فوقه في النص —
     * القرص **ثابت**، الدواير هي اللي بتلف. الأسماء كلها من `placement.json`.
     */
    /**
     * ٢٧ ديسمبر ٢٠٢٦ — **آخر سطر في الرئيسية لازم يقدر يطلع فوق التاب بار.**
     * `mh_scroll` بيمتد لحدّ الشريط بالظبط (القياس في رن 52059958757: `mh_scroll` و
     * `mh_tabbar` عند ٢٠٤٣ بالظبط)، والـviewport بيقص اللي بعده. الهوم مش عارف ارتفاع
     * الشريط، فبيقراه من الـActivity بعد أول layout ويحطه padding سفلي — الـScrollView
     * `clipToPadding=false`، فالمحتوى بيسكرول تحت الشريط بدل ما يتقص عنده.
     */
    /**
     * ٢٧ ديسمبر ٢٠٢٦ — **الجامع: صورة من الموك أب المعتمد، مش رسم بالكود.**
     * الرسم بالكود (bg_mosque_skyline) طلّع بلوكات: قبة + مستطيلين + قاعدة، مفيش قمم ولا أقواس.
     * الصورة `home_courtyard` مقصوصة من `home-v5.png` (اللي المستخدم اعتمده) — قناة الشفافية
     * من سطوع البكسل بعد استبعاد الذهبي (التاب/الحلقة)، واللون `#1F2532` (فرق ٥٣ عن الخلفية،
     * نفس فرق الموك أب). الموضع والنسبة **من الموك أب**: أعلى ٣٫٥٪ من الشاشة، وارتفاع ٣٦٫٥٪.
     */
    private fun installMosqueBackdrop(root: View) {
        try {
            val parent = root as? android.view.ViewGroup ?: return
            if (parent.findViewWithTag<View>("mosque-backdrop") != null) return
            val iv = android.widget.ImageView(requireContext()).apply {
                tag = "mosque-backdrop"
                setImageResource(R.drawable.home_courtyard)
                contentDescription = null
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                scaleType = android.widget.ImageView.ScaleType.FIT_XY
                layoutParams = android.widget.FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0
                ).apply { gravity = android.view.Gravity.TOP }
            }
            parent.addView(iv, 0)   // أول طفل = أعمق طبقة
            parent.post {
                val h = parent.height
                if (h > 0) {
                    (iv.layoutParams as android.widget.FrameLayout.LayoutParams).apply {
                        height = (h * 0.365f).toInt()
                        topMargin = (h * 0.035f).toInt()
                    }
                    iv.requestLayout()
                }
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    /**
     * ٣٠ ديسمبر ٢٠٢٦ — **هامش سفلي بقيمة شريط النظام، مش رقم ثابت.**
     *
     * الشكوى: آخر كارت («طول النهار · منتصف الليل · الثلث الأخير») كان مقطوع تحت
     * شريط تنقّل أندرويد. السبب إن الدالة دي كانت بتاخد **ارتفاع التاب بار**، والتاب
     * بار مخفي (GONE) بارتفاع ٠، فمفيش هامش خالص. وأي رقم ثابت كان هيبقى غلط على جهاز
     * بشريط تنقّل تاني أو بوضع gesture.
     *
     * الحل: `WindowInsets` — بنقرا inset شريط النظام السفلي الفعلي على الجهاز ونحطه
     * هامش للعمود كله، + ١٠dp هوا. بيتحدّث لوحده لما الـinsets تتغيّر (تدوير · إيمرسف).
     * ولو التاب بار رجع ظاهر في يوم، بناخد الأكبر من الاتنين.
     */
    private fun padScrollForTabBar(root: View) {
        try {
            val scroll = root.findViewById<View>(R.id.mh_scroll) ?: return
            val base = scroll.paddingBottom
            androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(scroll) { v, insets ->
                val sys = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars()).bottom
                val barH = activity?.findViewById<View>(R.id.mh_tabbar)
                    ?.takeIf { it.visibility == View.VISIBLE }?.height ?: 0
                v.setPadding(v.paddingLeft, v.paddingTop, v.paddingRight,
                    maxOf(sys, barH) + dp(10))
                insets
            }
            androidx.core.view.ViewCompat.requestApplyInsets(scroll)
            // لو الـinsets ما وصلتش (بيئة اختبار)، نسيب هامش احتياطي معقول بدل صفر.
            scroll.post { if (scroll.paddingBottom <= base) scroll.setPadding(
                scroll.paddingLeft, scroll.paddingTop, scroll.paddingRight, dp(34)) }
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    private fun installDoorDial(root: View) {
        val ctx = context ?: return
        val body = root.findViewById<LinearLayout>(R.id.mh_body) ?: return
        body.clipChildren = false
        body.clipToPadding = false
        if (root.findViewWithTag<View>("door-dial") != null) return
        val box = android.widget.FrameLayout(ctx).apply {
            tag = "door-dial"
            // ٣٠ ديسمبر ٢٠٢٦ — عشان بيل الباب المختار يرسم فوق قمة القوس (خارج حدود
            // الـView) من غير ما يتقص.
            clipChildren = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(6) }
        }
        // ٢٧ ديسمبر ٢٠٢٦ — **الجامع خلفية للدايرة في النص العلوي** (المرجع home-v5: منارات
        // وقباب حوالين القرص). كان ImageView آخر طفل في الـFrameLayout بتاع الشاشة، فكان
        // بيرسم فوق المحتوى كله (الآية و٥ أعمدة مواقيت: نص في الشجرة وصفر حبر في اللقطة).
        // ولما اتنقل لأول طفل، راح تحت خالص ورا الكارت — مكانه غلط. هنا بقى جوه صندوق
        // الدايرة، أول طفل، يعني أعمق طبقة تحت الدايرة بالظبط.
        // ٢٧ ديسمبر ٢٠٢٦ — الجامع بقى **صورة مقصوصة من الموك أب المعتمد** (home_courtyard)
        // وبيتحط خلفية للشاشة كلها في `installMosqueBackdrop`، مش جوه صندوق الدايرة.
        val dial = DoorDialView(ctx).apply {
            loadDoors()
            layoutParams = android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
            // المربع = عرض الشاشة ناقص هوامش، عشان الأسماء ما تتقطعش على ٧٢٠.
            post {
                val side = width.toFloat().coerceAtLeast(dp(240).toFloat())
                // ٢٦ ديسمبر ٢٠٢٦ — الارتفاع ٠٫٨٤ من العرض مش مساوي له: الدايرة قطرها ٠٫٧٣
                // من العرض، والباقي كان فراغ. القصّ ده بيوصّل الآية وكارت الأذكار لأول شاشة.
                layoutParams = (layoutParams as android.widget.FrameLayout.LayoutParams).apply {
                    // ٠٫٩٠ مش ٠٫٨٤: المحراب المدبّب بيرتفع ٣٠dp فوق الدايرة، ولو الارتفاع
                    // ٠٫٨٤ الرأس بيتقص على حد الـView. نزل من ٠٫٩٢ لـ٠٫٩٠ في ٢٧ ديسمبر
                    // عشان سطر مصدر الآية يبان كامل فوق التاب بار (كان ١٠px من ٢٩px).
                    // ٢٧ ديسمبر ٢٠٢٦ — **الصندوق طال من ٠٫٩٠ لـ١٫٠٢** عشان المحراب: قمة
                    // الـView هي أعلى نقطة ممكن القوس يوصلها، والحلقة نزلت لـ٠٫٧٣٥. الصندوق
                    // الأطول بينزّل مركز الحلقة (ومنها القوس كله) لتحت، فنسبة (قمة الحلقة −
                    // قمة المحراب)/العرض تطلع من ٠٫٠٩٦ لـ~٠٫١٥٧ — والموك أب ٠٫١٩٥.
                    // **١٫٠٢ مش ١٫٠٦ عن قصد:** ١٫٠٦ بتطلّع ٠٫١٧٦ بس بتدفع كارت الأذكار تحت
                    // الطيّة تاني (المحتوى كان بيخلص عند ١٩٥٨ والسقف ٢٠٣٩). ١٫٠٢ + شيل
                    // «شريط اليوم» (١١٠px) بيسيب ٦١px فراغ.
                    // ٢٧ ديسمبر ٢٠٢٦ — **٠٫٨٧ بعد ما الهيدر بقى ١٠٤dp والتاب بار ٨٠dp**
                    // (قرار الوالد): الشاشة كانت محتاجة ١٦٢px، والصندوق هو المصدر الوحيد
                    // اللي مش بيلمس نص. **المحراب بيتصغّر معاه تلقائيًا** لأنه معرّف نسبةً
                    // من `cy` مش من حدّ الـView: `apexY = cy − 0.4618×العرض`، فالمسافة
                    // بين قمة الحلقة وقمة القوس = ٠٫٤٦١٨W − dialR وبتفضل ثابتة مهما
                    // تغيّر ارتفاع الصندوق. اللي كسر النسبة قبل كده كان تثبيت القمة على
                    // حدّ الـView، وده اتشال خلاص.
                    // ٣٠ ديسمبر ٢٠٢٦ — **٠٫٩٦ مش ٠٫٨٧.** المحراب بيترسم بـ
                    // `apexY = cy − 0.4618×العرض`، وcy = الارتفاع/٢، فلو الارتفاع أقل من
                    // ٠٫٩٢٤×العرض القمة بتبقى فوق حدّ الـView وبتتقص — واللقطة ورّت
                    // خطين مايلين بدل قوس محراب. ٠٫٩٦ بيسيب ٢٪ هامش للنجمة فوق القمة.
                    // ٣٠ ديسمبر ٢٠٢٦ — ١٫٠٣ مش ٠٫٩٦: القوس بقى بيتقاس بعرض الشاشة
                    // (٠٫٤٦١٨×W فوق المركز)، فالصندوق لازم يكون ٢×٠٫٤٦١٨×W ≈ ٠٫٩٢٤×W
                    // على الأقل وW ≈ side/٠٫٩ فالنسبة ١٫٠٣. أقل من كده = قمة مقصوصة.
                    // ٣٠ ديسمبر ٢٠٢٦ — **٠٫٩٣ مش ١٫٠٣.** ١٫٠٣ خلّى الصفحة أطول من الشاشة،
                    // فآخر كارت («طول النهار · منتصف الليل · الثلث الأخير») اتقص عند
                    // شريط التنقّل (الشجرة: bottom=2208 = حدّ المحتوى بالظبط). الحد
                    // الأدنى لقمة القوس ٠٫٩٢٤×العرض، فـ٠٫٩٣ بيسيب ٦px ويوفّر ١٠٨px.
                    height = (side * 0.93f).toInt()
                }
                requestLayout()
            }
            onPick = { n ->
                try {
                    if (n.target.startsWith("lib:")) {
                        T.push(this@MoslayHomeFragment,
                            com.daftari.app.library.BooksListScreen.make(n.target.removePrefix("lib:")))
                    } else if (n.target.isNotBlank()) {
                        val f = com.daftari.app.ui.doors.Routes.open(n.target)
                        if (f != null) T.push(this@MoslayHomeFragment, f)
                        else T.toast(ctx, "هذه الشاشة غير متاحة الآن")
                    } else {
                        T.push(this@MoslayHomeFragment, com.daftari.app.ui.doors.DoorFragment.of(n.id))
                    }
                } catch (e: Throwable) { CrashGuard.log(e) }
            }
        }
        box.addView(dial)
        // ٢٦ ديسمبر ٢٠٢٦ — **مكان الدايرة: مكان القرص الفلكي بالظبط، مش فوق كل حاجة.**
        // كانت بتتحط في ٠، فكانت بتدفع شريط الأدوات (الترس و⋮) والعنوان والتاريخ تحت
        // الدايرة — فيبانوا في نص الشاشة. المرجع: العنوان والتاريخ فوق، وبعدهم الدايرة.
        val plateIdx = body.indexOfChild(root.findViewById<View>(R.id.mh_plate))
        body.addView(box, if (plateIdx >= 0) plateIdx else 0)
        // ٢٧ ديسمبر ٢٠٢٦ — **سطر التاريخ تحت الحلقة وفوق شريط المواقيت** (مكانه في الموك أب).
        // كان فوق الدايرة، والموك أب بيحطه تحتها. بننقله بعد الصندوق بدل ما نغيّر ترتيب الـXML
        // (الصندوق نفسه بيتحط في الكود).
        try {
            val dateV = root.findViewById<View>(R.id.mh_date)
            if (dateV != null && dateV.parent is android.view.ViewGroup) {
                (dateV.parent as android.view.ViewGroup).removeView(dateV)
                body.addView(dateV, body.indexOfChild(box) + 1)
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
        // القرص الفلكي بيتحفظ في الشجرة (الكود لسه بيغذّيه) لكن مخفي: الدايرة بقت هي الهيرو،
        // والاتنين مع بعض = دايرتين كبار فوق بعض.
        root.findViewById<View>(R.id.mh_plate)?.visibility = View.GONE
        doorDial = dial
    }

    private fun buildGrid(grid: LinearLayout, placeholders: Boolean = false) {
        tileLabels.clear()
        if (placeholders) { buildGridPlaceholders(grid); return }
        val items = listOf(
            Tile("المصحف", R.drawable.mh_glyph_quran, ScopedPalette.NAVY) { MushafFragment() },
            // تدقيق التباين: #3DBBCD كان 2.29 على الرمز الأبيض — #1F8B99 = 4.03
            Tile("الأذكار", R.drawable.mh_glyph_azkar, ScopedPalette.EMERALD) { Adhkar2Screen() },
            Tile("السبحة", R.drawable.mh_glyph_sebha, ScopedPalette.EMERALD) { SabhaFragment() },
            Tile("القبلة", R.drawable.mh_glyph_qibla, ScopedPalette.NAVY) { com.daftari.app.tools.QiblaScreen() },
            Tile("المهام", R.drawable.mh_glyph_tasks, ScopedPalette.NAVY) { TasksFragment() },
            Tile("الحفظ", R.drawable.mh_glyph_hifz, ScopedPalette.EMERALD) { com.daftari.app.hifz.PracticeScreen.open(0) },
            Tile("خطة الختمة", R.drawable.mh_glyph_khatma, ScopedPalette.NAVY) { com.daftari.app.hifz.PracticeScreen.open(2) },
            Tile("الزكاة", R.drawable.mh_glyph_zakat, ScopedPalette.NAVY) { ZakatFragment() },
            // تدقيق التباين: #45A5E4 كان 2.71 — #1F7BB4 = 4.61
            Tile("المكتبة", R.drawable.mh_glyph_library, ScopedPalette.NAVY) { LibraryFragment() },
            // كان mh_glyph_tasks زي شريحة «المهام» فالاتنين بيطلعوا بنفس العلامة — رمز ورقة يوم
            Tile("دفتر اليوم", R.drawable.mh_glyph_day, ScopedPalette.EMERALD) { DayFragment() },
            Tile("الأبواب", R.drawable.mh_glyph_more, ScopedPalette.NAVY) { DoorsGridFragment() }
        )
        grid.removeAllViews()
        var i = 0
        while (i < items.size) {
            val row = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                setPadding(0, dp(1), 0, 0)
            }
            var c = 0
            while (c < 5 && i < items.size) {
                row.addView(tileView(items[i]))
                i++; c++
            }
            while (c < 5) {
                row.addView(View(requireContext()).apply {
                    layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
                })
                c++
            }
            grid.addView(row)
            try {
                row.alpha = 0f
                row.translationY = dp(12).toFloat()
                row.animate().alpha(1f).translationY(0f)
                    .setStartDelay((grid.childCount * 60L)).setDuration(260L).start()
            } catch (e: Throwable) { CrashGuard.log(e) }
        }
        wordCard()?.let { grid.addView(it) }
    }

    /** كارت محتوى حقيقي تحت الشبكة: ٣ آيات من ورد الختمة (نص قرآني حقيقي من مصحفنا، مش مولّد). */
    private fun wordCard(): View? {
        val ctx = requireContext()
        return try {
            val p = Prefs(ctx)
            val sura = p.khatmaSura.coerceIn(1, 114)
            val ayah = p.khatmaAyah.coerceAtLeast(1)
            val all = com.daftari.app.quran.QuranDb.ayahs(ctx, sura)
            val from = all.indexOfFirst { it.first == ayah }.coerceAtLeast(0)
            val slice = all.drop(from).take(3)
            if (slice.isEmpty()) return null
            val firstNo = slice.first().first
            val lastNo = slice.last().first
            val name = com.daftari.app.quran.QuranDb.SURA_NAMES[sura - 1]
            LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundResource(R.drawable.bg_word_card)
                elevation = dp(12).toFloat()
                if (android.os.Build.VERSION.SDK_INT >= 28) {
                    outlineSpotShadowColor = ScopedPalette.NAVY
                    outlineAmbientShadowColor = ScopedPalette.NAVY
                }
                setPadding(dp(12), dp(3), dp(12), dp(3))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(4); bottomMargin = dp(3) }
                isClickable = true
                setOnClickListener { open(com.daftari.app.hifz.PracticeScreen.open(2)) }
                // العنوان: زخرفة + اسم الكارت، وعلى الشمال اسم السورة
                addView(android.widget.LinearLayout(ctx).apply {
                    orientation = android.widget.LinearLayout.HORIZONTAL
                    gravity = android.view.Gravity.CENTER_VERTICAL
                    addView(ImageView(ctx).apply {
                        setImageResource(R.drawable.vec_ornament)
                        contentDescription = null
                        layoutParams = android.widget.LinearLayout.LayoutParams(dp(11), dp(11)).apply { marginEnd = dp(6) }
                    })
                    addView(TextView(ctx).apply {
                        text = "آية ورد الختمة"
                        textSize = 12f
                        setTypeface(typeface, android.graphics.Typeface.BOLD)
                        setTextColor(ScopedPalette.EMERALD)
                    })
                    addView(View(ctx).apply {
                        layoutParams = android.widget.LinearLayout.LayoutParams(0, 1, 1f)
                    })
                    addView(TextView(ctx).apply {
                        text = "سورة $name"
                        textSize = 11f
                        setTextColor(ScopedPalette.NAVY)
                    })
                })
                // النص: كل آية في سطر لوحدها ورقمها في علامة آية — النص زي ما هو من غير أي تغيير
                slice.forEachIndexed { idx, a ->
                    addView(TextView(ctx).apply {
                        // ٢٢ ديسمبر ٢٠٢٦ (٦:٤٧م) — قرار صاحب التطبيق: رقم الآية جوّه علامة
                        // الآية عربي-هندي زي المصحف. الثابت `true` مقصود — شكل العلامة مش
                        // إعداد أرقام الشاشة.
                        text = a.second + "  \uFD3F" + com.daftari.app.U.ayahNum(a.first) + "\uFD3E"
                        textSize = 14f
                        gravity = android.view.Gravity.RIGHT or android.view.Gravity.CENTER_VERTICAL
                        setLineSpacing(dp(2).toFloat(), 1f)
                        setPadding(0, if (idx == 0) dp(3) else dp(2), 0, 0)
                        setTextColor(ScopedPalette.NAVY)
                    })
                }
                // التذييل: أرقام الآيات (أرقام غربية) + دعوة للمتابعة
                addView(android.widget.LinearLayout(ctx).apply {
                    orientation = android.widget.LinearLayout.HORIZONTAL
                    gravity = android.view.Gravity.CENTER_VERTICAL
                    addView(TextView(ctx).apply {
                        text = if (firstNo == lastNo) "الآية $firstNo" else "الآيات $firstNo-$lastNo"
                        textSize = 9.5f
                        setTextColor(ScopedPalette.EMERALD)
                    })
                    addView(View(ctx).apply {
                        layoutParams = android.widget.LinearLayout.LayoutParams(0, 1, 1f)
                    })
                    addView(TextView(ctx).apply {
                        text = "تابع الورد ‹"
                        textSize = 10f
                        setTypeface(typeface, android.graphics.Typeface.BOLD)
                        setTextColor(ScopedPalette.EMERALD)
                    })
                })
            }
        } catch (e: Throwable) { CrashGuard.log(e); null }
    }

    private fun tileView(t: Tile): View {
        val ctx = requireContext()
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setPadding(dp(2), dp(2), dp(2), dp(2))
            isClickable = true
            setOnClickListener { open(t.make()) }
        }
        // دايرة بلون المصلي بس فاتحة، والأيقونة بألوانها الأصلية — عشان التفاصيل متضيعش
        // دايرة مليانة بلون من لوحة المصلي + علامة بيضا أحادية، زي لغة المصلي
        val grad = android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
            intArrayOf(t.color, t.color)
        ).apply {
            shape = android.graphics.drawable.GradientDrawable.OVAL
            setStroke(dp(1), ScopedPalette.GOLD)
        }
        // لمعة زجاجية في أعلى الدايرة عشان الكورة تبان مصمتة مش مسطحة
        val gloss = android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.OVAL
            gradientType = android.graphics.drawable.GradientDrawable.RADIAL_GRADIENT
            gradientRadius = dp(26).toFloat()
            colors = intArrayOf(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
            setGradientCenter(0.34f, 0.28f)
        }
        val ring = android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.OVAL
            setColor(0x00000000)
            setStroke(dp(1), ScopedPalette.GOLD)
        }
        val circle = android.graphics.drawable.LayerDrawable(arrayOf(grad, gloss, ring))
        box.addView(ImageView(ctx).apply {
            setImageResource(t.icon)
            contentDescription = null
            background = circle
            setColorFilter(ScopedPalette.GOLD)
            setPadding(dp(6), dp(6), dp(6), dp(6))
            layoutParams = LinearLayout.LayoutParams(dp(29), dp(29))
            elevation = dp(7).toFloat()
            if (android.os.Build.VERSION.SDK_INT >= 28) {
                outlineSpotShadowColor = ScopedPalette.NAVY
                outlineAmbientShadowColor = ScopedPalette.NAVY
            }
        })
        box.addView(TextView(ctx).apply {
            text = t.title
            textSize = 10f
            gravity = Gravity.CENTER
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            maxLines = 1
            // لون الاسم من لوحة الوقت الحالية، مش أسود ثابت على خلفية متغيرة
            setTextColor(inkColor ?: ScopedPalette.CREAM)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(1) }
            tileLabels.add(this)
        })
        return box
    }

    // ════════════════ الحالة واللوحة والأذان ════════════════

    private var paletteSlot: HomePalette.Slot? = null
    private var dayTimes: Map<String, Date> = emptyMap()
    private var prayerCard: PrayerCard.Holder? = null

    /** الدايرة اللي في الرئيسية — بنحدّث قرصها في القلب مع كل نبضة. */
    private var doorDial: DoorDialView? = null
    private val tileLabels = ArrayList<TextView>()
    private var inkColor: Int? = null
    private var adhanPhase: HomeAdhan.Phase = HomeAdhan.Phase.NONE
    private var adhanPrayer: String? = null
    private var adhanAtMs: Long? = null
    private var stoppedAt: Long? = null
    /** وقت الصلاة اللي سمعنا لها أذان فعلاً — بيفرّق «بعد الأذان» عن «وقت الصلاة». */
    private var heardAt: Long? = null

    companion object {
        /**
         * حَقن ساعة للاختبار فقط: الرندر بيحتاج يوقف الزمن على «قبل الأذان» و«في الأذان»
         * و«بعد الأذان» من غير ما ينتظر ساعة حقيقية. الإنتاج عمره ما بيحطّ قيمة هنا.
         */
        @JvmStatic
        var nowOverride: (() -> Long)? = null
    }

    private fun nowMs(): Long = nowOverride?.invoke() ?: System.currentTimeMillis()

    /**
     * لوحة اللحظة الحالية، أو null لو الحساب فشل. بتتمرّر لـ`StateView` عشان عنوان الخطأ
     * يترسم بلون اللوحة الغامق — من غيرها `Tokens.ink` بيطلع غامق على غامق (تباين 1.00).
     */
    private fun statePalette(prefs: Prefs): HomePalette.Palette? = try {
        HomePalette.forMoment(nowMs(), com.daftari.app.prayer.PrayerEngine.timesFor(prefs, java.time.LocalDate.now()))
    } catch (e: Throwable) { null }

    /** حالة التحميل (٣): هيكل بعدد الصفوف الحقيقي + دواير رمادية بعدد الشبكة. */
    private fun showLoading(root: View, prefs: Prefs) {
        val ctx = context ?: return
        val host = root.findViewById<LinearLayout>(R.id.mh_state_host) ?: return
        host.visibility = View.VISIBLE
        host.removeAllViews()
        root.findViewById<View>(R.id.mh_card)?.visibility = View.GONE
        root.findViewById<View>(R.id.mh_strip)?.visibility = View.GONE
        com.daftari.app.ui.design.StateView.show(
            ctx, host, com.daftari.app.ui.design.StateView.Kind.LOADING,
            ctx.getString(R.string.mh_loading_times), rows = 2,
            palette = statePalette(prefs)
        )
        root.findViewById<LinearLayout>(R.id.mh_grid)?.let { buildGrid(it, placeholders = true) }
    }

    /** حالة الخطأ (٤): كارت «تعذّر فتح الرئيسية» مكان المواقيت، والشبكة بتفضل شغالة. */
    private fun showError(root: View, prefs: Prefs) {
        val ctx = context ?: return
        val host = root.findViewById<LinearLayout>(R.id.mh_state_host) ?: return
        host.visibility = View.VISIBLE
        host.removeAllViews()
        root.findViewById<View>(R.id.mh_card)?.visibility = View.GONE
        root.findViewById<View>(R.id.mh_strip)?.visibility = View.GONE
        com.daftari.app.ui.design.StateView.show(
            ctx, host, com.daftari.app.ui.design.StateView.Kind.ERROR,
            ctx.getString(R.string.mh_home_error_title),
            ctx.getString(R.string.mh_home_error_body),
            ctx.getString(R.string.state_error_retry) to { retry() },
            palette = statePalette(prefs)
        )
    }

    private fun hideStates(root: View) {
        root.findViewById<View>(R.id.mh_state_host)?.visibility = View.GONE
        root.findViewById<View>(R.id.mh_card)?.visibility = View.VISIBLE
        root.findViewById<View>(R.id.mh_strip)?.visibility = View.VISIBLE
    }

    private fun retry() {
        val root = view ?: return
        val ctx = context ?: return
        paletteSlot = null
        bind(root)
    }

    /** شريط الأوفلاين الرفيع (٥): المواقيت على الجهاز، فالشاشة شغالة بلا نت. */
    private fun showOfflineIfNeeded(root: View) {
        val ctx = context ?: return
        val bar = root.findViewById<View>(R.id.mh_offline_bar) ?: return
        val online = try {
            val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val n = cm?.activeNetwork
            val caps = if (n != null) cm.getNetworkCapabilities(n) else null
            caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        } catch (e: Throwable) { true }
        bar.visibility = if (online) View.GONE else View.VISIBLE
    }

    /**
     * اللوحة بتتبدّل بس لما الوقت يعدّي حد صلاة — التستة كل ثانية بتنده الدالة دي
     * وبترجع فورًا لو اللوحة هي هي. مفيش أي rebind للشاشة في العدّاد.
     */
    private fun applyPalette(root: View, prefs: Prefs, today: LocalDate) {
        val slot = HomePalette.slotFor(nowMs(), dayTimes)
        if (slot == paletteSlot) return
        paletteSlot = slot
        val p = HomePalette.of(slot)
        root.findViewById<View>(R.id.mh_root)?.background = HomePalette.background(p)
        inkColor = p.ink
        fun tv(id: Int, color: Int) { root.findViewById<TextView>(id)?.setTextColor(color) }
        // كل لون نص هنا من اللوحة: عنوان · ثانوي · أساسي — ومفيش أي رقم مكتوب بالإيد
        tv(R.id.mh_title, p.heading)
        tv(R.id.mh_sub, p.muted)
        tv(R.id.mh_date, p.ink)
        tv(R.id.mh_back_today, p.ink)
        tv(R.id.mh_offline_text, p.ink)
        for (id in intArrayOf(R.id.mh_sun, R.id.mh_prev_day, R.id.mh_next_day)) {
            root.findViewById<ImageView>(id)?.setColorFilter(p.iconTint)
        }
        // ٣١ ديسمبر ٢٠٢٦ — الشمس = مدخل الإعدادات (كانت بلا وظيفة).
        try {
            root.findViewById<View>(R.id.mh_sun)?.setOnClickListener {
                try { com.daftari.app.tools.T.push(this@MoslayHomeFragment, com.daftari.app.ui.misc.SettingsGridScreen()) }
                catch (e: Throwable) { CrashGuard.log(e) }
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
        root.findViewById<View>(R.id.mh_strip)?.background = HomePalette.stripBackground(p, dp(1))
        tv(R.id.mh_daylen, p.ink)
        tv(R.id.mh_midnight, p.ink)
        tv(R.id.mh_last_third, p.ink)
        tv(R.id.mh_daylen_label, p.muted)
        tv(R.id.mh_midnight_label, p.muted)
        tv(R.id.mh_third_label, p.muted)
        for (label in tileLabels) label.setTextColor(p.tileLabel)
    }

    /** مواقيت الصلوات الخمس بالفروق المحفوظة — نفس الأوقات اللي بتتعرض على الكارت. */
    private fun offsetTimes(prefs: Prefs): Map<String, Date> {
        val out = LinkedHashMap<String, Date>()
        for (k in PrayerEngine.FIVE) dayTimes[k]?.let { out[k] = PrayerEngine.dateWithOffset(prefs, k, it) }
        return out
    }

    private fun updateAdhan(root: View, prefs: Prefs, force: Boolean) {
        // الحالة بتتبع الصوت الشغال فعلًا (قرار ١٤ ديسمبر)، والساعة بتقول بس هي نافذة إقامة ولا لأ
        val playing = try { com.daftari.app.prayer.AdhanPlayService.isPlaying() } catch (e: Throwable) { false }
        val m = HomeAdhan.moment(nowMs(), offsetTimes(prefs), prefs.iqamaGapMin, playing, stoppedAt)
        applyAdhan(root, prefs, m, force)
    }

    /**
     * الحالات التلاتة (٦/٧/٨). إعادة الرسم بتحصل لما الحالة أو الصلاة تتغيّر بس؛
     * كل ثانية بيتغيّر النص (عدّاد الإقامة) وده أرخص بكتير من rebind.
     */
    private fun applyAdhan(root: View, prefs: Prefs, m: HomeAdhan.Moment, force: Boolean) {
        val ctx = context ?: return
        val card = root.findViewById<View>(R.id.mh_card) ?: return
        val host = root.findViewById<LinearLayout>(R.id.mh_adhan_host)
        val actions = root.findViewById<LinearLayout>(R.id.mh_adhan_actions)
        val iqama = root.findViewById<TextView>(R.id.mh_iqama)
        val before = root.findViewById<TextView>(R.id.mh_before_strip)
        val cap = root.findViewById<TextView>(R.id.mh_next_cap)
        val name = root.findViewById<TextView>(R.id.mh_next_name)
        val timesRow = root.findViewById<LinearLayout>(R.id.mh_times_row)
        val gold = ctx.getColor(R.color.gold)
        val changed = force || m.phase != adhanPhase || m.prayer != adhanPrayer
        if (changed) {
            adhanPhase = m.phase
            adhanPrayer = m.prayer
            adhanAtMs = m.at?.time
            // ٢٧ ديسمبر ٢٠٢٦ — **الكارت الكريمي اتشال من الرئيسية** (قرار الوالد: الموك أب
            // فيه شريط مواقيت كحلي رفيع، مش كارت كريمي بزرارين). فالخلفية بقت شفافة في
            // الـXML، ومفيش لون سطح بيتغيّر مع الحالة. `gd` فضلت كـno-op عشان نداءاتها
            // في الفروع التلاتة تفضل مقروءة، ومش بتحطّ خلفية على حاجة.
            val gd = { _: Int, _: Int, _: Int -> }
            when (m.phase) {
                HomeAdhan.Phase.NONE -> {
                    gd(R.drawable.bg_astro_card, 0, gold)
                    iqama?.setTextColor(HomePalette.iqamaOnCream)
                    setText(cap, ctx.getString(R.string.mh_next_cap))
                    cap?.setTextColor(ScopedPalette.EMERALD)
                    name?.setTextColor(ScopedPalette.NAVY)
                    host?.visibility = View.GONE
                    before?.visibility = View.GONE
                    // ٢٧ ديسمبر ٢٠٢٦ — **الشريط الكحلي ما بيتشالش في أي حالة.** كان هنا
                    // `setBackgroundResource(0)`: الكود بيشيل خلفية الشريط فيسيب أحباره
                    // الكريمي على الكارت الكريمي — ٩ نصوص في الشجرة وصفر حبر في اللقطة
                    // (nav16). اللون على سطح، والسطح ما يتغيّرش عشان «الحالة عادية».
                    timesRow?.setBackgroundResource(R.drawable.bg_card_cream_depth)
                    buildAdhanActions(actions, false, lastDuePrayer())
                }
                HomeAdhan.Phase.BEFORE -> {
                    gd(R.drawable.bg_astro_card, dp(2), gold)
                    setText(cap, ctx.getString(R.string.mh_next_cap))
                    cap?.setTextColor(ScopedPalette.EMERALD)
                    name?.setTextColor(ScopedPalette.NAVY)
                    host?.visibility = View.GONE
                    before?.visibility = View.VISIBLE
                    timesRow?.setBackgroundResource(R.drawable.bg_card_cream_depth)
                    buildAdhanActions(actions, false, lastDuePrayer())
                }
                HomeAdhan.Phase.ADHAN -> {
                    gd(R.drawable.bg_astro_card_adhan, dp(2), gold)
                    setText(cap, ctx.getString(R.string.mh_adhan_now))
                    cap?.setTextColor(ScopedPalette.CREAM)
                    name?.setTextColor(ScopedPalette.CREAM)
                    // عدّاد الإقامة على الكحلي: ذهبي فاتح (تباين عالي) — #6B5222 عليه 1.5:1
                    iqama?.setTextColor(HomePalette.iqamaOnAdhan)
                    heardAt = m.at?.time
                    host?.visibility = View.VISIBLE
                    before?.visibility = View.GONE
                    // ٢٧ ديسمبر ٢٠٢٦ — **الشريط كحلي في كل الحالات** (قرار الوالد: الموكاب
                    // المعتمد فيه الشريط كحلي، ومفيش «كريمي في كل اللوحات» بعد النهاردة).
                    // الكارت كحلي في الأذان والشريط كحلي بإطار ذهب، فحدّه بيفصله.
                    timesRow?.setBackgroundResource(R.drawable.bg_card_cream_depth)
                    buildAdhanActions(actions, true, adhanPrayer)
                }
                HomeAdhan.Phase.AFTER -> {
                    gd(R.drawable.bg_astro_card, dp(1), gold)
                    // «بعد الأذان» بتقول إن أذانًا حصل. لو مفيش صوت اشتغل (مفيش ملف أذان
                    // أو الصوت مقفول) الوصف الصادق هو «وقت [الصلاة]» — نفس العدّاد.
                    val heard = heardAt != null && heardAt == m.at?.time
                    setText(cap, if (heard) ctx.getString(R.string.mh_after_adhan)
                        else ctx.getString(R.string.mh_prayer_time_prefix) + (m.prayer ?: ""))
                    cap?.setTextColor(ScopedPalette.EMERALD)
                    name?.setTextColor(ScopedPalette.NAVY)
                    iqama?.setTextColor(HomePalette.iqamaOnCream)
                    host?.visibility = View.VISIBLE
                    before?.visibility = View.GONE
                    timesRow?.setBackgroundResource(R.drawable.bg_card_cream_depth)
                    buildAdhanActions(actions, false, adhanPrayer)
                }
            }
        }
        // ٢٧ ديسمبر ٢٠٢٦ — **الرقم كان بيترسم «بعدد د»:** `mh_iqama_prefix` بينتهي بمسافة،
        // وaapt بيقصّ المسافات الطرفية في `strings.xml`، فالرقم لزق في «بعد». والمسافة
        // بقت في الكود، والأرقام عربية (`U.digits`) زي باقي الشاشة.
        when (m.phase) {
            HomeAdhan.Phase.ADHAN -> setText(iqama,
                ctx.getString(R.string.mh_iqama_prefix) + " " +
                    U.digits(HomeAdhan.iqamaClock(m.iqamaLeftSec, false)))
            HomeAdhan.Phase.AFTER -> setText(iqama,
                ctx.getString(R.string.mh_iqama_prefix) + " " +
                    U.digits(HomeAdhan.iqamaMinutes(m.iqamaLeftSec, false)) +
                    " " + ctx.getString(R.string.mh_min_short))
            HomeAdhan.Phase.BEFORE -> {
                val at = m.at
                val p = m.prayer ?: ""
                if (at != null) setText(before, ctx.getString(R.string.mh_before_prefix) + p + " " + PrayerEngine.fmt(prefs, p, at))
            }
            else -> {}
        }
    }

    private fun setText(tv: TextView?, s: String) {
        if (tv != null && tv.text?.toString() != s) tv.text = s
    }

    /**
     * أزرار الحالة: في الأذان «أوقف الأذان» أساسي، وبعده «سجّل الصلاة» أساسي.
     * ١٥ ديسمبر ٢٠٢٦ (قرار المستخدم): «سجّل الصلاة» بيظهر في الحالات الأربعة، مش في الأذان وبعده بس.
     * [logTarget] هو الصلاة اللي هتتسجّل: بعد الأذان = اللي سمعها، وقبل/لا شيء = آخر صلاة دخل وقتها.
     */
    /**
     * ٢٧ ديسمبر ٢٠٢٦ — **أزرار الرئيسية اتشالت** (قرار الوالد): «سجّل الصلاة» و«إعدادات
     * الإقامة» اتنقلوا لشاشة الصلاة. الرئيسية للعرض في لمحة، مش للأزرار. الدالة بتفضى
     * الحاوية وتخفيها، والنداءات في الفروع التلاتة فضلت زي ما هي.
     */
    private fun buildAdhanActions(actions: LinearLayout?, adhan: Boolean, logTarget: String?) {
        if (actions == null) return
        actions.removeAllViews()
        actions.visibility = View.GONE
        if (false) {
            val ctx = requireContext()
        if (adhan) {
            actions.addView(adhanButton(ctx, ctx.getString(R.string.mh_stop_adhan), true, true) { stopAdhan() })
            actions.addView(adhanButton(ctx, ctx.getString(R.string.mh_log_prayer), false, true) { logPrayer(logTarget) })
        } else if (logTarget != null) {
            actions.addView(adhanButton(ctx, ctx.getString(R.string.mh_log_prayer), true, false) { logPrayer(logTarget) })
            actions.addView(adhanButton(ctx, ctx.getString(R.string.mh_iqama_settings), false, false) { open(com.daftari.app.prayer.PrayerPlusFragment()) })
        } else {
            // قبل الفجر مفيش صلاة دخل وقتها: مفيش زرار تسجيل كدّاب
            actions.addView(adhanButton(ctx, ctx.getString(R.string.mh_iqama_settings), false, false) { open(com.daftari.app.prayer.PrayerPlusFragment()) })
        }
        }
    }

    /**
     * زرار كارت الأذان. [onDark] = السطح كحلي (حالة الأذان)، وإلا كريمي (بعد الأذان).
     * كل لون هنا من [HomePalette] — صفر ألوان مكتوبة بالإيد، عشان تست التباين يوصلها.
     */
    private fun adhanButton(ctx: Context, label: String, primary: Boolean, onDark: Boolean, onClick: () -> Unit): TextView =
        TextView(ctx).apply {
            text = label
            textSize = 14f
            gravity = Gravity.CENTER
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            isClickable = true
            setPadding(0, dp(11), 0, dp(11))
            val fill = when {
                onDark && primary -> HomePalette.btnPrimaryFillAdhan
                onDark -> HomePalette.btnSecondaryFillAdhan
                primary -> HomePalette.btnPrimaryFillCream
                else -> HomePalette.btnSecondaryFillCream
            }
            val ink = when {
                onDark && primary -> HomePalette.btnPrimaryInkAdhan
                onDark -> HomePalette.btnSecondaryInkAdhan
                primary -> HomePalette.btnPrimaryInkCream
                else -> HomePalette.btnSecondaryInkCream
            }
            setTextColor(ink)
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(fill)
                if (!primary) setStroke(dp(1), HomePalette.STROKE_SOFT)
            }
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(3); marginEnd = dp(3); topMargin = dp(6); bottomMargin = dp(4)
            }
            setOnClickListener { try { onClick() } catch (e: Throwable) { CrashGuard.log(e) } }
        }

    private fun stopAdhan() {
        val ctx = context ?: return
        try { com.daftari.app.prayer.AdhanPlayService.stop(ctx) } catch (e: Throwable) { CrashGuard.log(e) }
        stoppedAt = adhanAtMs
        val root = view ?: return
        try { updateAdhan(root, Prefs(ctx), true) } catch (e: Throwable) { CrashGuard.log(e) }
    }

    private fun logPrayer(prayer: String?) {
        val ctx = context ?: return
        if (prayer.isNullOrBlank()) return
        lifecycleScope.launch {
            try {
                val today = try { com.daftari.app.ui.design.Seasons.today() } catch (e: Throwable) { LocalDate.now() }
                // الكتابة على IO كمان: Room بيمنع أي وصول لقاعدة البيانات من الخيط الرئيسي.
                withContext(Dispatchers.IO) {
                    AppDb.get(ctx).dao().savePrayerState(
                        com.daftari.app.data.PrayerState(today.toString(), prayer, true, "")
                    )
                }
                com.daftari.app.tools.T.logAction(ctx, "prayer_done")
                com.daftari.app.tools.T.toast(ctx, "سُجّلت " + prayer)
                // ١٥ ديسمبر ٢٠٢٦: قبل كده الدايرة كانت تفضل ٠/٥ لحد ما الشاشة تتبني من جديد
                refreshPrayerCard()
            } catch (e: Throwable) { CrashGuard.log(e) }
        }
    }

    /** يعيد قراءة سجل صلوات اليوم ويحدّث الدايرة والصفوف فورًا بعد أي تسجيل. */
    private fun refreshPrayerCard() {
        val ctx = context ?: return
        val holder = prayerCard ?: return
        lifecycleScope.launch {
            try {
                val today = try { com.daftari.app.ui.design.Seasons.today() } catch (e: Throwable) { LocalDate.now() }
                val prefs = Prefs(ctx)
                val states = withContext(Dispatchers.IO) { AppDb.get(ctx).dao().prayerStates(today.toString()) }
                if (!isAdded) return@launch
                val doneKeys = states.filter { it.done }.map { it.prayer }
                val tms = try { PrayerEngine.timesFor(prefs, today) } catch (e: Throwable) { emptyMap<String, Date>() }
                val order = listOf("الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء")
                val rows = order.mapNotNull { k -> tms[k]?.let { d ->
                    PrayerCard.Row(k, PrayerEngine.fmt(prefs, k, d), doneKeys.contains(k), if (k == "الشروق") "sunrise" else "prayer") } } +
                    nightRows(tms, prefs)
                holder.update(rows, doneKeys.size)
            } catch (e: Throwable) { CrashGuard.log(e) }
        }
    }

    /** آخر صلاة دخل وقتها النهاردة — عشان «سجّل الصلاة» ما يسجّلش صلاة لسه ما جاتش. */
    private fun lastDuePrayer(): String? {
        val ctx = context ?: return null
        val prefs = Prefs(ctx)
        val today = try { com.daftari.app.ui.design.Seasons.today() } catch (e: Throwable) { LocalDate.now() }
        val t = try { PrayerEngine.timesFor(prefs, today) } catch (e: Throwable) { return null }
        val now = Date()
        var last: String? = null
        for (k in PrayerEngine.FIVE) {
            val d = t[k] ?: continue
            if (PrayerEngine.dateWithOffset(prefs, k, d).before(now)) last = k
        }
        return last
    }

    /** هيكل التحميل: دواير رمادية بعدد الشبكة الحقيقي، بلا رموز ولا أسماء. */
    private fun buildGridPlaceholders(grid: LinearLayout) {
        val ctx = context ?: return
        grid.removeAllViews()
        var i = 0
        while (i < 10) {
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(6) }
            }
            var c = 0
            while (c < 5 && i < 10) {
                val cell = LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }
                cell.addView(View(ctx).apply {
                    background = android.graphics.drawable.GradientDrawable().apply {
                        shape = android.graphics.drawable.GradientDrawable.OVAL
                        setColor(0x22FFFFFF)
                    }
                    layoutParams = LinearLayout.LayoutParams(dp(29), dp(29))
                })
                row.addView(cell)
                i++; c++
            }
            grid.addView(row)
        }
    }

    /**
     * حَقن للاختبار فقط: بيوقف الشاشة على حالة معيّنة من غير ما يستنى ظرف حقيقي
     * (حساب بيفشل، شبكة مقطوعة). الإنتاج عمره ما بينده الدالة دي.
     */
    internal fun debugState(root: View, mode: String) {
        val prefs = Prefs(requireContext())
        when (mode) {
            "loading" -> showLoading(root, prefs)
            "error" -> showError(root, prefs)
            "offline" -> root.findViewById<View>(R.id.mh_offline_bar)?.visibility = View.VISIBLE
        }
    }

    private fun open(f: Fragment) {
        try { (activity as? MainActivity)?.openUnit(f) } catch (e: Throwable) { CrashGuard.log(e) }
    }

    /**
     * ٢٦ ديسمبر ٢٠٢٦ — **عدّ تنازلي بالثواني على القرص** (المرجع: «باقي ٣٥ ثانية»).
     * تحت الساعة: «باقي X د Y ث». فوق الساعة: «باقي X س Y د» (الثواني في الساعات
     * بتتحرك أسرع من قدرة العين، ومش بتضيف قرار).
     */
    private fun remainOnDisc(left: Long): String {
        if (left <= 0) return "الآن"
        val totalSec = left / 1000L
        val h = totalSec / 3600L
        val m = (totalSec % 3600L) / 60L
        val sec = totalSec % 60L
        return if (h > 0) "باقي " + U.digits(h.toString()) + " س " + U.digits(m.toString()) + " د"
        else "باقي " + U.digits(m.toString()) + " د " + U.digits(sec.toString()) + " ث"
    }

    /** «باقي الصلاة» — نص واحد للكارت وللقرص، عشان ما يختلفوش. */
    private fun remainText(left: Long): String {
        if (left <= 0) return "الآن"
        var h = left / 3_600_000L
        var m = (left % 3_600_000L) / 60_000L
        if (m == 60L) { h += 1; m = 0 }
        return "بعد " + U.digits(h.toString()) + " س " + U.digits(m.toString()) + " د"
    }

    private fun hhmm(d: Date, prefs: Prefs): String {
        val f = DateTimeFormatter.ofPattern("HH:mm", Locale.US)
        // ١٥ ديسمبر ٢٠٢٦: نفس منطقة عرض الصلوات الخمس (zoneOf) بدل منطقة الجهاز،
        // عشان «منتصف الليل» و«الثلث الأخير» ما يختلفوش عن باقي الصفوف لو المدينة في منطقة تانية.
        val t = d.toInstant().atZone(PrayerEngine.zoneOf(prefs)).toLocalTime()
        // قرار 2026-12-13: أرقام التطبيق كلها غربية («11:42» و«1448») — الشاشة الواحدة بنظام
        // واحد، فالوقت هنا ما بيتحوّلش لهندي.
        return f.format(t)
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    /** يفتّح أو يغمّق لون بنسبة، للتدريج جوه الدواير. */
    private fun shade(c: Int, f: Float): Int {
        val r = ((android.graphics.Color.red(c) * f).toInt()).coerceIn(0, 255)
        val g = ((android.graphics.Color.green(c) * f).toInt()).coerceIn(0, 255)
        val b = ((android.graphics.Color.blue(c) * f).toInt()).coerceIn(0, 255)
        return android.graphics.Color.rgb(r, g, b)
    }

    private class Tile(val title: String, val icon: Int, val color: Int, val make: () -> Fragment)
}
