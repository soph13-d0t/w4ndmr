package com.w4ndmr.app.downloader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadPowerPolicyTest {

    @Test
    fun disabledThresholdNeverHolds() {
        assertFalse(DownloadPowerPolicy.shouldHoldForBattery(batteryPercent = 3, charging = false, thresholdPercent = 0))
    }

    @Test
    fun holdsOnlyAtOrBelowThresholdOnBattery() {
        assertTrue(DownloadPowerPolicy.shouldHoldForBattery(batteryPercent = 15, charging = false, thresholdPercent = 15))
        assertTrue(DownloadPowerPolicy.shouldHoldForBattery(batteryPercent = 4, charging = false, thresholdPercent = 15))
        assertFalse(DownloadPowerPolicy.shouldHoldForBattery(batteryPercent = 16, charging = false, thresholdPercent = 15))
    }

    @Test
    fun chargingNeverHolds() {
        assertFalse(DownloadPowerPolicy.shouldHoldForBattery(batteryPercent = 2, charging = true, thresholdPercent = 40))
    }

    @Test
    fun unknownReadingNeverHolds() {
        assertFalse(DownloadPowerPolicy.shouldHoldForBattery(batteryPercent = -1, charging = false, thresholdPercent = 40))
    }

    @Test
    fun thresholdIsClampedToSafeRange() {
        assertTrue(DownloadPowerPolicy.shouldHoldForBattery(batteryPercent = 5, charging = false, thresholdPercent = 1))
        assertFalse(DownloadPowerPolicy.shouldHoldForBattery(batteryPercent = 60, charging = false, thresholdPercent = 90))
    }

    @Test
    fun locksFollowActiveCountAndSettings() {
        assertEquals(setOf(PowerLock.WAKE), DownloadPowerPolicy.activeLocks(1, acquireWakeLock = true, keepWifiLock = false))
        assertEquals(
            setOf(PowerLock.WAKE, PowerLock.WIFI),
            DownloadPowerPolicy.activeLocks(2, acquireWakeLock = true, keepWifiLock = true)
        )
        assertTrue(DownloadPowerPolicy.activeLocks(0, acquireWakeLock = true, keepWifiLock = true).isEmpty())
        assertTrue(DownloadPowerPolicy.activeLocks(3, acquireWakeLock = false, keepWifiLock = false).isEmpty())
    }
}
