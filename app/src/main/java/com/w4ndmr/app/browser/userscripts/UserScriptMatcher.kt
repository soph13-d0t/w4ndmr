package com.w4ndmr.app.browser.userscripts

/**
 * Greasemonkey style `@match` handling. `*` matches any run of characters, so the pattern
 * for all pages of a domain covers its subdomains over both http and https.
 */
object UserScriptMatcher {

    fun matches(pattern: String, url: String): Boolean {
        val trimmed = pattern.trim()
        if (trimmed.isEmpty()) return false
        if (trimmed == "<all_urls>") return url.startsWith("http://") || url.startsWith("https://")
        return runCatching { Regex(toRegex(trimmed), RegexOption.IGNORE_CASE).matches(url) }
            .getOrDefault(false)
    }

    fun matchesAny(patterns: List<String>, excludes: List<String>, url: String): Boolean {
        if (patterns.isEmpty()) return false
        if (excludes.any { matches(it, url) }) return false
        return patterns.any { matches(it, url) }
    }

    /** `*://host/path` becomes an anchored regex with `*` as a wildcard everywhere. */
    private fun toRegex(pattern: String): String {
        val builder = StringBuilder("^")
        var index = 0
        while (index < pattern.length) {
            val char = pattern[index]
            when (char) {
                '*' -> builder.append(".*")
                else -> builder.append(Regex.escape(char.toString()))
            }
            index++
        }
        return builder.append('$').toString()
    }
}
