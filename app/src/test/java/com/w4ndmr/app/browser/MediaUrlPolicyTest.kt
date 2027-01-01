package com.w4ndmr.app.browser

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaUrlPolicyTest {

    @Test
    fun allowsSameSiteMedia() {
        assertTrue(
            MediaUrlPolicy.isAllowed(
                "https://example.com",
                "https://cdn.example.com/video.m3u8"
            )
        )
        assertTrue(
            MediaUrlPolicy.isAllowed(
                "https://www.example.com",
                "https://example.com/video.mp4"
            )
        )
    }

    @Test
    fun sameOriginRequiresSchemeHostAndPort() {
        assertTrue(MediaUrlPolicy.isSameOrigin("https://example.com", "https://example.com/page"))
        assertFalse(MediaUrlPolicy.isSameOrigin("https://example.com", "http://example.com/page"))
        assertFalse(MediaUrlPolicy.isSameOrigin("https://example.com", "https://cdn.example.com/page"))
        assertFalse(MediaUrlPolicy.isSameOrigin("https://example.com", "https://example.com:8443/page"))
    }

    @Test
    fun rejectsCrossSiteMedia() {
        assertFalse(
            MediaUrlPolicy.isAllowed(
                "https://example.com",
                "https://evil.example.net/video.mp4"
            )
        )
    }

    @Test
    fun rejectsCleartextMedia() {
        assertFalse(
            MediaUrlPolicy.isAllowed(
                "https://example.com",
                "http://example.com/video.mp4"
            )
        )
        assertFalse(
            MediaUrlPolicy.isAllowed(
                "http://example.com",
                "http://example.com/video.mp4"
            )
        )
    }

    @Test
    fun rejectsLocalAndPrivateDestinations() {
        listOf(
            "http://localhost/video.mp4",
            "http://127.0.0.1/video.mp4",
            "http://127.1/video.mp4",
            "http://10.0.0.1/video.mp4",
            "http://192.168.1.10/video.mp4",
            "http://169.254.169.254/latest/meta-data",
            "http://[::1]/video.mp4",
            "http://intranet/video.mp4"
        ).forEach { url ->
            assertFalse(url, MediaUrlPolicy.isAllowed("https://example.com", url))
        }
    }
}
