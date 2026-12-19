package com.daftari.app.mushaf.core

import kotlin.math.abs
import kotlin.math.hypot

/**
 * The word-coordinate pack: where every word sits on a printed mushaf page.
 *
 * The format is specified in `mushaf/WORD-PACK-FORMAT.md`. This file is the only reader:
 * the view, the hit-tester and the pack validator all go through [WordPack.parse], so a
 * bad file fails with one message naming the page and the word index.
 */

/** A word's ink box on the page, in image pixels of the page image the pack declares. */
data class WordRect(
    val index: Int,
    val line: Int,
    val x: Int,
    val y: Int,
    val w: Int,
    val h: Int,
    val surah: Int,
    val ayah: Int,
    val wordInAyah: Int,
    val text: String? = null
) {
    val right: Int get() = x + w
    val bottom: Int get() = y + h

    fun contains(px: Float, py: Float): Boolean =
        px >= x && px <= right && py >= y && py <= bottom

    /** Distance from a point to the box, 0 when inside. */
    fun distanceTo(px: Float, py: Float): Float {
        val dx = when {
            px < x -> x - px
            px > right -> px - right
            else -> 0f
        }
        val dy = when {
            py < y -> y - py
            py > bottom -> py - bottom
            else -> 0f
        }
        return if (dx == 0f && dy == 0f) 0f else hypot(dx, dy)
    }
}

/** One printed line of the page. Baselines come from the pack, not from guessing. */
data class LineRect(val index: Int, val top: Int, val bottom: Int, val baseline: Int) {
    val height: Int get() = bottom - top
}

/** Result of a tap: the word, whether the tap landed inside its ink, and how far away it was. */
data class WordHit(val word: WordRect, val exact: Boolean, val distancePx: Float)

class WordPackException(message: String) : Exception(message)

/**
 * Everything known about one page's words. Immutable and cheap to keep: a dense page is
 * roughly 220 words, about 14 KB in memory.
 */
class PageWords(
    val page: Int,
    val edition: String,
    val imageWidth: Int,
    val imageHeight: Int,
    val lines: List<LineRect>,
    val words: List<WordRect>
) {
    /** Median line height, used to size the "close enough" radius for a tap in a gap. */
    val medianLineHeight: Float by lazy {
        if (lines.isEmpty()) {
            // Fall back to the median word height when the pack omits lines.
            val heights = words.map { it.h }.sorted()
            if (heights.isEmpty()) 0f else heights[heights.size / 2].toFloat()
        } else {
            lines.map { it.height }.sorted().let { it[it.size / 2].toFloat() }
        }
    }

    /**
     * Which word is at this image-space point.
     *
     * Exact containment wins. Otherwise the nearest word is returned if it is within
     * [maxDistancePx], so a tap in the gap between two words still picks a word while a
     * tap in the page margin picks nothing. Words per page are ~220, so a linear scan is
     * well under a frame; a spatial index would be noise at this size.
     */
    fun hitTest(px: Float, py: Float, maxDistancePx: Float): WordHit? {
        var best: WordRect? = null
        var bestDistance = Float.MAX_VALUE
        for (w in words) {
            if (w.contains(px, py)) return WordHit(w, true, 0f)
            val d = w.distanceTo(px, py)
            if (d < bestDistance) {
                bestDistance = d
                best = w
            }
        }
        val word = best ?: return null
        return if (bestDistance <= maxDistancePx) WordHit(word, false, bestDistance) else null
    }

    /** All words of one ayah, in reading order. */
    fun ayahWords(surah: Int, ayah: Int): List<WordRect> =
        words.filter { it.surah == surah && it.ayah == ayah }

    /** The line a point falls on, by vertical band. */
    fun lineAt(py: Float): LineRect? = lines.firstOrNull { py >= it.top && py <= it.bottom }
}

object WordPack {
    const val FORMAT = "daftari.mushaf.words"
    const val VERSION = 1

