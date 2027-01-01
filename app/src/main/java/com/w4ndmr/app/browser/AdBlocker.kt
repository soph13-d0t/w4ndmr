package com.w4ndmr.app.browser

import com.w4ndmr.app.browser.adblock.AdBlockEngine
import com.w4ndmr.app.browser.adblock.FilterListRepository
import com.w4ndmr.app.browser.adblock.RequestInfo
import com.w4ndmr.app.browser.adblock.Scriptlets
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Blocking facade used by the browser. The compiled [AdBlockEngine] is swapped as a whole
 * whenever the filter lists change, so reads never see a half-built rule set.
 */
class AdBlocker(private val repository: FilterListRepository) {

    @Volatile
    var enabled: Boolean = true

    @Volatile
    private var engine: AdBlockEngine = AdBlockEngine.empty()

    private val loaded = AtomicBoolean(false)

    val ruleCount: Int
        get() = engine.stats.networkRules + engine.stats.cosmeticRules

    val stats: AdBlockEngine.Stats get() = engine.stats

    /** Seeds the default sources and compiles them once per process. */
    suspend fun ensureLoaded() {
        if (!loaded.compareAndSet(false, true)) return
        runCatching {
            repository.ensureSeeded()
            reload()
        }
    }

    suspend fun reload() {
        engine = AdBlockEngine.compile(repository.loadFilters())
    }

    fun shouldBlock(request: RequestInfo): Boolean = enabled && engine.matches(request)

    /** Element hiding CSS for a page, or null when nothing applies. */
    fun cosmeticCss(host: String): String? = if (enabled) engine.cosmeticCss(host) else null

    /** Scriptlet JavaScript for a page, or null when nothing applies. */
    fun scriptletScript(host: String): String? =
        if (enabled) Scriptlets.build(engine.scriptlets(host)) else null

    /** True when a filter opts this page out of cosmetic filtering (`$elemhide`). */
    fun cosmeticDisabled(request: RequestInfo): Boolean =
        enabled && engine.cosmeticDisabled(request)
}
