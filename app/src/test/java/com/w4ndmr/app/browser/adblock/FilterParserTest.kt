package com.w4ndmr.app.browser.adblock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FilterParserTest {

    @Test
    fun `parses host anchored rule`() {
        val parsed = FilterParser.parse("||ads.example.com^")
        assertEquals(1, parsed.network.size)
        val rule = parsed.network.first()
        assertEquals("ads.example.com", rule.hostAnchor)
        assertNull(rule.tailPattern)
    }

    @Test
    fun `parses exception rule`() {
        val rule = FilterParser.parse("@@||example.com^${'$'}document").network.single()
        assertTrue(rule.exception)
        assertEquals("example.com", rule.hostAnchor)
        assertTrue(rule.options.includeTypes.contains(ResourceType.DOCUMENT))
    }

    @Test
    fun `parses type and party options`() {
        val rule = FilterParser.parse("||tracker.io^${'$'}script,image,third-party").network.single()
        assertEquals(setOf(ResourceType.SCRIPT, ResourceType.IMAGE), rule.options.includeTypes)
        assertTrue(rule.options.thirdPartyOnly)
        assertTrue(rule.options.allows(ResourceType.SCRIPT))
        assertTrue(!rule.options.allows(ResourceType.STYLESHEET))
    }

    @Test
    fun `parses negated type option`() {
        val rule = FilterParser.parse("||tracker.io^${'$'}~script").network.single()
        assertTrue(rule.options.allows(ResourceType.IMAGE))
        assertTrue(!rule.options.allows(ResourceType.SCRIPT))
    }

    @Test
    fun `parses domain option`() {
        val rule = FilterParser.parse("||tracker.io^${'$'}domain=news.example|~sport.example").network.single()
        assertEquals(listOf("news.example"), rule.options.includeDomains)
        assertEquals(listOf("sport.example"), rule.options.excludeDomains)
        assertTrue(rule.options.allowsPage("news.example"))
        assertTrue(rule.options.allowsPage("m.news.example"))
        assertTrue(!rule.options.allowsPage("sport.example"))
        assertTrue(!rule.options.allowsPage("other.example"))
    }

    @Test
    fun `badfilter removes the matching rule`() {
        val parsed = FilterParser.parse(
            """
            ||ads.example.com^
            ||ads.example.com^${'$'}badfilter
            """.trimIndent()
        )
        assertTrue(parsed.network.isEmpty())
    }

    @Test
    fun `drops rules with unsupported options`() {
        val parsed = FilterParser.parse("||ads.example.com^${'$'}csp=script-src 'none'")
        assertTrue(parsed.network.isEmpty())
        assertEquals(1, parsed.invalid)
    }

    @Test
    fun `parses hosts file lines`() {
        val parsed = FilterParser.parse(
            """
            0.0.0.0 ads.example.com
            127.0.0.1 tracker.example.com
            """.trimIndent()
        )
        assertEquals(
            listOf("ads.example.com", "tracker.example.com"),
            parsed.network.map { it.hostAnchor }
        )
    }

    @Test
    fun `ignores comments and headers`() {
        val parsed = FilterParser.parse(
            """
            [Adblock Plus 2.0]
            ! a comment
            # a hosts comment
            """.trimIndent()
        )
        assertTrue(parsed.network.isEmpty())
        assertEquals(3, parsed.ignored)
    }

    @Test
    fun `parses cosmetic rules`() {
        val parsed = FilterParser.parse(
            """
            ##.generic-ad
            example.com##.site-ad
            example.com#@#.site-ad
            example.com,~shop.example##.combo-ad
            """.trimIndent()
        )
        assertEquals(4, parsed.cosmetic.size)
        assertEquals(".generic-ad", parsed.cosmetic[0].selector)
        assertTrue(parsed.cosmetic[0].isGeneric)
        assertEquals(listOf("example.com"), parsed.cosmetic[1].includeDomains)
        assertTrue(parsed.cosmetic[2].exception)
        assertEquals(listOf("shop.example"), parsed.cosmetic[3].excludeDomains)
    }

    @Test
    fun `parses scriptlet rules`() {
        val parsed = FilterParser.parse("""example.com##+js(set-constant, a.b, "1")""")
        val scriptlet = parsed.cosmetic.single().scriptlet
        assertNotNull(scriptlet)
        assertEquals("set-constant", scriptlet!!.name)
        assertEquals(listOf("a.b", "1"), scriptlet.args)
    }

    @Test
    fun `parses regex rules`() {
        val rule = FilterParser.parse("""/banner\d+\.gif/""").network.single()
        assertNotNull(rule.regex)
    }

    @Test
    fun `parses path after host anchor`() {
        val rule = FilterParser.parse("||ads.example.com/banner/*").network.single()
        assertEquals("ads.example.com", rule.hostAnchor)
        assertNotNull(rule.tailPattern)
    }
}
