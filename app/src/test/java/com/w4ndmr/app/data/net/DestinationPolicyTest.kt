package com.w4ndmr.app.data.net

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class DestinationPolicyTest {

    @Test
    fun blocksPrivateAndReservedHosts() {
        listOf(
            "localhost",
            "127.0.0.1",
            "127.1",
            "10.0.0.1",
            "172.16.0.1",
            "192.168.1.1",
            "169.254.169.254",
            "100.64.0.1",
            "198.18.0.1",
            "0.0.0.0",
            "::1",
            "::ffff:127.0.0.1",
            "fc00::1",
            "fe80::1",
            "64:ff9b::7f00:1",
            "64:ff9b:1::1",
            "::127.0.0.1",
            "2002:7f00:1::",
            "2001:0:0:0:0:0:7f00:1",
            "2001:db8::1",
            "100::1",
            "2001:2::1",
            "2001:10::1",
            "2001:20::1",
            "3fff::1",
            "5f00::1"
        ).forEach { host ->
            assertTrue(host, DestinationPolicy.isBlockedHost(host))
        }
    }

    @Test
    fun allowsPublicHosts() {
        assertFalse(DestinationPolicy.isBlockedHost("example.com"))
        assertFalse(DestinationPolicy.isBlockedHost("cdn.example.com"))
        assertFalse(DestinationPolicy.isBlockedHost("10.example.com"))
        assertFalse(DestinationPolicy.isBlockedHost("2606:4700:4700::1111"))
        assertFalse(DestinationPolicy.isBlockedHost("2001:4860:4860::8888"))
        assertFalse(DestinationPolicy.isBlockedHost("2a00:1450:4001::200e"))
    }

    @Test
    fun rejectsCleartextAndPrivateUrls() {
        assertThrows(PolicyViolationException::class.java) {
            DestinationPolicy.check("http://example.com/file".toHttpUrl())
        }
        assertThrows(PolicyViolationException::class.java) {
            DestinationPolicy.check("https://127.0.0.1/file".toHttpUrl())
        }
    }
}
