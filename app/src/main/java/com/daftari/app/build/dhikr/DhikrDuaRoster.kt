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
import java.time.LocalDate

/**
 * DHIKR-11 — دفتر الدعاء بظهر الغيب.
 *
 * **اللي بيعمله:** قائمة أشخاص تدعي لهم وهم غايبين، والشاشة **بتلف عليهم يوميًا**:
 * كل يوم بيطلعلك شخص واحد بالدور، وتعلّم إنك دعيت له النهاردة، وبتشوف آخر مرة دعيت لكل واحد.
 * الدور محسوب من التاريخ (`LocalDate.toEpochDay`) فمش عشوائي ومش محتاج مؤقّت شغال.
 *
 * **قاعدة المحتوى:** **مفيش ولا نص دعاء في الشاشة.** الدعاء اللي بتقوله إنت، والشاشة بتسجّل
 * إنك دعيت ومين. أي دعاء مقترح لازم ييجي من `library2/adhkar.json` بمصدره — وده باب الأذكار
 * مش هنا. عشان كده مفيش «دعاء اليوم» جاهز ولا فضل مكتوب.
 *
 * **المخزن:** `DK` بادئة `d_` — `dua_people`: `{id, name, note}` · `dua_log`: `{id, d, pid}`.
 */
class DhikrDuaRoster : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: android.content.Context

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sc = B2.screen(ctx0, "دفتر الدعاء بظهر الغيب", "قائمة تدور عليها كل يوم")
        col = sc.col
        build()
        return sc.root
    }

    private fun todayKey(): String = LocalDate.now().toString()

    private fun build() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        col.addView(B2.t(ctx, "دفتر الدعاء بظهر الغيب", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "قائمة تدور عليها كل يوم", 11f, B2.SUB, center = true))

        val people = DK.rows(ctx, "dua_people")
        val log = DK.rows(ctx, "dua_log")
        val today = todayKey()
        val doneToday = log.filter { it.optString("d") == today }.map { it.optString("pid") }.toSet()

        if (people.isEmpty()) {
            val e = B2.card(ctx, 12, 14, 14)
            col.addView(e)
            e.addView(B2.t(ctx, "مفيش حد في القائمة", 13f, B2.INK, bold = true, center = true))
            e.addView(B2.t(ctx, "ضيف اسم واحد على الأقل، والشاشة تلف عليه يوم بيوم.", 11f, B2.MUTED, center = true))
        } else {
            // الدور اليومي: تاريخ اليوم مقسوم على عدد الأشخاص — ثابت طول اليوم، وبيتغيّر بكرة.
            val day = LocalDate.now().toEpochDay()
            val idx = (((day % people.size) + people.size) % people.size).toInt()
            val person = people[idx]
            val pid = person.optString("id")
            val name = person.optString("name")

            val card = B2.card(ctx, 12, 14, 14)
            col.addView(card)
            card.addView(B2.t(ctx, "النهاردة", 11f, B2.MUTED, center = true))
            card.addView(B2.t(ctx, name, 24f, B2.INK, bold = true, center = true))
            if (person.optString("note").isNotBlank()) {
                card.addView(B2.t(ctx, person.optString("note"), 11f, B2.MUTED, center = true))
            }
            card.addView(B2.t(ctx, "الدور " + DK.n(ctx, idx + 1) + " من " + DK.n(ctx, people.size), 10f, B2.MUTED, center = true))

            if (pid in doneToday) {
                card.addView(B2.t(ctx, "✓ علّمت إنك دعيت له النهاردة", 12f, B2.INK, bold = true, center = true).apply {
                    setPadding(0, B2.dp(ctx, 8), 0, 0)
                })
            } else {
                card.addView(B2.button(ctx, "دعيت له النهاردة") {
                    DK.addRow(ctx, "dua_log", org.json.JSONObject().put("d", today).put("pid", pid))
                    build()
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        topMargin = B2.dp(ctx, 10)
                    }
                })
            }
        }

        // آخر 7 أيام: هل علّمت ولا لأ — الحقيقة من السجل، مش من عدّاد.
        // 24 ديسمبر 2026 — لقطة streamC4: GOLD_INK على الكحلي = 2٫48:1.
        col.addView(B2.section(ctx, "آخر " + com.daftari.app.U.digits("7") + " أيام",
            ink = B2.GOLD_ON_DARK))
        val week = B2.card(ctx, 12, 10, 13)
        col.addView(week)
        for (off in 0..6) {
            val d = LocalDate.now().minusDays(off.toLong())
            val key = d.toString()
            val n = log.count { it.optString("d") == key }
            val label = when (off) {
                0 -> "النهاردة"
                1 -> "أمس"
                else -> U.gregorian(d, false)
            }
            week.addView(B2.row(ctx, GlyphKind.CHECK, label,
                if (n > 0) "دعيت لـ" + DK.n(ctx, n) else "مفيش",
                chip = if (n > 0) "✓" else "", chipDark = n > 0))
        }

        if (people.isNotEmpty()) {
            col.addView(B2.section(ctx, "القائمة", DK.n(ctx, people.size)))
            for (p in people) {
                val id = p.optString("id")
                val last = log.filter { it.optString("pid") == id }.map { it.optString("d") }.maxOrNull()
                val card = B2.card(ctx, 12, 10, 13)
                col.addView(card)
                card.addView(B2.t(ctx, p.optString("name"), 15f, B2.INK, bold = true))
                card.addView(B2.t(ctx,
                    if (last == null) "لسه ما علّمتش ولا مرة" else "آخر مرة: " + last,
                    10.5f, B2.MUTED))
                card.setOnLongClickListener {
                    AlertDialog.Builder(ctx).setMessage("تحذف «" + p.optString("name") + "» من القائمة؟")
                        .setPositiveButton("احذف") { _, _ -> DK.dropRow(ctx, "dua_people", id); build() }
                        .setNegativeButton("رجوع", null).show()
                    true
                }
            }
        }

        col.addView(B2.button(ctx, "ضيف شخص") { addPerson() }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 10)
            }
        })

        col.addView(B2.note(ctx, "الدور بيتغيّر كل يوم لوحده من التاريخ — مفيش عشوائية ومفيش مؤقّت لازم يشتغل. اضغط طويل على أي اسم لحذفه."))
        col.addView(B2.note(ctx, "مفيش نص دعاء مكتوب في الشاشة: إنت اللي بتدعي، والشاشة بتسجّل مين وإمتى. أي دعاء جاهز لازم ييجي بمصدره من باب الأذكار."))
    }

    private fun addPerson() {
        val ctx = ctx0
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(B2.dp(ctx, 18), B2.dp(ctx, 8), B2.dp(ctx, 18), 0)
        }
        val name = EditText(ctx).apply { hint = "الاسم"; textSize = 15f }
        val note = EditText(ctx).apply { hint = "ملاحظة (اختياري)"; textSize = 15f }
        box.addView(name)
        box.addView(note)
        AlertDialog.Builder(ctx).setTitle("شخص جديد").setView(box)
            .setPositiveButton("حفظ") { _, _ ->
                val n = name.text.toString().trim()
                if (n.isBlank()) { Toast.makeText(ctx, "اكتب الاسم", Toast.LENGTH_SHORT).show(); return@setPositiveButton }
                DK.addRow(ctx, "dua_people", org.json.JSONObject().put("name", n).put("note", note.text.toString().trim()))
                build()
            }
            .setNegativeButton("إلغاء", null).show()
    }
}
