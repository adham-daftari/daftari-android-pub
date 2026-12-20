package com.daftari.app.ui.design

import android.app.AlertDialog
import android.content.Context
import com.daftari.app.R

/**
 * ٢٠٢٦/١٢/٢٠ — حوارات التطبيق بخلفية الورق، مش أبيض صافٍ.
 *
 * `com.daftari.app.ui.design.Dlg.build(ctx)` بيروح لثيم الأكتيفيتي، و`alertDialogTheme`
 * في `themes.xml` مش بيوصل له في كل الحالات — فكان بيطلع أبيض صافٍ (عيب بصري متكرر
 * في ٣٤ موضع). الباني هنا بيمرّر الثيم صريحًا، فالنتيجة واحدة في كل شاشة.
 */
object Dlg {
    fun build(ctx: Context): AlertDialog.Builder =
        AlertDialog.Builder(ctx, R.style.ThemeOverlay_Daftari_Dialog)
}
