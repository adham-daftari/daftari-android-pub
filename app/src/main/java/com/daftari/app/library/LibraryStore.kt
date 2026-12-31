package com.daftari.app.library

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.content.ContentValues

/**
 * فهرس المكتبة على القرص (SQLite FTS4).
 *
 * السبب: الفهرس في الذاكرة مات بـOutOfMemoryError على 66,354 سجل (235 ميجا JSONL)، لأن النص
 * في الذاكرة بيتخزن UTF-16 (ضعف الحجم) وفوقه الـpostings. SQLite FTS بيحل ده من أصله:
 * الفهرس على القرص، والذاكرة ثابتة مهما كبر المحتوى.
 *
 * النص المطبَّع (SearchText) هو اللي بيتفهرس، فالبحث يلاقي «صلى الله عليه وسلم» في صفحة فيها
 * الرمز ﷺ وبالعكس. النص الأصلي محفوظ في جدول السجلات للعرض والمقتطف، مش للبحث.
 */
class LibraryStore(private val appContext: Context, name: String = "library.db") :
    SQLiteOpenHelper(appContext.applicationContext, name, null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE records(
                 id INTEGER PRIMARY KEY AUTOINCREMENT,
                 book_id TEXT NOT NULL, book_title TEXT NOT NULL, author TEXT NOT NULL,
                 volume TEXT NOT NULL, page TEXT NOT NULL, page_label TEXT NOT NULL,
                 hadith TEXT NOT NULL, chapter TEXT NOT NULL, record_no INTEGER NOT NULL,
                 src_file TEXT NOT NULL, src_line INTEGER NOT NULL,
                 volume_order INTEGER NOT NULL, snippet TEXT NOT NULL)"""
        )
        // content='' مقصودة: النص المطبَّع مطلوب للبحث (MATCH) بس، مش للعرض. من غيرها
        // SQLite بيخزّن نسخة كاملة منه في جدول search_content — قِسناها 183 ميجا زيادة
        // (الفهرس 287 ميجا بدل ~90) على نفس المحتوى.
        db.execSQL("""CREATE VIRTUAL TABLE search USING fts4(body_norm, content='', tokenize=unicode61)""")
        db.execSQL("CREATE INDEX idx_records_book ON records(book_id)")
        // ٢٤ ديسمبر ٢٠٢٦ — القيد اللي بيمنع التكرار من أصله. اتقاس في CI على `9caed8e`:
        // declared=138,983 و actual=264,312 على نفس الملف — أي **بانيين اشتغلوا على نفس
        // الفهرس** (تست بينشئ LibraryStore، وLibraryBoot اللي بينادى من DaftariApp.onCreate).
        // `records` مكانش فيه أي قيد فكان كل باني بيحط صفوفه، والعدّاد بيقول رقم واحد بس.
        // القيد هنا بيخلّي التكرار **مستحيل** مش ممسوك، والعدّاد بعد كده بيساوي الصفوف.
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_records_unique ON records(book_id, src_file, src_line)")
        // ٢٤ ديسمبر ٢٠٢٦ — مطابقات الآيات جوّه نص الكتاب، محسوبة **مرة واحدة وقت
        // الفهرسة** ومخزّنة هنا. القارئ بيسأل بالبصمة (نص السجل) مش بالنص المطبَّع،
        // فما فيش أي مطابقة وقت فتح الصفحة.
        ensureAyahTable(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS search")
        db.execSQL("DROP TABLE IF EXISTS records")
        onCreate(db)
    }

    /**
     * هل الفهرس مبني وصالح للاستخدام؟
     *
     * **١٤ ديسمبر ٢٠٢٦:** كان الفحص مفتاح واحد في `meta` — أي ملف مبني غلط (جدول ناقص، أو عدّاد
     * بلا صفوف) كان بيتحسب سليم، والنتيجة بحث بيرجّع صفر في سكوت، وده أسوأ من البناء من الأول
     * لأن البناء بينتهي بحاجة صح. الفحص بقى تلات حاجات: الجداول التلاتة موجودة، وعدد صفوف
     * `records` مطابق للعدّاد المخزّن، واستعلام MATCH حقيقي بيرجّع صف.
     */
    fun isBuilt(): Boolean {
        try {
            val db = readableDatabase
            val tables = db.rawQuery(
                "SELECT count(DISTINCT name) FROM sqlite_master WHERE name IN ('records','search','meta')",
                null
            ).use { if (it.moveToFirst()) it.getInt(0) else 0 }
            if (tables < 3) return false
            val declared = db.rawQuery("SELECT value FROM meta WHERE key='records_indexed'", null)
                .use { if (it.moveToFirst()) it.getInt(0) else -1 }
            if (declared <= 0) return false
            val actual = db.rawQuery("SELECT count(*) FROM records", null)
                .use { if (it.moveToFirst()) it.getInt(0) else -1 }
            if (actual != declared) return false
            // `docid` مش عمود محتوى: الجدول content='' ومينفعش تقرا منه نص، لكن MATCH وdocid شغالين.
            return db.rawQuery("SELECT docid FROM search WHERE search MATCH ? LIMIT 1", arrayOf("\"الله\""))
                .use { it.moveToFirst() }
        } catch (e: Throwable) {
            return false // جدول ناقص أو ملف مش متسق: الفهرس مش صالح
        }
    }

    /**
     * يبني الفهرس كتابًا كتابًا ويكتب تقدّمه في `meta` بعد كل كتاب.
     * لو التطبيق اتقفل في النص، البناء بيكمّل من الكتاب اللي وقف عنده بدل ما يبدأ من الصفر —
     * بناء 66 ألف سجل من الأول كل مرة معناه إن المستخدم مش هيكمّل أبدًا.
     */
    /**
     * كتاب بمرجعه: النص بيتفتح عند الطلب وبيتقفل بعد الكتاب — مش محمول في الذاكرة.
     * ١٩ ديسمبر ٢٠٢٦: [LibraryBoot.readBooks] كان بيرجّع نص كل كتاب في `Triple`،
     * يعني ٢١٤ ميجا نص في الذاكرة قبل ما الفهرس يبدأ (القياس: +١٦١٬٨٧٨KB على LibraryFragment
     * و+١٥٧٬٧٦٣KB على LibScreenFragment).
     */
    class BookSource(
        val id: String,
        val file: String,
        /** حجم الملف بالبايت (‏-١ لو مش معروف) — بصمة الاستئناف في `ayahscan:<file>`. */
        val size: Long = -1L,
        private val consume: ((Sequence<String>) -> Unit) -> Unit
    ) {
        fun forEachLine(block: (Sequence<String>) -> Unit) = consume(block)
    }

    /**
     * ٢٥ ديسمبر ٢٠٢٦ — `db.beginTransaction()` بإعادة محاولة على `SQLITE_BUSY` **بس**.
     * الكود ٥ هو المقفول؛ أي استثناء تاني بيطلع فورًا ومش بيتخفي ورا retry.
     * ٣ محاولات: ٥٠ · ٢٠٠ · ٨٠٠ مللي — المجموع ~١ ثانية، أقل من زمن البناء (٦٫٥ث)
     * فالمستخدم مش حاسس بحاجة، ومفيش `while(true)` يعلّق الشاشة للأبد.
     */
    private fun beginWithBusyRetry(db: SQLiteDatabase) {
        var attempt = 0
        val waits = longArrayOf(50L, 200L, 800L)
        while (true) {
            try {
                db.beginTransaction()
                if (attempt > 0) android.util.Log.i("LIBRARY_BUSY", "beginTransaction ok after retry=" + attempt)
                return
            } catch (e: android.database.SQLException) {
                val code = (e as? android.database.sqlite.SQLiteException)?.let { sqliteCode(it) } ?: -1
                if (code != 5 || attempt >= waits.size) {
                    android.util.Log.e("LIBRARY_BUSY", "beginTransaction failed code=" + code + " retry=" + attempt + " msg=" + e.message)
                    throw e
                }
                try { Thread.sleep(waits[attempt]) } catch (x: InterruptedException) { Thread.currentThread().interrupt() }
                attempt++
            }
        }
    }

    /** كود SQLite من رسالة الاستثناء — أندرويد مش بيحطه في خاصية، بيكتبه في النص. */
    private fun sqliteCode(e: android.database.sqlite.SQLiteException): Int {
        val m = Regex("""\((?:code\s*)?(\d+)\)""").find(e.message ?: "") ?: return -1
        return m.groupValues[1].toIntOrNull() ?: -1
    }

    /** توافق: كتاب بنصه كامل. بيستخدمه الاختبار وأدوات البناء اللي بتبني من نصوص صغيرة. */
    fun buildResumable(books: List<Triple<String, String, String>>, onProgress: (Int, Int) -> Unit = { _, _ -> }): BuildResult =
        buildResumableRefs(
            books.map { t -> BookSource(t.first, t.second) { block -> block(t.third.lineSequence()) } },
            onProgress
        )

    /**
     * يبني الفهرس كتابًا كتابًا ويكتب تقدّمه في `meta` بعد كل كتاب.
     * لو التطبيق اتقفل في النص، البناء بيكمّل من الكتاب اللي وقف عنده بدل ما يبدأ من الصفر —
     * بناء 66 ألف سجل من الأول كل مرة معناه إن المستخدم مش هيكمّل أبدًا.
     *
     * ١٩ ديسمبر ٢٠٢٦ (الذاكرة):
     * - النص بيتقرا سطر سطر جوه الحلقة، والكتاب اللي خلص بيتساب — بدل ما كل الكتب تتحمّل مع بعض.
     * - معاملة لكل كتاب، مش معاملة للكل: ٦٦ ألف سجل في معاملة واحدة كان بيكبّر الـjournal
     *   والـpage cache مع بعض. البطء البسيط مقابل ذاكرة أقل، والاستئناف موجود فمفيش خسارة.
     * - عدّاد بدل `HashSet` بكل معرّفات الكتب، و`books_indexed` من العدّاد بدل استعلام لكل كتاب.
     */
    fun buildResumableRefs(books: List<BookSource>, onProgress: (Int, Int) -> Unit = { _, _ -> }): BuildResult {
        val db = writableDatabase
        db.execSQL("CREATE TABLE IF NOT EXISTS meta(key TEXT PRIMARY KEY, value TEXT NOT NULL)")
        // ٢٠٢٦/١٢/٢٠ — إصلاح جوهري: مفتاح «خلصت» كان بمعرّف الكتاب، والمعرّف = اسم الملف قبل
        // أول نقطة، فكل أجزاء الكتاب بتاخد نفس المعرّف (1673_fath-al-bari.001/.002/.003/.004).
        // النتيجة: الجزء الأول بس اللي بيتفهرس. المقيس بعدّ أسطر فعلي: فتح الباري ٢١١٦ من ٧٥٠٨
        // (٥٣٩٢ سجل ضايع)، المغني ٢١٩٩، المجموع ٨٦٦، البداية والنهاية ٥٢٥ = ٨٩٨٢ سجل في أربع كتب.
        // دلوقتي المفتاح **اسم الملف** (b.file)، والكتب بتتعدّ من مفاتيح `bid:` مش من عدد الملفات.
        // الترقية بتمسح الفهرس القديم مرة واحدة: بدون المسح، فهرسة الأجزاء الباقية بتكرّر السجلات.
        val version = db.rawQuery("SELECT value FROM meta WHERE key='index_version'", null).use {
            if (it.moveToFirst()) it.getInt(0) else 0
        }
        if (version < 3) {
            // ٢٠٢٦/١٢/٢٠ — العيب اللي كان بيمنع بناء الفهرس من أصله: `search` جدول fts4 بـ
            // content='' (contentless)، وSQLite بيرفض `DELETE FROM` عليه: «SQL logic error».
            // يعني أول بناء على أي جهاز كان بيرمي استثناء هنا، والفهرس ما كانش بيتبني أبدًا
            // والقراءة تفضل فاضية. اتقاس على sqlite 3.37: DELETE على contentless بيفشل،
            // وDROP + CREATE + INSERT + MATCH + 'optimize' كلهم شغالين.
            // المسح الصح لجدول contentless = يتشال ويتعمل من جديد.
            db.execSQL("DELETE FROM records")
            db.execSQL("DROP TABLE IF EXISTS search")
            db.execSQL("CREATE VIRTUAL TABLE search USING fts4(body_norm, content='', tokenize=unicode61)")
            db.execSQL("DELETE FROM meta")
            db.execSQL("INSERT OR REPLACE INTO meta(key,value) VALUES('index_version','3')")
            // ٢٤ ديسمبر ٢٠٢٦ — الترقية لـ٣ بتضيف القيد الفريد. الفهرس القديم فيه صفوف مكرّرة
            // (المسح فوق بيمسحها)، و`CREATE UNIQUE INDEX` على جدول فيه تكرار بيفشل، فالترتيب
            // هنا مقصود: مسح ثم قيد.
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_records_unique ON records(book_id, src_file, src_line)")
        }
        val done = doneBooks()
        var indexed = countRecords()
        // chars_indexed بيتقرأ من الفهرس ويتزاد عليه: البناء قابل للاستئناف، ولو بدأنا من
        // صفر في كل نداء الرقم المخزّن هيبقى بتاع آخر نداء بس (قِسنا ده: 13,607 حرف).
        var chars = existingChars()
        // seen = الكتب المحسوبة كلها (المكتملة قبل كده + اللي بتخلص دلوقتي). بيبدأ بعدد
        // اللي في meta عشان books_indexed ما يعدّش الكتاب مرتين.
        var seen = doneBookIds()
        // ٢٠٢٦/١٢/٢٠ — عدّ الأسطر الفعلية لكل ملف بجانب السجلات اللي دخلت، عشان المطابقة
        // تبقى رقم مقيس مش تقدير: INDEX_FILE لكل ملف، وINDEX_TOTAL في الآخر.
        var linesTotal = 0
        var filesDone = 0
        for (b in books) {
            if (done.contains(b.file)) continue
            // ٢٦ ديسمبر ٢٠٢٦ — **كتابة سجل سجل بدل تجميع الكتاب كله في الرام.**
            // قبل كده: `parseLines` تبني `LibraryBook.items` كامل ثم نكتب. الذروة = أكبر
            // كتاب واحد بعد التحويل لكائنات (~٥٠–٧٠ ميجا لشرح النووي ١٢ ميجا).
            // دلوقتي: كل سجل بيتكتب أول ما يتقري، والذروة ~سجل واحد.
            var bookTitle = b.id
            var bookAuthor = ""
            var itemsN = 0
            var lineCount = 0
            // ٢٥ ديسمبر ٢٠٢٦ — **`SQLITE_BUSY` مش عيب تست، ده مسار مستخدم.**
            // `LibraryBoot.open()` كانت بتعمل `LibraryStore` جديد كل نداء، وكل
            // `SQLiteOpenHelper` بيفتح اتصاله. فشاشة بتفتح المكتبة وقت البناء (٦٫٥ ثانية
            // أول تشغيل) بتعمل اتصالين على نفس `library-fts.db` ⇒ `database is locked`.
            // المستخدم يشوف مكتبة فاضية بدل ما يستنى ثانية.
            // الإصلاح: كاش في `LibraryBoot.open()` (يمنع التصادم) + إعادة محاولة محدودة هنا
            // (بتعالجه لو حصل من مسار تاني). **٣ محاولات بس، على `SQLITE_BUSY` بالكود ٥ بس.**
            beginWithBusyRetry(db)
            try {
                b.forEachLine { lines ->
                  val (t, a, n) = LibraryJson.streamLines(b.id, lines.onEach { lineCount++ }, b.file,
                        onHeader = { ht, ha -> bookTitle = ht; bookAuthor = ha }) { it ->
                    val cv = ContentValues().apply {
                        put("book_id", b.id); put("book_title", bookTitle); put("author", bookAuthor)
                        put("volume", it.volume); put("page", it.page); put("page_label", it.pageLabel)
                        put("hadith", it.hadithNumber); put("chapter", it.chapter)
                        put("record_no", it.recordNumber)
                        put("src_file", it.srcFile); put("src_line", it.srcLine)
                        put("volume_order", LibraryOrder.volumeOrder(it.volume))
                        // مقتطف ثابت ~240 حرف جوه الفهرس: البحث بيرجّعه مع النتيجة من غير ما يلمس
                        // ملفات الحزمة. النص الكامل بيتقرا بس لما المستخدم يفتح السجل.
                        put("snippet", SearchText.collapseSpaces(it.text).take(240))
                    }
                    // ٢٤ ديسمبر ٢٠٢٦ — `CONFLICT_IGNORE` مش `insert` عادي: مع القيد الفريد،
                    // الصف المكرّر بيرجع -1، وساعتها **مش بنعدّه** ومش بنحط له صف في `search`.
                    // قبل كده العدّاد كان بيزيد والصف مبيتزودش (أو بيتزود مرتين من بانيين)،
                    // والنتيجة `isBuilt()` تقول «مش مبني» على فهرس فيه ٢٦٤ ألف صف.
                    val rowId = db.insertWithOnConflict(
                        "records", null, cv, SQLiteDatabase.CONFLICT_IGNORE
                    )
                    if (rowId >= 0L) {
                        db.execSQL(
                            "INSERT INTO search(docid, body_norm) VALUES(?, ?)",
                            arrayOf(rowId, SearchText.norm(it.text))
                        )
                        indexed++
                        chars += it.text.length
                        // ٢٤ ديسمبر ٢٠٢٦ — المطابقة وقت الفهرسة نفسها، للفهرس اللي بيتبني
                        // على الجهاز. الفهرس الجاهز بيتغطى بـ`scanAyahs`.
                        try {
                            val h = AyahInBook.hits(appContext, it.text)
                            if (h.isNotEmpty()) putHits(db, AyahInBook.hash(it.text), h)
                        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
                    }
                  }
                  bookTitle = t; bookAuthor = a; itemsN = n
                }
                filesDone++
                linesTotal += lineCount
                android.util.Log.e(
                    "INDEX_FILE",
                    "id=" + b.id + " file=" + b.file + " lines=" + lineCount +
                        " items=" + itemsN + " title=" + bookTitle
                )
                if (itemsN == 0) { db.setTransactionSuccessful(); continue }
                db.execSQL("INSERT OR IGNORE INTO meta(key,value) VALUES('done:'||?, '1')", arrayOf(b.file))
                db.execSQL("INSERT OR IGNORE INTO meta(key,value) VALUES('bid:'||?, '1')", arrayOf(b.id))
                seen = doneBookIds()
                // ٢٤ ديسمبر ٢٠٢٦ — العدّاد = **صفوف الفهرس**، مش اللي النَداء ده زادهم.
                // اتقاس على `3f73bf6`: بانيين على نفس الملف، والتاني كل صفوفه اترفضت
                // (CONFLICT_IGNORE) فعدّاده وقف عند 19,855 والفهرس فيه ٢٦٤ ألف. الرقم اللي
                // بيتكتب لازم يوصف الملف، مش الشوط اللي كتبه.
                db.execSQL("INSERT OR REPLACE INTO meta(key,value) VALUES('records_indexed', ?)", arrayOf(countRecords().toString()))
                db.execSQL("INSERT OR REPLACE INTO meta(key,value) VALUES('books_indexed', ?)", arrayOf(seen.toString()))
                db.execSQL("INSERT OR REPLACE INTO meta(key,value) VALUES('chars_indexed', ?)", arrayOf(chars.toString()))
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
            onProgress(seen, indexed)
        }
        val totalRows = countRecords()
        db.execSQL("INSERT OR REPLACE INTO meta(key,value) VALUES('records_indexed', ?)", arrayOf(totalRows.toString()))
        db.execSQL("INSERT OR REPLACE INTO meta(key,value) VALUES('books_indexed', ?)", arrayOf(seen.toString()))
        db.execSQL("INSERT OR REPLACE INTO meta(key,value) VALUES('chars_indexed', ?)", arrayOf(chars.toString()))
        // تكرار = نفس (الكتاب، الملف، السطر) مرتين. لازم صفر بعد أي إعادة بناء.
        val dup = try {
            db.rawQuery(
                "SELECT count(*) FROM (SELECT 1 FROM records GROUP BY book_id, src_file, src_line HAVING count(*) > 1)",
                null
            ).use { if (it.moveToFirst()) it.getInt(0) else -1 }
        } catch (e: Throwable) { -1 }
        android.util.Log.e(
            "INDEX_TOTAL",
            "books=" + seen + " inserted_now=" + indexed + " rows_in_db=" + totalRows +
                " files=" + filesDone + " lines_read=" + linesTotal +
                " diff=" + (linesTotal - indexed) + " dup=" + dup
        )
        // اللي بيرجع للنداء هو إجمالي الفهرس — نفس الرقم اللي اتكتب في `meta`، عشان
        // `isBuilt()` والاختبار والتقرير يقروا رقم واحد.
        return BuildResult(seen, totalRows, chars)
    }

    /** الكتب المكتملة كما هي مخزّنة في الفهرس (للاختبارات وأدوات البناء). */
    fun rawDone(): Set<String> = doneBooks()

    private fun doneBooks(): Set<String> = try {
        readableDatabase.rawQuery("SELECT key FROM meta WHERE key LIKE 'done:%'", null).use { c ->
            val out = HashSet<String>()
            while (c.moveToNext()) out.add(c.getString(0).removePrefix("done:"))
            out
        }
    } catch (e: Throwable) { emptySet() }

    /** عدد الكتب المفهرسة فعلًا — مفاتيح `bid:` مش عدد الملفات (كتاب بأربع أجزاء = كتاب). */
    private fun doneBookIds(): Int = try {
        readableDatabase.rawQuery("SELECT count(*) FROM meta WHERE key LIKE 'bid:%'", null).use {
            if (it.moveToFirst()) it.getInt(0) else 0
        }
    } catch (e: Throwable) { 0 }

    private fun existingChars(): Long = try {
        readableDatabase.rawQuery("SELECT value FROM meta WHERE key='chars_indexed'", null).use {
            if (it.moveToFirst()) it.getLong(0) else 0L
        }
    } catch (e: Throwable) { 0L }

    /**
     * دمج مقاطع FTS ثم VACUUM بعد اكتمال البناء.
     * البناء على دفعات بيسيب مقاطع كتير مش مدموجة (الفهرس بيطلع 280 ميجا بدل ~90)،
     * والبناء المعطّل بيسيب صفحات حرة (قِسنا 55 ميجا). الاتنين بيتصلحوا هنا.
     */
    fun compact() {
        try { writableDatabase.execSQL("INSERT INTO search(search) VALUES('optimize')") } catch (e: Throwable) { }
        try { writableDatabase.execSQL("VACUUM") } catch (e: Throwable) { }
    }

    private fun countRecords(): Int = try {
        readableDatabase.rawQuery("SELECT count(*) FROM records", null).use { if (it.moveToFirst()) it.getInt(0) else 0 }
    } catch (e: Throwable) { 0 }

    /** عدّادات مقروءة من الفهرس نفسه — هي اللي تتقال، مش تقديرات. */
    fun counts(): Triple<Int, Int, Long> {
        val db = readableDatabase
        fun meta(k: String): Long = db.rawQuery("SELECT value FROM meta WHERE key=?", arrayOf(k)).use {
            if (it.moveToFirst()) it.getLong(0) else 0L
        }
        val rows = db.rawQuery("SELECT count(*) FROM records", null).use { if (it.moveToFirst()) it.getInt(0) else 0 }
        return Triple(meta("books_indexed").toInt(), rows, meta("chars_indexed"))
    }

    /**
     * البحث. النص نفسه مش مخزّن في الفهرس (ده اللي بيخلي الفهرس 120 ميجا بدل 370)،
     * فالمقتطف بيتقرا من مصدر النص عبر [bodyOf] بموضع (ملف الكتاب، رقم السجل).
     */
    fun search(query: String, limit: Int = 50, bodyOf: (String, Int) -> String? = { _, _ -> null }): List<LibraryHit> {
        val terms = SearchText.tokenize(query)
        if (terms.isEmpty()) return emptyList()
        // كل الكلمات لازم تكون موجودة (AND) — FTS4 بيستخدم AND ضمنيًا في المسافة.
        val match = terms.joinToString(" ") { "\"$it\"" }
        val sql = """SELECT r.book_id, r.book_title, r.chapter, r.volume, r.page, r.page_label, r.src_file, r.src_line, r.snippet, r.record_no
                     FROM search s JOIN records r ON r.id = s.docid
                     WHERE search MATCH ? LIMIT ?"""
        return readableDatabase.rawQuery(sql, arrayOf(match, limit.toString())).use { c ->
            val out = ArrayList<LibraryHit>(limit)
            while (c.moveToNext()) {
                val fromIndex = c.getString(8) ?: ""
                var body = fromIndex.ifBlank { bodyOf(c.getString(6), c.getInt(7)) ?: "" }
                // المقتطف المخزّن في الفهرس أول ~240 حرف من السجل بس. لو المطابقة بعد كده،
                // المقتطف كان بيطلع من غير الكلمة اللي المستخدم بيدوّر عليها (شوفناه في صورة:
                // نتيجة «الصبر» ومفيش «الصبر» في المقتطف). في الحالة دي بنقرا النص الكامل.
                if (body.isNotEmpty() && SearchText.indexOfTerm(body, terms) < 0) {
                    val full = bodyOf(c.getString(6), c.getInt(7))
                    if (!full.isNullOrEmpty()) body = full
                }
                val item = LibraryItem(
                    bookId = c.getString(0), volume = c.getString(3), page = c.getString(4),
                    chapter = c.getString(2), text = body, pageLabel = c.getString(5)
                )
                out.add(
                    LibraryHit(
                        bookId = c.getString(0), bookTitle = c.getString(1), chapter = c.getString(2),
                        volume = c.getString(3), page = c.getString(4),
                        snippet = snippet(body, terms),
                        score = terms.size, location = LibraryLocation.of(item, false),
                        recordNumber = c.getInt(9),
                        // ٦ = src_file (٧ = src_line) — نفس ترتيب الـSELECT فوق.
                        srcFile = c.getString(6)
                    )
                )
            }
            out
        }
    }

    /**
     * سجلات كتاب بترتيب القراءة: المجلد الأمامي (المقدمة/تقديم) الأول، وبعدها المجلدات
     * بأرقامها، وجوه كل مجلد بترتيب صفحاته، والسجلات اللي على نفس الصفحة بترتيبها الأصلي.
     * ترتيب الملف نفسه مش ترتيب قراءة: في البخاري السجلات بتتبادل بين المقدمة والمتن.
     */
    fun bookRecords(bookId: String, offset: Int = 0, limit: Int = 0): List<LibraryItem> {
        // ٢٠ ديسمبر ٢٠٢٦ — القارئ بيقرا نافذة صغيرة (٤٠ سجل) بدل الكتاب كله،
        // و`src_file`/`src_line` بيتعبّوا عشان النص يتجاب سطر واحد من الملف
        // (نفس اللي `LibraryBoot.bodyReader` بيعمله في البحث).
        val sql = """SELECT volume, page, page_label, chapter, record_no, src_file, src_line
                     FROM records WHERE book_id = ?
                     ORDER BY volume_order ASC, CAST(page AS INTEGER) ASC, record_no ASC""" +
            (if (limit > 0) " LIMIT $limit OFFSET ${if (offset > 0) offset else 0}" else "")
        return readableDatabase.rawQuery(sql, arrayOf(bookId)).use { c ->
            val out = ArrayList<LibraryItem>()
            while (c.moveToNext()) {
                out.add(
                    LibraryItem(
                        bookId = bookId, volume = c.getString(0), page = c.getString(1),
                        chapter = c.getString(3), text = "", recordNumber = c.getInt(4),
                        pageLabel = c.getString(2), srcFile = c.getString(5) ?: "", srcLine = c.getInt(6)
                    )
                )
            }
            out
        }
    }

    /**
     * ٢٠٢٦/١٢/٢٠ — معرّف الفهرس من عنوان الكتالوج.
     *
     * الكتالوج بيعرّف الكتب بمعرّفات سلَج (`usd`)، والفهرس مفهرس برقم الشاملة (`2348`).
     * القارئ كان بيبعت معرّف الكتالوج لجدول `records` فيرجّع صفر سجل → كل كتاب من
     * شاشة التصنيف بيفتح بلانكو. المطابقة بالعنوان، وأطول بادئة مشتركة ≥ ٨ حروف.
     */
    fun indexIdForTitle(catalogTitle: String): String {
        val want = normTitle(catalogTitle)
        if (want.length < 4) return ""
        var best = ""
        try {
            readableDatabase.rawQuery("SELECT book_id, book_title FROM records GROUP BY book_id", null).use { c ->
                while (c.moveToNext()) {
                    val id = c.getString(0) ?: continue
                    val t = normTitle(c.getString(1) ?: continue)
                    // ٢٠٢٦/١٢/٢٠ — **مطابقة كاملة فقط**: البادئة المشتركة كانت ممكن تفتح
                    // كتاب بمتن كتاب تاني تحت عنوان صح. لو أكتر من مطابق → مفيش تحويل.
                    if (t == want) { if (best.isEmpty()) best = id else return "" }
                }
            }
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        return best
    }

    private fun normTitle(s: String): String {
        val sb = StringBuilder(s.length)
        for (ch in s) {
            val c = ch.code
            if ((c in 0x0610..0x061A) || (c in 0x064B..0x065F) || c == 0x0670 || c == 0x0640) continue
            when (ch) {
                'أ', 'إ', 'آ', 'ٱ' -> sb.append('ا')
                'ى' -> sb.append('ي')
                'ة' -> sb.append('ه')
                else -> if (!ch.isWhitespace()) sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * ٢٠٢٦/١٢/٢٠ — **المعرّف الرقمي مقابل معرّف الفهرس.**
     * الفهرس بيعرّف الكتب بـ`<رقم الشاملة>_<slug>` (مثلًا `2348_riyad-salihin`)، والهارنس
     * ومسارات التنقل بتبعث الرقم لوحده (`2348`). `bookRecordCount("2348")` = صفر، فالقارئ
     * كان بيفتح فاضي ويقول «مش مفهرس» — وده اللي خلّى العطل يبان كأنه محتوى ناقص.
     * المطابقة هنا **واحدة بالظبط**: رقم + شرطة سفلية + أي حاجة. لو أكتر من كتاب طابق → null.
     */
    fun bookIdByNumericPrefix(num: String): String? {
        if (num.isEmpty() || num.any { !it.isDigit() }) return null
        return try {
            readableDatabase.rawQuery(
                "SELECT DISTINCT book_id FROM records WHERE book_id GLOB ? LIMIT 3",
                arrayOf(num + "[!_]*")
            ).use { c ->
                val out = ArrayList<String>(3)
                while (c.moveToNext()) out.add(c.getString(0))
                if (out.size == 1) out[0] else null
            }
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e); null }
    }

    /** عدد سجلات الكتاب — الرقم اللي القارئ بيعرضه («سجل ٤٠ من ٣١٢٠»). */
    /** عنوان الكتاب من الفهرس نفسه — القارئ بيفتح بمعرّف من غير عنوان في المسار. */
    fun bookTitleOf(bookId: String): String =
        readableDatabase.rawQuery(
            "SELECT book_title FROM records WHERE book_id = ? AND book_title <> '' LIMIT 1",
            arrayOf(bookId)).use { c -> if (c.moveToFirst()) c.getString(0) else "" }

    /**
     * ٢٤ ديسمبر ٢٠٢٦ — **قايمة كل الكتب المفهرسة**، بمعرّف الفهرس مش بمعرّف الكتالوج.
     *
     * ليه: ٨ كتب في الكتالوج معرّفها (`aqida-tahawiyya`) مش هو معرّفها في الفهرس
     * (`mutoon-aqida-tahawiyya`)، و٨ كتب في الكتالوج مش مربوطة بأي تصنيف. النتيجة
     * إن الكتاب يتلاقى في البحث وما يتلاقاش في الرفّ. القايمة دي بتقرا الفهرس نفسه،
     * فأي كتاب مفهرس بيظهر — مفيش كتاب «موجود ومش موجود» في نفس الوقت.
     */
    fun indexedBooks(): List<Triple<String, String, Int>> = try {
        readableDatabase.rawQuery(
            "SELECT book_id, MIN(book_title), COUNT(*) FROM records GROUP BY book_id ORDER BY book_id",
            null).use { c ->
            val out = ArrayList<Triple<String, String, Int>>()
            while (c.moveToNext()) out.add(Triple(c.getString(0), c.getString(1) ?: "", c.getInt(2)))
            out
        }
    } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e); emptyList() }

    fun bookRecordCount(bookId: String): Int =
        readableDatabase.rawQuery("SELECT COUNT(*) FROM records WHERE book_id = ?", arrayOf(bookId)).use { c ->
            if (c.moveToFirst()) c.getInt(0) else 0
        }

    /** عدد أبواب الكتاب — استعلام واحد رخيص، بيتعرض في قايمة كتب التصنيف. */
    fun bookChapterCount(bookId: String): Int =
        readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM (SELECT DISTINCT chapter FROM records WHERE book_id = ? AND chapter <> '')",
            arrayOf(bookId)).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }

    /**
     * فهرس أبواب الكتاب: (اسم الباب، ترتيب أول سجل فيه) بترتيب القراءة نفسه.
     * بيقرا بيانات الموضع بس (بلا نصوص)، فمش بيحمّل متن الكتاب.
     */
    fun bookToc(bookId: String): List<Pair<String, Int>> {
        val out = ArrayList<Pair<String, Int>>()
        var n = 0
        for (it in bookRecords(bookId)) {
            n++
            val ch = it.chapter.trim()
            if (ch.isEmpty()) continue
            if (out.isEmpty() || out[out.size - 1].first != ch) out.add(ch to n)
        }
        return out
    }

    /** إجمالي نتائج الاستعلام (مش بس المعروض) — الرقم اللي يتقال للمستخدم. */
    fun count(query: String): Int {
        val terms = SearchText.tokenize(query)
        if (terms.isEmpty()) return 0
        val match = terms.joinToString(" ") { "\"$it\"" }
        return readableDatabase.rawQuery(
            "SELECT count(*) FROM search WHERE search MATCH ?", arrayOf(match)
        ).use { if (it.moveToFirst()) it.getInt(0) else 0 }
    }

    /** للاختبار: نفس دالة المقتطف المستخدمة في البحث. */
    internal fun snippetForTest(body: String, terms: List<String>): String = snippet(body, terms)

    private fun snippet(body: String, terms: List<String>): String {
        var at = SearchText.indexOfTerm(body, terms)
        if (at < 0) at = 0
        val start = (at - 60).coerceAtLeast(0)
        val end = (at + 140).coerceAtMost(body.length)
        val cut = SearchText.collapseSpaces(body.substring(start, end))
        return (if (start > 0) "…" else "") + cut + (if (end < body.length) "…" else "")
    }

    // ---------------------------------------------------------------- الآيات

    /** الجدول موجود حتى في فهرس مبني قبل الإضافة (ما بنمسحش الفهرس عشانه). */
    private fun ensureAyahTable(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS ayah_hits(
                 text_hash INTEGER NOT NULL, start INTEGER NOT NULL, end_at INTEGER NOT NULL,
                 sura INTEGER NOT NULL, ayah INTEGER NOT NULL, words INTEGER NOT NULL,
                 exact_match INTEGER NOT NULL, PRIMARY KEY(text_hash, start))"""
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_ayah_hash ON ayah_hits(text_hash)")
    }

    private fun putHits(db: SQLiteDatabase, hash: Long, hits: List<AyahInBook.Hit>): Int {
        var n = 0
        for (h in hits) {
            db.execSQL(
                "INSERT OR REPLACE INTO ayah_hits(text_hash,start,end_at,sura,ayah,words,exact_match) VALUES(?,?,?,?,?,?,?)",
                arrayOf(hash, h.start, h.end, h.sura, h.ayah, h.words, if (h.exact) 1 else 0)
            )
            n++
        }
        return n
    }

    /** مطابقات النص المخزّنة — قراءة صفوف فقط، بلا أي حساب وقت فتح الصفحة. */
    fun ayahHits(hash: Long): List<AyahInBook.Hit> = try {
        readableDatabase.rawQuery(
            "SELECT sura,ayah,start,end_at,words,exact_match FROM ayah_hits WHERE text_hash=? ORDER BY start",
            arrayOf(hash.toString())
        ).use { c ->
            val out = ArrayList<AyahInBook.Hit>(2)
            while (c.moveToNext()) {
                out.add(
                    AyahInBook.Hit(
                        sura = c.getInt(0), ayah = c.getInt(1), start = c.getInt(2),
                        end = c.getInt(3), words = c.getInt(4), exact = c.getInt(5) == 1
                    )
                )
            }
            out
        }
    } catch (e: Throwable) { emptyList() }

    /**
     * مسح مطابقات الآيات على كتب الفهرس — مرة واحدة، كتابًا كتابًا، وقابل للاستئناف
     * بمفتاح `ayahscan:<file>`. بيتنادى بعد ما الفهرس يبقى Ready، فالقارئ بيفتح فورًا
     * والكتب اللي اتفحصت بتتعرض ملوّنة.
     *
     * ليه مش في `buildResumableRefs` بس: الفهرس الجاهز (حزمة `library.fts`) اتبنى قبل
     * الإضافة دي، وأي جهاز عنده فهرس قديم لازم ياخد المطابقات من غير ما يعيد بناء ٦٦
     * ألف سجل.
     */
    fun scanAyahs(ctx: Context, books: List<BookSource>, onProgress: (String, Int) -> Unit = { _, _ -> }) {
        val db = writableDatabase
        ensureAyahTable(db)
        // الفهرس الجاهز ممكن يكون مبني قبل `meta` — الاستئناف محتاجها.
        db.execSQL("CREATE TABLE IF NOT EXISTS meta(key TEXT PRIMARY KEY, value TEXT NOT NULL)")
        // ٢٤ ديسمبر ٢٠٢٦ — المفتاح بيشيل **حجم الملف** مش مجرد اسمه: ملف بنفس الاسم
        // بنص مختلف (تحديث حزمة) لازم يتفحص تاني من نفسه، من غير ما حد يفتكر يمسح `meta`.
        val done = HashMap<String, Long>()
        try {
            db.rawQuery("SELECT key, value FROM meta WHERE key LIKE 'ayahscan:%'", null).use { c ->
                while (c.moveToNext()) {
                    val k = c.getString(0).removePrefix("ayahscan:")
                    done[k] = c.getString(1)?.toLongOrNull() ?: -1L
                }
            }
        } catch (e: Throwable) { }
        var total = 0
        for (b in books) {
            if (done.contains(b.file)) continue
            var hits = 0
            var lines = 0
            try {
                db.beginTransaction()
                b.forEachLine { seq ->
                    for (line in seq) {
                        lines++
                        if (line.isBlank()) continue
                        val o = try { org.json.JSONObject(line) } catch (e: Throwable) { null } ?: continue
                        for (field in arrayOf("text", "sharh")) {
                            val t = o.optString(field, "")
                            if (t.length < 12) continue
                            val h = try { AyahInBook.hits(ctx, t) } catch (e: Throwable) { emptyList() }
                            if (h.isNotEmpty()) hits += putHits(db, AyahInBook.hash(t), h)
                        }
                    }
                }
                db.execSQL(
                    "INSERT OR REPLACE INTO meta(key,value) VALUES('ayahscan:'||?, ?)",
                    arrayOf(b.file, b.size.toString())
                )
                db.setTransactionSuccessful()
            } catch (e: Throwable) {
                com.daftari.app.CrashGuard.log(e)
            } finally { db.endTransaction() }
            total += hits
            onProgress(b.file, hits)
            android.util.Log.e("AYAH_SCAN", "file=" + b.file + " lines=" + lines + " hits=" + hits + " total=" + total)
        }
        android.util.Log.e("AYAH_SCAN_TOTAL", "hits=" + total)
    }

    data class BuildResult(val books: Int, val records: Int, val chars: Long)
}
