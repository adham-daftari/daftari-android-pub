package com.daftari.app.build.blk4

import android.content.Context
import android.icu.util.IslamicCalendar
import android.icu.util.ULocale
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import org.json.JSONObject
import java.time.LocalDate
import java.util.Date
import kotlin.math.roundToInt

/** ٩٥ — المؤقتات (عدّاد تنازلي وساعة إيقاف فعليين) */
class B4TimersLive : Fragment() {
    private lateinit var col: LinearLayout
    private val handler = Handler(Looper.getMainLooper())
    private var running = false
    private var endAt = 0L
    private var swStart = 0L
    private var swAccum = 0L
    private var countdownTv: android.widget.TextView? = null
    private var stopwatchTv: android.widget.TextView? = null
    private var ring: B4Ring? = null
    private var totalMs = 5 * 60_000L

    private val tick = object : Runnable {
        override fun run() {
            val c = context ?: return
            val left = (endAt - System.currentTimeMillis()).coerceAtLeast(0L)
            val mm = left / 60000; val ss = (left % 60000) / 1000
            countdownTv?.text = String.format(java.util.Locale.US, "%02d:%02d", mm, ss)
            ring?.let { it.setProgress(if (totalMs > 0) left.toFloat() / totalMs else 0f); it.invalidate() }
            val el = swAccum + if (swStart > 0) System.currentTimeMillis() - swStart else 0L
            val h = el / 3_600_000; val m = (el % 3_600_000) / 60000; val s = (el % 60000) / 1000
            stopwatchTv?.text = String.format(java.util.Locale.US, "%02d:%02d:%02d", h, m, s)
            if (running || swStart > 0) handler.postDelayed(this, 250)
        }
    }

    private fun draw() {
        val c = requireContext(); col.removeAllViews()
        val a = B4.card(c, col); B4.cardHead(c, a, "مؤقت تنازلي", "بيشتغل والتطبيق مفتوح", "◔")
        val stage = android.widget.FrameLayout(c).apply {
            layoutParams = LinearLayout.LayoutParams(B4.dp(c, 210), B4.dp(c, 210)).apply { topMargin = B4.dp(c, 8); gravity = Gravity.CENTER_HORIZONTAL }
        }
        ring = B4Ring(c, 1f, B4.line(c), B4.gold(c), 9)
        stage.addView(ring, android.widget.FrameLayout.LayoutParams(-1, -1))
        val inner = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        countdownTv = B4.text(c, "05:00", 34f, B4.ink(c, B4.Pal.NEW), bold = true).apply { gravity = Gravity.CENTER }
        inner.addView(countdownTv)
        inner.addView(B4.text(c, "دقائق : ثواني", 10.5f, B4.muted(c, B4.Pal.NEW)).apply { gravity = Gravity.CENTER })
        stage.addView(inner, android.widget.FrameLayout.LayoutParams(-1, -1))
        a.addView(stage)
        val r1 = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 10) } }
        B4.addW(r1, B4.button(c, "تشغيل", filled = false) {
            endAt = System.currentTimeMillis() + totalMs; running = true; handler.removeCallbacks(tick); handler.post(tick)
        }, 1f, 0)
        B4.addW(r1, B4.button(c, "إيقاف مؤقت", filled = false) {
            running = false; totalMs = (endAt - System.currentTimeMillis()).coerceAtLeast(0); handler.removeCallbacks(tick)
        }, 1f, 8)
        B4.addW(r1, B4.button(c, "تصفير") {
            running = false; handler.removeCallbacks(tick); totalMs = 5 * 60_000L; countdownTv?.text = "05:00"
            ring?.setProgress(1f); ring?.invalidate()
        }, 1f, 8)
        a.addView(r1)

        val b = B4.card(c, col); B4.cardHead(c, b, "عدّاد", "بيعد لحد ما توقفه", "◔")
        stopwatchTv = B4.text(c, "00:00:00", 30f, B4.ink(c, B4.Pal.NEW), bold = true).apply {
            gravity = Gravity.CENTER; setPadding(0, B4.dp(c, 14), 0, 0)
        }
        b.addView(stopwatchTv)
        val r2 = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 10) } }
        B4.addW(r2, B4.button(c, "ابدأ/لفة", filled = false) {
            if (swStart == 0L) { swStart = System.currentTimeMillis(); handler.removeCallbacks(tick); handler.post(tick) }
            else { swAccum += System.currentTimeMillis() - swStart; swStart = System.currentTimeMillis() }
        }, 1f, 0)
        B4.addW(r2, B4.button(c, "إيقاف", filled = false) {
            if (swStart > 0) { swAccum += System.currentTimeMillis() - swStart; swStart = 0L }
        }, 1f, 8)
        B4.addW(r2, B4.button(c, "تصفير", filled = false) {
            swStart = 0L; swAccum = 0L; stopwatchTv?.text = "00:00:00"
        }, 1f, 8)
        b.addView(r2)

        val d = B4.card(c, col); B4.cardHead(c, d, "مؤقتات سريعة", "دوسة تبدأ العد", "▤")
        listOf(5, 10, 25, 45).forEach { m ->
            B4.hr(c, d, 5, 5)
            B4.row(c, d, "$m دقائق", "تشغيل سريع", B4.text(c, "تشغيل", 11f, B4.fgOn(c, B4.navy(c, B4.Pal.NEW), B4.cream(c, B4.Pal.NEW)), bold = true).apply {
                background = B4.rounded(c, B4.blue(c, B4.Pal.NEW), 12); setPadding(B4.dp(c, 12), B4.dp(c, 6), B4.dp(c, 12), B4.dp(c, 6)); isClickable = true
                setOnClickListener {
                    totalMs = m * 60_000L; endAt = System.currentTimeMillis() + totalMs; running = true
                    // **الحلقة ترجع لأولها.** بدون السطر ده كانت بتنط من موضع المؤقت القديم،
                    // فيبان إن المؤقت بدأ ناقص.
                    ring?.setProgress(1f); ring?.invalidate()
                    handler.removeCallbacks(tick); handler.post(tick)
                }
            })
        }
        B4.footer(c, col, "العدّ شغال والتطبيق مفتوح — الإشعار عند الإغلاق محتاج جدولة")
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "المؤقتات", "95 · عدّاد فعلي")
        col = c0; draw(); return sv
    }
    override fun onDestroyView() { super.onDestroyView(); handler.removeCallbacksAndMessages(null) }
}

