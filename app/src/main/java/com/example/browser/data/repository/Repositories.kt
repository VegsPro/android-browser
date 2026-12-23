package com.example.browser.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.browser.data.local.BookmarkDao
import com.example.browser.data.local.BookmarkEntity
import com.example.browser.data.local.HistoryDao
import com.example.browser.data.local.HistoryEntity
import com.example.browser.data.local.TabDao
import com.example.browser.data.local.TabEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class HistoryRepository @Inject constructor(private val dao: HistoryDao) {
    fun getAll(): Flow<List<HistoryEntity>> = dao.getAll()
    fun search(query: String): Flow<List<HistoryEntity>> = dao.search(query)
    suspend fun add(url: String, title: String, favicon: String? = null) {
        dao.insert(HistoryEntity(url = url, title = title, faviconUrl = favicon))
    }
    suspend fun delete(id: Long) = dao.delete(id)
    suspend fun clear() = dao.clearAll()
}

class BookmarkRepository @Inject constructor(private val dao: BookmarkDao) {
    fun getAll(): Flow<List<BookmarkEntity>> = dao.getAll()
    fun getByFolder(folder: String): Flow<List<BookmarkEntity>> = dao.getByFolder(folder)
    suspend fun add(url: String, title: String, favicon: String? = null, folder: String = "default") {
        dao.insert(BookmarkEntity(url = url, title = title, faviconUrl = favicon, folder = folder))
    }
    suspend fun delete(item: BookmarkEntity) = dao.delete(item)
    suspend fun isBookmarked(url: String): Boolean = dao.isBookmarked(url)
}

class TabRepository @Inject constructor(private val dao: TabDao) {
    fun getAll(): Flow<List<TabEntity>> = dao.getAll()
    fun getNormal(): Flow<List<TabEntity>> = dao.getNormalTabs()
    fun getIncognito(): Flow<List<TabEntity>> = dao.getIncognitoTabs()
    suspend fun save(tab: TabEntity) = dao.insert(tab)
    suspend fun update(tab: TabEntity) = dao.update(tab)
    suspend fun delete(id: String) = dao.delete(id)
    suspend fun clearIncognito() = dao.clearIncognito()
    suspend fun clearAll() = dao.clearAll()
}

class SettingsRepository @Inject constructor(private val context: Context) {
    private val dataStore = context.dataStore

    private val themeKey = stringPreferencesKey("theme_mode")
    private val dynamicColorKey = booleanPreferencesKey("dynamic_color")
    private val searchEngineKey = stringPreferencesKey("search_engine")
    private val adBlockKey = booleanPreferencesKey("ad_block")
    private val jsEnabledKey = booleanPreferencesKey("js_enabled")
    private val dntKey = booleanPreferencesKey("dnt")
    private val siteDarkKey = booleanPreferencesKey("site_dark")
    private val adBlockExtKey = booleanPreferencesKey("ext_adblock")
    private val dntExtKey = booleanPreferencesKey("ext_dnt")
    private val privacyShieldKey = booleanPreferencesKey("privacy_shield")
    private val stripTrackingKey = booleanPreferencesKey("strip_tracking")
    private val thirdPartyCookiesKey = booleanPreferencesKey("third_party_cookies")
    private val webrtcProtectKey = booleanPreferencesKey("webrtc_protect")

    val themeMode: Flow<String> = dataStore.data.map { it[themeKey] ?: "dark" }
    val dynamicColor: Flow<Boolean> = dataStore.data.map { it[dynamicColorKey] ?: false }
    val searchEngine: Flow<String> = dataStore.data.map { it[searchEngineKey] ?: "google" }
    val adBlockEnabled: Flow<Boolean> = dataStore.data.map { it[adBlockKey] ?: true }
    val jsEnabled: Flow<Boolean> = dataStore.data.map { it[jsEnabledKey] ?: true }
    val dntEnabled: Flow<Boolean> = dataStore.data.map { it[dntKey] ?: true }
    val siteDarkEnabled: Flow<Boolean> = dataStore.data.map { it[siteDarkKey] ?: true }
    val extAdBlock: Flow<Boolean> = dataStore.data.map { it[adBlockExtKey] ?: true }
    val extDnt: Flow<Boolean> = dataStore.data.map { it[dntExtKey] ?: true }
    val privacyShield: Flow<Boolean> = dataStore.data.map { it[privacyShieldKey] ?: true }
    val stripTracking: Flow<Boolean> = dataStore.data.map { it[stripTrackingKey] ?: true }
    val thirdPartyCookies: Flow<Boolean> = dataStore.data.map { it[thirdPartyCookiesKey] ?: false }
    val webrtcProtect: Flow<Boolean> = dataStore.data.map { it[webrtcProtectKey] ?: true }

    suspend fun setThemeMode(mode: String) {
        dataStore.edit { it[themeKey] = mode }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        dataStore.edit { it[dynamicColorKey] = enabled }
    }

    suspend fun setSearchEngine(engine: String) {
        dataStore.edit { it[searchEngineKey] = engine }
    }

    suspend fun setAdBlock(enabled: Boolean) {
        dataStore.edit { it[adBlockKey] = enabled }
    }

    suspend fun setJsEnabled(enabled: Boolean) {
        dataStore.edit { it[jsEnabledKey] = enabled }
    }

    suspend fun setDnt(enabled: Boolean) {
        dataStore.edit { it[dntKey] = enabled }
    }
    suspend fun setSiteDark(enabled: Boolean) {
        dataStore.edit { it[siteDarkKey] = enabled }
    }
    suspend fun setExtAdBlock(enabled: Boolean) {
        dataStore.edit { it[adBlockExtKey] = enabled }
        dataStore.edit { it[adBlockKey] = enabled }
    }
    suspend fun setExtDnt(enabled: Boolean) {
        dataStore.edit { it[dntExtKey] = enabled }
        dataStore.edit { it[dntKey] = enabled }
    }
    suspend fun setPrivacyShield(enabled: Boolean) {
        dataStore.edit { it[privacyShieldKey] = enabled }
    }
    suspend fun setStripTracking(enabled: Boolean) {
        dataStore.edit { it[stripTrackingKey] = enabled }
    }
    suspend fun setThirdPartyCookies(enabled: Boolean) {
        dataStore.edit { it[thirdPartyCookiesKey] = enabled }
    }
    suspend fun setWebrtcProtect(enabled: Boolean) {
        dataStore.edit { it[webrtcProtectKey] = enabled }
    }
}
