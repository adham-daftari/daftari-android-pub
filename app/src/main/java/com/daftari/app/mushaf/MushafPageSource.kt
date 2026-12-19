package com.daftari.app.mushaf

import android.content.res.AssetManager
import com.daftari.app.mushaf.core.JsonException
import com.daftari.app.mushaf.core.JsonParser
import com.daftari.app.mushaf.core.PageWords
import com.daftari.app.mushaf.core.WordPack
import com.daftari.app.mushaf.core.WordPackException
import com.daftari.app.mushaf.core.CancelToken
import com.daftari.app.mushaf.core.WordSource
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import java.util.zip.GZIPInputStream

/**
 * Where the pages and their word files come from.
 *
 * One manifest describes a pack, whether it ships inside the APK or arrives later as a
 * downloaded pack in app-private storage, so the renderer does not care which. The data layer
 * owns how packs are fetched and verified; this interface is the only thing the mushaf module
 * needs from it.
 *
 * Manifest (`mushaf/manifest.json`, format specified in WORD-PACK-FORMAT.md):
 *
 * ```json
 * {
 *   "format": "daftari.mushaf.pack", "version": 1,
 *   "edition": "madinah-1441", "pages": 604,
 *   "images": {"dir": "images", "variants": [
 *     {"name": "1x", "width": 1260, "height": 1785, "pattern": "page-%04d.jpg"}
 *   ]},
 *   "words": {"dir": "words", "pattern": "page-%04d.json", "gzip": false}
 * }
 * ```
 */
data class PageVariant(val name: String, val widthPx: Int, val heightPx: Int, val pattern: String)

interface MushafPageSource {
    val edition: String
    val pageCount: Int
    fun variants(): List<PageVariant>
    fun openImage(page: Int, variant: PageVariant): InputStream
    /** Word geometry for a page, or null when the pack ships no word data. */
    fun openWords(page: Int): InputStream?
    fun describe(): String
}

/** Shared manifest reading and file naming. */
object MushafPackManifest {
    const val FORMAT = "daftari.mushaf.pack"
    const val VERSION = 1

    data class Parsed(
        val edition: String,
        val pageCount: Int,
        val imageDir: String,
        val variants: List<PageVariant>,
        val wordsDir: String?,
        val wordsPattern: String,
        val wordsGzip: Boolean
    )

    fun parse(text: String): Parsed {
        val root = try {
            JsonParser.parse(text).asObj("manifest")
        } catch (e: JsonException) {
            throw IOException("mushaf manifest is not valid JSON: ${e.message}")
        }
        val format = root["format"]?.asStr("format") ?: FORMAT
        if (format != FORMAT) throw IOException("unknown mushaf manifest format \"$format\"")
        val version = root["version"]?.asInt("version") ?: 1
        if (version > VERSION) throw IOException("mushaf manifest version $version is newer than this build reads ($VERSION)")
        val pages = root["pages"]?.asInt("pages") ?: throw IOException("mushaf manifest has no \"pages\"")
        if (pages <= 0) throw IOException("mushaf manifest says \"pages\": $pages")
        val images = root["images"]?.asObj("images") ?: throw IOException("mushaf manifest has no \"images\"")
        val imageDir = images["dir"]?.asStr("images.dir") ?: "images"
        val variants = ArrayList<PageVariant>()
        (images["variants"] as? com.daftari.app.mushaf.core.Json.Arr)?.items?.forEachIndexed { i, raw ->
            val o = raw.asObj("images.variants[$i]")
            variants.add(
                PageVariant(
                    name = o["name"]?.asStr("images.variants[$i].name") ?: "v$i",
                    widthPx = o["width"]?.asInt("images.variants[$i].width") ?: 0,
                    heightPx = o["height"]?.asInt("images.variants[$i].height") ?: 0,
                    pattern = o["pattern"]?.asStr("images.variants[$i].pattern") ?: "page-%04d.jpg"
                )
            )
        }
        if (variants.isEmpty()) {
            variants.add(PageVariant("default", 0, 0, "page-%04d.jpg"))
        }
        variants.sortBy { if (it.widthPx <= 0) Int.MAX_VALUE else it.widthPx }
        val words = root["words"] as? com.daftari.app.mushaf.core.Json.Obj
        return Parsed(
            edition = root["edition"]?.asStr("edition") ?: "",
            pageCount = pages,
            imageDir = imageDir,
            variants = variants,
            wordsDir = words?.get("dir")?.asStr("words.dir"),
            wordsPattern = words?.get("pattern")?.asStr("words.pattern") ?: "page-%04d.json",
            wordsGzip = (words?.get("gzip") as? com.daftari.app.mushaf.core.Json.Bool)?.value ?: false
        )
    }

