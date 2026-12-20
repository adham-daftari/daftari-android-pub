package com.daftari.app.build.sys

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * ITM-0552 — شاشة تشخيص محلية اختيارية.
 *
 * بتعرض: زمن فتح الشاشة (من `onCreateView` لـ`onResume`)، الشاشة الحالية، عدد أخطاء الجلسة
 * من سجل الحارس، والذاكرة المتاحة. **مفيش إرسال تلقائي، مفيش معرّفات، مفيش مكتبات تتبع.**
 * التصدير يدوي بالكامل: أنت اللي بتشارك الملف.
 */
class Sys552 : Fragment() {
    private lateinit var col: LinearLayout
    private var openedAt = 0L
    private var openMs = -1L

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        val s = S.section(c, col, "تشخيص محلي", "أرقام الجهاز · بلا تتبع", "◈")
        S.kv(c, s, "زمن فتح الشاشة", if (openMs < 0) "لسه بيتقاس" else S2.n(openMs) + " م.ث", bold = true)
        S.kv(c, s, "الشاشة الحالية", com.daftari.app.CrashGuard.currentScreen(), bold = true)
        S.kv(c, s, "سلسلة الأخطاء", S2.n(com.daftari.app.CrashGuard.streak(c)), bold = true)
        S.kv(c, s, "الوضع الآمن", if (com.daftari.app.CrashGuard.safeMode(c)) "مفعّل" else "مقفول", bold = true)
        S.kv(c, s, "إرسال تلقائي", "مفيش", bold = true, color = B4.ok(c))
        S.kv(c, s, "معرّفات شخصية", "مفيش", bold = true, color = B4.ok(c))
        S.note(c, s, "الشاشة دي بتقرا من جهازك بس. مفيش أي بيانات بتطلع منها لوحدها — التصدير بيدك.")

        val mem = B4.card(c, col)
        B4.cardHead(c, mem, "الذاكرة", "من النظام", "◇")
        try {
            val rt = Runtime.getRuntime()
            val usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024)
            val maxMb = rt.maxMemory() / (1024 * 1024)
            S.kv(c, mem, "مستخدمة", S2.n(usedMb) + " م.ب", bold = true)
            S.kv(c, mem, "الحد الأقصى", S2.n(maxMb) + " م.ب", bold = true)
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }

        val log = B4.card(c, col)
        B4.cardHead(c, log, "سجل الجلسة", "آخر سطور", "◇")
        val text = com.daftari.app.CrashGuard.readLog()
        if (text.isBlank()) S.empty(c, log, "السجل فاضي")
        else log.addView(B4.text(c, text.takeLast(1200), 10.5f, B4.muted(c, B4.Pal.NEW)))

        col.addView(B4.button(c, "صدّر التقرير يدويًا") {
            try {
                val f = com.daftari.app.CrashGuard.shareCopy(requireContext())
                if (f == null) S.info(requireContext(), "مفيش ملف", "السجل فاضي — مفيش حاجة تتصدّر.")
                else S.info(requireContext(), "اتكتب", "الملف: " + f.name)
            } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) })

        B4.footer(c, col, "محلي · يدوي · بلا تتبع")
    }

    override fun onResume() {
        super.onResume()
        if (openMs < 0 && openedAt > 0) {
            openMs = System.currentTimeMillis() - openedAt
            reload()
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "تشخيص", "ITM-0552 · محلي ويدوي")
        col = c0
        openedAt = System.currentTimeMillis()
        reload()
        return sv
    }
}
