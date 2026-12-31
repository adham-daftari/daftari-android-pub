package com.daftari.app.build.blk4

import com.daftari.app.ui.design.ScopedPalette

import android.app.AlertDialog
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

/**
 * النسخ الحقيقية للشاشات اللي كانت «قشرة» في ٨٠–٩٨:
 * حالة محفوظة + إدخال + حساب فعلي. نفس الشكل البصري، بس شغّالة.
 * كلاس جديد لكل شاشة (مش تعديل على الملف المدموج) — التبديل في المسار بسطر واحد.
 */
object W {
    class Store(private val c: Context, private val key: String) {
        private fun sp() = c.getSharedPreferences("daftari_live", Context.MODE_PRIVATE)
        fun list(): MutableList<JSONObject> {
            val out = ArrayList<JSONObject>()
            try {
                val a = JSONArray(sp().getString(key, "[]"))
                for (i in 0 until a.length()) out.add(a.getJSONObject(i))
            } catch (e: Throwable) { }
            return out
        }
        fun save(l: List<JSONObject>) { val a = JSONArray(); l.forEach { a.put(it) }; sp().edit().putString(key, a.toString()).apply() }
        fun add(o: JSONObject): JSONObject {
            o.put("id", "w" + System.currentTimeMillis() + (Math.random() * 1000).toInt())
            val l = list(); l.add(o); save(l); return o
        }
        fun update(id: String, f: (JSONObject) -> Unit) { val l = list(); l.firstOrNull { it.optString("id") == id }?.let(f); save(l) }
        fun remove(id: String) { save(list().filter { it.optString("id") != id }) }
        fun clear() { save(emptyList()) }
    }
    fun store(c: Context, k: String) = Store(c, k)
    fun get(c: Context, k: String, d: String): String =
        c.getSharedPreferences("daftari_live", Context.MODE_PRIVATE).getString(k, d) ?: d
    fun put(c: Context, k: String, v: String) {
        c.getSharedPreferences("daftari_live", Context.MODE_PRIVATE).edit().putString(k, v).apply()
    }
    fun num(s: String): Double {
        val sb = StringBuilder()
        for (ch in s) when {
            ch in '٠'..'٩' -> sb.append(ch - '٠')
            ch in '۰'..'۹' -> sb.append(ch - '۰')
            ch in '0'..'9' -> sb.append(ch)
            ch == '.' || ch == ',' -> sb.append('.')
            ch == '-' -> sb.append('-')
        }
        val t = sb.toString().trim().trim('.')
        if (t.isEmpty() || t == "-") return 0.0
        return t.toDoubleOrNull() ?: 0.0
    }
    /** نفس القيمة، بمرور على إعداد الأرقام: الافتراضي غربي زي ما هو. */
    fun money(c: Context, v: Double): String =
        com.daftari.app.U.digits(money(v))

    fun money(v: Double): String {
        val neg = v < 0; val a = Math.abs(v)
        val w = Math.floor(a).toLong(); val f = Math.round((a - w) * 100).toInt()
        // معزول LTR: من غير العزل الإشارة السالبة بتتقفّى آخر الرقم في واجهة عربية.
        return com.daftari.app.U.isolate((if (neg) "−" else "") + String.format(Locale.US, "%,d", w) + if (f > 0) String.format(Locale.US, ".%02d", f) else "")
    }
    fun ask(c: Context, title: String, fields: List<Pair<String, String>>, numeric: Set<Int> = emptySet(), onOk: (List<String>) -> Unit) {
        val box = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL; setPadding(B4.dp(c, 18), B4.dp(c, 8), B4.dp(c, 18), 0)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val inputs = fields.mapIndexed { i, f ->
            val e = EditText(c).apply {
                hint = f.first; setText(f.second); textSize = 15f
                if (i in numeric) inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            }
            box.addView(e, LinearLayout.LayoutParams(-1, -2)); e
        }
        AlertDialog.Builder(c).setTitle(title).setView(box)
            .setPositiveButton("حفظ") { _, _ -> try { onOk(inputs.map { it.text.toString().trim() }) } catch (e: Throwable) { } }
            .setNegativeButton("إلغاء", null).show()
    }
    fun say(c: Context, title: String, msg: String) { AlertDialog.Builder(c).setTitle(title).setMessage(msg).setPositiveButton("تمام", null).show() }
}

