package com.w4ndmr.app.browser.adblock

/**
 * Compiled ABP pattern fragment. Supports the wildcard `*`, the separator token `^`
 * and plain literal runs. Matching is a single pass with one backtrack point per
 * wildcard, so a rule costs O(url length) at worst.
 */
class WildcardPattern private constructor(
    val source: String,
    private val tokens: List<Token>,
    /** Longest literal run, used as the Aho-Corasick key. */
    val requiredLiteral: String
) {

    internal sealed interface Token {
        data class Literal(val text: String) : Token
        data object Separator : Token
        data object AnyRun : Token
    }

    val isEmpty: Boolean get() = tokens.isEmpty()

    fun matches(text: String, ignoreCase: Boolean = true): Boolean {
        if (tokens.isEmpty()) return text.isEmpty()
        var textIndex = 0
        var tokenIndex = 0
        var starToken = -1
        var starText = 0

        fun backtrack(): Boolean {
            if (starToken < 0) return false
            starText++
            tokenIndex = starToken + 1
            textIndex = starText
            return starText <= text.length
        }

        while (true) {
            val token = tokens.getOrNull(tokenIndex)
            when {
                token == null && textIndex == text.length -> return true
                token == null -> if (!backtrack()) return false
                token is Token.AnyRun -> {
                    starToken = tokenIndex
                    starText = textIndex
                    tokenIndex++
                }
                token is Token.Separator -> {
                    if (textIndex == text.length) {
                        // `^` also matches the end of the URL.
                        tokenIndex++
                    } else if (isSeparator(text[textIndex])) {
                        textIndex++
                        tokenIndex++
                    } else if (!backtrack()) {
                        return false
                    }
                }
                token is Token.Literal -> {
                    if (text.startsWith(token.text, textIndex, ignoreCase)) {
                        textIndex += token.text.length
                        tokenIndex++
                    } else if (!backtrack()) {
                        return false
                    }
                }
            }
        }
    }

    companion object {
        /** Characters ABP does not treat as separators. */
        private const val NON_SEPARATORS = "_-.%"

        fun isSeparator(char: Char): Boolean =
            !char.isLetterOrDigit() && NON_SEPARATORS.indexOf(char) < 0

        /**
         * Compiles [pattern] into a matcher for the whole text. Unanchored patterns get an
         * implicit leading and trailing wildcard, matching ABP's substring semantics.
         */
        fun compile(
            pattern: String,
            anchoredStart: Boolean = false,
            anchoredEnd: Boolean = false
        ): WildcardPattern {
            val effective = buildString {
                if (!anchoredStart) append('*')
                append(pattern)
                if (!anchoredEnd) append('*')
            }
            val tokens = ArrayList<Token>()
            val literal = StringBuilder()

            fun flush() {
                if (literal.isNotEmpty()) {
                    tokens += Token.Literal(literal.toString())
                    literal.clear()
                }
            }

            for (char in effective) {
                when (char) {
                    '*' -> {
                        flush()
                        if (tokens.lastOrNull() !== Token.AnyRun) tokens += Token.AnyRun
                    }
                    '^' -> {
                        flush()
                        tokens += Token.Separator
                    }
                    else -> literal.append(char)
                }
            }
            flush()

            val required = tokens.filterIsInstance<Token.Literal>()
                .maxByOrNull { it.text.length }
                ?.text
                ?.takeIf { it.length >= MIN_LITERAL }
                ?: ""
            return WildcardPattern(effective, tokens, required)
        }

        /** Shortest literal run worth indexing. */
        const val MIN_LITERAL = 3
    }
}
