package com.daftari.app.data

import android.content.Context
import com.daftari.app.CrashGuard
import com.daftari.app.data.packs.AndroidPacks
import com.daftari.app.data.packs.ContentHandle
import com.daftari.app.data.packs.ContentSource
import com.daftari.app.data.packs.PackContent
import com.daftari.app.data.packs.PackManager
import com.daftari.app.data.packs.PackState
import java.io.File

/**
 * البوابة الوحيدة بين الشاشات وطبقة الحزم (`data.packs`).
 *
 * قبل الملف ده كانت الحزم مبنية ومختبرة ومش موصولة بحاجة: `AndroidPacks.create` ما بيتنادى من
 * أي مكان، ومفيش شاشة بتسأل `PackIndex.resolve`، فالمحتوى كله بيتقرا من الأصول مباشرةً
 * والـAPK شايل كل حاجة. الملف ده بيقفل الوصلة من ناحيتين:
 *
 *  1. [boot] بينشئ `PackManager` مرة واحدة على خيط خلفي (من `DaftariApp.onCreate`)،
 *     وأي فشل بيتسجل ومش بيوقف الإقلاع.
 *  2. [source] بترجّع القارئ لمصدر واحد: ملف جوّه حزمة متنزّلة، أو أصل جوّه الـAPK،
 *     أو «مش متاح» بالسبب. القارئ ما بيسألش «هل فيه حزمة؟» — بيسأل «فين المحتوى ده دلوقتي؟».
 *
 * **ليه القارئ بيمرر مسار الأصل بتاعه بنفسه:** لو الكتالوج مش موجود (بناء ناقص) أو إقلاع
 * الحزم فشل، التطبيق لازم يفضل شغال من الأصول زي ما كان. ساعتها مفيش كتالوج يتقال منه
 * «الأصل الفلاني هو نسخة الحزمة»، فالقارئ هو اللي بيعرف مساره — وده اللي بيمنع إن عطل في
 * الحزم يبقى عطل في التطبيق كله.
 */
object Packs {

    /** مصدر المحتوى دلوقتي. القارئ بياخد واحد وبيقرا منه، مش بيخمّن. */
    sealed class Source {
        abstract val packId: String

        /** ملف حقيقي جوّه حزمة متنزّلة ومتحقَّق منها. */
        data class Installed(override val packId: String, val file: File) : Source()

        /** أصل جوّه الـAPK: مسار كامل من جذر `assets/`. */
        data class Bundled(override val packId: String, val assetPath: String) : Source()

        /** مفيش حاجة تتقرا، والسبب جاي من الفهرس بالحرف. */
        data class Missing(override val packId: String, val state: PackState, val reason: String) : Source()

        val available: Boolean get() = this !is Missing
    }

    @Volatile private var manager: PackManager? = null

    /** آخر خطأ إقلاع — بيتعرض في مركز التنزيلات بدل ما يتقال «كتالوج مش موجود» بلا سبب. */
    @Volatile var bootError: String? = null
        private set

    @Volatile var booted: Boolean = false
        private set

    private val lock = Any()

    /**
     * بينشئ المدير ويقرا الفهرس ويزوّج الفهرس بالقرص. مرة واحدة، ومن خيط خلفي.
     * بيرجع `null` لو الكتالوج مش في النسخة أو أي خطوة فشلت — والتطبيق بيكمل من الأصول.
     */
    fun boot(ctx: Context): PackManager? = ensure(ctx)

    /** نفس [boot] بس آمن من أي خيط ومن أي عدد نداءات. */
    fun ensure(ctx: Context): PackManager? {
        manager?.let { return it }
        synchronized(lock) {
            manager?.let { return it }
            return try {
                val m = AndroidPacks.create(ctx.applicationContext)
                m.start()
                manager = m
                bootError = null
                booted = true
                m
            } catch (e: Throwable) {
                bootError = e.message ?: e.javaClass.simpleName
                CrashGuard.log(e)
                null
            }
        }
    }

    fun manager(): PackManager? = manager

    /** حالة كل الحزم كما هي في الفهرس، أو قايمة فاضية لو الحزم ما اشتغلتش. */
    fun catalog(): List<com.daftari.app.data.packs.PackEntry> =
        try { manager?.catalog() ?: emptyList() } catch (e: Throwable) { CrashGuard.log(e); emptyList() }

