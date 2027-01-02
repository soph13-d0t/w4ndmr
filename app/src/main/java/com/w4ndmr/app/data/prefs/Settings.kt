package com.w4ndmr.app.data.prefs

import java.net.URLEncoder

enum class SearchEngine(val label: String, private val template: String) {
    GOOGLE("Google", "https://www.google.com/search?q=%s"),
    BING("Bing", "https://www.bing.com/search?q=%s"),
    DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com/?q=%s");

    fun searchUrl(query: String): String = template.format(URLEncoder.encode(query, "UTF-8"))
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

const val DEFAULT_ACCENT = 0xFF00796B

data class AppSettings(
    val searchEngine: SearchEngine = SearchEngine.DUCKDUCKGO,
    val homepage: String = "https://duckduckgo.com/",
    val desktopMode: Boolean = false,
    val adBlock: Boolean = true,
    val incognitoDefault: Boolean = false,
    val captureMedia: Boolean = true,
    val maxConcurrent: Int = 3,
    val segments: Int = 8,
    /** Retries per download and per segment before a task fails. */
    val maxRetries: Int = 3,
    val speedLimitKbps: Int = 0,
    val wifiOnly: Boolean = false,
    /** Holds queued work while the battery is at or below this level and not charging. 0 disables it. */
    val batteryPauseBelowPercent: Int = 0,
    val acquireWakeLock: Boolean = true,
    val keepWifiLock: Boolean = false,
    val connectionTimeoutSeconds: Int = 30,
    /** Drops the list row once a download completes. The file itself is kept. */
    val removeFinishedFromList: Boolean = false,
    /** Drops finished rows older than this many days. 0 disables it. */
    val removeLinksAfterDays: Int = 0,
    val quietNotificationsWhenScreenOff: Boolean = false,
    val hideNotificationsOnLockScreen: Boolean = false,
    val vibrateOnDownloadEvents: Boolean = false,
    val blockThirdPartyCookies: Boolean = true,
    val webViewDarkMode: Boolean = false,
    val forceZoom: Boolean = false,
    val clearCacheOnExit: Boolean = false,
    val clearHistoryOnExit: Boolean = false,
    val clearCookiesOnExit: Boolean = false,
    val clearStorageOnExit: Boolean = false,
    val downloadSubdir: String = "",
    val notifications: Boolean = true,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val accentColor: Long = DEFAULT_ACCENT,
    /** Comma separated hosts the user asked never to translate. */
    val translateNever: String = "",
    /** Puts the bookmarks pane on the start side and the tabs pane on the end side. */
    val swapDrawerSides: Boolean = false
)
