package com.daftari.app.tools

import com.daftari.app.ui.design.AppColors
import com.daftari.app.R
import android.content.Context
import android.widget.LinearLayout
import android.widget.TextView
import com.daftari.app.CrashGuard
import com.daftari.app.ui.design.MoslayUi
import com.daftari.app.ui.design.Ui
import org.json.JSONObject

/**
 * محتوى «أنا مسلم» اللي اتفك من نسخة المستخدم (11 ديسمبر 2026) — تحت «المزيد» ← «أدواتي».
 * النصوص منسوخة حرفيًا من ملفات التطبيق بعد تنظيف أشكال العرض العربية (NFKC) وبس:
 * مفيش تأليف، ولا إسناد مضاف، ولا حكم شرعي من عندنا. المصدر مكتوب في assets/anaslim/sources.json.
 */
/**
 * **مقفولة.** كانت بتعرض حزمة «أنا مسلم» المؤرشفة، والحزمة دي مصنَّفة DENY / BLOCKED في
 * `tools/release-assets-allowlist.txt` (استخدام شخصي بلا ترخيص، وبديلها المرخَّص موجود).
 *
 * قرار صاحب المشروع ٢٠٢٦-١٢-١٢ ٢٣:٣٣: «التطبيق بيعرض للمستخدم محتوى إنت نفسك صنّفته ممنوع»
 * → الصفوف الأربعة اتشالت من `Screens3.kt`، والشاشة بقت مقفولة وما بتقراش أي أصل.
 *
 * الأصول نفسها **ما اتشالش من الريبو** (زي ما اتفقنا)، بس مش موصولة ومش مشحونة:
 * ملاحظة ٢٠٢٦-١٢-١٣ ٠٢:٠٠: `assets/anaslim` **مستثنى من البناء** — محتوى طرف ثالث
 * منسوخ من تطبيق «أنا مسلم» بفك الحزمة، وملفه بيقول «للاستخدام الشخصي فقط»، والشاشة مش مستدعاة.
 * الملفات باقية في المستودع؛ التفعيل يحتاج حل المصدر أولًا. (التعليق القديم كان بيقول
 * إن الأرشيف فيه صفر مدخل، وده كان غلط — كان فيه ٦.)
 */
@Deprecated("حزمة «أنا مسلم» ممنوعة في الشحن — الشاشة مقفولة بقرار 2026-12-12 23:33")
class AnaslimScreen(private val mode: String) : ToolScreen() {
    override val screenTitle get() = "قسم غير متاح"

    override fun render(ctx: Context, col: LinearLayout) {
        col.addView(Ui.title(ctx, screenTitle))
        col.addView(Ui.body(ctx, "هذا القسم غير متاح في هذه النسخة.", 15f))
        col.addView(Ui.body(ctx, "استخدم «الدعاء والرقية» من قائمة الأدوات — نفس الغرض بنصوص مساراتها ومصادرها.", 13f))
    }
}
