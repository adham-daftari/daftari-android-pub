package com.daftari.app.ui.design

import com.daftari.app.ui.design.AppColors
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.daftari.app.CrashGuard
import com.daftari.app.R

/**
 * لغة شكل «المصلي» المشتركة: سما متدرجة فوق، كروت بيضا بزوايا كبيرة وظل،
 * دوائر لامعة للأيقونات، ونصوص عربية بخط عريض.
 *
 * القاعدة (قرار المستخدم، 11 ديسمبر 2026): مفيش شاشة تفضل بشكلها القديم؛
 * كل الشاشات تاخد نفس الشكل، والميزات القديمة تفضل شغالة زي ما هي.
 */
object MoslayUi {

    fun dp(ctx: Context, v: Int): Int = (v * ctx.resources.displayMetrics.density).toInt()

    /** خلفية الشاشة: سما المصلي فوق ولون فاتح تحت. */
    fun sky(ctx: Context, heightDp: Int = 168): View {
        val f = FrameLayout(ctx)
        f.setBackgroundResource(R.drawable.bg_home_sky)
        f.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, heightDp))
        return f
    }

    /** عنوان الشاشة في شريط السما. */
    fun titleBar(ctx: Context, title: String, subtitle: String? = null): View {
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            setPadding(dp(ctx, 16), dp(ctx, 14), dp(ctx, 16), dp(ctx, 6))
        }
        box.addView(TextView(ctx).apply {
            text = title
            textSize = 23f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setShadowLayer(3f, 0f, 1.5f, 0x99000000.toInt())
            setTypeface(typeface, Typeface.BOLD)
            try { typeface = ctx.resources.getFont(R.font.amiri_bold) } catch (e: Throwable) { CrashGuard.log(e) }
        })
        if (!subtitle.isNullOrBlank()) box.addView(TextView(ctx).apply {
            text = subtitle
            textSize = 12.5f
            gravity = Gravity.CENTER
            setTextColor(0xF2FFFFFF.toInt())
            setShadowLayer(3f, 0f, 1.5f, 0x99000000.toInt())
            setPadding(0, dp(ctx, 4), 0, 0)
        })
        return box
    }

    /** كارت أبيض بزوايا كبيرة وظل، زي كروت المصلي. */
    fun card(ctx: Context, padDp: Int = 12): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(ctx, padDp), dp(ctx, padDp), dp(ctx, padDp), dp(ctx, padDp))
        setBackgroundResource(R.drawable.bg_word_card)
        elevation = dp(ctx, 9).toFloat()
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(dp(ctx, 12), dp(ctx, 6), dp(ctx, 12), dp(ctx, 6)) }
    }

    /** دايرة لامعة بلون من لوحة المصلي وعلامة بيضا، زي أيقونات الرئيسية. */
    fun glossy(ctx: Context, iconRes: Int, color: Int, sizeDp: Int): ImageView {
        val grad = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(shade(color, 1.30f), shade(color, 0.74f))
        ).apply {
            shape = GradientDrawable.OVAL
            setStroke(dp(ctx, 1), 0x40FFFFFF)
        }
        val gloss = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            gradientType = GradientDrawable.RADIAL_GRADIENT
            gradientRadius = dp(ctx, sizeDp / 2 + 4).toFloat()
            colors = intArrayOf(0x66FFFFFF, 0x1AFFFFFF, 0x00FFFFFF)
            setGradientCenter(0.34f, 0.28f)
        }
        val ring = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(0x00000000)
            setStroke(dp(ctx, 1), 0x33FFFFFF)
        }
        return ImageView(ctx).apply {
            setImageResource(iconRes)
            background = LayerDrawable(arrayOf(grad, gloss, ring))
            setColorFilter(Color.WHITE)
            contentDescription = null
            setPadding(dp(ctx, sizeDp / 5), dp(ctx, sizeDp / 5), dp(ctx, sizeDp / 5), dp(ctx, sizeDp / 5))
            layoutParams = LinearLayout.LayoutParams(dp(ctx, sizeDp), dp(ctx, sizeDp))
            elevation = dp(ctx, 6).toFloat()
        }
    }

    /** صف داخل كارت: دايرة + عنوان + وصف، والصفحة كلها قابلة للمس. */
    fun row(ctx: Context, iconRes: Int, color: Int, title: String, sub: String, onClick: () -> Unit): View {
        val line = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(ctx, 4), dp(ctx, 8), dp(ctx, 4), dp(ctx, 8))
            isClickable = true
            setOnClickListener { try { onClick() } catch (e: Throwable) { CrashGuard.log(e) } }
        }
        line.addView(glossy(ctx, iconRes, color, 34))
        val txt = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPaddingRelative(dp(ctx, 10), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        txt.addView(TextView(ctx).apply {
            text = title; textSize = 15f; setTextColor(AppColors.c_0d1929); setTypeface(typeface, Typeface.BOLD)
        })
        if (sub.isNotBlank()) txt.addView(TextView(ctx).apply {
            text = sub; textSize = 11.5f; setTextColor(AppColors.c_5b7480); setPadding(0, dp(ctx, 2), 0, 0)
        })
        line.addView(txt)
        line.addView(TextView(ctx).apply {
            text = "‹"; textSize = 20f; setTextColor(AppColors.c_9fb6c2)
        })
        return line
    }

    /** عنوان قسم داخل الشاشة، بخط المصلي الغامق. */
    fun section(ctx: Context, title: String): View = TextView(ctx).apply {
        text = title
        textSize = 14f
        setTextColor(AppColors.c_33546b)
        setTypeface(typeface, Typeface.BOLD)
        setPadding(dp(ctx, 20), dp(ctx, 14), dp(ctx, 20), dp(ctx, 4))
    }

    /** الهيكل العام: سما + عنوان + محتوى قابل للتمرير على خلفية فاتحة. */
    fun screen(ctx: Context, title: String, subtitle: String?, build: (LinearLayout) -> Unit): View {
        val outer = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        val header = FrameLayout(ctx).apply {
            setBackgroundResource(R.drawable.bg_home_sky)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 150))
        }
        // نفس مشهد الرئيسية: مسجد المصلي في آخر السما، والعنوان فوقه
        header.addView(ImageView(ctx).apply {
            setImageResource(R.drawable.hdr_mosque_zohr)
            contentDescription = null
            scaleType = ImageView.ScaleType.CENTER_CROP
            alpha = 0.95f
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 96), Gravity.BOTTOM)
        })
        header.addView(View(ctx).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0x4D0B2E3A, 0x1A0B2E3A, 0x000B2E3A))
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 80), Gravity.TOP)
        })
        header.addView(titleBar(ctx, title, null))
        outer.addView(header)
        val sv = ScrollView(ctx).apply {
            isVerticalScrollBarEnabled = false
            isFillViewport = true
            setBackgroundColor(AppColors.c_f3fafc)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(ctx, 10), 0, dp(ctx, 24))
        }
        if (!subtitle.isNullOrBlank()) col.addView(TextView(ctx).apply {
            text = subtitle
            textSize = 12.5f
            gravity = Gravity.CENTER
            setTextColor(AppColors.c_5b7480)
            setPadding(dp(ctx, 20), dp(ctx, 2), dp(ctx, 20), dp(ctx, 6))
        })
        build(col)
        sv.addView(col)
        outer.addView(sv)
        return outer
    }

    fun shade(c: Int, f: Float): Int {
        val a = Color.alpha(c); val r = (Color.red(c) * f).toInt().coerceIn(0, 255)
        val g = (Color.green(c) * f).toInt().coerceIn(0, 255); val b = (Color.blue(c) * f).toInt().coerceIn(0, 255)
        return Color.argb(a, r, g, b)
    }

    /** دايرة لامعة بتحط جواها أي أيقونة مرسومة (مش صورة جاهزة). */
    fun glossyWrap(ctx: Context, color: Int, sizeDp: Int, child: View): FrameLayout {
        val grad = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(shade(color, 1.30f), shade(color, 0.74f))
        ).apply { shape = GradientDrawable.OVAL; setStroke(dp(ctx, 1), 0x40FFFFFF) }
        val gloss = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            gradientType = GradientDrawable.RADIAL_GRADIENT
            gradientRadius = dp(ctx, sizeDp / 2 + 4).toFloat()
            colors = intArrayOf(0x66FFFFFF, 0x1AFFFFFF, 0x00FFFFFF)
            setGradientCenter(0.34f, 0.28f)
        }
        val ring = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0x00000000); setStroke(dp(ctx, 1), 0x33FFFFFF) }
        return FrameLayout(ctx).apply {
            background = LayerDrawable(arrayOf(grad, gloss, ring))
            elevation = dp(ctx, 6).toFloat()
            layoutParams = LinearLayout.LayoutParams(dp(ctx, sizeDp), dp(ctx, sizeDp))
            val inner = dp(ctx, sizeDp / 2)
            addView(child, FrameLayout.LayoutParams(inner, inner, Gravity.CENTER))
        }
    }

    /** صف بكارت: أيقونة مرسومة جوه دايرة لامعة + عنوان + وصف. */
    fun rowWith(ctx: Context, icon: View, title: String, sub: String, onClick: () -> Unit): View {
        val line = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(ctx, 4), dp(ctx, 8), dp(ctx, 4), dp(ctx, 8))
            isClickable = true
            setOnClickListener { try { onClick() } catch (e: Throwable) { CrashGuard.log(e) } }
        }
        line.addView(icon)
        val txt = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPaddingRelative(dp(ctx, 10), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        txt.addView(TextView(ctx).apply {
            text = title; textSize = 15f; setTextColor(AppColors.c_0d1929); setTypeface(typeface, Typeface.BOLD)
        })
        if (sub.isNotBlank()) txt.addView(TextView(ctx).apply {
            text = sub; textSize = 11.5f; setTextColor(AppColors.c_5b7480); setPadding(0, dp(ctx, 2), 0, 0)
        })
        line.addView(txt)
        line.addView(TextView(ctx).apply { text = "\u2039"; textSize = 20f; setTextColor(AppColors.c_9fb6c2) })
        return line
    }

    /**
     * هيدر الشاشات الداخلية زي Moslay بالحرف (من التفكيك):
     * ارتفاع 50dp (dimen/header_height)، لون واحد #029CCD (color/default_header_color)،
     * زوايا سفلية 20dp (drawable/default_header_background_transparent_curved)، elevation 5dp،
     * والعنوان أبيض في النص.
     */
    fun header(ctx: Context, title: String, heightDp: Int = 50, titleSp: Float = 17f): View {
        val f = FrameLayout(ctx)
        f.background = GradientDrawable().apply {
            setColor(AppColors.c_029ccd)
            cornerRadii = floatArrayOf(0f, 0f, 0f, 0f, dp(ctx, 20).toFloat(), dp(ctx, 20).toFloat(), dp(ctx, 20).toFloat(), dp(ctx, 20).toFloat())
        }
        f.elevation = dp(ctx, 5).toFloat()
        f.addView(TextView(ctx).apply {
            text = title
            textSize = titleSp
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            try { typeface = ctx.resources.getFont(R.font.cairo_bold) } catch (e: Throwable) { CrashGuard.log(e) }
            setPadding(dp(ctx, 12), 0, dp(ctx, 12), 0)
        }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        f.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, heightDp))
        return f
    }

    /**
     * يحط هيدر المصلي فوق محتوى أي شاشة داخلية موجودة، من غير ما يلمس محتواها.
     * بيرجع true لو اتحط. الشاشات اللي جذرها ScrollView بيتحط الهيدر جوه أول LinearLayout فيها.
     */
    fun prependHeader(root: View, title: String): Boolean = try {
        val ctx = root.context
        val parent: ViewGroup? = when (root) {
            is androidx.core.widget.NestedScrollView -> root.getChildAt(0) as? ViewGroup
            is android.widget.ScrollView -> root.getChildAt(0) as? ViewGroup
            is ViewGroup -> root
            else -> null
        }
        if (parent == null || parent.childCount == 0) false
        else {
            if (parent.findViewWithTag<View>("moslay_header") == null) {
                val h = header(ctx, title)
                h.tag = "moslay_header"
                parent.addView(h, 0)
            }
            true
        }
    } catch (e: Throwable) { CrashGuard.log(e); false }
}
