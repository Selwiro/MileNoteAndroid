package com.milenote.android.ui.screens.annual


import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.milenote.android.domain.calc.AnnualCare
import com.milenote.android.domain.calc.AnnualEnergy
import com.milenote.android.domain.calc.AnnualReviewData
import com.milenote.android.domain.calc.AnnualReviewPage
import com.milenote.android.domain.calc.AnnualTopLocation
import com.milenote.android.domain.format.Format
import com.milenote.android.i18n.DataLabels
import com.milenote.android.i18n.I18n
import com.milenote.android.i18n.Units
import com.milenote.android.i18n.tr
import com.milenote.android.ui.Today
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

internal val AnnualMetalBrush = Brush.verticalGradient(
    listOf(Color(0xFFFFFCF5), Color(0xFFE9DCCB), Color(0xFFA89885)),
)

/** -1..1 的翻页进度；0 为当前页。reveal / 位移都从它来，背景不再读它。 */
internal val LocalAnnualPageOffset = compositionLocalOf { 0f }

/** +1 往下一页（手指向左），-1 往上一页。用来区分「正在离开」和「正在进入」。 */
internal val LocalAnnualPageDirection = compositionLocalOf { 1f }

/**
 * 这一页首次进入时的进度 0→1（已经看过的页恒为 1）。
 * 页内数字 / 弧 / 液位 / 柱 / 印章等第一次到达时随它走完；之后不再倒带、不重复播放。
 */
internal val LocalAnnualPageEntry = compositionLocalOf { 1f }

@Composable
internal fun AnnualReviewPageContent(
    page: AnnualReviewPage,
    data: AnnualReviewData,
    active: Boolean,
    selectedMonth: Int,
    onSelectMonth: (Int) -> Unit,
    posterPreview: ImageBitmap?,
    privacy: Boolean,
    onPrivacy: (Boolean) -> Unit,
    onSavePoster: () -> Unit,
    onSharePoster: () -> Unit,
    onExit: () -> Unit,
) {
    when (page) {
        AnnualReviewPage.COVER -> AnnualCoverPage(data, active)
        AnnualReviewPage.MILEAGE -> AnnualMileagePage(data, active)
        AnnualReviewPage.ENERGY -> AnnualEnergyPage(data, active)
        AnnualReviewPage.SPEND -> AnnualSpendPage(data, active, selectedMonth, onSelectMonth)
        AnnualReviewPage.CARE -> AnnualCarePage(data, active)
        AnnualReviewPage.PERSONA -> AnnualPersonaPage(data, active)
        AnnualReviewPage.POSTER -> AnnualPosterPage(
            data = data,
            active = active,
            preview = posterPreview,
            privacy = privacy,
            onPrivacy = onPrivacy,
            onSave = onSavePoster,
            onShare = onSharePoster,
            onExit = onExit,
        )
    }
}

// ---------------------------------------------------------------------------------------------
// 通用底座
// ---------------------------------------------------------------------------------------------

/**
 * 午夜墨蓝底：右上冰青极光、左下黄铜余温、第二层极淡冷雾 + 固定星尘。
 * 不再画背景横线 / 竖线，免得和前景的细分割线混在一起。
 * 只在 AnnualReviewContent 根节点画一次，翻页全程不动。
 */
@Composable
internal fun AnnualBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        drawRect(AnnualBg)
        // 由午夜蓝向近黑的两端压低，让中间内容浮起来。
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF0B1219), AnnualBg, Color(0xFF06090D)),
            ),
            size = size,
        )
        // 右上冰青极光。
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x3D416E78), Color(0x178DB8B4), Color.Transparent),
                center = Offset(size.width * 0.88f, size.height * 0.17f),
                radius = size.width * 1.02f,
            ),
            size = size,
        )
        // 左下黄铜余温。
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x2EE7A76C), Color(0x0CE7A76C), Color.Transparent),
                center = Offset(size.width * 0.08f, size.height * 0.9f),
                radius = size.width * 0.94f,
            ),
            size = size,
        )
        // 一条斜向、极淡的冷雾，给大面积底色一点方向感（无硬边、无线条）。
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(Color.Transparent, Color(0x0F5C8A92), Color(0x081E4E58), Color.Transparent),
                start = Offset(0f, size.height * 0.36f),
                end = Offset(size.width, size.height * 0.62f),
            ),
            size = size,
        )
        // 固定点位的小星尘，不依赖随机数；暖 / 冷交替点出双强调色。个别亮一点的大星带柔光。
        for (i in 0 until 48) {
            val fx = ((i * 73 + 17) % 103) / 103f
            val fy = ((i * 37 + 11) % 109) / 109f
            val cx = size.width * fx
            val cy = size.height * fy
            val radius = (0.55f + (i % 4) * 0.22f).dp.toPx()
            if (i % 11 == 0) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(AnnualGlacier.copy(alpha = 0.10f), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = 8.dp.toPx(),
                    ),
                    radius = 8.dp.toPx(),
                    center = Offset(cx, cy),
                )
            }
            drawCircle(
                color = when {
                    i % 7 == 0 -> AnnualAmber.copy(alpha = 0.26f)
                    i % 5 == 0 -> AnnualGlacier.copy(alpha = 0.20f)
                    else -> AnnualInk.copy(alpha = 0.12f)
                },
                radius = radius,
                center = Offset(cx, cy),
            )
        }
    }
}

/**
 * 一页的版心：页眉统一从安全区顶下 68dp 开始，2-6 页的下缘统一落在
 * 安全区底上 72dp 的「主圆角块」下沿；备注 / 提示放在下面独立的底部槽里。
 * 1.0× 走这套对齐版心；1.3×、2.0× 与矮屏改成从顶部起的纵向滚动（顶部仍 68dp）。
 * 不做任何元素拉伸；空白的再分配由各页的 40–80dp 级间距和新增模块完成。
 */
@Composable
private fun AnnualPageFrame(
    decoration: @Composable BoxScope.() -> Unit = {},
    top: @Composable ColumnScope.() -> Unit,
    stage: @Composable () -> Unit,
    bottom: @Composable ColumnScope.() -> Unit,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    footerHeight: Dp = 72.dp,
    // 第 4 页专用：四块作为同级模块，由 SpaceBetween 手动算出三个等距间隙。
    // 普通字号用等分高度，大字号仍改纵向滚动并排成固定 18dp 的阅读流。
    equalFlow: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val pageOffset = LocalAnnualPageOffset.current
    val pageEntry = LocalAnnualPageEntry.current
    val pageLeaving = pageOffset * LocalAnnualPageDirection.current > 0.0001f
    val decorationAlpha = if (pageLeaving) {
        1f - abs(pageOffset)
    } else {
        pageEntry
    }.coerceIn(0f, 1f)
    Box(Modifier.fillMaxSize().clipToBounds()) {
        // 页内幽灵字等装饰随页面淡入淡出，但不滑走（背景已经固定在根节点）。
        // 进入侧与 Reveal 共用同一条从手势起跑的 1s 时间轴，拖动中跟手、落定不重播。
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                alpha = decorationAlpha
            },
        ) { decoration() }

        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
        ) {
            val stacked = LocalDensity.current.fontScale > 1.05f || maxHeight < 720.dp
            if (stacked) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(top = 68.dp, bottom = 24.dp),
                ) {
                    if (equalFlow != null) {
                        Column(
                            Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                        ) { equalFlow() }
                    } else {
                        top()
                        Spacer(Modifier.height(18.dp))
                        stage()
                        Spacer(Modifier.height(16.dp))
                        bottom()
                    }
                    footer?.let {
                        Spacer(Modifier.height(8.dp))
                        it.invoke(this)
                    }
                }
            } else {
                Column(Modifier.fillMaxSize().padding(top = 68.dp)) {
                    if (equalFlow != null) {
                        Column(
                            Modifier.fillMaxWidth().weight(1f),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) { equalFlow() }
                    } else {
                        top()
                        Spacer(Modifier.height(18.dp))
                        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                            stage()
                        }
                        Spacer(Modifier.height(16.dp))
                        bottom()
                    }
                    if (footerHeight > 0.dp) {
                        Box(
                            Modifier.fillMaxWidth().height(footerHeight),
                            contentAlignment = Alignment.BottomStart,
                        ) {
                            // footer 用 ColumnScope 接收，方便页内直接排多行脚注；底留 20dp 不贴导航条。
                            Column(Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
                                footer?.invoke(this)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 一次连续的分层交接：t=0 当前页完整 → t=1 下一页完整。
 * 旧页的元素按层稍早退场，新页的元素按层随后落位，区间互相搭接；位移很小，不整页滑动。
 */
@Composable
private fun Reveal(
    active: Boolean,
    delayMillis: Int = 0,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val pageOffset = LocalAnnualPageOffset.current
    val direction = LocalAnnualPageDirection.current
    val distance = abs(pageOffset).coerceIn(0f, 1f)
    val leaving = pageOffset * direction > 0.0001f
    // 离开页仍按手势已翻过的比例退场；进入页用同一条 1s 时间轴，
    // 拖动中再乘 min(时间轴, 手势进度)，落定后接着走完而不重置。
    val t = if (leaving) distance else LocalAnnualPageEntry.current.coerceIn(0f, 1f)
    val weight = (delayMillis / 300f).coerceIn(0f, 1f)
    val progress = if (leaving) {
        val start = 0.02f + 0.18f * weight
        val end = 0.30f + 0.28f * weight
        1f - smoothstep(((t - start) / (end - start)).coerceIn(0f, 1f))
    } else {
        val start = 0.20f + 0.30f * weight
        val end = 0.46f + 0.44f * weight
        smoothstep(((t - start) / (end - start)).coerceIn(0f, 1f))
    }
    Box(
        modifier
            .clipToBounds()
            .graphicsLayer {
                alpha = progress
                val rise = (1f - progress) * 10.dp.toPx()
                translationY = if (leaving) -rise * 0.8f else rise
            },
    ) {
        Box(
            Modifier.graphicsLayer {
                val travel = (1f - progress) * (if (leaving) 12.dp.toPx() else 16.dp.toPx())
                translationX = direction * if (leaving) -travel else travel
            },
        ) { content() }
    }
}

private fun smoothstep(raw: Float): Float = raw * raw * (3f - 2f * raw)

/**
 * 页内数据动作的进度（0→1），由 [LocalAnnualPageEntry] 驱动：
 * 从手势开始就启动 1.0s 时间轴；拖动中用 min(时间轴, 手势进度) 跟手，
 * 落定后同一时间轴继续走完（不重置），离页不倒带。
 */
@Composable
private fun settleProgress(
    active: Boolean = true,
    delayMillis: Int = 0,
    durationMillis: Int = 800,
): Float {
    val entry = LocalAnnualPageEntry.current.coerceIn(0f, 1f)
    val start = (delayMillis / (durationMillis + delayMillis).toFloat()).coerceIn(0f, 0.52f)
    val raw = ((entry - start) / (1f - start)).coerceIn(0f, 1f)
    return smoothstep(raw)
}

@Composable
private fun CountUp(
    value: Double,
    decimals: Int,
    active: Boolean,
    style: TextStyle,
    modifier: Modifier = Modifier,
) {
    // 数字与版面共用同一个进入进度：翻入时就走到终值，不会先显示 0 再在落定后重跳。
    val progress = settleProgress(active = active, durationMillis = 900)
    val format = NumberFormat.getNumberInstance(Locale.US).apply {
        minimumFractionDigits = decimals
        maximumFractionDigits = decimals
    }
    Text(
        text = format.format(value * progress.toDouble()),
        style = style,
        maxLines = 1,
        modifier = modifier,
    )
}

@Composable
private fun AluminumPlate(
    modifier: Modifier = Modifier,
    padding: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF18222C), Color(0xFF0F161E), Color(0xFF131C25)),
                ),
            )
            .border(
                BorderStroke(
                    1.dp,
                    Brush.verticalGradient(
                        listOf(AnnualInk.copy(alpha = 0.24f), AnnualInk.copy(alpha = 0.055f)),
                    ),
                ),
                shape,
            )
            .padding(padding),
        content = content,
    )
}

