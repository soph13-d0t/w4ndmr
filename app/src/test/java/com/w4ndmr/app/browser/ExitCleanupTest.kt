package com.w4ndmr.app.browser

import com.w4ndmr.app.data.prefs.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExitCleanupTest {

    @Test
    fun noFlagsMeansNoWork() {
        assertTrue(ExitCleanup.targets(AppSettings()).isEmpty())
    }

    @Test
    fun eachFlagMapsToItsTarget() {
        assertEquals(
            setOf(ExitCleanup.Target.CACHE),
            ExitCleanup.targets(AppSettings(clearCacheOnExit = true))
        )
        assertEquals(
            setOf(ExitCleanup.Target.HISTORY),
            ExitCleanup.targets(AppSettings(clearHistoryOnExit = true))
        )
        assertEquals(
            setOf(ExitCleanup.Target.COOKIES),
            ExitCleanup.targets(AppSettings(clearCookiesOnExit = true))
        )
        assertEquals(
            setOf(ExitCleanup.Target.STORAGE),
            ExitCleanup.targets(AppSettings(clearStorageOnExit = true))
        )
    }

    @Test
    fun flagsCombine() {
        val targets = ExitCleanup.targets(
            AppSettings(clearCacheOnExit = true, clearCookiesOnExit = true, clearStorageOnExit = true)
        )
        assertEquals(
            setOf(ExitCleanup.Target.CACHE, ExitCleanup.Target.COOKIES, ExitCleanup.Target.STORAGE),
            targets
        )
    }
}
