package com.daftari.app.tools

import android.content.Context
import android.widget.LinearLayout
import com.daftari.app.library.Khatma
import com.daftari.app.library.KhatmaStore
import com.daftari.app.ui.design.Ui
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * شاشة الختمة. وحدة التقدّم **الصفحة**: المستخدم بيعلّم صفحات، والجزء والحزب والربع
 * بتتحسب من الصفحات اللي خلصت — **ما بتتخزنش**.
 *
 * الحزب بيتعرض **رقم محسوب** ومكتوب جنبه إنه حساب مش علامة في المصحف: الطبعة مفيهاش
 * تسميات أحزاب، واللي فيها علامات أرباع بس.
 */
class KhatmaScreen : ToolScreen() {
    override val screenTitle = "تعليم الختمة"

    private fun redraw(ctx: Context) {
        col.removeAllViews()
        render(ctx, col)
    }

    override fun render(ctx: Context, col: LinearLayout) {
        val pages = Khatma.pages(ctx)
        if (pages.isEmpty()) {
            col.addView(Ui.muted(ctx, "تعذّر تحميل خريطة الصفحات."))
            return
        }
        val store = KhatmaStore(ctx)
        val done = store.donePages()

        // العنوان بيتعرض في شريط الشاشة نفسه — تكراره هنا كان بيطلعه مرتين في الصورة.

        if (store.planDays <= 0) {
            val c = Ui.card(ctx)
            c.addView(Ui.heading(ctx, "اختار مدة الختمة"))
            c.addView(Ui.muted(ctx, "تُقسَّم الخطة على الصفحات (604 صفحة)، ويُحسب الهدف اليومي بالأرباع (240 ربعًا) لأنه ينقسم بالتساوي، ويُعرض بالصفحات أيضًا لأنه ما سيُنجَز فعلًا."))
            for (d in listOf(30, 60, 90)) {
                val plan = Khatma.plan(d)
                val rubs = plan.first()
                val pg = Khatma.pagesForRubs(pages, 1, rubs).size
                c.addView(Ui.button(ctx, "${fmt(d)} يومًا — ${rubs(rubs)} في اليوم (حوالي ${pagesGen(pg)})") {
                    store.planDays = d
                    store.startEpochDay = LocalDate.now().toEpochDay()
                    redraw(ctx)
                })
            }
            col.addView(c)
            return
        }

        val days = store.planDays
        val plan = Khatma.plan(days)
        val doneRubs = Khatma.doneRubs(pages, done)
        val doneJuz = Khatma.doneJuz(pages, done)
        val nextPage = (1..Khatma.TOTAL_PAGES).firstOrNull { it !in done } ?: (Khatma.TOTAL_PAGES + 1)
        val cur = pages.firstOrNull { it.page == nextPage }

        // شريط التقدّم بالصفحة
        val bar = Ui.card(ctx)
        bar.addView(Ui.heading(ctx, if (nextPage > Khatma.TOTAL_PAGES) "الختمة خلصت" else "الصفحة ${fmt(nextPage)} من ${fmt(Khatma.TOTAL_PAGES)}"))  // digits-ok: كل الأرقام على fmt
        bar.addView(Ui.muted(ctx, "خلصت ${pages_(done.size)} من ${fmt(Khatma.TOTAL_PAGES)} · ${fmt(percent(done.size, Khatma.TOTAL_PAGES))}%"))  // digits-ok: كل الأرقام على pages_/fmt
        bar.addView(progress(ctx, done.size, Khatma.TOTAL_PAGES))
        if (cur != null) {
            bar.addView(Ui.muted(ctx, "الجزء ${fmt(cur.juz)} من ${fmt(Khatma.TOTAL_JUZ)} · الربع ${fmt(cur.rubs.first())} من ${fmt(Khatma.TOTAL_RUBS)} · الحزب ${fmt(hezb(cur.rubs.first()))} من ${fmt(hezb(Khatma.TOTAL_RUBS))} (حساب، لا علامة في المصحف)"))  // digits-ok: كل الأرقام على fmt
        }
        bar.addView(Ui.muted(ctx, "أتممت ${juzs(doneJuz.size)} · ${rubs(doneRubs.size)} · ${hizbs(hezbDone(doneRubs))}"))  // digits-ok: كل الأرقام على juzs/rubs/hizbs
        // عدّاد بالصفحات من المخزن — مش عدّاد الآيات اللي في شاشة «ختمة عند فتح القفل».
        if (store.pagesDone > 0) bar.addView(Ui.muted(ctx, "ختمات أتممتها: ${fmt(store.pagesDone)}"))  // digits-ok: الرقم من pagesDone ومرّ على fmt اللي بتلفّ U.digits
        col.addView(bar)

        // هدف اليوم
        val dayIndex = ChronoUnit.DAYS.between(LocalDate.ofEpochDay(store.startEpochDay), LocalDate.now()).toInt()
        val todayCard = Ui.card(ctx)
        if (dayIndex in 0 until days) {
            val targetRubs = plan[dayIndex]
            // صفحات اليوم من الأرباع الفعلية لليوم، مش 604÷عدد الأيام:
            // 3 أرباع ≈ 10 صفحات (متوسط 3.22 صفحة للربع)، و604÷90 = 6.7 — رقمين مختلفين.
            val firstRub = plan.take(dayIndex).sum() + 1
            val targetPages = Khatma.pagesForRubs(pages, firstRub, targetRubs).size
            todayCard.addView(Ui.heading(ctx, "اليوم ${fmt(dayIndex + 1)} من ${fmt(days)}"))  // digits-ok: كل الأرقام على fmt
            todayCard.addView(Ui.body(ctx, "هدف اليوم: ${rubs(targetRubs)} (حوالي ${pagesGen(targetPages)})."))  // digits-ok: كل الأرقام على rubs/pagesGen
        } else if (dayIndex >= days) {
            todayCard.addView(Ui.heading(ctx, "خلصت أيام الخطة"))
            todayCard.addView(Ui.muted(ctx, "المتبقي ${pages_(Khatma.TOTAL_PAGES - done.size)}. تقدر تبدأ خطة جديدة من تحت."))  // digits-ok: كل الأرقام على pages_
        } else {
            todayCard.addView(Ui.muted(ctx, "لم تبدأ الخطة بعد."))
        }
        col.addView(todayCard)

        // أزرار التعليم
        val actions = Ui.card(ctx)
        if (nextPage <= Khatma.TOTAL_PAGES) {
            actions.addView(Ui.button(ctx, "أتممت الصفحة ${fmt(nextPage)}") {
                com.daftari.app.hifz.markKhatmaPages(ctx, listOf(nextPage), true)
                redraw(ctx)
            })
        }
        if (cur != null) {
            val juzPages = Khatma.pagesForJuz(pages, cur.juz)[cur.juz] ?: emptyList()
            actions.addView(Ui.buttonSecondary(ctx, "علّم الجزء ${fmt(cur.juz)} كامل (${pages_(juzPages.size)})") {
                com.daftari.app.hifz.markKhatmaPages(ctx, juzPages, true)
                redraw(ctx)
            })
            val rub = cur.rubs.first()
            val rubPages = Khatma.pagesForRub(pages, rub)
            actions.addView(Ui.buttonSecondary(ctx, "علّم الربع ${fmt(rub)} كامل (${pages_(rubPages.size)})") {
                com.daftari.app.hifz.markKhatmaPages(ctx, rubPages, true)
                redraw(ctx)
            })
            val h = hezb(rub)
            val hzPages = Khatma.pagesForHezb(pages, h)
            actions.addView(Ui.buttonSecondary(ctx, "علّم الحزب ${fmt(h)} كامل (${pages_(hzPages.size)})") {
                com.daftari.app.hifz.markKhatmaPages(ctx, hzPages, true)
                redraw(ctx)
            })
        }
        // فك التعليم: نفس منطق زر المصحف — الصفحة اللي قبل المؤشر، والجزء/الربع/الحزب بتاعها
        // لو معلّمين كاملين. الصفوف دي بتظهر بس لما يكون فيه حاجة معلّمة تتفك،
        // عشان الشاشة متمتلئش بأزرار مالهاش فعل.
        val prevPage = nextPage - 1
        if (prevPage >= 1 && done.contains(prevPage)) {
            actions.addView(Ui.buttonSecondary(ctx, "فك تعليم الصفحة ${fmt(prevPage)}") {
                com.daftari.app.hifz.markKhatmaPages(ctx, listOf(prevPage), false)
                redraw(ctx)
            })
            val pj = pages.firstOrNull { it.page == prevPage }
            if (pj != null) {
                val pjJuzPages = Khatma.pagesForJuz(pages, pj.juz)[pj.juz] ?: emptyList()
                if (pjJuzPages.isNotEmpty() && pjJuzPages.all { it in done }) {
                    actions.addView(Ui.buttonSecondary(ctx, "فك تعليم الجزء ${fmt(pj.juz)} كامل (${pages_(pjJuzPages.size)})") {
                        com.daftari.app.hifz.markKhatmaPages(ctx, pjJuzPages, false)
                        redraw(ctx)
                    })
                }
                val pjRub = pj.rubs.first()
                val pjRubPages = Khatma.pagesForRub(pages, pjRub)
                if (pjRubPages.isNotEmpty() && pjRubPages.all { it in done }) {
                    actions.addView(Ui.buttonSecondary(ctx, "فك تعليم الربع ${fmt(pjRub)} كامل (${pages_(pjRubPages.size)})") {
                        com.daftari.app.hifz.markKhatmaPages(ctx, pjRubPages, false)
                        redraw(ctx)
                    })
                }
                val pjHz = hezb(pjRub)
                val pjHzPages = Khatma.pagesForHezb(pages, pjHz)
                if (pjHzPages.isNotEmpty() && pjHzPages.all { it in done }) {
                    actions.addView(Ui.buttonSecondary(ctx, "فك تعليم الحزب ${fmt(pjHz)} كامل (${pages_(pjHzPages.size)})") {
                        com.daftari.app.hifz.markKhatmaPages(ctx, pjHzPages, false)
                        redraw(ctx)
                    })
                }
            }
        }
        col.addView(actions)

        val reset = Ui.card(ctx)
        reset.addView(Ui.buttonSecondary(ctx, "إعادة ضبط الخطة") {
            store.planDays = 0
            redraw(ctx)
        })
        reset.addView(Ui.buttonSecondary(ctx, "مسح كل الصفحات المعلّمة") {
            com.daftari.app.hifz.clearKhatmaPages(ctx)
            redraw(ctx)
        })
        col.addView(reset)
    }

