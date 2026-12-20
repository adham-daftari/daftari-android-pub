package com.daftari.app.build.sys

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * ITM-0233 — المجتمع الاختياري بلا حسابات.
 *
 * اللي كان: `CommunityScreen` نشر محلي بس. اللي هنا: **حزمة مشاركة** — بتصدّر
 * اللي انت عايز تشاركه في ملف، وحد تاني يستوردها. **مفيش حساب ولا سيرفر ولا
 * تسجيل**: الهوية مش موجودة أصلًا، فاللي بيتشارك هو المحتوى بس.
 *
 * الحد: النقل بين الأجهزة يدوي (ملف). مفيش مزامنة تلقائية — وده اختيار، لأن
 * المزامنة معناها حساب ومعناها سيرفر.
 */
object SysBCommunity {

    const val FORMAT = "daftari-community/1"

    fun bundle(c: Context): JSONObject {
        val o = JSONObject()
        o.put("format", FORMAT)
        o.put("at", System.currentTimeMillis())
        val cards = JSONArray()
        for (card in SysBSm2.all(c)) {
            val r = JSONObject()
            r.put("id", card.id)
            r.put("front", card.front)
            r.put("back", card.back)
            cards.put(r)
        }
        o.put("cards", cards)
        val lessons = JSONArray()
        for (l in SysBLearn.lessons(c)) {
            if (!SysBLearn.hasSource(l)) continue
            val r = JSONObject()
            r.put("title", l.optString("title", ""))
            r.put("topic", l.optString("topic", ""))
            r.put("source", l.optString("source", ""))
            lessons.put(r)
        }
        o.put("lessons", lessons)
        return o
    }

    fun export(c: Context): File {
        val f = File(SB.sub(c, "community"), "bundle-" + System.currentTimeMillis() + ".json")
        try { f.writeText(bundle(c).toString(2)) } catch (e: Throwable) { }
        return f
    }

    /** دمج حزمة: بيضيف اللي مش موجود، وما بيمسحش حاجة. */
    fun import(c: Context, text: String): Int {
        val o = try { JSONObject(text) } catch (e: Throwable) { return -1 }
        if (o.optString("format", "") != FORMAT) return -1
        var added = 0
        val cards = o.optJSONArray("cards")
        if (cards != null) {
            val have = SysBSm2.all(c).map { it.front }.toHashSet()
            for (i in 0 until cards.length()) {
                val r = cards.optJSONObject(i) ?: continue
                val front = r.optString("front", "")
                if (front.isBlank() || have.contains(front)) continue
                SysBSm2.add(c, front, r.optString("back", ""))
                added++
            }
        }
        val lessons = o.optJSONArray("lessons")
        if (lessons != null) {
            val have = SysBLearn.lessons(c).map { it.optString("title", "") }.toHashSet()
            for (i in 0 until lessons.length()) {
                val r = lessons.optJSONObject(i) ?: continue
                val title = r.optString("title", "")
                if (title.isBlank() || have.contains(title)) continue
                SysBLearn.add(c, r.optString("topic", SysBLearn.topics[0]), title, r.optString("source", ""))
                added++
            }
        }
        return added
    }
}

class Itm233 : Fragment() {

    private lateinit var col: LinearLayout
    private var note = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        if (note.isNotBlank()) SB.banner(c, col, note, B4.ok(c))

        SB.banner(c, col, "مفيش حساب · مفيش سيرفر · مفيش تسجيل — المشاركة ملف", B4.blue(c, B4.Pal.NEW))

        val s = S.section(c, col, "حزمة المشاركة", "اللي بيتشارك: بطاقات ودروس بمصادرها", "⇄")
        val b = SysBCommunity.bundle(c)
        val cards = b.optJSONArray("cards")
        val lessons = b.optJSONArray("lessons")
        SB.kv(c, s, "بطاقات", SB.n(c, (if (cards == null) 0 else cards.length()).toLong()))
        SB.kv(c, s, "دروس بمصدر", SB.n(c, (if (lessons == null) 0 else lessons.length()).toLong()), B4.gold(c))
        SB.action(c, s, "صدّر الحزمة", true) {
            val f = SysBCommunity.export(c)
            note = "اتحفظت: " + f.name + " · " + SB.size(c, f.length())
            reload()
        }
        S.note(c, s, "الدروس بلا مصدر ما بتتصدّرش — اللي بيتشارك لازم يكون مصدره معاه.")

        val i = S.section(c, col, "استيراد", "الصق نص الحزمة اللي وصلتك", "⇩")
        SB.action(c, i, "استورد حزمة", false) {
            S.ask(c, "استيراد حزمة", listOf("نص الحزمة (JSON)" to "")) { v ->
                if (v.isNotEmpty() && v[0].isNotBlank()) {
                    val n = SysBCommunity.import(c, v[0])
                    note = if (n < 0) "الحزمة مش بصيغة دفتري" else "اتضاف " + SB.n(c, n.toLong()) + " عنصر"
                    reload()
                }
            }
        }
        S.note(c, i, "الدمج بيضيف الجديد بس — ما بيمسحش ولا بيعدّل حاجة عندك.")

        var listed: List<File> = ArrayList()
        try {
            val dir = SB.sub(c, "community")
            val arr = dir.listFiles()
            if (arr != null) {
                val sorted = ArrayList<File>()
                for (f in arr) sorted.add(f)
                sorted.sortWith(Comparator { a, b -> b.name.compareTo(a.name) })
                listed = sorted.take(8)
            }
        } catch (e: Throwable) { }
        val files = listed
        val l = S.section(c, col, "الحزم على الجهاز", "جاهزة للنقل يدويًا", "▤")
        if (files.isEmpty()) S.empty(c, l, "مفيش حزم مصدّرة.")
        files.forEach { f -> SB.kv(c, l, f.name, SB.size(c, f.length())) }

        val r = S.section(c, col, "ليه بلا حسابات", "القرار", "⚑")
        S.note(c, r, "أي حساب معناها هوية على سيرفر، ومعناها بيانات شخصية، ومعناها ترتيب بين الناس. الحزمة الملف بتحقق المشاركة من غير التلاتة.")
        B4.footer(c, col, "مشاركة ملف · بلا حساب · بلا سيرفر")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "المجتمع بلا حسابات", "حزمة مشاركة ملف — مفيش سيرفر")
        col = c0; reload(); return sv
    }
}
