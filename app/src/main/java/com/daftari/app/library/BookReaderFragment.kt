package com.daftari.app.library

import android.app.AlertDialog
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.R
import com.daftari.app.U
import kotlin.math.abs

/**
 * ٢٦ ديسمبر ٢٠٢٦ — **قارئ كتب المكتبة، مبني على الملف مش على الفهرس.**
 *
 * ليه اتعاد بناؤه: ٢١٤ ميجا كتب مفهرسة، والمستخدم بيدوس على الكتاب فما يحصلش حاجة،
 * أو الشاشة تفضل واقفة على «الفهرس لسه ما بدأش». السبب إن القارئ القديم كان بيربط
 * فتح الكتاب ببناء الفهرس (٦٦ ألف سجل على الجهاز)، والكتاب نفسه ملف مستقل في الحزمة.
 *
 * القواعد اللي الشاشة مبنية عليها:
 * - **الكتاب ملفه** ([ReaderBookFile]): ترويسة + سطر لكل سجل. بنمسحه مرة واحدة في
 *   الخلفية وبنحتفظ بفهرس مواضع بس — مش نص الكتاب.
 * - **صفحات** بحجم [PAGE] سجل، بتتقرا من الملف عند الطلب. السحب أفقي بين الصفحات،
 *   والسكرول رأسي جوّه الصفحة.
 * - **فهرس الأبواب من الملف نفسه**، والضغط بينقّل للصفحة اللي فيها الباب.
 * - **الموضع محفوظ** لكل كتاب (`libPos:<bookId>`) وبيرجع له عند الفتح.
 * - **حجم الخط** من إعداد التطبيق (`Prefs.readerSize`) وبيتغيّر من الشريط العلوي.
 * - **الصدق:** كتاب ملفه مش في الحزمة بيقول «المحتوى مش متحمّل» — مش شاشة فاضية
 *   ومش شاشة واقفة.
 * - النص زي ما هو من الكتاب، والنوع (آية/حديث/متن) بيلوّن النص من [TextKinds].
 */
class BookReaderFragment : Fragment() {

    private var bookId = ""
    private var bookTitle = ""
    private var startRecord = 1
    private var fileNames: List<String> = emptyList()
    private var book: ReaderBookFile? = null
    private var page = 0
    private var pages = 0
    private var busy = false
    private var prepared = false

    /**
     * ٣١ ديسمبر ٢٠٢٦ — مخزن الفهرس لقراءة مطابقات الآيات (`ayah_hits`).
     * الباتش الأصلي كان بيفترض وجود حقل `store` في الفрагмент، والحقل مش موجود هنا.
     * المصدر: `LibraryBoot.open` — نفس المسار المستخدم في `BooksListScreen.kt:63`،
     * والكاش اللي جواه هو اللي بيمنع `SQLITE_BUSY` باتصالين على نفس الملف.
     */
    private val store by lazy {
        try { LibraryBoot.open(requireContext()) } catch (e: Throwable) { CrashGuard.log(e); null }
    }

    private var root: LinearLayout? = null
    private var titleTv: TextView? = null
    private var chapterTv: TextView? = null
    private var counter: TextView? = null
    private var content: LinearLayout? = null
    private var sv: ScrollView? = null
    private var statusBox: LinearLayout? = null

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        bookId = arguments?.getString("bookId") ?: ""
        bookTitle = arguments?.getString("title") ?: ""
        startRecord = arguments?.getInt("record", 1) ?: 1
        if (startRecord < 1) startRecord = 1

        val r = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(resources.getColor(R.color.navy, null))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        root = r

