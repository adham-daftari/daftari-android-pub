package com.daftari.app.library

import android.content.Context

/**
 * وصلة [PackUpdate] بتخزين حزم الواجهة (`SharedPreferences` باسم `daftari`، مفتاح `ui_pack`)
 * — نفس المكان اللي `UiPacks.current/set` بيستخدموه، فالوعد اللي في شاشة الحزم بيبقى صحيح.
 *
 * [known] بيتحقق إن الحزمة معروفة ومتاحة قبل أي كتابة (بيتمرّر من الشاشة عشان ما نكررش
 * قايمة الحزم هنا).
 */
class PrefsPackIo(
    private val ctx: Context,
    private val known: (String) -> Boolean
) : PackUpdate.Io {

    private fun prefs() = ctx.getSharedPreferences("daftari", Context.MODE_PRIVATE)

    override fun current(): String? = try { prefs().getString("ui_pack", "v8") } catch (e: Throwable) { null }

    override fun verify(id: String): String? =
        if (!known(id)) "الحزمة «$id» مش معروفة أو مش متاحة" else null

    override fun write(id: String) {
        if (!prefs().edit().putString("ui_pack", id).commit())
            throw IllegalStateException("الكتابة على التخزين رجعت فشل")
    }

    override fun restore(id: String?) {
        prefs().edit().putString("ui_pack", id ?: "v8").commit()
    }
}
