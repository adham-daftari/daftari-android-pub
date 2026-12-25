package com.daftari.app.build.sys

import android.graphics.Color
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import kotlin.math.pow
import kotlin.math.roundToInt

/** الدفعة ٤: SYS-95 · SYS-97 · SYS-104 · SYS-137 */

// ---------------------------------------------------------------- SYS-95
class Sys95 : Fragment() {
    private lateinit var col: LinearLayout
    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val p = S.prefs(c)
        // ١٦ ديسمبر ٢٠٢٦: `s95_interval` و`s95_adhan` كانوا قيم في شاشة عرض. السبيك:
        // «تنبيه قبل الأذان بوقت يختاره المستخدم» و«تنبيه عند الإقامة» — والمكان الحقيقي
        // هو تفضيلات المحرك: `Prefs.preReminderMin` (AdhanScheduler:51) و`Prefs.iqamaOn`
        // (PrayerPlus:102). الكنترول بقى بيكتب فيهم ويقرا منهم.
        val prefs = com.daftari.app.data.Prefs(c)
        val interval = prefs.preReminderMin
        // ١٦ ديسمبر ٢٠٢٦: كنترول «استيقاظ دقيق» اتشال — السبيك مبيطلبش من المستخدم يختار ده.
        // القاعدة داخليًا: AlarmGuard.set بيستخدم setExactAndAllowWhileIdle لو الصلاحية ممنوحة،
        // وsetAndAllowWhileIdle لو مش ممنوحة (AlarmGuard.kt:41-58). الشاشة بتعرض الحالة بس.
        val exact = try { com.daftari.app.prayer.AlarmGuard.canExact(c) } catch (e: Throwable) { false }
        val adhan = prefs.iqamaOn

        val wakeups = (1440.0 / interval).roundToInt()
        val costPerWake = if (exact) 0.045 else 0.02
        val daily = wakeups * costPerWake
        val weekly = daily * 7

