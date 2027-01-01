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
import com.daftari.app.U
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind
import com.daftari.app.data.Todo
import com.daftari.app.data.TodoStore
import com.daftari.app.prayer.AdhanScheduler
import java.time.LocalDate

/**
 * ITM-0508 — صلاة الكسوف: تنبيه مسبق، وبطاقة أحكام، وزر «سجلت الصلاة».
 *
 * **اللي بيشتغل فعلًا:**
 *  - **تنبيه مسبق حقيقي**: بتدخل وقت صلاة الكسوف (زي ما جامعك أو الجهة الرسمية تعلنه)،
 *    والشاشة بتكتب مهمة في مخزن مهام التطبيق وتجدولها بـ`AdhanScheduler.scheduleTodos`
 *    فتوصل كإشعار فعلي.
 *  - **زر «سجلت الصلاة»** بيسجّل في سجل مستقل بمفتاح `eclipse`.
 *  - **بطاقة الأحكام** موجودة كشكل، ومكتوب عليها **محتاج مصدر** لأن صفة صلاة الكسوف
 *    وأحكامها مسائل شرعية محتاجة مصدرًا معتمدًا.
 *
 * **اللي مش في الشاشة:** حساب موعد الكسوف فلكيًا. ده يحتاج مكتبة فلكية (ephemeris) مش
 * موجودة في المشروع، وتوقّع الكسوف بالتقريب خطر — فالموعد بيتاخد من الجهة الرسمية.
 */
