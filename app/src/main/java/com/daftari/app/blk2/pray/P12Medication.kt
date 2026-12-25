package com.daftari.app.blk2.pray

import android.app.AlertDialog
import android.os.Bundle
import android.view.Gravity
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
import com.daftari.app.prayer.AdhanScheduler
import com.daftari.app.prayer.AlarmGuard
import java.time.LocalDate
import java.time.LocalTime

/**
 * PRAY-12 — مذكّر الدواء مع الصيام.
 *
 * بيسجّل الدوا ووقته، **وبيجدول تنبيه فعلي لكل جرعة** (AlarmManager عبر [AdhanScheduler])،
 * وبيحسب الوقت الباقي على الجرعة الجاية من ساعة الجهاز، وبيعلّم لو النهارده يوم صيام مسجّل.
 *
 * اللي الشاشة ما بتعملهوش، ومكتوب عليها:
 *  - **مفيش سجل التزام:** مش بتسجّل إن الجرعة اتاخدت. تذكير، مش سجل.
 *  - **مفيش دقة دقيقة في وضع التوفير:** أندرويد بيأخّر التنبيه لحد ~١٥ دقيقة وقت الخمول.
 *
 * **مفيش حكم فقهي هنا:** هل الدوا يفطر ولا لأ مسألة شرعية — بتظهر بلاسهولدر «محتاج مصدر»،
 * ومش بفتي فيها.
 */
class P12Medication : Fragment() {

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val prefs = Prefs(ctx)
        val sc = B2.screen(ctx, "مذكّر الدواء مع الصيام", "الجرعات، والوقت الباقي، ويوم الصيام")
        val col = sc.col

        // القراءة بتهاجر صيغة v24 القديمة (name|time) لصيغة فيها هوية (id|name|time).
        val meds = AdhanScheduler.meds(ctx)
        val today = LocalDate.now().toString()
        val fasting = try { prefs.fastingDays().contains(today) } catch (e: Throwable) { false }

