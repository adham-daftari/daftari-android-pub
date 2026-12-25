package com.daftari.app.build.pray

import android.app.AlertDialog
import android.content.Context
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
 * ITM-0378 — مبدأ الحذر: أي ميزة تُظهر حكمًا شرعيًا تعرض **شرط الحكم ومصدره وتنبيهًا بسيطًا**،
 * وتتيح للمستخدم إدخال قيمة يدوية تتجاوز الحساب.
 *
 * الكومبوننت ده هو التنفيذ الوحيد للمبدأ: كل شاشة فيها حساب مرتبط بحكم (فدية · كفارة ·
 * زكاة فطر · كسوف) بتبني كارت الحكم من هنا، فالمصدر ما بيغيبش عن الشاشة.
 *
 * **قاعدة المصادر في الكود ده:** المصدر بيتكتب كمرجع (سورة:آية أو كتاب:باب) جنب الحكم نفسه
 * في التعليق وفي الكارت. لو المرجع مش متأكد منه، بيتكتب `TODO(مصدر)` بدل ما يتخمّن رقم.
 */
object Ruling {

    /**
     * حكم واحد بشروطه ومصدره.
     * @param source مرجع المصدر كما يُعرض للمستخدم (مثال: «البقرة 184»).
     * @param condition الشرط اللي الحكم بيتطبق فيه — بيتعرض قبل الرقم، مش بعده.
     * @param warn التنبيه البسيط اللي بيتعرض مع الرقم.
     */
    data class Spec(val title: String, val condition: String, val source: String, val warn: String)

    fun card(ctx: Context, col: LinearLayout, spec: Spec, onManual: ((String) -> Unit)? = null) {
        val card = B2.card(ctx, 12, 12, 14)
        col.addView(card)
        val head = PK.hrow(ctx)
        head.addView(B2.t(ctx, spec.title, 15f, B2.INK, bold = true), LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(B2.chipView(ctx, "بشروط", true))
        card.addView(head)
        card.addView(B2.t(ctx, "الشرط: " + spec.condition, 11.5f, B2.INK).apply { setPadding(0, B2.dp(ctx, 6), 0, 0) })
        card.addView(B2.t(ctx, "المصدر: " + spec.source, 11.5f, B2.MUTED).apply { setPadding(0, B2.dp(ctx, 3), 0, 0) })
        card.addView(B2.t(ctx, spec.warn, 11f, B2.GOLD_INK).apply { setPadding(0, B2.dp(ctx, 6), 0, 0) })
        if (onManual != null) {
            card.addView(B2.button(ctx, "إدخال القيمة بنفسي بدل الحساب", primary = false) {
                val box = LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutDirection = View.LAYOUT_DIRECTION_RTL
                    setPadding(B2.dp(ctx, 18), B2.dp(ctx, 8), B2.dp(ctx, 18), 0)
                }
                val f = EditText(ctx).apply { hint = "القيمة"; textSize = 15f }
                box.addView(f)
                AlertDialog.Builder(ctx).setTitle(spec.title).setView(box)
                    .setPositiveButton("استخدمها") { _, _ ->
                        val v = f.text.toString().trim()
                        if (v.isBlank()) Toast.makeText(ctx, "اكتب قيمة", Toast.LENGTH_SHORT).show() else onManual(v)
                    }
                    .setNegativeButton("إلغاء", null).show()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = B2.dp(ctx, 8)
                }
            })
        }
    }
}

/**
 * شاشة المبدأ نفسه: بتشرح القاعدة وبتعرض كل حكم مستخدم في التطبيق بمصدره،
 * وتوضّح إن أي شاشة فيها حكم لازم تعرض الشرط والمصدر وتسمح بإدخال يدوي.
 */
class PrayCaution : Fragment() {
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val sc = B2.screen(ctx, "مبدأ الحذر", "شرط الحكم ومصدره قبل الرقم")
        val col = sc.col

        val card = B2.card(ctx, 12, 12, 14)
        col.addView(card)
        card.addView(B2.t(ctx, "القاعدة", 15f, B2.INK, bold = true))
        listOf(
            "1 · كل حكم بيتعرض ومعه **شرطه** — متى ينطبق ومتى ما ينطبقش.",
            "2 · وكل حكم بيتعرض ومعه **مصدره** (سورة:آية أو كتاب:باب) في نفس الكارت.",
            "3 · وتحته **تنبيه** بيقول إن ده حساب مش فتوى، ويرجعك لجهة الإفتاء في الحالات المركبة.",
            "4 · والمستخدم يقدر **يدخل القيمة بنفسه** ويتجاوز الحساب في أي وقت."
        ).forEach { card.addView(B2.t(ctx, it, 11.5f, B2.INK).apply { setPadding(0, B2.dp(ctx, 4), 0, 0) }) }

        col.addView(B2.section(ctx, "الأحكام المستخدمة في الشاشات", onDark = true))
        // المصادر هنا مراجع (سورة:آية) — وكل واحدة مكتوبة جنب الحكم في الكود نفسه كمان.
        listOf(
            Ruling.Spec("فدية الصيام", "من أفطر لعذر مستمر (كبر سن أو مرض لا يُرجى شفاؤه) مع القدرة على الإطعام",
                "البقرة 184", "الحساب لإطعام مسكين عن كل يوم — مش فتوى في حالتك."),
            Ruling.Spec("كفارة اليمين", "حلف ثم حنث، قبل التكفير",
                "المائدة 89", "الآية خيّرت بين إطعام عشرة مساكين أو كسوتهم أو تحرير رقبة، فمن لم يجد فصيام ثلاثة أيام."),
            Ruling.Spec("كفارة الظهار", "الظهار ثم العودة قبل التكفير",
                "المجادلة 4", "الآية: إطعام ستين مسكينًا، فمن لم يستطع فصيام شهرين متتابعين."),
            Ruling.Spec("كفارة القتل الخطأ", "قتل خطأ مع العجز عن تحرير رقبة مؤمنة",
                "النساء 92", "الآية: صيام شهرين متتابعين مع الدية على العاقلة."),
            Ruling.Spec("الوفاء بالنذر", "نذر طاعة معيّنة لزم الوفاء به",
                "الحج 29", "النذر المطلق في الطاعة يُوفى به. كفارة نذر لم يُطق: مش موثّقة بعد.")
        ).forEach { sp ->
            Ruling.card(ctx, col, sp)
            PK.hr(ctx, B2.card(ctx, 0, 0, 0), 0, 0)
        }

        col.addView(B2.note(ctx, "الشاشة دي هي تعريف المبدأ. الشاشات اللي فيها حساب مرتبط بحكم (الفدية والكفارات · زكاة الفطر · صلاة الكسوف) بتبني كارت الحكم من نفس الكومبوننت، فالمصدر ما بيغيبش."))
        return sc.root
    }
}
