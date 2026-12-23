package com.daftari.app.build.pray

import android.app.AlertDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind

/**
 * PRAY-13 — حاسبة الفدية والكفارات والنذور.
 *
 * **اللي بتحسبه الشاشة:** عدد الوحدات × قيمة الوحدة اللي **إنت** بتدخلها. الشاشة ما بتقولش
 * كم المفروض تدفع — بتضرب اللي إنت دخلته في العدد اللي إنت دخلته، وبتعرض المجموع.
 *
 * **مصادر الأعداد (مراجع قرآنية مكتوبة جنب كل بند في الكود والكارت):**
 *  - فدية الصيام: البقرة 184 — «وعلى الذين يطيقونه فدية طعام مسكين» → إطعام مسكين عن كل يوم.
 *  - كفارة اليمين: المائدة 89 — إطعام عشرة مساكين من أوسط ما تطعمون أهليكم أو كسوتهم أو تحرير
 *    رقبة، فمن لم يجد فصيام ثلاثة أيام.
 *  - كفارة الظهار: المجادلة 4 — إطعام ستين مسكينًا، فمن لم يستطع فصيام شهرين متتابعين.
 *  - كفارة القتل الخطأ: النساء 92 — صيام شهرين متتابعين مع الدية (بعد العجز عن الرقبة).
 *  - النذر: الحج 29 — «وليوفوا نذورهم» → الوفاء بالنذر في الطاعة.
 * ما فيش رقم واحد هنا مخترع: الأعداد من الآيات، والقيمة المالية من إدخال المستخدم.
 * وكل بند بيتعرض بكارت [Ruling] اللي فيه الشرط والمصدر والتنبيه وإدخال يدوي (ITM-0378).
 */
