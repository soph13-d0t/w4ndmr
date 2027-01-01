package com.w4ndmr.app.browser.adblock

/**
 * Parses Adblock Plus / uBlock Origin syntax into rules. Supported: network rules with
 * `||`, `|`, `^`, `*`, `@@` exceptions and a subset of `$options`, hosts-file lines, and
 * cosmetic rules (`##`, `#@#`, `#?#`, `##+js(...)`). Rules that need an option we cannot
 * honour are dropped instead of being applied too broadly.
 */
object FilterParser {

    const val DEFAULT_MAX_RULES = 200_000

    private val HOSTS_LINE = Regex("""^(?:0\.0\.0\.0|127\.0\.0\.1|::1?)\s+(\S+)\s*$""")
    private val OPTIONS_TEXT = Regex("""^[A-Za-z0-9~,=_./:*|'\s\-]+$""")
    private val SCRIPTLET_NAME = Regex("""^[A-Za-z0-9_-]+$""")

    private val TYPE_ALIASES = mapOf(
        "doc" to ResourceType.DOCUMENT,
        "frame" to ResourceType.SUBDOCUMENT,
        "xhr" to ResourceType.XHR,
        "css" to ResourceType.STYLESHEET
    )

    private val COSMETIC_ONLY_OPTIONS = setOf(
        "elemhide", "ehide", "generichide", "ghide", "specifichide", "shide"
    )

    private val UNSUPPORTED_OPTIONS = setOf(
        "csp", "removeparam", "rewrite", "replace", "cookie", "header", "permissions",
        "urltransform", "method", "strict1p", "strict3p", "inline-script", "inline-font",
        "genericblock", "empty", "mp4", "cname", "denyallow", "to", "from"
    )

    fun parse(text: String, maxRules: Int = DEFAULT_MAX_RULES): ParsedFilters {
        val network = ArrayList<NetworkRule>()
        val cosmetic = ArrayList<CosmeticRule>()
        val badFilters = HashSet<String>()
        var ignored = 0
        var invalid = 0

        for (rawLine in text.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("!") || line.startsWith("[")) {
                ignored++
                continue
            }
            if (network.size + cosmetic.size >= maxRules) {
                ignored++
                continue
            }
            val hosts = HOSTS_LINE.matchEntire(line)
            if (hosts != null) {
                val host = hosts.groupValues[1].lowercase().trimEnd('.')
                if (host.isEmpty() || host == "localhost") {
                    invalid++
                } else {
                    network += NetworkRule(raw = line, exception = false, hostAnchor = host)
                }
                continue
            }
            if (line.startsWith("#") && findCosmeticMarker(line) == null) {
                ignored++
                continue
            }
            val marker = findCosmeticMarker(line)
            if (marker != null) {
                when (val result = parseCosmetic(line, marker)) {
                    null -> invalid++
                    else -> cosmetic += result
                }
                continue
            }
            when (val result = parseNetwork(line, badFilters)) {
                null -> invalid++
                else -> network += result
            }
        }

