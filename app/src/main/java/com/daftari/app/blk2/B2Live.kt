package com.daftari.app.blk2

import android.app.AlertDialog
import android.content.Context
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

/**
 * نسخ «حقيقية» لشاشات ٤١–٦٠: حالة محفوظة + تفاعل + حساب.
 * الحسابات والأرقام كلها بتعدّي على [Ar] (أرقام عربية-هندية).
 */
object Ar {
    /**
     * التحويل كله بيمر على `U.digits` وبس — نفس مسار `B2.t` — عشان المُنسّق واحد في التطبيق كله.
     * **قرار المالك (١٠–١٣ ديسمبر ٢٠٢٦): الأرقام في الواجهة ١٢٣٤ لاتينية**، والهندية اختيار
     * من الإعدادات (`Prefs.arabicDigits`، الافتراضي `false`). مفيش تحويل ثابت هنا — بيمر على الإعداد.
     * الاستثناء الوحيد: قيمة قابلة للنسخ (كود/باركود/رابط) بتستخدم `raw`.
     */
    fun n(v: Int): String = com.daftari.app.U.digits(v.toString())
    fun n(v: Long): String = n(v.toInt())
    fun pct(v: Double): String = n(v.toInt()) + "٪" // digits-ok: n() بتفوّض لـU.digits، والناتج لاتيني
    /** رقم قابل للنسخ (كود/باركود/رابط) بيفضل لاتيني */
    fun raw(s: String): String = s
    fun money(v: Double): String {
        val neg = v < 0; val a = Math.abs(v)
        val w = Math.floor(a).toLong(); val f = Math.round((a - w) * 100).toInt()
        val s = String.format(Locale.US, "%,d", w).replace(",", "٬") + if (f > 0) "٫" + String.format(Locale.US, "%02d", f) else ""
        // معزول LTR: من غير العزل الإشارة السالبة بتتقفّى آخر الرقم في واجهة عربية.
        return com.daftari.app.U.isolate((if (neg) "−" else "") + digits(s))
    }
    /** يحوّل أي نص فيه أرقام لاتينية حسب الإعداد، ويسيبه زي ما هو لو الإعداد مقفول */
    fun digits(s: String): String = com.daftari.app.U.digits(s) // digits-ok: تفويض مباشر لـU.digits، مش تطبيق تاني
    fun date(d: LocalDate): String = n(d.dayOfMonth) + " / " + n(d.monthValue) + " / " + n(d.year)

    /**
     * عدّاد صفري: «مفيش» بدل `٠`.
     * الصفر الهندي شكله نقطة، فجنب كلمة عربية بيتقرأ كعلامة ترقيم سايبة —
     * و«مفيش» واضحة في الوضعين (غربي وهندي). نفس اللي `S59Live` بيعمله.
     */
    fun count(v: Int): String = if (v == 0) "مفيش" else n(v)

    /** عدّاد بوحدة: «٣ مهام» أو «مفيش» لما يكون صفر. */
    fun count(v: Int, unit: String): String = if (v == 0) "مفيش" else n(v) + " " + unit

    /** نسبة «س من ص»: لو البسط صفر بتقول «مفيش» بدل «٠ من ١٠». */
    fun ratio(a: Int, b: Int): String = if (b <= 0) "مفيش" else n(a) + " من " + n(b)
}

object L {
    class Store(private val c: Context, private val key: String) {
        private fun sp() = c.getSharedPreferences("daftari_blk2", Context.MODE_PRIVATE)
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
            o.put("id", "l" + System.currentTimeMillis() + (Math.random() * 1000).toInt())
            val l = list(); l.add(o); save(l); return o
        }
        fun update(id: String, f: (JSONObject) -> Unit) { val l = list(); l.firstOrNull { it.optString("id") == id }?.let(f); save(l) }
        fun remove(id: String) { save(list().filter { it.optString("id") != id }) }
        fun clear() { save(emptyList()) }
    }
    fun store(c: Context, k: String) = Store(c, k)
    fun get(c: Context, k: String, d: String): String = c.getSharedPreferences("daftari_blk2", Context.MODE_PRIVATE).getString(k, d) ?: d
    fun put(c: Context, k: String, v: String) { c.getSharedPreferences("daftari_blk2", Context.MODE_PRIVATE).edit().putString(k, v).apply() }
    fun ask(c: Context, title: String, fields: List<Pair<String, String>>, numeric: Set<Int> = emptySet(), onOk: (List<String>) -> Unit) {
        val box = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL; setPadding(B2.dp(c, 16), B2.dp(c, 8), B2.dp(c, 16), 0)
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
    fun confirm(c: Context, msg: String, onOk: () -> Unit) {
        AlertDialog.Builder(c).setMessage(msg).setPositiveButton("نعم") { _, _ -> onOk() }.setNegativeButton("لا", null).show()
    }
    fun say(c: Context, title: String, msg: String) { AlertDialog.Builder(c).setTitle(title).setMessage(msg).setPositiveButton("تمام", null).show() }
}