    fun fileName(pattern: String, page: Int): String = try {
        String.format(pattern, page)
    } catch (e: Exception) {
        pattern.replace("%04d", page.toString().padStart(4, '0')).replace("%d", page.toString())
    }

    /** Smallest variant that is at least as wide as the screen, else the widest available. */
    fun variantFor(variants: List<PageVariant>, targetWidthPx: Int): PageVariant {
        if (variants.isEmpty()) throw IOException("mushaf pack declares no image variants")
        if (targetWidthPx <= 0) return variants.last()
        return variants.firstOrNull { it.widthPx >= targetWidthPx } ?: variants.last()
    }
}

/** A pack that lives in the APK's assets. */
class AssetMushafPageSource(
    private val assets: AssetManager,
    private val baseDir: String
) : MushafPageSource, WordSource {
    private val manifest: MushafPackManifest.Parsed = MushafPackManifest.parse(
        assets.open("$baseDir/manifest.json").use { it.readBytes().toString(Charsets.UTF_8) }
    )

    override val edition: String get() = manifest.edition
    override val pageCount: Int get() = manifest.pageCount
    override fun variants(): List<PageVariant> = manifest.variants

    override fun openImage(page: Int, variant: PageVariant): InputStream {
        val name = MushafPackManifest.fileName(variant.pattern, page)
        return assets.open("$baseDir/${manifest.imageDir}/$name")
    }

    override fun openWords(page: Int): InputStream? {
        val dir = manifest.wordsDir ?: return null
        val name = MushafPackManifest.fileName(manifest.wordsPattern, page)
        val path = "$baseDir/$dir/$name"
        val stream = try {
            assets.open(path)
        } catch (e: IOException) {
            return null
        }
        return if (manifest.wordsGzip) GZIPInputStream(stream) else stream
    }

    override fun words(page: Int, cancel: CancelToken): PageWords? {
        val stream = openWords(page) ?: return null
        val text = stream.use { it.readBytes().toString(Charsets.UTF_8) }
        if (cancel.isCancelled) return null
        return WordPack.parse(text, expectedPage = page)
    }

    override fun describe(): String = "assets:$baseDir (${manifest.edition}, ${manifest.pageCount} pages)"
}

/** A pack in app-private storage, which is how downloaded packs arrive. */
class FileMushafPageSource(private val root: File) : MushafPageSource, WordSource {
    private val manifest: MushafPackManifest.Parsed = MushafPackManifest.parse(
        File(root, "manifest.json").readText(Charsets.UTF_8)
    )

    override val edition: String get() = manifest.edition
    override val pageCount: Int get() = manifest.pageCount
    override fun variants(): List<PageVariant> = manifest.variants

    override fun openImage(page: Int, variant: PageVariant): InputStream {
        val file = File(File(root, manifest.imageDir), MushafPackManifest.fileName(variant.pattern, page))
        if (!file.isFile) throw IOException("missing page image ${file.absolutePath}")
        return FileInputStream(file)
    }

    override fun openWords(page: Int): InputStream? {
        val dir = manifest.wordsDir ?: return null
        val file = File(File(root, dir), MushafPackManifest.fileName(manifest.wordsPattern, page))
        if (!file.isFile) return null
        val stream = FileInputStream(file)
        return if (manifest.wordsGzip) GZIPInputStream(stream) else stream
    }

    override fun words(page: Int, cancel: CancelToken): PageWords? {
        val stream = openWords(page) ?: return null
        val text = stream.use { it.readBytes().toString(Charsets.UTF_8) }
        if (cancel.isCancelled) return null
        return try {
            WordPack.parse(text, expectedPage = page)
        } catch (e: WordPackException) {
            throw IOException("page $page: ${e.message}", e)
        }
    }

    override fun describe(): String = "file:${root.absolutePath} (${manifest.edition}, ${manifest.pageCount} pages)"
}
