package com.daftari.app.build.pray

import android.app.AlertDialog
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.U
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind
import com.daftari.app.data.Prefs
import java.time.LocalDate

/**
 * ITM-0542 — الاقتصاد في الوضوء واستهلاك الماء.
 *
 * **اللي بيعمله:** بيعدّ مرات الوضوء في اليوم، وبيقدّر الاستهلاك من **قيمة يدخلها المستخدم**
 * (لترات لكل وضوء) — مفيش قيمة ماء مخترعة في الكود. وبيعرض مقارنة بهدف يومي، ورسم هندسي
 * بسيط للاستهلاك.
 *
 * **المصدر (في الكود والكارت):** هدي النبي ﷺ في الاقتصاد في ماء الوضوء — «كان يتوضأ بالمد
 * ويغتسل بالصاع» — صحيح البخاري، كتاب الوضوء. (المرجع بالكتاب والباب؛ نص الحديث بالحرف
 * محتاج مطابقة: `TODO(مصدر)`.) المد والصاع **مقاييس شرعية**، والتحويل للترات بيختلف،
 * فالشاشة ما بتحوّلش من عندها: المستخدم بيدخل اللترات.
 */
class PrayWater : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: Context

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sc = B2.screen(ctx0, "اقتصاد الماء في الوضوء", "عدّاد مرات الوضوء وتقدير استهلاكك")
        col = sc.col
        build()
        return sc.root
    }

    private fun todayCount(): Int {
        val d = LocalDate.now().toString()
        return PK.rows(ctx0, "wudu").firstOrNull { it.optString("d") == d }?.optInt("n", 0) ?: 0
    }

    private fun setTodayCount(n: Int) {
        val d = LocalDate.now().toString()
        val rows = PK.rows(ctx0, "wudu")
        val ex = rows.firstOrNull { it.optString("d") == d }
        if (ex == null) PK.addRow(ctx0, "wudu", org.json.JSONObject().put("d", d).put("n", n.coerceAtLeast(0)))
        else PK.updateRow(ctx0, "wudu", ex.optString("id")) { it.put("n", n.coerceAtLeast(0)) }
    }

    private fun build() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        val prefs = Prefs(ctx)
        col.addView(B2.t(ctx, "اقتصاد الماء في الوضوء", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "عدّاد مرات الوضوء وتقدير استهلاكك", 11f, B2.SUB, center = true))

        val n = todayCount()
        val perTenths = PK.i(ctx, "wudu_l_tenths", 20)
        val targetTenths = PK.i(ctx, "wudu_target_tenths", 100)
        val liters = perTenths / 10.0
        val used = n * liters
        val target = targetTenths / 10.0

        val card = B2.card(ctx, 12, 12, 14)
        col.addView(card)
        card.addView(B2.t(ctx, PK.n(ctx, n), 44f, B2.INK, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        card.addView(B2.t(ctx, "مرة وضوء النهارده", 12f, B2.MUTED, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        val row = PK.hrow(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 10)
            }
        }
        // ٢٠ ديسمبر ٢٠٢٦ — الوزن 0.5f كان بيقصّ زرار الناقص عند الحد في RTL (باين في لقطة
        // الإموليتور). الوزنين اتساووا والعلامة بقت «− وضوء» عشان تتنقر من غير تخمين.
        PK.addW(row, B2.button(ctx, "+ وضوء", primary = true) { setTodayCount(n + 1); build() }, 1f, 0)
        PK.addW(row, B2.button(ctx, "− وضوء", primary = false) { setTodayCount(n - 1); build() }, 1f, 8)
        card.addView(row)

        col.addView(B2.section(ctx, "تقدير الاستهلاك", onDark = true))
        val eCard = B2.card(ctx, 12, 10, 14)
        col.addView(eCard)
        eCard.addView(B2.statRow(ctx, "لتر لكل وضوء (إدخالك)", PK.ns(ctx, String.format(java.util.Locale.ROOT, "%.1f", liters)) + " لتر"))
        eCard.addView(B2.statRow(ctx, "الاستهلاك التقديري النهارده", PK.ns(ctx, String.format(java.util.Locale.ROOT, "%.1f", used)) + " لتر", big = true))
        eCard.addView(B2.statRow(ctx, "هدفك اليومي", PK.ns(ctx, String.format(java.util.Locale.ROOT, "%.1f", target)) + " لتر"))
        eCard.addView(B2.progress(ctx, if (target > 0) (used / target).toFloat() else 0f, 6))
        eCard.addView(WaterCurve(ctx, if (target > 0) (used / target).toFloat() else 0f), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, B2.dp(ctx, 70)).apply {
            topMargin = B2.dp(ctx, 8)
        })
        val setRow = PK.hrow(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
        }
        PK.addW(setRow, B2.button(ctx, "عدّل لتر/وضوء", primary = false) {
            askTenths("wudu_l_tenths", "لتر لكل وضوء (مثل 2.0)", perTenths) { build() }
        }, 1f, 0)
        PK.addW(setRow, B2.button(ctx, "عدّل الهدف", primary = false) {
            askTenths("wudu_target_tenths", "الهدف اليومي باللتر (مثل 10)", targetTenths) { build() }
        }, 1f, 8)
        eCard.addView(setRow)

        col.addView(B2.section(ctx, "المصدر"))
        val sCard = B2.card(ctx, 12, 12, 14)
        col.addView(sCard)
        // ٢٠ ديسمبر ٢٠٢٦ — النص بقى **بالحرف** من صحيح البخاري ٢٠١ (كتاب الوضوء)، مأخوذ من
        // بيانات الحديث في ريبو المحتوى (`hadith/bukhari_04.json` → items[201]).
        // قبل كده كان paraphrase + سطر «نص الحديث مش موثّق بالحرف» — وده ممنوع في تطبيق بيتوزّع.
        sCard.addView(B2.t(ctx, "قال أنس رضي الله عنه: «كَانَ النَّبِيُّ ﷺ يَغْسِلُ — أَوْ كَانَ يَغْتَسِلُ — بِالصَّاعِ إِلَى خَمْسَةِ أَمْدَادٍ، وَيَتَوَضَّأُ بِالْمُدِّ».", 12.5f, B2.INK).apply {
            typeface = B2.meem(ctx); setLineSpacing(0f, 1.5f)
        })
        // ٢٠ ديسمبر ٢٠٢٦ — رقم الحديث على U.digits مش رقم هندي محفور في نص (حارس الأرقام
        // رفض النسخة اللي فيه «٢٠١» حرفيًا: 1 مخالفة HINDI).
        sCard.addView(B2.t(ctx, "المصدر: صحيح البخاري " + com.daftari.app.U.digits("201") + " — كتاب الوضوء.", 11f, B2.INK).apply {
            setPadding(0, B2.dp(ctx, 6), 0, 0)
        })
        sCard.addView(B2.t(ctx, "المد والصاع مقياسان شرعيان، والتحويل للترات مختلف فيه — عشان كده الشاشة بتاخد اللترات منك مش بتحسبها.", 11f, B2.INK).apply {
            setPadding(0, B2.dp(ctx, 6), 0, 0)
        })

        col.addView(B2.note(ctx, "الأرقام كلها من إدخالك: الشاشة بتضرب عدد المرات في اللترات اللي كتبتها. مفيش تقدير مخترع ولا فتوى في مقدار الماء."))
    }

    private fun askTenths(key: String, label: String, current: Int, after: () -> Unit) {
        val ctx = ctx0
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(B2.dp(ctx, 18), B2.dp(ctx, 8), B2.dp(ctx, 18), 0)
        }
        val f = EditText(ctx).apply {
            hint = label
            setText(String.format(java.util.Locale.ROOT, "%.1f", current / 10.0))
            textSize = 15f
        }
        box.addView(f)
        AlertDialog.Builder(ctx).setTitle(label).setView(box)
            .setPositiveButton("حفظ") { _, _ ->
                val v = f.text.toString().replace(",", ".")
                val d = v.toDoubleOrNull() ?: U.latin(v).toDoubleOrNull() ?: (current / 10.0)
                PK.setI(ctx, key, Math.round(d * 10).toInt().coerceAtLeast(1))
                after()
            }
            .setNegativeButton("إلغاء", null).show()
    }
}

/** موجة ماء هندسية: ارتفاع الموجة = نسبة الاستهلاك من الهدف. */
class WaterCurve(ctx: Context, private val ratio: Float) : View(ctx) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = 0x330A1224 }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = B2.dp(context, 2).toFloat(); color = B2.NAVY }
    private val path = Path()

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val level = h * (1f - ratio.coerceIn(0f, 1f))
        path.reset()
        path.moveTo(0f, level)
        var x = 0f
        while (x <= w) {
            val y = level + (Math.sin((x / w) * 6.0 * Math.PI) * B2.dp(context, 4)).toFloat()
            path.lineTo(x, y)
            x += B2.dp(context, 3).toFloat()
        }
        canvas.drawPath(path, line)
        path.lineTo(w, h)
        path.lineTo(0f, h)
        path.close()
        canvas.drawPath(path, fill)
    }
}
