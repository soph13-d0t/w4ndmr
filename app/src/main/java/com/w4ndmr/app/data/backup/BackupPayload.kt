package com.w4ndmr.app.data.backup

import com.w4ndmr.app.data.db.Bookmark
import com.w4ndmr.app.data.db.FilterSource
import com.w4ndmr.app.data.db.HistoryEntry
import com.w4ndmr.app.data.db.SiteSetting
import org.json.JSONArray
import org.json.JSONObject

/**
 * Portable snapshot of everything the user can restore on another device: library data,
 * per-site rules, subscribed lists and app settings. Filter text is not included; lists are
 * re-downloaded on restore.
 */
data class BackupPayload(
    val version: Int = CURRENT_VERSION,
    val createdAt: Long = System.currentTimeMillis(),
    val bookmarks: List<Bookmark> = emptyList(),
    val history: List<HistoryEntry> = emptyList(),
    val siteSettings: List<SiteSetting> = emptyList(),
    val filterSources: List<FilterSource> = emptyList(),
    val settings: Map<String, String> = emptyMap()
) {

    fun toJson(): String = JSONObject().apply {
        put("version", version)
        put("createdAt", createdAt)
        put("bookmarks", JSONArray().apply {
            bookmarks.forEach { bookmark ->
                put(
                    JSONObject()
                        .put("title", bookmark.title)
                        .put("url", bookmark.url)
                        .put("folder", bookmark.folder)
                        .put("createdAt", bookmark.createdAt)
                )
            }
        })
        put("history", JSONArray().apply {
            history.forEach { entry ->
                put(
                    JSONObject()
                        .put("title", entry.title)
                        .put("url", entry.url)
                        .put("visitedAt", entry.visitedAt)
                        .put("visitCount", entry.visitCount)
                )
            }
        })
        put("siteSettings", JSONArray().apply {
            siteSettings.forEach { setting ->
                put(
                    JSONObject()
                        .put("host", setting.host)
                        .put("javaScript", setting.javaScript)
                        .put("images", setting.images)
                        .put("desktopMode", setting.desktopMode)
                        .put("adBlock", setting.adBlock)
                        .put("updatedAt", setting.updatedAt)
                )
            }
        })
        put("filterSources", JSONArray().apply {
            filterSources.forEach { source ->
                put(
                    JSONObject()
                        .put("title", source.title)
                        .put("url", source.url)
                        .put("enabled", source.enabled)
                        .put("builtin", source.builtin)
                )
            }
        })
        put("settings", JSONObject().apply { settings.forEach { (key, value) -> put(key, value) } })
    }.toString()

    companion object {
        const val CURRENT_VERSION = 1

        fun fromJson(text: String): BackupPayload {
            val root = JSONObject(text)
            val version = root.optInt("version", 0)
            require(version in 1..CURRENT_VERSION) { "Unsupported backup version $version" }

            val bookmarks = root.optJSONArray("bookmarks").mapObjects { item ->
                Bookmark(
                    title = item.optString("title"),
                    url = item.optString("url"),
                    folder = item.optString("folder"),
                    createdAt = item.optLong("createdAt")
                )
            }
            val history = root.optJSONArray("history").mapObjects { item ->
                HistoryEntry(
                    title = item.optString("title"),
                    url = item.optString("url"),
                    visitedAt = item.optLong("visitedAt"),
                    visitCount = item.optInt("visitCount", 1)
                )
            }
            val siteSettings = root.optJSONArray("siteSettings").mapObjects { item ->
                SiteSetting(
                    host = item.optString("host"),
                    javaScript = item.optBooleanOrNull("javaScript"),
                    images = item.optBooleanOrNull("images"),
                    desktopMode = item.optBooleanOrNull("desktopMode"),
                    adBlock = item.optBooleanOrNull("adBlock"),
                    updatedAt = item.optLong("updatedAt")
                )
            }
            val filterSources = root.optJSONArray("filterSources").mapObjects { item ->
                FilterSource(
                    title = item.optString("title"),
                    url = item.optString("url"),
                    enabled = item.optBoolean("enabled", true),
                    builtin = item.optBoolean("builtin", false)
                )
            }
            val settingsJson = root.optJSONObject("settings") ?: JSONObject()
            val settings = settingsJson.keys().asSequence()
                .associateWith { settingsJson.optString(it) }

            return BackupPayload(
                version = CURRENT_VERSION,
                createdAt = root.optLong("createdAt"),
                bookmarks = bookmarks,
                history = history,
                siteSettings = siteSettings,
                filterSources = filterSources,
                settings = settings
            )
        }

        private fun <T> JSONArray?.mapObjects(transform: (JSONObject) -> T): List<T> {
            if (this == null) return emptyList()
            return (0 until length()).mapNotNull { index ->
                optJSONObject(index)?.let(transform)
            }
        }

        private fun JSONObject.optBooleanOrNull(key: String): Boolean? =
            if (isNull(key)) null else optBoolean(key)
    }
}
