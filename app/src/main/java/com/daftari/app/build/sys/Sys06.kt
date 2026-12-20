package com.daftari.app.build.sys

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * SYS-06 — أيقونات موحدة عالية الجودة.
 *
 * اللي كان: `DoorIcons` بيرسم ٨ أيقونات للأبواب وبس، فكل شاشة تانية كانت بتاخد
 * حرف أو إيموجي. اللي هنا: مجموعة واحدة ([SysBIcons]) بسماكة واحدة وشبكة واحدة،
 * مرسومة بالكود (مفيش صور ولا أصول) — فبتكبر وتصغر من غير ما تلمّع ولا تتقطّع،
 * وبتاخد لون الشاشة من نفس التوكن.
 *
 * الحد: `DoorIcons` فاضل زي ما هو للأبواب (مالكُه مش أنا). المجموعة دي للحاجات
 * التانية، وأي أيقونة جديدة بتتضاف بمعرّف في [SysBIcons.ids] ورسمة في `draw`.
 */
object SysBIcons {

    val ids: List<String> = listOf(
        "today", "worship", "quran", "knowledge", "dhikr", "seasons",
        "money", "family", "life", "system", "search", "settings",
        "bell", "book", "clock", "qibla", "moon", "star",
        "mosque", "heart", "check", "alert", "share", "list"
    )

    private val doorIds = listOf(
        "today", "worship", "quran", "knowledge", "dhikr",
        "seasons", "money", "family", "life", "system"
    )

    fun label(id: String): String = when (id) {
        "today" -> "اليوم"
        "worship" -> "العبادة"
        "quran" -> "القرآن"
        "knowledge" -> "العلم"
        "dhikr" -> "الأذكار"
        "seasons" -> "المواسم"
        "money" -> "المال"
        "family" -> "الأسرة"
        "life" -> "الحياة"
        "system" -> "النظام"
        "search" -> "بحث"
        "settings" -> "إعدادات"
        "bell" -> "تنبيه"
        "book" -> "كتاب"
        "clock" -> "وقت"
        "qibla" -> "قبلة"
        "moon" -> "هلال"
        "star" -> "نجمة"
        "mosque" -> "مسجد"
        "heart" -> "قلب"
        "check" -> "تمّ"
        "alert" -> "تحذير"
        "share" -> "مشاركة"
        "list" -> "قائمة"
        else -> id
    }

    fun group(id: String): String = if (doorIds.contains(id)) "أبواب" else "واجهة"