/** ٨٤ — حاسبة الزكاة (حساب فعلي) — ٢٩ ديسمبر ٢٠٢٦: ٣ أقسام + ١٠ دواير كحلي زي التصميم المعتمد */
class B4ZakatLive : Fragment() {
    private lateinit var col: LinearLayout
    // قيم التصميم بالقياس البكسلي: دواير الصفوف #1F3B6F مقاس 76×74px (=38dp).
    private val NAVY_CIRCLE = 0xFF1F3B6F.toInt()

    /**
     * ٢٩ ديسمبر ٢٠٢٦ — **الشارة بتتحسب من عدد الصفوف اللي اترسمت فعلًا، مش رقم مكتوب.**
     * قاعدة المستخدم: الشكل من التصميم، والعدد من المحتوى. الكارت بيتبني الأول، وعدد صفوفه
     * (LinearLayout) هو رقم الشارة، وبعدها الهيدر بيتحط قبله في نفس المكان.
     */
    private fun section(c: Context, title: String, tag: String? = null, build: (LinearLayout) -> Unit) {
        val card = B4.card(c, col)
        val at = col.childCount - 1
        build(card)
        val rows = (0 until card.childCount).count { card.getChildAt(it) is LinearLayout }
        val h = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 16) } }
        // ٢٩ ديسمبر ٢٠٢٦ — **ألوان التصميم المقيسة:** العنوان #F8F1E0 (كريمي، ١٥٫٢:١ على الكحلي)
        // والشارة #EDE3CB (١٣٫٤:١). الذهبي في التصميم للفواصل والإطار بس، مش للعناوين.
        h.addView(B4.text(c, title, 15f, B4.cream(c), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
        h.addView(B4.text(c, tag ?: ("بند " + com.daftari.app.U.digits(rows.toString())), 10.5f, 0xFFEDE3CB.toInt()))
        col.addView(h, at)
    }

    private fun rowC(c: Context, card: LinearLayout, glyph: String, title: String, sub: String, tap: (() -> Unit)? = null) {
        val r = B4.hrow(c).apply { setPadding(0, B4.dp(c, 7), 0, B4.dp(c, 7)) }
        r.addView(B4.circle(c, glyph, 38, NAVY_CIRCLE, B4.cream(c)))
        val tc = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; layoutDirection = android.view.View.LAYOUT_DIRECTION_RTL }
        tc.addView(B4.text(c, title, 14f, B4.ink(c), bold = true))
        tc.addView(B4.text(c, sub, 11.5f, B4.muted(c)).apply { setPadding(0, B4.dp(c, 2), 0, 0) })
        r.addView(tc, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = B4.dp(c, 10) })
        if (tap != null) { r.isClickable = true; r.setOnClickListener { tap() } }
        card.addView(r)
    }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val cash = W.num(W.get(c, "z_cash", "0"))
        val gold = W.num(W.get(c, "z_gold", "0"))
        val stock = W.num(W.get(c, "z_stock", "0"))
        val shares = W.num(W.get(c, "z_shares", "0"))
        val lent = W.num(W.get(c, "z_lent", "0"))
        val debt = W.num(W.get(c, "z_debt", "0"))
        // عروض التجارة مش ليها صف في التصميم، بس قيمتها لو متسجّلة بتفضل محسوبة في الوعاء
        // (مش بنرمي رقم المستخدم). مذكورة في سطر المعادلة تحت.
        val pool = cash + gold + stock + shares + lent - debt
        // ٢٩ ديسمبر ٢٠٢٦ — **النصاب بالأساسين، مش أساس واحد مخفي.** الشاشة بتعرض نصاب
        // الفضة (٥٩٥ جم) ونصاب الذهب (٨٥ جم) كل واحد بجنيه، والأساس المختار هو اللي
        // الوعاء والزكاة بيتحسبوا عليه. الافتراضي الفضة — الأشمل للمال السائل في الفتاوى
        // المعاصرة — **ومكتوب «الأساس المختار» مش «الصح»**. الرقمين محتاجين مصدر (بند محتوى).
        val silverGram = W.num(W.get(c, "z_silver", "0"))
        val goldGram = W.num(W.get(c, "z_gold_price", "0"))
        val base = W.get(c, "z_nisab_base", "silver")
        val nisabSilver = 595.0 * silverGram
        val nisabGold = 85.0 * goldGram
        val nisab = if (base == "gold") nisabGold else nisabSilver
        val nisabKnown = if (base == "gold") goldGram > 0 else silverGram > 0
        val reached = nisabKnown && pool >= nisab
        val hawlSet = W.get(c, "z_hawl", "")
        val hawl = hawlSet == "1"
        val zakat = if (reached && hawl) pool * 0.025 else 0.0
        val fitrPrice = W.num(W.get(c, "z_fitr", "0"))
        val fitrN = (W.get(c, "z_fitr_n", "1").toIntOrNull() ?: 1).coerceAtLeast(1)

        // ---- ملخص الحول (٣ بنود)
        section(c, "ملخص الحول") { s1 ->
            rowC(c, s1, "⏱", "حال عليه الحول",
                if (hawlSet.isBlank()) "حدّد" else if (hawl) "نعم — عدّى عليه حول قمري" else "لأ — لسه ما كملش") {
                W.put(requireContext(), "z_hawl", if (hawl) "0" else "1"); reload()
            }
            B4.hr(c, s1, 4, 4)
            rowC(c, s1, "▤", "المال الخاضع للزكاة", W.money(c, pool) + " ج.م")
            B4.hr(c, s1, 4, 4)
            rowC(c, s1, "✓", "النصاب",
                "فضة " + com.daftari.app.U.digits("595") + " جم = " + (if (silverGram > 0) W.money(c, nisabSilver) + " ج.م" else "حدّد السعر") +
                " · ذهب " + com.daftari.app.U.digits("85") + " جم = " + (if (goldGram > 0) W.money(c, nisabGold) + " ج.م" else "حدّد السعر")) {
                W.ask(requireContext(), "أسعار جرام الذهب والفضة",
                    listOf("جرام الذهب" to goldGram.toString(), "جرام الفضة" to silverGram.toString()), setOf(0, 1)) { x ->
                    W.put(requireContext(), "z_gold_price", x[0]); W.put(requireContext(), "z_silver", x[1]); reload()
                }
            }
            B4.hr(c, s1, 4, 4)
            rowC(c, s1, "⇄", "الأساس المختار",
                (if (base == "gold") "الذهب (" + com.daftari.app.U.digits("85") + " جم)" else "الفضة (" + com.daftari.app.U.digits("595") + " جم)") + " · الوعاء والزكاة عليهما · اضغط للتغيير") {
                W.put(requireContext(), "z_nisab_base", if (base == "gold") "silver" else "gold"); reload()
            }
        }

        // ---- الحساب: الأصناف المحسوبة كلها صفوف ظاهرة، والدايرة بتيجي مع الصف.
        section(c, "الحساب") { s2 ->
            val money = { k: String, v: Double, first: Boolean ->
                if (!first) B4.hr(c, s2, 4, 4)
                rowC(c, s2, "○", k, W.money(c, v) + " ج.م") {
                    W.ask(requireContext(), k, listOf("المبلغ" to v.toString()), setOf(0)) { x ->
                        val key = when (k) { "النقود والحسابات" -> "z_cash"; "الذهب" -> "z_gold"; "عروض تجارة" -> "z_stock"; "الأسهم والصناديق" -> "z_shares"; "ديون لي عند الناس" -> "z_lent"; else -> "z_debt" }
                        W.put(requireContext(), key, x[0]); reload()
                    }
                }
            }
            money("النقود والحسابات", cash, true)
            money("الذهب", gold, false)
            money("عروض تجارة", stock, false)
            money("الأسهم والصناديق", shares, false)
            money("ديون لي عند الناس", lent, false)
            B4.hr(c, s2, 4, 4)
            rowC(c, s2, "○", "الديون اللي عليّ", W.money(c, debt) + " ج.م · تُخصم") {
                W.ask(requireContext(), "الديون اللي عليّ", listOf("المبلغ" to debt.toString()), setOf(0)) { x ->
                    W.put(requireContext(), "z_debt", x[0]); reload()
                }
            }
        }

        // ---- المقدار الواجب: شارة النسبة (2.5%) هي معنى القسم، مش عدد بنود.
        section(c, "المقدار الواجب", "2.5%") { s3 ->
            // ٣١ ديسمبر ٢٠٢٦ — **حاجب من المراجعة: «الزكاة (2.5%)» غايبة خالص.** السبب إن
            // الصف كان بيقول «—» طول ما سعر جرام الفضة/الذهب مش متسجّل (وهو مش متسجّل
            // افتراضيًا)، فالمستخدم يدخل فلوسه ويطلع من غير رقم. القاعدة: **الرقم يظهر
            // دايمًا** لما يكون في مال، والشرط يتكتب جنبه مش مكانه.
            val due = pool * 0.025
            rowC(c, s3, "☆", "الزكاة المستحقة (2.5%)", when {
                pool <= 0.0 -> "— · اكتب المال الأول"
                !nisabKnown -> W.money(c, due) + " ج.م لو بلغ النصاب · حدّد سعر جرام " + (if (base == "gold") "الذهب" else "الفضة")
                !reached -> W.money(c, due) + " ج.م لو بلغ النصاب · المال لسه ما بلغش"
                !hawl -> W.money(c, due) + " ج.م · لسه ما وجبتش — الحول ما كملش"
                else -> W.money(c, zakat) + " ج.م · 2.5% من " + W.money(c, pool)
            })
            // ٣١ ديسمبر ٢٠٢٦ — **قاعدة الوالد: أي شاشة بتحسب حكم شرعي تقول مصدرها.**
            // المقدار (ربع العُشر) والنصاب (٥٩٥ جم فضة / ٨٥ جم ذهب) مكتوبين بمصدرهم،
            // مش رقم سايب في الشاشة.
            B4.hr(c, s3, 4, 4)
            rowC(c, s3, "ℹ", "المصدر",
                "المقدار: ربع العُشر 2.5% (إجماع) · النصاب: 595 جم فضة / 85 جم ذهب (595 من حديث أبي سعيد، 85 من حديث علي) · الأساس المختار: " +
                (if (base == "gold") "الذهب" else "الفضة"))
            B4.hr(c, s3, 4, 4)
            rowC(c, s3, "☆", "زكاة الفطر", when {
                fitrPrice <= 0 -> "حدّد سعر الفطر للفرد"
                else -> W.money(c, fitrPrice * fitrN) + " ج.م · " + W.money(c, fitrPrice) + " للفرد × " + com.daftari.app.U.digits(fitrN.toString())
            }) {
                W.ask(requireContext(), "زكاة الفطر", listOf("سعر الفرد" to fitrPrice.toString(), "عدد الأفراد" to fitrN.toString()), setOf(0, 1)) { x ->
                    W.put(requireContext(), "z_fitr", x[0]); W.put(requireContext(), "z_fitr_n", x[1]); reload()
                }
            }
        }
        // ---- زكاة الفطر: السعر بمصدره وبسنته (٣٠ ديسمبر ٢٠٢٦)
        // الرقم اللي كان في التصميم (١٢٠ جنيه) مصدره التصميم مش جهة شرعية. المعتمد:
        // **٣٥ جنيهًا حد أدنى للفرد — دار الإفتاء المصرية ١٤٤٧هـ/٢٠٢٦م**. والرقم
        // بيتقرا من `assets/zakat/prices.json` مش من الكود؛ ولو السنة الحالية ما اتعنتش
        // الشاشة تقول «يُحدَّد حسب الجهة» بدل ما تعرض رقم سنة فاتت كإنه الحالي.
        val hYear = try { com.daftari.app.U.hijriFields(java.time.LocalDate.now()).first }
                    catch (e: Throwable) { 0 }
        val fitrNow = if (hYear > 0) com.daftari.app.zakat.ZakatPrices.forYear(c, hYear) else null
        val fitrLast = com.daftari.app.zakat.ZakatPrices.latest(c)
        val fitrShown = fitrNow ?: fitrLast
        // ٣٠ ديسمبر ٢٠٢٦ (قرار Main) — **عنوان القسم = سنة السعر نفسه**، مش السنة الحالية.
        // قبل كده كان «سنة ١٤٤٨هـ» والرقم تحته ١٤٤٧ — اللي بيقرا سريع ياخد ٣٥ على إنها
        // سعر ١٤٤٨. دلوقتي: «آخر سعر معلن: ١٤٤٧هـ»، وسطر «لسه ما اتعنتش» جوه الكارت.
        val fitrTag = com.daftari.app.zakat.ZakatPrices.fitrTag(fitrShown, fitrNow != null)
        section(c, "زكاة الفطر — سعر الفرد", fitrTag) { s4 ->
            // النصوص جاهزة من `ZakatPrices.fitrLines` — الشاشة بترسمها، والاختبار
            // بيتأكد من نفس النصوص بالحرف من غير أندرويد.
            // ٣٠ ديسمبر ٢٠٢٦ — **أيقونات من نفس مجموعة الشاشة** (✓ · ⇄ · ▤ · ⏱) بدل
            // الرموز المؤقتة ☆/◇ اللي كانت باينة كأنها placeholders.
            val glyphs = arrayOf("✓", "⇄", "▤", "⏱")
            for ((k, ln) in com.daftari.app.zakat.ZakatPrices.fitrLines(fitrShown, hYear).withIndex()) {
                rowC(c, s4, glyphs.getOrElse(k) { "▤" }, ln.title, ln.sub)
            }
        }
        // ٣٠ ديسمبر ٢٠٢٦ (قرار Main) — **سطر الشرح اتقسّم تلات سطور** بدل سطر واحد تقيل
        // بلا فواصل بصرية: الوعاء · الزكاة والحول · النصاب.
        B4.footer(c, col, "المال الخاضع = النقود + الذهب + عروض تجارة + الأسهم + ديون لي − ديون عليّ = " +
            W.money(c, pool) + " ج.م")
        B4.footer(c, col, "الزكاة 2.5% من الوعاء بعد الحول")
        B4.footer(c, col, "النصاب على أساس " + (if (base == "gold")
            "الذهب (" + com.daftari.app.U.digits("85") + " جم)" else
            "الفضة (" + com.daftari.app.U.digits("595") + " جم)"))
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "الزكاة", "حساب الزكاة والنصاب")
        col = c0; reload(); return sv
    }
}

