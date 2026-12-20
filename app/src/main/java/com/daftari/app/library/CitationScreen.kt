package com.daftari.app.library

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.ui.design.Ui
import com.daftari.app.ui.design.Depth
import com.daftari.app.ui.design.DesignTokens

/**
 * مولّد الإحالة (ITM-0450): بتختار الكتاب ثم الكتاب البابي ثم الحديث، والشاشة بتطلع
 * الإحالة بثلاث صيغ من **حقول موجودة في البيانات**، وبتنسخها.
 *
 * الطبعة مش في بيانات التطبيق، فالسطر بيقول «غير مسجّلة» — مفيش اختراع.
 */
class CitationScreen : Fragment() {

    private var book: String? = null
    private var kitab: String? = null
    private var rec: Hadith2.Rec? = null
    private lateinit var col: LinearLayout

    companion object {
        @JvmStatic
        var recordsOverride: ((Context, String) -> List<Hadith2.Rec>)? = null

        fun of(book: String): CitationScreen = CitationScreen().apply {
            arguments = Bundle().apply { putString("book", book) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        book = arguments?.getString("book")
    }

    private fun records(ctx: Context, b: String): List<Hadith2.Rec> =
        try { recordsOverride?.invoke(ctx, b) ?: Hadith2.records(ctx, b) }
        catch (e: Throwable) { CrashGuard.log(e); emptyList() }

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        col = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(24))
        }
        draw()
        return ScrollView(requireContext()).apply {
            // مساحة سفلية: من غير clipToPadding=false الحشو بيتقص مع الـclip وآخر سطر بيغرق تحت شريط التابات.
            clipToPadding = false
            setPadding(paddingLeft, paddingTop, paddingRight, (26 * resources.displayMetrics.density + 0.5f).toInt())
            // صفحة الشاشة = لون النافذة نفسه (`themes.xml: windowBackground=@color/c_bg`)،
            // مكتوب هنا صريحًا عشان طبقة ضوء الصفحة تحتاج خلفية تقعد عليها. نفس البكسل.
            setBackgroundColor(DesignTokens.BG)
            // ضوء الصفحة والفينييت (١٨ ديسمبر ٢٠٢٦): طبقة على الجذر تحت كل العناصر.
            Depth.pageLight(this)
            addView(col)
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun copy(text: String) {
        try {
            val cm = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("إحالة", text))
            Toast.makeText(requireContext(), "اتنسخت", Toast.LENGTH_SHORT).show()
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    private fun draw() {
        val ctx = requireContext()
        val prefs = Prefs(ctx)
        col.removeAllViews()
        col.addView(Ui.title(ctx, "مولّد الإحالة"))
        col.addView(Ui.muted(ctx, "الإحالة بتتولّد من بيانات الحديث نفسها: المجموعة والكتاب والباب والرقم. أي حقل مش موجود في البيانات مش بيتكتب."))

        val b = book
        if (b == null) {
            for (id in Hadith2.BOOKS) {
                col.addView(Ui.button(ctx, Hadith2.bookTitle(id)) { book = id; kitab = null; rec = null; draw() })
            }
            return
        }

        col.addView(Ui.heading(ctx, Hadith2.bookTitle(b)))
        col.addView(Ui.buttonSecondary(ctx, "رجوع إلى الكتب") { book = null; kitab = null; rec = null; draw() })

        val all = records(ctx, b)
        val k = kitab
        if (k == null) {
            for ((name, n) in all.groupBy { it.kitab }.mapValues { it.value.size }.toSortedMap()) {
                col.addView(Ui.button(ctx, "$name  (${U.digits("$n", prefs.arabicDigits)})") { kitab = name; rec = null; draw() })
            }
            return
        }

        val r = rec
        if (r == null) {
            col.addView(Ui.muted(ctx, "الكتاب: $k"))
            col.addView(Ui.buttonSecondary(ctx, "رجوع إلى الكتب البابية") { kitab = null; draw() })
            val inKitab = all.filter { it.kitab == k }.sortedBy { it.number }
            if (inKitab.isEmpty()) { col.addView(Ui.muted(ctx, "مفيش أحاديث معروضة في الكتاب ده.")); return }
            for (x in inKitab) {
                val numLabel = HadithMap.label(ctx, x.book, x.number) { U.digits(it, prefs.arabicDigits) }
                    ?: ("حديث " + U.digits("${x.number}", prefs.arabicDigits))
                val head = numLabel + " · " + com.daftari.app.U.clipAtWord(x.text, 48)
                col.addView(Ui.button(ctx, head) { rec = x; draw() })
            }
            return
        }

        col.addView(Ui.buttonSecondary(ctx, "رجوع إلى أحاديث الكتاب") { rec = null; draw() })
        // عناوين الكتب في `library2` مش موثوقة: كتاب الطلاق فيه ٩٨ حديث بأرقام من ١ لـ٥٠٣٥،
        // وكتاب الإكراه ١٣ حديث من ٧ لـ٦٥٥٢. فالإحالة ما بتحملش اسم باب لحد ما تبقى عندنا
        // خريطة أبواب صح — إحالة بلا باب أأمن من إحالة بباب غلط بتتنسخ في ورقة.
        // ٢٠ ديسمبر ٢٠٢٦ — الإحالة بقت من `HadithMap`: رقم سنّة.كوم + الكتاب البابي + الباب.
        // قبل كده كانت بتطبع رقم الملف الخام، ورقم الملف متسلسل — يعني «صحيح مسلم ٢٠٠٠»
        // في الإحالة = ٨٦٣ في المصدر. والرقم اللي مش في الجدول ما بيتطبعش.
        val map = HadithMap.entry(ctx, r.book, r.number)
        val mapped = map != null && map.mapped && map.number != null
        if (!mapped && HadithMap.available(ctx, r.book)) {
            val card = Ui.card(ctx)
            card.addView(Ui.muted(ctx, "الإحالة متوقفة"))
            card.addView(Ui.body(ctx, "الرقم ده مش موجود في المصدر — ما بنولّدش إحالة برقم مش متحقَّق.", 15f))
            col.addView(card)
            cardSource(ctx, r)
            return
        }
        fun strip(v: String?, prefix: String): String? =
            v?.trim()?.removePrefix(prefix)?.trim()?.takeIf { it.isNotEmpty() }
        val ref = CitationFormat.Ref(
            collection = Hadith2.bookTitle(r.book),
            number = if (mapped) U.digits(map!!.number!!, prefs.arabicDigits) else "",
            kitab = strip(map?.kitab, "كتاب "),
            bab = strip(map?.bab, "باب "),
            continuousNo = null,
            edition = null
        )
        // نمط بيطلّع **نفس نص** نمط قبله مفيش حاجة زيادة فيه.
        // بعد ما `kitab`/`bab`/`edition` بقوا `null`، «كاملة» و«مختصرة» بيطلّعوا نص واحد،
        // وعرضه تحت اسم «كاملة» بيخلّي المستخدم ينسخ حاجة اسمها كاملة وهي مش كاملة.
        // `seen` بتشيل المكرر تلقائيًا: لو الحقول رجعت يوم، «كاملة» بترجع لوحدها.
        val seen = HashSet<String>()
        for (style in CitationFormat.Style.values()) {
            val text = CitationFormat.format(ref, style)
            if (text.isBlank()) continue
            if (!seen.add(text)) continue
            val card = Ui.card(ctx)
            card.addView(Ui.muted(ctx, style.ar))
            card.addView(Ui.body(ctx, text, 15f))
            card.addView(Ui.buttonSecondary(ctx, "انسخ") { copy(text) })
            col.addView(card)
        }
        CitationFormat.missingEditionNote(ref)?.let { col.addView(Ui.muted(ctx, it)) }
        if (ref.bab.isNullOrBlank())
            col.addView(Ui.muted(ctx, "الإحالة بلا اسم باب: مفيش باب في الجدول للرقم ده، واسم باب غلط أوحش من مفيش."))
        cardSource(ctx, r)
    }

    private fun cardSource(ctx: Context, r: Hadith2.Rec) {
        val card = Ui.card(ctx)
        card.addView(Ui.muted(ctx, "المصدر"))
        card.addView(Ui.body(ctx, Hadith2.bookTitle(r.book) + " · " + r.kitab + (if (!r.bab.isNullOrBlank()) " · " + r.bab else ""), 14f))
        if (!r.displayNote.isNullOrBlank()) card.addView(Ui.muted(ctx, r.displayNote))
        col.addView(card)
    }
}