@Composable
private fun AmberLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = AnnualAmber,
        fontSize = 10.5.sp,
        lineHeight = 14.sp,
        letterSpacing = 2.sp,
        fontWeight = FontWeight.Medium,
        modifier = modifier,
    )
}

@Composable
private fun DimLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = AnnualDim,
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        letterSpacing = 1.5.sp,
        fontWeight = FontWeight.Medium,
        modifier = modifier,
    )
}

/** 统一章节页眉：不再带序号和短横；只留一行较大的主题小标。 */
@Composable
private fun ChapterLabel(
    text: String,
    modifier: Modifier = Modifier,
    contentColor: Color = AnnualSub,
) {
    Text(
        text = text,
        color = contentColor,
        modifier = modifier,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = 1.35.sp,
        fontWeight = FontWeight.Medium,
    )
}

@Composable
private fun Pill(
    text: String,
    modifier: Modifier = Modifier,
    borderColor: Color = AnnualInk.copy(alpha = 0.14f),
    background: Color = AnnualInk.copy(alpha = 0.045f),
    contentColor: Color = AnnualSub,
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(background)
            .border(1.dp, borderColor, CircleShape)
            .padding(horizontal = 11.dp, vertical = 5.dp),
    ) {
        Text(
            text = text,
            color = contentColor,
            fontSize = 11.5.sp,
            lineHeight = 15.sp,
            letterSpacing = 1.1.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun MonumentText(
    text: String,
    fontSize: Int,
    modifier: Modifier = Modifier,
    alpha: Float = 0.07f,
) {
    val stroke = with(LocalDensity.current) { 1.1.dp.toPx() }
    Text(
        text = text,
        modifier = modifier,
        maxLines = 1,
        style = TextStyle(
            fontFamily = FontFamily.Serif,
            fontSize = fontSize.sp,
            fontWeight = FontWeight.Normal,
            lineHeight = fontSize.sp,
            letterSpacing = (-fontSize * 0.04f).sp,
            color = AnnualInk.copy(alpha = alpha),
            drawStyle = Stroke(width = stroke),
        ),
    )
}

// ---------------------------------------------------------------------------------------------
// 01 序章
// ---------------------------------------------------------------------------------------------

@Composable
internal fun AnnualCoverPage(data: AnnualReviewData, active: Boolean) {
    val name = annualVehicleName(data.name)
    val companionDays = data.companionDays
    AnnualPageFrame(
        top = {
            Reveal(active = active, modifier = Modifier.fillMaxWidth()) {
                Column {
                    ChapterLabel(tr("年度行车纪念册", "Annual driving journal"))
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = tr("与「%s」\n走过的 %d", "With “%s”\nyour %d in motion", name, data.year),
                        color = Color.Unspecified,
                        fontSize = 40.sp,
                        fontWeight = FontWeight.Normal,
                        letterSpacing = 0.2.sp,
                        lineHeight = 46.sp,
                        style = TextStyle(
                            brush = AnnualMetalBrush,
                            fontFamily = FontFamily.Serif,
                        ),
                    )
                    Spacer(Modifier.height(10.dp))
                    CoverDivider()
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = annualReviewOpening(data, Today.current.year),
                        color = AnnualBody,
                        fontFamily = FontFamily.Serif,
                        fontSize = 18.5.sp,
                        lineHeight = 28.sp,
                        letterSpacing = 0.2.sp,
                        modifier = Modifier.widthIn(max = 304.dp),
                    )
                }
            }
        },
        stage = {
            Reveal(active = active, delayMillis = 110, modifier = Modifier.fillMaxWidth()) {
                AnnualCoverStage(data = data, active = active)
            }
        },
        bottom = {
            Reveal(active = active, delayMillis = 140, modifier = Modifier.fillMaxWidth()) {
                AnnualCoverPlate(data = data, companionDays = companionDays, active = active)
            }
        },
        footer = {
            Reveal(active = active, delayMillis = 230, modifier = Modifier.fillMaxWidth()) {
                AnnualSwipeHint()
            }
        },
    )
}

/** 标题与开场句之间的黄铜渐变细线 + 中心小菱形（纯装饰）。 */
@Composable
private fun CoverDivider() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .width(20.dp)
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, AnnualAmber.copy(alpha = 0.68f)),
                    ),
                ),
        )
        Box(
            Modifier
                .padding(horizontal = 5.dp)
                .size(4.dp)
                .rotate(45f)
                .background(AnnualGold),
        )
        Box(
            Modifier
                .width(20.dp)
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(AnnualAmber.copy(alpha = 0.68f), Color.Transparent),
                    ),
                ),
        )
    }
}

/**
 * 封面主视觉：年份描边字 + 声波带。回到固定的自然尺寸（196sp / 230dp），
 * 不再随剩余高度伸缩。
 */
@Composable
private fun AnnualCoverStage(
    data: AnnualReviewData,
    active: Boolean,
) {
    val glyphSize = 180
    // 180sp 的年份字在 1.0× 下实测行盒约 211dp；给声波留 6 + 24dp。字号放大时舞台同步加高，
    // 声波不会被挤出；2.0× 起页面本身已走纵向滚动。
    val stageHeight = 241.dp + 211.dp * (LocalDensity.current.fontScale - 1f).coerceAtLeast(0f)
    val enter = settleProgress(active = active, durationMillis = 900)
    Box(
        Modifier.fillMaxWidth().height(stageHeight),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .graphicsLayer {
                        alpha = enter
                        val s = 0.94f + 0.06f * enter
                        scaleX = s
                        scaleY = s
                    }
                    .drawWithContent {
                        clipRect(right = size.width * enter) { this@drawWithContent.drawContent() }
                    },
            ) {
                MonumentText(
                    text = String.format(Locale.ROOT, "%02d", data.year % 100),
                    fontSize = glyphSize,
                    alpha = 0.16f,
                )
            }
            Spacer(Modifier.height(6.dp))
            CoverWaveBand(active = active, lateStart = 180)
        }
    }
}

/** 28 段声波：从中间向两边依次长出；长度沿用原铭牌里的波形。 */
@Composable
private fun CoverWaveBand(active: Boolean, lateStart: Int = 0) {
    val wave = settleProgress(active = active, delayMillis = lateStart, durationMillis = 760)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(24.dp),
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        for (i in 0 until 28) {
            val fullHeight = when {
                i == 18 -> 22.dp
                i in 17..19 -> 13.dp
                i % 7 == 0 -> 12.dp
                i % 3 == 0 -> 8.dp
                else -> 5.dp
            }
            val start = abs(i - 13) / 13f * 0.38f
            val local = ((wave - start) / 0.62f).coerceIn(0f, 1f)
            Box(
                Modifier
                    .weight(1f)
                    .height(fullHeight * local)
                    .background(
                        when {
                            i == 18 -> AnnualAmber
                            i in 14..22 -> AnnualGold.copy(alpha = 0.42f)
                            i % 7 == 0 -> AnnualGlacier.copy(alpha = 0.5f)
                            else -> AnnualInk.copy(alpha = 0.14f)
                        },
                        RoundedCornerShape(50),
                    ),
            )
        }
    }
}

