package com.w4ndmr.app.downloader

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class HashUtilsTest {

    @Test
    fun computesMd5AndSha256InOnePass() {
        val file = File.createTempFile("w4ndmr-hash-", ".txt").apply {
            writeText("hello")
            deleteOnExit()
        }

        val hashes = HashUtils.compute(file)

        assertEquals("5d41402abc4b2a76b9719d911017c592", hashes.md5)
        assertEquals(
            "2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824",
            hashes.sha256
        )
    }

    @Test
    fun formatsHighBytesAsTwoHexDigits() {
        val file = File.createTempFile("w4ndmr-hash-bytes-", ".bin").apply {
            writeBytes(byteArrayOf(0x00, 0x7f, 0x80.toByte(), 0xff.toByte()))
            deleteOnExit()
        }

        val hashes = HashUtils.compute(file)

        assertEquals("55a963d22f883121a91d36df2645ed04", hashes.md5)
        assertEquals(
            "89273d2f70b93285bb7ddb4bcee86a5347ca7159352e3cbdd20c23e9d1e507d3",
            hashes.sha256
        )
    }
}
