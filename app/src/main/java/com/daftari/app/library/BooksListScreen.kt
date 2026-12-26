package com.daftari.app.library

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
 * ٢٠ ديسمبر ٢٠٢٦ — قايمة كتب التصنيف.
 *
 * ليه: كارت التصنيف كان بيفتح شاشة واحدة مكتوبة بالإيد (`SignsScreen`) أو ما بيفتحش حاجة،
 * فمفيش طريق يوصّل لأي كتاب. القايمة دي هي الحلقة اللي كانت ناقصة:
 * البيت ← المكتبة ← تصنيف ← **قايمة كتب** ← كتاب ← [BookReaderFragment].
 *
 * الأرقام من البيانات: الكتب من كتالوج المكتبة (`library2/catalog.json`)، وعدد الأبواب
 * من قاعدة الفهرس (`LibraryStore.bookChapterCount`) — مفيش رقم مكتوب بالإيد.
 */
class BooksListScreen : Fragment() {

    private var category = ""
    private var all = false

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        category = arguments?.getString("category") ?: ""
        // ٢٠ ديسمبر ٢٠٢٦ — الفحص بيوصل بالرقم (`BooksN:1`) مش بالاسم العربي: الاسم
        // بيتقطّع في `adb shell`، والشاشة كانت بتطلع «مش لاقيين القسم ده» فالفحص يقول
        // إن القارئ مكسور وهو بيقيس شاشة خطأ. الرقم ASCII ومقروء من الكتالوج نفسه.
        val categoryN = arguments?.getInt("category_n") ?: 0
        all = arguments?.getBoolean("all") ?: false
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(resources.getColor(R.color.cream, null))
            setPadding(dp(12), dp(10), dp(12), dp(28))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        val cat = try { LibraryCatalogLoader.load(ctx) } catch (e: Throwable) { CrashGuard.log(e); null }
        val mine = if (categoryN > 0) cat?.categories?.firstOrNull { it.n == categoryN }
                   else cat?.categories?.firstOrNull { it.name == category }
        if (category.isBlank() && mine != null) category = mine.name
        col.addView(TextView(ctx).apply {
            text = if (all) ALL_BOOKS else if (category.isNotBlank()) category else "تصنيف " + categoryN
            textSize = 18f
            setTextColor(resources.getColor(R.color.heading, null))
            try { typeface = resources.getFont(R.font.amiri_bold) } catch (e: Throwable) {}
            setPadding(0, 0, 0, dp(10))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        })
        val books = cat?.books?.filter { mine?.bookIds?.contains(it.id) == true }.orEmpty()
        // ٢٦ ديسمبر ٢٠٢٦ — **الشاشة بتنادي التجهيز بنفسها** (اتشال من `DaftariApp.onCreate`).
        // قبل كده كانت بتقرا `LibraryBoot.state` وتفترض إن حد بدّأ. لو محدش بدّأ، الحالة
        // `NotStarted` والشاشة تقول «الفهرس لسه ما بدأش» للأبد.
        LibraryBoot.start(ctx) { view?.post { if (isAdded) parentFragmentManager.beginTransaction()
            .detach(this@BooksListScreen).attach(this@BooksListScreen).commitAllowingStateLoss() } }
        val store = try { LibraryBoot.open(ctx) } catch (e: Throwable) { CrashGuard.log(e); null }

