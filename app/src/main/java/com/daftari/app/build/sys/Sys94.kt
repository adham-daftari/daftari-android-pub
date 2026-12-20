package com.daftari.app.build.sys

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Date

/**
 * SYS-94 — مصفوفة الحواف الجغرافية والزمنية.
 *
 * اللي كان: `EdgeMatrixTest` في مجلد التست. اللي هنا: المصفوفة محسوبة **قدّام
 * المستخدم** بمحرك المواقيت نفسه (`PrayerEngine.timesFor`) على مواضع فيها حواف
 * حقيقية: شمس منتصف الليل · خط التاريخ · خطوط عرض عالية · أقصر نهار.
 *
 * الشاشة مش بتقول «الحساب صح» — بتعرض الناتج وتعلّم الشاذ (فجر بعد الشروق،
 * وقت متكرر، يوم من غير حساب). الحكم على الناتج، مش على الكود.
 */
class Sys94 : Fragment() {

    private lateinit var col: LinearLayout

    class Place(val name: String, val lat: Double, val lon: Double, val zone: String)

    private val places = listOf(
        Place("لونجييربين (78° شمالًا)", 78.2232, 15.6469, "Arctic/Longyearbyen"),
        Place("ترومسو (69° شمالًا)", 69.6492, 18.9553, "Europe/Oslo"),
        Place("ريكيافيك (64° شمالًا)", 64.1466, -21.9426, "Atlantic/Reykjavik"),
        Place("أوشوايا (54° جنوبًا)", -54.8019, -68.3030, "America/Argentina/Ushuaia"),
        Place("فيجي (خط التاريخ)", -18.1416, 178.4419, "Pacific/Fiji"),
        Place("القاهرة (المرجع)", 30.0444, 31.2357, "Africa/Cairo")
    )

    private val dates = listOf(LocalDate.of(2026, 6, 21), LocalDate.of(2026, 12, 21))

    private fun hhmm(d: Date, zone: String): String = try {
        val dt = LocalDateTime.ofInstant(Instant.ofEpochMilli(d.time), ZoneId.of(zone))
        String.format(java.util.Locale.US, "%02d:%02d", dt.hour, dt.minute)
    } catch (e: Throwable) { "—" }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()

        SB.banner(c, col, "الحساب بمحرك المواقيت نفسه على 6 مواضع × 2 يوم — والنتيجة معروضة زي ما هي", B4.blue(c, B4.Pal.NEW))

        val s = S.section(c, col, "المصفوفة", "الخمس صلوات + الشروق", "▦")
        for (p in places) {
            for (d in dates) {
                B4.hr(c, s, 8, 4)
                s.addView(B4.text(c, p.name + " — " + d.toString(), 12.5f, B4.ink(c, B4.Pal.NEW), bold = true))
                try {
                    val t = com.daftari.app.prayer.PrayerEngine.timesFor(p.lat, p.lon, "EGYPTIAN", "SHAFI", d, ZoneId.of(p.zone))
                    val names = com.daftari.app.prayer.PrayerEngine.PRAYERS
                    val parts = ArrayList<String>()
                    for (n in names) {
                        val v = t[n]
                        parts.add(n + " " + (if (v == null) "—" else hhmm(v, p.zone)))
                    }
                    s.addView(B4.text(c, parts.joinToString(" · "), 11.5f, B4.muted(c, B4.Pal.NEW)))
                    val fajr = t["الفجر"]
                    val sunrise = t["الشروق"]
                    if (fajr != null && sunrise != null && fajr.time > sunrise.time) {
                        s.addView(B4.text(c, "شاذ: الفجر بعد الشروق", 11f, B4.bad(c)))
                    }
                    val isha = t["العشاء"]
                    if (fajr != null && isha != null && fajr.time == isha.time) {
                        s.addView(B4.text(c, "متكرر: الفجر = العشاء (يوم من غير حساب واضح)", 11f, B4.bad(c)))
                    }
                } catch (e: Throwable) {
                    s.addView(B4.text(c, SysBErrors.line(e), 11.5f, B4.bad(c)))
                }
            }
        }

        val g = S.section(c, col, "الحواف اللي بتتكسر فيها الحسابات", "المعروفة", "⚠")
        S.note(c, g, "• خطوط العرض فوق 66°: الشمس ما بتغيبش في الصيف، فالوقت مفيش له معنى بالحساب العادي — لازم قاعدة عرض عالي (منتصف الليل / السُبع).")
        S.note(c, g, "• خط التاريخ (180°): اليوم بيتقسم على تاريخين، فالتاريخ المحلي لازم يتحسب بالمنطقة مش بالـUTC.")
        S.note(c, g, "• التوقيت الصيفي: التحويل بيحصل على المنطقة؛ أي حساب على UTC بيعرض ساعة غلط.")
        S.note(c, g, "• أقصر نهار (21 ديسمبر): الفرق بين الفجر والشروق بيقرب من الصفر، فأي تقريب بيقلب الترتيب.")
        B4.footer(c, col, "6 مواضع × 2 يوم — بمحرك المواقيت نفسه")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "حواف المواقيت", "شمس منتصف الليل · خط التاريخ · التوقيت الصيفي")
        col = c0; reload(); return sv
    }
}
