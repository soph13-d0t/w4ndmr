package com.w4ndmr.app.data.backup

import com.w4ndmr.app.data.db.AppDatabase
import com.w4ndmr.app.data.prefs.AppSettings
import com.w4ndmr.app.data.prefs.SettingsKeys
import com.w4ndmr.app.data.prefs.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** Creates and restores encrypted backups of the user's data. */
class BackupManager(
    private val database: AppDatabase,
    private val settings: SettingsRepository
) {

    data class RestoreSummary(
        val bookmarks: Int,
        val history: Int,
        val siteSettings: Int,
        val filterSources: Int,
        val settingsApplied: Boolean
    )

    suspend fun export(password: CharArray): ByteArray = withContext(Dispatchers.IO) {
        require(password.size >= MIN_PASSWORD) { "Use at least $MIN_PASSWORD characters" }
        val payload = BackupPayload(
            bookmarks = database.bookmarkDao().all(),
            history = database.historyDao().observeAll().first(),
            siteSettings = database.siteSettingDao().all(),
            filterSources = database.filterSourceDao().all(),
            settings = encodeSettings(settings.settings.first())
        )
        BackupCrypto.encrypt(payload.toJson().toByteArray(Charsets.UTF_8), password)
    }

    suspend fun restore(password: CharArray, data: ByteArray): RestoreSummary = withContext(Dispatchers.IO) {
        require(password.isNotEmpty()) { "Enter the backup password" }
        val payload = BackupPayload.fromJson(
            BackupCrypto.decrypt(data, password).toString(Charsets.UTF_8)
        )

        val existingBookmarks = database.bookmarkDao().all().map { it.url }.toMutableSet()
        var bookmarks = 0
        for (bookmark in payload.bookmarks) {
            if (bookmark.url.isBlank() || !existingBookmarks.add(bookmark.url)) continue
            database.bookmarkDao().insert(bookmark.copy(id = 0))
            bookmarks++
        }

        var history = 0
        for (entry in payload.history) {
            if (entry.url.isBlank()) continue
            val existing = database.historyDao().findByUrl(entry.url)
            if (existing == null) {
                database.historyDao().insert(entry.copy(id = 0))
            } else {
                database.historyDao().update(
                    existing.copy(
                        title = entry.title.ifBlank { existing.title },
                        visitedAt = maxOf(existing.visitedAt, entry.visitedAt),
                        visitCount = maxOf(existing.visitCount, entry.visitCount)
                    )
                )
            }
            history++
        }

        for (setting in payload.siteSettings) {
            if (setting.host.isBlank()) continue
            database.siteSettingDao().upsert(setting)
        }

        var sources = 0
        for (source in payload.filterSources) {
            if (source.url.isBlank() || source.builtin) continue
            val inserted = database.filterSourceDao().insert(source.copy(id = 0, text = null, ruleCount = 0))
            if (inserted != -1L) sources++
        }

        val applied = applySettings(payload.settings)
        RestoreSummary(bookmarks, history, payload.siteSettings.size, sources, applied)
    }

    private fun encodeSettings(current: AppSettings): Map<String, String> = mapOf(
        KEY_SEARCH_ENGINE to current.searchEngine.name,
        KEY_HOMEPAGE to current.homepage,
        KEY_DESKTOP_MODE to current.desktopMode.toString(),
        KEY_AD_BLOCK to current.adBlock.toString(),
        KEY_INCOGNITO to current.incognitoDefault.toString(),
        KEY_CLEAR_CACHE_ON_EXIT to current.clearCacheOnExit.toString(),
        KEY_CLEAR_HISTORY_ON_EXIT to current.clearHistoryOnExit.toString(),
        KEY_CLEAR_COOKIES_ON_EXIT to current.clearCookiesOnExit.toString(),
        KEY_CLEAR_STORAGE_ON_EXIT to current.clearStorageOnExit.toString(),
        KEY_CAPTURE_MEDIA to current.captureMedia.toString(),
        KEY_MAX_CONCURRENT to current.maxConcurrent.toString(),
        KEY_SEGMENTS to current.segments.toString(),
        KEY_MAX_RETRIES to current.maxRetries.toString(),
        KEY_SPEED_LIMIT to current.speedLimitKbps.toString(),
        KEY_WIFI_ONLY to current.wifiOnly.toString(),
        KEY_SUBDIR to current.downloadSubdir,
        KEY_NOTIFICATIONS to current.notifications.toString(),
        KEY_THEME to current.theme.name
    )

    private suspend fun applySettings(values: Map<String, String>): Boolean {
        var applied = false
        values[KEY_SEARCH_ENGINE]?.let { value ->
            settings.put(SettingsKeys.searchEngine, value)
            applied = true
        }
        values[KEY_HOMEPAGE]?.let {
            settings.put(SettingsKeys.homepage, it)
            applied = true
        }
        values[KEY_DESKTOP_MODE]?.toBooleanStrictOrNull()?.let {
            settings.put(SettingsKeys.desktopMode, it)
            applied = true
        }
        values[KEY_AD_BLOCK]?.toBooleanStrictOrNull()?.let {
            settings.put(SettingsKeys.adBlock, it)
            applied = true
        }
        values[KEY_INCOGNITO]?.toBooleanStrictOrNull()?.let {
            settings.put(SettingsKeys.incognitoDefault, it)
            applied = true
        }
        val legacyClearOnExit = values[KEY_CLEAR_ON_EXIT]?.toBooleanStrictOrNull()
        values[KEY_CLEAR_CACHE_ON_EXIT]?.toBooleanStrictOrNull()?.let {
            settings.put(SettingsKeys.clearCacheOnExit, it)
            applied = true
        } ?: legacyClearOnExit?.let {
            settings.put(SettingsKeys.clearCacheOnExit, it)
            applied = true
        }
        values[KEY_CLEAR_HISTORY_ON_EXIT]?.toBooleanStrictOrNull()?.let {
            settings.put(SettingsKeys.clearHistoryOnExit, it)
            applied = true
        } ?: legacyClearOnExit?.let {
            settings.put(SettingsKeys.clearHistoryOnExit, it)
            applied = true
        }
        values[KEY_CLEAR_COOKIES_ON_EXIT]?.toBooleanStrictOrNull()?.let {
            settings.put(SettingsKeys.clearCookiesOnExit, it)
            applied = true
        } ?: legacyClearOnExit?.let {
            settings.put(SettingsKeys.clearCookiesOnExit, it)
            applied = true
        }
        values[KEY_CLEAR_STORAGE_ON_EXIT]?.toBooleanStrictOrNull()?.let {
            settings.put(SettingsKeys.clearStorageOnExit, it)
            applied = true
        } ?: legacyClearOnExit?.let {
            settings.put(SettingsKeys.clearStorageOnExit, it)
            applied = true
        }
        values[KEY_CAPTURE_MEDIA]?.toBooleanStrictOrNull()?.let {
            settings.put(SettingsKeys.captureMedia, it)
            applied = true
        }
        values[KEY_MAX_CONCURRENT]?.toIntOrNull()?.let {
            settings.put(SettingsKeys.maxConcurrent, it.coerceIn(1, 8))
            applied = true
        }
        values[KEY_SEGMENTS]?.toIntOrNull()?.let {
            settings.put(SettingsKeys.segments, it.coerceIn(1, 16))
            applied = true
        }
        values[KEY_MAX_RETRIES]?.toIntOrNull()?.let {
            settings.put(SettingsKeys.maxRetries, it.coerceIn(0, 10))
            applied = true
        }
        values[KEY_SPEED_LIMIT]?.toIntOrNull()?.let {
            settings.put(SettingsKeys.speedLimitKbps, it.coerceAtLeast(0))
            applied = true
        }
        values[KEY_WIFI_ONLY]?.toBooleanStrictOrNull()?.let {
            settings.put(SettingsKeys.wifiOnly, it)
            applied = true
        }
        values[KEY_SUBDIR]?.let {
            settings.put(SettingsKeys.downloadSubdir, it)
            applied = true
        }
        values[KEY_NOTIFICATIONS]?.toBooleanStrictOrNull()?.let {
            settings.put(SettingsKeys.notifications, it)
            applied = true
        }
        values[KEY_THEME]?.let {
            settings.put(SettingsKeys.theme, it)
            applied = true
        }
        return applied
    }

    companion object {
        const val MIN_PASSWORD = 8

        private const val KEY_SEARCH_ENGINE = "searchEngine"
        private const val KEY_HOMEPAGE = "homepage"
        private const val KEY_DESKTOP_MODE = "desktopMode"
        private const val KEY_AD_BLOCK = "adBlock"
        private const val KEY_INCOGNITO = "incognitoDefault"
        private const val KEY_CLEAR_ON_EXIT = "clearOnExit"
        private const val KEY_CLEAR_CACHE_ON_EXIT = "clearCacheOnExit"
        private const val KEY_CLEAR_HISTORY_ON_EXIT = "clearHistoryOnExit"
        private const val KEY_CLEAR_COOKIES_ON_EXIT = "clearCookiesOnExit"
        private const val KEY_CLEAR_STORAGE_ON_EXIT = "clearStorageOnExit"
        private const val KEY_CAPTURE_MEDIA = "captureMedia"
        private const val KEY_MAX_CONCURRENT = "maxConcurrent"
        private const val KEY_SEGMENTS = "segments"
        private const val KEY_MAX_RETRIES = "maxRetries"
        private const val KEY_SPEED_LIMIT = "speedLimitKbps"
        private const val KEY_WIFI_ONLY = "wifiOnly"
        private const val KEY_SUBDIR = "downloadSubdir"
        private const val KEY_NOTIFICATIONS = "notifications"
        private const val KEY_THEME = "theme"
    }
}