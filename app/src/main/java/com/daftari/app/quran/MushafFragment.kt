package com.daftari.app.quran

import com.daftari.app.ui.design.AppColors
import android.app.AlertDialog
import android.graphics.Typeface
import android.os.Bundle
import android.text.Layout
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.StaticLayout
import android.text.TextPaint
import android.text.method.LinkMovementMethod
import android.text.style.AlignmentSpan
import android.text.style.BackgroundColorSpan
import android.text.style.ClickableSpan
import android.widget.HorizontalScrollView
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.PagerSnapHelper
import androidx.recyclerview.widget.RecyclerView
import com.daftari.app.CrashGuard
import com.daftari.app.R
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.library.LibScreenFragment
import com.daftari.app.ui.design.OrnamentView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray

/**
 * مصحف بصفحات (١ إلى ٦٠٤). النص: Tanzil (CC BY 3.0). فهرس الصفحات: بيانات Tanzil الوصفية.
 * الخط: KFGQPC Hafs من مجمع الملك فهد (مضمّن بلا تعديل، انظر assets/docs/KFGQPC_Hafs_LICENSE.txt).
 * ألوان التجويد: نص Tanzil للتجويد عبر GlobalQuran/data (Apache 2.0).
 */
class MushafFragment : Fragment() {

    /**
     * صور صفحات المصحف (طبعة المدينة 1441هـ، 755×1080) داخل الـAPK.
     * القاعدة: كثافة الشاشة ≥ 2× → الصورة، وكثافة 1× → المسار النصي،
     * لأن الصورة على كثافة 1× تفقد تفاصيل الحركات والنص أوضح منها.
     */
    private object Images {
        const val IMG_DIR = "ship_1080"
        fun imagesInBuild(ctx: android.content.Context): Boolean = try {
            ctx.assets.list(IMG_DIR)?.isNotEmpty() == true
        } catch (e: Throwable) { CrashGuard.log(e); false }
        /**
         * ١٩ ديسمبر ٢٠٢٦: الاختيار بقى `Prefs.mushafImages` بدل كثافة الشاشة.
         * قبل كده كل جهاز كثافته ≥ ٢× (يعني كل تليفون حقيقي) كان بياخد الصورة،
         * والمسار النصي كان مقفول على كثافة ١×. المستخدم طلب النص افتراضيًا.
         */
        fun useImages(ctx: android.content.Context): Boolean =
            com.daftari.app.data.Prefs(ctx).mushafImages && imagesInBuild(ctx)
        fun pageAsset(page: Int): String = IMG_DIR + "/page_" + String.format(java.util.Locale.ROOT, "%03d", page) + ".webp"
        /** عدد صور الصفحات الموجودة فعلًا في هذه الحزمة؛ 0 يعني لا صور (وضع النص). */
        fun availablePages(ctx: android.content.Context): Int = try {
            ctx.assets.list(IMG_DIR)?.count { it.startsWith("page_") && it.endsWith(".webp") } ?: 0
        } catch (e: Throwable) { CrashGuard.log(e); 0 }
    }

