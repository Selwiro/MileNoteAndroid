package com.milenote.android.ui.screens.annual

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale

internal val AnnualBg = Color(0xFF0D0D0F)
internal val AnnualPanel = Color(0xFF16161A)
internal val AnnualInk = Color(0xFFF5F5F3)
internal val AnnualBody = Color(0xFFD6D6DC)
internal val AnnualSub = Color(0xFF9E9EA6)
internal val AnnualDim = Color(0xFF6B6B73)
internal val AnnualFaint = Color(0xFF3E3E45)
internal val AnnualAmber = Color(0xFFE09153)
internal val AnnualLine = Color(0x1FFFFFFF)
internal val AnnualLineMid = Color(0x2BFFFFFF)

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
    AnnualReviewContent(data = data, onBack = onBack)
}

@Composable
private fun AnnualReviewContent(
    data: AnnualReviewData,
    onBack: () -> Unit,
) {
    val pages = remember(data) { annualReviewPages(data) }
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    var chaptersOpen by remember { mutableStateOf(false) }
    var selectedMonth by rememberSaveable(data.year) { mutableIntStateOf(-1) }
    var posterDark by rememberSaveable { mutableStateOf(true) }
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
    val captureScale = minOf(
        1f,
        windowWidthPx / (360f * 3f),
        windowHeightPx / (640f * 3f),
    ).coerceAtLeast(0.1f)
    val fileBase = "milenote-${data.year}-annual-review-${if (posterDark) "obsidian" else "paper"}" +
        (if (privacy) "-private" else "")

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
    LaunchedEffect(data, posterDark, privacy) {
        posterPreview = null
        withFrameNanos { }
        withFrameNanos { }
        posterPreview = runCatching { exportLayer.toImageBitmap() }.getOrNull()
    }

    fun goTo(index: Int) {
        val target = index.coerceIn(0, pages.lastIndex)
        if (target != pagerState.currentPage) {
            scope.launch { pagerState.animateScrollToPage(target) }
        }
    }

    Box(Modifier.fillMaxSize().background(AnnualBg)) {
        // 离屏 1080×1920 手账：只负责录制，放在最底层且几乎透明；真正的屏幕内容会盖住它。
        CompositionLocalProvider(LocalDensity provides Density(3f * captureScale, 1f)) {
            Box(
                Modifier
                    .size(360.dp, 640.dp)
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
                        dark = posterDark,
                        privacy = privacy,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        Column(Modifier.fillMaxSize()) {
            AnnualHeader(
                name = annualVehicleName(data.name),
                pages = pages,
                currentPage = pagerState.currentPage,
                onBack = onBack,
                onQuickExport = { goTo(pages.lastIndex) },
                onReplay = { goTo(0) },
            )

            Box(Modifier.weight(1f).fillMaxWidth()) {
                VerticalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    beyondViewportPageCount = 1,
                    pageSpacing = 0.dp,
                ) { index ->
                    val page = pages[index]
                    val active = pagerState.currentPage == index
                    val pagePosition = kotlin.math.abs(
                        (pagerState.currentPage - index) + pagerState.currentPageOffsetFraction,
                    ).coerceIn(0f, 1f)
                    Box(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayerScale(pagePosition),
                    ) {
                        AnnualReviewPageContent(
                            page = page,
                            data = data,
                            active = active,
                            selectedMonth = selectedMonth,
                            onSelectMonth = { selectedMonth = it },
                            posterPreview = posterPreview,
                            posterDark = posterDark,
                            privacy = privacy,
                            onSkin = { posterDark = it },
                            onPrivacy = { privacy = it },
                            onSavePoster = ::savePoster,
                            onSharePoster = ::sharePoster,
                        )
                    }
                }

                // 左右边缘 32dp 轻点翻页（只覆盖 pager 区域，不挡顶栏 / 底栏）。
                if (pagerState.currentPage > 0) {
                    Box(
                        Modifier
                            .align(Alignment.CenterStart)
                            .fillMaxHeight()
                            .width(32.dp)
                            .clickableWithoutIndication(tr("上一页", "Previous page")) {
                                goTo(pagerState.currentPage - 1)
                            },
                    )
                }
                if (pagerState.currentPage < pages.lastIndex) {
                    Box(
                        Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight()
                            .width(32.dp)
                            .clickableWithoutIndication(tr("下一页", "Next page")) {
                                goTo(pagerState.currentPage + 1)
                            },
                    )
                }
            }

            AnnualFooter(
                currentPage = pagerState.currentPage,
                pageCount = pages.size,
                onOpenChapters = { chaptersOpen = true },
                onNext = { goTo(if (pagerState.currentPage >= pages.lastIndex) 0 else pagerState.currentPage + 1) },
                atEnd = pagerState.currentPage >= pages.lastIndex,
            )
        }

        toast?.let { message ->
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 28.dp)
                    .padding(bottom = 72.dp),
                shape = RoundedCornerShape(50),
                color = Color(0xFF1F1F24),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.15f)),
            ) {
                Text(
                    text = message,
                    color = AnnualInk,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }
    }

    if (chaptersOpen) {
        AnnualChapterSheet(
            pages = pages,
            currentPage = pagerState.currentPage,
            onDismiss = { chaptersOpen = false },
            onPick = { index ->
                chaptersOpen = false
                goTo(index)
            },
        )
    }
}

