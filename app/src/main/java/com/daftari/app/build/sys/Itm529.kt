package com.daftari.app.build.sys

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * ITM-0529 — إتاحة شاملة للمكفوفين وبرايل.
 *
 * اللي كان: `contentDescription` في ١٧ ملف. اللي هنا: (١) قايمة إتاحة عملية،
 * (٢) محوّل نص إلى **خلايا برايل** بترميز Unicode (U+2800 + النقاط)، فالنص العربي
 * يتقرا على سطر برايل إلكتروني أو يتنسخ.
 *
 * **الجدول معلَّم TODO(تحقق):** جدول الحروف العربية → نقاط برايل مكتوب هنا من
 * المرجع الشائع، ومحتاج مراجعة مختص قبل الاعتماد عليه في التعليم. الشاشة بتقول
 * ده صريح — الجدول مش معروض على إنه معتمد.
 */
object SysBBraille {

    /**
     * الحروف العربية → أرقام النقاط (١..٦).
     * TODO(تحقق): الجدول محتاج مراجعة مختص برايل عربي قبل الاعتماد التعليمي.
     */
    private val table: Map<Char, String> = mapOf(
        'ا' to "1", 'ب' to "12", 'ت' to "2345", 'ث' to "1456",
        'ج' to "245", 'ح' to "156", 'خ' to "1346", 'د' to "145",
        'ذ' to "2346", 'ر' to "1235", 'ز' to "1356", 'س' to "234",
        'ش' to "146", 'ص' to "12346", 'ض' to "12456", 'ط' to "23456",
        'ع' to "16", 'غ' to "126", 'ف' to "124", 'ق' to "12345",
        'ك' to "137", 'ل' to "123", 'م' to "134", 'ن' to "1345",
        'ه' to "125", 'و' to "2456", 'ي' to "24"
    )

    fun dots(ch: Char): String = table[ch] ?: ""

    /** خلية برايل لنقاط زي «123» → محرف Unicode. */
    fun cell(dots: String): String {
        var bits = 0
        for (ch in dots) {
            when (ch) {
                '1' -> bits = bits or 0x01
                '2' -> bits = bits or 0x02
                '3' -> bits = bits or 0x04
                '4' -> bits = bits or 0x08
                '5' -> bits = bits or 0x10
                '6' -> bits = bits or 0x20
            }
        }
        if (bits == 0) return ""
        return String(Character.toChars(0x2800 + bits))
    }

    /** النص → خلايا. المسافة بتفضل مسافة، والحرف اللي مش في الجدول بيتخطى. */
    fun toBraille(text: String): String {
        val sb = StringBuilder()
        for (ch in text) {
            if (ch == ' ' || ch == '\n') { sb.append(ch); continue }
            val d = dots(ch)
            if (d.isNotEmpty()) sb.append(cell(d))
        }
        return sb.toString()
    }

    fun coverage(): Pair<Int, Int> = table.size to 28
}

class Itm529 : Fragment() {

    private lateinit var col: LinearLayout
    private var text = "سبحان الله"

    private fun reload() {
        val c = requireContext(); col.removeAllViews()

        SB.banner(c, col, "محوّل برايل + قايمة إتاحة — والجدول محتاج مراجعة مختص", B4.gold(c))

        val s = S.section(c, col, "برايل", "النص ← خلايا Unicode", "⠷")
        val ed = EditText(c).apply {
            setText(text)
            textSize = 15f
            setPadding(B4.dp(c, 10), B4.dp(c, 10), B4.dp(c, 10), B4.dp(c, 10))
            background = B4.rounded(c, B4.soft(c, B4.Pal.NEW), 12)
            layoutParams = LinearLayout.LayoutParams(-1, -2)
        }
        s.addView(ed)
        SB.action(c, s, "حوّل", true) { text = ed.text.toString(); reload() }
        val out = SysBBraille.toBraille(text)
        s.addView(B4.text(c, out, 26f, B4.ink(c, B4.Pal.NEW)).apply { setPadding(0, B4.dp(c, 10), 0, 0) })
        val cov = SysBBraille.coverage()
        SB.kv(c, s, "حروف في الجدول", SB.n(c, cov.first.toLong()) + " من " + SB.n(c, cov.second.toLong()))
        SB.kv(c, s, "عدد الخلايا", SB.n(c, out.length.toLong()))
        S.note(c, s, "الترميز: U+2800 + مجموع النقاط. النقاط 1..6 = البتات 1 · 2 · 4 · 8 · 16 · 32.")

        val t = S.section(c, col, "الجدول", "حرف ← نقاط", "⌘")
        B4.tableHead(c, t, listOf("الحرف", "النقاط", "الخلية"))
        SysBBraille.dots('ا')
        for (ch in "ابتثجحخدذرزسشصضطظعغفقكلمنهوي") {
            val d = SysBBraille.dots(ch)
            if (d.isBlank()) continue
            B4.tableRow(c, t, listOf(ch.toString(), d, SysBBraille.cell(d)))
        }
        S.note(c, t, "الجدول من المرجع الشائع ومحتاج مراجعة مختص برايل عربي قبل استخدامه في التعليم. الشاشة بتعرضه كأداة، مش كمرجع معتمد.")

        val a = S.section(c, col, "قايمة الإتاحة", "اللي القارئ محتاجه", "☰")
        S.note(c, a, "1. كل عنصر قابل للضغط له نص أو وصف — والفحص في شاشة «قارئ الشاشة» بيقيسه.")
        S.note(c, a, "2. هدف اللمس 44×44dp على الأقل.")
        S.note(c, a, "3. العناوين بتتقرا كعناوين، فالتنقل بيهم سريع.")
        S.note(c, a, "4. الصور الزخرفية بتتشال من شجرة الإتاحة بدل وصف فاضي.")
        S.note(c, a, "5. مفيش معلومة باللون لوحده — الحالة دايمًا معاها كلمة.")
        S.note(c, a, "6. أحجام الخط والكثافة بيتحكموا من الإعدادات (SYS-28).")
        B4.footer(c, col, "برايل Unicode + قايمة إتاحة")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "الإتاحة وبرايل", "خلايا برايل + قايمة إتاحة")
        col = c0; reload(); return sv
    }
}
