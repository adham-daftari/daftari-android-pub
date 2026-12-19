package com.daftari.app.tools

import android.os.Bundle
import android.os.SystemClock
import android.util.Log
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
 * ١٩ ديسمبر ٢٠٢٦ (تعديل بعد مراجعة): النطاقات بتتحل **مرة واحدة** لأول عرض، والناتج
 * بيتحفظ في `resolved`. «المزيد» بيحرّك المؤشر على القايمة المحلولة — **مش** بيستعلم
 * قاعدة البيانات تاني. قسم «آيات العذاب» ٦٣٩ آية، وكان الاستعلام لكل آية عند كل ضغطة
 * هو اللي بيخلّي الشاشة تقل.
 *
 * كل دفعة بتسجّل وقتها في `DAFTARI_TOPIC` (أول عرض + كل «المزيد») عشان الزمن يبقى رقم
 * مقيس، مش إحساس.
 */
class AyahTopicScreen(private val topicIndex: Int = 0) : Fragment() {

    private data class Item(val sura: Int, val ayah: Int, val text: String)

    private var col: LinearLayout? = null
    private var listBox: LinearLayout? = null
    private var moreBtn: View? = null
    private var resolved: List<Item> = emptyList()
    private var shown = 0
    private var title = ""
    private var opened = false

    private val CHUNK = 40

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val (sv, col0) = Ui.page(ctx)
        col = col0
        val t0 = SystemClock.elapsedRealtime()
        try {
            val o = JSONObject(ctx.assets.open("ruqya.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
            val topics = o.optJSONArray("topics") ?: org.json.JSONArray()
            val t = topics.optJSONObject(topicIndex) ?: org.json.JSONObject()
            title = t.optString("t")
            val refs = t.optJSONArray("refs") ?: org.json.JSONArray()

            // ١) فكّ النطاقات لمراجع، مع كاش لكل سورة (استعلام واحد للسورة مش للآية).
            val wanted = ArrayList<Pair<Int, Int>>()
            for (r in 0 until refs.length()) {
                val a = refs.optJSONArray(r) ?: continue
                val sura = a.optInt(0); val from = a.optInt(1); val to = a.optInt(2, from)
                for (ay in from..to) wanted.add(sura to ay)
            }
            val cache = HashMap<Int, Map<Int, String>>()
            val out = ArrayList<Item>(wanted.size)
            for ((sura, ayah) in wanted) {
                val m = cache.getOrPut(sura) {
                    try { QuranDb.ayahs(ctx, sura).toMap() } catch (e: Throwable) { CrashGuard.log(e); emptyMap() }
                }
                val txt = m[ayah] ?: continue     // مرجع مش موجود = يتشال ويبان في العدّ، مش يُخترع
                out.add(Item(sura, ayah, txt))
            }
            resolved = out

            col0.addView(Ui.title(ctx, title))
            col0.addView(Ui.muted(ctx, com.daftari.app.U.digits(resolved.size.toString()) + " آية — النص من قاعدة القرآن المضمّنة"))
            col0.addView(Ui.source(ctx, t.optString("source")))
            col0.addView(Ui.muted(ctx, "فهرس آيات بالمعنى، مش رقية. الرقية في القسم اللي فوق. الآيات بترتيب الشيخ مش بترتيب المصحف، والنص من Tanzil (CC BY 3.0)."))
            Log.e("DAFTARI_TOPIC", "resolve topic=" + topicIndex + " refs=" + wanted.size +
                " resolved=" + resolved.size + " ms=" + (SystemClock.elapsedRealtime() - t0))
        } catch (e: Throwable) {
            CrashGuard.log(e); col0.addView(Ui.muted(ctx, "تعذّر تحميل القسم"))
        }
        val lb = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        listBox = lb
        col0.addView(lb)
        more()
        return sv
    }

    /** يرسم الدفعة التالية من القايمة المحلولة، ويضيف «المزيد» لو لسه فيه. */
    private fun more() {
        val ctx = context ?: return
        val box = listBox ?: return
        val t0 = SystemClock.elapsedRealtime()
        moreBtn?.let { box.removeView(it) }
        moreBtn = null
        val end = Math.min(shown + CHUNK, resolved.size)
        var lastSura = -1
        for (k in shown until end) {
            val it = resolved[k]
            if (it.sura != lastSura) {
                box.addView(Ui.heading(ctx, "سورة " + QuranDb.SURA_NAMES[it.sura - 1]).apply {
                    setPadding(0, T.dp(ctx, 12), 0, T.dp(ctx, 2))
                })
                lastSura = it.sura
            }
            box.addView(Ui.quran(ctx, "﴿" + it.text + "﴾", 17f))
            box.addView(Ui.source(ctx, "الآية " + com.daftari.app.U.digits(it.ayah.toString(), Prefs(ctx).arabicDigits)))
        }
        shown = end
        if (shown < resolved.size) {
            val b = Ui.body(ctx, "المزيد (" + com.daftari.app.U.digits((resolved.size - shown).toString()) + " آية متبقية)", 14f)
            b.isClickable = true
            b.setOnClickListener { more() }
            box.addView(b)
            moreBtn = b
        }
        Log.e("DAFTARI_TOPIC", (if (!opened) "first" else "more") + " topic=" + topicIndex +
            " from=" + (shown - (end - shown)) + " to=" + shown + " of=" + resolved.size +
            " ms=" + (SystemClock.elapsedRealtime() - t0))
        opened = true
    }
}
