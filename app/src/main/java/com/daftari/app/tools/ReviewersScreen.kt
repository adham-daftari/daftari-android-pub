package com.daftari.app.tools

import android.content.Context
import android.view.View
import android.widget.LinearLayout
import com.daftari.app.CrashGuard
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.review.ReviewGate
import com.daftari.app.ui.design.Ui

/**
 * سجل المراجعين وبطاقاتهم (بند 71 من ملحق 12).
 * يقرأ assets/review/reviewers.json و materials.json، ويعرض بطاقة كل مراجع،
 * وأسفل كل مادة اسم من راجعها وتاريخه (أو «لم تُراجَع بعد»).
 * الاسم المخفي بطلب المراجع لا يظهر هنا ويبقى في السجل الداخلي.
 */
class ReviewersScreen : ToolScreen() {
    override val screenTitle = "سجل المراجعين"

    override fun render(ctx: Context, col: LinearLayout) {
        col.addView(
            Ui.muted(
                ctx,
                "كل مادة معتمدة في التطبيق تظهر أسفلها باسم من راجعها وتاريخها. مادة الحكم الشرعي لا تُعتمد إلا بمراجعَين مستقلَّين، ومادة اللغة والتشكيل تحتاج مراجعًا لغويًا إضافيًا. هذا السجل يُقرأ من ملف داخل التطبيق، ولا يُخترع فيه اسم ولا تخصص."
            )
        )

        val ar = Prefs(ctx).arabicDigits
        fun n(v: Int) = U.digits(v.toString(), ar)
        // فشل قراءة السجل ≠ سجل فاضي. الفاضي حالة مقصودة، والمش مقروء عطل.
        val reviewers = try {
            ReviewGate.parseReviewers(ctx.assets.open("review/reviewers.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
        } catch (e: Throwable) { CrashGuard.log(e); null }
        val materials = try {
            ReviewGate.parseMaterials(ctx.assets.open("review/materials.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
        } catch (e: Throwable) { CrashGuard.log(e); null }
        if (reviewers == null || materials == null) {
            val c = Ui.card(ctx)
            c.addView(Ui.heading(ctx, "تعذّر قراءة سجل المراجعين"))
            c.addView(Ui.body(ctx, "ملفات السجل سجلات المراجعين والمواد مش مقروءة في النسخة دي. مش بنقول «السجل فاضي» — الفاضي حاجة، والمش مقروء حاجة تانية. جرّب تاني، ولو تكرّر فالحزمة ناقصة ملف.", 14f))
            c.addView(Ui.button(ctx, "حاول تاني") { col.removeAllViews(); render(ctx, col) })
            col.addView(c)
            return
        }

        val head = Ui.card(ctx, true)
        head.addView(Ui.heading(ctx, "المراجعون (" + n(reviewers.size) + ")"))
        if (reviewers.isEmpty()) {
            head.addView(Ui.body(ctx, "لم يصل اسم أي مراجع بعد، فالسجل فاضي عن قصد ولا نخترع اسمًا. لما توصل بطاقات المراجعين (الاسم، التخصص، الجهة، تاريخ الانضمام) تظهر هنا تلقائيًا، وكذلك أسفل كل مادة راجعوها.", 14f))
        }
        col.addView(head)

        for (r in reviewers) {
            val c = Ui.card(ctx)
            c.addView(Ui.heading(ctx, r.displayName()))
            c.addView(Ui.body(ctx, "التخصص: " + r.specialty, 13f))
            c.addView(Ui.body(ctx, "الجهة: " + r.entity, 13f))
            c.addView(Ui.body(ctx, "في السجل منذ: " + r.joined, 13f))
            col.addView(c)
        }

        val mc = Ui.card(ctx)
        mc.addView(Ui.heading(ctx, "المواد المعتمدة (" + n(materials.size) + ")"))
        if (materials.isEmpty()) {
            mc.addView(Ui.body(ctx, "لا توجد مادة معتمدة بعد. كل مادة تُضاف هنا تحتاج مصدرها وتاريخ مراجعتها واسم من راجعها.", 14f))
        } else {
            for (m in materials) {
                mc.addView(Ui.divider(ctx))
                mc.addView(Ui.body(ctx, m.title, 14f))
                mc.addView(Ui.body(ctx, ReviewGate.attribution(m, reviewers), 12f))
                mc.addView(Ui.body(ctx, "المصدر: " + m.source, 12f))
            }
        }
        col.addView(mc)

        val rule = Ui.card(ctx)
        rule.addView(Ui.heading(ctx, "القاعدة المطبَّقة"))
        rule.addView(Ui.body(ctx, "• مادة فيها حكم شرعي (ميراث، زكاة، طهارة، قصر، كفارة، عقود): مراجعان مستقلان على الأقل.", 13f))
        rule.addView(Ui.body(ctx, "• مادة اللغة والتشكيل: مراجع لغوي إضافي.", 13f))
        rule.addView(Ui.body(ctx, "• المادة المعتمدة بلا تاريخ مراجعة أو بلا مراجع تُرفض آليًا، والبناء يفشل لو دخلت الحزمة بهذه الحالة.", 13f))
        rule.addView(Ui.body(ctx, "• إخفاء اسم المراجع يخفي الاسم من هنا فقط، ويبقى في السجل الداخلي.", 13f))
        col.addView(rule)
        rule.visibility = View.VISIBLE
    }
}
