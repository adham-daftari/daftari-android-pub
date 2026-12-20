package com.daftari.app.build.sys

import android.content.Context
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * SYS-11 — تصميم مختلف لكل قسم مع وحدة الهوية.
 *
 * اللي كان: كل باب له أيقونة (`DoorIcons.iconIdFor`)، وتصميم مختلف لأ.
 * اللي هنا: **خريطة تصميم لكل باب** — لون مميّز + نمط خلفية + محرف ترويسة + سطر
 * بيقول إيه اللي بيختلف. واللي **ما بيختلفش** مكتوب كمان.
 *
 * الخريطة دي هي المصدر الوحيد للون الباب؛ الباتش P-10 بيخلي `B4.header` يقراها.
 */
object SysBDoorDesign {

    class Door(
        val id: String,
        val label: String,
        val accent: Int,
        val pattern: String,
        val glyph: String,
        val differs: String
    )

    /** درجات من عائلة الهوية (كحلي/كريمي/ذهبي)، مش ألوان شاذة. */
    val map: List<Door> = listOf(
        Door("home", "شاشة اليوم", Color.parseColor("#C9A227"), "star", "☀", "ذهبي — نغمة اليوم والتاريخ"),
        Door("worship", "العبادة اليومية", Color.parseColor("#1F6F6B"), "arch", "◷", "أخضر مزرق — مواقيت وأقواس"),
        Door("quran", "القرآن", Color.parseColor("#2E7D4F"), "lattice", "❖", "أخضر — نصوص طويلة، تباعد أوسع"),
        Door("knowledge", "العلم", Color.parseColor("#24446E"), "star", "▤", "أزرق — جداول وبطاقات"),
        Door("dhikr", "الذكر", Color.parseColor("#5B4B8A"), "muqarnas", "✿", "بنفسجي — عدّاد كبير"),
        Door("seasons", "المواسم", Color.parseColor("#B4691E"), "arch", "☾", "عنبري — هجري ومناسبات"),
        Door("money", "المال", Color.parseColor("#4A5A6A"), "lattice", "◫", "رمادي مزرق — أرقام بارزة"),
        Door("family", "الأسرة", Color.parseColor("#8C3B4A"), "muqarnas", "❥", "نبيتي — دواير وقرابة"),
        Door("life", "الحياة", Color.parseColor("#6B7A3A"), "star", "✦", "زيتوني — قوائم طويلة"),
        Door("system", "النظام", Color.parseColor("#55606B"), "lattice", "⚙", "رمادي — إعدادات، أقل زخرفة")
    )

    fun of(id: String): Door? = map.firstOrNull { it.id == id }

    fun accent(c: Context, id: String): Int = of(id)?.accent ?: B4.gold(c)

    /** الهوية الواحدة — اللي ما بيتغيّرش بين الأبواب. */
    val unity: List<String> = listOf(
        "نصف قطر الكروت 22dp في كل الشاشات",
        "الخطوط من Typography — نفس العائلة والأحجام",
        "شبكة مسافات واحدة (Density): 4 · 8 · 12 · 16",
        "الاتجاه RTL وهامش 14dp",
        "الكحلي خلفية والكريمي سطح — في كل باب",
        "الذهبي محجوز للتأكيد، مش للزينة"
    )

    fun count(c: Context): Pair<Int, Int> {
        val doors = SB.doors(c)
        val covered = doors.count { of(it.first) != null }
        return covered to doors.size
    }
}

class Sys11 : Fragment() {

    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val cov = SysBDoorDesign.count(c)
        val line = "التصميم مغطّي " + SB.n(c, cov.first.toLong()) + " من " + SB.n(c, cov.second.toLong()) + " باب"
        SB.banner(c, col, line, if (cov.first == cov.second) B4.ok(c) else B4.gold(c))

        val s = S.section(c, col, "لكل باب تصميمه", "لون · نمط · محرف · الفرق", "◈")
        for (d in SysBDoorDesign.map) {
            val card = B4.card(c, s, false)
            val head = B4.hrow(c)
            val sw = View(c).apply {
                setBackgroundColor(d.accent)
                layoutParams = LinearLayout.LayoutParams(B4.dp(c, 10), B4.dp(c, 34)).apply { marginEnd = B4.dp(c, 8) }
            }
            head.addView(sw)
            head.addView(B4.text(c, d.glyph + "  " + d.label, 14f, B4.ink(c, B4.Pal.NEW), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            card.addView(head)
            val pv = SysBPatternView(c, d.pattern, d.accent, 90).apply {
                layoutParams = LinearLayout.LayoutParams(-1, B4.dp(c, 54)).apply { topMargin = B4.dp(c, 8) }
                setBackgroundColor(B4.navy(c, B4.Pal.NEW))
            }
            card.addView(pv)
            card.addView(B4.text(c, d.differs, 11.5f, B4.muted(c, B4.Pal.NEW)).apply { setPadding(0, B4.dp(c, 6), 0, 0) })
            SB.kv(c, card, "النمط", SysBPatterns.name(d.pattern))
        }

        val u = S.section(c, col, "الهوية الواحدة", "اللي ما بيتغيّرش", "◎")
        for (t in SysBDoorDesign.unity) {
            u.addView(B4.text(c, "•  " + t, 12f, B4.ink(c, B4.Pal.NEW)).apply { setPadding(0, B4.dp(c, 3), 0, 0) })
        }
        S.note(c, u, "التنويع في اللون والنمط والمحرف بس. لو كل باب غيّر الكروت والخطوط، التطبيق يبقى عشرة تطبيقات.")

        val n = S.section(c, col, "الحد", "بصراحة", "⚑")
        S.note(c, n, "الخريطة دي هي المصدر الوحيد للون الباب. تطبيقها في الترويسة لسه ما اتعملش — لغاية ما يتطبق، الشاشات بتعرض بلون الهوية العام.")
        S.note(c, n, "الأبواب بتتقرا من ملف تموضع الأبواب مش مكتوبة هنا؛ لو اتغيّر ملف التموضع، الشاشة بتقول كام باب اتغطى.")
        B4.footer(c, col, "10 أبواب · لون ونمط لكل باب · هوية واحدة")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "تصميم الأقسام", "لكل باب لونه ونمطه، والهوية واحدة")
        col = c0; reload(); return sv
    }
}
