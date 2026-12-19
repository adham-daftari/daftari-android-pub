package com.daftari.app.data.packs

/** What a pack holds. The kind decides where it is stored and how a feature reads it. */
enum class PackKind(val id: String, val media: Boolean) {
    /** Scanned mushaf page images, one pack per riwayah. Bulk image media. */
    MUSHAF_PAGES("mushaf_pages", true),

    /** Page text coordinates for word hit-testing, one pack per riwayah. Small, queried often. */
    MUSHAF_WORDS("mushaf_words", false),

    /** Recitation audio, one pack per reciter. The largest packs in the app. */
    RECITATION_AUDIO("recitation_audio", true),

    /** Adhkar audio clips (the licensed OpenDua set and any future set). */
    ADHKAR_AUDIO("adhkar_audio", true),

    /** Tafsir text, one pack per work. Read as JSON or SQLite. */
    TAFSIR("tafsir", false),

    /** Hadith collections with grading and reference. Read as SQLite. */
    HADITH("hadith", false),

    /** The library: whole books with their structure. Read as SQLite. */
    LIBRARY("library", false),

    /** Fatwa corpus with per-entry source. Read as JSON. */
    FATWA("fatwa", false),

    /** Quran text itself (bundled in the APK today; a pack exists so a riwayah can be added). */
    QURAN_TEXT("quran_text", false),

    /** Anything else, e.g. fonts or a seasonal theme's assets. */
    OTHER("other", false);

    companion object {
        fun fromId(id: String): PackKind? = values().firstOrNull { it.id.equals(id, ignoreCase = true) }
    }
}

/** How the downloaded bytes turn into files on disk. */
enum class Packaging(val id: String) {
    /** A single file, stored as-is (audio clip, single JSON). */
    FILE("file"),

    /** A zip archive whose members are the pack's files. */
    ZIP("zip"),

    /** The manifest's own JSON is the payload (tiny packs). */
    INLINE("inline");

    companion object {
        fun fromId(id: String): Packaging? = values().firstOrNull { it.id.equals(id, ignoreCase = true) }
    }
}

data class PackDependency(val id: String, val minVersion: Int)

data class PackFile(val path: String, val sizeBytes: Long, val sha256: String)

/**
 * A pack as the app knows it. Parsed from the catalog that ships inside the APK, never from the
 * network: the checksum and size in here are the authority for what a download must produce.
 */
