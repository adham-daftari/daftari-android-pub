package com.daftari.app.ui.home

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.daftari.app.CrashGuard
import com.daftari.app.MainActivity
import com.daftari.app.R
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.data.TodoStore
import com.daftari.app.data.AppDb
import com.daftari.app.library.HadithStore
import com.daftari.app.prayer.PrayerEngine
import com.daftari.app.quran.QuranDb
import com.daftari.app.tools.WhatNow
import com.daftari.app.library.Adhkar2Screen
import com.daftari.app.ui.day.DayFragment
import com.daftari.app.tools.T
import com.daftari.app.ui.design.Ui
import com.daftari.app.ui.design.PrayerCard
import com.daftari.app.ui.misc.SabhaFragment
import com.daftari.app.library.LibScreenFragment
import com.daftari.app.quran.MushafFragment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.Date

/** الرئيسية: مواصفة v4 — شريط علوي، بطاقة الصلاة القادمة بعدّاد، آية وحديث اليوم بمصدرهما،
 *  شريط إنجاز اليوم، اختصارات سريعة، وبطاقة اقتراح بقواعد وقت ثابتة (ليس ذكاءً اصطناعيًا). */
/**
 * الرئيسية القديمة (شبكة 18 وحدة).
 *
 * ملاحظة معمارية (قرار المستخدم، 11 ديسمبر): الشكل بقى شبه «المصلي» بالحرف، فالرئيسية المعروضة
 * هي [MoslayHomeFragment] اللي بترث من هنا. الوراثة مقصودة: كل الفحوص القديمة اللي بتسأل
 * «هل الشاشة الحالية هي الرئيسية؟» بتفضل صحيحة من غير ما تتغير، والوحدات اللي مش على الرئيسية
 * بقت في «المزيد» ← «أدواتي».
 */
open class HomeFragment : Fragment() {
    private val handler = Handler(Looper.getMainLooper())
    private var tick: Runnable? = null