        // ---------------- الشريط العلوي: العنوان · الباب · فهرس · حجم الخط ----------------
        // ١ يناير ٢٠٢٧ — **الرأس من اللوحة المعتمدة:** عنوان الكتاب في وسط الكحلي
        // بخط أميري عريض، وتحته سطر الباب دهبي صغير، وتحتهما خط دهبي بعرض الشاشة.
        // قبل كده كان العنوان سطر عادي على الشمال في صف مع الأزرار، والباب جوّه
        // الكارت الكريمي — اللوحة فيها الاتنين في الرأس، والكروت تحت من غير صندوق حاضن.
        val head = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(12), dp(6), dp(12), dp(4))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val titleView = TextView(ctx).apply {
            text = if (bookTitle.isNotBlank()) bookTitle else ""
            // ١ يناير ٢٠٢٧ — **العنوان كان بيلف سطرين.** شجرة الـview من الرن
            // `53087323874`: عقدة العنوان ٨٢–٢٢٦ = **١٤٤px**، يعني سطرين، واللوحة
            // سطر واحد. `maxLines = 1` + مقاس ١٨sp عشان يدخل في سطر زي اللوحة.
            textSize = 18f
            maxLines = 1
            gravity = Gravity.CENTER
            ellipsize = android.text.TextUtils.TruncateAt.END
            setTextColor(resources.getColor(R.color.on_navy, null))
            try { typeface = resources.getFont(R.font.amiri_bold) } catch (e: Throwable) { CrashGuard.log(e) }
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            textDirection = View.TEXT_DIRECTION_RTL
        }
        titleTv = titleView
        head.addView(titleView, LinearLayout.LayoutParams(-1, -2))
        val chapterView = TextView(ctx).apply {
            text = ""
            textSize = 12f
            maxLines = 1
            gravity = Gravity.CENTER
            ellipsize = android.text.TextUtils.TruncateAt.END
            setTextColor(com.daftari.app.ui.design.DesignTokens.GOLD_ON_DARK)
            try { typeface = resources.getFont(R.font.amiri_bold) } catch (e: Throwable) { CrashGuard.log(e) }
            setPadding(0, dp(2), 0, 0)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            textDirection = View.TEXT_DIRECTION_RTL
        }
        chapterTv = chapterView
        head.addView(chapterView, LinearLayout.LayoutParams(-1, -2))
        r.addView(head)

        // صف الأزرار: «فهرس» على اليمين، و«−» و«+» دواير على الشمال (زي اللوحة).
        val bar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(4), dp(12), dp(3))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        bar.addView(chip("فهرس") { try { showToc() } catch (e: Throwable) { CrashGuard.log(e) } })
        bar.addView(View(ctx), LinearLayout.LayoutParams(0, dp(1), 1f))
        bar.addView(roundBtn("+") { try { bumpFont(1) } catch (e: Throwable) { CrashGuard.log(e) } })
        bar.addView(roundBtn("−") { try { bumpFont(-1) } catch (e: Throwable) { CrashGuard.log(e) } })
        r.addView(bar)
        // ١ يناير ٢٠٢٧ — **الخط الدهبي تحت الأزرار مش فوقها** (تصحيح Main ٦:٠٦ص).
        // اللوحة: العنوان ← سطر الباب ← صف الأزرار ← الخط الدهبي ← المحتوى.
        r.addView(View(ctx).apply { setBackgroundColor(resources.getColor(R.color.gold, null)) },
            LinearLayout.LayoutParams(-1, dp(1)))

        // ---------------- الصفحة: كارت كريمي على أرضية كحلية ----------------
        val holder = SwipeFrame(ctx).apply {
            setPadding(0, 0, 0, 0)
            onPage = { dir -> try { turn(dir) } catch (e: Throwable) { CrashGuard.log(e) } }
        }
        // ١ يناير ٢٠٢٧ — **الكروت بقيت مستقلة على أرضية كحلية، مش جوّه صندوق كريمي واحد.**
        // اللوحة المعتمدة: كل متن كارت لوحده، وكل شرح كارت لوحده، وبينهم فراغ كحلي.
        // الصندوق الواحد كان بيحوّل الشاشة لصفحة كتاب متصلة — واللوحة بتفصل الوحدات.
        val bodyCol = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(8))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        content = bodyCol
        val scroll = ScrollView(ctx).apply {
            isFillViewport = true
            // ١ يناير ٢٠٢٧ — **الشرح كان بيتقطع تحت اللوحة السفلية.** قياس شجرة الـview
            // في اللقطة `reader5`: آخر كارت (الشرح) بيمتد لـ1684 واللوحة السفلية بتبدأ
            // عند 1684 بالظبط، وفوقها ٤٤px تلاشى — فآخر سطر بيبان مقصوص. الحل: حشو
            // سفلي بعرض اللوحة (٤١٤px = ١٣٨dp) مع `clipToPadding=false`، فالكارت الأخير
            // بيطلع كامل فوق اللوحة بالسكرول. مفيش قصّ نص.
            setPadding(0, 0, 0, dp(140))
            clipToPadding = false
            addView(bodyCol)
        }
        sv = scroll
        // ٢٦ ديسمبر ٢٠٢٦ — **حد القراية يبان حد، مش قطع.** اللقطة الأولى (جولة
        // `51923433378`) طلّعت آخر سطر مقصوص نصّه عند حافة الكارت، والنص المقطوع
        // بيتقرا كأنه ضايع. شريط تلاشي ١٦dp بلون الورق فوق الحافة بيقول «فيه كلام
        // تحت» بدل ما يقول «اتقطع».
        val scroller = FrameLayout(ctx)
        scroller.addView(scroll, FrameLayout.LayoutParams(-1, -1))
        scroller.addView(View(ctx).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0x000A1122, resources.getColor(R.color.navy, null))
            )
            isClickable = false
            isFocusable = false
        }, FrameLayout.LayoutParams(-1, dp(16), Gravity.BOTTOM))
        holder.addView(scroller, FrameLayout.LayoutParams(-1, -1))
        r.addView(holder, LinearLayout.LayoutParams(-1, 0, 1f))

        // مفتاح الألوان: كل نوع نص ولونه — سطر واحد تحت الصفحة.
        r.addView(colorKey())

        // ---------------- الشريط السفلي: السابق · الموضع · التالي ----------------
        val nav = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(6), dp(12), dp(10))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        nav.addView(chip("السابق") { try { turn(-1) } catch (e: Throwable) { CrashGuard.log(e) } })
        val counterView = TextView(ctx).apply {
            text = ""
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(resources.getColor(R.color.on_navy_soft, null))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        counter = counterView
        nav.addView(counterView, LinearLayout.LayoutParams(0, -2, 1f))
        nav.addView(chip("التالي", filled = true) { try { turn(1) } catch (e: Throwable) { CrashGuard.log(e) } })
        r.addView(nav)

        // حالة البداية: بنجهّز الكتاب (قراءة الملف في الخلفية).
        showStatus("بنجهّز الكتاب…", "بنقرا فهرس الأبواب من ملف الكتاب.")
        prepare()
        return r
    }

    // ------------------------------------------------------------------ التجهيز

    /**
     * حلّ الملف ومسحه مرة واحدة في الخلفية. مفيش أي اعتماد على `LibraryBoot` أو
     * `LibraryDao`: الكتاب ملفه، ومساره من الكتالوج أو من اسم الملف.
     */
    private fun prepare() {
        if (prepared) return
        prepared = true
        val appCtx = requireContext().applicationContext
        val id = bookId
        val wanted = bookTitle
        Thread({
            var files: List<String> = emptyList()
            var catTitle = ""
            var catFile = ""
            try {
                val cat = LibraryCatalogLoader.load(appCtx)
                val entry = cat?.books?.firstOrNull { it.id == id || (it.indexId.isNotBlank() && it.indexId == id) }
                if (entry != null) {
                    catTitle = entry.title
                    catFile = entry.file
                }
                files = ReaderBookFile.resolveFiles(appCtx, id, catFile)
                // ٢٦ ديسمبر ٢٠٢٦ — لو المعرّف مش في الكتالوج (مثلاً معرّف فهرس زي
                // `2348_riyad-salihin`) بنجرّب العنوان: الكتالوج هو اللي شايل اسم الملف.
                if (files.isEmpty() && wanted.isNotBlank()) {
                    val byTitle = cat?.books?.firstOrNull { it.title.trim() == wanted.trim() }
                    if (byTitle != null) {
                        if (catTitle.isBlank()) catTitle = byTitle.title
                        files = ReaderBookFile.resolveFiles(appCtx, byTitle.id, byTitle.file)
                    }
                }
            } catch (e: Throwable) {
                CrashGuard.log(e)
            }
            val scanned = if (files.isNotEmpty()) try { ReaderBookFile.scan(appCtx, files) } catch (e: Throwable) { CrashGuard.log(e); null } else null
            try {
                activity?.runOnUiThread {
                    if (!isAdded) return@runOnUiThread
                    onPrepared(files, catTitle, scanned)
                }
            } catch (e: Throwable) {
                CrashGuard.log(e)
            }
        }, "reader-prepare").start()
    }

    private fun onPrepared(files: List<String>, catTitle: String, scanned: ReaderBookFile?) {
        if (scanned == null) {
            // الصدق: مفيش ملف = الشاشة تقول كده. مش شاشة فاضية ومش دوّامة انتظار.
            val shown = if (bookTitle.isNotBlank()) bookTitle else if (catTitle.isNotBlank()) catTitle else bookId
            titleTv?.text = shown
            showStatus(
                "المحتوى مش متحمّل",
                // ٢٦ ديسمبر ٢٠٢٦ — نص معتمد من Main للنسخة الأساسية: يقول الحقيقة عن
                // **النسخة دي**، ومش يوعد بحاجة مش موجودة فيها.
                "نص الكتاب مش في النسخة الأساسية — المحتوى الكامل بينزل في تحديث بعد كده."
            )
            android.util.Log.i("READER_OPEN", "bookId=" + bookId + " files=0 result=no_file")
            return
        }
        fileNames = files
        book = scanned
        pages = (scanned.count + PAGE - 1) / PAGE
        if (pages < 1) pages = 1
        if (bookTitle.isBlank()) {
            bookTitle = if (scanned.title.isNotBlank()) scanned.title else catTitle
        }
        titleTv?.text = bookTitle.ifBlank { bookId }
        // الموضع: من البحث (`record`) لو جاي منه، وإلا المحفوظ.
        val savedRecord = if (startRecord > 1) startRecord - 1 else savedRecord()
        page = (savedRecord / PAGE).coerceIn(0, pages - 1)
        hideStatus()
        loadPage(page, 0)
        android.util.Log.i(
            "READER_OPEN",
            "bookId=" + bookId + " files=" + fileNames.size + " file0=" + scanned.firstFile + " records=" + scanned.count +
                " chapters=" + scanned.chapters.size + " pages=" + pages + " startPage=" + page
        )
    }

    // ------------------------------------------------------------------ الرسم

    private fun loadPage(p: Int, dir: Int) {
        val b = book ?: return
        if (busy) return
        busy = true
        val appCtx = requireContext().applicationContext
        val target = p.coerceIn(0, pages - 1)
        Thread({
            val lines = try { b.readLines(appCtx, target * PAGE, PAGE) } catch (e: Throwable) { CrashGuard.log(e); emptyList() }
            val recs = lines.map { ReaderRecord.parse(it) }.filter { !it.empty }
            try {
                activity?.runOnUiThread {
                    busy = false
                    if (!isAdded) return@runOnUiThread
                    drawPage(target, recs, dir)
                }
            } catch (e: Throwable) {
                busy = false
                CrashGuard.log(e)
            }
        }, "reader-page").start()
    }

    private fun drawPage(p: Int, recs: List<ReaderRecord>, dir: Int) {
        val ctx = requireContext()
        page = p
        val col = content ?: return
        col.removeAllViews()
        val firstRecord = p * PAGE
        // ١ يناير ٢٠٢٧ — **كارت الآية في أول الصفحة** (اللوحة): أول سجل عنده
        // `ayah_refs` — أول سجل في بلوغ المرام فيه `["25:48"]` = سورة ٢٥ آية ٤٨،
        // **وهو نفسه اللي في اللوحة** («الفرقان / 48»). النص من بيانات القرآن في
        // الحزمة، والسورة والرقم من الملف. مفيش مرجع ⇒ مفيش كارت، ومفيش سورة تتخترع.
        ayahCardFor(recs)?.let { col.addView(it) }
        for (rec in recs) {
            // ١ يناير ٢٠٢٧ — **الباب بيتكتب مرة واحدة في الرأس بس.** كان بيتكرر:
            // مرة في `chapterTv` (الرأس) ومرة كـ`chapterHead` جوّه الصفحة، فطلع
            // فراغ كحلي ميت ٣٢٨px في اللقطة `53076879732` (اللقطة أول كارت عند ٦٣٧
            // واللوحة عند ٣٠٩). الرأس هو اللي بيعرض الباب.
            // ٢٦ ديسمبر ٢٠٢٦ — التصميم المعتمد: كارت للمتن (بادج + مصدر + درجة) وكارت
            // للشرح، بدل نص متصل وسطر مرجع منفصل. المرجع (`page_label`) بقى جوّه رأس
            // كارت المتن بدل ما يتكرر كسطر لوحده.
            if (rec.text.isNotEmpty()) col.addView(matnCard(rec.text, citeFor(rec)))
            else if (rec.cite.isNotEmpty()) col.addView(citeLine(rec.cite))
            if (rec.sharh.isNotEmpty()) col.addView(sharhView(rec.sharh, false))
        }
        if (recs.isEmpty()) {
            col.addView(TextView(ctx).apply {
                text = "الصفحة دي فاضية — مفيش سجل مقروء فيها."
                textSize = 14f
                setTextColor(resources.getColor(R.color.muted, null))
                setPadding(0, dp(16), 0, 0)
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            })
        }
        // ٢٦ ديسمبر ٢٠٢٦ — **الباب كان مكتوب مرتين.** اللقطة الأولى: سطر صغير لاصق
        // فوق الكارت + عنوان الباب الكبير تحته بنفس الاسم. لما أول سجل في الصفحة
        // بيبدأ باب، العنوان بيتكتب جوّه الصفحة، فاللاصق بيتشال — والدور اللاصق
        // بيفضل للصفحة اللي بتبدأ جوّه باب (مفيش عنوان جوّاها).
        // ١ يناير ٢٠٢٧ — الرأس بيعرض باب الصفحة دايمًا (شيلنا نسخة الصفحة).
        val chapterNow = recs.firstOrNull()?.chapter?.takeIf { it.isNotEmpty() }
            ?: book?.chapterAt(firstRecord).orEmpty()
        chapterTv?.text = chapterNow
        chapterTv?.visibility = if (chapterNow.isBlank()) View.GONE else View.VISIBLE
        chapterTv?.visibility = if (chapterNow.isBlank()) View.GONE else View.VISIBLE
        updateCounter()
        savePos(firstRecord)
        sv?.scrollTo(0, 0)
        if (dir != 0) {
            // حركة بسيطة في اتجاه التنقّل — الصفحة بتيجي من ناحية اللي بعدها.
            col.translationX = if (dir > 0) dp(26).toFloat() else -dp(26).toFloat()
            col.alpha = 0.35f
            col.animate().translationX(0f).alpha(1f).setDuration(170).start()
        }
        android.util.Log.i(
            "READER_PAGE",
            "bookId=" + bookId + " page=" + (p + 1) + "/" + pages + " records=" + recs.size +
                " drawnLines=" + col.childCount + " chapter=" + chapterNow
        )
        // ٢٦ ديسمبر ٢٠٢٦ — **عدّ السطور المقيس مش المتوقّع.** بعد التخطيط، مجموع
        // `lineCount` لكل `TextView` = السطور المرسومة، واللي منها جوّه المساحة الظاهرة
        // = السطور اللي المستخدم شافها فعلًا. الرقم بيتطبع في اللوج فالفحص يقيسه.
        sv?.post {
            try {
                var all = 0
                var vis = 0
                val sy = sv?.scrollY ?: 0
                val sh = sv?.height ?: 0
                fun walk(v: View, top: Int) {
                    if (v is TextView) {
                        all += v.lineCount
                        val lay = v.layout
                        if (lay != null && v.height > 0 && sh > 0) {
                            val vt = maxOf(top, sy)
                            val vb = minOf(top + v.height, sy + sh)
                            if (vb > vt) {
                                val f = lay.getLineForVertical(vt - top)
                                val l = lay.getLineForVertical(vb - top - 1)
                                if (l >= f) vis += l - f + 1
                            }
                        }
                    } else if (v is ViewGroup) {
                        for (k in 0 until v.childCount) {
                            val ch = v.getChildAt(k)
                            walk(ch, top + ch.top)
                        }
                    }
                }
                walk(col, 0)
                android.util.Log.i(
                    "READER_LINES",
                    "bookId=" + bookId + " page=" + (p + 1) + " rendered=" + all + " visible=" + vis
                )
            } catch (e: Throwable) {
                CrashGuard.log(e)
            }
        }
    }

    /** بادج صغير بحواف مدوّرة — «المتن» و«الشرح» في التصميم المعتمد. */
    /** ١ يناير ٢٠٢٧ — زرار دايرة كحلية بإطار دهبي للخط (زي اللوحة: − و +). */
    private fun roundBtn(label: String, onClick: () -> Unit): TextView = TextView(requireContext()).apply {
        text = label
        textSize = 14f
        gravity = Gravity.CENTER
        setTextColor(com.daftari.app.ui.design.DesignTokens.GOLD_ON_DARK)
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(resources.getColor(R.color.navy, null))
            setStroke(dp(2), resources.getColor(R.color.gold, null))
        }
        isClickable = true
        isFocusable = true
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(dp(24), dp(24)).apply { marginStart = dp(6) }
    }

    private fun pill(label: String, bg: Int, fg: Int): TextView = TextView(requireContext()).apply {
        text = label
        textSize = 11f
        setTextColor(fg)
        gravity = Gravity.CENTER
        setPadding(dp(10), dp(3), dp(10), dp(3))
        layoutDirection = View.LAYOUT_DIRECTION_RTL
        background = GradientDrawable().apply {
            cornerRadius = dp(12).toFloat()
            setColor(bg)
        }
    }

    /**
     * ١ يناير ٢٠٢٧ — **كارت الآية اللي بيفتح الصفحة، بدايرة المصدر.**
     * المرجع من `ayah_refs` في السجل نفسه (`"25:48"`)، والنص من `QuranDb`،
     * والسورة من `SURA_NAMES`. **لو أي خطوة فشلت بيرجع `null`** — مفيش كارت
     * ومفيش نص بيتألّف.
     */
    private fun ayahCardFor(recs: List<ReaderRecord>): View? {
        val ref = recs.firstOrNull { it.ayahRefs.isNotEmpty() }?.ayahRefs?.firstOrNull() ?: return null
        val parts = ref.split(":")
        if (parts.size != 2) return null
        val sura = parts[0].trim().toIntOrNull() ?: return null
        val ayah = parts[1].trim().toIntOrNull() ?: return null
        if (sura < 1 || sura > 114 || ayah < 1) return null
        val ctx = requireContext()
        // ١ يناير ٢٠٢٧ — الاسم `ayahTxt` مش `text`: `text` جوّه `TextView.apply` بيشاور
        // على الـ`TextView.text`، والظلّ المحلي كان بيمنع الإسناد (خطأ كومپايل حقيقي).
        val ayahTxt = try { com.daftari.app.quran.QuranDb.ayahText(ctx, sura, ayah) }
            catch (e: Throwable) { CrashGuard.log(e); null }
        if (ayahTxt.isNullOrBlank()) return null
        val suraName = try { com.daftari.app.quran.QuranDb.SURA_NAMES[sura - 1] }
            catch (e: Throwable) { "" }
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(resources.getColor(R.color.cream, null))
                setStroke(dp(0.5f), resources.getColor(R.color.gold, null))
            }
            setPadding(dp(11), dp(6), dp(11), dp(6))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(16) }
        }
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.TOP
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        // ١ يناير ٢٠٢٧ — **الدايرة على شمال الكارت مش يمينه** (تصحيح Main ٦:٠٦ص):
        // اللوحة بتحطّها في حد الكارت الشمال والنص محاذي يمين جنبها. في RTL أول
        // عنصر بيتحطّ يمين، فالدايرة بتتضاف **آخر** عشان تطلع على الشمال.
        val ayahTv = TextView(ctx).apply {
            this.text = ayahAware(ayahTxt, resources.getColor(R.color.reader_ayah, null))
            textSize = fontSp() - 1f
            setTextColor(resources.getColor(R.color.reader_ayah, null))
            try { typeface = resources.getFont(R.font.kfgqpc_hafs) } catch (e: Throwable) { CrashGuard.log(e) }
            setLineSpacing(dp(2).toFloat(), 1.35f)
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            textDirection = View.TEXT_DIRECTION_RTL
        }
        row.addView(ayahTv, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(sourceCircle(suraName, ayah.toString(), gapOnStart = true))
        card.addView(row)
        return card
    }

    /**
     * ١ يناير ٢٠٢٧ — **رأس كارت المتن زي اللوحة: «بلوغ المرام · الحديث 1».**
     * قبل كده كان بيعرض `page` بس (رقم الصفحة) فكان بيطلع «1» — واللوحة بتسمّي
     * الكتاب والحديث. الاسم والرقم **من الملف**: `book` في الترويسة و`hadith_number`
     * في السجل. الاسم بيختصر عند « من » (اللوحة بتقول «بلوغ المرام» مش العنوان كامل)،
     * ولو مفيش `hadith_number` بنرجع للي في الملف زي ما هو — مفيش رقم بنخترعه.
     */
    private fun citeFor(rec: ReaderRecord): String {
        if (rec.hadithNumber.isEmpty()) return rec.cite
        val full = (book?.title ?: "").ifBlank { bookTitle }
        val short = if (full.contains(" من ")) full.substringBefore(" من ") else full
        return if (short.isBlank()) "الحديث " + rec.hadithNumber
        else short + " · الحديث " + rec.hadithNumber
    }

    /**
     * ٢٦ ديسمبر ٢٠٢٦ — **كارت المتن** بالتصميم المعتمد: بادج أخضر «المتن» على اليمين،
     * والمصدر («بلوغ المرام · حديث ٢٩» = `page_label`) على الشمال، والنص في الوسط.
     * المحتوى نفسه ما اتغيّرش — نفس [TextKinds] اللي بتلوّن الآية واسم النبي ﷺ.
     */
    private fun matnCard(t: String, cite: String): View {
        val ctx = requireContext()
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(resources.getColor(R.color.cream, null))
                setStroke(dp(0.5f), resources.getColor(R.color.gold, null))
            }
            setPadding(dp(11), dp(10), dp(11), dp(10))
            // اللوحة: الفاصل بين الكروت ٤٤px = ١٦٫٨dp (كان ١٠).
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(16) }
        }
        val head = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        head.addView(pill("المتن", resources.getColor(R.color.heading, null),
            resources.getColor(R.color.on_navy, null)))
        if (cite.isNotEmpty()) {
            head.addView(TextView(ctx).apply {
                text = U.latin(cite)
                textSize = 10f
                gravity = Gravity.START
                setTextColor(resources.getColor(R.color.muted, null))
                setPadding(dp(8), 0, 0, 0)
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            }, LinearLayout.LayoutParams(0, -2, 1f))
        }
        card.addView(head)
        // ١ يناير ٢٠٢٧ — **دايرة مصدر الآية** (اللوحة المعتمدة): آية الباب بتتعرض
        // بالدايرة الكحلية بإطار دهبي جنبها. المصدر **من مطابقة `AyahInBook`** المحسوبة
        // وقت الفهرسة ومخزّنة في `ayah_hits` — **مش من تخمين**. ولو مفيش مطابقة،
        // الدايرة ما تظهرش والنص يفضل زي ما هو (قاعدة: آية غلط أوسخ من آية بلا لون).
        val isAyah = try { TextKinds.kindOf(requireContext(), t) == TextKinds.Kind.AYAH }
            catch (e: Throwable) { false }
        val hit = if (isAyah) try { store?.ayahHits(AyahInBook.hash(t))?.firstOrNull() }
            catch (e: Throwable) { null } else null
        if (hit != null) {
            val row = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.TOP
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            }
            val suraName = try { com.daftari.app.quran.QuranDb.SURA_NAMES[hit.sura - 1] }
                catch (e: Throwable) { "" }
            row.addView(sourceCircle(suraName, hit.ayah.toString()))
            row.addView(bodyView(t), LinearLayout.LayoutParams(0, -2, 1f))
            card.addView(row)
        } else card.addView(bodyView(t))
        return card
    }

    /**
     * ١ يناير ٢٠٢٧ — **دايرة مصدر الآية** (اللوحة المعتمدة): دايرة كحلية بإطار دهبي
     * فيها «السورة» فوق ورقم الآية تحت. اللي في اللوحة: «الفرقان / 48».
     * المصدر **من بيانات الآية نفسها** (`ayah_hits`)، ولو مش معروف تفضل فاضية —
     * مفيش سورة تُخترع.
     */
    private fun sourceCircle(sura: String, ayah: String, gapOnStart: Boolean = false): View {
        val ctx = requireContext()
        val d = dp(56)
        return LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(resources.getColor(R.color.navy, null))
                setStroke(dp(2), resources.getColor(R.color.gold, null))
            }
            layoutParams = LinearLayout.LayoutParams(d, d).apply {
                if (gapOnStart) marginStart = dp(10) else marginEnd = dp(10)
            }
            addView(TextView(ctx).apply {
                text = sura
                textSize = 11f
                gravity = Gravity.CENTER
                setTextColor(resources.getColor(R.color.on_navy, null))
            })
            addView(TextView(ctx).apply {
                text = U.digits(ayah)
                textSize = 16f
                gravity = Gravity.CENTER
                // ١ يناير ٢٠٢٧ — **دهبي على كحلي، مش على ورق.** حارس النص الدهبي
                // رفض `R.color.gold` هنا (٢٫١٥:١ لو الخلفية ورق)، والقاعدة إن
                // النص الدهبي على الكحلي بـ`GOLD_ON_DARK`. الدايرة خلفيتها كحلية فعلًا.
                setTextColor(com.daftari.app.ui.design.DesignTokens.GOLD_ON_DARK)
            })
        }
    }

    /** متن السجل: النوع (آية/حديث/متن) بيحدد اللون، والنص بيتلوّن من [TextKinds]. */
    private fun bodyView(t: String): View {
        val ctx = requireContext()
        val kind = try { TextKinds.kindOf(ctx, t) } catch (e: Throwable) { CrashGuard.log(e); TextKinds.Kind.MATN }
        val base = when (kind) {
            TextKinds.Kind.AYAH -> resources.getColor(R.color.reader_ayah, null)
            TextKinds.Kind.HADITH -> resources.getColor(R.color.reader_hadith, null)
            else -> resources.getColor(R.color.ink, null)
        }
        // ٢٤ ديسمبر ٢٠٢٦ — الآية المقتبسة بتتعرض بنص المصحف وعلامات التجويد.
        // المطابقة **مش** بتتحسب هنا: مقروءة من `ayah_hits` بالبصمة، ففتح الصفحة
        // ما بيعملش أي مطابقة.
        val text = try { ayahAware(t, base) } catch (e: Throwable) { CrashGuard.log(e); U.latin(t) }
        return TextView(ctx).apply {
            this.text = text
            // ١ يناير ٢٠٢٧ — **المقاس من اللوحة بالبكسل، مش إحساس.** قياس اللوحة
            // (density 2.625): ارتفاع سطر النص ٥٢px والمسافة بين بدايات السطور
            // ٧٨px. قياس لقطتنا `53076879732`: ٦٣px و١٢٠px — يعني خطنا أكبر ١٫٢مرة
            // والتباعد أوسع. اللوحة فيها ١٩ شريط ولقطتنا ٩، والسبب ده.
            textSize = fontSp() - 3f
            setTextColor(base)
            // ١ يناير ٢٠٢٧ — **الآية بخط المصحف مش بخط عادي.** اللوحة المعتمدة
            // (`BookReaderFragment-design`) بتنص على `kfgqpc_hafs.ttf` بتشكيل كامل،
            // وباقي الأنواع تفضل على أميري.
            try {
                typeface = resources.getFont(
                    if (kind == TextKinds.Kind.AYAH) R.font.kfgqpc_hafs else R.font.amiri)
            } catch (e: Throwable) { CrashGuard.log(e) }
            setLineSpacing(dp(1).toFloat(), 1.30f)
            setPadding(0, dp(2), 0, dp(6))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            textDirection = View.TEXT_DIRECTION_RTL
        }
    }

    /** عنوان الباب جوّه الصفحة: دهبي على الكحلي — الأرضية بقت كحلية مش ورق. */
    private fun chapterHead(t: String): View {
        val ctx = requireContext()
        return LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(0, dp(10), 0, dp(6))
            addView(TextView(ctx).apply {
                text = U.latin(t)
                textSize = fontSp() + 1f
                setTextColor(com.daftari.app.ui.design.DesignTokens.GOLD_ON_DARK)
                try { typeface = resources.getFont(R.font.amiri_bold) } catch (e: Throwable) { CrashGuard.log(e) }
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                textDirection = View.TEXT_DIRECTION_RTL
            })
            addView(View(ctx).apply { setBackgroundColor(resources.getColor(R.color.gold, null)) },
                LinearLayout.LayoutParams(-1, dp(1)).apply { topMargin = dp(4) })
        }
    }

    /** الشرح: عنوان صغير + نص أهدى، عشان يبان تابع للمتن مش متن تاني. */
    private fun sharhView(t: String, withLabel: Boolean): View {
        val ctx = requireContext()
        return LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            // ٢٦ ديسمبر ٢٠٢٦ — كارت مستقل بحدّ ذهبي زي التصميم المعتمد.
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(resources.getColor(R.color.cream, null))
                setStroke(dp(0.5f), resources.getColor(R.color.gold, null))
            }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }
            // ٢٦ ديسمبر ٢٠٢٦ — الحشو الأفقي كان `dp(10)` هنا وفي `citeLine`، والمتن `0`.
            // القياس على لقطة المستخدم: حقّة المتن اليمين x=1004 وحقّة سطر المرجع x=974 —
            // فرق ٣٠px = ١٠dp بالظبط. فالسطور كانت بتبدأ من نقاط مختلفة. الكارت هو اللي
            // بيحشو ١٤dp (`:112`)، والباقي صفر عشان كل السطور تقف على عرض واحد.
            setPadding(0, 0, 0, dp(6))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            // ١ يناير ٢٠٢٧ — **البادج كان شريط دهبي بعرض الكارت كله** (لقطة `53076879732`):
            // `pill` بتضاف لـLinearLayout رأسي فبتتمدّد. اللوحة فيها شريحة صغيرة على
            // اليمين، فالبادج بيتحط في صف أفقي بياخد عرض المحتوى بس.
            val headRow = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                setPadding(0, 0, 0, dp(4))
            }
            headRow.addView(pill("الشرح", resources.getColor(R.color.gold_ink, null),
                resources.getColor(R.color.navy, null)))
            addView(headRow)
            addView(TextView(ctx).apply {
                // ٢٤ ديسمبر ٢٠٢٦ — الآية جوّه الشرح بتتعرض آية كمان، زي المتن.
                text = ayahAware(t, resources.getColor(R.color.muted, null))
                textSize = fontSp() - 2f
                setTextColor(resources.getColor(R.color.muted, null))
                try { typeface = resources.getFont(R.font.amiri) } catch (e: Throwable) { CrashGuard.log(e) }
                setLineSpacing(dp(1).toFloat(), 1.20f)
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                textDirection = View.TEXT_DIRECTION_RTL
            })
        }
    }

    /** الجزء / الصفحة في المطبوع — معلومة، مش عنوان. كارت كريمي زي باقي الكروت. */
    private fun citeLine(t: String): View = LinearLayout(requireContext()).apply {
        orientation = LinearLayout.VERTICAL
        layoutDirection = View.LAYOUT_DIRECTION_RTL
        background = GradientDrawable().apply {
            cornerRadius = dp(14).toFloat()
            setColor(resources.getColor(R.color.cream, null))
            setStroke(dp(0.5f), resources.getColor(R.color.gold, null))
        }
        setPadding(dp(12), dp(10), dp(12), dp(10))
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }
        addView(TextView(requireContext()).apply {
            text = U.latin(t)
            textSize = 11f
            setTextColor(resources.getColor(R.color.muted, null))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            textDirection = View.TEXT_DIRECTION_RTL
        })
    }

    /**
     * ٢٦ ديسمبر ٢٠٢٦ — **لوحة أسفل الصفحة بالتصميم المعتمد:** صف «الطبقات» (المتن ·
     * الشرح · الآية بخط أميري) وصف «التجويد» بنقط ملوّنة.
     *
     * **العدد ٧ مش ٤، والسبب مقاس:** `TajweedStore.RULES` فيه ١٧ قاعدة بتتوزع على
     * ٧ عائلات لونية فعليًا في الكود (مد · غنة · إخفاء · لا ينطق · قلقة · إدغام ·
     * إقلاب). التصميم بيرسم ٤. لو عرضت ٤ بس، ٣ عائلات بتلوّن النص من غير مفتاح =
     * مفتاح ناقص بيكدب. فالسبعة معروضة، والدمج لـ٤ قرار صاحب التطبيق.
     */
    /**
     * ٢٤ ديسمبر ٢٠٢٦ — نص السجل للعرض: لو فيه آيات مطابقة متخزّنة، بتتعرض بنص
     * المصحف وعلامات التجويد وألوانها؛ ولو مفيش، النص زي ما هو (نفس المسار القديم).
     *
     * [AyahInBook.hash] بتتحسب على النص **قبل** `U.latin`، و`U.latin` بتحوّل رقم برقم
     * (الطول ما بيتغيرش)، فمواضع المطابقة صالحة على النص المحوّل.
     */
    private fun ayahAware(t: String, base: Int): CharSequence {
        val ctx = requireContext()
        val hits = try { store?.ayahHits(AyahInBook.hash(t)) ?: emptyList() } catch (e: Throwable) { emptyList() }
        val shown = com.daftari.app.U.latin(t)
        if (hits.isEmpty()) return try { TextKinds.marked(ctx, shown, base) } catch (e: Throwable) { CrashGuard.log(e); shown }
        // سطر قياس واحد لكل سجل فيه آية: العدّ من اللوج، مش من اللقطة.
        android.util.Log.e("READER_AYAH", "bookId=" + bookId + " hits=" + hits.size +
            " first=" + hits[0].sura + ":" + hits[0].ayah + " words=" + hits[0].words +
            " exact=" + hits[0].exact)
        return try { AyahInBook.render(ctx, shown, base, hits) } catch (e: Throwable) { CrashGuard.log(e); shown }
    }

    private fun colorKey(): View {
        val ctx = requireContext()
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(10), dp(2), dp(10), dp(6))
        }
        val A = com.daftari.app.ui.design.AppColors
        // ١ يناير ٢٠٢٧ — **كارتين كريميين زي اللوحة، مش سطور على الكحلي.**
        fun card(title: String, subtitle: String): LinearLayout {
            val c = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(resources.getColor(R.color.cream, null))
                    setStroke(dp(0.5f), resources.getColor(R.color.gold, null))
                }
                // اللوحة: كل كارت ~١٠٢px = ٣٩dp. حشو رأسي أقل ومسافات أضيق.
                setPadding(dp(11), dp(4), dp(11), dp(4))
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) }
            }
            c.addView(TextView(ctx).apply {
                text = title
                textSize = 12f
                setTextColor(resources.getColor(R.color.heading, null))
                try { typeface = resources.getFont(R.font.amiri_bold) } catch (e: Throwable) { CrashGuard.log(e) }
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            })
            if (subtitle.isNotEmpty()) c.addView(TextView(ctx).apply {
                text = subtitle
                textSize = 9f
                setPadding(0, 0, 0, 0)
                setTextColor(resources.getColor(R.color.muted, null))
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            })
            return c
        }
        val layers = card("الطبقات", "الآية · المتن · الشرح — وكل واحد بمصدره")
        val layersRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(0, dp(2), 0, 0)
        }
        for ((name, color) in listOf(
            "الآية" to resources.getColor(R.color.gold, null),
            "المتن" to resources.getColor(R.color.navy, null),
            "الشرح" to resources.getColor(R.color.reader_ayah, null))) {
            layersRow.addView(View(ctx).apply {
                setBackgroundColor(color)
                layoutParams = LinearLayout.LayoutParams(dp(9), dp(9)).apply { marginEnd = dp(4) }
            })
            layersRow.addView(TextView(ctx).apply {
                text = name
                textSize = 10f
                setTextColor(resources.getColor(R.color.muted, null))
                setPadding(0, 0, dp(10), 0)
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            })
        }
        layers.addView(layersRow)
        box.addView(layers)

        // مفتاح التجويد: مقفول افتراضيًا وبينفتح بالدوس (قرار المالك ٢٦ ديسمبر)،
        // ٧ عائلات بأسمائها عشان مفيش قاعدة بتلوّن النص من غير مفتاح.
        val taj = card("مفتاح ألوان التجويد", "ألوان على حروف الآية — اضغط للفتح")
        val tajRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(0, dp(4), 0, 0)
            visibility = View.GONE
        }
        for ((name, color) in listOf(
            "مد" to A.c_tj_madd,
            "غنة" to A.c_tj_ghunnah,
            "إخفاء" to A.c_tj_ikhafa,
            "لا ينطق" to A.c_tj_silent,
            "قلقة" to A.c_tj_qalaqah,
            "إدغام" to A.c_tj_idgham,
            "إقلاب" to A.c_tj_iqlab)) {
            tajRow.addView(View(ctx).apply {
                setBackgroundColor(color)
                layoutParams = LinearLayout.LayoutParams(dp(7), dp(7)).apply { marginEnd = dp(3) }
            })
            tajRow.addView(TextView(ctx).apply {
                text = name
                textSize = 9f
                setTextColor(resources.getColor(R.color.muted, null))
                setPadding(0, 0, dp(8), 0)
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            })
        }
        taj.addView(tajRow)
        val tajTitle = taj.getChildAt(1) as? TextView
        taj.isClickable = true
        taj.setOnClickListener {
            val open = tajRow.visibility == View.VISIBLE
            tajRow.visibility = if (open) View.GONE else View.VISIBLE
            tajTitle?.text = if (open) "ألوان على حروف الآية — اضغط للفتح"
                else "ألوان على حروف الآية — اضغط للإغلاق"
        }
        box.addView(taj)
        return box
    }

    // ------------------------------------------------------------------ التنقّل

    private fun turn(dir: Int) {
        if (book == null) return
        val next = (page + dir).coerceIn(0, pages - 1)
        if (next == page) return
        loadPage(next, dir)
    }

    private fun goPage(p: Int) {
        val target = p.coerceIn(0, pages - 1)
        loadPage(target, if (target >= page) 1 else -1)
    }

    private fun showToc() {
        val b = book
        if (b == null) {
            toast("الكتاب لسه ما اتجهّزش.")
            return
        }
        if (b.chapters.isEmpty()) {
            AlertDialog.Builder(requireContext())
                .setTitle("فهرس الأبواب")
                .setMessage("الكتاب ده مفيهوش أسماء أبواب في بياناته.")
                .setPositiveButton("تمام", null)
                .show()
            return
        }
        val names = b.chapters.map { U.latin(it.name) }.toTypedArray()
        AlertDialog.Builder(requireContext())
            .setTitle("فهرس الأبواب")
            .setItems(names) { _, idx ->
                try { goPage(b.chapters[idx].record / PAGE) } catch (e: Throwable) { CrashGuard.log(e) }
            }
            .setNegativeButton("إغلاق", null)
            .show()
    }

    /**
     * ١ يناير ٢٠٢٧ — **العدّاد بصيغة اللوحة، والرقم من الملف.**
     * اللوحة: «الحديث 2 من الباب · حديث 1358». الـ١٣٥٨ اللي في اللوحة **غلط**:
     * ملف `bulugh-maram.001.jsonl` فيه ١٤٥٢ سجل وكلهم ليهم `hadith_number`، فالإجمالي
     * بيتحسب من `book.count` (المسح الحقيقي للملف) — مش رقم ثابت في الكود.
     * «X من الباب» = ترتيب السجل جوّه بابه، محسوب من فهرس الأبواب اللي جاي من الملف.
     */
    private fun updateCounter() {
        val L = "\u2066"
        val R = "\u2069"
        val total = book?.count ?: 0
        if (total <= 0) {
            counter?.text = L + "الصفحة " + U.digits((page + 1).toString()) + " من " + U.digits(pages.toString()) + R
            return
        }
        val firstRecord = page * PAGE
        val chapters = book?.chapters.orEmpty()
        var start = 0
        for (ch in chapters) if (ch.record <= firstRecord) start = ch.record
        val inChapter = firstRecord - start + 1
        counter?.text = L + "الحديث " + U.digits(inChapter.toString()) + " من الباب · حديث " +
            U.digits(total.toString()) + R
    }

    // ------------------------------------------------------------------ حجم الخط

    private fun fontSp(): Float = try {
        com.daftari.app.data.Prefs(requireContext()).readerSize
    } catch (e: Throwable) {
        CrashGuard.log(e)
        18f
    }

    private fun bumpFont(d: Int) {
        val p = try { com.daftari.app.data.Prefs(requireContext()) } catch (e: Throwable) { CrashGuard.log(e); null } ?: return
        p.readerSize = p.readerSize + d
        // إعادة رسم الصفحة الحالية بالمقاس الجديد من غير تنقّل.
        loadPage(page, 0)
        toast("حجم الخط: " + U.digits(p.readerSize.toInt().toString()))
    }

    // ------------------------------------------------------------------ الموضع

    private fun sp() = requireContext().getSharedPreferences("daftari", Context.MODE_PRIVATE)

    private fun savePos(record: Int) = try {
        sp().edit().putInt("libPos:" + bookId, record).apply()
    } catch (e: Throwable) {
        CrashGuard.log(e)
    }

    private fun savedRecord(): Int = try {
        sp().getInt("libPos:" + bookId, 0)
    } catch (e: Throwable) {
        0
    }

    // ------------------------------------------------------------------ مساعدات

    private fun showStatus(line1: String, line2: String) {
        val ctx = requireContext()
        val box = statusBox ?: LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(18))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }.also { statusBox = it }
        box.removeAllViews()
        box.addView(TextView(ctx).apply {
            text = line1
            textSize = 17f
            setTextColor(resources.getColor(R.color.heading, null))
            try { typeface = resources.getFont(R.font.amiri_bold) } catch (e: Throwable) { CrashGuard.log(e) }
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        })
        box.addView(TextView(ctx).apply {
            text = line2
            textSize = 13f
            setTextColor(resources.getColor(R.color.muted, null))
            setPadding(0, dp(8), 0, 0)
            setLineSpacing(dp(4).toFloat(), 1.2f)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        })
        val col = content ?: return
        col.removeAllViews()
        if (box.parent == null) col.addView(box)
        chapterTv?.visibility = View.GONE
        counter?.text = ""
    }

    private fun hideStatus() {
        statusBox?.let { if (it.parent != null) (it.parent as? ViewGroup)?.removeView(it) }
    }

    /**
     * ١ يناير ٢٠٢٧ — [filled] = دهبي مليان بحبر كحلي (زي «التالي» في اللوحة)،
     * وغير كده شريحة بإطار دهبي على الكحلي (زي «فهرس» و«السابق»).
     */
    private fun chip(label: String, filled: Boolean = false, onClick: () -> Unit): TextView {
        val ctx = requireContext()
        return TextView(ctx).apply {
            text = label
            textSize = 12f
            isClickable = true
            if (filled) {
                setTextColor(resources.getColor(R.color.navy, null))
            } else {
                setTextColor(resources.getColor(R.color.on_navy, null))
            }
            setPadding(dp(10), dp(3), dp(10), dp(3))
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                if (filled) {
                    setColor(resources.getColor(R.color.gold, null))
                } else {
                    setColor(0x00000000)
                    setStroke(dp(0.5f), resources.getColor(R.color.gold, null))
                }
            }
            val lp = LinearLayout.LayoutParams(-2, -2)
            lp.marginStart = dp(6)
            layoutParams = lp
            setOnClickListener { try { onClick() } catch (e: Throwable) { CrashGuard.log(e) } }
        }
    }

    private fun toast(msg: String) {
        try {
            android.widget.Toast.makeText(requireContext(), msg, android.widget.Toast.LENGTH_SHORT).show()
        } catch (e: Throwable) {
            CrashGuard.log(e)
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    /**
     * ٢٦ ديسمبر ٢٠٢٦ — **السحب الأفقي بين الصفحات من غير أي مكتبة زيادة، ومن غير
     * `GestureDetector`.**
     *
     * ليه مش `GestureDetector`: `SimpleOnGestureListener.onFling` توقيعه بيختلف بين
     * نسخ الـSDK، و`override` عليه كسر البناء (`'onFling' overrides nothing` في جولة
     * `51912392393`). القياس في `dispatchTouchEvent` مباشرة — `ACTION_DOWN`/`ACTION_UP`
     * ثوابت مش توقيعات — بيدّي نفس النتيجة بلا أي اعتماد على شكل الـAPI.
     *
     * الإيماءة بتتشاف من غير ما تاخد اللمسة، فالسكرول الرأسي جوّه الصفحة بيفضل شغال.
     */
    private class SwipeFrame(ctx: Context) : FrameLayout(ctx) {
        var onPage: ((Int) -> Unit)? = null
        private var downX = 0f
        private var downY = 0f
        private var downAt = 0L
        private var tracking = false

        override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
            try {
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = ev.x
                        downY = ev.y
                        downAt = System.currentTimeMillis()
                        tracking = true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (tracking) {
                            tracking = false
                            val dx = ev.x - downX
                            val dy = ev.y - downY
                            val dt = System.currentTimeMillis() - downAt
                            val minX = 56 * resources.displayMetrics.density
                            if (dt < 1200 && abs(dx) > minX && abs(dx) > abs(dy) * 1.4f) {
                                // اتجاه الكتاب العربي: السحب لليسار = الصفحة اللي بعدها.
                                onPage?.invoke(if (dx < 0) 1 else -1)
                            }
                        }
                    }
                    MotionEvent.ACTION_CANCEL -> tracking = false
                }
            } catch (e: Throwable) {
                CrashGuard.log(e)
            }
            return super.dispatchTouchEvent(ev)
        }
    }

    companion object {
        /** عدد السجلات في الصفحة. الكتاب كله ما بيتحمّلش في الذاكرة. */
        const val PAGE = 30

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
