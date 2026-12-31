package com.daftari.app.library

import android.content.Context
import com.daftari.app.data.Packs
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/**
 * تجهيز فهرس المكتبة: إمّا نسخة جاهزة اتشحنت مع الحزمة، أو بناء مرة واحدة من ملفات الكتب.
 *
 * قواعد مقصودة (قرار صاحب التطبيق):
 * - مفيش شاشة انتظار: القراءة والمصحف شغالين فورًا، والفهرس بيتبني في الخلفية.
 * - البحث ما بيرجّعش «صفر نتائج» وهو بيتبني: بيقول «الفهرس بيتبني» لحد ما يخلص.
 * - الحالة بتتقرا من [state] في أي وقت، والتقدّم بعدد السجلات.
 *
 * ١٨ ديسمبر ٢٠٢٦: الكتب والفهرس بقوا يُسأل عنهم `Packs.source` بدل `assets` مفروض:
 * لو حزمة الكتب أو حزمة الفهرس الجاهز متنزّلة، القراءة بتتم من ملفاتها؛ ولو لأ، من الأصول
 * زي ما كان. `Packs.source` بيرجّع نوع المصدر، فالقراءة بتفضل دالة واحدة لكل حالة.
 */
object LibraryBoot {

    // حزمة متن الكتب: library/books (ملفات jsonl، ملف لكل جزء) + library/chapters (فهرس أبواب لكل كتاب).
    // تعليق سطر مش كتلة: `*.jsonl` جوّه `/** … */` بيفتح تعليق متداخل في كوتلن، والـ`*/`
    // بيقفل الداخلي ويسيب الخارجي مفتوح → «Unclosed comment» والملف كله بيبقى جوه تعليق.
    const val PACK_BOOKS = "library.books"

    /** حزمة الفهرس المبني مسبقًا (library/library-fts.db). */
    const val PACK_FTS = "library.fts"

    /** الجذر المشترك في الأصول — نفس المسار اللي الكود كان بيقرا منه. */
    const val ASSET_ROOT = "library"

    sealed class State {
        object NotStarted : State()
        /** [records] اللي اتفهرس لحد دلوقتي، [books] عدد الكتب اللي اتقرت. */
        data class Building(val books: Int, val records: Int) : State()
        data class Ready(val books: Int, val records: Int, val chars: Long) : State()
        data class Failed(val message: String) : State()
    }

    @Volatile
    var state: State = State.NotStarted
        private set

    /** زمن آخر بناء بالمللي — الرقم اللي يتقال، مش تقدير. */
    @Volatile
    var lastBuildMillis: Long = 0L
        private set

    /** زمن آخر بحث بالمللي. */
    @Volatile
    var lastSearchMillis: Long = 0L
        private set

    private val running = AtomicBoolean(false)

    /**
     * ٢٦ ديسمبر ٢٠٢٦ — **الـcallback كان بيترمي.**
     * `start` كان بيعمل `compareAndSet` ويرجع فورًا لو فيه بناء شغال، فالـcaller الثاني
     * (شاشة المكتبة) ما كانش بيتنادى خالص — والتطبيق نفسه بيبدأ البناء عند الإقلاع
     * (`DaftariApp.kt:39`). النتيجة: شاشة المكتبة تقرا `state` مرة واحدة وقت الفتح،
     * والرقم يفضل ثابت («٧٩٬١٦١ سجل» ٦٤ ثانية) والبحث ما يتنفذش أبدًا.
     * القاعدة: كل اللي طلب التجهيز بيتبلّغ، مش اللي بدأه بس.
     */
    private val waiters = java.util.concurrent.CopyOnWriteArrayList<(State) -> Unit>()

