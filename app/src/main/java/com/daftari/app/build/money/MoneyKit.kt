package com.daftari.app.build.money

import com.daftari.app.U

import android.app.AlertDialog
import android.content.Context
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import com.daftari.app.build.blk4.B4
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.Locale

/**
 * عدة وحدات MONEY: تخزين محلي + إدخال + حساب + عرض على نفس لوحة الحزمة ٤.
 * مفيش أي ملف مشترك بيتعدّل من هنا: التخزين في SharedPreferences خاص بالوحدات دي.
 */
object M {

    /** تخزين قائمة كائنات JSON محليًا (مفتاح لكل وحدة) */
    class Store(private val c: Context, private val key: String) {
        private fun sp() = c.getSharedPreferences("daftari_money", Context.MODE_PRIVATE)
        fun list(): MutableList<JSONObject> {
            val out = ArrayList<JSONObject>()
            try {
                val a = JSONArray(sp().getString(key, "[]"))
                for (i in 0 until a.length()) out.add(a.getJSONObject(i))
            } catch (e: Throwable) { }
            return out
        }
        fun save(l: List<JSONObject>) {
            val a = JSONArray(); l.forEach { a.put(it) }
            sp().edit().putString(key, a.toString()).apply()
        }
        fun add(o: JSONObject): JSONObject {
            o.put("id", "m" + System.currentTimeMillis() + (Math.random() * 1000).toInt())
            val l = list(); l.add(o); save(l); return o
        }
        fun update(id: String, f: (JSONObject) -> Unit) {
            val l = list(); l.firstOrNull { it.optString("id") == id }?.let(f); save(l)
        }
        fun remove(id: String) { save(list().filter { it.optString("id") != id }) }
        fun clear() { save(emptyList()) }
    }

    fun store(c: Context, key: String) = Store(c, key)

    /** أرقام عربية/فارسية → لاتينية، وشيل الفواصل ورموز العملة */
    fun num(s: String): Double {
        val sb = StringBuilder()
        for (ch in s) {
            when (ch) {
                in '٠'..'٩' -> sb.append(ch - '٠')
                in '۰'..'۹' -> sb.append(ch - '۰')
                in '0'..'9' -> sb.append(ch)
                // **فاصلة الآلاف تتشال، والفاصلة العشرية هي النقطة أو `٫` (U+066B).**
                // كان: `'.', ',' -> sb.append('.')` — يعني «12,000» بقت «12.000» = **١٢٫٠**،
                // و«12,000.50» بقت «12.000.50» = **مش رقم خالص** → `toDoubleOrNull` بيرجّع null → صفر.
                // التعليق فوق الدالة بيقول «وشيل الفواصل» — والكود كان بيستبدلها بنقط. الكومنت كان صح.
                '.', '\u066B' -> sb.append('.')
                ',', '\u066C' -> { }   // فاصلة الآلاف اللاتينية والعربية (٬) — تتشال الاتنين
                '-' -> sb.append('-')
            }
        }
        val t = sb.toString().trim().trim('.')
        if (t.isEmpty() || t == "-") return 0.0
        return t.toDoubleOrNull() ?: 0.0
    }

    /** تنسيق مبلغ: 18,500 أو 18,500.50. المقطع معزول LTR عشان الإشارة السالبة ما تتقلبش في RTL. */
    /**
     * **جملة واحدة لحدود الحساب المالي — مكان واحد.**
     *
     * كانت مكتوبة في `MoneyBatch1` بس، و`MoneyBatch2/3/4` فيهم ١٢ كلاس حساب من غيرها.
     * **جملة محاسبية/شرعية مكررة في ١٣ موضع = ١٣ نسخة تختلف مع الوقت، وواحدة منهم هتتقصّر
     * وتفضل تقول نص الحقيقة.** فبقت هنا مرة واحدة، وكل شاشة مال بتعرضها عن طريق [page].
     *
     * **ومش كل شاشة:** السطر بيقول «الشاشة بتحسب أرقام فقط» — فبيتحط في شاشات الحساب بس،
     * وده كل اللي في وحدة المال.
     */
    const val LIMITS_TEXT = "الشاشة بتحسب أرقام فقط. نوع المعاملة نفسه (مرابحة · إجارة · قرض) وحكمه محتاج مراجعة شرعية من مصدر معتمد — مش من نطاق الحساب هنا."

