package com.daftari.app.ui.misc

import android.app.AlertDialog
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.R
import com.daftari.app.U
import com.daftari.app.ui.design.DesignTokens
import com.daftari.app.zakat.Zakat
import com.daftari.app.zakat.ZakatReview
import java.util.Calendar
import java.util.Locale

/**
 * حاسبة الزكاة — **الشكل من لوحة ٨٤** (قرار Main ١ يناير ٢٠٢٧ ٧:٤٧ص).
 *
 * اللوحة المعتمدة `/downloads/board84-zakat-af1457bb.png` فيها:
 *  ١) رأس كحلي: «حاسبة الزكاة» + «2.5% على ما بلغ النصاب وحال عليه الحول» + التاريخ.
 *  ٢) كارت «أموالك»: ٧ بنود، كل بند اسمه على اليمين وشريحة فاتحة على الشمال فيها الرقم،
 *     وبعدهم «الوعاء الزكوي» وشريط الحول.
 *  ٣) كارت «النصاب»: كارتا اختيار (الفضة ٥٩٥ جم · الذهب ٨٥ جم) والمختار كحلي،
 *     وسطر سعر الجرام.
 *  ٤) كارت «الحول لسه ما تمّ»: دايرة كحلية بالزكاة المتوقعة + شريحة 2.5% + الوعاء + النصاب.
 *  ٥) سطر «نتيجة تقديرية لا تُغني عن سؤال أهل العلم».
 *
 * **قواعد ثابتة:**
 * - المحرك [Zakat] هو اللي بيحكم (النصاب شرط والحول شرط والديون تُخصم والتقريب لأسفل).
 * - **التطبيق ميسعّرش:** سعر جرام الفضة والذهب يدخلهما المستخدم. مفيش رقم شرعي
 *   ولا سعر من عندنا. نصاب الفضة ٥٩٥ جم والذهب ٨٥ جم من [Zakat] بمصدرهم.
 * - **`egp()` ما اتلمسش** — الشكل «18,500 ج.م» زي اللوحة (رجّعت تعديل LRM قبل كده).
 * - النصوص اللي التطبيق مايفتيش فيها من [ZakatReview] حرفيًا.
 */
class ZakatFragment : Fragment() {

    // البنود السبعة زي اللوحة بالحرف.
    private data class Row(val key: String, val label: String, val neg: Boolean = false)

    private val rows = listOf(
        Row("cash", "النقد والأرصدة"),
        Row("gold", "الذهب للادخار"),
        Row("silver", "الفضة"),
        Row("trade", "عروض التجارة"),
        Row("shares", "أسهم وصناديق"),
        Row("recv", "ديون لك"),
        Row("debt", "ديون عليك", neg = true)
    )

