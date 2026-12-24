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
import com.daftari.app.build.pray.PK
import com.daftari.app.data.Prefs
import com.daftari.app.prayer.PrayerEngine
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date

/**
 * DHIKR-06 — مواقيت الأحبّة في مدن أخرى وساعة الدعاء لهم.
 *
 * **اللي بيعمله:** لكل شخص تضيفه (اسم + مدينة) الشاشة بتحسب مواقيت مدينته **من محرك
 * المواقيت نفسه** (`PrayerEngine.timesFor` اللي بياخد `ZoneId`)، وبتعرض:
 * ساعته المحلية دلوقتي · صلاته الجاية · و**الثلث الأخير من ليله** محسوب من مغرب يومه
 * لفجر اليوم اللي بعده.
 *
 * **قاعدة المحتوى:** مفيش نص شرعي مكتوب هنا — لا حديث ولا فضل ولا دعاء جاهز.
 * الشاشة بتعرض **أوقات محسوبة** بس. أي فضل أو دعاء مقترح محتاج مصدره، ومكانه باب الأذكار
 * (`library2/adhkar.json`) مش الشاشة دي.
 *
 * **اللي ما بتعملهوش:** مفيش تذكير مجدول لشخص — لأن الجدولة محتاجة مسار في `AdhanReceiver`
 * وكنترول بلا جدولة بيبقى كنترول بيكدب. الشاشة بتقول الوقت، والتذكير بند لوحده.
 *
 * **المخزن:** `DK` بادئة `d_`، صفوف في `loved`: `{id, name, city}`.
 */
