package com.daftari.app.library

import android.app.AlertDialog
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.R

/**
 * ٢٠ ديسمبر ٢٠٢٦ — قارئ كتب المكتبة.
 *
 * ليه: ٢١٤ ميجا من الكتب كانت مفهرسة ومبحوث فيها، ومفيش شاشة بتفتح كتاب.
 * نتيجة البحث كانت بتوعد بمقتطف وما تقدرش تفتحه — وده أسوأ من مفيش بحث.
 *
 * القواعد اللي الشاشة مبنية عليها:
 * - **قراءة تدريجية:** نافذة [PAGE] سجل في المرة من [LibraryStore.bookRecords]، ونص كل سجل
 *   بيتجاب **سطر واحد** من ملفه عن طريق [LibraryBoot.bodyReader]. الكتاب كله ما بيتحمّلش
 *   في الذاكرة — ده نفس الدرس اللي طلع من شاشة المكتبة (+١٦١٬٨٧٨KB).
 * - **فهرس أبواب** من [LibraryStore.bookToc] (بيانات موضع بس)، والضغط بينقّل للموضع.
 * - **موضع القراءة محفوظ** لكل كتاب في prefs باسم `libPos:<bookId>`، وبيترجع له عند الفتح.
 * - النص زي ما هو من الكتاب. مفيش نص يتكتب من عندنا.
 */
class BookReaderFragment : Fragment() {

    private var bookId = ""
    private var bookTitle = ""
    private var startRecord = 1
    private var offset = 0
    private var total = 0
    private var viewCreatedMs = 0L
    private var firstTextLogged = false
    private var directMode = false
    private var directFile = ""
    private var loading = false
    private var done = false
    private var lastChapter = ""
    // ٢٣ ديسمبر ٢٠٢٦ — العدد الكلي في وضع القراية المباشرة: عدد أسطر ملف الكتاب نفسه.
    private var directTotal = 0

    private lateinit var col: LinearLayout
    private lateinit var sv: ScrollView
    private var posTv: TextView? = null
    private var store: LibraryStore? = null
    private var bodyOf: ((String, Int) -> String?)? = null

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        bookId = arguments?.getString("bookId") ?: ""
        bookTitle = arguments?.getString("title") ?: bookId
        startRecord = arguments?.getInt("record", 1) ?: 1
        store = try { LibraryBoot.open(ctx) } catch (e: Throwable) { CrashGuard.log(e); null }
        bodyOf = try { LibraryBoot.bodyReader(ctx) } catch (e: Throwable) { CrashGuard.log(e); null }
        // ٢١ ديسمبر ٢٠٢٦ — الشريط كان بيطلع **بلا عنوان** لما المسار `LibBook:<id>` (الفحص)
        // يفتح الكتاب: `Routes.kt` بيبعت العنوان "" لأن المسار مش شايله. اللوج أثبتها:
        // `READER_TITLE: bookId=1673_fath-al-bari title= total=7508`. الفهرس نفسه شايل
        // `book_title` لكل سجل، فبناخده من هناك — مفيش عنوان مخترع ومفيش عنوان فاضي.
        // ٢٣ ديسمبر ٢٠٢٦ — **العنوان كان بيطلع فاضي في الهيدر** (`READER_TITLE: title=` و٨١٧×١٢١px فاضي).
        // السبب: العنوان كان بيتقرا من `store.bookTitleOf` بس، والفهرس مش فيه الكتاب.
        // الكتالوج فيه `title` بالنص (`صحيح البخاري - ط السلطانية`) — فبنقراه **قبل** بناء
        // الشريط، مش بعده.
        val catBook = try {
            LibraryCatalogLoader.load(ctx)?.books?.firstOrNull {
                it.id == bookId || (it.file.isNotBlank() && it.file.startsWith("$bookId."))
            }
        } catch (e: Throwable) { CrashGuard.log(e); null }
        if (bookTitle.isBlank() || bookTitle == bookId) {
            val fromIndex = try { store?.bookTitleOf(bookId) ?: "" } catch (e: Throwable) { CrashGuard.log(e); "" }
            bookTitle = fromIndex.ifBlank { catBook?.title ?: "" }.ifBlank { bookTitle }
        }

        val root = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        root.setBackgroundColor(resources.getColor(R.color.cream, null))

