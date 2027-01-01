package com.w4ndmr.app.browser.adblock

/**
 * Compiled filter set. Host-anchored rules are indexed by domain, pattern rules by their
 * longest literal (Aho-Corasick), and only rules without a usable literal are scanned
 * linearly, so a request costs a few lookups regardless of list size.
 */
class AdBlockEngine private constructor(
    private val hostRules: Map<String, List<NetworkRule>>,
    private val indexedRules: List<NetworkRule>,
    private val literalIndex: AhoCorasick,
    private val opaqueRules: List<NetworkRule>,
    private val regexRules: List<NetworkRule>,
    private val cosmetic: CosmeticIndex,
    val stats: Stats
) {

    data class Stats(
        val networkRules: Int = 0,
        val cosmeticRules: Int = 0,
        val regexRules: Int = 0,
        val unindexedRules: Int = 0,
        val sources: Int = 0
    ) {
        val isEmpty: Boolean get() = networkRules == 0 && cosmeticRules == 0
    }

    fun matches(request: RequestInfo): Boolean {
        var blocked = false
        var excepted = false
        var important = false

        fun consider(rule: NetworkRule) {
            if (rule.options.cosmeticOnly) return
            if (!rule.matches(request)) return
            if (rule.exception) {
                excepted = true
            } else {
                blocked = true
                if (rule.options.important) important = true
            }
        }

        var host = request.host.lowercase()
        while (true) {
            hostRules[host]?.forEach(::consider)
            val dot = host.indexOf('.')
            if (dot < 0) break
            host = host.substring(dot + 1)
        }
        for (index in literalIndex.find(request.url.lowercase())) consider(indexedRules[index])
        opaqueRules.forEach(::consider)
        regexRules.forEach(::consider)

        return blocked && (important || !excepted)
    }

    /** True when a `$elemhide`/`$generichide` rule disables cosmetic filtering for the page. */
    fun cosmeticDisabled(request: RequestInfo): Boolean {
        fun matches(rule: NetworkRule): Boolean =
            rule.options.cosmeticOnly && rule.matches(request)

        var host = request.host.lowercase()
        while (true) {
            if (hostRules[host]?.any(::matches) == true) return true
            val dot = host.indexOf('.')
            if (dot < 0) break
            host = host.substring(dot + 1)
        }
        if (literalIndex.find(request.url.lowercase()).any { matches(indexedRules[it]) }) return true
        if (opaqueRules.any(::matches)) return true
        return regexRules.any(::matches)
    }

    /** Element hiding CSS for [host], or null when nothing applies. */
    fun cosmeticCss(host: String, maxSelectors: Int = MAX_CSS_SELECTORS): String? =
        cosmetic.cssFor(host, maxSelectors)

    /** Scriptlets that apply to [host]. */
    fun scriptlets(host: String): List<Scriptlet> = cosmetic.scriptletsFor(host)

    companion object {
        const val MAX_CSS_SELECTORS = 3000
        const val MAX_REGEX_RULES = 2000

        fun empty(): AdBlockEngine = AdBlockEngine(
            hostRules = emptyMap(),
            indexedRules = emptyList(),
            literalIndex = AhoCorasick(),
            opaqueRules = emptyList(),
            regexRules = emptyList(),
            cosmetic = CosmeticIndex.empty(),
            stats = Stats()
        )

        fun compile(filters: List<ParsedFilters>): AdBlockEngine {
            val hostRules = HashMap<String, MutableList<NetworkRule>>()
            val indexed = ArrayList<NetworkRule>()
            val literalIndex = AhoCorasick()
            val opaque = ArrayList<NetworkRule>()
            val regex = ArrayList<NetworkRule>()
            var regexDropped = 0

            for (rule in filters.flatMap { it.network }) {
                when {
                    rule.regex != null -> if (regex.size < MAX_REGEX_RULES) regex += rule else regexDropped++
                    rule.hostAnchor != null -> hostRules.getOrPut(rule.hostAnchor) { ArrayList() } += rule
                    else -> {
                        val literal = rule.urlPattern?.requiredLiteral.orEmpty()
                        if (literal.length >= WildcardPattern.MIN_LITERAL) {
                            literalIndex.add(literal.lowercase(), indexed.size)
                            indexed += rule
                        } else {
                            opaque += rule
                        }
                    }
                }
            }
            literalIndex.build()

            return AdBlockEngine(
                hostRules = hostRules,
                indexedRules = indexed,
                literalIndex = literalIndex,
                opaqueRules = opaque,
                regexRules = regex,
                cosmetic = CosmeticIndex.build(filters.flatMap { it.cosmetic }),
                stats = Stats(
                    networkRules = filters.sumOf { it.network.size },
                    cosmeticRules = filters.sumOf { it.cosmetic.size },
                    regexRules = regex.size + regexDropped,
                    unindexedRules = opaque.size,
                    sources = filters.size
                )
            )
        }
    }
}