@Composable
private fun AnnualCoverPlate(
    data: AnnualReviewData,
    companionDays: Int?,
    active: Boolean,
) {
    AluminumPlate(modifier = Modifier.fillMaxWidth(), padding = 18.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            Column(Modifier.weight(1f)) {
                DimLabel(annualKindLabel(data.profile))
                Spacer(Modifier.height(4.dp))
                Text(
                    text = data.model.ifBlank { tr("我的年度座驾", "My ride this year") },
                    color = AnnualInk,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Normal,
                    lineHeight = 22.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (data.plate.isNotBlank()) {
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(AnnualBg.copy(alpha = 0.55f))
                        .border(1.dp, AnnualInk.copy(alpha = 0.14f), RoundedCornerShape(7.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = data.plate,
                        color = AnnualBody,
                        fontSize = 11.5.sp,
                        letterSpacing = 0.8.sp,
                        maxLines = 1,
                    )
                }
            }
        }
        Spacer(Modifier.height(13.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(AnnualInk.copy(alpha = 0.1f)))
        Spacer(Modifier.height(13.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
        ) {
            if (companionDays != null) {
                Column(Modifier.weight(1f)) {
                    DimLabel(tr("相伴天数", "Days together"))
                    Row(verticalAlignment = Alignment.Bottom) {
                        CountUp(
                            value = companionDays.toDouble(),
                            decimals = 0,
                            active = active,
                            style = TextStyle(
                                fontFamily = FontFamily.Serif,
                                fontSize = 38.sp,
                                fontWeight = FontWeight.Normal,
                                color = AnnualInk,
                                fontFeatureSettings = "tnum",
                                lineHeight = 42.sp,
                            ),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = tr("天", "days"),
                            color = AnnualSub,
                            fontSize = 11.5.sp,
                            modifier = Modifier.padding(bottom = 5.dp),
                        )
                    }
                }
            } else {
                Column(Modifier.weight(1f)) {
                    DimLabel(tr("首笔记录", "First entry"))
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = annualDateMonthDay(data.firstDate).ifBlank { "—" },
                        color = AnnualInk,
                        fontFamily = FontFamily.Serif,
                        fontSize = 27.sp,
                        fontWeight = FontWeight.Normal,
                    )
                }
            }
            Box(
                Modifier
                    .padding(horizontal = 14.dp)
                    .width(1.dp)
                    .height(38.dp)
                    .background(AnnualInk.copy(alpha = 0.12f)),
            )
            Column(horizontalAlignment = Alignment.End) {
                DimLabel(tr("全年记账", "Entries"))
                Row(verticalAlignment = Alignment.Bottom) {
                    CountUp(
                        value = data.recordCount.toDouble(),
                        decimals = 0,
                        active = active,
                        style = TextStyle(
                            fontFamily = FontFamily.Serif,
                            fontSize = 38.sp,
                            fontWeight = FontWeight.Normal,
                            color = AnnualInk,
                            fontFeatureSettings = "tnum",
                            lineHeight = 42.sp,
                        ),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = tr("笔", "entries"),
                        color = AnnualSub,
                        fontSize = 11.5.sp,
                        modifier = Modifier.padding(bottom = 5.dp),
                    )
                }
            }
        }
    }
}

/** 第 1 页底部的翻页引导：只有停在这一页才显示，离开即随页内元素退场。 */
@Composable
private fun AnnualSwipeHint() {
    val breathe = rememberInfiniteTransition(label = "swipe-hint")
    val nudge by breathe.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "swipe-hint-nudge",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .semantics { contentDescription = tr("左右滑动翻页，或轻点屏幕左右边缘", "Swipe left or right to turn the page, or tap the screen edges") },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = tr("左右滑动翻页", "Swipe left or right to turn the page"),
            color = AnnualSub,
            fontSize = 12.sp,
            letterSpacing = 0.8.sp,
        )
        Spacer(Modifier.width(8.dp))
        Row(
            Modifier.graphicsLayer { translationX = nudge * 4.dp.toPx() },
        ) {
            Text(
                text = "›",
                color = AnnualAmber,
                fontSize = 16.sp,
                lineHeight = 16.sp,
            )
            Text(
                text = "›",
                color = AnnualAmber.copy(alpha = 0.55f),
                fontSize = 16.sp,
                lineHeight = 16.sp,
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 02 里程
// ---------------------------------------------------------------------------------------------

@Composable
internal fun AnnualMileagePage(data: AnnualReviewData, active: Boolean) {
    val total = data.totalKm ?: return
    val fraction = (total / 22_000.0).coerceIn(0.06, 0.94).toFloat()
    val yoy = annualYoyKm(data.yoyKmPercent, data.inProgress)
    val analogy = annualDistanceAnalogy(total)
    val peakMonth = data.peakMonth
    val peakMonthKm = data.peakMonthKm

    AnnualPageFrame(
        top = {
            Reveal(active = active, modifier = Modifier.fillMaxWidth()) {
                Column {
                    ChapterLabel(tr("今年一共跑了", "Kilometres travelled this year"))
                    Spacer(Modifier.height(6.dp))
                    CountUp(
                        value = total,
                        decimals = 0,
                        active = active,
                        style = TextStyle(
                            fontFamily = FontFamily.Serif,
                            fontSize = 64.sp,
                            fontWeight = FontWeight.Normal,
                            letterSpacing = (-2.4).sp,
                            lineHeight = 68.sp,
                            fontFeatureSettings = "tnum",
                            brush = AnnualMetalBrush,
                        ),
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = Units.distanceUnit,
                            color = AnnualSub,
                            fontSize = 11.5.sp,
                            letterSpacing = 2.2.sp,
                        )
                        if (yoy != null) {
                            Pill(
                                text = yoy,
                                borderColor = AnnualAmber.copy(alpha = 0.3f),
                                background = AnnualAmber.copy(alpha = 0.09f),
                                contentColor = AnnualAmber,
                            )
                        }
                    }
                }
            }
        },
        stage = {
            Reveal(active = active, delayMillis = 110, modifier = Modifier.fillMaxWidth()) {
                AnnualMileageStage(
                    fraction = fraction,
                    analogy = analogy,
                    active = active,
                )
            }
        },
        bottom = {
            Reveal(active = active, delayMillis = 200, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AluminumPlate(modifier = Modifier.weight(1f).fillMaxHeight(), padding = 16.dp) {
                        DimLabel(tr("平均每天跑", "Daily average"))
                        Spacer(Modifier.height(9.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            CountUp(
                                value = data.dailyKm ?: 0.0,
                                decimals = 1,
                                active = active,
                                style = TextStyle(
                                    fontFamily = FontFamily.Serif,
                                    fontSize = 29.sp,
                                    fontWeight = FontWeight.Normal,
                                    color = AnnualInk,
                                    fontFeatureSettings = "tnum",
                                    lineHeight = 31.sp,
                                ),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = Units.distanceUnit,
                                color = AnnualSub,
                                fontSize = 10.5.sp,
                                modifier = Modifier.padding(bottom = 4.dp),
                            )
                        }
                    }
                    if (peakMonth != null && peakMonthKm != null) {
                        AluminumPlate(modifier = Modifier.weight(1f).fillMaxHeight(), padding = 16.dp) {
                            DimLabel(tr("跑得最远的月份", "Busiest month"))
                            Spacer(Modifier.height(9.dp))
                            Text(
                                text = tr("%d 月", "Month %d", peakMonth),
                                color = AnnualInk,
                                fontFamily = FontFamily.Serif,
                                fontSize = 29.sp,
                                fontWeight = FontWeight.Normal,
                                lineHeight = 31.sp,
                            )
                        }
                    }
                }
                if (peakMonth != null && peakMonthKm != null) {
                    Spacer(Modifier.height(12.dp))
                    PeakMonthProgressCard(
                        month = peakMonth,
                        km = peakMonthKm,
                        totalKm = total,
                        monthsWithData = data.monthsWithData,
                        active = active,
                    )
                }
                }
            }
        },
    )
}

/**
 * 底部整宽圆角卡：最远月份跑了多少公里。
 * 进度条按公里数算，满格 1,500 公里（更高的月份按 500 取整放宽）；
 * 1217 公里的最远月份会占约 81% 长度，条上另画月均里程刻度做对照。
 */
@Composable
private fun PeakMonthProgressCard(
    month: Int,
    km: Double,
    totalKm: Double,
    monthsWithData: Int,
    active: Boolean,
) {
    val scaleMax = maxOf(1500.0, kotlin.math.ceil(km / 500.0) * 500.0)
    val averageKm = if (monthsWithData > 0) totalKm / monthsWithData else totalKm / 12.0
    val peakFraction = (km / scaleMax).coerceIn(0.0, 1.0).toFloat()
    val averageFraction = (averageKm / scaleMax).coerceIn(0.0, 1.0).toFloat()
    val progress = settleProgress(active = active, delayMillis = 260, durationMillis = 760)
    val fill = (peakFraction * progress).coerceIn(0f, 1f)
    AluminumPlate(modifier = Modifier.fillMaxWidth(), padding = 16.dp) {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.Bottom) {
                DimLabel(tr("最远月份里程", "Busiest month's distance"), Modifier.weight(1f))
                Text(
                    text = "${Format.fmt(km)} ${Units.distanceUnit}",
                    color = AnnualInk,
                    fontFamily = FontFamily.Serif,
                    fontSize = 24.sp,
                    lineHeight = 27.sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = tr("月均 ", "Monthly avg ") + "${Format.fmt(averageKm.roundToInt().toDouble())} ${Units.distanceUnit}",
                color = AnnualGlacier,
                fontSize = 11.5.sp,
                lineHeight = 15.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .graphicsLayer { alpha = progress }
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        val center = constraints.maxWidth * averageFraction
                        val x = (center - placeable.width / 2f).roundToInt()
                            .coerceIn(0, (constraints.maxWidth - placeable.width).coerceAtLeast(0))
                        layout(constraints.maxWidth, placeable.height) { placeable.place(x, 0) }
                    },
            )
            Spacer(Modifier.height(2.dp))
            Canvas(Modifier.fillMaxWidth().height(16.dp)) {
                val y = size.height / 2f
                val trackHeight = 10.dp.toPx()
                val corner = androidx.compose.ui.geometry.CornerRadius(5.dp.toPx())
                drawRoundRect(
                    color = AnnualInk.copy(alpha = 0.09f),
                    topLeft = Offset(0f, y - trackHeight / 2f),
                    size = Size(size.width, trackHeight),
                    cornerRadius = corner,
                )
                val fillWidth = size.width * fill
                if (fillWidth > 0.5f) {
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            listOf(AnnualAmber.copy(alpha = 0.45f), AnnualGold),
                        ),
                        topLeft = Offset(0f, y - trackHeight / 2f),
                        size = Size(fillWidth, trackHeight),
                        cornerRadius = corner,
                    )
                }
                val averageX = size.width * averageFraction
                drawLine(
                    color = AnnualGlacier.copy(alpha = progress.coerceIn(0f, 1f)),
                    start = Offset(averageX, y - 7.dp.toPx()),
                    end = Offset(averageX, y + 7.dp.toPx()),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = tr("%d 月", "Month %d", month),
                    color = AnnualAmber,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = tr("满格 ", "Full scale ") + "${Format.fmt(scaleMax)} ${Units.distanceUnit}",
                    color = AnnualDim,
                    fontSize = 11.5.sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
            }
        }
    }
}

