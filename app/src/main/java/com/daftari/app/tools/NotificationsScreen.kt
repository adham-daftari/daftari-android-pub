package com.daftari.app.tools

import android.content.Context
import android.widget.LinearLayout
import com.daftari.app.CrashGuard
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.ui.design.Ui
import java.io.File

/**
 * وحدة «الإشعارات»: حالة التنبيهات كما هي على جهازك الآن، وأزرار تفتح إعداداتها،
 * وآخر الأحداث المسجّلة محليًا (سجل التطبيق نفسه). مفيش أي إرسال لأي مكان.
 */
class NotificationsScreen : ToolScreen() {
    override val screenTitle = "الإشعارات"

    override fun render(ctx: Context, col: LinearLayout) {
        this.col = col
        val p = Prefs(ctx)
        val ar = p.arabicDigits

        val st = Ui.card(ctx, true)
        st.addView(Ui.heading(ctx, "الحالة الآن"))
        val granted = if (android.os.Build.VERSION.SDK_INT >= 33)
            ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED
        else true
        st.addView(Ui.body(ctx, if (granted) "إذن الإشعارات: ممنوح" else "إذن الإشعارات: غير ممنوح — الإشعارات لن تظهر حتى تسمح بها من إعدادات التطبيق.", 15f))
        st.addView(Ui.body(ctx, "تذكير قبل الأذان: " + if (p.preReminderMin <= 0) "مغلق" else com.daftari.app.ArCount.count(p.preReminderMin.toLong(), "دقيقة", "دقيقتين", "دقائق", "دقيقة", ar), 14f))
        // المدى «٢٣:٠٠ — ٠٤:٠٠» بيتقلب في RTL لأنه سلسلة أرقام+شرطة. العزل بيخلّيه LTR زي ما اتكتب.
        st.addView(Ui.body(ctx, "ساعات الهدوء: " + U.isolate(U.digits(String.format(java.util.Locale.ROOT, "%02d:%02d", p.quietFrom / 60, p.quietFrom % 60), ar) + " — " + U.digits(String.format(java.util.Locale.ROOT, "%02d:%02d", p.quietTo / 60, p.quietTo % 60), ar)), 14f))
        st.addView(Ui.body(ctx, "تذكير الجمعة: " + if (p.jumuahOn) "مفعّل" else "مغلق", 14f))
        st.addView(Ui.body(ctx, "تذكير صيام الاثنين والخميس: " + if (p.fastOn) "مفعّل" else "مغلق", 14f))
        st.addView(Ui.body(ctx, "تذكير الجماعة: " + if (p.jamaahOn) "مفعّل" else "مغلق", 14f))
        st.addView(Ui.body(ctx, "تذكير أذكار الصباح: " + if (p.morningRem < 0) "مغلق" else U.digits(String.format(java.util.Locale.ROOT, "%02d:%02d", p.morningRem / 60, p.morningRem % 60), ar), 14f))
        st.addView(Ui.body(ctx, "تذكير أذكار المساء: " + if (p.eveningRem < 0) "مغلق" else U.digits(String.format(java.util.Locale.ROOT, "%02d:%02d", p.eveningRem / 60, p.eveningRem % 60), ar), 14f))
        col.addView(st)

        val open = Ui.card(ctx)
        open.addView(Ui.heading(ctx, "تعديل"))
        open.addView(Ui.button(ctx, "تذكيرات الصلاة (الإقامة والكتم والذكر والجمعة)") { go(com.daftari.app.prayer.PrayerPlusFragment()) })
        open.addView(Ui.button(ctx, "أصوات الأذان والمؤذنين") { go(com.daftari.app.prayer.AdhanSettingsFragment()) })
        open.addView(Ui.button(ctx, "إعدادات تذكير أذكار الصباح والمساء") { go(com.daftari.app.ui.misc.AdhkarSettingsScreen()) })
        col.addView(open)

        val log = Ui.card(ctx)
        log.addView(Ui.heading(ctx, "آخر أحداث الإشعارات على جهازك"))
        log.addView(Ui.muted(ctx, "سجل محلي بيكتبه التطبيق نفسه، بلا إرسال لأي مكان، وبيتحدّث كل مرة يشتغل فيها إشعار."))
        try {
            val f = File(ctx.filesDir, "events.log")
            if (f.exists() && f.length() > 0) {
                // **نفس الصيغة في الشاشتين.** كان هنا بيقطع السطر بنفسه ويعرض الوسم الخام
                // (`adhan` · `alarm` · `heal`)، و`PrivacyScreen` بيمرّره على `humanEvent` —
                // فنفس الحدث بيتقري بشكلين حسب الشاشة اللي فتحتها.
                val lines = f.readLines().takeLast(15).reversed()
                for (l in lines) log.addView(Ui.body(ctx, humanEvent(l), 13f))
            } else log.addView(Ui.muted(ctx, "لا أحداث مسجّلة بعد."))
        } catch (e: Throwable) { CrashGuard.log(e); log.addView(Ui.muted(ctx, "تعذّر قراءة السجل.")) }
        col.addView(log)
    }

    private fun go(f: androidx.fragment.app.Fragment) {
        try { parentFragmentManager.beginTransaction().replace(com.daftari.app.R.id.container, f).addToBackStack("unit").commit() }
        catch (e: Throwable) { CrashGuard.log(e) }
    }
}
