package com.w4ndmr.app.browser

import com.w4ndmr.app.data.prefs.AppSettings

object ExitCleanup {
    enum class Target { CACHE, HISTORY, COOKIES, STORAGE }

    fun targets(settings: AppSettings): Set<Target> = buildSet {
        if (settings.clearCacheOnExit) add(Target.CACHE)
        if (settings.clearHistoryOnExit) add(Target.HISTORY)
        if (settings.clearCookiesOnExit) add(Target.COOKIES)
        if (settings.clearStorageOnExit) add(Target.STORAGE)
    }
}
