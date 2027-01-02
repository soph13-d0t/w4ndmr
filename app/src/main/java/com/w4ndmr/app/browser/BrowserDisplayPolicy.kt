package com.w4ndmr.app.browser

data class PageZoom(
    val useWideViewPort: Boolean,
    val loadWithOverviewMode: Boolean,
    val supportZoom: Boolean,
    val builtInZoomControls: Boolean
)

object BrowserDisplayPolicy {

    /**
     * Pages that pin their viewport stay zoomable when overview mode is off: the
     * page is laid out at device width and pinch-zoom is not clamped away.
     */
    fun zoom(forceZoom: Boolean): PageZoom =
        if (forceZoom) {
            PageZoom(
                useWideViewPort = true,
                loadWithOverviewMode = false,
                supportZoom = true,
                builtInZoomControls = true
            )
        } else {
            PageZoom(
                useWideViewPort = true,
                loadWithOverviewMode = true,
                supportZoom = true,
                builtInZoomControls = true
            )
        }

    fun acceptThirdPartyCookies(blockThirdPartyCookies: Boolean): Boolean = !blockThirdPartyCookies
}
