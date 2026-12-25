package com.daftari.app.blk2.pray

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind
import com.daftari.app.data.Prefs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * PRAY-19 — الصمت التلقائي في المسجد: الشاشة بتسجّل نطاق المسجد وموقعه وبس.
 * التنفيذ (تغيير وضع الصوت) مش موجود: محتاج MODIFY_AUDIO_SETTINGS ومراقبة في الخلفية — بره نطاق الوحدة.
 *
 * الحساب حقيقي: مسافة haversine بين موقعك (`Prefs.lat/lon`) وإحداثيات المسجد المحفوظة.
 * اللي ناقص (مش متعمول هنا): تعديل وضع الصوت محتاج إذن MODIFY_AUDIO_SETTINGS في المانيفست،
 * والمراقبة في الخلفية محتاجة خدمة. الوحدة بتحسب وتعرض القرار، ومش بتغيّر وضع الصوت لوحدها.
 */
class P19MosqueSilence : Fragment() {

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = PStore(ctx)
        val prefs = Prefs(ctx)
        val sc = B2.screen(ctx, "الصمت في المسجد", "بتسجّل النطاق والموقع — الصامت التلقائي مش مفعّل")
        val col = sc.col

        val hasMosque = store.s("mosque_lat").isNotBlank() && store.s("mosque_lon").isNotBlank()
        val radius = store.i("mosque_radius", 120)
        val distance = if (hasMosque && prefs.locationSet) {
            haversineMeters(prefs.lat, prefs.lon,
                store.s("mosque_lat").toDoubleOrNull() ?: 0.0,
                store.s("mosque_lon").toDoubleOrNull() ?: 0.0)
        } else -1.0
        val inside = distance >= 0 && distance <= radius

        val card = B2.card(ctx, 12, 14, 14)
        card.addView(B2.t(ctx,
            if (!hasMosque) "مفيش مسجد محفوظ" else if (inside) "أنت جوه النطاق" else "أنت برّه النطاق",
            14f, B2.INK, bold = true))
        card.addView(B2.t(ctx,
            when {
                !hasMosque -> "سجّل إحداثيات المسجد مرة واحدة، والباقي بيتحسب لوحده."
                distance < 0 -> "موقعك مش متسجل، فالمسافة مش معروفة."
                // `String.format("%.0f", …)` شكل مسح تالت بيقصّر — مش `toString()` ومش interpolation.
                // `radius` كان عريان كمان. الاتنين بيمرّوا على `U.digits` دلوقتي.
                else -> "المسافة للمسجد: " + com.daftari.app.U.digits(String.format(java.util.Locale.ROOT, "%.0f", distance)) + " متر · النطاق: " + com.daftari.app.U.digits(radius.toString()) + " متر"
            }, 11f, B2.MUTED).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 4)
            }
        })
        if (hasMosque && distance >= 0) card.addView(B2.progress(ctx, (distance / (radius * 2f)).toFloat().coerceIn(0f, 1f), 5))
        col.addView(card)

        col.addView(B2.section(ctx, "النطاق", onDark = true))
        for (r in listOf(80, 120, 200, 350)) {
            col.addView(B2.row(ctx, GlyphKind.PIN, com.daftari.app.U.digits(r.toString()) + " متر", if (r == radius) "المختار" else null, chevron = true,
                onClick = {
                    store.setI("mosque_radius", r)
                    recreate()
                }))
        }

        col.addView(B2.section(ctx, "المسجد المحفوظ", onDark = true))
        col.addView(B2.row(ctx, GlyphKind.TARGET, "حفظ موقعي الحالي كمسجد",
            if (prefs.locationSet) "الموقع متسجل" else "الموقع مش متسجل", chevron = true,
            onClick = {
                if (prefs.locationSet) {
                    store.set("mosque_lat", prefs.lat.toString())
                    store.set("mosque_lon", prefs.lon.toString())
                    recreate()
                }
            }))
        // الشاشة كانت بتقول «يسكت» والتنفيذ مش موجود: مفيش تغيير لوضع الصوت أصلًا.
        // مراقبة الموقع في الخلفية محتاجة ACCESS_BACKGROUND_LOCATION — إذن خطر.
        // ٢٣ ديسمبر ٢٠٢٦ — التعليق ده كان بيقول «مفيش كاتب لـ`mosque_radius`» وده غلط:
        // الكاتب موجود فوق في صفوف النطاق (`store.setI("mosque_radius", r)`)، والنطاق بيتحفظ.
        // اللي ناقص هو تنفيذ الصامت نفسه، مش حفظ النطاق.
        col.addView(B2.row(ctx, GlyphKind.LOCK, "الحالة دلوقتي", value = if (inside) "جوّه النطاق" else "برّه النطاق"))

        col.addView(B2.section(ctx, "إيه اللي بيتغيّر", onDark = true))
        col.addView(B2.t(ctx, "•  الشاشة دي بتسجّل النطاق والموقع وبس — مفيش تغيير تلقائي في وضع الصوت.\n•  لما الصامت التلقائي يتفعّل، الأذان والمنبّه هيفضلوا شغالين.", 11f, B2.SUB).apply {
            setLineSpacing(0f, 1.5f)
        })
        return sc.root
    }

    private fun recreate() {
        try { parentFragmentManager.beginTransaction().detach(this).attach(this).commit() } catch (e: Throwable) {}
    }

    /** مسافة haversine بالمتر بين نقطتين. */
    private fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2) * sin(dLon / 2)
        return 2 * r * atan2(sqrt(a), sqrt(1 - a))
    }
}
