package com.daftari.app.build.sys

import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import com.daftari.app.build.money.M
import com.daftari.app.build.quran.Q
import org.json.JSONObject
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.math.roundToInt

/** الدفعة ٣: SYS-43 · SYS-65 · SYS-91 · SYS-92 */

// ---------------------------------------------------------------- SYS-43
class Sys43 : Fragment() {
    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        // `s43_q` · `s43_wifi` اتشالوا (١٦ ديسمبر ٢٠٢٦): مفيش نص في السبيك بيطلب جودة تنزيل
        // يختارها المستخدم ولا قيد «واي فاي فقط». اللي بيفضل: ملفات التنزيل الناقصة (بيانات حقيقية).

        val st = S.store(c, "s43_files")
        val files = st.list()
        val f = S.section(c, col, "ملفات غير مكتملة", com.daftari.app.ArCount.count(files.size.toLong(), "ملف واحد", "ملفان", "ملفات", "ملفًا", com.daftari.app.U.arabicMode), "▤")
        if (files.isEmpty()) S.empty(c, f, "مفيش ملفات ناقصة. القائمة بتيجي من التنزيلات اللي على جهازك.")
        var doneTotal = 0.0; var allTotal = 0.0
        files.forEach { o ->
            val done = S.num(o.optString("done")); val total = S.num(o.optString("total"))
            doneTotal += done; allTotal += total
            B4.hr(c, f, 5, 4)
            val h = B4.hrow(c)
            h.addView(B4.text(c, o.optString("name"), 13.5f, B4.ink(c), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            h.addView(B4.text(c, if (total > 0) S.pct(c, done / total * 100) else "—", 12f, B4.emeraldInk(c), bold = true))
            f.addView(h)
            f.addView(B4.bar(c, if (total > 0) (done / total).toFloat() else 0f), LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) })
            f.addView(B4.text(c, S.num(o.optString("done")).toInt().toString() + " من " + total.toInt() + " كيلوبايت", 10.5f, B4.muted(c)))
            val acts = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 4) } }
            B4.addW(acts, B4.text(c, "حذف الناقص", 11.5f, B4.bad(c), bold = true).apply {
                background = B4.rounded(c, B4.soft(c), 10); setPadding(B4.dp(c, 10), B4.dp(c, 5), B4.dp(c, 10), B4.dp(c, 5)); isClickable = true
                setOnClickListener { S.confirm(requireContext(), "تحذف «" + o.optString("name") + "» الناقص؟") { st.remove(o.optString("id")); reload() } }
            }, 1f, 0)
            B4.addW(acts, B4.text(c, "كمّل", 11.5f, B4.emeraldInk(c), bold = true).apply {
                background = B4.rounded(c, B4.soft(c), 10); setPadding(B4.dp(c, 10), B4.dp(c, 5), B4.dp(c, 10), B4.dp(c, 5)); isClickable = true
                setOnClickListener { S.info(requireContext(), "التحميل مش مربوط", "الاستكمال بيحتاج التنزيل من مدير التنزيلات. الملف محفوظ في القائمة.") }
            }, 1f, 8)
            f.addView(acts)
        }
        if (files.isNotEmpty()) {
            S.kv(c, f, "المحمّل لحد الآن", doneTotal.toInt().toString() + " كيلوبايت", bold = true)
            S.kv(c, f, "الحجم الكلي", allTotal.toInt().toString() + " كيلوبايت", bold = true)
        }
        col.addView(B4.button(c, "سجّل ملف ناقص (للتجربة)", filled = false) {
            S.ask(requireContext(), "ملف ناقص", listOf("الاسم" to "", "المحمّل (ك.ب)" to "0", "الكلي (ك.ب)" to ""), setOf(1, 2)) { v ->
                if (v[0].isNotBlank()) { st.add(JSONObject().put("name", v[0]).put("done", v[1]).put("total", v[2])); reload() }
            }
        })
        B4.footer(c, col, "حسابات الحجم والنِسب محلية — التنزيل الفعلي عند الدمج")
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "الجودة والتنزيل", "SYS-43 · واي فاي وملفات ناقصة")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- SYS-65
class Sys65 : Fragment() {
    private lateinit var col: LinearLayout
    // كل مفتاح بيتقرا من المخزن اللي بيكتبه. قبل كده الأربعة كانوا بيتقروا بـ`S.store`،
    // و`S` بتفتح ملف `daftari_sys` — والقرآن بيكتب في `daftari_quran` والمال في `daftari_money`.
    // يعني تلاتة من أربعة كانوا بيقروا مفتاح مش موجود في ملفهم ويرجّعوا صفر للأبد،
    // و«بياناتك دلوقتي» كانت في الحقيقة `s136` لوحده.
    private fun counts(): Map<String, Int> = mapOf(
        "daftari_quran/q33_cards" to Q.store(requireContext(), "q33_cards").list().size,
        "daftari_quran/q35_names" to Q.store(requireContext(), "q35_names").list().size,
        "daftari_money/m21" to M.store(requireContext(), "m21").list().size,
        "daftari_sys/s136" to S.store(requireContext(), "s136").list().size
    )
    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val st = S.store(c, "s65"); val snaps = st.list()
        val now = counts()

