package com.daftari.app.build.sys

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import com.daftari.app.quran.QuranDb
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * ITM-0449 — تظليل بأربعة ألوان + ملاحظة لكل تظليل + وسوم + مجموعات دراسة + بطاقات مراجعة.
 *
 * نص الآية بيتقرأ من `quran.db` وقت العرض، ومش بيتخزن في التظليل نفسه:
 * التظليل بيحفظ (السورة، الآية، من كلمة، لكلمة، اللون، الملاحظة، الوسوم) بس.
 *
 * بطاقات المراجعة بتتولّد بخوارزمية ثابتة معلنة على الشاشة:
 * نصف كلمات المدى (بالزيادة) = وجه البطاقة، والباقي = ظهرها. مفيش عشوائية.
 */
class Quran44Marks : Fragment() {
    private lateinit var col: LinearLayout

    private val colors = listOf("أصفر" to "#FFF3B0", "أخضر" to "#C8E6C9", "أزرق" to "#BBDEFB", "وردي" to "#F8BBD0")

    private fun marks(): JSONArray = try { JSONArray(SA.s(requireContext(), "q44.hl", "[]")) } catch (e: Throwable) { JSONArray() }
    private fun setMarks(a: JSONArray) = SA.setS(requireContext(), "q44.hl", a.toString())
    private fun sets(): JSONArray = try { JSONArray(SA.s(requireContext(), "q44.sets", "[]")) } catch (e: Throwable) { JSONArray() }
    private fun setSets(a: JSONArray) = SA.setS(requireContext(), "q44.sets", a.toString())

    private fun words(sura: Int, ayah: Int): List<String> = try {
        val t = QuranDb.ayahs(requireContext(), sura).firstOrNull { it.first == ayah }?.second ?: ""
        QKit.words(t)
    } catch (e: Throwable) { emptyList() }

    private fun rangeText(sura: Int, ayah: Int, from: Int, to: Int): String {
        val w = words(sura, ayah)
        if (w.isEmpty()) return "—"
        val a = (from - 1).coerceIn(0, w.size - 1)
        val b = (to - 1).coerceIn(0, w.size - 1)
        val lo = minOf(a, b); val hi = maxOf(a, b)
        return w.subList(lo, hi + 1).joinToString(" ")
    }

    private fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val all = marks()

        val s0 = S.section(c, col, "تظليل جديد", "4 ألوان · وملاحظة لكل تظليل", "▮")
        s0.addView(B4.button(c, "ظلّل مدى من آية", true) {
            S.ask(c, "تظليل جديد", listOf(
                "السورة (رقم)" to "1",
                "الآية (رقم)" to "1",
                "من كلمة" to "1",
                "لكلمة" to "1",
                "الملاحظة" to ""
            ), setOf(0, 1, 2, 3)) { v ->
                val sura = S.num(v.getOrElse(0) { "0" }).toInt()
                val ayah = S.num(v.getOrElse(1) { "0" }).toInt()
                val from = S.num(v.getOrElse(2) { "1" }).toInt()
                val to = S.num(v.getOrElse(3) { "1" }).toInt()
                if (sura !in 1..114 || ayah <= 0) { S.note(c, col, "سورة 1–114 وآية أكبر من صفر."); return@ask }
                val w = words(sura, ayah)
                if (w.isEmpty()) { S.note(c, col, "الآية مش موجودة في القاعدة."); return@ask }
                val o = JSONObject()
                o.put("id", System.currentTimeMillis())
                o.put("sura", sura); o.put("ayah", ayah)
                o.put("from", from.coerceIn(1, w.size)); o.put("to", to.coerceIn(1, w.size))
                o.put("color", 0)
                o.put("note", v.getOrElse(4) { "" }.trim())
                o.put("tags", JSONArray())
                o.put("date", today())
                all.put(o); setMarks(all); reload()
            }
        })
        S.note(c, s0, "الألوان: " + colors.joinToString(" · ") { it.first } + ". اللون بيتغير من قايمة التظليلات تحت.")

        val s1 = S.section(c, col, "تظليلاتي", SA.d(c, all.length().toString()) + " تظليل", "≡")
        if (all.length() == 0) {
            S.note(c, s1, "مفيش تظليل لسه.")
        } else {
            for (i in all.length() - 1 downTo 0) {
                val o = all.getJSONObject(i)
                val sura = o.optInt("sura", 1); val ayah = o.optInt("ayah", 1)
                val from = o.optInt("from", 1); val to = o.optInt("to", 1)
                val card = B4.card(c, s1)
                val head = B4.hrow(c)
                val ci = o.optInt("color", 0).coerceIn(0, 3)
                val dot = B4.text(c, "■", 16f, Color.parseColor(colors[ci].second), true)
                head.addView(dot)
                head.addView(B4.text(c, QKit.suraName(sura) + " · آية " + SA.d(c, ayah.toString()), 13f, B4.ink(c, B4.Pal.NEW), true))
                card.addView(head)
                S.kv(c, card, "المدى", rangeText(sura, ayah, from, to))
                val note = o.optString("note", "")
                if (note.isNotBlank()) S.kv(c, card, "ملاحظة", note)
                val tags = o.optJSONArray("tags") ?: JSONArray()
                if (tags.length() > 0) {
                    val tr = B4.hrow(c)
                    for (j in 0 until tags.length()) tr.addView(B4.pill(c, tags.getString(j), true))
                    card.addView(tr)
                }
                val row = B4.hrow(c)
                row.addView(B4.button(c, "اللون", false) {
                    o.put("color", (ci + 1) % 4); setMarks(all); reload()
                })
                row.addView(B4.button(c, "ملاحظة", false) {
                    S.ask(c, "الملاحظة", listOf("النص" to note)) { v ->
                        o.put("note", v.getOrElse(0) { "" }.trim()); setMarks(all); reload()
                    }
                })
                row.addView(B4.button(c, "وسم", false) {
                    S.ask(c, "وسم", listOf("الوسم" to "")) { v ->
                        val t = v.getOrElse(0) { "" }.trim()
                        if (t.isNotBlank()) { tags.put(t); o.put("tags", tags); setMarks(all); reload() }
                    }
                })
                row.addView(B4.button(c, "حذف", false) { all.remove(i); setMarks(all); reload() })
                card.addView(row)
            }
        }

