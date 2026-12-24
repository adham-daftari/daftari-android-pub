package com.daftari.app.build.sys

import android.content.Context
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.U
import com.daftari.app.build.blk4.B4
import com.daftari.app.build.pray.Content
import com.daftari.app.build.pray.ContentEntry

/**
 * عدة مسار SYS-A2 — ملف جديد، مستقل عن `SysKit.kt` (بتاع مسار تاني، مش بتعدّل فيه).
 *
 * فيها اللي بيتكرر في شاشات الباب: شرائح اختيار · مربع بحث · عدّاد حارس الاعتماد ·
 * كارت مدخل معتمد · مفتاح تشغيل/إيقاف بضغطة على الصف · شريط نسبة.
 *
 * **قاعدة المفاتيح:** المفاتيح بتتقرا من تعريفها. الأرقام بتخرج من `U.digits` دايمًا،
 * والمدخلات من `Content` نفسها مش من ذاكرة الشاشة.
 */
object S2 {

    fun n(v: Int): String = U.digits(v.toString())

    fun n(v: Long): String = U.digits(v.toString())

    /** شرائح اختيار أفقية — الاختيار بيروح لـ[onPick]. */
    fun chips(c: Context, items: List<String>, selected: Int, onPick: (Int) -> Unit): View {
        val row = B4.hrow(c)
        items.forEachIndexed { i, s ->
            val t = B4.chip(c, s, i == selected)
            t.isClickable = true
            t.setOnClickListener { onPick(i) }
            row.addView(t, LinearLayout.LayoutParams(-2, -2).apply { marginStart = B4.dp(c, 4) })
        }
        return row
    }

