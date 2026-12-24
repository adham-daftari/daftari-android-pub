package com.daftari.app.tasmee

import android.content.Context
import com.daftari.app.data.Prefs
import com.daftari.app.tools.T
import org.json.JSONObject

/**
 * حالة التسميع: موضع الجلسة، وعدّ الغلطات لكل كلمة، وعدّ المرات السليمة.
 *
 * القاعدة اللي طلبها المالك: الكلمة اللي بتتغلط فيها بتغمق، وبتخفّ بعد **خمس مرات سليمة**
 * متتالية. الغلطة بتنقص واحدة من العدّ السليم (مش بتصفّره) — عشان الكلمة ما تفضلش غامقة للأبد.
 */
class TasmeeStore(ctx: Context) {
    private val sp = T.sp(ctx.applicationContext)
    private val prefs = Prefs(ctx.applicationContext)

    companion object {
        private const val CLEAN_TO_LIGHTEN = 5
        private fun key(s: Int, a: Int, w: Int) = "ts_${s}_${a}_$w"
    }

    /** موضع الجلسة: سورة/آية/كلمة. null يعني مفيش جلسة محفوظة. */
    var position: Triple<Int, Int, Int>?
        get() {
            val v = sp.getString("ts_pos", null) ?: return null
            return try {
                val p = v.split(':')
                Triple(p[0].toInt(), p[1].toInt(), p[2].toInt())
            } catch (e: Throwable) { null }
        }
        set(v) {
            if (v == null) sp.edit().remove("ts_pos").apply()
            else sp.edit().putString("ts_pos", "${v.first}:${v.second}:${v.third}").apply()
        }

    /** عدّ الغلطات على الكلمة (بيزيد). */
    fun mistakes(s: Int, a: Int, w: Int): Int = sp.getInt("tsm_${s}_${a}_$w", 0)

    /** عدّ المرات السليمة المتتالية (بيزيد للحد ٥). */
    fun cleanRuns(s: Int, a: Int, w: Int): Int = sp.getInt("tsc_${s}_${a}_$w", 0)

    fun markMistake(s: Int, a: Int, w: Int) {
        val e = sp.edit()
        e.putInt("tsm_${s}_${a}_$w", mistakes(s, a, w) + 1)
        // الغلطة بتنقص عدّ السليم بواحد بدل ما تصفّره.
        e.putInt("tsc_${s}_${a}_$w", (cleanRuns(s, a, w) - 1).coerceAtLeast(0))
        e.apply()
    }

    fun markClean(s: Int, a: Int, w: Int) {
        val cur = cleanRuns(s, a, w)
        if (cur < CLEAN_TO_LIGHTEN) sp.edit().putInt("tsc_${s}_${a}_$w", cur + 1).apply()
    }

    /** ٠ = فاتحة، ١ = أغمق. الشدّة بتزيد مع الغلطات وتقل مع المرات السليمة. */
    fun shade(s: Int, a: Int, w: Int): Float {
        val m = mistakes(s, a, w)
        if (m == 0) return 0f
        val runs = cleanRuns(s, a, w)
        val lightened = runs.toFloat() / CLEAN_TO_LIGHTEN
        return (m / (m + 1f) * (1f - lightened.coerceIn(0f, 1f))).coerceIn(0f, 1f)
    }

    /** نص الآية اللي اتسمّعت قبل كده — للعرض في «كمّل من حيث وقفت». */
    var lastSummary: String?
        get() = sp.getString("ts_sum", null)
        set(v) { sp.edit().putString("ts_sum", v).apply() }

    var limitsSeen: Boolean
        get() = prefs.getB("ts_limits_seen", false)
        set(v) { prefs.putB("ts_limits_seen", v) }

    /**
     * ٢٤ ديسمبر ٢٠٢٦ — **وضع الإخفاء اختياري، والافتراضي مقفول.**
     * اللي بيفتح شاشة التسميع أول مرة مش لازم يتفاجئ بشاشة بتفضى؛ الوضع بيتفتح بضغطة
     * ويفضل مفتوح زي ما المستخدم سابه. الاختيار محفوظ في نفس مكان باقي إعدادات التسميع.
     */
    var hideSaid: Boolean
        get() = prefs.getB("ts_hide_said", false)
        set(v) { prefs.putB("ts_hide_said", v) }

    /** تسجيل المستخدم محفوظ في ملفات التطبيق، ومفيش نسخة بتطلع منها. */
    fun recordingsDir(ctx: Context) = java.io.File(ctx.filesDir, "tasmee").apply { mkdirs() }

    fun saveRecordingMeta(name: String, sura: Int, ayah: Int, seconds: Int) {
        val o = JSONObject().put("sura", sura).put("ayah", ayah).put("seconds", seconds)
        sp.edit().putString("ts_rec_$name", o.toString()).apply()
    }

    fun recordings(): List<String> = sp.all.keys.filter { it.startsWith("ts_rec_") }.map { it.removePrefix("ts_rec_") }.sorted()
}
