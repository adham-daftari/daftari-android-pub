package com.daftari.app.mushaf.core

/**
 * Load timings and cache state, in one place, so the engine can report what it did instead of
 * claiming it is fast. The view writes the numbers into logcat on demand and the debug screen
 * (owned elsewhere) can read [summary].
 */
class MushafMetrics(private val window: Int = 128) {

    private val loadMillis = ArrayDeque<Long>()
    private val turnMillis = ArrayDeque<Long>()
    private val wordMillis = ArrayDeque<Long>()
    var loads: Long = 0
        private set
    var failures: Long = 0
        private set
    var cancellations: Long = 0
        private set

    fun recordLoad(millis: Long) {
        loads++
        push(loadMillis, millis)
    }

    fun recordTurn(millis: Long) {
        push(turnMillis, millis)
    }

    fun recordWords(millis: Long) {
        push(wordMillis, millis)
    }

    fun recordFailure() {
        failures++
    }

    fun recordCancellation() {
        cancellations++
    }

    private fun push(into: ArrayDeque<Long>, value: Long) {
        into.addLast(value)
        while (into.size > window) into.removeFirst()
    }

    fun percentileLoad(p: Int): Long = percentile(loadMillis, p)
    fun percentileTurn(p: Int): Long = percentile(turnMillis, p)
    fun percentileWords(p: Int): Long = percentile(wordMillis, p)

    private fun percentile(values: ArrayDeque<Long>, p: Int): Long {
        if (values.isEmpty()) return 0
        val sorted = values.toList().sorted()
        val index = ((sorted.size - 1) * p / 100.0).toInt().coerceIn(0, sorted.size - 1)
        return sorted[index]
    }

    fun summary(cache: CacheStats?): String {
        val load = if (loadMillis.isEmpty()) "no loads" else
            "load p50 ${percentileLoad(50)}ms p95 ${percentileLoad(95)}ms max ${percentileLoad(100)}ms (n=${loadMillis.size})"
        val turn = if (turnMillis.isEmpty()) "" else
            "; turn p50 ${percentileTurn(50)}ms p95 ${percentileTurn(95)}ms (n=${turnMillis.size})"
        val words = if (wordMillis.isEmpty()) "" else
            "; words p50 ${percentileWords(50)}ms (n=${wordMillis.size})"
        val cachePart = if (cache == null) "" else
            "; cache ${cache.entries} pages ${cache.bytes / 1024}KB peak ${cache.peakBytes / 1024}KB budget ${cache.budgetBytes / 1024}KB" +
                " hits ${cache.hits} misses ${cache.misses} evictions ${cache.evictions}" +
                if (cache.overBudget) " OVER BUDGET" else ""
        return load + turn + words + cachePart + "; loads $loads failures $failures cancelled $cancellations"
    }

    fun reset() {
        loadMillis.clear()
        turnMillis.clear()
        wordMillis.clear()
        loads = 0
        failures = 0
        cancellations = 0
    }
}
