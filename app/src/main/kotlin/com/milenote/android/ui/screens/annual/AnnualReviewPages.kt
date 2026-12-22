package com.milenote.android.ui.screens.annual

import androidx.compose.animation.core.Animatable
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
import androidx.compose.ui.platform.LocalDensity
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
import kotlinx.coroutines.delay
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

/** 该页已经吸附落定（供章节短线等「落定后」的小动效使用）。 */
internal val LocalAnnualPageSettled = compositionLocalOf { true }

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
        )
    }
}

// ---------------------------------------------------------------------------------------------
// 通用底座
// ---------------------------------------------------------------------------------------------

/**
 * 午夜墨蓝底：右上冰青极光、左下黄铜余温、极淡横向刻线 + 固定星尘。
 * 只在 AnnualReviewContent 根节点画一次，翻页全程不动。
 */
@Composable
internal fun AnnualBackdrop(showLines: Boolean = false, modifier: Modifier = Modifier) {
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
        // 细刻线：每一页都在，showLines 的页面再叠一层竖向装订轴。
        val hairline = AnnualInk.copy(alpha = 0.024f)
        for (i in 1..4) {
            val y = size.height * (0.14f + i * 0.16f)
            drawLine(hairline, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
        }
        if (showLines) {
            val lineColor = AnnualInk.copy(alpha = 0.04f)
            for (i in 1..3) {
                val x = size.width * i / 4f
                drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.dp.toPx())
            }
            drawLine(
                AnnualAmber.copy(alpha = 0.1f),
                Offset(size.width * 0.86f, 0f),
                Offset(size.width * 0.86f, size.height),
                strokeWidth = 1.dp.toPx(),
            )
        }
        // 固定点位的小星尘，不依赖随机数；暖 / 冷交替点出双强调色。
        for (i in 0 until 32) {
            val fx = ((i * 73 + 17) % 101) / 101f
            val fy = ((i * 37 + 11) % 103) / 103f
            val radius = (0.55f + (i % 4) * 0.22f).dp.toPx()
            drawCircle(
                color = when {
                    i % 7 == 0 -> AnnualAmber.copy(alpha = 0.22f)
                    i % 5 == 0 -> AnnualGlacier.copy(alpha = 0.16f)
                    else -> AnnualInk.copy(alpha = 0.11f)
                },
                radius = radius,
                center = Offset(size.width * fx, size.height * fy),
            )
        }
    }
}

/**
 * 一页的三段式：顶锚（贴顶） + 弹性中段（主视觉） + 底锚（贴底）。
 *
 * 正常字号下章页眉从安全区顶 24dp 开始，最后一块的下沿贴安全区底 20dp；
 * 两者之间的高度全部交给阶段内容（不是空白占位）。字号放大到 1.3× / 2.0×
 * 或屏幕较矮时，切回从顶部开始的纵向滚动 + 固定间距，内容不被压缩、不裁字。
 * 不再把剩余高度按比例分给块与块之间——那是大面积空白的根因。
 */
@Composable
private fun AnnualPageFrame(
    decoration: @Composable BoxScope.() -> Unit = {},
    top: @Composable ColumnScope.() -> Unit,
    stage: @Composable (Dp?) -> Unit,
    bottom: @Composable ColumnScope.() -> Unit,
) {
    val pageOffset = LocalAnnualPageOffset.current
    Box(Modifier.fillMaxSize().clipToBounds()) {
        // 页内幽灵字等装饰随页面淡入淡出，但不滑走（背景已经固定在根节点）。
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                alpha = (1f - abs(pageOffset)).coerceIn(0f, 1f)
            },
        ) { decoration() }

        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
        ) {
            val stacked = LocalDensity.current.fontScale >= 1.5f || maxHeight < 720.dp
            if (!stacked) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(top = 24.dp, bottom = 20.dp),
                ) {
                    Column(Modifier.fillMaxWidth()) { top() }
                    Spacer(Modifier.height(18.dp))
                    BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                        stage(maxHeight)
                    }
                    Spacer(Modifier.height(16.dp))
                    Column(Modifier.fillMaxWidth()) { bottom() }
                }
            } else {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(top = 20.dp, bottom = 22.dp),
                ) {
                    top()
                    Spacer(Modifier.height(18.dp))
                    stage(null)
                    Spacer(Modifier.height(18.dp))
                    bottom()
                }
            }
        }
    }
}