    /**
     * منتصف الليل والثلث الأخير محسوبين من مغرب اليوم لفجر الغد — حساب فلكي بحت،
     * ومكتوب صريح إنه محسوب مش منقول، ومفيش أي حكم شرعي هنا.
     */
    private fun midnightAndThird(tms: Map<String, java.util.Date>, prefs: Prefs, today: java.time.LocalDate): List<PrayerCard.Row> {
        return try {
            val maghrib = tms["المغرب"]?.time ?: return emptyList()
            val tomorrow = PrayerEngine.timesFor(prefs, today.plusDays(1))
            val fajr = tomorrow["الفجر"]?.time ?: return emptyList()
            if (fajr <= maghrib) return emptyList()
            val span = fajr - maghrib
            fun hhmm(t: Long): String {
                val c = java.util.Calendar.getInstance().apply { timeInMillis = t }
                return U.digits(String.format(java.util.Locale.ROOT, "%02d:%02d", c.get(java.util.Calendar.HOUR_OF_DAY), c.get(java.util.Calendar.MINUTE)), prefs.arabicDigits)
            }
            listOf(
                PrayerCard.Row("منتصف الليل", hhmm(maghrib + span / 2), false, "extra"),
                PrayerCard.Row("الثلث الأخير", hhmm(maghrib + span * 2 / 3), false, "extra")
            )
        } catch (e: Throwable) { CrashGuard.log(e); emptyList() }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val ctx = requireContext()
        val sv = ScrollView(ctx)
        // الشاشة edge-to-edge: من غير هامش النظام الكارت الأول بيتقطع تحت شريط الحالة
        sv.setOnApplyWindowInsetsListener { v, ins ->
            @Suppress("DEPRECATION")
            v.setPadding(0, ins.systemWindowInsetTop, 0, ins.systemWindowInsetBottom)
            ins
        }
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            // حشو سفلي أكبر عشان آخر صف في الشبكة ما يتقطعش عند حافة الشاشة
            setPadding(T.dp(ctx, com.daftari.app.ui.design.Sp.x3), T.dp(ctx, com.daftari.app.ui.design.Sp.x3), T.dp(ctx, com.daftari.app.ui.design.Sp.x3), T.dp(ctx, com.daftari.app.ui.design.Sp.x8))
        }
        sv.addView(col)
        draw(ctx, col)
        return sv
    }

    /** أسهم شريط التاريخ: تتقّل يوم عرض المواقيت (مش بتغيّر تاريخ الجهاز) */
    private fun navDay(delta: Long) {
        try {
            dayOffset = (dayOffset + delta).coerceIn(-30L, 30L)
            val col = (view as? ScrollView)?.getChildAt(0) as? LinearLayout ?: return
            draw(requireContext(), col)
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
    }

    private var dayOffset = 0L

    private fun draw(ctx: Context, col: LinearLayout) {
        col.removeAllViews()
        val prefs = Prefs(ctx)
        // تاريخ اليوم من مواسم ضياء: في الإنتاج هو تاريخ الجهاز، وفي الاختبار ممكن يكون محقون
        val today = (try { com.daftari.app.ui.design.Seasons.today() } catch (e: Throwable) { CrashGuard.log(e); LocalDate.now() }).plusDays(dayOffset)
        val season = try { com.daftari.app.ui.design.Seasons.current(today) } catch (e: Throwable) { CrashGuard.log(e); com.daftari.app.ui.design.Seasons.DEFAULT }
        val elderly = com.daftari.app.tools.T.sp(ctx).getBoolean("elderly", false)

        // ٠) ترحيب أول مرة (بند ٣٧٧): سطرين وزر «ابدأ»، ما بيوقفش أي حاجة وما بيرجعش تاني
        if (!prefs.welcomed) {
            // يتسجل إنه اتشاف بمجرد ما يظهر، فمش بيرجع تاني بعد إغلاق التطبيق حتى لو المستخدم مدوسش «ابدأ».
            try { prefs.welcomed = true } catch (e: Throwable) { CrashGuard.log(e) }
            val welcome = Ui.card(ctx)
            welcome.addView(Ui.heading(ctx, "أهلًا بك في دفتري"))
            welcome.addView(Ui.body(ctx, "دفترك اليومي ورفيقك: مواقيت الصلاة والأذان، القرآن، الأذكار، والأدوات — كلها على جهازك من غير إنترنت ولا إعلانات ولا تتبع.", 13f))
            val start = TextView(ctx).apply {
                text = "ابدأ"
                textSize = 14f
                isClickable = true
                setPadding(0, T.dp(ctx, 10), 0, T.dp(ctx, 4))
                setTextColor(ctx.resources.getColor(com.daftari.app.R.color.accent_text, null))
                setOnClickListener {
                    prefs.welcomed = true
                    draw(ctx, col)
                }
            }
            welcome.addView(start)
            col.addView(welcome)
        }

        // ١) رأس الشاشة على ترتيب المرجع: كارت الرسم + شريحة الصلاة القادمة + العدّاد + شريط التاريخ
        val np = PrayerEngine.nextPrayer(prefs)
        var hero: com.daftari.app.ui.design.HomeHero.Holder? = null
        try {
            val chip = if (dayOffset != 0L) "مواقيت يوم " + U.digits(Math.abs(dayOffset).toString(), prefs.arabicDigits) + if (dayOffset < 0) " يوم فات" else " يوم جاي" else if (np != null) "الصلاة القادمة: " + np.first else "الصلاة القادمة"
            val dtext = U.hijri(today, prefs.arabicDigits) + " || " + U.gregorian(today, prefs.arabicDigits)
            hero = com.daftari.app.ui.design.HomeHero.build(ctx, chip, dtext, prefs.cityName,
                { navDay(-1) }, { navDay(1) })
            // رأس الشاشة على أرقام المصلي: خلفية default_header_color (#FF029CCD) بزوايا سفلية 20dp
            // + الزخرفة (pattern) + رسمة المسجد اللي بتتغيّر مع الصلاة الجاية — أصول حقيقية من المصلي
            val headerBlock = android.widget.FrameLayout(ctx).apply {
                background = ctx.resources.getDrawable(R.drawable.bg_moslay_header, null)
            }
            try {
                val pat = android.widget.ImageView(ctx).apply {
                    setImageResource(R.drawable.hdr_pattern)
                    contentDescription = null
                    scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
                    alpha = 0.45f
                }
                headerBlock.addView(pat, android.widget.FrameLayout.LayoutParams(-1, -1))
                val mosqueRes = when (np?.first) {
                    "الفجر" -> R.drawable.hdr_mosque_fajr
                    "الشروق" -> R.drawable.hdr_mosque_shrouk
                    "الظهر" -> R.drawable.hdr_mosque_zohr
                    "العصر" -> R.drawable.hdr_mosque_asr
                    "المغرب" -> R.drawable.hdr_mosque_maghreb
                    "العشاء" -> R.drawable.hdr_mosque_esha
                    else -> R.drawable.hdr_mosque_zohr
                }
                val mosque = android.widget.ImageView(ctx).apply {
                    setImageResource(mosqueRes)
                    contentDescription = null
                    scaleType = android.widget.ImageView.ScaleType.FIT_END
                }
                val h = (ctx.resources.displayMetrics.widthPixels * 0.44f).toInt()
                headerBlock.addView(mosque, android.widget.FrameLayout.LayoutParams(-1, h, Gravity.BOTTOM))
            } catch (e: Throwable) { CrashGuard.log(e) }
            val headerInner = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(T.dp(ctx, 3), 0, T.dp(ctx, 3), T.dp(ctx, 15))
            }
            headerInner.addView(hero.view, LinearLayout.LayoutParams(-1, -2))
            headerBlock.addView(headerInner, android.widget.FrameLayout.LayoutParams(-1, -2))
            col.addView(headerBlock, LinearLayout.LayoutParams(-1, -2))
        } catch (e: Throwable) { CrashGuard.log(e) }

        var prayerHolder: PrayerCard.Holder? = null
        try {
            // مفاتيح PrayerEngine عربية: الفجر/الظهر/العصر/المغرب/العشاء (كانت بتتقري بالإنجليزي فالصفوف ما كانتش تظهر)
            val tms = PrayerEngine.timesFor(prefs, today)
            val order = listOf("الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء")
            val rows = order.mapNotNull { k ->
                tms[k]?.let { d -> PrayerCard.Row(k, PrayerEngine.fmt(prefs, k, d), false, if (k == "الشروق") "sunrise" else "prayer") }
            } + midnightAndThird(tms, prefs, today)
            prayerHolder = PrayerCard.build(ctx, "صلّ في الوقت مع تذكيرات دقيقة", "مواقيت اليوم محسوبة لموقعك المحفوظ", rows, 0, 5)
            // كارت المواقيت بيركب على حافة الهيدر بـ-15dp — نفس رقم rl_feature_list في المصلي
            col.addView(prayerHolder.view, LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = -T.dp(ctx, 15)
                bottomMargin = T.dp(ctx, 12)
            })
        } catch (e: Throwable) { CrashGuard.log(e) }

        fun upd() {
            val now = System.currentTimeMillis()
            hero?.countdown?.text = if (np == null || dayOffset != 0L) "—" else {
                // الفرق بالمللي ثانية (مش بالثواني) — القسمة على 60000 على قيمة بالثواني كانت بتطلع «00 دقيقة»
                val leftMs = (np.second.time - now).coerceAtLeast(0L)
                val h = leftMs / 3_600_000L; val m = (leftMs % 3_600_000L) / 60_000L
                U.digits(String.format("%d:%02d", h, m), prefs.arabicDigits)
            }
        }
        upd()
        tick = object : Runnable { override fun run() { if (!isAdded) return; try { upd() } catch (e: Throwable) { CrashGuard.log(e) }; handler.postDelayed(this, 30_000) } }
        tick?.let { handler.postDelayed(it, 30_000) }

        if (elderly) { drawElderly(ctx, col); return }

        // ٣) آية اليوم وحديث اليوم بالمصدر
        val dayOfYear = today.dayOfYear
        val ac = Ui.card(ctx)
        ac.addView(Ui.heading(ctx, "آية اليوم"))
        try {
            val sura = (dayOfYear % 114) + 1
            val ayahs = QuranDb.ayahs(ctx, sura)
            val pick = ayahs[(dayOfYear / 7) % ayahs.size]
            // نص قرآني بخط المصحف — الخط الافتراضي بيطلع الألف الوصلية مربع فاضي ويلبّس ض/ح
            ac.addView(Ui.quran(ctx, "﴿" + pick.second + "﴾", 22f, 1.8f))
            // سطر المصدر (٣.٤٨.١): المرجع مقسوم سطرين عشان رقم الآية ما يتلبسش على صفر
            ac.addView(Ui.source(ctx, "سورة " + QuranDb.SURA_NAMES[sura - 1]))
            // سطر المصدر كان بيتداخل: الرقم واللاتيني في سطر واحد بلا عزل. فصلناهم سطرين وعزلنا اللاتيني.
            ac.addView(Ui.source(ctx, "الآية " + U.digits(pick.first.toString(), prefs.arabicDigits)))
            ac.addView(Ui.source(ctx, "\u2066Tanzil (CC BY 3.0)\u2069"))
        } catch (e: Throwable) {
            // ١٨ ديسمبر ٢٠٢٦: نص المصحف بقى ممكن يكون حزمة. لما الحزمة مش موجودة ولا متنزّلة،
            // الشاشة تقول «بيتنزّل» وطريق مركز التنزيلات — مش «تعذّر العرض» كأنه عطل.
            if (e is com.daftari.app.data.ContentNotReady) {
                ac.addView(Ui.muted(ctx, e.message ?: com.daftari.app.data.PackPrompt.DOWNLOADING))
            } else {
                CrashGuard.log(e)
                ac.addView(Ui.muted(ctx, "تعذّر عرض آية اليوم."))
            }
        }
        ac.addView(Ui.divider(ctx))
        ac.addView(Ui.heading(ctx, "حديث اليوم"))
        try {
            val bk = HadithStore.book(ctx, "bukhari") ?: throw IllegalStateException("no bukhari")
            val pool = ArrayList<Pair<String, String>>()
            for (sec in bk.secs) { if (pool.size > 600) break; try { pool.addAll(HadithStore.items(ctx, sec.file)) } catch (e: Throwable) { CrashGuard.log(e) } }
            // نتخطى النصوص اللي فيها خلل واضح في الترقيم أو أقواس تنصيص غير متوازنة
            val anomaly = Regex("(قَالَ|قَالَتْ|قَالُوا|قَالَت)\\s*،")
            val items = pool.filter { it.second.length in 40..220 }
                .filter { !anomaly.containsMatchIn(it.second) }
                .filter { it.second.count { c -> c == '"' } % 2 == 0 }
            if (items.isEmpty()) throw IllegalStateException("no short hadith")
            val h = items[dayOfYear % items.size]
            ac.addView(Ui.body(ctx, h.second, 14f))
            ac.addView(Ui.source(ctx, "صحيح البخاري، رقم " + U.digits(h.first.substringBefore('.'), prefs.arabicDigits)))
        } catch (e: Throwable) { CrashGuard.log(e); ac.addView(Ui.muted(ctx, "تعذّر عرض حديث اليوم.")) }
        col.addView(ac)

        // ٤) شريط إنجاز اليوم: صلوات + مهام + سبحة
        val pr = Ui.card(ctx)
        pr.addView(Ui.heading(ctx, "إنجاز اليوم"))
        val prayersTv = Ui.body(ctx, "…", 14f); pr.addView(prayersTv)
        val bar = ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal).apply { max = 5; progress = 0 }
        pr.addView(bar, LinearLayout.LayoutParams(-1, -2).apply { topMargin = T.dp(ctx, 6) })
        val todos = try { TodoStore.all(ctx) } catch (e: Throwable) { CrashGuard.log(e); mutableListOf() }
        val doneT = todos.count { it.done }
        val tasksLine = if (todos.isEmpty()) "المهام: لا مهام مضافة"
            else "المهام: " + U.digits(doneT.toLong().toString(), prefs.arabicDigits) + " من " + U.digits(todos.size.toLong().toString(), prefs.arabicDigits)
        pr.addView(Ui.muted(ctx, tasksLine + "   •   السبحة: " + U.digits(prefs.sabhaCount.toLong().toString(), prefs.arabicDigits)))
        col.addView(pr)
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                // Room بترمي IllegalStateException لو اتقرت من الخيط الرئيسي (مفيش allowMainThreadQueries)،
                // وlifecycleScope.launch بيشتغل على Main — فالقراءة تروح IO.
                val states = withContext(Dispatchers.IO) { AppDb.get(ctx).dao().prayerStates(today.toString()) }
                val done = states.count { it.done }
                if (isAdded) {
                    prayersTv.text = "الصلوات المسجّلة: " + U.digits(done.toLong().toString(), prefs.arabicDigits) + " من " + U.digits("${com.daftari.app.prayer.PrayerEngine.FIVE.size}", prefs.arabicDigits); bar.progress = done
                    try {
                        val tms = PrayerEngine.timesFor(prefs, today)
                        val order = listOf("الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء")
                        val doneKeys = states.filter { it.done }.map { it.prayer }
                        val rows = order.mapNotNull { k -> tms[k]?.let { d -> PrayerCard.Row(k, PrayerEngine.fmt(prefs, k, d), doneKeys.contains(k), if (k == "الشروق") "sunrise" else "prayer") } } + midnightAndThird(tms, prefs, today)
                        prayerHolder?.update(rows, doneKeys.size)
                    } catch (e: Throwable) { CrashGuard.log(e) }
                }
            } catch (e: Throwable) { CrashGuard.log(e); if (isAdded) prayersTv.text = "الصلوات: سجّلها من شاشة الصلاة" }
        }

        // ٥) شبكة الوحدات (نمط المرجع البصري): كروت مدوّرة وأيقونات خطية، كل وحدة بتفتح شاشتها
        try {
            val units = com.daftari.app.ui.design.Modules.ALL.map { com.daftari.app.ui.design.UnitGrid.Unit(it.label, it.icon, it.make) }
            val opener: (Fragment) -> Unit = { fr ->
                val act = activity as? MainActivity
                if (act != null) act.openUnit(fr)
            }
            col.addView(
                com.daftari.app.ui.design.UnitGrid.build(ctx, units, 3, opener),
                LinearLayout.LayoutParams(-1, -2).apply { topMargin = T.dp(ctx, 2) }
            )
        } catch (e: Throwable) { CrashGuard.log(e) }

        // كارت «اقتراح الآن» اتشال بقرار المستخدم: بيكرر كارت الصلاة والرئيسية بقت طويلة.
    }

    /** وضع كبار السن: شاشة مبسّطة — الصلاة القادمة وأربعة أزرار كبيرة فقط */
    private fun drawElderly(ctx: Context, col: LinearLayout) {
        fun big(title: String, f: () -> Fragment): TextView = TextView(ctx).apply {
            text = title; textSize = 24f; setTypeface(typeface, Typeface.BOLD); gravity = Gravity.CENTER
            setTextColor(ctx.resources.getColor(R.color.ink, null))
            background = ctx.resources.getDrawable(R.drawable.bg_card, null)
            setPadding(0, T.dp(ctx, 26), 0, T.dp(ctx, 26))
            setOnClickListener { try { (activity as? MainActivity)?.openFragment(f()) } catch (e: Throwable) { CrashGuard.log(e) } }
        }
        col.addView(big("المصحف") { MushafFragment.new(1) }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = T.dp(ctx, 10) })
        col.addView(big("الأذكار") { Adhkar2Screen() }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = T.dp(ctx, 10) })
        col.addView(big("القبلة") { com.daftari.app.tools.QiblaScreen() }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = T.dp(ctx, 10) })
        col.addView(big("دفتر اليوم") { DayFragment() }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = T.dp(ctx, 10) })
        col.addView(Ui.muted(ctx, "وضع كبار السن مفعّل: شاشة مبسّطة وخط كبير. يُدار من أدواتي ← إعدادات الأدوات."))
    }

    override fun onDestroyView() { tick?.let { handler.removeCallbacks(it) }; tick = null; super.onDestroyView() }
}
