package com.daftari.app.build.sys

import android.graphics.Color
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONObject
import kotlin.math.roundToInt

/** الدفعة ١: SYS-28 · SYS-54 · SYS-103 · SYS-136 */

// ---------------------------------------------------------------- SYS-28
class Sys28 : Fragment() {
    private lateinit var col: LinearLayout
    // السبيك: «ثلاثة أنماط كثافة: مريح، متوازن، مضغوط» — «كروت» ماكانتش في السبيك.
    private val modes = listOf("مريح", "متوازن", "مضغوط")
    private val sizes = listOf("عادي", "كبير", "أكبر")

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val p = S.prefs(c)
        val mode = p.getInt("s28_mode", 0)
        // `s28_size` اتشال (١٦ ديسمبر ٢٠٢٦): حجم الخط الحقيقي هو `font_pct` في prefs الـtools،
        // و`MainActivity.attachBaseContext` بيقراه ويحطه في cfg.fontScale. الكنترول يفضل ويكتب font_pct بس.
        val fp = com.daftari.app.tools.T.sp(c).getInt("font_pct", 100)
        val size = when { fp >= 130 -> 2; fp >= 115 -> 1; else -> 0 }
        // القيم من المحرك الحقيقي اللي الصفوف بتقراه — مش حسابات محلية.
        val rowH = com.daftari.app.ui.design.Density.rowH(c)
        val padV = com.daftari.app.ui.design.Density.padV(c)
        val textSp = when (size) { 0 -> 14f; 1 -> 16f; else -> 18f }

        val s = S.section(c, col, "طريقة عرض القوائم", "الشكل والكثافة", "▦")
        s.addView(S.seg(c, modes, mode) { p.putInt("s28_mode", it); reload() })
        val sizeRow = S.seg(c, sizes, size) { i ->
            com.daftari.app.tools.T.sp(c).edit().putInt("font_pct", listOf(100, 115, 130)[i]).apply()
            try { requireActivity().recreate() } catch (e: Throwable) { reload() }
        }
        sizeRow.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) }
        s.addView(sizeRow)
        S.kv(c, s, "ارتفاع الصف", "$rowH dp", bold = true)
        S.kv(c, s, "حشو رأسي", "$padV dp")
        S.kv(c, s, "حجم النص", "${textSp.toInt()} sp", bold = true)
        S.kv(c, s, "صفوف في الشاشة (تقدير 640dp)", ((640 - 120) / (rowH + 2 * padV)).toString(), bold = true, color = B4.gold(c))

        val prev = S.section(c, col, "معاينة", "نفس الإعداد على قائمة تجريبية", "◉")
        listOf("الفجر", "الظهر", "العصر", "المغرب", "العشاء").forEach { name ->
            val row = LinearLayout(c).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                background = if (mode == 2) B4.rounded(c, B4.soft(c, B4.Pal.NEW), 14) else null
                setPadding(B4.dp(c, 10), B4.dp(c, padV), B4.dp(c, 10), B4.dp(c, padV))
                layoutParams = LinearLayout.LayoutParams(-1, B4.dp(c, rowH)).apply { topMargin = B4.dp(c, if (mode == 1) 0 else 6) }
            }
            row.addView(B4.text(c, name, textSp, B4.ink(c, B4.Pal.NEW), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(B4.text(c, "5:09 ص", textSp - 2, B4.muted(c, B4.Pal.NEW)))
            prev.addView(row)
            if (mode != 2) B4.hr(c, prev, 0, 0)
        }
        S.note(c, prev, "الأرقام فوق محسوبة من الاختيار: ارتفاع الصف والحشو وحجم النص وعدد الصفوف في الشاشة.")
        B4.footer(c, col, "الإعداد محفوظ على جهازك وبيتطبّق على القوائم.")
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "عرض القوائم", "SYS-28 · الشكل والكثافة")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- SYS-54
class Sys54 : Fragment() {
    private lateinit var col: LinearLayout
    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val p = S.prefs(c)
        // `s54_reduce` كان مفتاح ميت. النظام الحقيقي موجود: `Prefs.reduceMotion`، و`Gate.still()`
        // و`TouchFx` وMeshLogic وMeshDrawable وDayFragment بيقروه (١٣ موضع في ٨ ملفات).
        val reduce = com.daftari.app.data.Prefs(c).reduceMotion
        val scale = if (reduce) 0.0 else 1.0

