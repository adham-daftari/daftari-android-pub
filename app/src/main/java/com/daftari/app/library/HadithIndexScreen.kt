package com.daftari.app.library

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.ui.design.Ui
import com.daftari.app.ui.design.Depth
import com.daftari.app.ui.design.DesignTokens

/**
 * فهرس الأبواب والموضوعات (KNOW-37): كتاب ← كتاب بابي ← باب ← أحاديث الباب.
 *
 * الفهرس **متولّد من السجلات** عبر [HadithIndex]، مش قائمة مكتوبة بإيد: أي باب جديد في
 * البيانات بيظهر لوحده، والباب بلا اسم بيتسجّل في «بلا باب» بدل ما يختفي.
 */
class HadithIndexScreen : Fragment() {

    private var book: String? = null
    private var kitab: String? = null
    private var bab: String? = null
    private lateinit var col: LinearLayout

    companion object {
        /** خطّاف للاختبار: مصدر سجلات بديل بلا أصول. */
        @JvmStatic
        var recordsOverride: ((Context, String) -> List<Hadith2.Rec>)? = null

        fun of(book: String): HadithIndexScreen = HadithIndexScreen().apply {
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

    private fun n(v: Int, prefs: Prefs) = U.digits("$v", prefs.arabicDigits)

    private fun draw() {
        val ctx = requireContext()
        val prefs = Prefs(ctx)
        col.removeAllViews()
        col.addView(Ui.titleOnDark(ctx, "فهرس الأبواب والموضوعات"))
        col.addView(Ui.mutedOnDark(ctx, "الفهرس مبني على بيانات الأحاديث المعروضة نفسها: الكتاب ثم الكتاب البابي ثم الباب."))

        val b = book
        if (b == null) {
            val index = HadithIndex.build(Hadith2.BOOKS.flatMap { records(ctx, it) })
            if (index.isEmpty()) { col.addView(Ui.mutedOnDark(ctx, "مفيش أحاديث معروضة لبناء فهرس.")); return }
            for (bk in index) {
                // ١٩ ديسمبر ٢٠٢٦ — الكتاب الناقص يبان من برّه، مش بس جوه.
                val st = Hadith2.status(ctx, bk.id)
                val mark = if (st != null && !st.complete) " · ناقص" else ""
                col.addView(Ui.button(ctx, Hadith2.bookTitle(bk.id) + "  (" + n(bk.total, prefs) + mark + ")") {
                    book = bk.id; kitab = null; bab = null; draw()
                })
            }
            return
        }

        col.addView(Ui.headingOnDark(ctx, Hadith2.bookTitle(b)))
        // ٢٠ ديسمبر ٢٠٢٦ — نفس إصلاح Hadith2Screen: الإشعار بأرقام لاتينية من `flags.json`.
        Hadith2.status(ctx, b)?.let { st ->
            if (!st.complete) col.addView(Ui.mutedOnDark(ctx, U.digits(st.notice, Prefs(ctx).arabicDigits)))
        }
        col.addView(Ui.buttonSecondaryOnDark(ctx, "رجوع إلى الكتب") { book = null; kitab = null; bab = null; draw() })

        val recs = records(ctx, b)
        val index = HadithIndex.build(recs).firstOrNull { it.id == b }
        if (index == null) { col.addView(Ui.mutedOnDark(ctx, "مفيش أحاديث معروضة في هذا الكتاب.")); return }

        val k = kitab
        if (k == null) {
            for (kb in index.kitabs) {
                // ٢١ ديسمبر ٢٠٢٦ — «(٧ · ٢ بابًا)» كان ملتبس: الرقمين جنب بعض بفاصل في سياق RTL
                // بيتقروا مقلوبين (صاحب التطبيق قراها «٢٠ · ٧»). الكلمات بتشيل الالتباس.
                val hCount = com.daftari.app.ArCount.count(kb.total.toLong(), "حديث واحد", "حديثان", "أحاديث", "حديثًا", prefs.arabicDigits)
                val bCount = com.daftari.app.ArCount.count(kb.babs.size.toLong(), "باب واحد", "بابان", "أبواب", "بابًا", prefs.arabicDigits)
                col.addView(Ui.button(ctx, kb.name + "  (" + hCount + " · " + bCount + ")") {
                    kitab = kb.name; bab = null; draw()
                })
            }
            return
        }

        col.addView(Ui.mutedOnDark(ctx, "الكتاب البابي: " + k))
        col.addView(Ui.buttonSecondaryOnDark(ctx, "رجوع إلى الكتب البابية") { kitab = null; bab = null; draw() })
        val kb = index.kitabs.firstOrNull { it.name == k }
        if (kb == null) { col.addView(Ui.mutedOnDark(ctx, "مفيش أبواب في هذا الكتاب البابي.")); return }

        val bb = bab
        if (bb == null) {
            for (x in kb.babs) {
                // الاسم المعروض ممكن يكون «بلا عنوان في المصدر»؛ والقيمة المخزّنة تفضل زي ما هي.
                col.addView(Ui.button(ctx, HadithIndex.babLabel(x.name) + "  (" + n(x.count, prefs) + ")") { bab = x.name; draw() })
            }
            return
        }

        col.addView(Ui.mutedOnDark(ctx, "الباب: " + HadithIndex.babLabel(bb)))
        col.addView(Ui.buttonSecondaryOnDark(ctx, "رجوع إلى الأبواب") { bab = null; draw() })
        val inBab = recs.filter {
            it.kitab.trim() == k.trim() &&
                (it.bab?.trim()?.takeIf { s -> s.isNotEmpty() } ?: HadithIndex.NO_BAB) == bb
        }
        if (inBab.isEmpty()) { col.addView(Ui.mutedOnDark(ctx, "لا توجد أحاديث معروضة في هذا الباب.")); return }
        for (r in inBab.sortedWith(compareBy({ it.number }, { it.variant }))) {
            val card = Ui.card(ctx)
            // ٢٠ ديسمبر ٢٠٢٦ — رقم سنّة.كوم من `HadithMap`، والرقم غير المربوط بيقول إنه مش في المصدر.
            val numLabel = HadithMap.label(ctx, r.book, r.number) { U.digits(it, prefs.arabicDigits) }
                ?: ("رقم " + n(r.number, prefs))
            card.addView(Ui.muted(ctx, numLabel + (if (r.variant > 1) " • رواية " + n(r.variant, prefs) else "")))
            card.addView(Ui.body(ctx, r.text, 15f))
            if (!r.displayNote.isNullOrBlank()) card.addView(Ui.muted(ctx, r.displayNote))
            card.addView(Ui.source(ctx, Hadith2.bookTitle(r.book) + " • " + r.kitab + (if (!r.bab.isNullOrBlank()) " • " + r.bab else "")))
            col.addView(card)
        }
    }
}