        val kept = if (badFilters.isEmpty()) network else network.filterNot { it.raw in badFilters }
        return ParsedFilters(
            network = kept,
            cosmetic = cosmetic,
            ignored = ignored,
            invalid = invalid
        )
    }

    private class Marker(val index: Int, val text: String)

    private fun findCosmeticMarker(line: String): Marker? {
        for (candidate in listOf("#@?#", "#@#", "#?#", "##")) {
            val index = line.indexOf(candidate)
            if (index < 0) continue
            val domainPart = line.substring(0, index)
            if (domainPart.any { it.isWhitespace() }) continue
            return Marker(index, candidate)
        }
        return null
    }

    private fun parseCosmetic(line: String, marker: Marker): CosmeticRule? {
        val domainPart = line.substring(0, marker.index)
        val body = line.substring(marker.index + marker.text.length).trim()
        if (body.isEmpty()) return null

        val include = ArrayList<String>()
        val exclude = ArrayList<String>()
        for (token in domainPart.split(',')) {
            val domain = token.trim().lowercase()
            if (domain.isEmpty()) continue
            if (domain.startsWith("~")) {
                if (domain.length > 1) exclude += domain.substring(1)
            } else {
                include += domain
            }
        }

        val exception = marker.text.contains('@')
        val scriptlet = parseScriptlet(body)
        return when {
            scriptlet != null -> CosmeticRule(
                raw = line,
                scriptlet = scriptlet,
                exception = exception,
                includeDomains = include,
                excludeDomains = exclude
            )
            body.startsWith("+js(") -> null
            else -> CosmeticRule(
                raw = line,
                selector = body,
                exception = exception,
                includeDomains = include,
                excludeDomains = exclude
            )
        }
    }

    private fun parseScriptlet(body: String): Scriptlet? {
        if (!body.startsWith("+js(") || !body.endsWith(")")) return null
        val inner = body.substring(4, body.length - 1)
        val parts = inner.split(',')
        val name = parts.first().trim().removePrefix("//").trim()
        if (!SCRIPTLET_NAME.matches(name)) return null
        val args = parts.drop(1).map { it.trim().removeSurrounding("\"").removeSurrounding("'") }
        return Scriptlet(name, args)
    }

    private class ParsedOptions(val options: RuleOptions, val badFilter: Boolean)

    private fun parseNetwork(line: String, badFilters: MutableSet<String>): NetworkRule? {
        var text = line
        val exception = text.startsWith("@@")
        if (exception) text = text.substring(2)
        if (text.isEmpty()) return null

        if (text.length > 2 && text.startsWith("/") && text.endsWith("/")) {
            val regex = runCatching { Regex(text.substring(1, text.length - 1), RegexOption.IGNORE_CASE) }
                .getOrNull() ?: return null
            return NetworkRule(raw = line, exception = exception, regex = regex)
        }

        var options = RuleOptions()
        val dollar = text.lastIndexOf('$')
        if (dollar > 0) {
            val optionText = text.substring(dollar + 1)
            if (OPTIONS_TEXT.matches(optionText)) {
                val parsed = parseOptions(optionText) ?: return null
                if (parsed.badFilter) {
                    val prefix = if (exception) "@@" else ""
                    badFilters += prefix + text.substring(0, dollar)
                    return null
                }
                options = parsed.options
                text = text.substring(0, dollar)
            }
        }
        if (text.isEmpty()) return null

        if (text.startsWith("||")) {
            val rest = text.substring(2)
            val end = rest.indexOfFirst { it == '/' || it == '^' || it == '*' || it == '?' }
            val domain = (if (end < 0) rest else rest.substring(0, end)).lowercase()
            if (domain.isEmpty() || domain.any { it.isWhitespace() }) return null
            var tail = if (end < 0) "" else rest.substring(end)
            if (tail.startsWith("^")) tail = tail.substring(1)
            val tailPattern = if (tail.isEmpty()) {
                null
            } else {
                WildcardPattern.compile(tail, anchoredStart = !tail.startsWith("*"))
            }
            return NetworkRule(
                raw = line,
                exception = exception,
                hostAnchor = domain,
                tailPattern = tailPattern,
                options = options
            )
        }

        var pattern = text
        val anchoredStart = pattern.startsWith("|")
        if (anchoredStart) pattern = pattern.substring(1)
        val anchoredEnd = pattern.endsWith("|")
        if (anchoredEnd) pattern = pattern.dropLast(1)
        if (pattern.isEmpty()) return null
        return NetworkRule(
            raw = line,
            exception = exception,
            urlPattern = WildcardPattern.compile(pattern, anchoredStart, anchoredEnd),
            options = options
        )
    }

    private fun parseOptions(raw: String): ParsedOptions? {
        var includeTypes = emptySet<ResourceType>()
        var excludeTypes = emptySet<ResourceType>()
        var thirdParty = false
        var firstParty = false
        var important = false
        var cosmeticOnly = false
        var badFilter = false
        val includeDomains = ArrayList<String>()
        val excludeDomains = ArrayList<String>()

        fun typeOf(name: String): ResourceType? =
            TYPE_ALIASES[name] ?: ResourceType.fromAbpName(name)

        for (tokenRaw in raw.split(',')) {
            val token = tokenRaw.trim().lowercase()
            if (token.isEmpty()) continue
            when {
                token == "third-party" || token == "3p" -> thirdParty = true
                token == "first-party" || token == "1p" -> firstParty = true
                token == "important" -> important = true
                token == "badfilter" -> badFilter = true
                token in COSMETIC_ONLY_OPTIONS -> cosmeticOnly = true
                token.startsWith("domain=") -> {
                    for (domain in token.substringAfter('=').split('|')) {
                        val value = domain.trim()
                        if (value.isEmpty()) continue
                        if (value.startsWith("~")) {
                            if (value.length > 1) excludeDomains += value.substring(1)
                        } else {
                            includeDomains += value
                        }
                    }
                }
                token.startsWith("redirect=") || token.startsWith("redirect-rule=") -> Unit
                token == "match-case" -> Unit
                token.startsWith("~") && typeOf(token.substring(1)) != null ->
                    excludeTypes = excludeTypes + typeOf(token.substring(1))!!
                typeOf(token) != null -> includeTypes = includeTypes + typeOf(token)!!
                token.substringBefore('=') in UNSUPPORTED_OPTIONS -> return null
                else -> return null
            }
        }

        return ParsedOptions(
            options = RuleOptions(
                includeTypes = includeTypes,
                excludeTypes = excludeTypes,
                thirdPartyOnly = thirdParty,
                firstPartyOnly = firstParty,
                includeDomains = includeDomains,
                excludeDomains = excludeDomains,
                important = important,
                cosmeticOnly = cosmeticOnly
            ),
            badFilter = badFilter
        )
    }
}