/** ٩٦ — الحاسبة (محرك حساب فعلي) */
class B4CalcLive : Fragment() {
    private lateinit var col: LinearLayout
    private val expr = StringBuilder()
    private var display: android.widget.TextView? = null
    private var history: android.widget.TextView? = null

    private fun draw() {
        val c = requireContext(); col.removeAllViews()
        val d = B4.card(ScopedPalette.b4(c), col)
        val res = CalcMath.eval(expr.toString())
        d.addView(B4.text(ScopedPalette.b4(c), com.daftari.app.U.digits(expr.toString()).ifBlank { "0" }, 15f, B4.muted(ScopedPalette.b4(c))).apply { gravity = Gravity.START })
        d.addView(B4.text(ScopedPalette.b4(c), if (res == null) "0" else W.money(c, res), 34f, B4.ink(ScopedPalette.b4(c)), bold = true).apply {
            gravity = Gravity.START; setPadding(0, B4.dp(c, 6), 0, 0)
        })
        val k = B4.card(ScopedPalette.b4(c), col)
        // ٢٩ ديسمبر ٢٠٢٦ — ألوان التصميم المعتمد بالقياس البكسلي (مش توكنات):
        // أزرار العمليات كحلي #1F3B6F · «=» أخضر غامق #0F3D2E · أزرار الأرقام #EDE3CB.
        val NAVY_BTN = 0xFF1F3B6F.toInt()
        val GREEN_EQ = 0xFF0F3D2E.toInt()
        val NUM_BTN = 0xFFEDE3CB.toInt()
        val rows = listOf(
            listOf("C", ")", "(", "⌫"),
            listOf("7", "8", "9", "÷"),
            listOf("4", "5", "6", "×"),
            listOf("1", "2", "3", "-"),
            listOf("0", ".", "=", "+")
        )
        val opKeys = setOf("÷", "×", "-", "+", "C", "⌫", "(", ")")
        rows.forEach { r ->
            val row = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) } }
            r.forEach { key ->
                val isEq = key == "="
                val isOp = key in opKeys
                val fill = when { isEq -> GREEN_EQ; isOp -> NAVY_BTN; else -> NUM_BTN }
                row.addView(B4.text(ScopedPalette.b4(c), key, 17f, if (isEq || isOp) B4.fgOn(c, fill, B4.cream(c)) else B4.ink(c), bold = true).apply {
                    gravity = Gravity.CENTER
                    background = B4.rounded(c, fill, 14)
                    setPadding(0, B4.dp(c, 16), 0, B4.dp(c, 16)); isClickable = true
                    setOnClickListener {
                        when (key) {
                            "C" -> expr.clear()
                            "⌫" -> if (expr.isNotEmpty()) expr.deleteCharAt(expr.length - 1)
                            "=" -> {
                                val r = CalcMath.eval(expr.toString())
                                if (r != null) {
                                    val e0 = expr.toString()
                                    W.put(requireContext(), "calc_last", e0 + " = " + W.money(c, r))
                                    try {
                                        val hl = W.store(requireContext(), "calc_hist").list()
                                        hl.add(JSONObject().put("e", e0).put("r", W.money(c, r)).put("t", System.currentTimeMillis()))
                                        while (hl.size > 20) hl.removeAt(0)
                                        W.store(requireContext(), "calc_hist").save(hl)
                                    } catch (t: Throwable) { }
                                    expr.clear()
                                    // `W.money` بيحط فاصلة آلاف وبيحوّل لأرقام عربية، و`CalcMath.eval`
                                    // مابيفهمش لا الفاصلة ولا الأرقام العربية — فأي متابعة بعد «=»
                                    // كانت بترجع «1» أو صفر. بنخزّن الرقم خام في التعبير، والعرض بس
                                    // هو اللي بيتنسّق.
                                    expr.append(
                                        if (r == Math.floor(r) && Math.abs(r) < 1e15) r.toLong().toString()
                                        else r.toString()
                                    )
                                }
                            }
                            else -> expr.append(key)
                        }
                        draw()
                    }
                }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = B4.dp(c, 6) })
            }
            k.addView(row)
        }
        // ٢٩ ديسمبر ٢٠٢٦ — «آخر حسابات» بقت قسم بكارت صفين زي التصميم (كان سطر «آخر عملية» واحد).
        // التوقيت بيتحسب وقت العرض من `t`، مش نص محفوظ: «الآن»/«أمس»/تاريخ.
        val hist = W.store(c, "calc_hist").list().reversed().take(2)
        // ٢٩ ديسمبر ٢٠٢٦ — السجل بيعرض اللي فيه فعلًا؛ ولو فاضي بيقول جملة واضحة،
        // مش صفوف وهمية ولا قسم غايب. والشارة = عدد الصفوف المعروضة.
        if (hist.isEmpty()) {
            val hh0 = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 14) } }
            hh0.addView(B4.text(c, "آخر حسابات", 15f, B4.ink(c), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            hh0.addView(B4.text(c, "بند " + com.daftari.app.U.digits("0"), 10.5f, B4.muted(c)))
            col.addView(hh0)
            val ec = B4.card(c, col)
            ec.addView(B4.text(c, "مفيش حسابات محفوظة لسه — أول «=» هيتسجل هنا", 12f, B4.muted(c)).apply {
                setPadding(0, B4.dp(c, 8), 0, B4.dp(c, 8))
            })
        }
        if (hist.isNotEmpty()) {
            val hh = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 14) } }
            hh.addView(B4.text(c, "آخر حسابات", 15f, B4.ink(c), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            hh.addView(B4.text(c, "بند ${hist.size}", 10.5f, B4.muted(c)))
            col.addView(hh)
            val hc = B4.card(c, col)
            hist.forEachIndexed { i, o ->
                if (i > 0) B4.hr(c, hc, 4, 4)
                val age = System.currentTimeMillis() - o.optLong("t", 0L)
                val whenTxt = when {
                    age < 12L * 60 * 60 * 1000 -> "الآن"
                    age < 48L * 60 * 60 * 1000 -> "أمس"
                    else -> try { java.text.SimpleDateFormat("d/M", java.util.Locale("ar")).format(java.util.Date(o.optLong("t", 0L))) } catch (e: Throwable) { "" }
                }
                val r2 = B4.hrow(c).apply { setPadding(0, B4.dp(c, 8), 0, B4.dp(c, 8)) }
                r2.addView(B4.circle(c, "▤", 38, NAVY_BTN, B4.cream(c)))
                val tc = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; layoutDirection = android.view.View.LAYOUT_DIRECTION_RTL }
                tc.addView(B4.text(c, com.daftari.app.U.digits(o.optString("e")), 13f, B4.ink(c), bold = true))
                tc.addView(B4.text(c, whenTxt + " · " + o.optString("r"), 11f, B4.muted(c)).apply { setPadding(0, B4.dp(c, 2), 0, 0) })
                r2.addView(tc, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = B4.dp(c, 10) })
                hc.addView(r2)
            }
        }
        B4.footer(ScopedPalette.b4(c), col, "محرك حساب فعلي بأسبقية العمليات والأقواس")
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(ScopedPalette.b4(c), "الحاسبة", "96 · حساب فعلي")
        col = c0; draw(); return sv
    }
}

