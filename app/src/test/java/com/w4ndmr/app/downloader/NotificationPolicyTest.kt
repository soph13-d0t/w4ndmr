package com.w4ndmr.app.downloader

import com.w4ndmr.app.data.db.DownloadState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationPolicyTest {

    @Test
    fun disabledNotificationsSuppressEverything() {
        assertFalse(NotificationPolicy.shouldPostTask(DownloadState.COMPLETED, false, true, false))
        assertFalse(NotificationPolicy.shouldPostTask(DownloadState.RUNNING, false, true, true))
    }

    @Test
    fun quietModeOnlyHidesProgressRowsWhenScreenIsOff() {
        assertFalse(NotificationPolicy.shouldPostTask(DownloadState.RUNNING, true, false, true))
        assertFalse(NotificationPolicy.shouldPostTask(DownloadState.QUEUED, true, false, true))
        assertTrue(NotificationPolicy.shouldPostTask(DownloadState.COMPLETED, true, false, true))
        assertTrue(NotificationPolicy.shouldPostTask(DownloadState.FAILED, true, false, true))
        assertTrue(NotificationPolicy.shouldPostTask(DownloadState.RUNNING, true, true, true))
    }

    @Test
    fun progressRowsStillShowWithoutQuietMode() {
        assertTrue(NotificationPolicy.shouldPostTask(DownloadState.RUNNING, true, false, false))
    }

    @Test
    fun lockScreenVisibilityFollowsSetting() {
        assertEquals(NotificationPolicy.LockScreenVisibility.SECRET, NotificationPolicy.lockScreenVisibility(true))
        assertEquals(NotificationPolicy.LockScreenVisibility.PRIVATE, NotificationPolicy.lockScreenVisibility(false))
    }
}