        // ٢٤ ديسمبر ٢٠٢٦ — **«كل الكتب»: الرفّ بيوصل لكل كتاب في الفهرس.**
        // القراءة من الفهرس نفسه (`indexedBooks`) مش من الكتالوج، فمفيش كتاب يتلاقى
        // في البحث وما يتلاقاش في التصنيفات. لو الفهرس لسه بيتبني، الشاشة تقول كده
        // بدل ما تطلع فاضية.
        if (all) {
            val indexed = try { store?.indexedBooks().orEmpty() } catch (e: Throwable) { CrashGuard.log(e); emptyList() }
            // ٢٥ ديسمبر ٢٠٢٦ — **«ستة كتب في المكتبة» والتطبيق فيه ٥٧.**
            // الفهرس بيتبني على الجهاز في ~٦ ثواني، و`indexedBooks()` بترجّع اللي اتبنى
            // لحد دلوقتي. الشاشة كانت بتعرض الناقص كأنه كل المكتبة: العدد «ستة كتب في
            // المكتبة» من `shelfLine(indexed.size)`، والصفوف ٦ كتب — والمستخدم بيدوس
            // «كل الكتب» عشان يشوف مكتبته فيلاقي سُدسها. (`LibraryFragment` بيقول ٥٧
            // من الكتالوج، فالاتنين مختلفين على نفس الشاشة.)
            // القاعدة: العدد ما يتقالش إلا لما الفهرس يبقى **جاهز**. وقبل كده الشاشة
            // بتقول شغل بيحصل وعدّاد حقيقي، زي `BookReaderFragment`.
            val boot = LibraryBoot.state
            if (boot !is LibraryBoot.State.Ready) {
                val (l1, l2) = when (boot) {
                    is LibraryBoot.State.Building -> Pair(
                        "الفهرس بيتبني — " + boot.books + " كتاب · " + boot.records + " سجل لحد دلوقتي.",
                        "كل الكتب هتظهر هنا أول ما يخلص. مفيش حاجة محتاجة منك."
                    )
                    is LibraryBoot.State.Failed -> Pair("تعذّر بناء فهرس المكتبة.", boot.message)
                    else -> Pair("الفهرس لسه ما بدأش.", "كل الكتب هتظهر هنا أول ما يبدأ.")
                }
                val l1v = TextView(ctx).apply {
                    text = l1
                    textSize = 14f; setTextColor(resources.getColor(R.color.muted, null))
                    setPadding(0, dp(6), 0, 0)
                    layoutDirection = View.LAYOUT_DIRECTION_RTL
                }
                val l2v = TextView(ctx).apply {
                    text = l2
                    textSize = 12f; setTextColor(resources.getColor(R.color.muted, null))
                    setPadding(0, dp(4), 0, 0)
                    layoutDirection = View.LAYOUT_DIRECTION_RTL
                }
                col.addView(l1v); col.addView(l2v)
                // ٢٦ ديسمبر ٢٠٢٦ — **الشاشة كانت بتقرا `state` مرة واحدة ومش بتسأل تاني.**
                // المستخدم شاف «٧٩٬١٦١ سجل» ثابت ٦٤ ثانية على جهاز حقيقي — البناء مكانش
                // واقف، الشاشة مكانتش بتعيد الرسم. دلوقتي بتتابع لحد ما توصل `Ready`
                // وتعيد بناء نفسها، أو تفشل فتقلب الرسالة.
                var retryAdded = false
                if (boot is LibraryBoot.State.Failed) {
                    // الحالة الفاشلة قبل ما الشاشة تتبني: الزرار يتضاف فورًا، مفيش polling.
                    retryAdded = true
                    col.addView(com.daftari.app.build.blk4.B4.button(ctx, "إعادة المحاولة") {
                        l2v.text = "بيحاول تاني…"
                        LibraryBoot.start(ctx) { }
                    })
                }
                if (boot is LibraryBoot.State.Building) {
                    val h = android.os.Handler(android.os.Looper.getMainLooper())
                    val poll = object : Runnable {
                        override fun run() {
                            if (!isAdded) return
                            when (val st = LibraryBoot.state) {
                                is LibraryBoot.State.Ready -> try {
                                    parentFragmentManager.beginTransaction()
                                        .detach(this@BooksListScreen).attach(this@BooksListScreen)
                                        .commitAllowingStateLoss()
                                } catch (e: Throwable) { CrashGuard.log(e) }
                                is LibraryBoot.State.Building ->
                                    l1v.text = "الفهرس بيتبني — " + st.books + " كتاب · " + st.records + " سجل لحد دلوقتي."
                                is LibraryBoot.State.Failed -> {
                                    // ٢٦ ديسمبر ٢٠٢٦ — **زرار إعادة، مش رسالة وخلاص.**
                                    // البناء قابل للاستئناف، فالإعادة بتكمّل من آخر كتاب.
                                    // **مش نص بلون accent** — حارس `verifyAccentText` بيمنع
                                    // ده، وده صح: الزرار يبقى زرار مش سطر ملوّن.
                                    l1v.text = "تعذّر بناء فهرس المكتبة."
                                    l2v.text = st.message
                                    if (!retryAdded) {
                                        retryAdded = true
                                        col.addView(com.daftari.app.build.blk4.B4.button(ctx, "إعادة المحاولة") {
                                            l2v.text = "بيحاول تاني…"
                                            LibraryBoot.start(ctx) { }
                                            h.postDelayed(this, 400)
                                        })
                                    }
                                }
                                else -> Unit
                            }
                            // الحالة النهائية (Ready أو Failed) بتوقف المتابعة — مفيش polling أبدي.
                            if (isAdded && LibraryBoot.state is LibraryBoot.State.Building) h.postDelayed(this, 400)
                        }
                    }
                    h.postDelayed(poll, 400)
                }
            } else if (indexed.isEmpty()) {
                col.addView(TextView(ctx).apply {
                    text = "الفهرس جاهز ومفيهوش ولا كتاب. ده مش متوقع — بلّغ عنه."
                    textSize = 14f; setTextColor(resources.getColor(R.color.muted, null))
                    setPadding(0, dp(6), 0, 0)
                    layoutDirection = View.LAYOUT_DIRECTION_RTL
                })
            } else {
                col.addView(TextView(ctx).apply {
                    text = LibraryCatalog.shelfLine(indexed.size)
                    textSize = 12f; setTextColor(resources.getColor(R.color.muted, null))
                    setPadding(0, 0, 0, dp(8))
                    layoutDirection = View.LAYOUT_DIRECTION_RTL
                })
                for ((bid, ttl, recs) in indexed) {
                    // ٢٦ ديسمبر ٢٠٢٦ — **العنوان مش في ترويسة ملفات الكتب** (مقيس: `title=''`).
                    // فمسار البحث كان بيمرّر المعرّف اللاتيني عنوانًا، والقارئ بيكتبه فوق
                    // الصفحة — المستخدم يفتح كتاب ويلاقي «2348_riyad-salihin» عنوانًا.
                    // العنوان بيتاخد من الكتالوج (مطابقة بالـid أو باسم الملف)، والمعرّف
                    // اللاتيني آخر حل فقط.
                    val catTitle = cat?.books?.firstOrNull {
                        it.id == bid || it.file.substringAfterLast('/').substringBeforeLast('.') == bid
                    }?.title.orEmpty()
                    val name = ttl.ifBlank { catTitle }.ifBlank { bid }
                    col.addView(row(name, recs.toString() + " سجل", cover = BookCovers.forLibrary(bid, bid), onClick = {
                        parentFragmentManager.beginTransaction()
                            .replace(R.id.container, BookReaderFragment.make(bid, name))
                            .addToBackStack(null).commitAllowingStateLoss()
                    }))
                }
            }
            return ScrollView(ctx).apply { isFillViewport = true; addView(col) }
        }