class DhikrLovedOnes : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: android.content.Context

    /** توقيت كل مدينة من العشرين اللي في `PrayerEngine.CITIES`. المدينة اللي مش هنا بتاخد القاهرة. */
    private val zones = mapOf(
        "مكة المكرمة" to "Asia/Riyadh", "المدينة المنورة" to "Asia/Riyadh", "الرياض" to "Asia/Riyadh",
        "عمّان" to "Asia/Amman", "دبي" to "Asia/Dubai"
    )

    private fun zoneOf(city: String): ZoneId = try { ZoneId.of(zones[city] ?: "Africa/Cairo") } catch (e: Throwable) { ZoneId.of("Africa/Cairo") }

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sc = B2.screen(ctx0, "مواقيت الأحبّة", "مواقيتهم في مدنهم وساعة الدعاء لهم")
        col = sc.col
        build()
        return sc.root
    }

    private fun build() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        val prefs = Prefs(ctx)
        col.addView(B2.t(ctx, "مواقيت الأحبّة", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "مواقيتهم في مدنهم وساعة الدعاء لهم", 11f, B2.SUB, center = true))

        val people = DK.rows(ctx, "loved")
        // 24 ديسمبر 2026 — لقطة streamC4: العنوان كان GOLD_INK على كحلي (2٫43:1)،
        // والرقم كان بعيد لآخر الشاشة كأنه تايه. الاتنين اتصلحوا هنا.
        col.addView(B2.section(ctx, "الأشخاص", DK.n(ctx, people.size),
            ink = B2.GOLD_ON_DARK, trailingNear = true))

        if (people.isEmpty()) {
            val e = B2.card(ctx, 12, 14, 14)
            col.addView(e)
            e.addView(B2.t(ctx, "مفيش حد مضاف", 13f, B2.INK, bold = true, center = true))
            e.addView(B2.t(ctx, "ضيف اسم ومدينته، والشاشة تحسب مواقيته بساعته هو.", 11f, B2.MUTED, center = true))
        }

        for (p in people) {
            val name = p.optString("name")
            val city = p.optString("city")
            val card = B2.card(ctx, 12, 12, 14)
            col.addView(card)
            card.addView(B2.t(ctx, name, 16f, B2.INK, bold = true))
            card.addView(B2.t(ctx, city, 11f, B2.MUTED))

            val z = zoneOf(city)
            val coords = PrayerEngine.CITIES[city]
            if (coords == null) {
                // المدينة اتشالت من القائمة بعد ما الشخص اتضاف — بنقولها، مش بنخترع إحداثيات.
                card.addView(B2.t(ctx, "المدينة دي مش في قائمة المدن المحسوبة — اختار مدينة تانية.", 11f, B2.INK))
            } else {
                val (la, lo) = coords
                val today = LocalDate.now(z)
                val times = try {
                    PrayerEngine.timesFor(la, lo, prefs.method, prefs.madhhab, today, z)
                } catch (e: Throwable) { emptyMap<String, Date>() }
                val nowMs = System.currentTimeMillis()

                card.addView(B2.statRow(ctx, "عندهم الآن", clock(nowMs, z)))
                val next = PrayerEngine.FIVE.firstOrNull { n -> times[n]?.time?.let { it > nowMs } == true }
                if (next != null) {
                    val t = times[next]!!
                    val mins = ((t.time - nowMs) / 60_000L).coerceAtLeast(0L)
                    card.addView(B2.statRow(ctx, "الصلاة الجاية", next + " " + clock(t.time, z) + " · بعد " + PK.dur(ctx, mins.toInt())))
                } else {
                    card.addView(B2.statRow(ctx, "الصلاة الجاية", "—"))
                    card.addView(B2.t(ctx, "تعذّر حساب مواقيت اليوم لمدينته", 10f, B2.MUTED))
                }

                // الثلث الأخير من ليلهم: من مغرب يومهم لفجر اليوم اللي بعده، بنفس توقيتهم.
                val window = lastThird(la, lo, prefs, z, today)
                if (window == null) {
                    card.addView(B2.statRow(ctx, "ساعة الدعاء لهم", "—"))
                    card.addView(B2.t(ctx, "محتاج مواقيت مدينته", 10f, B2.MUTED))
                } else {
                    // `LongRange` مش data class ومفيش component1/2 في stdlib — بناخد الأطراف بالاسم.
                    val from = window.first
                    val to = window.last
                    val inside = nowMs in window
                    card.addView(B2.statRow(ctx, "ساعة الدعاء لهم", clock(from, z) + " – " + clock(to, z)))
                    card.addView(B2.t(ctx, if (inside) "الوقت ده دلوقتي عندهم — الثلث الأخير من ليلهم" else "الثلث الأخير من ليلهم", 10f, B2.MUTED))
                }
            }

            card.setOnLongClickListener {
                AlertDialog.Builder(ctx).setMessage("تحذف «" + name + "»؟")
                    .setPositiveButton("احذف") { _, _ -> DK.dropRow(ctx, "loved", p.optString("id")); build() }
                    .setNegativeButton("رجوع", null).show()
                true
            }
        }

        col.addView(B2.note(ctx, "الأوقات محسوبة على الجهاز من إحداثيات مدينتهم، وبتوقيتهم المحلي مش توقيتك. الطريقة والمذهب من إعدادات التطبيق. اضغط طويل على أي شخص لحذفه."))
        col.addView(B2.note(ctx, "مفيش تذكير مجدول لشخص في النسخة دي — الشاشة بتقول الوقت بس. ومفيش نص فضل أو دعاء مكتوب هنا: مكانه باب الأذكار بمصدره."))
        col.addView(B2.button(ctx, "ضيف شخص") { addPerson() }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 10)
            }
        })

    }

    /** الثلث الأخير من الليل في مدينتهم: مغرب يومهم ← فجر اليوم اللي بعده. */
    private fun lastThird(la: Double, lo: Double, prefs: Prefs, z: ZoneId, today: LocalDate): LongRange? {
        return try {
            val maghrib = PrayerEngine.timesFor(la, lo, prefs.method, prefs.madhhab, today, z)["المغرب"]?.time ?: return null
            val fajrNext = PrayerEngine.timesFor(la, lo, prefs.method, prefs.madhhab, today.plusDays(1), z)["الفجر"]?.time ?: return null
            if (fajrNext <= maghrib) return null
            val start = maghrib + ((fajrNext - maghrib) * 2L) / 3L
            start..fajrNext
        } catch (e: Throwable) { null }
    }

    private fun clock(ms: Long, z: ZoneId): String = try {
        // `LocalTime.ofInstant` من Java 9، وjava.time في أندرويد على واجهة Java 8 —
        // فبنستخدم `Instant.atZone` اللي موجودة من الأول.
        val t = Instant.ofEpochMilli(ms).atZone(z).toLocalTime()
        U.digits(String.format(java.util.Locale.ROOT, "%02d:%02d", t.hour, t.minute))
    } catch (e: Throwable) { "—" }

    private fun addPerson() {
        val ctx = ctx0
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(B2.dp(ctx, 18), B2.dp(ctx, 8), B2.dp(ctx, 18), 0)
        }
        val name = EditText(ctx).apply { hint = "الاسم"; textSize = 15f }
        val city = EditText(ctx).apply {
            hint = "المدينة"
            textSize = 15f
            isFocusable = false
            isClickable = true
            setText(PrayerEngine.CITIES.keys.first())
        }
        city.setOnClickListener {
            val names = PrayerEngine.CITIES.keys.toTypedArray()
            AlertDialog.Builder(ctx).setTitle("مدينته").setItems(names) { _, w -> city.setText(names[w]) }.show()
        }
        box.addView(name)
        box.addView(city)
        AlertDialog.Builder(ctx).setTitle("شخص جديد").setView(box)
            .setPositiveButton("حفظ") { _, _ ->
                val n = name.text.toString().trim()
                val c = city.text.toString().trim()
                if (n.isBlank()) { Toast.makeText(ctx, "اكتب الاسم", Toast.LENGTH_SHORT).show(); return@setPositiveButton }
                if (c !in PrayerEngine.CITIES) { Toast.makeText(ctx, "اختار مدينة من القائمة", Toast.LENGTH_SHORT).show(); return@setPositiveButton }
                DK.addRow(ctx, "loved", org.json.JSONObject().put("name", n).put("city", c))
                build()
            }
            .setNegativeButton("إلغاء", null).show()
    }
}
