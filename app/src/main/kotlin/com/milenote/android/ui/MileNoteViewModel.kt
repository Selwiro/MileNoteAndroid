package com.milenote.android.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.milenote.android.AppContainer
import com.milenote.android.data.garage.GarageRepository
import com.milenote.android.data.garage.SaveResult
import com.milenote.android.data.settings.AppSettings
import com.milenote.android.data.settings.DarkMode
import com.milenote.android.data.share.SharedImport
import com.milenote.android.data.garage.RestoreSummary
import com.milenote.android.data.garage.restoreSummaryMessage
import com.milenote.android.data.settings.SettingsRepository
import com.milenote.android.data.webdav.Plan
import com.milenote.android.data.webdav.AutoSyncOutcome
import com.milenote.android.data.webdav.SyncMessages
import com.milenote.android.data.webdav.RemoteLedger
import com.milenote.android.data.webdav.WebDavAutoSyncEngine
import com.milenote.android.data.webdav.WebDavFetchResult
import com.milenote.android.data.webdav.WebDavProblem
import com.milenote.android.data.webdav.WebDavRemoteMeta
import com.milenote.android.data.webdav.WebDavFailureCategory
import com.milenote.android.data.webdav.WebDavProblemKind
import com.milenote.android.data.webdav.classifyWebDavFailure
import com.milenote.android.data.webdav.WebDavRepository
import com.milenote.android.platform.webdav.WebDavPreconditionFailedException
import com.milenote.android.i18n.DataLabels
import com.milenote.android.i18n.Units
import com.milenote.android.i18n.tr
import com.milenote.android.domain.backup.BackupCodec
import com.milenote.android.domain.backup.ImageGuard
import com.milenote.android.domain.backup.ImportUndo
import com.milenote.android.domain.backup.ImportUndoResult
import com.milenote.android.domain.backup.SyncMerge
import com.milenote.android.domain.backup.buildImportUndo
import com.milenote.android.domain.backup.LedgerCrypto
import com.milenote.android.domain.calc.Categories
import com.milenote.android.domain.calc.CategoryConfig
import com.milenote.android.domain.calc.Dates
import com.milenote.android.domain.calc.applyServicePlan
import com.milenote.android.domain.calc.completeService
import com.milenote.android.domain.calc.restoreServiceRemindersAfterRecordDelete
import com.milenote.android.domain.calc.currentKm
import com.milenote.android.domain.calc.defaultServicePlan
import com.milenote.android.domain.calc.defaultServiceReminders
import com.milenote.android.domain.calc.syncServiceHistory
import com.milenote.android.domain.model.Garage
import com.milenote.android.domain.model.EnergyProfile
import com.milenote.android.domain.model.Ledger
import com.milenote.android.domain.model.POWERTRAIN_EV
import com.milenote.android.domain.model.POWERTRAIN_FUEL
import com.milenote.android.domain.model.POWERTRAIN_PHEV
import com.milenote.android.domain.model.PlanEntry
import com.milenote.android.domain.model.Record
import com.milenote.android.domain.model.Reminder
import com.milenote.android.domain.model.Vehicle
import com.milenote.android.domain.model.blankLedger
import com.milenote.android.domain.model.energyProfile
import com.milenote.android.domain.model.isEv
import com.milenote.android.domain.model.powertrainKey
import com.milenote.android.domain.calc.Ids
import com.milenote.android.domain.format.Format
import com.milenote.android.domain.calc.applyCategoryToRecords
import com.milenote.android.domain.calc.categoryChangeRejects
import com.milenote.android.domain.calc.completeImportedServices
import com.milenote.android.domain.calc.duplicateOf
import com.milenote.android.domain.calc.manualDuplicateOf
import com.milenote.android.domain.calc.mergeFuelBatch
import com.milenote.android.domain.calc.mergeImported
import com.milenote.android.domain.calc.removeRecords
import com.milenote.android.domain.calc.removeDuplicateRecords
import com.milenote.android.domain.calc.repairReminders
import com.milenote.android.domain.calc.markFuelCounted
import com.milenote.android.domain.calc.adoptCurrentMileage
import com.milenote.android.domain.calc.dataHealth
import com.milenote.android.domain.calc.HealthFix
import com.milenote.android.domain.calc.HealthIssue
import com.milenote.android.domain.calc.restoreRemovedRecords
import com.milenote.android.domain.calc.DeletedRecords
import com.milenote.android.domain.import.ImportItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** 记一笔/编辑记录的目标。 */
data class EditorTarget(
    val record: Record? = null,
    val category: String = "油费",
    val serviceReminderId: String? = null,
    /** 打开编辑器后是否直接进入识票（快捷方式「油费识别」）。 */
    val startOcr: Boolean = false,
)

/** 删除保养记录时询问是否恢复其完成的提醒。 */
data class PendingRecordDelete(
    val record: Record,
    /** 该记录完成的提醒标题。 */
    val reminderTitles: List<String>,
    /** 删除完成后的回调（多选页用来退出多选）；取消时不调用。 */
    val onDeleted: (() -> Unit)? = null,
)

/**
 * 可撤销的一次删除（底部提示的「撤销」）。
 *
 * [message] 与提示文案绑定：只有当前提示确实来自这次删除时才显示「撤销」，
 * 避免期间别的提示（如自动同步失败）被误挂上撤销动作。
 */
data class DeleteUndo(
    val message: String,
    /** 删除发生在哪辆车：期间切换车辆后不再把记录插回另一辆车。 */
    val carId: String,
    val deleted: DeletedRecords,
    /** 体检「删重复」的撤销：原样插回（两条完全相同的重复都要回来），不按 id 去重。 */
    val allowDuplicateIds: Boolean = false,
)

/**
 * 删除车辆的二次确认说明（B35）。
 *
 * 车辆编辑弹窗内的确认框（先确认再关编辑器）与 [MileNoteViewModel.deleteVehicle] 的全局确认框
 * 共用同一句，避免只改一处导致两处文案走岔。
 */
internal fun vehicleDeleteMessage(name: String): String = tr(
    "将删除「%s」及其全部费用、提醒与保养记录。建议先导出完整备份。",
    "This deletes \"%s\" and all its expenses, reminders and service records. Export a full backup first.",
    name,
)

/** 通用确认弹层。 */
data class PendingConfirm(
    val title: String,
    val message: String,
    val confirmLabel: String = tr("确定", "OK"),
    val destructive: Boolean = false,
    val requireText: String? = null,
    val action: () -> Unit,
)

/** WebDAV 同步模式。 */
enum class WebDavDownloadMode { MERGE, REPLACE }

/** WebDAV 冲突处理方式。 */
enum class WebDavConflictChoice { KEEP_LOCAL, KEEP_REMOTE, MERGE }

/**
 * WebDAV 冲突：两边都有改动且无法自动裁决（同一条记录两边都改、时间戳相同）。
 *
 * 正常情况下自动同步会自己做记录级三向合并，不会弹这个弹层；这里只留给「真冲突」。
 *
 * @property detail 面向用户的说明（哪条记录需确认，来自 [SyncMessages.conflict]）。
 */
data class WebDavConflict(
    val localChanged: Boolean,
    val remoteChanged: Boolean,
    val detail: String? = null,
)

/** 需要用户输入加密密码的待办动作（解密成功后重跑）。 */
enum class PendingWebDavAction { DOWNLOAD_REPLACE, DOWNLOAD_MERGE, SYNC, MERGE_CONFLICT }

/** 远端账本已加密、需要用户输入密码的弹层状态。 */
data class WebDavDecryptPrompt(
    val pending: PendingWebDavAction,
    /** 弹层内错误（密码错误等）；null 表示无错误。 */
    val error: String? = null,
)

/** WebDAV 同步页状态（VM 维护）。 */
data class WebDavUiState(
    val configured: Boolean = false,
    val fileUrl: String = "",
    val username: String = "",
    val allowHttp: Boolean = false,
    val hasPassword: Boolean = false,
    /** 是否已保存账本加密密码（= 加密上传已开启）。 */
    val hasEncryptionPassword: Boolean = false,
    /** 上次读到的远端格式：null=未知，false=明文，true=加密。 */
    val remoteEncrypted: Boolean? = null,
    /** 远端加密但本机没有密码时的密码输入弹层；null 表示无。 */
    val decryptPrompt: WebDavDecryptPrompt? = null,
    val lastSyncAt: Long? = null,
    /**
     * 最近一次「测试连接」的结果（1.0 UX 走查 #10）。
     *
     * null = 还没测过；true = 连上了；false = 测试失败。以前失败后「我的」仍显示
     * 「同步已开启」，用户以为已经备份好了。
     */
    val connectionVerified: Boolean? = null,
    val lastResult: String? = null,
    val remoteExists: Boolean? = null,
    val remoteSize: Long? = null,
    val busy: Boolean = false,
    val error: String? = null,
    val conflict: WebDavConflict? = null,
    /** 是否开启自动同步（仅应用打开期间：打开时一次 + 本地修改后防抖）。 */
    val autoSyncEnabled: Boolean = false,
    /** 最近一次自动同步时间。 */
    val lastAutoSyncAt: Long? = null,
    /** 最近一次自动同步结果。 */
    val lastAutoSyncResult: String? = null,
    /**
     * 最近一次同步异常（跨会话持久化，正常时为 null）。
     *
     * 「我的 → 数据概览」状态行据此显示「同步失败 / 同步冲突 / 同步需密码」并转警告色，
     * 详情（完整说明）在 WebDAV 同步页。
     */
    val problem: WebDavProblem? = null,
)

/** 最近一次被隔离的损坏账本文件（设置页「导出原始账本」用）。 */
data class QuarantinedRaw(
    val name: String,
    val savedAtMillis: Long,
)

/** 仓库加载状态快照（四条 Flow 合并成一次更新，避免中间态闪烁）。 */
private data class LoadSnapshot(
    val garage: Garage?,
    val demo: Boolean,
    val loadError: String?,
    val blocked: Boolean,
    val writeError: String?,
)

/** 一次导入实际写入的结果（供导入向导展示真实数字）。 */
data class ImportWriteResult(
    val added: Int,
    val merged: Int,
    val skipped: Int,
    val overwritten: Int,
    val completedServices: Int,
    /**
     * 本次导入的逆操作参数（结果页「撤销本次导入」用它只反做这次改动）。
     *
     * 以前这里放的是导入前整库快照，撤销 = 整库回滚，会把导入后同步下来的远端记录一起抹掉。
     */
    val undo: ImportUndo? = null,
)

/** 全局 UI 状态。 */
data class UiState(
    val garage: Garage? = null,
    val demo: Boolean = false,
    val loadError: String? = null,
    /** 读取失败且原始文件无法隔离：本次会话停止落盘（总览显示「已暂停保存」）。 */
    val persistenceBlocked: Boolean = false,
    /**
     * 最近一次写盘失败的原因；非空表示内存里的修改没有落盘。
     *
     * 与 [persistenceBlocked] 的区别：这里是「尝试写了但失败」（磁盘满 / 只读），
     * 前者是「主动不写」；两者都必须让用户看见，不能提示「已保存」。
     */
    val saveError: String? = null,
    val editor: EditorTarget? = null,
    /** 正在写入当前这条记录：保存按钮显示「保存中」并暂时禁用，防连点重复写库。 */
    val savingRecord: Boolean = false,
    /** 编辑器内的保存失败原因（如本地数据尚未加载）；成功或关闭时清空。 */
    val editorError: String? = null,
    val vehicleSwitcher: Boolean = false,
    val confirm: PendingConfirm? = null,
    val recordDelete: PendingRecordDelete? = null,
    /** 最近一次删除的撤销数据；非空且 [message] 匹配时底部提示显示「撤销」。 */
    val deleteUndo: DeleteUndo? = null,
    val message: String? = null,
    val showVehicleEditor: Boolean = false,
    val vehicleEditorId: String? = null,
    val showServicePlanEditor: Boolean = false,
    val showImporter: Boolean = false,
    val sharedImport: SharedImport? = null,
    val webDav: WebDavUiState = WebDavUiState(),
    /** 列表页筛选：页面 key（[ListFilterPages]）→ 条件；切车 / 进出演示账本时清空。 */
    val listFilters: Map<String, ListFilterState> = emptyMap(),
    /**
     * 一次性筛选：报告「费用构成」下钻时给费用明细的临时条件（1.0 UX 走查 #8）。
     *
     * 以前直接写进 [listFilters]，于是从总览再打开费用明细时还挂着报告那次的时间 + 分类筛选。
     * 现在只传一次，明细页消费完就清掉，用户自己的筛选不被覆盖。
     */
    val pendingRecordsFilter: ListFilterState? = null,
    /** 最近一次读取失败被隔离的原始账本；仅用于设置页导出入口。 */
    val quarantinedRaw: QuarantinedRaw? = null,
    /** 最近一次整体覆盖（WebDAV 下载 / 还原）前的本地快照；非空时设置页显示回滚入口。 */
    val replaceSnapshot: QuarantinedRaw? = null,
) {
    val activeCar: Ledger? get() = garage?.activeCar
    val vehicle: Vehicle? get() = activeCar?.vehicle
}

