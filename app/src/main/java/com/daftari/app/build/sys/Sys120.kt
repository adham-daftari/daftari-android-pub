package com.daftari.app.build.sys

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.U
import com.daftari.app.build.blk4.B4

/**
 * SYS-120 — ميزانية البطارية والذاكرة.
 *
 * كل رقم هنا مقروء من النظام وقت فتح الشاشة، مش تقدير: ذاكرة العملية، وذاكرة الجهاز،
 * وحالة البطارية من `ACTION_BATTERY_CHANGED`. ميزانية الاستيقاظ الزمنية مكانها شاشة
 * «ميزانية البطارية» (Sys95) — هنا القياس، هناك التقدير الحسابي.
 */
class Sys120 : Fragment() {
    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()

        val rt = Runtime.getRuntime()
        val heapMax = rt.maxMemory()
        val heapTotal = rt.totalMemory()
        val heapFree = rt.freeMemory()
        val heapUsed = heapTotal - heapFree

        val am = c.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
        val mi = android.app.ActivityManager.MemoryInfo()
        var totalMem = 0L; var availMem = 0L; var low = false; var threshold = 0L
        if (am != null) {
            try { am.getMemoryInfo(mi); totalMem = mi.totalMem; availMem = mi.availMem; low = mi.lowMemory; threshold = mi.threshold } catch (e: Throwable) { }
        }

        val s = S.section(c, col, "ذاكرة التطبيق", "كومة جافا الحالية", "▤")
        S.kv(c, s, "المستخدم", U.size(heapUsed), bold = true, color = B4.emeraldInk(c))
        S.kv(c, s, "المحجوز", U.size(heapTotal))
        S.kv(c, s, "السقف", U.size(heapMax), bold = true)
        val heapRatio = if (heapMax > 0) (heapUsed.toDouble() / heapMax).toFloat() else 0f
        s.addView(B4.bar(c, heapRatio, 6).apply { layoutParams = LinearLayout.LayoutParams(-1, B4.dp(c, 6)).apply { topMargin = B4.dp(c, 8) } })
        S.kv(c, s, "النسبة من السقف", S.pct(c, heapRatio * 100.0), bold = true,
            color = if (heapRatio > 0.8f) B4.bad(c) else B4.ok(c))

        val d = S.section(c, col, "ذاكرة الجهاز", "من مدير النشاط", "◉")
        if (totalMem > 0) {
            S.kv(c, d, "الإجمالي", U.size(totalMem), bold = true)
            S.kv(c, d, "المتاح", U.size(availMem), bold = true, color = B4.emeraldInk(c))
            val r = if (totalMem > 0) (availMem.toDouble() / totalMem).toFloat() else 0f
            S.kv(c, d, "نسبة المتاح", S.pct(c, r * 100.0), bold = true)
            S.kv(c, d, "حد الضغط", U.size(threshold))
            S.kv(c, d, "الجهاز تحت ضغط", if (low) "نعم" else "لأ", bold = true, color = if (low) B4.bad(c) else B4.ok(c))
        } else {
            S.empty(c, d, "مدير النشاط مش متاح على الجهاز ده")
        }

        val b = S.section(c, col, "البطارية", "قراءة مباشرة من النظام", "⚡")
        val bm = c.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val cap = try { bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1 } catch (e: Throwable) { -1 }
        val st = try {
            c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        } catch (e: Throwable) { null }
        val level = st?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = st?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (cap >= 0) cap else if (level >= 0 && scale > 0) (level * 100 / scale) else -1
        val status = st?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val temp = st?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val volt = st?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val plugged = st?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        S.kv(c, b, "نسبة الشحن", if (pct >= 0) S.pct(c, pct.toDouble()) else "مش مقروءة", bold = true,
            color = if (pct in 0..20) B4.bad(c) else B4.ok(c))
        if (pct >= 0) b.addView(B4.bar(c, (pct / 100f).coerceIn(0f, 1f), 6).apply {
            layoutParams = LinearLayout.LayoutParams(-1, B4.dp(c, 6)).apply { topMargin = B4.dp(c, 6) }
        })
        S.kv(c, b, "الحالة", if (charging) "بتتشحن" else "مش بتتشحن", bold = true)
        S.kv(c, b, "مصدر الطاقة", when (plugged) {
            BatteryManager.BATTERY_PLUGGED_AC -> "شاحن"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "لاسلكي"
            else -> "البطارية"
        })
        if (temp > 0) S.kv(c, b, "الحرارة", S.fmt(c, "%.1f", temp / 10.0) + " °م")
        if (volt > 0) S.kv(c, b, "الجهد", SA.d(c, volt.toString()) + " مللي فولت")

        val n = S.section(c, col, "استهلاك الاستيقاظ", "مكانه شاشة تانية", "◈")
        S.note(c, n, "تقدير تكلفة الاستيقاظ والتنبيهات محسوب في شاشة «ميزانية البطارية» (Sys95) لأنها بتقرا إعدادات المنبّه. الشاشة دي بتقيس، مش بتقدّر.")
        B4.footer(c, col, "الأرقام لحظة فتح الشاشة — افتحها تاني بعد شوية عشان تشوف الفرق")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "البطارية والذاكرة", "SYS-120 · قياس مباشر")
        col = c0; reload(); return sv
    }
}