    /**
     * فين محتوى [packId] دلوقتي؟
     *
     * @param bundledPath مسار الأصل اللي القارئ نفسه بيعرفه (مثال: `quran.db` · `library2`).
     * @param relative ملف جوّه الحزمة/الأصل (فاضي = الحزمة أو الأصل نفسه).
     *
     * الترتيب: حزمة متنزّلة ومتحقَّق منها، وبعدين نسخة الـAPK، وبعدين «مش متاح» بسبب.
     * الحزمة المتنزّلة بتاخد الأولوية عشان التحديث يبان من غير ما يتنزّل تاني.
     */
    fun source(ctx: Context, packId: String, bundledPath: String, relative: String = ""): Source {
        val m = manager
        if (m != null) {
            try {
                when (val h = m.resolve(packId)) {
                    is ContentHandle.Available -> {
                        if (h.source == ContentSource.PACK) {
                            val f = runCatching { PackContent.resolveFile(h, relative) }.getOrNull()
                            if (f != null && f.exists()) return Source.Installed(packId, f)
                        }
                        // نسخة الـAPK اللي الكتالوج بيشاور عليها، ولو مش موجودة اللي القارئ بيعرفها.
                        val fromCatalog = h.assetPath?.let { join(it, relative) }
                        if (fromCatalog != null && assetExists(ctx, fromCatalog)) return Source.Bundled(packId, fromCatalog)
                        val own = join(bundledPath, relative)
                        if (assetExists(ctx, own)) return Source.Bundled(packId, own)
                        // الفهرس بيقول «متاحة»، والملف مش موجود لا في المتنزّل ولا في الـAPK.
                        // الحالة اللي بتوصف ده للمستخدم هي MISSING («مفيش حاجة تتقرا، والتنزيل
                        // هو الحل»)، مش BUNDLED — BUNDLED كانت هتقول له إن المحتوى في النسخة
                        // وهو مش فيها، وده بالظبط اللي الملف ده اتبنى عشان يمنعه.
                        return Source.Missing(
                            packId, PackState.MISSING,
                            "the pack is indexed but its files are missing (not installed, not in the APK)"
                        )
                    }
                    is ContentHandle.Unavailable -> {
                        // الحزمة مش متاحة — بس الأصل ممكن يكون موجود، والقارئ ما يتعطّلش.
                        val own = join(bundledPath, relative)
                        if (assetExists(ctx, own)) return Source.Bundled(packId, own)
                        return Source.Missing(packId, h.state, h.reason)
                    }
                }
            } catch (e: Throwable) {
                CrashGuard.log(e)
            }
        }
        // مفيش مدير (كتالوج ناقص أو إقلاع فشل): الأصول زي ما كانت.
        val own = join(bundledPath, relative)
        return if (assetExists(ctx, own)) Source.Bundled(packId, own)
        else Source.Missing(packId, PackState.MISSING, bootError ?: "packs are not available in this build")
    }

    /** الحالة اللي تتعرض للمستخدم لما [source] ما لقيتش حاجة. */
    fun stateOf(packId: String): PackState? =
        try { (manager?.resolve(packId) as? ContentHandle.Unavailable)?.state } catch (e: Throwable) { null }

    /**
     * هل الأصل ده موجود فعلًا في الـAPK؟
     *
     * `AssetManager.open` بيرمي على مجلد (زي `library2`)، فلو الفتح فشل بنجرّب `list` —
     * مجلد موجود وفيه حاجة = موجود. الفحص ده هو اللي بيمنع الكتالوج من إنه «يوعد» بنسخة
     * مشحونة مش موجودة، وهي الحالة اللي بتحصل بالظبط أول ما صاحب التطبيق يشيل أصل من الـAPK
     * بعد ما المحتوى بقى حزمة.
     */
    fun assetExists(ctx: Context, assetPath: String): Boolean {
        if (assetPath.isBlank()) return false
        return try {
            ctx.assets.open(assetPath).close()
            true
        } catch (e: Throwable) {
            try {
                (ctx.assets.list(assetPath) ?: emptyArray()).isNotEmpty()
            } catch (e2: Throwable) {
                false
            }
        }
    }

    private fun join(base: String, relative: String): String {
        if (relative.isBlank()) return base
        return base.trimEnd('/') + "/" + relative.trimStart('/')
    }
}

/**
 * المحتوى اللي القارئ محتاجه مش موجود ولا متنزّل. الرسالة بتوصل للمستخدم كما هي
 * (`message`)، فبتتكتب بالعربي وبتقول إنه بيتنزّل، مش «خطأ غير معروف».
 */
class ContentNotReady(
    message: String,
    val packId: String
) : IllegalStateException(message)

/** نص الحالة الموحّد اللي بيتعرض في أي شاشة محتواها لسه ما نزلش. */
object PackPrompt {
    const val DOWNLOADING = "المحتوى ده بيتنزّل. افتح مركز التنزيلات وابدأ التنزيل، وبعدها الشاشة دي هتشتغل."
    const val NOT_PUBLISHED = "المحتوى ده لسه ما اتنشرش للتنزيل في النسخة دي."
}
