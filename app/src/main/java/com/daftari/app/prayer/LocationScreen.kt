package com.daftari.app.prayer

import android.Manifest
import android.app.AlertDialog
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.widget.LinearLayout
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.daftari.app.CrashGuard
import com.daftari.app.data.Prefs
import com.daftari.app.tools.ToolScreen
import com.daftari.app.ui.design.Sys
import com.daftari.app.ui.design.Ui
import com.daftari.app.U
import com.daftari.app.R
import java.util.TimeZone

/**
 * الموقع والمنطقة الزمنية: إما موقع الجهاز الآن، أو مدينة من قائمة مضمّنة.
 * لا نستخدم شبكة ولا خدمة خارجية: موقع الجهاز من نظام أندرويد، والمدن جدول ثابت في الكود.
 */
class LocationScreen : ToolScreen() {
    override val screenTitle = "الموقع والمنطقة الزمنية"

    override fun render(ctx: Context, col: LinearLayout) {
        val p = Prefs(ctx)
        val ar = false

        col.removeAllViews()
        // الدهان على المحتوى بس. السطر اللي كان بيدهن الحاوية الأم كان بيحوّل صفحة
        // Ui.page الكريمية كلها لكحلي — لوحتين في شاشة واحدة.
        Sys.paintScreen(col)
        col.setPadding(Sys.dp(ctx, 15), Sys.dp(ctx, 6), Sys.dp(ctx, 15), Sys.dp(ctx, 20))

        col.addView(Sys.header(ctx, "الموقع", "المواقيت حسب مكانك"))
        col.addView(Sys.text(ctx, headerDate(p), 9.5f, Sys.SUB, gravity = android.view.Gravity.CENTER).apply {
            layoutParams = LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = Sys.dp(ctx, 3) }
        })

