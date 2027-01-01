package com.w4ndmr.app.browser.translate

import com.w4ndmr.app.data.net.DEFAULT_USER_AGENT
import com.w4ndmr.app.data.net.Http
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request

/** Translates short text blocks through the public Google translate endpoint. */
class TranslationClient {

    suspend fun translate(text: String, target: String, source: String = "auto"): String? =
        withContext(Dispatchers.IO) {
            if (text.isBlank() || !TranslationUrls.fits(text)) return@withContext null
            val request = Request.Builder()
                .url(TranslationUrls.build(text, target, source))
                .header("User-Agent", DEFAULT_USER_AGENT)
                .header("Accept", "application/json")
                .build()
            runCatching {
                Http.client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    TranslationUrls.parse(response.body?.string().orEmpty())
                }
            }.getOrNull()
        }
}
