package com.w4ndmr.app.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DownloadTask>>

    @Query("SELECT * FROM downloads WHERE id = :id")
    fun observe(id: Long): Flow<DownloadTask?>

    @Query("SELECT * FROM downloads WHERE id = :id")
    suspend fun get(id: Long): DownloadTask?

    @Query("SELECT * FROM downloads")
    suspend fun all(): List<DownloadTask>

    @Query("SELECT * FROM downloads WHERE state = :state ORDER BY createdAt ASC")
    suspend fun byState(state: String): List<DownloadTask>

    @Query("SELECT * FROM downloads WHERE state IN (:states) ORDER BY createdAt ASC")
    suspend fun byStates(states: List<String>): List<DownloadTask>

    @Insert
    suspend fun insert(task: DownloadTask): Long

    @Update
    suspend fun update(task: DownloadTask)

    @Delete
    suspend fun delete(task: DownloadTask)

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE downloads SET state = :state, error = :error, updatedAt = :now WHERE id = :id")
    suspend fun setState(id: Long, state: String, error: String?, now: Long = System.currentTimeMillis())

    @Query("UPDATE downloads SET downloadedBytes = :downloaded, speedBps = :speed, totalBytes = :total, updatedAt = :now WHERE id = :id")
    suspend fun updateProgress(id: Long, downloaded: Long, speed: Long, total: Long, now: Long)

    @Query("UPDATE downloads SET totalBytes = :total WHERE id = :id")
    suspend fun updateTotal(id: Long, total: Long)

    @Query("UPDATE downloads SET etag = :etag, lastModified = :lastModified WHERE id = :id")
    suspend fun updateValidators(id: Long, etag: String?, lastModified: String?)

    @Query("UPDATE downloads SET userAgent = :userAgent, headersJson = :headers, updatedAt = :now WHERE id = :id")
    suspend fun updateRequest(id: Long, userAgent: String?, headers: String?, now: Long = System.currentTimeMillis())

    @Query("UPDATE downloads SET retryCount = :count WHERE id = :id")
    suspend fun updateRetryCount(id: Long, count: Int)

    @Query("UPDATE downloads SET hashMd5 = :md5, hashSha256 = :sha256, updatedAt = :now WHERE id = :id")
    suspend fun updateHashes(id: Long, md5: String?, sha256: String?, now: Long = System.currentTimeMillis())

    @Query("UPDATE downloads SET cookies = :cookies, headersJson = :headers WHERE id = :id")
    suspend fun updateSecrets(id: Long, cookies: String?, headers: String?)

    @Query("UPDATE downloads SET downloadedBytes = :downloaded, speedBps = :speed, totalBytes = :total, streamIndex = :index, updatedAt = :now WHERE id = :id")
    suspend fun updateStreamProgress(id: Long, downloaded: Long, speed: Long, total: Long, index: Int, now: Long)

    @Query("UPDATE downloads SET segmentCount = :count WHERE id = :id")
    suspend fun updateSegmentCount(id: Long, count: Int)

    @Query("UPDATE downloads SET state = 'COMPLETED', downloadedBytes = :size, totalBytes = :size, speedBps = 0, error = NULL, filePath = :path, mediaUri = :uri, hashMd5 = :md5, hashSha256 = :sha256, completedAt = :now, updatedAt = :now WHERE id = :id AND state = 'RUNNING'")
    suspend fun markCompleted(id: Long, size: Long, path: String, uri: String?, md5: String?, sha256: String?, now: Long): Int
}

@Dao
interface SegmentDao {
    @Query("SELECT * FROM segments WHERE taskId = :taskId ORDER BY idx")
    suspend fun getForTask(taskId: Long): List<DownloadSegment>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(segments: List<DownloadSegment>)

    @Query("UPDATE segments SET downloaded = :downloaded WHERE taskId = :taskId AND idx = :idx")
    suspend fun updateProgress(taskId: Long, idx: Int, downloaded: Long)

