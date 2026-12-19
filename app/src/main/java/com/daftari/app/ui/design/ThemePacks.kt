package com.daftari.app.ui.design

import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import android.util.DisplayMetrics
import android.content.res.Resources.Theme
import com.daftari.app.CrashGuard
import org.json.JSONObject

/** حزمة ألوان واحدة: اسم عربي وقيم فاتحة وليلية. الثيمات الاثنا عشر من v4 هنا كملف بيانات. */
data class Pack(val id: String, val name: String, val light: Map<String, Int>, val night: Map<String, Int>)

/** يقرأ ملف الثيمات من الأصول مرة واحدة. لو الملف غايب، نرجع لحزمة افتراضية ولا ننهار. */
object Packs {
    const val DEFAULT = "madina"
    private var loaded = false
    var themes: List<Pack> = emptyList(); private set
    /** متغيرات فوق الحزمة: contrast / colorblind / reading، لكل واحد وضع فاتح وليلي */
    var variants: Map<String, Map<String, Map<String, Int>>> = emptyMap(); private set

    private fun hex(s: String?): Int? = try {
        if (s.isNullOrEmpty()) null else android.graphics.Color.parseColor(s)
    } catch (e: Throwable) { null }

    private fun map(o: JSONObject?): Map<String, Int> {
        if (o == null) return emptyMap()
        val out = LinkedHashMap<String, Int>()
        val k = o.keys()
        while (k.hasNext()) {
            val key = k.next()
            hex(o.optString(key))?.let { out[key] = it }
        }
        return out
    }

    fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        try {
            val js = JSONObject(ctx.assets.open("themes/packs.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
            val arr = js.optJSONArray("themes") ?: return
            val list = ArrayList<Pack>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(Pack(o.getString("id"), o.getString("name"),
                    map(o.optJSONObject("light")), map(o.optJSONObject("night"))))
            }
            themes = list
            val v = LinkedHashMap<String, Map<String, Map<String, Int>>>()
            js.optJSONObject("variants")?.let { vo ->
                val keys = vo.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val o = vo.optJSONObject(k) ?: continue
                    v[k] = mapOf("light" to map(o.optJSONObject("light")), "night" to map(o.optJSONObject("night")))
                }
            }
            variants = v
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    fun byId(ctx: Context, id: String?): Pack {
        load(ctx)
        return themes.firstOrNull { it.id == id } ?: themes.firstOrNull()
            ?: Pack(DEFAULT, "أخضر المدينة", emptyMap(), emptyMap())
    }

    fun nameOf(ctx: Context, id: String?): String = byId(ctx, id).name

    /** ألوان الحزمة بعد دمج المتغيرات المختارة */
    fun colors(ctx: Context, id: String?, night: Boolean, highContrast: Boolean, colorblind: Boolean, reading: Boolean): Map<String, Int> {
        val p = byId(ctx, id)
        val out = LinkedHashMap<String, Int>()
        out.putAll(if (night) p.night else p.light)
        val mode = if (night) "night" else "light"
        if (reading) variants["reading"]?.get(mode)?.let { out.putAll(it) }
        if (colorblind) variants["colorblind"]?.get(mode)?.let { out.putAll(it) }
        if (highContrast) variants["contrast"]?.get(mode)?.let { out.putAll(it) }
        // أسماء ألوان التطبيق القديمة (R.color.*) تُترجم لحزم الثيم، فالشاشات القديمة تتبع الثيم كذلك
        val basePrimary = out["primary"]
        val baseAccent = out["accent"]
        val baseBg = out["bg"]
        val baseCard = out["card"]
        if (basePrimary != null) {
            out["navy"] = basePrimary
            out["heading"] = if (night) (baseAccent ?: basePrimary) else basePrimary
        }
        // لون التمييز يفضل لون التمييز في الحزمة. لو خلطناه بلون الهوية، كل السمات تبان زي بعض.
        baseAccent?.let { out["accent"] = it }
        out["primaryDark"]?.let { out["navy_dark"] = it }
        baseAccent?.let { out["gold"] = it }
        baseBg?.let { out["cream"] = it; out["paper"] = it }
        baseCard?.let { out["card2"] = it }
        out["onAccent"]?.let { out["on_gold"] = it }
        return out
    }
}

/** اختيارات الشكل: الثيم، الهيكل (الكثافة)، المتغيرات، علم الشكل الجديد، وجولة ما الجديد */
class ThemeStore(ctx: Context) {
    private val sp = ctx.getSharedPreferences("daftari_ui", Context.MODE_PRIVATE)

    var themeId: String
        get() = sp.getString("theme", Packs.DEFAULT) ?: Packs.DEFAULT
        set(v) = sp.edit().putString("theme", v).apply()

