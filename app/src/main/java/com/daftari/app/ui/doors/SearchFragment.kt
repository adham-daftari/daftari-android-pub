package com.daftari.app.ui.doors

import com.daftari.app.ui.design.Kb
import com.daftari.app.ui.design.AppColors
import com.daftari.app.R
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.tools.T
import com.daftari.app.ui.design.Tokens
import com.daftari.app.ui.design.Ui

/**
 * البحث العام (v8): بحث واحد يوصل لأي شاشة أو وحدة بالاسم العربي،
 * ونتائجه مرتبطة بخريطة التموضع فتعرف الباب اللي فيه كل نتيجة.
 */
class SearchFragment : Fragment() {
    companion object {
        /** منطق البحث العام: يطابق الاسم العربي أو المعرّف، ويرتّب الأقصر أولًا */
        fun filter(items: List<Placement.Item>, q: String): List<Placement.Item> {
            val query = q.trim()
            if (query.length < 2) return emptyList()
            return items
                .filter { com.daftari.app.library.SearchText.matches(Routes.label(it.id), query) || it.id.contains(query, ignoreCase = true) }
                .sortedBy { Routes.label(it.id).length }
                .take(40)
        }
    }

    override fun onCreateView(inflater: android.view.LayoutInflater, container: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        Tokens.load(ctx)
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(Tokens.dp(ctx, 14), Tokens.dp(ctx, 16), Tokens.dp(ctx, 14), Tokens.dp(ctx, 24))
        }
        val sv = ScrollView(ctx).apply { isVerticalScrollBarEnabled = false; addView(col); setBackgroundColor(Tokens.greys[0]); isFillViewport = true }

        col.addView(TextView(ctx).apply {
            text = "البحث في كل شيء"; textSize = 20f; gravity = Gravity.CENTER; setTextColor(Tokens.primary)
            setPadding(0, 0, 0, Tokens.dp(ctx, 8))
            try { typeface = ctx.resources.getFont(com.daftari.app.R.font.amiri_bold) } catch (e: Throwable) {}
        })

        val input = EditText(ctx).apply {
            hint = "اكتب اسم شاشة أو أداة… مثال: القبلة، المواريث، الختمة"
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
            setOnEditorActionListener { v, _, _ -> Kb.hide(v); true }
            textSize = 15f; setSingleLine(true)
            setTextColor(Tokens.greys[8]); setHintTextColor(Tokens.greys[5])
            setPadding(Tokens.dp(ctx, 12), Tokens.dp(ctx, 10), Tokens.dp(ctx, 12), Tokens.dp(ctx, 10))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(AppColors.c_ffffff); cornerRadius = Tokens.dp(ctx, 14).toFloat(); setStroke(Tokens.dp(ctx, 1), Tokens.greys[3])
            }
        }
        col.addView(input)

        val results = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        col.addView(results)

        val doorLabel = Placement.doors(ctx).associate { it.id to it.label }
        val items = Placement.items(ctx)

        fun render(q: String) {
            results.removeAllViews()
            val query = q.trim()
            if (query.isEmpty()) {
                results.addView(Ui.muted(ctx, "اكتب حرفين على الأقل. البحث يشمل كل وحدات التطبيق المسجّلة في خريطة التموضع."))
                return
            }
            val hits = filter(items, query)
            if (hits.isEmpty()) {
                results.addView(Ui.muted(ctx, "لا نتيجة لـ«" + query + "». جرّب كلمة أقصر."))
                return
            }
            results.addView(Ui.muted(ctx, com.daftari.app.U.digits(hits.size.toString(), com.daftari.app.data.Prefs(ctx).arabicDigits) + " نتيجة"))
            hits.forEach { item ->
                val row = LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(Tokens.dp(ctx, 14), Tokens.dp(ctx, 12), Tokens.dp(ctx, 14), Tokens.dp(ctx, 12))
                    background = android.graphics.drawable.GradientDrawable().apply {
                        setColor(AppColors.c_ffffff); cornerRadius = Tokens.dp(ctx, 14).toFloat(); setStroke(Tokens.dp(ctx, 1), Tokens.greys[2])
                    }
                    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = Tokens.dp(ctx, 6) }
                    isClickable = true
                    setOnClickListener {
                        Kb.hide(input)
                        val f = Routes.open(item.id)
                        if (f == null) T.toast(ctx, "هذه الشاشة غير متاحة الآن") else try { T.push(this@SearchFragment, f) } catch (e: Throwable) { CrashGuard.log(e) }
                    }
                }
                row.addView(TextView(ctx).apply { text = Routes.label(item.id); textSize = 15f; setTextColor(Tokens.greys[8]) })
                row.addView(TextView(ctx).apply {
                    text = "باب " + (doorLabel[item.door] ?: item.door); textSize = 11f; setTextColor(Tokens.greys[6])
                })
                results.addView(row)
            }
        }

        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) { try { render(s?.toString() ?: "") } catch (e: Throwable) { CrashGuard.log(e) } }
        })
        render("")
        return sv
    }
}
