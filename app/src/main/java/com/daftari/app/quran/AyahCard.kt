package com.daftari.app.quran

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.widget.TextViewCompat
import com.daftari.app.CrashGuard
import com.daftari.app.R
import com.daftari.app.U
import com.daftari.app.data.Prefs

/**
 * بطاقة الآية في وسط الشاشة عند فتح القفل.
 * الطريق الأول: نافذة فوق التطبيقات (SYSTEM_ALERT_WINDOW) إن منحها المستخدم.
 * الاحتياطي: إشعار بنية ملء الشاشة (AyahCardActivity)، وإن لم يُسمح به يظهر كإشعار عادي.
 */
object AyahCard {
    private val ui = Handler(Looper.getMainLooper())
    private var overlay: View? = null
    private var hide: Runnable? = null

    fun canOverlay(ctx: Context): Boolean = try { Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(ctx) } catch (e: Throwable) { false }
    fun overlaySettingsIntent(ctx: Context): Intent =
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** يبني البطاقة: خلفية كحلية، آية بخط المصحف كبيرة، واسم السورة ورقم الآية. onTap يغلقها. */
    fun build(ctx: Context, s: Int, a: Int, text: String, count: Int, onTap: () -> Unit): View {
        fun dp(v: Int) = (v * ctx.resources.displayMetrics.density).toInt()
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; layoutDirection = View.LAYOUT_DIRECTION_RTL
            setBackgroundColor(Color.parseColor("#F00A1F35")); setPadding(dp(24), dp(48), dp(24), dp(40))
            setOnClickListener { onTap() }
        }
        val gold = Color.parseColor("#E3C56B")
        fun tv(t: String, size: Float, color: Int, bold: Boolean = false, font: Int = 0) = TextView(ctx).apply {
            this.text = t; textSize = size; setTextColor(color); gravity = Gravity.CENTER
            if (font != 0) try { typeface = ctx.resources.getFont(font) } catch (e: Throwable) {}
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }
        // gold-ok: البسملة — الذهب مسموح فيها بالنص (§١٧)
        root.addView(tv("بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ", 24f, gold, font = R.font.kfgqpc_hafs))
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(dp(22), dp(26), dp(22), dp(26))
            background = GradientDrawable().apply { setColor(Color.parseColor("#1A3556")); cornerRadius = dp(22).toFloat(); setStroke(dp(2), gold) }
            layoutParams = LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(18); bottomMargin = dp(18) }
        }
        val n = text.length
        val sz = when { n < 30 -> 46f; n < 80 -> 38f; n < 160 -> 30f; n < 300 -> 25f; n < 450 -> 21f; else -> 18f }
        val ay = tv(text.ifBlank { "﴿ ﴾" }, sz, Color.parseColor("#FFF8E1"), font = R.font.kfgqpc_hafs).apply {
            setLineSpacing(0f, 1.35f); layoutParams = LinearLayout.LayoutParams(-1, 0, 1f)
        }
        card.addView(ay)
        root.addView(card)
        root.addView(tv("سورة " + QuranDb.SURA_NAMES[s - 1] + "  ﴿" + U.ayahNum(a) + "﴾", 22f, Color.parseColor("#FAF7F1"), true, R.font.amiri_bold))   // قرار ٦:٤٧م
        root.addView(tv("الختمة رقم " + U.digits("$count") + "\nالآية " + U.digits("${Khatma.indexOf(s, a)}") + " من " + U.digits("${Khatma.TOTAL}"), 13f, Color.parseColor("#B8C4D6")))
        root.addView(tv("اضغط الشاشة للإغلاق", 12f, Color.parseColor("#8FA0B8")).apply { setPadding(0, dp(10), 0, 0) })
        return root
    }

    /** يعرض النافذة فوق التطبيقات. يرجع false لو لم يكن الإذن ممنوحًا أو فشل العرض. */
    fun showOverlay(ctx: Context, s: Int, a: Int, text: String, count: Int): Boolean {
        if (!canOverlay(ctx)) return false
        return try {
            ui.post { try {
                dismiss(ctx)
                val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
                val lp = WindowManager.LayoutParams(-1, -1, type,
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                    PixelFormat.TRANSLUCENT)
                val v = build(ctx, s, a, text, count) { dismiss(ctx) }
                wm.addView(v, lp); overlay = v
                val r = Runnable { dismiss(ctx) }; hide = r; ui.postDelayed(r, Prefs(ctx).khatmaSecs * 1000L)
            } catch (e: Throwable) { CrashGuard.log(e) } }
            true
        } catch (e: Throwable) { CrashGuard.log(e); false }
    }

    fun dismiss(ctx: Context) {
        hide?.let { ui.removeCallbacks(it) }; hide = null
        val v = overlay ?: return; overlay = null
        try { (ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager).removeView(v) } catch (e: Throwable) {}
    }
}

/** الاحتياطي: شاشة البطاقة تُفتح بنية ملء الشاشة من الإشعار، وتغلق باللمس أو بعد ثوانٍ. */
class AyahCardActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        try {
            val s = intent.getIntExtra("s", 1).coerceIn(1, 114); val a = intent.getIntExtra("a", 1)
            val text = intent.getStringExtra("t") ?: ""; val c = intent.getIntExtra("c", 1)
            setContentView(AyahCard.build(this, s, a, text, c) { finish() })
            window.decorView.postDelayed({ if (!isFinishing) finish() }, Prefs(this).khatmaSecs * 1000L)
        } catch (e: Throwable) { CrashGuard.log(e); finish() }
    }
}