    /** رسمة واحدة لكل معرّف — كلها على شبكة [cx,cy,r] ونفس الـPaint. */
    fun draw(cv: Canvas, id: String, cx: Float, cy: Float, r: Float, p: Paint) {
        p.style = Paint.Style.STROKE
        when (id) {
            "today" -> {
                cv.drawRoundRect(cx - r * 0.85f, cy - r * 0.7f, cx + r * 0.85f, cy + r * 0.85f, r * 0.25f, r * 0.25f, p)
                cv.drawLine(cx - r * 0.85f, cy - r * 0.25f, cx + r * 0.85f, cy - r * 0.25f, p)
                cv.drawLine(cx - r * 0.45f, cy - r * 0.95f, cx - r * 0.45f, cy - r * 0.5f, p)
                cv.drawLine(cx + r * 0.45f, cy - r * 0.95f, cx + r * 0.45f, cy - r * 0.5f, p)
                p.style = Paint.Style.FILL
                cv.drawCircle(cx - r * 0.35f, cy + r * 0.25f, r * 0.12f, p)
                cv.drawCircle(cx + r * 0.35f, cy + r * 0.25f, r * 0.12f, p)
                cv.drawCircle(cx, cy + r * 0.6f, r * 0.12f, p)
                p.style = Paint.Style.STROKE
            }
            "worship" -> {
                val path = Path()
                path.moveTo(cx - r * 0.72f, cy + r * 0.8f)
                path.lineTo(cx - r * 0.72f, cy - r * 0.1f)
                path.quadTo(cx - r * 0.72f, cy - r * 0.95f, cx, cy - r * 0.95f)
                path.quadTo(cx + r * 0.72f, cy - r * 0.95f, cx + r * 0.72f, cy - r * 0.1f)
                path.lineTo(cx + r * 0.72f, cy + r * 0.8f)
                cv.drawPath(path, p)
                cv.drawLine(cx - r * 0.95f, cy + r * 0.8f, cx + r * 0.95f, cy + r * 0.8f, p)
            }
            "quran" -> {
                val path = Path()
                path.moveTo(cx, cy - r * 0.3f)
                path.quadTo(cx - r * 0.5f, cy - r * 0.65f, cx - r * 0.95f, cy - r * 0.3f)
                path.lineTo(cx - r * 0.95f, cy + r * 0.5f)
                path.quadTo(cx - r * 0.5f, cy + r * 0.2f, cx, cy + r * 0.5f)
                path.quadTo(cx + r * 0.5f, cy + r * 0.2f, cx + r * 0.95f, cy + r * 0.5f)
                path.lineTo(cx + r * 0.95f, cy - r * 0.3f)
                path.quadTo(cx + r * 0.5f, cy - r * 0.65f, cx, cy - r * 0.3f)
                cv.drawPath(path, p)
            }
            "knowledge" -> {
                cv.drawRoundRect(cx - r * 0.85f, cy - r * 0.8f, cx + r * 0.3f, cy + r * 0.8f, r * 0.15f, r * 0.15f, p)
                cv.drawLine(cx - r * 0.6f, cy - r * 0.35f, cx + r * 0.05f, cy - r * 0.35f, p)
                cv.drawLine(cx - r * 0.6f, cy + r * 0.05f, cx + r * 0.05f, cy + r * 0.05f, p)
                val pen = Path()
                pen.moveTo(cx + r * 0.5f, cy + r * 0.6f)
                pen.lineTo(cx + r * 0.95f, cy - r * 0.65f)
                pen.lineTo(cx + r * 0.58f, cy - r * 0.35f)
                pen.close()
                cv.drawPath(pen, p)
            }
            "dhikr" -> {
                p.style = Paint.Style.FILL
                for (i in 0 until 9) {
                    val a = PI * 2.0 * i / 9.0
                    cv.drawCircle(cx + (r * 0.72f * cos(a)).toFloat(), cy + (r * 0.72f * sin(a)).toFloat(), r * 0.15f, p)
                }
                p.style = Paint.Style.STROKE
            }
            "seasons" -> {
                cv.drawCircle(cx, cy, r * 0.42f, p)
                for (i in 0 until 8) {
                    val a = PI * i / 4.0
                    cv.drawLine(
                        cx + (r * 0.62f * cos(a)).toFloat(), cy + (r * 0.62f * sin(a)).toFloat(),
                        cx + (r * 0.95f * cos(a)).toFloat(), cy + (r * 0.95f * sin(a)).toFloat(), p
                    )
                }
            }
            "money" -> {
                cv.drawCircle(cx, cy, r * 0.82f, p)
                cv.drawLine(cx, cy - r * 0.45f, cx, cy + r * 0.45f, p)
                cv.drawLine(cx - r * 0.3f, cy - r * 0.1f, cx + r * 0.3f, cy - r * 0.1f, p)
            }
            "family" -> {
                p.style = Paint.Style.FILL
                cv.drawCircle(cx, cy - r * 0.42f, r * 0.24f, p)
                cv.drawCircle(cx - r * 0.55f, cy + r * 0.3f, r * 0.19f, p)
                cv.drawCircle(cx + r * 0.55f, cy + r * 0.3f, r * 0.19f, p)
                p.style = Paint.Style.STROKE
                cv.drawLine(cx - r * 0.9f, cy + r * 0.85f, cx + r * 0.9f, cy + r * 0.85f, p)
            }
            "life" -> {
                val path = Path()
                path.moveTo(cx - r * 0.7f, cy + r * 0.8f)
                path.quadTo(cx - r * 0.95f, cy - r * 0.5f, cx + r * 0.8f, cy - r * 0.85f)
                path.quadTo(cx + r * 0.5f, cy + r * 0.55f, cx - r * 0.7f, cy + r * 0.8f)
                cv.drawPath(path, p)
                cv.drawLine(cx - r * 0.55f, cy + r * 0.7f, cx + r * 0.45f, cy - r * 0.45f, p)
            }
            "system" -> {
                cv.drawCircle(cx, cy, r * 0.45f, p)
                for (i in 0 until 8) {
                    val a = PI * i / 4.0
                    cv.drawLine(
                        cx + (r * 0.65f * cos(a)).toFloat(), cy + (r * 0.65f * sin(a)).toFloat(),
                        cx + (r * 0.95f * cos(a)).toFloat(), cy + (r * 0.95f * sin(a)).toFloat(), p
                    )
                }
            }
            "search" -> {
                cv.drawCircle(cx - r * 0.15f, cy - r * 0.15f, r * 0.6f, p)
                cv.drawLine(cx + r * 0.3f, cy + r * 0.3f, cx + r * 0.9f, cy + r * 0.9f, p)
            }
            "settings" -> {
                for (i in 0 until 3) {
                    val y = cy - r * 0.6f + i * r * 0.6f
                    cv.drawLine(cx - r * 0.9f, y, cx + r * 0.9f, y, p)
                    p.style = Paint.Style.FILL
                    cv.drawCircle(cx - r * 0.4f + i * r * 0.4f, y, r * 0.16f, p)
                    p.style = Paint.Style.STROKE
                }
            }
            "bell" -> {
                val path = Path()
                path.moveTo(cx - r * 0.55f, cy + r * 0.35f)
                path.lineTo(cx - r * 0.35f, cy - r * 0.3f)
                path.quadTo(cx, cy - r * 0.95f, cx + r * 0.35f, cy - r * 0.3f)
                path.lineTo(cx + r * 0.55f, cy + r * 0.35f)
                path.close()
                cv.drawPath(path, p)
                cv.drawLine(cx - r * 0.8f, cy + r * 0.4f, cx + r * 0.8f, cy + r * 0.4f, p)
                p.style = Paint.Style.FILL
                cv.drawCircle(cx, cy + r * 0.68f, r * 0.11f, p)
                p.style = Paint.Style.STROKE
            }
            "book" -> {
                cv.drawRoundRect(cx - r * 0.65f, cy - r * 0.85f, cx + r * 0.75f, cy + r * 0.85f, r * 0.12f, r * 0.12f, p)
                cv.drawLine(cx - r * 0.4f, cy - r * 0.85f, cx - r * 0.4f, cy + r * 0.85f, p)
                cv.drawLine(cx - r * 0.15f, cy - r * 0.3f, cx + r * 0.45f, cy - r * 0.3f, p)
            }
            "clock" -> {
                cv.drawCircle(cx, cy, r * 0.85f, p)
                cv.drawLine(cx, cy, cx, cy - r * 0.5f, p)
                cv.drawLine(cx, cy, cx + r * 0.42f, cy + r * 0.2f, p)
            }
            "qibla" -> {
                cv.drawCircle(cx, cy, r * 0.85f, p)
                p.style = Paint.Style.FILL
                val needle = Path()
                needle.moveTo(cx, cy - r * 0.62f)
                needle.lineTo(cx - r * 0.2f, cy + r * 0.2f)
                needle.lineTo(cx + r * 0.2f, cy + r * 0.2f)
                needle.close()
                cv.drawPath(needle, p)
                p.style = Paint.Style.STROKE
            }
            "moon" -> cv.drawArc(RectF(cx - r * 0.9f, cy - r * 0.9f, cx + r * 0.9f, cy + r * 0.9f), 55f, 250f, false, p)
            "star" -> {
                val path = Path()
                for (i in 0 until 10) {
                    val rad = if (i % 2 == 0) r * 0.95f else r * 0.4f
                    val a = -PI / 2.0 + PI * i / 5.0
                    val x = cx + (rad * cos(a)).toFloat()
                    val y = cy + (rad * sin(a)).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                cv.drawPath(path, p)
            }
            "mosque" -> {
                val dome = Path()
                dome.moveTo(cx - r * 0.55f, cy + r * 0.15f)
                dome.quadTo(cx, cy - r * 0.95f, cx + r * 0.55f, cy + r * 0.15f)
                cv.drawPath(dome, p)
                cv.drawLine(cx - r * 0.85f, cy + r * 0.15f, cx + r * 0.85f, cy + r * 0.15f, p)
                cv.drawLine(cx - r * 0.85f, cy + r * 0.15f, cx - r * 0.85f, cy + r * 0.85f, p)
                cv.drawLine(cx + r * 0.85f, cy + r * 0.15f, cx + r * 0.85f, cy + r * 0.85f, p)
                cv.drawLine(cx - r * 0.95f, cy + r * 0.85f, cx + r * 0.95f, cy + r * 0.85f, p)
            }
            "heart" -> {
                val path = Path()
                path.moveTo(cx, cy + r * 0.75f)
                path.cubicTo(cx - r * 1.05f, cy + r * 0.05f, cx - r * 0.55f, cy - r * 0.85f, cx, cy - r * 0.22f)
                path.cubicTo(cx + r * 0.55f, cy - r * 0.85f, cx + r * 1.05f, cy + r * 0.05f, cx, cy + r * 0.75f)
                path.close()
                cv.drawPath(path, p)
            }
            "check" -> {
                val path = Path()
                path.moveTo(cx - r * 0.8f, cy + r * 0.05f)
                path.lineTo(cx - r * 0.2f, cy + r * 0.6f)
                path.lineTo(cx + r * 0.8f, cy - r * 0.6f)
                cv.drawPath(path, p)
            }
            "alert" -> {
                val path = Path()
                path.moveTo(cx, cy - r * 0.9f)
                path.lineTo(cx + r * 0.95f, cy + r * 0.8f)
                path.lineTo(cx - r * 0.95f, cy + r * 0.8f)
                path.close()
                cv.drawPath(path, p)
                cv.drawLine(cx, cy - r * 0.25f, cx, cy + r * 0.3f, p)
                p.style = Paint.Style.FILL
                cv.drawCircle(cx, cy + r * 0.55f, r * 0.1f, p)
                p.style = Paint.Style.STROKE
            }
            "share" -> {
                p.style = Paint.Style.FILL
                cv.drawCircle(cx + r * 0.55f, cy - r * 0.6f, r * 0.18f, p)
                cv.drawCircle(cx + r * 0.55f, cy + r * 0.6f, r * 0.18f, p)
                cv.drawCircle(cx - r * 0.6f, cy, r * 0.18f, p)
                p.style = Paint.Style.STROKE
                cv.drawLine(cx - r * 0.45f, cy - r * 0.08f, cx + r * 0.4f, cy - r * 0.5f, p)
                cv.drawLine(cx - r * 0.45f, cy + r * 0.08f, cx + r * 0.4f, cy + r * 0.5f, p)
            }
            "list" -> {
                for (i in 0 until 3) {
                    val y = cy - r * 0.55f + i * r * 0.55f
                    p.style = Paint.Style.FILL
                    cv.drawCircle(cx - r * 0.75f, y, r * 0.12f, p)
                    p.style = Paint.Style.STROKE
                    cv.drawLine(cx - r * 0.45f, y, cx + r * 0.85f, y, p)
                }
            }
            else -> cv.drawCircle(cx, cy, r * 0.8f, p)
        }
    }
}

/** أيقونة واحدة على شبكة ثابتة — الحجم من الـLayoutParams، والسماكة من الإعداد. */
class SysBIconView(c: Context, private val id: String, private val color: Int, private val strokeDp: Float) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    override fun onDraw(canvas: Canvas) {
        if (width <= 0 || height <= 0) return
        p.color = color
        p.strokeWidth = B4.dp(context, strokeDp.toInt().coerceAtLeast(1)).toFloat()
        val cx = width / 2f
        val cy = height / 2f
        val r = (if (width < height) width else height) / 2f * 0.78f
        SysBIcons.draw(canvas, id, cx, cy, r, p)
    }
}