    @Query("DELETE FROM segments WHERE taskId = :taskId")
    suspend fun deleteForTask(taskId: Long)
}

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<Bookmark>>

    @Query("SELECT * FROM bookmarks WHERE title LIKE :query OR url LIKE :query ORDER BY createdAt DESC")
    fun search(query: String): Flow<List<Bookmark>>

    @Query("SELECT * FROM bookmarks WHERE title LIKE :query OR url LIKE :query ORDER BY createdAt DESC LIMIT 12")
    suspend fun searchOnce(query: String): List<Bookmark>

    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC LIMIT 12")
    suspend fun recent(): List<Bookmark>

    @Query("SELECT * FROM bookmarks ORDER BY folder, title")
    suspend fun all(): List<Bookmark>

    @Query("SELECT DISTINCT folder FROM bookmarks")
    suspend fun folders(): List<String>

    @Query("UPDATE bookmarks SET folder = :newName WHERE folder = :oldName")
    suspend fun renameFolder(oldName: String, newName: String)

    @Insert
    suspend fun insert(bookmark: Bookmark): Long

    @Update
    suspend fun update(bookmark: Bookmark)

    @Delete
    suspend fun delete(bookmark: Bookmark)
}

@Dao
interface HistoryDao {
    @Query("SELECT * FROM history ORDER BY visitedAt DESC")
    fun observeAll(): Flow<List<HistoryEntry>>

    @Query("SELECT * FROM history WHERE title LIKE :query OR url LIKE :query ORDER BY visitedAt DESC LIMIT 200")
    fun search(query: String): Flow<List<HistoryEntry>>

    @Query("SELECT * FROM history WHERE title LIKE :query OR url LIKE :query ORDER BY visitedAt DESC LIMIT 12")
    suspend fun searchOnce(query: String): List<HistoryEntry>

    @Query("SELECT * FROM history ORDER BY visitedAt DESC LIMIT 12")
    suspend fun recent(): List<HistoryEntry>

    @Query("SELECT * FROM history WHERE url = :url LIMIT 1")
    suspend fun findByUrl(url: String): HistoryEntry?

    @Insert
    suspend fun insert(entry: HistoryEntry): Long

    @Update
    suspend fun update(entry: HistoryEntry)

    @Query("DELETE FROM history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM history WHERE visitedAt < :before")
    suspend fun deleteBefore(before: Long)

    @Query("DELETE FROM history")
    suspend fun clear()
}

@Dao
interface SiteSettingDao {
    @Query("SELECT * FROM site_settings ORDER BY host")
    fun observeAll(): Flow<List<SiteSetting>>

    @Query("SELECT * FROM site_settings ORDER BY updatedAt DESC")
    suspend fun all(): List<SiteSetting>

    @Query("SELECT * FROM site_settings WHERE host = :host")
    suspend fun get(host: String): SiteSetting?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(setting: SiteSetting)

    @Query("DELETE FROM site_settings WHERE host = :host")
    suspend fun delete(host: String)

    @Query("DELETE FROM site_settings")
    suspend fun clear()
}

@Dao
interface FilterSourceDao {
    @Query("SELECT * FROM filter_sources ORDER BY builtin DESC, title")
    fun observeAll(): Flow<List<FilterSource>>

    @Query("SELECT * FROM filter_sources ORDER BY builtin DESC, title")
    suspend fun all(): List<FilterSource>

    @Query("SELECT * FROM filter_sources WHERE id = :id")
    suspend fun get(id: Long): FilterSource?

    @Query("SELECT COUNT(*) FROM filter_sources")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(source: FilterSource): Long

    @Update
    suspend fun update(source: FilterSource)

    @Query("DELETE FROM filter_sources WHERE id = :id AND builtin = 0")
    suspend fun deleteById(id: Long)
}

@Dao
interface ScheduledDownloadDao {
    @Query("SELECT * FROM scheduled_downloads ORDER BY startAt ASC")
    fun observeAll(): Flow<List<ScheduledDownload>>

    @Query("SELECT * FROM scheduled_downloads ORDER BY startAt ASC")
    suspend fun all(): List<ScheduledDownload>

    @Query("SELECT * FROM scheduled_downloads WHERE id = :id")
    suspend fun get(id: Long): ScheduledDownload?

    @Insert
    suspend fun insert(item: ScheduledDownload): Long

    @Update
    suspend fun update(item: ScheduledDownload)

    @Query("DELETE FROM scheduled_downloads WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface UserScriptDao {
    @Query("SELECT * FROM user_scripts ORDER BY name")
    fun observeAll(): Flow<List<UserScript>>

    @Query("SELECT * FROM user_scripts ORDER BY name")
    suspend fun all(): List<UserScript>

    @Query("SELECT * FROM user_scripts WHERE id = :id")
    suspend fun get(id: Long): UserScript?

    @Insert
    suspend fun insert(script: UserScript): Long

    @Update
    suspend fun update(script: UserScript)

    @Query("DELETE FROM user_scripts WHERE id = :id")
    suspend fun deleteById(id: Long)
}
