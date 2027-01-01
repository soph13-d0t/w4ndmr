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
    fun backoffGrowsAndCaps() {
        assertTrue(DownloadRetryPolicy.taskDelayMillis(1) < DownloadRetryPolicy.taskDelayMillis(2))
        assertTrue(DownloadRetryPolicy.taskDelayMillis(10) <= 30_000L)
        assertTrue(DownloadRetryPolicy.pieceDelayMillis(10) <= 10_000L)
    }
}