/** ٩٤ — التقويم الهجري (تحويل فعلي) */
class B4HijriLive : Fragment() {
    private lateinit var col: LinearLayout
    /** تنقّل الشهور: ٠ = الشهر الحالي، −١ اللي فات، +١ الجاي. */
    private var monthOffset = 0
    private val months = listOf("محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
        "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة")
    private fun hijri(d: LocalDate): Triple<Int, Int, Int> {
        val cal = IslamicCalendar().apply {
            timeZone = android.icu.util.TimeZone.getDefault()
            time = Date.from(d.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant())
        }
        return Triple(cal.get(IslamicCalendar.YEAR), cal.get(IslamicCalendar.MONTH), cal.get(IslamicCalendar.DAY_OF_MONTH))
    }
    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val today = LocalDate.now()
        val (_, _, todayHd) = hijri(today)
        // ١٥ ديسمبر ٢٠٢٦: الشهر كان مثبّت على الشهر الحالي ومفيش تنقّل. `monthOffset` بيتحرّك
        // بـ`IslamicCalendar.add(MONTH, …)` وبعدها `DAY_OF_MONTH = 1`، فأول يوم الشهر المطلوب
        // هو اللي بيرسم الشبكة. تعليم «النهارده» بيتطبّق في شهر النهارده بس.
        val calM = IslamicCalendar().apply {
            timeZone = android.icu.util.TimeZone.getDefault()
            time = Date.from(today.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant())
            add(IslamicCalendar.MONTH, monthOffset)
            set(IslamicCalendar.DAY_OF_MONTH, 1)
        }
        val hy = calM.get(IslamicCalendar.YEAR)
        val hm = calM.get(IslamicCalendar.MONTH)
        val first = java.time.Instant.ofEpochMilli(calM.timeInMillis).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
        val hd = if (monthOffset == 0) todayHd else -1
        val daysInMonth = calM.getActualMaximum(IslamicCalendar.DAY_OF_MONTH)

