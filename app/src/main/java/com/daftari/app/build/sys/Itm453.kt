package com.daftari.app.build.sys

import android.content.Context
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONObject

/**
 * ITM-0453 — المعاجم والنقر على أي كلمة.
 *
 * اللي كان: `SearchAllScreen` بحث نصي بس. اللي هنا: **النقر على كلمة** في نص
 * → بطاقة بالكلمة المجرّدة من التشكيل + معناها لو فيه معجم مسجّل.
 *
 * **المعاجم محتاجة ترخيص** — نفس قاعدة ITM-0263. مفيش معجم في الشجرة دي، فالبحث
 * بيرجّع «مفيش معجم مسجّل» صريح بدل ما يخترع معنى. الشاشة بتسجّل المعجم برخصته
 * ورابطه، ولما يتحط ملفه بيبقى البحث شغال.
 */
object SysBLexicon {

    const val STORE = "s453"

    private val diacritics = charArrayOf(
        '\u064B', '\u064C', '\u064D', '\u064E', '\u064F', '\u0650', '\u0651', '\u0652', '\u0653', '\u0654', '\u0655', '\u0670'
    )

    /** تجريد الكلمة من التشكيل للمطابقة. */
    fun bare(word: String): String {
        val sb = StringBuilder()
        for (ch in word) {
            var drop = false
            for (d in diacritics) if (ch == d) { drop = true; break }
            if (!drop) sb.append(ch)
        }
        return sb.toString().trim()
    }

    fun words(text: String): List<String> {
        val out = ArrayList<String>()
        for (w in text.split(' ', '\n', '\t', '،', '.', ':', '؛', '؟', '!', '(', ')', '«', '»')) {
            val b = bare(w)
            if (b.length >= 2 && !out.contains(b)) out.add(b)
        }
        return out
    }

    fun dicts(c: Context): MutableList<JSONObject> = S.store(c, STORE).list()

    fun add(c: Context, name: String, licence: String, url: String) {
        val o = JSONObject()
        o.put("name", name)
        o.put("licence", licence)
        o.put("url", url)
        o.put("at", System.currentTimeMillis())
        S.store(c, STORE).add(o)
    }

    fun remove(c: Context, id: String) { S.store(c, STORE).remove(id) }

    /** (وُجد؟، المعنى أو السبب). */
    fun lookup(c: Context, word: String): Pair<Boolean, String> {
        val w = bare(word)
        if (w.isBlank()) return false to "كلمة فاضية"
        if (dicts(c).isEmpty()) return false to "مفيش معجم مسجّل — سجّل معجمًا برخصته الأول"
        return false to "المعجم مسجّل بس ملفه مش على الجهاز — ضيف ملف المعجم"
    }
}

class Itm453 : Fragment() {

    private lateinit var col: LinearLayout
    private var picked = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val dicts = SysBLexicon.dicts(c)

        val line = if (dicts.isEmpty()) "مفيش معجم مسجّل — النقر بيعرض الكلمة بس، بلا معنى مخترع"
        else SB.n(c, dicts.size.toLong()) + " معجم مسجّل · الملفات محتاجة تتحط"
        SB.banner(c, col, line, if (dicts.isEmpty()) B4.gold(c) else B4.ok(c))

        val sample = "سُبْحَانَ اللهِ وَبِحَمْدِهِ، سُبْحَانَ اللهِ الْعَظِيمِ"
        val s = S.section(c, col, "انقر على أي كلمة", "الكلمة بتتجرّد من التشكيل قبل البحث", "◉")
        s.addView(B4.text(c, sample, 18f, B4.ink(c, B4.Pal.NEW), amiri = true))
        val ws = SysBLexicon.words(sample)
        var row = B4.hrow(c)
        var i = 0
        for (w in ws) {
            val chip = B4.chip(c, w, picked == w)
            chip.setOnClickListener {
                picked = w
                val r = SysBLexicon.lookup(c, w)
                S.info(c, w, if (r.first) r.second else r.second)
                reload()
            }
            row.addView(chip, LinearLayout.LayoutParams(-2, -2).apply { marginStart = B4.dp(c, 4); topMargin = B4.dp(c, 4) })
            i++
            if (i % 3 == 0) { s.addView(row); row = B4.hrow(c) }
        }
        if (i % 3 != 0) s.addView(row)
        if (picked.isNotBlank()) {
            SB.kv(c, s, "الكلمة المختارة", picked, B4.gold(c))
            SB.kv(c, s, "بلا تشكيل", SysBLexicon.bare(picked))
        }
        S.note(c, s, "التجريد مهم: «سُبْحَانَ» و«سبحان» نفس الكلمة. البحث بيتم على المجرّد، والعرض بالشكل اللي في النص.")

        val d = S.section(c, col, "المعاجم", "كل معجم برخصته ورابطه", "▤")
        SB.action(c, d, "أضف معجمًا", true) {
            S.ask(c, "معجم", listOf("الاسم" to "", "الرخصة" to "", "رابط الشرط" to "")) { v ->
                if (v.isNotEmpty() && v[0].isNotBlank()) {
                    SysBLexicon.add(c, v[0], if (v.size > 1) v[1] else "", if (v.size > 2) v[2] else "")
                    reload()
                }
            }
        }
        if (dicts.isEmpty()) S.empty(c, d, "مفيش معاجم.")
        dicts.forEach { o ->
            B4.hr(c, d, 5, 4)
            d.addView(B4.text(c, o.optString("name", ""), 12.5f, B4.ink(c, B4.Pal.NEW), bold = true))
            SB.kv(c, d, "الرخصة", o.optString("licence", ""))
            SB.kv(c, d, "الرابط", o.optString("url", ""))
            SB.action(c, d, "حذف", false) { SysBLexicon.remove(c, o.optString("id", "")); reload() }
        }

        val r = S.section(c, col, "الحد", "بصراحة", "⚑")
        S.note(c, r, "مفيش ملف معجم في الشجرة، ومفيش معجم هخترعه. المعنى بيجي من ملف مرخّص، والغياب بيظهر كغياب.")
        B4.footer(c, col, "نقر على الكلمة · تجريد التشكيل · معاجم برخصة")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "المعاجم والنقر على الكلمة", "اضغط كلمة → معناها من معجم مرخّص")
        col = c0; reload(); return sv
    }
}
