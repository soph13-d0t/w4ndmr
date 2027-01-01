package com.w4ndmr.app.data.net

import org.junit.Assert.assertEquals
import org.junit.Test

class HeaderPolicyTest {

    @Test
    fun parsesHeaderLinesAndReportsInvalidEntries() {
        val parsed = HeaderPolicy.parse(
            """
            X-Token: abc
            Authorization: secret
            Broken line
            X-Value: one:two
            """.trimIndent()
        )

        assertEquals(mapOf("X-Token" to "abc", "X-Value" to "one:two"), parsed.headers)
        assertEquals(
            listOf("Line 2: Authorization is managed by the app", "Line 3: expected Name: value"),
            parsed.errors
        )
    }

    @Test
    fun formatsHeadersAsEditableLines() {
        assertEquals(
            "X-Token: abc\nX-Value: one:two",
            HeaderPolicy.format(linkedMapOf("X-Token" to "abc", "X-Value" to "one:two"))
        )
    }

    @Test
    fun keepsSafeHeadersAndDropsReservedOrMalformedOnes() {
        val sanitized = HeaderPolicy.sanitize(
            mapOf(
                "X-Token" to "abc",
                "Cookie" to "session=1",
                "Range" to "bytes=0-10",
                "X-Bad\r\nInjected" to "value",
                "X-Newline" to "value\r\nInjected: yes"
            )
        )

        assertEquals(mapOf("X-Token" to "abc"), sanitized)
    }
}
