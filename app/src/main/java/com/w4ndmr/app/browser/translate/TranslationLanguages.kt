package com.w4ndmr.app.browser.translate

import java.util.Locale

/** Small label table for the languages the translate bar can offer. */
object TranslationLanguages {

    private val labels = mapOf(
        "en" to "English",
        "es" to "Spanish",
        "fr" to "French",
        "de" to "German",
        "it" to "Italian",
        "pt" to "Portuguese",
        "nl" to "Dutch",
        "pl" to "Polish",
        "ru" to "Russian",
        "uk" to "Ukrainian",
        "tr" to "Turkish",
        "ar" to "Arabic",
        "fa" to "Persian",
        "hi" to "Hindi",
        "bn" to "Bengali",
        "zh" to "Chinese",
        "ja" to "Japanese",
        "ko" to "Korean",
        "id" to "Indonesian",
        "vi" to "Vietnamese",
        "th" to "Thai",
        "sv" to "Swedish",
        "cs" to "Czech",
        "el" to "Greek",
        "he" to "Hebrew"
    )

    fun label(code: String): String = labels[code.lowercase()] ?: code.uppercase(Locale.ROOT)

    /** Language to translate into: the device language, or English when unknown. */
    fun target(deviceLanguage: String = Locale.getDefault().language): String {
        val code = deviceLanguage.lowercase().substringBefore('-').substringBefore('_')
        return if (code.isBlank()) "en" else code
    }

    /** Normalises values such as `en-US` or `"en"` reported by the page. */
    fun normalize(value: String?): String? {
        val cleaned = value?.trim()?.trim('"')?.lowercase() ?: return null
        val code = cleaned.substringBefore('-').substringBefore('_')
        return code.takeIf { it.length in 2..3 && it.all(Char::isLetter) }
    }
}
