package com.daftari.app.build.sys

import android.content.Context
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.R
import com.daftari.app.build.blk4.B4
import org.json.JSONArray

/**
 * عدة باب SYS-A: تفضيلات، شرائح، شرائط تمرير، ومعاينات.
 *
 * كل شاشات الباب بتكتب في نفس الملف `daftari_sys` اللي `S.prefs` بيكتب فيه — مفيش مخزن
 * جديد. المفاتيح كلها ببادئة البند (`s08_`, `s24_`, …) عشان تفضل قابلة للتتبّع.
 */
object SA {

    fun p(c: Context) = S.prefs(c)
    fun i(c: Context, k: String, d: Int) = p(c).getInt(k, d)
    fun setI(c: Context, k: String, v: Int) = p(c).putInt(k, v)
    fun s(c: Context, k: String, d: String) = p(c).get(k, d)
    fun setS(c: Context, k: String, v: String) = p(c).put(k, v)
    fun b(c: Context, k: String, d: Boolean) = p(c).getBool(k, d)
    fun setB(c: Context, k: String, v: Boolean) = p(c).putBool(k, v)

    /** الأرقام بتمرّ من منسّق التطبيق الوحيد، مش من `toString` لاتيني. */
    fun d(c: Context, s: String): String =
        com.daftari.app.U.digits(s, com.daftari.app.data.Prefs(c).arabicDigits)

    fun list(c: Context, k: String): MutableList<String> {
        val out = ArrayList<String>()
        try {
            val a = JSONArray(p(c).get(k, "[]"))
            for (j in 0 until a.length()) out.add(a.getString(j))
        } catch (e: Throwable) { }
        return out
    }

    fun setList(c: Context, k: String, l: List<String>) {
        val a = JSONArray(); l.forEach { a.put(it) }
        p(c).put(k, a.toString())
    }