/**
 * 页内元素的进出由横向拖拽进度驱动（不再是整页一起动，也不再用 760ms 的定时 Reveal）：
 * 文字/卡片用「裁剪 + 从下露出」的遮罩、并带一点与翻页方向一致的位移，层与层之间错峰。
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
    val leaving = pageOffset * direction > 0.0001f
    val distance = abs(pageOffset).coerceIn(0f, 1f)
    // 离开的一页到 0.55 页前退完；进入的一页从拖过 0.25 页开始露头（0.75 页外为 0）。
    // 两条曲线接上：不会大半段里糊在一起，也不会出现两边全空的一帧。
    val base = if (leaving) {
        (1f - distance / 0.55f).coerceIn(0f, 1f)
    } else {
        ((0.75f - distance) / 0.75f).coerceIn(0f, 1f)
    }
    val delay = (delayMillis / 1000f).coerceIn(0f, 0.24f)
    // 进入时从 0 开始错峰；离开时反过来（页眉先走，脚注最后走）。
    val start = if (leaving) 0.24f - delay else delay
    val raw = ((base - start) / (1f - start)).coerceIn(0f, 1f)
    val progress = raw * raw * (3f - 2f * raw)
    Box(
        modifier
            .clipToBounds()
            .graphicsLayer {
                alpha = progress
                translationY = (1f - progress) * 12.dp.toPx()
            },
    ) {
        Box(
            Modifier.graphicsLayer {
                translationX = -pageOffset.coerceIn(-1f, 1f) * 18.dp.toPx() * (1f - progress)
            },
        ) { content() }
    }
}

/** 落定后的一次性动效进度；离开当前页 / 重新拖拽时复位，回到当前页重新播一次。 */
@Composable
private fun settleProgress(
    active: Boolean,
    delayMillis: Int = 0,
    durationMillis: Int = 800,
): Float {
    val value = remember { Animatable(0f) }
    LaunchedEffect(active) {
        if (active) {
            value.snapTo(0f)
            if (delayMillis > 0) delay(delayMillis.toLong())
            value.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = durationMillis,
                    easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f),
                ),
            )
        } else {
            value.snapTo(0f)
        }
    }
    return value.value
}

@Composable
private fun CountUp(
    value: Double,
    decimals: Int,
    active: Boolean,
    style: TextStyle,
    modifier: Modifier = Modifier,
) {
    val animation = remember { Animatable(0f) }
    LaunchedEffect(value, active) {
        if (active) {
            animation.snapTo(0f)
            animation.animateTo(
                targetValue = value.toFloat(),
                animationSpec = tween(
                    durationMillis = 960,
                    easing = CubicBezierEasing(0.2f, 1f, 0.3f, 1f),
                ),
            )
        }
        // else：拖拽 / 离页时保留上一次的数值，不再瞬间回到 0；回到当前页再从头滚一次。
    }
    val format = NumberFormat.getNumberInstance(Locale.US).apply {
        minimumFractionDigits = decimals
        maximumFractionDigits = decimals
    }
    Text(
        text = format.format(animation.value.toDouble()),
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
        fontSize = 10.5.sp,
        lineHeight = 14.sp,
        letterSpacing = 1.7.sp,
        fontWeight = FontWeight.Medium,
        modifier = modifier,
    )
}

