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

    // ── الأربعة: مصدر اللوحة الوحيد ──────────────────────────────────────────
    // كحلي · كريمي · ذهبي · زمردي — قرار صاحب التطبيق ١٧ ديسمبر ٢٠٢٦
    // (todo-01MA2KK5HBV5VPVQ2MWHMJD326). مكتوبين هنا مرة واحدة وبس.
    //
    // ٢٢ ديسمبر ٢٠٢٦ — قبل كده كانت القيم دي من AppColors: primary #12402F · ink #2A251F
    // (بني) · surface #FFFFFF · greys تسع درجات بنّية. و`assets/design/tokens.json`
    // **مش موجود**، يعني `load()` بترجع فورًا والقيم دي هي اللي بترسم فعلًا — مش احتياطي.
    val NAVY = 0xFF0A1224.toInt()
    // ٢٣ ديسمبر ٢٠٢٦ — **`CREAM` كان `#FAF7F1`، واللوحة المعتمدة `#F8F1E0`** (`design_tokens.xml`
    // و`DesignTokens.CREAM`). أربع ملفات كانت بتعرّف نفس الأربعة، واحد بقيمة مختلفة — فشاشتين
    // جنب بعض بيقروا "نفس اللون" ويطلعوا لونين. القيمة بقت من اللوحة، والحارس
    // `tools/verify/check_tokens.py` بيفشل أي انحراف بين الملفات.
    val CREAM = 0xFFF8F1E0.toInt()
    val GOLD = 0xFFC9A227.toInt()
    val EMERALD = 0xFF0F3D2E.toInt()

    /**
     * الخطوة الوحيدة المسموح بيها لتوليد لون جديد: نقطة على الخط بين لونين من الأربعة.
     * قرار ٢٢ ديسمبر ٢٠٢٦: الأربعة ألوان هوية، والدرجات (باهت · حدود · ظل · خطأ) مشتقة
     * منهم بخطوات مسجّلة — مش ألوان جديدة. حارس `verifyPalette` بيفشل أي لون مكتوب
     * بالإيد برّتهم، وبيقبل أي لون واقع على خط بين اتنين منهم (سماحية ٦).
     */
    fun step(from: Int, to: Int, t: Float): Int {
        val k = t.coerceIn(0f, 1f)
        fun ch(sh: Int): Int {
            val a = (from shr sh) and 0xFF
            val b = (to shr sh) and 0xFF
            return (a + (b - a) * k).toInt().coerceIn(0, 255)
        }
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    var primary = EMERALD; private set
    var primaryDark = step(EMERALD, NAVY, 0.35f); private set
    var primarySoft = step(EMERALD, CREAM, 0.22f); private set
    var accent = GOLD; private set
    var accentSoft = step(GOLD, CREAM, 0.45f); private set
    var onPrimary = CREAM; private set
    var onAccent = NAVY; private set
    var success = EMERALD; private set
    // تحذير وخطأ: درجتان من الذهبي ناحية الكحلي — أغمق من الإبراز، فالإشارة باقية
    // من غير لون خامس. (قرار ٢٢ ديسمبر ٢٠٢٦: مفيش أحمر برّة الأربعة.)
    var warning = step(GOLD, NAVY, 0.28f); private set
    var error = step(GOLD, NAVY, 0.62f); private set

    /** تدرّج الرمادي: 0 كريمي … 8 كحلي — خطوات على الخط بينهم، مش ألوان جديدة. */
    var greys = IntArray(9) { step(CREAM, NAVY, it / 8f) }; private set

    var bg = CREAM; private set
    var surface = CREAM; private set
    var ink = NAVY; private set
    // ٠٫٤٢ = ٤٫٦:١ على الكريمي — أعلى درجة باهتة لسه مقروءة كنص ثانوي.
    var muted = step(NAVY, CREAM, 0.42f); private set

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