/** 里程主视觉：右侧刻度弧 + 左下的类比句；固定 330dp 舞台、0.34 屏宽的弧，不再吃余量。 */
@Composable
private fun AnnualMileageStage(
    fraction: Float,
    analogy: String?,
    active: Boolean,
) {
    val sweep = settleProgress(active = active, durationMillis = 1000)
    Box(Modifier.fillMaxWidth().height(270.dp)) {
        Canvas(Modifier.fillMaxSize()) {
            val cx = size.width * 0.90f
            val cy = size.height * 0.46f
            val outer = minOf(size.width * 0.34f, size.height * 0.44f).coerceAtLeast(120.dp.toPx())
            val inner = outer - 9.dp.toPx()
            for (i in 0..35) {
                val angle = Math.toRadians(145.0 + i * 230.0 / 35.0)
                val activeTick = i / 35f <= fraction * sweep
                drawLine(
                    color = when {
                        activeTick -> AnnualInk.copy(alpha = 0.58f)
                        else -> AnnualInk.copy(alpha = 0.11f)
                    },
                    start = Offset(cx + cos(angle).toFloat() * outer, cy + sin(angle).toFloat() * outer),
                    end = Offset(cx + cos(angle).toFloat() * inner, cy + sin(angle).toFloat() * inner),
                    strokeWidth = if (i % 5 == 0) 1.7.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
            val arcRadius = outer - 28.dp.toPx()
            drawCircle(
                color = AnnualInk.copy(alpha = 0.05f),
                radius = arcRadius,
                center = Offset(cx, cy),
                style = Stroke(width = 1.4.dp.toPx()),
            )
            drawCircle(
                color = AnnualInk.copy(alpha = 0.035f),
                radius = arcRadius - 15.dp.toPx(),
                center = Offset(cx, cy),
                style = Stroke(width = 1.dp.toPx()),
            )
            drawArc(
                color = AnnualGlacier.copy(alpha = 0.9f),
                startAngle = 145f,
                sweepAngle = 230f * fraction * sweep,
                useCenter = false,
                topLeft = Offset(cx - arcRadius, cy - arcRadius),
                size = Size(arcRadius * 2, arcRadius * 2),
                style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round),
            )
            val markerAngle = Math.toRadians(145.0 + 230.0 * fraction * sweep)
            val marker = Offset(
                cx + cos(markerAngle).toFloat() * arcRadius,
                cy + sin(markerAngle).toFloat() * arcRadius,
            )
            val markerScale = 0.6f + 0.4f * sweep
            drawCircle(
                AnnualAmber.copy(alpha = 0.16f),
                radius = 9.dp.toPx() * markerScale,
                center = marker,
            )
            drawCircle(AnnualAmber, radius = 3.1.dp.toPx() * markerScale, center = marker)
        }

        if (analogy != null) {
            Row(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .widthIn(max = 184.dp)
                    .height(IntrinsicSize.Min),
            ) {
                Box(
                    Modifier
                        .width(1.5.dp)
                        .fillMaxHeight()
                        .background(
                            Brush.verticalGradient(
                                listOf(AnnualAmber, AnnualAmber.copy(alpha = 0.16f)),
                            ),
                        ),
                )
                Spacer(Modifier.width(13.dp))
                Text(
                    text = analogy,
                    color = AnnualInk,
                    fontFamily = FontFamily.Serif,
                    fontSize = 19.5.sp,
                    fontWeight = FontWeight.Normal,
                    lineHeight = 30.sp,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 03 能耗
// ---------------------------------------------------------------------------------------------

@Composable
internal fun AnnualEnergyPage(data: AnnualReviewData, active: Boolean) {
    val fuel = data.energy.fuel
    val electric = data.energy.electric
    if (fuel != null && electric != null) {
        AnnualDualEnergyPage(data, active)
    } else {
        val flow = fuel ?: electric ?: return
        AnnualSingleEnergyPage(data, flow, electric = electric != null, active = active)
    }
}

@Composable
private fun AnnualSingleEnergyPage(
    data: AnnualReviewData,
    flow: AnnualEnergy,
    electric: Boolean,
    active: Boolean,
) {
    val rate = flow.shownRate
    val heroDecimals = if (electric) 1 else 2
    val fillFraction = if (flow.count > 0) {
        ((flow.amount / flow.count) / if (electric) 70.0 else 55.0).coerceIn(0.2, 0.88)
    } else {
        0.2
    }
    val flowAccent = if (electric) AnnualGlacier else AnnualAmber

    AnnualPageFrame(
        decoration = {
            MonumentText(
                text = if (electric) tr("电", "E") else tr("油", "F"),
                fontSize = 178,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 10.dp, y = 24.dp),
            )
        },
        top = {
            Reveal(active = active, modifier = Modifier.fillMaxWidth()) {
                Column {
                    ChapterLabel(
                        if (electric) tr("全年用电", "Electricity this year") else tr("全年用油", "Fuel this year"),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (electric) {
                            tr("安静且省心的每一度电", "Every quiet kilowatt-hour")
                        } else {
                            tr("脚感很稳的一年", "A steady year on the road")
                        },
                        color = Color.Unspecified,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Normal,
                        lineHeight = 44.sp,
                        style = TextStyle(
                            brush = AnnualMetalBrush,
                            fontFamily = FontFamily.Serif,
                        ),
                    )
                }
            }
        },
        stage = {
            Reveal(active = active, delayMillis = 120, modifier = Modifier.fillMaxWidth()) {
            val gaugeHeight = if (flow.discount > 0.0) 370.dp else 354.dp
            val rise = settleProgress(active = active, delayMillis = 120, durationMillis = 760)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(19.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 液位管
                Box(
                    modifier = Modifier
                        .width(108.dp)
                        .height(gaugeHeight)
                        .clip(RoundedCornerShape(34.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF111A22), Color(0xFF0A1016)),
                            ),
                        )
                        .border(
                            BorderStroke(
                                1.dp,
                                Brush.verticalGradient(
                                    listOf(flowAccent.copy(alpha = 0.4f), AnnualInk.copy(alpha = 0.07f)),
                                ),
                            ),
                            RoundedCornerShape(34.dp),
                        ),
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .fillMaxHeight((fillFraction * rise).toFloat().coerceIn(0f, 1f))
                            .background(
                                Brush.verticalGradient(
                                    if (electric) {
                                        listOf(AnnualGlacier.copy(alpha = 0.4f), AnnualGlacier.copy(alpha = 0.12f), AnnualGlacier.copy(alpha = 0.035f))
                                    } else {
                                        listOf(AnnualGold.copy(alpha = 0.34f), AnnualAmber.copy(alpha = 0.12f), AnnualAmber.copy(alpha = 0.035f))
                                    },
                                ),
                            ),
                    ) {
                        Box(
                            Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .height(1.5.dp)
                                .background(flowAccent.copy(alpha = 0.85f)),
                        )
                    }
                    SetOfTicks(Modifier.align(Alignment.CenterEnd))
                    Text(
                        text = if (electric) {
                            tr("充电 %d 次", "Charged %d×", flow.count)
                        } else {
                            tr("加油 %d 次", "Filled up %d×", flow.count)
                        },
                        color = AnnualInk,
                        fontSize = 11.sp,
                        letterSpacing = 0.3.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(bottom = 16.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f).padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = if (electric) {
                            tr("平均每百公里用电", "Average electricity use per 100 km")
                        } else {
                            tr("平均每百公里用油", "Average fuel use per 100 km")
                        },
                        color = AnnualDim,
                        fontSize = 10.5.sp,
                        lineHeight = 14.sp,
                        letterSpacing = 1.7.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.height(5.dp))
                    if (rate != null) {
                        CountUp(
                            value = rate,
                            decimals = heroDecimals,
                            active = active,
                            style = TextStyle(
                                fontFamily = FontFamily.Serif,
                                fontSize = 60.sp,
                                fontWeight = FontWeight.Normal,
                                letterSpacing = (-2.0).sp,
                                lineHeight = 66.sp,
                                fontFeatureSettings = "tnum",
                                brush = AnnualMetalBrush,
                            ),
                        )
                    } else {
                        Text(
                            text = "—",
                            color = AnnualInk,
                            fontFamily = FontFamily.Serif,
                            fontSize = 54.sp,
                            fontWeight = FontWeight.Normal,
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = if (electric) Units.energyConsumption else Units.consumption,
                        color = AnnualSub,
                        fontSize = 13.5.sp,
                        letterSpacing = 0.4.sp,
                    )
                    // 不再显示「N 段满箱 / 满电区间」；只有无值或估算时才保留提示。
                    val rateCaption = when {
                        rate == null -> tr(
                            "还没有满%s区间",
                            "No full-%s span yet",
                            if (electric) tr("电", "charge") else tr("箱", "tank"),
                        )
                        flow.rateIsEstimate -> tr("估算 · 依据累计充电量", "Estimate from cumulative energy")
                        else -> null
                    }
                    if (rateCaption != null) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = rateCaption,
                            color = AnnualDim,
                            fontSize = 11.5.sp,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Box(Modifier.fillMaxWidth().height(1.dp).background(AnnualInk.copy(alpha = 0.09f)))
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = if (electric) tr("全年一共充电", "Total charged") else tr("全年一共加油", "Total fuel"),
                        color = AnnualDim,
                        fontSize = 10.5.sp,
                        letterSpacing = 1.5.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (electric) {
                            "${Format.fmt(flow.amount)} ${Units.energyUnit}"
                        } else {
                            "${Format.fmt(flow.amount)} ${Units.volumeUnit}"
                        },
                        color = AnnualInk,
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Light,
                    )
                    val perKm = data.energyCostPerKm
                    if (perKm != null) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = tr("平均每公里花销", "Average cost per km"),
                            color = AnnualDim,
                            fontSize = 10.5.sp,
                            letterSpacing = 1.5.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "${Units.currencySymbol}${Format.money(perKm)}",
                            color = AnnualAmber,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Light,
                        )
                    }
                    // 优惠按本页其他数据行的样式排在右列末尾：暗色小标签 + 23sp Light 金额，不用琥珀强调。
                    if (flow.discount > 0.0) {
                        Spacer(Modifier.height(10.dp))
                        AnnualSavingsInline(
                            label = if (electric) {
                                tr("全年充电优惠", "Charging discounts")
                            } else {
                                tr("全年加油优惠", "Fuel discounts")
                            },
                            saved = flow.discount,
                        )
                    }
                }
            }
            }
        },
        bottom = {
            val lowPrice = flow.minUnitPrice
            val highPrice = flow.maxUnitPrice
            if (lowPrice != null && highPrice != null) {
                Reveal(active = active, delayMillis = 220, modifier = Modifier.fillMaxWidth()) {
                    EnergyPriceRangeCard(
                        low = lowPrice,
                        high = highPrice,
                        unit = if (electric) Units.energyUnit else Units.volumeUnit,
                        accent = flowAccent,
                        active = active,
                    )
                }
            }
        },
        footer = {
            Reveal(active = active, delayMillis = 280, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (electric) {
                        tr(
                            "电耗按满电法逐段计算。",
                            "Electricity use is calculated with the full-charge method.",
                        )
                    } else {
                        tr(
                            "油耗按满箱法逐段计算。",
                            "Fuel use is calculated with the full-tank method.",
                        )
                    },
                    color = AnnualFaint,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                )
            }
        },
    )
}

/**
 * 单能源页的价格区间：用一条带两端标记的横条表示最低–最高价，
 * 两个端点各挂一个数值；比原来一整行 "¥7.17–7.84 / 升" 更直观。
 */
@Composable
private fun EnergyPriceRangeCard(
    low: Double,
    high: Double,
    unit: String,
    accent: Color,
    active: Boolean,
    title: String = tr("最低与最高单价", "Lowest–highest unit price"),
) {
    val appear = settleProgress(active = active, delayMillis = 240, durationMillis = 760)
    AluminumPlate(modifier = Modifier.fillMaxWidth(), padding = 16.dp) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DimLabel(title, Modifier.weight(1f))
                Text(
                    text = "${Units.currencySymbol} / $unit",
                    color = AnnualDim,
                    fontSize = 11.5.sp,
                    letterSpacing = 0.4.sp,
                )
            }
            Spacer(Modifier.height(8.dp))
            Canvas(Modifier.fillMaxWidth().height(28.dp)) {
                val y = size.height / 2f
                val startX = 28.dp.toPx()
                val endX = size.width - 28.dp.toPx()
                val handled = smoothstep(appear)
                // 轨道铺满，两端的极值标记向内缩，露出一点空轨道，不再顶着卡片边。
                drawRoundRect(
                    color = AnnualInk.copy(alpha = 0.09f),
                    topLeft = Offset(0f, y - 2.dp.toPx()),
                    size = Size(size.width, 4.dp.toPx()),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()),
                )
                val progressWidth = (endX - startX) * handled
                if (progressWidth > 0.5f) {
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            listOf(AnnualGlacier.copy(alpha = 0.55f), accent.copy(alpha = 0.7f), AnnualGold),
                            startX = startX,
                            endX = endX,
                        ),
                        topLeft = Offset(startX, y - 2.dp.toPx()),
                        size = Size(progressWidth, 4.dp.toPx()),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()),
                    )
                }
                val markerAlpha = handled.coerceIn(0f, 1f)
                drawCircle(AnnualGold.copy(alpha = markerAlpha), radius = 5.5.dp.toPx(), center = Offset(startX, y))
                drawCircle(AnnualAmber.copy(alpha = markerAlpha), radius = 5.5.dp.toPx(), center = Offset(endX, y))
                drawCircle(AnnualBg.copy(alpha = markerAlpha), radius = 2.2.dp.toPx(), center = Offset(startX, y))
                drawCircle(AnnualBg.copy(alpha = markerAlpha), radius = 2.2.dp.toPx(), center = Offset(endX, y))
            }
            Spacer(Modifier.height(5.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = tr("最低", "Low") + "  ${Units.currencySymbol}${Format.money(low)}",
                    color = AnnualGold,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
                Text(
                    text = tr("最高", "High") + "  ${Units.currencySymbol}${Format.money(high)}",
                    color = AnnualAmber,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
            }
        }
    }
}

