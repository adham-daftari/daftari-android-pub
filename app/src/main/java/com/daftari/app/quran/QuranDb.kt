package com.daftari.app.quran

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.daftari.app.data.ContentNotReady
import com.daftari.app.data.PackPrompt
import com.daftari.app.data.Packs
import java.io.File

object QuranDb {
    /** مُعرِّف الحزمة اللي نص المصحف بيتقرا منها. */
    const val PACK = "quran.text.hafs"

    /** مكان النسخة اللي في الـAPK — نفس المسار اللي كان الكود بيقرا منه دايمًا. */
    const val ASSET = "quran.db"

    val SURA_NAMES = arrayOf(
        "الفاتحة","البقرة","آل عمران","النساء","المائدة","الأنعام","الأعراف","الأنفال","التوبة","يونس",
        "هود","يوسف","الرعد","إبراهيم","الحجر","النحل","الإسراء","الكهف","مريم","طه",
        "الأنبياء","الحج","المؤمنون","النور","الفرقان","الشعراء","النمل","القصص","العنكبوت","الروم",
        "لقمان","السجدة","الأحزاب","سبأ","فاطر","يس","الصافات","ص","الزمر","غافر",
        "فصلت","الشورى","الزخرف","الدخان","الجاثية","الأحقاف","محمد","الفتح","الحجرات","ق",
        "الذاريات","الطور","النجم","القمر","الرحمن","الواقعة","الحديد","المجادلة","الحشر","الممتحنة",
        "الصف","الجمعة","المنافقون","التغابن","الطلاق","التحريم","الملك","القلم","الحاقة","المعارج",
        "نوح","الجن","المزمل","المدثر","القيامة","الإنسان","المرسلات","النبأ","النازعات","عبس",
        "التكوير","الانفطار","المطففين","الانشقاق","البروج","الطارق","الأعلى","الغاشية","الفجر","البلد",
        "الشمس","الليل","الضحى","الشرح","التين","العلق","القدر","البينة","الزلزلة","العاديات",
        "القارعة","التكاثر","العصر","الهمزة","الفيل","قريش","الماعون","الكوثر","الكافرون","النصر",
        "المسد","الإخلاص","الفلق","الناس")
    val SURA_AYAH_COUNTS = intArrayOf(
        7,286,200,176,120,165,206,75,129,109,123,111,43,52,99,128,111,110,98,135,112,78,118,64,77,
        227,93,88,69,60,34,30,73,54,45,83,182,88,75,85,54,53,89,59,37,35,38,29,18,45,60,49,62,55,
        78,96,29,22,24,13,14,11,11,18,12,12,30,52,52,44,28,28,20,56,40,31,50,40,46,42,29,19,36,25,
        22,17,19,26,30,20,15,21,11,8,8,19,5,8,8,11,11,8,3,9,5,4,7,3,6,3,5,4,5,6)
    @Volatile private var db: SQLiteDatabase? = null
    /**
     * v10-18: نسخة قاعدة المصحف تُفحص بالحجم والسلامة وتُستعاد من حزمة التطبيق عند أي تلف.
     *
     * ١٨ ديسمبر ٢٠٢٦: المصدر بقى يُسأل عليه (`Packs.source`) بدل ما يكون `assets` مفروضًا:
     * لو حزمة نص المصحف متنزّلة، النسخة بتتاخد من ملفها جوّه الحزمة (وبتتحقّق قبلها)؛ ولو
     * لأ، من الأصل زي ما كان. ولو الاتنين مش موجودين، الرسالة بتقول إن المحتوى بيتنزّل — مش
     * `FileNotFoundException` من جوه `AssetManager` ولا شاشة فاضية.
     */
    // ٢٣ ديسمبر ٢٠٢٦ — **الكاش بيتفحص إنه لسه مفتوح قبل ما يترجّع.**
    // `Data31Test.khatmaAdvancesAndCountsAndSurvivesNewPrefsObject` وقع بـ
    // `IllegalStateException: Cannot perform this operation because the connection pool
    // has been closed` جوه `QuranDb.ayahs`: نسخة `db` متخزّنة من اختبار سابق، وRobolectric
    // بيعمل application جديد لكل اختبار فيتقفل الـpool — والمرجع القديم بيفضل في الكاش.
    // الترجيع بلا فحص = استخدام اتصال مقفول. الفحص هنا بيعيد الفتح بدل ما يقع.
    fun get(ctx: Context): SQLiteDatabase = (db?.takeIf { it.isOpen }) ?: synchronized(this) {
        db?.takeIf { it.isOpen }?.let { return it }
        db = null
        val f = File(ctx.getDatabasePath("quran.db").path)
        val src = Packs.source(ctx, PACK, ASSET)
        if (src is Packs.Source.Missing) throw ContentNotReady(notReadyMessage(src), PACK)
        val sourceSize = when (src) {
            is Packs.Source.Installed -> try { src.file.length() } catch (e: Throwable) { -1L }
            is Packs.Source.Bundled -> try { ctx.assets.openFd(src.assetPath).use { it.length } } catch (e: Throwable) { -1L }
            is Packs.Source.Missing -> -1L
        }
        var ok = f.exists() && (sourceSize < 0 || f.length() == sourceSize)
        if (ok) try {
            SQLiteDatabase.openDatabase(f.path, null, SQLiteDatabase.OPEN_READONLY).use { d ->
                d.rawQuery("SELECT count(*) FROM ayahs", null).use { c -> c.moveToFirst() }
            }
        } catch (e: Throwable) { ok = false }
        if (!ok) {
            try { db?.close(); db = null; f.delete() } catch (e: Throwable) {}
            f.parentFile?.mkdirs()
            copyTo(ctx, src, f)
            com.daftari.app.tools.T.logEvent(ctx, "heal", "quran.db restored")
        }
        SQLiteDatabase.openDatabase(f.path, null, SQLiteDatabase.OPEN_READONLY).also { db = it }
    }