class PrayFidya : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: android.content.Context

    private class Item(
        val key: String, val name: String, val units: String, val unitLabel: String,
        val condition: String, val source: String, val warn: String
    )

    private val items = listOf(
        Item("fidya", "فدية الصيام", "عدد الأيام", "قيمة إطعام مسكين في اليوم",
            "عذر مستمر (كبر سن أو مرض لا يُرجى شفاؤه) مع القدرة على الإطعام",
            "البقرة 184", "الحساب لإطعام مسكين عن كل يوم. الحالة المركبة ترجع لجهة إفتاء."),
        Item("yamin", "كفارة اليمين", "عدد الأيمان", "قيمة إطعام مسكين",
            "حلف ثم حنث قبل التكفير",
            "المائدة 89", "الآية خيّرت: إطعام عشرة مساكين أو كسوتهم أو تحرير رقبة، فمن لم يجد فصيام ثلاثة أيام."),
        Item("zihar", "كفارة الظهار", "عدد المرات", "قيمة إطعام مسكين",
            "ظهار ثم عودة قبل التكفير",
            "المجادلة 4", "الآية: إطعام ستين مسكينًا، فمن لم يستطع فصيام شهرين متتابعين."),
        Item("qatl", "كفارة القتل الخطأ", "عدد الحالات", "قيمة إطعام مسكين (لو اخترت الإطعام)",
            "قتل خطأ مع العجز عن تحرير رقبة مؤمنة",
            "النساء 92", "الآية: صيام شهرين متتابعين مع الدية على العاقلة. الحالة دي تحتاج جهة قضاء."),
        Item("nadhr", "نذر لزم الوفاء به", "عدد النذور", "قيمة الوفاء بالنذر",
            "نذر طاعة معيّنة",
            "الحج 29", "النذر في الطاعة يُوفى به. كفارة نذر لم يُطق: مش موثّقة بعد.")
    )

    /** عدد المساكين لكل وحدة حسب البند — من نص الآية، مش من تقدير. */
    private fun poorPerUnit(key: String): Int = when (key) {
        "fidya" -> 1      // البقرة 184: طعام مسكين
        "yamin" -> 10     // المائدة 89: عشرة مساكين
        "zihar" -> 60     // المجادلة 4: ستون مسكينًا
        else -> 1
    }

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sc = B2.screen(ctx0, "الفدية والكفارات والنذور", "العدد من الآية، والقيمة من إيدك")
        col = sc.col
        build()
        return sc.root
    }

    private fun money(v: Double): String = PK.ns(ctx0, String.format(java.util.Locale.ROOT, "%,.2f", v))

    private fun build() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        col.addView(B2.t(ctx, "الفدية والكفارات والنذور", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "العدد من الآية، والقيمة من إيدك", 11f, B2.SUB, center = true))

        var grand = 0.0
        for (item in items) {
            val units = PK.i(ctx, "fd_u_" + item.key, 0)
            val price = PK.i(ctx, "fd_p_" + item.key, 0) / 100.0
            val poor = poorPerUnit(item.key)
            val total = units * poor * price
            grand += total

            val card = B2.card(ctx, 12, 12, 14)
            col.addView(card)
            val head = PK.hrow(ctx)
            head.addView(B2.t(ctx, item.name, 16f, B2.INK, bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            head.addView(B2.chipView(ctx, item.source, true))
            card.addView(head)
            card.addView(B2.t(ctx, item.condition, 11f, B2.MUTED).apply { setPadding(0, B2.dp(ctx, 4), 0, 0) })

            val uRow = B2.row(ctx, GlyphKind.PLUS, item.units, "", value = PK.n(ctx, units))
            uRow.setOnClickListener { askInt(item.key, "fd_u_", item.units, units) }
            card.addView(uRow)
            PK.hr(ctx, card, 2, 2)
            val pRow = B2.row(ctx, GlyphKind.STAR, item.unitLabel, "", value = money(price))
            pRow.setOnClickListener { askPrice(item.key, item.unitLabel, price) }
            card.addView(pRow)
            PK.hr(ctx, card, 6, 4)
            card.addView(B2.t(ctx, "الحساب: " + PK.n(ctx, units) + " × " + PK.n(ctx, poor) + " مسكين × " + money(price) +
                " = " + money(total), 12.5f, B2.INK, bold = true).apply {
                setPadding(0, B2.dp(ctx, 4), 0, 0)
            })
            card.addView(B2.t(ctx, item.warn, 10.5f, 0xFFC9A227.toInt()).apply { setPadding(0, B2.dp(ctx, 4), 0, 0) })
            Ruling.card(ctx, col, Ruling.Spec(item.name, item.condition, item.source, "الرقم ده حساب، مش فتوى — راجع جهة الإفتاء في حالتك."),
                onManual = { v -> Toast.makeText(ctx, "القيمة اليدوية: " + v + " (بتتحفظ في ملاحظتك مش في الحساب)", Toast.LENGTH_LONG).show() })
        }

        val sum = B2.card(ctx, 12, 14, 14)
        col.addView(sum)
        sum.addView(B2.t(ctx, "المجموع", 12f, B2.MUTED, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        sum.addView(B2.t(ctx, money(grand), 28f, B2.INK, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        sum.addView(B2.t(ctx, "مجموع البنود اللي فوق — مش مبلغ ملزم، ده اللي إنت دخلته", 10.5f, B2.MUTED, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })

        col.addView(B2.note(ctx, "الشاشة ما بتقولش كم المفروض تدفع. الأعداد (1 · 10 · 60 مسكينًا) من نص الآيات المكتوبة في الكارت، والقيمة المالية إنت اللي بتدخلها. مفيش أي فتوى في الحالة الشخصية."))
    }

    private fun askInt(key: String, prefix: String, label: String, current: Int) {
        val ctx = ctx0
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(B2.dp(ctx, 18), B2.dp(ctx, 8), B2.dp(ctx, 18), 0)
        }
        val f = EditText(ctx).apply { hint = label; setText(current.toString()); textSize = 15f }
        box.addView(f)
        AlertDialog.Builder(ctx).setTitle(label).setView(box)
            .setPositiveButton("حفظ") { _, _ ->
                PK.setI(ctx, prefix + key, (com.daftari.app.U.parseInt(f.text.toString()) ?: 0).coerceAtLeast(0))
                build()
            }
            .setNegativeButton("إلغاء", null).show()
    }

    private fun askPrice(key: String, label: String, current: Double) {
        val ctx = ctx0
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(B2.dp(ctx, 18), B2.dp(ctx, 8), B2.dp(ctx, 18), 0)
        }
        val f = EditText(ctx).apply { hint = label; setText(current.toString()); textSize = 15f }
        box.addView(f)
        AlertDialog.Builder(ctx).setTitle(label).setView(box)
            .setPositiveButton("حفظ") { _, _ ->
                val v = f.text.toString().replace(",", ".")
                val d = v.toDoubleOrNull() ?: com.daftari.app.U.latin(v).toDoubleOrNull() ?: 0.0
                PK.setI(ctx, "fd_p_" + key, Math.round(d * 100).toInt())
                build()
            }
            .setNegativeButton("إلغاء", null).show()
    }
}