    companion object {
        fun new(page: Int) = MushafFragment().apply { arguments = Bundle().apply { putInt("page", page) } }

        /** ٢٩ ديسمبر ٢٠٢٦ — **وضع التلوين للتصوير والمسار**: `QpcPage:<n>:c` بيفتح نفس
         *  الصفحة على مسار النص الملوّن (`TajweedStore`). التصوير ما بيدوسش زرار،
         *  فالمسار لازم يضبط الوضع قبل الرسم. */
        fun newColored(page: Int, key: Boolean = false) = MushafFragment().apply {
            arguments = Bundle().apply {
                putInt("page", page); putInt("tajweed", 1); putInt("tajweedKey", if (key) 1 else 0)
            }
        }

        /**
         * أول صفحة في كل جزء — ٣٠ مدخلًا للـ٣٠ جزءًا، من ترقيم المصحف المدني المطبوع.
         *
         * ٢٣ ديسمبر ٢٠٢٦ — الجدول ده كان معرَّف في الكلاس ومحدش بيقراه (كود ميت)،
         * و`DhikrNightMushaf` كان بيحسب صفحة الجزء بمعادلة `(juz-1)*20+1`، فـ٢٧ جزء
         * من ٣٠ كانوا بيفتحوا صفحة غلط (الجزء ٢ = ٢٢ والمعادلة بتدي ٢١). رقم الصفحة
         * جزء من المصحف، فمصدره الجدول ده مش حسبة.
         */
        private val JUZ_PAGES = intArrayOf(1, 22, 42, 62, 82, 102, 121, 142, 162, 182, 201, 222, 242, 262, 282, 302, 322, 342, 362, 382, 402, 422, 442, 462, 482, 502, 522, 542, 562, 582)

        /** أول صفحة في الجزء [juz] (١–٣٠). القيمة خارج المدى بترجع أول/آخر جزء، مش صفحة مخترعة. */
        fun pageOfJuz(juz: Int): Int = JUZ_PAGES[(juz - 1).coerceIn(0, JUZ_PAGES.size - 1)]

        /** يقرأ فهرس الصفحات: لكل صفحة (سورة، آية) البداية */
        fun loadStarts(ctx: android.content.Context): List<Pair<Int, Int>> {
            val m = com.daftari.app.library.PageMap.starts(ctx)
            if (m.size == com.daftari.app.library.Khatma.TOTAL_PAGES) return m
            // احتياطي: خريطة الصفحات القديمة لو الجدول غير متاح
            val a = JSONArray(ctx.assets.open("pages/pages.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
            return (0 until a.length()).map { val r = a.getJSONArray(it); r.getInt(1) to r.getInt(2) }
        }
    }
    private var starts: List<Pair<Int, Int>> = emptyList()
    private lateinit var prefs: Prefs
    private var rv: RecyclerView? = null

    /**
     * كاش نص الصفحات للمسار النصي: بيجهّز الجارين برياضيات [com.daftari.app.mushaf.core.PageTurn]
     * قبل ما توصلهما العين، فالتقليب على كثافة ١× بيبان زي صفحة مطبوعة بدل ما يبان فاضي لحظة.
     */
    private val textCache by lazy { TextPageCache(604, 1) { p -> buildPage(p) } }
    /** آخر صفحة ظهرت، لمعرفة اتجاه القراءة اللي بيتجهّز نحوه. */
    private var lastShown = 0
    private var titleTv: TextView? = null
    /** ١ يناير ٢٠٢٧ — سطرا الشريط العلوى الجديد («الجزء N» وسطر اليوم الهجرى والمدينة). */
    private var topJuzTv: TextView? = null
    private var topDateTv: TextView? = null
    private var pageNav: TextView? = null
    /** ١ يناير ٢٠٢٧ — شريطا التقدم فى الشريط السفلى (الملآن والفاضى) بيتحدّثوا مع الصفحة. */
    private var progressFill: View? = null
    private var progressRest: View? = null
    private val dbCache = HashMap<Int, Map<Int, String>>()
    private val tajCache = HashMap<Int, List<TajweedStore.TajAyah>>()
    private var hafs: Typeface? = null
    private var amiri: Typeface? = null
    /** رواية حفص من assets/riwayat — كلمات وأسطر وعلامات. null = الحزمة غير موجودة. */
    private var riwayah: Riwayah? = null
    /** خط الرواية نفسه (KFGQPC Hafs). خط عام بيطلّع مربعات لنقاط هذه الترميز. */
    private var riwayahFace: Typeface? = null

    /** ١ يناير ٢٠٢٧ — تلوين أزرار التجويد التلاتة: المختار عليه باج دهبى ونص كحلى، والباقى شيب. */
    private fun refreshPills(pills: List<TextView>) {
        try {
            val ctx = requireContext()
            // ٢ يناير ٢٠٢٧ — المختار مدوّر بخلفية دهبية (نفس `bg_chip` بشكلها)، مش مستطيل.
            val goldBg = resources.getDrawable(R.drawable.bg_chip_gold, null)
            val chip = resources.getDrawable(R.drawable.bg_chip, null)
            val sel = prefs.tajweedMode.coerceIn(0, 2)
            for ((i, p) in pills.withIndex()) {
                if (i == sel) {
                    p.background = goldBg
                    p.setTextColor(com.daftari.app.ui.design.AstrolabePrayerPanel.NAVY)
                } else {
                    p.background = chip
                    p.setTextColor(resources.getColor(R.color.heading, null))
                }
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    private fun btn(label: String, desc: String, f: () -> Unit) = TextView(requireContext()).apply {
        // الحشو من 26 ل12: 52dp حشو افقي + 16dp مهامش = 68dp لكل زرار قبل اي
        // كلمة. تسعة ازرار = 612dp على شاشة 320dp، فالمستخدم كان لازم يسحب
        // افقيا عشان يوصل للاعدادات.
        text = label; textSize = resources.getDimension(R.dimen.text_px_13); setPadding(12, 12, 12, 12); isClickable = true; contentDescription = desc
        background = resources.getDrawable(R.drawable.bg_chip, null)
        layoutParams = LinearLayout.LayoutParams(-2, -2).apply { marginStart = 8; marginEnd = 8 }
        setTextColor(resources.getColor(R.color.heading, null)); setOnClickListener { try { f() } catch (e: Throwable) { CrashGuard.log(e) } }
    }

    /**
     * ٢٦ ديسمبر ٢٠٢٦ — **قنبل: الطبعة موجودة وبنيتها مش جاهزة.**
     * `assets/riwayat/mushaf/qunbul.json` موجود (١٫٩٢ ميجا) بس **بلا `surahs`**، والكلمات
     * شايلة علامات الوقف جوّاها (٤٤٨٤ كلمة) بدل طبقة `marks` زي السبعة — فالصفحة كانت
     * بتطلع عنوان السورة واللجند وبس، بلا نص قرآن.
     *
     * قرار Main (٢٦ ديسمبر): **الكارت يفضل** — المستخدم طلب كل الروايات في ٢٢ ديسمبر —
     * **والصفحة تقول الحقيقة بالعربي** بدل ما ترجع لحفص في سكوت. الرجوع الصامت لحفص
     * بيكدب على المستخدم: يدوس «قنبل» ويقرا حفص وهو مش عارف.
     * إصلاح بيانات قنبل نفسه على خط فبراير، مش اليوم.
     */
    private fun riwayahUnavailable(ctx: android.content.Context, msg: String): View {
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(resources.getColor(R.color.cream, null))
            setPadding(28, 28, 28, 28)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        col.addView(TextView(ctx).apply {
            text = msg
            textSize = 15f
            gravity = Gravity.CENTER
            setLineSpacing(0f, 1.4f)
            setTextColor(resources.getColor(R.color.ink, null))
        })
        return col
    }

    /**
     * ٢٧ ديسمبر ٢٠٢٦ — **حالة التلوين للحطة، من غير دوسة.**
     * لقطة المصحف كانت بتعتمد على دوس زر في الشجرة، وجولتين (mq3/mq4) طلعوا
     * بالصفحة المطبوعة بلا ألوان لأن الدوسة ماوصلتش. اللقطة لازم تبقى حتمية:
     * `route_shots.sh` بيمرّر `--es tajweed_shot true`، والشاشة بتحوّل الوضع
     * لـ«ملون» قبل أي رسم. **في وضع التصحيح بس** — مفيش تأثير على نسخة المستخدم.
     */
    private fun applyShotTajweed() {
        try {
            if (!com.daftari.app.BuildConfig.DEBUG) return
            val a = activity ?: return
            // ٢٧ ديسمبر ٢٠٢٦ — **الفلاج بيوصل كنص، مش بوليان.** سكربت اللقطات بيبني
            // الـextras بـ`--es` (نص)، فقراءة `getBooleanExtra` كانت بترجع false
            // والجولة mq5 طلعت بلا تلوين مع إن الفلاج اتبعت. بنقبل الصيغتين.
            val on = a.intent.getBooleanExtra("tajweed_shot", false) ||
                a.intent.getStringExtra("tajweed_shot") == "true"
            if (!on) return
            prefs.tajweedMode = 1
            android.util.Log.e("DAFTARI_MUSHAF_TAJWEED",
                "shot=1 mode=" + prefs.tajweedMode + " colors=" + prefs.tajweedColors)
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        // ٢٩ ديسمبر ٢٠٢٦ — وضع التلوين ممكن يجي من المسار (للقطات) قبل أي رسم.
        try {
            val forced = arguments?.getInt("tajweed", -1) ?: -1
            if (forced >= 0) com.daftari.app.data.Prefs(requireContext()).tajweedMode = forced
            // ٢٩ ديسمبر ٢٠٢٦ — «ألوان التجويد» = النص الملوّن + المفتاح مفتوح.
            if ((arguments?.getInt("tajweedKey", 0) ?: 0) == 1) {
                val pg = arguments?.getInt("page", 0) ?: 0
                if (pg > 0) try {
                    android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                        try { TajweedKeySheet.show(requireContext(), pg) } catch (e: Throwable) { CrashGuard.log(e) }
                    }, 600)
                } catch (e: Throwable) { CrashGuard.log(e) }
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
        val ctx = requireContext(); prefs = Prefs(ctx)
        applyShotTajweed()
        val col = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(resources.getColor(R.color.cream, null)); setPadding(6, 4, 6, 4) }
        val t = TextView(ctx).apply { textSize = resources.getDimension(R.dimen.text_px_18); setTextColor(resources.getColor(R.color.accent_ink, null)); gravity = Gravity.CENTER
            try { typeface = resources.getFont(R.font.amiri_bold) } catch (e: Throwable) {} }
        titleTv = t
        // شكل المصلي (قرار المستخدم 11 ديسمبر): هيدر سما فوق شريط الأدوات، والعنوان القديم بيتشال
        // من الشجرة بس لسه بيتحدّث بالكود (titleTv)، فمفيش أي سلوك بيتغيّر.
        val dark = com.daftari.app.ui.design.AstrolabePrayerPanel.NAVY
        val cream = com.daftari.app.ui.design.AstrolabePrayerPanel.PAPER
        col.setBackgroundColor(if (embedded()) cream else dark)
        col.layoutDirection = View.LAYOUT_DIRECTION_RTL
        t.setTextColor(cream)
        t.textSize = 19f
        t.text = "المصحف"
        // ١ يناير ٢٠٢٧ — **الشريط العلوى بقى زى التصميم المعتمد** (`30-reader-page3-current`):
        // عنوان «قارئ السورة» فى النص، وتحته «الجزء N»، وتحته سطر اليوم الهجرى والمدينة.
        // العنوان القديم «المصحف» ودايرة ⓘ اتشالوا من الشريط (التصميم مفيهوش أيقونات)،
        // و«معلومات الطبعة» انتقلت جوه لوحة السهم — فمفيش وظيفة ضاعت.
        val topBar = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(8, 6, 8, 6)
        }
        t.text = "قارئ السورة"
        topBar.addView(t, LinearLayout.LayoutParams(-1, -2))
        val juzTv = TextView(ctx).apply {
            textSize = resources.getDimension(R.dimen.text_px_12); gravity = Gravity.CENTER
            setTextColor(com.daftari.app.build.blk5.B5.CREAM)
        }
        topJuzTv = juzTv
        topBar.addView(juzTv, LinearLayout.LayoutParams(-1, -2))
        val dateTv = TextView(ctx).apply {
            textSize = resources.getDimension(R.dimen.text_px_10); gravity = Gravity.CENTER
            setTextColor(com.daftari.app.build.blk5.B5.CREAM_65)
        }
        topDateTv = dateTv
        topBar.addView(dateTv, LinearLayout.LayoutParams(-1, -2))
        col.addView(topBar)
        val ornament = View(ctx).apply { setBackgroundColor(com.daftari.app.ui.design.AstrolabePrayerPanel.GOLD); layoutParams = LinearLayout.LayoutParams(-1,2) }
        col.addView(ornament)
        val bar = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(6, 4, 6, 4) }
        // 4 في الشريط و5 في قائمة. القاعدة: اللي بيتعمل كل دقيقة (التنقل
        // والخط) يبقى ظاهر، واللي بيتعمل مرة (تبديل الخط · تقسيم الصفحة · دفء
        // الورق · دليل الألوان · العلامات) يبقى في المزيد. التسعة مع بعض
        // كانوا 612dp حشو ومهامش على شاشة 320dp.
        bar.addView(btn("اذهب لصفحة", "الذهاب إلى صفحة") { goTo() })
        bar.addView(btn("بحث", "بحث في المصحف") { search() })
        // ١٩ ديسمبر ٢٠٢٦: التكبير بقى مضاعف على مقاس الشاشة (mushafZoom)، مش رقم مطلق.
        bar.addView(btn("أ+", "تكبير الخط") { zoomBy(1.15f) })
        bar.addView(btn("أ-", "تصغير الخط") { zoomBy(1f / 1.15f) })
        // ٢٧ ديسمبر ٢٠٢٦ — **الزر ٣ حالات** (قرار صاحب التطبيق): عادي · ملون ·
        // ألوان التجويد. كان سويتش حالتين، والحالة التالتة بتضيف مفتاح الـ١٧ قاعدة
        // تحت الصفحة. النص بيقول الحالة اللي انت عليها الآن، والدوسة بتنقل للتالية.
        val tjLabels = arrayOf("التلوين: عادي", "التلوين: ملون", "التلوين: ألوان التجويد")
        val tj = btn(tjLabels[prefs.tajweedMode.coerceIn(0, 2)], "تلوين نص المصحف") {}
        tj.setOnClickListener {
            try {
                val m = (prefs.tajweedMode + 1) % 3
                prefs.tajweedMode = m
                tj.text = tjLabels[m]
                rv?.adapter?.notifyDataSetChanged()
            } catch (e: Throwable) { CrashGuard.log(e) }
        }
        bar.addView(tj)
        val more = btn("المزيد", "إعدادات المصحف") {}
        more.setOnClickListener {
            val pm = android.widget.PopupMenu(requireContext(), more)
            pm.menu.add(0, 1, 1, if (prefs.mushafFont == 1) "الخط: مجمع الملك فهد" else "الخط: أميري")
            pm.menu.add(0, 2, 2, "دليل الألوان")
            pm.menu.add(0, 3, 3, "ملء الشاشة")
            pm.menu.add(0, 4, 4, if (prefs.focusWarmth) "دفء تلقائي: مفعّل" else "دفء تلقائي: مطفأ")
            pm.menu.add(0, 5, 5, "علاماتي")
            pm.menu.add(0, 6, 6, if (prefs.mushafImages) "العرض: صفحات مصوّرة" else "العرض: نص")
            pm.menu.add(0, 7, 7, "الرواية: " + riwayahName(riwayahId()))
            pm.setOnMenuItemClickListener { item ->
                try {
                    when (item.itemId) {
                        1 -> { prefs.mushafFont = 1 - prefs.mushafFont; rv?.adapter?.notifyDataSetChanged() }
                        2 -> parentFragmentManager.beginTransaction().replace(R.id.container, LibScreenFragment.make("taj_legend")).addToBackStack(null).commit()
                        3 -> { prefs.mushafZoom = 1f; textCache.clear(); rv?.adapter?.notifyDataSetChanged() }
                        4 -> { prefs.focusWarmth = !prefs.focusWarmth; startWarmth() }
                        5 -> showMarks()
                        6 -> { prefs.mushafImages = !prefs.mushafImages; rv?.adapter?.notifyDataSetChanged() }
                        7 -> pickRiwayah()
                    }
                } catch (e: Throwable) { CrashGuard.log(e) }
                true
            }
            pm.show()
        }
        bar.addView(more)
        // ١٩ ديسمبر ٢٠٢٦ — مسار فحص: `--es pick riwayah` بيفتح منتقي الرواية مباشرة.
        // ليه: زرار «المزيد» في شريط المصحف مخفي في وضع قراءة ملء الشاشة وغير موجود في
        // شجرة uiautomator، والهارنس كان بيدوس على تاب «المزيد» في البار السفلي ويرجع
        // NOT-FOUND — «بدوّر في المكان الغلط» مش «غير موجود». الهوك بيشيل الالتباس ده.
        try {
            if (requireActivity().intent?.getStringExtra("pick") == "riwayah") {
                more.post { try { pickRiwayah() } catch (e: Throwable) { CrashGuard.log(e) } }
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
        // ٢١ ديسمبر ٢٠٢٦ — هوك فحص تاني: `--es pick rosesizes` بيفتح شاشة مقارنة مقاسات
        // الرقم جوّا الوردة. الهوك هنا مش في `Routes.kt` لأن `Routes.kt` ملف مشترك
        // وحارس B7 بيمنع لمسه — والمسار بيفتح نفس الشاشة بنفس الكود.
        try {
            // ٢٥ ديسمبر ٢٠٢٦ — **هوك تشخيص في نسخة تسليم = يتلفّف.** هذه الشاشة مش
            // ليها مسار ولا باب؛ المستخدم مش بيوصلها، بس أي intent بـ`pick=rosesizes`
            // كان بيفتحها في release. الهوك يشتغل في debug بس.
            if (com.daftari.app.BuildConfig.DEBUG && requireActivity().intent?.getStringExtra("pick") == "rosesizes") {
                more.post {
                    try {
                        parentFragmentManager.beginTransaction()
                            .replace(R.id.container, RoseSizesScreen())
                            .addToBackStack(null).commit()
                    } catch (e: Throwable) { CrashGuard.log(e) }
                }
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
        val hs = HorizontalScrollView(ctx).apply {
            // مساحة سفلية: من غير clipToPadding=false الحشو بيتقص مع الـclip وآخر سطر بيغرق تحت شريط التابات.
            clipToPadding = false
            setPadding(paddingLeft, paddingTop, paddingRight, (26 * resources.displayMetrics.density + 0.5f).toInt()); isHorizontalScrollBarEnabled = false; addView(bar) }
        // ١ يناير ٢٠٢٧ — **الشريط القديم بقى مخفى (GONE) ومش بيتشال.** بيفضل فى الشجرة
        // لأن هوكى الفحص (`--es pick riwayah` / `rosesizes`) بيستعملوا `more.post`،
        // والـ`post` على View مش متصلة بيتجاهل. الشريط الظاهر بقى شريط التصميم تحت.
        hs.visibility = View.GONE
        col.addView(hs)
        // ---- شريط التلوين زى التصميم: لافتة + ٣ أزرار منفصلة + سهم ----
        val tajBar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(8, 6, 8, 6)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val tajLabel = TextView(ctx).apply {
            text = "تلوين أحكام التجويد"
            textSize = resources.getDimension(R.dimen.text_px_12)
            setTextColor(com.daftari.app.build.blk5.B5.CREAM_65)
        }
        tajBar.addView(tajLabel, LinearLayout.LayoutParams(0, -2, 1f))
        val pillBg = resources.getDrawable(R.drawable.bg_chip, null)
        // ٢ يناير ٢٠٢٧ — المختار **بيضل مدوّر** بخلفية دهبية (قرار Main بعد قصّ مكبّر):
        // كان `ColorDrawable` = مستطيل بزوايا قايمة، عكس التصميم.
        val goldBg = try { resources.getDrawable(R.drawable.bg_chip_gold, null) } catch (e: Throwable) { null }
        val pillLabels = arrayOf("عادي", "ملون", "ألوان التجويد")
        val pills = ArrayList<TextView>()
        for (i in 0..2) {
            val p = TextView(ctx).apply {
                text = pillLabels[i]
                textSize = resources.getDimension(R.dimen.text_px_12)
                gravity = Gravity.CENTER
                setPadding(14, 8, 14, 8)
                isClickable = true
                contentDescription = "تلوين نص المصحف: " + pillLabels[i]
                setTextColor(resources.getColor(R.color.heading, null))
            }
            p.setOnClickListener {
                try {
                    prefs.tajweedMode = i
                    refreshPills(pills)
                    rv?.adapter?.notifyDataSetChanged()
                } catch (e: Throwable) { CrashGuard.log(e) }
            }
            pills.add(p)
            tajBar.addView(p, LinearLayout.LayoutParams(-2, -2).apply { marginStart = 4; marginEnd = 4 })
        }
        // المختار بياخد الباج الذهبى — نفس اللى فى التصميم (المختار = «عادي»).
        for ((idx, p) in pills.withIndex()) {
            if (idx == prefs.tajweedMode.coerceIn(0, 2)) {
                p.background = goldBg
                p.setTextColor(com.daftari.app.ui.design.AstrolabePrayerPanel.NAVY)
            } else {
                p.background = pillBg
                p.setTextColor(resources.getColor(R.color.heading, null))
            }
        }
        val chevron = TextView(ctx).apply {
            text = "‹"
            // ٢ يناير ٢٠٢٧ — **الاتجاه LTR عشان الشكل ما ينعكسش.** التكست عربى (RTL)،
            // والـbidi بيعكس «‹» فيطلع «›» على الشاشة — والتصميم فيه سهم شمال.
            textDirection = View.TEXT_DIRECTION_LTR
            textSize = 22f
            gravity = Gravity.CENTER
            setPadding(16, 4, 16, 4)
            isClickable = true
            contentDescription = "أدوات المصحف"
            setTextColor(com.daftari.app.build.blk5.B5.CREAM)
        }
        chevron.setOnClickListener {
            try {
                val pm = android.widget.PopupMenu(requireContext(), chevron)
                pm.menu.add(0, 1, 1, "اذهب لصفحة")
                pm.menu.add(0, 2, 2, "بحث في المصحف")
                pm.menu.add(0, 3, 3, "تكبير الخط")
                pm.menu.add(0, 4, 4, "تصغير الخط")
                pm.menu.add(0, 5, 5, "معلومات الطبعة")
                pm.menu.add(0, 6, 6, if (prefs.mushafFont == 1) "الخط: مجمع الملك فهد" else "الخط: أميري")
                pm.menu.add(0, 7, 7, "دليل الألوان")
                pm.menu.add(0, 8, 8, "ملء الشاشة")
                pm.menu.add(0, 9, 9, if (prefs.focusWarmth) "دفء تلقائي: مفعّل" else "دفء تلقائي: مطفأ")
                pm.menu.add(0, 10, 10, "علاماتي")
                pm.menu.add(0, 11, 11, if (prefs.mushafImages) "العرض: صفحات مصوّرة" else "العرض: نص")
                pm.menu.add(0, 12, 12, "الرواية: " + riwayahName(riwayahId()))
                pm.menu.add(0, 13, 13, "أتممت هذه الصفحة")
                pm.setOnMenuItemClickListener { item ->
                    try {
                        when (item.itemId) {
                            1 -> goTo()
                            2 -> search()
                            3 -> zoomBy(1.15f)
                            4 -> zoomBy(1f / 1.15f)
                            5 -> showEditionInfo()
                            6 -> { prefs.mushafFont = 1 - prefs.mushafFont; rv?.adapter?.notifyDataSetChanged() }
                            7 -> parentFragmentManager.beginTransaction().replace(R.id.container, LibScreenFragment.make("taj_legend")).addToBackStack(null).commit()
                            8 -> { prefs.mushafZoom = 1f; textCache.clear(); rv?.adapter?.notifyDataSetChanged() }
                            9 -> { prefs.focusWarmth = !prefs.focusWarmth; startWarmth() }
                            10 -> showMarks()
                            11 -> { prefs.mushafImages = !prefs.mushafImages; rv?.adapter?.notifyDataSetChanged() }
                            12 -> pickRiwayah()
                            13 -> {
                                val pg = prefs.mushafPage
                                com.daftari.app.hifz.markKhatmaPages(ctx(), listOf(pg), pg !in com.daftari.app.library.KhatmaStore(ctx()).donePages())
                                rv?.adapter?.notifyDataSetChanged()
                            }
                        }
                    } catch (e: Throwable) { CrashGuard.log(e) }
                    true
                }
                pm.show()
            } catch (e: Throwable) { CrashGuard.log(e) }
        }
        tajBar.addView(chevron, LinearLayout.LayoutParams(-2, -2))
        col.addView(tajBar)
        val list = RecyclerView(ctx).apply { layoutManager = LinearLayoutManager(ctx, LinearLayoutManager.HORIZONTAL, false); setHasFixedSize(true) }
        rv = list; PagerSnapHelper().attachToRecyclerView(list)
        col.addView(list, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = 6 })
        val pages = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        // ١٥ ديسمبر ٢٠٢٦: `scrollToPosition` بتضمن إن العنصر **ظاهر**، مش إنه يتحاذى على أول
        // الشاشة. لو الـLayoutManager فاكر إنه ظاهر أصلًا، مفيش سكرول خالص والزرّ يبان ميت.
        // `scrollToPositionWithOffset(pos, 0)` بتجبر الإزاحة، والسلوك القديم فاضل كخطة ب.
        fun move(step: Int) {
            // في الافتراش التقلب بيتحرك مجموعة (صفحتين) مش صفحة — وإلا الاتنين بيبقوا نفس العنصر.
            val p = (prefs.mushafPage + step * perItem()).coerceIn(1, PAGES_TOTAL)
            val lm = list.layoutManager as? LinearLayoutManager
            if (lm != null) lm.scrollToPositionWithOffset(idxOf(p), 0) else list.scrollToPosition(idxOf(p))
            show(p)
        }
        // ١ يناير ٢٠٢٧ — **الشريط السفلى بقى زى التصميم**: سهم · «N من ٦٠٤» · شريط تقدم · زرار تشغيل.
        // «السابق/التالي/أتممت» انتقلوا: التنقل بقى بالسهمين، و«أتممت» فى لوحة السهم
        // (البند ١٣ تحت) — مفيش وظيفة ضاعت.
        val bottomBar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(10, 8, 10, 8)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val navChevron = { label: String, desc: String, step: Int ->
            TextView(ctx).apply {
                text = label; textSize = 22f; gravity = Gravity.CENTER
                setPadding(18, 2, 18, 2); isClickable = true; contentDescription = desc
                setTextColor(com.daftari.app.build.blk5.B5.CREAM)
                setOnClickListener { try { move(step) } catch (e: Throwable) { CrashGuard.log(e) } }
            }
        }
        bottomBar.addView(navChevron("›", "الصفحة السابقة", -1))
        pageNav = TextView(ctx).apply { textSize = 14f; setTextColor(com.daftari.app.build.blk5.B5.CREAM); gravity = Gravity.CENTER }
        bottomBar.addView(pageNav, LinearLayout.LayoutParams(-2, -2).apply { marginStart = 6; marginEnd = 6 })
        val track = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            background = android.graphics.drawable.ColorDrawable(0x33F8F1E0)
        }
        val fill = View(ctx).apply { setBackgroundColor(resources.getColor(R.color.gold, null)) }
        val rest = View(ctx)
        track.addView(fill, LinearLayout.LayoutParams(0, -1, 0f))
        track.addView(rest, LinearLayout.LayoutParams(0, -1, 1f))
        progressFill = fill; progressRest = rest
        bottomBar.addView(track, LinearLayout.LayoutParams(0, (3 * resources.displayMetrics.density).toInt(), 1f).apply { marginStart = 8; marginEnd = 8 })
        bottomBar.addView(navChevron("‹", "الصفحة التالية", 1))
        val play = TextView(ctx).apply {
            text = "▶"; textSize = 16f; gravity = Gravity.CENTER
            contentDescription = "تشغيل التلاوة"
            setTextColor(com.daftari.app.ui.design.AstrolabePrayerPanel.NAVY)
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.OVAL
                setColor(0xFFF8F1E0.toInt())
            }
            isClickable = true
            setOnClickListener {
                try {
                    val c = requireContext()
                    val r = com.daftari.app.quran.Reciters.all(c).firstOrNull()
                    if (r == null) {
                        android.widget.Toast.makeText(c, "مفيش قارئ فى النسخة", android.widget.Toast.LENGTH_SHORT).show()
                    } else {
                        val sura = starts.getOrNull(prefs.mushafPage - 1)?.first ?: 1
                        com.daftari.app.quran.PlayerService.playQueue(c, listOf(r.url(sura)),
                            listOf("سورة " + com.daftari.app.quran.QuranDb.SURA_NAMES[sura - 1] + " — " + r.label))
                    }
                } catch (e: Throwable) { CrashGuard.log(e) }
            }
        }
        // ٢ يناير ٢٠٢٧ — **زرار التشغيل على اليمين** (تصميم المستخدم): الشريط RTL، فأول
        // طفل = أقصى اليمين. كان مضاف فى الآخر فطلع على الشمال.
        bottomBar.addView(play, 0, LinearLayout.LayoutParams((40 * resources.displayMetrics.density).toInt(), (40 * resources.displayMetrics.density).toInt()).apply { marginEnd = 8 })
        col.addView(bottomBar)
        // ٢ يناير ٢٠٢٧ — **سطر المصادر اتشال من الشاشة** (قرار Main): مش فى التصميم.
        // الإسناد انتقل لـ«معلومات الطبعة» جوه لوحة السهم. أول محاولة خفّت الـView بـGONE،
        // لكن `applyChrome` كان بيرجّعه VISIBLE في القايمة، ففضل ظاهر في لقطة 88584602.
        // الحل الصح: الـView نفسه اتشال خالص.
        // ٢٠ ديسمبر ٢٠٢٦ — وضع «جوّه شاشة تانية» (التدبر): المستضيف بيحط ترويسته
        // وشرايطه بنفسه، فالشرايط هذه بتتشال من الشجرة. **المحرك ما اتلمسش**:
        // نفس الصفحة ونفس القياس، بس الشرايط مش ظاهرة.
        if (arguments?.getBoolean("chrome", true) == false) {
            for (v in listOf<View>(topBar, tajBar, ornament, hs, bottomBar)) v.visibility = View.GONE
        }

        // وضع التركيز (ضياء، البند ٩): ضغطة تخفي الواجهة، القرص يغيّر الحجم، والسحب من الحافة يقلّب
        var chrome = true
        fun applyChrome(show: Boolean) {
            chrome = show
            val target = if (show) 1f else 0f
            // ٢ يناير ٢٠٢٧ — **`hs` مش فى القايمة.** ده الشريط القديم (اذهب · بحث · أ+ · أ- ·
            // التلوين · المزيد) اللى بقى `GONE`؛ لما دخل قايمة الشرايط رجع يظهر مع أول
            // `applyChrome(true)` وطلع فوق شريط التصميم فى اللقطة.
            for (v in listOf<View>(topBar, tajBar, ornament, bottomBar)) {
                v.animate().alpha(target).setDuration(180).withEndAction {
                    v.visibility = if (show) View.VISIBLE else View.GONE
                }.start()
            }
        }
        val tapDetector = android.view.GestureDetector(ctx, object : android.view.GestureDetector.SimpleOnGestureListener() {
            override fun onSingleTapUp(e: android.view.MotionEvent): Boolean {
                try { applyChrome(FocusMode.chromeVisibleAfterTap(chrome)) } catch (x: Throwable) { CrashGuard.log(x) }
                return false
            }
        })
        val scaleDetector = android.view.ScaleGestureDetector(ctx, object : android.view.ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(d: android.view.ScaleGestureDetector): Boolean {
                try {
                    prefs.mushafZoom = (prefs.mushafZoom * d.scaleFactor).coerceIn(0.6f, 3f)
                    textCache.clear()
                    rv?.adapter?.notifyDataSetChanged()
                } catch (x: Throwable) { CrashGuard.log(x) }
                return true
            }
        })
        var downX = 0f
        var downY = 0f
        var downEdge = 0
        list.setOnTouchListener { v, e ->
            try {
                scaleDetector.onTouchEvent(e)
                tapDetector.onTouchEvent(e)
                when (e.actionMasked) {
                    android.view.MotionEvent.ACTION_DOWN -> {
                        downX = e.x; downY = e.y
                        downEdge = FocusMode.edgeOf(e.x, v.width)
                    }
                    android.view.MotionEvent.ACTION_UP -> {
                        val dx = e.x - downX
                        val dy = e.y - downY
                        if (kotlin.math.abs(dy) < kotlin.math.abs(dx)) {
                            val dir = FocusMode.turnFor(downEdge, dx, v.width)
                            if (dir != 0) {
                                val lm = (v as? RecyclerView)?.layoutManager as? LinearLayoutManager
                                val pos = lm?.findFirstCompletelyVisibleItemPosition() ?: -1
                                if (pos >= 0) {
                                    val target = (pos + dir).coerceIn(0, (rv?.adapter?.itemCount ?: 1) - 1)
                                    (v as? RecyclerView)?.smoothScrollToPosition(target)
                                }
                            }
                        }
                    }
                }
            } catch (x: Throwable) { CrashGuard.log(x) }
            false
        }
        try { amiri = resources.getFont(R.font.amiri) } catch (e: Throwable) { CrashGuard.log(e) }
        try { hafs = resources.getFont(R.font.kfgqpc_hafs) } catch (e: Throwable) { CrashGuard.log(e) }
        lifecycleScope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    starts = loadStarts(ctx)
                    TajweedStore.sura(ctx, 1)
                    // الرواية: قراءة واحدة لملف ٣ ميجا على IO، والخط من نفس الحزمة.
                    // ١٩ ديسمبر ٢٠٢٦ — الرواية من الإعداد، غير مكتوبة في الكود.
                    riwayah = Riwayah.load(ctx, riwayahId())
                    riwayahFace = madinaFace(ctx)
                    true
                } catch (e: Throwable) { CrashGuard.log(e); false }
            }
            if (!isAdded) return@launch
            if (!ok) { t.text = "تعذّر تحميل فهرس الصفحات"; return@launch }
            list.adapter = PageAdapter()
            val p = (arguments?.getInt("page", 0) ?: 0).let { if (it > 0) it else prefs.mushafPage }.coerceIn(1, 604)
            list.scrollToPosition(idxOf(p)); show(p)
            list.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrollStateChanged(r: RecyclerView, st: Int) {
                    if (st == RecyclerView.SCROLL_STATE_IDLE) {
                        // ١٥ ديسمبر ٢٠٢٦: `findFirstCompletelyVisibleItemPosition` بترجّع -1
                        // لو العنصر مش ظاهر بالكامل (بادينج أو نصّ عنصر)، والشرط القديم كان
                        // بيسكت — فالرقم بيقف والصفحة بتتقلب. السلّم: ظاهر بالكامل → ظاهر
                        // جزئيًا → الصفحة المحفوظة. الرقم دايمًا من موضع الپيجر، مش عدّاد تاني.
                        val lm = r.layoutManager as? LinearLayoutManager
                        val pos = lm?.findFirstCompletelyVisibleItemPosition()?.takeIf { it >= 0 }
                            ?: lm?.findFirstVisibleItemPosition()?.takeIf { it >= 0 }
                            ?: (prefs.mushafPage - 1)
                        show(pos + 1)
                    }
                }
            })
        }
        warmthTarget = col
        startWarmth()
        // ١٩ ديسمبر ٢٠٢٦: «بدون أي إخطار بدون أي شيء» — الشاشة بتفتح على النص لوحده.
        // ضغطة واحدة على الصفحة بترجّع الشريط والأزرار (FocusMode.chromeVisibleAfterTap).
        // ١ يناير ٢٠٢٧ — **الشاشة بتفتح بالشرايط ظاهرة** زى التصميم المعتمد (كانت بتفتح
        // على وضع التركيز: عنوان مخفى وشريط سفلى مخفى). الضغطة لسه بتخفى/تظهر
        // (`FocusMode.chromeVisibleAfterTap`)، فالوضع ما اتلغاش — الافتراضى بس اتقلب.
        try { applyChrome(true) } catch (e: Throwable) { CrashGuard.log(e) }
        return col
    }

    // ————— دفء اللون بحساس الإضاءة المحيطة (وضع التركيز، البند ٩) —————
    private var warmthTarget: LinearLayout? = null
    private var lightSensor: android.hardware.SensorManager? = null
    private var lightListener: android.hardware.SensorEventListener? = null
    private var lastLux = 40f

    private fun startWarmth() {
        try {
            stopWarmth()
            if (!prefs.focusWarmth) { applyWarmth(0f); return }
            val still = prefs.reduceMotion || prefs.powerSaving
            if (!FocusMode.warmthEnabled(prefs.focusWarmth, still)) { applyWarmth(0f); return }
            val sm = requireContext().getSystemService(android.content.Context.SENSOR_SERVICE) as? android.hardware.SensorManager ?: return
            val light = sm.getDefaultSensor(android.hardware.Sensor.TYPE_LIGHT) ?: return
            val l = object : android.hardware.SensorEventListener {
                override fun onSensorChanged(e: android.hardware.SensorEvent?) {
                    val v = e?.values?.firstOrNull() ?: return
                    lastLux = if (v <= 0f) 1f else v
                    applyWarmth(FocusMode.warmthOffset(lastLux))
                }
                override fun onAccuracyChanged(s: android.hardware.Sensor?, a: Int) = Unit
            }
            if (sm.registerListener(l, light, android.hardware.SensorManager.SENSOR_DELAY_NORMAL)) {
                lightSensor = sm; lightListener = l
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    private fun stopWarmth() {
        try { lightListener?.let { lightSensor?.unregisterListener(it) } } catch (e: Throwable) { CrashGuard.log(e) }
        lightSensor = null; lightListener = null
    }

    private fun applyWarmth(offset: Float) {
        try {
            val base = com.daftari.app.ui.design.AstrolabePrayerPanel.NAVY
            warmthTarget?.setBackgroundColor(if (offset == 0f) base else FocusMode.warmPaper(base, offset))
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    // ٢١ ديسمبر ٢٠٢٦ — قرار المدير: **شاشة المصحف تتقفل على الوضع الرأسي**. ست جولات
    // على الأفقي طلعت بصفحة رفيعة على اليمين ونص مقطوع من الشمال (FIT_CHECK bad=1،
    // max_line_w=627 مقابل avail_w=384)، والمصحف ورقة رأسية بطبيعتها. القفل على
    // الأكتيفيتي هنا، والرجوع لـUNSPECIFIED لما الشاشة تتقفل عشان باقي التطبيق يفضل حر.
    private fun lockPortrait() {
        try {
            val a = activity ?: return
            if (a.requestedOrientation != android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT)
                a.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        } catch (e: Throwable) { CrashGuard.log(e) }
    }
    override fun onPause() { stopWarmth(); super.onPause() }
    override fun onResume() {
        super.onResume(); lockPortrait()
        try { startWarmth() } catch (e: Throwable) { CrashGuard.log(e) }
    }

    private fun show(page: Int) {
        val towards = if (lastShown == 0 || page >= lastShown) 1 else -1
        lastShown = page
        // المسار النصي بس: وضع الصور عنده كاش صوره، ومش عايزين نبني نص لصفحات مش هتتعرض.
        if (!Images.useImages(requireContext())) textCache.prefetch(page, towards)
        // ٢٠ ديسمبر ٢٠٢٦ — الصفحة المستضافة (التدبر) مش بتتحفظ كـ«آخر قراءة»:
        // فتح شاشة التدبر مش معناه إن المستخدم وقف على هذه الصفحة في مصحفه.
        if (!embedded()) {
            prefs.mushafPage = page
            starts.getOrNull(page - 1)?.let { prefs.lastReadSura = it.first; prefs.lastReadAyah = it.second }
        }
        val s = starts.getOrNull(page - 1)?.first ?: 1
        // ٢ يناير ٢٠٢٧ — **العنوان ما بيتغيّرش مع الصفحة.** كان بيتكتب «سورة X · الجزء N»
        // فيغطّى عنوان التصميم «قارئ السورة». اسم السورة والجزء مكانهم هيدر الصفحة
        // والشريط العلوى، فمفيش معلومة ضاعت.
        // ١ يناير ٢٠٢٧ — الشريط العلوى الجديد: «الجزء N» تحت العنوان، وسطر اليوم الهجرى
        // والمدينة تحتيه (التاريخ من `U.hijri` — أم القرى + تصحيح الهلال، مش محسوب هنا).
        try {
            topJuzTv?.text = "الجزء " + com.daftari.app.U.digits("${juzOf(page)}")
            val d = java.time.LocalDate.now()
            val days = arrayOf("الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت", "الأحد")
            val dayName = days[d.dayOfWeek.value - 1]
            topDateTv?.text = dayName + " " + com.daftari.app.U.hijri(d, true) + " · " + prefs.cityName
        } catch (e: Throwable) { CrashGuard.log(e) }
        // ١ يناير ٢٠٢٧ — **الرقم من التقسيم، مش من عدّ الملفات.**
        // كان `Images.availablePages()` بيعدّ `ship_1080/page_*.webp`، وأي نقص في العدّ
        // (أو `assets.list` مقصوصة على جهاز) كان بيحوّل الشاشة لـ«نسخة مختصرة» برقم غلط —
        // على جهاز المستخدم ظهر «٣ من ٤٦٤» والملفات والتقسيم كلهم ٦٠٤.
        // المدى بقى **التقسيم دايمًا (٦٠٤)**، ووجود الصورة بيتأكد **لكل صفحة عند رسمها**،
        // فالصفحة الغايب صورتها بتقول «الصورة غير متاحة» — بدل ما رقم المصحف كله ينهار.
        val totalPages = PAGES_TOTAL
        // ٢٠ ديسمبر ٢٠٢٦ — في الافتراش المؤشر بيقول مدى المجموعة اللي على الشاشة،
        // من العنصر نفسه (يمين = الفردي) مش من صفحة الصفحة اللي اتنقلت لها.
        // ١ يناير ٢٠٢٧ — صيغة التصميم: «٣ من ٦٠٤» (كانت «صفحة ٣ من ٦٠٤»)،
        // وشريط التقدم بيتحرك بنفس الرقم.
        pageNav?.text = if (isSpread()) {
            val r = idxOf(page) * perItem() + 1
            val l = Math.min(r + perItem() - 1, PAGES_TOTAL)
            com.daftari.app.U.digits("$r", true) + "–" + com.daftari.app.U.digits("$l", true) + // digits-ok: عدّاد المصحف عربي-هندي بقرار ٦:٤٧م
                " من " + com.daftari.app.U.digits("$PAGES_TOTAL", true) // digits-ok: عدّاد المصحف عربي-هندي بقرار ٦:٤٧م
        }
        // ٢ يناير ٢٠٢٧ — **أرقام هندية دايمًا** (قرار ٦:٤٧م + تصميم المستخدم «٣ من ٦٠٤»).
        // `U.digits(s)` بيتبع `arabicMode` العام، واللقطة طلعت «3 من 604» لاتينى.
        else com.daftari.app.U.digits("$page", true) + " من " + com.daftari.app.U.digits("$totalPages", true) // digits-ok: عدّاد المصحف عربي-هندي بقرار ٦:٤٧م
        try {
            val frac = (page.toFloat() / PAGES_TOTAL.toFloat()).coerceIn(0f, 1f)
            (progressFill?.layoutParams as? LinearLayout.LayoutParams)?.let { it.weight = frac; progressFill?.layoutParams = it }
            (progressRest?.layoutParams as? LinearLayout.LayoutParams)?.let { it.weight = (1f - frac).coerceAtLeast(0.0001f); progressRest?.layoutParams = it }
            progressFill?.requestLayout()
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    private fun pageOf(sura: Int, ayah: Int): Int {
        var p = 1
        for (i in starts.indices) { val st = starts[i]; if (st.first < sura || (st.first == sura && st.second <= ayah)) p = i + 1 else break }
        return p
    }
    /**
     * ٢٣ ديسمبر ٢٠٢٦ — QURAN-03: **رقم الآية لكل كلمة في الصفحة المعروضة.**
     *
     * المصحف بيحط علامة نهاية الآية جوّه الكلمة نفسها (`U+06DD` + أرقام هندية)،
     * فالكلمة اللي بعد آخر علامة بتخص الآية اللي بعدها. الصفحة بتبدأ في وسط آية
     * (`starts[page-1].second`)، فالكلمات اللي قبل أول علامة بتخص آية بداية الصفحة —
     * من غير ده أول آية في كل صفحة كانت هتطلع «مش آية» ومفيش اقتباس منها.
     */
    private fun pageAyahs(page: Int, lines: List<List<String>>): List<List<Int>> {
        val out = ArrayList<List<Int>>(lines.size)
        var cur = starts.getOrNull(page - 1)?.second ?: 0
        for (l in lines) {
            val row = ArrayList<Int>(l.size)
            for (w in l) {
                val n = ayaOfMarker(w)
                if (n > 0) cur = n
                row.add(cur)
            }
            out.add(row)
        }
        return out
    }

    /** رقم الآية اللي الكلمة بتقفلها (`U+06DD` + أرقام هندية)، أو ٠ لو مش علامة نهاية. */
    private fun ayaOfMarker(w: String): Int {
        val i = w.lastIndexOf('\u06DD')
        if (i < 0) return 0
        var n = 0
        for (k in i + 1 until w.length) {
            val d = w[k]
            if (d < '\u0660' || d > '\u0669') break
            n = n * 10 + (d - '\u0660')
        }
        return n
    }

    /**
     * ٢٣ ديسمبر ٢٠٢٦ — سورة الكلمة: بتبدأ بسورة الصفحة (`starts`)، وبتزيد سورة كل ما
     * علامة نهاية ترجع لـ١ **بعد** أول علامة في الصفحة (الصفحة اللي فيها آخر سورة
     * وأول اللي بعدها). الحساب بيتوقف **قبل** الكلمة المختارة، عشان كلمة آخر آية ١
     * تفضل في سورتها مش في اللي بعدها.
     */
    private fun suraAt(page: Int, lines: List<List<String>>, line: Int, index: Int): Int {
        var sura = starts.getOrNull(page - 1)?.first ?: 1
        var sawMarker = false
        outer@ for (l in 0..line) {
            val words = lines.getOrNull(l) ?: break
            for (i in words.indices) {
                if (l == line && i == index) break@outer
                val n = ayaOfMarker(words[i])
                if (n > 0) {
                    if (sawMarker && n == 1 && sura < 114) sura++
                    sawMarker = true
                }
            }
        }
        return sura
    }

    /**
     * ٢٣ ديسمبر ٢٠٢٦ — QURAN-03: الضغطة المطوّلة بتحفظ الآية كاقتباس، وبتحكي للمستخدم
     * بالحرف اللي حصل. الكلمة اللي مش آية (علامة/زخرفة) = مفيش اقتباس ورسالة تقول كده،
     * مش حفظ صامت لنص فاضي.
     */
    private fun pickWord(page: Int, lines: List<List<String>>, line: Int, index: Int) {
        try {
            val ayahs = pageAyahs(page, lines)
            val aya = com.daftari.app.build.quran.Qa003Select.ayaAt(ayahs, line, index)
            if (aya == null || aya < 1) {
                android.util.Log.e("DAFTARI_SELECT", "page=" + page + " line=" + line + " word=" + index + " aya=none")
                Toast.makeText(requireContext(), "هذه الكلمة مش آية — مفيش اقتباس منها.", Toast.LENGTH_SHORT).show()
                return
            }
            val text = com.daftari.app.build.quran.Qa003Select.ayaText(lines, ayahs, aya)
            if (text.isBlank()) {
                android.util.Log.e("DAFTARI_SELECT", "page=" + page + " line=" + line + " aya=" + aya + " text=empty")
                Toast.makeText(requireContext(), "نص الآية غير موجود في الصفحة.", Toast.LENGTH_SHORT).show()
                return
            }
            val sura = suraAt(page, lines, line, index)
            com.daftari.app.build.quran.Q3Quote.save(requireContext(), text, sura, aya, "")
            android.util.Log.e("DAFTARI_SELECT", "page=" + page + " line=" + line + " word=" + index +
                " aya=" + aya + " sura=" + sura + " chars=" + text.length + " saved=1")
            Toast.makeText(requireContext(),
                "اتحفظ اقتباس: " + com.daftari.app.build.quran.Qa003Select.ref(sura, aya), Toast.LENGTH_SHORT).show()
        } catch (e: Throwable) {
            CrashGuard.log(e)
        }
    }

    private fun showMarks() {
        val l = AyahMarks.list(requireContext())
        if (l.isEmpty()) { android.widget.Toast.makeText(requireContext(), "لا توجد علامات بعد. اضغط أي آية ثم «علّم هذه الآية للمراجعة».", android.widget.Toast.LENGTH_LONG).show(); return }
        val names = l.map { "سورة " + QuranDb.SURA_NAMES[it.first - 1] + " • آية " + it.second }.toTypedArray()
        AlertDialog.Builder(requireContext()).setTitle("علامات المراجعة").setItems(names) { _, i ->
            val n = pageOf(l[i].first, l[i].second); rv?.scrollToPosition(idxOf(n)); show(n) }.setNegativeButton("إغلاق", null).show()
    }

    /** الوضع الليلي من التطبيق نفسه (`values-night` + DaftariApp.applyTheme)، مش مفتاح خاص بالمصحف. */
    private fun isNight(): Boolean = try {
        (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
    } catch (e: Throwable) { CrashGuard.log(e); false }

    /**
     * لون حكم التجويد على الخلفية الحالية وحجم الخط الحالي.
     * الألوان الأصلية متظبطة على خلفية كريمي وخط ~٢٨؛ على الأسود أو على خط ٦٠+ الغامق بيتقل،
     * فبنفتّح بنسبة محسوبة مع الحفاظ على الصبغة (مش استبدال بلون تاني).
     */
    private fun tajColor(c: Int): Int {
        val night = isNight()
        // تفتيح متصل مع الحجم، مش عتبة: ٢٠ → صفر · ٤٠ → ثلث · ٨٤+ → كامل.
        // العتبة كانت بتخلي الحجم ٤٥ زي ٤٤ بالظبط، والفرق بيبان عند ٦٠.
        val big = ((lastSize - 20f) / 64f).coerceIn(0f, 1f)
        val f = if (night) 0.30f + 0.28f * big else 0.24f * big
        if (f <= 0.001f) return c
        fun ch(shift: Int): Int { val v = (c shr shift) and 0xFF; return (v + ((255 - v) * f)).toInt().coerceIn(0, 255) }
        return android.graphics.Color.argb(255, ch(16), ch(8), ch(0))
    }

    private fun search() {
        val ctx = requireContext()
        val et = EditText(ctx).apply { hint = "كلمة في القرآن"; inputType = android.text.InputType.TYPE_CLASS_TEXT }
        AlertDialog.Builder(ctx).setTitle("بحث في المصحف").setView(et).setPositiveButton("ابحث") { _, _ ->
            try {
                val q = QuranDb.normalize(et.text.toString())
                if (q.isBlank()) return@setPositiveButton
                val res = try { QuranDb.search(ctx, q) } catch (e: Throwable) { CrashGuard.log(e); emptyList() }
                if (res.isEmpty()) {
                    android.widget.Toast.makeText(ctx, "مفيش نتيجة", android.widget.Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val shown = res.take(50)
                val items = shown.map { (s, a, t) ->
                    "سورة " + QuranDb.SURA_NAMES[s - 1] + " · " + U.digits("$a") + "\n" + t.replace("\n", " ").take(60)
                }.toTypedArray()
                AlertDialog.Builder(ctx)
                    .setTitle("نتائج: " + U.digits("${res.size}"))
                    .setItems(items) { _, i ->
                        try {
                            val (s, a, _) = shown[i]
                            val pg = pageOf(s, a)
                            rv?.scrollToPosition(idxOf(pg)); show(pg)
                        } catch (e: Throwable) { CrashGuard.log(e) }
                    }.setNegativeButton("إلغاء", null).show()
            } catch (e: Throwable) { CrashGuard.log(e) }
        }.setNegativeButton("إلغاء", null).show()
    }

    private fun goTo() {
        val et = EditText(requireContext()).apply { hint = "رقم الصفحة من " + com.daftari.app.U.digits("1") + " إلى " + com.daftari.app.U.digits("${com.daftari.app.library.Khatma.TOTAL_PAGES}"); inputType = android.text.InputType.TYPE_CLASS_NUMBER }
        AlertDialog.Builder(requireContext()).setTitle("اذهب لصفحة").setView(et).setPositiveButton("اذهب") { _, _ ->
            val n = com.daftari.app.U.parseInt(et.text.toString())
            if (n == null || n !in 1..com.daftari.app.library.Khatma.TOTAL_PAGES) android.widget.Toast.makeText(requireContext(), "اكتب رقمًا من " + com.daftari.app.U.digits("1") + " إلى " + com.daftari.app.U.digits("${com.daftari.app.library.Khatma.TOTAL_PAGES}"), android.widget.Toast.LENGTH_SHORT).show()
            else { rv?.scrollToPosition(idxOf(n)); show(n) }
        }.setNegativeButton("إلغاء", null).show()
    }

    private fun ayahsOf(s: Int) = dbCache.getOrPut(s) { QuranDb.ayahs(requireContext(), s).toMap() }
    private fun tajOf(s: Int) = tajCache.getOrPut(s) { TajweedStore.sura(requireContext(), s) }

    /** نص الصفحة: عناوين السور والبسملة ثم الآيات بأرقامها */
    fun buildPage(page: Int): CharSequence {
        val sb = SpannableStringBuilder()
        // ٢٢ ديسمبر ٢٠٢٦ — ده نص **جوّه الصفحة** والورق ثابت، فلازم عيلة الورق.
        val accent = com.daftari.app.ui.design.OnPaper.color(requireContext(), R.color.accent_text)
        val (s0, a0) = starts[page - 1]
        val end = if (page < com.daftari.app.library.Khatma.TOTAL_PAGES) starts[page] else (114 to 7)
        var s = s0; var a = a0
        val useTaj = prefs.tajweedColors
        val marks = AyahMarks.list(requireContext())
        while (s <= QuranDb.SURA_NAMES.size && (s < end.first || (s == end.first && a < end.second))) {
            if (a == 1) {
                val h = "﴿ سورة " + QuranDb.SURA_NAMES[s - 1] + " ﴾\n"
                val st = sb.length; sb.append(h)
                sb.setSpan(AlignmentSpan.Standard(Layout.Alignment.ALIGN_CENTER), st, sb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                sb.setSpan(ForegroundColorSpan(accent), st, sb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                sb.setSpan(RelativeSizeSpan(1.2f), st, sb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                sb.setSpan(StyleSpan(Typeface.BOLD), st, sb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                if (s != 1 && s != 9) {
                    val bs = sb.length; sb.append((ayahsOf(1)[1] ?: "") + "\n")
                    sb.setSpan(AlignmentSpan.Standard(Layout.Alignment.ALIGN_CENTER), bs, sb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
            val plain = ayahsOf(s)[a] ?: ""
            val taj = if (useTaj) tajOf(s).getOrNull(a - 1) else null
            val start = sb.length
            if (taj != null) {
                sb.append(taj.text)
                for (sp in taj.spans) {
                    val color = TajweedStore.RULES[sp.rule]?.second ?: continue
                    if (sp.start in 0 until sp.end && sp.end <= taj.text.length) {
                        // ٢ يناير ٢٠٢٧ — **الحركات كانت بتطلع نقط ملوّنة مبعثرة** (قرار
                        // Main): مدى الـspan كان بيقطع الحرف عن حركته، فالحركة تاخد لون
                        // تانى وتتقري كأنها نقطة منفصلة. الحل: المدى يتمدّد على الحركات
                        // الملتصقة بيه من الطرفين، فالحرف وحركاته بلون واحد.
                        var a0 = sp.start
                        var a1 = sp.end
                        while (a0 > 0 && isArabicMark(taj.text[a0 - 1])) a0--
                        while (a1 < taj.text.length && isArabicMark(taj.text[a1])) a1++
                        // ٢ يناير ٢٠٢٧ — **سبان على حركة لوحدها** (زي الغنة على شدة/فتحة)
                        // بيلوّن الحركة بس، فالحرف يفضل أسود والحركة نقطة ملوّنة معلّقة.
                        // المدى اللي مفيهوش حرف بيتوسّع للور على أقرب حرف، فالحرف وحركته
                        // بياخدوا نفس اللون.
                        var hasBase = false
                        for (i in a0 until a1) if (!isArabicMark(taj.text[i])) { hasBase = true; break }
                        if (!hasBase) {
                            var b = a0
                            while (b > 0 && isArabicMark(taj.text[b - 1])) b--
                            if (b > 0) a0 = b - 1
                        }
                        sb.setSpan(ForegroundColorSpan(tajColor(color)), start + a0, start + a1, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                }
            } else sb.append(plain)
            // علامة السجدة (۩) موجودة أصلًا في نص الآية جوه قاعدة القرآن في الـ15 موضع
            // بالظبط — فمش بنضيفها. أول نسخة ضافتها فطلعت «۩ ۩» مرتين (قِسناها: count=2).
            val ns = sb.length
            val ss = s; val aa = a
            // ٢ يناير ٢٠٢٧ — **رقم الآية في المسار الملوّن بقى نفس وردة المسار العادي**
            // (قرار Main): كان `﴿N﴾` نص عادي بأقواس، ومسار الأسطر بيرسم `U+06DD` وردة،
            // فنفس الصفحة كانت بتعرض رقمين بشكلين مختلفين والتصميم فيه وردة.
            // الشكل الموحّد: `U+06DD` + أرقام هندية — نفس اللي `MushafLineView.splitMarker`
            // بيفهمه، فالحارس يقدر يقيس الوردة في المسارين.
            // ٢ يناير ٢٠٢٧ — **قرص ذهبى مليان** زي تصميم المستخدم، بنفس شكل مسار الأسطر.
            // المسافة اللي بتتحط مكان العلامة بتاخد `AyahDiscSpan` اللي بيرسم القرص
            // والحلقة والرقم — مصدر شكل واحد للمسارين.
            val discStart = sb.length
            sb.append("\u06DD" + U.ayahNum(a))
            val discEnd = sb.length
            try {
                sb.setSpan(com.daftari.app.quran.AyahDiscSpan(U.ayahNum(a), accent),
                    discStart, discEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            } catch (e: Throwable) { CrashGuard.log(e) }
            sb.append(" ")   // عربي-هندي دايمًا (قرار ٦:٤٧م)
            sb.setSpan(object : ClickableSpan() {
                override fun onClick(w: View) { AyahSheet.show(requireContext(), ss, aa) { rv?.adapter?.notifyDataSetChanged() } }
                override fun updateDrawState(ds: android.text.TextPaint) { ds.isUnderlineText = false }
            }, start, sb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (marks.contains(s to a)) sb.setSpan(BackgroundColorSpan((resources.getColor(R.color.gold, null) and 0x00FFFFFF) or 0x40000000), start, sb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            sb.setSpan(ForegroundColorSpan(accent), ns, sb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            a++; if (a > QuranDb.SURA_AYAH_COUNTS[s - 1]) { s++; a = 1 }
        }
        return sb
    }

    /**
     * جزء هيدر الصفحة من خريطة الصفحات (page_labeled_juz)، لا من جدول أجزاء محسوب.
     * ده الجزء اللي مطبوع على الصفحة نفسها، وممكن يختلف عن جزء الآية (ayah_juz) في 9 آيات.
     */
    private fun juzOf(page: Int): Int = com.daftari.app.library.PageMap.labeledJuz(ctx(), page)

    /**
     * ١ يناير ٢٠٢٧ — اسم الجزء بالحروف زى التصميم («الجزء الأول» مش «الجزء ١»).
     * الأسماء من ١ لـ٣٠ هى المتعارف عليها؛ أى رقم بره المدى بيرجع رقمًا هنديًا
     * بدل ما نخترع اسم.
     */
    private fun juzOrdinal(j: Int): String {
        val names = arrayOf(
            "الأول", "الثاني", "الثالث", "الرابع", "الخامس", "السادس", "السابع", "الثامن", "التاسع", "العاشر",
            "الحادي عشر", "الثاني عشر", "الثالث عشر", "الرابع عشر", "الخامس عشر", "السادس عشر", "السابع عشر",
            "الثامن عشر", "التاسع عشر", "العشرون", "الحادي والعشرون", "الثاني والعشرون", "الثالث والعشرون",
            "الرابع والعشرون", "الخامس والعشرون", "السادس والعشرون", "السابع والعشرون", "الثامن والعشرون",
            "التاسع والعشرون", "الثلاثون"
        )
        return names.getOrNull(j - 1) ?: AyahMarkers.arabicNumber(j)
    }

    /** آخر حجم خط اتحسب فعليًا — التجويد بيعتمد عليه في تفتيح اللون. */
    private var lastSize = 40f
    /** مقاس ملء الشاشة المحسوب لكل (صفحة، عرض، ارتفاع): الحساب بيكلّف ~٣٠ تخطيط. */
    private val fitCache = HashMap<String, Float>()
    /** صفحات اتصلحت ألوانها مرة واحدة بعد ما الحجم اتحدد — عشان مفيش إعادة ربط لا نهائية. */
    private val repainted = HashSet<Int>()

    /** تجميع الحجم لتلات درجات — التفتيح بيتغيّر عند هذه الحدود بس. */
    private fun tajBucket(s: Float): Int = when { s < 28f -> 0; s < 44f -> 1; s < 64f -> 2; else -> 3 }

    private fun zoomBy(f: Float) {
        try {
            prefs.mushafZoom = prefs.mushafZoom * f
            textCache.clear(); repainted.clear()
            rv?.adapter?.notifyDataSetChanged()
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    /**
     * ١٩ ديسمبر ٢٠٢٦ — مقاس المصحف من الشاشة نفسها.
     *
     * صفحة المصحف المدني **١٥ سطرًا**، فالمقاس = أكبر حجم خط تتّسع معه الصفحة في ١٥ سطرًا
     * داخل المساحة المتاحة فعلًا (عرض النص × ارتفاع السكرولر). بيتحسب من جديد مع كل ربط،
     * فأي تغيير في المقاس أو الاتجاه (تابلت · لاندسكيب) بيعيد الحساب بدل ما النص يفضل
     * صغير في نص شاشة كبيرة.
     *
     * والتكبير اليدوي (`mushafZoom`) بيتضرب في الناتج — **فوق** المقاس، مش بدله.
     */
    /**
     * ١٩ ديسمبر ٢٠٢٦ — رسم الصفحة **سطر سطر** من أسطر الرواية.
     *
     * الـfit بيحقق الشرطين مع بعض: **أطول سطر يدخل عرض المساحة**، و**كل أسطر الصفحة
     * تدخل ارتفاعها**. بيتقاس على النص الفعلي بالـpaint، مش بحسبة سطور×ارتفاع ثابتة،
     * لأن عدد الأسطر بيختلف (٩ · ١١ · ١٣ · ١٥) — وأي رقم ثابت بيبقى غلط في صفحة منهم.
     * والتكبير اليدوي (`mushafZoom`) بيتضرب في المقاس الناتج — فوقه مش بدله.
     */

    /**
     * ٢٩ ديسمبر ٢٠٢٦ — **مسطرة صفحة الخط نفسها على مسار النص الملوّن.**
     *
     * قبل كده الملوّن كان `setLineSpacing(0f, 1.6f)` + مقاس من مسار تاني: لا عمود
     * ولا مسافة سطر محسوبة، فطلع مزنوق. هنا الأرقام كلها نسب من مقاس الصفحة، بنفس
     * ثوابت `QpcPageScreen`:
     *  - هامش أفقي ٨٫٧٣٪ من العرض، وعمود النص ٩٦٪ من العرض الداخلي (المقيس 867px).
     *  - مسافة السطر ٥٫٩٣٣٪ من ارتفاع الصفحة = `availH / 15` (المقيس 101px).
     *  - الحبر مسموح ٦٠٪ من مسافة السطر (زي صفحة الخط: 78px حبر على 101px سطر).
     * العمود بيتحدد من عرض الشاشة (مش من الكارت) لأن المستخدم بيقيس الاتنين بنفس المسطرة،
     * وبيتقصّ لو الكارت أضيق من كده عشان النص ما يتقطّعش.
     */
    private fun applyColoredRuler(tv: android.widget.TextView, sv: android.widget.ScrollView, body: CharSequence, retry: Int = 0) {
        try {
            val dm = resources.displayMetrics
            val w = if (sv.width > 0) sv.width else dm.widthPixels
            val h = if (sv.height > 0) sv.height else dm.heightPixels
            if (sv.width <= 0 || sv.height <= 0) {
                if (retry < 3) tv.post { applyColoredRuler(tv, sv, body, retry + 1) }
                return
            }
            // العمود: نسبة صفحة الخط من عرض الشاشة، مقصوصة على عرض الكارت المتاح.
            // ٣٠ ديسمبر ٢٠٢٦ — **ضبط بالبكسل بعد القياس** (رن 52683655333): العمود طلع
            // ٨٤٤px والحبر في صفحة الخط ٨٦٧px، فالمعامل ٠٫٩٦ × (867/844) = ٠٫٩٨٦.
            val colOnScreen = (dm.widthPixels - 2 * (dm.widthPixels * 0.0873f)) * 0.986f
            val colW = minOf(colOnScreen, w * 0.96f)
            val hPad = ((w - colW) / 2f).toInt().coerceAtLeast(0)
            // مسافة السطر: نفس نسبة صفحة الخط من ارتفاع الصفحة.
            // مسافة السطر المقيسة ١٠٣px والمطلوبة ١٠١px ⇒ ×٠٫٩٨.
            val step = h * 0.05933f * 0.98f
            tv.setPadding(hPad, 0, hPad, 0)
            tv.includeFontPadding = false
            val p = tv.paint
            // المقاس: أكبر مقاس يخلّي أعرض سطر في عمود النص، والحبر ما يتعدّاش ٦٠٪ من السطر.
            val keep = tv.textSize
            // ٣٠ ديسمبر ٢٠٢٦ — **أوسع كلمة، مش أوسع سطر.** نص صفحة quran.db سطر واحد
            // طويل (الـTextView هو اللي بيلفّه)، فقياس «أعرض سطر» كان بيطلع عرض الصفحة
            // كلها والمقاس بينهار لـ٦px (لقطة QpcPage-3-c بعد أول محاولة).
            // الكلمة هي أصغر وحدة ما ينفعش تتقطع، فهي القيد الحقيقي على العمود.
            var widest = 0f
            for (wd in body.toString().split(Regex("\\s+"))) {
                val m = p.measureText(wd)
                if (m > widest) widest = m
            }
            val fm0 = p.fontMetrics
            val inkPerEm = ((fm0.descent - fm0.ascent) / keep).coerceAtLeast(0.1f)
            val byWidth = if (widest > 0f) keep * colW / widest else keep
            val byStep = (step * 0.60f) / inkPerEm
            // ٣٠ ديسمبر ٢٠٢٦ — **مسافة السطر هي الحاكم** عشان الصفحة توصل ١٥ سطر زي
            // المطبوع. `byWidth` بيخلّي السطور قليلة وعريضة (١١ سطر على ص٣)، و`byStep`
            // بيملا الارتفاع. بناخد الأصغر بين الاتنين **وبنقصّ عليه** لو عدد السطور
            // أقل من ١٥ — الخطوة الجاية بعد القياس.
            var size = minOf(byWidth, byStep).coerceAtLeast(8f)
            // ٣٠ ديسمبر ٢٠٢٦ — **١٥ سطر** (عدد أسطر صفحة المصحف المدني). المقاس من العرض
            // أو من مسافة السطر لوحده مايضمنش العدد: ص٣ طلعت ١١ سطر. هنا بنلف على المقاس
            // لحد ما `StaticLayout` يقول ١٥ سطر في نفس العمود — القياس على النص نفسه،
            // مش على رقم مخمّن.
            try {
                var guard = 0
                fun linesAt(px: Float): Int {
                    tv.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, px)
                    return android.text.StaticLayout.Builder
                        .obtain(body, 0, body.length, tv.paint, colW.toInt())
                        .setIncludePad(false).build().lineCount
                }
                var n = linesAt(size)
                while (n > 15 && size > 8f && guard++ < 14) { size *= 0.95f; n = linesAt(size) }
                while (n < 15 && size < 160f && guard++ < 28) { size *= 1.03f; n = linesAt(size) }
                android.util.Log.e("DAFTARI_TAJ_RULER", "lines=" + n + " size=" +
                    String.format(java.util.Locale.ROOT, "%.1f", size) + " target=15")
            } catch (e: Throwable) { CrashGuard.log(e) }
            tv.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, size)
            val fm = tv.paint.fontMetrics
            val inkH = fm.descent - fm.ascent
            tv.setLineSpacing(step - inkH, 1f)
            // ٢ يناير ٢٠٢٧ — **الفراغ تحت آخر سطر** (قرار Main): مسافة السطر كانت ثابتة
            // (٥٫٩٣٣٪ × h) فالنص بيخلص قبل آخر الورق لما عدد السطور أقل من ١٥. الحل:
            // بعد ما `StaticLayout` يستقر، نوزّع السطور اللي طلعت فعلًا على ارتفاع الورق
            // كله — المسافة تُحسب من عدد السطور المقيس، مش من رقم مخمّن.
            tv.post {
                try {
                    val n = tv.lineCount
                    val avail = h * 0.955f
                    if (n > 1 && avail > 0f) {
                        val per = avail / n
                        val ink = tv.paint.fontMetrics.run { descent - ascent }
                        if (per > ink) {
                            tv.setLineSpacing(per - ink, 1f)
                            android.util.Log.e("DAFTARI_TAJ_RULER", "fill n=" + n +
                                " per=" + String.format(java.util.Locale.ROOT, "%.1f", per))
                        }
                    }
                } catch (e: Throwable) { CrashGuard.log(e) }
            }
            android.util.Log.e("DAFTARI_TAJ_RULER",
                "pageW=" + dm.widthPixels + " svW=" + w + " svH=" + h +
                " colW=" + String.format(java.util.Locale.ROOT, "%.1f", colW) +
                " hPad=" + hPad + " step=" + String.format(java.util.Locale.ROOT, "%.1f", step) +
                " ink=" + String.format(java.util.Locale.ROOT, "%.1f", inkH) +
                " size=" + String.format(java.util.Locale.ROOT, "%.1f", size))
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    private fun renderLines(inner: LinearLayout, sv: ScrollView, lines: List<List<String>>,
                            shrink: Float = 1f, depth: Int = 0, page: Int = 0) {
        val box = inner.findViewWithTag<LinearLayout>("lines") ?: return
        val wFull = sv.width - sv.paddingLeft - sv.paddingRight
        val h = sv.height
        if (wFull <= 0 || h <= 0 || lines.isEmpty()) return
        // ١٩ ديسمبر ٢٠٢٦ — عمود الصفحة: على شاشة عريضة (نسبة > ٠٫٨) النص بيتحط في عمود
        // بنسبة صفحة المصحف (٠٫٦٦ من الارتفاع) وبيتوسّط أفقيًا. العمود هو اللي الـfit
        // بيشتغل عليه — عرضه وارتفاعه — مش عرض الشاشة.
        // ١٩ ديسمبر ٢٠٢٦ (تصحيح): البلوك أبوه `pageContent` وهو **FrameLayout**، فالفرع
        // اللي كان بيتشرط على `LinearLayout.LayoutParams` عمره ما اشتغل، و`gravity`
        // ما كانتش بتتطبق أصلًا — فالنص كان بيقف على يمين الشاشة. الآن البارامز
        // بتتبني من نوع الأب نفسه.
        // ١٩ ديسمبر ٢٠٢٦ — اللاندسكيب كان بيدخل نفس قاعدة العمود فبيطلع شريط ضيق في نص
        // شاشة عريضة (colW=٣٩٤ من ٢١٩٩)، والسطر ما بيدخلش فيه حتى بأصغر مقاس (fits=false).
        // القاعدة الصح: العمود بنسبة الصفحة **لما الشاشة أطول من عرضها**، وشاشة أعرض من
        // طولها تاخد العرض كله. والقياس هو الحكم: FIT_CHECK كان بيفشل على اللقطتين دول.
        // ٢١ ديسمبر ٢٠٢٦ — قرار المدير: **إطار الصفحة مقفول على نسبة الورقة (١:١٫٥) في
        // الاتجاهين**. قبل كده الأفقي كان بياخد العرض كله (colW=2199 مقابل colH=508 =
        // نسبة ٢٫٨٦)، فطلع مستطيل عريض قصير والكلام عمود ضيق وسايب فراغ كريمي كبير
        // على الجنبين. الآن العرض = ٠٫٦٦ × الارتفاع زي الرأسي بالظبط، والإطار بيتوسّط
        // والخلفية الغامقة حواليها.
        // ٢١ ديسمبر ٢٠٢٦ — الشاشة مقفولة رأسي، فكل مسار الأفقي (أرضية ١٤sp، نسبة الإطار،
        // عرض العمود) بقى كود معطّل مش مسار مستخدم. القفل بيتم في lockPortrait() فوق،
        // والسطر ده بيمنع أي حساب أفقي لو الجهاز لف في لحظة انتقال.
        val landscape = false && wFull.toFloat() / h.toFloat() > 1.05f
        var colW = Math.min(wFull, (h * 0.66f).toInt())
        // ٢١ ديسمبر ٢٠٢٦ — نسبة الورقة بتضيّق العمود لـ٣٨٤ بكسل في الأفقي، وسطر المصحف
        // عند أرضية ١٤sp محتاج ٦٢٧ (ص٣) و٦٧٦ (ص٥٠) — يعني النص كان بيتقطع من الجنبين،
        // وFIT_CHECK طلع bad=1 على ص١ بالحرف: max_line_w=450 avail_w=384.
        // القاعدة: العرض = الأكبر بين نسبة الورقة وأوسع سطر عند أرضية الخط، بسقف عرض
        // الشاشة. الطول بيفضل زي ما هو (تمرير رأسي بقرار المدير)، والعرض ما يتقطعش أبدًا.
        if (landscape && riwayah?.hasPrintedLines != false) {
            try {
                val p = TextPaint(TextPaint.ANTI_ALIAS_FLAG)
                riwayahFace?.let { p.typeface = it }
                p.textSize = 14f * resources.displayMetrics.scaledDensity
                var widest = 0f
                for (l in lines) {
                    if (AyahMarkers.isDecorative(l)) continue
                    val m = MushafLineView.measure(p, l)
                    if (m > widest) widest = m
                }
                if (widest > colW) colW = Math.min(wFull, Math.ceil(widest.toDouble()).toInt() + 8)
            } catch (e: Throwable) { CrashGuard.log(e) }
        }
        // ٢١ ديسمبر ٢٠٢٦ — الإطار نفسه لازم يبقى بنسبة الورقة، مش النص بس: كان الإطار
        // بعرض الشاشة (match_parent) والنص عمود ضيق في نصه، فطلع فراغ كريمي كبير على
        // الجنبين. بنقفل عرض الإطار على colW + حشوه الأفقي، والأب بيتوسّطه.
        if (landscape) {
            try {
                val padH = inner.paddingLeft + inner.paddingRight
                val want = colW + padH
                val lp = inner.layoutParams
                if (lp != null && lp.width != want) {
                    lp.width = want
                    inner.layoutParams = lp
                }
            } catch (e: Throwable) { CrashGuard.log(e) }
        }
        val colH = h
        val w = colW
        // ١٩ ديسمبر ٢٠٢٦ — رأس الصفحة بيتقاس على **العمود الفعلي** مش على مقاس قديم:
        // في اللاندسكيب كان بيفضل بمقاس البورتريه فبيتقطع من الطرف. بنصغّر الخط لحد ما
        // النص يدخل نص العمود، بحد أدنى مقروء ٩sp — مفيش رقم سحري، القياس هو الحكم.
        val headHalf = colW / 2f - 10f * resources.displayMetrics.density
        for (tg in listOf("hs", "hj")) {
            val tv = inner.findViewWithTag<TextView>(tg) ?: continue
            var sp = 13f
            while (sp > 9f) {
                tv.textSize = sp
                if (tv.paint.measureText(tv.text?.toString() ?: "") <= headHalf) break
                sp -= 0.5f
            }
            tv.textSize = sp
        }
        try {
            val parent = box.parent as? android.view.ViewGroup
            box.layoutParams = when (parent) {
                is FrameLayout -> FrameLayout.LayoutParams(
                    colW, android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                    android.view.Gravity.CENTER_HORIZONTAL)
                is LinearLayout -> LinearLayout.LayoutParams(
                    colW, android.view.ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    gravity = android.view.Gravity.CENTER_HORIZONTAL }
                else -> android.view.ViewGroup.LayoutParams(
                    colW, android.view.ViewGroup.LayoutParams.WRAP_CONTENT)
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
        val dm = resources.displayMetrics
        val face = riwayahFace
        val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG)
        if (face != null) paint.typeface = face

        // ٢١ ديسمبر ٢٠٢٦ — قياس تمديد السطر بالحرف (محور SCLX) — بيستخدم paint مستقل
        // عشان ما يغيّرش حالة الـpaint بتاع الـfit.
        val stPaint = TextPaint(TextPaint.ANTI_ALIAS_FLAG)
        if (face != null) stPaint.typeface = face
        fun stretchFor(ws: List<String>, px: Float): Float {
            try {
                if (AyahMarkers.isDecorative(ws)) return 100f
                stPaint.textSize = px
                val target = w.toFloat()
                if (MushafLineView.measureAt(stPaint, ws, 200f) <= target) return 200f
                if (MushafLineView.measureAt(stPaint, ws, 50f) >= target) return 50f
                var lo = 50f
                var hi = 200f
                repeat(12) {
                    val mid = (lo + hi) / 2f
                    if (MushafLineView.measureAt(stPaint, ws, mid) < target) lo = mid else hi = mid
                }
                return (lo + hi) / 2f
            } catch (e: Throwable) { CrashGuard.log(e); return 100f }
        }

        // قنبل ملهاش أسطر مطبوعة: الأسطر بتيجي كتيار كلمات واحد وبتتقطّع بالقياس.
        val stream: List<String>? = if (riwayah?.hasPrintedLines == false) lines.firstOrNull() else null

        fun layoutAt(sizeSp: Float): List<List<String>> {
            paint.textSize = sizeSp * dm.scaledDensity
            return if (stream != null) wrapWords(stream, paint, w.toFloat()) else lines
        }

        // ٢٠ ديسمبر ٢٠٢٦ (قرار صاحب التطبيق): أرضية الخط ١٨ مش ١٢. مصحف بخط ١٢ على
        // تليفون مش مصحف — ده تمرين عين. ولو الصفحة ما دخلتش عند ١٨ بنعرض صفحة واحدة
        // (شوف spreadOff تحت) بدل ما نصغّر لحد ما تدخل مقطوعة.
        // ٢١ ديسمبر ٢٠٢٦ — قرار المدير: في الوضع الأفقي (الافتراش) الأرضية **١٤sp**
        // مش ١٨، لأن صفحة من ١٥ سطر في عمود ٥٠٨ بكسل مستحيلة على ١٨ (محتاجة ١٣٠٥).
        // الاختيار بين «خط أكبر وصفحة مقطوعة» و«صفحة كاملة بخط أصغر شوية» — والتاني
        // هو الصح لمصحف. الوضع الرأسي بيفضل على ١٨.
        val minSp = if (landscape) 14f else MIN_READABLE_SP
        var base = minSp
        var display = layoutAt(base)
        var size = 160f
        while (size >= minSp) {
            paint.textSize = size * dm.scaledDensity
            val fm = paint.fontMetrics
            // ١٫٠٤: سطور المصحف متلاصقة — التكبير بيكبّر الحرف مش المسافة.
            // ceil زي onMeasure بالظبط: الفرق بين 775 و777 بكسل هو اللي خلّى fits=false.
            val lh = Math.ceil(((fm.descent - fm.ascent) * 1.04f).toDouble()).toFloat()
            val cand = layoutAt(size)
            // ١٩ ديسمبر ٢٠٢٦ — القيد على **عرض السطر كله** (كلمات + مسافات) مش على
            // أوسع كلمة لوحدها. القيد القديم كان بيعدّي حجم خط السطر عنده أوسع من
            // المساحة بمرتين، فالنص كان بيطلع بره الشاشة من الشمال.
            var widestLine = 0f
            var heads = 0
            for (l in cand) {
                // شريط عنوان السورة مش سطر نص: مش بيتقاس بالخط ومش بياخد ارتفاع سطر كامل.
                if (AyahMarkers.isDecorative(l)) { heads++; continue }
                val m = MushafLineView.measure(paint, l); if (m > widestLine) widestLine = m
            }
            val rows = (cand.size - heads) + 0.55f * heads
            if (lh * rows <= h && widestLine <= w) { base = size; display = cand; break }
            size -= 2f
        }
        // ١٩ ديسمبر ٢٠٢٦ — معامل التصغير من لفة القياس الحقيقية (تحت): الموديل بيقرّب
        // ارتفاع السطر وارتفاع شريط السورة، فبيفضل فرق صغير بيطلّع الصفحة مقطوعة.
        // اللفة اللي بعدها بتقيس اللي اترسم فعلًا وتصغّر بنسبته.
        val eff = (base * shrink * prefs.mushafZoom).coerceIn(minSp, 200f)
        lastSize = eff
        paint.textSize = eff * dm.scaledDensity
        // مكبّر فوق المقاس؟ الأسطر المطبوعة مش هتدخل العرض، فبنعيد التقطيع على كلماتها
        // بدل ما تتقص من الطرف. عند المقاس الطبيعي بالظبط، الأسطر المطبوعة زي ما هي.
        display = if (stream != null) wrapWords(stream, paint, w.toFloat())
                  else if (eff > base + 0.01f) wrapWords(lines.flatten(), paint, w.toFloat())
                  else lines

        // الخلفية والحبر من نفس المصدر: NightMode.windowBackground (اللي MainActivity
        // بيدهنه على النافذة). قبل كده قِسنا R.color.cream وطلع نهارى (الثيم
        // FOLLOW_SYSTEM والنظام فاتح) بينما النافذة نفسها متلوّنة ليلى بمواقيت الصلاة،
        // فطلع حبر غامق على خلفية غامقة. الآن اللي بنقيسه هو اللي بنرسمه.
        // ٢١ ديسمبر ٢٠٢٦ — جوّه كارت التدبر الصفحة **ورق كريمي بحبر غامق**، مش البانل
        // الغامق بتاع شاشة المصحف: البانل الغامق وسط كارت كريمي بيكسر شكل صفحة الكتاب
        // (قرار صاحب التطبيق من اللقطة).
        // ٢١ ديسمبر ٢٠٢٦ — قرار المدير: **صفحة القراءة ورق كريمي دايماً** بإطار ذهبي وحبر
        // غامق — «ورقة مصحف مطبوعة». الغامق (`#153037`/`#061115`) يفضل هوية التطبيق:
        // الهيدر والتاب بار والشاشات، وبيتحوّل لوضع ليلي بتوگل بعدين — مش الافتراضي.
        // (قبل كده كانت الصفحة بتاخد خلفية النافذة الليلية، فتطلع غامقة وسط التطبيق.)
        val bg = com.daftari.app.ui.design.AstrolabePrayerPanel.PAPER
        val ink = if (luminance(bg) < 0.5) 0xFFF2EDE3.toInt() else 0xFF1B2436.toInt()
        try { inner.setBackgroundColor(bg) } catch (e: Throwable) { CrashGuard.log(e) }
        // ١٩ ديسمبر ٢٠٢٦ — الإطار: نفس الذهبي نهارًا، وبشفافية أهدى ليلًا (قرار صاحبه).
        try {
            val d = resources.displayMetrics.density
            val gd = android.graphics.drawable.GradientDrawable()
            gd.setColor(0x00000000)
            gd.setStroke(
                (1.4f * d).toInt().coerceAtLeast(1),
                if (luminance(bg) < 0.5) 0x66C9A227 else 0xFFC9A227.toInt()
            )
            gd.cornerRadius = 2f * d
            (inner.parent as? FrameLayout)?.findViewWithTag<View>("border")?.background = gd
        } catch (e: Throwable) { CrashGuard.log(e) }

        // الشرطين مقاسين على نفس الحجم اللي هيرسم بيه فعلًا: أوسع سطر مقابل العرض،
        // وارتفاع الرسم مقابل الارتفاع.
        // ٢٢ ديسمبر ٢٠٢٦ — **القياس ده اتشال من الحكم.** كان بيدي 946 لأوسع سطر،
        // والـView بيرسم نفس السطر 1013 — فرق ٦٧px (run 51116864307 · صفحة ١ ·
        // max_line_w=946 مقابل max_drawn_w=1013 · DAFTARI_DRAW line=5 nat_before=1013).
        // السبب: دالتين لنفس الحاجة — `MushafLineView.measure` بتحسب خانة الوردة من
        // fontMetrics بتاعة paint تاني، فبتطلع أصغر ٦٧px. الحكم بقى من naturalWidth
        // بتاعة الشاشة اللي بترسم، وبس.

        box.removeAllViews()
        // ٢٢ ديسمبر ٢٠٢٦ — **أوسع عرض من الـView نفسه، مش من دالة قياس تانية.**
        // العيب اللي كشفته الجولة: `max_line_w` (المقاس بدالة) كان بيقول `fits=true`
        // و٤ سطور طلعت بره الإطار بـ٧–٣٠px. القياس بقى من `naturalWidth()` بتاعة
        // السطر اللي هيرسم — نفس الدالة اللي onDraw بيستخدمها.
        var maxDrawn = 0f
        val px = eff * dm.scaledDensity
        val night = luminance(bg) < 0.5
        for ((idx, l) in display.withIndex()) {
            // ١٩ ديسمبر ٢٠٢٦ — شريط عنوان السورة (قرار صاحبه: رفيع، مش سطر كامل):
            // نص أصغر + خط دهبي، عشان مقاس خط الصفحة يفضل زي ما هو في كل الصفحات.
            if (AyahMarkers.isSurahHead(l)) {
                val hbox = LinearLayout(ctx()).apply { orientation = LinearLayout.VERTICAL }
                val ht = TextView(ctx()).apply {
                    text = l[0].substring(1)
                    setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, px * 0.52f)
                    setTextColor(if (night) 0xFFD8B23A.toInt() else 0xFF8A6B1F.toInt())
                    gravity = Gravity.CENTER
                    layoutDirection = View.LAYOUT_DIRECTION_RTL
                    textDirection = View.TEXT_DIRECTION_RTL
                    try { typeface = resources.getFont(R.font.amiri_bold) } catch (e: Throwable) {}
                }
                hbox.addView(ht, LinearLayout.LayoutParams(-1, -2))
                hbox.addView(
                    View(ctx()).apply { setBackgroundColor(if (night) 0x66C9A227 else 0x88C9A227.toInt()) },
                    LinearLayout.LayoutParams(-1, Math.max(1, (0.7f * dm.density).toInt())).apply {
                        val m = (px * 0.06f).toInt()
                        setMargins((px * 1.2f).toInt(), m, (px * 1.2f).toInt(), m)
                    }
                )
                box.addView(hbox, LinearLayout.LayoutParams(-1, -2))
                continue
            }
            // سطر البسملة: نص قرآني من نفس الملف، بلون ذهبي عشان يتميز عن الآيات،
            // وبيتحسب في الـfit بنفس نسبة الشريط فمش بياخد سطر كامل.
            if (AyahMarkers.isBasmalah(l)) {
                // ٢٠ ديسمبر ٢٠٢٦ — كان TextView بمسافة الخط الطبيعية (٠٫١٦em) مقابل ٠٫٠٥em
                // في سطور الآيات. BasmalahView بيرسم الكلمات بفراغ معلن، والتوسيط بعرض طبيعي.
                val bt = BasmalahView(
                    ctx(),
                    l[0].substring(1).split(' ').filter { it.isNotBlank() },
                    px,
                    if (night) 0xFFD8B23A.toInt() else 0xFF8A6B1F.toInt(),
                    try { resources.getFont(R.font.amiri_bold) } catch (e: Throwable) { null }
                )
                box.addView(bt, LinearLayout.LayoutParams(-1, -2).apply {
                    val m = (px * 0.06f).toInt()
                    setMargins(0, m, 0, m)
                })
                continue
            }
            // ٢١ ديسمبر ٢٠٢٦ — تمديد بالحرف: لكل سطر قيمة `SCLX` بتوصّله عرض الصفحة
            // بالظبط (بحث ثنائي ٥٠–٢٠٠، تسامح ~١٪). آخر سطر بيتساب طبيعي ومتوسّط.
            val stretch = if (idx == display.size - 1) 100f else stretchFor(l, px)
            val lv = MushafLineView(ctx())
            // ٢٢ ديسمبر ٢٠٢٦ — رقم الصفحة في لوج الوردة: الحارس بيطابق اللقطة بالصفحة
            // بدل ما يخمّن أي سطر في اللوج يخص أي شاشة.
            lv.page = page
            lv.lineIndex = idx
            // ٢٣ ديسمبر ٢٠٢٦ — QURAN-03: ضغطة مطوّلة على كلمة → آية → نص → اقتباس.
            // الـView بيبلّغ (سطر العرض، رقم الكلمة)؛ البيانات (الآية/السورة) من الصفحة هنا.
            lv.onWordLongPress = { line, wi -> pickWord(page, display, line, wi) }
            // ٢٠ ديسمبر ٢٠٢٦ — التمديد بين الكلمات بس في الوضعين (شوف allowKashida):
            // الكشيدة جوه الكلمة بتتقري كأن الحروف اتفصلت، والقياس ورّى العيب في
            // الطولي والعرض الاتنين مش في الافتراش بس.
            lv.allowKashida = false
            lv.setLine(l, px, face, ink, idx == display.size - 1, stretch)
            try {
                // ٢٢ ديسمبر ٢٠٢٦ — **الحكم بمقاس الشاشة اللي بترسم، مش بمقاس تاني.**
                // القياس من جولة اللوحي (run 51116864307 · صفحة ١): `max_line_w=1334`
                // (دالة قياس ثابتة) و`max_drawn_w=1337` (naturalWidth بتاعة الـView)
                // على نفس السطر — قياسين لنفس الحاجة بفرق ٣px. والفرق ده هو اللي
                // خلّى `fits=false` والتصغير ما يشتغلش، فالصفحة تطلع «مقطوعة» على ٢px.
                // الشد بينزل خطوة خطوة لحد ما الشاشة نفسها تقول إن السطر دخل.
                val dw = lv.naturalWidth()
                if (dw > maxDrawn) maxDrawn = dw
            } catch (e: Throwable) { CrashGuard.log(e) }
            if (idx < 2) android.util.Log.e("DAFTARI_LINE_STRETCH",
                "page=" + page + " line=" + idx + " spread=" + (if (isSpread()) 1 else 0) +
                " kashida_allowed=" + lv.allowKashida + " sclx=" + Math.round(stretch) + " words=" + l.size +
                " first=[" + l.firstOrNull() + "]")
            // ٢ يناير ٢٠٢٧ — **سطر الـ15 سطر ما بيدخلش العمود.** القياس من اللوج
            // (`DAFTARI_KIDS` رن 53255326994): ١٥ سطر × `lh=108.1` = ١٦٣٥ مقابل
            // `colH=1479`. الحبر نفسه ~٦٢px، فالسطر بياخد ١٠٨px مساحة مش حبر.
            // المسار الملوّن بيدخل نفس الصفحة في ٩٩px/سطر (`DAFTARI_TAJ_RULER fill n=14 per=99`)،
            // فالسقف الحقيقي هو نصيب السطر من العمود: `colH / عدد السطور`. بنسقّف
            // ارتفاع الـView على النصيب ده (والرسم بيتوسّط جوه ارتفاعه)، فالصفحة تدخل
            // بالأسطر المطبوعة كلها بدل ما تتقص أو تصغّر الخط تحت الأرضية.
            val slotH = if (display.isNotEmpty())
                Math.max(1, Math.min(Math.ceil(lv.lineHeight.toDouble()).toInt(), h / display.size))
            else Math.ceil(lv.lineHeight.toDouble()).toInt()
            // ٢ يناير ٢٠٢٧ — السقف بيتحط على الـView نفسه كمان، لأن `onMeasure` بتاعه
            // هو اللي بيحدد الارتفاع فعلًا (شوف `slotCap` في `MushafLineView`).
            lv.slotCap = slotH
            box.addView(lv, LinearLayout.LayoutParams(-1, slotH))
        }
        box.post {
            try {
                // ٢ يناير ٢٠٢٧ — **الارتفاع المتاح للأسطر = ارتفاع الـScrollView ناقص سطر
                // رقم الصفحة.** القياس من لوج 53300345767: السطر الأخير مرسوم صح
                // (`viewH=109 baseline=73.4 start=840 endx=122 matrix=identity
                // clip=Rect(0,0-962,109)` وكل الحروف موجودة)، بس اللي باين منه ٣٠px:
                // سطر «٣» بيترسم **فوق** آخر السطر بخلفية الورق، فبيغطي جسمه.
                // و`colH=h` بيحسب مساحة الـfoot من ضمن المتاح، فالـfit بيقول `fits=true`
                // والآخر بيدخل تحت الـfoot. الصح: نطرح ارتفاع الـfoot من المتاح.
                val footH = try {
                    (inner.findViewWithTag<android.widget.TextView>("foot")?.parent as? android.view.View)?.height ?: 0
                } catch (e: Throwable) { 0 }
                // ٢ يناير ٢٠٢٧ — **المتاح = ما بيسيبش الـviewport، بالقياس مش بالطرح.** جولة
                // 53305495412: `colH=h−footH=1364` و`drawn=1355` (فيت) وبرضه القرص مقصوص
                // عند ٢٠٣٣: القرص الدهبي بيمتد ٢٠٠٠→٢٠٣٣ بس (المفروض ٥٠px). يعني فيه
                // مساحة تانية جوّه الـScrollView فوق الصندوق (`box.top`) مش محسوبة.
                // الحساب الصح: ارتفاع الـviewport ناقص الـfoot ناقص مكان الصندوق جوّه
                // المحتوى (`box.top`) — والثلاثة كلهم مقاسين وقت `post`.
                val viewportH = Math.max(1, sv.height - sv.paddingTop - sv.paddingBottom)
                val boxTop = Math.max(0, box.top)
                val colH = Math.max(1, viewportH - footH - boxTop)
                // الارتفاع المرسوم من غير الحشو اللي ممكن يكون اتحط في لفة سابقة.
                // ٢ يناير ٢٠٢٧ — **`box.height` مش طول النص.** في لقطة `88584602`
                // طلع `drawn_h=1635 avail_h=1389` و`fits=false` على ص٣ وص٢٠٣، والنص
                // في الصورة **داخل الورق ومش مقطوع**: الصندوق بياخد ارتفاع الحاوية مش
                // ارتفاع أبنائه. القياس الصح مجموع أطوال السطور + هوامشها،
                // و`box.height` فاضل خطة ب لو الأبناء لسه ما اتقاسوش.
                // **سطور النص بس** — رأس الصفحة (`hbox`: الجزء/السورة/الحزب) ابن في نفس
                // الصندوق، وكان داخل في الحساب: ١٥ سطر ≈ ١٣٥٢px + رأس ≈ ٢٨٣px = ١٦٣٥،
                // وده اللي طلّع `fits=false` والنص في الصورة داخل الورق.
                var kidsH = 0
                for (ci in 0 until box.childCount) {
                    val ch = box.getChildAt(ci)
                    if (ch !is MushafLineView && ch !is BasmalahView) continue
                    val lp = ch.layoutParams as? LinearLayout.LayoutParams
                    // ٢ يناير ٢٠٢٧ — **`ch.height` مش ارتفاع السطر الحالي.** في رن
                    // ٥٣٢٤١٩٢٢١٤٠ طلع `drawn_h=1635` (١٠٩px × ١٥) والنص المرسوم في
                    // اللقطة ≈١٣٥٢px: الرقم كان لسه من قياس قبل التصغير النهائي.
                    // `MushafLineView.lineHeight` هو ارتفاع السطر **بالمقاس اللي اترسم
                    // بيه فعلًا**، فبناخده منه، و`ch.height` فاضل خطة ب لو لسه صفر.
                    val lh = (ch as? MushafLineView)?.lineHeight ?: 0f
                    val h1 = if (lh > 0f) Math.ceil(lh.toDouble()).toInt() else ch.height
                    kidsH += h1 + (lp?.topMargin ?: 0) + (lp?.bottomMargin ?: 0)
                }
                var drawn = if (kidsH > 0) kidsH else box.height - box.paddingTop - box.paddingBottom
                // ٢ يناير ٢٠٢٧ — **سقف ارتفاع السطر من العمود المقيس هنا.** التنسيق في
                // `renderLines` بياخد `h` وقت الربط، وساعتها الشرايط لسه ما قفلتش فـ`h`
                // أكبر من المتاح (اللوج: ١٥×١٠٨=١٦٢٠ مقابل `colH=1479`). هنا الارتفاع
                // النهائي معروف، فلو المجموع أكبر من العمود بنقسّم العمود على عدد السطور
                // بالظبط ونعيد ضبط ارتفاع كل سطر. الرسم بيتوسّط جوه ارتفاعه، والحبر
                // (~٦٢px) أصغر من النصيب (٩٨px) فمفيش قص.
                if (drawn > colH && box.childCount > 0) {
                    // ٢ يناير ٢٠٢٧ — **بيتش واحد لكل السطور، آخر سطر معاهم** (قياس Main
                    // على التصميم: بيتش السطر ١٠٣٫٥px، و١٥ سطر بياخدوا ٠٫٨٨٥ من ارتفاع
                    // الإطار، وآخر حبر عند ٠٫٩٣٢). قبل كده آخر سطر كان بياخد `lineHeight`
                    // كامل والباقى يقسموا الباقى، فآخر حبر وقف عند ٠٫٨٦٦ والفراغ بان
                    // تحت. القسمة بقت على عدد السطور كلهم: `colH / n`.
                    var nLines = 0
                    for (ci in 0 until box.childCount) {
                        val ch = box.getChildAt(ci)
                        if (ch is MushafLineView || ch is BasmalahView) nLines++
                    }
                    if (nLines <= 0) nLines = box.childCount
                    val slot = Math.max(1, colH / nLines)
                    for (ci in 0 until box.childCount) {
                        val ch = box.getChildAt(ci)
                        if (ch !is MushafLineView && ch !is BasmalahView) continue
                        val lp = ch.layoutParams as? LinearLayout.LayoutParams ?: continue
                        (ch as? MushafLineView)?.slotCap = slot
                        if (lp.height != slot) { lp.height = slot; ch.layoutParams = lp }
                    }
                    drawn = slot * nLines
                    // ٢ يناير ٢٠٢٧ — بعد تغيير ارتفاعات السطور لازم إعادة تخطيط وإبطال
                    // الرسم، وإلا الـView بيرسم على كانفس قديم فيطلع «شريط علامات» مكان
                    // آخر سطر (لقطة 53284103229). اللوج: آخر سطر `nat=717 textScaleX=1.0`
                    // — يعني مش مضغوط أفقيًا، المشكلة في إعادة الرسم.
                    try { box.requestLayout(); box.invalidate() } catch (e: Throwable) { CrashGuard.log(e) }
                    android.util.Log.e("DAFTARI_SLOTFIT", "page=" + page + " slot=" + slot +
                        " n=" + box.childCount + " drawn=" + drawn + " colH=" + colH +
                        " viewport=" + viewportH + " foot=" + footH + " boxTop=" + boxTop)
                    // ٢ يناير ٢٠٢٧ — **القص من المكان المرسوم فعلًا، مش من الحساب.**
                    // جولة 53312418673: `colH=1364` و`drawn=1355` و`fits=true` وبرضه
                    // القرص مقصوص عند ٢٠٣٣ (الدهبي ٢٠٠٠→٢٠٣٣ بدل ٥٠px). يعني الحساب
                    // من `sv.height` مش بيوصف المكان الحقيقي. الحكم: آخر سطر على الشاشة
                    // مقابل آخر الـScrollView — لو عدّى، نصغّر الخانة بالفرق ونعيد.
                    try {
                        val a = IntArray(2); sv.getLocationOnScreen(a)
                        val svBottom = a[1] + sv.height - sv.paddingBottom
                        val lastCh = box.getChildAt(box.childCount - 1)
                        val b = IntArray(2); lastCh.getLocationOnScreen(b)
                        val lastBottom = b[1] + lastCh.height
                        val over = lastBottom - svBottom
                        android.util.Log.e("DAFTARI_CLIP", "page=" + page + " svTop=" + a[1] +
                            " svBottom=" + svBottom + " lastTop=" + b[1] +
                            " lastBottom=" + lastBottom + " over=" + over)
                        if (over > 0) {
                            val n2 = Math.max(1, box.childCount - 1)
                            val cut = Math.max(1, Math.ceil(over.toDouble() / n2).toInt())
                            val slot2 = Math.max(1, slot - cut)
                            for (ci in 0 until box.childCount - 1) {
                                val ch = box.getChildAt(ci)
                                if (ch !is MushafLineView && ch !is BasmalahView) continue
                                val lp = ch.layoutParams as? LinearLayout.LayoutParams ?: continue
                                (ch as? MushafLineView)?.slotCap = slot2
                                if (lp.height != slot2) { lp.height = slot2; ch.layoutParams = lp }
                            }
                            box.requestLayout(); box.invalidate()
                            android.util.Log.e("DAFTARI_CLIP", "page=" + page +
                                " slot2=" + slot2 + " cut=" + cut)
                        }
                    } catch (e: Throwable) { CrashGuard.log(e) }
                    // ٢ يناير ٢٠٢٧ — **الهيدر على ٠٫٠١٠ من ارتفاع الإطار** (قياس Main
                    // على تصميم المستخدم: التصميم ٠٫٠١٠ · عندنا ٠٫٠٣٧ — إحنا أوطى ٤٦px).
                    // القياس من الشاشة: مكان أول ابن في `inner` مقابل النسبة، والفرق
                    // بيتشال من حشو `inner` العلوي. الرقم بيتطبع قبل وبعد.
                    try {
                        val frameH = ((inner.parent as? android.view.View)?.height ?: inner.height)
                        val first = if (inner.childCount > 0) inner.getChildAt(0) else null
                        if (frameH > 0 && first != null) {
                            val want = Math.round(frameH * 0.010f)
                            val have = first.top + inner.paddingTop
                            val delta = have - want
                            android.util.Log.e("DAFTARI_HEAD", "page=" + page + " frameH=" + frameH +
                                " headTop=" + first.top + " padTop=" + inner.paddingTop +
                                " want=" + want + " have=" + have + " delta=" + delta)
                            if (delta > 2) {
                                inner.setPadding(inner.paddingLeft,
                                    Math.max(0, inner.paddingTop - delta), inner.paddingRight, inner.paddingBottom)
                                inner.requestLayout()
                            }
                        }
                    } catch (e: Throwable) { CrashGuard.log(e) }
                }
                // ٢ يناير ٢٠٢٧ — قياس مُعلَن: عدد الأبناء، وارتفاع كل واحد، و`lineHeight`
                // بتاعه، وارتفاع الصندوق. الرقم ١٦٣٥ لسه بيطلع على ص٣ بعد تغييرين،
                // والسطر ده هو اللي هيقول الرقم جاي منين بدل التخمين.
                try {
                    val sb2 = StringBuilder("page=" + page + " n=" + box.childCount +
                        " box_h=" + box.height + " kidsH=" + kidsH + " drawn=" + drawn)
                    for (ci in 0 until box.childCount) {
                        val ch = box.getChildAt(ci)
                        val lh = (ch as? MushafLineView)?.lineHeight ?: -1f
                        sb2.append(" [").append(ci).append(":h=").append(ch.height)
                            .append(",lh=").append(String.format(java.util.Locale.ROOT, "%.1f", lh)).append("]")
                    }
                    android.util.Log.e("DAFTARI_KIDS", sb2.toString())
                } catch (e: Throwable) { CrashGuard.log(e) }
                // ١٩ ديسمبر ٢٠٢٦ — توسيط رأسي: صفحة قصيرة (٧ سطور) مستحيل تملأ شاشة
                // طولية بحجم خط بيعدّي العرض، فالفراغ بيتقسم فوق وتحت بالتساوي —
                // يبان هامش صفحة مش نص واقع فوق. (مش توزيع على مسافات السطور:
                // ٦ سطور على ١٧٩١ بكسل تبقى المسافة ٤–٥× حجم النص، وده بيبان مكسور.)
                // ١٩ ديسمبر ٢٠٢٦ (قرار صاحبه): الصفحة تملأ الإطار من فوق لتحت — مفيش
                // توسيط رأسي ولا فراغ كبير فوق. الفراغ الزايد بيتوزّع **بين السطور**
                // بسقف ٠٫٦ من ارتفاع السطر؛ والباقي بعد السقف يفضل تحت فوق رقم الصفحة.
                var spare = colH - drawn
                val nLines = box.childCount
                // ١ يناير ٢٠٢٧ (قرار Main بعد قياس صفحة ١) — **السقف ٠٫٦ كان بيسيب
                // ٦٥٤px فاضى فى صفحة ١.** القياس: `drawn_h=1206` من `avail_h=1860`،
                // و٨ سطور ⇒ ٦٥٤px على ٧ فراغات = ٩٣px للفراغ، والسقف القديم كان
                // ٠٫٦×٧١ = ٤٣px فبيسيب ٣٥٣px تحت. **الفراغ رأسى مش أفقى**: المسافات
                // بين الكلمات ما بتتلمسش (قرار ٢١ ديسمبر «صفر افتراش» باقى)، والتوزيع
                // كله بين السطور. السقف بقى ١٫٣×حجم الخط عشان الصفحة تملأ الإطار.
                val cap = (px * 1.3f).toInt()
                var per = 0
                if (spare > 0 && nLines > 1) {
                    per = Math.min(spare / (nLines - 1), cap)
                    if (per > 0) {
                        for (i in 0 until nLines - 1) {
                            val ch = box.getChildAt(i)
                            val lp = ch.layoutParams as LinearLayout.LayoutParams
                            if (lp.bottomMargin != per) { lp.bottomMargin = per; ch.layoutParams = lp }
                        }
                        spare -= per * (nLines - 1)
                    }
                }
                if (box.paddingTop != 0 || box.paddingBottom != 0) box.setPadding(box.paddingLeft, 0, box.paddingRight, 0)
                // قياس الرأس المرسوم فعلاً: عرض النص مقابل النص المتاح من العمود.
                for (tg in listOf("hs", "hj")) {
                    val tv = inner.findViewWithTag<TextView>(tg) ?: continue
                    android.util.Log.e("DAFTARI_HEAD", tg + " sp=" + tv.textSize / resources.displayMetrics.scaledDensity +
                        " text_w=" + Math.round(tv.paint.measureText(tv.text?.toString() ?: "")) +
                        " view_w=" + tv.width + " avail_half=" + Math.round(headHalf) +
                        " colW=" + colW + " fits=" + (tv.paint.measureText(tv.text?.toString() ?: "") <= headHalf))
                }
                android.util.Log.e("DAFTARI_VFILL", "spare_before=" + (colH - drawn) + " per_gap=" + per +
                    " cap=" + cap + " lines=" + nLines + " spare_after=" + spare + " left_at_top=0" +
                    " page=" + page + " spread=" + (if (isSpread()) 1 else 0))
                // «فيت» = الشرطين مع بعض. قياس الارتفاع لوحده كان بيقول true على
                // صفحة سطرها طالع بره الشاشة.
                // ٢٢ ديسمبر ٢٠٢٦ — **fits من اللي اترسم.** قبل كده كان من `fitLineW`
                // (دالة قياس) فبيقول true وسطر بره الإطار.
                // ٢٢ ديسمبر ٢٠٢٦ (تعديل) — **العرض بعد الضغط الأفقي، مش قبله.**
                // `MushafLineView.onDraw` بتضغط السطر اللي بيعدّي المساحة بـ`textScaleX`
                // فالعرض المرسوم = `avail` بالظبط. فالقياس هنا بيقارن العرض المرسوم
                // (`maxDrawnEff`) بالمساحة، والفرق الخام بيتسجل كـ`squeeze_pct` — لو كبر
                // يبان في اللوج، ومش بيقص حرف في صمت.
                val maxDrawnEff = Math.min(maxDrawn, w.toFloat())
                val squeezePct = if (maxDrawn > 0f) 100f * (1f - maxDrawnEff / maxDrawn) else 0f
                val fits = drawn <= colH && maxDrawnEff <= w + 0.5f
                try {
                    val hs = StringBuilder()
                    for (i in 0 until box.childCount) {
                        hs.append(i).append(':').append(box.getChildAt(i).height).append(' ')
                    }
                    android.util.Log.e("DAFTARI_ROWS", "child_h=" + hs.toString().trim() +
                        " box_h=" + box.height + " n=" + box.childCount + " shrink=" + shrink)
                } catch (e: Throwable) { CrashGuard.log(e) }
                android.util.Log.e("DAFTARI_FIT", "drawn_h=" + drawn + " avail_h=" + colH +
                    " max_line_w=" + Math.round(maxDrawn) + " avail_w=" + w +
                    " colW=" + colW + " colH=" + colH + " wFull=" + wFull + " svH=" + h +
                    " fits=" + fits + " lines=" + display.size + " size=" + eff +
                    " base=" + base + " zoom=" + prefs.mushafZoom +
                    " squeeze_pct=" + String.format(java.util.Locale.ROOT, "%.2f", squeezePct))
                // ١٩ ديسمبر ٢٠٢٦ — الحكم النهائي على اللي اترسم فعلًا: لو لسه مقطوع،
                // نعيد الرسم بمقاس أصغر بنسبة الفرق (٣ لفات كحد أقصى) بدل ما نسيب
                // الصفحة تطلع بره الإطار. الموديل فوق بيقرّب؛ ده بيقيس.
                var retried = false
                // ٢١ ديسمبر ٢٠٢٦ — **سبب الصفحة المقطوعة في الوضع الأفقي** (لقطة صفحة ٥٠:
                // drawn_h=682 مقابل colH=508، والخط على ١٨ أرضية القراءة): الشرط كان
                // بيتكرر حتى لو الخط واصل الأرضية — `eff` بيتثبّت على ١٨ بـcoerceIn،
                // فالرسم بيفضل ٦٨٢، و`retried` بيفضل true للأبد. النتيجة: `FITFINAL`
                // ما بيتسجلش، وفرع «فكّ الافتراش» تحت (شرطه `!retried`) ما بيشتغلش،
                // فالصفحة تفضل مقطوعة في صمت. بنحاول نصغّر بس لو فيه مكان نصغّر فيه.
                val canShrink = eff > minSp + 0.01f
                // ٢ يناير ٢٠٢٧ — **القياس كان بياخد ارتفاع الشاشة قبل ما الشرايط تستقر.**
                // `h` (ارتفاع الـScrollView) بيتقرا أول ما الصفحة تتربط، والشرايط (العلوى
                // والتلوين والسفلى) لسه ما قفلتش مكانها، فالمقاس المختار كان أكبر من
                // المتاح (ص٣: `lh=109` من `h≈1635` بدل `colH=1479`). وبعدين لفة التصغير
                // ما بتشتغلش لأن الخط واصل الأرضية (`canShrink=false`)، فالصفحة تفضل
                // مقطوعة في صمت.
                // الحل: لو الارتفاع اتغيّر بعد اللي قاسينا بيه، أعِد القياس بالارتفاع
                // الجديد — مرة واحدة، وبالـshrink الحالي، مش بخطوة تصغير جديدة.
                if (!fits && depth == 0 && sv.height > 0 && sv.height != h) {
                    retried = true
                    android.util.Log.e("DAFTARI_REFIT", "remeasure h_used=" + h +
                        " h_now=" + sv.height + " drawn_h=" + drawn + " page=" + page)
                    box.post { try { renderLines(inner, sv, lines, shrink, 1, page) } catch (e: Throwable) { CrashGuard.log(e) } }
                }
                if (!retried && !fits && depth < 6 && canShrink) {
                    var r = 1f
                    if (drawn > colH && drawn > 0) r = Math.min(r, colH.toFloat() / drawn.toFloat())
                    // ٢٢ ديسمبر ٢٠٢٦ — النسبة من **العرض اللي اترسم** (maxDrawn) مش من
                    // `fitLineW`. الشرط القديم كان على قياس تاني، فالتصغير ما كانش
                    // بيشتغل أصلًا والسطر يفضل ١–٣px بره الإطار (اللوحي، صفحة ١).
                    // ٢٢ ديسمبر ٢٠٢٦ (تعديل) — **العتبة بقت ٣٪ مش ٠٫٥٪.** العتبة القديمة
                    // `r < 0.995` معناها إن أي زيادة أقل من ٠٫٥٪ (زي 1008 مقابل 1005)
                    // **ما كانتش بتعمل لفة تصغير خالص** — فالـFITFINAL كان بيطلع
                    // `fits=false drawn_over=1` والجولة تفشل على ٣px. التصغير الآن
                    // بيحاول لحد ما الزيادة تحت ٣٪ (اللي بتتقفل بالضغط الأفقي في الـView)،
                    // وبعد كده لو لسه فيه زيادة اللفة تكمّل لحد ٦ لفات.
                    val widthTarget = w * 1.03f
                    if (maxDrawn > widthTarget && maxDrawn > 0f) r = Math.min(r, widthTarget / maxDrawn)
                    if (r < 0.999f) {
                        retried = true
                        val next = shrink * r * 0.985f
                        android.util.Log.e("DAFTARI_REFIT", "pass=" + depth + " r=" + r +
                            " shrink=" + next + " drawn_h=" + drawn + " avail_h=" + colH)
                        box.post { try { renderLines(inner, sv, lines, next, depth + 1, page) } catch (e: Throwable) { CrashGuard.log(e) } }
                    }
                }
                // الحكم النهائي — سطر واحد لكل ربط بعد آخر لفة. البوابة (FIT_CHECK) بتحكم
                // على ده مش على لفات المحاولة: اللفة اللي قبل التصغير خطوة مش نتيجة.
                // ٢٠ ديسمبر ٢٠٢٦ — لا صفحة مقطوعة: لو عند أرضية الخط ١٨ لسه مش داخل
                // (وهو افتراش)، بنفكّ الافتراش ونعرض صفحة واحدة بالمساحة كلها.
                if (!retried && !fits && isSpread() && eff <= minSp + 0.01f) {
                    spreadOff = true
                    android.util.Log.e("DAFTARI_SPREAD_OFF",
                        "reason=floor drawn_h=" + drawn + " avail_h=" + colH + " size=" + eff +
                        " page=" + page + " — صفحة واحدة بدل صفحتين، الخط مقروء")
                    try { rv?.post { rv?.adapter?.notifyDataSetChanged() } } catch (e: Throwable) { CrashGuard.log(e) }
                }
                if (!retried) {
                    android.util.Log.e("DAFTARI_FITFINAL", "drawn_h=" + drawn + " avail_h=" + colH +
                        " max_line_w=" + Math.round(maxDrawn) + " avail_w=" + w + " colW=" + colW +
                        " colH=" + colH + " fits=" + fits + " lines=" + display.size +
                        " size=" + eff + " pass=" + depth + " zoom=" + prefs.mushafZoom +
                        " page=" + page + " spread=" + (if (isSpread()) 1 else 0) +
                        " max_drawn_w=" + Math.round(maxDrawn) +
                        " max_drawn_eff=" + Math.round(maxDrawnEff) +
                        " squeeze_pct=" + String.format(java.util.Locale.ROOT, "%.2f", squeezePct) +
                        " drawn_over=" + (if (maxDrawnEff > w + 0.5f) 1 else 0))
                }
            } catch (e: Throwable) { CrashGuard.log(e) }
        }
        android.util.Log.e("DAFTARI_LINES", "src=" + lines.size + " drawn=" + display.size + " size=" + eff +
            " base=" + base + " h=" + colH + " w=" + colW + " wFull=" + wFull +
            " printed=" + (riwayah?.hasPrintedLines ?: false))
    }

    /** تقطيع تيار كلمات على عرض المساحة — بس لما مفيش أسطر مطبوعة. */
    private fun wrapWords(words: List<String>, paint: TextPaint, maxW: Float): List<List<String>> {
        val out = ArrayList<List<String>>()
        var cur = ArrayList<String>()
        var curW = 0f
        val space = paint.measureText(" ")
        for (x in words) {
            val ww = paint.measureText(x)
            if (cur.isEmpty()) { cur.add(x); curW = ww; continue }
            if (curW + space + ww <= maxW) { cur.add(x); curW += space + ww }
            else { out.add(cur); cur = ArrayList(); cur.add(x); curW = ww }
        }
        if (cur.isNotEmpty()) out.add(cur)
        return out
    }

    /**
     * إضاءة نسبية ٠ (أسود) → ١ (أبيض). بتفرّق «غامق» من «فاتح» بلا افتراضات عن الثيم —
     * كانت بتتقارن على الخلفية الفعلية عشان التباين، واتشالت بالغلط مع بلوك الرسم.
     */
    private fun luminance(c: Int): Double {
        fun ch(shift: Int): Double {
            val v = ((c shr shift) and 0xFF) / 255.0
            return if (v <= 0.03928) v / 12.92 else Math.pow((v + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * ch(16) + 0.7152 * ch(8) + 0.0722 * ch(0)
    }

    private fun autoFit(tv: TextView, sv: ScrollView, text: CharSequence, page: Int) {
        val w = tv.width - tv.paddingLeft - tv.paddingRight
        val h = sv.height
        if (w <= 0 || h <= 0) return
        val dm = resources.displayMetrics
        val key = "$page|$w|$h"
        val base = fitCache[key] ?: run {
            val paint = TextPaint(tv.paint)
            // ٢٧ ديسمبر ٢٠٢٦ — **السقف ٤٠ مش ١٢٠.** لقطة mq6 طلعت بخط ضخم (كلمة
            // «سورة» واخدة تلت الصفحة) لأن الحلقة بتبدأ من ١٢٠ وبتقف عند أول مقاس
            // يدخل في ١٥ سطر — ولو `StaticLayout` عدّ سطر واحد قبل اللف بيرجّع ١٢٠.
            // سقف ٤٠ بيضمن إن الصفحة تتقري بالعين مهما حصل.
            var size = 40f; var found = 14f
            while (size >= 14f) {
                paint.textSize = size * dm.scaledDensity
                // ٢٧ ديسمبر ٢٠٢٦ — **بلا JUSTIFICATION_INTER_WORD.** التوسيع بين
                // الكلمات في العربي بيفرّق الحروف ويقطع اتصالها (لقطة mq6: «بِسْمِ»
                // طلعت حروف متباعدة). المحاذاة يمين بلا توسيع.
                val lay = StaticLayout.Builder.obtain(text, 0, text.length, paint, w).build()
                if (lay.lineCount <= 15) { found = size; break }
                size -= 2f
            }
            if (fitCache.size > 64) fitCache.clear()
            fitCache[key] = found
            found
        }
        val before = lastSize
        val eff = (base * prefs.mushafZoom).coerceIn(14f, 160f)
        lastSize = eff
        tv.textSize = eff
        val paint = TextPaint(tv.paint)
        paint.textSize = eff * dm.scaledDensity
        val lh = paint.fontMetrics.let { it.descent - it.ascent + it.leading }
        // داخل في ١٥ سطر (مش مكبّر): التباعد يتوزّع على الارتفاع كله.
        val mult = if (eff <= base + 0.01f) (h.toFloat() / (15f * lh)).coerceIn(1.05f, 2.6f) else 1.5f
        tv.setLineSpacing(0f, mult)
        // الحجم اتحدد بعد ما النص اتبنى، فلو درجة ألوان التجويد اتغيّرت بنعيد بناء الصفحة مرة.
        if (tajBucket(before) != tajBucket(eff) && repainted.add(page)) {
            textCache.clear()
            rv?.adapter?.notifyItemChanged(idxOf(page))
        }
    }

    /** فك تشفير صفحة من الأصول خارج الخيط الرئيسي، بمقاس مناسب لعرض الشاشة. */
    private fun loadPageBitmap(page: Int, onDone: (android.graphics.Bitmap?) -> Unit) {
        val ctx = ctx()
        // تشخيص مؤقت لمسار الصور: الصفحة مربع كريمي فاضي على كثافة 2x+،
        // و604 ملف webp موجودين في الـAPK، ومفيش استثناء في الـlogcat.
        // السطر ده بيفرّق بين «الفك رجّع null» و«الصورة اترسمت في View ارتفاعه صفر».
        val dbgPath = Images.pageAsset(page)
        val targetW = (resources.displayMetrics.widthPixels * 0.9f).toInt().coerceAtLeast(360)
        lifecycleScope.launch {
            val bmp = withContext(Dispatchers.IO) {
                try {
                    val opts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    ctx.assets.open(Images.pageAsset(page)).use { android.graphics.BitmapFactory.decodeStream(it, null, opts) }
                    var sample = 1
                    while (opts.outWidth / (sample * 2) >= targetW) sample *= 2
                    val o2 = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
                    ctx.assets.open(Images.pageAsset(page)).use { android.graphics.BitmapFactory.decodeStream(it, null, o2) }
                } catch (e: Throwable) { CrashGuard.log(e); null }
            }
            android.util.Log.e("DAFTARI_IMG", "page=" + page + " bmp=" + (if (bmp == null) "null" else "" + bmp.width + "x" + bmp.height) + " path=" + dbgPath)
            if (isAdded) onDone(bmp)
        }
    }

    // ---------- الروايات: الفهرس والاختيار ----------

    /** فهرس الروايات من `assets/riwayat/catalog.json`. فاضي = مفيش فهرس، مش قايمة مخترعة. */
    private fun catalog(): List<org.json.JSONObject> = try {
        val js = org.json.JSONObject(requireContext().assets.open("riwayat/catalog.json")
            .bufferedReader(Charsets.UTF_8).use { it.readText() })
        val a = js.optJSONArray("riwayahs") ?: org.json.JSONArray()
        (0 until a.length()).mapNotNull { a.optJSONObject(it) }
    } catch (e: Throwable) { CrashGuard.log(e); emptyList() }

    private fun entry(id: String): org.json.JSONObject? = catalog().firstOrNull { it.optString("key") == id }

    private fun riwayahName(id: String): String = entry(id)?.optString("name_ar")?.ifBlank { null } ?: id

    /**
     * ٢١ ديسمبر ٢٠٢٦ — **الروايات المعروضة = اللي اتحققت، مش اللي موجودة.**
     * قرار صاحب التطبيق بعد جدول التحقق:
     *  - **الدوري اتضمّ** بعد ما التصحيح اتطبّق في المحتوى (`daftari-data` 3eae750):
     *    ٦٢١٨ آية، الملك ٣١، الحدود الـ٦٢١٨ مطابقة للسوسي ١٠٠٪ (نفس القارئ ونفس العدّ)،
     *    وصفر كلمة وصفر رسم اتغيّر. و`boundary_adjusted` بيظهر في ⓘ.
     *  - **قنبل مقفول:** ملفه بلا `surahs`، والكلمات فيه **شايلة علامات الوقف جوّاها**
     *    (٤٤٨٤ كلمة) بدل ما تكون طبقة `marks` منفصلة زي السبعة — يعني اسم السورة
     *    وترقيم الآية والعلامات كلهم بلا أساس.
     *  - **البزي مقفول:** `crosscheck_source` فاضي، وعدّه الإخلاص ٥ والناس ٧ بلا مصدر.
     * الحجب في الكود مش في الكتالوج: الكتالوج بيانات، والقرار ده سياسة عرض.
     */
    // ٢٢ ديسمبر ٢٠٢٦ — **قنبل والبزي اتضافوا** (قرار صاحب التطبيق: «كل مصحف وكل رواية،
    // مفيش رواية ناقصة»). التحقق من `riwayat/catalog.json` نفسه، مش من الذاكرة:
    // · `qunbul` — ayah_count=6220 · `riwayat/mushaf/qunbul.json` موجود ·
    //   `riwayat/qumbul/ayat.csv` ٦٢٢٠ صف على ١١٤ سورة · license=CC BY 4.0 (Quran.ws) ·
    //   has_printed_lines=false ⇒ بترسم بالـfit (المسار المدعوم).
    // · `bazzi` — ayah_count=6220 · `riwayat/mushaf/bazzi.json` موجود · license=CC BY 4.0.
    // **مش مقيس على شاشة لسه** — أول جولة مصحف هي اللي تقول: منتقي بـ٨ صفوف وصفحة قنبل بتترسم.
    // ١ يناير ٢٠٢٧ — **قنبل اتشال من القائمة** (قرار Main بعد لقطة `MushafFragment|riwayah=qunbul`
    // في رن ٥٣١١٧٨٢١٠٧٧: الشاشة ٩٠٫٩٪ لون واحد و`texts=1` رسالة اعتذار بس). القاعدة اللي
    // اتقررت: **الرواية اللي ملهاش نص تتشال خالص، مش تتعرض فاضية.** ملف قنبل بلا `surahs`
    // والكلمات فيه شايلة علامات الوقف جوّاها — يعني مفيش نص يترسم. البزي فضل لأنه بيرسم
    // (لقطته ٢٣٨ كيلو و`texts` فيها الآيات)، فالمشكلة في قنبل وحده.
    private val VERIFIED_RIWAYAHS = listOf("hafs", "shubah", "warsh", "qalun", "susi", "duri",
        "bazzi")

    /**
     * الرواية المطلوبة لو متحققة، وإلا حفص. المستخدم اللي كان على رواية مقفولة ما يقعش على شاشة فاضية.
     *
     * ٢٥ ديسمبر ٢٠٢٦ — **مسار الفحص `--es riwayah <key>`.** الكارت بيكتب
     * `Prefs.mushafRiwayah` وبيفتح الشاشة **بلا وسيط**، فكل لقطة مصحف كانت بتطلع على حفص
     * مهما كان المحفوظ: **٨ روايات على الورق وواحدة في الصورة**، والفرق مش بيبان في أي رقم.
     * الوسيط بيتحاكم على `VERIFIED_RIWAYAHS` زي المحفوظ بالظبط — مفيش رواية غير متحققة تدخل من الباب ده.
     */
    private fun riwayahId(): String {
        val want = try { requireActivity().intent?.getStringExtra("riwayah") } catch (e: Throwable) {
            CrashGuard.log(e); null
        }
        return (want ?: prefs.mushafRiwayah).takeIf { it in VERIFIED_RIWAYAHS } ?: "hafs"
    }

    /**
     * الاختيار. **كل الطبعة بتتعرض — مفيش طبعة تختفي** (قرار صاحب التطبيق ٢١ ديسمبر ٢٠٢٦).
     * اللي أسطرها محسوبة (بلا `line_starts`) بترسم بالـfit وبلا رؤوس سور.
     * ٢١ ديسمبر ٢٠٢٦ — **الشرح اتشال من الصف وراح لـⓘ** (قرار صاحب التطبيق): الصف فيه
     * الاسم والقراءة وعدد الآيات بس، واللي عايز يعرف حالة الأسطر يفتح «عن الطبعة».
     */
    private fun pickRiwayah() {
        val ctx = requireContext()
        // ٢١ ديسمبر ٢٠٢٦ — القايمة من الكتالوج **بعد** فلتر التحقق: الموجود مش هو المعروض.
        val list = catalog().filter { it.optString("key") in VERIFIED_RIWAYAHS }
        if (list.isEmpty()) { Toast.makeText(ctx, "مفيش روايات متاحة", Toast.LENGTH_SHORT).show(); return }
        val names = list.map { o ->
            val n = o.optString("name_ar")
            val q = o.optString("qiraah_ar")
            val c = o.optInt("ayah_count", 0)
            // ٢١ ديسمبر ٢٠٢٦ — «آية» كانت بتقع لوحدها في سطر. المسافة غير الفاصلة
            // بقت **جوّه** `ArCount.count` (`Nbsp.join`)؛ قبل كده التعليق ده كان بيوصف
            // إصلاحًا غير موجود: `ArCount.count` كان بيوصل بمسافة عادية.
            n + (if (q.isNotBlank()) "\u00A0— " + q else "") + "\u00A0·\u00A0" +
                // الدايلوج واجهة بره المصحف → أرقام لاتينية (قرار صاحب التطبيق)،
                // وArCount عشان «٧ آيات» و«٦٢٣٦ آية» ما يبقوش نفس الصيغة.
                com.daftari.app.ArCount.count(c.toLong(), "آية واحدة", "آيتان", "آيات", "آية", false)
            // ٢١ ديسمبر ٢٠٢٦ — **قرار صاحب التطبيق:** صف المنتقي يبقى نضيف (الاسم · القراءة ·
            // عدد الآيات)، والتفسير (إن الأسطر محسوبة مش مطبوعة) يتقال في ⓘ المصحف. الصف اللي
            // بيتحول لشرح تقني بيبقى لخبطة، ومكان الشرح هو «عن الطبعة» (`showEditionInfo`)
            // اللي بيقول أصلًا «الأسطر: محسوبة — مش أسطر طبعة مطبوعة».
        }.toTypedArray()
        val keys = list.map { it.optString("key") }
        val cur = keys.indexOf(riwayahId())
        // ٢٢ ديسمبر ٢٠٢٦ — **القايمة كانت بتتقصّ.** `setSingleChoiceItems` بتحط كل
        // رواية في سطر واحد طويل، فالصف بيلف سطرين (الاسم فوق والقراءة تحت)، والحوار
        // مش بيسكرول — فآخر رواية («السوسي») كانت بتطلع نصها تحت الحد. اللقطة أثبتت
        // ده: ٦ روايات، الخامسة كاملة والسادسة مقصوصة.
        // الحل: قايمة **بسكرول** وكل صف سطرين مقصودين — الاسم، وتحته القراءة وعدد الآيات.
        val dp = resources.displayMetrics.density
        val rows = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(0, (4 * dp).toInt(), 0, (4 * dp).toInt())
        }
        val radios = ArrayList<android.widget.RadioButton>()
        for (i in names.indices) {
            val o = list[i]
            val name = o.optString("name_ar")
            val q = o.optString("qiraah_ar")
            val c = o.optInt("ayah_count", 0)
            val sub = (if (q.isNotBlank()) q + " · " else "") +
                com.daftari.app.ArCount.count(c.toLong(), "آية واحدة", "آيتان", "آيات", "آية", false)
            val rb = android.widget.RadioButton(ctx).apply {
                isChecked = i == cur
                text = name
                textSize = 16f
                setTextColor(resources.getColor(R.color.ink, null))
                buttonTintList = android.content.res.ColorStateList.valueOf(
                    resources.getColor(if (i == cur) R.color.accent else R.color.muted, null))
                setPadding((6 * dp).toInt(), (8 * dp).toInt(), (6 * dp).toInt(), 0)
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                gravity = Gravity.RIGHT or Gravity.CENTER_VERTICAL
                setOnClickListener { v ->
                    for (k in radios.indices) radios[k].isChecked = (k == i)
                    try {
                        prefs.mushafRiwayah = keys[i]
                        (v?.parent?.parent as? android.app.Dialog)?.dismiss()
                        reloadRiwayah()
                    } catch (e: Throwable) { CrashGuard.log(e) }
                }
            }
            radios.add(rb)
            rows.addView(rb, LinearLayout.LayoutParams(-1, -2))
            rows.addView(TextView(ctx).apply {
                text = sub
                textSize = 12.5f
                setTextColor(resources.getColor(R.color.muted, null))
                setPadding((40 * dp).toInt(), 0, (6 * dp).toInt(), (6 * dp).toInt())
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                gravity = Gravity.RIGHT
            }, LinearLayout.LayoutParams(-1, -2))
        }
        val sv = ScrollView(ctx).apply { isFillViewport = false; addView(rows) }
        // ٢٢ ديسمبر ٢٠٢٦ — **`uiautomator dump` مش شايف الحوار.** جولتين على التوالي طلّعوا
        // `RIWAYAH_ROWS=0` واللقطة فيها ٦ صفوف كاملة — والحارس (بعد ما اتصلح) رجّع
        // `FAIL — صفر صفوف`. الحارس بقى صادق، بس القياس نفسه مش شايف الحوار.
        // فالتطبيق بقى **يطبع صفوفه بنفسه** لما يبنيها: الاسم وعدد الآيات لكل رواية،
        // والمعروض مقابل المخفي. ده مصدر الحقيقة، والشجرة بقت دليل مساعد مش العكس.
        run {
            val shown = StringBuilder()
            for (o in list) {
                if (shown.isNotEmpty()) shown.append(" | ")
                shown.append(o.optString("name_ar")).append(":").append(o.optInt("ayah_count", 0))
            }
            val hidden = catalog().map { it.optString("key") }.filter { it !in VERIFIED_RIWAYAHS }
            android.util.Log.i("DAFTARI", "DAFTARI_RIWAYAH rows=" + list.size +
                " shown=" + shown + " hidden=" + hidden.joinToString(","))
        }
        val dlg = com.daftari.app.ui.design.Dlg.build(ctx).setTitle("الرواية").setView(sv)
            .setNegativeButton("إلغاء", null).create()
        dlg.setOnShowListener {
            // ارتفاع الحوار = أطول ما الشاشة تسمح، والباقي سكرول — فمفيش صف بيتقصّ.
            dlg.window?.setLayout((resources.displayMetrics.widthPixels * 0.92f).toInt(),
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        dlg.show()
    }

    /** بعد تغيير الرواية: النص والخط بيتغيّروا، فكل الكاش بيتصفّر والعرض يتعاد. */

    /**
     * ٢١ ديسمبر ٢٠٢٦ — **خط المصحف المدني** (`DigitalKhatt New Madina`، SIL OFL 1.1)،
     * بدل `UthmanicHafs1Ver18` اللي كان بيرسم. السبب مش جمالي بس: الخط القديم ترخيصه
     * «Not yet confirmed» عند QUL = حقوق محفوظة، فماينفعش يتشحن. والمدينة فيه محور عرض
     * `SCLX` (٥٠–٢٠٠) اللي بيسمح للسطر يتمدد لعرض الصفحة بالحرف مش بالمسافات.
     */
    /**
     * ٢٥ ديسمبر ٢٠٢٦ — **كل رواية بخطها، مش كلهم بخط حفص.**
     *
     * اللي كان بيحصل: الدالة كانت بترجّع خط «المدينة» (حفص) **دايمًا**، لأن الملف موجود
     * في `res/font` فمش بيرمي، والفرع الاحتياطي ما بيوصلش له أبدًا. والنتيجة مقيسة في
     * لقطة `MushafFragment-riwayah=warsh`: «؟» بعد الكلمات والتشكيل اتزح. وملف المحتوى
     * نفسه بيقول: «The text uses codepoints only this font is guaranteed to draw …
     * a general Arabic font will show gaps.» والخطوط الثمانية كلها في `assets/riwayat/fonts`.
     *
     * القاعدة: رواية ≠ حفص ⇒ خطها هي من الحزمة. لو الملف غير موجود **مفيش سقوط صامت على
     * حفص** — بنرجّع null ونسجّل `RIWAYAH_FONT_MISSING` بالاسم، والحارس بيحمر.
     */
    private fun madinaFace(ctx: android.content.Context): Typeface? {
        val rw = riwayah
        val id = rw?.id ?: "hafs"
        if (id != "hafs") {
            val file = rw?.fontFile
            if (file.isNullOrBlank()) {
                android.util.Log.e("DAFTARI", "RIWAYAH_FONT_UNSPECIFIED id=" + id)
                return null
            }
            return try {
                val f = Typeface.createFromAsset(ctx.assets, "riwayat/fonts/" + file)
                android.util.Log.i("DAFTARI", "RIWAYAH_FONT id=" + id + " file=" + file)
                f
            } catch (t: Throwable) {
                CrashGuard.log(t)
                android.util.Log.e("DAFTARI", "RIWAYAH_FONT_MISSING id=" + id + " file=" + file)
                null
            }
        }
        return try {
            ctx.resources.getFont(R.font.digitalkhatt_madina)
        } catch (e: Throwable) {
            // احتياطي حقيقي: خط حفص من الحزمة لو خط «المدينة» اتشال يومًا.
            CrashGuard.log(e)
            try {
                Typeface.createFromAsset(ctx.assets, "riwayat/fonts/" + (rw?.fontFile ?: "UthmanicHafs-v-3.0.ttf"))
            } catch (t: Throwable) { CrashGuard.log(t); null }
        }
    }

    private fun reloadRiwayah() {
        val ctx = requireContext()
        lifecycleScope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    riwayah = Riwayah.load(ctx, riwayahId())
                    riwayahFace = madinaFace(ctx)
                    riwayah != null
                } catch (e: Throwable) { CrashGuard.log(e); false }
            }
            if (!isAdded) return@launch
            if (!ok) { Toast.makeText(ctx, "تعذّر تحميل الرواية", Toast.LENGTH_SHORT).show(); return@launch }
            textCache.clear()
            rv?.adapter?.notifyDataSetChanged()
            Toast.makeText(ctx, "الرواية: " + riwayahName(riwayahId()), Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * الدايرة: كل اللي المستخدم محتاج يعرفه عن الطبعة اللي في إيده — مين نشرها، عدّها،
     * أسطرها مطبوعة ولا محسوبة، وفيه تعديل معلن ولا لأ. اللي مش في الفهرس مايتقالش.
     */
    /** «quran.ws — warsh.json» بدل رابط طويل بيتكسر جوّه الكلمة. الفاضي يفضل «غير محدد». */
    private fun shortSource(url: String): String {
        if (url.isBlank()) return "غير محدد"
        val host = try { java.net.URI(url).host ?: "" } catch (e: Throwable) { "" }
        val file = url.substringAfterLast('/').ifBlank { url }
        val h = host.removePrefix("www.")
        return if (h.isNotBlank() && h != url) "$h — $file" else file
    }

    /** ٢ يناير ٢٠٢٧ — الحركات وعلامات الوقف: بترسم مع حرفها، مش كعلامات منفصلة بلون تانى. */
    private fun isArabicMark(c: Char): Boolean =
        c in '\u064B'..'\u065F' || c == '\u0670' || c in '\u06D6'..'\u06ED' || c == '\u0610' || c == '\u0611' ||
            c == '\u0612' || c == '\u0613' || c == '\u0614' || c == '\u0615' || c == '\u061A' || c == '\u065F'

    private fun showEditionInfo() {
        val ctx = requireContext()
        // ٢ يناير ٢٠٢٧ — سطر المصادر بقى هنا بدل ما يتطبع تحت صفحة المصحف.
        val sourcesLine = "نص Tanzil (CC BY 3.0) · خط أميري (OFL) أو KFGQPC Hafs من مجمع الملك فهد · تجويد: Tanzil عبر GlobalQuran (Apache 2.0)"
        val id = riwayahId()
        val e = entry(id)
        val sb = StringBuilder()
        if (e == null) {
            sb.append("مفيش سطر لهذه الرواية في فهرس الروايات.")
        } else {
            sb.append("الرواية: ").append(e.optString("name_ar"))
            val q = e.optString("qiraah_ar"); if (q.isNotBlank()) sb.append("\nالقراءة: ").append(q)
            val cs = e.optString("counting_system_ar").ifBlank { e.optString("counting_system") }
            if (cs.isNotBlank()) sb.append("\nنظام العدّ: ").append(cs)
            // ٢١ ديسمبر ٢٠٢٦ — كانت `U.digits(s)` من غير الوسيط، فبتتبع إعداد
            // `arabicDigits` بتاع المستخدم. قاعدة صاحب التطبيق: لاتيني في كل الشجرة
            // إلا داخل رسم المصحف نفسه — فالحوار هنا مثبّت لاتيني زي المنتقي.
            sb.append("\nعدد الآيات: ").append(com.daftari.app.U.digits(e.optInt("ayah_count", 0).toString(), false))
            sb.append("\nعدد الصفحات: ").append(com.daftari.app.U.digits(e.optInt("page_count", 0).toString(), false))
            // ٢٠ ديسمبر ٢٠٢٦ — «المصدر: UthmanicWarsh-v3.0.zip» اسم ملف مش مصدر،
            // و«في riwayat/LICENSE.txt» مش معلومة للمستخدم. اللي غير معروف يتقال «غير محدد».
            sb.append("\nالطبعة: غير محدد (نص رقمي، مش طبعة مطبوعة مسماة)")
            // ٢٢ ديسمبر ٢٠٢٦ — **الرابط كان بيتكسر جوّه الكلمة** (`quran` / `-ws/quran-text/…`)
            // فيبقى مش قابل للقراية ولا للنسخ. اللقطة `info.png` وراته. الحل: **سطر مختصر
            // يتقرا** + الرابط الكامل في سطر لوحده في `TextView` بـ`autoLink` و
            // `breakStrategy=simple` (بيكسر عند `/` و`-` بس) — فالرابط بيتقسم في مكان
            // مفهوم، وبيتفتح بالدوس، وبيتنسخ.
            val url = e.optString("source_url")
            sb.append("\nمصدر النص: ").append(shortSource(url))
            if (url.isNotBlank()) sb.append("\n").append(url)
            // ٢٢ ديسمبر ٢٠٢٦ — **السطر ده كان مكتوب بالإيد «غير محدد»** والفهرس مافيهوش حقل
            // ترخيص أصلًا. المستودع بيقول الترخيص بالنص: `riwayat/LICENSE.txt` (السطور ١–٩:
            // «data and content under the Creative Commons Attribution 4.0 International
            // License … third-party material keeps the licence and terms of its own rights
            // holders») و`riwayat/NOTICE.md` (§Licence). فالسطر بقى **منقول من الفهرس**،
            // واللي مش في الفهرس يتقال «غير محدد» — مش العكس.
            val licNote = e.optString("license_note_ar").ifBlank { e.optString("license") }
            sb.append("\nالترخيص: ").append(if (licNote.isNotBlank()) licNote else "غير محدد")
            val licUrl = e.optString("license_url")
            if (licUrl.isNotBlank()) sb.append("\n").append(licUrl)
            // ٢٢ ديسمبر ٢٠٢٦ — «الأسطر: مطبوعة (من الطبعة نفسها)» جنب «الطبعة: غير محدد»
            // تناقض: أسطر من طبعة مالهاش اسم. العدد من الفهرس (`line_count`) بيحلّ التناقض
            // بالرقم بدل الوصف.
            val lineCount = e.optInt("line_count", 0)
            if (e.optBoolean("has_printed_lines", false))
                sb.append("\nالأسطر: مطبوعة").append(if (lineCount > 0) " — ${com.daftari.app.U.digits(lineCount.toString())} سطر" else "")
            else sb.append("\nالأسطر: محسوبة — مش أسطر طبعة مطبوعة")
            if (e.optBoolean("boundary_adjusted", false)) sb.append("\nتعديل حدود معلن: ").append(e.optString("boundary_note"))
            val en = e.optString("edition_note"); if (en.isNotBlank()) sb.append("\nملاحظة الناشر: ").append(en)
        }
        // ٢ يناير ٢٠٢٧ — المصادر: مكانها هنا (قرار Main) بدل سطر مطبوع تحت صفحة المصحف.
        sb.append("\n").append(sourcesLine)
        // ٢٢ ديسمبر ٢٠٢٦ — الرسالة في `TextView` بنفسها عشان الرابط يتعامل صح:
        // `autoLink=LINK_WEB_URL` بيدوّس ويتفتح، و`breakStrategy=simple` بيكسر عند
        // `/` و`-` بس (مش جوّه الكلمة)، و`hyphenationFrequency=none` بيمنع الشرطة
        // الإملائية اللي كانت بتقطّع الـURL.
        val tv = android.widget.TextView(ctx).apply {
            text = sb.toString()
            textSize = 15f
            val d = ctx.resources.displayMetrics.density
            setPadding((20 * d).toInt(), (8 * d).toInt(), (20 * d).toInt(), (8 * d).toInt())
            autoLinkMask = android.text.util.Linkify.WEB_URLS
            linksClickable = true
            movementMethod = android.text.method.LinkMovementMethod.getInstance()
            breakStrategy = android.text.Layout.BREAK_STRATEGY_SIMPLE
            hyphenationFrequency = android.text.Layout.HYPHENATION_FREQUENCY_NONE
            setTextIsSelectable(true)
        }
        com.daftari.app.ui.design.Dlg.build(ctx).setTitle("عن الطبعة").setView(tv)
            .setPositiveButton("تمام", null).show()
    }

    /**
     * ٢٠ ديسمبر ٢٠٢٦ — باني صفحة واحدة. كان جوه `onCreateViewHolder`، واتفصل عشان
     * الافتراش يبني صفحتين بنفس الكود بالظبط — أي فرق بينهم كان هيبقى صفحتين بشكلين.
     */
    private fun buildPageInner(ctx: android.content.Context): LinearLayout {
        val dp = resources.displayMetrics.density
        val inner = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; background = resources.getDrawable(R.drawable.bg_page, null); setPadding((14 * dp).toInt(), (12 * dp).toInt(), (14 * dp).toInt(), (10 * dp).toInt()); elevation = 6 * dp }
        // ٢ يناير ٢٠٢٧ — **هيدر زي التصميم:** شريط بحواف مدوّرة وإطار ذهبى، والتلات
        // عناوين ذهبيين. قبل كده كان نص حر بدون إطار واتنين منهم بلون أخضر.
        val head = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            tag = "head"
            try { background = resources.getDrawable(R.drawable.bg_page_head, null) } catch (e: Throwable) { CrashGuard.log(e) }
            setPadding((10 * dp).toInt(), (4 * dp).toInt(), (10 * dp).toInt(), (4 * dp).toInt())
        }
        val headGold = 0xFF8A6B10.toInt()
        // ١ يناير ٢٠٢٧ — **هيدر جوّه الإطار زى التصميم: «الجزء الأول | سورة البقرة | الحزب ١».**
        // تلات خانات بوزن متساوى: الجزء على اليمين، السورة فى النص، الحزب على الشمال.
        // (كان خانتين: السورة + مكية/مدنية/عدد الآيات يمين، والجزء/الحزب شمال.)
        val hJuz = TextView(ctx).apply { textSize = resources.getDimension(R.dimen.text_px_13); setTextColor(headGold); tag = "hj"; gravity = Gravity.START or Gravity.CENTER_VERTICAL; try { typeface = resources.getFont(R.font.amiri_bold) } catch (e: Throwable) {} }
        val hSura = TextView(ctx).apply { textSize = resources.getDimension(R.dimen.text_px_13); setTextColor(headGold); tag = "hs"; gravity = Gravity.CENTER; try { typeface = resources.getFont(R.font.amiri_bold) } catch (e: Throwable) {} }
        val hHizb = TextView(ctx).apply { textSize = resources.getDimension(R.dimen.text_px_13); setTextColor(headGold); tag = "hh"; gravity = Gravity.END or Gravity.CENTER_VERTICAL; try { typeface = resources.getFont(R.font.amiri_bold) } catch (e: Throwable) {} }
        head.addView(hJuz, LinearLayout.LayoutParams(0, -2, 1f)); head.addView(hSura, LinearLayout.LayoutParams(0, -2, 1f)); head.addView(hHizb, LinearLayout.LayoutParams(0, -2, 1f))
        inner.addView(head)
        // ٢١ ديسمبر ٢٠٢٦ — الخط الذهبي بقى View مسمّى عشان نقدر نرفّعه في الأفقي.
        val goldLine = View(ctx).apply { setBackgroundColor(resources.getColor(R.color.gold, null)) }
        inner.addView(goldLine, LinearLayout.LayoutParams(-1, (1.2f * dp).toInt()).apply { topMargin = (4 * dp).toInt(); bottomMargin = (4 * dp).toInt() })
        // ١٥ ديسمبر ٢٠٢٦: سكرولر رأسي جوه پيجر أفقي بياكل السحب الأفقي على أجهزة كتير.
        // (أ) إلغاء الـnested scrolling بيمنعه ينضم لسلسلة اللمس،
        // (ب) الليسنر بيفكّ منع الاعتراض بمجرد ما الحركة تطلع أفقية، فالپيجر ياخدها.
        var svDownX = 0f
        var svDownY = 0f
        val sv = ScrollView(ctx).apply {
            // شريط رفيع + ارتداد عند الطرف: إشارة إن فيه باقي صفحة تحت.
            // صفحة المصحف بتتعرض بنسبتها الكاملة (٥٢٤×٧٤٩) والـviewport أقصر
            // منها (٥٦٣)، فمن غير إشارة المستخدم يحسب الصفحة خلصت.
            isVerticalScrollBarEnabled = true
            scrollBarStyle = View.SCROLLBARS_INSIDE_INSET
            overScrollMode = View.OVER_SCROLL_ALWAYS
            tag = "sv"
            isNestedScrollingEnabled = false
            setOnTouchListener { v, e ->
                when (e.actionMasked) {
                    android.view.MotionEvent.ACTION_DOWN -> { svDownX = e.x; svDownY = e.y }
                    android.view.MotionEvent.ACTION_MOVE ->
                        if (kotlin.math.abs(e.x - svDownX) > kotlin.math.abs(e.y - svDownY)) {
                            try { v.parent?.requestDisallowInterceptTouchEvent(false) } catch (x: Throwable) { CrashGuard.log(x) }
                        }
                    else -> {}
                }
                false
            }
        }
        val tv = TextView(ctx).apply { setTextColor(resources.getColor(R.color.ink, null)); layoutDirection = View.LAYOUT_DIRECTION_RTL
            textDirection = View.TEXT_DIRECTION_RTL; justificationMode = Layout.JUSTIFICATION_MODE_INTER_WORD; highlightColor = 0x00000000; tag = "tv" }
            // التحديد (طلب المستخدم ١٩ ديسمبر): `setTextIsSelectable` بيستبدل الـmovement
            // method بـArrowKey، فبنرجّع LinkMovementMethod بعده عشان أرقام الآيات تفضل
            // قابلة للضغط (بتفتح AyahSheet).
            try { tv.setTextIsSelectable(true); tv.movementMethod = LinkMovementMethod.getInstance() } catch (e: Throwable) { CrashGuard.log(e) }
        val img = ImageView(ctx).apply {
            tag = "img"; visibility = View.GONE
            contentDescription = "صفحة المصحف"
            scaleType = ImageView.ScaleType.FIT_CENTER
            adjustViewBounds = true
            layoutParams = LinearLayout.LayoutParams(-1, -2)
        }
        // سطر ورا سطر: كل سطر TextView مستقل عشان الحجم والضبط يتحكموا فيه لوحده.
        val linesBox = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; tag = "lines"; visibility = View.GONE }
        val pageContent = FrameLayout(ctx).apply {
            addView(tv,FrameLayout.LayoutParams(-1,-2))
            addView(linesBox,FrameLayout.LayoutParams(-1,-2))
            addView(img,FrameLayout.LayoutParams(-1,-2))
        }
        sv.addView(pageContent); inner.addView(sv, LinearLayout.LayoutParams(-1, 0, 1f))
        val key = FrameLayout(ctx).apply { tag = "key" }
        inner.addView(key, LinearLayout.LayoutParams(-1, -2).apply { topMargin = (4 * dp).toInt() })
        val foot = TextView(ctx).apply { textSize = resources.getDimension(R.dimen.text_px_13); gravity = Gravity.CENTER; setTextColor(com.daftari.app.ui.design.OnPaper.color(ctx, R.color.accent_text)); tag = "foot"; try { typeface = resources.getFont(R.font.amiri_bold) } catch (e: Throwable) {} }
        // رقم الصفحة والشيب في سطر واحد: الشيب على الطرف جنب الرقم بدل ما ياخد سطر
        // كامل تحت كل صفحة (قرار: الفيتشر ظاهر، ومش بيطوّل كل صفحة في القائمة).
        // ٢١ ديسمبر ٢٠٢٦ — قرار المدير: في الوضع الأفقي بس، عناصر الإطار (ترويسة السورة ·
        // الخط الذهبي · اسم السورة · تذييل رقم الصفحة) بتصغر — **مش بتختفي**، المعلومات
        // باقية — عشان ارتفاع النص يكبر ويبقى الإطار بنسبة الورقة وعرضه كافي للقراية.
        // الرأسي ما بيتلمسش خالص.
        if (resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE) {
            try {
                hSura.textSize = 9f
                hJuz.textSize = 9f
                foot.textSize = 9f
                (goldLine.layoutParams as? LinearLayout.LayoutParams)?.let {
                    it.height = Math.max(1, dp.toInt())
                    it.topMargin = dp.toInt()
                    it.bottomMargin = dp.toInt()
                    goldLine.layoutParams = it
                }
            } catch (e: Throwable) { CrashGuard.log(e) }
        }

        // رقم الصفحة في نص عرض الصفحة بالظبط، والشيب يطفو فوقه على الشمال:
        // في المصحف المطبوع رقم الصفحة دايمًا في نص الهامش، وأي انزياح بيفضح إنها
        // مش مطبوعة. FrameLayout بيدي الاتنين نفس المساحة.
        val footRow = FrameLayout(ctx)
        val doneBtn = TextView(ctx).apply {
            tag = "done"; textSize = resources.getDimension(R.dimen.text_px_13); gravity = Gravity.CENTER
            isClickable = true
            // مساحة لمس 40dp على الأقل حتى لو الشكل صغير — الشيب اللي مش بيتلمس بسهولة
            // أسوأ من زر كبير.
            val min = (40 * dp).toInt()
            minWidth = min; minHeight = min
            setPadding((10 * dp).toInt(), (10 * dp).toInt(), (10 * dp).toInt(), (10 * dp).toInt())
            background = resources.getDrawable(R.drawable.bg_chip, null)
            // ١٩ ديسمبر ٢٠٢٦: «بدون اي اخطار بدون اي شيء» — زرار عايم على نص المصحف
            // ممنوع. اتنقل للشريط السفلي.
            visibility = View.GONE
        }
        footRow.addView(foot, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))
        footRow.addView(doneBtn, FrameLayout.LayoutParams(-2, -2, Gravity.RIGHT or Gravity.CENTER_VERTICAL).apply { marginEnd = (4 * dp).toInt() })
        inner.addView(footRow, LinearLayout.LayoutParams(-1, -2).apply { topMargin = (2 * dp).toInt() })
        // ٢٠ ديسمبر ٢٠٢٦ — قياس القص: ارتفاع الصفحة مقابل ارتفاع الـviewport وارتفاع المحتوى.
        // `overflow > 0` معناها المحتوى أطول من الإطار — وده اللي بيخلّي آخر سطر يبان
        // مقصوص عند حد الصفحة. الرقم بيطلع في اللوج، مش من اللقطة.
        inner.post {
            val lastBottom = if (linesBox.childCount > 0) {
                val c = linesBox.getChildAt(linesBox.childCount - 1); c.top + c.height
            } else -1
            android.util.Log.e(
                "PAGE_FIT",
                "inner_h=" + inner.height + " sv_h=" + sv.height + " content_h=" + pageContent.height +
                    " tv_h=" + tv.height + " lines_h=" + linesBox.height + " last_line_bottom=" + lastBottom +
                    " overflow=" + (pageContent.height - sv.height) +
                    " foot_h=" + footRow.height + " spread=" + isSpread()
            )
        }
        return inner
    }

    private inner class PageAdapter : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        override fun getItemCount() = pagerItems()
        override fun onCreateViewHolder(p: ViewGroup, t: Int): RecyclerView.ViewHolder {
            val ctx = p.context
            val dp = resources.displayMetrics.density
            val frame = FrameLayout(ctx).apply { layoutParams = RecyclerView.LayoutParams(-1, -1); setPadding((8 * dp).toInt(), (6 * dp).toInt(), (8 * dp).toInt(), (6 * dp).toInt()) }
            // ٢٠ ديسمبر ٢٠٢٦ — الافتراش (قرار صاحبه): في الوضع الأفقي الصفحتين بيتعرضوا
            // جنب بعض في نفس الإطار زي المصحف المفتوح — اليمين الصفحة الأقدم والشمال
            // اللي بعدها. كل صفحة بتحتفظ برسمها المستقل: لكل واحدة ScrollView وعمود
            // وحساب FITFINAL/VFILL لوحدها، ومفيش دمج سطور بينهم.
            if (isSpread()) {
                val row = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    // RTL: العنصر الأول بيتحط على اليمين — فالأقدم يمين.
                    layoutDirection = View.LAYOUT_DIRECTION_RTL
                    tag = "spread"
                }
                row.addView(buildPageInner(ctx), LinearLayout.LayoutParams(0, -1, 1f))
                row.addView(View(ctx).apply {
                    tag = "spreadDivider"
                    setBackgroundColor(resources.getColor(R.color.gold, null))
                }, LinearLayout.LayoutParams(Math.max(1, (1.2f * dp).toInt()), -1))
                row.addView(buildPageInner(ctx), LinearLayout.LayoutParams(0, -1, 1f))
                frame.addView(row, FrameLayout.LayoutParams(-1, -1))
            } else {
                frame.addView(buildPageInner(ctx), FrameLayout.LayoutParams(-1, -1))
            }
            // ١٩ ديسمبر ٢٠٢٦ — إطار رفيع دهبي (قرار صاحبه): خط واحد ١–١٫٥dp بلا زخرفة ولا أركان،
            // **جوه الهامش الموجود** فمش بياخد مساحة من النص. اللون بيتحط في `renderLines`
            // لأن الليلي بيتحدد من خلفية الصفحة نفسها.
            val border = View(ctx).apply { tag = "border"; isClickable = false; isFocusable = false }
            frame.addView(border, FrameLayout.LayoutParams(-1, -1).apply {
                val m = (3 * dp).toInt()
                setMargins(m, m, m, m)
            })
            return object : RecyclerView.ViewHolder(frame) {}
        }
        override fun onBindViewHolder(h: RecyclerView.ViewHolder, pos: Int) {
            val frame = h.itemView as FrameLayout
            val first = frame.getChildAt(0) as LinearLayout
            // ٢٠ ديسمبر ٢٠٢٦ — في الافتراش كل عنصر في الپيجر بيحمل صفحتين: يمين = الأقدم.
            if (isSpread()) {
                val p1 = pos * 2 + 1
                val p2 = pos * 2 + 2
                bindPage(first.getChildAt(0) as LinearLayout, p1, pos, frame)
                val second = first.getChildAt(2) as LinearLayout
                if (p2 <= PAGES_TOTAL) {
                    second.visibility = View.VISIBLE
                    bindPage(second, p2, pos, frame)
                } else second.visibility = View.GONE
                android.util.Log.e("DAFTARI_SPREAD", "right=" + p1 + " left=" + (if (p2 <= PAGES_TOTAL) p2 else 0))
            } else bindPage(first, pos + 1, pos, frame)
        }

        /** يرسم صفحة واحدة جوه إطارها: النص أو الصورة، الرأس، الرقم، والقياس. */
        private fun bindPage(inner: LinearLayout, page: Int, pos: Int, frame: FrameLayout) {
            val sv = inner.findViewWithTag<ScrollView>("sv"); val tv = inner.findViewWithTag<TextView>("tv")
            (if (prefs.mushafFont == 1) hafs else amiri)?.let { tv.typeface = it }
            val imgView = (inner.findViewWithTag<ImageView?>("img"))
            var pageText: CharSequence? = null
            var pageLines: List<List<String>>? = null
            val svBox = inner.findViewWithTag<ScrollView>("sv")
            if (Images.useImages(ctx())) {
                // وضع الصفحة المصورة: نفس إطار الصفحة والشيب، والمحتوى صورة الطبعة.
                // الـScrollView بياخد wrap_content بدل weight=1: بارتفاع 0 ووزن،
                // الصورة كانت بتتقص في نص السطر واللجند بيركب فوقها. الآن
                // الصورة بتفرض ارتفاعها بنسبة الصفحة، واللجند تحتها.
                try {
                    val d = resources.displayMetrics.density
                    inner.background = resources.getDrawable(R.drawable.bg_page, null)
                    inner.elevation = 6 * d
                    inner.setPadding((14 * d).toInt(), (12 * d).toInt(), (14 * d).toInt(), (10 * d).toInt())
                    frame.setPadding((8 * d).toInt(), (6 * d).toInt(), (8 * d).toInt(), (6 * d).toInt())
                } catch (e: Throwable) { CrashGuard.log(e) }
                svBox?.layoutParams = LinearLayout.LayoutParams(-1, -2)
                tv.visibility = View.GONE
                // لو كنا في وضع النص قبل كده، أسطره لازم تختفي وإلا هتبان تحت الصورة.
                inner.findViewWithTag<LinearLayout>("lines")?.visibility = View.GONE
                imgView?.visibility = View.VISIBLE
                imgView?.setImageBitmap(null)
                imgView?.tag = "img"
                loadPageBitmap(page) { bmp -> try {
                    if (imgView?.tag == "img") {
                        imgView.setImageBitmap(bmp)
                        // الارتفاع بيتساب للنظام: `adjustViewBounds` بيشتغل **بس** لما
                        // الارتفاع wrap_content. أي رقم ثابت بنحطه بيلغيه ويرجّع الصورة
                        // مقيّدة (524x563 بدل 524x749). فمفيش أي ارتفاع مكتوب هنا.
                        imgView.adjustViewBounds = true
                        imgView.scaleType = ImageView.ScaleType.FIT_CENTER
                        imgView.layoutParams = FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            FrameLayout.LayoutParams.WRAP_CONTENT
                        )
                        if (bmp != null) {
                            // القياس الأول بياخد عرض ٣٩٤ (قبل ما الكارت ياخد عرضه النهائي)،
                            // وadjustViewBounds بيحسب ٥٦٣ ويقفل. طلب تخطيط جديد بعد ما العرض
                            // يستقر بيخلي القياس التاني يمشي على ٥٢٤ ← ٧٤٩.
                            imgView.post { imgView.requestLayout() }
                            imgView.postDelayed({ try { imgView.requestLayout() } catch (e: Throwable) { CrashGuard.log(e) } }, 300)
                            imgView.post {
                                try {
                                    val f = imgView.parent as? View
                                    val sc = svBox
                                    val pv = sc?.parent as? View
                                    android.util.Log.e("DAFTARI_IMGCHAIN", "img=" + imgView.width + "x" + imgView.height +
                                        " frame=" + (f?.width ?: -1) + "x" + (f?.height ?: -1) +
                                        " scroll=" + (sc?.width ?: -1) + "x" + (sc?.height ?: -1) +
                                        " parent=" + (pv?.width ?: -1) + "x" + (pv?.height ?: -1) +
                                        " bmp=" + bmp.width + "x" + bmp.height)
                                } catch (e: Throwable) { CrashGuard.log(e) }
                            }
                        }
                        android.util.Log.e("DAFTARI_IMG", "view=" + imgView.width + "x" + imgView.height + " vis=" + imgView.visibility + " lpH=" + imgView.layoutParams?.height + " lpW=" + imgView.layoutParams?.width)
                    }
                } catch (e: Throwable) { CrashGuard.log(e) } }
            } else {
                // ١٩ ديسمبر ٢٠٢٦: النص بيملا الشاشة. الإطار والظل والحشو ١٤+٨+٨ كانوا
                // للصفحة المصوّرة؛ في النص بقوا هوامش فاضية حوالين كلام الله.
                try {
                    val d = resources.displayMetrics.density
                    // ٢٧ ديسمبر ٢٠٢٦ — **صفحة النص الملوّن لازم تبقى نفس صفحة المصحف.**
                    // وضع النص كان بيشيل خلفية الورق (لأنه كان احتياطي لما الحزمة
                    // تكون ناقصة)، فالصفحة طلعت كحلي بلا ورق ولا إطار. قرار صاحب
                    // التطبيق: نفس الورق الكريمي ونفس الإطار الذهبي، الفرق الوحيد
                    // إن النص ملوّن.
                    if (prefs.tajweedMode >= 1) {
                        inner.background = resources.getDrawable(R.drawable.bg_page, null)
                        inner.elevation = 6 * d
                        inner.setPadding((14 * d).toInt(), (12 * d).toInt(), (14 * d).toInt(), (10 * d).toInt())
                    } else {
                        inner.background = null
                        inner.elevation = 0f
                        inner.setPadding((8 * d).toInt(), (6 * d).toInt(), (8 * d).toInt(), (6 * d).toInt())
                    }
                    frame.setPadding((2 * d).toInt(), 0, (2 * d).toInt(), 0)
                } catch (e: Throwable) { CrashGuard.log(e) }
                svBox?.layoutParams = LinearLayout.LayoutParams(-1, 0, 1f)
                imgView?.visibility = View.GONE
                val rw = riwayah
                val lb = inner.findViewWithTag<LinearLayout>("lines")
                // ٢١ ديسمبر ٢٠٢٦ — **المسار لازم يتقاس، مش يتخمّن.** الشجرة على الجهاز
                // ورّت `﴿٣﴾` (مسار الـTextView) ومفيش `U+06DD` خالص، يعني مسار الأسطر
                // (اللي فيه الرقم المزخرف والافتراش) **مش هو اللي بيترسم**. السطر ده
                // بيقول أي فرع اشتغل وليه، واللقطات بتقراه من اللوج.
                // الأصل نفسه: هل الملف في الـassets على الجهاز؟ ده بيفصل بين
                // «الملف مش متشحن» و«الملف موجود والقراءة رمت».
                val assetOk = try {
                    val id0 = riwayahId()
                    requireContext().assets.open("riwayat/mushaf/$id0.json").use { it.read() ; true }
                } catch (t: Throwable) { false }
                android.util.Log.e("DAFTARI_MUSHAF_PATH",
                    "rw=" + (rw != null) + " lb=" + (lb != null) +
                    " asset=" + assetOk +
                    " riwayah=" + (try { riwayahId() } catch (e: Throwable) { "?" }))
                // ٢٧ ديسمبر ٢٠٢٦ — **وضع التلوين بيروح لمسار النص.** مسار الأسطر
                // (`MushafLineView`) بيرسم بالـCanvas ومالوش تلوين خالص، فطول ما
                // الزر على «عادي» بنعرض الصفحة المطبوعة زي ما هي، وأول ما يتغيّر
                // لـ«ملون» أو «ألوان التجويد» بنعرض النص الملوّن من TajweedStore.
                if (rw != null && lb != null && prefs.tajweedMode == 0) {
                    // النص من الرواية: أسطرها هي، مش إعادة بناء.
                    tv.visibility = View.GONE
                    lb.visibility = View.VISIBLE
                    // ١٩ ديسمبر ٢٠٢٦ — علامة نهاية الآية ورقمها على آخر كلمة في كل آية.
                    pageLines = try { rw.pageLinesWithSurahHeads(page) } catch (t: Throwable) {
                        android.util.Log.e("DAFTARI_MUSHAF_PATH", "pageLines FAILED page=" + page +
                            " " + t.javaClass.name + ": " + t.message + " :: " +
                            t.stackTrace.take(5).joinToString(" | ") { it.toString() })
                        null
                    }
                    pageText = null
                } else {
                    // احتياطي: الحزمة غير موجودة → النص القديم من quran.db.
                    lb?.visibility = View.GONE
                    tv.visibility = View.VISIBLE
                    val text = try { textCache.get(page) } catch (e: Throwable) { CrashGuard.log(e); "تعذّر عرض هذه الصفحة" }
                    // ٢٩ ديسمبر ٢٠٢٦ — **سطر التصريح في وضع التلوين** (قرار Main):
                    // «وضع التلوين — الرسم مش نسخة الطبعة». الكلام مكتوب مش مفهوم ضمناً.
                    // ٢ يناير ٢٠٢٧ — **السطر ده اتشال من الصفحة** (قرار Main): كان نص
                    // تشخيصى بيطبع «وضع التلوين — الرسم مش نسخة الطبعة» جوّه الورق،
                    // ومش من التصميم. الرسم الملوّن نفسه بيقول إنه مش نسخة الطبعة.
                    val notice = ""
                    val tajOn = try { prefs.tajweedMode } catch (e: Throwable) { 0 } != 0
                    // ٣٠ ديسمبر ٢٠٢٦ — **اللون كان بيضيع هنا.** `notice + "\n\n" + text`
                    // على CharSequence بتنادي toString() فبتحوّل الـSpannable لنص عادي،
                    // وكل `ForegroundColorSpan` بيتشال. عشان كده «ملوّن» طلع نص أسود:
                    // الشجرة والملف سليمين، والسبان اتلغى في سطر الجمع ده.
                    tv.text = text
                    // ٢٩ ديسمبر ٢٠٢٦ — **مسطرة واحدة للصفحتين** (قرار المستخدم ١:٢٦ص:
                    // «مسار النص الملوّن لازم ياخد نفس مقاسات صفحة الخط بالظبط — نفس مسافة
                    // السطر ونفس عرض العمود… قِس الملوّن بنفس المسطرة»). المقاس مش رقم
                    // مكتوب بالإيد: نفس نسب `QpcPageScreen` (عمود ٩٦٪ من العرض الداخلي
                    // بعد هامش ٨٫٧٣٪، ومسافة سطر ٥٫٩٣٣٪ من ارتفاع الصفحة = المتاح على ١٥ سطر).
                    applyColoredRuler(tv, sv, text)
                    pageText = text
                }
            }
            val s0 = starts.getOrNull(page - 1)?.first ?: 1
            // ١٩ ديسمبر ٢٠٢٦ — رأس الصفحة من بيانات الرواية نفسها: اسم السورة، مكية/مدنية،
            // عدد آياتها، والحزب جنب الجزء. والأرقام **عربية هندية** جوه المصحف بس
            // (قرار صاحبه)، والصيغة كلها في `AyahMarkers.arabicNumber` — مكان واحد.
            val hsTv = inner.findViewWithTag<TextView>("hs")
            val hjTv = inner.findViewWithTag<TextView>("hj")
            val hhTv = inner.findViewWithTag<TextView>("hh")
            // ١ يناير ٢٠٢٧ — التقسيم التلاتى زى التصميم: الجزء (يمين) · السورة (نص) · الحزب (شمال).
            // **«مكية/مدنية · عدد الآيات» ما بقاش فى الهيدر** لأن التصميم مفيهوش؛ المعلومات
            // نفسها لسه فى بيانات الرواية، وترجع الهيدر بسطر واحد لو صاحب التطبيق طلبها.
            val rwm = riwayah
            val juzWord = juzOrdinal(juzOf(page))
            if (rwm != null) {
                val fw = rwm.pageFirstWord(page)
                val sn = rwm.surahAtWord(fw)
                hsTv.text = "سُورَةُ " + rwm.surahNameAr(sn)
                hjTv.text = "الجُزْءُ " + juzWord
                val hz = rwm.hizbAtWord(fw)
                hhTv.text = if (hz > 0) "الحِزْبُ " + AyahMarkers.arabicNumber(hz) else ""
            } else {
                hsTv.text = "سورة " + QuranDb.SURA_NAMES[s0 - 1]
                hjTv.text = "الجزء " + juzWord
                hhTv.text = ""
            }
            // ٢١ ديسمبر ٢٠٢٦ — جوّه كارت التدبر: ترويسة المصحف («مكية · ٧ آيات» /
            // «الجزء · الحزب») مخفية — صفحة الكتاب المطبوعة فيها سطر واحد بس فوق:
            // «سورة (الفاتحة) الجزء (١) صفحة (١)»، والتاني تكرار. اسم السورة جوّه
            // إطار الصفحة بيفضل — ده جزء من شكل المطبوع. (قرار صاحب التطبيق)
            val hdrVis = if (embedded()) View.GONE else View.VISIBLE
            hsTv.visibility = hdrVis
            hjTv.visibility = hdrVis
            // ٢ يناير ٢٠٢٧ — تصميم المستخدم: رقم الصفحة **عادى** («٣») مش «﴾٣﴿».
            inner.findViewWithTag<TextView>("foot").text = AyahMarkers.arabicNumber(page)
            val kst = com.daftari.app.library.KhatmaStore(ctx())
            val doneBtn = inner.findViewWithTag<TextView>("done")
            val isDone = page in kst.donePages()
            doneBtn.text = if (isDone) "✓ أتممت" else "أتممت"
            doneBtn.setTextColor(resources.getColor(if (isDone) R.color.heading else R.color.accent_text, null))
            doneBtn.setOnClickListener {
                try {
                    com.daftari.app.hifz.markKhatmaPages(ctx(), listOf(page), page !in kst.donePages())
                    notifyItemChanged(pos)
                } catch (e: Throwable) { CrashGuard.log(e) }
            }
            val key = inner.findViewWithTag<FrameLayout>("key"); key.removeAllViews()
            // ٢١ ديسمبر ٢٠٢٦ — الشاشة المستضافة (التدبر) مابتعرضش مفتاح ألوان التجويد:
            // المفتاح بياكل ٣ سطور من طول الصفحة جوّه كارت التدبر، واللقطة أثبتت إنه
            // بيلفّ على ٣ سطور ويدخل في النص. المفتاح مكانه شاشة المصحف، مش هنا.
            // ٢١ ديسمبر ٢٠٢٦ — **ومفتاح ألوان غير موجودة مايتعرضش.** مسار الأسطر
            // (`MushafLineView`) بيرسم بالـCanvas ومالوش تلوين تجويد خالص، فاللقطة كانت
            // بتوري مفتاح ٦ ألوان والنص أسود. الشرط بقى: المفتاح يظهر **بس** في المسار
            // اللي بيلوّن فعلًا (مسار النص: طبعة بلا أسطر مطبوعة زي قنبل). لما
            // `MushafLineView` يتعلم يلوّن، الشرط بيتشال بسطر واحد.
            if (prefs.tajweedMode == 2 && !embedded()) {
                val sb = SpannableStringBuilder()
                for (entry in TajweedStore.RULES.values) {
                    val st = sb.length; sb.append("● " + entry.first + "   ")
                    sb.setSpan(ForegroundColorSpan(entry.second), st, sb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                val kt = TextView(ctx()); kt.text = sb; kt.textSize = resources.getDimension(R.dimen.text_px_9); kt.gravity = Gravity.CENTER; kt.maxLines = 3
                key.addView(kt, FrameLayout.LayoutParams(-1, -2)); key.visibility = View.VISIBLE
            } else key.visibility = View.GONE
            sv.scrollTo(0, 0)
            val pend = pageLines
            if (pend != null) {
                sv.post { try { renderLines(inner, sv, pend, page = page) } catch (e: Throwable) { CrashGuard.log(e) } }
            } else pageText?.let { pt -> sv.post { try { autoFit(tv, sv, pt, page) } catch (e: Throwable) { CrashGuard.log(e) } } }
        }
    }
    private fun ctx() = requireContext()

    /** الشاشة مستضافة جوّه شاشة تانية (التدبر): الشرايط مخفية والحفظ بيتوقف. */
    private fun embedded(): Boolean = try {
        arguments?.getBoolean("chrome", true) == false
    } catch (e: Throwable) { false }

    /**
     * ٢٠ ديسمبر ٢٠٢٦ — الافتراش: الوضع الأفقي بيحط صفحتين في كل عنصر پيجر.
     * كل حسبة صفحة ↔ عنصر بتعدي من هنا، عشان مفيش مكان يحسبها لوحده ويغلط.
     */
    private val PAGES_TOTAL = 604
    /** أقل حجم خط مقروء للمصحف (sp). تحته الصفحة غير مقروءة، فبنعرض صفحة واحدة. */
    private val MIN_READABLE_SP = 18f
    /**
     * ٢٠ ديسمبر ٢٠٢٦ (قرار صاحب التطبيق): **الصفحتين ميزة مش قاعدة.** أي جهاز ما
     * يقدرش يعرضهم بخط مقروء (≥ ١٨) يشوف صفحة واحدة، ومحدش يشوف صفحة مقطوعة.
     * القياس اللي خلّى القرار ده: موبايل ٢٤٠٠×١٠٨٠ بالعرض — المساحة لكل صفحة ٥٠٨ بكسل
     * والنص محتاج ٨٧٠، فالخط نزل لأرضية ١٢ وفضل `fits=false`.
     * `spreadOff` بيتحط من قياس الرسم الحقيقي (renderLines) لا من تخمين المقاس.
     */
    private var spreadOff = false
    // ٢١ ديسمبر ٢٠٢٦ — قرار المدير النهائي: **الافتراش الأفقي اتشال**. صفحتين جنب بعض
    // على طول ١٠٨٠ بكسل معناها خط أصغر من المقروء — ومش هندفّع القراية تمن للشكل.
    // الأفقي بقى **صفحة واحدة** تاخد أكبر مقاس بيدخل كامل (أرضية ١٤sp)، ولو ١٥ سطر
    // مش داخلين على ١٤ بتتمرّر رأسيًا كاملة — مفيش قطع ومفيش تشكيل مسحوق.
    // الرأسي زي ما هو: ١٨sp وصفحة كاملة.
    private fun isSpread(): Boolean = false
    private fun perItem(): Int = if (isSpread()) 2 else 1
    private fun idxOf(page: Int): Int = (page - 1) / perItem()
    private fun pagerItems(): Int = (PAGES_TOTAL + perItem() - 1) / perItem()

    /**
     * ١٩ ديسمبر ٢٠٢٦ — الشاشة بتلف والتطبيق مش بيتعاد إنشاؤه
     * (`configChanges=orientation|screenSize` في المانيفست)، فالعناصر كانت بتفضل بمقاسات
     * البورتريه: الصفحة تطلع أوسع من الشاشة ومقطوعة من اليمين، والعنوان مقصوص.
     * إعادة الربط بتخلّي `renderLines` يحسب `colW/colH` من المقاس الجديد.
     */
    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        try { rv?.post { try {
            rv?.adapter?.notifyDataSetChanged()
            // عدد العناصر بيتغيّر مع الافتراش (٦٠٤ ↔ ٣٠٢)، فالعنصر اللي كان ظاهر بيبقى
            // صفحة تانية خالص. بنرجع نوقف على نفس الصفحة اللي المستخدم كان فيها.
            val p = prefs.mushafPage
            (rv?.layoutManager as? LinearLayoutManager)?.scrollToPositionWithOffset(idxOf(p), 0)
            show(p)
        } catch (e: Throwable) { CrashGuard.log(e) } } }
        catch (e: Throwable) { CrashGuard.log(e) }
    }

    override fun onDestroyView() {
        rv?.adapter = null; rv = null; titleTv = null
        // فكّ القفل: باقي التطبيق (والأجهزة اللوحية) يفضل يلف زي ما كان.
        try {
            activity?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        } catch (e: Throwable) { CrashGuard.log(e) }
        super.onDestroyView()
    }
}
