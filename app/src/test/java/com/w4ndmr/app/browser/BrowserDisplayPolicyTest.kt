package com.w4ndmr.app.browser

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserDisplayPolicyTest {

    @Test
    fun defaultZoomUsesOverviewMode() {
        val zoom = BrowserDisplayPolicy.zoom(forceZoom = false)
        assertTrue(zoom.useWideViewPort)
        assertTrue(zoom.loadWithOverviewMode)
        assertTrue(zoom.supportZoom)
    }

    @Test
    fun forcedZoomDropsOverviewMode() {
        val zoom = BrowserDisplayPolicy.zoom(forceZoom = true)
        assertTrue(zoom.useWideViewPort)
        assertFalse(zoom.loadWithOverviewMode)
        assertTrue(zoom.supportZoom)
        assertTrue(zoom.builtInZoomControls)
    }

    @Test
    fun thirdPartyCookiesAreTheInverseOfBlocking() {
        assertFalse(BrowserDisplayPolicy.acceptThirdPartyCookies(blockThirdPartyCookies = true))
        assertTrue(BrowserDisplayPolicy.acceptThirdPartyCookies(blockThirdPartyCookies = false))
    }
}
