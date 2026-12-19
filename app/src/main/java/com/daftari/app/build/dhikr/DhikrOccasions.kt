package com.daftari.app.build.dhikr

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
import com.daftari.app.data.Prefs
import com.daftari.app.data.Todo
import com.daftari.app.data.TodoStore
import com.daftari.app.prayer.AdhanScheduler
import java.time.LocalDate

/**
 * ITM-0212 — مناسبات شخصية بالتاريخ الهجري (ميلاد · ذكرى · استحقاق دين · يوم الحول للزكاة)
 * بتذكير مسبق وتكرار سنوي بالهجري.
 *
 * **اللي بيشتغل فعلًا:** بتسجّل المناسبة بشهر ويوم هجريين، والشاشة بتحسب **التاريخ الميلادي
 * للنسخة الجاية** بالبحث في الأيام بالتقويم الهجري اللي التطبيق بيستخدمه (أم القرى + تصحيح
 * الهلال)، وبتقول باقي كام يوم، وبتكتب تذكيرًا حقيقيًا في مهام التطبيق قبل الموعد بعدد
 * أيام تختاره (`TodoStore` + `AdhanScheduler.scheduleTodos`).
 *
 * **التكرار سنوي بالهجري** بطبيعته: نفس (شهر، يوم) كل سنة، فالسنة الهجرية بتنقص ~١١ يومًا
 * عن الميلادية — وده اللي بيخلي التاريخ الميلادي بيتغيّر كل سنة.
 */
