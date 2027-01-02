package com.w4ndmr.app.downloader

import com.w4ndmr.app.data.net.NonRetryableException
import com.w4ndmr.app.data.net.ResourceChangedException
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class DownloadRetryPolicyTest {

    @Test
    fun retriesTransientTaskFailuresAndResourceChanges() {
        assertTrue(DownloadRetryPolicy.canRetryTask(IOException("timeout"), 1))
        assertTrue(DownloadRetryPolicy.canRetryTask(ResourceChangedException("changed"), 3))
        assertFalse(DownloadRetryPolicy.canRetryTask(IOException("timeout"), 4))
        assertFalse(DownloadRetryPolicy.canRetryTask(NonRetryableException("bad"), 1))
    }

    @Test
    fun retriesOnlyTransientPieceFailures() {
        assertTrue(DownloadRetryPolicy.canRetryPiece(IOException("reset"), 1))
        assertFalse(DownloadRetryPolicy.canRetryPiece(IOException("reset"), 4))
        assertFalse(DownloadRetryPolicy.canRetryPiece(ResourceChangedException("changed"), 1))
    }

    @Test
    fun configuredRetryLimitOverridesTheDefault() {
        assertTrue(DownloadRetryPolicy.canRetryTask(IOException("timeout"), 1, maxRetries = 6))
        assertTrue(DownloadRetryPolicy.canRetryTask(IOException("timeout"), 6, maxRetries = 6))
        assertFalse(DownloadRetryPolicy.canRetryTask(IOException("timeout"), 7, maxRetries = 6))
        assertFalse(DownloadRetryPolicy.canRetryTask(IOException("timeout"), 1, maxRetries = 0))
        assertFalse(DownloadRetryPolicy.canRetryPiece(IOException("reset"), 1, maxRetries = 0))
        assertTrue(DownloadRetryPolicy.canRetryPiece(IOException("reset"), 10, maxRetries = 10))
        assertFalse(DownloadRetryPolicy.canRetryPiece(IOException("reset"), 11, maxRetries = 10))
    }

    @Test
    fun retryLimitIsCapped() {
        assertFalse(DownloadRetryPolicy.canRetryTask(IOException("timeout"), 11, maxRetries = 99))
        assertTrue(DownloadRetryPolicy.canRetryTask(IOException("timeout"), 10, maxRetries = 99))
    }

    @Test
    fun backoffGrowsAndCaps() {
        assertTrue(DownloadRetryPolicy.taskDelayMillis(1) < DownloadRetryPolicy.taskDelayMillis(2))
        assertTrue(DownloadRetryPolicy.taskDelayMillis(10) <= 30_000L)
        assertTrue(DownloadRetryPolicy.pieceDelayMillis(10) <= 10_000L)
    }
}
