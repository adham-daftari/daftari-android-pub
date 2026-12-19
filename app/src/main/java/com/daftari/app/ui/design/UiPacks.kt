package com.daftari.app.ui.design

import android.content.Context
import com.daftari.app.CrashGuard

/**
 * حزم الواجهة (قسم «الشكل الجديد» في v8، ثم «نور» في v12، ثم «ضياء» في v14).
 *
 * القاعدة اللي بيمشي عليها التطبيق: الحزمة لا تمسّ البيانات ولا جدولة الأذان،
 * وترجع تلقائيًا للحزمة السابقة لو فشلت في الإقلاع، والحزمة اللي لسه ما اتبنتش
 * ما بيظهرلهاش زر تفعيل — بنقول حالتها بصراحة بدل ما ندّي زر بلا أثر.
 */
object UiPacks {

    const val PREF = "ui_pack"
    const val CURRENT = "v8"

    /** available = مبنية وشغالة، building = تحت الإنشاء، planned = مخططة. */
    data class PackInfo(val id: String, val name: String, val status: String, val note: String)

    val ALL: List<PackInfo> = listOf(
        PackInfo(
            "v8", "الأساسية",
            "available",
            "شبكة الأبواب في الرئيسية، وبوابة «الإعدادات» في آخرها، و12 ثيمًا ووضع ليلي. هي الحزمة التي يعمل بها التطبيق حاليًا."
        ),
        PackInfo(
            "nour", "نور",
            "planned",
            ""
        ),
        PackInfo(
            "diya", "ضياء",
            "planned",
            ""
        )
    )

    fun info(id: String): PackInfo? = ALL.firstOrNull { it.id == id }

    /** الحزمة المحفوظة، أو الحالية لو القيمة مش معروفة أو الحزمة مش متاحة. */
    fun current(ctx: Context): String {
        val saved = try {
            ctx.getSharedPreferences("daftari", Context.MODE_PRIVATE).getString(PREF, CURRENT)
        } catch (e: Throwable) { CrashGuard.log(e); CURRENT }
        return if (saved != null && info(saved)?.status == "available") saved else CURRENT
    }

    /** يفعّل حزمة. يرفض أي حزمة مش متاحة أو غير معروفة. */
    fun set(ctx: Context, id: String): Boolean {
        if (info(id)?.status != "available") return false
        return try {
            ctx.getSharedPreferences("daftari", Context.MODE_PRIVATE).edit().putString(PREF, id).commit()
        } catch (e: Throwable) { CrashGuard.log(e); false }
    }

    /**
     * هل لازم تظهر جولة «ما الجديد» بعد تبديل الحزمة؟
     * القرار بحت (مفيش أندرويد) عشان يتختبر: تبديل حصل **و** الجولة ما اتشافتش قبل كده.
     * بعد ما المستخدم يشوفها مرة، [ThemeStore.tourSeen] بيتقفل، فمش هتظهر تاني.
     */
    fun tourDueAfterSwitch(switched: Boolean, tourSeen: Boolean): Boolean = switched && !tourSeen

    /** الرجوع للحزمة الآمنة. يُستدعى من حارس الإقلاع عند أي فشل. */
    fun fallback(ctx: Context): String {
        try {
            ctx.getSharedPreferences("daftari", Context.MODE_PRIVATE).edit().putString(PREF, CURRENT).commit()
        } catch (e: Throwable) { CrashGuard.log(e) }
        return CURRENT
    }

    /** نص الحالة كما يُعرض للمستخدم. */
    fun statusAr(status: String): String = when (status) {
        "available" -> "متاحة"
        "building" -> "تحت الإنشاء"
        else -> "مخططة"
    }
}