    /** مربع بحث RTL. كل تغيير حرف بيروح لـ[onQuery]. */
    fun search(c: Context, hint: String, value: String, onQuery: (String) -> Unit): EditText {
        val e = EditText(c)
        e.hint = hint
        e.setText(value)
        e.textSize = 14f
        e.layoutDirection = View.LAYOUT_DIRECTION_RTL
        e.background = B4.rounded(c, B4.soft(c), 12)
        e.setPadding(B4.dp(c, 10), B4.dp(c, 8), B4.dp(c, 10), B4.dp(c, 8))
        e.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c2: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c2: Int) {}
            override fun afterTextChanged(s: Editable?) { onQuery(s?.toString() ?: "") }
        })
        return e
    }

    /** عدّاد حارس الاعتماد: «معتمد وظاهر — كذا من كذا». الأرقام من الملف المحمّل. */
    /**
     * ٢٤ ديسمبر ٢٠٢٦ — **العدّاد بيعدّ اللي المستخدم شايفه، مش اللي في الملف.**
     *
     * `guardRow` كانت بتعدّ `audit.visible` = المداخل اللي عدّت الشروط **في الملف قبل الرسم**،
     * والشاشة بترسم من `partial` (فلتر تاني). النتيجة: «٣ من ٣» بتطمّن على الملف مش على
     * الشاشة — ومدخل بلا مصدر بيترسم ومش بيتحسب، فممكن «٣ من ٣» وتحتها ٤ كروت.
     *
     * [drawn] بيتقاس بـ`col.childCount` قبل اللوب وبعده، و[total] من الملف.
     */
    fun drawnRow(c: Context, card: LinearLayout, label: String, drawn: Int, total: Int) {
        S.kv(c, card, label, n(drawn) + " من " + n(total), bold = true,
            color = if (drawn > 0) B4.ok(c) else B4.bad(c))
        if (total > drawn) S.kv(c, card, "في الملف ومش على الشاشة", n(total - drawn))
        S.note(c, card, "العدّاد بيعدّ الكروت اللي اترسمت على الشاشة دي، والمقارنة بإجمالي الملف.")
    }

    fun guardRow(c: Context, card: LinearLayout, label: String, a: Content.Audit) {
        S.kv(c, card, label, n(a.visible) + " من " + n(a.total), bold = true,
            color = if (a.visible > 0) B4.ok(c) else B4.bad(c))
        if (a.total > a.visible) S.kv(c, card, "محجوب (بلا مصدر أو غير معتمد)", n(a.total - a.visible))
        S.note(c, card, "الأرقام من الملف المحمّل على الجهاز، مش من قائمة مكتوبة.")
    }

    /**
     * **كل** مدخل عنده متن — المعتمد واللي لسه. القرار (مالك الدمج): المدخل اللي بلا شهادة
     * **يظهر معلَّم «غير موثّق»**، مش يختفي. الإخفاء كان بيخلّي الغياب صامت.
     */
    fun partial(c: Context, asset: String): List<ContentEntry> =
        Content.load(c, asset).filter { it.body.isNotBlank() }

    /** المدخل موثّق؟ لازم اعتماد + مصدر. */
    fun trusted(e: ContentEntry): Boolean = e.verified && e.source.isNotBlank()

    /** كارت مدخل مع المصدر — وعلامة «غير موثّق» لو لسه. */
    fun entryBadged(c: Context, col: LinearLayout, e: ContentEntry, onTap: (() -> Unit)? = null) {
        val card = B4.card(c, col)
        val head = B4.hrow(c)
        if (e.title.isNotBlank()) head.addView(B4.text(c, e.title, 14.5f, B4.ink(c), bold = true),
            LinearLayout.LayoutParams(0, -2, 1f))
        if (!trusted(e)) {
            head.addView(B4.pill(c, "غير موثّق", false, small = true), LinearLayout.LayoutParams(-2, -2))
        }
        card.addView(head)
        if (e.body.isNotBlank()) card.addView(B4.text(c, e.body, 13f, B4.ink(c)).apply {
            setPadding(0, B4.dp(c, 5), 0, 0)
        })
        card.addView(B4.text(c, if (e.source.isBlank()) "بلا مصدر" else "المصدر: " + e.source,
            10.5f, if (e.source.isBlank()) B4.bad(c) else B4.muted(c)).apply { setPadding(0, B4.dp(c, 5), 0, 0) })
        if (onTap != null) {
            card.isClickable = true
            card.setOnClickListener { onTap() }
        }
    }

    /** كارت مدخل معتمد — المصدر بيتعرض مع النص دايمًا. */
    fun entry(c: Context, col: LinearLayout, e: ContentEntry, onTap: (() -> Unit)? = null) {
        val card = B4.card(c, col)
        if (e.title.isNotBlank()) card.addView(B4.text(c, e.title, 14.5f, B4.ink(c), bold = true))
        if (e.body.isNotBlank()) card.addView(B4.text(c, e.body, 13f, B4.ink(c)).apply {
            setPadding(0, B4.dp(c, 5), 0, 0)
        })
        card.addView(B4.text(c, "المصدر: " + e.source + (if (e.grade.isBlank()) "" else " · " + e.grade), 10.5f, B4.muted(c)).apply {
            setPadding(0, B4.dp(c, 5), 0, 0)
        })
        if (onTap != null) {
            card.isClickable = true
            card.setOnClickListener { onTap() }
        }
    }

    /** صف بمفتاح تشغيل/إيقاف — الضغط على الصف كله بيقلب الحالة. */
    fun toggleRow(c: Context, card: LinearLayout, title: String, sub: String, on: Boolean, onChange: (Boolean) -> Unit) {
        val row = B4.hrow(c)
        val box = LinearLayout(c)
        box.orientation = LinearLayout.VERTICAL
        box.layoutDirection = View.LAYOUT_DIRECTION_RTL
        box.addView(B4.text(c, title, 13.5f, B4.ink(c), bold = true))
        if (sub.isNotBlank()) box.addView(B4.text(c, sub, 10.5f, B4.muted(c)))
        row.addView(box, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(B4.toggle(c, on), LinearLayout.LayoutParams(-2, -2))
        row.isClickable = true
        row.setOnClickListener { onChange(!on) }
        card.addView(row)
        B4.hr(c, card, 4, 4)
    }

    /** شريط نسبة — عرض بياني بلا أرقام مخترعة. */
    fun barRow(c: Context, col: LinearLayout, label: String, value: String, ratio: Float) {
        val card = B4.card(c, col)
        val head = B4.hrow(c)
        head.addView(B4.text(c, label, 12.5f, B4.ink(c)), LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(B4.text(c, value, 12.5f, B4.ink(c), bold = true))
        card.addView(head)
        card.addView(B4.bar(c, ratio), LinearLayout.LayoutParams(-1, B4.dp(c, 6)).apply { topMargin = B4.dp(c, 6) })
    }

    /**
     * **مصدر واحد للحروف** — أسماء الحروف وتصنيفها شمسية/قمرية. الشاشات بتقرا من هنا
     * مش من نسخة في كل ملف (درس المفاتيح: المفتاح من تعريفه، مش من الذاكرة).
     */
    val LETTERS: List<Triple<String, String, Boolean>> = listOf(
        Triple("ا", "ألف", false), Triple("ب", "باء", false), Triple("ت", "تاء", true),
        Triple("ث", "ثاء", true), Triple("ج", "جيم", false), Triple("ح", "حاء", false),
        Triple("خ", "خاء", false), Triple("د", "دال", true), Triple("ذ", "ذال", true),
        Triple("ر", "راء", true), Triple("ز", "زاي", true), Triple("س", "سين", true),
        Triple("ش", "شين", true), Triple("ص", "صاد", true), Triple("ض", "ضاد", true),
        Triple("ط", "طاء", true), Triple("ظ", "ظاء", true), Triple("ع", "عين", false),
        Triple("غ", "غين", false), Triple("ف", "فاء", false), Triple("ق", "قاف", false),
        Triple("ك", "كاف", false), Triple("ل", "لام", true), Triple("م", "ميم", false),
        Triple("ن", "نون", true), Triple("ه", "هاء", false), Triple("و", "واو", false),
        Triple("ي", "ياء", false)
    )

    /** تنقّل بين شاشات الباب من غير لمس `MainActivity` (الـshow بتاعها خاص). */
    fun go(f: Fragment) {
        try {
            val a = f.requireActivity()
            a.supportFragmentManager.beginTransaction()
                .replace(com.daftari.app.R.id.container, f)
                .addToBackStack(null)
                .commitAllowingStateLoss()
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
    }

    /** حالة فاضية موحّدة: بتقول إيه الناقص وإيه اسم الملف اللي بيتحمّل. */
    fun empty(c: Context, col: LinearLayout, what: String, asset: String) {
        val card = B4.card(c, col)
        card.addView(B4.text(c, "المحتوى محتاج مصدر", 14f, B4.bad(c), bold = true))
        card.addView(B4.text(c, what + " مش منشور، لأن مفيش نص مدقَّق بمصدره.", 11.5f, B4.ink(c)).apply {
            setPadding(0, B4.dp(c, 4), 0, 0)
        })
        // ٢٠٢٦/١٢/٢٠ — اسم الملف الداخلي كان بيتطبع للمستخدم («المكان الجاهز: ملف letters»)
        // في ١١ نداء / ٨ شاشات. المستخدم مالوش دعوة باسم ملف جوه التطبيق: الاسم في اللوج بس.
        android.util.Log.e("CONTENT_EMPTY", "asset=" + asset + " what=" + what)
        card.addView(B4.text(c, "المكان جاهز، وناقصه المحتوى المعتمد بمصدره — وينزل من غير تحديث التطبيق.", 10.5f, B4.muted(c)).apply {
            setPadding(0, B4.dp(c, 6), 0, 0)
        })
        card.addView(B4.text(c, "المحتوى لسه مش موثّق", 11f, B4.bad(c), bold = true).apply { setPadding(0, B4.dp(c, 4), 0, 0) })
    }
}