    /** نسخ المصدر (ملف حزمة أو أصل) لمكان القاعدة. */
    private fun copyTo(ctx: Context, src: Packs.Source, dest: File) {
        when (src) {
            is Packs.Source.Installed -> src.file.inputStream().use { inp -> dest.outputStream().use { inp.copyTo(it) } }
            is Packs.Source.Bundled -> ctx.assets.open(src.assetPath).use { inp -> dest.outputStream().use { inp.copyTo(it) } }
            is Packs.Source.Missing -> throw ContentNotReady(notReadyMessage(src), PACK)
        }
    }

    private fun notReadyMessage(src: Packs.Source.Missing): String =
        if (src.state == com.daftari.app.data.packs.PackState.NOT_PUBLISHED) PackPrompt.NOT_PUBLISHED
        else PackPrompt.DOWNLOADING

    fun ayahCount(ctx: Context, sura: Int): Int = SURA_AYAH_COUNTS[sura - 1]

    /** نص آية واحدة كما هو في القاعدة — يستخدمه قارئ الكتب لعرض الآية المقتبسة. */
    fun ayahText(ctx: Context, sura: Int, ayah: Int): String? =
        get(ctx).rawQuery("SELECT text FROM ayahs WHERE sura=? AND ayah=?", arrayOf("$sura", "$ayah")).use {
            if (it.moveToFirst()) it.getString(0) else null
        }
    fun ayahs(ctx: Context, sura: Int): List<Pair<Int, String>> {
        val c = get(ctx).rawQuery("SELECT ayah, text FROM ayahs WHERE sura=? ORDER BY ayah", arrayOf("$sura"))
        val out = mutableListOf<Pair<Int, String>>()
        while (c.moveToNext()) out.add(c.getInt(0) to c.getString(1))
        c.close(); return out
    }
    /**
     * v28: البحث في الذاكرة، لا في عمود search المخزَّن.
     * العمود ده كان نسخة مطبَّعة من النص تختلف عن الأصل في ٦٢٣٥ آية،
     * فأي قارئ يبني عليها بيقرأ نصًا غير المصحف. التطبيع بقى وقت القراءة فقط،
     * والنص المعروض هو نص الآية كما هي في القاعدة.
     */
    private class Ay(val sura: Int, val ayah: Int, val text: String, val norm: String)
    @Volatile private var index: List<Ay>? = null
    private fun index(ctx: Context): List<Ay> = index ?: synchronized(this) {
        index ?: run {
            val out = ArrayList<Ay>(6236)
            get(ctx).rawQuery("SELECT sura, ayah, text FROM ayahs ORDER BY sura, ayah", null).use { c ->
                while (c.moveToNext()) {
                    val raw = c.getString(2) ?: ""
                    // ١ يناير ٢٠٢٧ — **البسملة مش جزء من الآية ١** (ما عدا الفاتحة). القاعدة
                    // بتحفظ نص تنزيل بالحرف، فالبحث كان بيلاقي «بسم الله» في أول آية من ١١٣
                    // سورة ويعرضها كأنها جزء من الآية — نتيجة غلط ومضلّلة. الفصل في الفهرس
                    // مرة واحدة، بنفس `stripBasmala` اللي بيستخدمها العرض.
                    val t = com.daftari.app.tasmee.SurahPosition.stripBasmala(c.getInt(0), raw)
                    out.add(Ay(c.getInt(0), c.getInt(1), t, normalize(t)))
                }
            }
            index = out
            out
        }
    }
    fun search(ctx: Context, normQuery: String): List<Triple<Int, Int, String>> {
        val q = normQuery.trim()
        if (q.isEmpty()) return emptyList()
        val out = ArrayList<Triple<Int, Int, String>>(60)
        for (r in index(ctx)) {
            if (com.daftari.app.library.SearchText.matchesPrefix(r.text, q)) {
                out.add(Triple(r.sura, r.ayah, r.text))
                if (out.size >= 60) break
            }
        }
        return out
    }
    fun normalize(t: String): String {
        var s = t.replace(Regex("[\\u064B-\\u065F\\u0670\\u06D6-\\u06ED]"), "")
        s = s.replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا').replace('ٱ', 'ا').replace('ى', 'ي').replace('ة', 'ه')
        return s
    }
}
