package com.w4ndmr.app.browser.adblock

/** Best-effort resource type for a WebView request, from the frame flag, Accept header and URL. */
object ResourceTypeGuesser {

    private val BY_EXTENSION = mapOf(
        "js" to ResourceType.SCRIPT,
        "mjs" to ResourceType.SCRIPT,
        "css" to ResourceType.STYLESHEET,
        "png" to ResourceType.IMAGE,
        "jpg" to ResourceType.IMAGE,
        "jpeg" to ResourceType.IMAGE,
        "gif" to ResourceType.IMAGE,
        "webp" to ResourceType.IMAGE,
        "svg" to ResourceType.IMAGE,
        "avif" to ResourceType.IMAGE,
        "ico" to ResourceType.IMAGE,
        "woff" to ResourceType.FONT,
        "woff2" to ResourceType.FONT,
        "ttf" to ResourceType.FONT,
        "otf" to ResourceType.FONT,
        "mp4" to ResourceType.MEDIA,
        "m4s" to ResourceType.MEDIA,
        "webm" to ResourceType.MEDIA,
        "mp3" to ResourceType.MEDIA,
        "m4a" to ResourceType.MEDIA,
        "m3u8" to ResourceType.MEDIA,
        "mpd" to ResourceType.MEDIA,
        "ts" to ResourceType.MEDIA
    )

    fun guess(url: String, isMainFrame: Boolean, accept: String?): ResourceType {
        if (isMainFrame) return ResourceType.DOCUMENT
        val header = accept?.lowercase().orEmpty()
        when {
            header.startsWith("image/") -> return ResourceType.IMAGE
            header.startsWith("text/css") -> return ResourceType.STYLESHEET
            header.startsWith("font/") -> return ResourceType.FONT
            header.startsWith("audio/") || header.startsWith("video/") -> return ResourceType.MEDIA
            header.contains("application/json") || header.contains("text/xml") -> return ResourceType.XHR
        }
        val path = url.substringBefore('#').substringBefore('?')
        val extension = path.substringAfterLast('.', "").lowercase()
        BY_EXTENSION[extension]?.let { return it }
        if (extension.isEmpty() || path.endsWith("/")) return ResourceType.DOCUMENT
        return ResourceType.OTHER
    }
}