/** ٩٧ — السبحة (عدّاد فعلي + هدف + جلسات) */
class B4SabhaLive : Fragment() {
    private lateinit var col: LinearLayout
    private fun count(c: Context) = W.get(c, "sb_count", "0").toIntOrNull() ?: 0
    private fun target(c: Context) = W.get(c, "sb_target", "33").toIntOrNull() ?: 33
    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val n = count(c); val t = target(c)
        val head = B4.card(c, col)
        B4.row(c, head, "الذكر", "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ", B4.text(c, "تغيير", 11f, B4.muted(c)).apply {
            background = B4.rounded(c, B4.cream(c), 12); setPadding(B4.dp(c, 10), B4.dp(c, 5), B4.dp(c, 10), B4.dp(c, 5)); isClickable = true
            setOnClickListener {
                W.ask(requireContext(), "الذكر", listOf("الذكر" to W.get(requireContext(), "sb_dhikr", "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ"))) { v ->
                    W.put(requireContext(), "sb_dhikr", v[0]); reload()
                }
            }
        })
        head.addView(B4.text(c, W.get(c, "sb_dhikr", "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ"), 19f, B4.ink(c), bold = true, amiri = true).apply {
            gravity = Gravity.CENTER; setPadding(0, B4.dp(c, 14), 0, B4.dp(c, 6))
        })
        val ring = android.widget.FrameLayout(c).apply {
            layoutParams = LinearLayout.LayoutParams(B4.dp(c, 280), B4.dp(c, 280)).apply { topMargin = B4.dp(c, 12); gravity = Gravity.CENTER_HORIZONTAL }
        }
        // الحلقة كانت بترجع فاضية عند الهدف بالظبط (٣٣ % ٣٣ = ٠) فمفيش أي علامة إن الهدف خلص.
        // والرقم الكبير كان `cream` على كارت كريمي — يعني أهم رقم في الشاشة مش باين أصلًا.
        val ringFill = if (t <= 0) 0f else {
            val r = (n % t).toFloat() / t
            if (r == 0f && n > 0) 1f else r
        }
        ring.addView(B4Ring(c, ringFill, B4.blue(c), B4.accentInk(c), 10), android.widget.FrameLayout.LayoutParams(-1, -1))
        val inner = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        inner.addView(B4.text(c, "$n", 64f, B4.ink(c), bold = true).apply { gravity = Gravity.CENTER })
        inner.addView(B4.text(c, "من $t", 14f, B4.muted(c)).apply { gravity = Gravity.CENTER })
        ring.addView(inner, android.widget.FrameLayout.LayoutParams(-1, -1))
        col.addView(ring)
        val goals = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 10) } }
        goals.addView(B4.text(c, "الهدف", 11f, B4.muted(c)))
        listOf(33, 99, 100).forEach { g ->
            goals.addView(B4.text(c, "$g", 11f, if (g == t) B4.fgOn(c, B4.blue(c), B4.cream(c)) else B4.muted(c), bold = true).apply {
                background = if (g == t) B4.rounded(c, B4.blue(c), 12) else B4.rounded(c, B4.soft(c), 12)
                setPadding(B4.dp(c, 12), B4.dp(c, 5), B4.dp(c, 12), B4.dp(c, 5)); isClickable = true
                setOnClickListener { W.put(requireContext(), "sb_target", "$g"); reload() }
            }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = B4.dp(c, 6) })
        }
        goals.addView(B4.text(c, "مخصص", 11f, B4.muted(c), bold = true).apply {
            background = B4.rounded(c, B4.soft(c), 12); setPadding(B4.dp(c, 10), B4.dp(c, 5), B4.dp(c, 10), B4.dp(c, 5)); isClickable = true
            setOnClickListener {
                W.ask(requireContext(), "هدف مخصص", listOf("الهدف" to "$t"), setOf(0)) { v -> W.put(requireContext(), "sb_target", v[0]); reload() }
            }
        }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = B4.dp(c, 6) })
        col.addView(goals)
        col.addView(B4.text(c, "☆ تسبيح", 18f, B4.fgOn(c, B4.blue(c), B4.cream(c)), bold = true).apply {
            gravity = Gravity.CENTER
            background = B4.rounded(c, B4.blue(c), 24)
            setPadding(0, B4.dp(c, 20), 0, B4.dp(c, 20)); isClickable = true
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 12) }
            setOnClickListener { W.put(requireContext(), "sb_count", "${count(requireContext()) + 1}"); reload() }
        })
        val acts = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) } }
        B4.addW(acts, B4.button(c, "إعادة", filled = false) {
            val cur = count(requireContext())
            W.put(requireContext(), "sb_count", "0")
            if (cur > 0) W.store(requireContext(), "sb_sessions").add(JSONObject().put("n", cur).put("date", LocalDate.now().toString()))
            reload()
        }, 1f, 0)
        B4.addW(acts, B4.button(c, "حفظ الجلسة", filled = false) {
            val cur = count(requireContext())
            if (cur > 0) { W.store(requireContext(), "sb_sessions").add(JSONObject().put("n", cur).put("date", LocalDate.now().toString())); W.put(requireContext(), "sb_count", "0"); reload() }
        }, 1f, 8)
        col.addView(acts)
        val sessions = W.store(c, "sb_sessions").list()
        val last = sessions.lastOrNull()
        val card = B4.card(c, col)
        B4.row(c, card, "آخر جلسة", if (last == null) "مفيش جلسات" else last.optString("n") + " تسبيحة · " + last.optString("date"), B4.circle(c, "▤", 40))
        card.addView(B4.text(c, "إجمالي التسبيح المحفوظ: " + com.daftari.app.U.digits(sessions.sumOf { it.optString("n").toIntOrNull() ?: 0 }.toString()) + " في " + sessions.size + " جلسة", 10.5f, B4.muted(c)).apply { setPadding(0, B4.dp(c, 8), 0, 0) })
        B4.footer(c, col, "العدّ والهدف والجلسات محفوظين على الجهاز")
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "السبحة", "97 · عدّاد فعلي")
        col = c0; reload(); return sv
    }
}
