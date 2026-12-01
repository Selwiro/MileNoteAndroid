package com.milenote.android.ui.screens.importer

import android.net.Uri
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.milenote.android.domain.backup.ImportUndo
import com.milenote.android.domain.calc.Categories
import com.milenote.android.domain.calc.ODOMETER_REQUIRED_CATEGORIES
import com.milenote.android.domain.calc.mergeFuelBatch
import com.milenote.android.domain.calc.mergeImported
import com.milenote.android.domain.import.ImportItem
import com.milenote.android.domain.import.detectMap
import com.milenote.android.domain.import.file.SpreadsheetData
import com.milenote.android.domain.model.Ledger
import com.milenote.android.domain.model.hasFuel
import com.milenote.android.domain.model.isEv
import com.milenote.android.domain.model.powertrainKey
import com.milenote.android.i18n.DataLabels
import com.milenote.android.i18n.vehicleCountText
import com.milenote.android.i18n.vehiclesText
import com.milenote.android.i18n.recordsText
import com.milenote.android.i18n.remindersText
import com.milenote.android.i18n.tr
import com.milenote.android.ui.MileNoteViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 导入向导的状态机与全部业务动作。
 *
 * 只依赖 VM 暴露的 2 个公开方法（`applyImport` / `restoreBackup`）
 * 与 domain 的纯函数；文件读取、字段映射、预览、油费口径选择都在本类完成。
 */
