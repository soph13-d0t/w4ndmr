package com.w4ndmr.app.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "downloads", indices = [Index("state"), Index("createdAt")])
data class DownloadTask(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val fileName: String,
    val mimeType: String? = null,
    val dirPath: String? = null,
    val filePath: String? = null,
    val mediaUri: String? = null,
    val totalBytes: Long = -1,
    val downloadedBytes: Long = 0,
    val state: String = DownloadState.QUEUED,
    val error: String? = null,
    val supportsRanges: Boolean = false,
    val segmentCount: Int = 1,
    val category: String = "other",
    val headersJson: String? = null,
    val cookies: String? = null,
    val userAgent: String? = null,
    val referer: String? = null,
    val etag: String? = null,
    val lastModified: String? = null,
    val hashMd5: String? = null,
    val hashSha256: String? = null,
    @ColumnInfo(defaultValue = "0")
    val retryCount: Int = 0,
    @ColumnInfo(defaultValue = "FILE")
    val streamType: String = "FILE",
    val streamMeta: String? = null,
    @ColumnInfo(defaultValue = "0")
    val streamIndex: Int = 0,
    val wifiOnly: Boolean = false,
    val speedBps: Long = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null
) {
    val progressFraction: Float
        get() = if (totalBytes > 0) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f

    val isActive: Boolean
        get() = state == DownloadState.RUNNING || state == DownloadState.QUEUED
}

@Entity(tableName = "segments", primaryKeys = ["taskId", "idx"], indices = [Index("taskId")])
data class DownloadSegment(
    val taskId: Long,
    val idx: Int,
    val start: Long,
    val end: Long,
    val downloaded: Long = 0
) {
    val length: Long get() = if (end >= start) end - start + 1 else -1
}

@Entity(tableName = "bookmarks", indices = [Index("folder"), Index("url")])
data class Bookmark(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val folder: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "history", indices = [Index(value = ["url"], unique = true), Index("visitedAt")])
data class HistoryEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val visitedAt: Long = System.currentTimeMillis(),
    val visitCount: Int = 1
)

/** Per-origin overrides; a null field means "inherit the browser default". */
@Entity(tableName = "site_settings")
data class SiteSetting(
    @PrimaryKey val host: String,
    val javaScript: Boolean? = null,
    val images: Boolean? = null,
    val desktopMode: Boolean? = null,
    val adBlock: Boolean? = null,
    val updatedAt: Long = System.currentTimeMillis()
) {
    val hasOverride: Boolean
        get() = javaScript != null || images != null || desktopMode != null || adBlock != null
}

/** A subscribed ad filter list. [text] holds the raw list so blocking works offline. */
@Entity(tableName = "filter_sources", indices = [Index(value = ["url"], unique = true)])
data class FilterSource(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val enabled: Boolean = true,
    /** Bundled with the app; cannot be deleted, only disabled. */
    val builtin: Boolean = false,
    val text: String? = null,
    @ColumnInfo(defaultValue = "0")
    val ruleCount: Int = 0,
    val updatedAt: Long = 0,
    val etag: String? = null,
    val lastModified: String? = null,
    val error: String? = null
)

/** A download that starts later, optionally repeating every day. */
@Entity(tableName = "scheduled_downloads")
data class ScheduledDownload(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val fileName: String? = null,
    val userAgent: String? = null,
    /** Extra request headers as a JSON object. */
    val headersJson: String? = null,
    val startAt: Long,
    val repeatDaily: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

/** A user script stored on the device; [matches] is a JSON array of @match patterns. */
@Entity(tableName = "user_scripts")
data class UserScript(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val namespace: String = "",
    val version: String = "",
    val description: String = "",
    val matches: String = "[]",
    val excludeMatches: String = "[]",
    val runAt: String = "document-end",
    val code: String,
    val enabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)