        val s = S.section(c, col, "تقليل الحركة", "بيوقف الانتقالات والحركات", "◉")
        B4.row(c, s, "تقليل الحركة", if (reduce) "مفعّل" else "مقفول", B4.toggle(c, reduce)).also {
            s.getChildAt(s.childCount - 1).
                setOnClickListener { com.daftari.app.data.Prefs(c).reduceMotion = !reduce; reload() }
        }
        S.kv(c, s, "معامل المدة", if (reduce) "0× (فوري)" else "1× (عادي)", bold = true, color = if (reduce) B4.ok(c) else B4.muted(c, B4.Pal.NEW))

        val t = S.section(c, col, "المدد المحسوبة", "قبل وبعد", "▤")
        val base = listOf("انتقال الشاشة" to 350, "فتح البطاقة (بوابة)" to 280, "تمرير سلس" to 200, "نبض الزر" to 90)
        base.forEach { (name, ms) ->
            val now = (ms * scale).roundToInt()
            S.kv(c, t, name, "$ms ms → $now ms", bold = true, color = if (reduce) B4.ok(c) else B4.ink(c, B4.Pal.NEW))
        }
        S.note(c, t, "لما يبقى مفعّل: كل المدد بتبقى صفر، فالمحتوى بيظهر فورًا بدل ما يتحرك. الإعداد ده بيحترم كمان «تقليل الحركة» في إعدادات النظام.")
        B4.footer(c, col, "اختيار المستخدم بيتقدّم على الافتراضي")
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "تقليل الحركة", "SYS-54 · إيقاف الانتقالات")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- SYS-103
class Sys103 : Fragment() {
    private lateinit var col: LinearLayout
    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val p = S.prefs(c)
        val level = p.getInt("s103_level", 0).coerceIn(0, 100)
        val alpha = (level / 100.0 * 0.35 * 255).roundToInt()
        val r = 255
        val g = (255 - (255 - 170) * level / 100.0).roundToInt()
        val b = (255 - (255 - 80) * level / 100.0).roundToInt()
        val tint = Color.argb(alpha, r, g, b)
        val kelvin = (6500 - 3500 * level / 100.0).roundToInt()