        val tagsCount = HashMap<String, Int>()
        for (i in 0 until all.length()) {
            val t = all.getJSONObject(i).optJSONArray("tags") ?: continue
            for (j in 0 until t.length()) tagsCount[t.getString(j)] = (tagsCount[t.getString(j)] ?: 0) + 1
        }
        val s2 = S.section(c, col, "الوسوم", SA.d(c, tagsCount.size.toString()) + " وسم", "#")
        if (tagsCount.isEmpty()) S.note(c, s2, "مفيش وسوم.") else {
            val r = B4.hrow(c)
            for ((k, v) in tagsCount) r.addView(B4.pill(c, k + " " + SA.d(c, v.toString()), false))
            s2.addView(r)
        }

        val st = sets()
        val s3 = S.section(c, col, "مجموعات دراسة", SA.d(c, st.length().toString()) + " مجموعة", "▤")
        s3.addView(B4.button(c, "مجموعة جديدة", true) {
            S.ask(c, "مجموعة جديدة", listOf("اسم المجموعة" to "")) { v ->
                val name = v.getOrElse(0) { "" }.trim()
                if (name.isBlank()) { S.note(c, col, "الاسم مطلوب."); return@ask }
                val o = JSONObject(); o.put("name", name); o.put("items", JSONArray())
                st.put(o); setSets(st); reload()
            }
        })
        for (i in 0 until st.length()) {
            val o = st.getJSONObject(i)
            val items = o.optJSONArray("items") ?: JSONArray()
            val r = B4.hrow(c)
            r.addView(B4.text(c, o.optString("name") + " (" + SA.d(c, items.length().toString()) + ")", 13f, B4.ink(c, B4.Pal.NEW), true))
            r.addView(B4.button(c, "ضيف تظليل", false) {
                if (all.length() == 0) { S.note(c, col, "مفيش تظليل يتضاف."); return@button }
                val labels = (0 until all.length()).map { k ->
                    val h = all.getJSONObject(k)
                    QKit.suraName(h.optInt("sura", 1)) + ":" + h.optInt("ayah", 1)
                }
                SA.chips(c, labels, -1) { k ->
                    items.put(all.getJSONObject(k).optLong("id", 0L)); o.put("items", items); setSets(st); reload()
                }
                S.note(c, col, "اختار تظليل من الشرائح فوق.")
            })
            r.addView(B4.button(c, "حذف", false) { st.remove(i); setSets(st); reload() })
            s3.addView(r)
        }

        val s4 = S.section(c, col, "بطاقات مراجعة", "بتتولّد من تظليلاتك بخوارزمية ثابتة", "▭")
        S.note(c, s4, "القاعدة: كلمات المدى بتتقسم نصين — النص الأول (بالزيادة لو فردي) وجه البطاقة، والباقي ظهرها. لو المدى كلمة واحدة، الوجه الكلمة والظهر باقي الآية. نفس التظليل بيدي نفس البطاقة كل مرة.")
        if (all.length() == 0) {
            S.note(c, s4, "محتاج تظليل واحد على الأقل.")
        } else {
            for (i in 0 until all.length()) {
                val o = all.getJSONObject(i)
                val sura = o.optInt("sura", 1); val ayah = o.optInt("ayah", 1)
                val w = words(sura, ayah)
                if (w.isEmpty()) continue
                val from = o.optInt("from", 1).coerceIn(1, w.size)
                val to = o.optInt("to", 1).coerceIn(1, w.size)
                val lo = minOf(from, to) - 1; val hi = maxOf(from, to)
                val seg = w.subList(lo, hi)
                val half = (seg.size + 1) / 2
                val front = seg.subList(0, half).joinToString(" ")
                val back = if (seg.size == 1) w.joinToString(" ") else seg.subList(half, seg.size).joinToString(" ")
                val card = B4.card(c, s4)
                S.kv(c, card, "الوجه", front, true)
                S.kv(c, card, "الظهر", back)
                S.kv(c, card, "المصدر", QKit.suraName(sura) + " · آية " + SA.d(c, ayah.toString()))
            }
        }

        B4.footer(c, col, "التظليلات والوسوم والمجموعات محفوظة على الجهاز. نص الآية بيتقرأ من قاعدة المصحف وقت العرض ومش بيتخزن في التظليل.")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val c = requireContext()
        val (sc, cc) = B4.screen(c, "تظليل وملاحظات ومجموعات", "ITM-0449 · 4 ألوان · وسوم · بطاقات", "")
        col = cc
        reload()
        return sc
    }
}
