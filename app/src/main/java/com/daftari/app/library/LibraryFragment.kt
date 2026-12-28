package com.daftari.app.library

import com.daftari.app.ui.design.Kb
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.R
import org.json.JSONObject

data class LibItem(val title: String, val text: String)
data class LibBook(val title: String, val author: String, val source: String, val items: List<LibItem>)

object LibraryLogic {
    fun parse(json: String): LibBook {
        val o = JSONObject(json); val a = o.getJSONArray("items")
        return LibBook(o.getString("title"), o.getString("author"), o.getString("source"),
            (0 until a.length()).map { a.getJSONObject(it).let { x -> LibItem(x.getString("title"), x.getString("text")) } })
    }
    fun search(items: List<LibItem>, q: String): List<LibItem> {
        if (q.isBlank()) return items
        return items.filter { SearchText.matches(it.title + " " + it.text, q) }
    }
    /** تطبيع للبحث: يوسّع رموز الترضي والتصلية ثم يحذف التشكيل ويوحّد الحروف. */
    fun norm(s: String): String = SearchText.norm(s)
}

class LibraryFragment : Fragment() {
    private lateinit var root: LinearLayout
    private var book: LibBook? = null
    private var query = ""
    private var box: LinearLayout? = null
    /** حجم نص المادة — يتغيّر بالقرص في وضع التركيز (البند ٩). */
    private var itemSize = 18f
    private fun txt(t: String, size: Float = 14f, color: Int = R.color.ink, bold: Boolean = false) = TextView(requireContext()).apply {
        text = t; textSize = size; setTextColor(resources.getColor(color, null))
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        // ٢٨ ديسمبر ٢٠٢٦ — **بادينج ١٣px والتفاف.** سطر «25 تصنيفًا · 57 كتابًا في الكتالوج»
        // كان بيبدأ عند x=١٣ ويخرج تحت الإطار الذهبي، وكلمة «الكتالوج» مقطوعة.
        setPadding(dp(13), 6, dp(13), 6)
        setLineSpacing(0f, 1.3f)
        isSingleLine = false
        maxLines = 3
    }
    private var headTitle: android.widget.TextView? = null
    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
    private fun card() = com.daftari.app.ui.design.MoslayUi.cardFlat(requireContext())
    /**
     * ٢٨ ديسمبر ٢٠٢٦ — **المكتبة دخلت نظام أدواتي.** كانت `Ui.page`: ورق كريمي +
     * نقش مشربية + إطار ذهبي محفور + كروت بظل — لغة تصميم تانية خالص عن أدواتي
     * (كحلي + كروت كريمي مسطّحة + هيدر عنوان/سطر/تاريخ). المستخدم رفض ده بالحرف:
     * «شكل واحد لكل الشاشات». المحتوى زي ما هو، القوقعة بس اللي اتغيّرت.
     * `screenWithScroll` بيسلّم الـScrollView لأن `FocusTouch` (القرص) محتاجه.
     */
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View =
        com.daftari.app.ui.design.MoslayUi.screenWithScroll(
            requireContext(), "المكتبة الإسلامية", "كتبك وتصنيفاتك في مكان واحد", null
        ) { col, sv -> root = col; buildBody(sv) }