/** Selector and scriptlet lookups for cosmetic filtering. */
internal class CosmeticIndex private constructor(
    private val genericSelectors: List<String>,
    private val domainSelectors: Map<String, List<String>>,
    private val genericExceptions: Set<String>,
    private val domainExceptions: Map<String, List<String>>,
    private val genericScriptlets: List<Scriptlet>,
    private val domainScriptlets: Map<String, List<Scriptlet>>
) {

    fun cssFor(host: String, maxSelectors: Int): String? {
        val selectors = LinkedHashSet<String>()
        for (domain in domainChain(host)) domainSelectors[domain]?.let { selectors.addAll(it) }
        selectors.addAll(genericSelectors)
        for (domain in domainChain(host)) domainExceptions[domain]?.let { selectors.removeAll(it.toSet()) }
        selectors.removeAll(genericExceptions)
        if (selectors.isEmpty()) return null
        val body = selectors.take(maxSelectors).joinToString(",\n")
        return "$body { display: none !important; }"
    }

    fun scriptletsFor(host: String): List<Scriptlet> {
        val calls = ArrayList<Scriptlet>()
        for (domain in domainChain(host)) domainScriptlets[domain]?.let { calls.addAll(it) }
        calls.addAll(genericScriptlets)
        return calls
    }

    companion object {
        private val UNSUPPORTED_SELECTOR = listOf(
            ":has-text(", ":-abp-", ":contains(", ":style(", ":matches-css", ":xpath(",
            ":upward(", ":remove(", ":watch-attr(", ":min-text-length(", ":others("
        )

        fun empty(): CosmeticIndex = CosmeticIndex(
            emptyList(), emptyMap(), emptySet(), emptyMap(), emptyList(), emptyMap()
        )

        fun build(rules: List<CosmeticRule>): CosmeticIndex {
            val generic = LinkedHashSet<String>()
            val domain = HashMap<String, MutableList<String>>()
            val genericExceptions = LinkedHashSet<String>()
            val domainExceptions = HashMap<String, MutableList<String>>()
            val genericScriptlets = ArrayList<Scriptlet>()
            val domainScriptlets = HashMap<String, MutableList<Scriptlet>>()

            for (rule in rules) {
                val scriptlet = rule.scriptlet
                if (scriptlet == null) {
                    val selector = rule.selector ?: continue
                    if (!isSupportedSelector(selector)) continue
                    if (rule.exception) {
                        if (rule.isGeneric) {
                            genericExceptions += selector
                        } else {
                            rule.includeDomains.forEach {
                                domainExceptions.getOrPut(it) { ArrayList() } += selector
                            }
                        }
                    } else if (rule.isGeneric) {
                        generic += selector
                    } else {
                        rule.includeDomains.forEach { domain.getOrPut(it) { ArrayList() } += selector }
                    }
                } else {
                    if (rule.exception) continue
                    if (rule.isGeneric) {
                        genericScriptlets += scriptlet
                    } else {
                        rule.includeDomains.forEach {
                            domainScriptlets.getOrPut(it) { ArrayList() } += scriptlet
                        }
                    }
                }
            }

            return CosmeticIndex(
                genericSelectors = generic.toList(),
                domainSelectors = domain,
                genericExceptions = genericExceptions,
                domainExceptions = domainExceptions,
                genericScriptlets = genericScriptlets,
                domainScriptlets = domainScriptlets
            )
        }

        private fun isSupportedSelector(selector: String): Boolean =
            selector.isNotBlank() &&
                !selector.contains('{') &&
                !selector.contains('}') &&
                UNSUPPORTED_SELECTOR.none { selector.contains(it, ignoreCase = true) }
    }
}

/** [host] followed by each parent domain: `a.b.com` -> `a.b.com`, `b.com`, `com`. */
internal fun domainChain(host: String): Sequence<String> = sequence {
    var current = host.lowercase()
    while (current.isNotEmpty()) {
        yield(current)
        val dot = current.indexOf('.')
        if (dot < 0) break
        current = current.substring(dot + 1)
    }
}
