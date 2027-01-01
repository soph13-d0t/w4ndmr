package com.w4ndmr.app.browser.userscripts

import com.w4ndmr.app.data.db.UserScript
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UserScriptParserTest {

    private val source = """
        // ==UserScript==
        // @name Dark mode tweak
        // @namespace https://example.com/scripts
        // @version 1.2
        // @description Makes the site dark
        // @match https://example.com/*
        // @match https://*.example.com/*
        // @exclude https://example.com/admin/*
        // @run-at document-start
        // @grant none
        // ==/UserScript==

        document.body.style.background = '#000';
    """.trimIndent()

    @Test
    fun `parses metadata and code`() {
        val parsed = UserScriptParser.parse(source)
        assertNotNull(parsed)
        assertEquals("Dark mode tweak", parsed!!.name)
        assertEquals("https://example.com/scripts", parsed.namespace)
        assertEquals("1.2", parsed.version)
        assertEquals("Makes the site dark", parsed.description)
        assertEquals(2, parsed.matches.size)
        assertEquals(listOf("https://example.com/admin/*"), parsed.excludeMatches)
        assertEquals("document-start", parsed.runAt)
        assertTrue(parsed.code.contains("document.body.style.background"))
    }

    @Test
    fun `rejects a script without a metadata block`() {
        assertNull(UserScriptParser.parse("console.log('hi')"))
    }

    @Test
    fun `rejects a script without match patterns`() {
        val script = """
            // ==UserScript==
            // @name No targets
            // ==/UserScript==
            console.log('hi')
        """.trimIndent()
        assertNull(UserScriptParser.parse(script))
    }

    @Test
    fun `rejects a script without code`() {
        val script = """
            // ==UserScript==
            // @name Empty
            // @match https://example.com/*
            // ==/UserScript==
        """.trimIndent()
        assertNull(UserScriptParser.parse(script))
    }

    @Test
    fun `json helpers round trip`() {
        val parsed = UserScriptParser.parse(source)!!
        assertTrue(parsed.matchesJson().contains("https://example.com/*"))
        assertTrue(parsed.excludesJson().contains("/admin/*"))
    }
}

class UserScriptMatcherTest {

    @Test
    fun `matches host and path wildcards`() {
        assertTrue(UserScriptMatcher.matches("https://example.com/*", "https://example.com/page"))
        assertFalse(UserScriptMatcher.matches("https://example.com/*", "https://other.com/page"))
    }

    @Test
    fun `scheme wildcard covers http and https`() {
        assertTrue(UserScriptMatcher.matches("*://example.com/*", "http://example.com/a"))
        assertTrue(UserScriptMatcher.matches("*://example.com/*", "https://example.com/a"))
    }

    @Test
    fun `subdomain wildcard matches subdomains`() {
        assertTrue(
            UserScriptMatcher.matches("*://*.example.com/*", "https://m.example.com/x")
        )
    }

    @Test
    fun `exclude patterns win`() {
        val patterns = listOf("https://example.com/*")
        val excludes = listOf("https://example.com/admin/*")
        assertTrue(UserScriptMatcher.matchesAny(patterns, excludes, "https://example.com/page"))
        assertFalse(UserScriptMatcher.matchesAny(patterns, excludes, "https://example.com/admin/x"))
    }

    @Test
    fun `all urls covers http pages only`() {
        assertTrue(UserScriptMatcher.matches("<all_urls>", "https://example.com/"))
        assertFalse(UserScriptMatcher.matches("<all_urls>", "file:///sdcard/a.html"))
    }

    @Test
    fun `scripts for url respects enabled flag`() {
        val script = UserScript(
            id = 1,
            name = "Test",
            matches = "[\"https://example.com/*\"]",
            excludeMatches = "[]",
            code = "1",
            enabled = true
        )
        assertEquals(1, UserScriptRepository.scriptsFor(listOf(script), "https://example.com/a").size)
        assertEquals(
            0,
            UserScriptRepository.scriptsFor(listOf(script.copy(enabled = false)), "https://example.com/a").size
        )
    }
}
