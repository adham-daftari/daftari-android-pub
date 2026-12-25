package com.daftari.app.library

import android.content.Context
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
 * تصنيف «علامات الساعة الكبرى»: تسعة مداخل من الصحيحين.
 *
 * - sign-01 مدخل افتتاحي بقائمة «الآيات العشر» المرقّمة، وكل بند رابط ينزل لمدخله.
 * - الإسناد مرة واحدة للمداخل اللي إسنادها واحد (sign-04/05)، والتاني رابط.
 * - الملاحظة اللي فيها خلاف روائي تتعرض في بلوك معنون «مختلف فيه».
 * - «الإسناد» و«الحديث كامل» مقفولين افتراضيًا، والمتن هو اللي بيتقرأ أولًا.
 *
 * مفيش نص مكتوب هنا: كل حرف عربي على الشاشة جاي من `library2/signs.json`.
 */
class SignsScreen : Fragment() {

    companion object {
        private val words = arrayOf("", "واحد", "اثنان", "ثلاثة", "أربعة", "خمسة", "ستة", "سبعة", "ثمانية", "تسعة", "عشرة")

        fun entries(n: Int): String = when {
            n == 0 -> "لا مداخل"
            n == 1 -> "مدخل واحد"
            n == 2 -> "مدخلان"
            n in 3..10 -> words[n] + " مداخل"
            else -> AdhkarCounts.digits(n) + " مدخلًا"
        }
    }

    private val cards = HashMap<String, View>()
    private var scroller: ScrollView? = null

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun scrollTo(id: String) {
        val sv = scroller ?: return
        val target = cards[id] ?: return
        try {
            val t = IntArray(2); target.getLocationInWindow(t)
            val s = IntArray(2); sv.getLocationInWindow(s)
            sv.smoothScrollTo(0, (t[1] - s[1] - dp(8)).coerceAtLeast(0))
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val list = Signs.all(ctx)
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
            text = "علامات الساعة الكبرى"
            textSize = 15f
            setTextColor(ctx.resources.getColor(R.color.heading, null))
            gravity = Gravity.RIGHT
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        })
        col.addView(bar)
        if (list.isNotEmpty()) col.addView(TextView(ctx).apply {
            text = entries(list.size)
            textSize = 11f
            gravity = Gravity.RIGHT
            setTextColor(ctx.resources.getColor(R.color.muted, null))
            setPadding(0, dp(2), 0, 0)
        })

        // سطر واحد للمستخدم. أسماء الأدوات والحزم والمراجعين مكانها شاشة المصادر، مش هنا.
        col.addView(TextView(ctx).apply {
            text = "من الصحيحين"
            textSize = 11f
            gravity = Gravity.RIGHT
            setTextColor(ctx.resources.getColor(R.color.muted, null))
            setPadding(0, dp(8), 0, dp(2))
        })

        if (list.isEmpty()) {
            col.addView(TextView(ctx).apply {
                text = "تعذّر تحميل التصنيف."
                textSize = 15f; gravity = Gravity.RIGHT
                setTextColor(ctx.resources.getColor(R.color.muted, null))
                setPadding(0, dp(24), 0, 0)
            })
            return ScrollView(ctx).apply {
            // مساحة سفلية: من غير clipToPadding=false الحشو بيتقص مع الـclip وآخر سطر بيغرق تحت شريط التابات.
            clipToPadding = false
            setPadding(paddingLeft, paddingTop, paddingRight, (26 * resources.displayMetrics.density + 0.5f).toInt()); addView(col) }
        }