    /**
     * نفس الفهرس اللي بنيناه — أي مكان بيفتح المكتبة لازم يفتح الملف ده بالاسم ده.
     *
     * ٢٥ ديسمبر ٢٠٢٦ — **النسخة الواحدة.** كانت `LibraryStore(context, …)` جديدة كل نداء،
     * و`LibraryStore` بيورّث `SQLiteOpenHelper` وكل helper بيفتح اتصاله. فشاشة بتفتح
     * المكتبة وقت البناء (٦٫٥ ثانية أول تشغيل) كانت بتعمل **اتصالين على نفس
     * `library-fts.db`** ⇒ `SQLITE_BUSY: database is locked` ⇒ **مكتبة فاضية في وش
     * المستخدم أول ما يفتح التطبيق**. الكاش بيمنع التصادم، وإعادة المحاولة في
     * `LibraryStore.beginWithBusyRetry` بتعالجه لو حصل من مسار تاني. **الاتنين مع بعض.**
     */
    @Volatile
    private var store: LibraryStore? = null

    fun open(context: Context): LibraryStore {
        store?.let { return it }
        synchronized(this) {
            store?.let { return it }
            val s = LibraryStore(context.applicationContext, dbFile(context).name)
            store = s
            return s
        }
    }

    /**
     * مسار الفهرس على القرص — **نفس المسار اللي `SQLiteOpenHelper` بيفتحه فعلًا**.
     *
     * ١٤ ديسمبر ٢٠٢٦: كان `File(filesDir, "library-fts.db")`، والـhelper بيفتح
     * `context.getDatabasePath(...)` = `<dataDir>/databases/library-fts.db`. يعني النسخة
     * الجاهزة كانت بتتنسخ في مكان والفهرس بيتقرا من مكان تاني، فالشحن الجاهز ما كانش هيتلاقى
     * أصلًا والبناء من الـjsonl كان بيحصل كل مرة. اتصلّح لمسار الـhelper نفسه.
     */
    fun dbFile(context: Context): File = context.getDatabasePath("library-fts.db")

    /** مصدر الفهرس الجاهز: ملف حزمة، أو أصل، أو مفيش. */
    private fun prebuiltSource(context: Context): Packs.Source =
        Packs.source(context, PACK_FTS, ASSET_ROOT, "library-fts.db")

    /** مصدر مجلد الكتب. */
    private fun booksSource(context: Context): Packs.Source =
        Packs.source(context, PACK_BOOKS, ASSET_ROOT, "books")