        // الشريط العلوي: العنوان · فهرس الأبواب · الموضع
        val bar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(8))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        bar.addView(TextView(ctx).apply {
            text = bookTitle; textSize = 16f; setTextColor(resources.getColor(R.color.heading, null))
            try { typeface = resources.getFont(R.font.amiri_bold) } catch (e: Throwable) {}
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }, LinearLayout.LayoutParams(0, -2, 1f))
        val tocBtn = TextView(ctx).apply {
            text = "فهرس"; textSize = 13f; isClickable = true
            setTextColor(resources.getColor(R.color.heading, null))
            setPadding(dp(10), dp(6), dp(10), dp(6))
            background = resources.getDrawable(R.drawable.bg_chip, null)
            setOnClickListener { try { showToc() } catch (e: Throwable) { CrashGuard.log(e) } }
        }
        bar.addView(tocBtn)
        posTv = TextView(ctx).apply {
            text = ""; textSize = 12f; setTextColor(resources.getColor(R.color.muted, null))
            // ٢٣ ديسمبر ٢٠٢٦ — الرقم كان لازق في حلقة الفهرس بفجوة ١px (آخر بكسل للرقم 83
            // وأول بكسل للحلقة 85). الهامش بقى ١٠dp على الجهتين.
            setPadding(dp(10), 0, dp(10), 0)
        }
        bar.addView(posTv)
        root.addView(bar)
        root.addView(View(ctx).apply { setBackgroundColor(resources.getColor(R.color.gold, null)) },
            LinearLayout.LayoutParams(-1, dp(1)))

        col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(8), dp(14), dp(28))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        sv = ScrollView(ctx).apply { isFillViewport = true; addView(col) }
        // ٢١ ديسمبر ٢٠٢٦ — **حد القراية لازم يبان حد، مش قطع.**
        // المقيس من لقطة فتح الباري: السطر الأخير كان مقصوص نصّه عند حرف الـScrollView
        // (الشجرة أثبتت إن النص سليم — «أيدي القراء، وأعلنت … الصحف المحلية» — والقطع
        // بصري بحت: نصّ الحروف العلوي بس هو الظاهر، فبتتقري حروف مفرّقة).
        // الحل: منطقة القراية بتخلص **فوق** مفتاح الألوان (زي ما هي)، ومعاها شريط تلاشي
        // ٢٤dp في آخرها يلوّن الحافة بلون الصفحة بدري — فالسطر يبان «مكمّل تحت»
        // مش مقطوع بمقص. التلاشي فوق المحتوى ومش بيلمس اللمس.
        val svWrap = android.widget.FrameLayout(ctx)
        svWrap.addView(sv, android.widget.FrameLayout.LayoutParams(-1, -1))
        svWrap.addView(View(ctx).apply {
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0x00F8F1E0, resources.getColor(R.color.cream, null))
            )
            isClickable = false
            isFocusable = false
        // ٢٣ ديسمبر ٢٠٢٦ — **التلاشي كان بياكل آخر سطرين.** ٢٤dp بتغطي أكتر من سطر من نص
        // القراية، والنص الباهت بيتقرا كأنه ضايع — وده نص كتاب مش زينة. بقى سطر واحد (١٤dp).
        }, android.widget.FrameLayout.LayoutParams(-1, dp(14), android.view.Gravity.BOTTOM))
        root.addView(svWrap, LinearLayout.LayoutParams(-1, 0, 1f))
        // ٢٠٢٦/١٢/٢٠ — مفتاح الألوان تحت الصفحة: كل نوع نص ولونه، بنفس الألوان المستخدمة.
        root.addView(colorKey())

        // ٢٠٢٦/١٢/٢٠ — **عطل: القارئ كان بيفتح فاضي لكل كتاب من شاشة التصنيف.**
        // `BooksListScreen` بتبعت معرّف الكتالوج (`usd`، `0630IbnAthir…`)، والفهرس
        // مفهرس برقم الشاملة (`2348`، `1681`). فـ`bookRecords` بيرجّع صفر سجل، والشاشة
        // تفتح بلانكو ومفتاح الألوان تحت — بدون أي رسالة.
        // ٢٠٢٦/١٢/٢٠ — الحقيقة المقيسة: الفهرس الحقيقي (`library-fts.db`) معرّفاته **slug**
        // (`2348_riyad-salihin`) مش رقم الشاملة، والبناء بيلتقط كل ملفات `.jsonl` في الحزمة.
        // فالعطل كان في **تحويل المعرّف** مش في المحتوى: `LibBook:2348` ما كانش بيتحول.
        // الحل: حل المعرّف الرقمي لـslug، ولو الكتاب مش مفهرس خالص نقولها بدل شاشة فاضية.
        total = try { store?.bookRecordCount(bookId) ?: 0 } catch (e: Throwable) { CrashGuard.log(e); 0 }
        if (total == 0) {
            val alt = try {
                // العنوان ممكن يكون فاضي (مسار الفحص `LibBook:<id>`)، فبنجيبه من الكتالوج بالمعرّف.
                val entry = LibraryCatalogLoader.load(requireContext())?.books?.firstOrNull { it.id == bookId }
                var t = bookTitle
                if (t.isBlank() || t == bookId) t = entry?.title ?: bookTitle
                // ٢٤ ديسمبر ٢٠٢٦ — **الطريق اللي كان ناقص:** الكتالوج بيحمل `id` جوّه المدخل
                // ساعات بيساوي معرّف الفهرس (`qisas` → `932_qisas-anbiya` · `shamail` →
                // `23647_shamail`). من غيره الكتاب بيتلاقى في الرفّ ويفتح على صفر سجل،
                // لأن مطابقة العنوان كاملة والعنوان في الفهرس أطول.
                val byIndexId = entry?.indexId
                    ?.takeIf { it.isNotBlank() && (store?.bookRecordCount(it) ?: 0) > 0 }.orEmpty()
                // ١) معرّف الفهرس المكتوب في الكتالوج، ٢) المعرّف الرقمي → slug،
                // ٣) وإلا مطابقة عنوان **كاملة**، وإلا مفيش تحويل.
                byIndexId.ifBlank { store?.bookIdByNumericPrefix(bookId) ?: store?.indexIdForTitle(t) ?: "" }
            } catch (e: Throwable) { CrashGuard.log(e); "" }
            if (alt.isNotBlank() && alt != bookId) {
                val n2 = try { store?.bookRecordCount(alt) ?: 0 } catch (e: Throwable) { 0 }
                if (n2 > 0) { android.util.Log.i("READER_ID", "mapped " + bookId + " -> " + alt + " records=" + n2); bookId = alt; total = n2 }
            }
        }
        if (total == 0) android.util.Log.i("READER_ID", "not_indexed bookId=" + bookId + " title=" + bookTitle +
            " index_built=" + (try { if (store?.isBuilt() == true) 1 else 0 } catch (e: Throwable) { -1 }) +
            " boot=" + LibraryBoot.state.javaClass.simpleName)
        // ٢٠٢٦/١٢/٢٠ — اللوج بيقول **اسم الكتاب اللي اتفتح فعلًا** مش المعرّف بس.
        android.util.Log.i("READER_TITLE", "bookId=" + bookId + " title=" + bookTitle + " total=" + total)
        // الموضع: من الـarguments لو جاي من نتيجة بحث، وإلا المحفوظ.
        val saved = if (startRecord > 1) startRecord else savedPos()
        offset = (saved - 1).coerceAtLeast(0)

        // السكرول لتحت = النافذة اللي بعدها. القارئ ما بيحمّلش الكتاب كله.
        sv.setOnScrollChangeListener { _, _, y, _, _ ->
            try {
                val child = sv.getChildAt(0) ?: return@setOnScrollChangeListener
                if (y >= child.height - sv.height - dp(400)) loadNext()
            } catch (e: Throwable) { CrashGuard.log(e) }
        }

        // ٢٣ ديسمبر ٢٠٢٦ — **القارئ مايستناش فهرس الكتالوج كله.**
        // المقيس: فهرس المكتبة ٦٦٬٤٢٦ سجل بيتبني على الجهاز في أول تشغيل، والقارئ كان
        // واقف على «الفهرس لسه ما بدأش» لحد ما يخلص. والكتاب نفسه ملف jsonl مستقل:
        // `bodyReader` بيقرا السطر اللي عايزه من ملفه مباشرة. فالقارئ بقى يقرا من الملف
        // على طول، والفهرس يكمل في الخلفية للبحث. زمن أول فتح بقى زمن قراءة ٤٠ سطر.
        if (total == 0) {
            val cb = catBook
            if (cb != null && cb.file.isNotBlank()) {
                directMode = true
                directFile = cb.file
                total = -1
                if (bookTitle.isBlank() || bookTitle == bookId) bookTitle = cb.title
                android.util.Log.i("READER_DIRECT", "bookId=" + bookId + " file=" + cb.file + " title=" + bookTitle)
                // ٢٣ ديسمبر ٢٠٢٦ — **العدّاد كان بيقول الموضع بس، مش «٤٠ / ٣١٢٠».** في الوضع
                // المباشر `bookRecordCount` بيرجّع صفر (الفهرس لسه بيتبني)، والصفر الكاذب
                // مرفوض. فالعدد الكلي = عدد أسطر الملف، بيتعدّ مرة واحدة في الخلفية.
                val f = cb.file
                // سياق التطبيق بيتاخد قبل الثريد: القارئ ممكن يتفصل (تدوير الشاشة) قبل ما العدّ يخلص،
                // و`requireContext()` على ثريد خلفي بعد الفصل بيرمي.
                val appCtx = ctx.applicationContext
                Thread({
                    val n = try {
                        appCtx.assets.open("library/books/" + f)
                            .bufferedReader(Charsets.UTF_8).use { r ->
                                var c = 0
                                while (r.readLine() != null) c++
                                c
                            }
                    } catch (e: Throwable) { CrashGuard.log(e); 0 }
                    directTotal = n
                    android.util.Log.i("READER_DIRECT_TOTAL", "bookId=" + bookId + " file=" + f + " lines=" + n)
                    try {
                        activity?.runOnUiThread { try { updatePos() } catch (e: Throwable) { CrashGuard.log(e) } }
                    } catch (e: Throwable) { CrashGuard.log(e) }
                }, "reader-lines").start()
            }
        }
        // ٢٣ ديسمبر ٢٠٢٦ — **الكتاب اللي بيتفتح على طول كان بيقول «الفهرس لسه ما بدأش» للأبد.**
        // `LibraryBoot` بيتشغّل من شاشة المكتبة، ومسار `LibBook:<id>` (أي فتح مباشر للكتاب)
        // بيعدّيها، فالحالة تفضل `NotStarted` ومفيش حاجة بتبدأها — والنتيجة لقطة فيها
        // «الفهرس لسه ما بدأش. استنى لحظة وأعد فتح الكتاب.» والقارئ عمره ما بيرسم.
        // القارئ بيبدأ الفهرس بنفسه، ولما يخلص بيرسم الشاشة تاني.
        if (total == 0 && LibraryBoot.state is LibraryBoot.State.NotStarted) {
            try {
                LibraryBoot.start(ctx) { _ ->
                    try {
                        activity?.runOnUiThread {
                            try {
                                parentFragmentManager.beginTransaction()
                                    .detach(this).attach(this).commitAllowingStateLoss()
                            } catch (e: Throwable) { CrashGuard.log(e) }
                        }
                    } catch (e: Throwable) { CrashGuard.log(e) }
                }
            } catch (e: Throwable) { CrashGuard.log(e) }
        }
        if (total == 0) {
            // ٢٠ ديسمبر ٢٠٢٦ — الشاشة الفاضية بقت تقول السبب **بالحالة الفعلية** مش بنص عام.
            // بناء ٦٦ ألف سجل على جهاز بطيء ممكن ياخد دقيقة، والمستخدم لازم يشوف شغل بيحصل.
            val st = LibraryBoot.state
            val (line1, line2) = when (st) {
                is LibraryBoot.State.Building -> Pair(
                    "الفهرس بيتبني — " + st.books + " كتاب · " + st.records + " سجل لحد دلوقتي.",
                    "الكتاب هيفتح لوحده أول ما الفهرس يخلص. مفيش حاجة محتاجة منك."
                )
                is LibraryBoot.State.Ready -> Pair(
                    "الكتاب ده مش في فهرس المكتبة (" + st.books + " كتاب · " + st.records + " سجل).",
                    "الفهرس مبني ومفيهوش مدخل للمعرّف: " + bookId
                )
                is LibraryBoot.State.Failed -> Pair(
                    "تعذّر بناء فهرس المكتبة.",
                    st.message
                )
                else -> Pair("الفهرس لسه ما بدأش.", "استنى لحظة وأعد فتح الكتاب.")
            }
            col.addView(TextView(ctx).apply {
                text = line1
                textSize = 15f
                setTextColor(resources.getColor(R.color.ink, null))
                setPadding(0, dp(24), 0, 0)
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            })
            col.addView(TextView(ctx).apply {
                text = line2
                textSize = 13f
                setTextColor(resources.getColor(R.color.muted, null))
                setPadding(0, dp(6), 0, 0)
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            })
            android.util.Log.i("READER_STATE", "bookId=" + bookId + " state=" + st.javaClass.simpleName)
        }
        // ٢٣ ديسمبر ٢٠٢٦ — **زمن أول فتح:** من `onCreateView` لحد أول سطر متن على الشاشة.
        viewCreatedMs = android.os.SystemClock.elapsedRealtime()
        sv.post { try { loadNext() } catch (e: Throwable) { CrashGuard.log(e) } }
        return root
    }

    // ------------------------------------------------------------------ التحميل

    private fun loadNext() {
        if (loading || done) return
        loading = true
        try {
            if (directMode) {
                // ٢٣ ديسمبر ٢٠٢٦ — **قراءة مباشرة من ملف الكتاب في الحزمة** (`assets/library/books/<file>`)
                // بدل المرور على `bodyReader` اللي بيرجّع null لو الحزمة مش مثبّتة أو الاسم مش مطابق.
                // المقيس: الملف `1681_bukhari.001.jsonl` أول سطر فيه `header` وبعده سجلات `text`.
                var i = offset
                var drawnD = 0
                val lines = try {
                    requireContext().assets.open("library/books/" + directFile)
                        .bufferedReader(Charsets.UTF_8).use { r ->
                            val out = ArrayList<String>()
                            var n = 0
                            while (n < offset + PAGE) {
                                val line = r.readLine() ?: break
                                if (n >= offset) out.add(line)
                                n++
                            }
                            out
                        }
                } catch (e: Throwable) { CrashGuard.log(e); ArrayList<String>() }
                var lastChapterD = ""
                for (line in lines) {
                    var tD = ""
                    var sharhD = ""
                    var chapterD = ""
                    var citeD = ""
                    try {
                        val o = org.json.JSONObject(line)
                        tD = o.optString("text").trim()
                        // ٢٤ ديسمبر ٢٠٢٦ — **`chapter` و`volume`/`page` كانوا في السجل
                        // ومش معروضين** (حارس `reader_fields` عدّهم: ٥٧ و٥٥ ملف). يعني
                        // المستخدم بيقرا نص من غير ما يعرف بابه ولا صفحته في المطبوع.
                        // الباب بيتكتب لما يتغير بس، والمصدر في سطر صغير تحت النص.
                        // ٢٥ ديسمبر ٢٠٢٦ — **`[]` كانت بتترسم في هيدر `LibBook:qisas`.**
                        // السبب: في المتون `chapter` **قائمة** (`"chapter": []` في ١٧ سجل من
                        // قصص الأنبياء)، و`optString` على قائمة بيرجّع `toString()` = «[]» —
                        // فالباب اللي مفيش فيه باب كان بيترسم كنص «[]» على الشاشة،
                        // وTalkBack بيقراها. القاعدة: عقدة نص بلا محتوى ما تترسمش.
                        chapterD = chapterText(o.opt("chapter"))
                        // ٢٤ ديسمبر ٢٠٢٦ — **`page_label` أوضح من الرقمين:** «ج1 · ص3»
                        // أو «سورة الفاتحة · آية 1». بنستخدمه لو موجود، وإلا الجزء/الصفحة.
                        citeD = o.optString("page_label").trim()
                        if (citeD.isEmpty()) {
                            val vol = o.optString("volume").trim()
                            val pg = o.optString("page").trim()
                            if (vol.isNotEmpty() || pg.isNotEmpty()) {
                                citeD = listOf(vol, pg).filter { it.isNotEmpty() }.joinToString(" / ")
                            }
                        }
                        // ٢٤ ديسمبر ٢٠٢٦ — **الشرح كان بيتقرا وميتعرضش.** السجلات اللي
                        // معاها `sharh` كانت بتترسم كأنها متن لوحده، والشرح بيتشال في
                        // سكوت. القارئ بيقراه دلوقتي وبيعرضه تحت المتن.
                        sharhD = o.optString("sharh").trim()
                    } catch (e: Throwable) { }
                    // ٢٤ ديسمبر ٢٠٢٦ — **تلات أشكال للسجل، وكلها لازم تتعرض:**
                    // (١) متن + شرح · (٢) كتلة شرح لوحدها (`matn` فاضي، زي كتب الفقه
                    // المرقّمة بالصفحة) · (٣) سجل عادي بلا شرح. قبل التعديل ده
                    // `if (tD.isEmpty()) continue` كان بيرمي الشكل (٢) بالكامل — ٧٢٦ سجل
                    // في كتب الفقه كانوا هيتشالوا في سكوت زي ما الشرح اتشال قبله.
                    if (tD.isEmpty() && sharhD.isEmpty()) { i++; continue }
                    if (drawnD >= PAGE) break
                    if (chapterD.isNotEmpty() && chapterD != lastChapterD) {
                        col.addView(chapterHeader(chapterD)); lastChapterD = chapterD
                    }
                    if (tD.isNotEmpty()) { col.addView(recordView(tD)); drawnD++ }
                    if (sharhD.isNotEmpty()) col.addView(sharhView(sharhD, tD.isNotEmpty()))
                    if (citeD.isNotEmpty()) col.addView(citeLine(citeD))
                    i++
                }
                if (lines.isNotEmpty()) i = offset + lines.size
                offset = i
                if (drawnD == 0) done = true
                if (!firstTextLogged && drawnD > 0) {
                    firstTextLogged = true
                    android.util.Log.i("READER_FIRST", "bookId=" + bookId + " first_text_ms=" +
                        (android.os.SystemClock.elapsedRealtime() - viewCreatedMs) + " drawn=" + drawnD + " mode=direct")
                }
                android.util.Log.i("READER_DIRECT_WINDOW", "bookId=" + bookId +
                    " drawn=" + drawnD + " offset=" + offset)
                updatePos(); savePos(offset)
                return
            }
            val st = store ?: return
            val window = st.bookRecords(bookId, offset, PAGE)
            if (window.isEmpty()) { done = true; return }
            // ٢١ ديسمبر ٢٠٢٦ — **الشاشة البيضا اللي بلا سبب في اللوج.** فتح الباري طلّع
            // `total=7508` و`40 / 7508` على الشريط، ومفيش سطر واحد مرسوم. السبب المحتمل
            // واحد من اتنين: `bodyOf` رجّع null (اسم الملف مش مطابق)، أو `recordOf` رجّع null.
            // الاتنين كانوا بيسقطوا في سكوت تام. بقى كل نافذة بتطبع عدّادها، والنافذة اللي
            // مرسوم منها صفر بتقولها على الشاشة كمان — مش شاشة فاضية بلا تفسير.
            var rawNull = 0
            var blank = 0
            var drawn = 0
            for (item in window) {
                // ٢١ ديسمبر ٢٠٢٦ — **سبب الشاشة البيضا، مقيس.**
                // `bodyReader` بيرجّع **نص السجل** (بيفكّ الـJSON بنفسه وبياخد `text`).
                // الكود القديم كان بياخد النص ده ويمرّره لـ`recordOf` اللي بتفكّه **JSON**
                // تاني — فبيدور على `{` في أول جملة عربية ويرمي استثناء، و`recordOf` بتمسكه
                // وترجّع null في سكوت. اللوج أثبتها: `rawNull=0 recNull=40` — يعني الملف
                // اتقرا والنص جه، واللي فشل هو الفك التاني.
                val raw = bodyOf?.invoke(item.srcFile, item.srcLine)
                if (raw == null) rawNull++
                val text = (raw ?: "").trim()
                if (text.isEmpty()) blank++
                if (item.chapter.isNotBlank() && item.chapter != lastChapter) {
                    lastChapter = item.chapter
                    col.addView(chapterHead(item.chapter))
                }
                if (text.isNotBlank()) { col.addView(recordView(text)); drawn++ }
            }
            if (!firstTextLogged && drawn > 0) {
                firstTextLogged = true
                android.util.Log.i("READER_FIRST", "bookId=" + bookId + " first_text_ms=" +
                    (android.os.SystemClock.elapsedRealtime() - viewCreatedMs) + " drawn=" + drawn)
            }
            android.util.Log.i("READER_WINDOW", "bookId=" + bookId + " offset=" + offset + " window=" + window.size +
                " drawn=" + drawn + " rawNull=" + rawNull + " blank=" + blank +
                " src0=" + window[0].srcFile + " line0=" + window[0].srcLine + " rec0=" + window[0].recordNumber)
            if (drawn == 0) {
                android.util.Log.i("READER_EMPTY_WINDOW", "bookId=" + bookId + " offset=" + offset +
                    " window=" + window.size + " rawNull=" + rawNull + " blank=" + blank)
                if (col.childCount == 0) {
                    col.addView(TextView(requireContext()).apply {
                        // ٢٦ ديسمبر ٢٠٢٦ — قرار Main: النص يقول الحقيقة عن **النسخة دي**، مش يوعد
                        // بمركز تنزيلات مش موجود فيها. النسخة الأساسية شايلة الكتالوج والفهارس
                        // من غير نصوص الكتب، فالمستخدم لازم يقرا كده صريح.
                        text = "نص الكتاب مش في النسخة الأساسية — المحتوى الكامل بينزل في تحديث بعد كده."
                        textSize = 13f
                        setTextColor(resources.getColor(R.color.muted, null))
                        setPadding(0, dp(24), 0, 0)
                        layoutDirection = View.LAYOUT_DIRECTION_RTL
                    })
                }
            }
            offset += window.size
            if (window.size < PAGE) done = true
            updatePos()
            savePos(offset)
        } catch (e: Throwable) { CrashGuard.log(e) } finally { loading = false }
    }

    /** `chapter` بييجي نص أو **قائمة** (أو قائمة فاضية). القائمة الفاضية = مفيش باب. */
    private fun chapterText(v: Any?): String = when (v) {
        null, org.json.JSONObject.NULL -> ""
        is org.json.JSONArray -> (0 until v.length())
            .map { v.optString(it).trim() }
            .filter { it.isNotEmpty() }
            .joinToString(" · ")
        else -> v.toString().trim().let { if (it == "[]" || it == "null" || it == "{}") "" else it }
    }

    private fun chapterHead(t: String): View = TextView(requireContext()).apply {
        text = t; textSize = 15f
        setTextColor(resources.getColor(R.color.heading, null))
        try { typeface = resources.getFont(R.font.amiri_bold) } catch (e: Throwable) {}
        setPadding(0, dp(14), 0, dp(4))
        layoutDirection = View.LAYOUT_DIRECTION_RTL
        textDirection = View.TEXT_DIRECTION_RTL
    }

    /**
     * ٢٠٢٦/١٢/٢٠ — اللون من **نوع النص** مش من شكل السطر:
     * آية كاملة → لون الآية · حديث → لون الحديث · اللي نوعه مش معروف → لون المتن.
     * والآية اللي جوّه حديث/متن واسم النبي ﷺ بيتلوّنوا جوّه السطر من [TextKinds].
     */
    /**
     * ٢٤ ديسمبر ٢٠٢٦ — **عرض الشرح.** قبل كده `sharh` كان بيتقرا من السجل وميتعرضش
     * خالص: المستخدم بيشوف المتن ومش شايف الشرح اللي جنبه، مع إنه مسلَّم ومدقَّق.
     * الشكل: عنوان ذهبي صغير «الشرح» + النص بمقاس أصغر ولون أهدى، عشان يبان تابع
     * للمتن مش متن تاني (لو الاتنين بنفس الشكل المستخدم ما يفرّقش).
     */
    /** عنوان الباب — بيتكتب لما يتغير بس، زي المطبوع. */
    private fun chapterHeader(t: String): View = TextView(requireContext()).apply {
        text = com.daftari.app.U.latin(t)
        textSize = 15f
        setTextColor(resources.getColor(R.color.ink, null))
        setPadding(dp(6), dp(14), dp(6), dp(6))
        layoutDirection = View.LAYOUT_DIRECTION_RTL
        textDirection = View.TEXT_DIRECTION_RTL
    }

    /** سطر المصدر: الجزء / الصفحة في المطبوع. بلا لون لافت — معلومة، مش عنوان. */
    private fun citeLine(t: String): View = TextView(requireContext()).apply {
        text = t
        textSize = 11f
        setTextColor(resources.getColor(R.color.muted, null))
        setPadding(dp(10), 0, dp(10), dp(10))
        layoutDirection = View.LAYOUT_DIRECTION_RTL
        textDirection = View.TEXT_DIRECTION_RTL
    }

    private fun sharhView(t: String, withLabel: Boolean): View {
        val ctx = requireContext()
        return LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), 0, dp(10), dp(12))
            // العنوان بس لما يكون فوقه متن. الكتلة اللي هي الشرح نفسه مش محتاجة تقول
            // «الشرح» — زي ما الكتاب المطبوع ما بيكتبهاش.
            if (withLabel) addView(TextView(ctx).apply {
                text = "الشرح"
                textSize = 12f
                // ٢٤ ديسمبر ٢٠٢٦ — **الذهبي كنص على ورق فاتح = ٢٫١٥:١**، وحارس
                // `verifyAccentText` مسكها في البناء. النص على الورق بـ`GOLD_INK`.
                setTextColor(com.daftari.app.ui.design.DesignTokens.GOLD_INK)
                setPadding(0, 0, 0, dp(4))
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            })
            addView(TextView(ctx).apply {
                text = com.daftari.app.U.latin(t)
                textSize = 15f
                setTextColor(resources.getColor(R.color.muted, null))
                try { typeface = resources.getFont(R.font.amiri) } catch (e: Throwable) {}
                setLineSpacing(dp(4).toFloat(), 1.3f)
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                textDirection = View.TEXT_DIRECTION_RTL
            })
        }
    }

    private fun recordView(t: String): View = TextView(requireContext()).apply {
        val ctx = requireContext()
        val kind = try { TextKinds.kindOf(ctx, t) } catch (e: Throwable) { CrashGuard.log(e); TextKinds.Kind.MATN }
        val base = when (kind) {
            TextKinds.Kind.AYAH -> resources.getColor(R.color.reader_ayah, null)
            TextKinds.Kind.HADITH -> resources.getColor(R.color.reader_hadith, null)
            else -> resources.getColor(R.color.ink, null)
        }
        text = try { TextKinds.marked(ctx, com.daftari.app.U.latin(t), base) } catch (e: Throwable) { CrashGuard.log(e); t }
        // سطر قياس واحد لكل سجل: الفحص بيعدّ الأنواع من اللوج مش من اللقطة.
        android.util.Log.e("READER_KIND", "kind=" + kind.name + " len=" + t.length)
        textSize = 17f
        setTextColor(base)
        try { typeface = resources.getFont(R.font.amiri) } catch (e: Throwable) {}
        setLineSpacing(dp(4).toFloat(), 1.3f)
        setPadding(0, dp(4), 0, dp(10))
        layoutDirection = View.LAYOUT_DIRECTION_RTL
        textDirection = View.TEXT_DIRECTION_RTL
    }

    /** مفتاح الألوان: نقطة بلون النوع + اسمه، في سطر بيلف لو المساحة ضاقت. */
    private fun colorKey(): View {
        val ctx = requireContext()
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(6), dp(14), dp(10))
            setBackgroundColor(resources.getColor(R.color.soft, null))
        }
        box.addView(TextView(ctx).apply {
            text = "مفتاح الألوان"; textSize = 11f
            setTextColor(resources.getColor(R.color.muted, null))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        })
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val items = arrayOf(
            "عنوان" to R.color.heading,
            "آية" to R.color.reader_ayah,
            "حديث" to R.color.reader_hadith,
            "اسم النبي ﷺ" to R.color.reader_prophet,
            "متن" to R.color.ink)
        for ((label, colorRes) in items) {
            val chip = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 0, dp(12), 0)
            }
            chip.addView(View(ctx).apply {
                setBackgroundColor(resources.getColor(colorRes, null))
                layoutParams = LinearLayout.LayoutParams(dp(9), dp(9))
            })
            chip.addView(TextView(ctx).apply {
                text = label; textSize = 11f
                setTextColor(resources.getColor(colorRes, null))
                setPadding(dp(4), 0, 0, 0)
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            })
            row.addView(chip)
        }
        box.addView(row)
        return box
    }

    private fun updatePos() {
        // «سجل ٤٠ من ٣١٢٠» — الرقم من قاعدة البيانات، مش من عدد المعروض.
        // الوضع المباشر: العدد الكلي مش معروف من غير الفهرس — بنقول الموضع بس.
        // ٢٤ ديسمبر ٢٠٢٦ — **العدّاد كان بيطلع «117 / 40» في اللقطة** (المقام قبل البسط):
        // نفس عيب «٥ / ٠» في الرئيسية. العزل (U+2066 … U+2069) بيخلي الرقمين بترتيبهم.
        val L = "\u2066"
        val R = "\u2069"
        posTv?.text = if (directMode) {
            // العدد الكلي من أسطر الملف لما يتعدّ، والموضع لوحده لحد ما يخلص العدّ.
            if (directTotal > 0) L + offset.toString() + " / " + directTotal.toString() + R else offset.toString()
        } else L + offset.toString() + " / " + total.toString() + R
    }

    // ------------------------------------------------------------------ الفهرس

    private fun showToc() {
        val toc = try { store?.bookToc(bookId) ?: emptyList() } catch (e: Throwable) { CrashGuard.log(e); emptyList() }
        if (toc.isEmpty()) {
            AlertDialog.Builder(requireContext()).setTitle("فهرس الأبواب")
                .setMessage("الكتاب ده مفيهوش أسماء أبواب في بياناته.")
                .setPositiveButton("تمام", null).show()
            return
        }
        val names = toc.map { it.first }.toTypedArray()
        AlertDialog.Builder(requireContext()).setTitle("فهرس الأبواب").setItems(names) { _, idx ->
            try {
                val at = toc[idx].second
                offset = (at - 1).coerceAtLeast(0)
                done = false
                lastChapter = ""
                col.removeAllViews()
                savePos(offset)
                loadNext()
                sv.scrollTo(0, 0)
            } catch (e: Throwable) { CrashGuard.log(e) }
        }.setNegativeButton("إغلاق", null).show()
    }

    // ------------------------------------------------------------------ الموضع

    private fun sp() = requireContext().getSharedPreferences("daftari", android.content.Context.MODE_PRIVATE)

    private fun savePos(off: Int) = try {
        sp().edit().putInt("libPos:" + bookId, off).apply()
    } catch (e: Throwable) { CrashGuard.log(e) }

    private fun savedPos(): Int = try {
        sp().getInt("libPos:" + bookId, 0) + 1
    } catch (e: Throwable) { 1 }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    companion object {
        /** حجم النافذة: ٤٠ سجل في المرة. الكتاب كله ما بيتحمّلش. */
        const val PAGE = 40

        fun make(bookId: String, title: String = "", record: Int = 1): BookReaderFragment =
            BookReaderFragment().apply {
                arguments = Bundle().apply {
                    putString("bookId", bookId)
                    putString("title", title)
                    putInt("record", record)
                }
            }
    }
}