        // علامات الساعة كانت الشاشة الوحيدة اللي كارت التصنيف بيفتحها. بتفضل موجودة،
        // بس كصف جوّه القايمة — مش بديل عن الكتب.
        if (category == LibraryCatsScreen.SIGNS_CATEGORY) {
            col.addView(row("علامات الساعة الكبرى", "عرض الشاشة", onClick = {
                parentFragmentManager.beginTransaction()
                    .replace(R.id.container, SignsScreen()).addToBackStack(null).commitAllowingStateLoss()
            }))
        }

        if (books.isEmpty()) {
            col.addView(TextView(ctx).apply {
                text = "مفيش كتب متنها متاح في التصنيف ده."
                textSize = 14f; setTextColor(resources.getColor(R.color.muted, null))
                setPadding(0, dp(6), 0, 0)
            })
        } else {
            for (b in books) {
                // عدد الأبواب من الفهرس. لو الفهرس لسه بيتبني، السطر بيقول كده بدل ما يقول صفر.
                val chapters = try { store?.bookChapterCount(b.id) ?: -1 } catch (e: Throwable) { CrashGuard.log(e); -1 }
                val sub = ArrayList<String>(3)
                if (b.author.isNotBlank()) sub.add(b.author)
                if (!b.present) {
                    // ٢٦ ديسمبر ٢٠٢٦ — **الصدق قبل الشكل:** الكتاب اللي ملفه مش في الحزمة
                    // كان شكله عادي وبيضغط وما بيحصلش حاجة. بقى معطّل بصريًا ومكتوب عليه
                    // السبب، والضغط بيقول السبب بدل ما يسكت.
                    sub.add("المحتوى مش متحمّل")
                } else if (chapters > 0) sub.add(chapters.toString() + " بابًا")
                else if (chapters < 0) sub.add("الفهرس لسه بيتجهّز")
                if (b.edition.isNotBlank()) sub.add(b.edition)
                col.addView(row(b.title, sub.joinToString(" · "), cover = BookCovers.forLibrary(b.id, b.file),
                    enabled = b.present, onClick = {
                    parentFragmentManager.beginTransaction()
                        .replace(R.id.container, BookReaderFragment.make(b.id, b.title))
                        .addToBackStack(null).commitAllowingStateLoss()
                }))
            }
        }
        return ScrollView(ctx).apply { isFillViewport = true; addView(col) }
    }

    /**
     * ٢١ ديسمبر ٢٠٢٦ — الصف بقى **كتاب** مش سطرين نص: غلاف على اليمين (محفور لو موجود،
     * مطبعي مرسوم لو مش موجود) والاسم والمؤلف والباب جنبه. نفس مكوّن BookCovers
     * المستخدم في المكتبة ونتيجة البحث — شكل واحد للكتاب في الشجرة كلها.
     */
    private fun row(title: String, sub: String, cover: String? = null, enabled: Boolean = true, onClick: () -> Unit): View {
        val ctx = requireContext()
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isClickable = true
            // ٢٦ ديسمبر ٢٠٢٦ — الكتاب اللي مفيش له متن بيبان معطّل (شفافية)، مش عادي.
            alpha = if (enabled) 1f else 0.45f
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = resources.getDrawable(R.drawable.bg_page, null)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) }
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setOnClickListener {
                if (!enabled) {
                    try {
                        android.widget.Toast.makeText(ctx, "المحتوى مش متحمّل — ملف الكتاب مش في النسخة المنزّلة.", android.widget.Toast.LENGTH_SHORT).show()
                    } catch (e: Throwable) { CrashGuard.log(e) }
                    return@setOnClickListener
                }
                try { onClick() } catch (e: Throwable) { CrashGuard.log(e) }
            }
        }
        card.addView(BookCovers.view(ctx, title, sub.substringBefore(" · "), cover))
        val textCol = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        card.addView(textCol, LinearLayout.LayoutParams(0, -2, 1f))
        textCol.addView(TextView(ctx).apply {
            text = title; textSize = 16f
            setTextColor(resources.getColor(R.color.ink, null))
            try { typeface = resources.getFont(R.font.amiri_bold) } catch (e: Throwable) {}
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            textDirection = View.TEXT_DIRECTION_RTL
        })
        if (sub.isNotBlank()) textCol.addView(TextView(ctx).apply {
            text = sub; textSize = 12f
            setTextColor(resources.getColor(R.color.muted, null))
            setPadding(0, dp(2), 0, 0)
            gravity = Gravity.RIGHT
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            textDirection = View.TEXT_DIRECTION_RTL
        })
        return card
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    companion object {
        /** ٢٤ ديسمبر ٢٠٢٦ — مدخل «كل الكتب»: الفهرس كله، من غير كتالوج. */
        const val ALL_BOOKS = "كل الكتب"

        fun makeAll(): BooksListScreen = BooksListScreen().apply {
            arguments = Bundle().apply { putBoolean("all", true) }
        }

        fun make(category: String): BooksListScreen = BooksListScreen().apply {
            arguments = Bundle().apply { putString("category", category) }
        }
        /** نفس الشاشة برقم التصنيف من الكتالوج (`BooksN:1`) — مسار الفحص، ASCII. */
        fun makeByNumber(n: Int): BooksListScreen = BooksListScreen().apply {
            arguments = Bundle().apply { putInt("category_n", n) }
        }
    }
}
