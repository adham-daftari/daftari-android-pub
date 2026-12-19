package com.daftari.app.ui.misc

import android.app.AlertDialog
import android.content.Context

/**
 * إقرار الاستيراد (ITM-0956): قبل ما المستخدم يضيف ملفًا/حزمة محتوى، بيقرّ مرة واحدة
 * إن الملف للاستعمال الشخصي وإن التطبيق ما بيرفعش ملفاته ولا بيبعتها، وإن مسؤولية
 * المحتوى المضاف عليه.
 *
 * الإقرار بيتسجّل مرة واحدة لكل جهاز، وبعدها الاستيراد بيمشي على طول — مش حوار كل مرة.
 */
object AdminConsent {

    private const val PREFS = "daftari"
    private const val KEY = "admin_import_consent_v1"

    const val TITLE = "قبل الإضافة"

    /** نص الإقرار: وقائع عن التطبيق، بلا وعد ديني ولا حكم. */
    const val TEXT =
        "الملف اللي هتضيفه للاستعمال الشخصي على جهازك.\n\n" +
        "التطبيق ما بيرفعش ملفاتك ولا بيبعتها لأي جهة، ومفيش خادم بيستقبلها.\n\n" +
        "المسؤولية عن المحتوى اللي بتضيفه عليك: لو فيه نص شرعي، راجع مصدره قبل ما تعتمده."

    fun granted(ctx: Context): Boolean =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY, false)

    fun grant(ctx: Context) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, true).apply()
    }

    /** تنفيذ الإقرار: يسجّله ويكمّل — ده اللي زرار «أقرّ وأكمل» بيندبه. */
    fun accept(ctx: Context, onAccept: () -> Unit) {
        grant(ctx)
        onAccept()
    }

    /** يعرض الإقرار لو لسه ما اتقالش، وينفّذ [onAccept] بعد الموافقة. */
    fun ask(ctx: Context, onAccept: () -> Unit) {
        if (granted(ctx)) { onAccept(); return }
        AlertDialog.Builder(ctx)
            .setTitle(TITLE)
            .setMessage(TEXT)
            .setPositiveButton("أقرّ وأكمل") { _, _ -> accept(ctx, onAccept) }
            .setNegativeButton("إلغاء", null)
            .show()
    }
}
