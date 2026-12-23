package com.milenote.android.ui.screens.annual

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.milenote.android.domain.calc.AnnualReviewData
import com.milenote.android.domain.calc.AnnualReviewPage
import com.milenote.android.domain.calc.annualReview
import com.milenote.android.domain.calc.annualReviewPages
import com.milenote.android.i18n.tr
import com.milenote.android.platform.FileExporter
import com.milenote.android.ui.MileNoteViewModel
import com.milenote.android.ui.Today
import com.milenote.android.ui.icons.MileNoteIcons
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.abs

// 2026-12-22 视觉改版：午夜墨蓝底 + 暖瓷墨色 + 黄铜 / 冰青双强调色。
internal val AnnualBg = Color(0xFF080B10)
internal val AnnualPanel = Color(0xFF10161D)
internal val AnnualPanelHi = Color(0xFF18222C)
internal val AnnualInk = Color(0xFFF4EFE6)
internal val AnnualBody = Color(0xFFD8D2C8)
internal val AnnualSub = Color(0xFFA6AFB5)
internal val AnnualDim = Color(0xFF7A8791)
internal val AnnualFaint = Color(0xFF4C5964)
internal val AnnualAmber = Color(0xFFE7A76C)
internal val AnnualGold = Color(0xFFF4D7B0)
internal val AnnualGlacier = Color(0xFF8DB8B4)
internal val AnnualLine = Color(0x1FF4EFE6)
internal val AnnualLineMid = Color(0x33F4EFE6)

/**
 * 2026 年度回顾（从用车报告进入）。
 *
 * 参考 `inputs/inbox/code_artifact.html`：石墨灰的纵向七章、拉丝铝卡片、养护存根、
 * 年度印记与 1080×1920 手账海报。数据全部来自当前账本的 [annualReview]，
 * 缺数据的章节自动隐藏；本页只读，不改账本。
 */
@Composable
fun AnnualReviewScreen(
    vm: MileNoteViewModel,
    year: Int,
    onBack: () -> Unit,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val ledger = state.activeCar
    if (ledger == null) {
        AnnualFallback(
            title = tr("正在读取本机数据…", "Reading the local data…"),
            body = state.loadError ?: tr("马上就好。", "One moment."),
            onBack = onBack,
        )
        return
    }
    val today = Today.current
    val data = remember(ledger, year, today) { annualReview(ledger, year, today) }
    if (data == null) {
        AnnualFallback(
            title = tr("%d 年还没有可回顾的记录。", "Nothing to look back on in %d yet.", year),
            body = tr(
                "先记下这一年的第一笔，明年再来翻开。",
                "Add the first entry of the year and come back when there is a story to tell.",
            ),
            onBack = onBack,
        )
        return
    }
    AnnualReviewContent(data = data, onExit = onBack)
}

