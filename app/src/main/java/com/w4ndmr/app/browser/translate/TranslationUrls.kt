package com.w4ndmr.app.browser.translate

import org.json.JSONArray
import java.net.URLEncoder

/**
 * Builds and parses requests for the public Google translate endpoint, the same one the
 * `translate_a/single` widget uses. Only the visible page text is sent.
 */
object TranslationUrls {

    const val ENDPOINT = "https://translate.googleapis.com/translate_a/single"
    private const val MAX_CHARS = 1_500

    fun build(text: String, target: String, source: String = "auto"): String {
        val query = buildString {
            append("client=gtx")
            append("&sl=").append(encode(source))
            append("&tl=").append(encode(target))
            append("&dt=t")
            append("&q=").append(encode(text))
        }
        return "$ENDPOINT?$query"
    }

    /** Joins the translated segments of a `dt=t` response. */
    fun parse(json: String): String? = runCatching {
        val segments = JSONArray(json).optJSONArray(0) ?: return null
        val builder = StringBuilder()
        for (index in 0 until segments.length()) {
            val segment = segments.optJSONArray(index) ?: continue
            builder.append(segment.optString(0))
        }
        builder.toString().ifBlank { null }
    }.getOrNull()

    /** Detected source language reported by the endpoint. */
    fun detectedLanguage(json: String): String? = runCatching {
        JSONArray(json).optString(2).ifBlank { null }
    }.getOrNull()

    /** Blocks are translated one request at a time; this keeps requests inside the limit. */
    fun fits(text: String): Boolean = text.length <= MAX_CHARS

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")
}