        val s = S.section(c, col, "ميزانية البطارية", "الاستيقاظ والتكلفة", "◉")
        S.kv(c, s, "الفاصل", "$interval دقيقة", bold = true)
        S.kv(c, s, "استيقاظات في اليوم", wakeups.toString(), bold = true, color = B4.emeraldInk(c))
        S.kv(c, s, "تكلفة الاستيقاظ الواحد", "$costPerWake% تقديري")
        S.kv(c, s, "تقدير الاستهلاك اليومي", S.fmt(c, "%.2f", daily) + "%", bold = true)
        // اللون كان مربوط بـ`bad` مش بالرقم: أي تقدير، حتى ٠٪، بيطلع أحمر. بقى بعتبة.
        S.kv(c, s, "تقدير أسبوعي", S.fmt(c, "%.1f", weekly) + "%", bold = true,
            color = if (weekly < 5.0) B4.ok(c) else if (weekly < 15.0) B4.emeraldInk(c) else B4.bad(c))
        val steps = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) } }
        listOf(5, 15, 30, 60).forEach { v ->
            steps.addView(B4.text(c, "$v د", 11f, if (v == interval) B4.fgOn(c, B4.blue(c), B4.cream(c)) else B4.muted(c), bold = true).apply {
                gravity = Gravity.CENTER
                background = if (v == interval) B4.rounded(c, B4.blue(c), 10) else B4.rounded(c, B4.soft(c), 10)
                setPadding(B4.dp(c, 8), B4.dp(c, 6), B4.dp(c, 8), B4.dp(c, 6)); isClickable = true
                setOnClickListener { prefs.preReminderMin = v; reschedule(c); reload() }
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = B4.dp(c, 4) })
        }
        s.addView(steps)
        B4.row(c, s, "دقة الاستيقاظ", if (exact) "دقيق (الصلاحية ممنوحة)" else "تقريبي (الصلاحية مقفولة)", null)
        B4.row(c, s, "أذان صوتي", "بيصحّي الجهاز في وقت الصلاة", B4.toggle(c, adhan)).also {
            s.getChildAt(s.childCount - 1).setOnClickListener { prefs.iqamaOn = !adhan; reschedule(c); reload() }
        }
        S.note(c, s, "الاستيقاظ الدقيق بيمنع تجميع التنبيهات، فالتكلفة أعلى. الأرقام تقديرية (0.02% لكل استيقاظ عادي، 0.045% للدقيق) وبتتغيّر مع الجهاز.")
        B4.footer(c, col, "تقدير حسابي واضح — مش قياس فعلي للبطارية")
    }
    /** التغيير لازم يعيد جدولة المنبهات، وإلا القيمة تتغيّر والسلوك يفضل زي ما هو. */
    private fun reschedule(c: android.content.Context) {
        try { com.daftari.app.prayer.AdhanScheduler.reschedule(c) } catch (e: Throwable) { }
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "ميزانية البطارية", "SYS-95 · الاستيقاظ والتكلفة")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- SYS-97
class Sys97 : Fragment() {
    private lateinit var col: LinearLayout
    private fun lum(color: Int): Double {
        fun ch(v: Int): Double {
            val s = v / 255.0
            return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * ch(Color.red(color)) + 0.7152 * ch(Color.green(color)) + 0.0722 * ch(Color.blue(color))
    }
    private fun contrast(a: Int, b: Int): Double {
        val la = lum(a); val lb = lum(b)
        val hi = maxOf(la, lb); val lo = minOf(la, lb)
        return (hi + 0.05) / (lo + 0.05)
    }
    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        // ١٦ ديسمبر ٢٠٢٦: `s97_pack` كان رقم في شاشة عرض. المحرك الحقيقي هو UiPacks:
        // المفتاح `ui_pack` في prefs «daftari»، وThemer بيقراه. الحزم المتاحة بس هي اللي تتفعّل.
        val cur = com.daftari.app.ui.design.UiPacks.current(c)
        val bg = B4.navy(c)
        val card = B4.cream(c)
        val ink = B4.ink(c)
        val gold = B4.emeraldInk(c)

        val s = S.section(c, col, "حزم الواجهة", "لغة بصرية لكل حزمة", "◉")
        S.kv(c, s, "الحزمة الشغالة", com.daftari.app.ui.design.UiPacks.info(cur)?.name ?: cur, bold = true, color = gold)
        com.daftari.app.ui.design.UiPacks.ALL.forEach { info ->
            B4.hr(c, s, 5, 4)
            val r = B4.hrow(c)
            r.addView(B4.text(c, info.name, 13f, B4.ink(c), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            val st = when (info.status) { "available" -> "متاحة"; "building" -> "تحت الإنشاء"; else -> "مخططة" }
            r.addView(B4.text(c, st, 10.5f, if (info.status == "available") B4.ok(c) else B4.muted(c), bold = true))
            s.addView(r)
            if (info.note.isNotBlank()) s.addView(B4.text(c, info.note, 10.5f, B4.muted(c)))
            if (info.id == cur) {
                s.addView(B4.text(c, "الشغالة دلوقتي", 10.5f, B4.emeraldInk(c), bold = true))
            } else if (info.status == "available") {
                s.addView(B4.text(c, "استخدم الحزمة دي", 11f, B4.blue(c), bold = true).apply {
                    isClickable = true
                    setOnClickListener {
                        val ok = com.daftari.app.ui.design.UiPacks.set(c, info.id)
                        S.info(c, if (ok) "تم" else "مش متاحة",
                            if (ok) "الحزمة بقت «" + info.name + "»." else "الحزمة دي مش مبنية لسه — مفيش تبديل.")
                        reload()
                    }
                })
            }
        }
        S.kv(c, s, "تباين النص على الكارت", S.fmt(c, "%.2f:1", contrast(ink, card)), bold = true,
            color = if (contrast(ink, card) >= 4.5) B4.ok(c) else B4.bad(c))
        S.kv(c, s, "تباين النص على الخلفية", S.fmt(c, "%.2f:1", contrast(B4.cream(c), bg)), bold = true,
            color = if (contrast(B4.cream(c), bg) >= 4.5) B4.ok(c) else B4.bad(c))
        S.kv(c, s, "تباين الذهبي على الكارت", S.fmt(c, "%.2f:1", contrast(gold, card)), bold = true,
            color = if (contrast(gold, card) >= 3.0) B4.ok(c) else B4.bad(c))
        S.note(c, s, "التباين محسوب بمعادلة WCAG: (الأفتح + 0.05) ÷ (الأغمق + 0.05). الحد المقبول للنص 4.5:1 وللعناصر الكبيرة 3:1.")

        val prev = S.section(c, col, "معاينة", "نفس المكوّنات بالحزمة", "▦")
        val stage = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            background = B4.rounded(c, bg, 18)
            setPadding(B4.dp(c, 12), B4.dp(c, 12), B4.dp(c, 12), B4.dp(c, 12))
        }
        stage.addView(B4.text(c, "المواقيت", 16f, B4.fgOn(c, bg, B4.cream(c)), bold = true))
        val inner = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            background = B4.rounded(c, card, 14)
            setPadding(B4.dp(c, 12), B4.dp(c, 10), B4.dp(c, 12), B4.dp(c, 10))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) }
        }
        inner.addView(B4.text(c, "الفجر", 13f, ink, bold = true))
        // ١٧ ديسمبر ٢٠٢٦: `pack` كان من المفتاح المشيول `s97_pack`. الحالة بقت من
        // `UiPacks`: لو مفيش حزمة متاحة، المعاينة بتبقى رمادية (زي السلوك القديم عند pack=0).
        val hasPack = com.daftari.app.ui.design.UiPacks.ALL.any { it.status == "available" }
        inner.addView(B4.text(c, "5:09 صباحًا", 12f, if (!hasPack) B4.muted(c) else ink))
        inner.addView(B4.text(c, "باقي 23 دقيقة", 10.5f, gold, bold = true))
        stage.addView(inner)
        prev.addView(stage)
        B4.footer(c, col, "الحزمة محفوظة — التطبيق الكامل على الثيم عند الدمج")
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "حزمة «نور»", "SYS-97 · لغة بصرية ثانية")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- SYS-104
class Sys104 : Fragment() {
    private lateinit var col: LinearLayout
    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        // `s104_ram` اتشال (١٦ ديسمبر ٢٠٢٦): السبيك بيقول «قياس الفتح على جهاز بذاكرة ٢ جيجا» —
        // ده قياس مطوّر مش إدخال مستخدم. بنقرا ذاكرة الجهاز الحقيقية من النظام.
        val ram = deviceRamGb(c)
        // `s104_api` كان مفتاح بلا كاتب: `p.getInt(…, 26)` بترجّع الثابت 26 دايمًا،
        // فـ`api < 26` مستحيل تتحقق. الرقم اللي الشاشة بتتكلم عنه موجود فعلًا في النظام —
        // فبنقراه من النظام بدل ما نخترعه.
        val api = android.os.Build.VERSION.SDK_INT
        val lite = ram <= 2 || api < 26