data class PackManifest(
    val schema: Int,
    val id: String,
    val title: Map<String, String>,
    val kind: PackKind,
    val version: Int,
    /** Bytes the user downloads. */
    val sizeBytes: Long,
    /** Bytes the pack occupies once installed (equal to sizeBytes except for ZIP packs). */
    val installedBytes: Long,
    /** SHA-256 of the file list: the identity of the content, whatever route it arrived by. */
    val checksum: String,
    /** SHA-256 of the bytes that come over the wire, checked the moment the transfer ends. */
    val artifactSha256: String,
    val packaging: Packaging,
    /** Directory URL ending in '/', or the full file URL for FILE/INLINE packs. */
    val baseUrl: String,
    val files: List<PackFile>,
    val entryFile: String?,
    val dependencies: List<PackDependency>,
    val minAppVersion: Int,
    /** Version of the content format this pack conforms to. Older app code refuses newer formats. */
    val schemaVersion: Int,
    val licence: PackLicence?,
    /** Set when the same content already ships inside the APK. */
    val bundled: PackBundled?,
    val meta: Map<String, String>,
    /** Whether this pack may download on a metered connection without asking. */
    val meteredOk: Boolean,
    /** Pack ids this one supersedes; installing it makes them removable. */
    val supersedes: List<String>,

    /**
     * The catalog knows this pack but its files are not published for download yet: no size, no
     * hashes, no URL. The state is NOT_PUBLISHED and no download is offered, so nothing can be
     * checked against a placeholder hash and no request is made to a URL that does not exist.
     * The bundled copy, when there is one, keeps serving the feature in the meantime.
     */
    val artifactPending: Boolean = false
) {
    fun title(primary: String = "ar"): String = title[primary] ?: title["en"] ?: id

    val singleFileUrl: String
        get() = when (packaging) {
            Packaging.FILE -> if (baseUrl.endsWith("/")) baseUrl + (entryFile ?: error("entryFile required")) else baseUrl
            Packaging.INLINE -> baseUrl
            Packaging.ZIP -> if (baseUrl.endsWith("/")) baseUrl + "$id-$version.zip" else baseUrl
        }

    fun fileUrl(path: String): String = if (baseUrl.endsWith("/")) baseUrl + path else "$baseUrl/$path"

    companion object {
        val ID_PATTERN by lazy { Regex("^[a-z0-9]+([.][a-z0-9-]+)*$") }
        private val SHA256_PATTERN by lazy { Regex("^[0-9a-f]{64}$") }

        fun parse(json: Json): PackManifest = parse(json, strict = true)

        /**
         * @param strict when true every rule is enforced (catalog shipped in the APK).
         * When false only the rules a feature cannot survive without are enforced.
         */
        fun parse(json: Json, strict: Boolean): PackManifest {
            val o = json.asObjectOrNull() ?: throw PackFormatException("manifest is not an object")
            val schema = o.reqInt("schema")
            if (schema != 1) throw PackFormatException("unsupported manifest schema $schema")

            val id = o.reqString("id")
            if (!ID_PATTERN.matches(id)) throw PackFormatException("bad pack id '$id'")

            val kind = PackKind.fromId(o.reqString("kind")) ?: throw PackFormatException("unknown kind '${o["kind"]?.asStringOrNull()}'")
            val packaging = Packaging.fromId(o.reqString("packaging")) ?: throw PackFormatException("unknown packaging")

            val version = o.reqInt("version")
            if (version < 1) throw PackFormatException("version must be >= 1")

            // حزمة معروفة في الكتالوج وملفاتها لسه ما اتنشرتش: الهوية والاعتماديات والحجم
            // المقصود معروفين، والبصمات لأ. الحالة بتبقى NOT_PUBLISHED ومفيش تنزيل بيتعرض —
            // فمافيش بصمة مخترعة بتفشل التحقق ولا طلب بيروح لرابط مش موجود.
            val pending = o["artifactPending"]?.asBoolOrNull() ?: false

            val sizeBytes = o["sizeBytes"]?.asLongOrNull()
                ?: if (pending) 0L else throw PackFormatException("missing integer 'sizeBytes'")
            if (if (pending) sizeBytes < 0 else sizeBytes < 1) throw PackFormatException("sizeBytes must be positive")

            val installedBytes = o["installedBytes"]?.asLongOrNull() ?: sizeBytes
            if (if (pending) installedBytes < 0 else installedBytes < 1) throw PackFormatException("installedBytes must be positive")

            val checksum = (
                o["checksum"]?.asStringOrNull()
                    ?: if (pending) "" else throw PackFormatException("missing string 'checksum'")
                ).lowercase()
            if (checksum.isNotEmpty() && !SHA256_PATTERN.matches(checksum)) throw PackFormatException("checksum must be 64 hex characters")
            if (checksum.isEmpty() && !pending) throw PackFormatException("checksum must be 64 hex characters")

            val baseUrl = o["baseUrl"]?.asStringOrNull()
                ?: if (pending) "" else throw PackFormatException("missing string 'baseUrl'")
            if (strict && baseUrl.isNotEmpty() && !baseUrl.startsWith("https://")) throw PackFormatException("baseUrl must be https")
            if (strict && baseUrl.isNotEmpty() && !baseUrl.endsWith("/") && packaging == Packaging.ZIP) throw PackFormatException("zip baseUrl must end with '/'")

            val title = o["title"]?.asObjectOrNull()?.mapValues { it.value.asStringOrNull() ?: "" }
                ?: mapOf("ar" to id)
            if (strict && title.values.all { it.isBlank() }) throw PackFormatException("title is empty")

            val files = (o["files"]?.asArrayOrNull() ?: emptyList()).map { f ->
                val fo = f.asObjectOrNull() ?: throw PackFormatException("file entry is not an object")
                val path = fo.reqString("path")
                validateRelativePath(path)
                val sha = fo.reqString("sha256").lowercase()
                if (!SHA256_PATTERN.matches(sha)) throw PackFormatException("bad file checksum for '$path'")
                PackFile(path, fo.reqLong("size"), sha)
            }
            if (files.map { it.path }.toSet().size != files.size) throw PackFormatException("duplicate file path in manifest")
            if (!pending && packaging == Packaging.FILE && files.size != 1) throw PackFormatException("FILE packaging needs exactly one file entry")
            if (!pending && packaging == Packaging.ZIP && files.isEmpty()) throw PackFormatException("ZIP packaging needs a file list")
            if (strict && !pending && files.sumOf { it.sizeBytes } != installedBytes) {
                throw PackFormatException("installedBytes does not match the sum of file sizes")
            }

            val artifactRaw = o["artifactSha256"]?.asStringOrNull()
                ?: if (packaging != Packaging.ZIP) files.firstOrNull()?.sha256 else null
            val artifactSha256 = (
                artifactRaw ?: if (pending) "" else throw PackFormatException("artifactSha256 is required for zip packs")
                ).lowercase()
            if (artifactSha256.isNotEmpty() && !SHA256_PATTERN.matches(artifactSha256)) throw PackFormatException("bad artifactSha256")

            val entry = o["entryFile"]?.asStringOrNull()
            if (!pending && packaging == Packaging.FILE && entry == null) throw PackFormatException("FILE packaging needs entryFile")

            val deps = (o["dependencies"]?.asArrayOrNull() ?: emptyList()).map { d ->
                val dobj = d.asObjectOrNull() ?: throw PackFormatException("dependency is not an object")
                val did = dobj.reqString("id")
                if (!ID_PATTERN.matches(did)) throw PackFormatException("bad dependency id '$did'")
                if (did == id) throw PackFormatException("pack depends on itself")
                PackDependency(did, dobj["minVersion"]?.asIntOrNull() ?: 1)
            }

            val licence = o["licence"]?.asObjectOrNull()?.let {
                PackLicence(
                    name = it["name"]?.asStringOrNull() ?: "",
                    url = it["url"]?.asStringOrNull() ?: "",
                    attribution = it["attribution"]?.asStringOrNull() ?: ""
                )
            }
            val bundled = o["bundled"]?.asObjectOrNull()?.let {
                PackBundled(
                    assetPath = it.reqString("assetPath"),
                    version = it["version"]?.asIntOrNull() ?: version
                )
            }

            return PackManifest(
                schema = schema,
                id = id,
                title = title,
                kind = kind,
                version = version,
                sizeBytes = sizeBytes,
                installedBytes = installedBytes,
                checksum = checksum,
                artifactSha256 = artifactSha256,
                packaging = packaging,
                baseUrl = baseUrl,
                files = files,
                entryFile = entry,
                dependencies = deps,
                minAppVersion = o["minAppVersion"]?.asIntOrNull() ?: 0,
                schemaVersion = o["schemaVersion"]?.asIntOrNull() ?: 1,
                licence = licence,
                bundled = bundled,
                meta = o["meta"]?.asObjectOrNull()?.mapValues { it.value.asStringOrNull() ?: "" } ?: emptyMap(),
                meteredOk = o["meteredOk"]?.asBoolOrNull() ?: (sizeBytes <= METERED_FREE_BYTES),
                supersedes = (o["supersedes"]?.asArrayOrNull() ?: emptyList()).mapNotNull { it.asStringOrNull() },
                artifactPending = pending
            )
        }

        /** Packs up to this size may use a metered connection unless the manifest says otherwise. */
        const val METERED_FREE_BYTES = 20L * 1024 * 1024

        fun validateRelativePath(path: String) {
            if (path.isBlank()) throw PackFormatException("empty file path")
            if (path.startsWith("/") || path.contains('\\')) throw PackFormatException("absolute or windows path '$path'")
            if (path.split('/').any { it == ".." || it == "." || it.isEmpty() }) throw PackFormatException("path traversal in '$path'")
        }
    }
}

data class PackLicence(val name: String, val url: String, val attribution: String)

/** The same content already inside the APK, at an asset path. */
data class PackBundled(val assetPath: String, val version: Int)

internal fun Map<String, Json>.reqString(key: String): String =
    this[key]?.asStringOrNull() ?: throw PackFormatException("missing string '$key'")

internal fun Map<String, Json>.reqInt(key: String): Int =
    this[key]?.asIntOrNull() ?: throw PackFormatException("missing integer '$key'")

internal fun Map<String, Json>.reqLong(key: String): Long =
    this[key]?.asLongOrNull() ?: throw PackFormatException("missing integer '$key'")