@Composable
private fun AnnualReviewContent(
    data: AnnualReviewData,
    onExit: () -> Unit,
) {
    val pages = remember(data) { annualReviewPages(data) }
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { pages.size })
    val scope = rememberCoroutineScope()

    val opening = remember { Animatable(0f) }
    var openingDone by remember(pages) { mutableStateOf(false) }
    // 一次翻页只有这一条入场时间轴：手指一按就开始计时，拖动与落定共用同一条 1s。
    // 启动点用DragInteraction（整段拖拽稳定为true），不用isScrollInProgress的瞬态。
    val pageEntry = remember(pages) { Animatable(1f) }
    var entryFromPage by remember(pages) { mutableIntStateOf(0) }
    var entryStarts by remember(pages) { mutableIntStateOf(0) }
    val isDragged by pagerState.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(pages) {
        openingDone = false
        opening.snapTo(0f)
        opening.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = 760,
                easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f),
            ),
        )
        openingDone = true
    }
    LaunchedEffect(isDragged) {
        if (isDragged) {
            entryFromPage = pagerState.currentPage
            entryStarts += 1
        }
    }
    LaunchedEffect(entryStarts, pages) {
        if (entryStarts > 0) {
            pageEntry.snapTo(0f)
            pageEntry.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 1000,
                    easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f),
                ),
            )
        }
    }
    var selectedMonth by rememberSaveable(data.year) { mutableIntStateOf(-1) }
    var privacy by rememberSaveable { mutableStateOf(false) }
    var toast by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(toast) {
        val current = toast ?: return@LaunchedEffect
        delay(2200)
        if (toast == current) toast = null
    }

    val context = LocalContext.current
    val exportLayer = rememberGraphicsLayer()
    var posterPreview by remember { mutableStateOf<ImageBitmap?>(null) }
    val pendingFile = remember { File(context.cacheDir, "exports/pending-annual-review.png") }
    val baseDensity = LocalDensity.current
    val configuration = LocalConfiguration.current
    val windowWidthPx = with(baseDensity) { configuration.screenWidthDp.dp.toPx() }
    val windowHeightPx = with(baseDensity) { configuration.screenHeightDp.dp.toPx() }
    // 只是把 1080×1920 的离屏手账在屏幕上缩到窗口内（几乎透明），不再缩小录制分辨率。
    val previewScale = minOf(
        1f,
        windowWidthPx / (360f * 3f),
        windowHeightPx / (640f * 3f),
    ).coerceAtLeast(0.1f)
    val fileBase = "milenote-${data.year}-annual-review" + (if (privacy) "-private" else "")

    fun pngBytes(image: ImageBitmap): ByteArray {
        val source = image.asAndroidBitmap()
        val bitmap = if (source.width == 1080 && source.height == 1920) {
            source
        } else {
            Bitmap.createScaledBitmap(source, 1080, 1920, true)
        }
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        return out.toByteArray()
    }

    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/png"),
    ) { uri ->
        if (uri != null) {
            val ok = runCatching {
                FileExporter.writeTo(context, uri, pendingFile.readBytes())
            }.isSuccess
            toast = if (ok) {
                tr("已保存高清年度手账图片", "High-resolution journal image saved")
            } else {
                tr("写入图片失败，请换一个位置重试", "Could not save the image; try another location")
            }
        }
        pendingFile.delete()
    }

    fun savePoster() {
        val image = posterPreview
        if (image == null) {
            toast = tr("图片还在生成，请稍后再试", "The image is still rendering — try again in a moment")
            return
        }
        runCatching {
            pendingFile.parentFile?.mkdirs()
            pendingFile.writeBytes(pngBytes(image))
            saveLauncher.launch("$fileBase.png")
        }.onFailure {
            toast = tr("图片生成失败，请稍后再试", "Could not generate the image — try again")
        }
    }

    fun sharePoster() {
        val image = posterPreview
        if (image == null) {
            toast = tr("图片还在生成，请稍后再试", "The image is still rendering — try again in a moment")
            return
        }
        runCatching {
            FileExporter.shareText(context, "$fileBase.png", "image/png", pngBytes(image))
        }.onFailure {
            toast = tr("图片生成失败，请稍后再试", "Could not generate the image — try again")
        }
    }

    // 每次换皮肤 / 隐私开关都重录一次离屏手账；预览显示的正是导出用的那张位图。
    LaunchedEffect(data, privacy, previewScale) {
        posterPreview = null
        withFrameNanos { }
        withFrameNanos { }
        posterPreview = runCatching { exportLayer.toImageBitmap() }.getOrNull()
    }

    fun goTo(index: Int) {
        val target = index.coerceIn(0, pages.lastIndex)
        if (target != pagerState.currentPage) {
            entryFromPage = pagerState.currentPage
            entryStarts += 1
            scope.launch {
                pagerState.animateScrollToPage(
                    page = target,
                    animationSpec = tween(
                        durationMillis = 560,
                        easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f),
                    ),
                )
            }
        }
    }

    Box(Modifier.fillMaxSize().background(AnnualBg)) {
        // 离屏 1080×1920 手账：固定 3× 密度、360×640dp 布局，始终按原生 1080×1920 录制；
        // 窗口更窄 / 更矮（720p 屏、分屏、横屏）只把这份离屏内容缩到窗口内显示（几乎透明），
        // 不再降低录制分辨率再放大 —— 那样小屏导出的字会发虚。
        CompositionLocalProvider(LocalDensity provides Density(3f, 1f)) {
            Box(
                Modifier
                    .requiredSize(360.dp, 640.dp)
                    .graphicsLayer {
                        scaleX = previewScale
                        scaleY = previewScale
                        transformOrigin = TransformOrigin(0f, 0f)
                    }
                    .alpha(0.01f)
                    .clearAndSetSemantics { },
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .drawWithContent {
                            exportLayer.record(
                                size = IntSize(size.width.toInt(), size.height.toInt()),
                            ) { this@drawWithContent.drawContent() }
                            drawLayer(exportLayer)
                        },
                ) {
                    AnnualPosterCard(
                        data = data,
                        privacy = privacy,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        val canGoPrev = pagerState.currentPage > 0
        val canGoNext = pagerState.currentPage < pages.lastIndex

        // 背景只画一次、不随翻页移动：整页缩放 / 淡出 / 倾斜 / 视差全部删除。
        AnnualBackdrop()
        Box(
            Modifier
                .fillMaxSize()
                // 左右各 48dp 的边缘轻点翻页：不再叠在上层的 clickable 热区，
                // 而是在 Final 阶段判断手指是否被内容（月份柱 / 保存按钮等）消费：
                // 内容自己处理了就绝不抢点击；空白处的轻点才翻页。
                .pointerInput(pagerState, pages) {
                    val edgeWidth = 48.dp.toPx()
                    val touchSlop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(
                            requireUnconsumed = false,
                            pass = PointerEventPass.Initial,
                        )
                        val direction = when {
                            down.position.x <= edgeWidth && pagerState.currentPage > 0 -> -1
                            down.position.x >= size.width - edgeWidth &&
                                pagerState.currentPage < pages.lastIndex -> 1
                            else -> 0
                        }
                        if (direction != 0) {
                            var handledByChild = false
                            var cancelled = false
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Final)
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    handledByChild = change.isConsumed
                                    break
                                }
                                if (
                                    event.changes.any { it.id != down.id && it.pressed } ||
                                    (change.position - down.position).getDistance() > touchSlop
                                ) {
                                    cancelled = true
                                    break
                                }
                            }
                            if (!handledByChild && !cancelled) {
                                goTo(pagerState.currentPage + direction)
                            }
                        }
                    }
                }
                .semantics {
                    // 读屏用户的可访问替代：边缘轻点在语义树里暴露为自定义操作。
                    customActions = buildList {
                        if (canGoPrev) {
                            add(
                                CustomAccessibilityAction(tr("上一页", "Previous page")) {
                                    goTo(pagerState.currentPage - 1)
                                    true
                                },
                            )
                        }
                        if (canGoNext) {
                            add(
                                CustomAccessibilityAction(tr("下一页", "Next page")) {
                                    goTo(pagerState.currentPage + 1)
                                    true
                                },
                            )
                        }
                    }
                },
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                beyondViewportPageCount = 1,
                pageSpacing = 0.dp,
                flingBehavior = PagerDefaults.flingBehavior(
                    state = pagerState,
                    pagerSnapDistance = PagerSnapDistance.atMost(1),
                    // 比以前慢一档的吸附：展开 / 退场都走同一条 560ms 缓出曲线，手一松不会「啪」地到位。
                    snapAnimationSpec = tween(
                        durationMillis = 560,
                        easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f),
                    ),
                    snapPositionalThreshold = 0.055f,
                ),
            ) { index ->
                val page = pages[index]
                val pageOffset = (
                    (pagerState.currentPage - index) + pagerState.currentPageOffsetFraction
                    ).coerceIn(-1f, 1f)
                val settled = pagerState.currentPage == index && !pagerState.isScrollInProgress
                // 把 Pager 的整页水平位移抵消掉：背景固定，内容只按页内元素自己进出。
                // 手势、吸附仍由 Pager 负责（左右翻页），画面不再是一块页面滑过去。
                Box(
                    Modifier
                        .fillMaxSize()
                        .zIndex(1f - abs(pageOffset))
                        .graphicsLayer { translationX = pageOffset * windowWidthPx }
                        .then(if (settled) Modifier else Modifier.clearAndSetSemantics { }),
                ) {
                    // targetPage 在拖拽一开始就指向目标页；settledPage 在拖过一半后跟着变。
                    // 两者比较在整个一次翻页里都给出同一个方向（+1 下一页 / -1 上一页）。
                    val direction = if (pagerState.targetPage >= pagerState.settledPage) 1f else -1f
                    val leavingPage = pageOffset * direction > 0.0001f
                    // 不用 isScrollInProgress 选入场公式：它在抬手→fling 接管之间会瞬态 false，
                    // 会让已跟手的新页突然跳到 pageEntry(1) 再弹回（看起来闪两下）。
                    val atRest = abs(pageOffset) < 0.0001f
                    val entry = when {
                        index == 0 && !openingDone -> opening.value
                        leavingPage -> 1f
                        atRest -> if (index == pagerState.currentPage) {
                            // 落定后继续同一时间轴；拖一半取消回原页则直接是完整页。
                            if (index == entryFromPage) 1f else pageEntry.value
                        } else {
                            0f
                        }
                        // 进入页恢复跟手：min(1s 时间轴, 手势拖入进度)。拖动时不会被快甩剪掉，
                        // 落定(pageOffset=0)后同一时间轴继续走完，不会回 0 重播。
                        else -> minOf(
                            pageEntry.value,
                            (1f - abs(pageOffset)).coerceIn(0f, 1f),
                        )
                    }
                    CompositionLocalProvider(
                        LocalAnnualPageOffset provides pageOffset,
                        LocalAnnualPageDirection provides direction,
                        LocalAnnualPageEntry provides entry,
                    ) {
                        AnnualReviewPageContent(
                            page = page,
                            data = data,
                            active = settled,
                            selectedMonth = selectedMonth,
                            onSelectMonth = { selectedMonth = it },
                            posterPreview = posterPreview,
                            privacy = privacy,
                            onPrivacy = { privacy = it },
                            onSavePoster = ::savePoster,
                            onSharePoster = ::sharePoster,
                            onExit = onExit,
                        )
                    }
                }
            }
        }

        toast?.let { message ->
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 28.dp)
                    .padding(bottom = 28.dp),
                shape = RoundedCornerShape(50),
                color = Color(0xFF1F1F24),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.15f)),
            ) {
                Text(
                    text = message,
                    color = AnnualInk,
                    fontSize = 13.5.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun AnnualFallback(
    title: String,
    body: String,
    onBack: () -> Unit,
) {
    Box(Modifier.fillMaxSize().background(AnnualBg)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = MileNoteIcons.Back,
                    contentDescription = tr("返回", "Back"),
                    tint = AnnualSub,
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = tr("年度回顾", "Year in review"),
                        color = AnnualAmber,
                        fontSize = 12.5.sp,
                        letterSpacing = 2.sp,
                    )
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = title,
                        color = AnnualInk,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Light,
                        lineHeight = 31.sp,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = body,
                        color = AnnualSub,
                        fontSize = 14.5.sp,
                        lineHeight = 20.sp,
                    )
                }
            }
        }
    }
}