    private fun buildBody(sv: android.widget.ScrollView): View {
        try { itemSize = com.daftari.app.quran.FocusMode.clampSize(com.daftari.app.data.Prefs(requireContext()).readerSize) } catch (e: Throwable) { CrashGuard.log(e) }
        val arbaeen = try { Arbaeen.load(requireContext()) } catch (e: Throwable) { CrashGuard.log(e); null }
        when (arbaeen) {
            is Arbaeen.Load.Ok -> book = LibBook(
                arbaeen.header?.title ?: "الأربعون النووية",
                arbaeen.header?.author ?: "", arbaeen.header?.source ?: "",
                arbaeen.items.map { LibItem(it.title, it.text) }
            )
            // مصدر مش موجود أو مش مقروء: المستخدم يشوف السبب بدل مدخل فاضي.
            is Arbaeen.Load.Missing -> {
                book = null
                root.addView(com.daftari.app.ui.design.Ui.muted(requireContext(), arbaeen.reason))
            }
            null -> Unit
        }
        // العنوان والسطر والتاريخ بقوا في هيدر `MoslayUi` — مفيش عنوان تاني في الجسم.
        val titleView: View? = null
        // مدخل «تصنيفات المكتبة»: الشاشة اللي بتعرض التصنيفات والكتب (تصميم المكتبة v4/v5).
        // السهم آخر عنصر على الشمال (قاعدة RTL)، والصف نفسه هو اللي بيتداس.
        run {
            val card = com.daftari.app.ui.design.MoslayUi.cardFlat(requireContext()).apply {
                isClickable = true
                contentDescription = "تصنيفات المكتبة"
                setOnClickListener {
                    try {
                        parentFragmentManager.beginTransaction()
                            .replace(R.id.container, LibraryCatsScreen())
                            .addToBackStack(null).commitAllowingStateLoss()
                    } catch (e: Throwable) { CrashGuard.log(e) }
                }
            }
            val row = LinearLayout(requireContext()).apply { orientation = LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL }
            row.addView(TextView(requireContext()).apply {
                text = "تصنيفات المكتبة"; textSize = 15f
                setTextColor(resources.getColor(R.color.ink, null))
                gravity = android.view.Gravity.RIGHT
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            })
            row.addView(ChevronLeft(requireContext(), resources.getColor(R.color.muted, null), 16).apply {
                layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply { marginStart = dp(6) }
            })
            card.addView(row)
            root.addView(card)
        }
        val b = book
        if (b == null) {
            // ٢٦ ديسمبر ٢٠٢٦ — **«تعذّر تحميل المكتبة» رسالة خطأ على باب شغال.**
            // التصنيفات فوق شغالة (٢٥ تصنيفًا · ٥٧ كتابًا)، والكتاب الوحيد اللي بيتحمّل
            // هنا هو متن الأربعين النووية. غيابه مش عطل في المكتبة، فهو مش رسالة خطأ.
            // القاعدة: الباب يفضل يبان، واللي مش موجود يقول «هينزل»، مش «تعذّر».
            root.addView(txt("تصنيفات المكتبة فوق شغالة. نصوص الكتب اللي مش في النسخة دي هتنزل في تحديث بعد كده.", 13f, R.color.muted))
            return sv
        }
        val head = LibraryAttribution.card(requireContext(), booksCount = 0, openTitle = b.title, openAuthor = b.author, openSource = b.source)
        headTitle = (head as? android.view.ViewGroup)?.getChildAt(0) as? android.widget.TextView
        // ٢٨ ديسمبر ٢٠٢٦ — **صندوق الترخيص مش أول حاجة في المكتبة.** المستخدم بيفتح
        // المكتبة عشان الكتب، وكان بياخد أغلب الشاشة قبل أي تصنيف (Main ٩:٠٤).
        // مكانه آخر الشاشة، وأول حاجة تبقى التصنيفات. ‏`head` لسه في قائمة
        // `FocusTouch` فبيختفي في وضع التركيز زي الأول.
        val searchCard = com.daftari.app.ui.design.MoslayUi.cardFlat(requireContext())
        val et = EditText(requireContext()).apply { hint = "ابحث في الأحاديث"; imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH; setOnEditorActionListener { v, _, _ -> Kb.hide(v); true }; textSize = 14f; minHeight = 48; setTextColor(resources.getColor(R.color.ink, null)); setHintTextColor(resources.getColor(R.color.muted, null)); setBackgroundResource(R.drawable.bg_field); setPadding(36, 0, 36, 0); minHeight = 120 }
        // نفس الكلاس المختبر في SearchDebounceTest — مش منطق مكرر في الشاشة.
        val debounce = SearchDebounce()
        et.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(s: android.text.Editable?) {
                val q = s.toString()
                if (q.trim().length < 2) { query = ""; render(); return }
                debounce.submit(q) { query = it; render() }
            }
            override fun beforeTextChanged(a: CharSequence?, x: Int, y: Int, z: Int) {}
            override fun onTextChanged(a: CharSequence?, x: Int, y: Int, z: Int) {}
        })
        searchCard.addView(et); root.addView(searchCard)
        // ٢٣ ديسمبر ٢٠٢٦ — **مسار فحص للبحث:** `--es q "<كلمة>"` بيحط الاستعلام في الحقل
        // وبيشغّل البحث زي ما المستخدم كتبه. القياس على الجهاز محتاج كلمة عربية حقيقية،
        // و`adb shell input text` مش بيكتب عربي — فالطلب بيدخل من الـintent.
        try {
            val pre = activity?.intent?.getStringExtra("q") ?: ""
            if (pre.isNotBlank()) et.post { try { et.setText(pre); et.setSelection(pre.length) } catch (e: Throwable) { CrashGuard.log(e) } }
        } catch (e: Throwable) { CrashGuard.log(e) }
        LibraryBoot.start(requireContext()) { view?.post { render() } }
        box = LinearLayout(requireContext()).apply { orientation = LinearLayout.VERTICAL }
        root.addView(box); render()
        root.addView(head)
        // وضع التركيز (ضياء، البند ٩): ضغطة تُخفي العنوان وبطاقة التعريف والبحث، والقرص يغيّر حجم النص
        val chrome = com.daftari.app.ui.design.FocusTouch.Chrome(listOfNotNull(titleView, head, searchCard))
        com.daftari.app.ui.design.FocusTouch.attach(
            sv, chrome,
            onPinch = { scale ->
                itemSize = com.daftari.app.quran.FocusMode.sizeAfterPinch(itemSize, scale)
                try { com.daftari.app.data.Prefs(requireContext()).readerSize = itemSize } catch (e: Throwable) { CrashGuard.log(e) }
                render()
            }
        )
        return sv
    }
    private fun render() {
        val b = book ?: return; val bx = box ?: return
        // العدد من الفهرس المبني نفسه، مش رقم مكتوب في الكود: الكتاب اللي بيظهر في البحث
        // لازم يكون محسوب في العدد اللي فوق.
        val bootState = LibraryBoot.state
        (bootState as? LibraryBoot.State.Ready)?.let { st ->
            headTitle?.text = if (st.books > 0) "عن الكتب — " + LibraryCatalog.shelfLine(st.books) else "عن الكتب"
        }
        // كتب المكتبة مش مشحونة في النسخة دي: نقولها بصراحة، ولا نقول «لا نتائج» لمستخدم ما سألش.
        val missing = (bootState as? LibraryBoot.State.Ready)?.books == 0 ||
            (bootState is LibraryBoot.State.Failed && bootState.message?.contains("تحديث") == true)
        if (missing) {
            bx.removeAllViews()
            // ١٧ ديسمبر ٢٠٢٦: الحالة دي مش «لا نتائج» — المكتبة نفسها مش موجودة.
            // النص بيقول الحقيقة، والزرار بيوديه للمكان اللي ينزّلها منه بدل ما يقفل الشاشة.
            bx.addView(txt("كتب المكتبة مش موجودة على الجهاز لسه — البحث مبيشتغلش عليها. باقي التطبيق يعمل كالمعتاد.", 14f, R.color.muted))
            bx.addView(com.daftari.app.build.blk4.B4.button(requireContext(), "افتح مركز التنزيلات") {
                try {
                    com.daftari.app.tools.T.push(this, com.daftari.app.build.blk6.DownloadsCenter())
                } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
            })
            return
        }
        // بحث فاضي: إرشاد، مش نتيجة سلبية
        //
        // ٢٦ ديسمبر ٢٠٢٦ — **الشاشة كانت بتفضى تمامًا.** `return` من غير ما ترسم حاجة،
        // فالمستخدم بيشوف العنوان + كارت الحقوق + زرار البحث، وبعدهم بياض لحد آخر الشاشة
        // (لقطة أندرويد ١١: «مفيش ٢٥ تصنيف ومفيش ٥٢ كتاب»). والتصنيفات موجودة في
        // `library2/catalog.json` والكتالوج بيقراها — بس الشاشة مكانتش بترسمها.
        // القاعدة: **الشاشة اللي فاضية بلا رسالة عيب** — والشاشة اللي عندها محتوى
        // وبتعرض فراغ أسوأ. الحالة الفاضية هنا بقت **فهرس التصنيفات** نفسه.
        if (query.isBlank()) {
            bx.removeAllViews()
            val cat = LibraryCatalogLoader.load(requireContext())
            if (cat == null) {
                bx.addView(txt("فهرس المكتبة مش في النسخة دي.", 13f, R.color.muted))
                return
            }
            bx.addView(txt(cat.headerLine(), 11f, R.color.muted))
            val byId = cat.books.associateBy { it.id }
            for (c in cat.categories) {
                val present = c.bookIds.count { id -> byId[id]?.present == true }
                val card = com.daftari.app.ui.design.MoslayUi.cardFlat(requireContext()).apply {
                    isClickable = true
                    contentDescription = c.name
                    setOnClickListener {
                        try {
                            parentFragmentManager.beginTransaction()
                                .replace(R.id.container, BooksListScreen.make(c.name))
                                .addToBackStack(null).commitAllowingStateLoss()
                        } catch (e: Throwable) { CrashGuard.log(e) }
                    }
                }
                card.addView(txt(c.name + "  ·  " + present + " كتاب", 14f, R.color.ink))
                bx.addView(card)
            }
            return
        }
        bx.removeAllViews()
        // البحث الموحّد على كل كتب المكتبة من فهرس الـFTS. لو الفهرس لسه بيتبني بنقولها،
        // ما بنرجّعش «لا نتائج» وهو مش جاهز.
        if (query.isNotBlank()) {
            when (val st = LibraryBoot.state) {
                is LibraryBoot.State.Ready -> {
                    val store = LibraryBoot.open(requireContext())
                    val hits = store.search(query, 30, LibraryBoot.bodyReader(requireContext()))
                    // ٢٣ ديسمبر ٢٠٢٦ — الرقم في اللوج: عدد النتايج وأول كتاب وموضعه،
                    // عشان «البحث شغال» تبقى مقيسة مش مُدّعاة.
                    android.util.Log.i("LIB_SEARCH", "q=" + query + " hits=" + hits.size +
                        " first=" + (hits.firstOrNull()?.let { it.bookTitle + "#" + it.recordNumber } ?: "-"))
                    if (hits.isEmpty()) bx.addView(txt("لا نتائج في " + com.daftari.app.U.digits("${st.books}") + " كتاب", 13f, R.color.muted))
                    for (h in hits) bx.addView(card().apply {
                        // ٢٠ ديسمبر ٢٠٢٦ — النتيجة كانت بتوعد بمقتطف ومفيش طريق توصله.
                        // دلوقتي الضغط بيفتح القارئ على نفس السجل.
                        if (h.recordNumber > 0) {
                            isClickable = true
                            setOnClickListener {
                                try {
                                    parentFragmentManager.beginTransaction()
                                        .replace(R.id.container, com.daftari.app.library.BookReaderFragment.make(h.bookId, h.bookTitle, h.recordNumber))
                                        .addToBackStack(null).commitAllowingStateLoss()
                                } catch (e: Throwable) { CrashGuard.log(e) }
                            }
                        }
                        // ٢١ ديسمبر ٢٠٢٦ — نتيجة البحث بقت كتاب بغلافه، بنفس مكوّن الصف
                        // المستخدم في قايمة الكتب: صورة محفورة لو الكتاب له غلاف، وإلا
                        // غلاف مطبعي مرسوم. مفيش صف نص عريان في المكتبة.
                        val head = LinearLayout(requireContext()).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = android.view.Gravity.CENTER_VERTICAL
                            layoutDirection = android.view.View.LAYOUT_DIRECTION_RTL
                        }
                        head.addView(BookCovers.view(requireContext(), h.bookTitle, "", BookCovers.forLibrary(h.bookId, h.srcFile)))
                        val headText = LinearLayout(requireContext()).apply {
                            orientation = LinearLayout.VERTICAL
                            layoutDirection = android.view.View.LAYOUT_DIRECTION_RTL
                        }
                        head.addView(headText, LinearLayout.LayoutParams(0, -2, 1f))
                        addView(head)
                        headText.addView(txt(h.bookTitle, 15f, R.color.heading, true))
                        addView(com.daftari.app.ui.design.Ui.muted(requireContext(), h.location + (if (h.chapter.isNotBlank()) " · " + h.chapter else "")))
                        addView(txt(h.snippet, itemSize, R.color.ink).apply {
                            try { typeface = resources.getFont(R.font.amiri) } catch (e: Throwable) {}
                            // إبراز كلمات البحث في المقتطف: من غير كده المستخدم بيشوف نتيجة
                            // ومش عارف ليه طلعت.
                            val norm = com.daftari.app.library.SearchText.norm(h.snippet)
                            val sp = android.text.SpannableString(h.snippet)
                            for (t in com.daftari.app.library.SearchText.tokenize(query)) {
                                var i = norm.indexOf(t)
                                while (i >= 0 && i < sp.length) {
                                    sp.setSpan(android.text.style.StyleSpan(android.graphics.Typeface.BOLD), i, (i + t.length).coerceAtMost(sp.length), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                                    sp.setSpan(android.text.style.ForegroundColorSpan(resources.getColor(R.color.heading, null)), i, (i + t.length).coerceAtMost(sp.length), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                                    i = norm.indexOf(t, i + 1)
                                }
                            }
                            text = sp
                        })
                    })
                    bx.addView(com.daftari.app.ui.design.Ui.muted(requireContext(), "من " + com.daftari.app.U.digits(st.books.toString()) + " كتاب · " + com.daftari.app.U.digits(st.records.toString()) + " سجل مفهرس"))
                    return
                }
                is LibraryBoot.State.Building -> { bx.addView(txt("الفهرس بيتبني… (" + com.daftari.app.U.digits("${st.records}") + " سجل)", 13f, R.color.muted)); return }
                is LibraryBoot.State.Failed -> { bx.addView(txt(st.message ?: "تعذّر بناء الفهرس", 14f, R.color.muted)); return }
                LibraryBoot.State.NotStarted -> LibraryBoot.start(requireContext()) { view?.post { render() } }
            }
        }
        val list = LibraryLogic.search(b.items, query)
        if (list.isEmpty()) bx.addView(txt("لا نتائج", 13f, R.color.muted))
        for (it in list) bx.addView(card().apply {
            addView(txt(it.title, 15f, R.color.heading, true))
            addView(txt(it.text, itemSize, R.color.ink).apply { try { typeface = resources.getFont(R.font.amiri) } catch (e: Throwable) {} })
            addView(com.daftari.app.ui.design.Ui.muted(requireContext(), "المصدر: ${b.title}"))
        })
    }
    override fun onDestroyView() { box = null; super.onDestroyView() }
}
