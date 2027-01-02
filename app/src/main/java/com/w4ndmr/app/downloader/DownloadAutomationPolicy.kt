package com.w4ndmr.app.downloader

import com.w4ndmr.app.data.db.DownloadState
import com.w4ndmr.app.data.db.DownloadTask

object DownloadAutomationPolicy {
    private const val DAY_MILLIS = 24L * 60 * 60 * 1000
    private const val MAX_RETENTION_DAYS = 3650
    private val terminalStates = setOf(DownloadState.COMPLETED, DownloadState.FAILED, DownloadState.CANCELED)

    fun shouldDropAfterCompletion(state: String, removeFinishedFromList: Boolean): Boolean =
        removeFinishedFromList && state == DownloadState.COMPLETED

    fun expiredLinkIds(tasks: List<DownloadTask>, now: Long, retentionDays: Int): List<Long> {
        if (retentionDays <= 0) return emptyList()
        val cutoff = now - retentionDays.coerceAtMost(MAX_RETENTION_DAYS) * DAY_MILLIS
        return tasks.filter { it.state in terminalStates && it.updatedAt < cutoff }.map { it.id }
    }
}
