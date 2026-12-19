package com.daftari.app.blk2.pray

import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind
import com.daftari.app.data.Prefs
import com.daftari.app.prayer.PrayerEngine

/**
 * PRAY-03 — الملف الشخصي: الاسم والصورة الرمزية واللغة والدولة وتفضيلات الصلاة والعرض.
 *
 * كل اللي بيتحفظ هنا بيتكتب في مخزن خاص بالوحدة (`PStore`) بمفاتيح `blk2p_`.
 * الصورة الرمزية حروف مش صورة كائن حي — التزامًا بقاعدة المحتوى في المشروع.
 */
class P03Profile : Fragment() {

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = PStore(ctx)
        val prefs = Prefs(ctx)
        val sc = B2.screen(ctx, "الملف الشخصي", "بياناتك وتفضيلاتك")
        val col = sc.col

        val hero = B2.card(ctx, 12, 14, 14)
        val initials = B2.t(ctx, initialsOf(store.s("name", "")), 24f, B2.TITLE, bold = true, center = true).apply {
            background = B2.round(ctx, B2.NAVY, 33, 1, B2.GOLD)
            layoutParams = LinearLayout.LayoutParams(B2.dp(ctx, 66), B2.dp(ctx, 66))
        }
        hero.addView(LinearLayout(ctx).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            addView(initials)
        })
        val nameView = B2.t(ctx, store.s("name", "").ifBlank { "مفيش اسم مسجّل" }, 15f, B2.INK, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
        }
        hero.addView(nameView)
        hero.addView(B2.t(ctx, "الاسم والصورة الرمزية بيتبعتوا مع نسختك الاحتياطية بس، ومش بيروحوا لأي سيرفر.", 10f, B2.MUTED, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 4)
            }
        })
        col.addView(hero)

        col.addView(B2.section(ctx, "البيانات"))
        col.addView(input(ctx, "الاسم", store.s("name", ""), InputType.TYPE_CLASS_TEXT) { v ->
            store.set("name", v.trim())
            nameView.text = v.trim().ifBlank { "مفيش اسم مسجّل" }
            initials.text = initialsOf(v)
        })
        // حقل «الدولة» اتشال: `store.s("country", "")` مفيش قارئ ليه في التطبيق كله.
        // المستخدم بيكتب بلده ومفيش حاجة بتقراها — وعد فاضي.
        // زر تبديل اللغة اتشال: المفتاح `lang` مكانش بيقراه أي مكان، والتطبيق عربي بالكامل.
        // بدل ما يفضل زرار بيكدب، السطر بيقول الحقيقة — والتبديل يرجع لما تبقى فيه نسخة إنجليزية كاملة.
        col.addView(B2.row(ctx, GlyphKind.GLOBE, "اللغة", value = "العربية"))

        col.addView(B2.section(ctx, "تفضيلات الصلاة"))
        col.addView(B2.row(ctx, GlyphKind.MOON, "طريقة الحساب", value = PrayerEngine.methodLabel(prefs.method)))
        col.addView(B2.row(ctx, GlyphKind.BOOK, "المذهب في العصر", value = PrayerEngine.madhhabLabel(prefs.madhhab)))
        col.addView(B2.row(ctx, GlyphKind.PIN, "المدينة", value = prefs.cityName.ifBlank { "—" }))
        col.addView(B2.row(ctx, GlyphKind.TARGET, "أرقام عربية", toggle = prefs.arabicDigits,
            onClick = { prefs.arabicDigits = !prefs.arabicDigits }))

        col.addView(B2.section(ctx, "العرض"))
        col.addView(B2.row(ctx, GlyphKind.PALETTE, "الوضع الليلي", value = if (com.daftari.app.U.isDarkNow(ctx)) "مفعّل" else "مقفول"))
        col.addView(B2.row(ctx, GlyphKind.FONT, "حجم الخط", value = com.daftari.app.U.digits(prefs.readerSize.toInt().toString())))
        col.addView(B2.note(ctx, "طريقة الحساب والمذهب والمدينة بتتقرا من إعدادات التطبيق نفسها — تعديلها من هناك."))
        col.addView(B2.note(ctx, "التطبيق عربي بالكامل دلوقتي؛ مفيش تبديل لغة لحد ما تبقى فيه نسخة كاملة من النصوص."))
        return sc.root
    }

    private fun initialsOf(name: String): String {
        val parts = name.trim().split(" ").filter { it.isNotBlank() }
        return when {
            parts.isEmpty() -> "؟"
            parts.size == 1 -> parts[0].take(1)
            else -> parts[0].take(1) + parts[1].take(1)
        }
    }


    /** حقل إدخال بشكل صف الكارت: عنوان على اليمين وقيمة قابلة للتعديل. */
    private fun input(ctx: android.content.Context, label: String, value: String, type: Int, onChange: (String) -> Unit): View {
        val line = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = B2.round(ctx, B2.CARD, 11, 1, B2.CARD_EDGE)
            setPadding(B2.dp(ctx, 10), B2.dp(ctx, 8), B2.dp(ctx, 10), B2.dp(ctx, 8))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 4)
            }
        }
        val field = EditText(ctx).apply {
            setText(value)
            inputType = type
            textSize = 13f
            setTextColor(B2.INK)
            background = null
            gravity = Gravity.END
            hint = "—"
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            addTextChangedListener(object : android.text.TextWatcher {
                override fun afterTextChanged(s: android.text.Editable?) { onChange(s?.toString() ?: "") }
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            })
        }
        line.addView(field)
        line.addView(B2.t(ctx, label, 13f, B2.INK, bold = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginStart = B2.dp(ctx, 10)
            }
        })
        return line
    }
}
