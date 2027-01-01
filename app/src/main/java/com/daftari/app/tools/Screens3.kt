package com.daftari.app.tools

import com.daftari.app.ui.design.ScopedPalette

import com.daftari.app.ui.design.AppColors
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.daftari.app.CrashGuard
import com.daftari.app.R
import com.daftari.app.U
import com.daftari.app.data.AppDb
import com.daftari.app.data.PrayerState
import com.daftari.app.data.Prefs
import com.daftari.app.prayer.AdhanReceiver
import com.daftari.app.prayer.AdhanScheduler
import com.daftari.app.prayer.PrayerEngine
import com.daftari.app.prayer.PrayerPlus
import com.daftari.app.ui.design.Ui
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.LocalDate
import java.util.Date

/** قواعد «ماذا أفعل الآن»: كلها قواعد وقت ثابتة بلا ذكاء اصطناعي. */
object WhatNow {
    data class Item(val title: String, val detail: String, val prayer: String? = null)
    data class Out(val phase: String, val items: List<Item>)
    private fun hm(d: Date): String { val c = java.util.Calendar.getInstance(); c.time = d; return U.time12(c.get(java.util.Calendar.HOUR_OF_DAY), c.get(java.util.Calendar.MINUTE)) }
    /**
     * أرقام العدّاد بتمشي على إعداد المستخدم: الافتراضي غربي (قرار المستخدم 10 ديسمبر 2026:
     * «الأرقام تبقى 11:42 و1448 … مش ١١:٤٢»)، ولو فعّل «أرقام عربية» بترجع هندية.
     */
    private fun arNum(n: Long): String = com.daftari.app.U.digits(n.toString())
    private fun unitAr(n: Long, one: String, two: String, few: String, many: String): String = when {
        n == 1L -> one; n == 2L -> two; n in 3..10 -> arNum(n) + " " + few; else -> arNum(n) + " " + many }
    /**
     * ١٥ ديسمبر ٢٠٢٦: **المثنى هنا مجرور دايمًا** — `leftAr` بيتنادى بعد «بعد» في كل
     * مواضعه التلاتة (`بعد left(...)`)، و«بعد» بتجرّ اللي بعدها. فالصح «ساعتين» و«دقيقتين»،
     * مش «ساعتان» و«دقيقتان». الصيغة المرفوعة سايبها في `unitAr` لأي استعمال تاني كفاعل.
     */
    fun leftAr(ms: Long): String { val m = ms / 60000; if (m < 1) return "أقل من دقيقة"
        if (m < 60) return unitAr(m, "دقيقة", "دقيقتين", "دقائق", "دقيقة")
        val h = m / 60; val r = m % 60
        if (r >= 55) return unitAr(h + 1, "ساعة", "ساعتين", "ساعات", "ساعة")
        val hs = unitAr(h, "ساعة", "ساعتين", "ساعات", "ساعة")
        return if (r == 0L) hs else hs + " و" + unitAr(r, "دقيقة واحدة", "دقيقتين", "دقائق", "دقيقة") }
    private fun left(ms: Long): String = leftAr(ms)

    fun compute(t: Map<String, Date>, yMaghrib: Date, tomorrowFajr: Date, now: Date, friday: Boolean): Out? {
        val fajr = t["الفجر"] ?: return null; val sun = t["الشروق"] ?: return null; val dhuhr = t["الظهر"] ?: return null; val asr = t["العصر"] ?: return null; val mag = t["المغرب"] ?: return null; val isha = t["العشاء"] ?: return null
        val n = now.time; val out = ArrayList<Item>()
        val cur: Triple<String, Date, String>? = when {
            n < fajr.time -> Triple("العشاء", fajr, "night")
            n < sun.time -> Triple("الفجر", sun, "fajr")
            n < dhuhr.time -> null
            n < asr.time -> Triple("الظهر", asr, "")
            n < mag.time -> Triple("العصر", mag, "")
            n < isha.time -> Triple("المغرب", isha, "")
            else -> Triple("العشاء", tomorrowFajr, "night")
        }
        val phase = when { n < fajr.time -> "night"; n < sun.time -> "dawn"; n < dhuhr.time -> "morning"; n < asr.time -> "noon"; n < mag.time -> "afternoon"; n < isha.time -> "sunset"; else -> "night" }
        if (cur != null) out.add(Item("الصلاة الحاضرة: " + cur.first, "ينتهي وقتها (إلى " + (if (cur.third == "night" || cur.first == "الفجر") (if (cur.first == "الفجر") "الشروق" else "الفجر") else "الصلاة التالية") + ") بعد " + left(cur.second.time - n) + ". إن صلّيتها فعلّمها.", cur.first))
        else out.add(Item("لا صلاة مفروضة الآن", "بين الشروق والظهر. الظهر الساعة " + hm(dhuhr) + ".", null))
        val next = listOf("الفجر" to fajr, "الظهر" to dhuhr, "العصر" to asr, "المغرب" to mag, "العشاء" to isha).firstOrNull { it.second.time > n } ?: ("الفجر" to tomorrowFajr)
        out.add(Item("الصلاة التالية: " + next.first, "الساعة " + hm(next.second) + "، بعد " + left(next.second.time - n)))
        if (n >= fajr.time && n < dhuhr.time) out.add(Item("وقت أذكار الصباح", "من أذكار التطبيق (حصن المسلم)."))
        if (n >= asr.time && n < isha.time) out.add(Item("وقت أذكار المساء", "من أذكار التطبيق (حصن المسلم)."))
        val duhaStart = sun.time + 20 * 60_000L; val duhaEnd = dhuhr.time - 10 * 60_000L
        if (n in duhaStart until duhaEnd) out.add(Item("وقت الضحى", "تقريبًا من " + hm(Date(duhaStart)) + " إلى " + hm(Date(duhaEnd)) + " (التحديد تقريبي: بعد الشروق بنحو 20 دقيقة)."))
        val night = if (n < fajr.time) fajr.time - yMaghrib.time else tomorrowFajr.time - mag.time
        val nf = if (n < fajr.time) fajr else tomorrowFajr
        val third = nf.time - night / 3
        if (n in third until nf.time) out.add(Item("الثلث الأخير من الليل", "من " + hm(Date(third)) + " إلى الفجر (يُحسب الليل من المغرب إلى الفجر)."))
        // **«بعد المغرب» الرقم ده بكرة، والقارئ مش عارف.** كان بيقول «الثلث الأخير يبدأ الساعة ٠١:٠٧»
        // بلا نهاردة/بكرة، فالرقم بيبان كأنه الليلة. بعد المغرب بنقول «ليلة بكرة» صريح.
        else if (n >= mag.time) out.add(Item("الثلث الأخير من ليلة بكرة يبدأ الساعة " + hm(Date(third)), "بعد " + left(third - n)))
        else if (n < fajr.time) out.add(Item("الثلث الأخير من الليلة يبدأ الساعة " + hm(Date(third)), "بعد " + left(third - n)))
        if (friday) out.add(Item("اليوم الجمعة", "تذكير بسورة الكهف والصلاة على النبي ﷺ والتبكير. المصادر في شاشة تذكيرات الصلاة."))
        return Out(phase, out)
    }
    fun sky(phase: String): IntArray = when (phase) {
        "dawn" -> intArrayOf(AppColors.c_3b4a7a, AppColors.c_e8a87c); "morning" -> intArrayOf(AppColors.c_5aa7da, AppColors.c_f3e3b0)
        "noon" -> intArrayOf(AppColors.c_3f8fcb, AppColors.c_bfe3f5); "afternoon" -> intArrayOf(AppColors.c_d9954b, AppColors.c_f2d6a0)
        "sunset" -> intArrayOf(AppColors.c_5e3a63, AppColors.c_e07a4f); else -> intArrayOf(AppColors.c_0b1b3a, AppColors.c_24446e)
    }
}

