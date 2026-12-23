package com.daftari.app.library

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.daftari.app.CrashGuard
import com.daftari.app.data.ContentNotReady
import com.daftari.app.data.PackPrompt
import com.daftari.app.data.Packs
import com.daftari.app.data.packs.PackState
import java.io.File

/**
 * بحث واحد في كل شيء: المصحف، البخاري، مسلم، الأذكار.
 * الفهرس FTS4 (أندرويد ما بيشحنش FTS5)، والربط بمفتاح طبيعي src_key مش بالـid الرقمي.
 * العدّ قاطع عند 100: «أكثر من 100 نتيجة» بدل العدّ الدقيق.
 */
object SearchAll {

    /** حزمة فهرس البحث الشامل. */
    const val PACK = "quran.search.fts"

    /** مكان الفهرس اللي في الـAPK — نفس المسار اللي كان بيتقرا منه. */
    const val ASSET = "fts.db"

    /**
     * حجم الفهرس المضمّن وقت ما كان الرقم ده مكتوب في الكود. بقى احتياطي بس: الطول الحقيقي
     * بقى يُقرا من المصدر نفسه (حزمة أو أصل)، فمافيش رقم ثابت بيتقادم مع كل بناء جديد.
     */
    private const val ASSET_BYTES_FALLBACK = 15_044_608L

    data class Hit(
        val kind: String,
        val srcKey: String,
        val ref: String,
        val suraName: String?,
        val page: Int?,
        val text: String,
        val number: Int?,
        val duaOnly: Boolean,
        /** رقم سنّة.كوم الجاهز للعرض (مش رقم الملف) — من `HadithMap`. */
        val numberLabel: String? = null,
        /** الرقم مش موجود في المصدر: بيتقال بالنص، وما بيتطبعش رقم. */
        val unmapped: Boolean = false
    )

    /**
     * نتيجة البحث. الفشل حالة مستقلة عن «مفيش نتائج»:
     * لو الفهرس مش متاح، المستخدم لازم يعرف إن البحث ما اشتغلش،
     * مش يستنتج إن الكتاب مفيهوش الكلمة.
     */
    sealed class Result {
        data class Ok(val hits: List<Hit>, val more: Boolean) : Result()
        data class Failed(val reason: String) : Result()
    }

    private var db: SQLiteDatabase? = null
    private var openError: String? = null

    /**
     * نسخ الفهرس من مصدره. مفصولة عشان الاختبار يقدر يحقن فشل النسخ
     * ويتأكد إن الشاشة ما تقولش «لا توجد نتائج» على فشل.
     */
    internal var indexCopier: (Context, File) -> Unit = { ctx, f -> copyIndex(ctx, f) }

    /** نسخ الفهرس: من ملف حزمة متنزّلة لو موجود، وإلا من الأصل. */
    private fun copyIndex(ctx: Context, dest: File) {
        val src = Packs.source(ctx, PACK, ASSET)
        when (src) {
            is Packs.Source.Installed -> src.file.inputStream().use { i -> dest.outputStream().use { i.copyTo(it) } }
            is Packs.Source.Bundled -> ctx.assets.open(src.assetPath).use { i -> dest.outputStream().use { i.copyTo(it) } }
            is Packs.Source.Missing -> throw ContentNotReady(notReady(src), PACK)
        }
    }

    /** حجم المصدر الحالي: ملف الحزمة أو طول الأصل. `-1` يعني «مش معروف»، و`0` مش بيتقال. */
    private fun sourceSize(ctx: Context): Long {
        val src = Packs.source(ctx, PACK, ASSET)
        return when (src) {
            is Packs.Source.Installed -> src.file.length()
            is Packs.Source.Bundled -> try { ctx.assets.openFd(src.assetPath).use { it.length } } catch (e: Throwable) { ASSET_BYTES_FALLBACK }
            is Packs.Source.Missing -> throw ContentNotReady(notReady(src), PACK)
        }
    }

    private fun notReady(src: Packs.Source.Missing): String =
        if (src.state == PackState.NOT_PUBLISHED) PackPrompt.NOT_PUBLISHED else PackPrompt.DOWNLOADING

    /** مسح الكاش — للاختبارات، عشان كل تست يبدأ من حالة نضيفة. */
    @Synchronized fun reset() {
        try { db?.close() } catch (e: Throwable) { CrashGuard.log(e) }
        db = null; openError = null
    }

    private fun open(ctx: Context): SQLiteDatabase? {
        // ٢٣ ديسمبر ٢٠٢٦ — نفس فحص `QuranDb.get`: مرجع مقفول في الكاش ما يترجّعش.
        db?.takeIf { it.isOpen }?.let { return it }
        db = null
        val f = File(ctx.filesDir, "fts.db")
        // الطول المتوقع من المصدر نفسه: حزمة متنزّلة أو الأصل. الفهرس اللي طوله غير المتوقع
        // بيتنسخ تاني (تحديث محتوى)، بدل رقم ثابت في الكود بيتقادم مع كل بناء.
        val expected = try {
            sourceSize(ctx)
        } catch (e: ContentNotReady) {
            openError = e.message
            return null
        }
        val need = !f.exists() || (expected > 0 && f.length() != expected)
        if (need) {
            try {
                indexCopier(ctx, f)
            } catch (e: Throwable) {
                CrashGuard.log(e)
                openError = "نسخ فهرس البحث فشل — الملف مش موجود في النسخة دي أو الذاكرة مش كفاية."
                return null
            }
        }
        return try {
            val d = SQLiteDatabase.openDatabase(f.path, null, SQLiteDatabase.OPEN_READONLY)
            db = d
            d
        } catch (e: Throwable) {
            CrashGuard.log(e)
            openError = "فهرس البحث موجود بس مش قادر يفتح — الملف تالف أو مش مقروء."
            null
        }
    }

