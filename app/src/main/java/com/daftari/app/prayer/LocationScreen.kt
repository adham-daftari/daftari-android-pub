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

    /** مدن شائعة: الاسم، خط العرض، خط الطول، المنطقة الزمنية */
    private data class City(val name: String, val country: String, val lat: Double, val lon: Double, val tz: String, val iso2: String = "")
    private val cities = listOf(
        City("مكة المكرمة", "السعودية", 21.4225, 39.8262, "Asia/Riyadh", "SA"),
        City("المدينة المنورة", "السعودية", 24.4672, 39.6111, "Asia/Riyadh", "SA"),
        City("الرياض", "السعودية", 24.7136, 46.6753, "Asia/Riyadh", "SA"),
        City("القاهرة", "مصر", 30.0444, 31.2357, "Africa/Cairo", "EG"),
        City("الإسكندرية", "مصر", 31.2001, 29.9187, "Africa/Cairo", "EG"),
        City("أسوان", "مصر", 24.0889, 32.8998, "Africa/Cairo", "EG"),
        City("الخرطوم", "السودان", 15.5007, 32.5599, "Africa/Khartoum", "SD"),
        City("عمّان", "الأردن", 31.9454, 35.9284, "Asia/Amman", "JO"),
        City("القدس", "فلسطين", 31.7683, 35.2137, "Asia/Jerusalem", "PS"),
        City("غزة", "فلسطين", 31.5017, 34.4668, "Asia/Gaza", "PS"),
        City("بيروت", "لبنان", 33.8938, 35.5018, "Asia/Beirut", "LB"),
        City("دمشق", "سوريا", 33.5138, 36.2765, "Asia/Damascus", "SY"),
        City("بغداد", "العراق", 33.3152, 44.3661, "Asia/Baghdad", "IQ"),
        City("الكويت", "الكويت", 29.3759, 47.9774, "Asia/Kuwait", "KW"),
        City("الدوحة", "قطر", 25.2854, 51.5310, "Asia/Qatar", "QA"),
        City("دبي", "الإمارات", 25.2048, 55.2708, "Asia/Dubai", "AE"),
        City("مسقط", "عُمان", 23.5859, 58.4059, "Asia/Muscat", "OM"),
        City("المنامة", "البحرين", 26.2285, 50.5860, "Asia/Bahrain", "BH"),
        City("صنعاء", "اليمن", 15.3694, 44.1910, "Asia/Aden", "YE"),
        City("الدار البيضاء", "المغرب", 33.5731, -7.5898, "Africa/Casablanca", "MA"),
        City("الجزائر", "الجزائر", 36.7538, 3.0588, "Africa/Algiers", "DZ"),
        City("تونس", "تونس", 36.8065, 10.1815, "Africa/Tunis", "TN"),
        City("طرابلس", "ليبيا", 32.8872, 13.1913, "Africa/Tripoli", "LY"),
        City("إستانبول", "تركيا", 41.0082, 28.9784, "Europe/Istanbul", "TR"),
        City("لندن", "المملكة المتحدة", 51.5074, -0.1278, "Europe/London", "GB"),
        City("باريس", "فرنسا", 48.8566, 2.3522, "Europe/Paris", "FR"),
        City("برلين", "ألمانيا", 52.5200, 13.4050, "Europe/Berlin", "DE"),
        City("نيويورك", "الولايات المتحدة", 40.7128, -74.0060, "America/New_York", "US"),
        City("شيكاغو", "الولايات المتحدة", 41.8781, -87.6298, "America/Chicago", "US"),
        City("لوس أنجلوس", "الولايات المتحدة", 34.0522, -118.2437, "America/Los_Angeles", "US"),
        City("تورونتو", "كندا", 43.6532, -79.3832, "America/Toronto", "CA"),
        City("كوالالمبور", "ماليزيا", 3.1390, 101.6869, "Asia/Kuala_Lumpur", "MY"),
        City("جاكرتا", "إندونيسيا", -6.2088, 106.8456, "Asia/Jakarta", "ID"),
        City("كراتشي", "باكستان", 24.8607, 67.0011, "Asia/Karachi", "PK"),
        City("دلهي", "الهند", 28.6139, 77.2090, "Asia/Kolkata", "IN")
    )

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
        val cityObj = cities.firstOrNull { it.name == p.cityName }
        box.addView(Sys.text(
            ctx,
            if (cityObj != null) cityObj.name + "، " + cityObj.country else p.cityName.ifBlank { "لم تُحدَّد مدينة" },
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

        // ٢) المدينة — كل مدينة وتحتها بلدها، والمختارة عليها علامة
        col.addView(Sys.section(ctx, "المدينة"))
        val rows = ArrayList<android.view.View>(cities.size)
        for (c in cities) {
            // ١٥ ديسمبر ٢٠٢٦: العلامة ✓ كانت بتظهر على القاهرة من أول تشغيل (اسم افتراضي)
            // فالمستخدم يفتكر إنه اختارها. بقت تظهر بس لما يكون فيه اختيار مؤكد.
            val selected = p.locationSet && p.cityName == c.name
            rows.add(Sys.creamRow(
                ctx, null, c.name, c.country,
                trailing = if (selected) "✓" else "\u2039"
            ) {
                p.lat = c.lat; p.lon = c.lon; p.cityName = c.name; p.cityTz = c.tz; p.locationSet = true
                // ١ يناير ٢٠٢٧ — **البلد بيحدد الطريقة، مش المسافة** (قرار Main). القاهرة↔عمّان
                // ٥٠٠ كم وطريقتهم مختلفة. والاختيار اليدوي فوق الكل: مايتغيّرش.
                if (!p.methodManual) {
                    val m = PrayerEngine.methodForCountry(c.iso2)
                    p.method = m ?: PrayerEngine.DEFAULT_METHOD
                    p.methodConfirmed = false
                }
                AdhanScheduler.reschedule(ctx)
                Toast.makeText(ctx, "تم: " + c.name + " (" + c.tz + ")", Toast.LENGTH_LONG).show()
                restart()
            })
        }
        col.addView(Sys.cardOfRows(ctx, rows))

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
