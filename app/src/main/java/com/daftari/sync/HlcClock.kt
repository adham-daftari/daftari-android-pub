package com.daftari.sync

/**
 * The clock one device uses to stamp its own writes.
 *
 * `observe()` must be called with every stamp the device sees from the remote side before it writes
 * again. That is what makes [seen] meaningful: it records what this device knew at the moment it
 * wrote, which is the only thing that lets a merge tell a genuine concurrent edit from an edit made
 * after seeing a delete.
 */
class HlcClock(val device: String, private val now: () -> Long = { System.currentTimeMillis() }) {
    private var lastWall: Long = 0L
    private var lastCounter: Int = 0
    private var seenWatermark: Hlc = Hlc.ZERO

    /** Highest remote stamp this device has observed. */
    fun seen(): Hlc = seenWatermark

    fun observe(remote: Hlc?) {
        if (remote == null) return
        if (remote > seenWatermark) seenWatermark = remote
        if (remote.wall > lastWall || (remote.wall == lastWall && remote.counter > lastCounter)) {
            lastWall = remote.wall
            lastCounter = remote.counter
        }
    }

    /** Next stamp for a local write. Always strictly greater than anything seen or produced. */
    fun next(): Hlc {
        val w = now()
        if (w > lastWall) {
            lastWall = w
            lastCounter = 0
        } else {
            lastCounter += 1
        }
        val h = Hlc(lastWall, lastCounter, device)
        if (h > seenWatermark) seenWatermark = h
        return h
    }
}
