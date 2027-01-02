package com.w4ndmr.app.downloader

/** Power locks the download service can hold while work is active. */
enum class PowerLock { WAKE, WIFI }

object DownloadPowerPolicy {
    const val MIN_THRESHOLD_PERCENT = 5
    const val MAX_THRESHOLD_PERCENT = 50

    /**
     * A negative [batteryPercent] means the platform did not report a level, and
     * an unknown reading never holds the queue.
     */
    fun shouldHoldForBattery(batteryPercent: Int, charging: Boolean, thresholdPercent: Int): Boolean {
        if (charging || thresholdPercent <= 0 || batteryPercent < 0) return false
        return batteryPercent <= thresholdPercent.coerceIn(MIN_THRESHOLD_PERCENT, MAX_THRESHOLD_PERCENT)
    }

    fun activeLocks(activeCount: Int, acquireWakeLock: Boolean, keepWifiLock: Boolean): Set<PowerLock> {
        if (activeCount <= 0) return emptySet()
        return buildSet {
            if (acquireWakeLock) add(PowerLock.WAKE)
            if (keepWifiLock) add(PowerLock.WIFI)
        }
    }
}