/** 统一章节页眉：暖铜序号 + 短横 + 主题小标，给七章同一条编辑线索。 */
@Composable
private fun ChapterLabel(
    index: String,
    text: String,
    modifier: Modifier = Modifier,
    accent: Color = AnnualAmber,
    contentColor: Color = AnnualSub,
) {
    val settled = LocalAnnualPageSettled.current
    val line = settleProgress(active = settled, durationMillis = 420)
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = index,
            color = accent,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 1.4.sp,
            style = TextStyle(fontFeatureSettings = "tnum"),
        )
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .width(18.dp * line)
                .height(1.dp)
                .background(accent.copy(alpha = 0.7f * line)),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            color = contentColor,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            letterSpacing = 1.7.sp,
            fontWeight = FontWeight.Medium,
        )
    }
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
            fontSize = 10.5.sp,
            lineHeight = 14.sp,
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
                    ChapterLabel("01", tr("年度行车纪念册", "Annual driving journal"))
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = tr("与「%s」\n走过的 %d", "With “%s”\nyour %d in motion", name, data.year),
                        color = Color.Unspecified,
                        fontSize = 40.sp,
                        fontWeight = FontWeight.Normal,
                        letterSpacing = 0.2.sp,
                        lineHeight = 49.sp,
                        style = TextStyle(
                            brush = AnnualMetalBrush,
                            fontFamily = FontFamily.Serif,
                        ),
                    )
                    Spacer(Modifier.height(16.dp))
                    CoverDivider()
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = annualReviewOpening(data, Today.current.year),
                        color = AnnualBody,
                        fontFamily = FontFamily.Serif,
                        fontSize = 18.5.sp,
                        lineHeight = 30.sp,
                        letterSpacing = 0.2.sp,
                        modifier = Modifier.widthIn(max = 304.dp),
                    )
                }
            }
        },
        stage = { height ->
            Reveal(active = active, delayMillis = 110, modifier = Modifier.fillMaxWidth()) {
                AnnualCoverStage(data = data, height = height, active = active)
            }
        },
        bottom = {
            Reveal(active = active, delayMillis = 140, modifier = Modifier.fillMaxWidth()) {
                AnnualCoverPlate(data = data, companionDays = companionDays, active = active)
            }
            Spacer(Modifier.height(10.dp))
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
 * 封面主视觉：现在右上角的幽灵 26 提上来做主角，铭牌里的 28 段声波带也移到这里，
 * 随可用高度伸缩，吃掉标题 / 铭牌之间的余量。
 */
@Composable
private fun AnnualCoverStage(
    data: AnnualReviewData,
    height: Dp?,
    active: Boolean,
) {
    val stageHeight = height ?: 300.dp
    val glyphSize = (stageHeight.value * 0.58f).coerceIn(150f, 300f).toInt()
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
            Spacer(Modifier.height(10.dp))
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

    AnnualPageFrame(
        top = {
            Reveal(active = active, modifier = Modifier.fillMaxWidth()) {
                Column {
                    ChapterLabel("02", tr("今年一共跑了", "Kilometres travelled this year"))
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
        stage = { height ->
            Reveal(active = active, delayMillis = 110, modifier = Modifier.fillMaxWidth()) {
                AnnualMileageStage(
                    fraction = fraction,
                    analogy = analogy,
                    height = height,
                    active = active,
                )
            }
        },
        bottom = {
            Reveal(active = active, delayMillis = 200, modifier = Modifier.fillMaxWidth()) {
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
                    if (data.peakMonth != null && data.peakMonthKm != null) {
                        AluminumPlate(modifier = Modifier.weight(1f).fillMaxHeight(), padding = 16.dp) {
                            DimLabel(tr("跑得最远的月份", "Busiest month"))
                            Spacer(Modifier.height(9.dp))
                            Text(
                                text = tr("%d 月", "Month %d", data.peakMonth),
                                color = AnnualInk,
                                fontFamily = FontFamily.Serif,
                                fontSize = 29.sp,
                                fontWeight = FontWeight.Normal,
                                lineHeight = 31.sp,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${Format.fmt(data.peakMonthKm)} ${Units.distanceUnit}",
                                color = AnnualAmber,
                                fontSize = 11.5.sp,
                                letterSpacing = 0.6.sp,
                            )
                        }
                    }
                }
            }
        },
    )
}

/** 里程主视觉：右侧刻度弧 + 左下的类比句，随舞台高度放大，吃掉余量。 */
@Composable
private fun AnnualMileageStage(
    fraction: Float,
    analogy: String?,
    height: Dp?,
    active: Boolean,
) {
    val stageHeight = height ?: 330.dp
    val sweep = settleProgress(active = active, durationMillis = 1000)
    Box(Modifier.fillMaxWidth().height(stageHeight)) {
        Canvas(Modifier.fillMaxSize()) {
            val cx = size.width * 0.90f
            val cy = size.height * 0.46f
            val outer = minOf(size.width * 0.38f, size.height * 0.44f).coerceAtLeast(120.dp.toPx())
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
    val priceRange = if (flow.minUnitPrice != null && flow.maxUnitPrice != null) {
        "${Units.currencySymbol}${Format.money(flow.minUnitPrice)}–${Format.money(flow.maxUnitPrice)}" +
            " / ${if (electric) Units.energyUnit else Units.volumeUnit}"
    } else {
        null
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
                        "03",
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
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Normal,
                        lineHeight = 38.sp,
                        style = TextStyle(
                            brush = AnnualMetalBrush,
                            fontFamily = FontFamily.Serif,
                        ),
                    )
                }
            }
        },
        stage = { height ->
            Reveal(active = active, delayMillis = 120, modifier = Modifier.fillMaxWidth()) {
            val gaugeHeight = height ?: if (flow.discount > 0.0) 316.dp else 300.dp
            val rise = settleProgress(active = active, delayMillis = 120, durationMillis = 760)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (height != null) Modifier.height(height) else Modifier),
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
                                fontSize = 54.sp,
                                fontWeight = FontWeight.Normal,
                                letterSpacing = (-1.8).sp,
                                lineHeight = 58.sp,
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
                        fontSize = 12.sp,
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
                        fontSize = 22.sp,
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
                            fontSize = 23.sp,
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
            Reveal(active = active, delayMillis = 220, modifier = Modifier.fillMaxWidth()) {
                Column {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(AnnualInk.copy(alpha = 0.08f)))
                    Spacer(Modifier.height(10.dp))
                    if (priceRange != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(tr("最低与最高单价", "Lowest–highest unit price"), color = AnnualDim, fontSize = 10.5.sp, letterSpacing = 0.6.sp)
                            Text(priceRange, color = AnnualBody, fontSize = 12.sp, style = TextStyle(fontFeatureSettings = "tnum"))
                        }
                    }
                    Spacer(Modifier.height(6.dp))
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
            }
        },
    )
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
                    ChapterLabel("03", tr("油与电的账", "Two streams, one ledger"))
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = tr("油电同行的这一年", "Fuel and charge, the year together"),
                    color = Color.Unspecified,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Normal,
                    lineHeight = 38.sp,
                    style = TextStyle(
                        brush = AnnualMetalBrush,
                        fontFamily = FontFamily.Serif,
                    ),
                    )
                }
            }
        },
        stage = { height ->
            Reveal(active = active, delayMillis = 120, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (height != null) Modifier.height(height)
                            else Modifier.height(IntrinsicSize.Min),
                        ),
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
                    AluminumPlate(modifier = Modifier.fillMaxWidth(), padding = 16.dp) {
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
                                            fontSize = 10.5.sp,
                                            letterSpacing = 1.5.sp,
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
                                                    fontSize = 31.sp,
                                                    fontWeight = FontWeight.Normal,
                                                    color = AnnualInk,
                                                    fontFeatureSettings = "tnum",
                                                    lineHeight = 33.sp,
                                                ),
                                            )
                                        }
                                    }
                                    Text(
                                        text = tr("按全年总里程实算", "By the year's total distance"),
                                        color = AnnualSub,
                                        fontFamily = FontFamily.SansSerif,
                                        fontSize = 10.5.sp,
                                        lineHeight = 14.sp,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.widthIn(max = 116.dp),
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
                                    fontSize = 10.5.sp,
                                    lineHeight = 14.sp,
                                    letterSpacing = 1.5.sp,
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
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.Light,
                                        lineHeight = 26.sp,
                                        maxLines = 1,
                                        style = TextStyle(fontFeatureSettings = "tnum"),
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(9.dp))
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
                .padding(horizontal = 14.dp, vertical = 16.dp),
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
                    fontSize = 10.5.sp,
                    lineHeight = 14.sp,
                    letterSpacing = 1.5.sp,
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
                            fontSize = 38.sp,
                            fontWeight = FontWeight.Normal,
                            color = AnnualInk,
                            fontFeatureSettings = "tnum",
                            lineHeight = 40.sp,
                        ),
                    )
                } else {
                    Text(
                        "—",
                        color = AnnualInk,
                        fontFamily = FontFamily.Serif,
                        fontSize = 38.sp,
                        fontWeight = FontWeight.Normal,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (electric) tr("度 / 百公里", "kWh / 100 km") else tr("升 / 百公里", "L / 100 km"),
                    color = AnnualSub,
                    fontSize = 11.sp,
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
                    fontSize = 12.5.sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    lineHeight = 16.sp,
                )
                Text(
                    text = tr(
                        "共花 %s%s",
                        "Cost %s%s",
                        Units.currencySymbol,
                        Format.money(flow.cost),
                    ),
                    color = AnnualDim,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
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
    val topCats = data.categories.take(3)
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
        top = {
            Reveal(active = active, modifier = Modifier.fillMaxWidth()) {
                Column {
                if (LocalDensity.current.fontScale >= 1.5f || I18n.english) {
                    ChapterLabel(
                        "04",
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
                            "04",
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
                            fontSize = 58.sp,
                            fontWeight = FontWeight.Normal,
                            letterSpacing = (-2.2).sp,
                            lineHeight = 62.sp,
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
                if (topCats.isNotEmpty() && data.totalSpend > 0.0) {
                    Spacer(Modifier.height(7.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        topCats.forEach { cat ->
                            Pill(
                                text = "${DataLabels.category(cat.name, data.profile)} ${(cat.value / data.totalSpend * 100).roundToInt()}%",
                                contentColor = AnnualBody,
                                borderColor = AnnualInk.copy(alpha = 0.11f),
                                background = AnnualInk.copy(alpha = 0.035f),
                            )
                        }
                    }
                }
            }
        }
        },
        stage = { height ->
            Reveal(active = active, delayMillis = 120, modifier = Modifier.fillMaxWidth()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .then(
                            if (height != null) Modifier.height(height)
                            else Modifier,
                        ),
                ) {
                // 单月读数：不加卡片，用月名 / 金额 / 渐变底线组成编辑式读数。
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = if (I18n.english) {
                                "${annualMonthLabel(activeIndex + 1)} ${data.year}"
                            } else {
                                "${data.year} 年 ${activeIndex + 1} 月"
                            },
                            color = AnnualAmber,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.9.sp,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = buildString {
                                append(tr("共记了 %d 笔", "%d entries", activeCount))
                                if (activeIndex == peakIndex && activeAmount > 0.0) {
                                    append(tr(" · 全年花销最高", " · highest month"))
                                }
                            },
                            color = AnnualSub,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = Format.fmt(activeAmount),
                            color = AnnualInk,
                            fontFamily = FontFamily.Serif,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Normal,
                            lineHeight = 34.sp,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = Units.money,
                            color = AnnualSub,
                            fontSize = 11.5.sp,
                            modifier = Modifier.padding(bottom = 5.dp),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(AnnualAmber.copy(alpha = 0.6f), AnnualInk.copy(alpha = 0.07f)),
                            ),
                        ),
                )
                Spacer(Modifier.height(16.dp))
                Box(
                    modifier = if (height != null) {
                        Modifier.fillMaxWidth().weight(1f)
                    } else {
                        Modifier.fillMaxWidth().height(222.dp)
                    },
                ) {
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
        },
        bottom = {
            Reveal(active = active, delayMillis = 220, modifier = Modifier.fillMaxWidth()) {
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
    val growth = remember { Animatable(0f) }
    LaunchedEffect(active) {
        if (active) {
            growth.snapTo(0f)
            delay(index * 22L)
            growth.animateTo(
                targetValue = fraction,
                animationSpec = tween(
                    durationMillis = 700,
                    easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f),
                ),
            )
        }
        // else：拖拽 / 离页时保留柱高；回到当前页再重播生长。
    }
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
                    .fillMaxHeight(growth.value.coerceIn(0f, 1f))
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
                        "05",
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
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Normal,
                        lineHeight = 39.sp,
                    )
                }
            }
        },
        stage = { height ->
            Reveal(active = active, delayMillis = 140, modifier = Modifier.fillMaxWidth()) {
                CareTicket(
                    data = data,
                    care = care,
                    location = location,
                    active = active,
                    height = height,
                )
            }
        },
        bottom = {
            Reveal(active = active, delayMillis = 240, modifier = Modifier.fillMaxWidth()) {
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

@Composable
private fun CareTicket(
    data: AnnualReviewData,
    care: AnnualCare?,
    location: AnnualTopLocation?,
    active: Boolean,
    height: Dp? = null,
) {
    val shape = RoundedCornerShape(26.dp)
    val stretched = height != null
    val enter = settleProgress(active = active, delayMillis = 140, durationMillis = 500)
    val stampIn = settleProgress(active = active, delayMillis = 320, durationMillis = 480)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (stretched) Modifier.height(height!!) else Modifier)
            .graphicsLayer { translationY = -(1f - enter) * 10.dp.toPx() }
            .rotate(-0.8f),
    ) {
        Column(
            modifier = Modifier
                .then(if (stretched) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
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
                .padding(20.dp),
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
                        fontSize = 12.5.sp,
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

            if (stretched) Spacer(Modifier.weight(0.6f))

            if (care != null) {
                Spacer(Modifier.height(18.dp))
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
                                    fontSize = 40.sp,
                                    fontWeight = FontWeight.Normal,
                                    color = AnnualInk,
                                    fontFeatureSettings = "tnum",
                                    lineHeight = 42.sp,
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
                                    fontSize = 34.sp,
                                    fontWeight = FontWeight.Normal,
                                    color = AnnualInk,
                                    fontFeatureSettings = "tnum",
                                    lineHeight = 36.sp,
                                ),
                            )
                        }
                    }
                }
                if (care.topProject != null) {
                    Spacer(Modifier.height(15.dp))
                    Column {
                        DimLabel(tr("做得最多的项目", "Most frequent service"))
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = buildString {
                                append(care.topProject)
                                if (care.projectCount > 1) append("  ×${care.projectCount}")
                            },
                            color = AnnualBody,
                            fontSize = 14.5.sp,
                            lineHeight = 20.sp,
                        )
                    }
                }
            }

            if (stretched) Spacer(Modifier.weight(0.6f))

            if (location != null) {
                if (care != null) {
                    Spacer(Modifier.height(16.dp))
                    DashedDivider(active = active)
                }
                Spacer(Modifier.height(14.dp))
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
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Normal,
                    lineHeight = 26.sp,
                )
            }

            if (stretched) Spacer(Modifier.weight(0.6f))

            val bottomDate = care?.lastDate ?: location?.lastDate
            if (bottomDate != null) {
                Spacer(Modifier.height(16.dp))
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
    val title = annualPersonaTitle(data.persona.kind)
    AnnualPageFrame(
        top = {
        Reveal(active = active, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ChapterLabel(
                    "06",
                    tr("%d 年度印记", "%d annual imprint", data.year),
                    contentColor = AnnualAmber,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = tr("来自这一年的专属称号", "A title earned by this year's road"),
                    color = AnnualSub,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = 0.4.sp,
                )
            }
        }
        },
        stage = { height ->
            Reveal(active = active, delayMillis = 100, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (height != null) Modifier.height(height) else Modifier),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    val diameter = if (height != null) {
                        minOf(343.dp, maxOf(230.dp, height - 92.dp))
                    } else {
                        null
                    }
                    PersonaMedallion(
                        data = data,
                        title = title,
                        active = active,
                        diameter = diameter,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "「${annualPersonaQuote(data.persona.kind)}」",
                        color = AnnualInk,
                        fontFamily = FontFamily.Serif,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Normal,
                        lineHeight = 31.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 10.dp),
                    )
                }
            }
        },
        bottom = {
        Reveal(active = active, delayMillis = 220, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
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
                Spacer(Modifier.height(11.dp))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    data.persona.badges.forEach { badge ->
                        Text(
                            text = "· ${annualBadgeEvidence(badge, data)}",
                            color = AnnualDim,
                            fontSize = 11.5.sp,
                            lineHeight = 18.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
        },
    )
}

@Composable
private fun PersonaMedallion(
    data: AnnualReviewData,
    title: String,
    active: Boolean,
    diameter: Dp? = null,
) {
    val fontScale = LocalDensity.current.fontScale
    val resolvedDiameter = diameter ?: if (fontScale >= 1.5f) 300.dp else 266.dp
    val enter = settleProgress(active = active, delayMillis = 100, durationMillis = 600)
    val ring = settleProgress(active = active, delayMillis = 260, durationMillis = 900)
    val shimmer = settleProgress(active = active, delayMillis = 520, durationMillis = 700)
    val titleSize = when {
        I18n.english && fontScale >= 1.5f -> 23.sp
        I18n.english -> 26.sp
        fontScale >= 1.5f -> 27.sp
        else -> 31.sp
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
                text = "${Format.fmt(data.totalKm)} ${Units.distanceUnit}",
                color = AnnualSub,
                fontSize = 12.sp,
                letterSpacing = 0.5.sp,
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
) {
    val largeFont = LocalDensity.current.fontScale >= 1.5f
    val shape = RoundedCornerShape(22.dp)
    AnnualPageFrame(
        top = {
            Reveal(active = active, modifier = Modifier.fillMaxWidth()) {
                ChapterLabel("07", tr("年度手账留念", "Annual journal keepsake"))
            }
        },
        stage = { height ->
            Reveal(active = active, delayMillis = 100, modifier = Modifier.fillMaxWidth()) {
                val previewWidth = if (height != null) {
                    minOf(300.dp, (height * 9f / 16f).coerceAtLeast(170.dp))
                } else {
                    224.dp
                }
                val enter = settleProgress(active = active, delayMillis = 120, durationMillis = 760)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .then(if (height != null) Modifier.height(height) else Modifier),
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
                Text(
                    text = tr(
                        "1080 × 1920 · 在本机生成，不上传",
                        "1080 × 1920 · generated on this device, never uploaded",
                    ),
                    color = AnnualFaint,
                    fontSize = 11.sp,
                )
            }
        },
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
