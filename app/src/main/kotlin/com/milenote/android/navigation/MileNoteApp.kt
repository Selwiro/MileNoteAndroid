package com.milenote.android.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Surface
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavType
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.core.view.WindowCompat
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.milenote.android.domain.calc.DateRange
import com.milenote.android.domain.calc.Dates
import com.milenote.android.domain.model.EnergyProfile
import com.milenote.android.domain.model.Vehicle
import com.milenote.android.domain.model.energyProfile
import com.milenote.android.i18n.DataLabels
import com.milenote.android.i18n.tr
import com.milenote.android.domain.format.Format
import com.milenote.android.ui.DeleteUndo
import com.milenote.android.ui.ListFilterPages
import com.milenote.android.ui.ListFilterState
import com.milenote.android.ui.MileNoteViewModel
import com.milenote.android.ui.components.MessageBar
import com.milenote.android.ui.components.MessageKind
import com.milenote.android.ui.icons.MileNoteIcons
import com.milenote.android.ui.theme.LocalMileNoteDarkTheme
import com.milenote.android.ui.theme.MileNoteDimens
import com.milenote.android.ui.screens.dashboard.DashboardScreen
import com.milenote.android.ui.screens.fuel.EnergyDetailScreen
import com.milenote.android.ui.screens.fuel.FuelScreen
import com.milenote.android.ui.screens.maintenance.MaintenanceScreen
import com.milenote.android.ui.screens.maintenance.ServiceHistoryScreen
import com.milenote.android.ui.screens.records.RecordsScreen
import com.milenote.android.ui.screens.report.ReportScreen
import com.milenote.android.ui.screens.report.ReportShareBackdrop
import com.milenote.android.ui.Today
import com.milenote.android.ui.screens.annual.AnnualReviewScreen
import com.milenote.android.ui.screens.settings.MineScreen
import com.milenote.android.ui.screens.settings.SettingsScreen

private data class BottomTab(
    val route: String,
    val labelZh: String,
    val labelEn: String,
    val icon: ImageVector,
    val filledIcon: ImageVector,
) {
    /** 当前语言下的 tab 名（getter 在组合时求值，语言切换后自动跟随）。 */
    val label: String
        get() = com.milenote.android.i18n.tr(labelZh, labelEn)
}

/**
 * 底栏 tab 列表：文案在组合内按当前车能量档位求值（燃油「油耗 / Fuel」，纯电与插混「能耗 / Energy」），
 * 不再使用顶层静态文案；pager 索引与 Routes 契约不变。
 */
private fun bottomTabsFor(profile: EnergyProfile): List<BottomTab> {
    val energyUi = profile != EnergyProfile.FUEL_ONLY
    return listOf(
        BottomTab(Routes.DASHBOARD, "总览", "Overview", MileNoteIcons.Home, MileNoteIcons.HomeFilled),
        BottomTab(
            Routes.FUEL,
            if (energyUi) "能耗" else "油耗",
            if (energyUi) "Energy" else "Fuel",
            MileNoteIcons.Fuel,
            MileNoteIcons.FuelFilled,
        ),
        BottomTab(Routes.MAINTENANCE, "保养", "Maintenance", MileNoteIcons.Maintenance, MileNoteIcons.MaintenanceFilled),
        BottomTab(Routes.MINE, "我的", "Me", MileNoteIcons.Person, MileNoteIcons.PersonFilled),
    )
}

private data class TopBarCopy(val title: String, val subtitle: String)

/**
 * 顶栏车辆胶囊的类型图标：燃油=加油枪、纯电=电池+闪电、插混=油枪+闪电。
 *
 * 沿用当前车的 `energyProfile`（与底栏 / 顶栏标题同一取值来源），切换车辆时自动跟随。
 */
private fun vehicleTypeIcon(profile: EnergyProfile): ImageVector = when (profile) {
    EnergyProfile.FUEL_ONLY -> MileNoteIcons.VehicleFuel
    EnergyProfile.ELECTRIC_ONLY -> MileNoteIcons.VehicleElectric
    EnergyProfile.DUAL -> MileNoteIcons.VehicleHybrid
}

