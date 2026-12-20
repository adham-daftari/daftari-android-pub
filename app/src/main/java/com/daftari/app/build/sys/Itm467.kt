package com.daftari.app.build.sys

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONObject

/**
 * ITM-0467 — مستويات متدرجة، ووقت اختياري، وأصوات تنبيه بشرية قصيرة أو صمت،
 * ونتائج خاصة بالمستخدم دون ترتيب عام.
 *
 * **الصوت محكوم ببوابة الترخيص (ITM-0113):** «صوت بشري قصير» لازم يكون ملف
 * مسجّل بترخيصه. مفيش ملف زي ده في الشجرة، فالخيار الوحيد المتاح دلوقتي هو
 * **الصمت** — والخيار التاني بيبان ومكتوب جنبه إنه محتاج ملف مرخّص. مش بيشتغل
 * بصوت مخترع ولا بملف مجهول المصدر.
 *
 * **النتائج خاصة:** بتتحفظ على الجهاز، ومفيش ترتيب بين الناس — مفيش لوحة صدارة.
 */
object SysBGame {

    const val STORE = "s467"
    const val RESULTS = "s467r"

    val levels: List<String> = listOf("سهل", "متوسط", "صعب")

    fun level(c: Context): Int = S.prefs(c).getInt("s467_level", 0).coerceIn(0, 2)
    fun setLevel(c: Context, i: Int) { S.prefs(c).putInt("s467_level", i.coerceIn(0, 2)) }

    fun timerOn(c: Context): Boolean = S.prefs(c).getBool("s467_timer", false)
    fun setTimer(c: Context, v: Boolean) { S.prefs(c).putBool("s467_timer", v) }

    /** «صمت» أو «ملف». «ملف» بيتقفل لو مفيش ملف صوتي مرخّص. */
    fun sound(c: Context): String = S.prefs(c).get("s467_sound", "صمت")
    fun setSound(c: Context, v: String) { S.prefs(c).put("s467_sound", v) }

    /** صوت التنبيه متاح فعلًا؟ (ملف مرخّص مسجّل) */
    fun soundReady(c: Context): Boolean {
        for (o in SysBAudio.list(c)) {
            if (SysBAudio.complete(o) && o.optString("file", "").endsWith(".mp3")) return true
        }
        return false
    }

    fun pairs(c: Context): Int = when (level(c)) { 0 -> 4; 1 -> 6; else -> 8 }

    fun timeLimitSec(c: Context): Int = when (level(c)) { 0 -> 0; 1 -> 90; else -> 60 }

    fun record(c: Context, game: String, score: Int, seconds: Int) {
        val o = JSONObject()
        o.put("game", game)
        o.put("score", score)
        o.put("sec", seconds)
        o.put("level", level(c))
        o.put("at", System.currentTimeMillis())
        S.store(c, RESULTS).add(o)
        val all = S.store(c, RESULTS).list()
        if (all.size > 40) S.store(c, RESULTS).save(all.sortedByDescending { it.optLong("at", 0L) }.take(40))
    }

    fun results(c: Context): MutableList<JSONObject> =
        S.store(c, RESULTS).list().sortedByDescending { it.optLong("at", 0L) }.toMutableList()
}

class Itm467 : Fragment() {

    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val lvl = SysBGame.level(c)
        val timer = SysBGame.timerOn(c)
        val sound = SysBGame.sound(c)
        val ready = SysBGame.soundReady(c)

        SB.banner(
            c, col,
            "المستوى: " + SysBGame.levels[lvl] + " · الوقت: " + (if (timer) "مفعّل" else "مقفول") + " · الصوت: " + sound,
            B4.blue(c, B4.Pal.NEW)
        )

        val s = S.section(c, col, "المستوى", "بيغيّر عدد الأزواج والوقت", "◉")
        s.addView(S.seg(c, SysBGame.levels, lvl) { i -> SysBGame.setLevel(c, i); reload() })
        SB.kv(c, s, "أزواج", SB.n(c, SysBGame.pairs(c).toLong()))
        val limit = SysBGame.timeLimitSec(c)
        SB.kv(c, s, "حد الوقت", if (limit == 0) "بلا وقت" else SB.n(c, limit.toLong()) + " ثانية")

        val t = S.section(c, col, "الوقت", "اختياري", "⏱")
        B4.row(c, t, "عدّاد الوقت", if (timer) "مفعّل" else "مقفول", B4.toggle(c, timer))
        t.getChildAt(t.childCount - 1).setOnClickListener { SysBGame.setTimer(c, !timer); reload() }
        S.note(c, t, "لما يبقى مقفول مفيش ضغط وقت، والنتيجة بتتسجل بالثواني اللي أخدتها.")

        val v = S.section(c, col, "الصوت", "صمت أو ملف مرخّص", "♪")
        v.addView(S.seg(c, listOf("صمت", "ملف"), if (sound == "صمت") 0 else 1) { i ->
            if (i == 1 && !ready) {
                S.info(c, "مفيش ملف مرخّص", "«صوت بشري قصير» لازم يكون ملف مسجّل في جدول التراخيص. مفيش ملف زي ده دلوقتي، فالصمت هو المتاح.")
            } else {
                SysBGame.setSound(c, if (i == 0) "صمت" else "ملف")
                reload()
            }
        })
        SB.kv(c, v, "حالة الملف", if (ready) "فيه ملف مرخّص" else "مفيش ملف مرخّص — الصمت", if (ready) B4.ok(c) else B4.gold(c))
        S.note(c, v, "مفيش موسيقى في الألعاب أصلًا. أي صوت تنبيه بيمر من بوابة الترخيص (SysBAudio) قبل ما يتشغّل.")

        val r = S.section(c, col, "نتايجك", "خاصة بيك — بلا ترتيب عام", "▦")
        val all = SysBGame.results(c)
        if (all.isEmpty()) S.empty(c, r, "مفيش نتايج لسه.")
        all.take(12).forEach { o ->
            val score = SB.n(c, o.optInt("score", 0).toLong())
            val sec = SB.n(c, o.optInt("sec", 0).toLong())
            SB.kv(c, r, o.optString("game", "") + " · " + SB.stamp(o.optLong("at", 0L)), score + " نقطة · " + sec + " ثانية")
        }
        S.note(c, r, "مفيش لوحة صدارة ولا مقارنة بين الناس — النتيجة بتاعتك انت، والترتيب العام بيحوّل اللعب لمقارنة.")
        B4.footer(c, col, "مستويات · وقت اختياري · صمت أو ملف مرخّص")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "إعدادات الألعاب", "مستويات · وقت · صوت · نتايج خاصة")
        col = c0; reload(); return sv
    }
}