        val s = S.section(c, col, "الرجوع عن تحديث", "محتوى قديم، بياناتك سليمة", "◉")
        S.kv(c, s, "نسخ محفوظة", com.daftari.app.U.digits(snaps.size.toString()), bold = true)
        S.kv(c, s, "بياناتك دلوقتي", now.values.sum().toString() + " سجل", bold = true, color = B4.emeraldInk(c))
        S.note(c, s, "الرجوع بيغيّر المحتوى فقط. البيانات الشخصية (البطاقات · السجل · الالتزامات) ليها نسخة عددية بتتقارن قبل وبعد — لو العدد اتغيّر، الشاشة بتقولك.")

        val acts = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) } }
        B4.addW(acts, B4.button(c, "خد نسخة أمان") {
            val o = JSONObject()
            now.forEach { (k, v) -> o.put(k, v) }
            st.add(JSONObject().put("at", LocalDateTime.now().toString().take(16)).put("counts", o.toString())
                .put("content", com.daftari.app.ui.design.UiPacks.current(c)))
            reload()
        }, 1f, 0)
        // ١٦ ديسمبر ٢٠٢٦: الزرار ده كان بيكتب مفتاح `s65_content` مفيش حد بيقراه — وعد رجوع مش حاصل.
        // المحرك الحقيقي موجود: `PackUpdate.apply` (تحقق قبل · كتابة · تحقق بعد · تراجع)
        // و`PrefsPackIo` بيكتب `ui_pack` اللي الشاشات بتقراه فعلًا. فبنشغّل اللي موجود.
        B4.addW(acts, B4.button(c, "رجوع للحزمة السابقة", filled = false) {
            val cur = com.daftari.app.ui.design.UiPacks.current(c)
            val target = com.daftari.app.ui.design.UiPacks.fallback(c)
            if (target == cur) {
                S.info(c, "مفيش حزمة تانية", "الحزمة الشغالة «" + cur + "» وهي الأساس بالفعل.")
            } else {
                S.confirm(c, "رجوع من «" + cur + "» لـ«" + target + "»؟\nالبيانات الشخصية مش هتتمسح.") {
                    val io = com.daftari.app.library.PrefsPackIo(c) { id ->
                        com.daftari.app.ui.design.UiPacks.info(id) != null
                    }
                    when (val r = com.daftari.app.library.PackUpdate.apply(target, io)) {
                        is com.daftari.app.library.PackUpdate.Result.Applied ->
                            S.info(c, "تم", "الحزمة الشغالة بقت «" + r.id + "».")
                        is com.daftari.app.library.PackUpdate.Result.RolledBack ->
                            S.info(c, "اترجّع", "الرجوع فشل، فرجعنا لـ«" + r.id + "»: " + r.reason)
                        is com.daftari.app.library.PackUpdate.Result.Rejected ->
                            S.info(c, "اترفض", "الرجوع ما اتنفذش: " + r.reason)
                    }
                    reload()
                }
            }
        }, 1f, 8)
        col.addView(acts)

        val v = S.section(c, col, "النسخ", "عدد السجلات وقت النسخة", "▤")
        if (snaps.isEmpty()) S.empty(c, v, "مفيش نسخ.")
        snaps.forEach { o ->
            B4.hr(c, v, 5, 4)
            v.addView(B4.text(c, o.optString("at") + " · حزمة " + o.optString("content"), 12.5f, B4.ink(c), bold = true))
            val before = try { JSONObject(o.optString("counts")) } catch (e: Throwable) { JSONObject() }
            now.forEach { (k, cur) ->
                val old = before.optInt(k, 0)
                val same = old == cur
                v.addView(B4.text(c, k.substringAfter("/") + ": $old → $cur " + (if (same) "✓" else "⚠"), 10.5f,
                    if (same) B4.ok(c) else B4.bad(c)))
            }
            val del = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 4) } }
            B4.addW(del, B4.text(c, "حذف النسخة", 11f, B4.bad(c), bold = true).apply {
                background = B4.rounded(c, B4.soft(c), 10); setPadding(B4.dp(c, 10), B4.dp(c, 4), B4.dp(c, 10), B4.dp(c, 4)); isClickable = true
                setOnClickListener { st.remove(o.optString("id")); reload() }
            }, 1f, 0)
            v.addView(del)
        }
        B4.footer(c, col, "مقارنة الأعداد هي الحماية: أي فرق بيظهر بالأحمر قبل ما توافق")
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "الرجوع عن تحديث", "SYS-65 · محتوى قديم وبيانات سليمة")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- SYS-91
class Sys91 : Fragment() {
    private lateinit var col: LinearLayout
    private val flags = listOf(
        Triple("المصحف والتلاوة", "core", 100),
        Triple("الأذكار والسبحة", "core", 90),
        Triple("المواقيت والقبلة", "core", 95),
        Triple("الأدوات المالية", "optional", 60),
        Triple("دورات التجويد", "optional", 40),
        Triple("المجتمع", "hidden", 20)
    )
    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val st = S.store(c, "s91")
        val on = st.list().map { it.optString("name") }.toSet()
        val enabled = flags.count { it.first in on }
        val core = flags.count { it.second == "core" }
        val coreOn = flags.count { it.second == "core" && it.first in on }

