package com.daftari.app.library

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.R
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.ui.adhkar.AdhkarSection
import com.daftari.app.ui.adhkar.AdhkarStore
import com.daftari.app.ui.design.Sys
import java.time.LocalDate

/**
 * شاشة «أبواب الأذكار» (٢٥): كارت «أكمل من حيث توقفت» فوق، وشبكة عمودين كروت لكل باب
 * بشريط تقدّم، وكارت «ورد اليوم» تحت.
 *
 * كل رقم على الشاشة محسوب من مخزن الأذكار وقت العرض:
 *  · «س من ص» = عدد الأذكار المكتملة اليوم في الباب من إجمالي أذكاره.
 *  · ونفس مفاتيح التقدّم اللي بتكتبها شاشة قراءة الباب (`adh_<يوم>_<رقم الباب>_<رقم الذكر>`)،
 *    فاللي المستخدم عدّه في القراءة بيظهر هنا فورًا.
 *
 * التصميم بيحط تحت كل عنوان سطر وصف («صباحًا ومساءً»). مفيش حقل وصف في البيانات،
 * فالسطر مش موجود — مش مكتوب من عندنا.
 */
class AdhkarSectionsScreen : Fragment() {

    private lateinit var actx: Context
    private var prefs: Prefs? = null

    private fun dp(v: Int) = Sys.dp(requireContext(), v)

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        actx = ctx
        val p = Prefs(ctx); prefs = p
        val col = Sys.scrollColumn(ctx, 24).apply { Sys.paintScreen(this) }
        val ar = false

