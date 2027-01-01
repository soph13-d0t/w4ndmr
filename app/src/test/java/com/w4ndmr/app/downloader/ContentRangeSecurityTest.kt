package com.w4ndmr.app.downloader

import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class ContentRangeSecurityTest {

    @Test
    fun overflowedRangeIsRejected() {
        assertNull(parseContentRange("bytes 0-9223372036854775807/9223372036854775807"))
    }

    @Test
    fun exactEndRejectsLongerRange() {
        assertThrows(IOException::class.java) {
            validateContentRange("bytes 10-20/100", 10, 19, 11, exactEnd = true)
        }
    }

    @Test
    fun totalMismatchIsRejected() {
        assertThrows(IOException::class.java) {
            validateContentRange("bytes 10-19/200", 10, 19, 10, expectedTotal = 100)
        }
    }

    @Test
    fun exactEndAndTotalMatchIsAccepted() {
        validateContentRange("bytes 10-19/100", 10, 19, 10, exactEnd = true, expectedTotal = 100)
    }
}
