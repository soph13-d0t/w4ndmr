package com.w4ndmr.app.browser

import com.w4ndmr.app.data.db.SiteSetting
import com.w4ndmr.app.data.db.SiteSettingDao
import kotlinx.coroutines.flow.Flow

class SiteSettingsRepository(private val dao: SiteSettingDao) {

    val settings: Flow<List<SiteSetting>> = dao.observeAll()

    suspend fun upsert(setting: SiteSetting) {
        if (setting.hasOverride) dao.upsert(setting) else dao.delete(setting.host)
    }

    suspend fun delete(host: String) {
        dao.delete(host)
    }

    suspend fun clear() {
        dao.clear()
    }
}