    /** شرائح اختيار أفقية: الاختيار الحالي بلون التطبيق، والباقي باهت. */
    fun chips(c: Context, items: List<String>, selected: Int, onPick: (Int) -> Unit): LinearLayout {
        val row = B4.hrow(c)
        items.forEachIndexed { idx, s ->
            val on = idx == selected
            row.addView(B4.text(c, s, 11.5f, if (on) B4.fgOn(c, B4.navy(c, B4.Pal.NEW), B4.cream(c, B4.Pal.NEW)) else B4.muted(c, B4.Pal.NEW), bold = on).apply {
                gravity = Gravity.CENTER
                background = if (on) B4.rounded(c, B4.blue(c, B4.Pal.NEW), 10) else B4.rounded(c, B4.soft(c, B4.Pal.NEW), 10)
                setPadding(B4.dp(c, 10), B4.dp(c, 6), B4.dp(c, 10), B4.dp(c, 6))
                isClickable = true
                setOnClickListener { onPick(idx) }
            }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = B4.dp(c, 4) })
        }
        return row
    }

    /**
     * شريط تمرير بقيمة رقمية ظاهرة. [onChange] بيتنادى وانت بتسحب — بيرجّع القيمة الجديدة،
     * ومش المفروض يعيد بناء الشاشة (ده كان بيقطع السحب من إيد المستخدم)؛ اللي بيعيد البناء
     * هو اللي بيتنادى بعد ما تسيب.
     */
    fun slider(c: Context, label: String, min: Int, max: Int, value: Int, onChange: (Int) -> Unit): LinearLayout {
        val box = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) }
        }
        val head = B4.hrow(c)
        val tv = B4.text(c, label + ": " + d(c, value.toString()), 12.5f, B4.ink(c, B4.Pal.NEW), bold = true)
        head.addView(tv, LinearLayout.LayoutParams(0, -2, 1f))
        box.addView(head)
        val sb = SeekBar(c).apply {
            this.max = (max - min).coerceAtLeast(1)
            progress = (value - min).coerceIn(0, this.max)
        }
        sb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar?, pr: Int, fromUser: Boolean) {
                val v = min + pr
                tv.text = label + ": " + d(c, v.toString())
                if (fromUser) onChange(v)
            }
            override fun onStartTrackingTouch(bar: SeekBar?) { }
            override fun onStopTrackingTouch(bar: SeekBar?) { }
        })
        box.addView(sb)
        return box
    }

    /**
     * فتح شاشة فوق الحالية. بنمرّ من `T.push` بتاع التطبيق — هو اللي بيحفظ موضع التمرير
     * وبيعمل انتقال «البوابة» — مش معاملة `FragmentManager` مكتوبة بإيد هنا.
     */
    fun push(from: Fragment, f: Fragment) {
        try { com.daftari.app.tools.T.push(from, f) } catch (e: Throwable) { CrashGuard.log(e) }
    }

    /** عائلات الخطوط المتاحة فعلًا في التطبيق (`res/font`)، مش قايمة من عندنا. */
    val FONTS: List<Pair<String, String>> = listOf(
        "cairo" to "القاهرة",
        "amiri" to "أميري",
        "hafs" to "مصحف حفص",
        "meem" to "الميم",
        "cairo_bold" to "القاهرة العريض",
        "amiri_bold" to "أميري العريض"
    )

    fun typeface(c: Context, key: String): Typeface {
        val id = when (key) {
            "amiri" -> R.font.amiri
            "hafs" -> R.font.kfgqpc_hafs
            "meem" -> R.font.daftari_meem
            "cairo_bold" -> R.font.cairo_bold
            "amiri_bold" -> R.font.amiri_bold
            else -> R.font.cairo
        }
        return try { c.resources.getFont(id) } catch (e: Throwable) { Typeface.create("sans-serif", Typeface.NORMAL) }
    }

    fun label(c: Context, key: String): String = FONTS.firstOrNull { it.first == key }?.second ?: FONTS[0].second

    /** بطاقة معاينة بلون الورق، بتستخدمها شاشات التخصيص عشان تغيير الشكل يبان قبل الحفظ. */
    fun preview(c: Context, col: LinearLayout, title: String, sub: String = ""): LinearLayout {
        val box = B4.card(c, col, goldBorder = true)
        B4.cardHead(c, box, title, sub, "◉")
        return box
    }

    fun sample(c: Context, size: Float = 16f, tf: Typeface? = null): TextView =
        B4.text(c, "نَصٌّ تَجْرِيبِيٌّ لِمُعَايَنَةِ الشَّكْلِ وَالْمَسَافَةِ، وَلَيْسَ اقْتِبَاسًا.", size, B4.ink(c, B4.Pal.NEW)).apply {
            if (tf != null) typeface = tf
            setPadding(0, B4.dp(c, 6), 0, B4.dp(c, 6))
        }

    /** «مش قادر» مكتوبة على الشاشة — الفراغ أهون من الاختراع. */
    fun todo(c: Context, card: LinearLayout, s: String) {
        card.addView(B4.text(c, "بلا مصدر: " + s, 11f, B4.bad(c)).apply {
            setPadding(0, B4.dp(c, 6), 0, 0)
        })
    }

    /** قراءة ملف من `assets` — بترجّع null لو مش موجود، واللي بينادي بيقول الحقيقة على الشاشة. */
    fun asset(c: Context, path: String): String? = try {
        c.assets.open(path).bufferedReader().use { it.readText() }
    } catch (e: Throwable) { null }

    fun json(c: Context, path: String): JSONArray? = try {
        val t = asset(c, path)
        if (t == null || t.isBlank()) null else JSONArray(t)
    } catch (e: Throwable) { null }

    /**
     * بلوك «المحتوى مش موجود». بيقول اسم الملف والحقول المطلوبة، وبيعرض `TODO(مصدر)` —
     * الفراغ أهون من الاختراع، والقاعدة دي طلب صريح من صاحب التطبيق.
     */
    fun missing(c: Context, card: LinearLayout, path: String, fields: String) {
        // 18 ديسمبر 2026: مسار الملف والحقول المطلوبة مش للمستخدم. اللي بيدخل التطبيق
        // مش عارف يعني ايه assets/sysa/aqida.json، و TODO(مصدر) كلام مبرمج على شاشة.
        // المعلومة اللي بتحتاجها للتصحيح بتروح للسجل.
        android.util.Log.d("DaftariContent", "missing: assets/" + path + " fields=" + fields)
        card.addView(B4.text(c, "المحتوى مش متاح في النسخة دي", 11.5f, B4.bad(c), bold = true))
        card.addView(B4.text(c, "النص بيتضاف أول ما يوصل بمصدره، من غير تحديث للتطبيق.", 11f, B4.muted(c, B4.Pal.NEW)).apply { setPadding(0, B4.dp(c, 4), 0, 0) })
    }
}
