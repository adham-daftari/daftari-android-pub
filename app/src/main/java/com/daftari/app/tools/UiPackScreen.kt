package com.daftari.app.tools

import com.daftari.app.ui.design.ThemeStore

import android.content.Context
import android.widget.LinearLayout
import com.daftari.app.U
import com.daftari.app.ui.design.Ui
import com.daftari.app.ui.design.UiPacks

/**
 * شاشة حزم الواجهة (قسم «الشكل الجديد» في v8 و«نور» في v12 و«ضياء» في v14).
 *
 * بتعرض كل حزمة وحالتها بصراحة. زر التفعيل بيظهر للحزمة المتاحة بس؛
 * الحزمة اللي لسه ما اتبنتش بتظهر بحالتها ونص يشرح إيه اللي اتعمل فيها وإيه اللي لسه،
 * بدون زر ما بيعملش حاجة.
 */
class UiPackScreen : ToolScreen() {
    override val screenTitle = "حزم الواجهة"

    override fun render(ctx: Context, col: LinearLayout) {
        val current = UiPacks.current(ctx)
        col.addView(Ui.muted(ctx, "يعمل التطبيق بحزمة واجهة واحدة في المرة. لا تمسّ الحزمة بياناتك ولا جدولة الأذان، وإن فشلت في الإقلاع رجع تلقائيًا للحزمة الحالية. الحزم التي لم تُبنَ بعد تظهر بحالتها دون زر تفعيل."))

        val now = UiPacks.info(current)
        if (now != null) {
            val c = Ui.card(ctx, true)
            c.addView(Ui.heading(ctx, "الحزمة الشغالة الآن"))
            c.addView(Ui.body(ctx, now.name + " — " + UiPacks.statusAr(now.status), 16f))
            col.addView(c)
        }

        col.addView(Ui.heading(ctx, "الحزم"))
        for (p in UiPacks.ALL) {
            val c = Ui.card(ctx)
            c.addView(Ui.heading(ctx, p.name))
            c.addView(Ui.body(ctx, "الحالة: " + UiPacks.statusAr(p.status), 14f))
            // الباتش العربي فرّغ `note` في حزمتين، فبنضيف السطر بس لو فيه كلام —
            // سطر فاضي في الكارت بيبان كفراغ مش كبيان.
            if (p.note.isNotBlank()) c.addView(Ui.body(ctx, p.note, 13f))
            if (p.status == "available" && p.id != current) {
                c.addView(Ui.button(ctx, "فعّل " + p.name) {
                    // ١٤ ديسمبر ٢٠٢٦ — ITM-0604: التبديل بيمرّ من `PackUpdate` (تحقق قبل · نسخة
                    // قبل · تحقق بعد · تراجع)، مش كتابة مباشرة. الشاشة بتوعد المستخدم بالرجوع
                    // للحزمة الشغالة لو الجديدة فشلت، والمحرك ده اللي بيخلّي الوعد صحيح.
                    val res = com.daftari.app.library.PackUpdate.apply(
                        p.id, com.daftari.app.library.PrefsPackIo(ctx) { UiPacks.info(it)?.status == "available" }
                    )
                    val switched = res is com.daftari.app.library.PackUpdate.Result.Applied
                    if (!switched) T.toast(ctx, when (res) {
                        is com.daftari.app.library.PackUpdate.Result.Rejected -> res.reason
                        is com.daftari.app.library.PackUpdate.Result.RolledBack -> res.reason
                        else -> "التبديل ما تمّ"
                    })
                    if (switched) {
                        // جولة «ما الجديد» بعد التبديل — مرة واحدة، وبتقفل نفسها بـtourSeen.
                        if (UiPacks.tourDueAfterSwitch(true, ThemeStore(ctx).tourSeen)) {
                            T.push(this, com.daftari.app.ui.onboarding.TourFragment())
                        } else {
                            refresh()
                        }
                    }
                })
            } else if (p.id == current) {
                c.addView(Ui.muted(ctx, "هذه هي الحزمة العاملة حاليًا."))
            }
            col.addView(c)
        }
    }

    private fun refresh() {
        val f = this
        f.parentFragmentManager.beginTransaction().detach(f).commitNow()
        f.parentFragmentManager.beginTransaction().attach(f).commitNow()
    }
}
