package com.w4ndmr.app.downloader

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class ContentRangeValidationTest {

    @Test
    fun acceptsMatchingRangeAndBodyLength() {
        validateContentRange(response(206, "bytes 10-19/100", "0123456789"), 10, 19)
    }

    @Test
    fun acceptsRawRangeHeader() {
        validateContentRange("bytes 10-19/100", 10, 19, 10)
    }

    @Test
    fun rejectsRawRangeHeaderWithWrongLength() {
        assertThrows(IOException::class.java) {
            validateContentRange("bytes 10-19/100", 10, 19, 9)
        }
    }

    @Test
    fun rejectsMissingOrMismatchedRange() {
        assertThrows(IOException::class.java) {
            validateContentRange(response(206, null, "0123456789"), 10, 19)
        }
        assertThrows(IOException::class.java) {
            validateContentRange(response(206, "bytes 0-9/100", "0123456789"), 10, 19)
        }
        assertThrows(IOException::class.java) {
            validateContentRange(response(206, "bytes 10-29/100", "0123456789"), 10, 19)
        }
        assertThrows(IOException::class.java) {
            validateContentRange(response(206, "bytes 10-19/100", "012345678"), 10, 19)
        }
    }

    private fun response(code: Int, contentRange: String?, body: String): Response {
        val builder = Response.Builder()
            .request(Request.Builder().url("https://example.com/file").build())
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message("")
            .body(body.toResponseBody("application/octet-stream".toMediaType()))
        contentRange?.let { builder.header("Content-Range", it) }
        return builder.build()
    }
}