@Stable
internal class ImportWizardState(
    private val vm: MileNoteViewModel,
    private val scope: CoroutineScope,
    private val context: android.content.Context,
) {
    // ---------- 导航与通用状态 ----------

    /** 0=选择来源，1=读取与预览，2=完成。 */
    var step by mutableIntStateOf(0)
        private set

    var source by mutableStateOf<ImportSource?>(null)
        private set

    /** 目标车辆；null 表示跟随当前车。 */
    var targetCarId by mutableStateOf<String?>(null)
        private set

    /** 多工作表会话进度；单表文件只有一个元素。 */
    var sheetProgress by mutableStateOf<List<SheetProgress>>(emptyList())
        private set

    /** 会话级提示（例如撤销结果），显示在预览 / 结果页顶部。 */
    var sessionMessage by mutableStateOf<String?>(null)
        private set

    /**
     * 本会话内刚新建、但 VM 的账本更新还没回灌到 Compose 的自定义分类。
     *
     * 新建分类后立即用它校验 / 显示，避免出现一瞬间的「请选择汽车费用分类」。
     * 目标车切换或换文件时清空。
     */
    var createdCategories by mutableStateOf<List<String>>(emptyList())
        private set

    /** 撤销上一步后优先恢复的工作表（否则「继续下一张」会跳到更早的待导入表）。 */
    private var resumeSheetName: String? = null

    init {
        targetCarId = vm.state.value.activeCar?.id
    }

    /** 是否由系统分享进入（用于顶部「来自分享」提示）。 */
    var fromShare by mutableStateOf(false)
        private set

    /** 分享来源的展示文件名；未分享时为空。 */
    var sharedFileName by mutableStateOf("")
        private set

    var busy by mutableStateOf(false)
        private set

    var busyMessage by mutableStateOf<String?>(null)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    // ---------- 文件 / 表格 ----------

    var picked by mutableStateOf<PickedFile?>(null)
        private set

    var sheetData by mutableStateOf<SpreadsheetData?>(null)
        private set

    var sheetNames by mutableStateOf<List<String>>(emptyList())
        private set

    var mapping by mutableStateOf<Map<String, Int?>>(emptyMap())
        private set

    // ---------- 费用导入预览 ----------

    var tableItems by mutableStateOf<List<ImportItem>>(emptyList())
        private set

    /** 与现有账本重复的预览行下标（仅展示，实际由 merge 判重）。 */
    var duplicates by mutableStateOf<Set<Int>>(emptySet())
        private set

    /**
     * 每张工作表各自保留「取消勾选」。
     *
     * 以前是全局一份，切表后 A 表的勾选会落到 B 表相同下标上。
     */
    private var excludedBySheet by mutableStateOf<Map<String, Set<Int>>>(emptyMap())

    /**
     * 每张工作表各自保留「逐行修改」（键为原始文件行号 [ImportItem.row]）。
     *
     * 以前是全局一份：手动切表会把 A 表的修改带到 B 表；继续下一张 / 撤销后
     * 又会把上一张的修改清掉。按表存后，切表、撤销、再回来都还在。
     */
    private var rowEditsBySheet by mutableStateOf<Map<String, Map<Int, ImportRowEdit>>>(emptyMap())

    /** 当前工作表名；空串表示还没读到表。 */
    private val currentSheetKey: String get() = sheetData?.activeSheet.orEmpty()

    /** 当前工作表取消勾选的行下标。 */
    var excluded: Set<Int>
        get() = excludedBySheet[currentSheetKey].orEmpty()
        private set(value) {
            excludedBySheet = excludedBySheet + (currentSheetKey to value)
        }

    /** 当前工作表逐行修改，键为原始文件行号（[ImportItem.row]）。 */
    var rowEdits: Map<Int, ImportRowEdit>
        get() = rowEditsBySheet[currentSheetKey].orEmpty()
        private set(value) {
            rowEditsBySheet = rowEditsBySheet + (currentSheetKey to value)
        }

    /** 本次会话的导入顺序；撤销按它倒序，而不是按工作表名顺序。 */
    private var importedSheetOrder by mutableStateOf<List<String>>(emptyList())

    var fuelConflict by mutableStateOf<com.milenote.android.domain.calc.FuelBatchConflict?>(null)
        private set

    var fuelBasis by mutableStateOf("bear")
        private set

    var defaultCategory by mutableStateOf("")
        private set

    // ---------- 备份 ----------

    var backupPreview by mutableStateOf<BackupPreview?>(null)
        private set

    private var backupText: String? = null

    // ---------- 结果 ----------

    var result by mutableStateOf<WizardResult?>(null)
        private set

    /**
     * 本次导入的逆操作参数（#5）。
     *
     * 以前存的是导入前整库快照，撤销会把导入后同步下来的远端记录一起抹掉；现在只记
     * 「这次导入改过哪些记录 / 提醒」，撤销时逐条反做。
     */
    var undo by mutableStateOf<ImportUndo?>(null)
        private set

    /** 结果页据此显示「撤销上一步」。 */
    val canUndoImport: Boolean
        get() = canUndoLastStep

    /**
     * 本次会话里**当前目标车**新增 / 更新过的记录编号（结果页「查看本次记录」用）。
     *
     * 多表会话可能导入到不同车辆；费用明细页只看当前车，所以只聚合当前目标车的编号，
     * 避免按钮写「本次 N 条」却只能看到其中一部分。
     */
    val importedRecordIds: Set<String>
        get() {
            val carId = targetCarId ?: vm.state.value.activeCar?.id ?: return emptySet()
            return sheetProgress
                .filter { it.targetCarId == carId }
                .flatMap { it.recordIds }
                .toSet()
        }

    private var previewGeneration = 0

    /** 单行勾选触发的油费冲突计算序号；切表 / 新预览后旧结果直接丢弃。 */
    private var fuelConflictSeq = 0

    /** 当前所有车辆（目标车下拉用）。 */
    val cars: List<Ledger> get() = vm.state.value.garage?.cars.orEmpty()

    /** 本次导入的目标车；id 失效时回退当前车。 */
    val targetLedger: Ledger? get() = cars.firstOrNull { it.id == targetCarId } ?: vm.state.value.activeCar

    val targetCarName: String
        get() {
            val vehicle = targetLedger?.vehicle ?: return ""
            val name = DataLabels.vehicleName(vehicle.name)
            return if (vehicle.plate.isBlank()) name else "$name · ${vehicle.plate.trim()}"
        }

    val targetIsEv: Boolean get() = targetLedger?.isEv == true

    val targetIsActiveCar: Boolean
        get() = targetCarId == null || targetCarId == vm.state.value.activeCar?.id

    val hasCars: Boolean get() = cars.isNotEmpty()

    val hasPendingSheets: Boolean get() = sheetProgress.any { it.status == SheetStatus.PENDING }

    val canUndoLastStep: Boolean
        get() = importedSheetOrder.any { name ->
            sheetProgress.any {
                it.name == name && it.status == SheetStatus.IMPORTED && it.undo != null
            }
        }

    /**
     * 当前工作表名推断出的车名（如 `示例车A-油耗记录` → `示例车A`）。
     *
     * 先按完整车名做分隔符边界匹配：车名本身带空格 / 连字符（如 `A-B`）时，
     * 不能简单截到第一个分隔符，否则会把已有车辆误判成「还没有这辆车」。
     */
    val suggestedCarName: String
        get() {
            val sheetName = sheetData?.activeSheet.orEmpty()
            return cars.firstOrNull { carMatchesSheetName(it.vehicle.name, sheetName) }
                ?.vehicle?.name
                ?.takeIf { it.isNotBlank() }
                ?: sheetVehicleName(sheetName)
        }

    /** 推断出的车名还没有对应车辆。 */
    val suggestedCarMissing: Boolean
        get() = source == ImportSource.BEAR &&
            suggestedCarName.isNotEmpty() &&
            cars.none { carMatchesSheetName(it.vehicle.name, sheetData?.activeSheet.orEmpty()) }

    private val ledger get() = targetLedger
    private val records get() = ledger?.records.orEmpty()
    private val customCategories get() = (ledger?.customCategories.orEmpty() + createdCategories).distinct()

    /** 行编辑 / 默认分类下拉用的分类列表（含本会话刚新建的）。 */
    val categoryOptions: List<String> get() = customCategories

    /** 当前车是否纯电（决定来源列表、字段标签与油费口径相关计算是否参与）。 */
    private val isEv: Boolean get() = ledger?.isEv == true

    /** 当前车是否有油箱（燃油 / HEV / PHEV）：决定是否走小熊/钱迹油费口径合并。 */
    private val hasFuelTank: Boolean get() = ledger?.vehicle?.hasFuel == true

    /** 当前车动力类型（`fuel` / `phev` / `ev`），行级能量种类按它判断。 */
    private val powertrain: String? get() = ledger?.vehicle?.powertrainKey

    /**
     * 当前预览是否是小熊油耗的「费用记录」表（有分类列，表头通常是「费用类型名称」）。
     *
     * 这类表按普通支出导入（分类来自费用类型名称），不再强制「油费」；
     * 界面据此显示默认分类下拉并隐藏油费口径说明。
     */
    val bearExpenseSheet: Boolean
        get() = source == ImportSource.BEAR && mapping["category"] != null

    // ---------- 来源与文件 ----------

    /**
     * 选择导入来源。
     *
     * @return false 表示当前动力类型不支持该来源（原因已写入 [error]，调用方不应再打开文件选择器）。
     */
    fun selectSource(value: ImportSource): Boolean {
        if (!hasCars) {
            error = tr(
                "还没有车辆，请先创建车辆信息，再进行导入",
                "Create a vehicle before importing",
            )
            return false
        }
        // 纯电目标车不提供小熊油耗（加油记录对纯电无意义）。
        if (isEv && value == ImportSource.BEAR) {
            error = tr(
                "纯电车辆不支持小熊油耗导入，请选择钱迹或完整备份",
                "Bear fuel imports aren't available for EVs — choose Qianji or a full backup",
            )
            return false
        }
        source = value
        resetFile()
        error = null
        return true
    }

    fun updateError(message: String?) {
        error = message
    }

    fun dismissSessionMessage() {
        sessionMessage = null
    }

    fun resetFile() {
        picked = null
        sheetData = null
        sheetNames = emptyList()
        mapping = emptyMap()
        tableItems = emptyList()
        duplicates = emptySet()
        excludedBySheet = emptyMap()
        rowEditsBySheet = emptyMap()
        importedSheetOrder = emptyList()
        fuelConflict = null
        defaultCategory = ""
        backupPreview = null
        backupText = null
        result = null
        undo = null
        sheetProgress = emptyList()
        sessionMessage = null
        createdCategories = emptyList()
        resumeSheetName = null
        error = null
        previewGeneration++
    }

    fun goBack(onClose: () -> Unit) {
        when (step) {
            0 -> onClose()
            1 -> {
                resetFile()
                fromShare = false
                sharedFileName = ""
                step = 0
            }
            else -> onClose()
        }
    }

    /** 读取 SAF URI 并解析；解析失败时保留 [picked] 供「重试」。 */
    suspend fun load(uri: Uri) {
        val src = source ?: run {
            error = tr("请先选择导入来源", "Select an import source first")
            return
        }
        // 1.0 UX 走查：第二份文件的预览会混入上一份的信息（表头 / 行数 / 工作表）。
        // 每次读新文件都先清干净文件级状态，再写这一次的解析结果。
        resetFile()
        // 手动换文件后不再处于「来自分享」，否则顶部会一直挂着分享提示。
        fromShare = false
        sharedFileName = ""
        busy = true
        busyMessage = tr("正在读取文件…", "Reading file…")
        error = null
        try {
            val name = queryDisplayName(context, uri) ?: tr("未命名文件", "Unnamed file")
            val isBackup = src == ImportSource.BACKUP
            val limit = if (isBackup) BACKUP_MAX_BYTES else TABLE_MAX_BYTES
            val limitMessage = if (isBackup) {
                tr(
                    "备份文件超过 %d MB，无法恢复",
                    "Backup file exceeds %d MB and can't be restored",
                    (BACKUP_MAX_BYTES / (1024 * 1024)).toInt(),
                )
            } else {
                tr("文件超过 10 MB，请拆分后再导入", "File exceeds 10 MB — split it before importing")
            }
            val size = queryFileSize(context, uri)
            if (size != null && size > limit) throw ImportFileException(limitMessage)
            val bytes = withContext(Dispatchers.IO) { readUriBytes(context, uri, limit, limitMessage) }
            if (bytes.isEmpty()) {
                throw ImportFileException(tr("文件是空的，请选择有效文件", "The file is empty — choose a valid file"))
            }
            // 按来源限制格式：小熊只有 .xls；钱迹只有 XLSX 或 JSON（含 .txt 的 JSON 导出）。
            sourceFileError(src, bytes)?.let { throw ImportFileException(it) }
            picked = PickedFile(name, bytes.size.toLong(), bytes)
            parsePicked(src, name, bytes)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.e("ImportWizard", "load(uri) failed", e)
            error = e.message ?: tr("读取文件失败，请重新选择", "Failed to read the file — pick it again")
        } finally {
            busy = false
            busyMessage = null
        }
    }

    /**
     * 系统分享（ACTION_SEND）进来时调用：自动识别来源并直接进入「读取与预览」。
     *
     * - 文本 / 文件字节统一走 [readSpreadsheet]（按文件签名识别 xlsx/xls，JSON 按内容识别）；
     * - 来源判断：表头「总里程/加油量/日期时间」→ 小熊；「时间/类型/金额」→ 钱迹；
     *   文件名/ MIME 兜底；无法判断默认钱迹（用户可在界面「重新选择来源」）；
     * - 识别来源后按来源限制格式（小熊只有 XLS；钱迹只有 XLSX / JSON），见 [sourceFileError]；
     * - 若分享内容像 Web 备份 JSON（version + vehicle/cars），按备份恢复处理。
     * - 10 MB / 20,000 行限制由 domain 校验，错误 message 可直接展示。
     */
    suspend fun loadShared(bytes: ByteArray, fileName: String, mimeType: String?) {
        if (busy) return
        fromShare = true
        sharedFileName = fileName.ifBlank { tr("分享导入", "Shared import") }
        // 分享进来也是新文件：先把上一份表头 / 预览 / 进度 / 行编辑清干净。
        // resetFile 不清 fromShare / sharedFileName，所以放在赋值之后。
        resetFile()
        source = null
        error = null
        if (bytes.isEmpty()) {
            error = tr("分享内容为空，无法导入", "Shared content is empty and can't be imported")
            return
        }
        busy = true
        busyMessage = tr("正在读取分享内容…", "Reading shared content…")
        try {
            val rawName = fileName.ifBlank { tr("分享导入", "Shared import") }
            // 几十 MB 级文本解码放到后台，避免主线程卡顿。
            val trimmed = withContext(Dispatchers.Default) {
                runCatching { decodeText(bytes) }.getOrNull()?.trim()
            }
            val textContent = trimmed.orEmpty()
            val jsonLike = textContent.startsWith("[") || textContent.startsWith("{")
            if (jsonLike && looksLikeBackupJson(textContent)) {
                if (bytes.size > BACKUP_MAX_BYTES) {
                    throw ImportFileException(
                        tr(
                    "备份文件超过 %d MB，无法恢复",
                    "Backup file exceeds %d MB and can't be restored",
                    (BACKUP_MAX_BYTES / (1024 * 1024)).toInt(),
                ),
                    )
                }
                val name = ensureExtension(rawName, "json")
                source = ImportSource.BACKUP
                picked = PickedFile(name, bytes.size.toLong(), bytes)
                val backupTextValue = textContent
                backupText = backupTextValue
                backupPreview = withContext(Dispatchers.Default) { inspectBackup(backupTextValue) }
                step = 1
                return
            }
            if (bytes.size > TABLE_MAX_BYTES) {
                throw ImportFileException(
                    tr("文件超过 10 MB，请拆分后再导入", "File exceeds 10 MB — split it before importing"),
                )
            }
            val name = ensureExtension(rawName, if (jsonLike) "json" else "csv")
            var data = withContext(Dispatchers.IO) {
                readSpreadsheet(bytes, name, allowJsonFallback = true)
            }
            val detected = detectSharedImportSource(name, data.headers, mimeType)
            // 纯电当前车拒绝小熊（加油）来源，避免把升/油费口径的数据导入纯电账本。
            if (isEv && detected == ImportSource.BEAR) {
                throw ImportFileException(
                    tr(
                        "纯电车辆不支持小熊油耗导入，请选择钱迹或完整备份",
                        "Bear fuel imports aren't available for EVs — choose Qianji or a full backup",
                    ),
                )
            }
            // 分享进来的文件同样按来源限制格式（内容判定，不受分享目标改名影响）。
            sourceFileError(detected, bytes)?.let { throw ImportFileException(it) }
            if (detected == ImportSource.CSV) {
                mileNoteCsvHeaderError(data.headers)?.let { throw ImportFileException(it) }
            }
            // 小熊 xlsx 常按车辆分表：优先当前车名对应的「油耗记录」表。
            if (detected == ImportSource.BEAR) {
                data = withContext(Dispatchers.IO) { withPreferredBearSheet(data, name, bytes) }
                bearHeaderError(data.headers)?.let { throw ImportFileException(it) }
            }
            source = detected
            picked = PickedFile(name, bytes.size.toLong(), bytes)
            setupSheet(data)
            if (detected == ImportSource.QIANJI) applyQianjiHeuristics()
            excluded = emptySet()
            fuelBasis = "bear"
            step = 1
            scheduleTablePreview()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.e("ImportWizard", "loadShared failed", e)
            error = e.message
                ?: tr("分享内容解析失败，请重试或手动选择文件", "Failed to parse the shared content — try again or pick a file manually")
        } finally {
            busy = false
            busyMessage = null
        }
    }

    /** 分享识别错误时回到来源选择；不清空账本，也不残留 shared 状态。 */
    fun chooseAnotherSource() {
        fromShare = false
        sharedFileName = ""
        source = null
        resetFile()
        step = 0
    }

    private fun ensureExtension(name: String, extension: String): String {
        val trimmed = name.trim().ifBlank { tr("分享导入", "Shared import") }
        val hasExtension = trimmed.substringAfterLast('.', "").isNotBlank()
        return if (hasExtension) trimmed else "$trimmed.$extension"
    }

    private fun looksLikeBackupJson(text: String): Boolean {
        val trimmed = text.trim()
        if (!trimmed.startsWith("{")) return false
        return trimmed.contains("\"version\"") &&
            (trimmed.contains("\"vehicle\"") || trimmed.contains("\"cars\""))
    }

    fun retry() {
        val src = source ?: return
        val file = picked ?: return
        scope.launch {
            busy = true
            busyMessage = tr("正在重新解析…", "Re-parsing…")
            error = null
            try {
                parsePicked(src, file.name, file.bytes)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e("ImportWizard", "retry failed", e)
                error = e.message ?: tr("解析失败，请检查文件格式", "Parsing failed — check the file format")
            } finally {
                busy = false
                busyMessage = null
            }
        }
    }

    private suspend fun parsePicked(src: ImportSource, name: String, bytes: ByteArray) {
        busy = true
        busyMessage = tr("正在解析文件…", "Parsing file…")
        error = null
        try {
            when (src) {
                ImportSource.BACKUP -> {
                    val text = withContext(Dispatchers.IO) { decodeText(bytes) }
                    val preview = withContext(Dispatchers.Default) { inspectBackup(text) }
                    backupText = text
                    backupPreview = preview
                    picked = PickedFile(name, bytes.size.toLong(), bytes)
                    step = 1
                }

                ImportSource.BEAR, ImportSource.QIANJI, ImportSource.CSV -> {
                    var data = withContext(Dispatchers.IO) {
                        readSpreadsheet(bytes, name, allowJsonFallback = src == ImportSource.QIANJI)
                    }
                    // 小熊 xlsx 常按车辆分表：优先当前车名对应的「油耗记录」表。
                    if (src == ImportSource.BEAR) {
                        data = withContext(Dispatchers.IO) { withPreferredBearSheet(data, name, bytes) }
                        bearHeaderError(data.headers)?.let { throw ImportFileException(it) }
                    }
                    // 里程志 CSV 按表头二次校验：扩展名不可信，缺列时给可读提示而不是导入成空账。
                    if (src == ImportSource.CSV) {
                        mileNoteCsvHeaderError(data.headers)?.let { throw ImportFileException(it) }
                    }
                    setupSheet(data)
                    if (src == ImportSource.QIANJI) applyQianjiHeuristics()
                    excluded = emptySet()
                    fuelBasis = "bear"
                    picked = PickedFile(name, bytes.size.toLong(), bytes)
                    step = 1
                    scheduleTablePreview()
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.e("ImportWizard", "parsePicked failed", e)
            error = e.message ?: tr("解析失败，请检查文件格式", "Parsing failed — check the file format")
        } finally {
            busy = false
            busyMessage = null
        }
    }

    /**
     * 小熊油耗 xlsx 多车导出：按当前车名预选工作表。
     *
     * 自动预选失败（表名读不到等）时保留第一张表，不影响用户在「工作表」下拉里手动切换。
     */
    private fun withPreferredBearSheet(
        data: SpreadsheetData,
        fileName: String,
        bytes: ByteArray,
    ): SpreadsheetData {
        val preferred = preferredBearSheet(ledger?.vehicle?.name.orEmpty(), data.sheetNames) ?: return data
        if (preferred == data.activeSheet) return data
        return runCatching {
            readSpreadsheetSheet(bytes, fileName, preferred, allowJsonFallback = false)
        }.getOrDefault(data)
    }

    private fun setupSheet(data: SpreadsheetData) {
        sheetData = data
        val names = data.sheetNames.ifEmpty {
            listOf(data.activeSheet).filter { it.isNotBlank() }
        }
        sheetNames = names
        // 换文件时重建会话进度；同一文件内切表时保留已导入 / 已跳过的状态。
        if (sheetProgress.map { it.name } != names) {
            sheetProgress = names.map { SheetProgress(it) }
            // 新文件的表名可能和上一份相同；文件级状态必须一起清，否则会继承旧编辑 / 进度。
            excludedBySheet = emptyMap()
            rowEditsBySheet = emptyMap()
            importedSheetOrder = emptyList()
        }
        if (targetCarId == null) targetCarId = vm.state.value.activeCar?.id
        ensureValidTargetForSource()
        mapping = detectMap(data.headers)
        defaultCategory = ""
    }

    /**
     * 目标车必须能接住当前来源：小熊油耗不能导入纯电车辆。
     * 目标车是纯电但还有其他油车时自动退到第一辆油车，避免选完来源后才报错。
     */
    private fun ensureValidTargetForSource() {
        if (source != ImportSource.BEAR || !targetIsEv) return
        val fuelCar = cars.firstOrNull { !it.isEv } ?: return
        if (fuelCar.id != targetCarId) createdCategories = emptyList()
        targetCarId = fuelCar.id
    }

    /**
     * 钱迹中文表头兜底：部分钱迹 Excel 导出的「分类」是账本大类（如「汽车」），
     * 真正的费用分类在「二级分类」；ID 列大写时也默认映射为记录唯一编号。
     * 只是默认映射，用户仍可在「调整字段匹配」里改回。
     */
    private fun applyQianjiHeuristics() {
        val headers = sheetData?.headers ?: return
        val values = mapping.toMutableMap()
        val secondLevel = headers.indexOfFirst { it.trim() == "二级分类" }
        if (secondLevel >= 0) {
            val currentHeader = values["category"]?.let { headers.getOrNull(it)?.trim() }
            if (currentHeader == null || currentHeader == "分类" || currentHeader == "类别" || currentHeader == "一级分类") {
                values["category"] = secondLevel
            }
        }
        if (values["sourceId"] == null) {
            val idIndex = headers.indexOfFirst { it.trim() == "ID" || it.trim() == "Id" || it.trim() == "iD" }
            if (idIndex >= 0) values["sourceId"] = idIndex
        }
        mapping = values
    }

    /** 切换 Excel 工作表（CSV / JSON 忽略）。 */
    fun switchSheet(name: String) {
        if (busy) return
        val file = picked ?: return
        val src = source ?: return
        val current = sheetData ?: return
        if (name == current.activeSheet) return
        resumeSheetName = null
        scope.launch {
            busy = true
            busyMessage = tr("正在读取工作表…", "Reading worksheet…")
            error = null
            try {
                val data = withContext(Dispatchers.IO) {
                    readSpreadsheetSheet(
                        bytes = file.bytes,
                        fileName = file.name,
                        sheetName = name,
                        allowJsonFallback = src == ImportSource.QIANJI,
                    )
                }
                // 先清掉上一张表的预览行，再换成新表；否则预览还没算完时
                // 「导入」按钮可能拿旧表的行、按新表名记进度。
                resetSheetPreviewState()
                setupSheet(data)
                if (src == ImportSource.QIANJI) applyQianjiHeuristics()
                scheduleTablePreview()
            } catch (e: Exception) {
                error = e.message ?: tr("读取工作表失败", "Failed to read the worksheet")
            } finally {
                busy = false
                busyMessage = null
            }
        }
    }

    // ---------- 费用导入：映射 / 选项 / 预览 ----------

    fun setMapping(field: String, index: Int?) {
        mapping = mapping + (field to index)
        scheduleTablePreview()
    }

    fun changeDefaultCategory(value: String) {
        defaultCategory = value
        scheduleTablePreview()
    }

    fun changeFuelBasis(value: String) {
        if (value in setOf("bear", "qianji", "both")) fuelBasis = value
    }

    /**
     * 保存「修改第 N 行」的编辑：按原始文件行号持久化，然后重建预览。
     *
     * 行内记录与校验错误由纯函数 [applyRowEdits] 重新计算（见 [scheduleTablePreview]），
     * 因此保存后该行的错误会立即按 `validateRecord` 更新：错误行可以改到通过。
     */
    fun editRow(row: Int, edit: ImportRowEdit) {
        rowEdits = if (edit.isEmpty) rowEdits - row else rowEdits + (row to edit)
        scheduleTablePreview()
    }

    /** 清除某一行的逐行修改，恢复文件原值（弹层「恢复原始值」）。 */
    fun clearRowEdit(row: Int) {
        if (row !in rowEdits) return
        rowEdits = rowEdits - row
        scheduleTablePreview()
    }

    /** 某一行的逐行修改；未改过返回 null。 */
    fun rowEdit(row: Int): ImportRowEdit? = rowEdits[row]

    fun setExcluded(index: Int, exclude: Boolean) {
        excluded = if (exclude) excluded + index else excluded - index
        tableItems = markRowExcluded(tableItems, index, exclude)
        val snapshot = tableItems
        val base = records
        val ev = isEv
        val generation = previewGeneration
        val sequence = ++fuelConflictSeq
        scope.launch {
            try {
                val conflict = withContext(Dispatchers.Default) { fuelConflictOf(base, snapshot, ev) }
                // 切表 / 新预览之后才返回的旧结果不要覆盖新表。
                if (generation == previewGeneration && sequence == fuelConflictSeq) {
                    fuelConflict = conflict
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                // 单行勾选失败不阻塞预览；确认导入时会再次校验油费冲突。
            }
        }
    }

    private fun effectiveTableItems(): List<ImportItem> = tableItems.mapIndexed { i, item ->
        if (i in excluded) item.copy(exclude = true) else item
    }

    fun scheduleTablePreview() {
        val src = source ?: return
        if (src != ImportSource.BEAR && src != ImportSource.QIANJI && src != ImportSource.CSV) return
        val data = sheetData ?: return
        val generation = ++previewGeneration
        val base = records
        val custom = customCategories
        val currentMapping = mapping
        val currentDefault = defaultCategory
        val currentExcluded = excluded
        val currentEdits = rowEdits
        val ev = isEv
        val currentPowertrain = powertrain
        scope.launch {
            busy = true
            busyMessage = tr("正在生成预览…", "Building preview…")
            try {
                // normalize → 应用逐行修改 → 排除 → 判重 → 油费冲突，全部在纯函数里完成，
                // 单测直接覆盖（ImportRowEditsTest）。
                val preview = withContext(Dispatchers.Default) {
                    buildImportPreview(
                        rows = data.rows,
                        mapping = currentMapping,
                        sourceKey = src.key,
                        defaultCategory = currentDefault,
                        customCategories = custom,
                        ev = ev,
                        powertrain = currentPowertrain,
                        edits = currentEdits,
                        excludedRows = currentExcluded,
                        existingRecords = base,
                        // 导入允许保养记录缺总里程：只记支出，不自动完成保养待办（见 completeImportedServices）。
                        requireServiceOdometer = false,
                    )
                }
                if (generation != previewGeneration) return@launch
                tableItems = preview.items
                duplicates = preview.duplicates
                fuelConflict = preview.fuelConflict
            } catch (e: Exception) {
                if (generation == previewGeneration) {
                    error = e.message ?: tr("预览生成失败", "Failed to build the preview")
                }
            } finally {
                if (generation == previewGeneration) {
                    busy = false
                    busyMessage = null
                }
            }
        }
    }

    /** 冷启动分享时账本可能尚未加载完；账本到达后重算一次预览（仅预览步骤）。 */
    fun refreshPreviewFromLedger() {
        if (step != 1) return
        when (source) {
            ImportSource.BEAR, ImportSource.QIANJI, ImportSource.CSV -> scheduleTablePreview()
            else -> Unit
        }
    }

    // ---------- 确认 ----------

    fun confirm(overwriteDuplicates: Boolean = false) {
        if (busy) return
        val src = source ?: return
        // 点导入这一刻把目标车 / 工作表 / 表类型定死：写库后的进度、撤销、
        // 「记入」都用这份快照，避免用户在等待期间切车/切表导致归错。
        val carId = targetCarId ?: vm.state.value.activeCar?.id
        val carName = targetCarName
        val sheetName = sheetData?.activeSheet.orEmpty()
        val bearExpense = bearExpenseSheet
        val fuelTank = hasFuelTank
        val duplicateIndexes = duplicates
        scope.launch {
            busy = true
            busyMessage = tr("正在应用导入…", "Applying import…")
            error = null
            try {
                when (src) {
                    ImportSource.BACKUP -> {
                        val text = backupText
                            ?: throw ImportFileException(tr("请先选择备份文件", "Select a backup file first"))
                        val preview = backupPreview
                        val restored = vm.restoreBackupAwait(text)
                        result = WizardResult(
                            title = tr("备份已恢复", "Backup restored"),
                            lines = buildList {
                                if (preview != null) {
                                    add(tr("备份版本：version %d", "Backup version: %d", preview.version))
                                }
                                add(
                                    tr(
                                        "已合并：车辆 %s · 记录 %s · 提醒 %s",
                                        "Merged: %s · %s · %s",
                                        vehicleCountText(restored.cars),
                                        recordsText(restored.records),
                                        remindersText(restored.reminders),
                                    ),
                                )
                            },
                            note = tr(
                                "按车辆编号合并：已有记录保留，新增记录追加；旧版单车备份合并到当前车辆。",
                                "Merged by vehicle ID: existing records are kept and new ones appended; " +
                                    "legacy single-car backups merge into the current vehicle.",
                            ),
                        )
                    }

                    ImportSource.BEAR, ImportSource.QIANJI, ImportSource.CSV -> {
                        val items = effectiveTableItems()
                        if (items.none { it.isValid }) {
                            throw ImportFileException(
                                tr(
                                    "没有可导入的记录，请检查字段匹配",
                                    "No importable records — check the field mapping",
                                ),
                            )
                        }
                        // 纯电不走油费口径（mergeFuelBatch 会把钱迹能源记录标成「不计成本」）；
                        // 直接按普通判重合并，让充电支出全部计入电费。
                        // 插混有油箱：加油行照常走油费口径，充电行（有 kwh、无 liters）由
                        // domain 的 `isFuelSourceRecord` 排除，不会被写 fuelCounted。
                        // 里程志 CSV 是「原样回灌」：不分油费口径，也不做覆盖删除（同编号原位更新）。
                        // 小熊「费用记录」表没有油费口径可选：保养 / 保险等按普通支出合并。
                        val withFuelTank = fuelTank && src != ImportSource.CSV && !bearExpense
                        // 等待真实写库结果再展示成功：修复「先报成功、后写库失败」。
                        val written = vm.applyImportAwait(
                            items,
                            if (withFuelTank) fuelBasis else null,
                            overwriteDuplicates,
                            targetCarId = carId,
                        )
                        undo = written.undo
                        val missingOdometer = items.withIndex().count { (index, item) ->
                            index !in duplicateIndexes &&
                                item.isValid &&
                                Categories.normalize(item.record.category) in ODOMETER_REQUIRED_CATEGORIES &&
                                item.record.odometer == null
                        }
                        val progress = SheetProgress(
                            name = sheetName,
                            status = SheetStatus.IMPORTED,
                            targetCarId = carId.orEmpty(),
                            targetCarName = carName,
                            added = written.added,
                            merged = written.merged,
                            skipped = written.skipped,
                            overwritten = written.overwritten,
                            completedServices = written.completedServices,
                            missingOdometer = missingOdometer,
                            recordIds = written.undo?.touched?.keys.orEmpty(),
                            undo = written.undo,
                        )
                        sheetProgress = if (sheetProgress.any { it.name == sheetName }) {
                            sheetProgress.map { if (it.name == sheetName) progress else it }
                        } else {
                            sheetProgress + progress
                        }
                        // 同一个表重新导入时移到栈顶，撤销仍按实际最后导入的那张。
                        importedSheetOrder = (importedSheetOrder - sheetName) + sheetName
                        result = WizardResult(
                            title = if (overwriteDuplicates) {
                                tr("导入完成（已覆盖重复）", "Import complete (duplicates overwritten)")
                            } else {
                                tr("导入完成", "Import complete")
                            },
                            lines = buildList {
                                add(
                                    tr(
                                        "新增 %d 条 · 合并 %d 条 · 跳过 %d 条",
                                        "%d added · %d merged · %d skipped",
                                        written.added,
                                        written.merged,
                                        written.skipped,
                                    ),
                                )
                                if (written.overwritten > 0) {
                                    add(tr("覆盖重复 %d 条", "%d duplicates overwritten", written.overwritten))
                                }
                                if (written.completedServices > 0) {
                                    add(tr("自动完成 %d 项保养", "%d service items auto-completed", written.completedServices))
                                }
                                if (missingOdometer > 0) {
                                    add(
                                        tr(
                                            "其中 %d 条保养缺总里程，未自动完成保养待办",
                                            "%d maintenance rows have no odometer and did not auto-complete to-dos",
                                            missingOdometer,
                                        ),
                                    )
                                }
                            },
                            note = when {
                                src == ImportSource.CSV -> tr(
                                    "带「记录编号」的行已原位更新（保养记录与提醒的关联保留）；其余行按判重规则新增或跳过。",
                                    "Rows with a record ID were updated in place (service-record links are kept); " +
                                        "other rows are added or skipped by the usual duplicate rules.",
                                )

                                src == ImportSource.BEAR && bearExpense -> tr(
                                    "小熊费用记录只记支出，不会自动完成保养待办；缺总里程的保养行可在预览里补。",
                                    "Bear expense records are expenses only; service to-dos aren't auto-completed. " +
                                        "Add an odometer in the preview if you know it.",
                                )

                                src == ImportSource.BEAR -> tr(
                                    "油费按满箱法统计；写入完成后可在「费用记录」查看。",
                                    "Fuel costs use the full-tank method; open Records to review the result.",
                                )

                                else -> tr(
                                    "写入完成后可在「费用记录」查看；钱迹保养记录会按项目自动完成待办。",
                                    "Open Records to review the result; Qianji service records auto-complete " +
                                        "matching to-dos by item.",
                                )
                            },
                        )
                    }
                }
                resumeSheetName = null
                step = 2
            } catch (e: Exception) {
                error = e.message ?: tr("导入失败，请重试", "Import failed — try again")
            } finally {
                busy = false
                busyMessage = null
            }
        }
    }

    // ---------- 目标车辆 / 分类 / 多工作表 ----------

    /** 切换目标车辆：预览的判重、油费冲突、字段标签全部按新车辆重算。 */
    fun changeTargetCar(id: String) {
        // 导入 / 撤销进行中不改目标车，避免进度和实际写入的车对不上。
        if (busy) return
        val car = cars.firstOrNull { it.id == id } ?: return
        if (source == ImportSource.BEAR && car.isEv) {
            error = tr(
                "纯电车辆不支持小熊油耗导入，请选择其他车辆",
                "Bear fuel imports aren't available for EVs — choose another vehicle",
            )
            return
        }
        targetCarId = id
        error = null
        defaultCategory = ""
        fuelConflict = null
        createdCategories = emptyList()
        if (step == 1) scheduleTablePreview()
    }

    /**
     * 只新增自定义分类，不改表级默认分类。
     *
     * 行编辑弹层里的「新建分类…」用它：那一行只是要一个新分类，
     * 不应该顺手把整张表「无法识别的分类统一归入」也改掉。
     */
    fun addCategory(name: String) {
        if (addCategoryInternal(name) != null && step == 1) scheduleTablePreview()
    }

    /** 新建自定义分类并设为表级默认分类（导入选项里的「新建分类…」用）。 */
    fun createCategory(name: String) {
        val trimmed = addCategoryInternal(name) ?: return
        defaultCategory = trimmed
        if (step == 1) scheduleTablePreview()
    }

    private fun addCategoryInternal(name: String): String? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed !in createdCategories) {
            createdCategories = (createdCategories + trimmed).distinct()
        }
        vm.addCustomCategory(trimmed, targetCarId)
        return trimmed
    }

    /** 账本 / 车辆列表变化后校正目标车（冷启动或目标车被删）。 */
    fun syncTargetCar() {
        val all = cars
        if (targetCarId == null || all.none { it.id == targetCarId }) {
            val next = vm.state.value.activeCar?.id
            if (next != targetCarId) createdCategories = emptyList()
            targetCarId = next
        }
        // 目标车改成纯电而来源是小熊时，仍需退到油车，不能只靠 selectSource 的入口检查。
        ensureValidTargetForSource()
    }

    /** 清掉单张表的预览状态，准备读下一张。行编辑 / 勾选按表保存在外面，这里不动。 */
    private fun resetSheetPreviewState() {
        mapping = emptyMap()
        tableItems = emptyList()
        duplicates = emptySet()
        fuelConflict = null
        defaultCategory = ""
        result = null
        undo = null
        sessionMessage = null
        error = null
        previewGeneration++
    }

    /** 按工作表名建议目标车；没有匹配时保证 Bear 不会落到纯电车上。 */
    private fun suggestTargetForSheet(sheetName: String) {
        val suggested = cars.firstOrNull { carMatchesSheetName(it.vehicle.name, sheetName) }
        if (suggested != null && (source != ImportSource.BEAR || !suggested.isEv)) {
            if (suggested.id != targetCarId) createdCategories = emptyList()
            targetCarId = suggested.id
            return
        }
        ensureValidTargetForSource()
    }

    /** 多工作表：继续处理下一张待导入的表。 */
    fun continueNextSheet() {
        if (busy) return
        val next = resumeSheetName
            ?.let { name -> sheetProgress.firstOrNull { it.name == name && it.status == SheetStatus.PENDING } }
            ?: sheetProgress.firstOrNull { it.status == SheetStatus.PENDING }
            ?: return
        resumeSheetName = null
        val file = picked ?: return
        val src = source ?: return
        scope.launch {
            busy = true
            busyMessage = tr("正在读取工作表…", "Reading worksheet…")
            error = null
            sessionMessage = null
            try {
                val data = withContext(Dispatchers.IO) {
                    readSpreadsheetSheet(
                        bytes = file.bytes,
                        fileName = file.name,
                        sheetName = next.name,
                        allowJsonFallback = src == ImportSource.QIANJI,
                    )
                }
                resetSheetPreviewState()
                val storedTarget = sheetProgress
                    .firstOrNull { it.name == next.name }
                    ?.targetCarId
                    .orEmpty()
                if (storedTarget.isNotEmpty() && cars.any { it.id == storedTarget }) {
                    if (storedTarget != targetCarId) createdCategories = emptyList()
                    targetCarId = storedTarget
                } else {
                    suggestTargetForSheet(next.name)
                }
                setupSheet(data)
                if (src == ImportSource.QIANJI) applyQianjiHeuristics()
                step = 1
                scheduleTablePreview()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: tr("读取工作表失败", "Failed to read the worksheet")
            } finally {
                busy = false
                busyMessage = null
            }
        }
    }

    /** 多工作表：跳过当前这张，继续下一张或回到会话页。 */
    fun skipCurrentSheet() {
        if (busy) return
        resumeSheetName = null
        val current = sheetData?.activeSheet.orEmpty()
        if (current.isEmpty()) return
        sheetProgress = sheetProgress.map {
            if (it.name == current) it.copy(status = SheetStatus.SKIPPED) else it
        }
        importedSheetOrder = importedSheetOrder - current
        if (sheetProgress.any { it.status == SheetStatus.PENDING }) {
            continueNextSheet()
        } else {
            result = WizardResult(
                title = tr("工作表已处理完", "All worksheets handled"),
                lines = listOf(tr("已跳过「%s」", "Skipped \"%s\"", current)),
                note = tr("没有待导入的工作表了。", "There are no worksheets left to import."),
            )
            step = 2
        }
    }

    /** 撤销上一步（最后一张已导入的表）；留在会话页，可继续撤销或重新导入。 */
    fun undoLastStep() {
        if (busy) return
        // 按实际导入顺序倒着找，而不是按工作表名顺序；「继续导入下一张」会跳回更早的
        // 待导入表，所以两者经常不一致。
        val target = importedSheetOrder.asReversed().firstNotNullOfOrNull { name ->
            sheetProgress.firstOrNull {
                it.name == name && it.status == SheetStatus.IMPORTED && it.undo != null
            }
        } ?: return
        scope.launch {
            busy = true
            busyMessage = tr("正在撤销上一步…", "Undoing the last step…")
            error = null
            sessionMessage = null
            try {
                val outcome = vm.undoLastImport(target.undo)
                    ?: throw ImportFileException(
                        tr("撤销失败：没有可撤销的导入内容", "Undo failed: there is nothing to undo"),
                    )
                sheetProgress = sheetProgress.map {
                    if (it.name == target.name) {
                        SheetProgress(
                            name = it.name,
                            targetCarId = it.targetCarId,
                            targetCarName = it.targetCarName,
                        )
                    } else {
                        it
                    }
                }
                importedSheetOrder = importedSheetOrder - target.name
                resumeSheetName = target.name
                undo = null
                result = WizardResult(
                    title = tr("已撤销上一步", "Last step undone"),
                    lines = buildList {
                        add(tr("已撤销「%s」的 %d 条改动。", "Reverted %d changes from \"%s\".", outcome.undone, target.name))
                        if (outcome.skipped > 0) {
                            add(
                                tr(
                                    "%d 条在导入后又被改过，已保留现在的值。",
                                    "%d items changed after the import — their current values were kept.",
                                    outcome.skipped,
                                ),
                            )
                        }
                    },
                    note = tr(
                        "这张表已回到「待导入」。可以点下方「继续导入下一张」重新导入，或结束。",
                        "This worksheet is pending again. Tap Continue to re-import it, or finish.",
                    ),
                )
                step = 2
            } catch (e: Exception) {
                error = e.message ?: tr("撤销失败，请重试", "Undo failed — try again")
            } finally {
                busy = false
                busyMessage = null
            }
        }
    }

    /** 兼容旧调用。 */
    fun undoImport() = undoLastStep()

    // ---------- 供 UI 计算的统计 ----------

    fun validTableCount(): Int = countValidRows(tableItems)

    fun invalidTableCount(): Int = countInvalidRows(tableItems)

    fun excludedTableCount(): Int = countExcludedRows(tableItems)

    fun duplicateTableCount(): Int = countDuplicateRows(tableItems, duplicates)

    fun canConfirm(): Boolean {
        if (busy || step != 1) return false
        return when (source) {
            ImportSource.BACKUP -> backupPreview != null
            ImportSource.BEAR, ImportSource.QIANJI, ImportSource.CSV -> validTableCount() > 0
            null -> false
        }
    }

    /**
     * 确认按钮文案：直接写清「导入几条 / 跳过几条」（1.0 UX 走查）。
     *
     * 以前只有一个「导入」，用户点完才知道有行被跳过；现在按钮本身就是承诺。
     */
    fun confirmLabel(): String {
        if (source == ImportSource.BACKUP) {
            val cars = backupPreview?.cars ?: 0
            val records = backupPreview?.records ?: 0
            return if (records > 0) {
                "${vehiclesText(cars)} · ${recordsText(records)}"
            } else {
                tr("确认恢复", "Restore")
            }
        }
        val valid = validTableCount()
        val skipped = invalidTableCount() + excludedTableCount()
        return when {
            valid == 0 -> tr("没有可导入的行", "Nothing to import")
            skipped > 0 -> tr("导入 %d 条 · 跳过 %d 条", "Import %d · skip %d", valid, skipped)
            else -> tr("导入 %d 条", "Import %d", valid)
        }
    }

    /** CSV 回灌是否可直接确认（不走「忽略 / 覆盖重复」弹层：同编号行原位更新）。 */
    val csvWriteBack: Boolean get() = source == ImportSource.CSV
}
