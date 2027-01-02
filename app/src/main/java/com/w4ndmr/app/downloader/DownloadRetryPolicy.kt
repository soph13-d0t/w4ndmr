package com.w4ndmr.app.downloader

import com.w4ndmr.app.data.net.NonRetryableException
import com.w4ndmr.app.data.net.ResourceChangedException
import java.io.IOException

object DownloadRetryPolicy {
    const val MAX_TASK_RETRIES = 3
    const val MAX_PIECE_RETRIES = 3
    const val MAX_RETRIES_CAP = 10

    fun canRetryTask(error: Throwable, attempt: Int, maxRetries: Int = MAX_TASK_RETRIES): Boolean =
        attempt <= maxRetries.coerceIn(0, MAX_RETRIES_CAP) &&
            ((error is IOException && error !is NonRetryableException) ||
                error is ResourceChangedException)

    fun canRetryPiece(error: Throwable, attempt: Int, maxRetries: Int = MAX_PIECE_RETRIES): Boolean =
        attempt <= maxRetries.coerceIn(0, MAX_RETRIES_CAP) && error is IOException && error !is NonRetryableException

    fun taskDelayMillis(attempt: Int): Long =
        (1000L shl (attempt - 1).coerceIn(0, 4)).coerceAtMost(30_000L)

    fun pieceDelayMillis(attempt: Int): Long =
        (500L shl (attempt - 1).coerceIn(0, 4)).coerceAtMost(10_000L)
}
