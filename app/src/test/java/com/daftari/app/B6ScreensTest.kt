package com.daftari.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.build.blk6.CondolenceContent
import com.daftari.app.build.blk6.CondolenceScreen
import com.daftari.app.build.blk6.Docs
import com.daftari.app.build.blk6.DocMeta
import com.daftari.app.build.blk6.DocsLibrary
import com.daftari.app.build.blk6.DownloadsCenter
import com.daftari.app.build.blk6.DownloadsModel
import com.daftari.app.build.blk6.PackAction
import com.daftari.app.build.blk6.B6
import com.daftari.app.data.packs.PackKind
import com.daftari.app.data.packs.PackState
import com.daftari.app.ui.doors.Routes
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * الحزمة ٦: مركز التنزيلات · مكتبة النماذج · التعزية.
 *
 * نص التستات بحت (من غير أندرويد): قرار الحالة لكل حالة حزمة، والحقول المطلوبة والاختيارية،
 * وقراءة فهرس الأبواب. والنص التاني بيرندر الشاشات فعلًا في `MainActivity` من `Routes.open`
 * ويحفظ صورة، فالاختبار بيقيس إن الشاشة بتفتح من الباب مش إن الكلاس موجود.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class B6ScreensTest {

    // ── ١) كل حالة حزمة لها إجراء، ومفيش حالة بلا كلام ─────────────────────────────────
    @Test
    fun everyPackStateHasAnActionAndALabel() {
        PackState.values().forEach { state ->
            val action = DownloadsModel.actionFor(state)
            val label = DownloadsModel.actionLabel(action)
            assertTrue("الحالة $state ليها إجراء بلا زرار وبلا تفسير", label != null || action == PackAction.NONE)
            assertTrue("الحالة $state بلا اسم عربي", DownloadsModel.stateLabel(state).isNotBlank())
        }
        assertEquals(PackAction.DOWNLOAD, DownloadsModel.actionFor(PackState.MISSING))
        assertEquals(PackAction.RESUME, DownloadsModel.actionFor(PackState.PAUSED))
        assertEquals(PackAction.WAIT_WIFI, DownloadsModel.actionFor(PackState.WAITING_FOR_WIFI))
        assertEquals(PackAction.FREE_SPACE, DownloadsModel.actionFor(PackState.NEEDS_SPACE))
        assertEquals(PackAction.RETRY, DownloadsModel.actionFor(PackState.CORRUPT))
        assertEquals(PackAction.REMOVE, DownloadsModel.actionFor(PackState.INSTALLED))
    }

    /** «محمّل بس الفهرس لسه بيتبني» حالة حقيقية، ولها جملة مختلفة عن «محمّل وفهرسه جاهز». */
    @Test
    fun libraryPackSaysTheIndexIsStillBuilding() {
        val building = DownloadsModel.stateNote(PackState.INSTALLED, indexBuilding = true, libraryPack = true)
        val ready = DownloadsModel.stateNote(PackState.INSTALLED, indexBuilding = false, libraryPack = true)
        assertTrue(building.contains("الفهرس"))
        assertTrue(ready.contains("جاهز"))
        assertFalse("النسختين ما ينفعش يكونوا نفس الجملة", building == ready)
        // حزمة مش مكتبة: الفهرس مالوش علاقة بيها
        assertEquals("", DownloadsModel.stateNote(PackState.INSTALLED, indexBuilding = true, libraryPack = false))
    }

    @Test
    fun everyPackKindHasAnArabicName() {
        PackKind.values().forEach { k ->
            assertTrue("النوع $k بلا اسم", DownloadsModel.kindLabel(k).isNotBlank())
        }
    }

    // ── ٢) الأرقام كلها من الفورماتر ──────────────────────────────────────────────────
    @Test
    fun sizesAndCountsGoThroughTheFormatter() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val western = B6.bytes(ctx, 1_500_000L)
        assertTrue("الحجم لازم يطلع بوحدة عربية: $western", western.contains("م.ب"))
        assertFalse("الافتراضي غربي مش هندي: $western", western.any { it in '٠'..'٩' })
        assertEquals("0 بايت", B6.bytes(ctx, 0L))
        assertTrue(B6.pct(ctx, 42).startsWith("42"))
    }

    // ── ٣) الحقول المطلوبة والاختيارية ────────────────────────────────────────────────
    @Test
    fun requiredAndOptionalFieldsAreBothMarked() {
        Docs.all.forEach { t ->
            assertTrue("نموذج ${t.id} بلا حقول مطلوبة", t.fields.any { it.required })
            assertTrue("نموذج ${t.id} بلا حقول اختيارية", t.fields.any { !it.required })
            t.fields.forEach { f ->
                val label = Docs.fieldLabel(f)
                if (f.required) assertTrue("حقل مطلوب بلا نجمة: $label", label.endsWith("*"))
                else assertTrue("حقل اختياري مش مكتوب جنبه: $label", label.contains("اختياري"))
            }
        }
    }

    @Test
    fun missingRequiredFieldBlocksAndOptionalOneDoesNot() {
        val t = Docs.byId("debt")!!
        val partial = mapOf("debtor" to "أحمد", "creditor" to "محمود", "amount" to "5000", "currency" to "ج.م", "date" to "2026-12-14")
        assertTrue("الورقة كاملة والمفروض ما فيهاش ناقص", Docs.missing(t, partial).isEmpty())
        val noAmount = partial - "amount"
        assertEquals(listOf("المبلغ"), Docs.missing(t, noAmount).map { it.label })
        // الاختياري مش بيمنع
        assertTrue(Docs.missing(t, partial).none { it.key == "reason" })
    }

    @Test
    fun approvedNeedsAReviewerAndDraftDoesNot() {
        val t = Docs.byId("wakala")!!
        val v = mapOf("principal" to "أ", "agent" to "ب", "subject" to "ج", "date" to "2026-12-14")
        assertTrue(Docs.missingFor(t, v, DocMeta(false, "", "2026-12-14", "")).isEmpty())
        assertTrue(Docs.missingFor(t, v, DocMeta(true, "", "2026-12-14", "")).contains("اسم المراجع"))
        assertTrue(Docs.missingFor(t, v, DocMeta(true, "د. س", "2026-12-14", "")).isEmpty())
    }

    @Test
    fun emptyOptionalFieldIsNotPrintedInTheDocument() {
        val t = Docs.byId("waqf")!!
        val v = mapOf("waqif" to "أحمد", "asset" to "أرض", "purpose" to "مسجد", "date" to "2026-12-14")
        val lines = Docs.lines(t, v, DocMeta(false, "", "2026-12-14", ""))
        assertTrue(lines.any { it.first == "اسم الواقف" && it.second == "أحمد" })
        assertFalse("الحقل الاختياري الفاضي ما يتطبعش", lines.any { it.first == "شروط الواقف" })
        assertTrue("الحالة بتتطبع في الورقة", lines.any { it.first == "الحالة" && it.second == "مسودة" })
    }

    // ── ٤) فهرس الأبواب: من العناوين بس، ومفيش نص مخترع ───────────────────────────────
    @Test
    fun condolenceSectionsComeFromTheTocAndOnlyTheRelevantOnes() {
        val toc = JSONObject().apply {
            put("book_id", "1956")
            put("chapters", JSONArray().apply {
                put(JSONObject().apply {
                    put("t", "كتاب أذكار المرض والموت وما يتعلق بهما")
                    put("c", JSONArray().apply {
                        put(JSONObject().put("t", "باب التعزية"))
                        put(JSONObject().put("t", "باب ما يقوله المريض ويقال عنده"))
                        put(JSONObject().put("t", "باب تحريم النياحة على الميت"))
                        put(JSONObject().put("t", "باب ما يقوله زائر القبور"))
                    })
                })
                put(JSONObject().apply {
                    put("t", "كتاب الأذكار المتفرقة")
                    put("c", JSONArray().apply {
                        put(JSONObject().put("t", "باب ما يقول إذا رأى مبتلى بمرض أو غيره"))
                        put(JSONObject().put("t", "باب المزاح"))
                    })
                })
                put(JSONObject().put("t", "كتاب حفظ اللسان"))
            })
        }.toString()
        val s = CondolenceContent.sections(toc)
        assertTrue("باب التعزية لازم يظهر", s.contains("باب التعزية"))
        assertTrue("عيادة المريض لازم تظهر", s.any { it.contains("المريض") })
        assertTrue("المبتلى بمرض لازم يظهر", s.any { it.contains("مبتلى") })
        assertFalse("النياحة مش من نطاق الشاشة", s.any { it.contains("النياحة") })
        assertFalse("الكتاب اللي مالوش أبواب مطابقة ما يظهرش", s.contains("كتاب حفظ اللسان"))
    }

    @Test
    fun bodiesAreGroupedByChapterFromTheBookItself() {
        val jsonl = listOf(
            """{"book":"الأذكار","author":"النووي"}""",
            """{"text":"نص أول","chapter":"['باب التعزية']","page":"10"}""",
            """{"text":"نص تاني","chapter":"['باب التعزية']","page":"11"}""",
            """{"text":"نص تالت","chapter":"['باب المزاح']","page":"12"}"""
        ).joinToString("\n")
        val b = CondolenceContent.bodies(jsonl)
        val key = CondolenceContent.key("باب التعزية")
        assertEquals(2, b[key]?.size)
        assertEquals("نص أول", b[key]?.first())
    }

    // ── ٥) الشاشات بتفتح من الباب فعلًا وبتترندر ──────────────────────────────────────
    /**
     * مركز التنزيلات على كتالوج مصطنع: القايمة بتتعرض بحالاتها الحقيقية من `PackIndex`
     * (مش محمّل · مع التطبيق · فيه تحديث)، والزرار اللي بيتعرض لكل حالة.
     * الكتالوج بيتحقن، فالاختبار ما بيعتمدش على ملف أصول في البناء.
     */
    @Test
    fun downloadsCenterListsPacksWithTheirRealStates() {
        DownloadsCenter.managerProvider = { ctx -> fakeManager(ctx) }
        try {
            val f = Routes.open("DownloadsCenter")
            assertNotNull("الباب مش بيرجع شاشة", f)
            assertTrue(f is DownloadsCenter)
            assertEquals("مركز التنزيلات", Routes.label("DownloadsCenter"))
            val texts = render(f!!, "/downloads/b6-downloads.png")
            assertTrue("العنوان مش على الشاشة: $texts", texts.contains("مركز التنزيلات"))
            assertTrue("حزمة مش محمّلة مش في القايمة: $texts", texts.contains("تفسير تجريبي"))
            assertTrue("حزمة مع التطبيق مش في القايمة: $texts", texts.contains("نص المصحف تجريبي"))
            assertTrue("حزمة فيها تحديث مش في القايمة: $texts", texts.contains("تلاوة تجريبية"))
            assertTrue("حالة «مش محمّل» مش ظاهرة: $texts", texts.contains("مش محمّل"))
            assertTrue("حالة «مع التطبيق» مش ظاهرة: $texts", texts.contains("مع التطبيق"))
            assertTrue("حالة «فيه تحديث» مش ظاهرة: $texts", texts.contains("فيه تحديث"))
            assertTrue("زرار التنزيل مش موجود: $texts", texts.contains("تنزيل"))
            assertTrue("زرار التحديث مش موجود: $texts", texts.contains("تحديث"))
            assertTrue("المساحة مش معروضة: $texts", texts.contains("المساحة"))
        } finally { DownloadsCenter.managerProvider = null }
    }

    /** الكتالوج مش موجود: حالة خطأ بالكلام اللي يفهمه المستخدم وطريق للمحاولة. */
    @Test
    fun downloadsCenterSaysTheCatalogIsMissing() {
        DownloadsCenter.managerProvider = { throw java.io.FileNotFoundException("packs/catalog.json") }
        try {
            val texts = render(Routes.open("DownloadsCenter")!!, "/downloads/b6-downloads-missing.png")
            assertTrue("الشاشة لازم تسمّي السبب: $texts", texts.contains("كتالوج الحزم"))
            assertTrue("الشاشة لازم تدّي زرار محاولة: $texts", texts.contains("حاول تاني"))
        } finally { DownloadsCenter.managerProvider = null }
    }

    @Test
    fun docsLibraryOpensFromTheDoorAndShowsTheFourTemplates() {
        val f = Routes.open("DocsLibrary")
        assertTrue(f is DocsLibrary)
        assertEquals("مكتبة النماذج والوثائق", Routes.label("DocsLibrary"))
        val texts = render(f!!, "/downloads/b6-docs.png")
        listOf("إقرار دين", "وكالة", "وقف", "وصية").forEach {
            assertTrue("النموذج «$it» مش على الشاشة: $texts", texts.contains(it))
        }
    }

    /**
     * الحالة الأساسية للتعزية: المحتوى موجود، فالعناوين والمتون بتتعرض.
     * المحتوى بيتحقن (نفس شكل اللي `CondolenceContent.load` بترجعه من الأصول)،
     * فالاختبار ما بيعتمدش على وجود أو غياب ملف في البناء.
     */
    @Test
    fun condolenceShowsSectionsAndTextsWhenContentIsThere() {
        CondolenceScreen.contentLoader = {
            CondolenceContent.Data(
                sections = listOf("باب التعزية", "باب ما يقوله المريض ويقال عنده"),
                bodies = mapOf(
                    CondolenceContent.key("باب التعزية") to listOf("نص التعزية الأول", "نص التعزية التاني"),
                    CondolenceContent.key("باب ما يقوله المريض ويقال عنده") to listOf("نص المريض")
                )
            )
        }
        try {
            val f = Routes.open("CondolenceScreen")
            assertTrue(f is CondolenceScreen)
            val texts = render(f!!, "/downloads/b6-condolence.png")
            assertTrue("عنوان الباب مش على الشاشة: $texts", texts.contains("باب التعزية"))
            assertTrue("متن الباب مش على الشاشة: $texts", texts.contains("نص التعزية الأول"))
            assertTrue("متن تاني مش على الشاشة: $texts", texts.contains("نص التعزية التاني"))
            assertFalse("ما ينفعش يقول محتوى مش محمّل وهو موجود: $texts", texts.contains("المحتوى مش محمّل"))
        } finally { CondolenceScreen.contentLoader = null }
    }

    /** الحالة التانية: المحتوى مش موجود، فالشاشة تقولها وتدّي طريق. */
    @Test
    fun condolenceSaysTheContentIsMissingAndOffersARoute() {
        CondolenceScreen.contentLoader = {
            throw IllegalStateException("متن الكتاب مش في النسخة (assets/library/books/1956_adhkar.001.jsonl)")
        }
        try {
            val texts = render(Routes.open("CondolenceScreen")!!, "/downloads/b6-condolence-missing.png")
            assertTrue("الشاشة لازم تقول إن المحتوى مش محمّل: $texts", texts.contains("المحتوى مش محمّل"))
            assertTrue("الشاشة لازم تدّي طريق: $texts", texts.contains("مركز التنزيلات"))
        } finally { CondolenceScreen.contentLoader = null }
    }

    // ── كتالوج مصطنع: نفس شكل الكتالوج الحقيقي، من غير أي ملف أصول ─────────────────────
    private fun fakeManager(ctx: Context): com.daftari.app.data.packs.PackManager {
        val sha = "a".repeat(64)
        fun pack(id: String, kind: String, version: Int, bundled: Int?, title: String): String = """
            {"schema":1,"id":"$id","kind":"$kind","packaging":"file","version":$version,
             "sizeBytes":1000,"installedBytes":1000,"checksum":"$sha","baseUrl":"https://example.invalid/$id.json",
             "entryFile":"$id.json","title":{"ar":"$title"},"files":[{"path":"$id.json","size":1000,"sha256":"$sha"}],
             "meteredOk":true,"minAppVersion":0,"schemaVersion":1${if (bundled != null) ",\"bundled\":{\"assetPath\":\"$id\",\"version\":$bundled}" else ""}}
        """.trimIndent()
        val catalogText = """
            {"schema":1,"catalogVersion":1,"generatedAt":"2026-12-14","packs":[
              ${pack("tafsir.test", "tafsir", 1, null, "تفسير تجريبي")},
              ${pack("quran.text.test", "quran_text", 1, 1, "نص المصحف تجريبي")},
              ${pack("recitation.test", "recitation_audio", 2, 1, "تلاوة تجريبية")}
            ]}
        """.trimIndent()
        val catalog = com.daftari.app.data.packs.PackCatalog.parse(catalogText)
        val dir = File(ctx.cacheDir, "b6-roots").apply { mkdirs() }
        val roots = object : com.daftari.app.data.packs.StorageRoots {
            private val r = com.daftari.app.data.packs.StorageRoot(
                id = "internal",
                kind = com.daftari.app.data.packs.RootKind.INTERNAL,
                dir = dir,
                freeBytes = 4L * 1024 * 1024 * 1024,
                reserveBytes = 0L
            )
            override fun roots() = listOf(r)
            override fun refresh(rootId: String) = r
        }
        val network = object : com.daftari.app.data.packs.NetworkStatus {
            override fun isOnline() = true
            override fun isMetered() = false
            override fun activeNetworkName() = "Wi-Fi"
        }
        val index = com.daftari.app.data.packs.PackIndex(catalog, 94, 1, roots)
        val store = com.daftari.app.data.packs.PackStore(index, roots)
        val downloader = com.daftari.app.data.packs.PackDownloader(
            com.daftari.app.data.packs.HttpFetcher(), network
        )
        return com.daftari.app.data.packs.PackManager(
            index, store, downloader, roots, network, com.daftari.app.data.packs.MemoryIndexStore()
        )
    }

    private fun render(f: androidx.fragment.app.Fragment, path: String): String {
        val c = Robolectric.buildActivity(MainActivity::class.java).setup()
        val a = c.get()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, f).commitNow()
        repeat(10) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        val decor = a.window.decorView
        decor.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(2280, View.MeasureSpec.EXACTLY))
        decor.layout(0, 0, 1080, 2280)
        val b = Bitmap.createBitmap(1080, 2280, Bitmap.Config.ARGB_8888)
        b.eraseColor(android.graphics.Color.WHITE)
        decor.draw(Canvas(b))
        File(path).outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        b.recycle()
        val out = StringBuilder()
        collect(decor, out)
        c.pause().stop().destroy()
        assertTrue("الصورة فاضية: $path", File(path).length() > 5000)
        return out.toString()
    }

    private fun collect(v: View, out: StringBuilder) {
        if (v is TextView) {
            val t = v.text?.toString().orEmpty()
            if (t.isNotBlank()) out.append(t).append('\n')
        }
        if (v is ViewGroup) for (i in 0 until v.childCount) collect(v.getChildAt(i), out)
    }
}
