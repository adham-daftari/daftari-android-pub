package com.daftari.app.build.sys

import android.content.Context
import android.graphics.Typeface

/**
 * عائلة الخط المختارة في SYS-24، بتتقرا مرة واحدة وبتتخزّن.
 *
 * `B4.text` بينادي هنا لكل نص في التطبيق، فمفيش قراءة تفضيلات مع كل `TextView`:
 * القيمة متخزّنة، و`Sys24` بينادي [invalidate] لما المستخدم يغيّرها.
 */
object SysAFont {
    @Volatile private var cachedKey: String? = null
    private val faces = HashMap<String, Typeface>()

    fun key(c: Context): String {
        val k = cachedKey
        if (k != null) return k
        val v = SA.s(c, "s24_font", "cairo")
        cachedKey = v
        return v
    }

    fun invalidate() { cachedKey = null }

    fun typeface(c: Context, bold: Boolean): Typeface {
        val k = key(c) + if (bold) "#b" else "#n"
        faces[k]?.let { return it }
        val id = when {
            k.startsWith("amiri") && bold -> com.daftari.app.R.font.amiri_bold
            k.startsWith("amiri") -> com.daftari.app.R.font.amiri
            k.startsWith("hafs") -> com.daftari.app.R.font.kfgqpc_hafs
            k.startsWith("meem") -> com.daftari.app.R.font.daftari_meem
            k.startsWith("cairo_bold") -> com.daftari.app.R.font.cairo_bold
            bold -> com.daftari.app.R.font.cairo_bold
            else -> com.daftari.app.R.font.cairo
        }
        val tf = try {
            c.resources.getFont(id)
        } catch (e: Throwable) {
            Typeface.create(if (bold) "sans-serif-medium" else "sans-serif", Typeface.NORMAL)
        }
        faces[k] = tf
        return tf
    }
}
