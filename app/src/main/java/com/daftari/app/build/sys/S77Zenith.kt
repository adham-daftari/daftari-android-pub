package com.daftari.app.build.sys

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.U
import com.daftari.app.build.blk4.B4
import com.daftari.app.data.Prefs
import com.daftari.app.prayer.PrayerEngine
import java.time.LocalDate
import java.util.Date

/**
 * 77 — الاستواء. الشاشة اللي كانت موك-أب برقم «١١:٤٩» مكتوب في الكود.
 *
 * **منين الأرقام:** كلها من `PrayerEngine.timesFor(prefs, today)` — نفس المحرك اللي
 * المواقيت والأذان بيعتمدوا عليه. ونافذة الاستواء نفسها من `Nahy.windows(...)` اللي
 * بتحسبها الشجرة أصلًا لشاشة «أوقات النهي»؛ **مفيش حساب شمس مكتوب هنا بالإيد**، ومفيش
 * وقت مكتوب في الكود.
 *
 * **اللي بتعمله:** بتقول إنت فين من الاستواء دلوقتي (قبله بكام · جوّاه · بعده)، وبتوريك
 * مسار الشمس من الشروق للمغرب بمؤشر على اللحظة الحالية، والصلاة الجاية وباقي كام عليها.
 *
 * **اللي مش بتعمله:** ما بتحكمش شرعًا. الحكم في شاشة «أوقات النهي»، وفيها زرار ليها.
 */
class S77Zenith : Fragment() {

    private lateinit var col: LinearLayout
    private var note = ""

    private fun num(c: Context, v: Int): String = U.digits(v.toString(), Prefs(c).arabicDigits)

    private fun hm(d: Date): String = com.daftari.app.tools.Nahy.hm(d)

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        if (note.isNotBlank()) SB.banner(c, col, note, B4.ok(c))

        val prefs = Prefs(c)
        val today = LocalDate.now()
        val t = try { PrayerEngine.timesFor(prefs, today) } catch (e: Throwable) { CrashGuard.log(e); emptyMap<String, Date>() }
        val need = listOf("الفجر", "الشروق", "الظهر", "العصر", "المغرب")
        val missing = need.filter { t[it] == null }

        if (missing.isNotEmpty()) {
            val e = B4.card(c, col)
            B4.cardHead(c, e, "الاستواء", "الشمس في كبد السماء", "◐")
            S.empty(c, e, "مواقيت النهاردة مش محسوبة للموقع المسجّل (" + prefs.cityName + "). من غير شروق ومغرب وظُهر مفيش استواء يتقال. حدّد مدينتك من الإعدادات وارجع.")
            S.kv(c, e, "الموقع", prefs.cityName)
            S.note(c, e, "الشاشة ما بتخمّنش وقت. لو المحرك ما رجّعش الوقت، بتقول كده وتقف.")
            B4.footer(c, col, "S77 · الاستواء · مفيش حساب مخترع")
            return
        }

        val sunrise = t["الشروق"]!!
        val maghrib = t["المغرب"]!!
        val zenith = try {
            com.daftari.app.tools.Nahy.windows(t).firstOrNull { it.title.contains("الاستواء") }
        } catch (e: Throwable) { CrashGuard.log(e); null }

        if (zenith == null) {
            val e = B4.card(c, col)
            S.empty(c, e, "المحرك رجّع المواقيت، بس نافذة الاستواء مش متاحة. الشاشة ما بتكمّلش بحساب بديل.")
            B4.footer(c, col, "S77 · الاستواء · بند على المحرك")
            return
        }

        val now = Date()

