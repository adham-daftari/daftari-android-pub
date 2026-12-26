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
import com.daftari.app.prayer.AdhanScheduler

/**
 * DHIKR-04 — ١٢ نوع إشعار.
 *
 * **اللي بيشتغل فعلًا:** ١٢ نوعًا مسجّلين بمفتاح واسم، لكل واحد مفتاح تشغيل ووقت. الأنواع
 * اللي ليها جدولة موجودة في التطبيق بتتكتب في **نفس المفاتيح اللي الجدولة بتقراها**،
 * فبتشتغل فورًا:
 *  - «أذكار» → `Prefs.morningRem` و`eveningRem` (تذكير الصباح/المساء في `AdhanScheduler`).
 *  - «ورد» → `Prefs.kanzReminderMin` (تذكير ورد الكنز).
 *  - «حفظ» → `Prefs.hifzRem` (تذكير التحفيظ).
 *  - «صلاة» → تذكيرات الصلاة موجودة في `PrayerPlus` (مش محتاجة مفتاح هنا).
 *  والباقي (مراجعة · قراءة · مهام · مناسبات · مواعيد · أهداف · دروس · اختبارات) بيتحفظ
 *  وقته وحالته، و**الجدولة بتاعته لسه محتاجة طبقة إشعارات** — مكتوب على كل نوع حالته.
 *
 * **ليه ما بجدولش الباقي بنفسي:** الجدولة في التطبيق بتتم من `AdhanScheduler` لمفاتيح
 * معروفة، وأي نوع جديد محتاج مسار في `AdhanReceiver` (ملف مش بتاعي) — والباتش في مؤجَّل.
 */
/**
 * إنشاء الإشعار لأنواع الأذكار الجديدة + جدولتها.
 *
 * الجدولة من غير باتش: `PendingIntent` على `AdhanReceiver` نفسه بالمفاتيح العامة
 * (`EXTRA_PRAYER`/`EXTRA_KIND`) و`AlarmGuard.set` — نفس اللي الأذان بيستخدمه.
 * اللي محتاج باتش سطر واحد هو **استقبال** النوع في `AdhanReceiver` (مؤجَّل ٧):
 * من غيره الإشعار مش هيتعرض لأن الـreceiver بيرجع من غير ما يعرف النوع.
 */
object DhikrNotifs {

    /** الأنواع اللي بتمشي على جدولة الأذكار — مصدر واحد للشاشة وللجدولة. */
    val KINDS = listOf("review", "reading", "tasks", "occasions", "appointments", "goals", "lessons", "quizzes")

    /** الأنواع المفعّلة بوقتها — من نفس المفاتيح اللي الشاشة بتكتبها. */
    fun active(ctx: android.content.Context): List<Pair<String, Int>> =
        KINDS.filter { DK.b(ctx, "nt_on_" + it, false) }.map { it to DK.i(ctx, "nt_" + it, 8 * 60) }

    fun label(kind: String): String = when (kind) {
        "review" -> "وقت المراجعة"
        "reading" -> "وقت القراءة"
        "tasks" -> "وقت المهام"
        "occasions" -> "مناسبة قريبة"
        "appointments" -> "موعد"
        "goals" -> "هدف"
        "lessons" -> "درس"
        "quizzes" -> "اختبار"
        else -> "تذكير"
    }