    /**
     * Parse one page file.
     *
     * @param expectedPage when the caller knows which page it asked for, a mismatch is an
     *   error rather than a silently wrong page (a real failure mode when a pack is built
     *   with an off-by-one in its file naming).
     */
    fun parse(text: String, expectedPage: Int? = null): PageWords {
        val root = try {
            JsonParser.parse(text).asObj("page file")
        } catch (e: JsonException) {
            throw WordPackException("not valid JSON: ${e.message}")
        }
        val format = root["format"]?.asStr("format")
            ?: throw WordPackException("missing \"format\"")
        if (format != FORMAT) throw WordPackException("unknown format \"$format\" (expected \"$FORMAT\")")
        val version = root["version"]?.asInt("version")
            ?: throw WordPackException("missing \"version\"")
        if (version != VERSION) throw WordPackException("unsupported version $version (this build reads $VERSION)")
        val page = root["page"]?.asInt("page")
            ?: throw WordPackException("missing \"page\"")
        if (expectedPage != null && page != expectedPage) {
            throw WordPackException("file says page $page but page $expectedPage was requested")
        }
        val edition = root["edition"]?.asStr("edition") ?: ""
        val image = root["image"]?.asObj("image")
            ?: throw WordPackException("page $page: missing \"image\"")
        val imageWidth = image["width"]?.asInt("image.width")
            ?: throw WordPackException("page $page: missing \"image.width\"")
        val imageHeight = image["height"]?.asInt("image.height")
            ?: throw WordPackException("page $page: missing \"image.height\"")
        if (imageWidth <= 0 || imageHeight <= 0) {
            throw WordPackException("page $page: image size must be positive, got ${imageWidth}x$imageHeight")
        }

        val lines = ArrayList<LineRect>()
        (root["lines"] as? Json.Arr)?.items?.forEachIndexed { i, raw ->
            val o = raw.asObj("page $page: lines[$i]")
            lines.add(
                LineRect(
                    index = o["i"]?.asInt("lines[$i].i") ?: (i + 1),
                    top = o["top"]?.asInt("lines[$i].top")
                        ?: throw WordPackException("page $page: lines[$i] has no \"top\""),
                    bottom = o["bottom"]?.asInt("lines[$i].bottom")
                        ?: throw WordPackException("page $page: lines[$i] has no \"bottom\""),
                    baseline = o["baseline"]?.asInt("lines[$i].baseline") ?: 0
                )
            )
        }

        val wordsJson = root["words"]?.asArr("words")
            ?: throw WordPackException("page $page: missing \"words\"")
        if (wordsJson.items.isEmpty()) throw WordPackException("page $page: \"words\" is empty")
        val words = ArrayList<WordRect>(wordsJson.items.size)
        wordsJson.items.forEachIndexed { i, raw ->
            val o = try {
                raw.asObj("words[$i]")
            } catch (e: JsonException) {
                throw WordPackException("page $page: ${e.message}")
            }
            val index = o["i"]?.asInt("words[$i].i") ?: i
            if (index != i) {
                throw WordPackException("page $page: word $i carries index $index (must equal its position)")
            }
            val x = int(o, "x", page, i)
            val y = int(o, "y", page, i)
            val w = int(o, "w", page, i)
            val h = int(o, "h", page, i)
            if (w <= 0 || h <= 0) throw WordPackException("page $page: word $i has an empty box (${w}x$h)")
            if (x < 0 || y < 0 || x + w > imageWidth || y + h > imageHeight) {
                throw WordPackException(
                    "page $page: word $i box ${x},${y} ${w}x$h falls outside the ${imageWidth}x$imageHeight page"
                )
            }
            words.add(
                WordRect(
                    index = index,
                    line = o["l"]?.asInt("words[$i].l") ?: 0,
                    x = x, y = y, w = w, h = h,
                    surah = o["s"]?.asInt("words[$i].s") ?: 0,
                    ayah = o["a"]?.asInt("words[$i].a") ?: 0,
                    wordInAyah = o["wi"]?.asInt("words[$i].wi") ?: 0,
                    text = (o["t"] as? Json.Str)?.value
                )
            )
        }
        return PageWords(page, edition, imageWidth, imageHeight, lines, words)
    }