/** 顶栏标题：油耗分析 / 能耗分析按当前车能量档位切换（其余路由与语言无关逻辑不变）。 */
private fun topBarCopy(route: String?, profile: EnergyProfile): TopBarCopy? = when (route) {
    // 四个 tab 标题统一两字，与底栏 tab 文案逐字一致（2026-11-16 用户定：方案 A）。
    // 英文保持短词，避免 2.0× 字号下长标题挤占车辆胶囊。
    Routes.DASHBOARD -> TopBarCopy(tr("总览", "Overview"), "")
    Routes.FUEL -> if (profile != EnergyProfile.FUEL_ONLY) {
        TopBarCopy(tr("能耗", "Energy"), "")
    } else {
        TopBarCopy(tr("油耗", "Fuel"), "")
    }
    Routes.MAINTENANCE -> TopBarCopy(tr("保养", "Service"), "")
    Routes.MINE -> TopBarCopy(tr("我的", "Me"), "")
    else -> null
}

/** tab 顶栏右上角的页面动作：三个概览页各进自己的明细 / 记录页；「我的」无动作。 */
private data class TopBarAction(
    val route: String,
    val labelZh: String,
    val labelEn: String,
    val icon: ImageVector,
)

private fun topBarAction(route: String, profile: EnergyProfile): TopBarAction? = when (route) {
    Routes.DASHBOARD -> TopBarAction(Routes.RECORDS, "费用明细", "Expense details", MileNoteIcons.Records)
    Routes.FUEL -> TopBarAction(
        Routes.FUEL_DETAIL,
        if (profile != EnergyProfile.FUEL_ONLY) "能耗明细" else "油耗明细",
        if (profile != EnergyProfile.FUEL_ONLY) "Energy records" else "Fuel records",
        MileNoteIcons.Fuel,
    )
    Routes.MAINTENANCE -> TopBarAction(
        Routes.SERVICE_HISTORY,
        "维修保养记录",
        "Maintenance records",
        MileNoteIcons.Maintenance,
    )
    else -> null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MileNoteApp(vm: MileNoteViewModel) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val state by vm.state.collectAsStateWithLifecycle()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    // 当前车能量档位：底栏 / 顶栏文案与分类显示名在组合内求值（切换车辆后自动更新）。
    val profile = state.activeCar?.vehicle?.energyProfile ?: EnergyProfile.FUEL_ONLY
    val bottomTabs = bottomTabsFor(profile)
    val pagerState = rememberPagerState(pageCount = { bottomTabs.size })
    val scope = rememberCoroutineScope()

    // 从系统分享进入时自动打开导入向导（ImportWizard 会消费 sharedImport 并直接预览）。
    LaunchedEffect(state.sharedImport) {
        if (state.sharedImport != null && currentRoute != Routes.IMPORTER_PATTERN) {
            navController.navigate(Routes.IMPORTER)
        }
    }

    // 全局操作结果消息（保存 / 恢复 / 切换车辆等）统一用**根级消息条**展示。
    //
    // 以前走各路由 Scaffold 的 SnackbarHost：设置子页（备份与还原、我的车辆…）里实测
    // 完全不显示（T025 走查发现：恢复备份、保存车辆都看不到结果），因为外层 Scaffold 的
    // Snackbar 被页面自己的不透明内容盖住了。根级覆盖层不依赖路由结构，哪里都能看到。
    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        // 删除提示由独立的撤销条承担；同一句文案不再重复显示（B19）。
        if (state.deleteUndo?.message == message) {
            vm.consumeMessage()
            return@LaunchedEffect
        }
        delay(messageBarDurationMillis(message))
        vm.consumeMessage()
    }

    Box(modifier = Modifier.fillMaxSize()) {
    // 每个导航目标自带 Scaffold（顶栏 / 底栏 / Snackbar），外层不再按路由开关栏：
    // 外层开关会在同一帧先撤掉栏、目标页内容晚一帧才换，看起来「闪一下」
    // （2026-11-12 用户反馈）。现在栏与内容在同一个目标里一起换，转场期间屏幕保持上一页的完整画面。
    NavHost(
        navController = navController,
        startDestination = Routes.DASHBOARD,
        modifier = Modifier.fillMaxSize(),
        // 所有路由关闭默认的 700ms 淡入淡出（期间上一页仍参与组合，会「透」出上一页）。
        enterTransition = { EnterTransition.None },
        exitTransition = { ExitTransition.None },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = { ExitTransition.None },
        // 预测性返回（Android 14+ 边缘滑动、manifest 开了 enableOnBackInvokedCallback）有独立的一对
        // 转场参数，不跟随上面四个；库默认是 predictivePopExit = scaleOut(0.7f) +
        // predictivePopEnter = fadeIn，滑返时子页会缩成 70% 浮在上级页上，松手又瞬切，和「全部瞬切」的设计不一致。
        // 这里一并关掉；不对应正常 pop 路径（顶栏返回箭头走 popExitTransition，本来就是 None）。
        predictivePopEnterTransition = { EnterTransition.None },
        predictivePopExitTransition = { ExitTransition.None },
    ) {
        composable(Routes.DASHBOARD) {
            TabsScaffold(
                vm = vm,
                pagerState = pagerState,
                tabs = bottomTabs,
                profile = profile,
                vehicle = state.vehicle,
                saveError = state.saveError,
                persistenceBlocked = state.persistenceBlocked,
                snackbarHostState = snackbarHostState,
                onNavigate = { route ->
                    val tabIndex = bottomTabs.indexOfFirst { it.route == route }
                    if (tabIndex >= 0) {
                        // tab 切换只动 pager，不压导航栈。
                        scope.launch { pagerState.animateScrollToPage(tabIndex) }
                    } else {
                        navController.navigate(route)
                    }
                },
            )
        }
        composable(route = Routes.RECORDS) {
            // 费用明细页自带顶栏（多选时要换标题与动作），外层只提供 Snackbar 宿主与系统栏 inset。
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
            ) { inner ->
                RecordsScreen(
                    vm = vm,
                    onBack = { navController.popBackStack() },
                    modifier = Modifier.padding(inner),
                )
            }
        }
        composable(route = Routes.FUEL_DETAIL) {
            DetailScaffold(
                title = if (profile != EnergyProfile.FUEL_ONLY) {
                    tr("能耗明细", "Energy records")
                } else {
                    tr("油耗明细", "Fuel records")
                },
                snackbarHostState = snackbarHostState,
                onBack = { navController.popBackStack() },
            ) {
                EnergyDetailScreen(vm = vm)
            }
        }
        composable(route = Routes.REPORT) {
            // 分享入口在顶栏右上角：状态提到路由层，报告页只负责算数据与画浮层。
            var shareOpen by rememberSaveable { mutableStateOf(false) }
            // 先按「账本里有记录」给初值，避免进页第一帧没有图标；报告页算完本期数据后再校正。
            var canShare by remember {
                mutableStateOf(state.activeCar?.records?.isNotEmpty() == true)
            }
            DetailScaffold(
                title = tr("用车报告", "Vehicle report"),
                snackbarHostState = snackbarHostState,
                onBack = { navController.popBackStack() },
                // 分享页是全屏深色页：收起顶栏、连系统栏一起染深。
                topBarVisible = !shareOpen,
                darkSurface = shareOpen,
                actions = if (canShare) {
                    {
                        IconButton(onClick = { shareOpen = true }) {
                            Icon(
                                imageVector = MileNoteIcons.Share,
                                contentDescription = tr("分享报告", "Share report"),
                            )
                        }
                    }
                } else {
                    null
                },
            ) {
                ReportScreen(
                    vm = vm,
                    shareOpen = shareOpen,
                    onDismissShare = { shareOpen = false },
                    onShareAvailableChange = { canShare = it },
                    onOpenAnnualReview = { reviewYear ->
                        navController.navigate(Routes.annualReviewRoute(reviewYear))
                    },
                    // T008 ④：构成卡分类行 → 费用明细。分类 + 报告期区间写进列表筛选，
                    // 返回报告页时报告自己的周期状态由 rememberSaveable 保留，不受列表筛选影响。
                    onOpenRecords = { categories, range: DateRange ->
                        // 空窗口 = 累计口径的全部记录：不写时间筛选，明细页用默认「全部」，
                        // 也不会留下一个 9999 年的日期范围（#20）。一次性传参而不是写进
                        // 明细页的持久筛选，从总览再进来不会还挂着报告的条件（#8）。
                        val noTimeFilter = range.from.isEmpty() && range.to.isEmpty()
                        vm.requestRecordsFilter(
                            ListFilterState(
                                customRange = range.takeUnless { noTimeFilter },
                                categories = categories,
                            ),
                        )
                        navController.navigate(Routes.RECORDS)
                    },
                )
            }
        }
        composable(
            route = Routes.ANNUAL_REVIEW,
            arguments = listOf(
                navArgument("year") {
                    type = NavType.IntType
                    defaultValue = Today.current.year
                },
            ),
            // 从总览 / 年报进入年度回顾时淡入并轻微上浮；不沿用顶部其他推入页的瞬切。
            enterTransition = {
                fadeIn(animationSpec = tween(260)) +
                    slideInVertically(
                        animationSpec = tween(320),
                        initialOffsetY = { it / 24 },
                    )
            },
            popExitTransition = { fadeOut(animationSpec = tween(160)) },
        ) { entry ->
            val reviewYear = entry.arguments?.getInt("year") ?: Today.current.year
            DetailScaffold(
                title = tr("年度回顾", "Year in review"),
                snackbarHostState = snackbarHostState,
                onBack = { navController.popBackStack() },
                topBarVisible = false,
                darkSurface = true,
            ) {
                AnnualReviewScreen(
                    vm = vm,
                    year = reviewYear,
                    onBack = { navController.popBackStack() },
                )
            }
        }
        composable(route = Routes.SERVICE_HISTORY) {
            DetailScaffold(
                title = tr("维修保养记录", "Maintenance records"),
                snackbarHostState = snackbarHostState,
                onBack = { navController.popBackStack() },
            ) {
                ServiceHistoryScreen(vm = vm)
            }
        }
        composable(
            route = Routes.SETTINGS_PAGE_PATTERN,
            arguments = listOf(
                navArgument("page") {
                    type = NavType.StringType
                    defaultValue = "vehicles"
                },
            ),
        ) { entry ->
            // 设置子页自带顶栏；外层只提供 Snackbar 宿主与系统栏 inset（与推入前一致）。
            Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { inner ->
                SettingsScreen(
                    vm = vm,
                    initialPage = entry.arguments?.getString("page") ?: "vehicles",
                    onBack = { navController.popBackStack() },
                    onOpenImporter = { source -> navController.navigate(Routes.importerRoute(source)) },
                    onOpenDashboard = {
                        // 车库总览点一行：切车后回总览（dashboard 是起始页，一定在栈里）；
                        // 同时把 pager 拨回第一页，否则会停在「我的」tab。
                        scope.launch { pagerState.animateScrollToPage(0) }
                        navController.popBackStack(Routes.DASHBOARD, inclusive = false)
                    },
                    modifier = Modifier.padding(inner),
                )
            }
        }
        composable(
            route = Routes.IMPORTER_PATTERN,
            arguments = listOf(
                navArgument("source") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
        ) { entry ->
            Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { inner ->
                com.milenote.android.ui.screens.importer.ImportWizardScreen(
                    vm = vm,
                    initialSource = entry.arguments?.getString("source"),
                    onClose = { navController.popBackStack() },
                    onOpenHealth = {
                        navController.navigate(
                            Routes.settingsPageRoute(
                                com.milenote.android.ui.screens.settings.SettingsPage.HEALTH.key,
                            ),
                        )
                    },
                    onOpenImportedRecords = { ids ->
                        // 结果页「查看本次记录」：带一次性编号筛选进费用明细（#16 UX 走查）。
                        vm.requestRecordsFilter(ListFilterState(onlyIds = ids))
                        navController.popBackStack()
                        navController.navigate(Routes.RECORDS)
                    },
                    onCreateVehicle = {
                        navController.popBackStack()
                        navController.navigate(
                            Routes.settingsPageRoute(
                                com.milenote.android.ui.screens.settings.SettingsPage.VEHICLES.key,
                            ),
                        )
                    },
                    onViewTargetCar = { id ->
                        // 不自动切车：只有用户点「查看该车」才切到目标车。
                        vm.selectVehicle(id)
                        navController.popBackStack()
                    },
                    modifier = Modifier.padding(inner),
                )
            }
        }
    }
    // 根级消息条：任何路由（含设置子页）都盖在最上层，点击可提前关掉。
    state.message?.takeIf { it != state.deleteUndo?.message }?.let { message ->
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                // 主页面有底栏（约 56dp）：消息条抬到底栏之上，避免「已切换到…」被 tab 栏遮住。
                // 推入页没有底栏，保持原来的 12dp 间距，不悬空。
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = 16.dp,
                    bottom = if (currentRoute == Routes.DASHBOARD) 80.dp else 12.dp,
                ),
        ) {
            MessageBar(
                // 中性色：state.message 里既有成功也有失败（如「恢复失败：…」），
                // 统一成绿色 SUCCESS 会把错误说成成功。
                message = message,
                kind = MessageKind.INFO,
                onDismiss = { vm.consumeMessage() },
            )
        }
    }

        // 删除撤销条：独立于 Snackbar，10 秒内不会被同步提示顶掉（B19）。
        state.deleteUndo?.let { undo ->
            DeleteUndoBar(
                undo = undo,
                onUndo = vm::undoDelete,
                onDismiss = vm::clearDeleteUndo,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        bottom = if (currentRoute == Routes.DASHBOARD) 80.dp else 12.dp,
                    ),
            )
        }
    }

    // 记一笔 / 编辑记录：独立全屏页面（覆盖底栏，返回键先关页面）。
    state.editor?.let { target ->
        com.milenote.android.ui.screens.editor.RecordEditorScreen(
            vm = vm,
            target = target,
            onDismiss = { vm.closeEditor() },
        )
    }

    // 通用确认弹层
    state.confirm?.let { confirm ->
        var input by remember(confirm) { mutableStateOf("") }
        val inputOk = confirm.requireText == null || input == confirm.requireText
        AlertDialog(
            onDismissRequest = { vm.dismissConfirm() },
            title = { Text(confirm.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(confirm.message)
                    if (confirm.requireText != null) {
                        Text(tr("请输入「%s」以确认", "Type \"%s\" to confirm", confirm.requireText))
                        OutlinedTextField(value = input, onValueChange = { input = it }, singleLine = true)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.runConfirm() }, enabled = inputOk) {
                    Text(
                        confirm.confirmLabel,
                        color = if (confirm.destructive) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.primary,
                    )
                }
            },
            dismissButton = { TextButton(onClick = { vm.dismissConfirm() }) { Text(tr("取消", "Cancel")) } },
        )
    }

    // 删除保养记录：询问是否恢复该记录完成的提醒
    state.recordDelete?.let { pending ->
        val record = pending.record
        AlertDialog(
            onDismissRequest = { vm.cancelRecordDelete() },
            title = { Text(tr("删除这条记录？", "Delete this record?")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "${Dates.displayDots(record.date)} · ${com.milenote.android.i18n.DataLabels.category(record.category, profile)}" +
                            // B42：符号跟随货币设置（1.0 锁定人民币，但不再写死 ¥）
                            " · ${com.milenote.android.i18n.Units.currencySymbol}${Format.money(record.amount)}",
                    )
                    Text(
                        tr(
                            "这条记录完成了保养提醒「%s」。删除后是否恢复提醒？",
                            "This record completed the reminder \"%s\". Restore the reminder after deleting?",
                            pending.reminderTitles
                                .map { com.milenote.android.i18n.DataLabels.serviceItem(it) }
                                .joinToString(if (com.milenote.android.i18n.I18n.english) ", " else "、"),
                        ),
                    )
                }
            },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = { vm.confirmRecordDelete(record, restoreReminders = true) }) {
                        Text(tr("删除并恢复提醒", "Delete and restore reminder"))
                    }
                    TextButton(onClick = { vm.confirmRecordDelete(record, restoreReminders = false) }) {
                        Text(tr("仅删除记录", "Delete record only"), color = MaterialTheme.colorScheme.error)
                    }
                    TextButton(onClick = { vm.cancelRecordDelete() }) { Text(tr("取消", "Cancel")) }
                }
            },
        )
    }

    // 车辆切换
    if (state.vehicleSwitcher) {
        ModalBottomSheet(onDismissRequest = { vm.showVehicleSwitcher(false) }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(tr("切换车辆", "Switch vehicle"), style = MaterialTheme.typography.headlineSmall)
                state.garage?.cars?.forEach { car ->
                    val selected = car.id == state.garage?.activeId
                    TextButton(
                        onClick = {
                            vm.selectVehicle(car.id)
                            vm.showVehicleSwitcher(false)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = (if (selected) "✓ " else "") +
                                com.milenote.android.i18n.DataLabels.vehicleName(car.vehicle.name) + " · " +
                                tr("%d 条记录", "%d records", car.records.size),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                TextButton(onClick = { vm.showVehicleSwitcher(false) }) { Text(tr("关闭", "Close")) }
            }
        }
    }
}


/** 删除后的独立撤销条：不占 Snackbar 队列，10 秒后自动消失。 */
@Composable
private fun DeleteUndoBar(
    undo: DeleteUndo,
    onUndo: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(undo) {
        delay(10_000)
        onDismiss()
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.inverseSurface,
        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
        tonalElevation = 6.dp,
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = undo.message,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onUndo) {
                Text(
                    text = tr("撤销", "Undo"),
                    color = MaterialTheme.colorScheme.inversePrimary,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

/**
 * 底栏 4 tab 页的骨架：顶栏（标题 + 车辆胶囊 + 明细入口）+ 底部导航 + 横向 pager。
 *
 * 栏与内容同属一个导航目标，切子页时不会出现「栏先撤掉、内容后换」的中间帧
 * （2026-11-12 用户反馈的「进子页面闪一下」）。
 */
@Composable
private fun TabsScaffold(
    vm: MileNoteViewModel,
    pagerState: PagerState,
    tabs: List<BottomTab>,
    profile: EnergyProfile,
    vehicle: Vehicle?,
    saveError: String?,
    persistenceBlocked: Boolean,
    snackbarHostState: SnackbarHostState,
    onNavigate: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val currentPage = pagerState.currentPage.coerceIn(0, tabs.lastIndex)
    val copy = topBarCopy(tabs[currentPage].route, profile)
    val tabAction = topBarAction(tabs[currentPage].route, profile)

    // 四个底部 tab 支持左右滑动切换；系统返回键不做「先回总览」——
    // 与首页一致：在任一 tab 按返回直接退出应用（2026-11-13 用户要求）。
    // 推入页（明细 / 设置子页 / 导入）各有自己的返回栈，不受这里影响。

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background)
                        .statusBarsPadding()
                        .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (copy != null) {
                        Text(
                            text = copy.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (vehicle != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        AssistChip(
                            onClick = { vm.showVehicleSwitcher(true) },
                            label = {
                                Text(
                                    text = DataLabels.vehicleName(vehicle.name),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            leadingIcon = {
                                Icon(vehicleTypeIcon(profile), contentDescription = null)
                            },
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    if (tabAction != null) {
                        IconButton(onClick = { onNavigate(tabAction.route) }) {
                            Icon(
                                imageVector = tabAction.icon,
                                contentDescription = tr(tabAction.labelZh, tabAction.labelEn),
                            )
                        }
                    }
                }
                // 写盘失败 / 暂停保存是跨页面的事实：只在某个页面的 Snackbar 里说一次不够。
                val saveNotice = when {
                    saveError != null -> saveError
                    // 总览页自己有一条带「重新读取」的详细提示；其余 tab 用这条保证不会看不到。
                    persistenceBlocked && currentPage != 0 -> tr(
                        "本机写入已暂停：本次会话的修改不会保存，请先重新读取数据",
                        "Saving is paused: changes in this session are not saved — re-read the local data first",
                    )
                    else -> null
                }
                saveNotice?.let {
                    MessageBar(
                        message = it,
                        kind = MessageKind.ERROR,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 6.dp),
                    )
                }
            }
        },
        bottomBar = {
            MileNoteBottomBar(
                tabs = tabs,
                selectedIndex = currentPage,
                onSelect = { index ->
                    scope.launch { pagerState.animateScrollToPage(index) }
                },
                onAdd = { vm.openEditor() },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            HomeTabs(
                vm = vm,
                pagerState = pagerState,
                tabs = tabs,
                onNavigate = onNavigate,
            )
        }
    }
}

/**
 * 推入页骨架：返回箭头 + 标题顶栏 + Snackbar 宿主。
 *
 * 内容统一垫不透明底色，避免切换 / 重建时透出下层页面。
 */
@Composable
private fun DetailScaffold(
    title: String,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    actions: (@Composable () -> Unit)? = null,
    /** 全屏浮层（分享页）打开时收起顶栏，让浮层是一整页而不是「顶栏 + 半页」。 */
    topBarVisible: Boolean = true,
    /** 深色页面：连状态栏 / 导航栏底色一起染深，并切到浅色系统栏图标。 */
    darkSurface: Boolean = false,
    content: @Composable () -> Unit,
) {
    val background = if (darkSurface) ReportShareBackdrop else MaterialTheme.colorScheme.background
    val activity = LocalActivity.current
    val view = LocalView.current
    DisposableEffect(darkSurface, activity) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        if (controller == null) {
            onDispose { }
        } else {
            val previousStatus = controller.isAppearanceLightStatusBars
            val previousNavigation = controller.isAppearanceLightNavigationBars
            if (darkSurface) {
                controller.isAppearanceLightStatusBars = false
                controller.isAppearanceLightNavigationBars = false
            }
            onDispose {
                controller.isAppearanceLightStatusBars = previousStatus
                controller.isAppearanceLightNavigationBars = previousNavigation
            }
        }
    }
    Scaffold(
        containerColor = background,
        // 深色分享页要盖住状态栏 / 导航栏（整页渐变），否则上下会各留一条浅色或错色的边。
        contentWindowInsets = if (darkSurface) WindowInsets(0) else ScaffoldDefaults.contentWindowInsets,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (topBarVisible) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(background)
                        .statusBarsPadding()
                        .padding(start = 4.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(MileNoteIcons.Back, contentDescription = tr("返回", "Back"))
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    actions?.invoke()
                }
            }
        },
    ) { innerPadding ->
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            color = background,
        ) {
            content()
        }
    }
}

/** 底部 4 个 tab 的横向分页容器（微信式左右滑动切换）：总览 / 油耗 / 保养 / 我的。 */
@Composable
private fun HomeTabs(
    vm: MileNoteViewModel,
    pagerState: PagerState,
    tabs: List<BottomTab>,
    onNavigate: (String) -> Unit,
) {
    val holder = rememberSaveableStateHolder()
    HorizontalPager(
        state = pagerState,
        modifier = Modifier.fillMaxSize(),
        beyondViewportPageCount = 1,
    ) { page ->
        holder.SaveableStateProvider(tabs[page].route) {
            when (page) {
                0 -> DashboardScreen(
                    vm = vm,
                    onNavigate = onNavigate,
                    onOpenAnnualReview = { reviewYear ->
                        onNavigate(Routes.annualReviewRoute(reviewYear))
                    },
                )
                1 -> FuelScreen(vm = vm, onNavigate = onNavigate)
                2 -> MaintenanceScreen(vm = vm, onNavigate = onNavigate)
                3 -> MineScreen(
                    vm = vm,
                    onOpenPage = { pageKey -> onNavigate(Routes.settingsPageRoute(pageKey)) },
                    onOpenReport = { onNavigate(Routes.REPORT) },
                )
            }
        }
    }
}

/**
 * 底栏：4 个页面 tab + 中间「记一笔」页面按钮。
 * 选中 tab 把「图标 + 文字」一起包在圆角矩形里；中间按钮为抬高圆形主色按钮，
 * 位于「记录」和「油耗」之间。
 */
@Composable
private fun MileNoteBottomBar(
    tabs: List<BottomTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onAdd: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalMileNoteDarkTheme.current
    // 按用户要求：浅色主题底栏改纯白（原来是 surfaceContainer 的灰白）；深色主题保持原有深色底。
    Surface(
        color = if (dark) scheme.surfaceContainer else Color.White,
        tonalElevation = if (dark) 2.dp else 0.dp,
        // 浅色主题：底栏上方加一点阴影 + 更淡的分隔线，轻量区分内容区（深色主题只留阴影，不压深色内容）。
        shadowElevation = if (dark) 2.dp else 5.dp,
    ) {
        Column {
            // 顶部分隔线：白底栏与上方内容卡片区分开（比上一版更浅）。
            HorizontalDivider(
                thickness = 1.dp,
                color = scheme.outlineVariant.copy(alpha = if (dark) 0.28f else 0.45f),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    // 2026-11-16：底栏再矮一档（上下 8→4dp，整栏 64→56dp）；tab 自身仍保 48dp 触控区。
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.take(2).forEachIndexed { index, tab ->
                    BottomBarTab(
                        tab = tab,
                        selected = selectedIndex == index,
                        onClick = { onSelect(index) },
                        modifier = Modifier.weight(1f),
                    )
                }
                Box(
                    modifier = Modifier.weight(1.12f),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        onClick = onAdd,
                        shape = RoundedCornerShape(14.dp),
                        color = scheme.primary,
                        contentColor = scheme.onPrimary,
                        shadowElevation = 3.dp,
                        modifier = Modifier
                            // 底栏 48dp 后主按钮也略放大一点，跟图标比例保持一致。
                            .width(56.dp)
                            .height(40.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = MileNoteIcons.Add,
                                contentDescription = tr("记一笔", "Add entry"),
                                // 栏高 48dp（B37 后）留 8dp 上下，图标 24 → 28dp：视觉比例与旧版一致、不再显得空。
            modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                }
                tabs.drop(2).forEachIndexed { offset, tab ->
                    val index = offset + 2
                    BottomBarTab(
                        tab = tab,
                        selected = selectedIndex == index,
                        onClick = { onSelect(index) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.BottomBarTab(
    tab: BottomTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val contentColor = if (selected) scheme.onSurface else scheme.onSurfaceVariant
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            // B37：24dp 图标 + 上下各 8dp 只有 40dp，低于无障碍建议的 48dp；这里补到 48dp。
            // 图标不加文字仍是既定设计，只是命中区变大、底栏高出 8dp。
            .heightIn(min = MileNoteDimens.TouchTarget)
            .clickable { onClick() }
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (selected) tab.filledIcon else tab.icon,
            contentDescription = tab.label,
            modifier = Modifier.size(24.dp),
            tint = contentColor,
        )
    }
}

/**
 * 根级消息条的停留时间：按长度分档，短句快走、长句留够读的时间。
 *
 * 以前固定 3.2 秒，「已切换到「某某车」」这种一句话也要赖在屏幕上三秒多；
 * 恢复摘要那种长句又需要更久。18 字以内 1.6 s、48 字以内 2.6 s、更长 3.6 s。
 */
internal fun messageBarDurationMillis(message: String): Long = when {
    message.length <= 18 -> 1_600L
    message.length <= 48 -> 2_600L
    else -> 3_600L
}