class WhatNowScreen : ToolScreen() {
    override val screenTitle = "ماذا أفعل الآن؟"
    override fun render(ctx: Context, col: LinearLayout) {
        val prefs = Prefs(ctx); val today = LocalDate.now(); val now = Date()
        val t = PrayerEngine.timesFor(prefs, today)
        val adj = t.mapValues { (k, v) -> PrayerEngine.dateWithOffset(prefs, k, v).let { if (k == "الشروق") v else it } }
        val y = PrayerEngine.timesFor(prefs, today.minusDays(1))["المغرب"]!!
        val tf = PrayerEngine.timesFor(prefs, today.plusDays(1))["الفجر"]!!
        val r = WhatNow.compute(adj, y, tf, now, today.dayOfWeek == java.time.DayOfWeek.FRIDAY) ?: run { col.addView(Ui.muted(ctx, "تعذّر حساب الوقت — مواقيت النهارده مش مكتملة في الموقع ده.")); return }
        val sky = TextView(ctx).apply { text = PrayerEngine.cityLabel(prefs) + "   " + U.digits(String.format(java.util.Locale.ROOT, "%02d:%02d", java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY), java.util.Calendar.getInstance().get(java.util.Calendar.MINUTE))) + "\n" + U.hijri(today, false)
            textSize = 20f; setTextColor(ScopedPalette.CREAM); gravity = Gravity.CENTER; setPadding(T.dp(ctx, 16), T.dp(ctx, 28), T.dp(ctx, 16), T.dp(ctx, 28)); setShadowLayer(4f, 0f, 2f, 0x66000000)
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, ScopedPalette.sky(r.phase)).apply { cornerRadius = T.dp(ctx, 18).toFloat() } }
        col.addView(sky, LinearLayout.LayoutParams(-1, -2).apply { topMargin = T.dp(ctx, 10) })
        col.addView(Ui.muted(ctx, "قواعد وقت ثابتة محسوبة من مواقيت الصلاة في التطبيق، وليست ذكاءً اصطناعيًا."))
        r.items.forEach { it0 ->
            val c = Ui.card(ctx, it0.prayer != null); c.addView(Ui.heading(ctx, it0.title)); c.addView(Ui.body(ctx, it0.detail, 14f))
            if (it0.prayer != null) c.addView(ScopedPalette.uiButton(ctx, "صلّيتها") {
                viewLifecycleOwner.lifecycleScope.launch { try {
                    // Room بيمنع أي وصول لقاعدة البيانات من الخيط الرئيسي، فالكتابة تروح IO.
                    withContext(Dispatchers.IO) { AppDb.get(ctx).dao().savePrayerState(PrayerState(today.toString(), it0.prayer, true, "")) }
                    T.logAction(ctx, "prayer_done"); T.toast(ctx, "سُجّلت ${it0.prayer}") } catch (e: Throwable) { CrashGuard.log(e) } } })
            col.addView(c)
        }
    }
}

/** رسم صور التقرير والبطاقات: زخرفة هندسية بلا أي صورة ذات روح. */
object ReportImage {
    fun base(ctx: Context, w: Int, h: Int, scoped: Boolean = false): Pair<Bitmap, Canvas> {
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(0f, 0f, 0f, h.toFloat(), if (scoped) intArrayOf(ScopedPalette.EMERALD, ScopedPalette.EMERALD) else intArrayOf(AppColors.c_0f5c47, AppColors.c_0a3b31), null, Shader.TileMode.CLAMP) }
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        val star = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (scoped) ScopedPalette.NAVY else 0x14FFFFFF; style = Paint.Style.STROKE; strokeWidth = 2f }
        val step = 140
        var y = 0; while (y < h + step) { var x = 0; while (x < w + step) { star(c, x.toFloat(), y.toFloat(), 56f, star); x += step }; y += step }
        val fr = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AppColors.c_c9a227; style = Paint.Style.STROKE; strokeWidth = 6f }
        c.drawRoundRect(RectF(28f, 28f, w - 28f, h - 28f), 36f, 36f, fr)
        return b to c
    }
    private fun star(c: Canvas, cx: Float, cy: Float, r: Float, p: Paint) {
        for (k in 0 until 2) { val path = Path(); for (i in 0 until 4) { val a = Math.toRadians((i * 90 + k * 45).toDouble()); val x = cx + r * Math.cos(a).toFloat(); val y = cy + r * Math.sin(a).toFloat(); if (i == 0) path.moveTo(x, y) else path.lineTo(x, y) }; path.close(); c.drawPath(path, p) }
    }
    private fun paint(ctx: Context, size: Float, color: Int, bold: Boolean, align: Paint.Align) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color; textSize = size; textAlign = align
        try { typeface = ctx.resources.getFont(if (bold) R.font.amiri_bold else R.font.cairo_bold) } catch (e: Throwable) {}
    }
    fun report(ctx: Context, title: String, sub: String, rows: List<Triple<String, String, String>>, scoped: Boolean = false): Bitmap {
        val h = 330 + rows.size * 120 + 120
        val (b, c) = base(ctx, 1080, h, scoped)
        val lit = if (scoped) ScopedPalette.CREAM else Color.WHITE
        val gold = if (scoped) ScopedPalette.GOLD else AppColors.c_f3d77a
        c.drawText(title, 540f, 150f, paint(ctx, 72f, gold, true, Paint.Align.CENTER))
        c.drawText(sub, 540f, 220f, paint(ctx, 36f, lit, false, Paint.Align.CENTER))
        var y = 320f
        val lab = paint(ctx, 44f, lit, false, Paint.Align.RIGHT); val num = paint(ctx, 48f, gold, true, Paint.Align.LEFT); val cmp = paint(ctx, 34f, if (scoped) lit else 0xCCFFFFFF.toInt(), false, Paint.Align.CENTER)
        rows.forEach { (l, v, d) -> c.drawText(l, 1000f, y, lab); c.drawText(v, 90f, y, num); c.drawText(d, 540f, y, cmp)
            c.drawLine(80f, y + 36, 1000f, y + 36, Paint().apply { color = if (scoped) ScopedPalette.NAVY else 0x33FFFFFF; strokeWidth = 2f }); y += 120f }
        c.drawText("دفتري", 540f, h - 70f, paint(ctx, 36f, if (scoped) lit else 0xAAFFFFFF.toInt(), false, Paint.Align.CENTER))
        return b
    }
    fun card(ctx: Context, text: String, sub: String): Bitmap {
        val (b, c) = base(ctx, 1080, 1080)
        val p = paint(ctx, 110f, AppColors.c_f3d77a, true, Paint.Align.CENTER)
        val lines = wrap(text, p, 900f); var y = 540f - (lines.size - 1) * 75f
        lines.forEach { c.drawText(it, 540f, y, p); y += 150f }
        if (sub.isNotBlank()) c.drawText(sub, 540f, 900f, paint(ctx, 48f, Color.WHITE, false, Paint.Align.CENTER))
        return b
    }
    private fun wrap(t: String, p: Paint, w: Float): List<String> {
        val out = ArrayList<String>(); var cur = ""
        for (word in t.split(" ")) { val tr = if (cur.isEmpty()) word else "$cur $word"; if (p.measureText(tr) > w && cur.isNotEmpty()) { out.add(cur); cur = word } else cur = tr }
        if (cur.isNotEmpty()) out.add(cur); return out
    }
}