class PrayEclipse : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: android.content.Context

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sc = B2.screen(ctx0, "صلاة الكسوف", "تنبيه · بطاقة أحكام · سجل")
        col = sc.col
        build()
        return sc.root
    }

    private fun build() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        col.addView(B2.t(ctx, "صلاة الكسوف", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "تنبيه · بطاقة أحكام · سجل", 11f, B2.SUB, center = true))

        val planned = PK.rows(ctx, "eclipse_plan")
        val done = PK.rows(ctx, "eclipse")

        col.addView(B2.section(ctx, "التنبيه المسبق", onDark = true))
        val pCard = B2.card(ctx, 12, 10, 14)
        col.addView(pCard)
        if (planned.isEmpty()) {
            pCard.addView(B2.t(ctx, "مفيش موعد مسجّل. ضيف الموعد اللي جهة رسمية أو جامعك أعلنه، والشاشة تنبّهك قبله.", 11.5f, B2.MUTED))
        }
        for (r in planned) {
            val row = B2.row(ctx, GlyphKind.BELL, r.optString("d") + " · " + hm(r.optInt("at", 0)),
                "تنبيه قبلها بـ" + PK.dur(ctx, r.optInt("before", 30)))
            row.setOnLongClickListener {
                AlertDialog.Builder(ctx).setMessage("تحذف الموعد وتنبيهه؟")
                    .setPositiveButton("احذف") { _, _ ->
                        TodoStore.all(ctx).filter { it.title.startsWith("صلاة الكسوف") }.forEach { t ->
                            TodoStore.save(ctx, TodoStore.all(ctx).filterNot { it.id == t.id })
                            try { AdhanScheduler.cancelTodo(ctx, t.id) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
                        }
                        PK.dropRow(ctx, "eclipse_plan", r.optString("id"))
                        build()
                    }
                    .setNegativeButton("رجوع", null).show()
                true
            }
            pCard.addView(row)
        }
        pCard.addView(B2.button(ctx, "ضيف موعد كسوف", primary = false) { ask() }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
        })

        col.addView(B2.section(ctx, "بطاقة الأحكام", onDark = true))
        val rCard = B2.card(ctx, 12, 12, 14)
        col.addView(rCard)
        rCard.addView(B2.t(ctx, "محتاج مصدر", 13f, B2.GOLD_INK, bold = true))
        rCard.addView(B2.t(ctx, "صفة صلاة الكسوف، وعدد الركعات والركوعات، وما يُقال فيها، وآدابها (الصدقة والذكر والدعاء) — كلها مسائل شرعية محتاجة مصدرًا معتمدًا. الشاشة ما بتكتبش صفة من عندها.", 11f, B2.MUTED).apply {
            setPadding(0, B2.dp(ctx, 4), 0, 0)
        })
        rCard.addView(B2.t(ctx, "المحتوى لم يُوثَّق بعد", 11f, B2.GOLD_INK, bold = true).apply { setPadding(0, B2.dp(ctx, 4), 0, 0) })

        col.addView(B2.section(ctx, "سجل صلاة الكسوف", onDark = true))
        val sCard = B2.card(ctx, 12, 10, 14)
        col.addView(sCard)
        sCard.addView(B2.t(ctx, "سجّلت " + PK.n(ctx, done.size) + " صلاة", 13f, B2.INK, bold = true))
        sCard.addView(B2.button(ctx, "سجلت الصلاة") {
            PK.addRow(ctx, "eclipse", org.json.JSONObject()
                .put("d", LocalDate.now().toString())
                .put("t", System.currentTimeMillis()))
            try { com.daftari.app.tools.T.logAction(ctx, "eclipse") } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
            Toast.makeText(ctx, "اتسجّلت", Toast.LENGTH_SHORT).show()
            build()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
        })
        for (r in done.takeLast(5).reversed()) {
            sCard.addView(B2.row(ctx, GlyphKind.CHECK, r.optString("d"), PK.time(ctx, r.optLong("t", 0L))))
        }

        col.addView(B2.note(ctx, "موعد الكسوف ما بيتحسبش فلكيًا هنا — توقّع الكسوف يحتاج مكتبة فلكية متخصصة، والموعد الرسمي هو المرجع. التنبيه اللي بتضيفه إشعار حقيقي في مهامك."))
    }

    private fun hm(mins: Int): String {
        val m = ((mins % 1440) + 1440) % 1440
        return PK.ns(ctx0, String.format(java.util.Locale.ROOT, "%02d:%02d", m / 60, m % 60))
    }

    private fun ask() {
        val ctx = ctx0
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(B2.dp(ctx, 18), B2.dp(ctx, 8), B2.dp(ctx, 18), 0)
        }
        val date = EditText(ctx).apply { hint = "التاريخ 2026-12-20"; textSize = 15f }
        val time = EditText(ctx).apply { hint = "الوقت 24 ساعة 10:30"; textSize = 15f }
        val before = EditText(ctx).apply { hint = "تنبيه قبلها بكام دقيقة (30)"; textSize = 15f }
        box.addView(date); box.addView(time); box.addView(before)
        AlertDialog.Builder(ctx).setTitle("موعد صلاة الكسوف").setView(box)
            .setPositiveButton("احفظ") { _, _ ->
                val parsed = try { LocalDate.parse(U.latin(date.text.toString().trim())) } catch (e: Throwable) { null }
                if (parsed == null) {
                    Toast.makeText(ctx, "التاريخ بصيغة 2026-12-20", Toast.LENGTH_LONG).show()
                    return@setPositiveButton
                }
                val tt = U.latin(time.text.toString().trim()).split(":", "٫", ".")
                val h = tt.getOrNull(0)?.toIntOrNull()
                val mi = tt.getOrNull(1)?.toIntOrNull()
                if (tt.size != 2 || h == null || mi == null || h !in 0..23 || mi !in 0..59) {
                    Toast.makeText(ctx, "الوقت بصيغة 24 ساعة (10:30)", Toast.LENGTH_LONG).show()
                    return@setPositiveButton
                }
                val beforeMin = (U.parseInt(before.text.toString()) ?: 30).coerceIn(0, 180)
                val at = h * 60 + mi
                PK.addRow(ctx, "eclipse_plan", org.json.JSONObject()
                    .put("d", parsed.toString()).put("at", at).put("before", beforeMin))
                val remindMin = (at - beforeMin).coerceAtLeast(0)
                TodoStore.add(ctx, Todo("ecl" + System.currentTimeMillis().toString(36),
                    "صلاة الكسوف — قبلها " + beforeMin + " دقيقة", parsed.toString(), remindMin, 2, false, LocalDate.now().toString()))
                try { AdhanScheduler.scheduleTodos(ctx) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
                Toast.makeText(ctx, "التنبيه اتجدول", Toast.LENGTH_SHORT).show()
                build()
            }
            .setNegativeButton("إلغاء", null).show()
    }
}
