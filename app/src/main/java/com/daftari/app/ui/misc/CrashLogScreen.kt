package com.daftari.app.ui.misc

import com.daftari.app.ui.design.ScopedPalette

import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.R
import com.daftari.app.ui.design.Depth

/**
 * سجل الأعطال: يعرض آخر ما سجّله CrashGuard محليًا (اسم الشاشة + الاستثناء كامل)
 * ويسمح بمشاركته كملف. الغرض إن أي رسالة «حصلت مشكلة في الشاشة» تتحول لسبب معروف
 * من غير ما نحتاج نوصّل جهاز.
 *
 * مفيش أي إرسال تلقائي: الملف بيفضل على الجهاز لحد ما المستخدم نفسه يشاركه.
 */
class CrashLogScreen : Fragment() {

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(ScopedPalette.CREAM)
            setPadding(dp(16), dp(12), dp(16), dp(24))
            // ضوء الصفحة والفينييت (١٨ ديسمبر ٢٠٢٦) — على الجذر، تحت كل العناصر.
            Depth.pageLight(this)
        }

        col.addView(TextView(ctx).apply {
            text = "سجل الأعطال"
            textSize = 22f
            gravity = Gravity.CENTER
            setTextColor(ScopedPalette.NAVY)
            setPadding(0, dp(4), 0, dp(6))
        })

        val text = CrashGuard.readLog()
        val body = TextView(ctx).apply {
            this.text = if (text.isBlank()) "لا أعطال مسجّلة." else text
            textSize = 11f
            setTextColor(ScopedPalette.NAVY)
            setTextIsSelectable(true)
            setPadding(0, dp(8), 0, dp(8))
        }
        col.addView(ScrollView(ctx).apply {
            addView(body)
            layoutParams = LinearLayout.LayoutParams(-1, 0, 1f)
        })

        col.addView(TextView(ctx).apply {
            this.text = if (text.isBlank()) "" else "هذا الملف على جهازك وحده. لا شيء يُرسل تلقائيًا."
            textSize = 11f
            setTextColor(ScopedPalette.EMERALD)
            setPadding(0, dp(4), 0, dp(8))
        })

        val share = TextView(ctx).apply {
            this.text = "مشاركة السجل"
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(ScopedPalette.CREAM)
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(ScopedPalette.NAVY)
                setStroke(dp(1), ScopedPalette.GOLD)
                cornerRadius = dp(14).toFloat()
            }
            setPadding(0, dp(12), 0, dp(12))
            isClickable = true
            setOnClickListener {
                try {
                    val f = CrashGuard.shareCopy(requireContext())
                    if (f == null) {
                        Toast.makeText(ctx, "لا سجل للمشاركة.", Toast.LENGTH_SHORT).show()
                    } else {
                        val uri = FileProvider.getUriForFile(requireContext(), requireContext().packageName + ".fileprovider", f)
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            putExtra(Intent.EXTRA_SUBJECT, "سجل أعطال دفتري")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        startActivity(Intent.createChooser(send, "مشاركة سجل الأعطال"))
                    }
                } catch (e: Throwable) {
                    CrashGuard.log(e)
                    Toast.makeText(ctx, "تعذّرت مشاركة السجل.", Toast.LENGTH_SHORT).show()
                }
            }
        }
        if (text.isNotBlank()) {
            // زر بعمق دوره: الحافة المضيئة من فوق والتدرّج الغامق تحته، بلونه هو (كحلي + حدّ ذهبي).
            Depth.raised(share, Depth.Role.ROW)
            col.addView(share)
        }

        return col
    }
}
