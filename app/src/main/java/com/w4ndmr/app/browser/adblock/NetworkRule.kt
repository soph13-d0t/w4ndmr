package com.w4ndmr.app.browser.adblock

/** Options attached to a network rule through the `$` suffix. */
data class RuleOptions(
    val includeTypes: Set<ResourceType> = emptySet(),
    val excludeTypes: Set<ResourceType> = emptySet(),
    val thirdPartyOnly: Boolean = false,
    val firstPartyOnly: Boolean = false,
    val includeDomains: List<String> = emptyList(),
    val excludeDomains: List<String> = emptyList(),
    val important: Boolean = false,
    /** `$elemhide`, `$generichide`, `$specifichide`: the rule only affects cosmetic filtering. */
    val cosmeticOnly: Boolean = false
) {
    val hasTypeFilter: Boolean get() = includeTypes.isNotEmpty() || excludeTypes.isNotEmpty()

    fun allows(type: ResourceType): Boolean =
        (includeTypes.isEmpty() || type in includeTypes) && type !in excludeTypes

    fun allowsParty(request: RequestInfo): Boolean = when {
        thirdPartyOnly && firstPartyOnly -> false
        thirdPartyOnly -> request.isThirdParty
        firstPartyOnly -> !request.isThirdParty
        else -> true
    }

    fun allowsPage(pageHost: String?): Boolean {
        val page = pageHost?.lowercase() ?: return includeDomains.isEmpty()
        if (includeDomains.isNotEmpty() && includeDomains.none { DomainMatcher.matches(page, it) }) return false
        if (excludeDomains.any { DomainMatcher.matches(page, it) }) return false
        return true
    }
}

object DomainMatcher {
    /** True when [host] is [domain] or a subdomain of it. */
    fun matches(host: String, domain: String): Boolean {
        val normalized = domain.lowercase().trimStart('.')
        if (normalized.isEmpty()) return false
        return host == normalized || host.endsWith(".$normalized")
    }
}

/** A blocking (`||host^`) or pattern network rule. */
data class NetworkRule(
    val raw: String,
    val exception: Boolean,
    /** Domain from a `||domain^` rule; null for pattern rules. */
    val hostAnchor: String? = null,
    /** Matched against the URL starting at the character after the anchored host. */
    val tailPattern: WildcardPattern? = null,
    /** Full-URL pattern for rules without a host anchor. */
    val urlPattern: WildcardPattern? = null,
    val regex: Regex? = null,
    val options: RuleOptions = RuleOptions()
) {
    fun matches(request: RequestInfo): Boolean {
        if (!options.allows(request.type) || !options.allowsParty(request) || !options.allowsPage(request.pageHost)) {
            return false
        }
        val url = request.url
        val anchor = hostAnchor
        if (anchor != null) {
            if (!DomainMatcher.matches(request.host.lowercase(), anchor)) return false
            val tail = tailPattern ?: return true
            val hostEnd = url.indexOf(anchor, ignoreCase = true)
            if (hostEnd < 0) return true
            return tail.matches(url.substring(hostEnd + anchor.length))
        }
        regex?.let { return it.containsMatchIn(url) }
        return urlPattern?.matches(url) ?: false
    }
}

/** An element hiding or scriptlet rule. */
data class CosmeticRule(
    val raw: String,
    val selector: String? = null,
    val scriptlet: Scriptlet? = null,
    val exception: Boolean = false,
    val includeDomains: List<String> = emptyList(),
    val excludeDomains: List<String> = emptyList()
) {
    val isGeneric: Boolean get() = includeDomains.isEmpty()
}
