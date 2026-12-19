package com.daftari.sync

/**
 * Hybrid logical clock stamp: (wall millis, counter, deviceId).
 *
 * Why not plain wall clock: two devices' clocks disagree by seconds, and a clock that is wrong by a
 * minute would decide who wins an edit. The counter keeps order when the wall clock does not move,
 * and the device id makes two stamps comparable even when both were produced in the same
 * millisecond, so every device reaches the same answer without trusting the other device's clock.
 *
 * Encoded form is fixed-width so plain string comparison is also correct:
 *   %016x-%04x-%s   e.g. 0000019b1f2c3d4e-0007-phone
 */
data class Hlc(val wall: Long, val counter: Int, val device: String) : Comparable<Hlc> {
    override fun compareTo(other: Hlc): Int {
        if (wall != other.wall) return if (wall < other.wall) -1 else 1
        if (counter != other.counter) return if (counter < other.counter) -1 else 1
        return device.compareTo(other.device)
    }

    fun encode(): String = "%016x-%04x-%s".format(wall, counter, device)

    override fun toString(): String = encode()

    companion object {
        val ZERO = Hlc(0L, 0, "")

        fun parse(s: String): Hlc? {
            val parts = s.split('-')
            if (parts.size < 3) return null
            val wall = parts[0].toLongOrNull(16) ?: return null
            val counter = parts[1].toIntOrNull(16) ?: return null
            val device = parts.subList(2, parts.size).joinToString("-")
            return Hlc(wall, counter, device)
        }

        fun max(a: Hlc?, b: Hlc?): Hlc = when {
            a == null -> b ?: ZERO
            b == null -> a
            else -> if (a >= b) a else b
        }

        fun maxOf(list: Iterable<Hlc>): Hlc = list.fold(ZERO) { acc, h -> if (h > acc) h else acc }
    }
}