class DhikrOccasions : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: android.content.Context

    private val kinds = listOf("ميلاد", "ذكرى", "استحقاق دين", "حول الزكاة", "مناسبة")

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sc = B2.screen(ctx0, "مناسباتي الهجرية", "بتتكرر سنويًا بالهجري، وتنبّهك قبلها")
        col = sc.col
        build()
        return sc.root
    }

    /** أول يوم جاي يوافق (شهر، يوم) هجري. */
    private fun nextOf(hm: Int, hd: Int): LocalDate? {
        var d = LocalDate.now()
        for (i in 0 until 400) {
            val f = U.hijriFields(d)
            if (f.second == hm && f.third == hd) return d
            d = d.plusDays(1)
        }
        return null
    }

    private fun build() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        val prefs = Prefs(ctx)
        col.addView(B2.t(ctx, "مناسباتي الهجرية", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "بتتكرر سنويًا بالهجري، وتنبّهك قبلها", 11f, B2.SUB, center = true))

        val rows = DK.rows(ctx, "occ")
        col.addView(B2.section(ctx, "المناسبات", DK.n(ctx, rows.size)))
        if (rows.isEmpty()) {
            val e = B2.card(ctx, 12, 14, 14)
            col.addView(e)
            e.addView(B2.t(ctx, "مفيش مناسبة مسجّلة", 13f, B2.INK, bold = true, center = true).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            })
            e.addView(B2.t(ctx, "ضيف ميلاد أو ذكرى أو حول زكاة بتاريخ هجري، والشاشة تحسب الجاي.", 11f, B2.MUTED, center = true).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            })
        }
        for (r in rows) {
            val hm = r.optInt("hm", 1)
            val hd = r.optInt("hd", 1)
            val next = nextOf(hm, hd)
            val card = B2.card(ctx, 12, 10, 13)
            col.addView(card)
            val head = DK.hrow(ctx)
            head.addView(B2.t(ctx, r.optString("t", "مناسبة"), 15f, B2.INK, bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            head.addView(B2.chipView(ctx, r.optString("kind", "مناسبة"), false))
            card.addView(head)
            card.addView(B2.t(ctx, "هجري: " + DK.n(ctx, hd) + " / " + DK.n(ctx, hm), 11.5f, B2.MUTED).apply { setPadding(0, B2.dp(ctx, 4), 0, 0) })
            if (next != null) {
                val days = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(), next)
                card.addView(B2.t(ctx, (if (days == 0L) "النهارده" else "بعد " + DK.n(ctx, days.toInt()) + " يوم") +
                    " · " + U.gregorian(next, prefs.arabicDigits), 13f, B2.INK, bold = true).apply {
                    setPadding(0, B2.dp(ctx, 4), 0, 0)
                })
            }
            val btn = DK.hrow(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = B2.dp(ctx, 8)
                }
            }
            DK.addW(btn, B2.button(ctx, "نبّهني قبلها", primary = false) {
                if (next == null) { Toast.makeText(ctx, "تعذّر حساب الموعد", Toast.LENGTH_SHORT).show(); return@button }
                val before = r.optInt("before", 3)
                val at = next.minusDays(before.toLong())
                TodoStore.add(ctx, Todo("occ" + System.currentTimeMillis().toString(36),
                    r.optString("t") + " بعد " + DK.n(ctx, before) + " يوم", at.toString(), 9 * 60, 1, false, LocalDate.now().toString()))
                try { AdhanScheduler.scheduleTodos(ctx) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
                Toast.makeText(ctx, "التذكير اتجدول " + U.digits(at.toString(), prefs.arabicDigits) + " الساعة 9 ص", Toast.LENGTH_LONG).show()
            }, 1.2f, 0)
            DK.addW(btn, B2.button(ctx, "احذف", primary = false) {
                DK.dropRow(ctx, "occ", r.optString("id"))
                build()
            }, 1f, 8)
            card.addView(btn)
        }

        col.addView(B2.button(ctx, "ضيف مناسبة") { ask() }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 10)
            }
        })

        col.addView(B2.section(ctx, "التقويم المستخدم"))
        val cCard = B2.card(ctx, 12, 10, 14)
        col.addView(cCard)
        val (hy, hm, hd) = U.hijriFields(LocalDate.now())
        cCard.addView(B2.statRow(ctx, "النهارده هجريًا", U.hijri(LocalDate.now(), prefs.arabicDigits), big = true))
        cCard.addView(B2.t(ctx, "التقويم: أم القرى مع تصحيح الهلال اللي ظبّطته (" + DK.n(ctx, prefs.hijriOffset) + " يوم). التاريخ الميلادي للمناسبة بيتغيّر كل سنة لأن السنة الهجرية أقصر.", 10.5f, B2.MUTED))

        col.addView(B2.note(ctx, "التذكير مهمة في مخزن مهام التطبيق وبيتبعت بإشعار حقيقي. الشاشة ما بتحسبش أي حكم (حول الزكاة وغيره محتاج شرطه من مصدر)."))
    }

    private fun ask() {
        val ctx = ctx0
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(B2.dp(ctx, 18), B2.dp(ctx, 8), B2.dp(ctx, 18), 0)
        }
        val title = EditText(ctx).apply { hint = "اسم المناسبة"; textSize = 15f }
        val month = EditText(ctx).apply { hint = "الشهر الهجري 1-12"; textSize = 15f }
        val day = EditText(ctx).apply { hint = "اليوم 1-30"; textSize = 15f }
        val before = EditText(ctx).apply { hint = "تنبيه قبلها بكام يوم (3)"; textSize = 15f }
        box.addView(title); box.addView(month); box.addView(day); box.addView(before)
        AlertDialog.Builder(ctx).setTitle("مناسبة جديدة").setView(box)
            .setPositiveButton("حفظ") { _, _ ->
                val t = title.text.toString().trim()
                val m = U.parseInt(month.text.toString())
                val d = U.parseInt(day.text.toString())
                if (t.isBlank() || m == null || d == null || m !in 1..12 || d !in 1..30) {
                    Toast.makeText(ctx, "اكتب الاسم وشهر 1-12 ويوم 1-30", Toast.LENGTH_LONG).show()
                    return@setPositiveButton
                }
                DK.addRow(ctx, "occ", org.json.JSONObject()
                    .put("t", t).put("hm", m).put("hd", d).put("kind", kinds[0])
                    .put("before", (U.parseInt(before.text.toString()) ?: 3).coerceIn(0, 30)))
                build()
            }
            .setNegativeButton("إلغاء", null).show()
    }
}