/** 翻页时离屏页轻微缩小 + 降透明；当前页保持完整大小。 */
private fun Modifier.graphicsLayerScale(position: Float): Modifier =
    this.then(
        Modifier.graphicsLayer {
            val eased = position.coerceIn(0f, 1f)
            val scale = 1f - 0.045f * eased
            scaleX = scale
            scaleY = scale
            alpha = 1f - 0.62f * eased
        },
    )

/** 可点击的无涟漪区域（左右边缘 invisible tap）。 */
private fun Modifier.clickableWithoutIndication(
    label: String,
    onClick: () -> Unit,
): Modifier = this
    .semantics { contentDescription = label }
    .clickable(onClickLabel = label, onClick = onClick)

@Composable
private fun AnnualHeader(
    name: String,
    pages: List<AnnualReviewPage>,
    currentPage: Int,
    onBack: () -> Unit,
    onQuickExport: () -> Unit,
    onReplay: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(AnnualBg)
            .statusBarsPadding()
            .padding(top = 6.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            pages.forEachIndexed { index, _ ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(2.dp)
                        .background(
                            color = when {
                                index == currentPage -> AnnualAmber
                                index < currentPage -> Color.White.copy(alpha = 0.65f)
                                else -> Color.White.copy(alpha = 0.12f)
                            },
                            shape = RoundedCornerShape(50),
                        ),
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = MileNoteIcons.Back,
                    contentDescription = tr("返回", "Back"),
                    tint = AnnualSub,
                    modifier = Modifier.size(21.dp),
                )
            }
            Spacer(Modifier.width(2.dp))
            Box(
                Modifier
                    .size(6.dp)
                    .background(AnnualAmber, CircleShape),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = name,
                color = Color(0xFFD3D3D8),
                fontSize = 12.sp,
                letterSpacing = 1.2.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onQuickExport) {
                Icon(
                    imageVector = MileNoteIcons.Forward,
                    contentDescription = tr("直达年度手账", "Jump to the annual journal"),
                    tint = AnnualSub,
                    modifier = Modifier.size(19.dp),
                )
            }
            IconButton(onClick = onReplay) {
                Icon(
                    imageVector = MileNoteIcons.Refresh,
                    contentDescription = tr("从头再看", "Start again"),
                    tint = AnnualSub,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}

@Composable
private fun AnnualFooter(
    currentPage: Int,
    pageCount: Int,
    onOpenChapters: () -> Unit,
    onNext: () -> Unit,
    atEnd: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(AnnualBg)
            .navigationBarsPadding()
            .padding(start = 10.dp, end = 20.dp, top = 2.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(
            onClick = onOpenChapters,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text(
                text = String.format(Locale.ROOT, "%02d / %02d", currentPage + 1, pageCount),
                color = AnnualDim,
                fontSize = 11.sp,
                letterSpacing = 1.8.sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
        }
        Spacer(Modifier.weight(1f))
        Surface(
            onClick = onNext,
            shape = CircleShape,
            color = Color.White.copy(alpha = 0.06f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.15f)),
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (atEnd) tr("再看一遍", "Read again") else tr("下一页", "Next"),
                    color = Color(0xFFE0E0E4),
                    fontSize = 11.sp,
                )
                Spacer(Modifier.width(8.dp))
                Text("→", color = AnnualAmber, fontSize = 13.sp)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AnnualChapterSheet(
    pages: List<AnnualReviewPage>,
    currentPage: Int,
    onDismiss: () -> Unit,
    onPick: (Int) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF18181C),
        contentColor = AnnualInk,
        dragHandle = {
            Box(
                Modifier
                    .padding(vertical = 12.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .background(Color.White.copy(alpha = 0.22f), CircleShape),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 12.dp),
        ) {
            Text(
                text = tr("章节直达", "Chapters"),
                color = AnnualAmber,
                fontSize = 11.sp,
                letterSpacing = 1.6.sp,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
            )
            pages.forEachIndexed { index, page ->
                val current = index == currentPage
                Surface(
                    onClick = { onPick(index) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (current) Color.White.copy(alpha = 0.09f) else Color.Transparent,
                    contentColor = AnnualInk,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp)
                        .heightIn(min = 48.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = String.format(Locale.ROOT, "%02d", index + 1),
                            color = if (current) AnnualAmber else AnnualDim,
                            fontSize = 10.sp,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                        Spacer(Modifier.width(16.dp))
                        Text(
                            text = annualPageTitle(page),
                            color = if (current) AnnualInk else AnnualSub,
                            fontSize = 13.sp,
                            fontWeight = if (current) FontWeight.Medium else FontWeight.Normal,
                            modifier = Modifier.weight(1f),
                        )
                        if (current) {
                            Box(
                                Modifier
                                    .size(6.dp)
                                    .background(AnnualAmber, CircleShape),
                            )
                        }
                    }
                }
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
                        fontSize = 11.sp,
                        letterSpacing = 2.sp,
                    )
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = title,
                        color = AnnualInk,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Light,
                        lineHeight = 31.sp,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = body,
                        color = AnnualSub,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                    )
                }
            }
        }
    }
}
