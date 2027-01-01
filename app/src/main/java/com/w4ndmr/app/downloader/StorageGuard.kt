package com.w4ndmr.app.downloader

import android.os.StatFs
import com.w4ndmr.app.data.net.StorageException
import java.io.File

object StorageGuard {
    private const val RESERVE_BYTES = 32L * 1024 * 1024

    fun requireSpace(directory: File, requiredBytes: Long) {
        val required = if (requiredBytes > 0) requiredBytes else RESERVE_BYTES
        if (required > Long.MAX_VALUE - RESERVE_BYTES) {
            throw StorageException("Requested download size is invalid")
        }
        val available = runCatching { StatFs(directory.absolutePath).availableBytes }
            .getOrElse { throw StorageException("Unable to check free storage") }
        if (available < required + RESERVE_BYTES) {
            throw StorageException("Not enough free storage for this download")
        }
    }
}
