package com.daftari.app.build.sys

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import com.daftari.app.data.Prefs
import com.daftari.app.prayer.PrayerEngine
import org.json.JSONObject

/**
 * ITM-0536 — مرساة العادات.
 *
 * العادة بتتربط بمرساة (صلاة أو وقت) بإزاحة بالدقايق، والشاشة بتحسب **ميعادها النهارده**
 * من `PrayerEngine` نفسه — مفيش وقت مكتوب بالإيد. وتسجّل اللي خلص، وبتشيل أيام سماح.
 */
class Sys536 : Fragment() {
    private lateinit var col: LinearLayout

    private fun anchorMinutes(c: android.content.Context, anchor: String, offset: Int): Int? = try {
        val prefs = Prefs(c)
        val t = PrayerEngine.timesFor(prefs, java.time.LocalDate.now())
        if (anchor == "الآن") com.daftari.app.U.nowMinutes() + offset
        else t[anchor]?.let {
            val d = PrayerEngine.dateWithOffset(prefs, anchor, it)
            d.hours * 60 + d.minutes + offset
        }
    } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e); null }

    private fun hm(mins: Int?): String = if (mins == null) "غير معروف" else {
        val m = ((mins % 1440) + 1440) % 1440
        S2.n(m / 60) + ":" + (if (m % 60 < 10) "0" else "") + S2.n(m % 60)
    }

    private fun done(o: JSONObject): Boolean {
        val set = o.optString("done", "")
        return set.split(",").contains(java.time.LocalDate.now().toString())
    }

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        val habits = S.store(c, "s536").list()
        val anchors = ArrayList<String>()
        anchors.add("الآن")
        for (p in PrayerEngine.FIVE) anchors.add(p)

        val s = S.section(c, col, "مرساة العادات", "عادة مربوطة بوقت", "◈")
        // ٢٦ ديسمبر ٢٠٢٦ — «عاداتك: لا شيء» فراغ بلا سبب.
        S.kv(c, s, "عاداتك",
            if (habits.isEmpty()) "مش متاح في النسخة دي" else S2.n(habits.size), bold = true)
        S.note(c, s, "الميعاد محسوب من مواقيت جهازك. لو المواقيت مش متظبطة، الميعاد بيبان «غير معروف» بدل رقم مخترع.")

        for (o in habits) {
            val id = o.optString("id")
            val anchor = o.optString("anchor", PrayerEngine.FIVE[0])
            val offset = o.optInt("offset", 0)
            val card = B4.card(c, col)
            B4.cardHead(c, card, o.optString("name"), "بعد " + anchor + " بـ" + S2.n(offset) + " دقيقة", "◆")
            S.kv(c, card, "الميعاد النهارده", hm(anchorMinutes(c, anchor, offset)), bold = true)
            S.kv(c, card, "الحالة", if (done(o)) "خلصت ✓" else "لسه", bold = true,
                color = if (done(o)) B4.ok(c) else B4.muted(c))
            card.addView(B4.button(c, if (done(o)) "رجّعها" else "خلصتها") {
                val set = o.optString("done", "").split(",").filter { it.isNotBlank() }.toMutableSet()
                val today = java.time.LocalDate.now().toString()
                if (set.contains(today)) set.remove(today) else set.add(today)
                S.store(requireContext(), "s536").update(id) { it.put("done", set.joinToString(",")) }
                reload()
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) })
            card.addView(B4.button(c, "غيّر المرساة", filled = false) {
                S.ask(requireContext(), "المرساة",
                    listOf("المرساة (" + anchors.joinToString(" · ") + ")" to anchor, "الإزاحة (دقيقة)" to offset.toString()), setOf(1)) { v ->
                    val a = if (anchors.contains(v[0])) v[0] else anchor
                    S.store(requireContext(), "s536").update(id) {
                        it.put("anchor", a)
                        it.put("offset", S.num(v[1]).toInt())
                    }
                    reload()
                }
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 4) })
            card.addView(B4.button(c, "امسح العادة", filled = false) {
                S.store(requireContext(), "s536").remove(id); reload()
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 4) })
        }

        col.addView(B4.button(c, "عادة جديدة") {
            S.ask(requireContext(), "عادة جديدة",
                listOf("الاسم" to "", "المرساة (" + anchors.joinToString(" · ") + ")" to PrayerEngine.FIVE[0], "الإزاحة (دقيقة)" to "0"), setOf(2)) { v ->
                if (v[0].isNotBlank()) {
                    val o = JSONObject()
                    o.put("name", v[0])
                    o.put("anchor", if (anchors.contains(v[1])) v[1] else PrayerEngine.FIVE[0])
                    o.put("offset", S.num(v[2]).toInt())
                    o.put("done", "")
                    S.store(requireContext(), "s536").add(o)
                    reload()
                }
            }
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 10) })

        B4.footer(c, col, "المواقيت من محرك التطبيق · محلي")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "مرساة العادات", "ITM-0536 · عادة بوقت")
        col = c0
        reload()
        return sv
    }
}
