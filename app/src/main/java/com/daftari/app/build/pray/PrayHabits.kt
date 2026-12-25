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
import com.daftari.app.data.Todo
import com.daftari.app.data.TodoStore
import com.daftari.app.prayer.AdhanScheduler
import java.time.LocalDate

/**
 * ITM-0537 — عادة صغيرة مربوطة بصلاة أو ذكر ثابت.
 *
 * العادة بتتخزّن بمرساة (`anchor`) = اسم صلاة أو «ذكر»، وبإزاحة بالدقايق بعد المرساة،
 * فالشاشة بتحسب وقتها من محرك الأذان نفسه كل يوم — مش من ساعة مكتوبة.
 * التتبع مرن: `أيام سماح` بتسمح بغياب محدود من غير ما السلسلة تتكسر، والعدد محسوب
 * من السجل، مش من تقدير.
 *
 * التنبيه اللي بتضيفه الشاشة بيتكتب مهمة في مخزن مهام التطبيق، والجدولة بتاعت الأذان
 * هي اللي بترفع الإشعار — يعني تنبيه حقيقي، مش زرار بلا أثر.
 */
class PrayHabits : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: android.content.Context

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sc = B2.screen(ctx0, "عادة مربوطة بصلاة", "عادة صغيرة وقتها بيجي مع الصلاة")
        col = sc.col
        build()
        return sc.root
    }

    private fun anchorMinutes(ctx: android.content.Context, anchor: String, offset: Int): Int? {
        val today = LocalDate.now()
        if (anchor == "ذكر") return null
        val w = PK.window(ctx, anchor, today) ?: return null
        return PK.minutes(ctx, w.first) + offset
    }

    private fun done(ctx: android.content.Context, id: String, d: LocalDate): Boolean =
        PK.rows(ctx, "habitlog").any { it.optString("d") == d.toString() && it.optString("hid") == id }

    /** سلسلة الأيام: بتعدّ الأيام المنجزة ورا بعض، وبتسمح بـ`grace` غياب قبل ما تتكسر. */
    private fun streak(ctx: android.content.Context, id: String, grace: Int): Int {
        // الحساب في `PK.streakDays` — دالة نقية بتاخد مجموعة الأيام.
        val logged = PK.rows(ctx, "habitlog").filter { it.optString("hid") == id }.map { it.optString("d") }.toSet()
        return PrayMath.streakDays(logged, LocalDate.now(), grace)
    }

    private fun build() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        col.addView(B2.t(ctx, "عادة مربوطة بصلاة", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "عادة صغيرة وقتها بيجي مع الصلاة", 11f, B2.SUB, center = true))
        col.addView(B2.t(ctx, B2.dateLine(ctx), 11f, B2.SUB, center = true))

        val today = LocalDate.now()
        val habits = PK.rows(ctx, "habit")
        col.addView(B2.section(ctx, "عاداتك", PK.n(ctx, habits.size, onDark = true)))
        if (habits.isEmpty()) {
            val e = B2.card(ctx, 12, 16, 14)
            col.addView(e)
            e.addView(B2.t(ctx, "مفيش عادة مسجّلة بعد", 15f, B2.INK, bold = true, center = true).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            })
            e.addView(B2.t(ctx, "ابدأ من قالب جاهز تحت، أو اكتب عادتك بنفسك.", 11.5f, B2.MUTED, center = true).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            })
        }
        for (h in habits) {
            val id = h.optString("id")
            val anchor = h.optString("anchor", "الفجر")
            val offset = h.optInt("off", 0)
            val grace = h.optInt("grace", 0)
            val mins = anchorMinutes(ctx, anchor, offset)
            val isDone = done(ctx, id, today)
            val card = B2.card(ctx, 12, 12, 14)
            col.addView(card)
            val head = PK.hrow(ctx)
            head.addView(B2.t(ctx, h.optString("name", "عادة"), 16f, B2.INK, bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            head.addView(B2.chipView(ctx, if (isDone) "✓ اتعملت" else "مستنية", isDone))
            card.addView(head)
            val when_ = if (mins == null) "مرتبطة بذكر — إنت اللي بتحدد وقته"
            else "بعد " + anchor + " بـ" + PK.dur(ctx, offset) + " · حوالي " + PK.ns(ctx, String.format(java.util.Locale.ROOT, "%02d:%02d", (mins / 60) % 24, mins % 60))
            card.addView(B2.t(ctx, when_, 11.5f, B2.MUTED).apply { setPadding(0, B2.dp(ctx, 4), 0, 0) })
            card.addView(B2.t(ctx, "السلسلة: " + PK.n(ctx, streak(ctx, id, grace)) + " يوم · سماح " + PK.n(ctx, grace) + " يوم", 11.5f, B2.INK).apply {
                setPadding(0, B2.dp(ctx, 4), 0, 0)
            })
            val btns = PK.hrow(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = B2.dp(ctx, 8)
                }
            }
            val tog = B2.button(ctx, if (isDone) "شيل تسجيل النهارده" else "سجّل النهارده", primary = !isDone) {
                if (isDone) {
                    val r = PK.rows(ctx, "habitlog").firstOrNull { it.optString("d") == today.toString() && it.optString("hid") == id }
                    if (r != null) PK.dropRow(ctx, "habitlog", r.optString("id"))
                } else {
                    PK.addRow(ctx, "habitlog", org.json.JSONObject().put("d", today.toString()).put("hid", id))
                }
                build()
            }
            val rem = B2.button(ctx, "نبّهني اليوم", primary = false) {
                if (mins == null) {
                    Toast.makeText(ctx, "العادة دي مربوطة بذكر — مفيش وقت محسوب تنبّه عليه", Toast.LENGTH_LONG).show()
                } else {
                    val at = today.atStartOfDay().plusMinutes(mins.toLong()).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                    if (at <= System.currentTimeMillis()) {
                        Toast.makeText(ctx, "وقتها النهارده فات", Toast.LENGTH_LONG).show()
                    } else {
                        TodoStore.add(ctx, Todo("hb" + System.currentTimeMillis().toString(36), h.optString("name"),
                            today.toString(), mins, 1, false, today.toString()))
                        try { AdhanScheduler.scheduleTodos(ctx) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
                        Toast.makeText(ctx, "التنبيه اتكتب في مهامك", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            PK.addW(btns, tog, 1.2f, 0)
            PK.addW(btns, rem, 1f, 8)
            card.addView(btns)
            card.setOnLongClickListener {
                AlertDialog.Builder(ctx).setMessage("تحذف عادة «" + h.optString("name") + "»؟")
                    .setPositiveButton("احذف") { _, _ -> PK.dropRow(ctx, "habit", id); build() }
                    .setNegativeButton("رجوع", null).show()
                true
            }
        }

        col.addView(B2.section(ctx, "قوالب جاهزة", onDark = true))
        val tCard = B2.card(ctx, 12, 10, 14)
        col.addView(tCard)
        listOf(
            Triple("قراءة صفحة بعد الفجر", "الفجر", 20),
            Triple("مشي عشر دقايق بعد العصر", "العصر", 10),
            Triple("أذكار النوم", "العشاء", 180)
        ).forEach { (name, anchor, off) ->
            val r = B2.row(ctx, GlyphKind.PLUS, name, "بعد " + anchor + " بـ" + PK.dur(ctx, off))
            r.setOnClickListener {
                PK.addRow(ctx, "habit", org.json.JSONObject().put("name", name).put("anchor", anchor).put("off", off).put("grace", 1))
                build()
            }
            tCard.addView(r)
            PK.hr(ctx, tCard, 2, 2)
        }
        tCard.addView(B2.button(ctx, "عادة من عندي", primary = false) { ask() }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
        })

        col.addView(B2.note(ctx, "الوقت بيتحسب من مواقيت الصلاة المحسوبة على جهازك، فلو ظبّطت فروق الأذان أو المدينة العادة بتتحرك معاها. أيام السماح بتسمح بغياب من غير ما السلسلة تتكسر، والعدد من السجل."))
    }

    private fun ask() {
        val ctx = ctx0
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(B2.dp(ctx, 18), B2.dp(ctx, 8), B2.dp(ctx, 18), 0)
        }
        val name = EditText(ctx).apply { hint = "اسم العادة"; textSize = 15f }
        val off = EditText(ctx).apply { hint = "بعد الصلاة بكام دقيقة؟ (مثل 20)"; textSize = 15f }
        val grace = EditText(ctx).apply { hint = "أيام سماح (مثل 1)"; textSize = 15f }
        box.addView(name); box.addView(off); box.addView(grace)
        AlertDialog.Builder(ctx).setTitle("عادة جديدة").setView(box)
            .setPositiveButton("حفظ") { _, _ ->
                val n = name.text.toString().trim()
                if (n.isBlank()) {
                    Toast.makeText(ctx, "اكتب اسم العادة", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val o = com.daftari.app.U.parseInt(off.text.toString()) ?: 20
                val g = com.daftari.app.U.parseInt(grace.text.toString()) ?: 1
                PK.addRow(ctx, "habit", org.json.JSONObject()
                    .put("name", n).put("anchor", "الفجر").put("off", o).put("grace", g.coerceIn(0, 7)))
                build()
            }
            .setNegativeButton("إلغاء", null).show()
    }
}
