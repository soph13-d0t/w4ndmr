package com.w4ndmr.app.data.net

import java.util.Locale

data class ParsedHeaders(
    val headers: Map<String, String>,
    val errors: List<String>
)

object HeaderPolicy {
    private val NAME = Regex("""[!#$%&'*+\-.^_`|~0-9A-Za-z]+""")

    private val RESERVED = setOf(
        "authorization",
        "connection",
        "content-length",
        "cookie",
        "expect",
        "host",
        "if-range",
        "proxy-authorization",
        "range",
        "te",
        "trailer",
        "transfer-encoding",
        "upgrade"
    )

    fun sanitize(headers: Map<String, String>): Map<String, String> = buildMap {
        headers.forEach { (rawName, value) ->
            val name = rawName.trim()
            if (!isAllowed(name, value)) return@forEach
            put(name, value)
        }
    }

    fun parse(text: String): ParsedHeaders {
        val headers = linkedMapOf<String, String>()
        val errors = mutableListOf<String>()
        text.lineSequence().forEachIndexed { index, rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty()) return@forEachIndexed
            val separator = line.indexOf(':')
            if (separator <= 0) {
                errors += "Line ${index + 1}: expected Name: value"
                return@forEachIndexed
            }
            val name = line.substring(0, separator).trim()
            val value = line.substring(separator + 1).trim()
            when {
                !NAME.matches(name) ->
                    errors += "Line ${index + 1}: invalid header name"
                name.lowercase(Locale.US) in RESERVED ->
                    errors += "Line ${index + 1}: $name is managed by the app"
                value.any { it == '\r' || it == '\n' || it == '\u0000' } ->
                    errors += "Line ${index + 1}: invalid header value"
                else -> headers[name] = value
            }
        }
        return ParsedHeaders(headers, errors)
    }

    fun format(headers: Map<String, String>): String =
        headers.entries.joinToString("\n") { (name, value) -> "$name: $value" }

    private fun isAllowed(name: String, value: String): Boolean =
        NAME.matches(name) &&
            name.lowercase(Locale.US) !in RESERVED &&
            value.none { it == '\r' || it == '\n' || it == '\u0000' }
}
