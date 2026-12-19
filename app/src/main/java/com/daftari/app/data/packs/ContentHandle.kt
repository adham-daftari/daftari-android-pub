package com.daftari.app.data.packs

import java.io.File
import java.io.InputStream

enum class ContentSource { PACK, BUNDLED }

/**
 * What a feature gets back from the index. Available means "you can read this now, either from an
 * installed pack or from the copy inside the APK"; the caller does not branch on which.
 */
sealed class ContentHandle {
    abstract val packId: String

    data class Available(
        override val packId: String,
        val version: Int,
        val source: ContentSource,
        val rootId: String?,
        /** Set when source == PACK. */
        val dir: File?,
        /** Set when source == BUNDLED: the asset directory (or file) inside the APK. */
        val assetPath: String?,
        /** An update exists; the feature keeps using what it has until the user installs it. */
        val hasUpdate: Boolean,
        val licence: PackLicence?
    ) : ContentHandle()

    data class Unavailable(
        override val packId: String,
        val state: PackState,
        /** Bytes the user would download to fix this. Shown before committing. */
        val downloadBytes: Long,
        /** Dependencies that are missing too, so a download screen can fetch them in order. */
        val missingDependencies: List<String>,
        val reason: String
    ) : ContentHandle()
}

/** Reads inside the APK. The app implements this with AssetManager. */
interface AssetOpener {
    fun exists(assetPath: String): Boolean
    fun open(assetPath: String): InputStream
    /** Names directly under an asset directory; empty when the path is a file or missing. */
    fun list(assetPath: String): List<String>
}

/**
 * Reading content the same way whether it came from a pack or from the APK. This is the piece that
 * makes "existing bundled assets keep working while the same content is also a pack" true without
 * touching a single feature: they ask the index, get a handle, and call one of these.
 */
object PackContent {
    fun open(assets: AssetOpener, handle: ContentHandle.Available, relative: String = ""): InputStream =
        when (handle.source) {
            ContentSource.PACK -> {
                val f = resolveFile(handle, relative)
                f.inputStream()
            }
            ContentSource.BUNDLED -> assets.open(joinAsset(handle.assetPath!!, relative))
        }

    fun resolveFile(handle: ContentHandle.Available, relative: String = ""): File {
        val dir = handle.dir ?: throw PackFormatException("handle for '${handle.packId}' is not backed by a directory")
        if (relative.isBlank()) return dir
        PackManifest.validateRelativePath(relative)
        val f = File(dir, relative)
        // Defence in depth: the manifest was validated, but a symlink or a corrupt install must not
        // let a feature read outside the pack directory.
        val root = dir.canonicalFile
        val target = f.canonicalFile
        if (!target.path.startsWith(root.path + File.separator) && target != root) {
            throw PackFormatException("path '$relative' escapes pack '${handle.packId}'")
        }
        return target
    }

    fun exists(assets: AssetOpener, handle: ContentHandle.Available, relative: String = ""): Boolean =
        when (handle.source) {
            ContentSource.PACK -> resolveFile(handle, relative).exists()
            ContentSource.BUNDLED -> assets.exists(joinAsset(handle.assetPath!!, relative))
        }

    /**
     * Some readers need a real file: SQLite cannot open an asset. A bundled database is copied out
     * once into the internal root and reused after that; the copy is keyed by pack id and version,
     * so a new APK with new bundled content makes a new copy instead of using a stale one.
     */
    fun seekableFile(
        assets: AssetOpener,
        handle: ContentHandle.Available,
        relative: String,
        copyRoot: StorageRoot
    ): File {
        if (handle.source == ContentSource.PACK) return resolveFile(handle, relative)
        val assetPath = joinAsset(handle.assetPath!!, relative)
        val name = assetPath.replace('/', '_')
        val out = File(File(copyRoot.dir, "bundled-cache"), "${handle.packId}-${handle.version}-$name")
        if (out.exists() && out.length() > 0) return out
        out.parentFile?.mkdirs()
        val tmp = File(out.parentFile, out.name + ".tmp")
        assets.open(assetPath).use { input -> tmp.outputStream().use { input.copyTo(it) } }
        if (!tmp.renameTo(out)) {
            tmp.copyTo(out, overwrite = true)
            tmp.delete()
        }
        return out
    }

    private fun joinAsset(base: String, relative: String): String {
        if (relative.isBlank()) return base
        PackManifest.validateRelativePath(relative)
        return base.trimEnd('/') + "/" + relative
    }
}