    private fun int(o: Json.Obj, key: String, page: Int, word: Int): Int =
        o[key]?.asInt("words[$word].$key")
            ?: throw WordPackException("page $page: word $word has no \"$key\"")

    /**
     * Non-fatal problems a pack producer should fix. The loader logs these and carries on:
     * a page with warnings still renders and still hit-tests, it is just less good.
     */
    fun warnings(page: PageWords): List<String> {
        val out = ArrayList<String>()
        if (page.lines.isEmpty()) out.add("page ${page.page}: no \"lines\" array (line-level taps and baselines unavailable)")
        val expectedLines = page.words.map { it.line }.distinct().sorted()
        if (page.lines.isNotEmpty()) {
            val declared = page.lines.map { it.index }.toSet()
            val missing = expectedLines.filter { it != 0 && it !in declared }
            if (missing.isNotEmpty()) out.add("page ${page.page}: words reference undeclared lines $missing")
        }
        if (page.words.any { it.surah == 0 || it.ayah == 0 }) {
            out.add("page ${page.page}: some words carry no surah/ayah (s/a missing)")
        }
        // Reading order: lines ascending, and right-to-left inside a line.
        for (i in 1 until page.words.size) {
            val prev = page.words[i - 1]
            val cur = page.words[i]
            if (cur.line < prev.line) {
                out.add("page ${page.page}: word $i is on line ${cur.line} after line ${prev.line} (reading order)")
                break
            }
            if (cur.line == prev.line && cur.x > prev.x) {
                out.add("page ${page.page}: word $i starts right of word ${i - 1} on the same line (RTL reading order)")
                break
            }
        }
        // Overlapping ink boxes usually mean a segmentation error.
        for (i in page.words.indices) {
            val a = page.words[i]
            for (j in i + 1 until page.words.size) {
                val b = page.words[j]
                if (a.line != b.line) continue
                val ox = minOf(a.right, b.right) - maxOf(a.x, b.x)
                val oy = minOf(a.bottom, b.bottom) - maxOf(a.y, b.y)
                if (ox > 0 && oy > 0) {
                    val overlap = ox.toLong() * oy
                    val smaller = minOf(a.w.toLong() * a.h, b.w.toLong() * b.h)
                    if (overlap * 100 / smaller > 20) {
                        out.add("page ${page.page}: words $i and $j overlap by more than 20%")
                        break
                    }
                }
            }
        }
        val pageText = page.words.mapNotNull { it.text }
        if (pageText.isNotEmpty() && pageText.size != page.words.size) {
            out.add("page ${page.page}: only ${pageText.size} of ${page.words.size} words carry text")
        }
        if (abs(page.medianLineHeight) < 1f) out.add("page ${page.page}: degenerate line height")
        return out
    }
}

/** The pack's manifest: which files exist and how to find them. */
data class WordsManifest(
    val edition: String,
    val pageCount: Int,
    val pattern: String,
    val gzip: Boolean
) {
    companion object {
        const val FORMAT = "daftari.mushaf.words.manifest"

        fun parse(text: String): WordsManifest {
            val root = try {
                JsonParser.parse(text).asObj("manifest")
            } catch (e: JsonException) {
                throw WordPackException("manifest is not valid JSON: ${e.message}")
            }
            val format = root["format"]?.asStr("format") ?: FORMAT
            if (format != FORMAT && format != WordPack.FORMAT) {
                throw WordPackException("unknown manifest format \"$format\"")
            }
            val version = root["version"]?.asInt("version") ?: 1
            if (version != WordPack.VERSION) {
                throw WordPackException("manifest version $version is newer than this build reads ($version vs ${WordPack.VERSION})")
            }
            return WordsManifest(
                edition = root["edition"]?.asStr("edition") ?: "",
                pageCount = root["pages"]?.asInt("pages")
                    ?: throw WordPackException("manifest has no \"pages\""),
                pattern = root["page_pattern"]?.asStr("page_pattern") ?: "page-%04d.json",
                gzip = (root["gzip"] as? Json.Bool)?.value ?: false
            )
        }
    }
}
