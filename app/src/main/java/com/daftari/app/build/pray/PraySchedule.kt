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
 * ITM-0391 — تنظيم الصلاة مع الدراسة أو العمل.
 *
 * بتدخل ارتباطاتك (محاضرة · دوام · مشوار) بأوقاتها، والشاشة بتحسب **أنسب نافذة فاضية جوّه
 * وقت كل صلاة** بقاعدة ثابتة ومعلنة: أطول مقطع متصل مش متعارض مع أي ارتباط، ولو مفيش
 * تقول كده صريح. وفيها زرار تنبيه قبل نهاية الوقت، بيتكتب في مهام التطبيق نفسها
 * (`TodoStore` + `AdhanScheduler.scheduleTodos`) فيوصل كإشعار حقيقي مش وعد.
 *
 * مفيش حكم شرعي هنا: الشاشة بتوفّق أوقات. اللي بيقول الصلاة في وقتها إيه هو المصدر،
 * والشاشة ما بتفتيش فيه.
 */
class PraySchedule : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: android.content.Context

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sc = B2.screen(ctx0, "صلاتي مع الدراسة والعمل", "ارتباطاتك، وأنسب نافذة لكل صلاة")
        col = sc.col
        build()
        return sc.root
    }

    /** المقاطع الفاضية جوّه نافذة الصلاة، مرتّبة من الأطول. */
    private fun freeGaps(ctx: android.content.Context, startMin: Int, endMin: Int): List<Pair<Int, Int>> {
        val busy = PK.rows(ctx, "commit").map {
            val a = it.optInt("from", 0)
            val b = it.optInt("to", 0)
            if (b > a) a to b else a to (a + 60)
        }
        // الحساب نفسه في `PK.gaps` — دالة نقية بتتفحص لوحدها.
        return PrayMath.gaps(busy, startMin, endMin)
    }

    private fun hm(mins: Int): String {
        val m = ((mins % 1440) + 1440) % 1440
        return PK.ns(ctx0, String.format(java.util.Locale.ROOT, "%02d:%02d", m / 60, m % 60))
    }

    private fun build() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        col.addView(B2.t(ctx, "صلاتي مع الدراسة والعمل", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "ارتباطاتك، وأنسب نافذة لكل صلاة", 11f, B2.SUB, center = true))
        col.addView(B2.t(ctx, B2.dateLine(ctx), 11f, B2.SUB, center = true))

        // ارتباطات اليوم
        col.addView(B2.section(ctx, "ارتباطاتك", PK.n(ctx, PK.rows(ctx, "commit").size) + " ارتباط", onDark = true))
        val cCard = B2.card(ctx, 12, 10, 14)
        col.addView(cCard)
        val commits = PK.rows(ctx, "commit")
        if (commits.isEmpty()) {
            cCard.addView(B2.t(ctx, "مفيش ارتباطات مسجّلة — ضيف محاضرة أو دوام، والشاشة تحسب النوافذ.", 12f, B2.MUTED))
        } else {
            for (o in commits) {
                val r = B2.row(ctx, GlyphKind.CLOCK, o.optString("name", "ارتباط"),
                    hm(o.optInt("from", 0)) + " — " + hm(o.optInt("to", 0)))
                r.setOnClickListener {
                    AlertDialog.Builder(ctx).setMessage("تحذف «" + o.optString("name") + "»؟")
                        .setPositiveButton("احذف") { _, _ -> PK.dropRow(ctx, "commit", o.optString("id")); build() }
                        .setNegativeButton("رجوع", null).show()
                }
                cCard.addView(r)
                PK.hr(ctx, cCard, 2, 2)
            }
        }
        cCard.addView(B2.button(ctx, "ضيف ارتباط", primary = false) { askCommit() }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
        })

        // أنسب نافذة لكل صلاة
        col.addView(B2.section(ctx, "أنسب نافذة لكل صلاة", onDark = true))
        val today = LocalDate.now()
        val nowMs = System.currentTimeMillis()
        for (p in PK.FIVE) {
            val w = PK.window(ctx, p, today) ?: continue
            val startMin = PK.minutes(ctx, w.first)
            val endMin = PK.minutes(ctx, w.second)
            val gaps = freeGaps(ctx, startMin, endMin)
            val card = B2.card(ctx, 12, 12, 14)
            col.addView(card)
            val head = PK.hrow(ctx)
            head.addView(B2.t(ctx, p, 16f, B2.INK, bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            head.addView(B2.chipView(ctx, hm(startMin) + " — " + hm(endMin), true))
            card.addView(head)
            if (gaps.isEmpty()) {
                card.addView(B2.t(ctx, "مفيش نافذة فاضية 10 دقايق أو أكتر جوّه الوقت — انقل ارتباط أو قصّره.", 11.5f, B2.GOLD_INK).apply {
                    setPadding(0, B2.dp(ctx, 6), 0, 0)
                })
            } else {
                val best = gaps.first()
                card.addView(B2.t(ctx, "الأنسب: " + hm(best.first) + " — " + hm(best.second) +
                    "  (" + PK.dur(ctx, best.second - best.first) + ")", 13f, B2.INK, bold = true).apply {
                    setPadding(0, B2.dp(ctx, 6), 0, 0)
                })
                if (gaps.size > 1) {
                    val rest = gaps.drop(1).take(2).joinToString(" · ") { hm(it.first) + "–" + hm(it.second) }
                    card.addView(B2.t(ctx, "بدايل: " + rest, 10.5f, B2.MUTED))
                }
            }
            val remaining = ((w.second - nowMs) / 60000L).toInt()
            if (w.second > nowMs) {
                card.addView(B2.t(ctx, "باقي " + PK.dur(ctx, remaining) + " على خروج الوقت", 10.5f, B2.MUTED).apply {
                    setPadding(0, B2.dp(ctx, 4), 0, 0)
                })
                card.addView(B2.button(ctx, "نبّهني قبل النهاية بـ20 دقيقة", primary = false) {
                    remind(p, w.second - 20 * 60_000L)
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        topMargin = B2.dp(ctx, 8)
                    }
                })
            } else {
                card.addView(B2.t(ctx, "خرج وقت " + p + " النهارده", 10.5f, B2.MUTED).apply {
                    setPadding(0, B2.dp(ctx, 4), 0, 0)
                })
            }
        }

        col.addView(B2.note(ctx, "القاعدة المعلنة: أنسب نافذة = أطول مقطع متصل جوّه وقت الصلاة ما بيتعارضش مع أي ارتباط مسجّل، وبحد أدنى 10 دقايق. الشاشة توفيق أوقات، مش فتوى."))
    }

    private fun askCommit() {
        val ctx = ctx0
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(B2.dp(ctx, 18), B2.dp(ctx, 8), B2.dp(ctx, 18), 0)
        }
        val name = EditText(ctx).apply { hint = "الاسم (محاضرة، دوام…)"; textSize = 15f }
        val from = EditText(ctx).apply { hint = "من — 24 ساعة مثل 09:00"; textSize = 15f }
        val to = EditText(ctx).apply { hint = "إلى — 24 ساعة مثل 11:00"; textSize = 15f }
        box.addView(name); box.addView(from); box.addView(to)
        AlertDialog.Builder(ctx).setTitle("ارتباط جديد").setView(box)
            .setPositiveButton("حفظ") { _, _ ->
                val a = parseHm(from.text.toString())
                val b = parseHm(to.text.toString())
                if (a == null || b == null || b <= a) {
                    Toast.makeText(ctx, "الوقت بصيغة 24 ساعة، والنهاية بعد البداية", Toast.LENGTH_LONG).show()
                    return@setPositiveButton
                }
                PK.addRow(ctx, "commit", org.json.JSONObject()
                    .put("name", name.text.toString().trim().ifBlank { "ارتباط" })
                    .put("from", a).put("to", b))
                build()
            }
            .setNegativeButton("إلغاء", null).show()
    }

    private fun parseHm(s: String): Int? {
        val t = com.daftari.app.U.latin(s.trim())
        val parts = t.split(":", ".", ".")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    /** تنبيه حقيقي: مهمة في مخزن مهام التطبيق، والجدولة بتاعت الأذان هي اللي بتشغّلها. */
    private fun remind(prayer: String, atMs: Long) {
        val ctx = ctx0
        if (atMs <= System.currentTimeMillis()) {
            Toast.makeText(ctx, "الوقت ده فات — التنبيه لازم يكون قبل النهاية", Toast.LENGTH_LONG).show()
            return
        }
        val cal = java.util.Calendar.getInstance()
        cal.timeInMillis = atMs
        val date = LocalDate.of(cal.get(java.util.Calendar.YEAR), cal.get(java.util.Calendar.MONTH) + 1, cal.get(java.util.Calendar.DAY_OF_MONTH))
        val dueMin = cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE)
        val id = "sched" + System.currentTimeMillis().toString(36)
        TodoStore.add(ctx, Todo(id, "قبل نهاية وقت " + prayer + " بـ20 دقيقة", date.toString(), dueMin, 2, false, LocalDate.now().toString()))
        try { AdhanScheduler.scheduleTodos(ctx) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        Toast.makeText(ctx, "التنبيه اتكتب في مهامك الساعة " + PK.time(ctx, atMs), Toast.LENGTH_LONG).show()
        build()
    }
}
