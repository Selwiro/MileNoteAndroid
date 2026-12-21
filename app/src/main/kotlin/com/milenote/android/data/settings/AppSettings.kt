package com.milenote.android.data.settings

/** 深浅色偏好。 */
enum class DarkMode { SYSTEM, LIGHT, DARK }

/**
 * 全局设置（DataStore 持久化；不进账本备份）。
 * 皮肤跟随 Web 口径存在账本 `garage.theme` 里，不在这里。
 */
data class AppSettings(
    val darkMode: DarkMode = DarkMode.SYSTEM,
    /** WebDAV 自动同步：应用打开期间同步（前台，退出即结束）。 */
    val webDavAutoSync: Boolean = false,
    /** 界面语言：跟随系统 / 中文 / English。 */
    val language: com.milenote.android.i18n.AppLanguage = com.milenote.android.i18n.AppLanguage.SYSTEM,
    /** 货币显示单位；`null` = 跟随界面语言（中文元 / 英文美元）。只影响显示，不做汇率换算。 */
    val currency: com.milenote.android.i18n.CurrencyUnit? = null,
    /** 里程显示单位，默认公里。只影响显示，不改写数值。 */
    val distanceUnit: com.milenote.android.i18n.DistanceUnit = com.milenote.android.i18n.DistanceUnit.KM,
    /** 油量显示单位，默认升。只影响显示，不改写数值。 */
    val volumeUnit: com.milenote.android.i18n.VolumeUnit = com.milenote.android.i18n.VolumeUnit.LITER,
    /**
     * 最近一次 JSON 完整备份成功写出的时刻（epoch millis）；`null` = 尚未导出备份。
     * 只存在本机设置里，**不进账本备份**、不参与 WebDAV 同步。
     */
    val lastBackupAt: Long? = null,
    /**
     * 固定目录备份（F4）：用户选过的 SAF 目录树 Uri；`null` = 还没选。
     *
     * 只是本机设置，不进账本、不参与同步；授权由 `takePersistableUriPermission` 持久化，
     * 失效时清空并让用户重选。
     */
    val backupFolderUri: String? = null,
    /**
     * 备份实际写入的子目录名（默认目录走 `milenote`）；`null` = 直接写授权目录本身。
     * 只存名字、不存子目录 Uri：重启后父目录授权仍然有效，子目录每次按名字解析。
     */
    val backupFolderSubdir: String? = null,
    /** 固定目录备份保留份数（默认 7；只清理本应用命名规则的文件）。 */
    val backupKeepCount: Int = com.milenote.android.domain.backup.BACKUP_FILE_KEEP_DEFAULT,
    /**
     * 总览页的年度回顾季节入口：用户手动收起的年份。
     *
     * 只存本机设置（不进账本、不参与同步）；下一个回顾年度会重新出现。
     */
    val annualReviewDismissedYear: Int? = null,
)
