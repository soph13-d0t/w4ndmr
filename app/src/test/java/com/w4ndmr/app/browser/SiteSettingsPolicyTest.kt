package com.w4ndmr.app.browser

import com.w4ndmr.app.data.db.SiteSetting
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SiteSettingsPolicyTest {

    private val defaults = EffectiveSiteSettings(
        javaScript = true,
        images = true,
        desktopMode = false,
        adBlock = true
    )

    @Test
    fun `normalizes scheme user info port and www prefix`() {
        assertEquals("example.com", SiteSettingsPolicy.normalizeHost("https://www.Example.com:8443/a?b#c"))
        assertEquals("news.example.co.uk", SiteSettingsPolicy.normalizeHost("http://user:pass@News.Example.co.uk:80/x"))
        assertEquals("example.com", SiteSettingsPolicy.normalizeHost("example.com/path/to/page"))
        assertEquals("example.com", SiteSettingsPolicy.normalizeHost("  example.com.  "))
    }

    @Test
    fun `keeps ipv6 literals intact`() {
        assertEquals("[::1]", SiteSettingsPolicy.normalizeHost("http://[::1]:8080/index.html"))
        assertEquals("[::1]", SiteSettingsPolicy.normalizeHost("[::1]"))
    }

    @Test
    fun `rejects unusable input`() {
        assertNull(SiteSettingsPolicy.normalizeHost(null))
        assertNull(SiteSettingsPolicy.normalizeHost(""))
        assertNull(SiteSettingsPolicy.normalizeHost("   "))
        assertNull(SiteSettingsPolicy.normalizeHost("exa mple.com"))
        assertNull(SiteSettingsPolicy.normalizeHost("https://"))
    }

    @Test
    fun `host of url ignores path query and fragment`() {
        assertEquals("example.com", SiteSettingsPolicy.hostOf("https://example.com/a/b?c=d#e"))
        assertNull(SiteSettingsPolicy.hostOf(""))
        assertNull(SiteSettingsPolicy.hostOf(null))
    }

    @Test
    fun `rule matches its host and subdomains only`() {
        assertTrue(SiteSettingsPolicy.matches("example.com", "example.com"))
        assertTrue(SiteSettingsPolicy.matches("example.com", "news.example.com"))
        assertTrue(SiteSettingsPolicy.matches("example.com", "a.b.example.com"))
        assertFalse(SiteSettingsPolicy.matches("example.com", "notexample.com"))
        assertFalse(SiteSettingsPolicy.matches("news.example.com", "example.com"))
    }

    @Test
    fun `unmatched host keeps the defaults`() {
        val rules = mapOf("example.com" to SiteSetting(host = "example.com", javaScript = false))

        assertEquals(defaults, SiteSettingsPolicy.resolve("other.test", rules, defaults))
        assertEquals(defaults, SiteSettingsPolicy.resolve(null, rules, defaults))
    }

    @Test
    fun `subdomain inherits the parent rule`() {
        val rules = mapOf(
            "example.com" to SiteSetting(host = "example.com", javaScript = false, adBlock = false)
        )

        val effective = SiteSettingsPolicy.resolve("news.example.com", rules, defaults)

        assertFalse(effective.javaScript)
        assertFalse(effective.adBlock)
        assertTrue(effective.images)
        assertFalse(effective.desktopMode)
    }

    @Test
    fun `most specific rule wins and unset fields fall back`() {
        val rules = mapOf(
            "example.com" to SiteSetting(host = "example.com", javaScript = false),
            "news.example.com" to SiteSetting(host = "news.example.com", images = false)
        )

        val effective = SiteSettingsPolicy.resolve("news.example.com", rules, defaults)

        assertFalse(effective.javaScript)
        assertFalse(effective.images)
        assertTrue(effective.adBlock)
    }

    @Test
    fun `merge applies only the fields the rule sets`() {
        val merged = SiteSettingsPolicy.merge(defaults, SiteSetting(host = "example.com", desktopMode = true))

        assertTrue(merged.desktopMode)
        assertTrue(merged.javaScript)
        assertEquals("example.com", SiteSetting(host = "example.com").host)
    }
}