        val a = B4.card(c, col); B4.cardHead(c, a, "الهجرة", "هجري وميلادي جنب بعض", "▤")
        val two = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 10) } }
        listOf("هجري" to "$hd ${months[hm]} $hy هـ", "ميلادي" to "$today م").forEach {
            val box = LinearLayout(c).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                background = B4.rounded(c, B4.cream(c, B4.Pal.NEW), 14, B4.line(c)); setPadding(B4.dp(c, 8), B4.dp(c, 14), B4.dp(c, 8), B4.dp(c, 14))
            }
            box.addView(B4.text(c, it.first, 10.5f, B4.muted(c, B4.Pal.NEW)).apply { gravity = Gravity.CENTER })
            box.addView(B4.text(c, it.second, 15f, B4.ink(c, B4.Pal.NEW), bold = true).apply { gravity = Gravity.CENTER; setPadding(0, B4.dp(c, 4), 0, 0) })
            B4.addW(two, box, 1f, 8)
        }
        a.addView(two)

        val g = B4.card(c, col)
        B4.cardHead(c, g, "شهر ${months[hm]} $hy", "أول يوم: $first", "▦")
        val nav = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) } }
        B4.addW(nav, B4.button(c, "‹ الشهر اللي فات", filled = false) { monthOffset -= 1; reload() }, 1f, 0)
        B4.addW(nav, B4.button(c, "الشهر الجاي ›", filled = false) { monthOffset += 1; reload() }, 1f, 0)
        g.addView(nav)
        val head = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) } }
        listOf("سبت", "أحد", "اثنين", "ثلاثاء", "أربعاء", "خميس", "جمعة").forEach {
            head.addView(B4.text(c, it, 10f, B4.muted(c, B4.Pal.NEW), bold = true).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(0, -2, 1f))
        }
        g.addView(head)
        val startDow = (first.dayOfWeek.value + 1) % 7 // سبت = 0
        var cell = 0
        var day = 1
        val totalCells = startDow + daysInMonth
        while (cell < totalCells) {
            val row = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 4) } }
            for (k in 0 until 7) {
                if (cell < startDow) { row.addView(View(c), LinearLayout.LayoutParams(0, B4.dp(c, 30), 1f)); cell++; continue }
                if (day > daysInMonth) { row.addView(View(c), LinearLayout.LayoutParams(0, B4.dp(c, 30), 1f)); cell++; continue }
                val cur = day
                val isToday = cur == hd
                row.addView(B4.text(c, "$cur", 12.5f, if (isToday) B4.fgOn(c, B4.navy(c, B4.Pal.NEW), B4.cream(c, B4.Pal.NEW)) else B4.ink(c, B4.Pal.NEW), bold = isToday).apply {
                    gravity = Gravity.CENTER
                    if (isToday) background = B4.rounded(c, B4.blue(c, B4.Pal.NEW), 8)
                }, LinearLayout.LayoutParams(0, B4.dp(c, 30), 1f))
                day++; cell++
            }
            g.addView(row)
        }
        g.addView(B4.text(c, "التحويل محسوب بـIslamicCalendar على الجهاز، وطول الشهر من نفس الحساب — وبيختلف عن الرؤية في بلدك.", 10.5f, B4.muted(c, B4.Pal.NEW)).apply { setPadding(0, B4.dp(c, 8), 0, 0) })
        B4.footer(c, col, "تحويل محلي بلا إنترنت")
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "التقويم الهجري", "94 · تحويل فعلي")
        col = c0; reload(); return sv
    }
}