        // ---- إنت فين من الاستواء ----
        val head = B4.card(c, col, goldBorder = true)
        B4.cardHead(c, head, "الاستواء", "الشمس في كبد السماء · " + prefs.cityName, "◐")
        val inside = now.time in zenith.from.time..zenith.to.time
        val state = when {
            inside -> "إنت دلوقتي جوّه وقت الاستواء."
            now.time < zenith.from.time -> "باقي " + num(c, ((zenith.from.time - now.time) / 60000L).toInt()) + " دقيقة على الاستواء."
            else -> "فات الاستواء النهاردة."
        }
        head.addView(B4.text(c, state, 15f, if (inside) B4.bad(c) else B4.ink(c, B4.Pal.NEW), bold = true))
        S.kv(c, head, "من", hm(zenith.from))
        S.kv(c, head, "لحد", hm(zenith.to) + " (دخول الظهر)")
        S.note(c, head, "النافذة محسوبة من مواقيت يومك: خمس دقايق قبل الظهر لحد الظهر. مش وقت مكتوب في الكود.")

        // ---- مسار الشمس ----
        val s2 = S.section(c, col, "مسار الشمس", "من الشروق للمغرب", "▤")
        val sunCard = B4.card(c, s2)
        val span = (maghrib.time - sunrise.time).toFloat()
        val ratio = if (span <= 0f) 0f else ((now.time - sunrise.time).toFloat() / span).coerceIn(0f, 1f)
        S.kv(c, sunCard, "الشروق", hm(sunrise), bold = true)
        sunCard.addView(B4.bar(c, ratio, 8), LinearLayout.LayoutParams(-1, B4.dp(c, 8)).apply { topMargin = B4.dp(c, 6) })
        S.kv(c, sunCard, "المغرب", hm(maghrib), bold = true)
        S.kv(c, sunCard, "عدّى من النهار", num(c, (ratio * 100).toInt()) + "٪")
        val inDay = now.time in sunrise.time..maghrib.time
        S.note(c, sunCard, if (inDay) "الشمس فوق الأفق دلوقتي." else "الشمس تحت الأفق دلوقتي (ليل).")

        // ---- الصلاة الجاية ----
        val s3 = S.section(c, col, "الصلاة الجاية", "من نفس المواقيت", "◈")
        val nextCard = B4.card(c, s3)
        val order = listOf("الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء")
        val next = order.mapNotNull { k -> t[k]?.let { k to it } }.firstOrNull { it.second.time > now.time }
        if (next == null) {
            S.kv(c, nextCard, "مفيش وقت جاي النهاردة", "باقي مواقيت بكرة")
        } else {
            S.kv(c, nextCard, next.first, hm(next.second), bold = true)
            val mins = ((next.second.time - now.time) / 60000L).toInt()
            S.kv(c, nextCard, "باقي", num(c, mins) + " دقيقة")
            nextCard.addView(B4.bar(c, if (mins > 0) (mins.toFloat() / 240f).coerceIn(0f, 1f) else 1f, 6),
                LinearLayout.LayoutParams(-1, B4.dp(c, 6)).apply { topMargin = B4.dp(c, 4) })
        }

        // ---- الحكم الشرعي ----
        val s4 = S.section(c, col, "الحكم", "مش هنا", "⚑")
        val g = B4.card(c, s4)
        S.note(c, g, "الشاشة دي زمنية: بتقول وقت الاستواء عندك. الحكم الشرعي وتفاصيله في «أوقات النهي عن الصلاة».")
        SB.action(c, g, "افتح أوقات النهي", filled = false) {
            val f = try { com.daftari.app.ui.doors.Routes.open("NahyScreen") } catch (e: Throwable) { CrashGuard.log(e); null }
            if (f != null) {
                try {
                    parentFragmentManager.beginTransaction().replace(com.daftari.app.R.id.container, f)
                        .addToBackStack("s77").commitAllowingStateLoss()
                } catch (e: Throwable) { CrashGuard.log(e) }
            } else {
                note = "شاشة أوقات النهي مش موصولة بمسار."
                reload()
            }
        }

        B4.footer(c, col, "S77 · الاستواء · محرك المواقيت · " + hm(Date()))
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "الاستواء", "الشمس في كبد السماء · محسوب من مواقيتك")
        col = c0
        reload()
        return sv
    }
}
