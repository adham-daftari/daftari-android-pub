package com.daftari.app.ui.design

import com.daftari.app.ui.design.AppColors
import com.daftari.app.R
import android.content.Context
import com.daftari.app.CrashGuard
import com.daftari.app.tools.T
import org.json.JSONObject

/**
 * رموز التصميم v8: تُقرأ من assets/design/tokens.json (والوضع الليلي من tokens.night.json)،
 * مع سلّم خطوط وشبكة مسافات موحّدة لكل الشاشات.
 */
object Tokens {

    var primary = AppColors.c_12402f; private set
    var primaryDark = AppColors.c_0b2a1f; private set
    var primarySoft = AppColors.c_1c5a44; private set
    var accent = AppColors.c_c9a227; private set
    var accentSoft = AppColors.c_e6d08a; private set
    var onPrimary = AppColors.c_faf7f1; private set
    var onAccent = AppColors.c_10253f; private set
    var success = AppColors.c_2e7d4f; private set
    var warning = AppColors.c_b8860b; private set
    var error = AppColors.c_9b2c2c; private set

    /** تدرّج الرمادي: 0 خلفية … 8 أغمق نص */
    var greys = intArrayOf(
        AppColors.c_faf7f1, AppColors.c_f2ede3, AppColors.c_e8e1d4, AppColors.c_d9d1c1,
        AppColors.c_bfb6a4, AppColors.c_9a9285, AppColors.c_6e675c, AppColors.c_4a443c, AppColors.c_2a251f
    ); private set

    var bg = greys[0]; private set
    var surface = AppColors.c_ffffff; private set
    var ink = greys[8]; private set
    var muted = greys[6]; private set

    var typeScale = floatArrayOf(12f, 13f, 14f, 16f, 18f, 22f, 28f, 34f); private set
    var elevationDp = intArrayOf(0, 1, 3, 6, 10); private set
    var space: List<Int> = listOf(4, 8, 12, 16, 24, 32, 48); private set
    var nightSwatches: List<Pair<String, Int>> = emptyList(); private set

    fun dp(ctx: Context, v: Int): Int = T.dp(ctx, v)

    private fun hex(s: String?, def: Int): Int = try {
        if (s.isNullOrBlank()) def else android.graphics.Color.parseColor(s)
    } catch (e: Throwable) { def }

    private fun readAsset(ctx: Context, name: String): JSONObject? = try {
        ctx.assets.open("design/$name").use { JSONObject(it.readBytes().toString(Charsets.UTF_8)) }
    } catch (e: Throwable) { CrashGuard.log(e); null }

    /** يحمّل رموز النهار (أو يرجّع القيم الافتراضية لو الملف مش موجود) */
    fun load(ctx: Context) {
        val o = readAsset(ctx, "tokens.json") ?: return
        try {
            val c = o.optJSONObject("color") ?: return
            primary = hex(c.optString("primary"), primary)
            primaryDark = hex(c.optString("primaryDark"), primaryDark)
            primarySoft = hex(c.optString("primarySoft"), primarySoft)
            accent = hex(c.optString("accent"), accent)
            accentSoft = hex(c.optString("accentSoft"), accentSoft)
            onPrimary = hex(c.optString("onPrimary"), onPrimary)
            onAccent = hex(c.optString("onAccent"), onAccent)
            c.optJSONArray("grey")?.let { a ->
                if (a.length() >= 9) {
                    val g = IntArray(9) { i -> hex(a.optString(i), greys[i]) }
                    greys = g; bg = g[0]; ink = g[8]; muted = g[6]
                }
            }
            c.optJSONObject("semantic")?.let { s ->
                success = hex(s.optString("success"), success)
                warning = hex(s.optString("warning"), warning)
                error = hex(s.optString("error"), error)
            }
            o.optJSONObject("type")?.optJSONArray("scale")?.let { a ->
                if (a.length() > 0) typeScale = FloatArray(a.length()) { i -> a.optDouble(i, typeScale.getOrElse(i) { 14f }.toDouble()).toFloat() }
            }
            o.optJSONArray("elevation")?.let { a ->
                if (a.length() > 0) elevationDp = IntArray(a.length()) { i -> a.optJSONObject(i)?.optInt("dp", 0) ?: 0 }
            }
            o.optJSONObject("space")?.optJSONArray("steps")?.let { a ->
                if (a.length() > 0) space = List(a.length()) { i -> a.optInt(i, 8) }
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    /** الوضع الليلي: نفس أسماء الرموز بقيم أغمق، وتُعرض في المعرض كشرائح */
    fun loadNight(ctx: Context) {
        val o = readAsset(ctx, "tokens.night.json") ?: run { nightSwatches = emptyList(); return }
        val c = o.optJSONObject("color") ?: run { nightSwatches = emptyList(); return }
        val list = ArrayList<Pair<String, Int>>()
        val it = c.keys()
        while (it.hasNext()) {
            val k = it.next()
            list.add(k to hex(c.optString(k), AppColors.c_000000))
        }
        nightSwatches = list
    }

    /** حزمة ثيم من ThemePacks: مفتاح → لون */
    fun applyPack(map: Map<String, Int>) {
        for ((k, v) in map) {
            when (k) {
                "primary" -> primary = v
                "primaryDark" -> primaryDark = v
                "primarySoft" -> primarySoft = v
                "accent" -> accent = v
                "accentSoft" -> accentSoft = v
                "onPrimary" -> onPrimary = v
                "onAccent" -> onAccent = v
                "background" -> bg = v
                "surface" -> surface = v
                "text" -> ink = v
                "textMuted" -> muted = v
                "success" -> success = v
                "warning" -> warning = v
                "error" -> error = v
            }
        }
    }

    fun clearPack() { /* القيم الافتراضية من الملف تُعاد عبر load() */ }
}

/** سلّم الخطوط والشبكة — أسماء قصيرة تُستخدم في الشاشات */
object Ty {
    const val display = 34f
    const val h1 = 22f
    const val h2 = 18f
    const val body = 15f
    const val caption = 12.5f
    const val micro = 11f
}

object Sp {
    const val x1 = 4
    const val x2 = 8
    const val x3 = 12
    const val x4 = 16
    const val x5 = 20
    const val x6 = 24
    const val x8 = 32
}

object Radius {
    const val card = 18
    const val big = 22
    const val hero = 26
    const val chip = 20
}
