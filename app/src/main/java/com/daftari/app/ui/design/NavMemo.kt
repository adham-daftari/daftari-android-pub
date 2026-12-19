package com.daftari.app.ui.design

import android.content.Context
import android.os.Bundle
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import org.json.JSONObject

/**
 * «يَرجعني لمكاني» (v8): نحفظ آخر شاشة (صنفها ووسائطها) في تفضيلات محلية.
 * لما التطبيق يرجع من الخلفية أو تُقتل عمليته، يفتح على نفس الشاشة بدل الرئيسية،
 * وScrollKeeper يرجّع نفس موضع التمرير جواها.
 */
object NavMemo {
    private const val PREFS = "daftari_nav"
    private const val KEY_CLASS = "last_class"
    private const val KEY_ARGS = "last_args"

    fun remember(ctx: Context, f: Fragment) {
        try {
            val args = f.arguments
            val o = JSONObject()
            args?.keySet()?.forEach { k ->
                when (val v = args.get(k)) {
                    is String -> o.put(k, v)
                    is Int -> o.put(k, v)
                    is Long -> o.put(k, v)
                    is Boolean -> o.put(k, v)
                    is Float -> o.put(k, v)
                    is Double -> o.put(k, v)
                    else -> Unit
                }
            }
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY_CLASS, f.javaClass.name)
                .putString(KEY_ARGS, o.toString())
                .apply()
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    fun forget(ctx: Context) {
        try { ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply() } catch (e: Throwable) { CrashGuard.log(e) }
    }

    /** يعيد بناء آخر شاشة، أو null لو غير ممكن (نرجع للرئيسية بأمان) */
    fun restore(ctx: Context): Fragment? {
        return try {
            val sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val name = sp.getString(KEY_CLASS, null) ?: return null
            // شاشات مرجعية/مؤقتة مش مكان مستخدم: الجولة، الرئيسية، معرض المكوّنات، وشاشة الأبواب.
            // استرجاعها كان بيحبس المستخدم بره الرئيسية بعد ما التطبيق يتقفل.
            if (name.contains("TourFragment") || name.contains("HomeFragment") ||
                name.contains("GalleryScreen") || name.contains("DoorsGridFragment")) return null
            val cls = Class.forName(name)
            val f = cls.getDeclaredConstructor().newInstance() as? Fragment ?: return null
            val raw = sp.getString(KEY_ARGS, "{}") ?: "{}"
            val o = JSONObject(raw)
            if (o.length() > 0) {
                val b = Bundle()
                o.keys().forEach { k ->
                    when (val v = o.get(k)) {
                        is String -> b.putString(k, v)
                        is Int -> b.putInt(k, v)
                        is Long -> b.putLong(k, v)
                        is Boolean -> b.putBoolean(k, v)
                        is Float -> b.putFloat(k, v)
                        is Double -> b.putDouble(k, v)
                        else -> Unit
                    }
                }
                f.arguments = b
            }
            f
        } catch (e: Throwable) { CrashGuard.log(e); null }
    }
}
