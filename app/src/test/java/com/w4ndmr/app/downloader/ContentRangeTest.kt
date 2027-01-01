package com.w4ndmr.app.downloader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ContentRangeTest {

    @Test
    fun parsesCompleteContentRange() {
        val range = parseContentRange("bytes 200-499/1000")

        assertEquals(200L, range?.start)
        assertEquals(499L, range?.end)
        assertEquals(1000L, range?.total)
    }

    @Test
    fun parsesUnknownTotal() {
        val range = parseContentRange("bytes 0-99/*")

        assertEquals(0L, range?.start)
        assertEquals(99L, range?.end)
        assertEquals(null, range?.total)
    }

    @Test
    fun rejectsMalformedOrInconsistentRanges() {
        assertNull(parseContentRange("bytes 500-200/1000"))
        assertNull(parseContentRange("bytes 0-100/100"))
        assertNull(parseContentRange("items 0-10/100"))
        assertNull(parseContentRange(""))
    }
}
