package com.w4ndmr.app.browser

import com.w4ndmr.app.data.db.SiteSetting
import java.net.IDN
import java.util.Locale

/** Settings that actually apply to a page after defaults and per-site overrides are merged. */
data class EffectiveSiteSettings(
    val javaScript: Boolean,
    val images: Boolean,
    val desktopMode: Boolean,
    val adBlock: Boolean
)

/**
 * Matches stored per-site overrides against a page URL. A rule applies to its own host and to
 * every subdomain of it, so a rule for `example.com` also covers `news.example.com`. Rules are
 * folded from the broadest to the most specific, so a subdomain rule refines its parent and
 * unset fields fall back to the browser defaults.
 */
object SiteSettingsPolicy {

    private val HOST = Regex("^[a-z0-9._:\\-\\[\\]]+$")

    fun hostOf(url: String?): String? = normalizeHost(url)

    fun normalizeHost(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        var candidate = raw.trim().lowercase(Locale.ROOT)
        if (candidate.contains("://")) candidate = candidate.substringAfter("://")
        candidate = candidate.substringBefore('/').substringBefore('?').substringBefore('#')
        candidate = candidate.substringAfterLast('@')
        candidate = if (candidate.startsWith("[")) {
            candidate.substringBefore(']') + "]"
        } else {
            candidate.substringBefore(':')
        }
        candidate = candidate.trimEnd('.')
        if (candidate.startsWith("www.")) candidate = candidate.removePrefix("www.")
        if (candidate.isEmpty()) return null
        val ascii = if (candidate.startsWith("[")) {
            candidate
        } else {
            runCatching { IDN.toASCII(candidate).lowercase(Locale.ROOT) }.getOrNull() ?: return null
        }
        return ascii.takeIf { HOST.matches(it) }
    }

    fun matches(ruleHost: String, host: String): Boolean =
        host == ruleHost || host.endsWith(".$ruleHost")

    fun resolve(
        host: String?,
        rules: Map<String, SiteSetting>,
        defaults: EffectiveSiteSettings
    ): EffectiveSiteSettings {
        if (host == null) return defaults
        return rules.values
            .filter { matches(it.host, host) }
            .sortedBy { it.host.length }
            .fold(defaults) { effective, rule -> merge(effective, rule) }
    }

    fun merge(defaults: EffectiveSiteSettings, rule: SiteSetting): EffectiveSiteSettings =
        EffectiveSiteSettings(
            javaScript = rule.javaScript ?: defaults.javaScript,
            images = rule.images ?: defaults.images,
            desktopMode = rule.desktopMode ?: defaults.desktopMode,
            adBlock = rule.adBlock ?: defaults.adBlock
        )
}