/**
 * ٣١ ديسمبر ٢٠٢٦ — مشاركة صورة من غير منتقي ملفات: الملف بيتكتب في `cache/shares/`
 * (اللي `res/xml/file_paths.xml` بيفتحه) وبيتفتح شيت المشاركة. نفس مسار `QrScreen`.
 */
internal fun shareBmp(ctx: android.content.Context, bmp: android.graphics.Bitmap?, prefix: String) {
    if (bmp == null) { T.toast(ctx, "مفيش صورة لسه"); return }
    try {
        val dir = java.io.File(ctx.cacheDir, "shares").apply { mkdirs() }
        val out = java.io.File(dir, prefix + System.currentTimeMillis() + ".png")
        out.outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", out)
        val i = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "image/png"; putExtra(android.content.Intent.EXTRA_STREAM, uri)
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(android.content.Intent.createChooser(i, "شارك"))
    } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e); T.toast(ctx, "تعذّرت المشاركة") }
}

/**
 * ٣١ ديسمبر ٢٠٢٦ — **«حفظ كصورة» ما بيفتحش منتقي ملفات النظام.**
 *
 * لقطة الجهاز (`run3_6`): الزرار كان بيفتح شيت «Downloads» بتاع أندرويد والمستخدم بيطلع
 * بره التطبيق ومش مضمون يرجع. بقى بيكتب في **التنزيلات** عن طريق `MediaStore`
 * (API 29+، مفيش صلاحية مطلوبة) و**يفضل على نفس الشاشة** ويقول اسم الملف.
 */
private fun savePng(ctx: Context, bmp: Bitmap?, base: String): String? {
    if (bmp == null) return null
    val name = base + ".png"
    return try {
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            val r = ctx.contentResolver
            val col = android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI
            val cv = android.content.ContentValues().apply {
                put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "image/png")
                put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS)
                put(android.provider.MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = r.insert(col, cv) ?: return null
            val wrote = try {
                r.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } != null
            } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e); false }
            cv.clear(); cv.put(android.provider.MediaStore.MediaColumns.IS_PENDING, 0); r.update(uri, cv, null, null)
            if (wrote) name else null
        } else {
            val dir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
            dir?.mkdirs()
            java.io.File(dir, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            name
        }
    } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e); null }
}

class WeeklyScreen : ToolScreen() {
    override val screenTitle = "تقرير أسبوعي"
    private var bmp: Bitmap? = null
    data class Row(val label: String, val now: Int, val prev: Int, val of: String = "")
    override fun render(ctx: Context, col: LinearLayout) {
        col.addView(Ui.muted(ctx, "ملخص آخر 7 أيام مقارنًا بالسبعة قبلها، مما سجّلته في التطبيق فقط (علامات الصلوات، أزرار الإشعارات، الصيام والصدقات المسجّلة). الصدقة الخفية لا تدخل هنا."))
        viewLifecycleOwner.lifecycleScope.launch {
            val dao = AppDb.get(ctx).dao(); val today = LocalDate.now()
            fun days(from: Int) = (from until from + 7).map { today.minusDays(it.toLong()).toString() }
            suspend fun prayers(l: List<String>) = l.sumOf { d -> dao.prayerStates(d).count { it.done } }
            fun act(kind: String, l: List<String>) = l.sumOf { T.actionCount(ctx, kind, it) }
            val w0 = days(0); val w1 = days(7)
            val fl = com.daftari.app.data.FastLog.days(ctx).toList()
            val led = T.Store(ctx, "ledger").list().filter { it.optString("type") != LedgerScreen.HIDDEN }.map { it.optString("date") }
            val rows = listOf(
                Row("صلوات سجّلتها", prayers(w0), prayers(w1), " من " + U.digits("${w0.size * PrayerEngine.FIVE.size}")),
                Row("أذكار من أزرار الإشعارات", act("tasbih", w0), act("tasbih", w1)),
                Row("ورد قرآن (أزرار وأجزاء)", act("wird", w0), act("wird", w1)),
                Row("أيام صيام سجّلتها", fl.count { it in w0 }, fl.count { it in w1 }),
                Row("صدقات مسجّلة", led.count { it in w0 }, led.count { it in w1 }),
                Row("قضاء", act("qada", w0), act("qada", w1)),
                Row("بطاقات حفظ", act("cards", w0), act("cards", w1)))
            if (!isAdded) return@launch
            val c = Ui.card(ctx, true)
            rows.forEach { r -> val d = r.now - r.prev; c.addView(Ui.body(ctx, r.label + ": " + U.digits("${r.now}") + r.of + "   (" + (if (d > 0) "▲ +" + U.digits("$d") else if (d < 0) "▼ " + U.digits("$d") else "=") + " عن الأسبوع الماضي)", 15f)); c.addView(Ui.divider(ctx)) }
            col.addView(c)
            val img = ReportImage.report(ctx, "أسبوعي الإيماني", U.gregorian(LocalDate.parse(w0.last()), U.arabicMode) + "  إلى  " + U.gregorian(LocalDate.parse(w0.first()), U.arabicMode), rows.map { Triple(it.label, U.digits("${it.now}") + it.of, (if (it.now - it.prev > 0) "▲ +" else if (it.now - it.prev < 0) "▼ " else "= ") + (if (it.now != it.prev) U.digits("${it.now - it.prev}") else "")) }, scoped = true)
            bmp = img
            col.addView(ImageView(ctx).apply { setImageBitmap(img); adjustViewBounds = true; contentDescription = "معاينة الصورة" }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = T.dp(ctx, 10) })
            // ٣١ ديسمبر ٢٠٢٦ — **المشاركة المباشرة الأول** (قرار الوالد بعد لوج الجهاز:
            // زر التصدير كان بيفتح منتقي ملفات النظام، والمستخدم بيطلع من التطبيق ومش
            // مضمون يرجع). المشاركة بتكتب في `cache/shares/` (اللي الـFileProvider بيفتحه)
            // وبتفتح شيت المشاركة — مفيش خروج من التطبيق. المنتقي فضل اختياري تحته.
            col.addView(ScopedPalette.uiButton(ctx, "شارك الصورة") { shareBmp(ctx, bmp, "daftari-week-") })
            col.addView(Ui.buttonSecondary(ctx, "حفظ كصورة") { val f = savePng(ctx, bmp, "daftari-week-" + today); T.toast(ctx, if (f != null) "اتحفظت في التنزيلات: " + f else "تعذّر الحفظ") })
        }
    }
}