/** ٨٢ — الإشعارات (مفاتيح محفوظة) */
class B4NotifLive : Fragment() {
    private lateinit var col: LinearLayout
    private val rowsA = listOf("أذان الصلوات الخمس" to "تنبيه صوتي في الوقت", "تذكير قبل الإقامة" to "بعد 15 دقيقة من الأذان",
        "صلاة الجماعة" to "تنبيه أقرب مسجد", "الأيام البيض" to "قبل يوم الصيام", "تذكير الوتر" to "قبل الفجر بساعة")
    private val rowsB = listOf("أذكار الصباح والمساء" to "في وقتها", "تذكير الورد القرآني" to "لو فاتك ورد اليوم",
        "تقرير أسبوعي" to "كل جمعة بعد العصر", "تذكير قيام الليل" to "في الثلث الأخير", "إشعارات الأدوات" to "نتائج الحاسبات والمهام")
    // **اسم المفتاح صريح، مش hashCode.** المفتاح المولّد من هاش الاسم مستحيل يتقرا من أي كود
    // تاني، فالمفتاح كان بيتحرك ومش بيعمل حاجة. الاسم العربي نفسه مفتاح ثابت ومقروء.
    private fun on(c: Context, name: String, def: Boolean) = W.get(c, "nt_" + name, def.toString()).toBoolean()
    private fun draw() {
        val c = requireContext(); col.removeAllViews()
        fun block(title: String, sub: String, glyph: String, rows: List<Pair<String, String>>) {
            val card = B4.card(c, col); B4.cardHead(c, card, title, sub, glyph)
            rows.forEach { (n, s) ->
                B4.row(c, card, n, s, B4.toggle(c, on(c, n, true))).also {
                    card.getChildAt(card.childCount - 1).setOnClickListener {
                        W.put(c, "nt_" + n, (!on(c, n, true)).toString()); draw()
                    }
                }
                B4.hr(c, card, 2, 2)
            }
        }
        block("المواعيد", "الأذان والصلاة", "◔", rowsA)
        block("الأوراد والتقارير", "متابعة الورد اليومي", "☰", rowsB)
        val all = rowsA + rowsB
        val enabled = all.count { on(c, it.first, true) }
        val s = B4.card(c, col)
        B4.row(c, s, "مفعّل", com.daftari.app.U.digits(enabled.toString()) + " من " + com.daftari.app.U.digits(all.size.toString()), B4.text(c, if (enabled > 0) "شغّال" else "مقفول", 12f, if (enabled > 0) B4.ok(c) else B4.bad(c), bold = true))
        s.addView(B4.text(c, "المفاتيح محفوظة على الجهاز. ربطها بنظام الإشعارات نفسه عند الدمج.", 10.5f, B4.muted(c, B4.Pal.NEW)).apply { setPadding(0, B4.dp(c, 8), 0, 0) })
        B4.footer(c, col, com.daftari.app.U.digits(enabled.toString()) + " تنبيه مفعّل من " + com.daftari.app.U.digits(all.size.toString()))
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "الإشعارات", "82 · مفاتيح محفوظة")
        col = c0; draw(); return sv
    }
}

/** ٨٣ — إعدادات الأدوات (ظهور + وحدات محفوظة) */
class B4ToolsSettingsLive : Fragment() {
    private lateinit var col: LinearLayout
    private val tools = listOf("الزكاة" to "حاسبة", "المواريث" to "حاسبة", "الحاسبة" to "حاسبة", "المؤقتات" to "عدّادات",
        "السبحة" to "عدّاد التسبيح", "الإشعارات" to "تذكيرات", "أقرب المساجد" to "أماكن",
        "الختمة" to "متابعة", "الفتاوى" to "محتوى", "التقويم الهجري" to "تحويل")
    private fun vis(c: Context, n: String) = W.get(c, "tv_" + n, "true").toBoolean()
    private fun draw() {
        val c = requireContext(); col.removeAllViews()
        val shown = tools.count { vis(c, it.first) }
        val a = B4.card(c, col); B4.cardHead(c, a, "الأدوات الظاهرة", com.daftari.app.ArCount.count(tools.size.toLong(), "أداة واحدة", "أداتان", "أدوات", "أداة", com.daftari.app.U.arabicMode) + " · " + com.daftari.app.U.digits(shown.toString()) + " ظاهرة", "▦")
        tools.forEach { (n, s) ->
            B4.row(c, a, n, s, B4.toggle(c, vis(c, n))).also {
                a.getChildAt(a.childCount - 1).setOnClickListener { W.put(c, "tv_" + n, (!vis(c, n)).toString()); draw() }
            }
            B4.hr(c, a, 2, 2)
        }
        val g = B4.card(c, col); B4.cardHead(c, g, "عام", "الوحدات والسلوك", "⚙")
        fun seg(label: String, key: String, items: List<String>) {
            val cur = W.get(c, key, "0").toIntOrNull() ?: 0
            val row = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) } }
            row.addView(B4.text(c, label, 13f, B4.ink(c, B4.Pal.NEW), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            items.forEachIndexed { i, s ->
                row.addView(B4.text(c, s, 11f, if (i == cur) B4.fgOn(c, B4.navy(c, B4.Pal.NEW), B4.cream(c, B4.Pal.NEW)) else B4.muted(c, B4.Pal.NEW), bold = i == cur).apply {
                    background = if (i == cur) B4.rounded(c, B4.blue(c, B4.Pal.NEW), 10) else B4.rounded(c, B4.soft(c, B4.Pal.NEW), 10)
                    setPadding(B4.dp(c, 10), B4.dp(c, 6), B4.dp(c, 10), B4.dp(c, 6)); isClickable = true
                    setOnClickListener { W.put(c, key, "$i"); draw() }
                }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = B4.dp(c, 4) })
            }
            g.addView(row)
        }
        seg("وحدة المسافة", "set_unit", listOf("كم", "ميل"))
        seg("العملة", "set_cur", listOf("ج.م", "رس", "د.ل"))
        seg("بداية الأسبوع", "set_week", listOf("السبت", "الأحد"))
        g.addView(B4.text(c, "الإعدادات محفوظة: وحدة المسافة والعملة وبداية الأسبوع و" + com.daftari.app.U.digits("$shown") + " أداة ظاهرة.", 10.5f, B4.muted(c, B4.Pal.NEW)).apply { setPadding(0, B4.dp(c, 10), 0, 0) })
        B4.footer(c, col, "كل الاختيارات محفوظة على الجهاز")
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "إعدادات الأدوات", "83 · إعدادات محفوظة")
        col = c0; draw(); return sv
    }
}

