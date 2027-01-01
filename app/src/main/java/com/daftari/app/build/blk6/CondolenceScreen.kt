package com.daftari.app.build.blk6

import android.content.Context
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.daftari.app.CrashGuard
import com.daftari.app.build.blk4.B4
import com.daftari.app.library.Adhkar2
import com.daftari.app.library.LibraryJson
import com.daftari.app.tools.T
import com.daftari.app.ui.design.StateView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * FAMILY-16: التعزية والمواساة وعيادة المريض.
 *
 * المحتوى من كتاب «الأذكار» للنووي (ت ٦٧٦هـ)، تحقيق الأرنؤوط، وهو الكتاب رقم 1956 في المكتبة.
 *
 * **اللي اتقاس على الملفين، وده الفرق المهم:**
 * - `library/chapters/1956_adhkar.json` هو **فهرس أبواب**، مش نص: ٢٣٨ عنوانًا وبلا متون
 *   (كل مدخل فيه `t` و`vol` وبس).
 * - النص نفسه في `library/books/1956_adhkar.001.jsonl`، وهو اللي المكتبة بتفهرسه.
 *
 * فاللي بتعمله الشاشة: بتاخد عناوين الأبواب من الفهرس، وبتجيب متن كل باب من الكتاب نفسه.
 * مفيش نص مكتوب في الكود، ومفيش حكم مخترع. ولو الكتاب مش في النسخة، الشاشة بتقول للمستخدم
 * إن المحتوى مش محمّل وتديله الطريق.
 */
class CondolenceScreen : Fragment() {

    private lateinit var col: LinearLayout
    private var loading = true
    private var error: String? = null
    private var sections: List<String> = emptyList()
    private var selected = 0
    private var book: Map<String, List<String>> = emptyMap()

    companion object {
        /**
         * حقن للاختبار: مصدر محتوى بديل بدل ملفات الأصول.
         * الإنتاج بيقرا من الأصول دايمًا (`contentLoader == null`).
         */
        @Volatile
        var contentLoader: ((Context) -> CondolenceContent.Data)? = null
    }