        val card = B2.card(ctx, 12, 14, 14)
        card.addView(B2.t(ctx, if (meds.isEmpty()) "مفيش دوا مسجّل"
            else U.digits(meds.size.toString()) + " جرعة مسجّلة", 14f, B2.INK, bold = true))
        card.addView(B2.t(ctx, "النهارده " + today + " · " + (if (fasting) "مسجّل يوم صيام" else "مش مسجّل يوم صيام"), 11f, B2.MUTED).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 4)
            }
        })
        col.addView(card)

        // الإذن الناقص بيوقف كل التنبيهات — بيتقال صريح، مش بيتساب يضيع في logcat.
        // نفس الحارس بتاع الأذان (`AlarmGuard`) مش نسخة تانية منه.
        if (AlarmGuard.blocked(ctx)) {
            val warn = B2.card(ctx, 12, 12, 12)
            warn.addView(B2.t(ctx, "التنبيهات الدقيقة مش مسموحة", 12.5f, B2.INK, bold = true))
            warn.addView(B2.t(ctx, "أندرويد مش سامح للتطبيق يجدول تنبيه في دقيقة محددة. من غير الإذن ده الجرعة ممكن ما تنبهش خالص.", 10.5f, B2.MUTED).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = B2.dp(ctx, 4)
                }
            })
            warn.addView(B2.button(ctx, "افتح إعدادات التنبيهات الدقيقة", primary = false) {
                try {
                    val i2 = AlarmGuard.requestIntent(ctx)
                    if (i2 != null) ctx.startActivity(i2)
                    else ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_SETTINGS))
                } catch (e: Throwable) {
                    com.daftari.app.CrashGuard.log(e)
                    try { ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_SETTINGS)) } catch (e2: Throwable) { com.daftari.app.CrashGuard.log(e2) }
                }
            })
            col.addView(warn)
        }

        col.addView(B2.section(ctx, "الجرعات", onDark = true))
        if (meds.isEmpty()) col.addView(B2.note(ctx, "ضيف الدوا ووقته تحت — الوقت بصيغة 24 ساعة (مثال: 08:30)."))
        for (m in meds) {
            val row = B2.row(ctx, GlyphKind.CLOCK, m.name,
                if (m.time.isBlank()) "بدون وقت — مش هيتنبّه" else "الساعة " + m.time,
                value = remaining(m.time))
            row.setOnLongClickListener {
                AlertDialog.Builder(ctx)
                    .setMessage("تحذف «" + m.name + "»؟ هيتشال تنبيهها كمان.")
                    .setPositiveButton("نعم") { _, _ ->
                        val rest = AdhanScheduler.meds(ctx).filterNot { it.id == m.id }
                        AdhanScheduler.saveMeds(ctx, rest)
                        AdhanScheduler.cancelMed(ctx, m.id)
                        recreate()
                    }
                    .setNegativeButton("لا", null).show()
                true
            }
            col.addView(row)
        }
        if (meds.isNotEmpty()) col.addView(B2.note(ctx, "ضغطة طويلة على الجرعة تحذفها."))

        col.addView(B2.section(ctx, "إضافة جرعة", onDark = true))
        val nameField = EditText(ctx).apply {
            hint = "اسم الدوا"
            textSize = 12f
            setTextColor(B2.INK)
            background = B2.round(ctx, B2.CARD_IN, 8)
            setPadding(B2.dp(ctx, 10), B2.dp(ctx, 8), B2.dp(ctx, 10), B2.dp(ctx, 8))
            gravity = Gravity.END
        }
        val timeField = EditText(ctx).apply {
            hint = "الوقت 24 ساعة"
            textSize = 12f
            setTextColor(B2.INK)
            background = B2.round(ctx, B2.CARD_IN, 8)
            setPadding(B2.dp(ctx, 10), B2.dp(ctx, 8), B2.dp(ctx, 10), B2.dp(ctx, 8))
            gravity = Gravity.END
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 6)
            }
        }
        col.addView(nameField)
        col.addView(timeField)
        col.addView(B2.button(ctx, "ضيف الجرعة").apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
            setOnClickListener {
                val name = nameField.text.toString().trim()
                if (name.isNotBlank()) {
                    val time = normalizeTime(timeField.text.toString().trim())
                    val all = AdhanScheduler.meds(ctx)
                    all.add(0, AdhanScheduler.MedRow(AdhanScheduler.newMedId(), name, time))
                    AdhanScheduler.saveMeds(ctx, all)
                    AdhanScheduler.scheduleMeds(ctx)
                    if (time.isNotBlank()) {
                        val target = try { LocalTime.parse(time) } catch (e: Throwable) { null }
                        if (target != null && !target.isAfter(LocalTime.now())) {
                            Toast.makeText(ctx, "الوقت ده فات النهارده — أول تنبيه بكره الساعة " + time, Toast.LENGTH_LONG).show()
                        }
                    }
                    recreate()
                }
            }
        })

        col.addView(B2.note(ctx, "التنبيه بيوصل في حدود 15 دقيقة في وضع توفير البطارية — أندرويد بيأخّر التنبيهات الدقيقة وقت الخمول. الشاشة تذكير مش سجل: مفيش تسجيل إن الجرعة اتاخدت."))

        col.addView(B2.section(ctx, "الحكم الشرعي", onDark = true))
        col.addView(B2.t(ctx, "محتاج مصدر", 12f, B2.INK, bold = true).apply {
            background = B2.round(ctx, B2.CARD_IN, 8)
            setPadding(B2.dp(ctx, 10), B2.dp(ctx, 10), B2.dp(ctx, 10), B2.dp(ctx, 10))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        col.addView(B2.note(ctx, "الوحدة ما بتقولش هل الدوا يفطر ولا لأ — دي مسألة شرعية محتاجة مصدر معتمد. اللي بتعمله: تذكير بالجرعة، وعلم إن النهارده صيام."))
        return sc.root
    }

    /** يقبل «8:5» و«08:05» ويرجّع «08:05»؛ وأي حاجة تانية ترجّع فراغ (بدون وقت). */
    private fun normalizeTime(t: String): String {
        if (t.isBlank()) return ""
        val p = t.split(":")
        if (p.size != 2) return ""
        val h = p[0].toIntOrNull() ?: return ""
        val m = p[1].toIntOrNull() ?: return ""
        if (h !in 0..23 || m !in 0..59) return ""
        return String.format(java.util.Locale.ROOT, "%02d:%02d", h, m)
    }

    /** الوقت الباقي على الجرعة من ساعة الجهاز — بيتحسب كل مرة الشاشة تترسم. */
    private fun remaining(time: String): String {
        if (!AdhanScheduler.validMedTime(time)) return "—"
        return try {
            val parts = time.split(":")
            val target = LocalTime.of(parts[0].toInt(), parts[1].toInt())
            val now = LocalTime.now()
            var minutes = java.time.Duration.between(now, target).toMinutes()
            if (minutes < 0) minutes += 24 * 60
            val h = minutes / 60
            val m = minutes % 60
            "باقي " + h + "س " + m + "د"
        } catch (e: Throwable) { "—" }
    }

    private fun recreate() {
        try { parentFragmentManager.beginTransaction().detach(this).attach(this).commit() } catch (e: Throwable) {}
    }
}
