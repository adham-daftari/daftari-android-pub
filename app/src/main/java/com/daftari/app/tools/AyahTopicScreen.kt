package com.daftari.app.tools

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.data.Prefs
import com.daftari.app.quran.QuranDb
import com.daftari.app.ui.design.Ui
import org.json.JSONObject

/**
 * ١٩ ديسمبر ٢٠٢٦ — شاشة «آيات موضوعية»: قسم واحد من أقسام مكتبة الآيات.
 *
 * البيانات في `ruqya.json` → `topics`: العنوان + المراجع (سورة، من، إلى) + الإسناد.
 * **مفيش نص آية مخزّن**؛ النص بيتقرا من `quran.db` وقت العرض، زي قسم الرقية الموجود.
 *
 * العرض بالتدريج (٤٠ آية في المرة): قسم «آيات العذاب» فيه ٦٣٩ آية، ورسمهم كلهم مرة
 * واحدة بيبطّأ الشاشة بلا داعي.
 */
class AyahTopicScreen(private val topicIndex: Int = 0) : Fragment() {

    private var col: LinearLayout? = null
    private var listBox: LinearLayout? = null
    private var moreBtn: View? = null
    private var flat: List<Pair<Int, Int>> = emptyList()
    private var shown = 0
    private var title = ""

    private val CHUNK = 40

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val (sv, col0) = Ui.page(ctx)
        col = col0
        try {
            val o = JSONObject(ctx.assets.open("ruqya.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
            val topics = o.optJSONArray("topics") ?: org.json.JSONArray()
            val t = topics.optJSONObject(topicIndex) ?: org.json.JSONObject()
            title = t.optString("t")
            val refs = t.optJSONArray("refs") ?: org.json.JSONArray()
            val acc = ArrayList<Pair<Int, Int>>()
            for (r in 0 until refs.length()) {
                val a = refs.optJSONArray(r) ?: continue
                val sura = a.optInt(0); val from = a.optInt(1); val to = a.optInt(2, from)
                for (ay in from..to) acc.add(sura to ay)
            }
            flat = acc
            col0.addView(Ui.title(ctx, title))
            col0.addView(Ui.muted(ctx, com.daftari.app.U.digits(flat.size.toString()) + " آية — النص من قاعدة القرآن المضمّنة"))
            col0.addView(Ui.source(ctx, t.optString("source")))
            col0.addView(Ui.muted(ctx, "الاختيار والترتيب من مصدره؛ الآيات بترتيب الشيخ مش بترتيب المصحف. النص نفسه من نص Tanzil (CC BY 3.0)."))
        } catch (e: Throwable) { CrashGuard.log(e); col0.addView(Ui.muted(ctx, "تعذّر تحميل القسم")) }
        val lb = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        listBox = lb
        col0.addView(lb)
        more()
        return sv
    }

    /** يرسم الدفعة التالية، وبيضيف زر «المزيد» لو لسه فيه آيات. */
    private fun more() {
        val ctx = context ?: return
        val box = listBox ?: return
        moreBtn?.let { box.removeView(it) }
        moreBtn = null
        val end = Math.min(shown + CHUNK, flat.size)
        var lastSura = -1
        for (k in shown until end) {
            val (sura, ayah) = flat[k]
            try {
                val txt = QuranDb.ayahs(ctx, sura).firstOrNull { it.first == ayah }?.second ?: continue
                if (sura != lastSura) {
                    box.addView(Ui.heading(ctx, "سورة " + QuranDb.SURA_NAMES[sura - 1]).apply {
                        setPadding(0, T.dp(ctx, 12), 0, T.dp(ctx, 2))
                    })
                    lastSura = sura
                }
                box.addView(Ui.quran(ctx, "﴿" + txt + "﴾", 17f))
                box.addView(Ui.source(ctx, "الآية " + com.daftari.app.U.digits(ayah.toString(), Prefs(ctx).arabicDigits)))
            } catch (e: Throwable) { CrashGuard.log(e) }
        }
        shown = end
        if (shown < flat.size) {
            val b = Ui.body(ctx, "المزيد (" + com.daftari.app.U.digits((flat.size - shown).toString()) + " آية متبقية)", 14f)
            b.isClickable = true
            b.setOnClickListener { more() }
            box.addView(b)
            moreBtn = b
        }
    }
}