    override fun onCreateView(i: LayoutInflater, container: ViewGroup?, s: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "التعزية وعيادة المريض", "من كتاب الأذكار للنووي · ت الأرنؤوط")
        col = c0
        load()
        return sv
    }

    private fun load() {
        loading = true
        error = null
        render()
        val ctx = requireContext().applicationContext
        viewLifecycleOwner.lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { contentLoader?.invoke(ctx) ?: CondolenceContent.load(ctx) }
            }
            loading = false
            result.onSuccess { data ->
                sections = data.sections
                book = data.bodies
                selected = 0
            }.onFailure { e ->
                CrashGuard.log(e)
                error = e.message ?: e.javaClass.simpleName
            }
            render()
        }
    }

    private fun render() {
        if (!isAdded) return
        val c = requireContext()
        col.removeAllViews()

        val failure = error
        if (failure != null) {
            StateView.show(
                c, col, StateView.Kind.ERROR,
                "المحتوى مش محمّل",
                "كتاب «الأذكار» مش في النسخة دي من التطبيق، فمفيش نص يتعرض. " +
                    "تقدر تنزّله من مركز التنزيلات وترجع هنا. التفاصيل: " + failure,
                "افتح مركز التنزيلات" to { T.push(this, DownloadsCenter()) }
            )
            return
        }
        if (loading) {
            StateView.show(c, col, StateView.Kind.LOADING, "بيتم تحميل الأبواب", rows = 5)
            return
        }
        if (sections.isEmpty()) {
            StateView.show(
                c, col, StateView.Kind.EMPTY, "لسه مفيش أبواب",
                "فهرس الكتاب موجود، لكن مفيش فيه باب للتعزية أو لعيادة المريض."
            )
            return
        }

        val intro = B4.card(c, col)
        B4.cardHead(c, intro, "الكتاب", "الأذكار للنووي، تحقيق عبد القادر الأرنؤوط", "▤")
        intro.addView(B4.text(c, "النص من المصدر كما ورد. الأبواب تحت هي اللي بتخص التعزية والمواساة وعيادة المريض، والباقي في المكتبة.", 11.5f, B4.muted(c)).apply { setPadding(0, B4.dp(c, 6), 0, 0) })

        val list = B4.card(c, col)
        B4.cardHead(c, list, "الأبواب", B6.num(c, sections.size) + " بابًا", "▦")
        sections.forEachIndexed { index, title ->
            B4.hr(c, list, 3, 3)
            val on = index == selected
            val row = B4.hrow(c).apply {
                setPadding(B4.dp(c, 8), B4.dp(c, 10), B4.dp(c, 8), B4.dp(c, 10))
                if (on) background = B4.rounded(c, B4.soft(c), 12)
                isClickable = true
                setOnClickListener { selected = index; render() }
            }
            row.addView(B4.text(c, B6.num(c, index + 1) + ". " + title, 13.5f, if (on) B4.ink(c) else B4.muted(c), bold = on),
                LinearLayout.LayoutParams(0, -2, 1f))
            if (on) row.addView(B4.text(c, "مفتوح", 10.5f, B4.accentInk(c), bold = true))
            list.addView(row)
        }

        val title = sections.getOrNull(selected)
        if (title != null) {
            val texts = CondolenceContent.find(book, title)
            if (texts.isEmpty()) {
                StateView.show(
                    c, col, StateView.Kind.EMPTY, "لسه مفيش نص للباب ده",
                    "عنوان الباب موجود في الفهرس، لكن متنه مش في النسخة دي من الكتاب. " +
                        "لو الكتاب محمّل من مركز التنزيلات، جرّب تبني فهرس المكتبة هناك."
                )
            } else {
                val card = B4.card(c, col, goldBorder = true)
                B4.cardHead(c, card, title, B6.num(c, texts.size) + " نص", "◉")
                texts.forEachIndexed { i, text ->
                    B4.hr(c, card, 6, 4)
                    card.addView(B4.text(c, "نص " + B6.num(c, i + 1), 10.5f, B4.muted(c), bold = true))
                    card.addView(B4.text(c, text, 15f, B4.ink(c), amiri = true).apply {
                        setLineSpacing(0f, 1.6f)
                        setPadding(0, B4.dp(c, 4), 0, 0)
                        setTextIsSelectable(true)
                    })
                }
            }
        }
        B4.footer(c, col, "المصدر: الأذكار للنووي، ت الأرنؤوط (شاملة 1956). النص من الكتاب بلا إضافة.")
    }
}

/** قراءة وفهرسة أبواب التعزية من فهرس الكتاب + متونها من الكتاب نفسه. */
object CondolenceContent {

    const val TOC_ASSET = "library/chapters/1956_adhkar.json"
    const val BOOK_ASSET = "library/books/1956_adhkar.001.jsonl"
    const val BOOK_ID = "1956_adhkar"

    /** الكتاب اللي فيه أبواب التعزية والمرض. */
    private const val BOOK_OF_ILLNESS = "أذكار المرض والموت"

    /**
     * كلمات بتحدد الأبواب اللي تخص FAMILY-16 من الكتاب كله.
     * الباب اللي عنوانه فيه واحدة منهم بيتعرض، والباقي بيفضل في المكتبة.
     */
    private val WANTED = listOf("التعزية", "عيادة", "المريض", "مبتلى", "بلغه موت", "ينفع الميت")

    data class Data(val sections: List<String>, val bodies: Map<String, List<String>>)

    private var cache: Data? = null