        val off = ArrayList<String>()
        if (lite) { off.add("الانتقالات والحركات"); off.add("الزخارف والخلفيات"); off.add("مصحف بدقة عالية"); off.add("تحميل مسبق للصفحات") }
        val budget = ram * 1024 / 8

        val s = S.section(c, col, "إصدار «لايت»", "للأجهزة الضعيفة", "◉")
        S.kv(c, s, "الذاكرة", "$ram جيجا", bold = true)
        S.kv(c, s, "أقل إصدار أندرويد", "API $api", bold = true)
        S.kv(c, s, "الوضع", if (lite) "لايت" else "كامل", bold = true, color = if (lite) B4.emeraldInk(c) else B4.ok(c))
        S.kv(c, s, "ميزانية الذاكرة التقديرية", "$budget ميجا", bold = true)
        S.kv(c, s, "ميزات مقفولة", com.daftari.app.U.digits(off.size.toString()), bold = true)
        S.note(c, s, "القاعدة: لايت لو ذاكرة الجهاز ≤ 2 جيجا أو أقل من API 26. ميزانية الذاكرة = الذاكرة ÷ 8. الرقم مقروء من النظام، مفيش إدخال من المستخدم.")

        val l = S.section(c, col, "اللي بيتقفل في لايت", com.daftari.app.ArCount.count(off.size.toLong(), "ميزة واحدة", "ميزتان", "ميزات", "ميزة", com.daftari.app.U.arabicMode), "▤")
        if (off.isEmpty()) S.empty(c, l, "مفيش حاجة مقفولة — الوضع كامل.")
        off.forEach { l.addView(B4.text(c, "· $it", 12f, B4.ink(c)).apply { setPadding(0, B4.dp(c, 4), 0, 0) }) }
        B4.footer(c, col, "الاختيار من الذاكرة والإصدار — القرار محسوب ومعلن")
    }
    /** ذاكرة الجهاز الفيزيائية بالجيجا، مقرّبة لأقرب جيجا (totalMem على جهاز ٢ جيجا بيقول ~1.8). */
    private fun deviceRamGb(c: android.content.Context): Int {
        val gb = try {
            val am = c.getSystemService(android.content.Context.ACTIVITY_SERVICE) as android.app.ActivityManager
            val mi = android.app.ActivityManager.MemoryInfo(); am.getMemoryInfo(mi)
            (mi.totalMem + 512L * 1024 * 1024) / (1024L * 1024 * 1024)
        } catch (e: Throwable) { 0L }
        return gb.toInt().coerceIn(1, 64)
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "إصدار «لايت»", "SYS-104 · للأجهزة الضعيفة")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- SYS-137
class Sys137 : Fragment() {
    private lateinit var col: LinearLayout
    private val pledges = listOf(
        "مفيش إعلانات ولا حزم إعلانية" to true,
        "مفيش شراء داخل التطبيق ولا اشتراك" to true,
        "مفيش حساب ولا تسجيل دخول إجباري" to true,
        "مفيش بيع بيانات ولا تتبّع لأغراض تجارية" to true,
        "مفيش ميزة مدفوعة مخفية" to true,
        "المحتوى الشرعي بمصادره ومش بيتباع" to true
    )
    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        // `s137_date` اتشال (١٦ ديسمبر ٢٠٢٦): زرار «سجّل تحقق النهاردة» كان بيكتب تاريخ
        // مفيش حد بيقراه. العهد نفسه يفضل معروض.
        val kept = pledges.count { it.second }

