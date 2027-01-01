package com.w4ndmr.app.data.db

object DownloadState {
    const val QUEUED = "QUEUED"
    const val RUNNING = "RUNNING"
    const val PAUSED = "PAUSED"
    const val COMPLETED = "COMPLETED"
    const val FAILED = "FAILED"
    const val CANCELED = "CANCELED"

    val active = listOf(QUEUED, RUNNING)
    val unfinished = listOf(QUEUED, RUNNING, PAUSED, FAILED)
}