    /** بيتنادى من `AdhanReceiver` (باتش). بيرجّع true لو النوع بتاعنا واتعرض. */
    fun handle(ctx: android.content.Context, kind: String, title: String): Boolean {
        val known = setOf("review", "reading", "tasks", "occasions", "appointments", "goals", "lessons", "quizzes")
        if (kind !in known) return false
        return try {
            // ساعات الهدوء: الإشعار ما بيتعرضش في الفترة الموقوفة. المصدر واحد مع مسار الصلاة
            // (`Prefs.quietFrom/quietTo`)، فمفيش سياسة تانية بتتخالف مع الأولى.
            if (!com.daftari.app.build.sys.SysBQuiet.allowed(ctx, "dhikr")) return true
            val nm = ctx.getSystemService(android.app.NotificationManager::class.java)
            val open = android.app.PendingIntent.getActivity(ctx, 71,
                android.content.Intent(ctx, com.daftari.app.MainActivity::class.java),
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE)
            val body = if (title.isBlank()) label(kind) else label(kind) + ": " + title
            val b = androidx.core.app.NotificationCompat.Builder(ctx, com.daftari.app.DaftariApp.CH_REMINDER)
                .setContentTitle(label(kind))
                .setContentText(body)
                .setSmallIcon(com.daftari.app.R.drawable.ic_adhkar)
                .setContentIntent(open).setAutoCancel(true)
            nm?.notify(770000 + (kind.hashCode() and 0xFFFF), b.build())
            true
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e); false }
    }

    /** جدولة الأنواع المفعّلة ٣ أيام قدام — من الكود بتاعنا، بلا باتش. */
    fun schedule(ctx: android.content.Context, kinds: List<Pair<String, Int>>) {
        val am = ctx.getSystemService(android.app.AlarmManager::class.java)
        val now = System.currentTimeMillis()
        for ((kind, mins) in kinds) {
            if (mins < 0) continue
            for (dayOff in 0..2) {
                val cal = java.util.Calendar.getInstance()
                cal.add(java.util.Calendar.DAY_OF_YEAR, dayOff)
                cal.set(java.util.Calendar.HOUR_OF_DAY, mins / 60)
                cal.set(java.util.Calendar.MINUTE, mins % 60)
                cal.set(java.util.Calendar.SECOND, 0)
                cal.set(java.util.Calendar.MILLISECOND, 0)
                if (cal.timeInMillis <= now) continue
                val i = android.content.Intent(ctx, com.daftari.app.prayer.AdhanReceiver::class.java).apply {
                    putExtra(com.daftari.app.prayer.AdhanScheduler.EXTRA_PRAYER, label(kind))
                    putExtra(com.daftari.app.prayer.AdhanScheduler.EXTRA_KIND, kind)
                }
                val pi = android.app.PendingIntent.getBroadcast(ctx, 810000 + (kind.hashCode() and 0xFF) * 10 + dayOff, i,
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE)
                try { com.daftari.app.prayer.AlarmGuard.set(ctx, am, cal.timeInMillis, pi, label(kind)) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
            }
        }
    }
}