    /** سطر حدود الحساب — بيتحط آخر الشاشة، بعد المحتوى. */
    fun limits(c: Context, parent: LinearLayout) {
        val box = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = com.daftari.app.build.blk4.B4.dp(c, 14) }
        }
        box.addView(com.daftari.app.build.blk4.B4.text(c, LIMITS_TEXT, 11f, com.daftari.app.build.blk4.B4.muted(c)))
        parent.addView(box)
    }

    /**
     * صفحة شاشة مال: نفس `B4.screen` بالحرف، **بس مع سطر الحدود في التذييل**.
     * الحاوية الخارجية بتحمل الإطار (نفس حشوة `B4.page`)، والعمود الداخلي بيمسك المحتوى —
     * فالملاحظة بتقع بعد آخر عنصر الشاشة بتبنيه.
     */
    fun page(c: Context, title: String, sub: String = ""): Pair<android.widget.ScrollView, LinearLayout> {
        val (sv, col) = com.daftari.app.build.blk4.B4.screen(c, title, sub)
        val outer = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(com.daftari.app.build.blk4.B4.dp(c, 14), com.daftari.app.build.blk4.B4.dp(c, 14),
                com.daftari.app.build.blk4.B4.dp(c, 14), com.daftari.app.build.blk4.B4.dp(c, 40))
        }
        sv.removeAllViews()
        col.setPadding(0, 0, 0, 0)
        outer.addView(col, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        limits(c, outer)
        sv.addView(outer)
        return sv to col
    }

    fun money(v: Double): String {
        val neg = v < 0
        val a = Math.abs(v)
        var whole = Math.floor(a).toLong()
        var frac = Math.round((a - whole) * 100).toInt()
        // **التقريب اللي بيوصل ١٠٠ لازم يزوّد الجنيه.** `4707.999` كان بيطبع «4,707.100» —
        // رقم غلط مش شكل وحش، والمستخدم مش هيعرف إنه تقريب. بعد التصحيح: «4,708».
        if (frac >= 100) { frac -= 100; whole += 1 }
        val s = String.format(Locale.US, "%,d", whole) + if (frac > 0) String.format(Locale.US, ".%02d", frac) else ""
        return com.daftari.app.U.isolate(if (neg) "−$s" else s)
    }

    /**
     * عرض مبلغ مع احترام إعداد الأرقام. القيمة الافتراضية زي ما هي (غربية)،
     * والتحويل بيحصل بس لو المستخدم شغّل `arabicDigits` و`U.arabicMode`.
     */
    fun money(c: Context, v: Double): String =
        com.daftari.app.U.digits(money(v))

    /**
     * ١ يناير ٢٠٢٧ — **الجنيه كان بيطلع مقلوب: «م.ج ٠» بدل «٠ ج.م».**
     *
     * السبب: النص بيتبني منطقيًا «الرقم + ج.م» جوه فقرة عربية (RTL)، فمحرك الاتجاه
     * بيعرض المقطع العربي («ج.م») **شمال الرقم وبترتيب مقلوب** — لأن الأرقام مقطع
     * ضعيف الاتجاه والوحدات مقطع RTL قوي.
     *
     * الحل: الوحدة والرقم في **مقطع واحد اتجاهه LTR** بعوازل اتجاه (`U+200E` LRM)
     * قبل الرقم وبعد الوحدة. فالترتيب المنطقي والمرئي واحد: **«٠ ج.م»**.
     * لقطة جهاز المستخدم (`أموال`) ورّت العيب في كل صف.
     */
    fun egp(c: Context, v: Double): String = withUnit(c, money(c, v), "ج.م")

    /** رقم + وحدة في مقطع LTR معزول — للعملات والوحدات عمومًا. */
    fun withUnit(c: Context, amount: String, unit: String): String =
        "\u200E" + amount + "\u00A0" + unit + "\u200E"

    fun pct(v: Double): String = String.format(Locale.US, "%.1f%%", v) // digits-ok: Locale.US = لاتيني صريح

    /** نسبة مع احترام إعداد الأرقام. الافتراضي زي ما هو. */
    fun pct(c: Context, v: Double): String =
        com.daftari.app.U.digits(pct(v))

    /** أي رقم منسّق بنمط، بمرور على إعداد الأرقام. */
    fun fmt(c: Context, pattern: String, v: Double): String =
        com.daftari.app.U.digits(String.format(Locale.US, pattern, v))

    fun today(): LocalDate = LocalDate.now()

    /** حوار إدخال: كل حقل (عنوان، قيمة مبدئية) */
    /**
     * **تنسيق قيمة افتراضية لحقل رقمي قبل ما تتحط في الحقل.**
     * `M.ask` بتعرف أصلًا أنهي حقل رقمي (`numeric`)، فبتنسّق هي — بدل ما كل نداء يفتكر.
     * كان: `setText(f.second)` على طول، فالـ٤ نداءات اللي بتمرّر `amount.toString()` بتفتح
     * الحوار بـ«120000.0» جوه الحقل. والمستخدم بيعدّل أو بيسيب — فالرقم الغلط بيدخل الحساب.
     * التنسيق بفاصلة آلاف، والـ`M.num` بتشيلها تاني، فالدورة مقفولة.
     */
    private fun fmtField(v: String): String {
        val d = num(v)
        if (d == 0.0) return v                      // مش رقم أو صفر: سيبه زي ما هو
        val f = String.format(java.util.Locale.US, "%,.2f", d)
        return U.digits(if (f.endsWith(".00")) f.dropLast(3) else f)
    }

    fun ask(c: Context, title: String, fields: List<Pair<String, String>>, numeric: Set<Int> = emptySet(), onOk: (List<String>) -> Unit) {
        val box = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(B4.dp(c, 18), B4.dp(c, 8), B4.dp(c, 18), 0)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val inputs = fields.mapIndexed { i, f ->
            val e = EditText(c).apply {
                hint = f.first
                setText(if (i in numeric) fmtField(f.second) else f.second)
                textSize = 15f
                if (i in numeric) inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            }
            box.addView(e, LinearLayout.LayoutParams(-1, -2))
            e
        }
        AlertDialog.Builder(c)
            .setTitle(title)
            .setView(box)
            .setPositiveButton("حفظ") { _, _ ->
                try { onOk(inputs.map { it.text.toString().trim() }) } catch (e: Throwable) { }
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    fun confirm(c: Context, msg: String, onOk: () -> Unit) {
        AlertDialog.Builder(c).setMessage(msg)
            .setPositiveButton("نعم") { _, _ -> try { onOk() } catch (e: Throwable) { } }
            .setNegativeButton("لا", null).show()
    }

    /** كارت بعنوان فرعي وأيقونة */
    fun section(c: Context, col: LinearLayout, title: String, sub: String = "", glyph: String = ""): LinearLayout {
        val card = B4.card(c, col)
        if (title.isNotBlank()) B4.cardHead(c, card, title, sub, glyph)
        return card
    }

    /** صف قيمة: عنوان على اليمين ومبلغ على الشمال */
    fun kv(c: Context, card: LinearLayout, label: String, value: String, bold: Boolean = false, color: Int? = null) {
        B4.hr(c, card, 4, 4)
        B4.row(c, card, label, "", B4.text(c, value, if (bold) 15f else 13f, color ?: B4.ink(c), bold = bold))
    }

    /** سطر شرح صغير جوه الكارت */
    fun note(c: Context, card: LinearLayout, s: String) {
        card.addView(B4.text(c, s, 10.5f, B4.muted(c)).apply { setPadding(0, B4.dp(c, 6), 0, 0) })
    }

    fun emptyState(c: Context, card: LinearLayout, s: String) {
        card.addView(B4.text(c, s, 12f, B4.muted(c)).apply {
            gravity = Gravity.CENTER
            setPadding(0, B4.dp(c, 16), 0, B4.dp(c, 16))
        })
    }

    /** إجمالي حقل رقمي في قائمة كائنات */
    fun sum(list: List<JSONObject>, key: String): Double = list.sumOf { num(it.optString(key)) }

    fun label(c: Context, s: String, color: Int? = null, size: Float = 11f): TextView =
        B4.text(c, s, size, color ?: B4.accentInk(c), bold = true)
}