    /** 0 مريح، 1 متوازن، 2 مضغوط */
    var skin: Int
        get() = sp.getInt("skin", 1)
        set(v) = sp.edit().putInt("skin", v.coerceIn(0, 2)).apply()

    var highContrast: Boolean
        get() = sp.getBoolean("contrast", false)
        set(v) = sp.edit().putBoolean("contrast", v).apply()

    var colorblind: Boolean
        get() = sp.getBoolean("colorblind", false)
        set(v) = sp.edit().putBoolean("colorblind", v).apply()

    var reading: Boolean
        get() = sp.getBoolean("reading", false)
        set(v) = sp.edit().putBoolean("reading", v).apply()

    /** علم التفعيل: الشكل الجديد (v8) أو الشكل القديم. الافتراضي جديد. */
    var newShape: Boolean
        get() = sp.getBoolean("new_shape", true)
        set(v) = sp.edit().putBoolean("new_shape", v).apply()

    /** جولة «ما الجديد» ثلاث شاشات: تُعرض مرة واحدة بعد التحديث */
    var tourSeen: Boolean
        get() = sp.getBoolean("tour_v8", false)
        set(v) = sp.edit().putBoolean("tour_v8", v).apply()

    fun densityFactor(): Float = when (skin) { 0 -> 1.06f; 2 -> 0.92f; else -> 1f }

    /** هل فيه تخصيص يستدعي حقن الألوان في الموارد؟ */
    fun customized(ctx: Context): Boolean {
        Packs.load(ctx)
        return themeId != Packs.DEFAULT || highContrast || colorblind || reading || skin != 1
    }
}

/**
 * موارد بألوان الحزمة: نبدّل قيم R.color.* وقت التشغيل، فكل الشاشات القديمة تتبع الثيم
 * بدون إعادة كتابتها. أي لون غير مذكور في الحزمة يرجع لقيمته الأصلية.
 */
class PackResources(a: AssetManager, m: DisplayMetrics, c: Configuration, private val map: Map<String, Int>) :
    Resources(a, m, c) {
    private fun over(id: Int): Int? {
        val n = try { getResourceEntryName(id) } catch (e: Throwable) { return null }
        return map[n]
    }
    @Suppress("DEPRECATION")
    override fun getColor(id: Int): Int = over(id) ?: super.getColor(id)
    override fun getColor(id: Int, theme: Theme?): Int = over(id) ?: super.getColor(id, theme)
}

/** يلفّ الـ Context حتى تسري الحزمة على كل الشاشات، ويضبط كثافة الهيكل */
object Themer {
    fun wrap(base: Context): Context {
        try {
            val st = ThemeStore(base)
            val night = (base.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            val map = Packs.colors(base, st.themeId, night, st.highContrast, st.colorblind, st.reading)
            val f = st.densityFactor()
            if (map.isEmpty() && f == 1f) {
                // فشل تحميل الحزمة ما يعديش بصمت: بيتسجل، والشاشات تفضل على الألوان الافتراضية
                CrashGuard.log(IllegalStateException("theme pack empty: id=" + st.themeId))
                return base
            }
            val metrics = DisplayMetrics().also { it.setTo(base.resources.displayMetrics) }
            metrics.density *= f
            metrics.scaledDensity *= f
            val cfg = Configuration(base.resources.configuration)
            cfg.densityDpi = (cfg.densityDpi * f).toInt()
            val res = PackResources(base.assets, metrics, cfg, map)
            // نفرض الكثافة بعد البناء: بعض الإصدارات تعيد حسابها من الإعدادات
            try {
                res.displayMetrics.density = base.resources.displayMetrics.density * f
                res.displayMetrics.scaledDensity = base.resources.displayMetrics.scaledDensity * f
                res.displayMetrics.densityDpi = (base.resources.displayMetrics.densityDpi * f).toInt()
            } catch (e: Throwable) { CrashGuard.log(e) }
            return object : ContextWrapper(base) { override fun getResources(): Resources = res }
        } catch (e: Throwable) { CrashGuard.log(e); return base }
    }

    /** يطابق رموز v8 (Tokens) مع الحزمة، فشاشات الأبواب والمعرض تتبع الثيم كذلك */
    fun applyTokens(ctx: Context) {
        try {
            Tokens.load(ctx)
            val st = ThemeStore(ctx)
            val night = (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            val map = Packs.colors(ctx, st.themeId, night, st.highContrast, st.colorblind, st.reading)
            if (map.isEmpty()) Tokens.clearPack() else Tokens.applyPack(map)
        } catch (e: Throwable) { CrashGuard.log(e) }
    }
}
