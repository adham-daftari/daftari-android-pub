package com.daftari.app.ui.design

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Resources
import android.graphics.drawable.GradientDrawable
import android.widget.TextView
import java.lang.ref.WeakReference
import java.util.WeakHashMap

/** Opt-in colors for individual audited call sites. Existing theme packs and default components are unchanged. */
internal object ScopedPalette {
    const val NAVY = 0xFF0A1224.toInt()
    const val CREAM = 0xFFF8F1E0.toInt()
    const val GOLD = AppColors.c_c9a227
    const val EMERALD = AppColors.c_0f3d2e
    /** ٢٣ ديسمبر ٢٠٢٦ — دور الإبراز (مكان #24446E القديم). */
    const val ACCENT = 0xFF14533E.toInt()

    private val b4Roles = mapOf(
        "c_0b1b3a" to NAVY, "c_fbf6e9" to CREAM, "c_24446e" to ACCENT,
        "c_10253f" to NAVY, "c_6b7280" to EMERALD, "c_e8e1d4" to GOLD,
        "c_f2ede3" to CREAM, "c_2e7d4f" to EMERALD,
        // ٢٥ ديسمبر ٢٠٢٦ — `c_9b2c2c` كان متحوّل لـNAVY. ده دور **الخطأ**
        // (`semantic/error` في التصميم)، وتحويله لكحلي بيخلّي رسالة الخطأ
        // تترسم بلون الخلفية. اتشال من الخريطة عشان يفضل أحمر.

        "c_9fcbe4" to CREAM, "c_c9a227" to GOLD
    )

    /** Pass only to B4 drawing helpers; the actual Fragment context and action callbacks are unchanged. */
    fun b4(context: Context): Context = synchronized(b4Contexts) {
        val config = context.resources.configuration
        b4Contexts[context]?.get()?.takeIf { it.configuration == config }
            ?: B4Context(context).also { b4Contexts[context] = WeakReference(it) }
    }

    private val b4Contexts = WeakHashMap<Context, WeakReference<B4Context>>()
    private class B4Context(context: Context) : ContextWrapper(context) {
        private val base = context.resources
        val configuration = android.content.res.Configuration(base.configuration)
        private val paletteResources by lazy { PackResources(base.assets, base.displayMetrics, configuration, b4Roles) }
        override fun getResources(): Resources = paletteResources
    }

    /** Two dark identity shades retain phase variation with readable cream text. */
    fun sky(phase: String): IntArray = when (phase) {
        "dawn", "morning", "noon" -> intArrayOf(EMERALD, EMERALD)
        else -> intArrayOf(NAVY, NAVY)
    }

    fun creamCard(card: android.widget.LinearLayout): android.widget.LinearLayout = card.apply {
        (background?.mutate() as? GradientDrawable)?.apply {
            setColor(CREAM)
            setStroke((resources.displayMetrics.density + 0.5f).toInt(), GOLD)
        }
    }

    fun creamText(text: TextView, secondary: Boolean = false): TextView = text.apply {
        setTextColor(if (secondary) EMERALD else NAVY)
    }

    /** Shared geometry stays intact; callers opt in for saved-item actions only. */
    fun savedAction(button: TextView): TextView = button.apply {
        setTextColor(context.getColor(com.daftari.app.R.color.scoped_ink_on_surface))
        (background as? GradientDrawable)?.setStroke((2f * resources.displayMetrics.density + 0.5f).toInt(), GOLD)
    }

    /** Reuses Ui.button's sizing, shape, accessibility and click handler. */
    fun uiButton(context: Context, text: String, action: () -> Unit): TextView =
        Ui.button(context, text, action).apply {
            setTextColor(CREAM)
            (background as? GradientDrawable)?.apply {
                colors = intArrayOf(NAVY, NAVY, NAVY)
                setStroke((resources.displayMetrics.density + 0.5f).toInt(), GOLD)
            }
        }
}