/**
 * 和右列「全年一共加油」「平均每公里花销」同款：暗色小标签 + 23sp Light 金额。
 * 不另加短线、底色或琥珀高亮；只在优惠合计 > 0 时出现，不编造「已省 0 元」。
 */
@Composable
private fun AnnualSavingsInline(
    label: String,
    saved: Double,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Text(
            text = label,
            color = AnnualDim,
            fontSize = 10.5.sp,
            lineHeight = 14.sp,
            letterSpacing = 1.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "${Units.currencySymbol}${Format.money(saved)}",
            color = AnnualInk,
            fontSize = 23.sp,
            fontWeight = FontWeight.Light,
            lineHeight = 26.sp,
            maxLines = 1,
            style = TextStyle(fontFeatureSettings = "tnum"),
        )
    }
}

@Composable
private fun SetOfTicks(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .padding(top = 24.dp, bottom = 48.dp, end = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.End,
    ) {
        for (i in 0 until 7) {
            Box(
                Modifier
                    .width(if (i % 2 == 0) 15.dp else 8.dp)
                    .height(1.dp)
                    .background(AnnualInk.copy(alpha = if (i % 2 == 0) 0.42f else 0.17f)),
            )
        }
    }
}

@Composable
private fun AnnualDualEnergyPage(data: AnnualReviewData, active: Boolean) {
    val fuel = data.energy.fuel ?: return
    val electric = data.energy.electric ?: return
    val totalCost = fuel.cost + electric.cost
    val fuelShare = if (totalCost > 0.0) fuel.cost / totalCost else null
    val electricShare = if (totalCost > 0.0) electric.cost / totalCost else null

    AnnualPageFrame(
        decoration = {
            MonumentText(
                text = tr("双擎", "DUAL"),
                fontSize = 146,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 8.dp, y = 20.dp),
            )
        },
        top = {
            Reveal(active = active, modifier = Modifier.fillMaxWidth()) {
                Column {
                    ChapterLabel(tr("油与电的账", "Two streams, one ledger"))
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = tr("油电同行的这一年", "Fuel and charge, the year together"),
                    color = Color.Unspecified,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Normal,
                    lineHeight = 44.sp,
                    style = TextStyle(
                        brush = AnnualMetalBrush,
                        fontFamily = FontFamily.Serif,
                    ),
                    )
                }
            }
        },
        stage = {
            Reveal(active = active, delayMillis = 120, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(13.dp),
                    ) {
                        DualEnergyCard(
                            flow = fuel,
                            electric = false,
                            share = fuelShare,
                            active = active,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                        DualEnergyCard(
                            flow = electric,
                            electric = true,
                            share = electricShare,
                            active = active,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                    val fuelLow = fuel.minUnitPrice
                    val fuelHigh = fuel.maxUnitPrice
                    if (fuelLow != null && fuelHigh != null) {
                        Spacer(Modifier.height(14.dp))
                        EnergyPriceRangeCard(
                            low = fuelLow,
                            high = fuelHigh,
                            unit = Units.volumeUnit,
                            accent = AnnualAmber,
                            active = active,
                            title = tr("最低与最高油价", "Lowest–highest fuel price"),
                        )
                    }
                    val electricLow = electric.minUnitPrice
                    val electricHigh = electric.maxUnitPrice
                    if (electricLow != null && electricHigh != null) {
                        Spacer(Modifier.height(12.dp))
                        EnergyPriceRangeCard(
                            low = electricLow,
                            high = electricHigh,
                            unit = Units.energyUnit,
                            accent = AnnualGlacier,
                            active = active,
                            title = tr("最低与最高电价", "Lowest–highest electricity price"),
                        )
                    }
                }
            }
        },
        bottom = {
            Reveal(active = active, delayMillis = 230, modifier = Modifier.fillMaxWidth()) {
                Column {
                val perKm = data.energyCostPerKm
                val fuelDiscount = fuel.discount
                val electricDiscount = electric.discount
                val totalDiscount = fuelDiscount + electricDiscount
                val savingsLabel = when {
                    fuelDiscount > 0.0 && electricDiscount > 0.0 ->
                        tr("全年加油 + 充电优惠", "Fuel + charging discounts")
                    fuelDiscount > 0.0 -> tr("全年加油优惠", "Fuel discounts")
                    else -> tr("全年充电优惠", "Charging discounts")
                }
                // 优惠并入同一张「油电合算」铝卡内部，不再另叠一条横向圆角条。
                if (perKm != null || totalDiscount > 0.0) {
                    AluminumPlate(modifier = Modifier.fillMaxWidth(), padding = 18.dp) {
                        Column(Modifier.fillMaxWidth()) {
                            if (perKm != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = tr("油电合起来，每公里花销", "Combined energy cost per km"),
                                            color = AnnualDim,
                                            fontSize = 12.sp,
                                            letterSpacing = 1.4.sp,
                                            fontWeight = FontWeight.Medium,
                                        )
                                        Spacer(Modifier.height(3.dp))
                                        Row(verticalAlignment = Alignment.Bottom) {
                                            Text(
                                                text = Units.currencySymbol,
                                                color = AnnualSub,
                                                fontSize = 14.5.sp,
                                                modifier = Modifier.padding(bottom = 4.dp),
                                            )
                                            CountUp(
                                                value = perKm,
                                                decimals = 2,
                                                active = active,
                                                style = TextStyle(
                                                    fontFamily = FontFamily.Serif,
                                                    fontSize = 36.sp,
                                                    fontWeight = FontWeight.Normal,
                                                    color = AnnualInk,
                                                    fontFeatureSettings = "tnum",
                                                    lineHeight = 40.sp,
                                                ),
                                            )
                                        }
                                    }
                                    Text(
                                        text = tr("按全年总里程实算", "By the year's total distance"),
                                        color = AnnualSub,
                                        fontFamily = FontFamily.SansSerif,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.widthIn(max = 122.dp),
                                    )
                                }
                            }
                            if (perKm != null && totalDiscount > 0.0) {
                                Spacer(Modifier.height(12.dp))
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(AnnualInk.copy(alpha = 0.1f)),
                                )
                                Spacer(Modifier.height(10.dp))
                            }
                            if (totalDiscount > 0.0) {
                                Text(
                                    text = savingsLabel,
                                    color = AnnualDim,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    letterSpacing = 1.4.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                Spacer(Modifier.height(3.dp))
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(
                                        text = Units.currencySymbol,
                                        color = AnnualSub,
                                        fontSize = 14.5.sp,
                                        modifier = Modifier.padding(bottom = 4.dp),
                                    )
                                    Text(
                                        text = Format.money(totalDiscount),
                                        color = AnnualInk,
                                        fontSize = 28.sp,
                                        fontWeight = FontWeight.Light,
                                        lineHeight = 30.sp,
                                        maxLines = 1,
                                        style = TextStyle(fontFeatureSettings = "tnum"),
                                    )
                                }
                            }
                        }
                    }
                }
                }
            }
        },
        footer = {
            Reveal(active = active, delayMillis = 280, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = tr(
                        "油耗按满箱法、电耗按满电法各自独立计算；费用按全年能源记录汇总。",
                        "Fuel uses the full-tank method and electricity the full-charge method, kept separate.",
                    ),
                    color = AnnualFaint,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                )
            }
        },
    )
}

