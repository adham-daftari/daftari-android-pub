package com.daftari.app.data.packs

/**
 * The catalog is the list of packs the app can install, shipped inside the APK as an asset.
 *
 * Why in the APK and not downloaded: the size and the SHA-256 of every pack come from here, and a
 * download is only accepted if it matches them. If the catalog came over the network, whoever
 * controls that network could hand the app a different pack with a matching checksum. Updating the
 * catalog therefore needs a new app build, which is fine for a personal app that updates by APK
 * anyway, and it is the only way to make "verified after download" mean anything.
 */
data class PackCatalog(
    val schema: Int,
    val catalogVersion: Int,
    val generatedAt: String,
    val packs: List<PackManifest>
) {
    private val byId: Map<String, PackManifest> = packs.associateBy { it.id }

    fun pack(id: String): PackManifest? = byId[id]

    fun byKind(kind: PackKind): List<PackManifest> = packs.filter { it.kind == kind }

    /** Packs this pack needs, in install order (dependencies first). Missing ones are returned too. */
    fun dependenciesOf(id: String, version: Int? = null): List<PackManifest> {
        val seen = LinkedHashSet<String>()
        val out = ArrayList<PackManifest>()
        fun walk(packId: String) {
            val m = byId[packId] ?: return
            for (d in m.dependencies) {
                if (!seen.add(d.id)) continue
                byId[d.id]?.let { out.add(it) }
                walk(d.id)
            }
        }
        walk(id)
        return out
    }

    /** Every pack that names [id] in its dependencies, at any depth. */
    fun dependentsOf(id: String): List<PackManifest> = packs.filter { m -> m.dependencies.any { it.id == id } }

    companion object {
        fun parse(text: String): PackCatalog {
            val root = Json.parse(text).asObjectOrNull() ?: throw PackFormatException("catalog is not an object")
            val schema = root["schema"]?.asIntOrNull() ?: throw PackFormatException("catalog.schema missing")
            if (schema != 1) throw PackFormatException("unsupported catalog schema $schema")
            val list = root["packs"]?.asArrayOrNull() ?: throw PackFormatException("catalog.packs missing")
            val packs = list.map { PackManifest.parse(it, strict = true) }
            val dupes = packs.groupBy { it.id }.filterValues { it.size > 1 }.keys
            if (dupes.isNotEmpty()) throw PackFormatException("duplicate pack ids in catalog: $dupes")
            for (m in packs) {
                for (d in m.dependencies) {
                    val target = packs.firstOrNull { it.id == d.id }
                        ?: throw PackFormatException("pack '${m.id}' depends on unknown '${d.id}'")
                    if (target.version < d.minVersion) {
                        throw PackFormatException("pack '${m.id}' needs '${d.id}' >= ${d.minVersion}, catalog has ${target.version}")
                    }
                }
            }
            return PackCatalog(
                schema = schema,
                catalogVersion = root["catalogVersion"]?.asIntOrNull() ?: 1,
                generatedAt = root["generatedAt"]?.asStringOrNull() ?: "",
                packs = packs
            )
        }
    }
}
