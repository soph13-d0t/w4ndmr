package com.w4ndmr.app.data.net

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class CleartextPolicyTest {

    @Test
    fun allowsHttps() {
        CleartextPolicy.check("https://example.com/file".toHttpUrl())
    }

    @Test
    fun rejectsHttp() {
        assertThrows(IOException::class.java) {
            CleartextPolicy.check("http://example.com/file".toHttpUrl())
        }
    }
}
