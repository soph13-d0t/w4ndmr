package com.w4ndmr.app.browser

import java.util.Locale

/**
 * Turns a rendered page into the readable part of it without a DOM parser. Script, style,
 * navigation and form blocks are dropped, block-level tags become line breaks so a nested
 * wrapper cannot swallow its children, and every remaining line is scored by length.
 */
object ReadingModeExtractor {

    data class Article(val title: String, val text: String) {
        val wordCount: Int get() = text.split(' ').count { it.isNotBlank() }
        val paragraphCount: Int get() = text.split("\n\n").count { it.isNotBlank() }
    }

    private const val MIN_PARAGRAPH_CHARS = 40
    private const val MIN_ARTICLE_CHARS = 200
    private const val MAX_HEADING_CHARS = 120
    private const val BLOCK_MARK = '\u0002'
    private const val HEADING_MARK = '\u0001'

    private val COMMENT = Regex("(?s)<!--.*?-->")
    private val DROPPED_BLOCK = Regex(
        "(?is)<(script|style|noscript|svg|iframe|form|nav|header|footer|aside|template|canvas" +
            "|object|embed|video|audio|select|button)\\b[^>]*>.*?</\\1\\s*>"
    )
    private val HEADING_OPEN = Regex("(?i)<h[1-6](?:\\s[^>]*)?>")
    private val BLOCK_BOUNDARY = Regex(
        "(?i)</?(?:p|div|section|article|li|blockquote|pre|figcaption|td|dd|dt|br|ul|ol|table" +
            "|h[1-6])(?:\\s[^>]*)?/?>"
    )
    private val ANY_TAG = Regex("<[^>]+>")
    private val TITLE = Regex("(?is)<title\\b[^>]*>(.*?)</title\\s*>")
    private val H1 = Regex("(?is)<h1\\b[^>]*>(.*?)</h1\\s*>")
    private val WHITESPACE = Regex("\\s+")
    private val ENTITY = Regex("&(#[0-9]{1,7}|#[xX][0-9a-fA-F]{1,6}|[a-zA-Z][a-zA-Z0-9]{1,31});")

    private val NAMED_ENTITIES = mapOf(
        "amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "nbsp" to " ",
        "ndash" to "\u2013", "mdash" to "\u2014", "hellip" to "\u2026", "lsquo" to "\u2018",
        "rsquo" to "\u2019", "ldquo" to "\u201c", "rdquo" to "\u201d", "laquo" to "\u00ab",
        "raquo" to "\u00bb", "copy" to "\u00a9", "reg" to "\u00ae", "trade" to "\u2122",
        "deg" to "\u00b0", "middot" to "\u00b7", "bull" to "\u2022", "euro" to "\u20ac",
        "eacute" to "\u00e9", "egrave" to "\u00e8", "uuml" to "\u00fc", "ouml" to "\u00f6",
        "auml" to "\u00e4", "szlig" to "\u00df"
    )

    fun extract(html: String?, fallbackTitle: String = ""): Article? {
        if (html.isNullOrBlank()) return null
        val cleaned = HEADING_OPEN.replace(
            DROPPED_BLOCK.replace(COMMENT.replace(html, " "), " "),
            "$BLOCK_MARK$HEADING_MARK"
        )
        val title = TITLE.find(cleaned)?.groupValues?.get(1)?.let(::toText)?.takeIf { it.isNotBlank() }
            ?: H1.find(cleaned)?.groupValues?.get(1)?.let(::toText)?.takeIf { it.isNotBlank() }
            ?: fallbackTitle.trim()

        val blocks = ArrayList<String>()
        var previous: String? = null
        for (raw in BLOCK_BOUNDARY.replace(cleaned, BLOCK_MARK.toString()).split(BLOCK_MARK)) {
            val heading = raw.startsWith(HEADING_MARK)
            val text = toText(if (heading) raw.substring(1) else raw)
            if (text.isEmpty()) continue
            val keep = if (heading) text.length <= MAX_HEADING_CHARS else text.length >= MIN_PARAGRAPH_CHARS
            if (!keep || text == previous) continue
            previous = text
            blocks.add(text)
        }

        val body = blocks.joinToString("\n\n")
        if (body.length < MIN_ARTICLE_CHARS) return null
        val fallback = blocks.firstOrNull()?.substringBefore(".")?.trim().orEmpty()
        return Article(title = title.ifBlank { fallback }, text = body)
    }

    private fun toText(fragment: String): String =
        WHITESPACE.replace(decodeEntities(ANY_TAG.replace(fragment, "")), " ").trim()

    private fun decodeEntities(text: String): String = ENTITY.replace(text) { match ->
        val body = match.groupValues[1]
        when {
            body.startsWith("#x") || body.startsWith("#X") ->
                body.drop(2).toIntOrNull(16)?.let(::codePoint) ?: match.value
            body.startsWith("#") ->
                body.drop(1).toIntOrNull()?.let(::codePoint) ?: match.value
            else -> NAMED_ENTITIES[body.lowercase(Locale.ROOT)] ?: match.value
        }
    }

    private fun codePoint(value: Int): String =
        if (value in 1..0x10FFFF && value !in 0xD800..0xDFFF) String(Character.toChars(value)) else ""
}
