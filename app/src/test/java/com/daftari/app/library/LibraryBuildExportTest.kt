package com.daftari.app.library

import androidx.test.core.app.ApplicationProvider
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * يبني فهرس المكتبة الحقيقي من الأصول الحالية وينسخه إلى /tmp/idx/library-app.db.
 *
 * البناء بيتم على دفعات: الفهرس قابل للاستئناف (meta done:*), فكل تشغيل بياخد كتب لسه
 * ما اتبنتش ويوقف. السبب إن حمل 212 ميجا نص مرة واحدة في عملية الاختبار بينفّد الذاكرة
 * (الجهاز 2 جيجا): ده اللي حصل فعلًا وطلع 137.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = com.daftari.app.DaftariApp::class)
class LibraryBuildExportTest {

    private val dir = File("src/main/assets/library/books")
    private val store = File("/tmp/idx/library-app.db")
    private val maxBooks = 6

    @Test fun buildAndExport() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val target = ctx.getDatabasePath("export.db")
        target.parentFile?.mkdirs()
        if (store.exists()) store.copyTo(target, overwrite = true)
        val db = LibraryStore(ctx, "export.db")
        val done = db.rawDone()
        val byBook = dir.listFiles { x -> x.name.endsWith(".jsonl") }!!.sortedBy { it.name }
            .groupBy { it.name.substringBefore('.') }
        val todo = byBook.filterKeys { it !in done }.toList().take(maxBooks)
        val t0 = System.currentTimeMillis()
        for ((id, files) in todo) {
            // كل جزء بملفه: src_file/src_line لازم يشاوروا على الملف الصح، وإلا المقتطف
            // بياخد نص سجل تاني (قِسناها: 8 نتايج من فتح الباري بلا كلمة البحث).
            db.buildResumable(files.map { Triple(id, it.name.removeSuffix(".jsonl"), it.readText()) })
        }
        val ms = System.currentTimeMillis() - t0
        if (byBook.keys.all { it in db.rawDone() }) db.compact()
        db.close()
        target.copyTo(store, overwrite = true)
        val (b, r, ch) = LibraryStore(ctx, "export.db").counts()
        println("EXPORT_MS=$ms")
        println("EXPORT_DB=${store.length()}")
        println("EXPORT_BUILT_NOW=${todo.map { it.first }}")
        println("EXPORT_COUNTS books=$b records=$r chars=$ch")
        println("EXPORT_ALL_DONE=${byBook.keys.all { it in LibraryStore(ctx, "export.db").rawDone() }}")
    }
}