        val sections = try { AdhkarStore.get(ctx) } catch (e: Throwable) {
            CrashGuard.log(e); emptyList<AdhkarSection>()
        }
        col.addView(Sys.header(ctx, "الأذكار", "أبواب الأذكار"))
        col.addView(Sys.text(ctx, headerDate(p), 9.5f, Sys.SUB, gravity = Gravity.CENTER).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(3) }
        })

        if (sections.isEmpty()) {
            // «مش متاح» كانت رسالة بتقرا كقرار منتج، والحقيقة إن الملف القديم مستبعد من الـAPK.
            // المصدر بقى library2/adhkar.json، والرسالة بقت بتقول العطل مش القرار.
            val failed = com.daftari.app.library.Adhkar2.lastError != null
            col.addView(Sys.text(ctx, if (failed) "تعذّر تحميل الأذكار — الحزمة مش مقروءة. جرّب تفتح الشاشة تاني." else "حزمة الأذكار فاضية.", 14f, Sys.SUB, gravity = Gravity.CENTER).apply {
                setPadding(0, dp(24), 0, dp(24))
            })
            return ScrollView(ctx).apply {
            // مساحة سفلية: من غير clipToPadding=false الحشو بيتقص مع الـclip وآخر سطر بيغرق تحت شريط التابات.
            clipToPadding = false
            setPadding(paddingLeft, paddingTop, paddingRight, (26 * resources.displayMetrics.density + 0.5f).toInt()); Sys.paintScreen(this); addView(col) }
        }

        val sp = com.daftari.app.tools.T.sp(ctx)
        val day = com.daftari.app.tools.T.today()

        fun doneOf(sec: AdhkarSection): Int {
            var d = 0
            for (k in sec.items.indices) if (sp.getInt("adh_${day}_${sec.id}_$k", 0) >= sec.items[k].repeat) d++
            return d
        }

        // ---- كارت «أكمل من حيث توقفت»: أول باب بدأه المستخدم ولسه ماخلصوش ----
        val resume = sections.firstOrNull { s -> val d = doneOf(s); d > 0 && d < s.items.size }
        if (resume != null) {
            val done = doneOf(resume)
            val total = resume.items.size
            val card = Sys.card(ctx)
            val body = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), dp(14), dp(16), dp(12))
            }
            val top = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val box = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            box.addView(Sys.text(ctx, "أكمل من حيث توقفت", 10f, Sys.GOLD_TXT, bold = true))
            box.addView(Sys.text(ctx, resume.title, 12f, Sys.INK2).apply {
                setPadding(0, dp(3), 0, 0)
            })
            top.addView(box)
            top.addView(RingProgress(ctx, done, total, ar).apply {
                layoutParams = LinearLayout.LayoutParams(dp(62), dp(62))
            })
            body.addView(top)

            // النص: أول ذكر لسه ما اتمّش في الباب — من البيانات، مش من عندنا.
            val nextIdx = resume.items.indices.firstOrNull { k -> sp.getInt("adh_${day}_${resume.id}_$k", 0) < resume.items[k].repeat } ?: -1
            val next = if (nextIdx >= 0) resume.items[nextIdx] else resume.items.first()
            // ١ يناير ٢٠٢٧ — **نص الذكر ما يتقصّش أبدًا** (قرار Main). كان `maxLines = 3`
            // و`ellipsize = END`، فدعاء الشهادة كان بيتقطع عند «... وَأَنَّ مُحَمَّدًا» —
            // والقص شال الشهادة بالرسالة من ذكر أصله شهادة. ذكر مقطوع ذكر تاني، والمستخدم
            // بيقرا اللي قدامه. الكارت يطول والشاشة تتمرّر.
            body.addView(Sys.text(ctx, next.text, 12.5f, Sys.INK, gravity = Gravity.CENTER).apply {
                setPadding(0, dp(10), 0, dp(10))
            })
            body.addView(Sys.hairline(ctx, 0x1F1B2436))
            val foot = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(9), 0, 0)
            }
            foot.addView(Sys.text(ctx, next.note, 9f, Sys.INK2).apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            foot.addView(goButton(ctx, "متابعة") { openSection(resume.id) })
            body.addView(foot)
            card.addView(body)
            col.addView(card)
        }

        // ---- شبكة عمودين: كارت لكل باب بشريط تقدّم ----
        col.addView(Sys.section(ctx, "الأبواب"))
        var row: LinearLayout? = null
        for ((n, sec) in sections.withIndex()) {
            if (n % 2 == 0) {
                row = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    setPadding(0, dp(4), 0, 0)
                }
                col.addView(row)
            }
            val cell = Sys.card(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = if (n % 2 == 0) 0 else dp(5)
                    marginEnd = if (n % 2 == 0) dp(5) else 0
                }
                isClickable = true
                setOnClickListener { openSection(sec.id) }
                setPadding(dp(11), dp(11), dp(11), dp(11))
            }
            cell.addView(Sys.iconCircle(ctx, R.drawable.mh_glyph_azkar, 26, 15))
            cell.addView(Sys.text(ctx, sec.title, 10.5f, Sys.INK, bold = true).apply {
                setPadding(0, dp(7), 0, 0)
                maxLines = 2
                ellipsize = android.text.TextUtils.TruncateAt.END
            })
            val d = doneOf(sec); val t = sec.items.size
            val line = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(8), 0, 0)
            }
            line.addView(Sys.text(ctx, U.digits("$d", ar) + " من " + U.digits("$t", ar), 8.5f, Sys.INK2).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(6) }
            })
            line.addView(Sys.bar(ctx, if (t == 0) 0f else d.toFloat() / t, 4).apply {
                layoutParams = LinearLayout.LayoutParams(0, dp(4), 1f)
            })
            cell.addView(line)
            row?.addView(cell)
        }
        // خلية فاضية لو العدد فردي — عشان الكارت الأخير ما يتمددش على العمودين
        if (sections.size % 2 == 1) {
            row?.addView(android.view.View(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(0, 1, 1f).apply { marginEnd = dp(0) }
            })
        }

        // ---- ورد اليوم: نفس التعريف المستخدم في شاشة الأذكار (تلات أقسام) ----
        val wirdNames = arrayOf("الصباح والمساء", "قبل النوم", "بعد السلام")
        val wird = sections.filter { s -> wirdNames.any { s.title.contains(it) } }
        if (wird.isNotEmpty()) {
            val wd = wird.sumOf { doneOf(it) }
            val wt = wird.sumOf { it.items.size }
            col.addView(Sys.section(ctx, "ورد اليوم"))
            val c = Sys.card(ctx)
            val b = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(14), dp(12), dp(14), dp(13))
            }
            b.addView(Sys.text(ctx, U.digits("$wd", ar) + " من " + U.digits("$wt", ar), 12f, Sys.INK, bold = true))
            b.addView(Sys.bar(ctx, if (wt == 0) 0f else wd.toFloat() / wt, 6).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(6)
                ).apply { topMargin = dp(9) }
            })
            c.addView(b)
            col.addView(c)
        }

        return ScrollView(ctx).apply { Sys.paintScreen(this); addView(col) }
    }

    /** زر «متابعة»: كبسولة لازورد بنص كريمي. */
    private fun goButton(ctx: Context, label: String, onClick: () -> Unit): View {
        val b = Sys.text(ctx, label, 11f, Sys.CREAM, bold = true, gravity = Gravity.CENTER).apply {
            setPadding(dp(16), dp(7), dp(16), dp(7))
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = Sys.dpf(ctx, 20f)
                setColor(Sys.GREEN)
            }
            isClickable = true
            setOnClickListener { try { onClick() } catch (e: Throwable) { CrashGuard.log(e) } }
        }
        return b
    }

    /**
     * **الباب بيفتح على الشاشة الحيّة.** ١٥ ديسمبر ٢٠٢٦.
     *
     * قبل كده كان بيفتح `AdhkarSectionFragment`، وده أول سطر فيه
     * `if (!LegacyAdhkarAccess.enabled) return` — يعني المستخدم بيدوس على باب **فيلاقي شاشة
     * بيضا**. الباب دلوقتي بيفتح على [AdhkarBabScreen] اللي بيقرا `library2/adhkar.json`
     * (١٣٤ بابًا · ٣٠٢ ذكر — العدّ من الملف: ٢٥٩ `hisn-*` + ٤٣ `dhikr-*`) ويكتب نفس مفاتيح العدّ اللي الشاشة دي بتقراها.
     *
     * الترتيب متطابق بالقصد: [AdhkarStore.get] بيبني الأبواب من `Adhkar2.groups` بنفس الترتيب
     * وبيحوّل الفهرس لمعرّف بـ`i + 1`. فمعرّف الباب ناقص واحد = موضع الباب في الحزمة.
     */
    private fun openSection(id: Int) {
        val host = (view?.parent as? ViewGroup)?.id ?: android.R.id.content
        val g = try { Adhkar2.groups(requireContext()).getOrNull(id - 1) } catch (e: Throwable) { CrashGuard.log(e); null }
        if (g == null) return
        parentFragmentManager.beginTransaction()
            .replace(host, AdhkarBabScreen.make(g.name))
            .addToBackStack(null)
            .commitAllowingStateLoss()
    }

    private fun headerDate(p: Prefs): String {
        val ar = false
        val today = LocalDate.now()
        val h = try { U.hijri(today, ar) } catch (e: Throwable) { "" }
        val days = arrayOf("الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت", "الأحد")
        val dayName = try { days[today.dayOfWeek.value - 1] } catch (e: Throwable) { "" }
        val city = p.cityName.ifBlank { "" }
        val head = if (dayName.isBlank()) h else "$dayName $h"
        return if (city.isBlank()) head else "$head · $city"
    }
}