        // ١) موقعك الحالي
        val cur = Sys.card(ctx)
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(Sys.dp(ctx, 14), Sys.dp(ctx, 13), Sys.dp(ctx, 14), Sys.dp(ctx, 13))
        }
        row.addView(Sys.iconCircle(ctx, R.drawable.mh_glyph_qibla, 34, 19))
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                .apply { marginStart = Sys.dp(ctx, 11) }
        }
        box.addView(Sys.text(ctx, "موقعك الحالي", 9.5f, Sys.GOLD_TXT, bold = true))
        // ١ يناير ٢٠٢٧ — **المدينة من `cities.json` بالـ`geonameid`** (قرار Main).
        // المطابقة بالاسم كانت بتغلط: الأسماء مكررة بين البلاد. الاسم للعرض بس.
        val allCities = CityDb.all(ctx)
        val cityObj = CityDb.byId(ctx, p.cityId) ?: allCities.firstOrNull { it.nameAr == p.cityName }
        box.addView(Sys.text(
            ctx,
            if (cityObj != null) cityObj.nameAr + "، " + cityObj.countryAr else p.cityName.ifBlank { "لم تُحدَّد مدينة" },
            15f, Sys.INK, bold = true
        ).apply { setPadding(0, Sys.dp(ctx, 2), 0, 0) })
        box.addView(Sys.text(
            ctx,
            U.digits(fmt(p.lat), ar) + " شمالًا · " + U.digits(fmt(p.lon), ar) + " شرقًا",
            9.5f, Sys.INK2
        ).apply { setPadding(0, Sys.dp(ctx, 2), 0, 0) })
        row.addView(box)
        row.addView(Sys.text(
            // التصميم فيه توجل هنا. بنكتب حالة بدلها: «افتراضي» معناها إن المدينة لسه
            // مالهاش تأكيد من المستخدم ولا من الجهاز — «لم يُحدَّد» جنب اسم مدينة كانت لبس.
            ctx, if (p.locationSet) "موقعك" else "افتراضي", 9.5f,
            if (p.locationSet) Sys.GOLD_TXT else Sys.INK2, bold = true
        ))
        cur.addView(row)
        cur.addView(Sys.hairline(ctx, 0x1F1B2436))
        cur.addView(Sys.creamRow(ctx, null, "حدّد موقعي من الجهاز", "بيحتاج إذن الموقع من أندرويد") { useDevice(ctx) })
        col.addView(cur)

        // ٢) المدينة — من الملف، مجموعة بالبلد، وبحث. المختارة عليها ✓ بالـ`geonameid`.
        col.addView(Sys.section(ctx, "المدينة"))
        val search = android.widget.EditText(ctx).apply {
            hint = "ابحث عن مدينة أو بلد"
            textSize = 13f
            setSingleLine(true)
            setTextColor(Sys.INK)
            setHintTextColor(Sys.INK2)
            setBackgroundColor(0x00000000)
            setPadding(Sys.dp(ctx, 12), Sys.dp(ctx, 9), Sys.dp(ctx, 12), Sys.dp(ctx, 9))
        }
        val searchCard = Sys.card(ctx)
        searchCard.addView(search)
        col.addView(searchCard)

        val listHost = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        col.addView(listHost)

        fun fill(q: String) {
            listHost.removeAllViews()
            val query = q.trim()
            val filtered = allCities.filter {
                query.isEmpty() || it.nameAr.contains(query) || it.countryAr.contains(query) ||
                    it.nameEn.contains(query, true)
            }
            if (filtered.isEmpty()) {
                listHost.addView(Sys.text(ctx, "مفيش مدينة بالاسم ده.", 11f, Sys.INK2))
                return
            }
            var current = ""
            val rows = ArrayList<android.view.View>()
            for (c in filtered) {
                if (c.countryAr != current) {
                    if (rows.isNotEmpty()) { listHost.addView(Sys.cardOfRows(ctx, rows)); rows.clear() }
                    current = c.countryAr
                    listHost.addView(Sys.text(ctx, current, 10.5f, Sys.GOLD_TXT, bold = true).apply {
                        setPadding(0, Sys.dp(ctx, 10), 0, Sys.dp(ctx, 3))
                    })
                }
                val selected = p.locationSet && p.cityId == c.geonameId
                rows.add(Sys.creamRow(
                    ctx, null, c.nameAr, "", trailing = if (selected) "\u2713" else "\u2039"
                ) {
                    p.lat = c.lat; p.lon = c.lon; p.cityName = c.nameAr; p.cityTz = c.tz
                    p.cityId = c.geonameId; p.locationSet = true
                    // الطريقة من البلد: `methodFor` بيرجّع طريقة البلد الرسمية، أو MWL
                    // **معلنة كافتراضية** لو مفيش طريقة متحققة. الاختيار اليدوي فوق الكل.
                    if (!p.methodManual) {
                        p.method = CityDb.methodFor(c)
                        p.methodConfirmed = c.methodKey != null
                    }
                    AdhanScheduler.reschedule(ctx)
                    Toast.makeText(ctx, "تم: " + c.nameAr + " (" + c.tz + ")", Toast.LENGTH_LONG).show()
                    restart()
                })
            }
            if (rows.isNotEmpty()) listHost.addView(Sys.cardOfRows(ctx, rows))
        }
        fill("")
        search.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(s: android.text.Editable?) { fill(s?.toString() ?: "") }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })

        // ٣) حساب المواقيت — كلها إعدادات موجودة فعلًا وبتغيّر المواقيت
        col.addView(Sys.section(ctx, "حساب المواقيت"))
        val calc = Sys.card(ctx)
        calc.addView(Sys.creamRow(
            ctx, null, "طريقة حساب المواقيت",
            PrayerEngine.METHODS[p.method] ?: p.method,
            trailing = "\u2039", subStrong = true
        ) {
            val keys = PrayerEngine.METHODS.keys.toList()
            AlertDialog.Builder(ctx).setTitle("طريقة الحساب")
                .setItems(PrayerEngine.METHODS.values.toTypedArray()) { _, w ->
                    p.method = keys[w]; p.methodManual = true; p.methodConfirmed = true
                    AdhanScheduler.reschedule(ctx); restart()
                }.setNegativeButton("إلغاء", null).show()
        })
        // ١ يناير ٢٠٢٧ — **الافتراضي بيتقال صريح** (قرار Main): البلد اللي مفيش له طريقة
        // رسمية متحققة بياخد رابطة العالم الإسلامي، والمستخدم لازم يعرف إن ده افتراضي
        // ويقدر يغيّره. `suggested_method_if_null` ممنوع — اقتراح مش مصدر.
        if (cityObj != null && CityDb.isDeclaredDefault(cityObj)) {
            calc.addView(Sys.text(
                ctx,
                "طريقة الحساب: رابطة العالم الإسلامى — لا توجد طريقة رسمية معتمدة لهذا البلد. تقدر تغيّرها من الإعدادات.",
                9.5f, Sys.INK2
            ).apply {
                setPadding(Sys.dp(ctx, 14), Sys.dp(ctx, 6), Sys.dp(ctx, 14), Sys.dp(ctx, 8))
            })
        }
        calc.addView(Sys.hairline(ctx, 0x1F1B2436))
        calc.addView(Sys.creamRow(
            ctx, null, "مذهب العصر",
            if (p.madhhab == "HANAFI") "الحنفي" else "الجمهور",
            trailing = "\u2039", subStrong = true
        ) {
            AlertDialog.Builder(ctx).setTitle("مذهب العصر")
                .setItems(arrayOf("الجمهور (الشافعي ومالك وأحمد)", "الحنفي")) { _, w ->
                    p.madhhab = if (w == 1) "HANAFI" else "SHAFI"
                    AdhanScheduler.reschedule(ctx); restart()
                }.setNegativeButton("إلغاء", null).show()
        })
        calc.addView(Sys.hairline(ctx, 0x1F1B2436))
        // تعديل يدوي: خطوة −/＋ على كل المواقيت الخمسة مع بعض (setOffset لكل صلاة).
        // التصميم: العنوان وتحته «يُضاف على كل المواقيت»، والستبر − ٠ د + بالترتيب ده.
        val stepRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(Sys.dp(ctx, 14), Sys.dp(ctx, 11), Sys.dp(ctx, 14), Sys.dp(ctx, 11))
        }
        val offBox = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        offBox.addView(Sys.text(ctx, "تعديل يدوي", 13.5f, Sys.INK, bold = true))
        offBox.addView(Sys.text(ctx, "يُضاف على كل المواقيت", 9.5f, Sys.INK2).apply {
            setPadding(0, Sys.dp(ctx, 2), 0, 0)
        })
        stepRow.addView(offBox)
        val curOff = PrayerEngine.FIVE.map { p.offset(it) }.firstOrNull() ?: 0
        val allSame = PrayerEngine.FIVE.all { p.offset(it) == curOff }
        fun applyAll(v: Int) {
            for (pr in PrayerEngine.FIVE) p.setOffset(pr, v)
            AdhanScheduler.reschedule(ctx); restart()
        }
        fun stepBtn(label: String, delta: Int) = Sys.text(ctx, label, 16f, Sys.GOLD_TXT, bold = true, gravity = android.view.Gravity.CENTER).apply {
            layoutParams = LinearLayout.LayoutParams(Sys.dp(ctx, 32), Sys.dp(ctx, 32)).apply { marginStart = Sys.dp(ctx, 6) }
            isClickable = true
            setOnClickListener { applyAll((curOff + delta).coerceIn(-60, 60)) }
        }
        // الرقم نفسه من البيانات: مجموع الإزاحة المخزّنة، مش رقم مكتوب في الشاشة.
        val offText = when {
            !allSame -> "مختلف"
            curOff == 0 -> U.digits("0", ar) + " د"
            else -> (if (curOff > 0) "+" else "−") + U.digits("${Math.abs(curOff)}", ar) + " د"
        }
        stepRow.addView(stepBtn("−", -1))
        stepRow.addView(Sys.text(ctx, offText, 12f, Sys.INK, bold = true, gravity = android.view.Gravity.CENTER).apply {
            layoutParams = LinearLayout.LayoutParams(Sys.dp(ctx, 74), android.view.ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        stepRow.addView(stepBtn("+", 1))
        calc.addView(stepRow)
        col.addView(calc)

        // ٤) تنبيهات الموقع — نفس صفوف التصميم الثلاثة، بس بالحالة النصية بدل توجل بيفتح وما بيعملش حاجة
        col.addView(Sys.section(ctx, "تنبيهات الموقع"))
        val pins = Sys.card(ctx)
        fun pinRow(title: String, caption: String, status: String, live: Boolean, onClick: (() -> Unit)?): LinearLayout {
            val r = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding(Sys.dp(ctx, 14), Sys.dp(ctx, 12), Sys.dp(ctx, 14), Sys.dp(ctx, 12))
                if (onClick != null) { isClickable = true; setOnClickListener { onClick() } }
            }
            val b = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            b.addView(Sys.text(ctx, title, 13.5f, Sys.INK, bold = true))
            b.addView(Sys.text(ctx, caption, 9.5f, Sys.INK2).apply { setPadding(0, Sys.dp(ctx, 2), 0, 0) })
            r.addView(b)
            r.addView(Sys.text(ctx, status, 9.5f, if (live) Sys.GOLD_TXT else Sys.INK2, bold = true))
            return r
        }
        pins.addView(pinRow("تحديث الموقع تلقائيًا", "عند تغيّر المدينة", "غير متاح بعد", false, null))
        pins.addView(Sys.hairline(ctx, 0x1F1B2436))
        // ١٥ ديسمبر ٢٠٢٦ (قرار المستخدم): التوجل ده كان بيقلب `locationSet` نفسه، فعلم واحد بيخدم
        // معنيين (فيه مدينة / استخدم الموقع)، وأي ضغطة عليه بتخلي الشاشات تقول «حدد مدينتك»
        // والمدينة محفوظة. بقى سطر حالة بيقول مصدر المواقيت، ومفيش قلب.
        pins.addView(pinRow(
            "مصدر المواقيت", if (p.locationSet) "المدينة اللي اخترتها" else "لسه ما اخترتش مدينة — دي افتراضيات التطبيق",
            p.cityName + if (p.locationSet) "" else " (افتراضي)", p.locationSet, null
        ))
        pins.addView(Sys.hairline(ctx, 0x1F1B2436))
        pins.addView(pinRow("تنبيه دخول المسجد", "عند الاقتراب من مسجد", "غير متاح بعد", false, null))
        col.addView(pins)
    }

    /** اسم اليوم + الهجري + المدينة — نفس صيغة كل الشاشات. */
    private fun headerDate(p: Prefs): String {
        val ar = false
        val today = java.time.LocalDate.now()
        val h = try { U.hijri(today, ar) } catch (e: Throwable) { "" }
        val days = arrayOf("الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت", "الأحد")
        val dayName = try { days[today.dayOfWeek.value - 1] } catch (e: Throwable) { "" }
        val city = p.cityName.ifBlank { "" }
        val head = if (dayName.isBlank()) h else "$dayName $h"
        return if (city.isBlank()) head else "$head · $city"
    }

    private fun fmt(d: Double) = String.format(java.util.Locale.ROOT, "%.4f", d)

    private fun restart() { try { requireActivity().recreate() } catch (e: Throwable) { CrashGuard.log(e) } }

    private fun useDevice(ctx: Context) {
        val granted = ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            Toast.makeText(ctx, "منح إذن الموقع من إعدادات أندرويد ثم أعد المحاولة", Toast.LENGTH_LONG).show()
            return
        }
        try {
            val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val last = lm.getProviders(true).asSequence().mapNotNull { pr -> try { lm.getLastKnownLocation(pr) } catch (e: Throwable) { null } }
                .maxByOrNull { it.time }
            if (last == null) { Toast.makeText(ctx, "لا يوجد موقع محفوظ على الجهاز. افتح الخرائط لحظة أو اختر مدينتك.", Toast.LENGTH_LONG).show(); return }
            val p = Prefs(ctx)
            p.lat = last.latitude; p.lon = last.longitude; p.cityName = "موقعي"; p.cityTz = ""; p.locationSet = true
            // ١ يناير ٢٠٢٧ — الـGPS مالوش بلد. بنجيبه من `Geocoder`، ولو فشل: الطريقة
            // الافتراضية المحايدة (رابطة العالم الإسلامي) + سطر تأكيد. مفيش تخمين بالمسافة.
            if (!p.methodManual) {
                val country = try {
                    @Suppress("DEPRECATION")
                    val g = android.location.Geocoder(ctx, java.util.Locale.getDefault())
                    @Suppress("DEPRECATION")
                    val a = g.getFromLocation(last.latitude, last.longitude, 1)?.firstOrNull()
                    a?.countryCode
                } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e); null }
                val m = PrayerEngine.methodForCountry(country)
                p.method = m ?: PrayerEngine.DEFAULT_METHOD
                p.methodConfirmed = false
            }
            AdhanScheduler.reschedule(ctx)
            Toast.makeText(ctx, "سُجّل موقعك: خط العرض " + fmt(last.latitude) + " · خط الطول " + fmt(last.longitude), Toast.LENGTH_LONG).show()
            restart()
        } catch (e: Throwable) { CrashGuard.log(e); Toast.makeText(ctx, "تعذّر قراءة الموقع", Toast.LENGTH_SHORT).show() }
    }
}