    /** نتيجة البحث: [Result.Ok] بنتائج (ممكن تكون فاضية)، أو [Result.Failed] بسبب. */
    fun search(ctx: Context, q: String): Result {
        // الفهرس المبني في الحزمة ناضف من التشكيل، والهمزات فيه بألف مجرّدة، والتاء المربوطة هاء،
        // والرمز الليجاتوري متوسّع. الاستعلام كان بيتبعت خام، فلو لصق المستخدم ذكرًا بالتشكيل
        // زي ما هو في الحزمة كان الـmatch بيرجع صفر (قِسناه: «الله» بالتشكيل 0 مقابل 15575 بلا تشكيل).
        // بنطبّع الاستعلام لصيغة الفهرس قبل المطابقة — النص المعروض ما بيتغيّرش.
        val query = SearchText.queryNorm(q)
        // استعلام أقصر من حرفين مش فشل — الشاشة بتمنعه قبل ما تنادي، ولو وصل هنا يبقى «مفيش نتائج» بصدق.
        if (query.length < 2) return Result.Ok(emptyList(), false)
        val d = open(ctx) ?: return Result.Failed(openError ?: "فهرس البحث مش متاح.")
        val out = ArrayList<Hit>()
        var more = false
        try {
            val sql = "select d.id, d.kind, d.src_key, d.ref, d.sura_name, d.page, d.text, d.number " +
                "from doc_fts f join doc d on d.id = f.docid where doc_fts match ? limit 101"
            d.rawQuery(sql, arrayOf(query)).use { c ->
                while (c.moveToNext()) {
                    if (out.size >= 100) { more = true; break }
                    val kind = c.getString(1)
                    val num = if (c.isNull(7)) null else c.getInt(7)
                    // ٢٠ ديسمبر ٢٠٢٦ — الرقم المعروض في نتيجة البحث كان رقم الملف الخام،
                    // ورقم الملف في مسلم متسلسل (٢٠٠٠ عندنا = ٨٦٣ في سنّة.كوم). بقة من الجدول.
                    val mapEntry = if ((kind == "bukhari" || kind == "muslim") && num != null) HadithMap.entry(ctx, kind, num) else null
                    val mapped = mapEntry != null && mapEntry.mapped && mapEntry.number != null
                    out.add(
                        Hit(
                            kind = kind,
                            srcKey = c.getString(2),
                            ref = c.getString(3) ?: "",
                            suraName = c.getString(4),
                            page = if (c.isNull(5)) null else c.getInt(5),
                            text = c.getString(6) ?: "",
                            number = num,
                            duaOnly = kind == "adhkar",
                            numberLabel = if (mapped) mapEntry!!.number else null,
                            unmapped = !mapped && num != null && (kind == "bukhari" || kind == "muslim") && HadithMap.available(ctx, kind)
                        )
                    )
                }
            }
        } catch (e: Throwable) {
            CrashGuard.log(e)
            return Result.Failed("قراءة الفهرس فشلت أثناء البحث — جرّب تاني، ولو تكرّر فالفهرس محتاج إعادة بناء.")
        }
        return Result.Ok(out, more)
    }

    /** هل النتيجة دي معناها «مفيش نتائج» بصدق؟ الفشل لأ — ده اللي كان بيغلط قبل كده. */
    fun reportsNoResults(r: Result): Boolean = r is Result.Ok && r.hits.isEmpty()

    /** هل الحالة دي ليها «حاول تاني»؟ */
    fun canRetry(r: Result): Boolean = r is Result.Failed

    fun kindLabel(kind: String): String = when (kind) {
        "quran" -> "المصحف"
        "bukhari" -> "صحيح البخاري"
        "muslim" -> "صحيح مسلم"
        "adhkar" -> "الأذكار"
        else -> kind
    }

    /**
     * سطر هيد نتيجة البحث، مبني من المفتاح الطبيعي بدل ما المفتاح الخام (`bukhari|كتاب الأنبياء|3148|1`)
     * يتطبع على الشاشة. الكتاب البابي بيظهر في نتائج الحديث بس — مفاتيح المصحف والأذكار
     * مش فيها أجزاء مفصولة بـ`|`، فالقراءة محميّة. والرقم بيظهر جنب الكتاب عشان يتعرف.
     */
    fun headLine(h: Hit, digits: (String) -> String = { it }): String {
        val kitab = if (h.kind == "bukhari" || h.kind == "muslim")
            h.srcKey.split("|").getOrNull(1)?.trim().orEmpty() else ""
        val out = ArrayList<String>()
        out.add(kindLabel(h.kind))
        h.suraName?.takeIf { it.isNotBlank() }?.let { out.add(it) }
        if (kitab.isNotBlank()) out.add(kitab)
        h.page?.let { out.add("صفحة " + digits("$it")) }
        when {
            h.unmapped -> out.add("الرقم ده مش موجود في المصدر")
            h.numberLabel != null -> out.add("حديث " + digits(h.numberLabel))
            h.number != null -> out.add("رقم " + digits("${h.number}"))
        }
        return out.joinToString(" • ")
    }
}
