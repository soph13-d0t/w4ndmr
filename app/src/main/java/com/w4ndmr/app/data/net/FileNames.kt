package com.w4ndmr.app.data.net

import java.io.File
import java.io.IOException
import java.net.URLDecoder
import java.util.Locale

object FileNames {
    private const val MAX_NAME_BYTES = 180

    private val UTF8_NAME = Regex("filename\\*\\s*=\\s*UTF-8''([^;]+)", RegexOption.IGNORE_CASE)
    private val PLAIN_NAME = Regex("filename\\s*=\\s*\"?([^\";]+)\"?", RegexOption.IGNORE_CASE)

    fun fromContentDisposition(value: String?): String? {
        if (value.isNullOrBlank()) return null
        UTF8_NAME.find(value)?.groupValues?.getOrNull(1)?.let { raw ->
            return runCatching { URLDecoder.decode(raw.trim(), "UTF-8") }.getOrNull()
        }
        PLAIN_NAME.find(value)?.groupValues?.getOrNull(1)?.let { raw ->
            return runCatching { URLDecoder.decode(raw.trim(), "UTF-8") }.getOrNull()
        }
        return null
    }

    fun fromUrl(url: String): String? {
        val withoutQuery = url.substringBefore('#').substringBefore('?')
        val last = withoutQuery.substringAfterLast('/')
        if (last.isBlank()) return null
        return runCatching { URLDecoder.decode(last, "UTF-8") }.getOrDefault(last)
    }

    fun sanitize(name: String): String {
        val cleaned = name
            .replace(Regex("[\\\\/:*?\"<>|\\x00-\\x1F]"), "_")
            .trim()
            .trimEnd('.')
        val bounded = truncateName(cleaned)
        return if (bounded.isBlank() || bounded == "." || bounded == "..") "download" else bounded
    }

    fun reserve(dir: File, name: String): File {
        val safe = sanitize(name)
        val dot = safe.lastIndexOf('.')
        val base = if (dot > 0) safe.substring(0, dot) else safe
        val ext = if (dot > 0) safe.substring(dot) else ""
        dir.mkdirs()
        var index = 1
        while (true) {
            val candidate = File(dir, if (index == 1) safe else candidateName(base, ext, index - 1))
            try {
                if (candidate.createNewFile()) return candidate
            } catch (error: IOException) {
                throw IOException("Unable to reserve ${candidate.name}", error)
            }
            index++
            if (index > 10_000) throw IOException("Unable to reserve a unique file name for $safe")
        }
    }

    fun baseName(name: String): String {
        val dot = name.lastIndexOf('.')
        return if (dot > 0) name.substring(0, dot) else name
    }

    fun extension(name: String): String =
        name.substringAfterLast('.', "").lowercase(Locale.US)

    private fun candidateName(base: String, ext: String, index: Int): String {
        val suffix = " ($index)"
        val suffixBytes = suffix.toByteArray(Charsets.UTF_8).size
        val extBytes = ext.toByteArray(Charsets.UTF_8).size
        val baseLimit = (MAX_NAME_BYTES - suffixBytes - extBytes).coerceAtLeast(1)
        return truncateUtf8(base, baseLimit) + suffix + ext
    }

    private fun truncateName(name: String): String {
        if (name.toByteArray(Charsets.UTF_8).size <= MAX_NAME_BYTES) return name
        val dot = name.lastIndexOf('.')
        val extension = if (dot > 0 && name.length - dot <= 16) name.substring(dot) else ""
        val base = if (extension.isNotEmpty()) name.substring(0, dot) else name
        val extensionBytes = extension.toByteArray(Charsets.UTF_8).size
        val baseLimit = (MAX_NAME_BYTES - extensionBytes).coerceAtLeast(1)
        return truncateUtf8(base, baseLimit) + extension
    }

    private fun truncateUtf8(value: String, maxBytes: Int): String {
        val result = StringBuilder()
        var used = 0
        val codePoints = value.codePoints().iterator()
        while (codePoints.hasNext()) {
            val text = String(Character.toChars(codePoints.next()))
            val size = text.toByteArray(Charsets.UTF_8).size
            if (used + size > maxBytes) break
            result.append(text)
            used += size
        }
        return result.toString()
    }
}
