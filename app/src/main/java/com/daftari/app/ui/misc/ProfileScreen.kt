package com.daftari.app.ui.misc

import android.content.Context
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import com.daftari.app.CrashGuard
import com.daftari.app.MainActivity
import com.daftari.app.data.Prefs
import com.daftari.app.prayer.LocationScreen
import com.daftari.app.prayer.PrayerFragment
import com.daftari.app.tools.T
import com.daftari.app.tools.ToolScreen
import com.daftari.app.ui.design.Sys
import androidx.fragment.app.Fragment

/**
 * الملف الشخصي: الاسم، الزخرفة الرمزية، المدينة، وتفضيلات الصلاة.
 *
 * كل عنصر هنا له أثر حقيقي، ومفيش تحكم شكلي بلا وظيفة:
 * الاسم بيظهر في ترحيب الرئيسية · الزخرفة بتتخزن وبتتعرض هنا · المدينة وتفضيلات
 * الصلاة بيفتحوا الشاشات اللي بتغيّر المواقيت فعلًا · واللغة والحساب بيتعرضوا كحالة
 * صادقة (التطبيق عربي فقط، ومفيش حساب ولا تسجيل دخول).
 *
 * البند: PROFILE في `docs/item-screen-map.csv`.
 */
class ProfileScreen : ToolScreen() {
    override val screenTitle = "الملف الشخصي"

    private val ornaments = arrayOf("هلال", "نجمة", "محراب", "زخرفة")

    override fun render(ctx: Context, col: LinearLayout) {
        val p = Prefs(ctx)
        col.removeAllViews()
        Sys.paintScreen(col)
        (col.parent as? android.view.View)?.let { Sys.paintScreen(it) }
        col.setPadding(Sys.dp(ctx, 15), Sys.dp(ctx, 6), Sys.dp(ctx, 15), Sys.dp(ctx, 20))

        col.addView(Sys.header(ctx, "الملف الشخصي", "اسمك ومدينتك — كلها على جهازك"))

        // ١) الاسم
        col.addView(Sys.section(ctx, "الاسم"))
        val nameCard = Sys.card(ctx)
        val et = EditText(ctx).apply {
            setText(p.userName)
            hint = "اكتب اسمك (اختياري)"
            inputType = InputType.TYPE_CLASS_TEXT
            textSize = 16f
            setSingleLine(true)
            setTextColor(Sys.INK)
            setHintTextColor(Sys.INK2)
            setPadding(Sys.dp(ctx, 10), Sys.dp(ctx, 8), Sys.dp(ctx, 10), Sys.dp(ctx, 8))
        }
        nameCard.addView(et)
        nameCard.addView(Sys.hairline(ctx, 0x1F1B2436))
        nameCard.addView(Sys.creamRow(ctx, null, "احفظ الاسم", "بيظهر في الترحيب على الرئيسية", trailing = "✓") {
            p.userName = et.text?.toString()?.trim() ?: ""
            T.toast(ctx, if (p.userName.isBlank()) "اتشال الاسم" else "اتحفظ: " + p.userName)
            render(ctx, col)
        })
        col.addView(nameCard)

        // ٢) الزخرفة الرمزية — زخرفة بلا صور
        col.addView(Sys.section(ctx, "الصورة الرمزية"))
        val rows = ArrayList<android.view.View>(ornaments.size)
        for (o in ornaments) {
            rows.add(Sys.creamRow(ctx, null, o, "زخرفة بلا صور", trailing = if (p.avatarStyle == o) "✓" else "‹") {
                p.avatarStyle = o
                render(ctx, col)
            })
        }
        col.addView(Sys.cardOfRows(ctx, rows))

        // ٣) المدينة والمواقيت — بيفتحوا الشاشات اللي بتغيّر الحساب فعلًا
        col.addView(Sys.section(ctx, "المدينة والمواقيت"))
        val loc = Sys.card(ctx)
        loc.addView(Sys.creamRow(
            ctx, null, "مدينتي",
            p.cityName + if (p.locationSet) "" else " (افتراضي)",
            trailing = "‹"
        ) { go(LocationScreen()) })
        loc.addView(Sys.hairline(ctx, 0x1F1B2436))
        loc.addView(Sys.creamRow(ctx, null, "تفضيلات الصلاة والمواقيت", "طريقة الحساب، الأذان، الإقامة", trailing = "‹") {
            go(PrayerFragment())
        })
        col.addView(loc)

        // ٤) حالة — بلا تحكم كدّاب
        col.addView(Sys.sectionMuted(ctx, "حالة"))
        val st = Sys.card(ctx)
        st.addView(Sys.creamRow(ctx, null, "اللغة", "العربية — التطبيق عربي فقط", trailing = null, onClick = null))
        st.addView(Sys.hairline(ctx, 0x1F1B2436))
        st.addView(Sys.creamRow(ctx, null, "الحساب", "مفيش حساب ولا تسجيل دخول — بياناتك على جهازك", trailing = null, onClick = null))
        col.addView(st)
    }

    private fun go(f: Fragment) {
        try { (activity as? MainActivity)?.openUnit(f) } catch (e: Throwable) { CrashGuard.log(e) }
    }
}