class Sys06 : Fragment() {

    private lateinit var col: LinearLayout
    private var px = 40
    private var stroke = 2

    private fun cell(c: Context, id: String): View {
        val v = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { topMargin = B4.dp(c, 8) }
        }
        v.addView(SysBIconView(c, id, B4.ink(c, B4.Pal.NEW), stroke.toFloat()), LinearLayout.LayoutParams(B4.dp(c, px), B4.dp(c, px)))
        v.addView(B4.text(c, SysBIcons.label(id), 10f, B4.muted(c, B4.Pal.NEW)).apply {
            gravity = Gravity.CENTER; setPadding(0, B4.dp(c, 4), 0, 0)
        })
        return v
    }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()

        val s = S.section(c, col, "المقاس والسماكة", "أيقونة واحدة تكبر من غير ما تتقطّع", "◈")
        s.addView(S.seg(c, listOf("32", "40", "48", "64"), when (px) { 32 -> 0; 40 -> 1; 48 -> 2; else -> 3 }) { i ->
            px = listOf(32, 40, 48, 64)[i]; reload()
        })
        val thick = S.seg(c, listOf("رفيع", "عادي", "سميك"), stroke - 1) { i -> stroke = i + 1; reload() }
        thick.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) }
        s.addView(thick)
        SB.kv(c, s, "عدد الأيقونات", SB.n(c, SysBIcons.ids.size.toLong()))
        SB.kv(c, s, "المقاس الحالي", SB.n(c, px.toLong()) + " dp", B4.gold(c))
        SB.kv(c, s, "السماكة", SB.n(c, stroke.toLong()) + " dp")

        val doors = SysBIcons.ids.filter { SysBIcons.group(it) == "أبواب" }
        val ui = SysBIcons.ids.filter { SysBIcons.group(it) != "أبواب" }

        val doorsSub = SB.n(c, doors.size.toLong()) + " أيقونة"
        val d1 = S.section(c, col, "أيقونات الأبواب", doorsSub, "◧")
        var row = B4.hrow(c)
        var i = 0
        doors.forEach { id ->
            row.addView(cell(c, id)); i++
            if (i % 4 == 0) { d1.addView(row); row = B4.hrow(c) }
        }
        if (i % 4 != 0) d1.addView(row)

        val uiSub = SB.n(c, ui.size.toLong()) + " أيقونة"
        val d2 = S.section(c, col, "أيقونات الواجهة", uiSub, "◨")
        row = B4.hrow(c); i = 0
        ui.forEach { id ->
            row.addView(cell(c, id)); i++
            if (i % 4 == 0) { d2.addView(row); row = B4.hrow(c) }
        }
        if (i % 4 != 0) d2.addView(row)

        val api = S.section(c, col, "الاستخدام", "سطر واحد في أي شاشة", "⌘")
        S.note(c, api, "الشاشة بتبني أيقونة بـ SysBIconView(context, \"qibla\", لون, سماكة) — أو بترسمها بنفسها بـ SysBIcons.draw(canvas, …) لو عندها Canvas. مفيش ملف صورة، فمفيش مقاسات ناقصة.")
        S.note(c, api, "أيقونات الأبواب الأصلية (DoorIcons) زي ما هي — المجموعة دي بتغطي باقي التطبيق.")
        B4.footer(c, col, "24 أيقونة على شبكة واحدة")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "مجموعة الأيقونات", "24 أيقونة موحّدة، مرسومة بالكود")
        col = c0; reload(); return sv
    }
}
