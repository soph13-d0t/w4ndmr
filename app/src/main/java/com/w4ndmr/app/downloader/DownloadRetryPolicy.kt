package com.w4ndmr.app.downloader

import com.w4ndmr.app.data.net.NonRetryableException
import com.w4ndmr.app.data.net.ResourceChangedException
import java.io.IOException

object DownloadRetryPolicy {
    const val MAX_TASK_RETRIES = 3
    const val MAX_PIECE_RETRIES = 3

    fun canRetryTask(error: Throwable, attempt: Int): Boolean =
        attempt <= MAX_TASK_RETRIES &&
            ((error is IOException && error !is NonRetryableException) ||
                error is ResourceChangedException)

    fun canRetryPiece(error: Throwable, attempt: Int): Boolean =
        attempt <= MAX_PIECE_RETRIES && error is IOException && error !is NonRetryableException

    fun taskDelayMillis(attempt: Int): Long =
        (1000L shl (attempt - 1).coerceIn(0, 4)).coerceAtMost(30_000L)

    fun pieceDelayMillis(attempt: Int): Long =
        (500L shl (attempt - 1).coerceIn(0, 4)).coerceAtMost(10_000L)
}
