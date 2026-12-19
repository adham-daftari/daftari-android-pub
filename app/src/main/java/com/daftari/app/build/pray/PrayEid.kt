package com.daftari.app.build.pray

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
import java.time.LocalDate

/**
 * ITM-0062 — الأعياد: صلاة العيد، التكبير، آدابه، زكاة الفطر.
 *
 * **اللي بيشتغل فعلًا:**
 *  - **موعد العيد الجاي** محسوب بالتقويم الهجري (أم القرى) بالبحث عن ١ شوال (الفطر) و١٠ ذي الحجة (الأضحى).
 *  - **حاسبة زكاة الفطر**: عدد أفراد البيت × وزن الصاع × سعر الكيلو. وزن الصاع **إنت** بتختاره
 *    (٢٫٥ أو 3 كجم) لأن المقدار فيه خلاف معروف، والشاشة ما بتفرضش واحد.
 *  - **آخر موعد** = قبل صلاة العيد؛ والوقت التقديري محسوب من الشروق + دقايق قابلة للتظبيط على جامعك.
 *
 * **المصدر في الكود:** «فرض رسول الله ﷺ زكاة الفطر صاعًا من تمر أو صاعًا من شعير…»
 * — صحيح البخاري، كتاب الزكاة، باب فرض صدقة الفطر. (المرجع بالكتاب والباب، مش برقم حديث مخمّن.)
 *
 * **اللي محتاج مصدر (ومكتوب على الشاشة):** نص التكبير، وسنن صلاة العيد وآدابها. مش كتبت حاجة
 * من عندي: مكانها `TODO(مصدر)`.
 */
