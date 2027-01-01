package com.w4ndmr.app.data.net

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Restricts browser navigation and saved links to HTTP(S) URLs. */
object WebUrlPolicy {

    fun isHttpUrl(value: String): Boolean {
        val parsed = value.trim().toHttpUrlOrNull() ?: return false
        return parsed.scheme == "http" || parsed.scheme == "https"
    }

    fun normalizeHttpUrl(value: String): String? {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return null
        val candidate = if (trimmed.contains("://")) trimmed else "https://$trimmed"
        val parsed = candidate.toHttpUrlOrNull() ?: return null
        return parsed.takeIf { it.scheme == "http" || it.scheme == "https" }?.toString()
    }
}
