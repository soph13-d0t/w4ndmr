package com.w4ndmr.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "w4ndmr_settings")

object SettingsKeys {
    val searchEngine = stringPreferencesKey("search_engine")
    val homepage = stringPreferencesKey("homepage")
    val desktopMode = booleanPreferencesKey("desktop_mode")
    val adBlock = booleanPreferencesKey("adblock")
    val incognitoDefault = booleanPreferencesKey("incognito_default")
    /** Legacy master switch; read only so existing installs keep their clear-on-exit choice. */
    val clearOnExit = booleanPreferencesKey("clear_on_exit")
    val clearCacheOnExit = booleanPreferencesKey("clear_cache_on_exit")
    val clearHistoryOnExit = booleanPreferencesKey("clear_history_on_exit")
    val clearCookiesOnExit = booleanPreferencesKey("clear_cookies_on_exit")
    val clearStorageOnExit = booleanPreferencesKey("clear_storage_on_exit")
    val captureMedia = booleanPreferencesKey("capture_media")
    val maxConcurrent = intPreferencesKey("max_concurrent")
    val segments = intPreferencesKey("segments")
    val maxRetries = intPreferencesKey("max_retries")
    val speedLimitKbps = intPreferencesKey("speed_limit_kbps")
    val wifiOnly = booleanPreferencesKey("wifi_only")
    val batteryPauseBelowPercent = intPreferencesKey("battery_pause_below_percent")
    val acquireWakeLock = booleanPreferencesKey("acquire_wake_lock")
    val keepWifiLock = booleanPreferencesKey("keep_wifi_lock")
    val connectionTimeoutSeconds = intPreferencesKey("connection_timeout_seconds")
    val removeFinishedFromList = booleanPreferencesKey("remove_finished_from_list")
    val removeLinksAfterDays = intPreferencesKey("remove_links_after_days")
    val quietNotificationsWhenScreenOff = booleanPreferencesKey("quiet_notifications_screen_off")
    val hideNotificationsOnLockScreen = booleanPreferencesKey("hide_notifications_lock_screen")
    val vibrateOnDownloadEvents = booleanPreferencesKey("vibrate_on_download_events")
    val blockThirdPartyCookies = booleanPreferencesKey("block_third_party_cookies")
    val webViewDarkMode = booleanPreferencesKey("webview_dark_mode")
    val forceZoom = booleanPreferencesKey("force_zoom")
    val downloadSubdir = stringPreferencesKey("download_subdir")
    val notifications = booleanPreferencesKey("notifications")
    val theme = stringPreferencesKey("theme")
    val accentColor = longPreferencesKey("accent_color")
    val translateNever = stringPreferencesKey("translate_never")
    val swapDrawerSides = booleanPreferencesKey("swap_drawer_sides")
}

class SettingsRepository(private val context: Context) {

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val legacyClearOnExit = prefs[SettingsKeys.clearOnExit] ?: false
        AppSettings(
            searchEngine = prefs[SettingsKeys.searchEngine]
                ?.let { name -> SearchEngine.entries.firstOrNull { it.name == name } }
                ?: SearchEngine.DUCKDUCKGO,
            homepage = prefs[SettingsKeys.homepage] ?: "https://duckduckgo.com/",
            desktopMode = prefs[SettingsKeys.desktopMode] ?: false,
            adBlock = prefs[SettingsKeys.adBlock] ?: true,
            incognitoDefault = prefs[SettingsKeys.incognitoDefault] ?: false,
            captureMedia = prefs[SettingsKeys.captureMedia] ?: true,
            maxConcurrent = (prefs[SettingsKeys.maxConcurrent] ?: 3).coerceIn(1, 8),
            segments = (prefs[SettingsKeys.segments] ?: 8).coerceIn(1, 16),
            maxRetries = (prefs[SettingsKeys.maxRetries] ?: 3).coerceIn(0, 10),
            speedLimitKbps = (prefs[SettingsKeys.speedLimitKbps] ?: 0).coerceAtLeast(0),
            wifiOnly = prefs[SettingsKeys.wifiOnly] ?: false,
            batteryPauseBelowPercent = (prefs[SettingsKeys.batteryPauseBelowPercent] ?: 0).coerceIn(0, 50),
            acquireWakeLock = prefs[SettingsKeys.acquireWakeLock] ?: true,
            keepWifiLock = prefs[SettingsKeys.keepWifiLock] ?: false,
            connectionTimeoutSeconds = (prefs[SettingsKeys.connectionTimeoutSeconds] ?: 30).coerceIn(5, 120),
            removeFinishedFromList = prefs[SettingsKeys.removeFinishedFromList] ?: false,
            removeLinksAfterDays = (prefs[SettingsKeys.removeLinksAfterDays] ?: 0).coerceIn(0, 365),
            quietNotificationsWhenScreenOff = prefs[SettingsKeys.quietNotificationsWhenScreenOff] ?: false,
            hideNotificationsOnLockScreen = prefs[SettingsKeys.hideNotificationsOnLockScreen] ?: false,
            vibrateOnDownloadEvents = prefs[SettingsKeys.vibrateOnDownloadEvents] ?: false,
            blockThirdPartyCookies = prefs[SettingsKeys.blockThirdPartyCookies] ?: true,
            webViewDarkMode = prefs[SettingsKeys.webViewDarkMode] ?: false,
            forceZoom = prefs[SettingsKeys.forceZoom] ?: false,
            clearCacheOnExit = prefs[SettingsKeys.clearCacheOnExit] ?: legacyClearOnExit,
            clearHistoryOnExit = prefs[SettingsKeys.clearHistoryOnExit] ?: legacyClearOnExit,
            clearCookiesOnExit = prefs[SettingsKeys.clearCookiesOnExit] ?: legacyClearOnExit,
            clearStorageOnExit = prefs[SettingsKeys.clearStorageOnExit] ?: legacyClearOnExit,
            downloadSubdir = prefs[SettingsKeys.downloadSubdir] ?: "",
            notifications = prefs[SettingsKeys.notifications] ?: true,
            theme = prefs[SettingsKeys.theme]
                ?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } }
                ?: ThemeMode.SYSTEM,
            accentColor = prefs[SettingsKeys.accentColor] ?: DEFAULT_ACCENT,
            translateNever = prefs[SettingsKeys.translateNever] ?: "",
            swapDrawerSides = prefs[SettingsKeys.swapDrawerSides] ?: false
        )
    }

    suspend fun <T> put(key: Preferences.Key<T>, value: T) {
        context.settingsDataStore.edit { it[key] = value }
    }
}
