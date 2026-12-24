package com.daftari.app.prayer

import android.content.Context
import android.widget.LinearLayout
import com.daftari.app.U
import com.daftari.app.tools.ToolScreen
import com.daftari.app.ui.design.Ui
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * PRAY-23 — شاشة حراسة الأذان (تشخيص).
 *
 * بتعرض لكل صلاة النهاردة: وقت الأذان · **ضرب ولا لأ** · **الصوت اشتغل ولا لأ** ·
 * **اتعوّض ولا لأ** · و«تمت» اللي بيمنع أي تعويض بعد كده.
 *
 * المصدر هو `AdhanGuard` — سجل بيتكتب من الريسيفر (ضرب) ومن الخدمة (اشتغل)،
 * مش تخمين ولا قراءة من لوج النظام.
 */
class AdhanGuardScreen : ToolScreen() {
    override val screenTitle = "حراسة الأذان"

    override fun render(ctx: Context, col: LinearLayout) {
        // ٢٤ ديسمبر ٢٠٢٦ — «بعد الـ15 دقيقة» → «بعد 15 دقيقة» (كتابة عربية سليمة: الـ مش قبل رقم).
        col.addView(Ui.muted(ctx, "كل أذان النهاردة: وقته، وضرب ولا لأ، والصوت اشتغل ولا لأ. لو المنبّه ضرب والنظام قتل الصوت، التطبيق بيعوّض مرة واحدة داخل 15 دقيقة ويكتب السبب. بعد 15 دقيقة مفيش صوت متأخر — تنبيه بس."))

        val zone = ZoneId.systemDefault()
        val today = LocalDate.now()
        var anyLate = 0

        for (prayer in PrayerEngine.FIVE) {
            val exp = AdhanGuard.expectedMs(ctx, prayer, today)
            val r = AdhanGuard.row(ctx, prayer, today)
            val fired = r?.optLong("fired", 0L) ?: 0L
            val played = r?.optLong("played", 0L) ?: 0L
            val done = r?.optLong("done", 0L) ?: 0L
            val comp = r?.optLong("comp", 0L) ?: 0L
            if (exp != null && System.currentTimeMillis() > exp && played == 0L && done == 0L) anyLate++

            val card = Ui.card(ctx, true)
            card.addView(Ui.heading(ctx, prayer + " · " + (if (exp == null) "—" else clock(exp, zone))))

            val state = when {
                exp == null -> "مفيش وقت محسوب — راجع المدينة وطريقة الحساب."
                played > 0L -> "الصوت اشتغل " + clock(played, zone)
                comp > 0L -> "اتعوّض " + clock(comp, zone) + " — " + (r?.optString("reason") ?: "")
                fired > 0L -> "المنبّه ضرب " + clock(fired, zone) + "، والصوت ماشتغلش"
                System.currentTimeMillis() < exp -> "لسه مجاش"
                else -> "مفيش أثر إنه ضرب"
            }
            card.addView(Ui.body(ctx, state, 15f))
            if (done > 0L) card.addView(Ui.muted(ctx, "علّمت «تمت» في " + clock(done, zone) + " — مفيش تعويض بعد كده."))

            if (done == 0L) {
                card.addView(Ui.buttonSecondary(ctx, "تمت") {
                    AdhanGuard.markDone(ctx, prayer, today)
                    draw()
                })
            }
            col.addView(card)
        }

        if (anyLate > 0) {
            col.addView(Ui.muted(ctx, "في " + U.digits(anyLate.toString()) + " صلاة عدّت من غير ما يبان إن صوتها اشتغل. لو ده اتكرر، التطبيق محتاج صلاحية «تشغيل في الخلفية» على الجهاز ده."))
        }
        col.addView(Ui.muted(ctx, "السجل بيتكتب من مسار الأذان نفسه: الريسيفر بيسجّل «ضرب»، والخدمة بتسجّل «اشتغل» بعد ما الصوت يبدأ فعلًا. مفيش رقم هنا من غير مصدر."))
    }

    private fun clock(ms: Long, z: ZoneId): String = try {
        val t = Instant.ofEpochMilli(ms).atZone(z).toLocalTime()
        U.digits(String.format(java.util.Locale.ROOT, "%02d:%02d", t.hour, t.minute))
    } catch (e: Throwable) { "—" }
}