        val s = S.section(c, col, "دفء القراءة الليلية", "تخفيف الإضاءة الزرقاء", "◉")
        S.kv(c, s, "المستوى", "$level%", bold = true, color = B4.gold(c))
        S.kv(c, s, "حرارة اللون التقديرية", "$kelvin كلفن", bold = true)
        S.kv(c, s, "شفافية الطبقة", "$alpha من 255", bold = true)
        S.kv(c, s, "لون الطبقة", "RGB($r, $g, $b)", bold = true)
        val steps = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 10) } }
        listOf(0, 25, 50, 75, 100).forEach { v ->
            steps.addView(B4.text(c, "$v%", 11f, if (v == level) B4.fgOn(c, B4.navy(c, B4.Pal.NEW), B4.cream(c, B4.Pal.NEW)) else B4.muted(c, B4.Pal.NEW), bold = true).apply {
                gravity = Gravity.CENTER
                background = if (v == level) B4.rounded(c, B4.blue(c, B4.Pal.NEW), 10) else B4.rounded(c, B4.soft(c, B4.Pal.NEW), 10)
                setPadding(B4.dp(c, 8), B4.dp(c, 6), B4.dp(c, 8), B4.dp(c, 6))
                isClickable = true
                setOnClickListener {
                    p.putInt("s103_level", v)
                    // الطبقة بتترسم في MainActivity.onResume، فبنعيد تشغيل الشاشة عشان تظهر فورًا.
                    try { requireActivity().recreate() } catch (e: Throwable) { reload() }
                }
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = B4.dp(c, 4) })
        }
        s.addView(steps)

        val prev = S.section(c, col, "معاينة", "الطبقة فوق نص", "▦")
        val box = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            background = B4.rounded(c, B4.cream(c, B4.Pal.NEW), 14)
            setPadding(B4.dp(c, 14), B4.dp(c, 14), B4.dp(c, 14), B4.dp(c, 14))
            layoutParams = LinearLayout.LayoutParams(-1, -2)
        }
        box.addView(B4.text(c, "﴿ وَقُل رَّبِّ زِدْنِي عِلْمًا ﴾", 18f, B4.ink(c, B4.Pal.NEW), amiri = true))
        box.addView(B4.text(c, "نص تجريبي للمعاينة بس — الطبقة الدافئة بتتغطّى فوق الشاشة كلها في الوضع الليلي.", 11.5f, B4.ink(c, B4.Pal.NEW)).apply { setPadding(0, B4.dp(c, 8), 0, 0) })
        val overlay = View(c).apply { setBackgroundColor(tint) }
        val frame = android.widget.FrameLayout(c)
        frame.addView(box, android.widget.FrameLayout.LayoutParams(-1, -2))
        frame.addView(overlay, android.widget.FrameLayout.LayoutParams(-1, -2))
        prev.addView(frame)
        S.note(c, prev, "الطبقة محسوبة من المستوى: الشفافية = المستوى × 0.35، واللون بيتدرّج من الأبيض للأصفر الدافي. مفيش تعديل على إضاءة الجهاز نفسه — الطبقة داخل التطبيق بس.")
        B4.footer(c, col, "الحساب شفاف: المستوى → لون وشفافية وحرارة لون")
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "دفء القراءة", "SYS-103 · تخفيف الإضاءة الزرقاء")
        col = c0; reload(); return sv
    }
}

// ---------------------------------------------------------------- SYS-136
class Sys136 : Fragment() {
    private lateinit var col: LinearLayout
    private val questions = listOf(
        "كل نص في الشاشة إما من التصميم أو من إدخال المستخدم — مفيش نص مؤلَّف؟",
        "كل رقم مربوط أو محسوب من بيانات — مفيش رقم تجريبي ثابت؟",
        "الحالات الفارغة والتحميل والخطأ موجودة ومكتوبة؟",
        "كل إجراء بيحفظ فعليًا، وكل زر بيعمل حاجة؟",
        "مقروءة بالعربي RTL بتباين كافٍ، ومفهومة بلا شرح خارجي؟"
    )
    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val st = S.store(c, "s136"); val all = st.list()
        val accepted = all.count { it.optInt("score", 0) == 5 }

        val s = S.section(c, col, "ميزان الشاشة", "خمسة أسئلة قبل التسليم", "⚖")
        S.kv(c, s, "شاشات مرّت على الميزان", com.daftari.app.U.digits(all.size.toString()), bold = true)
        S.kv(c, s, "مقبولة (5/5)", accepted.toString(), bold = true, color = B4.ok(c))
        S.kv(c, s, "مرفوضة", (all.size - accepted).toString(), bold = true, color = if (all.size > accepted) B4.bad(c) else B4.muted(c, B4.Pal.NEW))
        S.kv(c, s, "نسبة القبول", if (all.isEmpty()) "—" else S.pct(c, accepted * 100.0 / all.size), bold = true, color = B4.gold(c))

