package com.daftari.app.library

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.R
import com.daftari.app.ui.design.Ui

/**
 * شاشة المسارات: الدعاء والرقية، النص من الحزمة كما هو، وتحته سطر مصدره،
 * وشارة الحكم على سطر الميتا. الضعيف بيبان «ضعيف» صريح — مش لون ولا رمز.
 *
 * النموذج: `Hakam(state, label, lines, ref)`؛ الأقوال باسم أصحابها زي ما في الحزمة.
 */
class PathsScreen : Fragment() {

    companion object {
        fun make(which: String = "doaa"): PathsScreen = PathsScreen().apply {
            arguments = Bundle().apply { putString("which", which) }
        }

        private fun dp(ctx: Context, v: Int) = (v * ctx.resources.displayMetrics.density).toInt()

        /**
         * كارت مدخل واحد — **نفس الدالة اللي الشاشة بتبني بيها واللي التست بيرندر بيها**،
         * عشان أي رندر إثبات يبقى للحاجة اللي المستخدم بيشوفها فعلًا (قرار ٢٠٢٦-١٢-١٣ ٠٠:٣٩).
         */
        fun cardFor(ctx: Context, e: PathEntry): View {
            val card = Ui.card(ctx)
            card.contentDescription = "المدخل " + AdhkarCounts.digits(e.id)
            card.addView(TextView(ctx).apply {
                text = e.text
                textSize = 17f
                try { typeface = ctx.resources.getFont(R.font.daftari_meem) } catch (x: Throwable) {}
                setLineSpacing(0f, 1.6f)
                gravity = Gravity.RIGHT
                setTextColor(ctx.resources.getColor(R.color.ink, null))
            })
            val meta = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(ctx, 8), 0, 0)
            }
            e.hakam?.let { h -> meta.addView(badge(ctx, h)) }
            meta.addView(TextView(ctx).apply {
                val cit = e.citation
                // `hadith_ref` سطر تحت سطر الإحالة، وبيظهر بس لما الحقل موجود وفيه رقم —
                // حتى لو المدخل مالوش إحالة منظّمة ورجعنا لـ`source`، المرجع ما يضيعش.
                // ٢٥ ديسمبر ٢٠٢٦ — `source` جاي من البيانات بأرقام عربية-هندية
                // («نص المصحف — سورة البقرة: ٢٠١»)، والحارس لقاه معروض زي ما هو.
                val head = if (cit != null && cit.usable) cit.collection + "\n" + cit.line() else com.daftari.app.U.latinDigits(e.source)
                text = head + (if (cit != null && cit.ref.isNotBlank()) "\n" + cit.ref else "")
                if (e.sourceUrl.isNotBlank()) {
                    isClickable = true
                    contentDescription = "مصدر المدخل " + AdhkarCounts.digits(e.id)
                    setOnClickListener { v ->
                        try {
                            v.context.startActivity(
                                android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(e.sourceUrl))
                                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        } catch (x: Throwable) { CrashGuard.log(x) }
                    }
                }
                textSize = 10f
                setLineSpacing(0f, 1.4f)
                gravity = Gravity.RIGHT
                setTextColor(ctx.resources.getColor(R.color.muted, null))
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(ctx, 8) }
            })
            card.addView(meta)
            e.hakam?.let { h ->
                if (h.why.isNotBlank()) card.addView(TextView(ctx).apply {
                    text = h.why
                    textSize = 11f
                    gravity = Gravity.RIGHT
                    setTextColor(ctx.resources.getColor(R.color.ink, null))
                    setPadding(0, dp(ctx, 6), 0, 0)
                })
                if (h.lines.isNotEmpty()) card.addView(TextView(ctx).apply {
                    // المرجع اللي كان في قوس آخر النص (`ref`) كان بيتحلّل وبيضيع — نص بيضيع مش تصميم.
                    text = h.lines.joinToString(" · ") { (who, verdict) -> who + ": " + verdict } +
                        (if (h.ref.isNotBlank()) " (" + h.ref + ")" else "")
                    textSize = 10f
                    setLineSpacing(0f, 1.4f)
                    gravity = Gravity.RIGHT
                    setTextColor(ctx.resources.getColor(R.color.muted, null))
                    setPadding(0, dp(ctx, 10), 0, 0)
                })
            }
            return card
        }

        /** الشارة: الضعيف مصمت دافي، مختلف فيه إطار نحاسي، الصحيح هادي بلا إزعاج. */
        fun badge(ctx: Context, h: Hakam): TextView = TextView(ctx).apply {
            text = h.short
            textSize = 11f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(dp(ctx, 8), dp(ctx, 3), dp(ctx, 8), dp(ctx, 3))
            val fill: Int; val stroke: Int; val fg: Int
            when (h.state) {
                "weak" -> { fill = 0xFF7A2E1C.toInt(); stroke = 0xFFB4543A.toInt(); fg = 0xFFFFF1EA.toInt() }
                "mixed" -> { fill = 0x00000000; stroke = 0xFFB08A3E.toInt(); fg = 0xFF8A6A2A.toInt() }
                "danger" -> { fill = 0xFF4A1410.toInt(); stroke = 0xFF8E2F26.toInt(); fg = 0xFFFFE9E4.toInt() }
                "unknown" -> { fill = 0x00000000; stroke = 0xFF9AA4AC.toInt(); fg = 0xFF64717D.toInt() }
                else -> { fill = 0x00000000; stroke = 0xFF3E6B62.toInt(); fg = 0xFF2E5B52.toInt() }
            }
            background = GradientDrawable().apply {
                cornerRadius = dp(ctx, 9).toFloat()
                setColor(fill)
                setStroke(dp(ctx, 1), stroke)
            }
            setTextColor(fg)
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val paths = Paths.load(ctx)
        val which = arguments?.getString("which") ?: "doaa"
        val path = paths.firstOrNull { it.name == which } ?: paths.firstOrNull()

        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(96))
            setBackgroundColor(ctx.resources.getColor(R.color.paper, null))
        }
        val bar = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        bar.addView(ChevronLeft(ctx, ctx.resources.getColor(R.color.accent, null), 24, pointRight = true).apply {
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(8) }
            contentDescription = "رجوع"
            setOnClickListener { try { parentFragmentManager.popBackStack() } catch (e: Throwable) { CrashGuard.log(e) } }
        })
        bar.addView(TextView(ctx).apply {
            text = "المسارات"
            textSize = 15f
            setTextColor(ctx.resources.getColor(R.color.heading, null))
            gravity = Gravity.RIGHT
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        })
        col.addView(bar)

        if (path == null) {
            col.addView(TextView(ctx).apply {
                text = "تعذّر تحميل المسارات."
                textSize = 15f; gravity = Gravity.RIGHT
                setTextColor(ctx.resources.getColor(R.color.muted, null))
                setPadding(0, dp(24), 0, 0)
            })
            // شرط تنزيل: سطر واحد في آخر الشاشة + رابط «المصادر».
        col.addView(SourcesNote.view(ctx) {
            parentFragmentManager.beginTransaction()
                .replace(R.id.container, com.daftari.app.ui.misc.LicensesScreen())
                .addToBackStack(null).commitAllowingStateLoss()
        })
        return ScrollView(ctx).apply {
            // مساحة سفلية: من غير clipToPadding=false الحشو بيتقص مع الـclip وآخر سطر بيغرق تحت شريط التابات.
            clipToPadding = false
            setPadding(paddingLeft, paddingTop, paddingRight, (26 * resources.displayMetrics.density + 0.5f).toInt()); addView(col) }
        }

        col.addView(TextView(ctx).apply {
            text = path.title + " · " + AdhkarCounts.digits(path.entries.size) + " مدخلًا"
            textSize = 11f
            gravity = Gravity.RIGHT
            setTextColor(ctx.resources.getColor(R.color.muted, null))
            setPadding(0, dp(4), 0, dp(6))
        })

        for (e in path.entries) col.addView(cardFor(ctx, e))
        // شرط تنزيل: سطر واحد في آخر الشاشة + رابط «المصادر».
        col.addView(SourcesNote.view(ctx) {
            parentFragmentManager.beginTransaction()
                .replace(R.id.container, com.daftari.app.ui.misc.LicensesScreen())
                .addToBackStack(null).commitAllowingStateLoss()
        })
        return ScrollView(ctx).apply { addView(col) }
    }

}