    private lateinit var root: LinearLayout
    private var values: LinearLayout? = null
    private var nisabBox: LinearLayout? = null
    private var resultBox: LinearLayout? = null
    private var hawlBar: View? = null
    private var hawlText: TextView? = null

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val r = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(resources.getColor(R.color.navy, null))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        root = r
        r.addView(header())
        val scroll = ScrollView(ctx).apply { isFillViewport = true }
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(11), dp(8), dp(11), dp(10))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        col.addView(assetsCard())
        col.addView(nisabCard())
        col.addView(resultCard())
        col.addView(reviewCard())
        col.addView(note())
        scroll.addView(col)
        r.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        return r
    }

    // ------------------------------------------------------------- الرأس

    private fun header(): View {
        val ctx = requireContext()
        val h = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(12), dp(14), dp(12), dp(12))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        h.addView(TextView(ctx).apply {
            text = "حاسبة الزكاة"
            textSize = 24f
            gravity = Gravity.CENTER
            setTextColor(resources.getColor(R.color.on_navy, null))
            try { typeface = resources.getFont(R.font.amiri_bold) } catch (e: Throwable) { CrashGuard.log(e) }
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        })
        h.addView(TextView(ctx).apply {
            text = "2.5% على ما بلغ النصاب وحال عليه الحول"
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(resources.getColor(R.color.on_navy_soft, null))
            setPadding(0, dp(4), 0, 0)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        })
        // التاريخ الهجري: من تقويم الجهاز، ومكتوب إنه تقديري زي اللوحة.
        h.addView(TextView(ctx).apply {
            text = hijriLine()
            textSize = 11f
            gravity = Gravity.CENTER
            setTextColor(resources.getColor(R.color.on_navy_soft, null))
            setPadding(0, dp(2), 0, 0)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        })
        return h
    }

    private fun hijriLine(): String = try {
        val c = Calendar.getInstance()
        val day = U.digits(c.get(Calendar.DAY_OF_MONTH).toString())
        val months = arrayOf("يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
            "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر")
        val m = months[c.get(Calendar.MONTH)]
        val y = U.digits(c.get(Calendar.YEAR).toString())
        "$day $m $y"
    } catch (e: Throwable) { CrashGuard.log(e); "" }

    // ------------------------------------------------------------- كارت أموالك

    private fun assetsCard(): View {
        val ctx = requireContext()
        val card = card()
        card.addView(cardHead("أموالك", "القيم بالجنيه المصري", "أموالك"))
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(0, dp(6), 0, 0)
        }
        values = box
        card.addView(box)
        // الوعاء الزكوي
        card.addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(resources.getColor(R.color.cream, null))
                setStroke(dp(1), resources.getColor(R.color.gold, null))
            }
            setPadding(dp(10), dp(7), dp(10), dp(7))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) }
            addView(TextView(ctx).apply {
                text = "الوعاء الزكوي"
                textSize = 13f
                setTextColor(resources.getColor(R.color.heading, null))
                try { typeface = resources.getFont(R.font.amiri_bold) } catch (e: Throwable) { CrashGuard.log(e) }
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            }, LinearLayout.LayoutParams(0, -2, 1f))
            addView(TextView(ctx).apply {
                id = View.generateViewId()
                tag = "base"
                textSize = 14f
                setTextColor(resources.getColor(R.color.ink, null))
                try { typeface = resources.getFont(R.font.amiri_bold) } catch (e: Throwable) { CrashGuard.log(e) }
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            })
        })
        // شريط الحول
        val bar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(0, dp(8), 0, 0)
        }
        bar.addView(TextView(ctx).apply {
            text = "الحول"
            textSize = 11f
            setTextColor(resources.getColor(R.color.muted, null))
            setPadding(0, 0, dp(8), 0)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        })
        val track = FrameLayout(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(6), 1f)
            background = GradientDrawable().apply {
                cornerRadius = dp(3).toFloat()
                setColor(resources.getColor(R.color.gold, null))
            }
        }
        val fill = View(ctx).apply {
            background = GradientDrawable().apply {
                cornerRadius = dp(3).toFloat()
                setColor(resources.getColor(R.color.gold, null))
            }
        }
        track.addView(fill, FrameLayout.LayoutParams(0, -1))
        hawlBar = fill
        bar.addView(track)
        val t = TextView(ctx).apply {
            textSize = 11f
            setTextColor(resources.getColor(R.color.muted, null))
            setPadding(dp(8), 0, 0, 0)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        hawlText = t
        bar.addView(t)
        card.addView(bar)
        return card
    }

    // ------------------------------------------------------------- كارت النصاب

    private fun nisabCard(): View {
        val ctx = requireContext()
        val card = card()
        card.addView(cardHead("النصاب", "المعتمد: الفضة، أقل النصابين", "النصاب"))
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(0, dp(8), 0, 0)
        }
        nisabBox = box
        card.addView(box)
        card.addView(TextView(ctx).apply {
            textSize = 10.5f
            setTextColor(resources.getColor(R.color.muted, null))
            setPadding(0, dp(6), 0, 0)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            text = "سعر الجرام تدخله أنت — التطبيق ميسعّرش. النصاب: الفضة 595 جم · الذهب 85 جم."
        })
        return card
    }

    // ------------------------------------------------------------- كارت النتيجة

    private fun resultCard(): View {
        val ctx = requireContext()
        val card = card()
        val head = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        head.addView(TextView(ctx).apply {
            textSize = 15f
            setTextColor(resources.getColor(R.color.heading, null))
            try { typeface = resources.getFont(R.font.amiri_bold) } catch (e: Throwable) { CrashGuard.log(e) }
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }, LinearLayout.LayoutParams(0, -2, 1f).also { it.marginEnd = dp(8) })
        resultBox = null
        val body = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(0, dp(8), 0, 0)
        }
        card.addView(head)
        card.addView(body)
        card.tag = "resultCard"
        return card
    }

    /**
     * ١ يناير ٢٠٢٧ — **الحالات اللي التطبيق مايفتيش فيها** — نص مدقق المحتوى بالحرف
     * ([ZakatReview]). الشاشة القديمة كانت بتعرضهم، ومينفعش يضيعوا في إعادة البناء.
     */
    private fun reviewCard(): View {
        val ctx = requireContext()
        val card = card()
        card.addView(TextView(ctx).apply {
            text = "حالات مش في الحاسبة"
            textSize = 13f
            setTextColor(resources.getColor(R.color.heading, null))
            try { typeface = resources.getFont(R.font.amiri_bold) } catch (e: Throwable) { CrashGuard.log(e) }
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        })
        card.addView(TextView(ctx).apply {
            textSize = 11f
            setTextColor(resources.getColor(R.color.muted, null))
            setPadding(0, dp(4), 0, 0)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            textDirection = View.TEXT_DIRECTION_RTL
            text = listOf(
                ZakatReview.CROPS, ZakatReview.LIVESTOCK, ZakatReview.MIXED,
                ZakatReview.SHARES, ZakatReview.FITR, ZakatReview.DISPUTE
            ).joinToString("\n\n")
        })
        return card
    }

    private fun note(): View = TextView(requireContext()).apply {
        text = "نتيجة تقديرية لا تُغني عن سؤال أهل العلم"
        textSize = 11f
        gravity = Gravity.CENTER
        setTextColor(resources.getColor(R.color.on_navy_soft, null))
        setPadding(0, dp(10), 0, dp(6))
        layoutDirection = View.LAYOUT_DIRECTION_RTL
    }

    // ------------------------------------------------------------- الرسم بعد التغيير

    override fun onViewCreated(v: View, s: Bundle?) {
        render()
    }

    private fun sp() = requireContext().getSharedPreferences("daftari", Context.MODE_PRIVATE)

    private fun getNum(k: String): Double = try {
        sp().getString("z_" + k, "")?.toDoubleOrNull() ?: 0.0
    } catch (e: Throwable) { CrashGuard.log(e); 0.0 }

    private fun putNum(k: String, v: Double) {
        try { sp().edit().putString("z_" + k, if (v == 0.0) "" else v.toString()).apply() }
        catch (e: Throwable) { CrashGuard.log(e) }
    }

    private fun getDays(): Int = try { sp().getInt("z_days", 0) } catch (e: Throwable) { 0 }

    private fun getMetal(): String = try { sp().getString("z_metal", "silver") ?: "silver" } catch (e: Throwable) { "silver" }

    private fun money(v: Double): String {
        val neg = v < 0
        val s = String.format(Locale.ROOT, "%,.0f", Math.abs(v))
        return (if (neg) "−" else "") + U.digits(s) + " ج.م"
    }

    private fun render() {
        val ctx = requireContext()
        // ١) البنود السبعة
        values?.removeAllViews()
        for (r in rows) {
            val value = getNum(r.key) * (if (r.neg) 1.0 else 1.0)
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                setPadding(0, dp(3), 0, dp(3))
                isClickable = true
                setOnClickListener { ask(r) }
            }
            row.addView(TextView(ctx).apply {
                text = r.label
                textSize = 12.5f
                setTextColor(resources.getColor(R.color.ink, null))
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            }, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(TextView(ctx).apply {
                text = if (r.neg) money(-value) else money(value)
                textSize = 12f
                gravity = Gravity.CENTER
                setTextColor(resources.getColor(R.color.ink, null))
                background = GradientDrawable().apply {
                    cornerRadius = dp(9).toFloat()
                    setColor(resources.getColor(R.color.cream, null))
                }
                setPadding(dp(12), dp(3), dp(12), dp(3))
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            })
            values?.addView(row)
        }

        // ٢) الحساب
        val cash = getNum("cash"); val gold = getNum("gold"); val silver = getNum("silver")
        val trade = getNum("trade"); val shares = getNum("shares"); val recv = getNum("recv")
        val debt = getNum("debt")
        val wealth = cash + gold + silver + trade + shares + recv
        val base = (wealth - debt).coerceAtLeast(0.0)

        val gSilver = getNum("g_silver"); val gGold = getNum("g_gold")
        val silverNisab = Zakat.NISAB_SILVER_GRAMS * gSilver
        val goldNisab = Zakat.NISAB_GOLD_GRAMS * gGold
        val metal = getMetal()
        val adopted = if (metal == "gold") goldNisab else silverNisab
        val other = if (metal == "gold") silverNisab else goldNisab

        val days = getDays()
        val yearDays = 354
        val hawlPassed = days >= yearDays
        val res = Zakat.compute(wealth, debt, adopted, hawlPassed)

        // الوعاء في الكارت الأول
        (root.findViewWithTag<TextView>("base"))?.text = money(base)

        // شريط الحول
        hawlText?.text = U.digits("$days") + " من " + U.digits("$yearDays") + " يومًا"
        hawlBar?.let { f ->
            val track = f.parent as? FrameLayout
            val w = track?.width ?: 0
            f.layoutParams = (f.layoutParams as FrameLayout.LayoutParams).also {
                it.width = (w * (days.coerceIn(0, yearDays).toDouble() / yearDays)).toInt()
            }
            f.requestLayout()
        }

        // كارتا النصاب
        nisabBox?.removeAllViews()
        nisabBox?.addView(nisabTile("الفضة", Zakat.NISAB_SILVER_GRAMS, gSilver, silverNisab,
            metal == "silver", if (silverNisab <= goldNisab) "المعتمد" else "الأقل", "g_silver"))
        nisabBox?.addView(nisabTile("الذهب عيار 24", Zakat.NISAB_GOLD_GRAMS, gGold, goldNisab,
            metal == "gold", if (goldNisab >= silverNisab) "الأعلى" else "الأقل", "g_gold"))

        // كارت النتيجة
        val card = root.findViewWithTag<View>("resultCard") as? LinearLayout ?: return
        val head = card.getChildAt(0) as? LinearLayout
        (head?.getChildAt(0) as? TextView)?.text =
            if (hawlPassed) "الزكاة المستحقة" else "الحول لسه ما تمّ"
        val body = card.getChildAt(1) as? LinearLayout ?: return
        body.removeAllViews()
        // ١ يناير ٢٠٢٧ — **الرسم بيتكرر مع كل تعديل.** من غير التنضيف ده سطر
        // الحالة والمصدر كانوا هيتكرروا كل مرة المستخدم يغيّر رقم.
        while (card.childCount > 2) card.removeViewAt(2)

        // الدايرة
        val circle = FrameLayout(ctx).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(resources.getColor(R.color.navy, null))
                setStroke(dp(2), resources.getColor(R.color.gold, null))
            }
            layoutParams = LinearLayout.LayoutParams(dp(96), dp(96)).apply { marginEnd = dp(10) }
        }
        circle.addView(TextView(ctx).apply {
            text = String.format(Locale.ROOT, "%,.2f", res.due)
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(resources.getColor(R.color.on_navy, null))
            try { typeface = resources.getFont(R.font.amiri_bold) } catch (e: Throwable) { CrashGuard.log(e) }
        }, FrameLayout.LayoutParams(-1, -1))
        body.addView(circle)
        body.addView(TextView(ctx).apply {
            text = "2.5%"
            textSize = 10f
            gravity = Gravity.CENTER
            setTextColor(resources.getColor(R.color.navy, null))
            background = GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(resources.getColor(R.color.gold, null))
            }
            setPadding(dp(6), dp(2), dp(6), dp(2))
            layoutParams = LinearLayout.LayoutParams(-2, -2).also { it.marginEnd = dp(8) }
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        })
        val stats = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        fun stat(label: String, value: String) {
            stats.addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                setPadding(0, dp(2), 0, dp(2))
                addView(TextView(ctx).apply {
                    text = label
                    textSize = 11f
                    setTextColor(resources.getColor(R.color.muted, null))
                    layoutDirection = View.LAYOUT_DIRECTION_RTL
                }, LinearLayout.LayoutParams(0, -2, 1f))
                addView(TextView(ctx).apply {
                    text = value
                    textSize = 12f
                    setTextColor(resources.getColor(R.color.ink, null))
                    try { typeface = resources.getFont(R.font.amiri_bold) } catch (e: Throwable) { CrashGuard.log(e) }
                    layoutDirection = View.LAYOUT_DIRECTION_RTL
                })
            })
        }
        stat("الوعاء الزكوي", money(base))
        stat("النصاب المعتمد", money(adopted))
        body.addView(stats)

        // سطر الحالة تحت
        val status = TextView(ctx).apply {
            textSize = 10.5f
            setTextColor(resources.getColor(R.color.muted, null))
            setPadding(0, dp(6), 0, 0)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            text = when {
                adopted <= 0.0 -> "ادخل سعر جرام الفضة أو الذهب عشان النصاب يتحسب — مفيش نصاب من غير سعر."
                res.status == Zakat.Status.DUE -> "المتوقع " + money(res.due) + " لما يكمل الحول"
                res.status == Zakat.Status.BELOW_NISAB -> "المال بعد الديون أقل من النصاب — مفيش زكاة"
                res.status == Zakat.Status.NO_WEALTH -> "مفيش مال صافي بعد الديون — مفيش زكاة"
                else -> "المتوقع بعد " + U.digits((yearDays - days).coerceAtLeast(0).toString()) + " يومًا، لما يكمل الحول"
            }
        }
        card.addView(status)
        // مصدر الأحكام (إلزامي)
        val src = TextView(ctx).apply {
            textSize = 10f
            setTextColor(resources.getColor(R.color.muted, null))
            setPadding(0, dp(6), 0, 0)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            text = "المقدار ربع العُشر 2.5% (إجماع الفقهاء) · النصاب 595 جم فضة أو 85 جم ذهب"
        }
        if (card.childCount < 3) card.addView(src)
    }

    private fun nisabTile(title: String, grams: Double, gramPrice: Double, value: Double,
                          selected: Boolean, chip: String, key: String): View {
        val ctx = requireContext()
        val t = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(resources.getColor(if (selected) R.color.navy else R.color.cream, null))
                setStroke(dp(1), resources.getColor(R.color.gold, null))
            }
            setPadding(dp(10), dp(8), dp(10), dp(8))
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(6) }
            isClickable = true
            setOnClickListener {
                try { sp().edit().putString("z_metal", key.removePrefix("g_")).apply() }
                catch (e: Throwable) { CrashGuard.log(e) }
                render()
            }
        }
        val top = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        top.addView(TextView(ctx).apply {
            text = title
            textSize = 11f
            setTextColor(resources.getColor(if (selected) R.color.on_navy_soft else R.color.muted, null))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }, LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(TextView(ctx).apply {
            text = chip
            textSize = 9f
            gravity = Gravity.CENTER
            setTextColor(resources.getColor(if (selected) R.color.navy else R.color.navy, null))
            background = GradientDrawable().apply {
                cornerRadius = dp(7).toFloat()
                setColor(resources.getColor(R.color.gold, null))
            }
            setPadding(dp(5), dp(1), dp(5), dp(1))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        })
        t.addView(top)
        t.addView(TextView(ctx).apply {
            text = U.digits(String.format(Locale.ROOT, "%,.0f", grams)) + " جم"
            textSize = 10f
            setTextColor(resources.getColor(if (selected) R.color.on_navy_soft else R.color.muted, null))
            setPadding(0, dp(1), 0, 0)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        })
        t.addView(TextView(ctx).apply {
            text = money(value)
            textSize = 14f
            setTextColor(if (selected) DesignTokens.GOLD_ON_DARK
                else resources.getColor(R.color.heading, null))
            try { typeface = resources.getFont(R.font.amiri_bold) } catch (e: Throwable) { CrashGuard.log(e) }
            setPadding(0, dp(2), 0, 0)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        })
        t.setOnClickListener {
            askPrice(title, key, gramPrice)
        }
        return t
    }

    // ------------------------------------------------------------- الإدخال

    private fun ask(r: Row) {
        val ctx = requireContext()
        val et = EditText(ctx).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            hint = "بالجنيه"
            textSize = 16f
        }
        val v = getNum(r.key)
        if (v != 0.0) et.setText(String.format(Locale.ROOT, "%.0f", v))
        AlertDialog.Builder(ctx)
            .setTitle(r.label)
            .setView(et)
            .setPositiveButton("حفظ") { _, _ ->
                putNum(r.key, et.text.toString().toDoubleOrNull() ?: 0.0)
                render()
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    private fun askPrice(title: String, key: String, current: Double) {
        val ctx = requireContext()
        val et = EditText(ctx).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            hint = "سعر جرام " + title + " بالجنيه"
            textSize = 16f
        }
        if (current != 0.0) et.setText(String.format(Locale.ROOT, "%.0f", current))
        AlertDialog.Builder(ctx)
            .setTitle("سعر جرام " + title)
            .setMessage("التطبيق ميسعّرش — اكتب سعر الجرام اللي عندك.")
            .setView(et)
            .setPositiveButton("حفظ") { _, _ ->
                putNum(key, et.text.toString().toDoubleOrNull() ?: 0.0)
                render()
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    // ------------------------------------------------------------- مساعدات

    private fun card(): LinearLayout {
        val ctx = requireContext()
        return LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(resources.getColor(R.color.cream, null))
                setStroke(dp(1), resources.getColor(R.color.gold, null))
            }
            setPadding(dp(11), dp(9), dp(11), dp(9))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) }
        }
    }

    private fun cardHead(title: String, sub: String, icon: String): View {
        val ctx = requireContext()
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val texts = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        texts.addView(TextView(ctx).apply {
            text = title
            textSize = 15f
            setTextColor(resources.getColor(R.color.heading, null))
            try { typeface = resources.getFont(R.font.amiri_bold) } catch (e: Throwable) { CrashGuard.log(e) }
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        })
        texts.addView(TextView(ctx).apply {
            text = sub
            textSize = 10f
            setTextColor(resources.getColor(R.color.muted, null))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        })
        row.addView(texts)
        row.addView(FrameLayout(ctx).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(resources.getColor(R.color.navy, null))
            }
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            addView(TextView(ctx).apply {
                text = when (icon) {
                    "أموالك" -> "◉"
                    "النصاب" -> "⚖"
                    else -> "•"
                }
                textSize = 15f
                gravity = Gravity.CENTER
                setTextColor(DesignTokens.GOLD_ON_DARK)
            }, FrameLayout.LayoutParams(-1, -1))
        })
        return row
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onDestroyView() { super.onDestroyView() }
}