class PrayEid : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: android.content.Context

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sc = B2.screen(ctx0, "الأعياد وزكاة الفطر", "الموعد · الحاسبة · وما محتاج مصدر")
        col = sc.col
        build()
        return sc.root
    }

    /** أول يوم في السنة الجاية يوافق (شهر، يوم) هجري — بالبحث، مش بجدول مكتوب. */
    private fun nextHijri(month: Int, day: Int): LocalDate? {
        var d = LocalDate.now()
        for (i in 0 until 400) {
            val (_, m, dd) = U.hijriFields(d)
            if (m == month && dd == day) return d
            d = d.plusDays(1)
        }
        return null
    }

    private fun build() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        val prefs = Prefs(ctx)
        col.addView(B2.t(ctx, "الأعياد وزكاة الفطر", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "الموعد · الحاسبة · وما محتاج مصدر", 11f, B2.SUB, center = true))

        val fitr = nextHijri(10, 1)
        val adha = nextHijri(12, 10)
        val c1 = B2.card(ctx, 12, 12, 14)
        col.addView(c1)
        c1.addView(B2.t(ctx, "العيد الجاي", 13f, B2.INK, bold = true))
        if (fitr != null) c1.addView(B2.statRow(ctx, "عيد الفطر (1 شوال)", U.gregorian(fitr, prefs.arabicDigits) + " · " + U.hijri(fitr, prefs.arabicDigits), big = true))
        if (adha != null) c1.addView(B2.statRow(ctx, "عيد الأضحى (10 ذو الحجة)", U.gregorian(adha, prefs.arabicDigits) + " · " + U.hijri(adha, prefs.arabicDigits), big = true))
        c1.addView(B2.t(ctx, "محسوب بالتقويم الهجري (أم القرى) — وقد يختلف يوم الرؤية بيوم.", 10.5f, B2.MUTED).apply {
            setPadding(0, B2.dp(ctx, 6), 0, 0)
        })

        // زكاة الفطر
        col.addView(B2.section(ctx, "حاسبة زكاة الفطر"))
        val persons = PK.i(ctx, "eid_persons", 1)
        val kgTenths = PK.i(ctx, "eid_saa_tenths", 25)     // ٢٥ = 2.5 كجم · ٣٠ = 3 كجم
        val price = PK.i(ctx, "eid_price", 0) / 100.0
        val kg = kgTenths / 10.0
        val perPerson = kg * price
        val total = perPerson * persons

        val c2 = B2.card(ctx, 12, 12, 14)
        col.addView(c2)
        val pRow = B2.row(ctx, GlyphKind.USER, "عدد أفراد البيت", "", value = PK.n(ctx, persons))
        pRow.setOnClickListener { askInt("eid_persons", "عدد الأفراد", persons) { build() } }
        c2.addView(pRow)
        PK.hr(ctx, c2, 2, 2)
        val sRow = B2.row(ctx, GlyphKind.TARGET, "وزن الصاع", "الخلاف معروف — اختار اللي جهة الإفتاء عندك بتقوله",
            value = PK.ns(ctx, if (kgTenths == 30) "3 كجم" else "2.5 كجم"))
        sRow.setOnClickListener {
            AlertDialog.Builder(ctx).setTitle("وزن الصاع")
                .setItems(arrayOf("2.5 كجم", "3 كجم")) { _, w ->
                    PK.setI(ctx, "eid_saa_tenths", if (w == 0) 25 else 30)
                    build()
                }.show()
        }
        c2.addView(sRow)
        PK.hr(ctx, c2, 2, 2)
        val kRow = B2.row(ctx, GlyphKind.STAR, "سعر الكيلو من الطعام", "", value = money(price))
        kRow.setOnClickListener { askPrice("eid_price", "سعر الكيلو", price) { build() } }
        c2.addView(kRow)
        PK.hr(ctx, c2, 8, 4)
        c2.addView(B2.t(ctx, "الحساب: " + PK.n(ctx, persons) + " × " + PK.ns(ctx, if (kgTenths == 30) "3" else "2.5") +
            " كجم × " + money(price) + " = " + money(total), 13f, B2.INK, bold = true))
        c2.addView(B2.t(ctx, "عن كل فرد صاع من طعام البلد — المصدر: صحيح البخاري، كتاب الزكاة، باب فرض صدقة الفطر.", 10.5f, B2.MUTED).apply {
            setPadding(0, B2.dp(ctx, 4), 0, 0)
        })
        Ruling.card(ctx, col, Ruling.Spec(
            "زكاة الفطر",
            "تجب على كل مسلم عنده فضل عن قوته وقوت من تلزمه نفقته ليلة العيد ويومه، وتُخرج قبل صلاة العيد",
            "صحيح البخاري — كتاب الزكاة، باب فرض صدقة الفطر",
            "المقدار بالصاع، ووزنه بالكيلو مختلف فيه (2.5 / 3). الحساب ده تقدير مالي، مش فتوى."
        ), onManual = { v -> Toast.makeText(ctx, "قيمة يدوية: " + v, Toast.LENGTH_LONG).show() })

        // آخر موعد
        col.addView(B2.section(ctx, "آخر موعد للإخراج"))
        val c3 = B2.card(ctx, 12, 10, 14)
        col.addView(c3)
        val eidDay = fitr ?: adha
        val gapMin = PK.i(ctx, "eid_gap", 20)
        if (eidDay != null) {
            val t = com.daftari.app.prayer.PrayerEngine.timesFor(prefs, eidDay)
            val sunrise = t[PK.SHURUQ]
            if (sunrise != null) {
                val deadline = sunrise.time + gapMin * 60_000L
                c3.addView(B2.statRow(ctx, "الشروق يوم العيد", com.daftari.app.prayer.PrayerEngine.fmt(prefs, PK.SHURUQ, sunrise)))
                c3.addView(B2.statRow(ctx, "صلاة العيد (تقديري)", PK.time(ctx, deadline), big = true))
                c3.addView(B2.t(ctx, "تقديري = الشروق + " + PK.dur(ctx, gapMin) + ". ظبّطه على وقت جامعك، لأن وقت صلاة العيد يختلف من جامع للتاني.", 10.5f, B2.MUTED).apply {
                    setPadding(0, B2.dp(ctx, 6), 0, 0)
                })
                val gRow = B2.row(ctx, GlyphKind.CLOCK, "دقايق بعد الشروق", "", value = PK.n(ctx, gapMin) + " دقيقة")
                gRow.setOnClickListener { askInt("eid_gap", "دقايق بعد الشروق", gapMin) { build() } }
                c3.addView(gRow)
            }
        }

        // اللي محتاج مصدر
        col.addView(B2.section(ctx, "التكبير وصلاة العيد"))
        val c4 = B2.card(ctx, 12, 12, 14)
        col.addView(c4)
        c4.addView(B2.t(ctx, "محتاج مصدر", 13f, 0xFF9B2C2C.toInt(), bold = true))
        c4.addView(B2.t(ctx, "نص التكبير، وعدد التكبيرات في صلاة العيد، وسننها وآدابها — كلها محتاجة مصدرًا معتمدًا. الشاشة ما بتكتبش نصًا دينيًا من عندها.", 11f, B2.MUTED).apply {
            setPadding(0, B2.dp(ctx, 4), 0, 0)
        })
        c4.addView(B2.t(ctx, "المحتوى لسه مش موثّق", 11f, 0xFF9B2C2C.toInt(), bold = true).apply { setPadding(0, B2.dp(ctx, 4), 0, 0) })

        col.addView(B2.note(ctx, "الحاسبة بتضرب اللي إنت دخلته. موعد العيد محسوب بالتقويم وقد يختلف يوم الرؤية بيوم — العبرة بالإعلان الرسمي."))
    }

    private fun money(v: Double): String = PK.ns(ctx0, String.format(java.util.Locale.ROOT, "%,.2f", v))

    private fun askInt(key: String, label: String, current: Int, after: () -> Unit) {
        val ctx = ctx0
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(B2.dp(ctx, 18), B2.dp(ctx, 8), B2.dp(ctx, 18), 0)
        }
        val f = EditText(ctx).apply { hint = label; setText(current.toString()); textSize = 15f }
        box.addView(f)
        AlertDialog.Builder(ctx).setTitle(label).setView(box)
            .setPositiveButton("حفظ") { _, _ ->
                PK.setI(ctx, key, (U.parseInt(f.text.toString()) ?: current).coerceAtLeast(0))
                after()
            }
            .setNegativeButton("إلغاء", null).show()
    }

    private fun askPrice(key: String, label: String, current: Double, after: () -> Unit) {
        val ctx = ctx0
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(B2.dp(ctx, 18), B2.dp(ctx, 8), B2.dp(ctx, 18), 0)
        }
        val f = EditText(ctx).apply { hint = label; setText(current.toString()); textSize = 15f }
        box.addView(f)
        AlertDialog.Builder(ctx).setTitle(label).setView(box)
            .setPositiveButton("حفظ") { _, _ ->
                val v = f.text.toString().replace(",", ".")
                val d = v.toDoubleOrNull() ?: U.latin(v).toDoubleOrNull() ?: current
                PK.setI(ctx, key, Math.round(d * 100).toInt())
                after()
            }
            .setNegativeButton("إلغاء", null).show()
    }
}
