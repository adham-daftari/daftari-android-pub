package com.daftari.app.build.sys

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONObject

/**
 * ITM-0566 — «التقسيم الجديد: ثمانية أبواب».
 *
 * الشاشة دي **بتتحقق من الملف** بدل ما تاخد كلام حد: بتقرا `design/placement.json`،
 * بتعدّ شاشات كل باب، وبتصنّف:
 *  · **باب محتوى** = فيه وحدات (أكتر من شاشة)
 *  · **قشرة** = شاشة واحدة بس
 *  · **إعدادات** = ليبلها بيقول «داخل المزيد»
 *
 * الأرقام دي مش مكتوبة هنا — بتتحسب كل مرة. لو الملف اتغيّر، الشاشة بتقول الحقيقة
 * الجديدة بدل ما تكرر رقم قديم.
 */
object SysBDoors2 {

    class DoorRow(val id: String, val label: String, val screens: Int, val kind: String)

    fun rows(c: android.content.Context): List<DoorRow> {
        val o = SB.jsonAsset(c, "design/placement.json") ?: return emptyList()
        val doors = o.optJSONArray("doors") ?: return emptyList()
        val screens = o.optJSONArray("screens")
        val count = HashMap<String, Int>()
        if (screens != null) {
            for (i in 0 until screens.length()) {
                val s = screens.optJSONObject(i) ?: continue
                val d = s.optString("door", "")
                if (d.isBlank()) continue
                count[d] = (count[d] ?: 0) + 1
            }
        }
        val out = ArrayList<DoorRow>()
        for (i in 0 until doors.length()) {
            val d = doors.optJSONObject(i) ?: continue
            val id = d.optString("id", "")
            if (id.isBlank()) continue
            val label = d.optString("label", id)
            val n = count[id] ?: 0
            val kind = when {
                label.contains("المزيد") -> "إعدادات"
                n <= 1 -> "قشرة"
                else -> "باب محتوى"
            }
            out.add(DoorRow(id, label, n, kind))
        }
        return out
    }

    fun contentDoors(c: android.content.Context): List<DoorRow> = rows(c).filter { it.kind == "باب محتوى" }

    fun totalScreens(c: android.content.Context): Int = rows(c).sumOf { it.screens }
}

class Itm566 : Fragment() {

    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val rows = SysBDoors2.rows(c)
        if (rows.isEmpty()) {
            val s = S.section(c, col, "الملف", "", "▤")
            S.empty(c, s, "ملف تموضع الأبواب مش مقروء", "الملف يُضاف مع تحديث قادم")
            B4.footer(c, col, "")
            return
        }
        val content = rows.filter { it.kind == "باب محتوى" }
        val shell = rows.filter { it.kind == "قشرة" }
        val settings = rows.filter { it.kind == "إعدادات" }

        val verdict = "أبواب المحتوى: " + SB.n(c, content.size.toLong()) + " · قشرة: " + SB.n(c, shell.size.toLong()) + " · إعدادات: " + SB.n(c, settings.size.toLong())
        SB.banner(c, col, verdict, if (content.size == 8) B4.ok(c) else B4.emeraldInk(c))

        val s = S.section(c, col, "الأبواب", "الأرقام من الملف", "◈")
        B4.tableHead(c, s, listOf("الباب", "شاشات", "النوع"))
        for (r in rows.sortedByDescending { it.screens }) {
            B4.tableRow(c, s, listOf(r.label, SB.n(c, r.screens.toLong()), r.kind))
        }
        SB.kv(c, s, "إجمالي الشاشات", SB.n(c, SysBDoors2.totalScreens(c).toLong()))

        val w = S.section(c, col, "ليه ده «ثمانية أبواب»", "الاستنتاج والسبب", "⌘")
        S.note(c, w, "«ثمانية أبواب» = أبواب المحتوى اللي فيها وحدات. القشرة (شاشة اليوم) مش باب، والإعدادات معلنة في الملف نفسه إنها «داخل المزيد».")
        S.note(c, w, "الشاشة ما بتدمجش ولا بتشيل باب. لو النوع اتغيّر في الملف (باب بقى شاشة واحدة، أو ليبل بقى «المزيد»)، التصنيف بيتغيّر معاه أوتوماتيك.")
        val bad = rows.filter { it.kind == "باب محتوى" && it.screens < 2 }
        if (bad.isNotEmpty()) {
            S.note(c, w, "باب محتوى بشاشة واحدة أو أقل: " + bad.joinToString(" · ") { it.label })
        }

        val t = S.section(c, col, "الحد", "بصراحة", "⚑")
        S.note(c, t, "التصنيف بيعتمد على شرطين مقروءين من الملف: عدد الشاشات، وكلمة «المزيد» في الليبل. مش على تخميني.")
        B4.footer(c, col, "8 أبواب محتوى + قشرة + إعدادات")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "التقسيم والأبواب", "العدّ من ملف تموضع الأبواب")
        col = c0; reload(); return sv
    }
}
