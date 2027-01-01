package com.w4ndmr.app.browser.adblock

import android.content.Context
import com.w4ndmr.app.data.db.FilterSource
import com.w4ndmr.app.data.db.FilterSourceDao
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/**
 * Owns the subscribed filter lists: seeding, downloading, and turning the stored text into
 * compiled [ParsedFilters]. Lists are kept in the database so blocking keeps working
 * offline and a failed update never leaves the blocker empty.
 */
class FilterListRepository(
    private val context: Context,
    private val dao: FilterSourceDao,
    private val client: OkHttpClient,
    private val io: CoroutineDispatcher = Dispatchers.IO
) {

    fun observe(): Flow<List<FilterSource>> = dao.observeAll()

    suspend fun all(): List<FilterSource> = withContext(io) { dao.all() }

    suspend fun ensureSeeded() = withContext(io) {
        if (dao.count() > 0) return@withContext
        for (default in DefaultFilterSources.all) {
            dao.insert(FilterSource(title = default.title, url = default.url, builtin = false))
        }
        dao.insert(
            FilterSource(
                title = DefaultFilterSources.BUNDLED_TITLE,
                url = DefaultFilterSources.BUNDLED_URL,
                builtin = true
            )
        )
        loadBundled()
    }

    /** Parses every enabled source. Disabled or empty sources are skipped. */
    suspend fun loadFilters(): List<ParsedFilters> = withContext(io) {
        dao.all().filter { it.enabled }
            .mapNotNull { source ->
                val text = source.text?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                FilterParser.parse(text)
            }
    }

    suspend fun setEnabled(id: Long, enabled: Boolean) = withContext(io) {
        val source = dao.get(id) ?: return@withContext
        dao.update(source.copy(enabled = enabled))
    }

    suspend fun delete(id: Long) = withContext(io) { dao.deleteById(id) }

    suspend fun add(title: String, url: String): Result<Long> = withContext(io) {
        val trimmed = url.trim()
        if (!trimmed.startsWith("https://")) {
            return@withContext Result.failure(IllegalArgumentException("Filter sources must use HTTPS"))
        }
        val id = dao.insert(FilterSource(title = title.trim().ifEmpty { trimmed }, url = trimmed))
        if (id == -1L) Result.failure(IllegalArgumentException("That source is already subscribed"))
        else refresh(id)
    }

    /** Refreshes every enabled source that has a URL. Returns the number of updated lists. */
    suspend fun refreshAll(): Int = withContext(io) {
        var updated = 0
        for (source in dao.all().filter { it.enabled }) {
            if (source.builtin) continue
            if (refreshBlocking(source).isSuccess) updated++
        }
        updated
    }

    suspend fun refresh(id: Long): Result<Long> = withContext(io) {
        val source = dao.get(id) ?: return@withContext Result.failure(IllegalStateException("Unknown source"))
        if (source.builtin) return@withContext refreshBundled()
        refreshBlocking(source)
    }

    private suspend fun refreshBundled(): Result<Long> = runCatching {
        loadBundled()
        0L
    }

    private suspend fun loadBundled() {
        val source = dao.all().firstOrNull { it.builtin } ?: return
        val text = runCatching {
            context.assets.open(BUNDLED_ASSET).bufferedReader().use { it.readText() }
        }.getOrNull() ?: return
        val parsed = FilterParser.parse(text)
        dao.update(
            source.copy(
                text = text,
                ruleCount = parsed.total,
                updatedAt = System.currentTimeMillis(),
                error = null
            )
        )
    }

    private suspend fun refreshBlocking(source: FilterSource): Result<Long> = runCatching {
        val request = Request.Builder()
            .url(source.url)
            .header("Accept", "text/plain,*/*")
            .apply {
                source.etag?.let { header("If-None-Match", it) }
                source.lastModified?.let { header("If-Modified-Since", it) }
            }
            .build()

        client.newCall(request).execute().use { response ->
            when {
                response.code == 304 -> {
                    dao.update(source.copy(updatedAt = System.currentTimeMillis(), error = null))
                }
                !response.isSuccessful -> throw IOException("HTTP ${response.code}")
                else -> {
                    val body = response.body ?: throw IOException("Empty response")
                    val text = body.string()
                    if (text.length > MAX_LIST_BYTES) throw IOException("List is too large")
                    val parsed = FilterParser.parse(text)
                    if (parsed.total == 0) throw IOException("No usable rules")
                    dao.update(
                        source.copy(
                            text = text,
                            ruleCount = parsed.total,
                            updatedAt = System.currentTimeMillis(),
                            etag = response.header("ETag"),
                            lastModified = response.header("Last-Modified"),
                            error = null
                        )
                    )
                }
            }
        }
        dao.get(source.id)?.ruleCount?.toLong() ?: 0L
    }.recoverCatching { error ->
        dao.update(
            source.copy(error = error.message?.take(200) ?: "Update failed")
        )
        throw error
    }

    private companion object {
        const val BUNDLED_ASSET = "adblock_hosts.txt"
        const val MAX_LIST_BYTES = 8 * 1024 * 1024
    }
}

/** Filter lists subscribed on a fresh install. */
object DefaultFilterSources {

    const val BUNDLED_TITLE = "w4ndmr bundled hosts"
    const val BUNDLED_URL = "asset://adblock_hosts.txt"

    data class Default(val title: String, val url: String)

    val all: List<Default> = listOf(
        Default("EasyList", "https://easylist.to/easylist/easylist.txt"),
        Default("EasyPrivacy", "https://easylist.to/easylist/easyprivacy.txt"),
        Default(
            "uBlock Origin filters",
            "https://raw.githubusercontent.com/uBlockOrigin/uAssets/master/filters/filters.txt"
        ),
        Default(
            "uBlock Origin unbreak",
            "https://raw.githubusercontent.com/uBlockOrigin/uAssets/master/filters/unbreak.txt"
        ),
        Default(
            "AdGuard base",
            "https://filters.adtidy.org/extension/ublock/filters/2_without_easylist.txt"
        ),
        Default(
            "Peter Lowe ad servers",
            "https://pgl.yoyo.org/adservers/serverlist.php?hostformat=adblockplus&showintro=0&mimetype=plaintext"
        ),
        Default("Fanboy annoyances", "https://secure.fanboy.co.nz/fanboy-annoyance.txt")
    )
}
