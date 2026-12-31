package com.daftari.app.library

import android.graphics.Color
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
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
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.ui.design.Ui
import com.daftari.app.ui.design.Depth
import com.daftari.app.ui.design.DesignTokens

/** الحديث: اختر الكتاب ثم الباب ثم الحديث. التنبيه يظهر سطرًا مستقلًا بعد النص. */
class Hadith2Screen : Fragment() {

    private var bookId = "bukhari"
    private var kitab: String? = null
    private lateinit var col: LinearLayout

    companion object {
        fun of(book: String): Hadith2Screen = Hadith2Screen().apply {
            arguments = Bundle().apply { putString("book", book) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // مفيش رجوع صامت للبخاري: معرّف ناقص كان بيخلي المستخدم يقرا البخاري وهو مش طالبه.
        // `bookTitle("")` بترجّع «كتاب غير معروف» (batch106)، فالشاشة بتقول الحقيقة.
        bookId = arguments?.getString("book").orEmpty()
    }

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

    /**
     * ١٥ ديسمبر ٢٠٢٦: السطر كان بيقول «والترقيم داخل الكتاب» — وأرقام الملف متصلة على
     * الصحيح كله. النص بقى محسوب من السجلات نفسها: المدى، وعدد الأحاديث اللي بأكتر من
     * نصّ لنفس الرقم، والأرقام الغايبة. مفيش رقم مكتوب بالإيد.
     */
    private fun numbering(all: List<Hadith2.Rec>, prefs: Prefs): String = try {
        val nums = all.map { it.number }.filter { it > 0 }
        if (nums.isEmpty()) "والترتيب الداخلي للملف متصل"
        else {
            val lo = nums.min(); val hi = nums.max()
            val uniq = nums.toSet().size
            val shared = nums.size - uniq
            val missing = (hi - lo + 1) - uniq
            // ٢٠ ديسمبر ٢٠٢٦ — الجملة كانت بتقول «الترقيم متصل داخل الصحيح» وتوهم إنه ترقيم
            // الكتاب المطبوع. ده **ترتيب الملف** مش ترقيم الكتاب؛ ترقيم سنّة.كوم بيظهر في
            // كارت الحديث نفسه من `HadithMap`.
            "والترتيب الداخلي للملف متصل من " + U.digits("$lo") + " إلى " + U.digits("$hi") +
                (if (shared > 0) "، و" + com.daftari.app.ArCount.count(shared.toLong(), "حديث واحد", "حديثان", "أحاديث", "حديثًا", false) + " بأكثر من نصّ لنفس الرقم" else "") +
                (if (missing > 0) "، و" + com.daftari.app.ArCount.count(missing.toLong(), "رقم واحد", "رقمان", "أرقام", "رقمًا", false) + " غير موجود" else "")
        }
    } catch (e: Throwable) { "والترتيب الداخلي للملف متصل" }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun draw() {
        val ctx = requireContext()
        val prefs = Prefs(ctx)
        col.removeAllViews()
        // ٣١ ديسمبر ٢٠٢٦ — **بدل «كتاب غير معروف»: اختيار الكتاب.** المراجعة شافت الشاشة
        // بتقول «تعذّر قراءة ملف أحاديث الكتاب ده» ومعرّف الكتاب فاضي (الشاشة بتفتح بلا
        // `book` من المسار). البيانات مش ناقصة (٣٩٦ ملف حديث جوه الـAPK) — اللي ناقص هو
        // المعرّف. فالشاشة بتعرض الكتب المتاحة وتخلي المستخدم يختار، بدل رسالة ميتة.
        if (Hadith2.bookTitle(bookId) == "كتاب غير معروف") {
            col.addView(Ui.titleOnDark(ctx, "اختر كتاب الحديث"))
            col.addView(Ui.mutedOnDark(ctx, "الكتب المتاحة في النسخة:"))
            for ((id, name) in Hadith2.books()) {
                col.addView(Ui.button(ctx, name) { bookId = id; kitab = null; draw() })
            }
            return
        }
        col.addView(Ui.titleOnDark(ctx, Hadith2.bookTitle(bookId)))
        val k = kitab
        if (k == null) {
            val all = Hadith2.records(ctx, bookId)
            // ٢٠ ديسمبر ٢٠٢٦: ملف الكتاب الناقص بيقول إنه ناقص — مش «٠ حديث معروض».
            if (Hadith2.missing(bookId)) {
                // ٢٦ ديسمبر ٢٠٢٦ — نص معتمد: يقول الحقيقة عن النسخة، ومش يوعد بإصلاح مش موجود.
                col.addView(Ui.mutedOnDark(ctx, "الحديث مش في النسخة الأساسية — المحتوى الكامل بينزل في تحديث بعد كده."))
                return
            }
            col.addView(Ui.mutedOnDark(ctx, "الأحاديث المعروضة " + com.daftari.app.ArCount.count(all.size.toLong(), "حديث واحد", "حديثان", "أحاديث", "حديثًا", false) + "، " + numbering(all, prefs)))
            // ١٩ ديسمبر ٢٠٢٦ — الكتاب الناقص بيقول إنه ناقص. النص من `book_status.notice`.
            Hadith2.status(ctx, bookId)?.let { st ->
                // ٢٠ ديسمبر ٢٠٢٦ — الإشعار جاي من `flags.json` بأرقام لاتينية («9 من 7589»)
                // وبيتعرض خام في واجهة عربية. الأرقام تمر على U.digits زي أي رقم مرئي.
                if (!st.complete) col.addView(Ui.mutedOnDark(ctx, U.digits(st.notice)))
            }
            for ((name, n) in Hadith2.kitabs(ctx, bookId)) {
                col.addView(Ui.button(ctx, name + "  (" + U.digits("$n") + ")") {
                    kitab = name; draw()
                })
            }
        } else {
            col.addView(Ui.mutedOnDark(ctx, "الكتاب: " + k))
            // «رجوع» ثانوي دائمًا — الأساسي للفعل اللي الشاشة موجودة عشانه.
            col.addView(Ui.buttonSecondaryOnDark(ctx, "رجوع إلى الأبواب") { kitab = null; draw() })
            // نفس مقارنة HadithIndexScreen:113 (بـ`trim`) — كانت هنا بلا `trim`،
            // فنفس الصف بيتطابق في شاشة وبيفشل في التانية.
            val recs = Hadith2.records(ctx, bookId).filter { it.kitab.trim() == k.trim() }
            // العنوان فوق بيقول «الكتاب: k» — فالمستخدم في مستوى الكتاب مش الباب.
            if (Hadith2.missing(bookId)) {
                col.addView(Ui.mutedOnDark(ctx, "الحديث مش في النسخة الأساسية — المحتوى الكامل بينزل في تحديث بعد كده."))
            } else if (recs.isEmpty()) col.addView(Ui.mutedOnDark(ctx, "الكتاب مقروء ومفيش فيه أحاديث في الباب ده."))
            for (r in recs) col.addView(recordCard(r, prefs))
        }
    }

    private fun recordCard(r: Hadith2.Rec, prefs: Prefs): View {
        val ctx = requireContext()
        val card = Ui.card(ctx)
        // ٢٠ ديسمبر ٢٠٢٦ — الرقم المعروض هو رقم **سنّة.كوم** من `HadithMap`، مش رقم الملف.
        // رقم الملف متسلسل (مسلم لحد ٧٥٦٣ وسنّة.كوم لحد ٣٠٣٣)، فطبعه كان بيسند الحديث لنبي ﷺ
        // برقم غلط. والرقم اللي مش في الجدول ما يتطبعش خالص.
        val map = HadithMap.entry(ctx, r.book, r.number)
        val mapped = map != null && map.mapped && map.number != null
        val headText = when {
            mapped -> Hadith2.bookTitle(r.book) + " · حديث " + U.digits(map!!.number!!)
            HadithMap.available(ctx, r.book) -> "الرقم ده مش موجود في المصدر — ما بنطبعش رقم من عندنا"
            else -> "رقم " + U.digits("${r.number}")
        } + (if (r.variant > 1) " • رواية " + U.digits("${r.variant}") else "")
        val head = TextView(ctx).apply {
            text = headText
            textSize = 12f
            setTextColor(resources.getColor(R.color.muted, null))
        }
        card.addView(head)
        // سطر المصدر والموضع: الكتاب + الكتاب البابي + الباب، كله من بيانات السجل.
        val place = listOfNotNull(
            r.book.takeIf { it.isNotBlank() }?.let { Hadith2.bookTitle(it) },
            r.kitab.takeIf { it.isNotBlank() },
            r.bab
        ).joinToString(" · ")
        if (place.isNotBlank()) card.addView(Ui.muted(ctx, place))
        val body = TextView(ctx).apply {
            text = r.text
            textSize = 18f
            try { typeface = resources.getFont(R.font.amiri) } catch (x: Throwable) {}
            setLineSpacing(0f, 1.5f)
            gravity = Gravity.RIGHT
            setTextColor(resources.getColor(R.color.ink, null))
        }
        card.addView(body)
        if (!r.displayNote.isNullOrBlank()) {
            // التنبيه في سطر مستقل بعد النص، لا يُدمج في المتن
            val note = TextView(ctx).apply {
                text = r.displayNote
                textSize = 12f
                setTextColor(resources.getColor(R.color.muted, null))
                setPadding(0, dp(6), 0, 0)
            }
            card.addView(note)
        }
        return card
    }
}