class GreetScreen : ToolScreen() {
    override val screenTitle = "بطاقات تهنئة"
    // **«جمعة مباركة» افتراضيًا في أي يوم من الأسبوع** كانت بتقول للمستخدم حاجة غلط خمس أيام من
    // سبعة. الافتراضي بقى محسوب من اليوم: الجمعة غير، وأي يوم تاني «أسبوع مبارك».
    private var phrase = if (java.time.LocalDate.now().dayOfWeek == java.time.DayOfWeek.FRIDAY) "جمعة مباركة" else "أسبوع مبارك"
    private var sub = ""; private var bmp: Bitmap? = null
    override fun render(ctx: Context, col: LinearLayout) {
        col.addView(Ui.muted(ctx, "بطاقة بزخرفة هندسية بلا صور ذوات أرواح. اختر عبارة أو اكتب عبارتك، ثم احفظها كصورة وشاركها."))
        col.addView(Ui.button(ctx, "اختر عبارة: $phrase") { val l = arrayOf("جمعة مباركة", "عيد مبارك", "كل عام وأنتم بخير", "رمضان كريم", "تقبّل الله طاعاتكم", "أسبوع مبارك"); com.daftari.app.ui.design.Dlg.build(ctx).setItems(l) { _, w -> phrase = l[w]; draw() }.show() })
        col.addView(Ui.button(ctx, "اكتب عبارتك أو اسمك") { form("العبارة", listOf("العبارة", "سطر صغير (اختياري)"), listOf(phrase, sub)) { v -> if (v[0].isNotBlank()) phrase = v[0]; sub = v[1]; draw() } })
        val img = ReportImage.card(ctx, phrase, sub); bmp = img
        col.addView(ImageView(ctx).apply { setImageBitmap(img); adjustViewBounds = true; contentDescription = "معاينة الصورة" }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = T.dp(ctx, 10) })
        col.addView(Ui.button(ctx, "حفظ كصورة") { val f = savePng(ctx, bmp, "daftari-card"); T.toast(ctx, if (f != null) "اتحفظت في التنزيلات: " + f else "تعذّر الحفظ") })
    }
}