class DhikrNotifTypes : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: android.content.Context

    /** [via]: مسار الجدولة — «صلاة» (AdhanScheduler) أو «أذكار» (DhikrNotifs.schedule). كل الأنواع بتتجدول. */
    private data class Kind(val key: String, val label: String, val via: String, val hint: String)

    private val kinds = listOf(
        Kind("prayer", "الصلاة", "صلاة", "تذكيرات الصلاة والإقامة في شاشة تذكيرات الصلاة"),
        Kind("adhkar", "الأذكار", "صلاة", "صباح/مساء — بيكتب في مفاتيح التذكير اليومي"),
        Kind("wird", "الورد", "صلاة", "ورد الكنز — مفتاح التذكير اليومي"),
        Kind("hifz", "الحفظ", "صلاة", "تذكير التحفيظ اليومي"),
        Kind("review", "المراجعة", "أذكار", "بيتجدول على مسار الأذكار، وبيتعرض من مستقبل الإشعارات"),
        Kind("reading", "القراءة", "أذكار", "بيتجدول على مسار الأذكار"),
        Kind("tasks", "المهام", "أذكار", "شاشة المهام ليها جدولتها هي كمان؛ النوع ده بيضيف تذكيرًا مستقلًا"),
        Kind("occasions", "المناسبات", "أذكار", "بيتولّد من شاشة المناسبات الهجرية، وبيتجدول هنا"),
        Kind("appointments", "المواعيد", "أذكار", "بيتجدول على مسار الأذكار"),
        Kind("goals", "الأهداف", "أذكار", "بيتجدول على مسار الأذكار"),
        Kind("lessons", "الدروس", "أذكار", "بيتجدول على مسار الأذكار"),
        Kind("quizzes", "الاختبارات", "أذكار", "بيتجدول على مسار الأذكار")
    )

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sc = B2.screen(ctx0, "أنواع الإشعارات", "12 نوعًا، كل واحد بوقته وحالته")
        col = sc.col
        build()
        return sc.root
    }

    private fun minutesOf(key: String): Int = DK.i(ctx0, "nt_" + key, 8 * 60)

    private fun onOf(key: String): Boolean = DK.b(ctx0, "nt_on_" + key, false)

    private fun applyToPrefs() {
        val prefs = Prefs(ctx0)
        if (onOf("adhkar")) {
            prefs.morningRem = minutesOf("adhkar")
            prefs.eveningRem = 18 * 60
        } else {
            prefs.morningRem = -1
            prefs.eveningRem = -1
        }
        if (onOf("wird")) prefs.kanzReminderMin = minutesOf("wird") else prefs.kanzReminderMin = -1
        if (onOf("hifz")) prefs.hifzRem = minutesOf("hifz") else prefs.hifzRem = -1
        try { AdhanScheduler.reschedule(ctx0) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        val active = kinds.filter { it.via == "أذكار" && onOf(it.key) }.map { it.key to minutesOf(it.key) }
        DhikrNotifs.schedule(ctx0, active)
    }

    private fun build() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        col.addView(B2.t(ctx, "أنواع الإشعارات", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "12 نوعًا، كل واحد بوقته وحالته", 11f, B2.SUB, center = true))

        // ٢٣ ديسمبر ٢٠٢٦ — «الصلاة» مش كنترول هنا: تذكيرات الصلاة والإقامة مالهاش مفتاح في
        // الشجرة بيتقرا من المكان ده (`nt_on_prayer`/`nt_prayer` كانوا بيتكتبوا ومحدش بيقراهم،
        // و`DhikrNotifs.active` بيمشي على `KINDS` اللي فيه ٨ أنواع بس). فالكنترول الميت اتشال،
        // والصف بقى بيوصّل لإعداداته الحقيقية في `PrayerPlus` — ١١ نوع بيتفعّلوا من هنا.
        val toggles = kinds.filter { it.key != "prayer" }
        val scheduledOn = toggles.count { onOf(it.key) }
        val card = B2.card(ctx, 12, 12, 14)
        col.addView(card)
        card.addView(B2.statRow(ctx, "أنواع مفعّلة وبتتجدول", DK.n(ctx, scheduledOn) + " من " + DK.n(ctx, toggles.size), big = true))
        card.addView(B2.t(ctx, "3 على جدولة الصلاة والأذان (أذكار · ورد · حفظ)، و8 على جدولة الأذكار. والنوع الـ12 (الصلاة) ليه إعداداته في «تذكيرات الصلاة».", 10.5f, B2.MUTED))

        col.addView(B2.section(ctx, "الأنواع", onDark = true))
        for (k in kinds) {
            val on = onOf(k.key)
            if (k.key == "prayer") {
                // صف عرض بيوصّل للمكان الحقيقي — مفيش مفتاح بيتحفظ هنا، فمفيش وعد فاضي.
                col.addView(B2.row(ctx, GlyphKind.BELL, k.label, k.hint, chevron = true,
                    onClick = {
                        try { com.daftari.app.tools.T.push(this, com.daftari.app.prayer.PrayerPlusFragment()) }
                        catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
                    }))
                col.addView(B2.t(ctx, "   " + k.hint, 10f, B2.MUTED).apply { setPadding(B2.dp(ctx, 16), 0, 0, B2.dp(ctx, 4)) })
                continue
            }
            val row = B2.row(ctx, GlyphKind.BELL, k.label,
                "جدولة " + k.via + " · " + hm(minutesOf(k.key)),
                toggle = on,
                chip = "جدولة " + k.via, chipDark = true)
            row.setOnClickListener {
                DK.setB(ctx, "nt_on_" + k.key, !on)
                applyToPrefs()
                build()
            }
            row.setOnLongClickListener {
                askTime(k)
                true
            }
            col.addView(row)
            col.addView(B2.t(ctx, "   " + k.hint, 10f, B2.MUTED).apply { setPadding(B2.dp(ctx, 16), 0, 0, B2.dp(ctx, 4)) })
        }
        col.addView(B2.note(ctx, "ضغطة بتشغّل/توقف، وضغطة طويلة بتغيّر الوقت. كل نوع بيتحفظ في مفاتيح الجدولة اللي مساره بيقراها، فالتغيير بيسري فورًا. صف «الصلاة» بيوصّل لإعدادات تذكير الصلاة نفسها."))
    }

    private fun hm(mins: Int): String {
        val m = ((mins % 1440) + 1440) % 1440
        return DK.ns(ctx0, String.format(java.util.Locale.ROOT, "%02d:%02d", m / 60, m % 60))
    }

    private fun askTime(k: Kind) {
        val ctx = ctx0
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(B2.dp(ctx, 18), B2.dp(ctx, 8), B2.dp(ctx, 18), 0)
        }
        val f = EditText(ctx).apply { hint = "الوقت 24 ساعة مثل 06:30"; setText(hm(minutesOf(k.key))); textSize = 15f }
        box.addView(f)
        AlertDialog.Builder(ctx).setTitle(k.label).setView(box)
            .setPositiveButton("حفظ") { _, _ ->
                val t = U.latin(f.text.toString().trim()).split(":", "٫", ".")
                val h = t.getOrNull(0)?.toIntOrNull()
                val mi = t.getOrNull(1)?.toIntOrNull()
                if (t.size != 2 || h == null || mi == null || h !in 0..23 || mi !in 0..59) {
                    Toast.makeText(ctx, "الوقت بصيغة 24 ساعة", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                DK.setI(ctx, "nt_" + k.key, h * 60 + mi)
                applyToPrefs()
                build()
            }
            .setNegativeButton("إلغاء", null).show()
    }
}
