package com.app.lumio.owner.feature.account.data

private val BLANK_LINES = Regex("\n\\s*\n")

/** One licence text and the parts of the app that it covers. */
data class License(val parts: List<String>, val paragraphs: List<String>)

/**
 * The licences in the order of `licenses.txt`, whose lines are `part = file with the text`. [read] returns
 * what an asset contains.
 */
fun readLicenses(read: (String) -> String): List<License> =
    read("licenses.txt").lines().filter(String::isNotBlank)
        .map { line -> line.split(" = ").also { require(it.size == 2) { "licenses.txt: $line" } } }
        .groupBy({ (_, text) -> text }, { (part) -> part })
        .map { (text, parts) -> License(parts, paragraphs(read(text))) }

/** A checkout on Windows ends the lines of the texts with CRLF. */
private fun paragraphs(text: String): List<String> =
    text.replace("\r\n", "\n").split(BLANK_LINES).map { it.trim('\n') }.filter(String::isNotBlank)