        val s = B4.card(c, col, goldBorder = true)
        s.addView(B4.text(c, "عهد المجانية الكاملة", 20f, B4.ink(c), bold = true))
        s.addView(B4.text(c, "التطبيق مجاني بالكامل: مفيش إعلانات، مفيش شراء، مفيش حساب، ومفيش بيع بيانات. اللي بيدخل التطبيق بيفضل على جهازك.", 12f, B4.ink(c)).apply { setPadding(0, B4.dp(c, 8), 0, 0) })
        S.kv(c, s, "بنود العهد الملتزم بها", "$kept من ${pledges.size}", bold = true, color = if (kept == pledges.size) B4.ok(c) else B4.bad(c))

        val l = S.section(c, col, "البنود", "كل بند وله حالة", "☰")
        pledges.forEach { (text, ok) ->
            B4.hr(c, l, 4, 4)
            val r = B4.hrow(c)
            r.addView(B4.text(c, text, 12.5f, B4.ink(c)), LinearLayout.LayoutParams(0, -2, 1f))
            r.addView(B4.text(c, if (ok) "ملتزم" else "مخالف", 10.5f, if (ok) B4.ok(c) else B4.bad(c), bold = true))
            l.addView(r)
        }
        S.note(c, l, "البنود دي إعلان من فريق التطبيق، مش فحص آلي. التطبيق ما فيهوش إعلانات ولا دفع ولا أذونات تتبّع.")

        B4.footer(c, col, "العهد بيتعرض في «حول التطبيق» — مفيش شرط جزائي، التزام معلن")
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "عهد المجانية", "SYS-137 · في شاشة «حول التطبيق»")
        col = c0; reload(); return sv
    }
}
