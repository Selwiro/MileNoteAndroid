package com.milenote.android.data.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "milenote-settings")

/** 轻量键值设置存储（深浅色/WebDAV 自动同步）。 */
class SettingsRepository(private val context: Context) {

    private object Keys {
        val darkMode = stringPreferencesKey("dark_mode")
        val webDavAutoSync = booleanPreferencesKey("webdav_auto_sync")
        val language = stringPreferencesKey("language")
        val currency = stringPreferencesKey("currency")
        val distanceUnit = stringPreferencesKey("distance_unit")
        val volumeUnit = stringPreferencesKey("volume_unit")
        val lastBackupAt = longPreferencesKey("last_backup_at")
        val backupFolderUri = stringPreferencesKey("backup_folder_uri")
        val backupFolderSubdir = stringPreferencesKey("backup_folder_subdir")
        val backupKeepCount = intPreferencesKey("backup_keep_count")
        val annualReviewDismissedYear = intPreferencesKey("annual_review_dismissed_year")
    }

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            darkMode = prefs[Keys.darkMode]?.let { name -> DarkMode.entries.firstOrNull { it.name == name } }
                ?: DarkMode.SYSTEM,
            webDavAutoSync = prefs[Keys.webDavAutoSync] ?: false,
            language = prefs[Keys.language]
                ?.let { name -> com.milenote.android.i18n.AppLanguage.entries.firstOrNull { it.name == name } }
                ?: com.milenote.android.i18n.AppLanguage.SYSTEM,
            currency = prefs[Keys.currency]
                ?.let { name -> com.milenote.android.i18n.CurrencyUnit.entries.firstOrNull { it.name == name } },
            distanceUnit = prefs[Keys.distanceUnit]
                ?.let { name -> com.milenote.android.i18n.DistanceUnit.entries.firstOrNull { it.name == name } }
                ?: com.milenote.android.i18n.DistanceUnit.KM,
            volumeUnit = prefs[Keys.volumeUnit]
                ?.let { name -> com.milenote.android.i18n.VolumeUnit.entries.firstOrNull { it.name == name } }
                ?: com.milenote.android.i18n.VolumeUnit.LITER,
            lastBackupAt = prefs[Keys.lastBackupAt],
            backupFolderUri = prefs[Keys.backupFolderUri],
            backupFolderSubdir = prefs[Keys.backupFolderSubdir],
            backupKeepCount = prefs[Keys.backupKeepCount]
                ?: com.milenote.android.domain.backup.BACKUP_FILE_KEEP_DEFAULT,
            annualReviewDismissedYear = prefs[Keys.annualReviewDismissedYear],
        )
    }

    suspend fun setDarkMode(mode: DarkMode) = edit { it[Keys.darkMode] = mode.name }

    suspend fun setWebDavAutoSync(enabled: Boolean) = edit { it[Keys.webDavAutoSync] = enabled }

    suspend fun setLanguage(language: com.milenote.android.i18n.AppLanguage) =
        edit { it[Keys.language] = language.name }

    /** 货币单位；null 表示跟随界面语言（中文元 / 英文美元）。 */
    suspend fun setCurrency(currency: com.milenote.android.i18n.CurrencyUnit?) = edit { prefs ->
        if (currency == null) prefs.remove(Keys.currency) else prefs[Keys.currency] = currency.name
    }

    suspend fun setDistanceUnit(unit: com.milenote.android.i18n.DistanceUnit) =
        edit { it[Keys.distanceUnit] = unit.name }

    suspend fun setVolumeUnit(unit: com.milenote.android.i18n.VolumeUnit) =
        edit { it[Keys.volumeUnit] = unit.name }

    /** 记录最近一次 JSON 完整备份写出成功的时刻（epoch millis）。 */
    suspend fun setLastBackupAt(epochMillis: Long) = edit { it[Keys.lastBackupAt] = epochMillis }

    /**
     * 固定目录备份：保存 / 清空用户选过的 SAF 目录树 Uri。
     *
     * [subdir] 非空表示真正写的是该目录下的同名子目录（默认流程 `Documents/milenote`）；
     * 清空目录时一并清空。
     */
    suspend fun setBackupFolder(uri: String?, subdir: String? = null) = edit { prefs ->
        if (uri == null) {
            prefs.remove(Keys.backupFolderUri)
            prefs.remove(Keys.backupFolderSubdir)
        } else {
            prefs[Keys.backupFolderUri] = uri
            if (subdir.isNullOrBlank()) prefs.remove(Keys.backupFolderSubdir) else prefs[Keys.backupFolderSubdir] = subdir
        }
    }

    /** 固定目录备份：保留份数（至少 1）。 */
    suspend fun setBackupKeepCount(count: Int) =
        edit { it[Keys.backupKeepCount] = count.coerceAtLeast(1) }

    /** 总览页年度回顾季节入口：记住用户收起的回顾年份。 */
    suspend fun setAnnualReviewDismissedYear(year: Int) =
        edit { it[Keys.annualReviewDismissedYear] = year }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.settingsDataStore.edit { prefs -> block(prefs) }
    }
}
