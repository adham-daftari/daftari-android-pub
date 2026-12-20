package com.daftari.app.build.sys

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * ITM-0521 — قفل الورثة: تقسيم مفتاح فك الصندوق بين أفراد الأسرة (شامير).
 *
 * السر هنا **كلمة فك القفل** اللي بيفتح صندوق الأمانة (ITM-0519). بيتقسم لـn جزء وأي k
 * بيعيد بناءه. **لا خادم ولا حساب**: الأجزاء بتتكتب/تتصور، والسر مش بيتحفظ في التطبيق.
 */
class Quran52Heirs : Fragment() {
    private lateinit var col: LinearLayout
    private var shares: List<String> = emptyList()
    private var k = 3
    private var n = 5

    private fun reload() {
        val c = requireContext(); col.removeAllViews()

        val s = S.section(c, col, "أنشئ الأجزاء", "العدد اللي تختاره", "⚿")
        s.addView(SA.slider(c, "عدد الأجزاء", 2, 10, n) { v -> n = v })
        s.addView(SA.slider(c, "الحد الأدنى للفتح", 2, 10, k) { v -> k = v })
        if (k > n) { k = n }
        S.kv(c, s, "المطلوب للفتح", SA.d(c, k.toString()) + " من " + SA.d(c, n.toString()), bold = true, color = B4.gold(c))
        s.addView(B4.button(c, "اقسم كلمة القفل") {
            S.ask(c, "كلمة فك القفل", listOf("الكلمة أو العبارة" to "")) { v ->
                val secret = v.getOrElse(0) { "" }.trim()
                if (secret.length < 4) { S.info(c, "قصيرة", "خليها 4 حروف على الأقل."); return@ask }
                try {
                    shares = Shamir.split(secret.toByteArray(Charsets.UTF_8), n, k).map { Shamir.encode(it) }
                    S.info(c, "اتقسمت", "الأجزاء جاهزة تحت — انسخ كل جزء واديه لصاحبه. التطبيق مش محتفظ بالكلمة.")
                    reload()
                } catch (e: Throwable) { S.info(c, "مش قادر", "التقسيم فشل: " + e.message) }
            }
        })

        val l = S.section(c, col, "الأجزاء", if (shares.isEmpty()) "مفيش أجزاء" else SA.d(c, shares.size.toString()) + " جزء", "▤")
        if (shares.isEmpty()) {
            S.empty(c, l, "لسه مفيش أجزاء — ابدأ من فوق")
        } else {
            shares.forEachIndexed { i, sh ->
                val row = B4.hrow(c).apply { setPadding(0, B4.dp(c, 6), 0, B4.dp(c, 6)) }
                row.addView(B4.text(c, "جزء " + SA.d(c, (i + 1).toString()), 13f, B4.ink(c, B4.Pal.NEW), bold = true),
                    LinearLayout.LayoutParams(0, -2, 1f))
                row.addView(B4.text(c, "نسخ", 12f, B4.blue(c, B4.Pal.NEW), bold = true).apply {
                    setPadding(B4.dp(c, 8), 0, B4.dp(c, 8), 0); isClickable = true
                    setOnClickListener {
                        try {
                            (c.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                                .setPrimaryClip(ClipData.newPlainText("جزء " + (i + 1), sh))
                            S.info(c, "اتنسخ", "الجزء " + SA.d(c, (i + 1).toString()) + " في الحافظة.")
                        } catch (e: Throwable) { S.info(c, "مش قادر", "الحافظة مش متاحة.") }
                    }
                })
                l.addView(row)
                l.addView(B4.text(c, sh, 10f, B4.muted(c, B4.Pal.NEW)))
                B4.hr(c, l, 0, 0)
            }
            S.note(c, l, "كل جزء لوحده مش بيفتح حاجة. أي " + SA.d(c, k.toString()) + " أجزاء بيعيدوا بناء الكلمة.")
        }

        val j = S.section(c, col, "افتح", "حط الأجزاء اللي معاك", "◉")
        val box = EditText(c).apply {
            hint = "كل جزء في سطر"; textSize = 11f; minLines = 3
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        j.addView(box)
        j.addView(B4.button(c, "استرجع الكلمة", false) {
            val parts = box.text.toString().split("\n").map { it.trim() }.filter { it.isNotBlank() }
                .mapNotNull { Shamir.decode(it) }
            if (parts.size < 2) { S.info(c, "ناقص", "محتاج جزئين على الأقل."); return@button }
            try {
                val secret = String(Shamir.combine(parts), Charsets.UTF_8)
                S.info(c, "الكلمة", secret)
            } catch (e: Throwable) { S.info(c, "مش قادر", "الأجزاء مش متوافقة: " + e.message) }
        })
        S.note(c, j, "الأجزاء اللي أقل من الحد الأدنى بتطلع كلمة غلط — وده طبيعي في شامير: مفيش إشارة «جزء ناقص». عشان كده العدد الأدنى لازم يتحفظ مع أفراد الأسرة.")
        S.note(c, j, "التطبيق مش بيحفظ السر ولا الأجزاء. اقفل الشاشة = ضاع اللي في الذاكرة.")
        B4.footer(c, col, "محرك شامير على GF(256) — بلا خادم ولا حساب")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "قفل الورثة", "ITM-0521 · k من n")
        col = c0; reload(); return sv
    }
}
