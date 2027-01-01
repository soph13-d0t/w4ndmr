package com.w4ndmr.app.data.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebUrlPolicyTest {

    @Test
    fun acceptsOnlyHttpAndHttps() {
        assertTrue(WebUrlPolicy.isHttpUrl("https://example.com/path"))
        assertTrue(WebUrlPolicy.isHttpUrl("http://example.com/"))
        assertFalse(WebUrlPolicy.isHttpUrl("javascript://alert(1)"))
        assertFalse(WebUrlPolicy.isHttpUrl("file:///data/local/tmp/a"))
        assertFalse(WebUrlPolicy.isHttpUrl("content://com.example/a"))
        assertFalse(WebUrlPolicy.isHttpUrl("intent://example/#Intent;end"))
        assertFalse(WebUrlPolicy.isHttpUrl("httpfoo://example.com"))
        assertFalse(WebUrlPolicy.isHttpUrl("https://"))
    }

    @Test
    fun normalizesSchemeLessLinksToHttps() {
        assertEquals("https://example.com/", WebUrlPolicy.normalizeHttpUrl("example.com"))
        assertEquals("https://example.com/", WebUrlPolicy.normalizeHttpUrl(" example.com "))
        assertEquals("http://example.com/path", WebUrlPolicy.normalizeHttpUrl("http://example.com/path"))
        assertNull(WebUrlPolicy.normalizeHttpUrl("javascript:alert(1)"))
        assertNull(WebUrlPolicy.normalizeHttpUrl("file:///data/local/tmp/a"))
    }
}