/** 主 ViewModel：所有写操作经仓库持久化，并复刻 Web 的保存副作用。 */
class MileNoteViewModel(
    private val repository: GarageRepository,
    private val settingsRepository: SettingsRepository,
    private val webDavRepository: WebDavRepository,
    private val webDavAutoSyncEngine: WebDavAutoSyncEngine,
) : ViewModel() {

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    /** 外观等本机设置（皮肤在账本里）。 */
    val settings: StateFlow<AppSettings> = settingsRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = AppSettings(),
    )

    private var autoSyncDebounceJob: Job? = null

    /** 正在跑的那次自动同步；退到后台要能取消它（#13）。 */
    private var autoSyncJob: Job? = null

    /** 退避到期后的重试作业（#19）。 */
    private var autoSyncRetryJob: Job? = null

    /**
     * 应用是否在前台。
     *
     * [Boolean] 只影响自动同步：仓库 AGENTS.md 规定 WebDAV 只在前台同步，
     * 而以前防抖与在途请求都挂在 `viewModelScope`，退到桌面照样会发 PUT（1.0 审查 #13）。
     */
    private var foreground = false

    /** 上次「回前台」同步的时间，用于 15 秒节流（选图 / 分享面板返回不算一次新的打开）。 */
    private var lastForegroundSyncAt = 0L

    init {
        viewModelScope.launch {
            repository.load()
        }
        viewModelScope.launch {
            combine(
                repository.garage,
                repository.demoMode,
                repository.loadError,
                repository.persistenceBlocked,
                repository.writeError,
            ) { garage, demo, loadError, blocked, writeError ->
                LoadSnapshot(garage, demo, loadError, blocked, writeError)
            }.collect { snapshot ->
                // 覆盖 / 还原 / 导入也可能换掉当前车：列表筛选不跟车走，统一在车变时清空。
                val activeBefore = _state.value.activeCar?.id
                val activeAfter = snapshot.garage?.activeCar?.id
                if (activeBefore != null && activeAfter != activeBefore) clearListFilters()
                _state.value = _state.value.copy(
                    garage = snapshot.garage,
                    demo = snapshot.demo,
                    loadError = snapshot.loadError,
                    persistenceBlocked = snapshot.blocked,
                    saveError = snapshot.writeError,
                )
            }
        }
        viewModelScope.launch {
            combine(webDavRepository.config, webDavRepository.syncState) { config, sync -> config to sync }
                .collect { (config, sync) ->
                    val current = _state.value.webDav
                    _state.value = _state.value.copy(
                        webDav = current.copy(
                            configured = config != null,
                            fileUrl = config?.fileUrl ?: current.fileUrl,
                            username = config?.username ?: current.username,
                            allowHttp = config?.allowHttp ?: current.allowHttp,
                            hasPassword = config?.hasPassword ?: false,
                            hasEncryptionPassword = config?.hasEncryptionPassword ?: false,
                            lastSyncAt = sync.lastSyncAt,
                            lastAutoSyncAt = sync.lastAutoSyncAt,
                            lastAutoSyncResult = sync.lastAutoSyncResult,
                            problem = sync.problem,
                        ),
                    )
                }
        }
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                _state.value = _state.value.copy(
                    webDav = _state.value.webDav.copy(autoSyncEnabled = settings.webDavAutoSync),
                )
            }
        }
        viewModelScope.launch {
            repository.localWrites.collect {
                if (_state.value.demo) return@collect
                // 后台不排队：退到桌面后 2.5 秒的防抖不该再触发一次 PUT（#13）。
                if (!foreground) return@collect
                val enabled = settingsRepository.settings.first().webDavAutoSync
                if (!enabled || !webDavRepository.canSync()) return@collect
                autoSyncDebounceJob?.cancel()
                autoSyncDebounceJob = viewModelScope.launch {
                    delay(2_500)
                    if (foreground) requestAutoSync()
                }
            }
        }
    }

    // ---------- 基础操作 ----------

    /**
     * 由 Activity 的 `repeatOnLifecycle(STARTED)` 驱动：进前台允许自动同步，退到后台取消。
     *
     * 取消的是「已排队 / 正在跑」的自动同步，以及退避重试；手动同步不受影响（用户在页面上点的）。
     */
    fun setForeground(value: Boolean) {
        if (foreground == value) return
        foreground = value
        if (!value) {
            autoSyncDebounceJob?.cancel()
            autoSyncDebounceJob = null
            autoSyncRetryJob?.cancel()
            autoSyncRetryJob = null
            autoSyncJob?.cancel()
            autoSyncJob = null
        } else {
            // 回前台重新开始节流窗口，避免「切回来又切走」被 15 秒窗口吃掉一次同步。
            lastForegroundSyncAt = 0L
        }
    }

    /** 写入指定页面的列表筛选（页面只读写自己的 key）。 */
    fun setListFilter(page: String, filter: ListFilterState) {
        _state.value = _state.value.copy(
            listFilters = _state.value.listFilters + (page to filter),
        )
    }

    /** 报告下钻：把临时筛选交给费用明细页（只生效一次）。 */
    fun requestRecordsFilter(filter: ListFilterState) {
        _state.value = _state.value.copy(pendingRecordsFilter = filter)
    }

    /** 费用明细页消费完一次性筛选（不写进它自己的持久筛选）。 */
    fun consumeRecordsFilter() {
        if (_state.value.pendingRecordsFilter != null) {
            _state.value = _state.value.copy(pendingRecordsFilter = null)
        }
    }

    private fun clearListFilters() {
        if (_state.value.listFilters.isNotEmpty()) {
            _state.value = _state.value.copy(listFilters = emptyMap())
        }
    }

    /**
     * 「已保存」类提示的真实版本。
     *
     * 演示模式 / 本机写入暂停 / 写盘失败时，不能继续提示「已保存」：那会让用户以为
     * 数据已经落盘。这里统一换成「在内存里 / 未写入本机」的说明。
     */
    private fun savedMessage(ok: String): String = when {
        repository.demoMode.value ->
            tr("已保存到演示数据（退出演示后不保留）", "Saved to demo data (not kept after you exit the demo)")
        repository.persistenceBlocked.value ->
            tr(
                "已保存在临时内存：本机写入已暂停，重启后会丢失",
                "Kept in memory only — saving is paused, so this will be lost after a restart",
            )
        repository.writeError.value != null -> repository.writeError.value!!
        else -> ok
    }

    fun selectVehicle(id: String) {
        val name = _state.value.garage?.cars?.firstOrNull { it.id == id }?.vehicle?.name
        val wasActive = _state.value.activeCar?.id == id
        // 切车重置列表筛选：不把 A 车的分类 / 关键词带到 B 车。
        if (!wasActive) clearListFilters()
        viewModelScope.launch {
            repository.update(syncHistory = false) { it.copy(activeId = id) }
            if (name != null && !wasActive) {
                // 车辆列表里「设为当前」是显式动作：切完给一句确认，避免用户不知道当前车变了。
                _state.value = _state.value.copy(
                    message = tr("已切换到「%s」", "Switched to \"%s\"", DataLabels.vehicleName(name)),
                )
            }
        }
    }

    fun consumeMessage() {
        _state.value = _state.value.copy(message = null)
    }

    /** 页面侧的一次性提示（走根级消息条，与保存 / 同步提示同一通道）。 */
    fun notifyMessage(text: String) {
        _state.value = _state.value.copy(message = text)
    }

    /** 系统分享进来的导入内容。 */
    fun setSharedImport(value: SharedImport?) {
        if (value != null && _state.value.demo) {
            _state.value = _state.value.copy(
                message = tr("演示模式下不能导入账单，请先退出演示", "Exit the demo before importing expenses"),
            )
            return
        }
        _state.value = _state.value.copy(sharedImport = value)
    }

    fun consumeSharedImport() {
        _state.value = _state.value.copy(sharedImport = null)
    }

    fun showVehicleSwitcher(show: Boolean) {
        _state.value = _state.value.copy(vehicleSwitcher = show)
    }

    // ---------- 记一笔 / 编辑记录 ----------

    fun openEditor(
        recordId: String? = null,
        category: String = "油费",
        serviceReminderId: String? = null,
        startOcr: Boolean = false,
    ) {
        val record = recordId?.let { id -> _state.value.activeCar?.records?.firstOrNull { it.id == id } }
        // 纯电车辆不支持加油票识别（OCR 解析器只认油票）：快捷方式降级为普通「记一笔」并提示。
        // 分类存储值仍是「油费」，纯电界面上由 DataLabels 显示为「电费」。
        val ocrUnsupported = startOcr && _state.value.activeCar?.isEv == true
        _state.value = _state.value.copy(
            editor = EditorTarget(
                record = record,
                category = category,
                serviceReminderId = serviceReminderId,
                startOcr = startOcr && !ocrUnsupported,
            ),
            savingRecord = false,
            editorError = null,
            message = if (ocrUnsupported) {
                tr("纯电车辆不支持加油票识别，已打开记一笔", "Fuel receipt scanning isn't available for EVs — opened a new entry instead.")
            } else {
                _state.value.message
            },
        )
    }

    fun closeEditor() {
        _state.value = _state.value.copy(
            editor = null,
            savingRecord = false,
            editorError = null,
        )
    }

    /**
     * 保存一条记录。
     *
     * @param onSaved 真正写入成功后的回调（编辑器用它清掉草稿：撤掉草稿的时机不能早于写盘，
     *   否则写失败 / 重复确认取消期间进程被杀，这次输入就丢了）。
     */
    fun saveRecord(record: Record, onSaved: (() -> Unit)? = null) {
        val active = _state.value.activeCar
        // 手动记账疑似重复提醒：仅新增记录、且同日同分类同金额时确认一次。
        val isNew = active?.records?.none { it.id == record.id } ?: true
        val duplicate = active?.takeIf { isNew }?.let { manualDuplicateOf(it.records, record) }
        if (duplicate != null) {
            val profile = active.vehicle.energyProfile
            val label = DataLabels.categoryFor(active, duplicate.category, profile)
            // 只给「日期 · 分类 · 金额」时用户没法判断是同一天两笔正常支出还是真重复；
            // 带上地点 / 里程 / 备注，让这次确认有信息量。
            val details = listOfNotNull(
                duplicate.location?.takeIf { it.isNotBlank() }
                    ?.let { tr("地点：%s", "Location: %s", it) },
                duplicate.odometer?.let { tr("里程：%s", "Odometer: %s", Format.km(it)) },
                duplicate.note?.takeIf { it.isNotBlank() }
                    ?.let { tr("备注：%s", "Note: %s", it.take(60)) },
            ).joinToString("\n")
            val tail = if (details.isEmpty()) {
                tr("仍要保存吗？", "Save anyway?")
            } else {
                tr("已有那条记录：\n%s\n仍要保存吗？", "Existing entry:\n%s\nSave anyway?", details)
            }
            confirm(
                PendingConfirm(
                    title = tr("可能重复的记录", "Possible duplicate entry"),
                    message = tr(
                        "同一天已经有一条相同分类和金额的记录：%s · %s · %s。%s",
                        "There is already an entry with the same date, category and amount: %s · %s · %s. %s",
                        Dates.displayDots(duplicate.date),
                        label,
                        "${Units.currencySymbol}${Format.money(duplicate.amount)}",
                        tail,
                    ),
                    confirmLabel = tr("仍要保存", "Save anyway"),
                    action = { persistRecord(record, onSaved) },
                ),
            )
            return
        }
        _state.value = _state.value.copy(editorError = null)
        persistRecord(record, onSaved)
    }

    private fun persistRecord(record: Record, onSaved: (() -> Unit)? = null) {
        // 能源费分类显示名随能量档位：纯电「电费」、插混「能源」；燃油车保持原提示文案不变。
        val active = _state.value.activeCar
        val profile = active?.vehicle?.energyProfile ?: EnergyProfile.FUEL_ONLY
        // 分类显示名优先用本车改名（只影响显示，账本存储值不变）。
        val categoryLabel = active?.let { DataLabels.categoryFor(it, record.category, profile) }
            ?: DataLabels.category(record.category, profile)
        val editing = active?.records?.any { it.id == record.id } == true
        _state.value = _state.value.copy(savingRecord = true, editorError = null)
        viewModelScope.launch {
            val result = repository.save(syncHistory = true) { garage ->
                updateActive(garage) { ledger ->
                    val exists = ledger.records.any { it.id == record.id }
                    val records = if (exists) {
                        ledger.records.map { if (it.id == record.id) record else it }
                    } else {
                        ledger.records + record
                    }
                    ledger.copy(records = records)
                }
            }
            val saved = when {
                editing && profile != EnergyProfile.FUEL_ONLY -> tr("已更新 · %s", "Updated · %s", categoryLabel)
                editing -> tr("已更新", "Updated")
                profile != EnergyProfile.FUEL_ONLY -> tr("已保存 · %s", "Saved · %s", categoryLabel)
                else -> tr("已保存", "Saved")
            }
            // #8：只有真的写进本机才关页面、清草稿。写盘失败（或校验不通过）时保持编辑器与草稿：
            // 以前 update() 写失败仍返回内存账本，界面当成保存成功直接关掉，退出进程就白填了。
            val failure = (result as? SaveResult.Failed)?.message
            val current = _state.value
            _state.value = current.copy(
                editor = if (failure != null) current.editor else null,
                savingRecord = false,
                editorError = failure,
                message = failure ?: savedMessage(saved),
            )
            if (failure == null) onSaved?.invoke()
        }
    }

    /**
     * 删除记录（单条或批量）。
     *
     * - 单条、且该记录完成过保养提醒 → 弹窗询问是否恢复提醒（原有行为）；
     * - 单条、无关联提醒 → 直接删除，底部提示可撤销；
     * - 多条 → 先确认（有完成提醒会一并恢复），再删除，底部提示可撤销。
     */
    fun deleteRecords(records: List<Record>, onDeleted: (() -> Unit)? = null) {
        val active = _state.value.activeCar ?: return
        val ids = records.map { it.id }.toSet()
        val existing = active.records.filter { it.id in ids }
        if (existing.isEmpty()) return
        val linkedReminders = active.reminders.filter { it.done == true && it.recordId in ids }
        val reminderTitles = linkedReminders.map { it.title }.distinct()
        val linkedRecordCount = existing.count { record -> linkedReminders.any { it.recordId == record.id } }
        when {
            existing.size == 1 && reminderTitles.isNotEmpty() -> {
                _state.value = _state.value.copy(
                    recordDelete = PendingRecordDelete(
                        record = existing.first(),
                        reminderTitles = reminderTitles,
                        onDeleted = onDeleted,
                    ),
                )
            }
            existing.size == 1 -> performDelete(existing, restoreReminders = true, onDeleted = onDeleted)
            else -> confirm(
                PendingConfirm(
                    title = tr("删除选中的 %d 条记录？", "Delete %d selected records?", existing.size),
                    message = if (reminderTitles.isNotEmpty()) {
                        tr(
                            "其中 %d 条完成了保养提醒，删除后提醒会恢复为未完成。删除后可在底部提示里撤销。",
                            "%d of them completed service reminders; those reminders will be restored. You can undo from the message below.",
                            linkedRecordCount,
                        )
                    } else {
                        tr(
                            "删除后可在底部提示里点「撤销」找回。",
                            "You can undo this from the message below.",
                        )
                    },
                    confirmLabel = tr("删除", "Delete"),
                    destructive = true,
                ) { performDelete(existing, restoreReminders = true, onDeleted = onDeleted) },
            )
        }
    }

    /** 单条删除入口（编辑页「删除」）仍走这里。 */
    fun deleteRecord(record: Record) = deleteRecords(listOf(record))

    /**
     * 真正执行删除：写库、记下撤销快照、提示可撤销。
     *
     * @param restoreReminders 是否把被删记录完成过的保养提醒恢复为未完成。
     */
    private fun performDelete(
        records: List<Record>,
        restoreReminders: Boolean,
        onDeleted: (() -> Unit)? = null,
    ) {
        val ids = records.map { it.id }.toSet()
        val carId = _state.value.activeCar?.id
        viewModelScope.launch {
            var snapshot: DeletedRecords? = null
            repository.update(syncHistory = true) { garage ->
                updateActive(garage) { ledger ->
                    val removal = removeRecords(ledger, ids, restoreReminders)
                    snapshot = removal.undo
                    removal.ledger
                }
            }
            val deleted = snapshot ?: DeletedRecords()
            if (deleted.isEmpty) {
                _state.value = _state.value.copy(recordDelete = null)
                onDeleted?.invoke()
                return@launch
            }
            val count = deleted.records.size
            val remindersRestored = restoreReminders &&
                deleted.reminders.any { it.reminder.recordId in ids }
            val message = when {
                count == 1 && remindersRestored ->
                    tr("已删除 1 条记录，保养提醒已恢复", "Deleted 1 record — service reminder restored")
                count == 1 -> tr("已删除 1 条记录", "Deleted 1 record")
                remindersRestored ->
                    tr("已删除 %d 条记录，保养提醒已恢复", "Deleted %d records — service reminders restored", count)
                else -> tr("已删除 %d 条记录", "Deleted %d records", count)
            }
            val shown = savedMessage(message)
            _state.value = _state.value.copy(
                recordDelete = null,
                editor = _state.value.editor?.takeIf { it.record?.id !in ids },
                deleteUndo = carId?.let { DeleteUndo(message = shown, carId = it, deleted = deleted) },
                message = shown,
            )
            onDeleted?.invoke()
        }
    }

    /** 撤销最近一次删除（底部提示的「撤销」）：按原位插回记录，并恢复受影响的提醒。 */
    fun undoDelete() {
        val undo = _state.value.deleteUndo ?: return
        if (_state.value.activeCar?.id != undo.carId) {
            _state.value = _state.value.copy(
                deleteUndo = null,
                message = tr("已切换车辆，无法撤销刚才的删除", "Switched vehicles — that deletion can no longer be undone"),
            )
            return
        }
        val count = undo.deleted.records.size
        viewModelScope.launch {
            repository.update(syncHistory = true) { garage ->
                updateActive(garage) { restoreRemovedRecords(it, undo.deleted, allowDuplicateIds = undo.allowDuplicateIds) }
            }
            _state.value = _state.value.copy(
                deleteUndo = null,
                message = savedMessage(
                    if (count == 1) {
                        tr("已恢复 1 条记录", "Restored 1 record")
                    } else {
                        tr("已恢复 %d 条记录", "Restored %d records", count)
                    },
                ),
            )
        }
    }

    /** 提示已消失 / 已撤销：丢掉撤销数据，避免旧快照被再次使用。 */
    fun clearDeleteUndo() {
        if (_state.value.deleteUndo != null) {
            _state.value = _state.value.copy(deleteUndo = null)
        }
    }

    /** 当前车的体检「需要处理」数量（导入 / 还原后的摘要用）。 */
    suspend fun healthAttentionCount(): Int =
        repository.garage.first()?.activeCar?.let { dataHealth(it).attentionCount } ?: 0

    /**
     * 数据体检：执行一条修复动作。
     *
     * 删除重复记录会写入 [DeleteUndo]（底部「撤销」可原样还原，含重复 id）；
     * 重算提醒 / 标记计入成本直接写库并提示。打开记录 / 车辆由界面层处理。
     */
    fun fixHealthIssue(issue: HealthIssue) {
        when (issue.fix) {
            HealthFix.DELETE_DUPLICATE -> issue.recordId?.let(::fixDuplicateRecords)
            HealthFix.RECOMPUTE_REMINDER -> {
                viewModelScope.launch {
                    repository.update(syncHistory = true) { garage ->
                        updateActive(garage) { repairReminders(it) }
                    }
                    _state.value = _state.value.copy(
                        message = savedMessage(tr("提醒已修复", "Reminders repaired")),
                    )
                }
            }
            HealthFix.MARK_FUEL_COUNTED -> {
                val id = issue.recordId ?: return
                viewModelScope.launch {
                    repository.update(syncHistory = true) { garage ->
                        updateActive(garage) { markFuelCounted(it, id) }
                    }
                    _state.value = _state.value.copy(
                        message = savedMessage(tr("已计入成本", "Marked as counted")),
                    )
                }
            }
            HealthFix.ADOPT_CURRENT_KM -> {
                viewModelScope.launch {
                    repository.update(syncHistory = false) { garage ->
                        updateActive(garage) { adoptCurrentMileage(it) }
                    }
                    _state.value = _state.value.copy(
                        message = savedMessage(tr("当前里程已更新", "Current mileage updated")),
                    )
                }
            }
            HealthFix.OPEN_EDITOR, HealthFix.OPEN_VEHICLE, null -> Unit
        }
    }

    /**
     * 忽略一条体检提示（只对 WARN / INFO 生效；ERROR 会被 domain 继续显示）。
     *
     * 只写账本里的 `ignoredHealthIssues`，不改数据；可在体检页「已忽略 N 项」里整体恢复。
     */
    fun ignoreHealthIssue(issue: HealthIssue) {
        if (issue.severity == com.milenote.android.domain.calc.HealthSeverity.ERROR) return
        viewModelScope.launch {
            repository.update(syncHistory = false) { garage ->
                updateActive(garage) { ledger ->
                    ledger.copy(
                        ignoredHealthIssues = (ledger.ignoredHealthIssues.orEmpty() + issue.key).distinct(),
                    )
                }
            }
            _state.value = _state.value.copy(
                message = savedMessage(tr("已忽略这条提示", "This note is now ignored")),
            )
        }
    }

    /** 恢复所有被忽略的体检提示。 */
    fun restoreIgnoredHealthIssues() {
        viewModelScope.launch {
            repository.update(syncHistory = false) { garage ->
                updateActive(garage) { it.copy(ignoredHealthIssues = null) }
            }
            _state.value = _state.value.copy(
                message = savedMessage(tr("已恢复被忽略的体检项", "Ignored notes are shown again")),
            )
        }
    }

    /** 同 id 只留一条（较新），其余删除并给撤销。 */
    private fun fixDuplicateRecords(id: String) {
        val carId = _state.value.activeCar?.id
        viewModelScope.launch {
            var undo: DeletedRecords? = null
            repository.update(syncHistory = true) { garage ->
                updateActive(garage) { ledger ->
                    val removal = removeDuplicateRecords(ledger, id)
                    undo = removal.undo
                    removal.ledger
                }
            }
            val deleted = undo ?: DeletedRecords()
            if (deleted.isEmpty) return@launch
            val message = savedMessage(
                tr("已删除 %d 条重复记录", "Deleted %d duplicate records", deleted.records.size),
            )
            _state.value = _state.value.copy(
                deleteUndo = carId?.let {
                    DeleteUndo(message = message, carId = it, deleted = deleted, allowDuplicateIds = true)
                },
                message = message,
            )
        }
    }

    /** 批量改分类：只改选中记录的 `category`，其余字段与账本顺序不动。 */
    fun changeRecordsCategory(records: List<Record>, category: String, onResult: (Boolean) -> Unit = {}) {
        val active = _state.value.activeCar ?: return
        val ids = records.map { it.id }.toSet()
        val target = Categories.normalize(category)
        if (ids.isEmpty() || target.isEmpty()) return
        val label = DataLabels.categoryFor(active, target, active.vehicle.energyProfile)
        // #7：先按真实校验规则预检。把 0 元保养改成停车费这类「换分类才非法」的记录，
        // 以前会一路写进 repository，再由账本校验抛 BackupException 逃出协程直接闪退。
        val rejects = categoryChangeRejects(records, target, active.customCategories.orEmpty())
        if (rejects > 0) {
            _state.value = _state.value.copy(
                message = if (rejects == records.size) {
                    tr(
                        "这 %d 条记录改成「%s」后金额不合法（需大于 0），请先补金额再改",
                        "These %d records need a positive amount for %s — enter the amounts first",
                        rejects,
                        label,
                    )
                } else {
                    tr(
                        "其中 %d 条改成「%s」后金额不合法（需大于 0），请先补金额再改",
                        "%d of them need a positive amount for %s — enter the amounts first",
                        rejects,
                        label,
                    )
                },
            )
            onResult(false)
            return
        }
        viewModelScope.launch {
            val result = repository.save(syncHistory = true) { garage ->
                updateActive(garage) { applyCategoryToRecords(it, ids, target) }
            }
            val saved = if (ids.size == 1) {
                tr("已改为「%s」", "Changed to %s", label)
            } else {
                tr("已将 %d 条记录改为「%s」", "Changed %d records to %s", ids.size, label)
            }
            _state.value = _state.value.copy(
                message = when (result) {
                    is SaveResult.Ok -> savedMessage(saved)
                    is SaveResult.Failed -> result.message
                },
            )
            onResult(result is SaveResult.Ok)
        }
    }

    /** 取消「删除记录后是否恢复提醒」。 */
    fun cancelRecordDelete() {
        _state.value = _state.value.copy(recordDelete = null)
    }

    /** 删除记录；[restoreReminders] 为 true 时同时恢复该记录完成的保养提醒。 */
    fun confirmRecordDelete(record: Record, restoreReminders: Boolean) {
        val onDeleted = _state.value.recordDelete?.onDeleted
        performDelete(listOf(record), restoreReminders, onDeleted)
    }

    // ---------- 车辆 ----------

    fun openVehicleEditor(vehicleId: String? = null) {
        _state.value = _state.value.copy(showVehicleEditor = true, vehicleEditorId = vehicleId)
    }

    fun closeVehicleEditor() {
        _state.value = _state.value.copy(showVehicleEditor = false, vehicleEditorId = null)
    }

    /**
     * 保存车辆信息。
     *
     * 动力类型相对当前账本改变时执行迁移（设计 §6.3）：
     * `servicePlan` 只丢弃「旧动力类型专属」的 key（共用 key 的周期覆盖与自定义 key 保留）；
     * [prunePowertrainReminders] 为 true 时删除「未完成且只属于旧动力类型」的提醒，
     * 已完成提醒与历史记录保留为历史，`currentKm / startKm` 不变。
     *
     * @param prunePowertrainReminders 切换动力类型时是否一并删除不再适用的未完成保养提醒
     *   （默认 false，保持既有调用点行为不变）。
     */
    fun saveVehicle(
        vehicle: Vehicle,
        prunePowertrainReminders: Boolean = false,
        /// 要保存到哪辆车（UX5：编辑非当前车时按 id 写，不再先把当前车切过去）；
        /// null = 当前车。
        vehicleId: String? = null,
    ) {
        // 插混 / 纯电不保留旧版油费成本口径（否则钱迹来源的加油/充电记录会被判成 0）。
        val nextVehicle = if (vehicle.powertrainKey != POWERTRAIN_FUEL) {
            vehicle.copy(fuelCostSource = null)
        } else {
            vehicle
        }
        viewModelScope.launch {
            val result = repository.save(syncHistory = false) { garage ->
                updateCar(garage, vehicleId) { ledger ->
                    var next = ledger.copy(vehicle = nextVehicle)
                    if (ledger.vehicle.powertrainKey != nextVehicle.powertrainKey) {
                        next = migratePowertrain(
                            ledger = next,
                            fromPowertrain = ledger.vehicle.powertrainKey,
                            toPowertrain = nextVehicle.powertrainKey,
                            pruneReminders = prunePowertrainReminders,
                        )
                    }
                    next
                }
            }
            val failed = result is SaveResult.Failed
            _state.value = _state.value.copy(
                showVehicleEditor = failed,
                message = (result as? SaveResult.Failed)?.message
                    ?: savedMessage(tr("车辆信息已保存", "Vehicle saved")),
            )
        }
    }

    fun addVehicle(vehicle: Vehicle) {
        // 新账本没有历史可保留：插混 / 纯电清掉旧版油费口径；纯电连燃油标号一并清空。
        val nextVehicle = when (vehicle.powertrainKey) {
            POWERTRAIN_EV -> vehicle.copy(fuelCostSource = null, fuelGrade = null)
            POWERTRAIN_PHEV -> vehicle.copy(fuelCostSource = null)
            else -> vehicle
        }
        if (rejectOversizedVehicleImage(nextVehicle)) return
        viewModelScope.launch {
            val result = repository.save(syncHistory = false) { garage ->
                val ledger = blankLedger(powertrain = nextVehicle.powertrain)
                    .copy(id = Ids.newId(), vehicle = nextVehicle)
                garage.copy(cars = garage.cars + ledger, activeId = ledger.id)
            }
            val failed = result is SaveResult.Failed
            _state.value = _state.value.copy(
                showVehicleEditor = failed,
                vehicleSwitcher = false,
                message = (result as? SaveResult.Failed)?.message
                    ?: savedMessage(tr("已添加车辆", "Vehicle added")),
            )
        }
    }

    /**
     * 建车向导（F6）：创建车辆，可选按提车日期 / 起始里程生成默认保养方案。
     *
     * 与 [addVehicle] 的唯一区别是「顺手启用默认方案」；都走同一次仓储写入，
     * 避免先建车再调用方案导致 activeId 竞争。
     */
    fun addVehicleWithSetup(
        vehicle: Vehicle,
        baseDate: String?,
        enablePlan: Boolean,
    ) {
        val nextVehicle = when (vehicle.powertrainKey) {
            POWERTRAIN_EV -> vehicle.copy(fuelCostSource = null, fuelGrade = null)
            POWERTRAIN_PHEV -> vehicle.copy(fuelCostSource = null)
            else -> vehicle
        }
        if (rejectOversizedVehicleImage(nextVehicle)) return
        val baseKm = nextVehicle.startKm?.takeIf { it > 0 } ?: nextVehicle.currentKm.takeIf { it > 0 }
        viewModelScope.launch {
            val reminders = if (enablePlan && baseKm != null) {
                defaultServiceReminders(
                    baseDate = baseDate ?: Dates.iso(Dates.today()),
                    baseKm = baseKm,
                    includeFirst = true,
                    powertrain = nextVehicle.powertrainKey,
                )
            } else {
                emptyList()
            }
            val result = repository.save(syncHistory = false) { garage ->
                val ledger = blankLedger(powertrain = nextVehicle.powertrain)
                    .copy(
                        vehicle = nextVehicle,
                        reminders = reminders,
                        servicePlanConfigured = if (reminders.isNotEmpty()) true else null,
                    )
                // 1.0 UX 走查：新装时车库里本来就有一辆空白占位车，向导以前又追加一辆，
                // 结果「设置我的车」之后出现两辆同名车。首次设置就填充那辆占位车（id 不变）。
                val placeholder = garage.cars.singleOrNull()?.takeIf(::isPlaceholderCar)
                if (placeholder != null) {
                    garage.copy(cars = listOf(ledger.copy(id = placeholder.id)), activeId = placeholder.id)
                } else {
                    val created = ledger.copy(id = Ids.newId())
                    garage.copy(cars = garage.cars + created, activeId = created.id)
                }
            }
            val failed = result is SaveResult.Failed
            _state.value = _state.value.copy(
                showVehicleEditor = failed,
                vehicleSwitcher = false,
                message = (result as? SaveResult.Failed)?.message
                    ?: savedMessage(tr("已添加车辆", "Vehicle added")),
            )
        }
    }

    /**
     * 删除车辆。
     *
     * [confirmFirst] = false 表示调用方（车辆编辑弹窗）已经在**弹窗内**做过二次确认（B35）：
     * 那时不再弹全局确认框，否则一次删除要连点两次确认；而且弹窗内确认后先关编辑器、取消则保留编辑，
     * 不会再把这次未保存的修改一起丢掉。
     */
    fun deleteVehicle(id: String, confirmFirst: Boolean = true) {
        if (_state.value.demo) {
            _state.value = _state.value.copy(
                message = tr("演示模式下不能删除车辆，请先退出演示", "Exit the demo before deleting a vehicle"),
            )
            return
        }
        if (!confirmFirst) {
            performVehicleDelete(id)
            return
        }
        val rawName = _state.value.garage?.cars?.firstOrNull { it.id == id }?.vehicle?.name
        val name = if (rawName.isNullOrBlank()) tr("这辆车", "this car") else DataLabels.vehicleName(rawName)
        confirm(
            PendingConfirm(
                title = tr("删除车辆", "Delete vehicle"),
                message = vehicleDeleteMessage(name),
                confirmLabel = tr("删除", "Delete"),
                destructive = true,
            ) {
                performVehicleDelete(id)
            },
        )
    }

    private fun performVehicleDelete(id: String) {
        viewModelScope.launch {
            runCatching { repository.deleteData("one", id) }
                .onSuccess {
                    // 删除前留了快照：让「备份与还原」页立刻出现回滚入口。
                    runCatching { refreshReplaceSnapshot() }
                    _state.value = _state.value.copy(
                        message = savedMessage(tr("已删除车辆", "Vehicle deleted")),
                    )
                }
                .onFailure { e ->
                    _state.value = _state.value.copy(
                        message = e.message ?: tr("删除失败，数据未改变", "Delete failed — nothing was changed"),
                    )
                }
        }
    }

    fun deleteAllData() {
        if (_state.value.demo) {
            _state.value = _state.value.copy(
                message = tr("演示模式下不能删除数据，请先退出演示", "Exit the demo before deleting data"),
            )
            return
        }
        val confirmWord = tr("删除", "DELETE")
        val remoteConfigured = _state.value.webDav.configured
        val warning = if (remoteConfigured) {
            tr(
                "已配置 WebDAV：远端同步文件也会在下次同步时被清空，建议先导出完整备份。",
                "WebDAV is configured: the remote sync file will be cleared on the next sync — export a full backup first.",
            )
        } else {
            ""
        }
        val message = if (remoteConfigured) {
            tr(
                "将删除所有车辆、费用、提醒与保养记录，且不可恢复。%s请输入「%s」确认。",
                "This deletes all vehicles, expenses, reminders and service records. It cannot be undone. %sType \"%s\" to confirm.",
                warning,
                confirmWord,
            )
        } else {
            tr(
                "将删除所有车辆、费用、提醒与保养记录，且不可恢复。请输入「%s」确认。",
                "This deletes all vehicles, expenses, reminders and service records. It cannot be undone. Type \"%s\" to confirm.",
                confirmWord,
            )
        }
        confirm(
            PendingConfirm(
                title = tr("删除全部数据", "Delete all data"),
                message = message,
                confirmLabel = tr("永久删除", "Delete permanently"),
                destructive = true,
                requireText = confirmWord,
            ) {
                viewModelScope.launch {
                    runCatching { repository.deleteData("all") }
                        .onSuccess {
                            runCatching { refreshReplaceSnapshot() }
                            _state.value = _state.value.copy(
                                message = savedMessage(tr("已清空数据", "All data cleared")),
                            )
                        }
                        .onFailure { e ->
                            _state.value = _state.value.copy(
                                message = e.message ?: tr("删除失败，数据未改变", "Delete failed — nothing was changed"),
                            )
                        }
                }
            },
        )
    }

    /** 删除自定义费用分类（内置 9 类不可删；已有记录保留原分类名不受影响）。 */
    fun removeCustomCategory(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty() || trimmed in Categories.ALL) return
        viewModelScope.launch {
            repository.update(syncHistory = false) { garage ->
                updateActive(garage) { ledger ->
                    ledger.copy(
                        customCategories = ledger.customCategories.orEmpty().filter { it != trimmed },
                    )
                }
            }
        }
    }

    /**
     * 新增某个分类下的可选项目（保养/维修/汽车美容/保险等）。
     *
     * 同名项目此前被删除（隐藏）过时顺带解除隐藏，避免「新增了却不出现在候选里」。
     */
    fun addProject(category: String, name: String) {
        val cat = Categories.normalize(category)
        val trimmed = name.trim()
        if (cat.isEmpty() || trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.update(syncHistory = false) { garage ->
                updateActive(garage) { ledger ->
                    val map = ledger.serviceProjectsByCategory.orEmpty().toMutableMap()
                    map[cat] = (map[cat].orEmpty() + trimmed).distinct()
                    val hidden = ledger.hiddenServiceProjects.orEmpty()
                        .mapValues { (_, projects) -> projects.filter { it != trimmed } }
                        .filterValues { it.isNotEmpty() }
                    ledger.copy(
                        serviceProjectsByCategory = map,
                        hiddenServiceProjects = hidden.takeIf { it.isNotEmpty() },
                    )
                }
            }
        }
    }

    /** 删除某个分类下的自定义项目（内置项目不可删；已有记录保留文字不受影响）。 */
    fun removeProject(category: String, name: String) {
        val cat = Categories.normalize(category)
        val trimmed = name.trim()
        if (cat.isEmpty() || trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.update(syncHistory = false) { garage ->
                updateActive(garage) { ledger ->
                    val map = ledger.serviceProjectsByCategory.orEmpty().toMutableMap()
                    val remaining = map[cat].orEmpty().filter { it != trimmed }
                    if (remaining.isEmpty()) map.remove(cat) else map[cat] = remaining
                    ledger.copy(serviceProjectsByCategory = map)
                }
            }
        }
    }

    /**
     * 新增/持久化自定义费用分类（不产生记录）。
     *
     * 同名分类此前被删除（隐藏）过时顺带解除隐藏，避免「新增了却不出现在候选里」。
     */
    fun addCustomCategory(name: String, targetCarId: String? = null) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val key = Categories.normalize(trimmed)
        viewModelScope.launch {
            repository.update(syncHistory = false) { garage ->
                updateCar(garage, targetCarId) { ledger ->
                    val categories = if (ledger.customCategories.orEmpty().contains(trimmed)) {
                        ledger.customCategories.orEmpty()
                    } else {
                        ledger.customCategories.orEmpty() + trimmed
                    }
                    val hidden = ledger.hiddenCategories.orEmpty()
                        .map { Categories.normalize(it) }
                        .filter { it.isNotEmpty() && it != key }
                    ledger.copy(
                        customCategories = categories,
                        hiddenCategories = hidden.takeIf { it.isNotEmpty() },
                    )
                }
            }
        }
    }

    // ---------- 分类 / 项目库：改名与隐藏（只改显示名与候选，绝不改写历史记录） ----------

    /**
     * 分类改名：只写 `categoryLabels`（存储值 → 显示名），**不改写任何记录的分类值**。
     *
     * 新名字与存储值相同时等于恢复默认名（删除映射）。
     */
    fun renameCategory(old: String, new: String) {
        val key = Categories.normalize(old)
        val label = new.trim()
        if (key.isEmpty() || label.isEmpty()) return
        viewModelScope.launch {
            repository.update(syncHistory = false) { garage ->
                updateActive(garage) { ledger ->
                    val labels = ledger.categoryLabels.orEmpty().toMutableMap()
                    if (label == key) labels.remove(key) else labels[key] = label
                    ledger.copy(categoryLabels = labels.takeIf { it.isNotEmpty() })
                }
            }
        }
    }

    /** 恢复某个分类的默认显示名（删除自定义显示名映射）。 */
    fun resetCategoryLabel(name: String) {
        val key = Categories.normalize(name)
        if (key.isEmpty()) return
        viewModelScope.launch {
            repository.update(syncHistory = false) { garage ->
                updateActive(garage) { ledger ->
                    val labels = ledger.categoryLabels.orEmpty() - key
                    ledger.copy(categoryLabels = labels.takeIf { it.isNotEmpty() })
                }
            }
        }
    }

    /**
     * 删除（隐藏）内置费用分类：写入 `hiddenCategories`，只影响新建记录的候选与设置页展示。
     *
     * 受保护分类（油费/保险/保养/维修）拒绝隐藏；历史记录的分类值保持不变。
     */
    fun hideCategory(name: String) {
        val key = Categories.normalize(name)
        if (key.isEmpty()) return
        if (CategoryConfig.isProtected(key)) {
            _state.value = _state.value.copy(
                message = tr("「%s」是必需分类，不能删除", "\"%s\" is a required category and cannot be removed", key),
            )
            return
        }
        viewModelScope.launch {
            repository.update(syncHistory = false) { garage ->
                updateActive(garage) { ledger ->
                    val hidden = (ledger.hiddenCategories.orEmpty() + key).distinct()
                    ledger.copy(hiddenCategories = hidden)
                }
            }
        }
    }

    /** 恢复被隐藏的分类（重新进入新建记录的分类候选）。 */
    fun unhideCategory(name: String) {
        val key = Categories.normalize(name)
        if (key.isEmpty()) return
        viewModelScope.launch {
            repository.update(syncHistory = false) { garage ->
                updateActive(garage) { ledger ->
                    val hidden = ledger.hiddenCategories.orEmpty()
                        .map { Categories.normalize(it) }
                        .filter { it.isNotEmpty() && it != key }
                    ledger.copy(hiddenCategories = hidden.takeIf { it.isNotEmpty() })
                }
            }
        }
    }

    /**
     * 项目改名：只写 `serviceProjectLabels`（项目原始文字 → 显示名），
     * **不改写 `Record.projects` 里的历史文字**。
     */
    fun renameServiceProject(old: String, new: String) {
        val key = old.trim()
        val label = new.trim()
        if (key.isEmpty() || label.isEmpty()) return
        viewModelScope.launch {
            repository.update(syncHistory = false) { garage ->
                updateActive(garage) { ledger ->
                    val labels = ledger.serviceProjectLabels.orEmpty().toMutableMap()
                    if (label == key) labels.remove(key) else labels[key] = label
                    ledger.copy(serviceProjectLabels = labels.takeIf { it.isNotEmpty() })
                }
            }
        }
    }

    /** 恢复某个项目的默认显示名。 */
    fun resetProjectLabel(name: String) {
        val key = name.trim()
        if (key.isEmpty()) return
        viewModelScope.launch {
            repository.update(syncHistory = false) { garage ->
                updateActive(garage) { ledger ->
                    val labels = ledger.serviceProjectLabels.orEmpty() - key
                    ledger.copy(serviceProjectLabels = labels.takeIf { it.isNotEmpty() })
                }
            }
        }
    }

    /**
     * 删除（隐藏）项目：按当前分类写入 `hiddenServiceProjects`，
     * 只影响项目候选与设置页展示；历史记录里的项目文字保持原样。
     */
    fun hideServiceProject(category: String, name: String) {
        val cat = Categories.normalize(category)
        val key = name.trim()
        if (cat.isEmpty() || key.isEmpty()) return
        viewModelScope.launch {
            repository.update(syncHistory = false) { garage ->
                updateActive(garage) { ledger ->
                    val map = ledger.hiddenServiceProjects.orEmpty().toMutableMap()
                    map[cat] = (map[cat].orEmpty() + key).distinct()
                    ledger.copy(hiddenServiceProjects = map)
                }
            }
        }
    }

    /**
     * 恢复被隐藏的项目（接口不带分类：从所有分类的隐藏集合里移除同名项）。
     * 项目文字是跨分类唯一的历史值，恢复后回到原分类的项目候选里。
     */
    fun unhideServiceProject(name: String) {
        val key = name.trim()
        if (key.isEmpty()) return
        viewModelScope.launch {
            repository.update(syncHistory = false) { garage ->
                updateActive(garage) { ledger ->
                    val map = ledger.hiddenServiceProjects.orEmpty().mapValues { (_, projects) ->
                        projects.filter { it != key }
                    }.filterValues { it.isNotEmpty() }
                    ledger.copy(hiddenServiceProjects = map.takeIf { it.isNotEmpty() })
                }
            }
        }
    }

    // ---------- 主题 ----------

    fun setTheme(themeId: String) {
        viewModelScope.launch { repository.setTheme(themeId) }
    }

    fun setDarkMode(mode: DarkMode) {
        viewModelScope.launch { settingsRepository.setDarkMode(mode) }
    }

    /** 切换界面语言（跟随系统 / 中文 / English）。 */
    fun setLanguage(language: com.milenote.android.i18n.AppLanguage) {
        viewModelScope.launch { settingsRepository.setLanguage(language) }
    }

    /** 货币显示单位；null 表示跟随界面语言（中文元 / 英文美元）。 */
    fun setCurrency(currency: com.milenote.android.i18n.CurrencyUnit?) {
        viewModelScope.launch { settingsRepository.setCurrency(currency) }
    }

    /** 里程显示单位（公里 / 英里，仅显示）。 */
    fun setDistanceUnit(unit: com.milenote.android.i18n.DistanceUnit) {
        viewModelScope.launch { settingsRepository.setDistanceUnit(unit) }
    }

    /** 油量显示单位（升 / 加仑，仅显示）。 */
    fun setVolumeUnit(unit: com.milenote.android.i18n.VolumeUnit) {
        viewModelScope.launch { settingsRepository.setVolumeUnit(unit) }
    }

    /** 总览页年度回顾季节入口：记住用户收起的年份（下一个年度重新出现）。 */
    fun dismissAnnualReview(year: Int) {
        viewModelScope.launch { settingsRepository.setAnnualReviewDismissedYear(year) }
    }


    // ---------- 保养 ----------

    fun openServicePlanEditor() {
        _state.value = _state.value.copy(showServicePlanEditor = true)
    }

    fun closeServicePlanEditor() {
        _state.value = _state.value.copy(showServicePlanEditor = false)
    }

    fun saveServicePlan(entries: List<PlanEntry>, baseDate: String, baseKm: Double, includeFirst: Boolean) {
        viewModelScope.launch {
            try {
                val result = repository.save(syncHistory = true) { garage ->
                    updateActive(garage) { ledger ->
                        applyServicePlan(ledger, entries, baseDate, baseKm, includeFirst)
                    }
                }
                val failed = result is SaveResult.Failed
                _state.value = _state.value.copy(
                    showServicePlanEditor = failed,
                    message = (result as? SaveResult.Failed)?.message
                        ?: savedMessage(tr("保养方案已保存", "Service plan saved")),
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(message = e.message ?: tr("保存失败", "Save failed"))
            }
        }
    }

    fun useDefaultServicePlan(baseDate: String, baseKm: Double, includeFirst: Boolean) {
        viewModelScope.launch {
            try {
                val result = repository.save(syncHistory = true) { garage ->
                    updateActive(garage) { ledger ->
                        val reminders = defaultServiceReminders(
                            baseDate,
                            baseKm,
                            includeFirst,
                            powertrain = ledger.vehicle.powertrainKey,
                        )
                        val existing = ledger.reminders.filter { r ->
                            reminders.none { n -> n.presetKey == r.presetKey || n.title == r.title }
                        }
                        ledger.copy(reminders = existing + reminders, servicePlanConfigured = true)
                    }
                }
                val failed = result is SaveResult.Failed
                _state.value = _state.value.copy(
                    showServicePlanEditor = failed,
                    message = (result as? SaveResult.Failed)?.message
                        ?: savedMessage(tr("已启用默认保养方案", "Default service plan enabled")),
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(message = e.message ?: tr("启用失败", "Enable failed"))
            }
        }
    }

    fun completeService(reminder: Reminder, record: Record) {
        viewModelScope.launch {
            repository.update(syncHistory = true) { garage ->
                updateActive(garage) { ledger ->
                    val reminders = completeService(ledger.reminders, reminder, record)
                    ledger.copy(reminders = reminders, records = ledger.records + record)
                }
            }
            _state.value = _state.value.copy(message = savedMessage(tr("已完成并记账", "Completed and logged")))
        }
    }

    fun saveReminder(reminder: Reminder) {
        viewModelScope.launch {
            repository.update(syncHistory = true) { garage ->
                updateActive(garage) { ledger ->
                    val exists = ledger.reminders.any { it.id == reminder.id }
                    val reminders = if (exists) {
                        ledger.reminders.map { if (it.id == reminder.id) reminder else it }
                    } else {
                        ledger.reminders + reminder
                    }
                    ledger.copy(reminders = reminders)
                }
            }
            _state.value = _state.value.copy(message = savedMessage(tr("提醒已保存", "Reminder saved")))
        }
    }

    fun deleteReminder(reminder: Reminder) {
        confirm(
            PendingConfirm(
                title = tr("删除提醒？", "Delete reminder?"),
                message = DataLabels.serviceItem(reminder.title),
                confirmLabel = tr("删除", "Delete"),
                destructive = true,
            ) {
                viewModelScope.launch {
                    repository.update(syncHistory = true) { garage ->
                        updateActive(garage) { it.copy(reminders = it.reminders.filter { r -> r.id != reminder.id }) }
                    }
                }
            },
        )
    }

    // ---------- 导入 ----------

    /**
     * 合并账单导入结果；[fuelBasis] 非空时按整批油费口径处理（bear/qianji/both）。
     * 钱迹新增的保养记录会自动完成匹配的待办（与 Web 一致）。
     */
    fun applyImport(
        items: List<ImportItem>,
        fuelBasis: String? = null,
        overwriteDuplicates: Boolean = false,
        targetCarId: String? = null,
    ) {
        viewModelScope.launch {
            try {
                val written = performImport(items, fuelBasis, overwriteDuplicates, targetCarId)
                _state.value = _state.value.copy(message = importSummaryText(written))
            } catch (e: Exception) {
                _state.value = _state.value.copy(message = tr("导入失败：%s", "Import failed: %s", e.message))
            }
        }
    }

    /**
     * 供导入向导**等待真实写入结果**的版本。
     *
     * 修复前向导调用 fire-and-forget 的 [applyImport] 后立即显示「导入已提交」，
     * 若随后写库失败，用户已经看到成功提示。
     *
     * @throws Exception 写入失败时抛出，由向导转为错误提示。
     */
    suspend fun applyImportAwait(
        items: List<ImportItem>,
        fuelBasis: String? = null,
        overwriteDuplicates: Boolean = false,
        targetCarId: String? = null,
    ): ImportWriteResult = performImport(items, fuelBasis, overwriteDuplicates, targetCarId)

    private fun importSummaryText(written: ImportWriteResult): String {
        val extra = if (written.completedServices > 0) {
            tr(" · 自动完成 %d 项保养", " · auto-completed %d service items", written.completedServices)
        } else {
            ""
        }
        val overwriteText = if (written.overwritten > 0) tr(" · 覆盖 %d", " · overwritten %d", written.overwritten) else ""
        return tr(
            "导入完成：新增 %d · 合并 %d · 跳过 %d%s%s",
            "Import complete: %d added · %d merged · %d skipped%s%s",
            written.added, written.merged, written.skipped, overwriteText, extra,
        )
    }

    private suspend fun performImport(
        items: List<ImportItem>,
        fuelBasis: String?,
        overwriteDuplicates: Boolean,
        targetCarId: String?,
    ): ImportWriteResult {
        if (_state.value.demo) {
            throw IllegalStateException(
                tr("演示模式下不能导入账单，请先退出演示", "Exit the demo before importing expenses"),
            )
        }
        if (repository.persistenceBlocked.value) {
            throw IllegalStateException(
                tr("本机写入已暂停，请先重新读取数据再导入", "Saving is paused — re-read the local data before importing"),
            )
        }
        var added = 0
        var merged = 0
        var skipped = 0
        var overwritten = 0
        var completedServices = 0
        // 撤销依据在**同一把锁内**取：transform 收到的就是写入前的账本，成功后再拿写入后的，
        // 两者对比得到本次导入真正改动过的记录 / 提醒（#5）。不再另拍整库快照。
        var before: Garage? = null
        var resolvedCarId: String? = null
        val written = repository.save(syncHistory = true) { garage ->
                    before = garage
                    val requested = targetCarId
                        ?.let { id -> garage.cars.firstOrNull { it.id == id } }
                    if (targetCarId != null && requested == null) {
                        throw IllegalStateException(
                            tr("目标车辆不存在，请重新选择", "The target vehicle no longer exists — choose another"),
                        )
                    }
                    val target = requested ?: garage.activeCar
                    resolvedCarId = target?.id
                    if (target == null) return@save garage
                    updateCar(garage, target.id) { ledger ->
                        // 覆盖模式：先移除命中的旧记录，再走正常合并把导入数据写回。
                        // 复用旧 id / 口径字段，保住「提醒 → 记录」的关联（B17）。
                        val reused = LinkedHashMap<String, Record>()
                        val baseRecords = if (overwriteDuplicates) {
                            val kept = ledger.records.toMutableList()
                            items.filter { it.isValid }.forEach { item ->
                                val old = duplicateOf(kept, item.record)
                                if (old != null) {
                                    kept.removeAll { it.id == old.id }
                                    reused[item.record.id] = old
                                    overwritten++
                                }
                            }
                            kept.toList()
                        } else {
                            ledger.records
                        }
                        val preparedItems = if (reused.isEmpty()) {
                            items
                        } else {
                            items.map { item ->
                                val old = reused[item.record.id] ?: return@map item
                                item.copy(
                                    record = item.record.copy(
                                        id = old.id,
                                        fuelCounted = old.fuelCounted ?: item.record.fuelCounted,
                                        importedKeys = old.importedKeys ?: item.record.importedKeys,
                                        sourceId = old.sourceId ?: item.record.sourceId,
                                        reportedRate = old.reportedRate ?: item.record.reportedRate,
                                    ),
                                )
                            }
                        }
                        val result = if (fuelBasis != null) {
                            mergeFuelBatch(baseRecords, preparedItems, fuelBasis)
                        } else {
                            mergeImported(baseRecords, preparedItems)
                        }
                        added = result.added
                        merged = result.merged
                        skipped = result.skipped
                        val newIds = result.records
                            .filter { r -> baseRecords.none { it.id == r.id } }
                            .map { it.id }
                        val serviceResult = completeImportedServices(
                            ledger.copy(records = result.records),
                            newIds,
                        )
                        completedServices = serviceResult.completed
                        ledger.copy(
                            records = result.records,
                            reminders = serviceResult.reminders,
                        )
                    }
                }
        // save() 不再把失败混成成功：导入必须把原因传给向导，不能显示「导入完成」。
        if (written is SaveResult.Failed) {
            throw IllegalStateException(written.message)
        }
        val afterGarage = (written as SaveResult.Ok).garage
        val carId = resolvedCarId
        val undo = carId?.let { id ->
            buildImportUndo(
                carId = id,
                before = before?.cars?.firstOrNull { it.id == id },
                after = afterGarage.cars.firstOrNull { it.id == id },
            )
        }
        return ImportWriteResult(
            added = added,
            merged = merged,
            skipped = skipped,
            overwritten = overwritten,
            completedServices = completedServices,
            undo = undo?.takeUnless { it.isEmpty },
        )
    }

    // ---------- 备份 / 演示 ----------

    suspend fun exportBackup(): String = repository.exportBackup()

    /**
     * 标记一次 JSON 完整备份已成功写到磁盘（写 [SettingsRepository.setLastBackupAt]）。
     *
     * 只在 SAF 真正写盘成功后由设置页调用；取消（未选文件）或写盘失败不调用，
     * 「分享」二次入口也不重复调用。时间只存本机设置，不进账本备份。
     */
    fun markBackupDone(nowMillis: Long = System.currentTimeMillis()) {
        viewModelScope.launch { settingsRepository.setLastBackupAt(nowMillis) }
    }

    /** 固定目录备份：记住 / 清空用户选过的 SAF 目录树 Uri（授权失效时传 null）。 */
    fun setBackupFolder(uri: String?, subdir: String? = null) {
        viewModelScope.launch { settingsRepository.setBackupFolder(uri, subdir) }
    }

    /** 固定目录备份：保留份数。 */
    fun setBackupKeepCount(count: Int) {
        viewModelScope.launch { settingsRepository.setBackupKeepCount(count) }
    }

    /** 撤销本次导入：回到 [snapshot] 这份导入前快照（B23）。 */
    /**
     * 撤销本次导入：只反做这次导入改过的记录 / 提醒（#5）。
     *
     * 导入后被同步拉下来的其他记录、用户导入后又改过的条目都不会被撤掉。
     *
     * @return 实际回退与跳过的条数；没有可撤销内容时返回 null。
     */
    suspend fun undoLastImport(undo: ImportUndo?): ImportUndoResult? {
        if (undo == null || undo.isEmpty) return null
        var outcome: ImportUndoResult? = null
        // 用 save() 而不是整库回滚：结果页看到的账本可能已经被自动同步改过。
        val result = repository.save(syncHistory = true) { garage ->
            val applied = com.milenote.android.domain.backup.undoImport(garage, undo)
            outcome = applied
            applied.garage
        }
        return when (result) {
            is SaveResult.Ok -> outcome
            is SaveResult.Failed -> throw IllegalStateException(result.message)
        }
    }

    /** 刷新「最近一次损坏账本」状态；进入备份与还原页时调用。 */
    suspend fun refreshQuarantinedRaw() {
        val file = repository.quarantinedRaw()
        _state.value = _state.value.copy(
            quarantinedRaw = file?.let { QuarantinedRaw(name = it.name, savedAtMillis = it.lastModified()) },
        )
    }

    /** 读取损坏账本的原始字节；读取失败或不存在返回 null。 */
    suspend fun readQuarantinedRaw(): ByteArray? = withContext(Dispatchers.IO) {
        val file = repository.quarantinedRaw() ?: return@withContext null
        runCatching { file.readBytes() }.getOrNull()
    }

    /** 读取失败后用户点「重新读取」：清缓存重新读盘；成功则退出「暂停保存」。 */
    fun reloadLedger() {
        viewModelScope.launch {
            val blockedBefore = _state.value.persistenceBlocked
            runCatching { repository.reload() }
                .onSuccess {
                    val stillBlocked = repository.persistenceBlocked.value
                    _state.value = _state.value.copy(
                        message = when {
                            stillBlocked -> tr("仍无法读取本机数据，已继续暂停保存", "Still cannot read the local data — saving remains paused")
                            blockedBefore -> tr("已重新读取本机数据", "The local data was re-read")
                            else -> tr("已重新读取本机数据", "The local data was re-read")
                        },
                    )
                }
                .onFailure { e ->
                    _state.value = _state.value.copy(
                        message = tr("重新读取失败：%s", "Re-read failed: %s", e.message),
                    )
                }
        }
    }

    /** 刷新「覆盖前快照」状态；进入备份与还原页时调用。 */
    suspend fun refreshReplaceSnapshot() {
        val file = repository.latestReplaceSnapshot()
        _state.value = _state.value.copy(
            replaceSnapshot = file?.let { QuarantinedRaw(name = it.name, savedAtMillis = it.lastModified()) },
        )
    }

    /** 回滚到最近一次整体覆盖（WebDAV 下载 / 还原）前的本地快照，带二次确认。 */
    fun rollbackToReplaceSnapshot() {
        if (_state.value.demo) {
            _state.value = _state.value.copy(
                message = tr("演示模式下不能回滚，请先退出演示", "Exit the demo before rolling back"),
            )
            return
        }
        confirm(
            PendingConfirm(
                title = tr("回滚到上次覆盖前的数据？", "Roll back to the data before the last overwrite?"),
                message = tr(
                    "将用本机快照替换当前数据；当前内容会先另存一份快照，可再次回滚。",
                    "The current data will be replaced by the local snapshot; the current content is snapshotted first, so you can roll back again.",
                ),
                confirmLabel = tr("回滚", "Roll back"),
                destructive = true,
            ) {
                viewModelScope.launch {
                    val ok = runCatching { repository.rollbackToLatestSnapshot() }.getOrDefault(false)
                    _state.value = _state.value.copy(
                        message = if (ok) {
                            tr("已回滚到上次覆盖前的数据", "Rolled back to the data before the last overwrite")
                        } else {
                            tr("回滚失败：没有可用的本机快照", "Rollback failed: no usable local snapshot")
                        },
                    )
                }
            },
        )
    }

    fun restoreBackup(text: String) {
        viewModelScope.launch {
            try {
                val summary = restoreBackupAwait(text)
                _state.value = _state.value.copy(message = restoreSummaryText(summary))
            } catch (e: Exception) {
                _state.value = _state.value.copy(message = tr("恢复失败：%s", "Restore failed: %s", e.message))
            }
        }
    }

    /** 供导入向导等待真实恢复结果的版本（见 [applyImportAwait]）。 */
    suspend fun restoreBackupAwait(text: String): RestoreSummary {
        val summary = repository.restoreBackup(text)
        _state.value = _state.value.copy(message = restoreSummaryText(summary))
        return summary
    }

    private fun restoreSummaryText(summary: RestoreSummary): String = restoreSummaryMessage(summary)

    fun enterDemo() {
        clearListFilters()
        repository.enterDemo()
        _state.value = _state.value.copy(vehicleSwitcher = false, message = tr("已进入演示模式（不保存）", "Demo mode opened (changes are not saved)"))
    }

    fun exitDemo() {
        clearListFilters()
        repository.exitDemo()
        _state.value = _state.value.copy(message = tr("已退出演示模式", "Demo mode closed"))
    }

    // ---------- WebDAV 同步 ----------

    /**
     * 保存 WebDAV 配置（含可选的账本加密密码），随后自动测试连接。
     *
     * @param encryptionEnabled 是否开启加密上传；关闭时清除本机保存的加密密码（远端文件不动）。
     * @param encryptionPassword 新的加密密码明文；null/空白表示沿用已保存的密码。
     */
    fun saveWebDavConfig(
        url: String,
        username: String,
        password: String,
        allowHttp: Boolean,
        encryptionEnabled: Boolean,
        encryptionPassword: String?,
    ) {
        if (_state.value.demo) {
            _state.value = _state.value.copy(webDav = _state.value.webDav.copy(error = tr("演示模式不支持 WebDAV 同步，请先退出演示", "WebDAV sync is not available in demo mode. Exit the demo first.")))
            return
        }
        viewModelScope.launch {
            updateWebDav { it.copy(busy = true, error = null, lastResult = null) }
            try {
                webDavRepository.save(url, username, password, allowHttp, encryptionPassword, encryptionEnabled)
                // 换了地址 / 账号就是另一台服务器：远端状态一律作废、重新判断。
                // 否则新服务器没加密、旧的是加密的，界面会显示旧服务器的「加密」并提示去输一个
                // 用不上的密码；测试连接失败时也还挂着旧服务器的「存在 · 1.0 KB」（审计 B36）。
                updateWebDav {
                    it.copy(
                        remoteEncrypted = null,
                        decryptPrompt = null,
                        remoteExists = null,
                        remoteSize = null,
                    )
                }
                val meta = webDavRepository.testConnection()
                // 「远端格式」以前只能等一次真实同步才更新（HEAD 只有元信息）。这里补一次
                // 256 字节的探测，让「保存并测试」之后就能显示明文 / 加密。
                val remoteFormat = if (meta.exists) webDavRepository.probeRemoteFormat() else null
                updateWebDav {
                    it.copy(
                        connectionVerified = true,
                        busy = false,
                        lastResult = if (meta.exists) {
                            tr("连接成功，远端已有备份（%d 字节）", "Connected — a backup exists on the server (%d bytes)", meta.size)
                        } else {
                            tr("连接成功，远端文件尚不存在", "Connected — no backup on the server yet")
                        },
                        remoteExists = meta.exists,
                        remoteSize = meta.size,
                        remoteEncrypted = remoteFormat,
                    )
                }
            } catch (t: Throwable) {
                updateWebDav {
                    it.copy(
                        connectionVerified = false,
                        busy = false,
                        error = t.message ?: tr("WebDAV 配置保存失败", "Could not save WebDAV settings"),
                    )
                }
            }
        }
    }

    fun clearWebDavConfig() {
        viewModelScope.launch {
            updateWebDav { it.copy(busy = true, error = null) }
            try {
                webDavRepository.clear()
                updateWebDav {
                    it.copy(
                        busy = false,
                        lastResult = tr("已清除 WebDAV 连接", "WebDAV connection cleared"),
                        remoteExists = null,
                        remoteSize = null,
                        remoteEncrypted = null,
                        decryptPrompt = null,
                        conflict = null,
                    )
                }
            } catch (t: Throwable) {
                updateWebDav {
                    it.copy(busy = false, connectionVerified = null, error = t.message ?: tr("清除失败", "Clear failed"))
                }
            }
        }
    }

    fun testWebDav() {
        viewModelScope.launch {
            updateWebDav { it.copy(busy = true, error = null) }
            try {
                val meta = webDavRepository.testConnection()
                updateWebDav {
                    it.copy(
                        connectionVerified = true,
                        busy = false,
                        lastResult = if (meta.exists) {
                            tr("连接成功，远端已有备份", "Connected — a backup exists on the server")
                        } else {
                            tr("连接成功，远端文件尚不存在", "Connected — no backup on the server yet")
                        },
                        remoteExists = meta.exists,
                        remoteSize = meta.size,
                    )
                }
            } catch (t: Throwable) {
                val message = t.message ?: tr("连接失败", "Connection failed")
                recordWebDavFailure(t, message)
                updateWebDav { it.copy(busy = false, connectionVerified = false, error = message) }
            }
        }
    }

    /** 智能同步：比较本地与远端，自动上传/下载，冲突时弹选择。 */
    fun webDavSyncNow() {
        if (_state.value.demo) {
            updateWebDav { it.copy(error = tr("演示模式不支持 WebDAV 同步，请先退出演示", "WebDAV sync is not available in demo mode. Exit the demo first.")) }
            return
        }
        viewModelScope.launch { runWebDavSync() }
    }

    /** 强制把本地备份覆盖到远端（用户确认后）；沿用已保存的加密配置决定明文/密文。 */
    fun webDavUpload() {
        if (_state.value.demo) {
            updateWebDav { it.copy(error = tr("演示模式不支持 WebDAV 同步，请先退出演示", "WebDAV sync is not available in demo mode. Exit the demo first.")) }
            return
        }
        viewModelScope.launch {
            updateWebDav { it.copy(busy = true, error = null, lastResult = null, remoteEncrypted = null) }
            try {
                // 与自动同步共用一把锁：避免两路并发 PUT 与 markSynced 乱序。
                webDavRepository.syncMutex.withLock {
                    val epoch = webDavRepository.configEpoch()
                    val localJson = repository.exportBackup()
                    val localHash = withContext(Dispatchers.IO) { webDavRepository.plainHash(localJson) }
                    val meta = webDavRepository.uploadLedger(localJson, force = true)
                    ensureWebDavConfigUnchanged(epoch)
                    val encrypted = webDavRepository.hasEncryptionPassword()
                    webDavRepository.markSynced(meta.etag, localHash, localHash)
                    webDavRepository.saveBaseline(localJson)
                    updateWebDav {
                        it.copy(
                            busy = false,
                            lastResult = tr("已上传并覆盖远端备份", "Uploaded and overwrote the remote backup"),
                            remoteExists = true,
                            remoteSize = meta.size,
                            remoteEncrypted = encrypted,
                            decryptPrompt = null,
                            conflict = null,
                        )
                    }
                }
            } catch (t: Throwable) {
                val message = t.message ?: tr("上传失败", "Upload failed")
                recordWebDavFailure(t, message)
                updateWebDav { it.copy(busy = false, error = message) }
            }
        }
    }

    /** 从远端恢复：MERGE 只新增；REPLACE 覆盖本地。远端加密且本机无密码时弹密码框。 */
    fun webDavDownload(mode: WebDavDownloadMode) {
        if (_state.value.demo) {
            updateWebDav { it.copy(error = tr("演示模式不支持 WebDAV 同步，请先退出演示", "WebDAV sync is not available in demo mode. Exit the demo first.")) }
            return
        }
        viewModelScope.launch {
            updateWebDav { it.copy(busy = true, error = null, lastResult = null) }
            try {
                // 与自动同步共用一把锁：覆盖本地前 repository.replace 会先写本地快照，可回滚。
                webDavRepository.syncMutex.withLock {
                    // #3：CAS 基准必须在**发起 GET 之前**取。以前是下载回来之后才取，于是
                    // 「下载期间用户新记的那笔」已经进了基准，覆盖照做、那笔直接消失。
                    val expected = repository.garage.value ?: repository.load()
                    val epoch = webDavRepository.configEpoch()
                    when (val fetched = webDavRepository.fetchLedger()) {
                        is WebDavFetchResult.NotFound -> {
                            updateWebDav {
                                it.copy(
                                    busy = false,
                                    error = tr("远端没有备份文件，请先上传", "No backup on the server. Upload one first."),
                                    remoteExists = false,
                                    remoteSize = null,
                                    remoteEncrypted = null,
                                )
                            }
                        }
                        is WebDavFetchResult.PasswordRequired -> {
                            askWebDavDecryptPassword(
                                if (mode == WebDavDownloadMode.MERGE) PendingWebDavAction.DOWNLOAD_MERGE else PendingWebDavAction.DOWNLOAD_REPLACE,
                            )
                        }
                        is WebDavFetchResult.Found -> {
                            val text = fetched.ledger.text
                            ensureWebDavConfigUnchanged(epoch)
                            val applied = applyRemoteBackup(text, mode, expected)
                            // 同步状态的哈希必须来自**实际写入的账本**：以前在这里重新
                            // exportBackup()，会把覆盖后另一笔本地修改也算成「已同步」。
                            val appliedJson = withContext(Dispatchers.IO) { BackupCodec.encode(applied) }
                            val localHash = withContext(Dispatchers.IO) { webDavRepository.plainHash(appliedJson) }
                            val remoteHash = withContext(Dispatchers.IO) { webDavRepository.plainHash(text) }
                            ensureWebDavConfigUnchanged(epoch)
                            webDavRepository.markSynced(fetched.meta.etag, localHash, remoteHash)
                            webDavRepository.saveBaseline(appliedJson)
                            updateWebDav {
                                it.copy(
                                    busy = false,
                                    lastResult = if (mode == WebDavDownloadMode.MERGE) {
                                        tr("已从远端合并备份", "Merged the remote backup")
                                    } else {
                                        tr("已用远端备份覆盖本地（可在 备份与还原 回滚）", "Replaced local data with the remote backup (roll back in Backup & restore)")
                                    },
                                    remoteExists = true,
                                    remoteSize = fetched.bytes.size.toLong(),
                                    remoteEncrypted = fetched.ledger is RemoteLedger.Decrypted,
                                    decryptPrompt = null,
                                    conflict = null,
                                )
                            }
                        }
                    }
                }
            } catch (t: Throwable) {
                val message = t.message ?: tr("下载失败", "Download failed")
                recordWebDavFailure(t, message)
                updateWebDav { it.copy(busy = false, error = message) }
            }
        }
    }

    /** 冲突：保留本地/远端/合并。 */
    fun resolveWebDavConflict(choice: WebDavConflictChoice) {
        updateWebDav { it.copy(conflict = null) }
        when (choice) {
            WebDavConflictChoice.KEEP_LOCAL -> webDavUpload()
            WebDavConflictChoice.KEEP_REMOTE -> webDavDownload(WebDavDownloadMode.REPLACE)
            WebDavConflictChoice.MERGE -> {
                if (_state.value.demo) {
                    updateWebDav { it.copy(error = tr("演示模式不支持 WebDAV 同步，请先退出演示", "WebDAV sync is not available in demo mode. Exit the demo first.")) }
                    return
                }
                viewModelScope.launch {
                    updateWebDav { it.copy(busy = true, error = null) }
                    try {
                        webDavRepository.syncMutex.withLock {
                            val expected = repository.garage.value ?: repository.load()
                            val epoch = webDavRepository.configEpoch()
                            when (val fetched = webDavRepository.fetchLedger()) {
                                is WebDavFetchResult.NotFound -> {
                                    updateWebDav { it.copy(busy = false, error = tr("远端备份已不存在，请重新同步", "The remote backup no longer exists. Sync again.")) }
                                }
                                is WebDavFetchResult.PasswordRequired -> {
                                    askWebDavDecryptPassword(PendingWebDavAction.MERGE_CONFLICT)
                                }
                                is WebDavFetchResult.Found -> {
                                    val text = fetched.ledger.text
                                    // 合并基准同样取在 GET 之前（与手动下载一致）。
                                    val current = expected
                                    // 记录级三向合并（有基线时按每条记录的 updatedAt 裁决）；无基线时降级为
                                    // 「本机优先 + 只增」，与自动同步同一套逻辑，避免手动合并丢修改。
                                    val base = withContext(Dispatchers.IO) {
                                        runCatching {
                                            webDavRepository.readBaseline()?.let { BackupCodec.decode(it) }
                                        }.getOrNull()
                                    }
                                    val remote = withContext(Dispatchers.IO) { BackupCodec.decode(text) }
                                    val outcome = withContext(Dispatchers.IO) {
                                        SyncMerge.mergeGarage(
                                            base = base,
                                            local = current,
                                            remote = remote,
                                            now = System.currentTimeMillis(),
                                        )
                                    }
                                    // 与自动同步一致：只有本地仍是同步开始时的快照才写回；期间用户又记了一笔就放弃。
                                    val applied = repository.replaceIfUnchanged(current, outcome.garage)
                                        ?: throw IllegalStateException(
                                            tr(
                                                "同步期间本地又有新修改，已放弃本次合并，请重试",
                                                "Local changes arrived during sync — this merge was skipped, try again",
                                            ),
                                        )
                                    val mergedJson = withContext(Dispatchers.IO) { BackupCodec.encode(applied) }
                                    val mergedHash = withContext(Dispatchers.IO) { webDavRepository.plainHash(mergedJson) }
                                    ensureWebDavConfigUnchanged(epoch)
                                    // #4：有 ETag 就用 If-Match 条件写，412 说明另一台设备刚提交了修改，
                                    // 不能再无条件覆盖；服务器不给 ETag 时只能覆盖，但先把远端存一份。
                                    val etag = fetched.meta.etag
                                    val remoteProtected = if (etag == null) {
                                        withContext(Dispatchers.IO) { webDavRepository.saveRemoteFallback(fetched.bytes) } != null
                                    } else {
                                        false
                                    }
                                    val meta = try {
                                        webDavRepository.uploadLedger(mergedJson, force = etag == null, expectedEtag = etag)
                                    } catch (e: WebDavPreconditionFailedException) {
                                        throw IllegalStateException(
                                            tr(
                                                "另一台设备刚上传了修改，本次合并已放弃，请重新合并",
                                                "Another device uploaded changes — this merge was skipped, merge again",
                                            ),
                                        )
                                    }
                                    ensureWebDavConfigUnchanged(epoch)
                                    webDavRepository.markSynced(meta.etag, mergedHash, mergedHash)
                                    webDavRepository.saveBaseline(mergedJson)
                                    updateWebDav {
                                        it.copy(
                                            busy = false,
                                            lastResult = SyncMessages.merged(
                                                outcome.summary,
                                                noBaseline = base == null,
                                            ) + if (remoteProtected) {
                                                tr(
                                                    "（服务器不支持条件写入，已在本机保留一份被覆盖的远端数据）",
                                                    " (the server does not support conditional writes — a copy of the overwritten remote data was kept on this device)",
                                                )
                                            } else {
                                                ""
                                            },
                                            remoteExists = true,
                                            remoteSize = meta.size,
                                            remoteEncrypted = fetched.ledger is RemoteLedger.Decrypted,
                                            decryptPrompt = null,
                                        )
                                    }
                                }
                            }
                        }
                    } catch (t: Throwable) {
                        updateWebDav { it.copy(busy = false, error = t.message ?: tr("合并失败", "Merge failed")) }
                    }
                }
            }
        }
    }

    fun dismissWebDavConflict() {
        updateWebDav { it.copy(conflict = null) }
    }

    fun dismissWebDavMessage() {
        updateWebDav { it.copy(error = null, lastResult = null) }
    }

    /**
     * 提交解密密码：先用 [LedgerCrypto] 对已缓存的远端信封做本地校验，
     * **验证成功才落库**（保存加密密码 = 开启加密上传，防止后续把远端降级成明文），然后重跑待办动作。
     */
    fun submitWebDavDecryptPassword(password: String) {
        val prompt = _state.value.webDav.decryptPrompt ?: return
        if (password.isBlank()) {
            updateWebDav {
                it.copy(decryptPrompt = prompt.copy(error = tr("请输入加密密码", "Enter the encryption password")))
            }
            return
        }
        if (_state.value.demo) {
            updateWebDav {
                it.copy(decryptPrompt = prompt.copy(error = tr("演示模式不支持 WebDAV 同步，请先退出演示", "WebDAV sync is not available in demo mode. Exit the demo first.")))
            }
            return
        }
        viewModelScope.launch {
            updateWebDav { it.copy(busy = true, error = null, decryptPrompt = prompt.copy(error = null)) }
            val envelope = webDavRepository.cachedEncryptedRemoteBytes()?.toString(Charsets.UTF_8)
            if (envelope == null || !LedgerCrypto.isEncrypted(envelope)) {
                updateWebDav {
                    it.copy(
                        busy = false,
                        decryptPrompt = prompt.copy(error = tr("远端数据已变化，请重新同步", "The remote data has changed — sync again")),
                    )
                }
                return@launch
            }
            val decryptError = try {
                LedgerCrypto.decryptIfEncrypted(envelope, password)
                null
            } catch (t: Throwable) {
                t.message ?: tr("解密失败，请重试", "Decryption failed — try again")
            }
            if (decryptError != null) {
                // 密码错误不落库，只把错误写进弹层。
                updateWebDav { it.copy(busy = false, decryptPrompt = prompt.copy(error = decryptError)) }
                return@launch
            }
            try {
                webDavRepository.saveEncryptionPassword(password)
            } catch (t: Throwable) {
                updateWebDav {
                    it.copy(
                        busy = false,
                        decryptPrompt = prompt.copy(error = t.message ?: tr("加密密码保存失败", "Could not save the encryption password")),
                    )
                }
                return@launch
            }
            updateWebDav { it.copy(busy = false, decryptPrompt = null, remoteEncrypted = true) }
            // 重跑刚才被密码拦住的动作。
            when (prompt.pending) {
                PendingWebDavAction.DOWNLOAD_REPLACE -> webDavDownload(WebDavDownloadMode.REPLACE)
                PendingWebDavAction.DOWNLOAD_MERGE -> webDavDownload(WebDavDownloadMode.MERGE)
                PendingWebDavAction.SYNC -> webDavSyncNow()
                PendingWebDavAction.MERGE_CONFLICT -> resolveWebDavConflict(WebDavConflictChoice.MERGE)
            }
        }
    }

    /** 关闭解密密码弹层（保持现状，不做任何同步）。 */
    fun cancelWebDavDecrypt() {
        updateWebDav { it.copy(decryptPrompt = null, busy = false) }
    }

    /** 远端加密但本机没有密码：记录待办动作并弹密码框，不报错。 */
    private fun askWebDavDecryptPassword(pending: PendingWebDavAction) {
        updateWebDav {
            it.copy(
                busy = false,
                error = null,
                decryptPrompt = WebDavDecryptPrompt(pending),
                remoteEncrypted = true,
            )
        }
    }

    /** 开启/关闭 WebDAV 自动同步；开启后立即尝试一次。 */
    fun setWebDavAutoSync(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setWebDavAutoSync(enabled)
            if (enabled) requestAutoSync()
        }
    }

    /**
     * 每次进入前台调用一次（冷启动 + 从后台回来）。
     *
     * 回前台是一道「可恢复」信号：上次网络/服务器失败留下的退避在这里清零；
     * 15 秒内重复回前台（例如选图 / 分享面板返回）不重复拉取，避免无意义的网络请求。
     */
    fun maybeAutoSyncOnOpen() {
        viewModelScope.launch {
            webDavAutoSyncEngine.resetBackoff()
            val enabled = settingsRepository.settings.first().webDavAutoSync
            if (!enabled || _state.value.demo || !webDavRepository.canSync()) return@launch
            val now = System.currentTimeMillis()
            if (now - lastForegroundSyncAt < FOREGROUND_SYNC_MIN_INTERVAL_MS) return@launch
            lastForegroundSyncAt = now
            requestAutoSync()
        }
    }

    /** 排队一次自动同步（取消排队中的重试，保证同一时刻只有一轮）。 */
    private fun requestAutoSync() {
        if (!foreground) return
        autoSyncRetryJob?.cancel()
        autoSyncRetryJob = null
        autoSyncJob?.cancel()
        autoSyncJob = viewModelScope.launch { autoSync() }
    }

    /**
     * 失败后按引擎的退避安排一次**定时重试**（#19）。
     *
     * 以前只记下「最早可重试时间」，没有任何调度者：应用一直前台、用户也不操作时，
     * 网络恢复了也永远停在失败状态，要等下一次记账 / 回前台 / 手动同步。
     */
    private fun scheduleAutoSyncRetry() {
        if (!foreground) return
        val wait = webDavAutoSyncEngine.backoffRemainingMillis()
        if (wait <= 0L) return
        autoSyncRetryJob?.cancel()
        autoSyncRetryJob = viewModelScope.launch {
            delay(wait)
            if (foreground) autoSync()
        }
    }

    private suspend fun autoSync() {
        if (_state.value.demo) return
        if (!foreground) return
        val outcome = webDavAutoSyncEngine.sync()
        if (outcome.kind == AutoSyncOutcome.Kind.SKIPPED) return
        if (outcome.kind == AutoSyncOutcome.Kind.CONFLICT) {
            _state.value = _state.value.copy(
                message = tr("自动同步发现冲突，请到 设置 → WebDAV 同步 手动处理", "Auto sync found a conflict. Resolve it in Settings → WebDAV sync."),
            )
        }
        if (outcome.kind == AutoSyncOutcome.Kind.NEEDS_PASSWORD) {
            // 自动同步不弹密码框，只提示用户去设置页输入。
            _state.value = _state.value.copy(message = outcome.message)
        }
        updateWebDav {
            it.copy(
                lastResult = outcome.message,
                error = if (outcome.kind == AutoSyncOutcome.Kind.ERROR) outcome.message else it.error,
                remoteEncrypted = when (outcome.kind) {
                    AutoSyncOutcome.Kind.NEEDS_PASSWORD -> true
                    else -> it.remoteEncrypted
                },
            )
        }
        if (outcome.kind == AutoSyncOutcome.Kind.ERROR) scheduleAutoSyncRetry()
    }

    private suspend fun runWebDavSync() {
        updateWebDav { it.copy(busy = true, error = null, lastResult = null, conflict = null) }
        // 手动同步永远立即尝试（不受上次失败的退避限制）。
        webDavAutoSyncEngine.resetBackoff()
        val outcome = webDavAutoSyncEngine.sync(recordAutoResult = false, ignoreBackoff = true)
        if (outcome.kind == AutoSyncOutcome.Kind.NEEDS_PASSWORD) {
            // 手动路径：弹密码框而不是报错。
            askWebDavDecryptPassword(PendingWebDavAction.SYNC)
            return
        }
        updateWebDav {
            it.copy(
                busy = false,
                lastResult = outcome.message,
                conflict = if (outcome.kind == AutoSyncOutcome.Kind.CONFLICT) {
                    WebDavConflict(localChanged = true, remoteChanged = true, detail = outcome.message)
                } else {
                    it.conflict
                },
                error = if (outcome.kind == AutoSyncOutcome.Kind.ERROR) outcome.message else null,
            )
        }
    }

    private suspend fun applyRemoteBackup(
        text: String,
        mode: WebDavDownloadMode,
        expected: Garage,
    ): Garage = withContext(Dispatchers.IO) {
        val next = when (mode) {
            WebDavDownloadMode.MERGE -> BackupCodec.restore(expected, text)
            WebDavDownloadMode.REPLACE -> BackupCodec.decode(text)
        }
        // 只有本地仍是「发起 GET 之前」的快照才覆盖：下载期间新记的那笔必须保住（#3）。
        repository.replaceIfUnchanged(expected, next)
            ?: throw IllegalStateException(
                tr(
                    "下载期间本地又有新记录，已放弃本次覆盖，请重试",
                    "New records arrived while downloading — this overwrite was skipped, try again",
                ),
            )
    }

    /** 配置代际校验：中途换了地址 / 账号 / 密码，本轮同步作废（#10）。 */
    private fun ensureWebDavConfigUnchanged(epoch: Int) {
        if (webDavRepository.configEpoch() != epoch) {
            throw IllegalStateException(
                tr(
                    "WebDAV 配置在同步过程中被修改，本次同步已中止，请重试",
                    "The WebDAV settings changed during the sync — this run was aborted, try again",
                ),
            )
        }
    }

    /**
     * 记录一次手动 WebDAV 失败（UX6）。
     *
     * 自动同步的失败由引擎持久化；手动「上传 / 下载」以前只在本次会话的 `error` 里，
     * 退出页面就没了，「我的」页也看不到。这里同样落一份带分类的异常快照。
     */
    private suspend fun recordWebDavFailure(t: Throwable, message: String) {
        runCatching {
            webDavRepository.recordSyncOutcome(
                WebDavProblem(
                    kind = WebDavProblemKind.ERROR,
                    message = message,
                    at = System.currentTimeMillis(),
                    category = classifyWebDavFailure(t),
                ),
            )
        }
    }

    /**
     * 是不是「新装自带的空白占位车」：没有记录、没有提醒，车辆字段全空。
     *
     * 只有这种车才允许被首次建车向导原地填充；有真实数据的车必须走显式的「添加车辆」。
     */
    private fun isPlaceholderCar(ledger: Ledger): Boolean {
        val vehicle = ledger.vehicle
        return ledger.records.isEmpty() &&
            ledger.reminders.isEmpty() &&
            vehicle.plate.isBlank() &&
            vehicle.model.isBlank() &&
            (vehicle.startKm ?: 0.0) == 0.0 &&
            vehicle.currentKm == 0.0 &&
            vehicle.companionDate.isNullOrBlank() &&
            vehicle.image.isNullOrBlank()
    }

    /**
     * 车辆图片尺寸闸门（1.0 审查 #25）。
     *
     * 备份里的超尺寸图片会被静默丢掉（数据优先）；用户主动上传时必须明确告诉他原因，
     * 否则会以为「上传成功但首页没变」。
     */
    private fun rejectOversizedVehicleImage(vehicle: Vehicle): Boolean {
        val problem = ImageGuard.problem(vehicle.image) ?: return false
        _state.value = _state.value.copy(message = problem)
        return true
    }

    private fun updateWebDav(transform: (WebDavUiState) -> WebDavUiState) {
        _state.value = _state.value.copy(webDav = transform(_state.value.webDav))
    }

    // ---------- 确认弹层 ----------

    fun confirm(request: PendingConfirm) {
        _state.value = _state.value.copy(confirm = request)
    }

    fun dismissConfirm() {
        _state.value = _state.value.copy(confirm = null)
    }

    fun runConfirm() {
        val action = _state.value.confirm?.action
        _state.value = _state.value.copy(confirm = null)
        action?.invoke()
    }

    // ---------- 工具 ----------

    private fun updateActive(garage: Garage, transform: (Ledger) -> Ledger): Garage {
        val active = garage.activeCar ?: return garage
        val updated = transform(active)
        return garage.copy(cars = garage.cars.map { if (it.id == active.id) updated else it })
    }

    /**
     * 按车辆 id 变换（[carId] 为 null 时取当前车）。
     *
     * UX5：编辑非当前车辆时不能靠 `updateActive` —— 那样要么写错车，要么先把当前车切走；
     * 这里按 id 定位，当前车不变。
     */
    private fun updateCar(garage: Garage, carId: String?, transform: (Ledger) -> Ledger): Garage {
        val target = carId?.let { id -> garage.cars.firstOrNull { it.id == id } } ?: garage.activeCar ?: return garage
        val updated = transform(target)
        return garage.copy(cars = garage.cars.map { if (it.id == target.id) updated else it })
    }

    /**
     * 动力类型切换后的账本迁移（设计 §6.3）。
     *
     * 1. `servicePlan` 只丢弃旧动力类型专属的 key（燃油↔纯电、插混的「三电诊断」等）：
     *    共用 key 的用户周期覆盖与自定义 key 保留（与 `resolveServicePlan` 的取舍一致）；
     * 2. [pruneReminders] 时删除未完成、且只属于旧动力类型的提醒（按旧方案 key / 旧方案独有标题）；
     *    已完成提醒与费用记录保留为历史；
     * 3. `currentKm / startKm / records` 不动。
     *
     * 保留/丢弃集合由 [defaultServicePlan] 按动力类型现算：
     * `fuel` / `hev` → 12 项、`phev` → 13 项（燃油 12 项 + 三电诊断）、`ev` → 6 项。
     */
    private fun migratePowertrain(
        ledger: Ledger,
        fromPowertrain: String,
        toPowertrain: String,
        pruneReminders: Boolean,
    ): Ledger {
        if (fromPowertrain == toPowertrain) return ledger
        val oldPlan = defaultServicePlan(fromPowertrain)
        val newPlan = defaultServicePlan(toPowertrain)
        val oldKeys = oldPlan.map { it.key }.toSet()
        val newKeys = newPlan.map { it.key }.toSet()
        val staleKeys = oldKeys - newKeys
        // 旧方案独有的项目标题（标题可能同名不同 key，如燃油「制动液」/纯电「刹车油」）。
        val newTitles = newPlan.mapNotNull { it.title }.toSet()
        val staleTitles = oldPlan.mapNotNull { it.title }.filter { it !in newTitles }.toSet()
        val plan = ledger.servicePlan?.filter { it.key in newKeys || it.key !in oldKeys }
        val reminders = if (pruneReminders) {
            ledger.reminders.filterNot { reminder ->
                reminder.done != true &&
                    (reminder.presetKey?.let { it in staleKeys } == true || reminder.title in staleTitles)
            }
        } else {
            ledger.reminders
        }
        return ledger.copy(servicePlan = plan, reminders = reminders)
    }

    companion object {
        /** 回前台同步的最小间隔：避免 OCR 选图、分享面板等短时离开后台就重新拉一次远端。 */
        private const val FOREGROUND_SYNC_MIN_INTERVAL_MS = 15_000L

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                MileNoteViewModel(
                    container.garageRepository,
                    container.settingsRepository,
                    container.webDavRepository,
                    container.webDavAutoSyncEngine,
                )
            }
        }
    }
}