/** ٥٠ — الإعدادات (مفاتيح وقيم محفوظة) */
class S50Live : Fragment() {
    private val groups = listOf(
        "الصلاة" to listOf("تنبيه الأذان" to "on", "تذكير الإقامة" to "on", "صوت الأذان" to "value"),
        "المظهر" to listOf("الوضع الليلي" to "on", "حجم الخط" to "value", "تقليل الحركة" to "on"),
        "الذكر" to listOf("اهتزاز السبحة" to "on", "هدف التسبيح" to "value"),
        "التطبيق" to listOf("اللغة" to "value", "النسخ التلقائي" to "on", "الإشعارات" to "on")
    )
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: android.os.Bundle?): View = render(this)
    private fun render(f: Fragment): View {
        val ctx = f.requireContext()
        val sc = B2.screen(ctx, "الإعدادات")
        val col = sc.col
        var onCount = 0; var total = 0
        groups.forEach { (title, rows) ->
            col.addView(B2.section(ctx, title))
            rows.forEach { (name, kind) ->
                total++
                val key = "s50_" + name.hashCode()
                if (kind == "on") {
                    val on = L.get(ctx, key, "true").toBoolean()
                    if (on) onCount++
                    col.addView(B2.row(ctx, GlyphKind.LINES, name, if (on) "مفعّل" else "مقفول", chip = if (on) "مفعّل" else "مقفول", chipDark = on, chevron = false).apply {
                        isClickable = true
                        setOnClickListener { L.put(ctx, key, (!on).toString()); redraw(f) }
                    })
                } else {
                    val v = L.get(ctx, key, if (name == "حجم الخط") "متوسط" else if (name == "اللغة") "العربية" else if (name == "هدف التسبيح") "33" else "افتراضي")
                    col.addView(B2.row(ctx, GlyphKind.LINES, name, v, chevron = true).apply {
                        isClickable = true
                        setOnClickListener {
                            L.ask(ctx, name, listOf(name to v)) { x -> L.put(ctx, key, x[0]); redraw(f) }
                        }
                    })
                }
            }
        }
        col.addView(B2.note(ctx, "مفعّل " + Ar.ratio(onCount, total) + " إعداد. كل الاختيارات محفوظة على الجهاز."))
        return sc.root
    }
    private fun redraw(f: Fragment) { (f.view as? ViewGroup)?.let { r -> r.removeAllViews(); r.addView(render(f)) } }
}

/** ٥١ — إعدادات السبحة (عدّاد وهدف وشكل محفوظين) */
class S51Live : Fragment() {
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: android.os.Bundle?): View = render(this)
    private fun render(f: Fragment): View {
        val ctx = f.requireContext()
        val sc = B2.screen(ctx, "إعدادات السبحة", "العدّ والذكر")
        val col = sc.col
        val count = L.get(ctx, "s51_count", "0").toIntOrNull() ?: 0
        // `s51_target` اتشال (١٦ ديسمبر ٢٠٢٦): السبيك «فاصل مميز عند ٣٣ و١٠٠» — أرقام مثبّتة، مفيش هدف يختاره المستخدم.
        val cycle = ((count % 100) + 100) % 100
        val atMark = cycle == 33 || cycle == 0
        val haptic = L.get(ctx, "s51_haptic", "true").toBoolean()

        val hero = B2.card(ctx, 12, 14, 16)
        hero.addView(B2.quran(ctx, "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ", 18f).apply { gravity = Gravity.CENTER })
        hero.addView(B2.t(ctx, Ar.ratio(cycle, 100), 26f, B2.INK, bold = true, center = true))
        hero.addView(B2.progress(ctx, cycle.toFloat() / 100f, 6))
        col.addView(hero)

        if (atMark) col.addView(B2.row(ctx, GlyphKind.TARGET, "فاصل", if (cycle == 33) Ar.count(33) else Ar.count(100)))
        col.addView(B2.row(ctx, GlyphKind.LINES, "اهتزاز عند العدّ", if (haptic) "مفعّل" else "مقفول", chevron = false).apply {
            isClickable = true
            setOnClickListener { L.put(ctx, "s51_haptic", (!haptic).toString()); redraw(f) }
        })
        col.addView(B2.row(ctx, GlyphKind.STAR, "العدّ الحالي", Ar.count(count), chevron = true).apply {
            isClickable = true
            setOnClickListener {
                val n = count + 1
                L.put(ctx, "s51_count", n.toString())
                // `s51_haptic` بقى له فعل (١٦ ديسمبر ٢٠٢٦): السبيك «اهتزاز عند كل ٣٣ و١٠٠»
                // + «نمط الاهتزاز عند كل حبة». نبضة قصيرة لكل حبة، ونمط مختلف عند ٣٣ وعند ١٠٠.
                if (haptic) {
                    val c2 = ((n % 100) + 100) % 100
                    when {
                        c2 == 33 -> buzz(ctx, 45L)
                        c2 == 0 -> buzzPattern(ctx, longArrayOf(0, 70, 90, 70))
                        else -> buzz(ctx, 15L)
                    }
                }
                redraw(f)
            }
        })
        col.addView(B2.button(ctx, "تصفير العدّ", primary = false) {
            L.put(ctx, "s51_count", "0"); redraw(f)
        })
        col.addView(B2.note(ctx, "العدّ محفوظ. ضغطة على «العدّ الحالي» تزوّد واحد. الفاصل عند 33 و100."))
        return sc.root
    }
    private fun buzz(ctx: Context, ms: Long) {
        try {
            val v = ctx.getSystemService(Context.VIBRATOR_SERVICE) as android.os.Vibrator
            if (!v.hasVibrator()) return
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                v.vibrate(android.os.VibrationEffect.createOneShot(ms, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION") v.vibrate(ms)
            }
        } catch (e: Throwable) { }
    }
    private fun buzzPattern(ctx: Context, pattern: LongArray) {
        try {
            val v = ctx.getSystemService(Context.VIBRATOR_SERVICE) as android.os.Vibrator
            if (!v.hasVibrator()) return
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                v.vibrate(android.os.VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION") v.vibrate(pattern, -1)
            }
        } catch (e: Throwable) { }
    }
    private fun redraw(f: Fragment) { (f.view as? ViewGroup)?.let { r -> r.removeAllViews(); r.addView(render(f)) } }
}