        val q = S.section(c, col, "الأسئلة", "أكتر سؤال بيوقّع الشاشات", "☰")
        questions.forEachIndexed { i, text ->
            val fails = all.count { o -> !o.optBoolean("q$i", false) }
            B4.hr(c, q, 4, 4)
            q.addView(B4.text(c, "${i + 1}. $text", 11.5f, B4.ink(c, B4.Pal.NEW)))
            // «فشل في ٠ من ٠» مش جملة: مفيش قياس أصلًا. الفاضي ليه كلامه.
            q.addView(B4.text(c, if (all.isEmpty()) "لسه ما اتقاسش حاجة" else "فشل في " + com.daftari.app.U.digits("$fails") + " من " + com.daftari.app.U.digits("${all.size}"), 10.5f, if (fails > 0) B4.bad(c) else B4.muted(c, B4.Pal.NEW), bold = true))
        }

        val list = S.section(c, col, "الشاشات", com.daftari.app.ArCount.count(all.size.toLong(), "سجل واحد", "سجلان", "سجلات", "سجلًا", com.daftari.app.U.arabicMode), "▤")
        if (all.isEmpty()) S.empty(c, list, "مفيش شاشة اتوزنت لسه. اضغط «وزن شاشة».")
        all.forEach { o ->
            B4.hr(c, list, 5, 4)
            val h = B4.hrow(c)
            h.addView(B4.text(c, o.optString("name"), 14f, B4.ink(c, B4.Pal.NEW), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            val score = o.optInt("score", 0)
            h.addView(B4.text(c, "$score / 5", 13f, if (score == 5) B4.ok(c) else B4.bad(c), bold = true))
            list.addView(h)
            list.addView(B4.text(c, o.optString("date") + (if (o.optString("note").isNotBlank()) " · " + o.optString("note") else ""), 10.5f, B4.muted(c, B4.Pal.NEW)))
            h.setOnLongClickListener { S.confirm(requireContext(), "تحذف السجل؟") { st.remove(o.optString("id")); reload() }; true }
        }
        col.addView(B4.button(c, "وزن شاشة") { weigh() })
        S.note(c, list, "القاعدة: الشاشة مقبولة بس لو 5/5. أي «لأ» = مرفوضة، مهما كان الشكل حلو.")
        B4.footer(c, col, "أداة قرار: خمسة أسئلة، نتيجة واحدة")
    }

    private fun weigh() {
        val c = requireContext()
        val name = arrayOf("")
        S.ask(c, "اسم الشاشة", listOf("اسم الشاشة" to "")) { v -> name[0] = v[0]; if (v[0].isNotBlank()) askQ(0, BooleanArray(5), name[0]) }
    }

    private fun askQ(i: Int, answers: BooleanArray, screen: String) {
        val c = requireContext()
        if (i >= questions.size) {
            val score = answers.count { it }
            S.ask(c, "ملاحظة (اختياري)", listOf("ملاحظة" to "")) { v ->
                S.store(c, "s136").add(JSONObject().put("name", screen).put("score", score)
                    .put("date", S.today().toString()).put("note", v[0])
                    .put("q0", answers[0]).put("q1", answers[1]).put("q2", answers[2])
                    .put("q3", answers[3]).put("q4", answers[4]))
                S.info(c, if (score == 5) "مقبولة" else "مرفوضة", "$screen\n$score من 5\n\n" +
                    if (score == 5) "الشاشة عدّت الميزان." else "الشاشة مرفوضة — صلّح الأسئلة اللي جاوبت عليها «لأ».")
                reload()
            }
            return
        }
        com.daftari.app.ui.design.Dlg.build(c)
            .setTitle("سؤال ${i + 1} من 5 · $screen")
            .setMessage(questions[i])
            .setPositiveButton("نعم") { _, _ -> answers[i] = true; askQ(i + 1, answers, screen) }
            .setNegativeButton("لأ") { _, _ -> answers[i] = false; askQ(i + 1, answers, screen) }
            .setCancelable(false)
            .show()
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "ميزان الشاشة", "SYS-136 · خمسة أسئلة قبل التسليم")
        col = c0; reload(); return sv
    }
}
