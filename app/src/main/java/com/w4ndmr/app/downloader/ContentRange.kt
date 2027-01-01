package com.w4ndmr.app.downloader

import okhttp3.Response
import java.io.IOException

internal data class ContentRange(val start: Long, val end: Long, val total: Long?)

private val CONTENT_RANGE = Regex("""bytes\s+(\d+)-(\d+)\s*/\s*(\d+|\*)""", RegexOption.IGNORE_CASE)

internal fun parseContentRange(value: String): ContentRange? {
    val match = CONTENT_RANGE.matchEntire(value.trim()) ?: return null
    val start = match.groupValues[1].toLongOrNull() ?: return null
    val end = match.groupValues[2].toLongOrNull() ?: return null
    val total = if (match.groupValues[3] == "*") null else match.groupValues[3].toLongOrNull()
    if (end < start || end == Long.MAX_VALUE) return null
    if (total != null && total <= end) return null
    return ContentRange(start, end, total)
}

internal fun validateContentRange(
    response: Response,
    expectedStart: Long,
    expectedEnd: Long,
    exactEnd: Boolean = false,
    expectedTotal: Long? = null
) {
    if (response.code != 206) return
    validateContentRange(
        raw = response.header("Content-Range"),
        expectedStart = expectedStart,
        expectedEnd = expectedEnd,
        bodyLength = response.body?.contentLength() ?: -1L,
        exactEnd = exactEnd,
        expectedTotal = expectedTotal
    )
}

internal fun validateContentRange(
    raw: String?,
    expectedStart: Long,
    expectedEnd: Long,
    bodyLength: Long,
    exactEnd: Boolean = false,
    expectedTotal: Long? = null
) {
    val range = raw?.let(::parseContentRange)
        ?: throw IOException("Invalid Content-Range: ${raw ?: "missing"}")
    if (range.start != expectedStart) {
        throw IOException("Unexpected Content-Range start ${range.start}, expected $expectedStart")
    }
    if (exactEnd && expectedEnd != Long.MAX_VALUE && range.end != expectedEnd) {
        throw IOException("Unexpected Content-Range end ${range.end}, expected $expectedEnd")
    }
    if (!exactEnd && expectedEnd != Long.MAX_VALUE && range.end > expectedEnd) {
        throw IOException("Unexpected Content-Range end ${range.end}, expected at most $expectedEnd")
    }
    if (expectedTotal != null && range.total != null && range.total != expectedTotal) {
        throw IOException("Unexpected Content-Range total ${range.total}, expected $expectedTotal")
    }
    if (bodyLength >= 0 && bodyLength != range.end - range.start + 1) {
        throw IOException("Content-Range length does not match response body")
    }
}