/** ٨٠ — الأسرة (أفراد محفوظين) */
class B4FamilyLive : Fragment() {
    private lateinit var col: LinearLayout
    private fun draw() {
        val c = requireContext(); col.removeAllViews()
        val st = W.store(c, "family_members"); val all = st.list()
        val hero = B4.card(c, col)
        val top = B4.hrow(c)
        top.addView(B4.pill(c, "الأسرة", on = true, small = true))
        top.addView(B4.text(c, "متابعة محلية على الجهاز", 11.5f, B4.muted(c, B4.Pal.NEW)).apply { setPadding(B4.dp(c, 10), 0, 0, 0) })
        hero.addView(top)
        hero.addView(B4.text(c, "أفراد الأسرة", 22f, B4.ink(c, B4.Pal.NEW), bold = true).apply { setPadding(0, B4.dp(c, 10), 0, 0) })
        hero.addView(B4.text(c, com.daftari.app.ArCount.count(all.size.toLong(), "فرد واحد", "فردان", "أفراد", "فردًا", com.daftari.app.U.arabicMode), 12f, B4.muted(c, B4.Pal.NEW)))
        val list = B4.card(c, col)
        B4.cardHead(c, list, "أفراد الأسرة", com.daftari.app.ArCount.count(all.size.toLong(), "فرد واحد", "فردان", "أفراد", "فردًا", com.daftari.app.U.arabicMode), "◉")
        if (all.isEmpty()) list.addView(B4.text(c, "مفيش أفراد. اضغط «فرد جديد».", 12f, B4.muted(c, B4.Pal.NEW)).apply {
            gravity = Gravity.CENTER; setPadding(0, B4.dp(c, 14), 0, B4.dp(c, 14))
        })
        all.forEach { o ->
            B4.hr(c, list, 6, 6)
            // ١٥ ديسمبر ٢٠٢٦: «مستمر» كانت شيب ثابت على كل صف ومفيش حالة حقيقية وراها
            // (المخزن فيه الاسم والملاحظة بس). الشيب اتشال بدل ما يبقى زينة بتكدب.
            B4.row(c, list, o.optString("name"), o.optString("note").ifBlank { "متابعة على الجهاز" }).also {
                list.getChildAt(list.childCount - 1).setOnLongClickListener {
                    com.daftari.app.ui.design.Dlg.build(requireContext()).setMessage("تحذف «" + o.optString("name") + "»؟")
                        .setPositiveButton("نعم") { _, _ -> st.remove(o.optString("id")); draw() }
                        .setNegativeButton("لا", null).show()
                    true
                }
            }
        }
        col.addView(B4.button(c, "فرد جديد") {
            W.ask(requireContext(), "فرد جديد", listOf("الاسم" to "", "ملاحظة (اختياري)" to "")) { v ->
                if (v[0].isNotBlank()) { st.add(JSONObject().put("name", v[0]).put("note", v[1])); draw() }
            }
        })
        B4.footer(c, col, "الأفراد محفوظين على الجهاز — ضغطة طويلة تحذف")
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "الأسرة", "80 · أفراد محفوظين")
        col = c0; draw(); return sv
    }
}
