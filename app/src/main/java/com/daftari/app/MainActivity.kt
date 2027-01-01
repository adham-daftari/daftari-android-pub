package com.daftari.app

import com.daftari.app.ui.design.AppColors
import com.daftari.app.R
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.core.content.ContextCompat
import com.daftari.app.ui.doors.DoorsGridFragment
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.daftari.app.databinding.ActivityMainBinding
import com.daftari.app.prayer.AdhanScheduler
import com.daftari.app.prayer.PrayerFragment
import com.daftari.app.quran.QuranFragment
import com.daftari.app.tools.LockGate
import com.daftari.app.tools.T
import com.daftari.app.library.Adhkar2Screen
import com.daftari.app.ui.day.DayFragment
import com.daftari.app.ui.misc.MoreFragment
import com.daftari.app.ui.misc.SabhaFragment
import java.util.Locale

class MainActivity : AppCompatActivity() {
    private lateinit var b: ActivityMainBinding
    private var lastStop = 0L
    private var covering = false
    private val tabViews = ArrayList<LinearLayout>()
    private val unlocker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == RESULT_OK) { T.sp(this).edit().putLong("unlocked_at", System.currentTimeMillis()).apply(); uncover() }
        else { /* يبقى الغطاء */ }
    }

    override fun attachBaseContext(newBase: Context) {
        val cfg = Configuration(newBase.resources.configuration)
        // G6: لغة الواجهة اللي المستخدم اختارها في «لغات الواجهة» كانت بتتحفظ وما بتتطبّقش هنا.
        // القراءة من نفس المفتاح اللي الشاشة بتكتب فيه، والاتجاه من اللغة نفسها.
        val lang = com.daftari.app.build.sys.SysBLang.code(newBase)
        val loc = Locale(lang)
        cfg.setLocale(loc)
        cfg.setLayoutDirection(loc)
        cfg.fontScale = T.sp(newBase).getInt("font_pct", 100) / 100f
        // v8: حزمة الثيم والهيكل تلفّ كل الشاشات (ألوان R.color + كثافة المكوّنات)
        super.attachBaseContext(com.daftari.app.ui.design.Themer.wrap(newBase.createConfigurationContext(cfg)))
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try { CrashGuard.attach(this) } catch (e: Throwable) { CrashGuard.log(e) }
        // انتقالات «البوابة» (ضياء، البند ٤): الرجوع يطوي الشاشة، ويحترم تقليل الحركة
        try {
            onBackPressedDispatcher.addCallback(this, object : androidx.activity.OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    val cur = try { supportFragmentManager.findFragmentById(R.id.container) } catch (e: Throwable) { null }
                    val root = cur?.view
                    val canPop = try { supportFragmentManager.backStackEntryCount > 0 } catch (e: Throwable) { false }
                    if (cur is com.daftari.app.tools.ToolScreen && root != null && canPop &&
                        !com.daftari.app.ui.design.Gate.still(this@MainActivity)
                    ) {
                        val folded = try {
                            com.daftari.app.ui.design.Gate.fold(root, com.daftari.app.ui.design.Gate.durationMs(false, 0.35f)) {
                                try { supportFragmentManager.popBackStack() } catch (e: Throwable) { CrashGuard.log(e) }
                            }
                        } catch (e: Throwable) { CrashGuard.log(e); false }
                        if (folded) return
                    }
                    // ٢٩ ديسمبر ٢٠٢٦ — **آخر رجوع يودّي للرئيسية، مش يخرج من التطبيق**
                    // (قرار المستخدم). الـpopBackStack العادي سايب زي ما هو — خطوة خطوة.
                    if (canPop) {
                        try { supportFragmentManager.popBackStack() } catch (e: Throwable) { CrashGuard.log(e) }
                        return
                    }
                    val isHome = cur is com.daftari.app.ui.home.MoslayHomeFragment
                    if (!isHome) { goHomeSafely(); return }
                    isEnabled = false
                    try { onBackPressedDispatcher.onBackPressed() } catch (e: Throwable) { CrashGuard.log(e) }
                    isEnabled = true
                }
            })
        } catch (e: Throwable) { CrashGuard.log(e) }
        // v8: رموز التصميم تتبع الثيم المختار قبل بناء أي شاشة
        try { com.daftari.app.ui.design.Themer.applyTokens(this) } catch (e: Throwable) { CrashGuard.log(e) }
        // ١٤ ديسمبر ٢٠٢٦: لو بناء الواجهة نفسه فشل (تضخيم الـlayout أو بناء شريط التابات)،
        // بنعرض شاشة بسيطة بدل ما نسيب العملية تموت والمستخدم يشوف «التطبيق بيتوقف».
        val built = try {
            b = ActivityMainBinding.inflate(layoutInflater)
            setContentView(b.root)
            buildTabBar()
            installWindowFrame()
            true
        } catch (e: Throwable) { CrashGuard.log(e); false }
        if (!built) { showBootFailure(); return }
        supportFragmentManager.registerFragmentLifecycleCallbacks(object : androidx.fragment.app.FragmentManager.FragmentLifecycleCallbacks() {
            override fun onFragmentResumed(fm: androidx.fragment.app.FragmentManager, f: Fragment) {
                if (fm.findFragmentById(R.id.container) === f) tabFor(f).takeIf { it >= 0 }?.let(::paintTabs)
            }
        }, false)
        // الحواف: المحتوى بيتسحب من تحت شريط الحالة وشريط التنقل، والحشو بيتظبط بالـinsets،
        // فالشريط اللي تحت في الرئيسية مبقاش بيتغطى بزرار الرجوع/الهوم بتاع النظام.
        try {
            androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
            androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(b.root) { v, insets ->
                val bars = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars())
                v.setPaddingRelative(bars.left, bars.top, bars.right, bars.bottom)
                insets
            }
            val ctl = androidx.core.view.WindowInsetsControllerCompat(window, window.decorView)
            ctl.isAppearanceLightStatusBars = true
            ctl.isAppearanceLightNavigationBars = true
        } catch (e: Throwable) { CrashGuard.log(e) }
        if (CrashGuard.safeMode(this)) try { android.widget.Toast.makeText(this, "وضع الأمان: لاحظنا إقفالات متكررة ففتحنا الشاشة الأساسية فقط. الأذان والتنبيهات تعمل كما هي، وبياناتك لم يمسها شيء. بعد دقيقة استقرار يعود كل شيء.", android.widget.Toast.LENGTH_LONG).show() } catch (e: Throwable) {}
        val ui = com.daftari.app.ui.design.ThemeStore(this)
        if (savedInstanceState == null) {
            // يرجّع آخر شاشة كان فيها (حتى لو النظام قتل العملية)، وإلا الرئيسية أو الجولة
            val back = try { com.daftari.app.ui.design.NavMemo.restore(this) } catch (e: Throwable) { CrashGuard.log(e); null }
            when {
                // آخر شاشة ترجع، بس الرئيسية تتحط تحتها في الـback stack.
                // قبل كده كانت الشاشة بترجع لوحدها بلا رجوع، فأي شاشة داخلية (زي معرض المكوّنات)
                // كانت بتحبس المستخدم: مفيش رجوع للرئيسية وزرار الرجوع بيقفل التطبيق.
                back != null -> {
                    show(com.daftari.app.ui.home.MoslayHomeFragment())
                    openUnit(back)
                }
                // الجولة اتشالت بقرار المستخدم (١٠ ديسمبر ٢٠٢٦): مفيش «شكل قديم» ولا معرض مكوّنات
                false -> {}
                // ٣٠ ديسمبر ٢٠٢٦ — **الرئيسية اللي بتفتح مع التطبيق بقت دايرة الأبواب.**
                // كانت `AstrolabePrayerPanel` (القرص الفلكي + كارت المواقيت) — ودي اللي
                // المستخدم شافها وقال «الشاشة الرئيسية ما اتغيرتش» في الفيديو. الدولاب
                // كان موجود بس مش هو شاشة الإقلاع.
                else -> show(com.daftari.app.ui.home.MoslayHomeFragment())
            }
        }
        // بند ٣٧٧: الشغل اللي مش لازم يسبق أول رسمة بيتأجّل لبعدها، فالإقلاع يبان فوري
        com.daftari.app.Boot.afterFirstFrame(b.root) {
            try { AdhanScheduler.reschedule(this) } catch (e: Throwable) { CrashGuard.log(e) }
            try { com.daftari.app.quran.Khatma.ensure(this) } catch (e: Throwable) { CrashGuard.log(e) }
            if (android.os.Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 7)
            }
        }
        handleShortcut(intent)
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // ٢٨ ديسمبر ٢٠٢٦ — setIntent عشان أي كود بيقرا `intent` بعد كده يشوف الجديد مش القديم.
        try { setIntent(intent) } catch (e: Throwable) { CrashGuard.log(e) }
        try { android.util.Log.i("DAFTARI_ROUTE", "onNewIntent") } catch (e: Throwable) {}
        handleShortcut(intent)
    }
    private fun handleShortcut(i: Intent?) {
        // خطاف فحص آلي (١٨ ديسمبر ٢٠٢٦): `adb shell am start -n com.daftari.app/.MainActivity --es route <id>`
        // يفتح أي مسار مسجّل في `Routes` بالاسم. موجود عشان أداة `tools/verify/smoke-routes.sh`
        // تسأل سؤال واحد لكل شاشة: «بتفتح ولا لأ؟». مفيش سلوك تاني بيتغير: لو مفيش extra
        // اسمه route، الكود بيمشي زي ما هو بالظبط.
        try {
            val routeId = i?.getStringExtra("route")
            // ٢٨ ديسمبر ٢٠٢٦ — **سطر واحد لكل طلب مسار.** البوابة كانت بتصوّر أربع مسارات
            // وتطلع أربع لقطات لنفس الشاشة ومحدش يعرف ليه، لأن كل الرمي كان بيتبلع في
            // CrashGuard. السطر ده بيطلع في logcat بالاسم، والسكربت بيجمعه لكل مسار.
            try { android.util.Log.i("DAFTARI_ROUTE", "route=" + (routeId ?: "null")) } catch (e: Throwable) {}
            if (!routeId.isNullOrBlank()) {
                val f = com.daftari.app.ui.doors.Routes.open(routeId)
                try {
                    android.util.Log.i("DAFTARI_ROUTE", "open=" + routeId +
                        " found=" + (f != null) +
                        " screen=" + (f?.javaClass?.simpleName ?: "-"))
                } catch (e: Throwable) {}
                if (f != null) { openUnit(f); syncTabAfterOpen(); return }
                // ٢٠ ديسمبر ٢٠٢٦: مسار مش معروف كان بيعدّي من هنا ويسكت، فيقف التطبيق
                // على الشاشة اللي قبله (أو صفحة فاضية) من غير ما يقول حاجة.
                openUnit(com.daftari.app.ui.doors.RouteMissingScreen.make(
                    detail = "المسار اللي بتحاول تفتحه مش معروف في التطبيق. يمكن الاسم اتغيّر أو الرابط قديم."
                ))
                return
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
        // ٢٤ ديسمبر ٢٠٢٦ — خطاف تشخيص للقطات: يفتح شاشة **بالكلاس** لأن شاشات
        // `Modules.ALL` (٢٣ وحدة) و`go(...)` في أدواتي (٤٤ نداء) مالهاش مفتاح في
        // `Routes`، فكانت ٦٧ شاشة بره أي تغطية — والفتاوى (١١٩٣ فتوى) واحدة منهم.
        // **`BuildConfig.DEBUG` بس، والاسم `screen_debug` مش `screen`:** باب بيفتح أي
        // كلاس بالاسم في نسخة تتسلم = أي تطبيق على الجهاز يقدر يفتح شاشات داخلية.
        // ده أداة قياس، مش ميزة.
        if (com.daftari.app.BuildConfig.DEBUG) {
            try {
                val raw = i?.getStringExtra("screen_debug")
                if (!raw.isNullOrBlank()) {
                    val fqn = raw.trim().let { if (it.startsWith("com.")) it else "com.daftari.app." + it }
                    val f = Class.forName(fqn).getDeclaredConstructor().newInstance()
                    // ٢٥ ديسمبر ٢٠٢٦ — استعلام جاهز لشاشة البحث: `--es search_q "الصلاة"`.
                    // السبب: `adb shell input text` مش بيكتب عربي، فقياس البحث على الجهاز
                    // (الصلاة = الصلاه · شيء = شئ) مكانش ممكن. DEBUG بس، ومفيش `search_q`
                    // ⇒ الشاشة زي ما هي بالظبط.
                    val q = i?.getStringExtra("search_q")
                    if (f is androidx.fragment.app.Fragment) {
                        if (!q.isNullOrBlank()) {
                            f.arguments = android.os.Bundle().apply { putString("q", q) }
                        }
                        openUnit(f); return
                    }
                }
            } catch (e: Throwable) { CrashGuard.log(e) }
        }
        try { when (i?.getStringExtra("tab")) {
            "prayer" -> show(com.daftari.app.ui.design.AstrolabePrayerPanel.open(true))
            "quran" -> show(QuranFragment())
            "adhkar" -> show(Adhkar2Screen())
            "sabha" -> show(SabhaFragment())
            // ITM-0129 (باتش): مسار شاشة مهمة الفجر — بييجي من إشعار أذان الفجر.
            "fajr_mission" -> show(com.daftari.app.build.pray.PrayFajrMission())
            // ITM-0199: من وسم السجادة — «افتح وضع الخشوع» بيفتح الشاشة نفسها.
            "khushu" -> show(com.daftari.app.tools.KhushuScreen())
        } } catch (e: Throwable) { CrashGuard.log(e) }
    }
    override fun onStop() {
        try { nightHandler.removeCallbacks(nightTick) } catch (e: Throwable) { CrashGuard.log(e) }
        super.onStop(); lastStop = System.currentTimeMillis()
    }
    /** طبقة دفء القراءة — جوه نوافذ التطبيق بس (مفيش SYSTEM_ALERT_WINDOW هنا). */
    private var warmth: View? = null
    private fun applyWarmth() {
        try {
            val lvl = com.daftari.app.build.sys.S.prefs(this).getInt("s103_level", 0).coerceIn(0, 100)
            val root = findViewById<android.view.ViewGroup>(android.R.id.content) ?: return
            warmth?.let { root.removeView(it) }
            warmth = null
            if (lvl <= 0) return
            // نفس معادلة الشاشة: شفافية حتى ٣٥٪، ودرجة حرارة بتتحرك من الأبيض للدافئ.
            val a = (lvl / 100.0 * 0.35 * 255).toInt()
            val g = (255 - (255 - 170) * lvl / 100.0).toInt()
            val bl = (255 - (255 - 80) * lvl / 100.0).toInt()
            val v = View(this).apply {
                setBackgroundColor(android.graphics.Color.argb(a, 255, g, bl))
                isClickable = false
                isFocusable = false
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            root.addView(v, android.view.ViewGroup.LayoutParams(-1, -1))
            warmth = v
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    // ---- تبديل الوضع الليلي بالوقت: تلاشي ٣٠ دقيقة على خلفية الصفحة بس ----
    private val nightHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val nightTick = object : Runnable {
        override fun run() { try { applyNight() } catch (e: Throwable) { CrashGuard.log(e) } }
    }
    /**
     * خلفية النافذة (صفحة التطبيق) بتتلاشى بين لون النهار والليل حول الشروق/المغرب.
     * الاختيار الصريح (نهاري/ليلي) بيفصل الجدول — NightMode.fraction بترجّع ٠ أو ١ وقتها.
     */
    private fun applyNight() {
        try {
            val now = System.currentTimeMillis()
            val bg = com.daftari.app.ui.design.NightMode.windowBackground(this, now)
            window.decorView.setBackgroundColor(bg)
            val f = com.daftari.app.ui.design.NightMode.fraction(this, now)
            nightHandler.removeCallbacks(nightTick)
            // في نص التلاشي: تحديث كل دقيقة. غير كده: كل ربع ساعة كفاية.
            nightHandler.postDelayed(nightTick, if (f > 0f && f < 1f) 60_000L else 15 * 60_000L)
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    override fun onResume() {
        super.onResume()
        // سطوع/دفء القراءة بيتطبق على كل شاشات التطبيق — بيتعاد بعد أي رجوع.
        try { applyWarmth() } catch (e: Throwable) { CrashGuard.log(e) }
        try { applyNight() } catch (e: Throwable) { CrashGuard.log(e) }
    }



    override fun onPause() {
        super.onPause()
        try { supportFragmentManager.findFragmentById(R.id.container)?.let { com.daftari.app.ui.design.ScrollKeeper.save(it) } } catch (e: Throwable) { CrashGuard.log(e) }
    }
    override fun onStart() {
        super.onStart()
        try {
            val sp = T.sp(this)
            if (LockGate.needs(sp.getBoolean("app_lock", false), sp.getLong("unlocked_at", 0), System.currentTimeMillis()) && !covering) cover()
        } catch (e: Throwable) { CrashGuard.log(e) }
    }
    private fun cover() {
        if (!::b.isInitialized) return
        covering = true
        val v = TextView(this).apply {
            text = "دفتري مقفل\nاضغط للفتح بقفل جهازك"; textSize = 20f; gravity = android.view.Gravity.CENTER
            setBackgroundColor(resources.getColor(R.color.navy, null)); setTextColor(resources.getColor(R.color.cream, null))
            tag = "lock_cover"; isClickable = true; setOnClickListener { askUnlock() }
        }
        (b.root as? android.view.ViewGroup)?.addView(v, android.view.ViewGroup.LayoutParams(-1, -1))
        askUnlock()
    }
    private fun askUnlock() {
        try {
            val km = getSystemService(KeyguardManager::class.java)
            @Suppress("DEPRECATION") val i = km.createConfirmDeviceCredentialIntent("دفتري", "تحقق ببصمتك أو نمط جهازك")
            if (i == null) uncover() else unlocker.launch(i)
        } catch (e: Throwable) { CrashGuard.log(e); uncover() }
    }
    /** خروج من وضع الضيف بالرمز بس — بعد MAX_TRIES محاولات فاشلة البوابة بتقفل. */
    private fun askGuestExit(target: Fragment) {
        val g = com.daftari.app.build.sys.GuestGate
        val left = g.lockedFor(this)
        if (left > 0L) {
            val mins = (left / 60000L)
            val txt = when {
                mins >= 1L -> "مقفول مؤقتًا. جرّب بعد " + (mins + 1) + " دقيقة."
                else -> "مقفول مؤقتًا. جرّب بعد " + ((left + 999L) / 1000L) + " ثانية."
            }
            com.daftari.app.ui.design.Dlg.build(this).setTitle("وضع الضيف").setMessage(txt)
                .setPositiveButton("تمام", null).show()
            return
        }
        val box = android.widget.EditText(this).apply {
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            hint = "رمز الخروج"
        }
        com.daftari.app.ui.design.Dlg.build(this)
            .setTitle("وضع الضيف مفعّل")
            .setMessage("الشاشة دي مش متاحة في وضع الضيف. الخروج برمزك بس.")
            .setView(box)
            .setPositiveButton("افتح") { _, _ ->
                val code = box.text.toString()
                if (g.matches(this, code)) { g.unlock(this); show(target) }
                else {
                    val (n, until) = g.recordFail(this)
                    val msg = if (until > 0L) {
                        val ms = (until - System.currentTimeMillis()).coerceAtLeast(0L)
                        "محاولات كتير. مقفول " + ((ms + 999L) / 1000L) + " ثانية."
                    } else "رمز غلط (" + n + " من " + g.MAX_TRIES + ")"
                    android.widget.Toast.makeText(this, msg, android.widget.Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton("إلغاء", null).show()
    }
    private fun uncover() {
        covering = false
        (b.root as? android.view.ViewGroup)?.findViewWithTag<View>("lock_cover")?.let { (b.root as android.view.ViewGroup).removeView(it) }
    }
    private fun show(f: Fragment) {
        // بوابة وضع الضيف (١٦ ديسمبر ٢٠٢٦): كل شاشة بتعدّي من هنا، فده المكان الوحيد
        // اللي بيضمن إن القفل مش زينة. المفاتيح s139_on/s139_hash/s139_tries بتتقرا فعليًا هنا.
        try {
            if (com.daftari.app.build.sys.GuestGate.isOn(this) && !com.daftari.app.build.sys.GuestGate.allowed(f)) {
                askGuestExit(f); return
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
        try {
            // قاعدة v8: نحفظ موضع الشاشة الحالية قبل ما نسيبها، ونرجّع موضع الجديدة
            supportFragmentManager.findFragmentById(R.id.container)?.let { com.daftari.app.ui.design.ScrollKeeper.save(it) }
            // ٢٩ ديسمبر ٢٠٢٦ — **كل انتقال بقى له مدخل في الـback stack**، إلا الرئيسية.
            // قبل كده `replace` بلا `addToBackStack` كانت بتخلي الرجوع يتخطى الشاشة
            // (أو يخرج من التطبيق). الرجوع دلوقتي خطوة خطوة جوه المستويات زي ما طلب المستخدم.
            val isHome = f is com.daftari.app.ui.home.MoslayHomeFragment
            val tx = supportFragmentManager.beginTransaction()
                .setTransition(androidx.fragment.app.FragmentTransaction.TRANSIT_FRAGMENT_FADE)
                .replace(R.id.container, f)
            if (!isHome) tx.addToBackStack("nav")
            tx.commitNowAllowingStateLoss()
            com.daftari.app.ui.design.ScrollKeeper.bind(f)
            com.daftari.app.ui.design.NavMemo.remember(this, f)
            // ٢٤ ديسمبر ٢٠٢٦ — المجهول بيطفي التاب بدل ما يسيب تاب اللي قبله.
            paintTabs(tabFor(f))
        } catch (e: Throwable) {
            // ١٤ ديسمبر ٢٠٢٦: كان بيبلع الرمي في صمت، فالعيب كان بيبان كأن «التاب مش شغال»
            // بدل ما يقول إيه اللي حصل. التاج ده هو اللي بيقرا منه أي حد شايف logcat.
            android.util.Log.e("DAFTARI_CRASH", "show(" + f.javaClass.simpleName + ") فشلت: " + e, e)
            CrashGuard.log(e)
            try { supportFragmentManager.beginTransaction().replace(R.id.container, f).commitAllowingStateLoss() }
            catch (e2: Throwable) {
                android.util.Log.e("DAFTARI_CRASH", "show(" + f.javaClass.simpleName + ") فشلت تاني: " + e2, e2)
                CrashGuard.log(e2)
            }
        }
    }
    /** شريط التنقل السفلي: خمس تابات زي المصلي — التاب المختار بلون المصلي. */
    /**
     * شاشة إقلاع بديلة: نص بسيط بالعربي، وبيقول للمستخدم السجل فين.
     * مش بنرمي هنا — لو حتى دي فشلت، بنسجّل وبنسكت، والعملية تكمل لحد ما النظام يقفلها.
     */
    private fun showBootFailure() {
        try {
            val tv = android.widget.TextView(this).apply {
                text = "حصل خطأ في فتح الشاشة. السجل اتحفظ في مجلد التنزيلات باسم daftari-crash.txt."
                textSize = 16f
                gravity = android.view.Gravity.CENTER
                setPadding(48, 48, 48, 48)
            }
            setContentView(android.widget.FrameLayout(this).apply { addView(tv) })
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    /**
     * ٢٦ ديسمبر ٢٠٢٦ — **الإطار الذهبي طبقة واحدة على الـwindow.**
     *
     * غلطة اتكررت: الإطار كان بيترسم جوّه المحتوى القابل للتمرير، فبينتهي في نص الشاشة
     * ويبقى «برواز جوّه برواز». هنا بقى `View` واحد شقيق لحاوية المحتوى جوه الـdecor:
     * بيغطي الشاشة من حرفها لحرفها (فوق الهيدر وتحت شريط التابات)، ما بيتحركش مع
     * الـscroll، وما بيتقصّش على مقاس أي حاوية. مش قابل للدوس، فما بيمنعش أي لمسة.
     */
    /** ٢٧ ديسمبر ٢٠٢٦ — مرجع للإطار عشان الرئيسية تقدر تشيله (قرار الوالد: الموك أب مفيهوش إطار). */
    private var windowFrame: com.daftari.app.ui.design.Depth.EngravedFrameDrawable? = null

    /**
     * ٢٧ ديسمبر ٢٠٢٦ — **إظهار/إخفاء إطار الشاشة من الشاشة اللي بتحكم.**
     * الرئيسية بقت بلا إطار (الموك أب المعتمد: صفر ذهب على الحواف)، وباقي الشاشات زي ما هي.
     */
    fun setWindowFrameVisible(visible: Boolean) {
        try {
            val decor = window.decorView as? android.view.ViewGroup ?: return
            val f = windowFrame ?: return
            decor.overlay.clear()
            if (visible) decor.overlay.add(f)
            decor.invalidate()
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    private fun installWindowFrame() {
        try {
            // ٢٦ ديسمبر ٢٠٢٦ — **الإطار في `ViewOverlay` بتاع الـdecorView.** الطريقة
            // الأولى (View شقيق للمحتوى) ما ظهرتش في اللقطة، والـoverlay بيترسم فوق كل
            // حاجة في الـwindow بلا تخطيط ولا لمس. حدوده بتتظبط على مقاس الـdecor في
            // كل layout، فما بيتقصّش على أي حاوية وما بيتحركش مع الـscroll.
            val decor = window.decorView as? android.view.ViewGroup ?: return
            val frame = com.daftari.app.ui.design.Depth.EngravedFrameDrawable(this, onLight = false)
            windowFrame = frame
            decor.overlay.clear()
            decor.overlay.add(frame)
            val sync = Runnable {
                frame.setBounds(0, 0, decor.width, decor.height)
                decor.invalidate()
            }
            decor.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> sync.run() }
            decor.post(sync)
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    private val tabArcs = ArrayList<View>()

    private fun buildTabBar() {
        try {
            val bar = findViewById<LinearLayout>(R.id.mh_tabbar) ?: return
            // ٢٩ ديسمبر ٢٠٢٦ — **التاب بار اتشال من كل الشاشات** (قرار المستخدم ١:٣٧م:
            // «يلا بقى شيلوا الشريط اللي تحت ده»). الرئيسية (دايرة الأبواب) بقت محطة
            // التنقّل الوحيدة، والرجوع خطوة خطوة جوه المستويات وآخر رجوع يودّي للرئيسية.
            // التغيير هنا مرة واحدة، فالـ٥٨٨ شاشة بتفقده مع بعض، والصفحة بتكسب ارتفاعه.
            bar.visibility = android.view.View.GONE
            // **الخمس خانات المعتمدة (ITM-0576، ١٥ ديسمبر ٢٠٢٦):**
            // اليوم · العبادة · القرآن · العلم · المزيد — بنفس أسماء أبواب `placement.json`
            // (home=شاشة اليوم، worship=العبادة اليومية، quran=القرآن، knowledge=العلم،
            // system=النظام داخل المزيد)، فالشريط والبوابات بيقولوا نفس الكلام.
            // «السبحة» ما اتشالتش: هي وحدة في باب «الأذكار والدعاء» (core) وفي بحث «كل شيء».
            // ٢١ ديسمبر ٢٠٢٦ — أسماء التابات بقت من صور صاحب التطبيق المرجعية:
            // الرئيسية · المصحف · الأذكار · السبحة · المزيد. ده يلغي تسمية ١٥ ديسمبر
            // (اليوم/العبادة/القرآن/العلم) — الصورة أحدث من القرار المكتوب.
            val items = listOf(
                Pair("الرئيسية", R.drawable.mh_glyph_day),
                Pair("المصحف", R.drawable.mh_glyph_quran),
                Pair("الأذكار", R.drawable.mh_glyph_azkar),
                Pair("السبحة", R.drawable.mh_glyph_sebha),
                // شبكة ٢×٢ مش ٣ نقط: النقط وزنها ٧٪ من مساحة الصندوق مقابل
                // ٣٣–٣٧٪ لجيرانها. mh_glyph_more فضل زي ما هو لـ٨ مواضع تانية.
                Pair("المزيد", R.drawable.mh_glyph_more_grid)
            )
            bar.removeAllViews(); tabViews.clear(); tabArcs.clear()
            items.forEachIndexed { i, item ->
                val col = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = android.view.Gravity.CENTER
                    // **عرض المحتوى مش خانة متساوية** (flex:0 0 auto): «السبحة» مش محتاجة
                    // نفس مساحة «الرئيسية»، والتوزيع المتساوي بيكسر الأطول على ٣٢٠dp.
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { weight = 1f }
                    contentDescription = item.first
                    isClickable = true
                    setOnClickListener { selectTab(i) }
                }
                val d = resources.displayMetrics.density
                // ٢٧ ديسمبر ٢٠٢٦ — **القوس اتشال من الشجرة، مش بس اتخفى.** كان `View` بـ٤dp
                // + هامش ٢dp فوق كل تاب (١٨px) وهو `INVISIBLE` في الخمسة كلهم — مساحة ميتة
                // بتدفع الأيقونة والليبل لتحت جوه البيضاوي. القياس على `th7`: الليبل خلص عند
                // ٢١١٤ والحد السفلي للبيضاوي ٢١١٨ — **٤px بس**، فالحروف كانت على الحدّ نفسه.
                // حشوة ٦dp فوق وتحت هي اللي بتحدد المسافة، والـlayout هو اللي بيحسبها.
                col.setPadding(0, (6 * d).toInt(), 0, (6 * d).toInt())
                col.addView(ImageView(this).apply {
                    setImageResource(item.second)
                    contentDescription = null
                    // ٢٧ ديسمبر ٢٠٢٦ — **الأيقونة ١٠dp، مقيسة من التصميم مش بالتخمين.**
                    // تصميم ٣٦ (`36-library-bf239d4d`، الخانة اليمين النشطة): الأيقونة ٢٩px
                    // والليبل ٢٢px والفرق بينهم ١٩px، والحدّ السفلي للخانة ٢٠px تحت الليبل.
                    // الـ١٨dp اللي كانت هنا طلعت ٤٩px — أكبر من التصميم بـ٢٠px.
                    layoutParams = LinearLayout.LayoutParams((10 * d).toInt(), (10 * d).toInt())
                })
                col.addView(TextView(this).apply {
                    text = item.first
                    // **قاعدة الشريط (قرار التصميم ٢٠٢٦-١٢-١٣ ٠٠:٢٩، بعد قياس ٨٤ رندر):**
                    // بيكبر مع نص المستخدم لحد ١٦٠٪ وبعد كده يقف، والبرواز يضيق تحت ٣٦٠dp،
                    // وسطر واحد (`nowrap`) — سطرين بارتفاع ١٦٤px مش شريط.
                    // القياس قبل الإصلاح: «المصحف» ٦١px في خانة ٥١px على ٣٢٠dp@١٦٠٪.
                    // **صيغة العرض (قرار التصميم ٢٠٢٦-١٢-١٣ ٠٠:٣٦):**
                    // min(10dp × fontScale, 0.036 × عرض الشريط بالـdp).
                    // الأساس ١٠dp فالشكل العادي ما بيتغيّرش، والسقف من عرض الشريط نفسه
                    // عشان يتحرك مع كثافة الشاشة. الرقم الحاكم هو الفايض (≥٦dp) مش الصيغة.
                    val scale = resources.configuration.fontScale
                    val barDp = resources.configuration.screenWidthDp.toFloat()
                    // ٢٧ ديسمبر ٢٠٢٦ — الأساس ٨٫٥dp مش ١٠: الليبل المقيس ٣١px في تصميم ٢٢px.
                    val labelDp = minOf(8.5f * scale, 0.036f * barDp)
                    setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, labelDp)
                    maxLines = 1
                    isSingleLine = true
                    val narrow = resources.configuration.screenWidthDp < 360
                    val inset = ((if (narrow) 2 else 4) * d).toInt()
                    setPadding(inset, (4 * d).toInt(), inset, 0)
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                    gravity = android.view.Gravity.CENTER
                })
                bar.addView(col)
                tabViews.add(col)
            }
            paintTabs(0)
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    private fun paintTabs(sel: Int) {
        try {
            if (tabViews.isEmpty()) return
            val old = false // تاب الأذكار بقى بنفس شكل بقية التابات: لا شريط أبيض استثنائي
            val bar = findViewById<LinearLayout>(R.id.mh_tabbar)
            // ٢٨ ديسمبر ٢٠٢٦ — **الشريط كحلي، والتاب النشط كحلي أفتح بحدّ ذهبي.**
            // القياس على المرجعين المعتمدين (`22-adhkar` و`tools-bed96ee2`): الشريط
            // `(11,19,37)`/`(10,15,30)`، والخلية النشطة `#1F3B6F` من x ٤٦٥ لـ٦١٤
            // بحدّ ذهبي ~٢px. كان اتغيّر لكريمي بغلطة مني — اترجع.
            bar.setBackgroundColor(if (old) android.graphics.Color.WHITE else 0xFF0B1322.toInt())
            tabViews.forEachIndexed { i, col ->
                col.isSelected = i == sel
                // ٢٣ ديسمبر ٢٠٢٦ — **التاب النشط: مربّع ذهبي، والأيقونة والنص بحبر غامق.**
                // كان `EMERALD` (أزرق #1E3A6E) جوّه حدّ ذهبي — وده اللازوردي اللي اتشال من
                // الثيم في `0f2ddd7` ورجع هنا من توكن تاني. قاعدة صاحب المشروع:
                // «كحلي الصفحة · كريمي الكروت · ذهبي الحدود · والتاب النشط في مربّع ذهبي».
                // ٢٦ ديسمبر ٢٠٢٦ — **التاب النشط ببرواز ذهبي رفيع، مش مربع ذهبي مليان**
                // (المرجع v20): خلفية شفافة على كحلي الشريط، حدّ ذهبي ١٫٥dp، والأيقونة
                // والنص بالذهبي — عشان يبان نشط من غير ما يبقى بقعة ذهبية.
                // ٢٧ ديسمبر ٢٠٢٦ — **التاب النشط أزرق #1F3B6F والأيقونة والنص كريمي**
                // (الورقة §15/§16: الأصل أزرق، والذهبي كان غلط في الورقة القديمة).
                val CREAM = 0xFFF8F1E0.toInt()
                // غير المفعّل #A9B0C4 (لوحة ٧٤)، والمفعّل كريمي على التعبئة الكحلية.
                val c = if (i == sel) CREAM else com.daftari.app.ui.design.DesignTokens.TAB_IDLE
                // ٢٦ ديسمبر ٢٠٢٦ — **الدايرة حوالين الأيقونة، مش مستطيل حوالين الخانة**
                // (المرجع home-v5: التاب النشط جوّه دايرة بهالة نور).
                // ٥ خلايا ليها حدود رفيعة، والنشطة مليانة أزرق — مش أيقونات حرّة.
                col.background = ContextCompat.getDrawable(this,
                    if (i == sel) R.drawable.bg_tab_cell_active else R.drawable.bg_tab_cell)
                // ٢٧ ديسمبر ٢٠٢٦ — الفهرسة رجعت من الأول: ٠ = الأيقونة · ١ = الاسم (القوس اتشال).
                (col.getChildAt(0) as? ImageView)?.background = null
                (col.getChildAt(0) as? ImageView)?.setColorFilter(c)
                (col.getChildAt(1) as? TextView)?.apply {
                    setTextColor(c)
                    typeface = if (old) android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD) else resources.getFont(R.font.cairo_bold)
                }
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    /** يظبط تاب الشريط السفلي على الشاشة المعروضة دلوقتي — نفس اللي بيحصل لما المستخدم يدوس تاب. */
    fun refreshTabHighlight() {
        try {
            val f = supportFragmentManager.findFragmentById(R.id.container)
            paintTabs(if (f == null) -1 else tabFor(f))
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    /**
     * تاب أي شاشة — بيتقرا من الباب اللي الشاشة بتعرضه، مش من ترتيب قديم.
     * `DoorFragment` بياخد تابها من الـargument بتاعها، فالعبادة والعلم بيفضلوا صح
     * حتى لو المستخدم وصلهم من «المزيد» بدل الشريط.
     */
    /**
     * للشاشات اللي بتتنقّل من `T.push` — تحديث الخرزة النشطة بعد الانتقال.
     * `tabFor` بتقرا `ToolScreen.parentTab` الأول، فالشاشة اللي بتقول تابها بتتغلب على الجدول.
     */
    /**
     * ٢٧ ديسمبر ٢٠٢٦ — **التاب بيفضل على اللي قبلها لما الشاشة تتفتح بمسار.**
     * `handleShortcut` كان بينادي `openUnit` وبس، فشاشة المكتبة اتفتحت والتاب المنوّر
     * «الرئيسية» — مقيس في لقطة `Lib:hub` (٥٢١٠٤٩٥١٩٦٨). النداء بعد ما الـcommit يخلص
     * (`post`) لأن `findFragmentById` قبل كده بيرجّع الشاشة القديمة.
     */
    private fun syncTabAfterOpen() {
        try {
            window.decorView.post { try { refreshTabHighlight() } catch (e: Throwable) { CrashGuard.log(e) } }
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    internal fun syncTabFor(f: Fragment) { try { val t = tabFor(f); if (t >= 0) paintTabs(t) } catch (e: Throwable) { CrashGuard.log(e) } }

    private fun tabFor(f: Fragment): Int {
        // الشاشة اللي بتقول تابها بنفسها بتتغلب على الجدول. الجدول تحتها للشاشات القديمة.
        (f as? com.daftari.app.tools.ToolScreen)?.parentTab?.let { if (it >= 0) return it }
        return tabForLegacy(f)
    }

    private fun tabForLegacy(f: Fragment): Int = when (f) {
        // ٢٨ ديسمبر ٢٠٢٦ — **المكتبة تحت «المزيد»** زي أدواتي: كانت بترجع الرئيسية
        // (تاب ٠) وهي مش من التابات الخمسة، فالتاب النشط كان بيكدب.
        is com.daftari.app.library.LibraryFragment -> 4
        is com.daftari.app.library.LibraryCatsScreen -> 4
        is com.daftari.app.ui.home.MoslayHomeFragment -> 0
        is com.daftari.app.ui.design.AstrolabePrayerPanel -> 0
        is com.daftari.app.ui.doors.DoorFragment -> when (f.arguments?.getString("door")) {
            "knowledge" -> 3
            "quran" -> 2
            "home" -> 0
            else -> 1
        }
        // المصحف تاب ١ · الأذكار تاب ٢ · السبحة تاب ٣ (بعد تسمية ٢١ ديسمبر).
        // ٢٤ ديسمبر ٢٠٢٦ — المراجع شاف مشغّل القرآن والتاب المنوّر «الرئيسية». الشاشة
        // مكانتش في الجدول خالص (بترجع -1)، و`openUnit` كان بيلمس التاب بس لو >= 0،
        // فالمربّع الذهبي بيفضل على تاب الشاشة اللي قبلها. الاتنين اتصلحوا.
        is com.daftari.app.quran.PlayerFragment -> 1
        // ٢٥ ديسمبر ٢٠٢٦ — **خطة الختمة مكانتش في الجدول خالص** (مقيس في لقطة
        // `KhatmaFragment`: التاب المنوّر كان «المصحف» جاي من الشاشة اللي قبلها).
        // الختمة جوّه باب القرآن وبتتفتح من شاشة التسميع (تاب ١)، فتابها المصحف.
        is com.daftari.app.quran.KhatmaFragment -> 1
        is com.daftari.app.quran.MushafFragment, is QuranFragment -> 1
        // ٢٥ ديسمبر ٢٠٢٦ — **`HifzFragment` مكانش في الجدول خالص.** التطبيق كان بينوّر
        // تاب لشاشة هو نفسه مش عارف تابها إيه (مقيس في `TAB_IDENTITY`: «مش مسجّلة»
        // والتاب المنوّر «المصحف»). الحفظ = حفظ القرآن ⇒ تاب القرآن. قرار الوالد.
        is com.daftari.app.hifz.HifzFragment -> 1
        is Adhkar2Screen, is com.daftari.app.ui.adhkar.AdhkarFragment -> 2
        is SabhaFragment -> 3
        is com.daftari.app.hifz.PracticeScreen -> 1
        // ٢٣ ديسمبر ٢٠٢٦ — التسميع (اليدوي والصوتي) جوّه باب القرآن، فتابه المصحف.
        // قبل كده كانا `-1` (مش تاب)، فالمربّع الذهبي كان بيفضل على «الرئيسية» —
        // والمراجع شاف ده في لقطة `TasmeeVoiceScreen`.
        is com.daftari.app.tasmee.TasmeeVoiceScreen, is com.daftari.app.tasmee.TasmeeScreen -> 1
        is DoorsGridFragment, is com.daftari.app.ui.misc.ReviewedMoreScreen,
        is com.daftari.app.ui.misc.MoreFragment,
        is com.daftari.app.ui.onboarding.TourFragment -> 4
        // ٢٤ ديسمبر ٢٠٢٦ — التاب كان بيكدب في ٣ شاشات: أي شاشة مش في الجدول بترجع -1،
        // و`openUnit` كان `if (t >= 0) paintTabs(t)` — يعني تاب الشاشة اللي قبلها بيفضل
        // منوّر. المراجع شاف المكتبة والتاب بيقول «السبحة» (اللي قبلها كان السبحة)،
        // والأذكار والتاب بيقول «الرئيسية». المجهولة بقت تطفي التاب بدل ما تكدب.
        is com.daftari.app.build.dhikr.DhikrDuaRoster,
        is com.daftari.app.build.dhikr.DhikrLovedOnes -> 2
        is com.daftari.app.library.LibraryFragment -> 4
        // ٢٤ ديسمبر ٢٠٢٦ — **قارئ الكتاب كان بيلمس «الرئيسية»** (مقيس في لقطة
        // `LibBook:aqida-tahawiyya`): الشاشة مش في الجدول، فكانت بترجع -1 والتاب
        // بيفضل على اللي قبلها. قارئ الكتاب جوّه المكتبة، فتابه «المزيد» (٤).
        // ١ يناير ٢٠٢٧ — **قارئ الكتاب شاشة كاملة مالها تاب** (قرار Main ٥:١٢ص).
        // كان مسجّل ٤ (المزيد) وده إعلان قديم مش مطابق للتصميم: الشاشة مالهاش شريط
        // سفلي، فحارس `tab_identity` كان بيطلب تاب مش موجود ويفشل الرن.
        // **ده تصحيح إعلان مش تخفيف للحارس** — الحارس نفسه ما اتلمسش، ولسه بيفشل
        // على أي شاشة تانية تابها غلط. `tabFor` مش مستخدم في تنقّل ولا back stack،
        // الاستخدام الوحيد `paintTabs(tabFor(f))` (اتأكدت من كل مواضع النداء).
        is com.daftari.app.library.BookReaderFragment -> -1
        is com.daftari.app.library.BooksListScreen,
        // ٢٧ ديسمبر ٢٠٢٦ — **المكتبة الحقيقية (مسار `Lib:hub`) اسمها في الكود
        // `LibScreenFragment`** (الملف اسمه LibraryHub.kt والكلاس جواه LibScreenFragment —
        // كتبت LibraryHub الأول والبناء الأحمر قال `Unresolved reference`). مكانتش في
        // الجدول خالص، فكانت بترجع -1 والتاب يفضل على اللي قبلها.
        is com.daftari.app.library.LibScreenFragment -> 4
        // ١ يناير ٢٠٢٧ — **الزكاة ليها تاب، والقرار من اللوحة مش من الكود** (Main ٨:٢٦ص).
        // لوحة ٨٤ (`board84-zakat-af1457bb.png`) بتوري شريط التابات السفلي ومضوّي فيه
        // **«المزيد»** (التاب الخامس) — زي المكتبة. كانت مش مسجّلة فبترجع -1، و«مش مسجّلة»
        // مش معناها «مالها تاب». القارئ مختلف: لوحته مفيهاش شريط تابات، فمسجّل -1 عن قصد.
        is com.daftari.app.ui.misc.ZakatFragment -> 4
        else -> -1
    }

    private fun selectTab(i: Int) {
        paintTabs(i)
        val f: Fragment = when (i) {
            0 -> com.daftari.app.ui.home.MoslayHomeFragment()                  // الرئيسية: دايرة الأبواب
            1 -> com.daftari.app.quran.MushafatCardsFragment()               // المصحف: كروت الروايات
            2 -> com.daftari.app.ui.adhkar.AdhkarFragment()                    // الأذكار
            3 -> com.daftari.app.ui.misc.SabhaFragment()                       // السبحة
            else -> com.daftari.app.ui.misc.ReviewedMoreScreen()               // المزيد
        }
        show(f)
    }

    /** يرجع للرئيسية بعد خطأ غير متوقع في شاشة */
    fun goHomeSafely() {
        if (isFinishing || isDestroyed) return
        try { supportFragmentManager.popBackStackImmediate(null, androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE) } catch (e: Throwable) { CrashGuard.log(e) }
        try {
            supportFragmentManager.beginTransaction().replace(R.id.container, com.daftari.app.ui.home.MoslayHomeFragment()).commitAllowingStateLoss()
        } catch (e: Throwable) { CrashGuard.log(e) }
    }
    fun openDayTab() { show(com.daftari.app.ui.home.MoslayHomeFragment()) }
    /** يفتح شاشة من اختصارات الرئيسية */
    fun openFragment(f: Fragment) { show(f) }

    /**
     * يفتح وحدة من الرئيسية: الشاشة تُضاف لمسار الرجوع، فالرجوع يرجّع للرئيسية
     * بدل ما يقفل التطبيق. مفيش تبويبات ولا تنقّل سفلي بعد قرار المستخدم.
     */
    fun openUnit(f: Fragment) {
        try {
            supportFragmentManager.findFragmentById(R.id.container)?.let { com.daftari.app.ui.design.ScrollKeeper.save(it) }
            supportFragmentManager.beginTransaction()
                .setTransition(androidx.fragment.app.FragmentTransaction.TRANSIT_FRAGMENT_FADE)
                .replace(R.id.container, f)
                .addToBackStack("unit")
                .commitAllowingStateLoss()
            // ٢٨ ديسمبر ٢٠٢٦ — تنفيذ فوري: اللقطة بتتاخد بعد ٦ ثواني، بس المعاملة اللي
            // بتتنفّذ في الـmain loop بعد ما الـintent يرجع مش مضمونة لو الـActivity اتغطّت.
            try { supportFragmentManager.executePendingTransactions() } catch (e: Throwable) { CrashGuard.log(e) }
            com.daftari.app.ui.design.ScrollKeeper.bind(f)
            // الشاشة اللي اتفتحت من بلاطة لازم تتحفظ كمان، عشان «يرجع لنفس الشاشة» يشتغل
            com.daftari.app.ui.design.NavMemo.remember(this, f)
            // ٢٤ ديسمبر ٢٠٢٦ — نفس عيب `openUnit` القديم: تاب الشاشة السابقة بيفضل منوّر
            // على شاشة مش مسجّلة. المجهولة بتطفي التاب (paintTabs(-1)) بدل ما تكدب.
            paintTabs(tabFor(f))
        } catch (e: Throwable) {
            CrashGuard.log(e)
            try { supportFragmentManager.beginTransaction().replace(R.id.container, f).addToBackStack("unit").commitAllowingStateLoss() } catch (e2: Throwable) { CrashGuard.log(e2) }
        }
    }
}
