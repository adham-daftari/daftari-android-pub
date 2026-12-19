package com.daftari.app.mushaf

import com.daftari.app.mushaf.core.WordPack
import com.daftari.app.mushaf.core.WordPackException
import java.io.File
import kotlin.system.exitProcess

/**
 * Checks a coordinate pack before it ships.
 *
 * The other agent builds 604 files; a pack that fails one page at a time in the app is much
 * worse than one that fails here. Run it on the JVM, no device needed:
 *
 * ```
 * java -cp mushaf.jar com.daftari.app.mushaf.MushafPackCheckKt <pack-directory>
 * ```
 *
 * Exit code 0 when every page parses (warnings allowed), 1 when any page is rejected.
 */
fun main(args: Array<String>) {
    if (args.isEmpty()) {
        println("usage: MushafPackCheck <pack-directory>")
        exitProcess(2)
    }
    val root = File(args[0])
    if (!root.isDirectory) {
        println("not a directory: ${root.absolutePath}")
        exitProcess(2)
    }

    val manifestFile = File(root, "manifest.json")
    var pages = 0
    var pattern = "page-%04d.json"
    var wordsDir = "words"
    var edition = ""
    if (manifestFile.isFile) {
        try {
            val parsed = MushafPackManifest.parse(manifestFile.readText(Charsets.UTF_8))
            pages = parsed.pageCount
            edition = parsed.edition
            wordsDir = parsed.wordsDir ?: "words"
            pattern = parsed.wordsPattern
        } catch (e: Exception) {
            println("manifest: ${e.message}")
            exitProcess(1)
        }
    } else {
        println("warning: no manifest.json, reading every .json under $wordsDir")
    }

    val wordsRoot = File(root, wordsDir)
    if (!wordsRoot.isDirectory) {
        println("no words directory: ${wordsRoot.absolutePath}")
        exitProcess(1)
    }

    val files: List<File> = if (pages > 0) {
        (1..pages).map { File(wordsRoot, MushafPackManifest.fileName(pattern, it)) }
    } else {
        wordsRoot.listFiles { f -> f.isFile && f.name.endsWith(".json") }?.sorted().orEmpty()
    }
    if (files.isEmpty()) {
        println("no page files found under ${wordsRoot.absolutePath}")
        exitProcess(1)
    }

    var errors = 0
    var warnings = 0
    var totalWords = 0
    var countedPages = 0
    var minWords = Int.MAX_VALUE
    var maxWords = 0
    val started = System.currentTimeMillis()

    for ((index, file) in files.withIndex()) {
        val expected = if (pages > 0) index + 1 else null
        if (!file.isFile) {
            println("ERROR page ${expected ?: "?"}: missing ${file.name}")
            errors++
            continue
        }
        try {
            val text = file.readText(Charsets.UTF_8)
            val page = WordPack.parse(text, expectedPage = expected)
            if (edition.isNotEmpty() && page.edition.isNotEmpty() && page.edition != edition) {
                println("ERROR page ${page.page}: edition \"${page.edition}\" but the manifest says \"$edition\"")
                errors++
            }
            val pageWarnings = WordPack.warnings(page)
            if (pageWarnings.isNotEmpty()) {
                warnings += pageWarnings.size
                pageWarnings.forEach { println("warn  page ${page.page}: ${it.substringAfter(": ", it)}") }
            }
            totalWords += page.words.size
            countedPages++
            if (page.words.size < minWords) minWords = page.words.size
            if (page.words.size > maxWords) maxWords = page.words.size
        } catch (e: WordPackException) {
            // The reader's message already names the page; do not say it twice.
            val detail = e.message ?: "unreadable"
            println(if (detail.startsWith("page ")) "ERROR $detail" else "ERROR page ${expected ?: file.name}: $detail")
            errors++
        } catch (e: Exception) {
            println("ERROR page ${expected ?: file.name}: ${e.javaClass.simpleName}: ${e.message}")
            errors++
        }
    }

    val elapsed = System.currentTimeMillis() - started
    val averageWords = if (countedPages == 0) 0 else totalWords / countedPages
    println(
        "checked ${files.size} pages in ${elapsed}ms: $errors errors, $warnings warnings; " +
            "words total $totalWords over $countedPages readable pages, average $averageWords, min $minWords, max $maxWords"
    )
    exitProcess(if (errors > 0) 1 else 0)
}
