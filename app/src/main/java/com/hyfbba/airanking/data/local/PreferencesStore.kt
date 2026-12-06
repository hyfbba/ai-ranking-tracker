package com.hyfbba.airanking.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/**
 * 全部用户设置 + 收藏，对应 DataStore Preferences。
 * 单例进程内使用；无后台服务、无自启。
 */
class PreferencesStore(private val context: Context) {

    companion object {
        val KEY_FAVORITES = stringSetPreferencesKey("favorites")
        val KEY_COMPARE = stringSetPreferencesKey("compare_keys")
        val KEY_ACCENT = stringPreferencesKey("accent")
        val KEY_THEME = stringPreferencesKey("theme_mode")
        val KEY_LANGUAGE = stringPreferencesKey("language")
        val KEY_SMOOTH = stringPreferencesKey("smooth_mode")
        val KEY_HAPTICS = booleanPreferencesKey("haptics_enabled")
        val KEY_ALERT_THRESHOLD = intPreferencesKey("alert_threshold")
        val KEY_RETENTION_DAYS = intPreferencesKey("retention_days")
        val KEY_AUTO_REFRESH = booleanPreferencesKey("auto_refresh")
        val KEY_NOTIFY = booleanPreferencesKey("notify_enabled")
        val KEY_UPDATE_CHECK = booleanPreferencesKey("update_check_auto")
        val KEY_LAST_DIGEST = stringPreferencesKey("last_digest_date")
    }

    val favorites: Flow<Set<String>> =
        context.dataStore.data.map { it[KEY_FAVORITES] ?: emptySet() }

    val compareKeys: Flow<Set<String>> =
        context.dataStore.data.map { it[KEY_COMPARE] ?: emptySet() }

    val accent: Flow<String> =
        context.dataStore.data.map { it[KEY_ACCENT] ?: "blue" }

    /** system / dark / light */
    val themeMode: Flow<String> =
        context.dataStore.data.map { it[KEY_THEME] ?: "system" }

    /** system / zh / en（默认中文优先：系统非英文时默认中文） */
    val language: Flow<String> =
        context.dataStore.data.map { it[KEY_LANGUAGE] ?: "system" }

    /** auto / on / off */
    val smoothMode: Flow<String> =
        context.dataStore.data.map { it[KEY_SMOOTH] ?: "auto" }

    val hapticsEnabled: Flow<Boolean> =
        context.dataStore.data.map { it[KEY_HAPTICS] ?: true }

    /** 跌出前 N 名提醒，3 / 5 / 10，默认 10 */
    val alertThreshold: Flow<Int> =
        context.dataStore.data.map { it[KEY_ALERT_THRESHOLD] ?: 10 }

    /** 快照保留天数，30 / 90 / 180，默认 90 */
    val retentionDays: Flow<Int> =
        context.dataStore.data.map { it[KEY_RETENTION_DAYS] ?: 90 }

    val autoRefresh: Flow<Boolean> =
        context.dataStore.data.map { it[KEY_AUTO_REFRESH] ?: false }

    val notifyEnabled: Flow<Boolean> =
        context.dataStore.data.map { it[KEY_NOTIFY] ?: true }

    val updateCheckAuto: Flow<Boolean> =
        context.dataStore.data.map { it[KEY_UPDATE_CHECK] ?: true }

    suspend fun setFavorites(keys: Set<String>) {
        context.dataStore.edit { it[KEY_FAVORITES] = keys }
    }

    suspend fun setCompareKeys(keys: Set<String>) {
        context.dataStore.edit { it[KEY_COMPARE] = keys }
    }

    suspend fun setAccent(value: String) {
        context.dataStore.edit { it[KEY_ACCENT] = value }
    }

    suspend fun setThemeMode(value: String) {
        context.dataStore.edit { it[KEY_THEME] = value }
    }

    suspend fun setLanguage(value: String) {
        context.dataStore.edit { it[KEY_LANGUAGE] = value }
    }

    suspend fun setSmoothMode(value: String) {
        context.dataStore.edit { it[KEY_SMOOTH] = value }
    }

    suspend fun setHapticsEnabled(value: Boolean) {
        context.dataStore.edit { it[KEY_HAPTICS] = value }
    }

    suspend fun setAlertThreshold(value: Int) {
        context.dataStore.edit { it[KEY_ALERT_THRESHOLD] = value }
    }

    suspend fun setRetentionDays(value: Int) {
        context.dataStore.edit { it[KEY_RETENTION_DAYS] = value }
    }

    suspend fun setAutoRefresh(value: Boolean) {
        context.dataStore.edit { it[KEY_AUTO_REFRESH] = value }
    }

    suspend fun setNotifyEnabled(value: Boolean) {
        context.dataStore.edit { it[KEY_NOTIFY] = value }
    }

    suspend fun setUpdateCheckAuto(value: Boolean) {
        context.dataStore.edit { it[KEY_UPDATE_CHECK] = value }
    }

    suspend fun setLastDigestDate(value: String) {
        context.dataStore.edit { it[KEY_LAST_DIGEST] = value }
    }
}
