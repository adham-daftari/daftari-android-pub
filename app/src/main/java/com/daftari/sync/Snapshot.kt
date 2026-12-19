package com.daftari.sync

/**
 * The file one device keeps in the user's Drive app-data folder.
 *
 * One file per device, named `daftari-sync-<device>.json`. That is the whole concurrency design:
 * a device only ever writes its own file, so two devices syncing at the same moment cannot
 * overwrite each other and there is no server-side merge to get wrong. Merging happens locally,
 * from the union of every device's file.
 *
 * Each op is a JSON array to keep the file small and diffable:
 *   ["SET","days:2026-12-13","q1","...","<hlc>","<seen>"]
 */
data class Envelope(
    val version: Int,
    val device: String,
    val watermark: Hlc,
    val ops: List<Op>
)

object EnvelopeCodec {

    const val VERSION = 1

    fun fileName(device: String): String = "daftari-sync-$device.json"

    fun encode(e: Envelope): String {
        val root = linkedMapOf<String, Any?>(
            "v" to e.version,
            "device" to e.device,
            "watermark" to e.watermark.encode(),
            "ops" to e.ops.map { listOf(it.kind.name, it.record, it.field, it.value, it.hlc.encode(), it.seen.encode()) }
        )
        return Json.write(root)
    }

    fun decode(text: String): Envelope {
        @Suppress("UNCHECKED_CAST")
        val root = Json.parse(text) as? Map<String, Any?> ?: throw IllegalArgumentException("not an envelope")
        val version = (root["v"] as? Double)?.toInt() ?: throw IllegalArgumentException("missing version")
        if (version > VERSION) throw IllegalArgumentException("envelope version $version is newer than this app")
        val device = root["device"] as? String ?: throw IllegalArgumentException("missing device")
        val watermark = Hlc.parse(root["watermark"] as? String ?: "") ?: Hlc.ZERO
        val ops = ArrayList<Op>()
        for (item in (root["ops"] as? List<*>) ?: emptyList<Any?>()) {
            val a = item as? List<*> ?: continue
            if (a.size < 6) continue
            val kind = OpKind.valueOf(a[0] as String)
            val hlc = Hlc.parse(a[4] as String) ?: continue
            val seen = Hlc.parse(a[5] as String) ?: Hlc.ZERO
            ops.add(Op(kind, a[1] as String, a[2] as String, a[3] as String, hlc, seen))
        }
        return Envelope(version, device, watermark, ops)
    }
}