    private fun hezb(rub: Int): Int = (rub + 3) / 4

    private fun hezbDone(doneRubs: Set<Int>): Int =
        (1..60).count { h -> (1..4).all { k -> ((h - 1) * 4 + k) in doneRubs } }

    private fun percent(a: Int, b: Int): Int = if (b <= 0) 0 else (a * 100) / b

    /** أرقام غربية زي باقي التطبيق (قرار المستخدم: «خليها الأرقام التانية»). */
    // `toString()` كانت بترجّع أرقام غربية دايمًا، مهما كان إعداد المستخدم.
    // `U.digits(s)` بلا راية بتقرا `U.arabicMode` (Util.kt:62) اللي بيتحدّث من `Prefs.arabicDigits`.
    private fun fmt(n: Int): String = com.daftari.app.U.digits(n.toString())

    /**
     * جمع عربي صح: 0 «ربع»، 1 «ربع واحد»، 2 «ربعان»، 3-10 «N أرباع»، 11+ «N ربعًا».
     * «3 ربعًا» و«0 جزءًا» غلط في اللغة ومش بيتقبل في واجهة عربية.
     */
    private fun count(n: Int, one: String, two: String, few: String, many: String, zero: String): String = when {
        n == 0 -> fmt(0) + " " + zero
        n == 1 -> one
        n == 2 -> two
        n in 3..10 -> "${fmt(n)} $few"
        else -> "${fmt(n)} $many"
    }