/**
 * حلقة تقدّم: قوس ذهبي على مسار باهت، وفي وسطها العدد المكتمل وفوقه «من الإجمالي».
 * بترسم بالـCanvas عشان تفضل حادّة على أي كثافة شاشة.
 */
class RingProgress(ctx: Context, private val done: Int, private val total: Int, private val arabicDigits: Boolean) : View(ctx) {

    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = Sys.dpf(ctx, 4f)
        color = 0x2EC9A227
    }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = Sys.dpf(ctx, 4f)
        color = Sys.GOLD
        strokeCap = Paint.Cap.ROUND
    }
    private val big = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Sys.GREEN
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Sys.tf(ctx, true), Typeface.BOLD)
    }
    private val small = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF1F3B6F.toInt()
        textAlign = Paint.Align.CENTER
        typeface = Sys.tf(ctx, false)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val inset = Sys.dpf(context, 4f)
        val r = RectF(inset, inset, width - inset, height - inset)
        canvas.drawArc(r, 0f, 360f, false, track)
        val frac = if (total <= 0) 0f else (done.toFloat() / total).coerceIn(0f, 1f)
        if (frac > 0f) canvas.drawArc(r, -90f, 360f * frac, false, arc)

        big.textSize = height * 0.34f
        small.textSize = height * 0.16f
        val cx = width / 2f
        canvas.drawText(U.digits("$done", arabicDigits), cx, height * 0.52f, big)
        canvas.drawText("من " + U.digits("$total", arabicDigits), cx, height * 0.72f, small)
    }
}