        for (sign in list) {
            val card = Ui.card(ctx)
            cards[sign.id] = card

            val numRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            numRow.addView(TextView(ctx).apply {
                text = AdhkarCounts.digits(sign.order)
                textSize = 12f
                setTextColor(ctx.resources.getColor(R.color.emerald_ink, null))
                setPaddingRelative(0, 0, dp(8), 0)
            })
            numRow.addView(View(ctx).apply {
                setBackgroundColor(ctx.resources.getColor(R.color.line, null))
                layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
            })
            card.addView(numRow)

            card.addView(TextView(ctx).apply {
                text = sign.title
                textSize = 15f
                setTextColor(ctx.resources.getColor(R.color.heading, null))
                gravity = Gravity.RIGHT
                setPadding(0, dp(6), 0, dp(4))
            })
            if (sign.orderInHadith != null) card.addView(TextView(ctx).apply {
                text = "الموضع " + AdhkarCounts.digits(sign.orderInHadith) + " في الحديث"
                textSize = 11f
                gravity = Gravity.RIGHT
                setTextColor(ctx.resources.getColor(R.color.muted, null))
                setPadding(0, 0, 0, dp(4))
            })

            card.addView(TextView(ctx).apply {
                text = marked(ctx, sign.text)
                textSize = 18f
                try { typeface = resources.getFont(R.font.daftari_meem) } catch (x: Throwable) {}
                setLineSpacing(0f, 1.6f)
                gravity = Gravity.RIGHT
                setTextColor(ctx.resources.getColor(R.color.ink, null))
                setPadding(0, dp(2), 0, dp(4))
            })

            // قائمة العشر: بند لكل موضع، وكل بند رابط ينزل لمدخله
            if (sign.orderedList.isNotEmpty()) {
                for (item in sign.orderedList) {
                    val row = LinearLayout(ctx).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        isClickable = true
                        contentDescription = item.name
                        setPadding(0, dp(8), 0, dp(8))
                        setOnClickListener { scrollTo(item.entry) }
                    }
                    row.addView(TextView(ctx).apply {
                        text = AdhkarCounts.digits(item.position)
                        textSize = 12f
                        setTextColor(ctx.resources.getColor(R.color.emerald_ink, null))
                        setPaddingRelative(0, 0, dp(8), 0)
                    })
                    row.addView(TextView(ctx).apply {
                        text = item.name
                        textSize = 13f
                        setTextColor(ctx.resources.getColor(R.color.ink, null))
                        gravity = Gravity.RIGHT
                        layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                    })
                    // السهم آخر عنصر = على الشمال في واجهة عربية، وبيشاور شمال
                    row.addView(ChevronLeft(ctx, ctx.resources.getColor(R.color.gold, null), 16).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply { marginStart = dp(6) }
                    })
                    card.addView(row)
                }
            }
            if (sign.orderedListNote.isNotBlank()) card.addView(small(ctx, sign.orderedListNote))
            if (sign.countNote.isNotBlank()) card.addView(small(ctx, sign.countNote))

            // الملاحظة: خلاف روائي = بلوك معنون، غير كده سطر صغير
            if (sign.notes.isNotBlank()) {
                if (sign.notesAreDisagreement) {
                    card.addView(TextView(ctx).apply {
                        text = "مختلف فيه"
                        textSize = 11f
                        gravity = Gravity.RIGHT
                        setTextColor(ctx.resources.getColor(R.color.emerald_ink, null))
                        setPadding(0, dp(10), 0, dp(2))
                    })
                }
                card.addView(small(ctx, sign.notes))
            }

            // الإسناد: مرة واحدة. المدخل اللي إسناده مكرر بياخد رابط للمدخل الأول.
            val same = Signs.sameSanadAs(list, sign)
            if (same != null) {
                card.addView(TextView(ctx).apply {
                    text = "نفس الإسناد — " + same.source
                    textSize = 11f
                    gravity = Gravity.RIGHT
                    setTextColor(ctx.resources.getColor(R.color.heading, null))
                    setPadding(0, dp(8), 0, 0)
                    isClickable = true
                    contentDescription = "نفس الإسناد — " + same.title
                    setOnClickListener { scrollTo(same.id) }
                })
            } else if (sign.sanad.isNotBlank()) {
                val sanad = TextView(ctx).apply {
                    text = sign.sanad
                    textSize = 13f
                    setLineSpacing(0f, 1.5f)
                    gravity = Gravity.RIGHT
                    setTextColor(ctx.resources.getColor(R.color.muted, null))
                    setPadding(0, dp(6), 0, 0)
                    visibility = View.GONE
                }
                val toggle = TextView(ctx).apply {
                    text = "الإسناد"
                    textSize = 11f
                    gravity = Gravity.RIGHT
                    setTextColor(ctx.resources.getColor(R.color.heading, null))
                    setPadding(0, dp(8), 0, 0)
                    isClickable = true
                    contentDescription = "الإسناد — " + sign.title
                    setOnClickListener {
                        val show = sanad.visibility != View.VISIBLE
                        sanad.visibility = if (show) View.VISIBLE else View.GONE
                        text = if (show) "إخفاء الإسناد" else "الإسناد"
                    }
                }
                card.addView(toggle)
                card.addView(sanad)
            }

            if (sign.textFull.isNotBlank()) {
                val full = TextView(ctx).apply {
                    text = marked(ctx, sign.textFull)
                    textSize = 15f
                    setLineSpacing(0f, 1.6f)
                    gravity = Gravity.RIGHT
                    setTextColor(ctx.resources.getColor(R.color.ink, null))
                    setPadding(0, dp(8), 0, 0)
                    visibility = View.GONE
                }
                val toggle = TextView(ctx).apply {
                    text = "الحديث كامل"
                    textSize = 11f
                    gravity = Gravity.RIGHT
                    setTextColor(ctx.resources.getColor(R.color.heading, null))
                    setPadding(0, dp(6), 0, 0)
                    isClickable = true
                    contentDescription = "الحديث كامل — " + sign.title
                    setOnClickListener {
                        val show = full.visibility != View.VISIBLE
                        full.visibility = if (show) View.VISIBLE else View.GONE
                        text = if (show) "إخفاء الحديث كامل" else "الحديث كامل"
                    }
                }
                card.addView(toggle)
                card.addView(full)
            }

            // sign-09 إسناده مستقل، وبيوصل بأصله برابط
            val opener = list.firstOrNull { it.orderedList.isNotEmpty() }
            if (opener != null && opener.id != sign.id &&
                (sign.notes.contains(opener.id) || sign.notes.contains(opener.title))) {
                    card.addView(TextView(ctx).apply {
                        text = "نفس حديث «" + opener.title + "»"
                        textSize = 11f
                        gravity = Gravity.RIGHT
                        setTextColor(ctx.resources.getColor(R.color.heading, null))
                        setPadding(0, dp(6), 0, 0)
                        isClickable = true
                        contentDescription = "نفس حديث " + opener.title
                        setOnClickListener { scrollTo(opener.id) }
                    })
                }

            card.addView(View(ctx).apply {
                setBackgroundColor(ctx.resources.getColor(R.color.line, null))
                layoutParams = LinearLayout.LayoutParams(-1, 1).apply { topMargin = dp(8); bottomMargin = dp(6) }
            })
            card.addView(TextView(ctx).apply {
                text = Signs.sourceLine(sign)
                textSize = 10f
                gravity = Gravity.RIGHT
                setTextColor(ctx.resources.getColor(R.color.emerald_ink, null))
            })
            col.addView(card)
        }
        return ScrollView(ctx).apply { addView(col); scroller = this }
    }

    private fun small(ctx: Context, text: String): TextView = TextView(ctx).apply {
        this.text = text
        textSize = 11f
        setLineSpacing(0f, 1.5f)
        gravity = Gravity.RIGHT
        setTextColor(ctx.resources.getColor(R.color.muted, null))
        setPadding(0, dp(4), 0, dp(4))
    }

    /** تلوين مقاطع الآية واسم النبي ﷺ من `ReaderMark` — بلا تغيير حرف واحد في المتن. */
    private fun marked(ctx: Context, text: String): CharSequence = try {
        val ss = android.text.SpannableString(text)
        val mark = ctx.resources.getColor(R.color.accent, null)
        for (r in ReaderMark.marks(text)) {
            if (r.last < text.length) ss.setSpan(
                android.text.style.ForegroundColorSpan(mark), r.first, r.last + 1,
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
        ss
    } catch (e: Throwable) { CrashGuard.log(e); text }
}
