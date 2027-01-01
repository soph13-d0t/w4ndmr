package com.w4ndmr.app.browser.adblock

/** Resource categories a filter option can target. */
enum class ResourceType(val abpNames: Set<String>) {
    DOCUMENT(setOf("document")),
    SUBDOCUMENT(setOf("subdocument")),
    SCRIPT(setOf("script")),
    IMAGE(setOf("image", "imageset")),
    STYLESHEET(setOf("stylesheet", "css")),
    XHR(setOf("xmlhttprequest", "xhr")),
    FONT(setOf("font")),
    MEDIA(setOf("media")),
    WEBSOCKET(setOf("websocket")),
    PING(setOf("ping", "beacon")),
    OBJECT(setOf("object", "object-subrequest")),
    OTHER(setOf("other", "popup", "webrtc"));

    companion object {
        private val byName: Map<String, ResourceType> =
            entries.flatMap { type -> type.abpNames.map { it to type } }.toMap()

        fun fromAbpName(name: String): ResourceType? = byName[name.lowercase()]
    }
}

/**
 * One resource request as seen by the WebView. [pageHost] is the host of the document
 * that triggered it; it is null for main-frame navigations.
 */
data class RequestInfo(
    val url: String,
    val host: String,
    val pageHost: String? = null,
    val type: ResourceType = ResourceType.OTHER
) {
    /**
     * Party is decided by host suffix, without a public suffix list: sibling subdomains
     * of the same site count as first party.
     */
    val isThirdParty: Boolean
        get() {
            val page = pageHost?.lowercase() ?: return false
            val target = host.lowercase()
            return !(target == page || target.endsWith(".$page") || page.endsWith(".$target"))
        }
}

/** A parsed filter list, ready to be compiled into an [AdBlockEngine]. */
data class ParsedFilters(
    val network: List<NetworkRule> = emptyList(),
    val cosmetic: List<CosmeticRule> = emptyList(),
    val ignored: Int = 0,
    val invalid: Int = 0
) {
    val total: Int get() = network.size + cosmetic.size
}

/** Scriptlet call parsed from a `##+js(name, arg...)` filter. */
data class Scriptlet(val name: String, val args: List<String>)
