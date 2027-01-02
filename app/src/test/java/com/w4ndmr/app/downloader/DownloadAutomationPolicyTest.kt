package com.w4ndmr.app.downloader

import com.w4ndmr.app.data.db.DownloadState
import com.w4ndmr.app.data.db.DownloadTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadAutomationPolicyTest {

    private val day = 24L * 60 * 60 * 1000
    private val now = 1_000L * day

    private fun task(id: Long, state: String, updatedAt: Long) =
        DownloadTask(id = id, url = "https://example.com/$id", fileName = "$id.bin", state = state, updatedAt = updatedAt)

    @Test
    fun dropsCompletedRowsOnlyWhenEnabled() {
        assertTrue(DownloadAutomationPolicy.shouldDropAfterCompletion(DownloadState.COMPLETED, true))
        assertFalse(DownloadAutomationPolicy.shouldDropAfterCompletion(DownloadState.COMPLETED, false))
        assertFalse(DownloadAutomationPolicy.shouldDropAfterCompletion(DownloadState.FAILED, true))
        assertFalse(DownloadAutomationPolicy.shouldDropAfterCompletion(DownloadState.RUNNING, true))
    }

    @Test
    fun retentionDisabledKeepsEverything() {
        val tasks = listOf(task(1, DownloadState.COMPLETED, now - 400 * day))
        assertTrue(DownloadAutomationPolicy.expiredLinkIds(tasks, now, 0).isEmpty())
    }

    @Test
    fun expiredTerminalRowsAreSelected() {
        val tasks = listOf(
            task(1, DownloadState.COMPLETED, now - 10 * day),
            task(2, DownloadState.FAILED, now - 10 * day),
            task(3, DownloadState.CANCELED, now - 10 * day),
            task(4, DownloadState.COMPLETED, now - 2 * day),
            task(5, DownloadState.RUNNING, now - 10 * day),
            task(6, DownloadState.PAUSED, now - 10 * day)
        )
        assertEquals(listOf(1L, 2L, 3L), DownloadAutomationPolicy.expiredLinkIds(tasks, now, 7))
    }
}