    private fun rubs(n: Int) = count(n, "ربع واحد", "ربعان", "أرباع", "ربعًا", "ربع")
    private fun juzs(n: Int) = count(n, "جزء واحد", "جزآن", "أجزاء", "جزءًا", "جزء")
    private fun hizbs(n: Int) = count(n, "حزب واحد", "حزبان", "أحزاب", "حزبًا", "حزب")
    private fun pages_(n: Int) = count(n, "صفحة واحدة", "صفحتان", "صفحات", "صفحة", "صفحة")
    /**
     * ١٥ ديسمبر ٢٠٢٦: «حوالي» بتجرّ اللي بعدها، فالمثنى «صفحتين» مش «صفحتان».
     * الصيغة المرفوعة فاضلة في [pages_] للمواضع اللي الصفحات فيها مبتدأ أو خبر.
     */
    private fun pagesGen(n: Int) = count(n, "صفحة واحدة", "صفحتين", "صفحات", "صفحة", "صفحة")

    private fun progress(ctx: Context, done: Int, total: Int): android.view.View =
        object : android.view.View(ctx) {
            private val frac = if (total <= 0) 0f else done.toFloat() / total
            init {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, T.dp(ctx, 10)).apply {
                    topMargin = T.dp(ctx, 8); bottomMargin = T.dp(ctx, 8)
                }
            }
            override fun onDraw(canvas: android.graphics.Canvas) {
                val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
                p.color = 0xFFE6E1D6.toInt(); canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), p)
                p.color = 0xFF2E6B4F.toInt(); canvas.drawRect(0f, 0f, width * frac, height.toFloat(), p)
            }
        }
}
