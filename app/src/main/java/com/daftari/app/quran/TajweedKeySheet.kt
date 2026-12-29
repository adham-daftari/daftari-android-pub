package com.daftari.app.quran

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.daftari.app.CrashGuard
import com.daftari.app.U
import com.daftari.app.ui.design.ScopedPalette
import org.json.JSONObject

/**
 * ٢٩ ديسمبر ٢٠٢٦ — **مفتاح ألوان التجويد** (قرار Main ١٢:١١ص).
 *
 * ليه: تاب «ألوان التجويد» مش زي «ملوّن». «ملوّن» = نص ملوّن وبس. «ألوان التجويد»
 * = نفس النص الملوّن **+ مفتاح** تحت الصفحة فيه القاعدة واسمها وشيب لونها.
 *
 * قواعد المفتاح:
 * - **القواعد بتتجمع تحت اللون** مش سطر لكل قاعدة (١٧ قاعدة · ٩ ألوان).
 * - **اللي مالوش لون يتقال صريح**: تفخيم · الراء · لام الجلالة — «بتتعلّم مش بتتلّون»،
 *   ومفيش لون مخترع لهم.
 * - **المثال من الصفحة اللي قدامه** (`quran/page-ayahs.json` بيدّي مدى آيات الصفحة).
 *   لو الصفحة مفيهاش مثال للقاعدة، السطر بيبان **بلا مثال** — مش بنركّب مثال من صفحة تانية.
 */
object TajweedKeySheet {

    /** قواعد بتتعلّم ومش بتتلّون — نص صريح، مش لون مخترع. */
    private val NO_COLOR = listOf("تفخيم", "الراء", "لام الجلالة")

    private fun pageAyahs(ctx: Context, page: Int): List<Triple<Int, Int, Int>> = try {
        val js = JSONObject(ctx.assets.open("quran/page-ayahs.json").bufferedReader().use { it.readText() })
        val a = js.optJSONArray(page.toString()) ?: org.json.JSONArray()
        (0 until a.length()).mapNotNull { i ->
            val t = a.optJSONArray(i) ?: return@mapNotNull null
            Triple(t.optInt(0), t.optInt(1), t.optInt(2))
        }
    } catch (e: Throwable) { CrashGuard.log(e); emptyList() }

    /** مثال حقيقي من آيات الصفحة لقاعدة معيّنة، أو null لو الصفحة مفيهاش مثال. */
    private fun example(ctx: Context, page: Int, rules: Set<Char>): String? {
        try {
            for ((sura, from, to) in pageAyahs(ctx, page)) {
                val ayahs = TajweedStore.sura(ctx, sura)
                for (i in ayahs.indices) {
                    val n = i + 1
                    if (n < from) continue
                    if (to > 0 && n > to) continue
                    val ay = ayahs[i]
                    for (sp in ay.spans) {
                        if (sp.rule !in rules) continue
                        val a = sp.start.coerceIn(0, ay.text.length)
                        val b = sp.end.coerceIn(a, ay.text.length)
                        val frag = ay.text.substring(a, b).trim()
                        if (frag.length in 3..40) return frag
                    }
                }
                return null
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
        return null
    }

    /** بيفتح الشيت على الصفحة دي. */
    fun show(ctx: Context, page: Int) {
        val d = ctx.resources.displayMetrics.density
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((18 * d).toInt(), (14 * d).toInt(), (18 * d).toInt(), (18 * d).toInt())
            setBackgroundColor(0xFFFFF7E2.toInt())
        }
        col.addView(TextView(ctx).apply {
            text = "ألوان أحكام التجويد"
            textSize = 17f
            setTextColor(ScopedPalette.NAVY)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            gravity = Gravity.CENTER
        })
        col.addView(TextView(ctx).apply {
            text = "القواعد اللي بتشترك في لون متجمّعة تحته. الأمثلة من الصفحة اللي قدامك."
            textSize = 12f
            setTextColor(0xFF6B5A2A.toInt())
            setPadding(0, (4 * d).toInt(), 0, (10 * d).toInt())
            gravity = Gravity.CENTER
        })

        // ٢٩ ديسمبر ٢٠٢٦ — سطر «بتتعلّم مش بتتلّون» فوق الشيت مش تحته: تحت كان بيطلع
        // بره الشاشة والمستخدم مايشوفهوش.
        col.addView(TextView(ctx).apply {
            text = "قواعد بتتعلّم مش بتتلّون: " + NO_COLOR.joinToString(" · ")
            textSize = 12f
            setTextColor(0xFF6B5A2A.toInt())
            setPadding(0, 0, 0, (10 * d).toInt())
            gravity = Gravity.CENTER
        })

        // تجميع القواعد تحت اللون
        val byColor = LinkedHashMap<Int, MutableList<Pair<Char, String>>>()
        for ((k, v) in TajweedStore.RULES) {
            byColor.getOrPut(v.second) { mutableListOf() }.add(k to v.first)
        }
        for ((color, rules) in byColor) {
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, (7 * d).toInt(), 0, (7 * d).toInt())
                gravity = Gravity.CENTER_VERTICAL
            }
            val sw = android.view.View(ctx).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(color)
                    setStroke((1 * d).toInt().coerceAtLeast(1), 0x33000000)
                }
            }
            row.addView(sw, LinearLayout.LayoutParams((14 * d).toInt(), (14 * d).toInt()).apply {
                marginEnd = (10 * d).toInt()
            })
            val names = rules.joinToString(" · ") { it.second }
            val ex = example(ctx, page, rules.map { it.first }.toSet())
            val colTxt = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
            colTxt.addView(TextView(ctx).apply {
                text = names
                textSize = 13f
                setTextColor(ScopedPalette.NAVY)
            })
            if (ex != null) {
                colTxt.addView(TextView(ctx).apply {
                    text = "مثال: " + ex
                    textSize = 13f
                    setTextColor(color)
                })
            }
            row.addView(colTxt, LinearLayout.LayoutParams(0, -2, 1f))
            col.addView(row)
        }

        col.addView(TextView(ctx).apply {
            text = "وضع التلوين — الرسم مش نسخة الطبعة"
            textSize = 11f
            setTextColor(0xFF8A7A4A.toInt())
            setPadding(0, (8 * d).toInt(), 0, 0)
        })

        val sv = ScrollView(ctx).apply { addView(col) }
        // شيت من تحت بحوار عادي (مفيش اعتماد على مكتبة material)
        val dlg = android.app.Dialog(ctx)
        dlg.setContentView(sv)
        dlg.window?.let { w ->
            w.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(0xFFFFF7E2.toInt()))
            w.setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                (ctx.resources.displayMetrics.heightPixels * 0.72f).toInt())
            w.setGravity(Gravity.BOTTOM)
        }
        dlg.show()
    }
}
