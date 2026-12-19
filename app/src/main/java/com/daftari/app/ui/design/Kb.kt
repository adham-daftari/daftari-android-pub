package com.daftari.app.ui.design

import android.content.Context
import android.view.View
import android.view.inputmethod.InputMethodManager

/**
 * إخفاء الكيبورد بعد ما نتيجة البحث تتحط على الشاشة.
 *
 * الشاشات اللي بتدوّر لحظيًا (TextWatcher) ما تقفلش الكيبورد وهي بتكتب — ده هيدايق
 * أكتر من العيب نفسه. فالإخفاء بيتنادى من مكانين بس: لما المستخدم يدوس مفتاح
 * البحث في الكيبورد، أو لما يختار نتيجة بتفتح شاشة تانية.
 */
object Kb {
    fun hide(v: View?) {
        val view = v ?: return
        try {
            val imm = view.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.hideSoftInputFromWindow(view.windowToken, 0)
            view.clearFocus()
        } catch (e: Throwable) {
            com.daftari.app.CrashGuard.log(e)
        }
    }
}
