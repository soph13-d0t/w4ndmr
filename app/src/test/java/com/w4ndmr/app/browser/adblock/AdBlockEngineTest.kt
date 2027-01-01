package com.w4ndmr.app.browser.adblock

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdBlockEngineTest {

    private fun engine(vararg lines: String): AdBlockEngine =
        AdBlockEngine.compile(listOf(FilterParser.parse(lines.joinToString("\n"))))

    private fun request(
        url: String,
        pageUrl: String = "https://news.example/article",
        type: ResourceType = ResourceType.SCRIPT
    ): RequestInfo = RequestInfo(
        url = url,
        host = url.substringAfter("://").substringBefore('/').substringBefore('?'),
        pageHost = pageUrl.substringAfter("://").substringBefore('/'),
        type = type
    )

    @Test
    fun `blocks anchored host and subdomains`() {
        val blocker = engine("||ads.example.com^")
        assertTrue(blocker.matches(request("https://ads.example.com/banner.js")))
        assertTrue(blocker.matches(request("https://cdn.ads.example.com/banner.js")))
        assertFalse(blocker.matches(request("https://notads.example.com/banner.js")))
        assertFalse(blocker.matches(request("https://example.com/banner.js")))
    }

    @Test
    fun `host anchor does not match a suffix lookalike`() {
        val blocker = engine("||ads.com^")
        assertFalse(blocker.matches(request("https://ads.com.evil.example/x.js")))
    }

    @Test
    fun `path rules only match inside the path`() {
        val blocker = engine("||ads.example.com/banner")
        assertTrue(blocker.matches(request("https://ads.example.com/banner/1.js")))
        assertFalse(blocker.matches(request("https://ads.example.com/x/banner.js")))
    }

    @Test
    fun `substring and wildcard rules match anywhere`() {
        val blocker = engine("*/ads/banner*", "promo-tracker")
        assertTrue(blocker.matches(request("https://cdn.example/a/ads/banner.gif")))
        assertTrue(blocker.matches(request("https://example.com/promo-tracker.js")))
        assertFalse(blocker.matches(request("https://example.com/content.js")))
    }

    @Test
    fun `exceptions override blocking rules`() {
        val blocker = engine("||ads.example.com^", "@@||ads.example.com/allowed/*")
        assertTrue(blocker.matches(request("https://ads.example.com/blocked.js")))
        assertFalse(blocker.matches(request("https://ads.example.com/allowed/keep.js")))
    }

    @Test
    fun `important rules survive exceptions`() {
        val blocker = engine(
            "||ads.example.com^${'$'}important",
            "@@||ads.example.com^"
        )
        assertTrue(blocker.matches(request("https://ads.example.com/x.js")))
    }

    @Test
    fun `type options are respected`() {
        val blocker = engine("||cdn.example.com^${'$'}image")
        assertTrue(blocker.matches(request("https://cdn.example.com/a.png", type = ResourceType.IMAGE)))
        assertFalse(blocker.matches(request("https://cdn.example.com/a.js", type = ResourceType.SCRIPT)))
    }

    @Test
    fun `third party option is respected`() {
        val blocker = engine("||cdn.example.com^${'$'}third-party")
        assertTrue(
            blocker.matches(
                request("https://cdn.example.com/a.js", pageUrl = "https://news.example/article")
            )
        )
        assertFalse(
            blocker.matches(
                request("https://cdn.example.com/a.js", pageUrl = "https://cdn.example.com/page")
            )
        )
    }

    @Test
    fun `domain option scopes the rule to a page`() {
        val blocker = engine("||cdn.example.com^${'$'}domain=news.example")
        assertTrue(blocker.matches(request("https://cdn.example.com/a.js", "https://news.example/x")))
        assertFalse(blocker.matches(request("https://cdn.example.com/a.js", "https://other.example/x")))
    }

    @Test
    fun `regex rules are honoured`() {
        val blocker = engine("""/banner\d+\.gif/""")
        assertTrue(blocker.matches(request("https://example.com/banner12.gif", type = ResourceType.IMAGE)))
        assertFalse(blocker.matches(request("https://example.com/logo.gif", type = ResourceType.IMAGE)))
    }

    @Test
    fun `hosts style rules block the whole host`() {
        val blocker = engine("0.0.0.0 tracker.example.com")
        assertTrue(blocker.matches(request("https://tracker.example.com/collect")))
    }

    @Test
    fun `cosmetic css merges generic and domain selectors and honours exceptions`() {
        val blocker = engine(
            "##.generic-ad",
            "example.com##.site-ad",
            "example.com#@#.kept",
            "##.kept"
        )
        val css = blocker.cosmeticCss("example.com")
        assertNotNull(css)
        assertTrue(css!!.contains(".generic-ad"))
        assertTrue(css.contains(".site-ad"))
        assertFalse(css.contains(".kept"))
        assertTrue(css.contains("display: none"))
    }

    @Test
    fun `cosmetic css skips unsupported procedural selectors`() {
        val blocker = engine("##div:has-text(Sponsored)")
        assertNull(blocker.cosmeticCss("example.com"))
    }

    @Test
    fun `cosmetic css applies to subdomains`() {
        val blocker = engine("example.com##.ad")
        assertNotNull(blocker.cosmeticCss("m.example.com"))
        assertNull(blocker.cosmeticCss("other.com"))
    }

    @Test
    fun `elemhide rules disable cosmetic filtering`() {
        val blocker = engine("example.com${'$'}elemhide")
        assertTrue(
            blocker.cosmeticDisabled(
                RequestInfo("https://example.com/page", "example.com", "example.com", ResourceType.DOCUMENT)
            )
        )
        assertFalse(
            blocker.cosmeticDisabled(
                RequestInfo("https://other.com/page", "other.com", "other.com", ResourceType.DOCUMENT)
            )
        )
    }

    @Test
    fun `scriptlets are collected per domain`() {
        val blocker = engine("example.com##+js(set-constant, ads.enabled, false)")
        val scriptlets = blocker.scriptlets("example.com")
        assertTrue(scriptlets.any { it.name == "set-constant" })
        assertTrue(blocker.scriptlets("other.com").isEmpty())
    }

    @Test
    fun `stats report rule counts`() {
        val blocker = engine("||ads.example.com^", "##.ad")
        assertTrue(blocker.stats.networkRules == 1)
        assertTrue(blocker.stats.cosmeticRules == 1)
    }
}
