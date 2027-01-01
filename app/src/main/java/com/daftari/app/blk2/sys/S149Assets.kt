package com.daftari.app.blk2.sys

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind

/**
 * SYS-149 — مدقق الأصول بضجيج.
 *
 * **الفحص حقيقي:** بيمشي على شجرة `assets/` الفعلية (AssetManager)، ويعدّ الملفات وحجمها،
 * ويحسب **«الضجيج»** = نسبة الملفات المشكوك فيها (فاضية، أو امتداد غير معروف)،
 * وبيرتّب الامتدادات بالأعداد.
 *
 * مفيش أرقام ثابتة: كل رقم مقروء من الأصول وقت الفتح.
 */
class S149Assets : Fragment() {

    // `db` و`sqlite3` كانوا بيتعدّوا «غير معروف» والتطبيق بيشحن `fts.db` و`quran.db` —
    // يعني الشاشة كانت بتقول للمستخدم إن التطبيق فيه ملفات مشكوك فيها وهو سليم.
    // ١ يناير ٢٠٢٧ — **`jsonl` كان بيتصنّف «مجهول»** (٦٤ ملف = كتب المكتبة والتفسير كلها)،
    // فمدقق الأصول كان بيقول ٧٠ امتداد مجهول وهو بيعدّ نص التطبيق الأساسي. `jsonl` نص
    // شرعي، زي `json` بالظبط. وضفنا `svg` و`json5` و`woff`/`woff2` لنفس السبب.
    private val known = setOf("json", "jsonl", "txt", "xml", "ttf", "otf", "woff", "woff2", "png", "jpg", "jpeg", "webp", "svg", "html", "css", "js", "md", "csv", "wav", "mp3", "ogg", "db", "sqlite3", "bin", "onnx")

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val sc = B2.screen(ctx, "مدقق الأصول", "عدّ وتصنيف ملفات assets")
        val col = sc.col

        val files = ArrayList<Pair<String, Long>>()
        try { walk(ctx, "", files) } catch (e: Throwable) { CrashGuard.log(e) }

        val byExt = HashMap<String, Int>()
        var empty = 0
        var totalBytes = 0L
        for ((path, size) in files) {
            totalBytes += size
            if (size == 0L) empty++
            val ext = path.substringAfterLast('.', "").lowercase()
            byExt[ext] = (byExt[ext] ?: 0) + 1
        }
        val unknown = byExt.filterKeys { it.isNotEmpty() && !known.contains(it) }.values.sum()
        val noise = if (files.isEmpty()) 0.0 else (empty + unknown).toDouble() / files.size

        val card = B2.card(ctx, 12, 14, 14)
        card.addView(B2.t(ctx, com.daftari.app.ArCount.count(files.size.toLong(), "ملف واحد", "ملفان", "ملفات", "ملفًا", com.daftari.app.U.arabicMode), 20f, B2.INK, bold = true, center = true).apply {
            layoutParams = android.widget.LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        card.addView(B2.t(ctx, "الضجيج " + com.daftari.app.U.digits(String.format("%.1f", noise * 100)) + "٪ · " + com.daftari.app.U.digits((totalBytes / 1024).toString()) + " ك.ب", 11f, B2.MUTED, center = true))
        card.addView(B2.progress(ctx, noise.toFloat(), 5))
        col.addView(card)

        col.addView(B2.section(ctx, "الحساب"))
        col.addView(B2.statRow(ctx, "ملفات فاضية", com.daftari.app.U.digits(empty.toString())))
        col.addView(B2.statRow(ctx, "امتدادات غير معروفة", com.daftari.app.U.digits(unknown.toString())))
        col.addView(B2.statRow(ctx, "الحجم الكلي", com.daftari.app.U.size(totalBytes)))

        col.addView(B2.section(ctx, "الامتدادات", onDark = true))
        if (byExt.isEmpty()) col.addView(B2.note(ctx, "مفيش أصول — أو المجلد مش موجود في الحزمة دي."))
        for ((ext, count) in byExt.entries.sortedByDescending { it.value }.take(12)) {
            col.addView(B2.row(ctx, GlyphKind.FILE, if (ext.isBlank()) "بلا امتداد" else "." + ext,
                com.daftari.app.U.digits(count.toString()) + " ملف", chip = if (ext.isNotEmpty() && !known.contains(ext)) "غير معروف" else null))
        }

        col.addView(B2.section(ctx, "أول 8 ملفات"))
        for ((path, size) in files.sortedByDescending { it.second }.take(8)) {
            col.addView(B2.row(ctx, GlyphKind.FILE, path, (if (size >= 1024L * 1024L) com.daftari.app.U.digits(String.format(java.util.Locale.ROOT, "%.1f", size / (1024.0 * 1024.0))) + " ميجا"
                 else com.daftari.app.U.digits((size / 1024L).coerceAtLeast(1L).toString()) + " كيلوبايت")))
        }
        col.addView(B2.note(ctx, "«الضجيج» تعريفه هنا: نسبة الملفات الفاضية أو ذات امتداد غير معروف لكل الملفات. تعريف قابل للتعديل لو عندك مقياس تاني."))
        return sc.root
    }

    /** مشي تكراري على assets. */
    private fun walk(ctx: android.content.Context, dir: String, out: MutableList<Pair<String, Long>>) {
        val list = ctx.assets.list(dir) ?: return
        for (name in list) {
            val path = if (dir.isBlank()) name else dir + "/" + name
            val children = ctx.assets.list(path)
            if (children != null && children.isNotEmpty()) {
                walk(ctx, path, out)
            } else {
                // الحجم من `openFd` — بيقرا الوصف بس، مش الملف. قبل كده كان بيقرا كل ملف
                // بايت ببايت عشان يعرف حجمه، وده على الـmain thread: مكتبة فيها مئات الميجا
                // كانت بتجمّد الشاشة. `openFd` مش متاح للملفات المضغوطة، فبنرجع للقراءة
                // بالتدريج في الحالة دي بس.
                val size = try {
                    ctx.assets.openFd(path).use { it.length }
                } catch (e: Throwable) {
                    try {
                        ctx.assets.open(path, android.content.res.AssetManager.ACCESS_STREAMING).use { input ->
                            val buf = ByteArray(64 * 1024)
                            var total = 0L
                            while (true) {
                                val n = input.read(buf)
                                if (n <= 0) break
                                total += n
                            }
                            total
                        }
                    } catch (e2: Throwable) { 0L }
                }
                out.add(path to size)
            }
        }
    }
}
