package com.w4ndmr.app.browser.userscripts

import org.json.JSONArray

/** Metadata block of a user script, plus its code. */
data class ParsedUserScript(
    val name: String,
    val namespace: String = "",
    val version: String = "",
    val description: String = "",
    val matches: List<String> = emptyList(),
    val excludeMatches: List<String> = emptyList(),
    val runAt: String = "document-end",
    val code: String
) {
    fun matchesJson(): String = JSONArray(matches).toString()
    fun excludesJson(): String = JSONArray(excludeMatches).toString()
}

/**
 * Reads the `// ==UserScript==` block that Tampermonkey and Greasemonkey scripts start with.
 * A script without `@match`/`@include` is rejected rather than run on every page.
 */
object UserScriptParser {

    private val HEADER_START = Regex("""^\s*//\s*==UserScript==\s*$""")
    private val HEADER_END = Regex("""^\s*//\s*==/UserScript==\s*$""")
    private val METADATA = Regex("""^\s*//\s*@(\S+)\s*(.*)$""")

    fun parse(source: String): ParsedUserScript? {
        val lines = source.lines()
        val start = lines.indexOfFirst { HEADER_START.matches(it) }
        if (start < 0) return null
        val end = (start + 1 until lines.size).firstOrNull { HEADER_END.matches(lines[it]) } ?: return null

        var name = ""
        var namespace = ""
        var version = ""
        var description = ""
        var runAt = "document-end"
        val matches = ArrayList<String>()
        val excludes = ArrayList<String>()

        for (line in lines.subList(start + 1, end)) {
            val parsed = METADATA.find(line) ?: continue
            val key = parsed.groupValues[1].lowercase()
            val value = parsed.groupValues[2].trim()
            if (value.isEmpty()) continue
            when (key) {
                "name" -> name = value
                "namespace" -> namespace = value
                "version" -> version = value
                "description" -> description = value
                "match", "include" -> matches += value
                "exclude" -> excludes += value
                "run-at" -> runAt = value.lowercase()
            }
        }

        if (name.isEmpty()) name = "Unnamed script"
        if (matches.isEmpty()) return null

        val code = lines.drop(end + 1).joinToString("\n")
        if (code.isBlank()) return null
        return ParsedUserScript(
            name = name,
            namespace = namespace,
            version = version,
            description = description,
            matches = matches,
            excludeMatches = excludes,
            runAt = runAt,
            code = code
        )
    }
}
