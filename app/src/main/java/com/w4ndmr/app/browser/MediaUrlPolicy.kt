package com.w4ndmr.app.browser

import com.w4ndmr.app.data.net.DestinationPolicy
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.Locale

object MediaUrlPolicy {

    fun isAllowed(sourceUrl: String, mediaUrl: String): Boolean {
        val source = sourceUrl.toHttpUrlOrNull() ?: return false
        val media = mediaUrl.toHttpUrlOrNull() ?: return false
        if (!source.isHttps || !media.isHttps) return false
        if (DestinationPolicy.isBlockedHost(media.host)) return false
        return sameSite(media.host, source.host)
    }

    fun isSameOrigin(sourceUrl: String, currentUrl: String?): Boolean {
        val source = sourceUrl.toHttpUrlOrNull() ?: return false
        val current = currentUrl?.toHttpUrlOrNull() ?: return false
        return source.scheme == current.scheme &&
            source.host.equals(current.host, ignoreCase = true) &&
            source.port == current.port
    }

    private fun sameSite(first: String, second: String): Boolean {
        val a = first.lowercase(Locale.US).trimEnd('.')
        val b = second.lowercase(Locale.US).trimEnd('.')
        return a == b || a.endsWith(".$b") || b.endsWith(".$a")
    }
}
