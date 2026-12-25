package com.daftari.app.blk2.sys

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.R
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind

/**
 * SYS-145 — الإشعارات المصمَّمة بإطار هندسي وخط العناوين.
 *
 * اللي بيتعمل فعلًا: **بيترسم إطار هندسي حقيقي** (نجمة ثمانية + حدود ذهبية) على Bitmap،
 * والعنوان بيتكتب بخط العناوين، والإطار ده هو اللي بيتحط كأيقونة كبيرة في الإشعار.
 *
 * اللي ناقص: نشر الإشعار نفسه محتاج قناة إشعارات وخدمة في المانيفست — بره نطاق الوحدة.
 */
class S145Notification : Fragment() {

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = SysStore(ctx)
        val sc = B2.screen(ctx, "إشعارات بإطار هندسي", "إطار مرسوم، مش صورة جاهزة")
        val col = sc.col

        val size = store.i("notif_frame_dp", 64)
        val title = store.s("notif_title", "دفتري")

        val preview = ImageView(ctx).apply {
            setImageBitmap(Frame.icon(ctx, title, size * 3))
            contentDescription = null
            layoutParams = LinearLayout.LayoutParams(B2.dp(ctx, size), B2.dp(ctx, size)).apply {
                gravity = android.view.Gravity.CENTER_HORIZONTAL
                topMargin = B2.dp(ctx, 10)
            }
        }
        col.addView(preview)

        col.addView(B2.section(ctx, "الإطار", onDark = true))
        for (dp in listOf(48, 64, 96)) {
            col.addView(// `dp` و`px` وحدات تخطيط — مش معلومة للمستخدم. المقاسات التلاتة بتتقال بالاسم.
                B2.row(ctx, GlyphKind.STAR, when (dp) { 48 -> "صغير"; 64 -> "متوسط"; else -> "كبير" },
                if (dp == size) "المختار" else "مقاس الأيقونة الكبيرة", chevron = true,
                onClick = {
                    store.setI("notif_frame_dp", dp)
                    recreate()
                }))
        }

        // عنوان الإشعار: المفتاح كان بيتقرا وما بيتكتبش، فالعنوان ثابت على «دفتري» للأبد.
        col.addView(B2.section(ctx, "عنوان الإشعار", onDark = true))
        val titleField = android.widget.EditText(ctx).apply {
            setText(title)
            hint = "العنوان"
            textSize = 12f
            setTextColor(B2.INK)
            background = B2.round(ctx, B2.CARD_IN, 8)
            setPadding(B2.dp(ctx, 10), B2.dp(ctx, 8), B2.dp(ctx, 10), B2.dp(ctx, 8))
            gravity = android.view.Gravity.END
        }
        col.addView(titleField)
        col.addView(B2.button(ctx, "احفظ العنوان").apply {
            layoutParams = android.widget.LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
            setOnClickListener {
                val t = titleField.text.toString().trim()
                if (t.isNotBlank()) {
                    store.set("notif_title", t.take(40))
                    recreate()
                }
            }
        })

        col.addView(B2.section(ctx, "الخط", onDark = true))
        col.addView(B2.t(ctx, "العنوان بيتكتب بخط العناوين (Amiri Bold) جوّه الإطار، ولونه ذهبي على خلفية كحلية.", 11f, B2.SUB).apply {
            setLineSpacing(0f, 1.5f)
        })
        col.addView(B2.statRow(ctx, "دقة الرسم", com.daftari.app.U.digits((size * 3).toString()) + "px"))
        col.addView(B2.statRow(ctx, "الصيغة", "ARGB_8888"))

        col.addView(B2.section(ctx, "اللي محتاج ربط"))
        col.addView(B2.t(ctx, "•  قناة إشعارات (NotificationChannel) في المانيفست.\n•  خدمة/مستقبل بيبني الإشعار ويحط الأيقونة الكبيرة.\n•  إطار الإشعار نفسه (RemoteViews) لو عايز خلفية هندسية كاملة — محتاج layout في res.", 11f, B2.SUB).apply {
            setLineSpacing(0f, 1.5f)
        })
        col.addView(B2.note(ctx, "الوحدة بترسم الإطار بدقة الجهاز فعلًا. نشر الإشعار نفسه مش متعمول، ومش هدّعي إنه شغال."))
        return sc.root
    }

    private fun recreate() {
        try { parentFragmentManager.beginTransaction().detach(this).attach(this).commit() } catch (e: Throwable) {}
    }
}

/** يرسم إطار الإشعار: نجمة ثمانية بحدود ذهبية والعنوان في النص. */
object Frame {

    fun icon(ctx: android.content.Context, title: String, px: Int): Bitmap {
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val gold = 0xFFC9A227.toInt()
        val bg = 0xFF0A1224.toInt()

        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bg; style = Paint.Style.FILL }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold; style = Paint.Style.STROKE; strokeWidth = px * 0.03f
        }
        canvas.drawCircle(px / 2f, px / 2f, px / 2f - px * 0.02f, fill)
        canvas.drawCircle(px / 2f, px / 2f, px / 2f - px * 0.05f, stroke)

        val path = Path()
        val cx = px / 2f
        val cy = px / 2f
        val rOuter = px * 0.36f
        val rInner = px * 0.24f
        for (i in 0 until 16) {
            val rr = if (i % 2 == 0) rOuter else rInner
            val a = Math.toRadians(i * 22.5 - 90.0)
            val x = cx + (rr * Math.cos(a)).toFloat()
            val y = cy + (rr * Math.sin(a)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        canvas.drawPath(path, stroke)

        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold
            textSize = px * 0.14f
            textAlign = Paint.Align.CENTER
            try { typeface = ctx.resources.getFont(R.font.amiri_bold) } catch (e: Throwable) {}
        }
        canvas.drawText(com.daftari.app.U.clipAtWord(title, 8).ifBlank { title.take(8) }, cx, cy + px * 0.05f, text)
        return bmp
    }
}
