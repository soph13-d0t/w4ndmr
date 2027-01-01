package com.w4ndmr.app.downloader

import java.io.File
import java.io.IOException
import java.security.MessageDigest

data class FileHashes(val md5: String, val sha256: String)

object HashUtils {

    fun compute(file: File): FileHashes {
        if (!file.isFile) throw IOException("File is not available")
        val md5 = MessageDigest.getInstance("MD5")
        val sha256 = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                md5.update(buffer, 0, read)
                sha256.update(buffer, 0, read)
            }
        }
        return FileHashes(md5.digest().toHex(), sha256.digest().toHex())
    }

    private fun ByteArray.toHex(): String = joinToString(separator = "") { byte ->
        "%02x".format(byte.toInt() and 0xff)
    }
}
