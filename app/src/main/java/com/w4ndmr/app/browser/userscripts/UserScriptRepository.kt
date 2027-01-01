package com.w4ndmr.app.browser.userscripts

import com.w4ndmr.app.data.db.UserScript
import com.w4ndmr.app.data.db.UserScriptDao
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray

/** Stores user scripts and decides which of them run on a page. */
class UserScriptRepository(private val dao: UserScriptDao) {

    fun observe(): Flow<List<UserScript>> = dao.observeAll()

    suspend fun all(): List<UserScript> = dao.all()

    suspend fun add(source: String): Result<Long> {
        val parsed = UserScriptParser.parse(source)
            ?: return Result.failure(
                IllegalArgumentException("Missing ==UserScript== header, @match, or code")
            )
        val id = dao.insert(
            UserScript(
                name = parsed.name,
                namespace = parsed.namespace,
                version = parsed.version,
                description = parsed.description,
                matches = parsed.matchesJson(),
                excludeMatches = parsed.excludesJson(),
                runAt = parsed.runAt,
                code = parsed.code
            )
        )
        return Result.success(id)
    }

    suspend fun setEnabled(id: Long, enabled: Boolean) {
        val script = dao.get(id) ?: return
        dao.update(script.copy(enabled = enabled))
    }

    suspend fun delete(id: Long) = dao.deleteById(id)

    companion object {
        /** Scripts whose `@match` patterns cover [url]. */
        fun scriptsFor(scripts: List<UserScript>, url: String): List<UserScript> = scripts.filter { script ->
            script.enabled && UserScriptMatcher.matchesAny(
                patterns = decode(script.matches),
                excludes = decode(script.excludeMatches),
                url = url
            )
        }

        private fun decode(json: String): List<String> = runCatching {
            val array = JSONArray(json)
            (0 until array.length()).map { array.optString(it) }
        }.getOrDefault(emptyList())
    }
}