/** المنبّهات الخفيفة للأدوات: مواعيد الدفتر، تذكير الصدقة الخفية، ليلة الأيام الفاضلة. تُستدعى مع كل إعادة جدولة للأذان. */
object ToolsScheduler {
    fun nextDailyAt(now: Long, hour: Int, minute: Int = 0): Long {
        val c = java.util.Calendar.getInstance().apply { timeInMillis = now; set(java.util.Calendar.HOUR_OF_DAY, hour); set(java.util.Calendar.MINUTE, minute); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0) }
        if (c.timeInMillis <= now) c.add(java.util.Calendar.DAY_OF_YEAR, 1); return c.timeInMillis
    }
    private fun todayOf(now: Long): LocalDate = java.time.Instant.ofEpochMilli(now).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
    private fun dayAt(date: LocalDate, hour: Int = 9): Long = date.atTime(hour, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
    private fun alarm(ctx: Context, at: Long, req: Int, text: String) {
        val i = Intent(ctx, AdhanReceiver::class.java).apply { putExtra(AdhanScheduler.EXTRA_PRAYER, text); putExtra(AdhanScheduler.EXTRA_KIND, "todo") }
        val pi = PendingIntent.getBroadcast(ctx, req, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        com.daftari.app.prayer.AlarmGuard.set(ctx, ctx.getSystemService(AlarmManager::class.java), at, pi, text)
    }
    private fun cancel(ctx: Context, req: Int) {
        try { ctx.getSystemService(AlarmManager::class.java).cancel(PendingIntent.getBroadcast(ctx, req, Intent(ctx, AdhanReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)) } catch (e: Throwable) {}
    }
    fun schedule(ctx: Context, now: Long = System.currentTimeMillis()) {
        try {
            T.Store(ctx, "ledger").list().forEach { e ->
                val due = e.optString("due"); if (e.optBoolean("done") || due.isBlank()) return@forEach
                val at = try { LocalDate.parse(due).atTime(9, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() } catch (x: Exception) { return@forEach }
                if (at > now) alarm(ctx, at, 2_000_000 + (e.optString("id").hashCode() and 0xFFFFF), if (e.optString("type") == LedgerScreen.HIDDEN) "تذكير" else "موعد في الدفتر: " + e.optString("title"))
            }
            val sp = T.sp(ctx)
            when (sp.getInt("hidden_rem", 0)) {
                1 -> alarm(ctx, nextDailyAt(now, 20), 2_900_001, "تذكير")
                2 -> alarm(ctx, PrayerPlus.nextFriday(now, 20 * 60), 2_900_001, "تذكير")
                else -> cancel(ctx, 2_900_001)
            }
            if (sp.getBoolean("blessed_alert", true)) {
                val tomorrow = LocalDate.now().plusDays(1); val day = FastPlan.labels(tomorrow, Hijri.fields(tomorrow))
                val special = day.labels.firstOrNull { it in listOf("يوم عرفة", "يوم عاشوراء", "تاسوعاء", "من الأيام البيض") }
                val at = nextDailyAt(now, 20)
                val sameDay = java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.systemDefault()).toLocalDate() == LocalDate.now()
                if (special != null && sameDay) alarm(ctx, at, 2_900_002, "غدًا: $special") else cancel(ctx, 2_900_002)
            }
            // PRAY-12: مواعيد الدوا — كل بند مخزّن «اسم|HH:mm»، تنبيه يومي على نفس الدقيقة.
            val today = todayOf(now)
            for (i in 0 until 20) cancel(ctx, 3_100_000 + i)
            com.daftari.app.blk2.pray.PStore(ctx).list("meds").take(20).forEachIndexed { i, e ->
                val p = e.split("|")
                val name = p.getOrNull(0)?.trim().orEmpty()
                val hm = p.getOrNull(1)?.trim().orEmpty()
                val h = hm.substringBefore(":", "").toIntOrNull()
                val m = hm.substringAfter(":", "").toIntOrNull()
                if (name.isNotBlank() && h != null && m != null && h in 0..23 && m in 0..59)
                    alarm(ctx, nextDailyAt(now, h, m), 3_100_000 + i, "دواك: " + name)
            }
            // PRAY-10: بنود الفطرة — «اسم|كل كام يوم|تاريخ آخر مرة». التنبيه ٩ الصبح يوم الاستحقاق،
            // ولو البند فات موعده بينبّه ٩ الصبح كل يوم لحد ما المستخدم يسجّله.
            for (i in 0 until 20) cancel(ctx, 3_200_000 + i)
            com.daftari.app.blk2.pray.PStore(ctx).list("fitra").take(20).forEachIndexed { i, e ->
                val p = e.split("|")
                val label = p.getOrNull(0)?.trim().orEmpty()
                val every = p.getOrNull(1)?.toIntOrNull() ?: 0
                val last = p.getOrNull(2)?.trim().orEmpty()
                if (label.isBlank() || last.isBlank() || every <= 0) return@forEachIndexed
                val due = try { LocalDate.parse(last).plusDays(every.toLong()) } catch (x: Exception) { return@forEachIndexed }
                val at = if (due.isAfter(today)) dayAt(due) else nextDailyAt(now, 9)
                alarm(ctx, at, 3_200_000 + i, "سنن الفطرة: " + label)
            }
            // FAM-26: رسائل بموعد — «الابن|المناسبة|التاريخ|النص». التنبيه ٩ الصبح يوم الرسالة بس.
            for (i in 0 until 30) cancel(ctx, 3_300_000 + i)
            com.daftari.app.blk2.family.FStore(ctx).list("letters").take(30).forEachIndexed { i, e ->
                val p = e.split("|")
                val child = p.getOrNull(0)?.trim().orEmpty()
                val occ = p.getOrNull(1)?.trim().orEmpty()
                val date = p.getOrNull(2)?.trim().orEmpty()
                if (child.isBlank()) return@forEachIndexed
                val d = try { LocalDate.parse(date) } catch (x: Exception) { return@forEachIndexed }
                val at = dayAt(d)
                if (at <= now) return@forEachIndexed
                alarm(ctx, at, 3_300_000 + i, "رسالة لـ " + child + (if (occ.isNotBlank()) ": " + occ else ""))
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
    }
}
class ToolsHub : ToolScreen() {
    override val screenTitle = "أدواتي"
    // ٢٨ ديسمبر ٢٠٢٦ — **تاب «المزيد» (٤) هو تاب أدواتي.** قبل كده `parentTab` كان
    // -1 (الافتراضي في ToolBase)، فـ`tabFor` بيرجّع -1 و`paintTabs(-1)` مابيلوّنش أي
    // خلية: التاب المفعّل كان بيبان زي الباقي بالظبط. اتقاس على لقطة 52213247352:
    // صفر بكسل #1F3B6F في شريط التابات كله، والخمس خلايا على #A9B0C4.
    override val parentTab: Int = 4

    /**
     * شكل المصلي (قرار المستخدم، 11 ديسمبر 2026): سما فوق، كروت بيضا، دوائر لامعة.
     * الشاشة بتتبني من MoslayUi بدل Ui.page القديمة، والمحتوى نفسه ما اتغيرش.
     */
    override fun onCreateView(i: android.view.LayoutInflater, c: android.view.ViewGroup?, s: android.os.Bundle?): android.view.View {
        val ctx = requireContext()
        return com.daftari.app.ui.design.MoslayUi.screen(ctx, "أدواتي", "كل الأدوات في مكان واحد، شغالة على جهازك") { col -> render(ctx, col) }
    }

    override fun render(ctx: Context, col: LinearLayout) {
        // ٢٨ ديسمبر ٢٠٢٦ — **كل صف له أيقونة مختلفة** (طلب Main ٤:١٨): «عدّاد الركعات»
        // و«أقرب المساجد» طلعوا بنفس الشكل لأن الدورة كانت ١٠ رموز على ٣٠+ صف.
        // الدورة بقت ١٧ (كل الرموز الموجودة)، وبرضه فيه رموز مخصّصة للصفوف المهمة تحت.
        val glyphs = intArrayOf(
            R.drawable.mh_glyph_quran, R.drawable.mh_glyph_azkar, R.drawable.mh_glyph_sebha,
            R.drawable.mh_glyph_qibla, R.drawable.mh_glyph_tasks, R.drawable.mh_glyph_hifz,
            R.drawable.mh_glyph_khatma, R.drawable.mh_glyph_zakat, R.drawable.mh_glyph_library,
            R.drawable.mh_glyph_more, R.drawable.mh_glyph_mihrab, R.drawable.mh_glyph_sun,
            R.drawable.mh_glyph_day, R.drawable.mh_glyph_gear, R.drawable.mh_glyph_home,
            R.drawable.mh_glyph_library_notebook, R.drawable.mh_glyph_more_grid
        )
        val colors = intArrayOf(
            ScopedPalette.NAVY, ScopedPalette.NAVY, ScopedPalette.EMERALD, ScopedPalette.NAVY,
            ScopedPalette.NAVY, ScopedPalette.EMERALD, ScopedPalette.NAVY, ScopedPalette.NAVY,
            ScopedPalette.NAVY, ScopedPalette.NAVY
        )
        // ٢٧ ديسمبر ٢٠٢٦ — **شكل صف «أدواتي» من التصميم المعتمد، والمحتوى كما هو.**
        // قرار Main: التصميم مرجع للشكل مش قايمة محتوى — الـ٣٠+ صف كلهم بيفضلوا.
        // الصف: ارتفاع ٤٣dp · دايرة ذهبية ٢٤dp · عنوان ١٣sp · وصف ٨sp · فاصل ١px ·
        // شيفرون ذهبي على الشمال. والعداد «القسم · N أدوات» بيتحسب من صفوف القسم نفسه.
        val K = com.daftari.app.build.blk5.B5
        val d = resources.displayMetrics.density
        fun dp(v: Float) = (v * d).toInt()
        var idx = 0
        val buf = ArrayList<Triple<Int, Pair<String, String>, () -> androidx.fragment.app.Fragment>>()
        var secTitle: String? = null

        fun divider(): View = View(ctx).apply {
            setBackgroundColor(0x33C9A328)
            layoutParams = LinearLayout.LayoutParams(-1, 1).apply { marginStart = dp(24f) }
        }
        fun rowView(glyph: Int, label: String, sub: String, f: () -> androidx.fragment.app.Fragment): View {
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_LTR   // الشيفرون والدايرة شمال، النص يمين
                setPadding(dp(10f), 0, dp(14f), 0)
                layoutParams = LinearLayout.LayoutParams(-1, dp(44f))
                isClickable = true
                setOnClickListener { try { T.push(this@ToolsHub, f()) } catch (e: Throwable) { CrashGuard.log(e) } }
            }
            // ٢٨ ديسمبر ٢٠٢٦ — **السهم بقى مرسوم مش حرف.** Main لقى «‹» في نص اللقطة
            // وقال إنه حرف حقيقي في الواجهة مش عنصر تصميم. الحرف كان بيتحوّل لـTextView
            // فبيظهر في تفريغ النصوص وفي قارئ الشاشة كأنه محتوى. الرسم بنفس الشكل
            // (سهم لليسار، نفس اللون ونفس السماكة) ومابيتسجّلش كنص خالص.
            row.addView(object : View(ctx) {
                private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    color = K.MUTED_ON_CREAM
                    style = android.graphics.Paint.Style.STROKE
                    strokeWidth = dp(1.6f).toFloat()
                    strokeCap = android.graphics.Paint.Cap.ROUND
                    strokeJoin = android.graphics.Paint.Join.ROUND
                }
                override fun onDraw(c: android.graphics.Canvas) {
                    val cx = width / 2f; val cy = height / 2f; val r = dp(4f).toFloat()
                    val path = android.graphics.Path()
                    path.moveTo(cx + r, cy - r)
                    path.lineTo(cx - r, cy)
                    path.lineTo(cx + r, cy + r)
                    c.drawPath(path, paint)
                }
            }.apply { layoutParams = LinearLayout.LayoutParams(dp(16f), dp(44f)) })
            // ٢٧ ديسمبر ٢٠٢٦ — **الدايرة على اليمين جنب العنوان** (تصحيح Main ١١:٤٧،
            // مرفقا الحديث والمكتبة): في المرجع القديم كانت على الشمال ودي الحالة الوحيدة
            // كده في الشغل كله. الترتيب المعتمد: السهم › على الشمال · النص على اليمين · الدايرة أقصى اليمين.
            // ٢٧ ديسمبر ٢٠٢٦ — **الدايرة كحلية مليانة والعلامة كريمي** (المرجع الجديد
            // `tools-cc248753`): مقيسة ٧٦px = ٢٥dp، لونها `#1F3B6F` (`K.BLUE`)، مش دايرة
            // ذهبية مفرغة. المرجع القديم كان فيه أخطاء پاليت واتشال.
            val circle = FrameLayout(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(dp(25f), dp(25f)).apply { marginStart = dp(8f) }
                background = K.roundRect(dp(12.5f).toFloat(), K.BLUE, 0, 0)
                addView(ImageView(ctx).apply {
                    setImageResource(glyph)
                    setColorFilter(K.CREAM)
                    // ٢٧ ديسمبر ٢٠٢٦ — **الأيقونة زخرفية، والوصف على الصف نفسه.**
                    // `A11yIconTest` رفض `Screens3.kt:377` («صور بلا contentDescription»)
                    // ووقّع `unit-tests` على الفرع كله. الأيقونة جوه دايرة ذهبية جنب اسم
                    // الصف، ومفيش معلومة فيها زيادة على اللي في النص — فوصفها `null`
                    // (تخرج من قارئ الشاشة) هي القاعدة المكتوبة في نفس الاختبار.
                    contentDescription = null
                    layoutParams = FrameLayout.LayoutParams(dp(12f), dp(12f)).apply { gravity = Gravity.CENTER }
                })
            }
            row.addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.END or Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(12f) }
                addView(TextView(ctx).apply {
                    text = label; textSize = 13f; setTextColor(K.NAVY)
                    gravity = Gravity.END
                    typeface = resources.getFont(R.font.cairo_bold)
                    maxLines = 1
                })
                if (sub.isNotBlank()) addView(TextView(ctx).apply {
                    text = sub; textSize = 8f
                    // ٢٨ ديسمبر ٢٠٢٦ — دور النص الثانوي على الكريمي (#707276، ٤٫٥١:١)
                    // بدل SUB74 الخام (#74777B، ٤٫٢١:١). نفس الدور اللي B5 بيستخدمه.
                    setTextColor(K.MUTED_ON_CREAM)
                    gravity = Gravity.END
                    maxLines = 1
                })
            })
            row.addView(circle)
            return row
        }
        fun flush() {
            if (buf.isEmpty()) return
            val n = buf.size
            // عنوان القسم + عدّاده: الرقم من عدد صفوف القسم، مش مكتوب بالإيد.
            if (secTitle != null) {
                col.addView(LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    // ٢٨ ديسمبر ٢٠٢٦ — **اتجاه سطر القسم RTL صريح.** Main قاس على لقطة
                    // 52352262236 إن العنوان راح على الحد وملزوق ومقصوص. السطر كان
                    // بيورّث الاتجاه من الأب. المعتمد: العنوان يمين والعدّاد شمال.
                    layoutDirection = View.LAYOUT_DIRECTION_RTL
                    // ٢٨ ديسمبر ٢٠٢٦ — **ده سبب العيب الحقيقي.** السطر كان بيتضاف
                    // بلا LayoutParams، فـLinearLayout الافتراضي wrap_content: العرض
                    // بيبقى قد المحتوى، والفاصل اللي وزنه ١ (عرض ٠) مالوش فراغ يتمدد
                    // فيه، فالعنوان والعدّاد بيلزقوا في بعض عند بداية السطر. مع اتجاه
                    // LTR موروث، البداية = الشمال، فـ«العبادة» طلعت أقصى الشمال و«22
                    // أداة» جنبها. الحل: عرض MATCH_PARENT للفاصل يتمدد، والعنوان يمين.
                    layoutParams = LinearLayout.LayoutParams(-1, -2)
                    // الفراغات من المرجع `tools-c4c1efbd`: ٥٥px فوق سطر القسم و٣٣px تحته.
                    // ٢٨ ديسمبر ٢٠٢٦ — والجنبين ١٢dp (٣٦px) مش ٤dp (١٢px = حد الإطار
                    // بالظبط)، فالاتنين جوّه الإطار مش لازقين فيه.
                    setPadding(dp(12f), dp(18f), dp(12f), dp(11f))
                    addView(TextView(ctx).apply {
                        // ٢٧ ديسمبر ٢٠٢٦ — العنوان كان بلون CREAM على أرضية كريمي،
                        // فطلع **مش باين** وساب فراغ ١١٤px في اللقطة. الحبر الغامق.
                        // ٢٧ ديسمبر ٢٠٢٦ — العنوان على الكحلي مش على الورق، فبقى كريمي.
                        text = secTitle; textSize = 15f; setTextColor(K.CREAM)
                        typeface = resources.getFont(R.font.cairo_bold)
                        // ٢٨ ديسمبر ٢٠٢٦ — العنوان على اليمين (START في RTL) باتجاه نص RTL.
                        gravity = Gravity.START or Gravity.CENTER_VERTICAL
                        textDirection = View.TEXT_DIRECTION_RTL
                        // ٢٨ ديسمبر ٢٠٢٦ — **العنوان ميتقطّعش.** «العبادة» كانت بتطلع
                        // «العباد» + «ة» في سطر تحته (لقطة 52292428403) لأن النص بيلتف.
                        isSingleLine = true
                        ellipsize = android.text.TextUtils.TruncateAt.END
                        maxLines = 1
                    })
                    addView(View(ctx), LinearLayout.LayoutParams(0, 1, 1f))
                    addView(TextView(ctx).apply {
                        // ٢٨ ديسمبر ٢٠٢٦ — **صيغة العدد العربية، مش «١ أداة / ٢ أدوات».**
                        // كان ٢٢ بيطلع «22 أدوات» وبيتقص على الحد الشمال. القاعدة:
                        // ١ «أداة واحدة» · ٢ «أداتان» · ٣–١٠ «أدوات» · ١١+ «أداة».
                        text = com.daftari.app.U.digits(n.toString()) + " " +
                            when { n == 1 -> "أداة واحدة"; n == 2 -> "أداتان"; n in 3..10 -> "أدوات"; else -> "أداة" }
                        textSize = 12f; setTextColor(K.CREAM_65)
                        // ٢٨ ديسمبر ٢٠٢٦ — العدّاد على الشمال (END في RTL) وسطر واحد.
                        gravity = Gravity.END or Gravity.CENTER_VERTICAL
                        maxLines = 1
                        ellipsize = android.text.TextUtils.TruncateAt.END
                    })
                })
            }
            col.addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                // ٢٧ ديسمبر ٢٠٢٦ — **الكارت بلا حدّ ذهبي** (المرجع الجديد): الكارت بيطفو
                // على الكحلي بالظل، والحدّ الذهبي كان بيلوّن الحواف من غير وظيفة.
                background = com.daftari.app.ui.design.MoslayUi.cardBg(ctx, 12)
                elevation = dp(6f).toFloat()
                // ٢٨ ديسمبر ٢٠٢٦ — **٨dp (٢٤px) فراغ جنب الكارت** زي المرجع الجديد
                // `tools-c4c1efbd`: الكارت من x=٢٤ لـ١٠٥٥ والبعرض ده بالظبط.
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                    topMargin = dp(2f); marginStart = dp(8f); marginEnd = dp(8f)
                }
                setPadding(0, dp(4f), 0, dp(6f))
                buf.forEachIndexed { i, r ->
                    addView(rowView(r.first, r.second.first, r.second.second, r.third))
                    if (i < buf.size - 1) addView(divider())
                }
            })
            // ٢٧ ديسمبر ٢٠٢٦ — **٣٢px مش ٣٢dp.** كنت حاطط dp(32) = ٩٦px، واللقطة th2
            // قاست الفجوة بين كروت الأقسام **١٤٥px** والأصل **١١٤px**. الرقم في القاعدة
            // بالبكسل، وعنوان القسم نفسه بياخد جزء من الفجوة.
            // ٢٧ ديسمبر ٢٠٢٦ — **مفيش فاصل زيادة.** القياس بعد dp(10.67) لسه ١٤٥px
            // والأصل ١١٤px: عنوان القسم (١٢dp + سطر + ١٠dp) لوحده ≈١١١px، فأي مسافة
            // زيادة بتبقى فوق الأصل. الفجوة = عنوان القسم بس.

            buf.clear()
        }
        fun sec(t: String) { flush(); secTitle = t }
        // ٢٨ ديسمبر ٢٠٢٦ — رمز مخصّص اختياري للصف. الترتيب بيخلي اللامدا الأخيرة زي ما هي.
        fun go(label: String, sub: String, glyph: Int? = null, f: () -> androidx.fragment.app.Fragment) {
            val g = glyph ?: glyphs[idx % glyphs.size]; idx++
            buf.add(Triple(g, label to sub, f))
        }
        go("ماذا أفعل الآن؟", "الصلاة الحاضرة والتالية والضحى والثلث الأخير") { WhatNowScreen() }
        sec("العبادة")
        go("عدّاد الركعات", "لمس أو قرب اليد، مع اهتزاز", R.drawable.mh_glyph_sebha) { RakatScreen() }
        go("وضع الخشوع", "شاشة سوداء بمؤقت، وكتم الإشعارات إن سمحت") { KhushuScreen() }
        go("صيام التطوع والأيام الفاضلة", "عدّ تنازلي وسجل صيام") { FastScreen() }
        go("الصلوات الفائتة", "عدّاد لكل صلاة، والمجموع محسوب") { com.daftari.app.ui.doors.DoorFragment.of("P22Qada") }
        go("وضع المسافر", "جدول مواقيت الصلاة لمدة ثلاثين يومًا بلا إنترنت") { TravelerScreen() }
        go("الطاعات", "سجل الطاعات اليومية وحلقة الإنجاز") { DeedsScreen() }
        // حزمة «أنا مسلم» مصنَّفة DENY/BLOCKED في tools/release-assets-allowlist.txt.
        // الصفوف الأربعة اللي كانت هنا اتشالت بقرار صاحب المشروع ٢٠٢٦-١٢-١٢ ٢٣:٣٣:
        // ممنوع نوصل المستخدم لحزمة إحنا نفسنا صنّفناها ممنوعة. البديل المرخَّص هو
        // «الدعاء والرقية» تحت (DuaScreen) — من نصوص المسارات المشحونة.
        go("الدعاء والرقية", "أدعية ورقية شرعية بمصادرها") { DuaScreen() }
        go("ورد المحاسبة", "مراجعة يومية لنفسك: نية، عمل، شكر") { MuhasabaScreen() }
        go("تعليم الختمة", "خطة ختم القرآن بالصفحة، والجزء والحزب والربع محسوبين من الصفحات") { KhatmaScreen() }
        go("المؤقتات", "مؤقتات متعددة للعبادة والمراجعة") { TimersScreen() }
        go("أقرب المساجد", "من خريطة OpenStreetMap", R.drawable.mh_glyph_mihrab) { MosquesScreen() }
        go("الخصوصية وسجل الأذان", "ماذا يُحفظ وماذا يخرج، وموثوقية المنبّهات") { PrivacyScreen() }
        go("معرض المكوّنات", "رموز التصميم وكل مكوّن بحالاته (مرجعي)") { com.daftari.app.ui.design.GalleryScreen() }
        go("أوقات النهي عن الصلاة", "محسوبة من مواقيت يومك") { NahyScreen() }
        go("لوحة التغطية", "نسبة اكتمال كل ملف مادة وأولويات العمل (لصاحب المشروع)") { CoverageScreen() }
        go("سجل التصحيحات", "ما صُحّح من أخطاء المحتوى ومَن راجعه، بلا أسماء مبلّغين") { CorrectionsScreen() }
        go("حزم الواجهة", "الشكل الحالي ونور وضياء: حالة كل حزمة بأمانة") { UiPackScreen() }
        go("المحراب", "قوس يمتلئ بالضوء مع اقتراب الصلاة القادمة (ضياء، بند 2)") { MihrabScreen() }
        go("الطباعة", "مقاس لكل قسم وأنماط قراءة جاهزة (ضياء، بند 5)") { TypographyScreen() }
        go("استوديو الألوان", "ثلاثة ألوان يشتق منها الثيم، بتصحيح تباين AA (ضياء، بند 7)") { ColorStudioScreen() }
        go("مكتبة الرسوم", "أربعين رسمًا هندسيًا بلا ذوات أرواح، مع سجل أصل لكل رسم (ضياء، بند 8)") { IllustrationsScreen() }
        go("بطاقات المعرفة", "بطاقة موحّدة لكل مادة تتقلّب كرزمة، بمصدرها وبزر «كيف حُسب؟» لأي رقم (ضياء، بند 6)") { KnowledgeCardsScreen() }
        sec("المال")
        go(ToolTitles.LEDGER, "مع تذكير بالمواعيد") { LedgerScreen.make(false) }
        go("خزانة الصدقة الخفية", "سجل خاص بقفل الجهاز وتذكير بلا تفاصيل") { LedgerScreen.make(true) }
        go("حاسبة المواريث", "الحالات البسيطة فقط، بأدلتها من القرآن") { InheritScreen() }
        sec("المفكرات")
        go("مفكرة الدعاء", "بقفل الجهاز") { JournalScreen.make("dua") }
        go("مفكرتي الشخصية", "بقفل الجهاز") { JournalScreen.make("note") }
        go("أهدافي", "") { JournalScreen.make("goal") }
        sec("الأسرة والتعلّم")
        go("الأسرة: نجوم وختمة عائلية", "ملفات على الجهاز فقط") { FamilyScreen() }
        go("بطاقات حفظ المتون", "الأربعون النووية وتحفة الأطفال بالتكرار المتباعد") { CardsScreen() }
        go("اختبر معلوماتك عن المصحف", "أسئلة من بيانات المصحف") { QuizScreen() }
        go("الفتاوى", "فتاوى محفوظة بمصادرها، بلا اجتهاد من التطبيق") { com.daftari.app.fatawa.FatawaScreen() }
        go("المجتمع", "مشاركة نصوص عبر واتساب، بلا سيرفر ولا حسابات") { CommunityScreen() }
        go("الكنز", "محتوى مختار بلا احتفاظ بأسرار") { KanzScreen() }
        sec("تقارير وبطاقات")
        go("تقرير أسبوعي", "ملخص ومقارنة، يُحفظ كصورة") { WeeklyScreen() }
        go("بطاقات تهنئة", "زخرفة هندسية تُحفظ كصورة") { GreetScreen() }
        go("رمز QR", "ولّد رمزًا لنص أو إنجاز واحفظه صورة") { QrScreen() }
        go("قصّاصة الصوت", "قص مقطعًا من ملف صوتي تملكه") { TrimScreen() }
        sec("الإعدادات")
        go("الإعدادات", "إعدادات التطبيق الكاملة") { com.daftari.app.ui.misc.SettingsGridScreen() }
        sec("النظام")
        go("الأصوات والتراخيص", "مصدر كل صوت ورخصته، وحذف ملفاتك") { LicencesScreen() }
        go("سجل المراجعين", "من راجع كل مادة وتاريخها، وقاعدة المراجعة المزدوجة") { ReviewersScreen() }
        go("إعدادات الأدوات", "قفل التطبيق وحجم الخط وتذكيرات الأيام الفاضلة") { ToolsSettingsScreen() }
        go("الإشعارات", "تذكيرات الصلاة والأذكار على جهازك") { NotificationsScreen() }
        go("ما الجديد", "سجل كل ميزة ونسخة داخل التطبيق") { ChangelogScreen() }
        flush()
        // ٢٧ ديسمبر ٢٠٢٦ — الملاحظة بقت **تذييل** زي التصميم (تحت آخر قسم)، مش كارت
        // فوق أول صف. ونصها من التصميم المعتمد.
        col.addView(TextView(ctx).apply {
            // ٢٨ ديسمبر ٢٠٢٦ — **نص التذييل اتغيّر بقرار Main (١٢:٣٣).**
            // الصيغة القديمة «مفيش إرسال لأي خدمة خارجية» **غير صحيحة**: «أقرب المساجد»
            // بيقرأ من خريطة OpenStreetMap عبر overpass-api.de (Screens2.kt:377)،
            // وده الخروج الوحيد اللي في الشاشة — اتدوّر على كل `http` في مجلد tools
            // فمفيش غيره. الصيغة المعتمدة تقول الحقيقة وتفضل تطمّن.
            text = "كل أداة بتتحسب على جهازك · أقرب المساجد بس بتقرأ من OpenStreetMap"
            textSize = 11f
            setTextColor(K.CREAM_65)
            gravity = Gravity.CENTER
            setPadding(dp(16f), dp(16f), dp(16f), dp(24f))
        })
    }
}
