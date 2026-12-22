package com.milenote.android.ui.screens.annual

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.VerticalPager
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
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
    AnnualReviewContent(data = data)
}

@Composable
private fun AnnualReviewContent(
    data: AnnualReviewData,
) {
    val pages = remember(data) { annualReviewPages(data) }
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { pages.size })
    val scope = rememberCoroutineScope()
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

        Box(Modifier.fillMaxSize()) {
            VerticalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                beyondViewportPageCount = 1,
                pageSpacing = 0.dp,
                flingBehavior = PagerDefaults.flingBehavior(
                    state = pagerState,
                    pagerSnapDistance = PagerSnapDistance.atMost(1),
                    snapAnimationSpec = spring(
                        dampingRatio = 0.86f,
                        stiffness = 260f,
                        visibilityThreshold = 1f,
                    ),
                    snapPositionalThreshold = 0.055f,
                ),
            ) { index ->
                val page = pages[index]
                val pageOffset = (
                    (pagerState.currentPage - index) + pagerState.currentPageOffsetFraction
                    ).coerceIn(-1f, 1f)
                // 离当前页只剩 42% 时就开始入场（而不是等吸附完成）：滑动还在收尾，内容已经接上。
                val active = pagerState.currentPage == index || abs(pageOffset) < 0.42f
                Box(Modifier.fillMaxSize().annualPageMotion(pageOffset)) {
                    // 背景层拿同一个 pageOffset 做反向视差：内容与光晕不再是一块平板一起滑。
                    CompositionLocalProvider(LocalAnnualPageOffset provides pageOffset) {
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
            }

            // 左右边缘 32dp 轻点翻页：全屏时仍可单手切换上一页 / 下一页。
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

/**
 * 翻页景深：当前页保持 1:1；离屏页轻微缩小、降透明、绕 X 轴微倾，并沿运动方向再让开一点，
 * 配合页内背光反向视差形成「一页从另一页下面浮起」的层次。全程由滚动进度驱动，无额外锁帧。
 */
private fun Modifier.annualPageMotion(offset: Float): Modifier =
    this.then(
        Modifier.graphicsLayer {
            val raw = offset.coerceIn(-1f, 1f)
            val distance = abs(raw)
            val eased = distance * distance * (3f - 2f * distance)
            val scale = 1f - 0.075f * eased
            scaleX = scale
            scaleY = scale
            alpha = 1f - 0.58f * eased
            translationY = -raw * 30.dp.toPx()
            rotationX = raw * 3.4f
            transformOrigin = TransformOrigin(0.5f, 0.5f)
            cameraDistance = 22f * density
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