@Composable
private fun DualEnergyCard(
    flow: AnnualEnergy,
    electric: Boolean,
    share: Double?,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(24.dp)
    val accent = if (electric) AnnualGlacier else AnnualAmber
    val rise = settleProgress(active = active, delayMillis = 200, durationMillis = 800)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(listOf(Color(0xFF17212B), Color(0xFF0B1118))),
            )
            .border(
                BorderStroke(
                    1.dp,
                    Brush.verticalGradient(
                        listOf(accent.copy(alpha = 0.34f), AnnualInk.copy(alpha = 0.06f)),
                    ),
                ),
                shape,
            ),
    ) {
        if (share != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight((share * rise).toFloat().coerceIn(0f, 0.92f))
                    .background(
                        Brush.verticalGradient(
                            if (electric) {
                                listOf(AnnualGlacier.copy(alpha = 0.36f), AnnualGlacier.copy(alpha = 0.035f))
                            } else {
                                listOf(AnnualAmber.copy(alpha = 0.26f), AnnualAmber.copy(alpha = 0.03f))
                            },
                        ),
                    ),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    text = if (electric) {
                        if (share != null) {
                            tr("电费占能源 %d%%", "Electricity %d%% of energy cost", (share * 100).roundToInt())
                        } else {
                            tr("用电的每一度", "Every kilowatt-hour")
                        }
                    } else {
                        if (share != null) {
                            tr("油费占能源 %d%%", "Fuel %d%% of energy cost", (share * 100).roundToInt())
                        } else {
                            tr("用油的每一升", "Every litre")
                        }
                    },
                    color = accent,
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    letterSpacing = 1.2.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.height(9.dp))
                val rateNow = flow.shownRate
                if (rateNow != null) {
                    CountUp(
                        value = rateNow,
                        decimals = if (electric) 1 else 2,
                        active = active,
                        style = TextStyle(
                            fontFamily = FontFamily.Serif,
                            fontSize = 44.sp,
                            fontWeight = FontWeight.Normal,
                            color = AnnualInk,
                            fontFeatureSettings = "tnum",
                            lineHeight = 46.sp,
                        ),
                    )
                } else {
                    Text(
                        "—",
                        color = AnnualInk,
                        fontFamily = FontFamily.Serif,
                        fontSize = 44.sp,
                        fontWeight = FontWeight.Normal,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (electric) tr("度 / 百公里", "kWh / 100 km") else tr("升 / 百公里", "L / 100 km"),
                    color = AnnualSub,
                    fontSize = 12.5.sp,
                    letterSpacing = 0.4.sp,
                )
            }
            Column {
                Text(
                    text = if (electric) {
                        tr("全年充电 %s %s", "%s %s charged", Format.fmt(flow.amount), Units.energyUnit)
                    } else {
                        tr("全年用油 %s %s", "%s %s used", Format.fmt(flow.amount), Units.volumeUnit)
                    },
                    color = AnnualBody,
                    fontSize = 14.sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    lineHeight = 18.sp,
                )
                Text(
                    text = tr(
                        "共花 %s%s",
                        "Cost %s%s",
                        Units.currencySymbol,
                        Format.money(flow.cost),
                    ),
                    color = AnnualDim,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 04 账单
// ---------------------------------------------------------------------------------------------

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun AnnualSpendPage(
    data: AnnualReviewData,
    active: Boolean,
    selectedMonth: Int,
    onSelectMonth: (Int) -> Unit,
) {
    val monthly = data.monthlySpend
    if (monthly.size != 12) return
    val peakIndex = monthly.indices.maxByOrNull { monthly[it] } ?: 0
    val maxValue = monthly.maxOrNull() ?: 0.0
    val activeIndex = selectedMonth.takeIf { it in 0..11 } ?: peakIndex
    val activeAmount = monthly[activeIndex]
    val activeCount = data.monthlyCounts.getOrElse(activeIndex) { 0 }
    val yoy = annualYoySpend(data.yoySpendPercent, data.inProgress)
    val topCats = data.categories.sortedByDescending { it.value }.take(3)
    val totalDecimals = if (abs(data.totalSpend - data.totalSpend.roundToInt()) < 0.005) 0 else 2
    val maxExpense = data.topExpense
    val maxExpenseText = maxExpense?.let {
        val desc = it.note.ifBlank { DataLabels.category(it.category, data.profile) }
        tr(
            "最大一笔 · %s %s",
            "Largest · %s %s",
            desc,
            "${Units.currencySymbol}${Format.money(it.amount)}",
        )
    }
    val hasShares = topCats.isNotEmpty() && data.totalSpend > 0.0
    val shares = if (hasShares) {
        buildList {
            topCats.forEach {
                add(
                    DataLabels.category(it.name, data.profile) to
                        (it.value / data.totalSpend * 100).roundToInt(),
                )
            }
            val remainder = data.totalSpend - topCats.sumOf { it.value }
            if (remainder > 0.005) {
                add(tr("其他", "Other") to (remainder / data.totalSpend * 100).roundToInt())
            }
        }
    } else {
        emptyList()
    }
    val monthTitle = if (I18n.english) {
        "${annualMonthLabel(activeIndex + 1)} ${data.year}"
    } else {
        "${data.year} 年 ${activeIndex + 1} 月"
    }
    val caption = buildString {
        append(tr("共记了 %d 笔", "%d entries", activeCount))
        if (activeIndex == peakIndex && activeAmount > 0.0) {
            append(tr(" · 全年花销最高", " · highest month"))
        }
    }

    // 第 4 页的四个同级模块。别页仍走 top/stage/bottom；这页统一走 equalFlow，
    // 让三个模块间隙由 SpaceBetween 平分（由 AnnualPageFrame 在普通字号下提供固定高度）。
    val totalBlock: @Composable () -> Unit = {
        Reveal(active = active, modifier = Modifier.fillMaxWidth()) {
            Column {
                if (LocalDensity.current.fontScale >= 1.5f || I18n.english) {
                    ChapterLabel(
                        tr("全年养车总花销", "Total spent on the car this year"),
                    )
                    if (yoy != null) {
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = yoy,
                            color = AnnualSub,
                            fontSize = 11.sp,
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ChapterLabel(
                            tr("全年养车总花销", "Total spent on the car this year"),
                            modifier = Modifier.weight(1f),
                        )
                        if (yoy != null) {
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = yoy,
                                color = AnnualSub,
                                fontSize = 11.sp,
                                textAlign = TextAlign.End,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    CountUp(
                        value = data.totalSpend,
                        decimals = totalDecimals,
                        active = active,
                        style = TextStyle(
                            fontFamily = FontFamily.Serif,
                            fontSize = 62.sp,
                            fontWeight = FontWeight.Normal,
                            letterSpacing = (-2.4).sp,
                            lineHeight = 68.sp,
                            fontFeatureSettings = "tnum",
                            brush = AnnualMetalBrush,
                        ),
                    )
                    Spacer(Modifier.width(9.dp))
                    Text(
                        text = Units.money,
                        color = AnnualSub,
                        fontSize = 12.5.sp,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
            }
        }
    }
    val categoryBlock: @Composable () -> Unit = {
        if (hasShares) {
            Reveal(active = active, modifier = Modifier.fillMaxWidth()) {
                CategoryShareCard(items = shares, active = active)
            }
        }
    }
    val monthlyBlock: @Composable () -> Unit = {
        Reveal(active = active, delayMillis = 120, modifier = Modifier.fillMaxWidth()) {
            MonthlySpendPanel(
                monthTitle = monthTitle,
                caption = caption,
                amount = activeAmount,
                active = active,
            )
        }
    }
    val chartBlock: @Composable () -> Unit = {
        Reveal(active = active, delayMillis = 120, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth()) {
                Box(modifier = Modifier.fillMaxWidth().height(238.dp)) {
                    Canvas(Modifier.fillMaxSize()) {
                        for (i in 1..3) {
                            val y = size.height * i / 4f
                            drawLine(
                                color = AnnualInk.copy(alpha = 0.045f),
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = 1.dp.toPx(),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 1.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        monthly.forEachIndexed { index, value ->
                            SpendBar(
                                index = index,
                                value = value,
                                maxValue = maxValue,
                                selected = index == activeIndex,
                                peak = index == peakIndex,
                                active = active,
                                onSelect = onSelectMonth,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(9.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        text = tr("点按月份查看明细", "Tap a month for details"),
                        color = AnnualDim,
                        fontSize = 11.5.sp,
                        modifier = Modifier.weight(0.85f),
                    )
                    if (maxExpenseText != null) {
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = maxExpenseText,
                            color = AnnualSub,
                            fontSize = 11.5.sp,
                            textAlign = TextAlign.End,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1.6f),
                        )
                    }
                }
            }
        }
    }

    AnnualPageFrame(
        decoration = {
            MonumentText(
                text = tr("账", "¥"),
                fontSize = 154,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 10.dp, y = 20.dp),
            )
        },
        top = {},
        stage = {},
        bottom = {},
        equalFlow = {
            totalBlock()
            categoryBlock()
            monthlyBlock()
            chartBlock()
        },
        footer = {
            Reveal(active = active, delayMillis = 240, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = tr(
                        "仅统计已录入的支出；预录的下一年记录不计入。",
                        "Recorded expenses only; future-dated entries are not included.",
                    ),
                    color = AnnualFaint,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                )
            }
        },
    )
}

/** 第四页：一张卡片里一条分段占比条，下面用对应颜色列出前三类 +「其他」。 */
@Composable
private fun CategoryShareCard(
    items: List<Pair<String, Int>>,
    active: Boolean,
) {
    val progress = settleProgress(active = active, delayMillis = 160, durationMillis = 850)
    val colors = listOf(AnnualAmber, AnnualGlacier, AnnualGold, Color(0xFF8FA0AE))
    val total = items.sumOf { it.second }.toFloat().coerceAtLeast(1f)
    AluminumPlate(modifier = Modifier.fillMaxWidth(), padding = 16.dp) {
        Column(Modifier.fillMaxWidth()) {
            DimLabel(tr("花销分类占比", "Spending by category"))
            Spacer(Modifier.height(9.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(RoundedCornerShape(50))
                    .background(AnnualInk.copy(alpha = 0.09f)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .fillMaxHeight(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items.forEachIndexed { index, (_, percent) ->
                        Box(
                            Modifier
                                .weight((percent / total).coerceAtLeast(0.0001f))
                                .fillMaxHeight()
                                .background(colors[index % colors.size]),
                        )
                    }
                }
            }
            Spacer(Modifier.height(11.dp))
            // 大字号/英文时图例改成单列：两列会把 Insurance / Parking 拆成断词。
            val stackedLegend = LocalDensity.current.fontScale >= 1.5f ||
                (I18n.english && LocalDensity.current.fontScale > 1.05f)
            if (stackedLegend) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items.forEachIndexed { index, (label, percent) ->
                        CategoryShareLegendItem(
                            label = label,
                            percent = percent,
                            color = colors[index % colors.size],
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items.chunked(2).forEachIndexed { rowIndex, row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            row.forEachIndexed { colIndex, (label, percent) ->
                                CategoryShareLegendItem(
                                    label = label,
                                    percent = percent,
                                    color = colors[(rowIndex * 2 + colIndex) % colors.size],
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (row.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryShareLegendItem(
    label: String,
    percent: Int,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            color = AnnualBody,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "$percent%",
            color = color,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            style = TextStyle(fontFeatureSettings = "tnum"),
        )
    }
}

/** 第四页的月度读数（默认是全年花销最高的月份）放进一个圆角矩形。 */
@Composable
private fun MonthlySpendPanel(
    monthTitle: String,
    caption: String,
    amount: Double,
    active: Boolean,
) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFF1B242D), Color(0xFF0D141B))))
            .border(1.dp, AnnualInk.copy(alpha = 0.11f), shape)
            .padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = monthTitle,
                    color = AnnualAmber,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.9.sp,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = caption,
                    color = AnnualSub,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
            }
            Spacer(Modifier.width(10.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = Format.fmt(amount),
                    color = AnnualInk,
                    fontFamily = FontFamily.Serif,
                    fontSize = 42.sp,
                    fontWeight = FontWeight.Normal,
                    lineHeight = 46.sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = Units.money,
                    color = AnnualSub,
                    fontSize = 13.5.sp,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun SpendBar(
    index: Int,
    value: Double,
    maxValue: Double,
    selected: Boolean,
    peak: Boolean,
    active: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val fraction = if (maxValue > 0.0) (value / maxValue).toFloat().coerceIn(0.02f, 1f) else 0.02f
    val growth = settleProgress(active = active, delayMillis = index * 22, durationMillis = 700)
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clickable(
                enabled = active,
                onClickLabel = tr("查看 %s 的明细", "View %s details", annualMonthLabel(index + 1)),
            ) { onSelect(index) },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom,
    ) {
        Box(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight((fraction * growth).coerceIn(0f, 1f))
                    .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                    .background(
                        Brush.verticalGradient(
                            if (selected) {
                                listOf(AnnualGold, AnnualAmber.copy(alpha = 0.16f))
                            } else {
                                listOf(AnnualInk.copy(alpha = 0.26f), AnnualInk.copy(alpha = 0.025f))
                            },
                        ),
                    ),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.5.dp)
                        .background(if (selected) AnnualGold else AnnualInk.copy(alpha = 0.36f)),
                )
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = annualMonthShort(index + 1),
            color = if (selected) AnnualAmber else AnnualDim,
            fontSize = 10.5.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            style = TextStyle(fontFeatureSettings = "tnum"),
            maxLines = 1,
        )
    }
}

// ---------------------------------------------------------------------------------------------
// 05 照料
// ---------------------------------------------------------------------------------------------

@Composable
internal fun AnnualCarePage(data: AnnualReviewData, active: Boolean) {
    val care = data.care
    val location = data.topLocation
    if (care == null && location == null) return

    AnnualPageFrame(
        top = {
            Reveal(active = active, modifier = Modifier.fillMaxWidth()) {
                Column {
                    ChapterLabel(
                        when {
                            care != null && location != null ->
                                tr("照料与常去的地方", "Care and favourite stops")
                            care != null -> tr("这一年的照料", "Care this year")
                            else -> tr("这一年的足迹", "This year's stops")
                        },
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (care != null) {
                            tr("悉心打理的凭证", "A receipt for every act of care")
                        } else {
                            tr("常去的地方，都记在这里", "The places you kept coming back to")
                        },
                        color = AnnualInk,
                        fontFamily = FontFamily.Serif,
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Normal,
                        lineHeight = 45.sp,
                    )
                }
            }
        },
        stage = {
            Reveal(active = active, delayMillis = 140, modifier = Modifier.fillMaxWidth()) {
                // 票据整块 rotate(-0.8°) 后上沿和左右边都会越出约 2.5dp；
                // Reveal 有 clipToBounds，四边都留 6dp 安全边，避免裁掉 1dp 边框。
                Box(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp)) {
                    CareTicket(
                        data = data,
                        care = care,
                        location = location,
                        active = active,
                    )
                }
            }
        },
        bottom = {
            Reveal(active = active, delayMillis = 260, modifier = Modifier.fillMaxWidth()) {
                CareMottoCard()
            }
        },
        footer = {
            Reveal(active = active, delayMillis = 320, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = when {
                        care != null && location != null -> tr(
                            "养护与到访数字只统计 %d 年本机记录里填写过的次数。",
                            "Care and visits count only what was recorded locally in %d.",
                            data.year,
                        )
                        // 有养护、没有地点：地点模块整块隐藏，不留「暂无」占位，脚注也只讲养护。
                        care != null -> tr(
                            "养护次数与花费只统计 %d 年本机记录里填写过的内容。",
                            "Care visits and spending count only what was entered locally in %d.",
                            data.year,
                        )
                        else -> tr(
                            "到访次数只统计 %d 年本机记录里填写过的地点。",
                            "Visits count only the places recorded locally in %d.",
                            data.year,
                        )
                    },
                    color = AnnualFaint,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                )
            }
        },
    )
}

/** 第五页底部：一句照料寄语，只保留很淡的圆角底和中性描边，视觉层级低于票据。 */
@Composable
private fun CareMottoCard() {
    val shape = RoundedCornerShape(20.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(AnnualInk.copy(alpha = 0.025f))
            .border(1.dp, AnnualInk.copy(alpha = 0.075f), shape)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = tr(
                "每次按时打理，\n都是为了下一段安心出发",
                "Every timely bit of care,\nfor the next worry-free departure.",
            ),
            color = AnnualSub,
            fontFamily = FontFamily.Serif,
            fontSize = 18.sp,
            lineHeight = 29.sp,
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.Normal,
        )
    }
}

@Composable
private fun CareTicket(
    data: AnnualReviewData,
    care: AnnualCare?,
    location: AnnualTopLocation?,
    active: Boolean,
) {
    val shape = RoundedCornerShape(26.dp)
    val enter = settleProgress(active = active, delayMillis = 140, durationMillis = 500)
    val stampIn = settleProgress(active = active, delayMillis = 320, durationMillis = 480)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { translationY = -(1f - enter) * 10.dp.toPx() }
            .rotate(-0.8f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(
                    Brush.verticalGradient(listOf(Color(0xFF19232D), Color(0xFF0D131B))),
                )
                .border(
                    BorderStroke(
                        1.dp,
                        Brush.verticalGradient(
                            listOf(AnnualAmber.copy(alpha = 0.28f), AnnualInk.copy(alpha = 0.065f)),
                        ),
                    ),
                    shape,
                )
                .padding(24.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                Column(Modifier.weight(1f)) {
                    AmberLabel(if (care != null) tr("里程志 · 养护存根", "MileNote · Care stub") else tr("里程志 · 常停靠", "MileNote · Regular stop"))
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = if (care != null) {
                            tr("%d 笔养护记录 · %d 年", "%d care records · %d", care.visits, data.year)
                        } else {
                            tr("%d 年 · 本机记录", "Local records · %d", data.year)
                        },
                        color = AnnualSub,
                        fontSize = 14.5.sp,
                    )
                }
                Box(
                    modifier = Modifier
                        .rotate(-5f)
                        .graphicsLayer {
                            alpha = stampIn
                            val s = 0.9f + 0.1f * stampIn
                            scaleX = s
                            scaleY = s
                        }
                        .clip(RoundedCornerShape(5.dp))
                        .background(AnnualAmber.copy(alpha = 0.07f))
                        .border(1.dp, AnnualAmber.copy(alpha = 0.55f), RoundedCornerShape(5.dp))
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                ) {
                    Text(
                        tr("已落档", "FILED"),
                        color = AnnualAmber,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 1.4.sp,
                    )
                }
            }

            if (care != null) {
                Spacer(Modifier.height(24.dp))
                Row(Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        DimLabel(tr("全年养护", "Care visits"))
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            CountUp(
                                value = care.visits.toDouble(),
                                decimals = 0,
                                active = active,
                                style = TextStyle(
                                    fontFamily = FontFamily.Serif,
                                    fontSize = 48.sp,
                                    fontWeight = FontWeight.Normal,
                                    color = AnnualInk,
                                    fontFeatureSettings = "tnum",
                                    lineHeight = 50.sp,
                                ),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = tr("次", "visits"),
                                color = AnnualSub,
                                fontSize = 12.5.sp,
                                modifier = Modifier.padding(bottom = 4.dp),
                            )
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        DimLabel(tr("养护花费", "Care spending"))
                        Spacer(Modifier.height(5.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = Units.currencySymbol,
                                color = AnnualSub,
                                fontSize = 14.5.sp,
                                modifier = Modifier.padding(bottom = 3.dp),
                            )
                            CountUp(
                                value = care.spend,
                                decimals = if (abs(care.spend - care.spend.roundToInt()) < 0.005) 0 else 2,
                                active = active,
                                style = TextStyle(
                                    fontFamily = FontFamily.Serif,
                                    fontSize = 42.sp,
                                    fontWeight = FontWeight.Normal,
                                    color = AnnualInk,
                                    fontFeatureSettings = "tnum",
                                    lineHeight = 44.sp,
                                ),
                            )
                        }
                    }
                }
                if (care.topProject != null) {
                    Spacer(Modifier.height(20.dp))
                    Column {
                        DimLabel(tr("做得最多的项目", "Most frequent service"))
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = buildString {
                                append(care.topProject)
                                if (care.projectCount > 1) append("  ×${care.projectCount}")
                            },
                            color = AnnualBody,
                            fontSize = 16.5.sp,
                            lineHeight = 24.sp,
                        )
                    }
                }
            }

            if (location != null) {
                if (care != null) {
                    Spacer(Modifier.height(22.dp))
                    DashedDivider(active = active)
                }
                Spacer(Modifier.height(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DimLabel(tr("最常去的地方", "Most visited place"), Modifier.weight(1f))
                    Text(
                        text = tr("停靠 %d 次", "%d visits", location.visits),
                        color = AnnualAmber,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.6.sp,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = location.name,
                    color = AnnualInk,
                    fontFamily = FontFamily.Serif,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Normal,
                    lineHeight = 30.sp,
                )
            }

            val bottomDate = care?.lastDate ?: location?.lastDate
            if (bottomDate != null) {
                Spacer(Modifier.height(22.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TicketBarcode(active = active, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = annualDateLong(bottomDate),
                        color = AnnualDim,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                    )
                }
            }
        }

        // 票据两侧的半圆缺口
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .offset(x = (-8).dp)
                .size(16.dp)
                .clip(CircleShape)
                .background(AnnualBg)
                .border(1.dp, AnnualInk.copy(alpha = 0.12f), CircleShape),
        )
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .offset(x = 8.dp)
                .size(16.dp)
                .clip(CircleShape)
                .background(AnnualBg)
                .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape),
        )
    }
}

@Composable
private fun DashedDivider(active: Boolean) {
    val progress = settleProgress(active = active, delayMillis = 180, durationMillis = 620)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        repeat(32) { index ->
            val local = ((progress * 1.25f) - index / 32f).coerceIn(0f, 1f)
            Box(
                Modifier
                    .width(5.dp)
                    .height(1.dp)
                    .alpha(local)
                    .background(AnnualInk.copy(alpha = 0.15f)),
            )
        }
    }
}

@Composable
private fun TicketBarcode(active: Boolean, modifier: Modifier = Modifier) {
    val pattern = listOf(2, 1, 3, 1, 1, 2, 4, 1, 2, 1, 3, 2, 1, 2, 1, 3, 1, 2, 2, 1)
    val reveal = settleProgress(active = active, delayMillis = 260, durationMillis = 620)
    Row(
        modifier = modifier
            .height(18.dp)
            .alpha(0.35f)
            .graphicsLayer {
                scaleX = reveal.coerceIn(0f, 1f)
                transformOrigin = TransformOrigin(0f, 0.5f)
            },
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        pattern.forEach { width ->
            Box(
                Modifier
                    .width((width * 2).dp)
                    .fillMaxHeight()
                    .background(AnnualInk.copy(alpha = 0.75f)),
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 06 印记
// ---------------------------------------------------------------------------------------------

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun AnnualPersonaPage(data: AnnualReviewData, active: Boolean) {
    val title = annualBadgeTitle(data.persona.kind)
    AnnualPageFrame(
        top = {
            Reveal(active = active, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.Start,
                ) {
                    ChapterLabel(
                        tr("%d 年度印记", "%d annual imprint", data.year),
                        contentColor = AnnualAmber,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = tr("来自这一年的专属称号", "A title earned by this year's road"),
                        color = AnnualSub,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Normal,
                        letterSpacing = 0.4.sp,
                    )
                }
            }
        },
        stage = {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Reveal(active = active, delayMillis = 100, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        PersonaMedallion(
                            data = data,
                            title = title,
                            active = active,
                            diameter = 320.dp,
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "「${annualPersonaQuote(data.persona.kind)}」",
                            color = AnnualInk,
                            fontFamily = FontFamily.Serif,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Normal,
                            lineHeight = 36.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 10.dp),
                        )
                    }
                }
            }
        },
        bottom = {
            Reveal(active = active, delayMillis = 220, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // 徽章（称号）留在框外；圆角矩形只收下面的两行描述。
                    PersonaBadgeRow(data)
                    Spacer(Modifier.height(8.dp))
                    PersonaEvidenceCard(data)
                }
            }
        },
    )
}

@Composable
private fun PersonaBadgeRow(data: AnnualReviewData) {
    FlowRow(
        horizontalArrangement = Arrangement.Center,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        data.persona.badges.forEach { badge ->
            Pill(
                text = annualBadgeTitle(badge),
                modifier = Modifier.padding(horizontal = 4.dp),
                borderColor = AnnualInk.copy(alpha = 0.16f),
                background = AnnualInk.copy(alpha = 0.045f),
                contentColor = AnnualBody,
            )
        }
    }
}

/** 第六页底部：只有两行描述在该圆角矩形里；称号徽章在框外。框只做低对比弱提示。 */
@Composable
private fun PersonaEvidenceCard(data: AnnualReviewData) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(AnnualInk.copy(alpha = 0.025f))
            .border(1.dp, AnnualInk.copy(alpha = 0.075f), shape)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            data.persona.badges.forEach { badge ->
                Text(
                    text = "· ${annualBadgeEvidence(badge, data)}",
                    color = AnnualDim,
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun PersonaMedallion(
    data: AnnualReviewData,
    title: String,
    active: Boolean,
    diameter: Dp? = null,
) {
    val fontScale = LocalDensity.current.fontScale
    val resolvedDiameter = diameter ?: 300.dp
    val enter = settleProgress(active = active, delayMillis = 100, durationMillis = 600)
    val ring = settleProgress(active = active, delayMillis = 260, durationMillis = 900)
    val shimmer = settleProgress(active = active, delayMillis = 520, durationMillis = 700)
    val titleSize = when {
        I18n.english && fontScale >= 1.5f -> 23.sp
        I18n.english -> 28.sp
        fontScale >= 1.5f -> 29.sp
        else -> 34.sp
    }
    Box(
        modifier = Modifier
            .size(resolvedDiameter)
            .graphicsLayer {
                alpha = enter
                val s = 0.94f + 0.06f * enter
                scaleX = s
                scaleY = s
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f
            val cx = size.width / 2f
            val cy = size.height / 2f
            val disc = radius - 7.dp.toPx()
            // 中心暖光像一枚被灯光擦过的金属章。
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        AnnualAmber.copy(alpha = 0.16f),
                        AnnualGlacier.copy(alpha = 0.05f),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy),
                    radius = radius,
                ),
                radius = radius,
            )
            // 外圈 72 道刻度：每 6 格加长，像罗盘也像压印齿边。
            for (i in 0 until 72) {
                val angle = Math.toRadians(i * 5.0 - 90.0)
                val major = i % 6 == 0
                val inner = disc - if (major) 7.dp.toPx() else 3.dp.toPx()
                val lit = ((ring * 1.2f) - i / 72f).coerceIn(0f, 1f)
                drawLine(
                    color = AnnualInk.copy(
                        alpha = (if (major) 0.3f else 0.1f) * (0.35f + 0.65f * lit),
                    ),
                    start = Offset(cx + cos(angle).toFloat() * inner, cy + sin(angle).toFloat() * inner),
                    end = Offset(cx + cos(angle).toFloat() * disc, cy + sin(angle).toFloat() * disc),
                    strokeWidth = if (major) 1.2.dp.toPx() else 0.8.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
            val discRadius = disc - 2.dp.toPx()
            drawCircle(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        Color(0xFF2A3742), Color(0xFF0B1118), Color(0xFF354450),
                        Color(0xFF0A1017), Color(0xFF2A3742), Color(0xFF0B1118),
                        Color(0xFF2A3742),
                    ),
                    center = Offset(cx, cy),
                ),
                radius = discRadius,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x60FFF5E4), Color(0x12FFFFFF), Color(0xE6080C12)),
                    center = Offset(cx - discRadius * 0.32f, cy - discRadius * 0.4f),
                    radius = discRadius * 1.65f,
                ),
                radius = discRadius,
            )
            drawCircle(
                color = AnnualInk.copy(alpha = 0.24f),
                radius = discRadius,
                style = Stroke(width = 1.dp.toPx()),
            )
            val orbit = discRadius - 15.dp.toPx()
            drawCircle(
                color = AnnualInk.copy(alpha = 0.11f),
                radius = orbit,
                style = Stroke(width = 1.dp.toPx()),
            )
            // 金属面扫光只走一遍：在圆盘内擦过一条斜向的窄亮带。
            if (shimmer < 1f) {
                val diagonal = (size.width + size.height) * 1.4f
                val x = -diagonal + diagonal * shimmer
                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.10f),
                            Color.Transparent,
                        ),
                        start = Offset(x, 0f),
                        end = Offset(x + size.width * 0.38f, size.height),
                    ),
                    radius = discRadius,
                )
            }
            // 冷 / 暖两段弧，像表盘的昼夜刻度。
            drawArc(
                color = AnnualGlacier.copy(alpha = 0.8f),
                startAngle = 110f,
                sweepAngle = 66f * ring,
                useCenter = false,
                topLeft = Offset(cx - orbit, cy - orbit),
                size = Size(orbit * 2, orbit * 2),
                style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round),
            )
            drawArc(
                color = AnnualAmber.copy(alpha = 0.85f),
                startAngle = 205f,
                sweepAngle = 50f * ring,
                useCenter = false,
                topLeft = Offset(cx - orbit, cy - orbit),
                size = Size(orbit * 2, orbit * 2),
                style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round),
            )
            val markerY = cy - discRadius
            drawCircle(AnnualAmber.copy(alpha = 0.18f), radius = 8.dp.toPx(), center = Offset(cx, markerY))
            drawCircle(AnnualGold, radius = 2.8.dp.toPx(), center = Offset(cx, markerY))
            drawCircle(
                AnnualGlacier.copy(alpha = 0.9f),
                radius = 1.8.dp.toPx(),
                center = Offset(cx, cy + orbit),
            )
        }
        Column(
            modifier = Modifier.padding(horizontal = if (resolvedDiameter >= 290.dp) 28.dp else 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = tr("里程志 · %d", "MileNote · %d", data.year),
                color = AnnualSub,
                fontSize = 10.5.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 2.6.sp,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = title,
                color = Color.Unspecified,
                fontSize = titleSize,
                fontWeight = FontWeight.Normal,
                fontFamily = FontFamily.Serif,
                lineHeight = titleSize * 1.24f,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(brush = AnnualMetalBrush),
            )
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .width(34.dp)
                    .height(1.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(AnnualAmber.copy(alpha = 0.1f), AnnualAmber, AnnualAmber.copy(alpha = 0.1f)),
                        ),
                    ),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = annualBadgeEvidence(data.persona.kind, data),
                color = AnnualSub,
                fontSize = 12.5.sp,
                lineHeight = 17.sp,
                letterSpacing = 0.3.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 07 手账
