package com.w4ndmr.app.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.w4ndmr.app.data.net.WebUrlPolicy
import com.w4ndmr.app.data.prefs.AppSettings
import com.w4ndmr.app.data.prefs.SearchEngine
import com.w4ndmr.app.data.prefs.SettingsKeys
import com.w4ndmr.app.data.prefs.SettingsRepository
import com.w4ndmr.app.data.prefs.ThemeMode
import com.w4ndmr.app.data.repo.DownloadDirs
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val repository: SettingsRepository) : ViewModel() {

    val settings: StateFlow<AppSettings> = repository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    fun setSearchEngine(value: SearchEngine) = viewModelScope.launch {
        repository.put(SettingsKeys.searchEngine, value.name)
    }

    fun setHomepage(value: String) = viewModelScope.launch {
        val safe = WebUrlPolicy.normalizeHttpUrl(value) ?: return@launch
        repository.put(SettingsKeys.homepage, safe)
    }

    fun setDesktopMode(value: Boolean) = viewModelScope.launch {
        repository.put(SettingsKeys.desktopMode, value)
    }

    fun setSwapDrawerSides(value: Boolean) = viewModelScope.launch {
        repository.put(SettingsKeys.swapDrawerSides, value)
    }

    fun setAdBlock(value: Boolean) = viewModelScope.launch {
        repository.put(SettingsKeys.adBlock, value)
    }

    fun setIncognitoDefault(value: Boolean) = viewModelScope.launch {
        repository.put(SettingsKeys.incognitoDefault, value)
    }

    fun setClearCacheOnExit(value: Boolean) = viewModelScope.launch {
        repository.put(SettingsKeys.clearCacheOnExit, value)
    }

    fun setClearHistoryOnExit(value: Boolean) = viewModelScope.launch {
        repository.put(SettingsKeys.clearHistoryOnExit, value)
    }

    fun setClearCookiesOnExit(value: Boolean) = viewModelScope.launch {
        repository.put(SettingsKeys.clearCookiesOnExit, value)
    }

    fun setClearStorageOnExit(value: Boolean) = viewModelScope.launch {
        repository.put(SettingsKeys.clearStorageOnExit, value)
    }

    fun setCaptureMedia(value: Boolean) = viewModelScope.launch {
        repository.put(SettingsKeys.captureMedia, value)
    }

    fun setMaxConcurrent(value: Int) = viewModelScope.launch {
        repository.put(SettingsKeys.maxConcurrent, value)
    }

    fun setSegments(value: Int) = viewModelScope.launch {
        repository.put(SettingsKeys.segments, value)
    }

    fun setMaxRetries(value: Int) = viewModelScope.launch {
        repository.put(SettingsKeys.maxRetries, value.coerceIn(0, 10))
    }

    fun setSpeedLimit(value: Int) = viewModelScope.launch {
        repository.put(SettingsKeys.speedLimitKbps, value)
    }

    fun setWifiOnly(value: Boolean) = viewModelScope.launch {
        repository.put(SettingsKeys.wifiOnly, value)
    }

    fun setDownloadSubdir(value: String) = viewModelScope.launch {
        repository.put(SettingsKeys.downloadSubdir, DownloadDirs.normalizeSubdir(value))
    }

    fun setNotifications(value: Boolean) = viewModelScope.launch {
        repository.put(SettingsKeys.notifications, value)
    }

    fun setBatteryPauseBelowPercent(value: Int) = viewModelScope.launch {
        repository.put(SettingsKeys.batteryPauseBelowPercent, value.coerceIn(0, 50))
    }

    fun setAcquireWakeLock(value: Boolean) = viewModelScope.launch {
        repository.put(SettingsKeys.acquireWakeLock, value)
    }

    fun setKeepWifiLock(value: Boolean) = viewModelScope.launch {
        repository.put(SettingsKeys.keepWifiLock, value)
    }

    fun setConnectionTimeoutSeconds(value: Int) = viewModelScope.launch {
        repository.put(SettingsKeys.connectionTimeoutSeconds, value.coerceIn(5, 120))
    }

    fun setRemoveFinishedFromList(value: Boolean) = viewModelScope.launch {
        repository.put(SettingsKeys.removeFinishedFromList, value)
    }

    fun setRemoveLinksAfterDays(value: Int) = viewModelScope.launch {
        repository.put(SettingsKeys.removeLinksAfterDays, value.coerceIn(0, 365))
    }

    fun setQuietNotificationsWhenScreenOff(value: Boolean) = viewModelScope.launch {
        repository.put(SettingsKeys.quietNotificationsWhenScreenOff, value)
    }

    fun setHideNotificationsOnLockScreen(value: Boolean) = viewModelScope.launch {
        repository.put(SettingsKeys.hideNotificationsOnLockScreen, value)
    }

    fun setVibrateOnDownloadEvents(value: Boolean) = viewModelScope.launch {
        repository.put(SettingsKeys.vibrateOnDownloadEvents, value)
    }

    fun setBlockThirdPartyCookies(value: Boolean) = viewModelScope.launch {
        repository.put(SettingsKeys.blockThirdPartyCookies, value)
    }

    fun setWebViewDarkMode(value: Boolean) = viewModelScope.launch {
        repository.put(SettingsKeys.webViewDarkMode, value)
    }

    fun setForceZoom(value: Boolean) = viewModelScope.launch {
        repository.put(SettingsKeys.forceZoom, value)
    }

    fun setTheme(value: ThemeMode) = viewModelScope.launch {
        repository.put(SettingsKeys.theme, value.name)
    }

    fun setAccentColor(value: Long) = viewModelScope.launch {
        repository.put(SettingsKeys.accentColor, value)
    }
}
