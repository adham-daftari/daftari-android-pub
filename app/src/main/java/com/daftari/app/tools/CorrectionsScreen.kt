package com.daftari.app.tools

import android.content.Context
import android.widget.EditText
import android.widget.LinearLayout
import com.daftari.app.CrashGuard
import com.daftari.app.U
import com.daftari.app.review.Corrections
import com.daftari.app.review.ErrorReports
import com.daftari.app.ui.design.Ui

/**
 * بند ٧٣ من ملحق ١٢: سجل التصحيحات العام.
 *
 * شاشة تعرض ما صُحّح من أخطاء المحتوى: المادة، التاريخ، ما تغيّر، ومن راجعه.
 * لا تعرض أسماء المبلّغين ولا أي معرّف عنهم، وتقول ذلك صراحةً للمستخدم.
 */
class CorrectionsScreen : ToolScreen() {
    override val screenTitle = "سجل التصحيحات"

    private fun load(ctx: Context): Pair<List<Corrections.Entry>, List<String>> {
        val text = try {
            ctx.assets.open("review/corrections.json").bufferedReader().use { it.readText() }
        } catch (e: Throwable) {
            CrashGuard.log(e)
            return emptyList<Corrections.Entry>() to listOf("تعذّر قراءة ملف السجل")
        }
        return Corrections.parse(text)
    }

    override fun render(ctx: Context, col: LinearLayout) {
        val (entries, rejects) = load(ctx)
        col.addView(Ui.muted(ctx, "كل تصحيح نُشر في التطبيق بعد إبلاغ عنه يُسجَّل هنا: المادة، وتاريخ التصحيح، وما تغيّر بالضبط، ومن راجعه. السجل لا يحتوي أسماء المبلّغين ولا أي بيانات عنهم — الإبلاغ يصل مجهول الهوية، والفضل في التصحيح للمراجع الذي اعتمده."))

        val rc = Ui.card(ctx, true)
        rc.addView(Ui.heading(ctx, "أبلغ عن خطأ"))
        rc.addView(Ui.body(ctx, "اكتب المادة أو الشاشة التي فيها الخطأ، ووصف الخطأ. البلاغ يُحفظ على جهازك وحده، ولا يُرسل إلى أي مكان، ولا تُسجَّل معه أي بيانات عنك — لا اسم ولا رقم ولا معرّف جهاز.", 13f))
        // ٢٥ ديسمبر ٢٠٢٦ — **نص الإرشاد كان ذهبي `#C9A227` على كريمي = ٢٫١٧:١.**
        // المقيس في `sharh9`: `TEXT_CONTRAST_LOW CorrectionsScreen «وصف الخطأ» ratio=2.17
        // bg=(248,242,227) ink=(201,162,39)`. لون الـhint كان جاي من الثيم، مش من الكود.
        // القاعدة: على الورق/الكريمي الذهبي الغامق `GOLD_INK` (6.35:1)، والذهبي الفاتح
        // للكحلي بس. النص نفسه `INK` مش لون الثيم.
        val material = EditText(ctx).apply {
            hint = "المادة أو الشاشة"; setSingleLine(true)
            setHintTextColor(com.daftari.app.blk2.B2.GOLD_INK)
            setTextColor(com.daftari.app.blk2.B2.INK)
        }
        val what = EditText(ctx).apply {
            hint = "وصف الخطأ"; minLines = 2
            setHintTextColor(com.daftari.app.blk2.B2.GOLD_INK)
            setTextColor(com.daftari.app.blk2.B2.INK)
        }
        rc.addView(material); rc.addView(what)
        val count = Ui.muted(ctx, "")
        fun refresh() {
            val n = ErrorReports.list(ctx).size
            count.text = "بلاغات محفوظة على جهازك: " + U.digits("$n")
        }
        refresh()
        rc.addView(Ui.button(ctx, "احفظ البلاغ على جهازك") {
            val at = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT).format(java.util.Date())
            val ok = ErrorReports.add(ctx, material.text.toString(), what.text.toString(), at)
            if (ok) { material.setText(""); what.setText(""); refresh() }
            else what.error = "اكتب المادة ووصف الخطأ"
        })
        rc.addView(count)
        rc.addView(Ui.buttonSecondary(ctx, "امسح بلاغاتي") {
            // ما بيمسحش على طول: بيسأل الأول، والإلغاء هو الخيار الافتراضي
            com.daftari.app.ui.design.Dlg.build(ctx)
                .setTitle("متأكد؟")
                .setMessage("ستُمسح البلاغات من جهازك، ولن تتمكن من استرجاعها.")
                .setNegativeButton("إلغاء", null)
                .setPositiveButton("امسح") { _, _ -> ErrorReports.clear(ctx); refresh() }
                .show()
        })
        col.addView(rc)

        if (Corrections.isEmpty(entries)) {
            val c = Ui.card(ctx)
            c.addView(Ui.heading(ctx, "لا تصحيحات مسجّلة بعد"))
            c.addView(Ui.body(ctx, "هذا لا يعني أن المحتوى كامل؛ معناه أنه لم يُسجَّل تصحيح حتى الآن. وأول ما تُصحَّح مادة بعد إبلاغ عنها ستظهر هنا بتاريخها.", 14f))
            col.addView(c)
        } else {
            col.addView(Ui.heading(ctx, "التصحيحات المنشورة"))
            for (e in entries) {
                val c = Ui.card(ctx)
                c.addView(Ui.heading(ctx, e.material))
                c.addView(Ui.body(ctx, "التاريخ: " + U.digits(e.date), 14f))
                c.addView(Ui.body(ctx, "ما تغيّر: " + e.change, 15f))
                c.addView(Ui.body(ctx, "راجعه: " + e.reviewer, 14f))
                if (e.source.isNotBlank()) c.addView(Ui.body(ctx, "المصدر: " + e.source, 13f))
                col.addView(c)
            }
        }

        if (rejects.isNotEmpty()) {
            val c = Ui.card(ctx)
            c.addView(Ui.heading(ctx, "مداخل مرفوضة"))
            for (r in rejects) c.addView(Ui.body(ctx, r, 13f))
            c.addView(Ui.body(ctx, "المدخل المرفوض لا يظهر للمستخدم، ويُبلَّغ عنه للمراجع في تقرير البناء.", 13f))
            col.addView(c)
        }
    }
}