        val s = S.section(c, col, "بوابة النطاق", "الأعلام والأولوية", "⚑")
        S.kv(c, s, "مفعّل", com.daftari.app.U.digits("$enabled") + " من " + com.daftari.app.U.digits("${flags.size}"), bold = true)
        S.kv(c, s, "النواة المفعّلة", "$coreOn من $core", bold = true, color = if (coreOn == core) B4.ok(c) else B4.bad(c))
        S.kv(c, s, "البوابة", if (coreOn < core) "مقفولة — نواة ناقصة" else "مفتوحة", bold = true,
            color = if (coreOn < core) B4.bad(c) else B4.ok(c))
        S.note(c, s, "البوابة بتفتح بس لما كل أعلام النواة تكون مفعّلة. الأولوية بتحدد ترتيب الظهور في «المزيد».")

        val sorted = flags.sortedByDescending { it.third }
        val p = S.section(c, col, "جدول الأولويات", "الأعلى أول", "▦")
        sorted.forEach { f ->
            B4.hr(c, p, 4, 4)
            val r = B4.hrow(c)
            r.addView(B4.text(c, f.first, 13f, B4.ink(c), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            r.addView(B4.text(c, f.third.toString(), 12f, B4.emeraldInk(c), bold = true))
            p.addView(r)
            p.addView(B4.text(c, if (f.second == "core") "نواة" else if (f.second == "optional") "اختياري" else "مخفي", 10f, B4.muted(c)))
            B4.row(c, p, "مفعّل", "", B4.toggle(c, f.first in on)).also {
                p.getChildAt(p.childCount - 1).setOnClickListener {
                    val o = st.list().firstOrNull { it.optString("name") == f.first }
                    if (o != null) st.remove(o.optString("id")) else st.add(JSONObject().put("name", f.first))
                    reload()
                }
            }
        }
        B4.footer(c, col, "الأعلام محفوظة — التطبيق الفعلي في طبقة الميزات عند الدمج")
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "بوابة النطاق", "SYS-91 · أعلام وأولويات")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- SYS-92
class Sys92 : Fragment() {
    private lateinit var col: LinearLayout
    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val p = S.prefs(c)
        // `s92_day` اتشال (١٦ ديسمبر ٢٠٢٦): بداية النهار مش إعداد مستخدم في السبيك —
        // التبديل التلقائي بالوقت مطلوب، ومصدره مواقيت الصلاة مش ساعة يكتبها المستخدم.
        val dayStart = "06:00"
        val nightStart = p.get("s92_night", "18:00")
        // ١٦ ديسمبر ٢٠٢٦: `s92_calm` بقى `Prefs.reduceMotion` — نفس المفتاح اللي
        // Gate/TouchFx/MeshDrawable بيقروا منه فعلًا، فالسويتش بيوقف الحركة في التطبيق كله.
        // ⚠ قاعدة ساعات الهدوء: الهدوء بيكتم **التنبيهات العادية**، ومش بيكتم **الأذان**
        //    (ReminderSound.play). ساعات الهدوء نفسها هي Prefs.quietFrom/quietTo.
        val calm = try { com.daftari.app.data.Prefs(c).reduceMotion } catch (e: Throwable) { false }
        // الافتراضي «الزخارف ظاهرة» — كان true يعني مخفية، وده عكس المطلوب.
        val noPattern = p.getBool("s92_pattern", false)
        val lowContrast = p.getBool("s92_contrast", false)
        val now = LocalTime.now()
        fun parse(s: String): LocalTime = try { LocalTime.parse(s) } catch (e: Throwable) { LocalTime.of(6, 0) }
        val d = parse(dayStart); val n = parse(nightStart)
        val isNight = if (d.isBefore(n)) now.isBefore(d) || !now.isBefore(n) else now.isBefore(d) && !now.isBefore(n)
        val nextChange = if (isNight) d else n
        var target = LocalDateTime.of(LocalDateTime.now().toLocalDate(), nextChange)
        if (!target.isAfter(LocalDateTime.now())) target = target.plusDays(1)
        val mins = Duration.between(LocalDateTime.now(), target).toMinutes()

        val s = S.section(c, col, "الجدول البصري", "نهار وليل", "◉")
        S.kv(c, s, "بداية النهار", dayStart, bold = true)
        S.kv(c, s, "بداية الليل", nightStart, bold = true)
        S.kv(c, s, "الوضع الحالي", if (isNight) "ليلي" else "نهاري", bold = true, color = B4.emeraldInk(c))
        S.kv(c, s, "باقي للتبديل", "$mins دقيقة", bold = true)
        val acts = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) } }
        B4.addW(acts, B4.button(c, "تعديل بداية الليل", filled = false) {
            S.ask(requireContext(), "بداية الليل (HH:mm)", listOf("الوقت" to nightStart)) { v -> p.put("s92_night", v[0]); reload() }
        }, 1f, 8)
        col.addView(acts)

        val cal = S.section(c, col, "الهدوء الحسي", "تقليل الإثارة البصرية", "▦")
        B4.row(c, cal, "هدوء حسي", "يخفف الألوان والحركة", B4.toggle(c, calm)).also {
            cal.getChildAt(cal.childCount - 1).setOnClickListener {
                try { com.daftari.app.data.Prefs(c).reduceMotion = !calm } catch (e: Throwable) { }
                reload()
            }
        }
        B4.row(c, cal, "إخفاء الزخارف", "خلفيات مسطحة", B4.toggle(c, noPattern)).also {
            cal.getChildAt(cal.childCount - 1).setOnClickListener { p.putBool("s92_pattern", !noPattern); reload() }
        }
        B4.row(c, cal, "تباين منخفض", "نص أهدى", B4.toggle(c, lowContrast)).also {
            cal.getChildAt(cal.childCount - 1).setOnClickListener { p.putBool("s92_contrast", !lowContrast); reload() }
        }
        S.kv(c, cal, "عدد خيارات الهدوء المفعّلة", listOf(calm, noPattern, lowContrast).count { it }.toString() + " من 3", bold = true)

        val prev = S.section(c, col, "معاينة", "نفس الخيارات على كارت", "▤")
        // ١٦ ديسمبر ٢٠٢٦: «تباين منخفض» = أسطح أهدى، والنص يفضل AA.
        // قبل كده كان بيخفّض نص العنوان لـmuted — ده تخفيض نص مش سطح، واتصلح.
        val box = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            background = B4.rounded(c, if (lowContrast || calm) B4.soft(c) else B4.cream(c), 14)
            setPadding(B4.dp(c, 14), B4.dp(c, 14), B4.dp(c, 14), B4.dp(c, 14))
        }
        box.addView(B4.text(c, "الفجر", 15f, B4.ink(c), bold = true))
        box.addView(B4.text(c, "5:09 صباحًا", 13f, B4.muted(c)))
        prev.addView(box)
        S.note(c, prev, "المعاينة بتتغيّر مع كل خيار: الخلفية والزخرفة والتباين. الحساب: الوقت الحالي مقابل بداية النهار والليل.")
        B4.footer(c, col, "الجدول والهدوء محفوظين — التطبيق على الواجهة عند الدمج")
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "الجدول البصري", "SYS-92 · نهاري/ليلي وهدوء حسي")
        col = c0; reload(); return sv
    }
}