// ---------------------------------------------------------------------------------------------

@Composable
internal fun AnnualPosterPage(
    data: AnnualReviewData,
    active: Boolean,
    preview: ImageBitmap?,
    privacy: Boolean,
    onPrivacy: (Boolean) -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onExit: () -> Unit,
) {
    val largeFont = LocalDensity.current.fontScale >= 1.5f
    val shape = RoundedCornerShape(22.dp)
    AnnualPageFrame(
        top = {
            Reveal(active = active, modifier = Modifier.fillMaxWidth()) {
                ChapterLabel(tr("年度手账留念", "Annual journal keepsake"))
            }
        },
        stage = {
            Reveal(active = active, delayMillis = 100, modifier = Modifier.fillMaxWidth()) {
                val previewWidth = 224.dp
                val enter = settleProgress(active = active, delayMillis = 120, durationMillis = 760)
                Box(
                    Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    if (preview != null) {
                        Image(
                            bitmap = preview,
                            contentDescription = tr("年度手账预览", "Annual journal preview"),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(previewWidth)
                                .aspectRatio(9f / 16f)
                                .graphicsLayer {
                                    alpha = enter
                                    val scale = 0.96f + 0.04f * enter
                                    scaleX = scale
                                    scaleY = scale
                                }
                                .clip(shape)
                                .border(
                                    BorderStroke(
                                        1.dp,
                                        Brush.verticalGradient(
                                            listOf(AnnualAmber.copy(alpha = 0.3f), AnnualInk.copy(alpha = 0.08f)),
                                        ),
                                    ),
                                    shape,
                                ),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .width(previewWidth)
                                .aspectRatio(9f / 16f)
                                .clip(shape)
                                .background(Color(0xFF0E141B))
                                .border(1.dp, AnnualInk.copy(alpha = 0.1f), shape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = tr("正在生成手账…", "Rendering the journal…"),
                                color = AnnualDim,
                                fontSize = 12.5.sp,
                            )
                        }
                    }
                }
            }
        },
        bottom = {
            Reveal(active = active, delayMillis = 180, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(AnnualInk.copy(alpha = 0.035f))
                        .border(1.dp, AnnualInk.copy(alpha = 0.11f), RoundedCornerShape(16.dp))
                        .clickable(enabled = active) { onPrivacy(!privacy) }
                        .padding(horizontal = 15.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = tr("分享前隐藏车牌与花销金额", "Hide plate and spending before sharing"),
                        color = AnnualBody,
                        fontSize = 12.5.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (privacy) "**" else tr("显示", "Shown"),
                        color = if (privacy) AnnualAmber else AnnualDim,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.5.sp,
                    )
                }
            }
            Spacer(Modifier.height(9.dp))
            Reveal(active = active, delayMillis = 240, modifier = Modifier.fillMaxWidth()) {
                if (largeFont) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PosterButton(
                            text = tr("保存图片", "Save image"),
                            primary = true,
                            enabled = active,
                            onClick = onSave,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        PosterButton(
                            text = tr("分享图片", "Share image"),
                            primary = false,
                            enabled = active,
                            onClick = onShare,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PosterButton(
                            text = tr("保存图片", "Save image"),
                            primary = true,
                            enabled = active,
                            onClick = onSave,
                            modifier = Modifier.weight(1f),
                        )
                        PosterButton(
                            text = tr("分享图片", "Share image"),
                            primary = false,
                            enabled = active,
                            onClick = onShare,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Reveal(active = active, delayMillis = 300, modifier = Modifier.fillMaxWidth()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = tr(
                            "1080 × 1920 · 在本机生成，不上传",
                            "1080 × 1920 · generated on this device, never uploaded",
                        ),
                        color = AnnualFaint,
                        fontSize = 11.sp,
                    )
                    Spacer(Modifier.height(12.dp))
                    Box(
                        Modifier
                            .width(48.dp)
                            .height(1.dp)
                            .background(AnnualInk.copy(alpha = 0.12f)),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(enabled = active, role = Role.Button, onClick = onExit),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = tr("退出年度回顾", "Exit year in review"),
                            color = AnnualSub,
                            fontSize = 13.5.sp,
                            letterSpacing = 0.6.sp,
                        )
                    }
                }
            }
        },
        footerHeight = 24.dp,
    )
}

@Composable
private fun PosterButton(
    text: String,
    primary: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .heightIn(min = 50.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (primary) AnnualInk else AnnualInk.copy(alpha = 0.055f))
            .border(
                1.dp,
                if (primary) AnnualInk else AnnualInk.copy(alpha = 0.15f),
                RoundedCornerShape(16.dp),
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (primary) AnnualBg else AnnualInk,
            fontSize = 12.5.sp,
            fontWeight = if (primary) FontWeight.Medium else FontWeight.Normal,
            textAlign = TextAlign.Center,
            lineHeight = 16.sp,
        )
    }
}