    /**
     * يبدأ التجهيز مرة واحدة. لو الفهرس مبني بالفعل (ملف موجود وعدّاده مقروء) يبقى Ready فورًا.
     * [onReady] بتتنادى على نفس الثريد اللي نادى [start] بعد ما يخلص — الواجهة تعمل refresh.
     */
    fun start(context: Context, onReady: (State) -> Unit = {}) {
        // خلص من قبل ومفيش بناء شغال: بلّغه فورًا بدل ما نعمل خيط بلا داعي.
        val now = state
        if (now is State.Ready && !running.get()) {
            try { onReady(now) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
            return
        }
        waiters.add(onReady)
        if (!running.compareAndSet(false, true)) return   // فيه بناء شغال — اتسجّل وهيتنادى
        val app = context.applicationContext
        Thread({
            try {
                val db = dbFile(app)
                if (!db.exists()) {
                    // ٢٥ ديسمبر ٢٠٢٦ — **الملف بيتكتب تحت الكاش.** لو شاشة فتحت المكتبة
                    // قبل النسخ، النسخة المخزّنة شايفة ملف تاني/فاضي؛ فبنقفلها ونفكّها
                    // قبل ما ننسخ، وإلا الفهرس الجاهز بيتحط تحت اتصال قديم.
                    synchronized(this) { try { store?.close() } catch (e: Throwable) { }; store = null }
                    copyPrebuilt(app, db)
                }
                // نفس النسخة اللي الشاشات بتستخدمها — اتصال واحد للمكتبة كلها.
                val store = open(app)
                val tStart = System.currentTimeMillis()
                val books = readBookRefs(app)
                // ٢٥ ديسمبر ٢٠٢٦ — **`isBuilt()` مش كفاية للحكم على «خلص».**
                // اتقاس في جولة `sharh4` على إموليتور حقيقي: `LIBRARY_BOOT prebuilt_ms=61
                // books=20 records=67081` — الفهرس فيه ٢٠ كتاب من ٥٧، والتطبيق بيقول «جاهز»
                // وبيفتح القارئ على مكتبة ناقصة بلا رسالة. السبب: `isBuilt()` بتقارن العدّاد
                // بالصفوف، والعدّاد بيتكتب بعد كل كتاب — فبناء اتقطع في النص بيبان «مبني».
                // الحكم الصح: عدد الكتب المفهرسة ضد عدد الكتب الموجودة فعلًا في الحزمة.
                val expectedBooks = books.map { it.id }.distinct().size
                val already = db.exists() && store.isBuilt() &&
                    expectedBooks > 0 && store.counts().first >= expectedBooks
                if (!already) {
                    if (books.isEmpty()) {
                        // الكتب مش في النسخة دي ولا في حزمة متنزّلة — رسالة واضحة بدل مكتبة فاضية
                        state = State.Failed(missingBooksMessage(app))
                        return@Thread
                    }
                    // ٢٥ ديسمبر ٢٠٢٦ — «الفهرس بيتبني — 63 كتاب» والمكتبة فيها 57.
                    // `books` قايمة ملفات، وبعض الكتب متقسّمة أجزاء (الطبري جزءين،
                    // البداية والنهاية جزءين…) فـ63 ملف = 57 كتاب، و`Ready` بيقول 57.
                    // العدّاد بقى عدد الكتب المتميّزة عشان الرقمين يتفقوا.
                    state = State.Building(expectedBooks, 0)
                    val t0 = System.currentTimeMillis()
                    val r = store.buildResumableRefs(books) { b, n -> state = State.Building(b, n) }
                    lastBuildMillis = System.currentTimeMillis() - t0
                    // ٢٣ ديسمبر ٢٠٢٦ — **قياس بالأرقام، مش إحساس:** زمن بناء الفهرس كامل
                    // (٦٦ ألف سجل) على الجهاز. ده زمن «أول فتح للكتاب» عند المستخدم.
                    android.util.Log.e("LIBRARY_BOOT", "build_ms=" + lastBuildMillis +
                        " books=" + r.books + " records=" + r.records + " chars=" + r.chars)
                    state = State.Ready(r.books, r.records, r.chars)
                } else {
                    val (b, n, c) = store.counts()
                    // فهرس جاهز (prebuilt) — المفروض الرقم ده يبقى قريب من الصفر.
                    android.util.Log.e("LIBRARY_BOOT", "prebuilt_ms=" +
                        (System.currentTimeMillis() - tStart) + " books=" + b + " records=" + n)
                    state = State.Ready(b, n, c)
                }
            } catch (e: Throwable) {
                state = State.Failed(e.message ?: e.javaClass.simpleName)
            } finally {
                running.set(false)
                // ٢٦ ديسمبر ٢٠٢٦ — **كل اللي طلب، مش اللي بدأ.** القايمة بتتفضّى بعد البلاغ
                // عشان اللي ييجي بعد كده ياخد الحالة الجاهزة من الفرع اللي فوق.
                val done = state
                val list = ArrayList(waiters); waiters.clear()
                for (w in list) { try { w(done) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) } }
                // ٣١ ديسمبر ٢٠٢٦ — مطابقات الآيات جوّه الكتب: مرة واحدة، في الخلفية، بعد ما
                // الفهرس يبقى جاهز. القارئ ما بيستناهاش.
                // (الباتش الأصلي كان بيرفعها على `onReady(state)` — وده اتشال في ٢٦ ديسمبر
                // واستبدل بطابور `waiters`. المكان المكافئ: هنا، بعد البلاغ، بشرط Ready.)
                try {
                    if (state is State.Ready) {
                        Thread({
                            try {
                                val s = open(app)
                                s.scanAyahs(app, readBookRefs(app))
                            } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
                        }, "ayah-scan").apply { priority = Thread.MIN_PRIORITY }.start()
                    }
                } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
            }
        }, "library-index").apply { priority = Thread.MIN_PRIORITY }.start()

        // ٢٦ ديسمبر ٢٠٢٦ — **مهلة على البناء.**
        // الشاشة بتعرض «الفهرس بيتبني» طول ما `state` = Building. لو البناء علّق على جهاز
        // (ملف تالف · مساحة · قفل قاعدة)، المستخدم يفضل يشوف «بيتبني» للأبد ومفيش زرار.
        // ٣ دقايق سقف: البناء الكامل مقيس ٦٫٥ ثانية، فالـ٣ دقايق = ٢٧× الحد الطبيعي.
        // بعدها الحالة تبقى Failed (فيها سبب عربي)، والشاشة بتدّي «إعادة المحاولة» —
        // والبناء قابل للاستئناف، فالإعادة بتكمّل مش بتبدأ من الصفر.
        Thread({
            try {
                Thread.sleep(BUILD_TIMEOUT_MS)
                if (running.get()) {
                    state = State.Failed("بناء فهرس المكتبة واخد وقت أطول من المتوقع — اضغط إعادة المحاولة.")
                    val list = ArrayList(waiters); waiters.clear()
                    for (w in list) { try { w(state) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) } }
                }
            } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        }, "library-index-timeout").apply { isDaemon = true }.start()
    }

    /** سقف زمن بناء الفهرس — مقيس ٦٫٥ ثانية للبناء الكامل، فالـ٣ دقايق سقف آمن. */
    const val BUILD_TIMEOUT_MS = 180_000L

    /** نسخ الفهرس الجاهز من مصدره لمكان القاعدة. */
    private fun copyPrebuilt(context: Context, dest: File) {
        when (val src = prebuiltSource(context)) {
            is Packs.Source.Installed -> {
                dest.parentFile?.mkdirs()
                src.file.inputStream().use { input -> dest.outputStream().use { input.copyTo(it, 1 shl 16) } }
            }
            is Packs.Source.Bundled -> {
                dest.parentFile?.mkdirs()
                // ٢٠ ديسمبر ٢٠٢٦ — نسخ أصل من الحزمة بلا catch = كراش عند أول تشغيل.
                // فشل النسخ بيرجّع لبناء الفهرس من الكتب (نفس مسار Missing) بدل ما يقع.
                try {
                    context.assets.open(src.assetPath).use { input -> dest.outputStream().use { input.copyTo(it, 1 shl 16) } }
                } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
            }
            is Packs.Source.Missing -> Unit   // مفيش فهرس جاهز: البناء من الكتب هو الطريق
        }
    }

    /** رسالة «الكتب مش هنا» بتفرّق بين «بتتنزّل» و«لسه ما اتنشرتش». */
    private fun missingBooksMessage(context: Context): String {
        val src = booksSource(context)
        val st = (src as? Packs.Source.Missing)?.state
        return if (st == com.daftari.app.data.packs.PackState.NOT_PUBLISHED)
            "كتب المكتبة لسه ما اتنشرتش للتنزيل في النسخة دي. باقي التطبيق يعمل كالمعتاد."
        else
            "كتب المكتبة مش في النسخة دي. نزّلها من مركز التنزيلات وبعدها الفهرس بيتبني."
    }

    /**
     * الكتب من مصدرها: مراجع لملفات `.jsonl`، **مش نصوصها**.
     *
     * ١٩ ديسمبر ٢٠٢٦: الدالة دي كانت بترجّع `Triple(id, file, نص الكتاب كامل)`،
     * يعني ٢١٤ ميجا نص في الذاكرة قبل ما الفهرس يبدأ — وده اللي كان بيعمل
     * +١٦١٬٨٧٨KB على شاشة المكتبة. دلوقتي كل كتاب بيتفتح جوه الحلقة ويتقفل بعدها.
     */
    private fun readBookRefs(context: Context): List<LibraryStore.BookSource> {
        val src = booksSource(context)
        val dir = (src as? Packs.Source.Installed)?.file
        val base = (src as? Packs.Source.Bundled)?.assetPath?.trimEnd('/')
        if (dir == null && base == null) return emptyList()
        val names: List<String> = if (dir != null) {
            dir.listFiles().orEmpty()
                .filter { it.isFile && it.name.endsWith(".jsonl") }
                .map { it.name }
                .sorted()
        } else {
            (context.assets.list(base!!) ?: emptyArray()).filter { it.endsWith(".jsonl") }.sorted()
        }
        // معرّف الكتاب = اسم الملف قبل أول نقطة، والتاني = اسم الملف بجزئه (1673_fath-al-bari.002)
        // — مصدر كل سجل بيتخزن بيه، لأن رقم السجل داخل الكتاب مش رقم سطر في ملف واحد.
        return names.map { n ->
            // حجم الملف جزء من مفتاح الاستئناف بتاع مسح الآيات (`ayahscan:<file>`).
            val size = try {
                if (dir != null) File(dir, n).length()
                else context.assets.openFd("$base/$n").use { it.length }
            } catch (e: Throwable) { -1L }
            LibraryStore.BookSource(n.substringBefore('.'), n.removeSuffix(".jsonl"), size) { block ->
                // ٢٠ ديسمبر ٢٠٢٦ — فتح ملف كتاب من الحزمة بلا catch = كراش. الفشل بيتسجل
                // وبيرجع صفر أسطر، فالشاشة تقول «مش مقروء» بدل ما تقع.
                val reader = try {
                    if (dir != null) File(dir, n).bufferedReader(Charsets.UTF_8)
                    else context.assets.open("$base/$n").bufferedReader(Charsets.UTF_8)
                } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e); null }
                // اللامبدا لازم ترجّع Unit (نوع `consume` في BookSource)، مش Int.
                if (reader == null) Unit else reader.use { r -> block(r.lineSequence()) }
            }
        }
    }

    /**
     * نص السجل من ملفات الحزمة — يقرا **سطر واحد بس** من الملف، من غير ما يحمّل الكتاب كله.
     * النسخة القديمة كانت بتخزّن كل سطور الملف في الذاكرة (readLines)، والكتاب الواحد 18 ميجا،
     * فبحث واحد بيلامس كتب كتير ويرفع الذاكرة مئات الميجا (اختبار الصورة مات بـ137).
     */
    fun bodyReader(context: Context): (String, Int) -> String? {
        val src = booksSource(context)
        val dir: File? = (src as? Packs.Source.Installed)?.file
        val assetBase: String? = (src as? Packs.Source.Bundled)?.assetPath?.trimEnd('/')
        if (dir == null && assetBase == null) return { _, _ -> null }

        val names: List<String> = try {
            if (dir != null) dir.listFiles().orEmpty().filter { it.isFile }.map { it.name }
            else (context.assets.list(assetBase!!) ?: emptyArray()).toList()
        } catch (e: Throwable) {
            emptyList()
        }

        // ٢١ ديسمبر ٢٠٢٦ — العدد ده هو اللي بيقول لو مطابقة اسم الملف ممكنة أصلًا.
        android.util.Log.e("BODY_NAMES", "count=" + names.size +
            " first=" + names.take(3).joinToString(","))
        val nameCache = HashMap<String, String?>()
        return { file, line ->
            val name = nameCache.getOrPut(file) {
                names.firstOrNull { it.startsWith("$file.") && it.endsWith(".jsonl") }
            }
            if (name == null || line < 0) null
            else try {
                val reader = if (dir != null) File(dir, name).bufferedReader(Charsets.UTF_8)
                else context.assets.open("$assetBase/$name").bufferedReader(Charsets.UTF_8)
                reader.use { r ->
                    var i = 0
                    var found: String? = null
                    while (i <= line) {
                        val l = r.readLine() ?: break
                        if (i == line) found = l
                        i++
                    }
                    val raw = found
                    if (raw == null) null
                    else {
                        val o = com.daftari.app.mushaf.core.JsonParser.parse(raw).asObj("سطر $file")
                        (o["text"] as? com.daftari.app.mushaf.core.Json.Str)?.value
                    }
                }
            } catch (e: Throwable) { null }
        }
    }
}