    fun load(ctx: Context): Data {
        cache?.let { return it }
        val toc = try {
            ctx.assets.open(TOC_ASSET).bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (e: Throwable) {
            throw IllegalStateException("فهرس الكتاب مش في النسخة (assets/$TOC_ASSET)", e)
        }
        val jsonl = try {
            ctx.assets.open(BOOK_ASSET).bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (e: Throwable) {
            throw IllegalStateException("متن الكتاب مش في النسخة (assets/$BOOK_ASSET)", e)
        }
        val data = Data(sections(toc), bodies(jsonl))
        cache = data
        return data
    }

    /** عناوين الأبواب المطلوبة من فهرس الكتاب. دالة بحتة: بتاخد نص الفهرس وترجع عناوين. */
    fun sections(tocJson: String): List<String> {
        val root = try { JSONObject(tocJson) } catch (e: Throwable) { return emptyList() }
        val chapters = root.optJSONArray("chapters") ?: return emptyList()
        val out = LinkedHashSet<String>()
        for (i in 0 until chapters.length()) {
            val ch = chapters.optJSONObject(i) ?: continue
            val bookName = ch.optString("t")
            val kids = ch.optJSONArray("c")
            if (kids != null && bookName.contains(BOOK_OF_ILLNESS)) {
                for (j in 0 until kids.length()) {
                    val title = kids.optJSONObject(j)?.optString("t")?.trim().orEmpty()
                    if (title.isNotEmpty() && wanted(title)) out.add(title)
                }
            } else {
                val title = bookName.trim()
                if (title.isNotEmpty() && wanted(title)) out.add(title)
            }
        }
        return out.toList()
    }

    private fun wanted(title: String): Boolean = WANTED.any { title.contains(it) }

    /** مفتاح مطابقة العناوين: نفس منطق الأذكار (شيل الحركات وتوحيد الحروف). */
    fun key(title: String): String = Adhkar2.titleKey(title)

    /**
     * ١ يناير ٢٠٢٧ — **مطابقة الباب بالفهرس: تامة أولًا، وبعدين احتواء بشروط.**
     * السبب: `chapter` في `1956_adhkar.001.jsonl` حقل **مركّب** («مقدمة المؤلف [فصل] : …»)،
     * وعناوين الفهرس عناوين أبواب داخلية. المطابقة بالتساوي كانت بتلاقي ٧ من ٢٠، والاحتواء
     * بيلاقي ٢٠ من ٢٠ (مقاس على الـ٢٠ عنوان بتوع شاشة التعزية).
     *
     * الشروط (مش تزويق — كل واحد بيمنع متن غلط):
     * ١) المطابقة التامة بتغلب دايماً.
     * ٢) الاحتواء مسموح بس لو مفتاح الباب **٤ كلمات أو أكتر** بعد تجريد التشكيل — وإلا
     *    «باب» لوحدها هتطابق كل حاجة.
     * ٣) **أطول مفتاح مطابق هو اللي بيفوز** مش أول واحد: «باب الصلاة» لازم ما تاخدش متن
     *    «باب الصلاة على الجنازة».
     * ٤) **مرشحين بنفس الطول = صفر مطابقة** ونرجع للسلوك القديم (عنوان بلا متن).
     *    **متن غلط في شاشة دينية أوحش من متن ناقص.**
     */
    fun find(bodies: Map<String, List<String>>, title: String): List<String> {
        val k = key(title)
        if (k.isEmpty()) return emptyList()
        bodies[k]?.let { return it }
        if (k.split(' ').count { it.isNotEmpty() } < MIN_CONTAIN_WORDS) return emptyList()
        var bestLen = -1
        var best: List<String>? = null
        var tie = false
        for ((bk, texts) in bodies) {
            if (bk.isEmpty() || bk.length <= k.length) continue
            if (!bk.contains(k)) continue
            if (bk.length > bestLen) { bestLen = bk.length; best = texts; tie = false }
            else if (bk.length == bestLen) tie = true
        }
        return if (tie) emptyList() else (best ?: emptyList())
    }

    /** أقل عدد كلمات يسمح بالاحتواء. أقل من كده: مطابقة تامة بس. */
    const val MIN_CONTAIN_WORDS = 4

    /** متون الكتاب مجمّعة تحت عنوان الباب. دالة بحتة: بتاخد نص الـjsonl. */
    fun bodies(jsonl: String): Map<String, List<String>> {
        val parsed = try { LibraryJson.parse(BOOK_ID, jsonl, BOOK_ID) } catch (e: Throwable) { return emptyMap() }
        val out = LinkedHashMap<String, MutableList<String>>()
        for (item in parsed.items) {
            val k = key(item.chapter)
            if (k.isEmpty()) continue
            val text = item.text.trim()
            if (text.isEmpty()) continue
            out.getOrPut(k) { ArrayList() }.add(text)
        }
        return out
    }
}
