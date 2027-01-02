package com.w4ndmr.app.downloader

import com.w4ndmr.app.data.db.DownloadState

object NotificationPolicy {
    enum class LockScreenVisibility { PRIVATE, SECRET }

    /**
     * Progress rows are the noisy ones, so [quietWhileScreenOff] suppresses only
     * running and queued tasks; finished and failed downloads still surface.
     */
    fun shouldPostTask(
        state: String,
        notificationsEnabled: Boolean,
        screenOn: Boolean,
        quietWhileScreenOff: Boolean
    ): Boolean {
        if (!notificationsEnabled) return false
        if (!quietWhileScreenOff || screenOn) return true
        return state != DownloadState.RUNNING && state != DownloadState.QUEUED
    }

    fun lockScreenVisibility(hideOnLockScreen: Boolean): LockScreenVisibility =
        if (hideOnLockScreen) LockScreenVisibility.SECRET else LockScreenVisibility.PRIVATE
}
