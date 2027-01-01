package com.w4ndmr.app.browser.adblock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WildcardPatternTest {

    private fun match(pattern: String, text: String, anchoredStart: Boolean = false, anchoredEnd: Boolean = false) =
        WildcardPattern.compile(pattern, anchoredStart, anchoredEnd).matches(text)

    @Test
    fun `unanchored pattern matches anywhere`() {
        assertTrue(match("banner", "https://example.com/ads/banner.js"))
        assertFalse(match("banner", "https://example.com/logo.png"))
    }

    @Test
    fun `start anchor requires the beginning`() {
        assertTrue(match("https://example.com/ads", "https://example.com/ads/x", anchoredStart = true))
        assertFalse(match("https://example.com/ads", "https://cdn.example.com/ads", anchoredStart = true))
    }

    @Test
    fun `end anchor requires the end`() {
        assertTrue(match("ad.js", "https://example.com/ad.js", anchoredEnd = true))
        assertFalse(match("ad.js", "https://example.com/ad.js?v=1", anchoredEnd = true))
    }

    @Test
    fun `wildcards span arbitrary text`() {
        assertTrue(match("*/ads/*/banner", "https://x.com/ads/2024/banner.png"))
        assertFalse(match("*/ads/*/banner", "https://x.com/ads/banner.png"))
    }

    @Test
    fun `separator matches punctuation but not letters`() {
        assertTrue(match("example.com^", "https://example.com/path"))
        assertFalse(match("example.com^", "https://example.com.evil/path"))
        assertTrue(match("example.com^", "https://example.com"))
    }

    @Test
    fun `required literal is the longest run`() {
        assertEquals("/banner/", WildcardPattern.compile("*/banner/*").requiredLiteral)
        assertEquals("", WildcardPattern.compile("*ab*").requiredLiteral)
    }
}

class AhoCorasickTest {

    @Test
    fun `finds every literal that occurs`() {
        val index = AhoCorasick()
        index.add("ads", 0)
        index.add("banner", 1)
        index.add("tracker", 2)
        index.build()

        assertEquals(setOf(0, 1), index.find("https://cdn.example.com/ads/banner.gif").toSet())
        assertTrue(index.find("https://example.com/logo.gif").isEmpty())
    }

    @Test
    fun `handles overlapping suffixes`() {
        val index = AhoCorasick()
        index.add("ab", 0)
        index.add("bc", 1)
        index.add("abc", 2)
        index.build()

        assertEquals(setOf(0, 1, 2), index.find("abc").toSet())
    }

    @Test
    fun `empty index finds nothing`() {
        val index = AhoCorasick()
        index.build()
        assertTrue(index.find("anything").isEmpty())
    }
}

class ScriptletsTest {

    @Test
    fun `builds script for supported scriptlets`() {
        val js = Scriptlets.build(listOf(Scriptlet("set-constant", listOf("ads.enabled", "false"))))
        assertNotNull(js)
        assertTrue(js!!.contains("set-constant"))
        assertTrue(js.contains("ads.enabled"))
    }

    @Test
    fun `skips unknown scriptlets`() {
        assertNull(Scriptlets.build(listOf(Scriptlet("not-a-scriptlet", emptyList()))))
    }

    @Test
    fun `escapes quotes in arguments`() {
        val js = Scriptlets.build(listOf(Scriptlet("remove-attr", listOf("div\"x", "data-ad"))))
        assertNotNull(js)
        assertTrue(js!!.contains("div\\\"x"))
    }
}

class ResourceTypeGuesserTest {

    @Test
    fun `main frame is a document`() {
        assertEquals(
            ResourceType.DOCUMENT,
            ResourceTypeGuesser.guess("https://example.com/", isMainFrame = true, accept = null)
        )
    }

    @Test
    fun `uses the accept header first`() {
        assertEquals(
            ResourceType.IMAGE,
            ResourceTypeGuesser.guess("https://example.com/x", false, "image/avif,image/webp")
        )
        assertEquals(
            ResourceType.STYLESHEET,
            ResourceTypeGuesser.guess("https://example.com/x", false, "text/css,*/*")
        )
        assertEquals(
            ResourceType.XHR,
            ResourceTypeGuesser.guess("https://example.com/api", false, "application/json")
        )
    }

    @Test
    fun `falls back to the extension`() {
        assertEquals(ResourceType.SCRIPT, ResourceTypeGuesser.guess("https://x.com/a.js", false, null))
        assertEquals(ResourceType.MEDIA, ResourceTypeGuesser.guess("https://x.com/a.m3u8", false, null))
        assertEquals(ResourceType.FONT, ResourceTypeGuesser.guess("https://x.com/a.woff2", false, null))
        assertEquals(ResourceType.OTHER, ResourceTypeGuesser.guess("https://x.com/a.bin", false, null))
    }
}
