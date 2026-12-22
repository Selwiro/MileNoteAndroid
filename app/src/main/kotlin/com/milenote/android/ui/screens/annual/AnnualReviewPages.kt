package com.milenote.android.ui.screens.annual

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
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
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

internal val AnnualMetalBrush = Brush.verticalGradient(
    listOf(Color(0xFFF5F5F3), Color(0xFFC8C8D0), Color(0xFF7D7D87)),
)

/**
 * 全屏页的纵向分配：整组内容居中但略偏上，页首比页尾克制一点。
 *
 * 剩余高度按「页首 0.5 : 组间 1 : 页尾 1」分；字号放大导致内容超出时剩余为 0，
 * 自动退回从顶部开始的正常滚动。
 */
private object AnnualPageArrangement : Arrangement.Vertical {
    override fun Density.arrange(
        totalSize: Int,
        sizes: IntArray,
        outPositions: IntArray,
    ) {
        if (sizes.isEmpty()) return
        val remaining = (totalSize - sizes.sum()).coerceAtLeast(0)
        val gaps = sizes.size + 1
        val totalWeight = 0.5f + (gaps - 2) * 1f + 1f
        var y = remaining * 0.5f / totalWeight
        for (i in sizes.indices) {
            outPositions[i] = y.roundToInt()
            y += sizes[i]
            y += remaining / totalWeight
        }
    }
}

@Composable
internal fun AnnualReviewPageContent(
    page: AnnualReviewPage,
    data: AnnualReviewData,
    active: Boolean,
    selectedMonth: Int,
    onSelectMonth: (Int) -> Unit,
    posterPreview: ImageBitmap?,
    posterDark: Boolean,
    privacy: Boolean,
    onSkin: (Boolean) -> Unit,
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
            dark = posterDark,
            privacy = privacy,
            onSkin = onSkin,
            onPrivacy = onPrivacy,
            onSave = onSavePoster,
            onShare = onSharePoster,
        )
    }
}

// ---------------------------------------------------------------------------------------------
// 通用底座
// ---------------------------------------------------------------------------------------------

/** 石墨灰底 + 极淡的暖光与星点。所有章节共用，只换页面内容。 */
@Composable
internal fun AnnualBackdrop(showLines: Boolean = false) {
    Canvas(Modifier.fillMaxSize()) {
        drawRect(AnnualBg)
        val glowCenter = Offset(size.width * 0.84f, size.height * 0.2f)
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x16FFFFFF), Color(0x08E09153), Color.Transparent),
                center = glowCenter,
                radius = size.width * 1.05f,
            ),
            size = size,
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x0CE09153), Color.Transparent),
                center = Offset(size.width * 0.1f, size.height * 0.9f),
                radius = size.width * 0.9f,
            ),
            size = size,
        )
        if (showLines) {
            val lineColor = Color.White.copy(alpha = 0.03f)
            for (i in 1..3) {
                val x = size.width * i / 4f
                drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.dp.toPx())
            }
        }
        // 固定点位的小星尘，不依赖随机数（每次重组位置相同）。
        for (i in 0 until 28) {
            val fx = ((i * 73 + 17) % 101) / 101f
            val fy = ((i * 37 + 11) % 103) / 103f
            val radius = (0.6f + (i % 4) * 0.25f).dp.toPx()
            val warm = i % 6 == 0
            drawCircle(
                color = if (warm) AnnualAmber.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.12f),
                radius = radius,
                center = Offset(size.width * fx, size.height * fy),
            )
        }
    }
}

/**
 * 每一页的滚动容器：正常字号下页高铺满（内容两端对齐），字号放大时可以向下滚动，
 * 正文不会被裁掉。上下滑翻页由外层 VerticalPager 接管，内层到边后自然交接。
 */
@Composable
private fun AnnualScrollPage(
    active: Boolean,
    showLines: Boolean = false,
    decoration: @Composable BoxScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        AnnualBackdrop(showLines)
        decoration()
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val viewport = maxHeight
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = viewport)
                    // 全屏沉浸：背景与星点铺到屏幕边缘，内容只在安全区内留白。
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 26.dp)
                    .padding(top = 20.dp, bottom = 22.dp),
                // 全屏后不要把所有内容顶在上下两端（会留下大洞），也不要悬在正中；
                // 用略偏上的居中分配，字号放大时剩余为 0，自动从顶部开始滚动。
                verticalArrangement = AnnualPageArrangement,
            ) {
                content()
            }
        }
    }
    // active 只是给页面内容的入场动效用的；这里保留参数，供调用方的 Reveal 使用。
    if (active) Unit
}

@Composable
private fun Reveal(
    active: Boolean,
    delayMillis: Int = 0,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(active) {
        if (active) {
            progress.snapTo(0f)
            if (delayMillis > 0) delay(delayMillis.toLong())
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 620,
                    easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f),
                ),
            )
        } else {
            progress.snapTo(0f)
        }
    }
    Box(
        modifier.graphicsLayer {
            alpha = progress.value
            translationY = (1f - progress.value) * 18.dp.toPx()
            val scale = 0.985f + 0.015f * progress.value
            scaleX = scale
            scaleY = scale
        },
    ) { content() }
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
                    durationMillis = 820,
                    easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f),
                ),
            )
        } else {
            animation.snapTo(0f)
        }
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
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(Color(0x16FFFFFF), Color(0x05FFFFFF), Color(0x0DFFFFFF)),
                ),
            )
            .border(1.dp, Color.White.copy(alpha = 0.14f), shape)
            .padding(padding),
        content = content,
    )
}

@Composable
private fun AmberLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = AnnualAmber,
        fontSize = 12.5.sp,
        letterSpacing = 1.6.sp,
        modifier = modifier,
    )
}

@Composable
private fun DimLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = AnnualDim,
        fontSize = 11.5.sp,
        letterSpacing = 1.3.sp,
        modifier = modifier,
    )
}

@Composable
private fun Pill(
    text: String,
    modifier: Modifier = Modifier,
    borderColor: Color = Color.White.copy(alpha = 0.12f),
    background: Color = Color.White.copy(alpha = 0.03f),
    contentColor: Color = AnnualSub,
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(background)
            .border(1.dp, borderColor, CircleShape)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(text = text, color = contentColor, fontSize = 11.5.sp, letterSpacing = 0.7.sp)
    }
}

@Composable
private fun MonumentText(
    text: String,
    fontSize: Int,
    modifier: Modifier = Modifier,
) {
    val stroke = with(LocalDensity.current) { 1.1.dp.toPx() }
    Text(
        text = text,
        modifier = modifier,
        maxLines = 1,
        style = TextStyle(
            fontSize = fontSize.sp,
            fontWeight = FontWeight.ExtraBold,
            lineHeight = (fontSize * 0.85f).sp,
            letterSpacing = (-fontSize * 0.055f).sp,
            color = Color.White.copy(alpha = 0.08f),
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
    AnnualScrollPage(
        active = active,
        showLines = true,
        decoration = {
            MonumentText(
                text = String.format(Locale.ROOT, "%02d", data.year % 100),
                fontSize = 196,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 26.dp, y = 4.dp)
                    .alpha(0.9f),
            )
        },
    ) {
        Reveal(active = active, modifier = Modifier.fillMaxWidth()) {
            Column {
                Pill(text = tr("年度行车纪念册", "Annual driving journal"))
                Spacer(Modifier.height(14.dp))
                Text(
                    text = tr("与「%s」\n走过的 %d", "With “%s”\nyour %d in motion", name, data.year),
                    color = Color.Unspecified,
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Light,
                    letterSpacing = (-0.6).sp,
                    lineHeight = 39.sp,
                    style = TextStyle(brush = AnnualMetalBrush),
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = if (data.firstDate != null) {
                        tr(
                            "从 %s 开始，这一年每一次加油、充电与保养，都安安静静留在你的手机里。",
                            "Since %s, every fill-up, charge and service of this year has stayed quietly on your phone.",
                            annualDateLong(data.firstDate),
                        )
                    } else {
                        tr(
                            "这一年每一次加油、充电与保养，都安安静静留在你的手机里。",
                            "Every fill-up, charge and service of this year has stayed quietly on your phone.",
                        )
                    },
                    color = AnnualBody,
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 17.5.sp,
                    lineHeight = 27.sp,
                    modifier = Modifier.widthIn(max = 292.dp),
                )
                Spacer(Modifier.height(16.dp))
            }
        }

        Reveal(active = active, delayMillis = 140, modifier = Modifier.fillMaxWidth()) {
            AluminumPlate(modifier = Modifier.fillMaxWidth(), padding = 20.dp) {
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
                            fontSize = 16.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (data.plate.isNotBlank()) {
                        Spacer(Modifier.width(10.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.Black.copy(alpha = 0.4f))
                                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = data.plate,
                                color = Color(0xFFD6D6DB),
                                fontSize = 12.5.sp,
                                maxLines = 1,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .alpha(0.6f),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    for (i in 0 until 24) {
                        val height = when {
                            i == 16 -> 12.dp
                            i % 6 == 0 -> 8.dp
                            else -> 4.dp
                        }
                        Box(
                            Modifier
                                .weight(1f)
                                .height(height)
                                .background(
                                    when {
                                        i == 16 -> AnnualAmber
                                        i % 6 == 0 -> Color.White.copy(alpha = 0.5f)
                                        else -> Color.White.copy(alpha = 0.15f)
                                    },
                                    RoundedCornerShape(50),
                                ),
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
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
                                        fontSize = 36.sp,
                                        fontWeight = FontWeight.ExtraLight,
                                        color = AnnualInk,
                                        fontFeatureSettings = "tnum",
                                        lineHeight = 36.sp,
                                    ),
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = tr("天", "days"),
                                    color = AnnualSub,
                                    fontSize = 12.5.sp,
                                    modifier = Modifier.padding(bottom = 3.dp),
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
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Light,
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        DimLabel(tr("全年记账", "Entries"))
                        Row(verticalAlignment = Alignment.Bottom) {
                            CountUp(
                                value = data.recordCount.toDouble(),
                                decimals = 0,
                                active = active,
                                style = TextStyle(
                                    fontSize = 36.sp,
                                    fontWeight = FontWeight.ExtraLight,
                                    color = AnnualInk,
                                    fontFeatureSettings = "tnum",
                                    lineHeight = 36.sp,
                                ),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = tr("笔", "entries"),
                                color = AnnualSub,
                                fontSize = 12.5.sp,
                                modifier = Modifier.padding(bottom = 3.dp),
                            )
                        }
                    }
                }
            }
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

    AnnualScrollPage(
        active = active,
        showLines = true,
        decoration = {
            Canvas(Modifier.fillMaxSize()) {
                // 全屏后内容组在屏幕中部，弧表随之下移并靠右，避免刻度压到里程数字 / 同比胶囊。
                val cx = size.width * 0.88f
                val cy = size.height * 0.42f
                val outer = size.width * 0.34f
                val inner = outer - 9.dp.toPx()
                for (i in 0..35) {
                    val angle = Math.toRadians(145.0 + i * 230.0 / 35.0)
                    val activeTick = i / 35f <= fraction
                    val tip = abs(i / 35f - fraction) < 0.028f
                    drawLine(
                        color = when {
                            tip -> AnnualAmber
                            activeTick -> Color.White.copy(alpha = 0.75f)
                            else -> Color.White.copy(alpha = 0.12f)
                        },
                        start = Offset(cx + cos(angle).toFloat() * outer, cy + sin(angle).toFloat() * outer),
                        end = Offset(cx + cos(angle).toFloat() * inner, cy + sin(angle).toFloat() * inner),
                        strokeWidth = if (i % 5 == 0) 1.7.dp.toPx() else 1.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
                val arcRadius = outer - 28.dp.toPx()
                drawCircle(
                    color = Color.White.copy(alpha = 0.05f),
                    radius = arcRadius,
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.dp.toPx()),
                )
                drawArc(
                    color = Color.White.copy(alpha = 0.83f),
                    startAngle = 145f,
                    sweepAngle = 230f * fraction,
                    useCenter = false,
                    topLeft = Offset(cx - arcRadius, cy - arcRadius),
                    size = Size(arcRadius * 2, arcRadius * 2),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        },
    ) {
        Reveal(active = active, modifier = Modifier.fillMaxWidth()) {
            Column {
                DimLabel(tr("今年一共跑了", "Kilometres travelled this year"))
                Spacer(Modifier.height(4.dp))
                CountUp(
                    value = total,
                    decimals = 0,
                    active = active,
                    style = TextStyle(
                        fontSize = 58.sp,
                        fontWeight = FontWeight.ExtraLight,
                        letterSpacing = (-2.2).sp,
                        lineHeight = 58.sp,
                        fontFeatureSettings = "tnum",
                        brush = AnnualMetalBrush,
                    ),
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = Units.distanceUnit,
                        color = AnnualSub,
                        fontSize = 12.5.sp,
                        letterSpacing = 1.6.sp,
                    )
                    if (yoy != null) {
                        Pill(
                            text = yoy,
                            borderColor = AnnualAmber.copy(alpha = 0.16f),
                            background = Color(0xFF241B13),
                            contentColor = AnnualAmber,
                        )
                    }
                }
            }
        }

        // 不足 100 km 时整行隐藏（连短横线也不出现），不硬凑类比。
        if (analogy != null) {
            Reveal(active = active, delayMillis = 110, modifier = Modifier.fillMaxWidth()) {
                // 给右侧仪表弧留出净宽：大字号时提前折行，不压到刻度。
                Column(modifier = Modifier.widthIn(max = 190.dp)) {
                    Box(
                        Modifier
                            .width(24.dp)
                            .height(1.5.dp)
                            .background(AnnualAmber),
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = analogy,
                        color = Color(0xFFE2E2E6),
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 18.5.sp,
                        lineHeight = 25.sp,
                    )
                }
            }
        }

        Reveal(active = active, delayMillis = 200, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AluminumPlate(modifier = Modifier.weight(1f).fillMaxHeight(), padding = 15.dp) {
                    DimLabel(tr("平均每天跑", "Daily average"))
                    Spacer(Modifier.height(7.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        CountUp(
                            value = data.dailyKm ?: 0.0,
                            decimals = 1,
                            active = active,
                            style = TextStyle(
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Light,
                                color = AnnualInk,
                                fontFeatureSettings = "tnum",
                                lineHeight = 26.sp,
                            ),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = Units.distanceUnit,
                            color = AnnualSub,
                            fontSize = 11.5.sp,
                            modifier = Modifier.padding(bottom = 3.dp),
                        )
                    }
                }
                if (data.peakMonth != null && data.peakMonthKm != null) {
                    AluminumPlate(modifier = Modifier.weight(1f).fillMaxHeight(), padding = 15.dp) {
                        DimLabel(tr("跑得最远的月份", "Busiest month"))
                        Spacer(Modifier.height(7.dp))
                        Text(
                            text = tr("%d 月", "Month %d", data.peakMonth),
                            color = AnnualInk,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Light,
                            lineHeight = 26.sp,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "${Format.fmt(data.peakMonthKm)} ${Units.distanceUnit}",
                            color = AnnualAmber,
                            fontSize = 12.5.sp,
                        )
                    }
                }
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

    AnnualScrollPage(
        active = active,
        decoration = {
            MonumentText(
                text = if (electric) tr("电", "E") else tr("油", "F"),
                fontSize = 168,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 8.dp, y = 22.dp),
            )
        },
    ) {
        Reveal(active = active, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(top = 8.dp)) {
                DimLabel(if (electric) tr("全年用电", "Electricity this year") else tr("全年用油", "Fuel this year"))
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (electric) {
                        tr("安静且省心的每一度电", "Every quiet kilowatt-hour")
                    } else {
                        tr("脚感很稳的一年", "A steady year on the road")
                    },
                    color = AnnualInk,
                    fontSize = 25.sp,
                    fontWeight = FontWeight.Light,
                )
            }
        }

        Reveal(active = active, delayMillis = 120, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(19.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 液位管
                Box(
                    modifier = Modifier
                        .width(108.dp)
                        // 有优惠段时与右列大致等高、上下沿对齐；无优惠时维持原来的 300dp。
                        .height(if (flow.discount > 0.0) 344.dp else 300.dp)
                        .clip(RoundedCornerShape(32.dp))
                        .background(Color(0xFF121215))
                        .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(32.dp)),
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .fillMaxHeight(fillFraction.toFloat())
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0x55F5F5F3), Color(0x1CF5F5F3), Color(0x0DF5F5F3)),
                                ),
                            ),
                    )
                    SetOfTicks(Modifier.align(Alignment.CenterEnd))
                    Text(
                        text = if (electric) {
                            tr("充电 %d 次", "Charged %d×", flow.count)
                        } else {
                            tr("加油 %d 次", "Filled up %d×", flow.count)
                        },
                        color = Color(0xFFE0E0E4),
                        fontSize = 11.5.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(bottom = 16.dp),
                    )
                }
                Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                    Text(
                        text = if (electric) {
                            tr("平均每百公里用电", "Average electricity use per 100 km")
                        } else {
                            tr("平均每百公里用油", "Average fuel use per 100 km")
                        },
                        color = AnnualDim,
                        fontSize = 11.5.sp,
                        letterSpacing = 1.2.sp,
                    )
                    Spacer(Modifier.height(4.dp))
                    if (rate != null) {
                        CountUp(
                            value = rate,
                            decimals = heroDecimals,
                            active = active,
                            style = TextStyle(
                                fontSize = 48.sp,
                                fontWeight = FontWeight.ExtraLight,
                                letterSpacing = (-1.6).sp,
                                lineHeight = 50.sp,
                                fontFeatureSettings = "tnum",
                                brush = AnnualMetalBrush,
                            ),
                        )
                    } else {
                        Text(
                            text = "—",
                            color = AnnualInk,
                            fontSize = 48.sp,
                            fontWeight = FontWeight.ExtraLight,
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = if (electric) Units.energyConsumption else Units.consumption,
                        color = AnnualSub,
                        fontSize = 12.5.sp,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = when {
                            rate == null -> tr(
                                "还没有满%s区间",
                                "No full-%s span yet",
                                if (electric) tr("电", "charge") else tr("箱", "tank"),
                            )
                            flow.rateIsEstimate -> tr("估算 · 依据累计充电量", "Estimate from cumulative energy")
                            flow.intervals > 0 -> tr("%d 段满%s区间", "%d full-%s spans", flow.intervals, if (electric) tr("电", "charge") else tr("箱", "tank"))
                            else -> ""
                        },
                        color = AnnualDim,
                        fontSize = 11.5.sp,
                    )
                    Spacer(Modifier.height(14.dp))
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.09f)))
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = if (electric) tr("全年一共充电", "Total charged") else tr("全年一共加油", "Total fuel"),
                        color = AnnualDim,
                        fontSize = 11.5.sp,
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
                            fontSize = 11.5.sp,
                        )
                        Text(
                            text = "${Units.currencySymbol}${Format.money(perKm)}",
                            color = AnnualAmber,
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Light,
                        )
                    }
                    // 优惠不再单独做横向圆角条：作为右列最后一段大字，与左边的纵向液位管并排。
                    if (flow.discount > 0.0) {
                        Spacer(Modifier.height(12.dp))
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

        Reveal(active = active, delayMillis = 220, modifier = Modifier.fillMaxWidth()) {
            Column {
                Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.08f)))
                Spacer(Modifier.height(10.dp))
                if (priceRange != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(tr("最低与最高单价", "Lowest–highest unit price"), color = AnnualDim, fontSize = 11.5.sp)
                        Text(priceRange, color = Color(0xFFD0D0D6), fontSize = 12.5.sp, style = TextStyle(fontFeatureSettings = "tnum"))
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
    }
}

/**
 * 能源页的「省钱」不再单独套横向圆角条：和右列其他数据共用同一栏，
 * 仅用一小段暖琥珀短线 + 标签 + 32sp 金额，避免与左侧纵向液位管形成两个互相别扭的圆角矩形。
 * 只在优惠合计 > 0 时出现，不编造「已省 0 元」。
 */
@Composable
private fun AnnualSavingsInline(
    label: String,
    saved: Double,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .width(12.dp)
                    .height(1.5.dp)
                    .background(AnnualAmber),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                color = AnnualAmber.copy(alpha = 0.92f),
                fontSize = 12.5.sp,
                letterSpacing = 1.0.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(3.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = Units.currencySymbol,
                color = AnnualAmber,
                fontSize = 19.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(bottom = 3.dp),
            )
            Text(
                text = Format.money(saved),
                color = AnnualAmber,
                fontSize = 32.sp,
                fontWeight = FontWeight.Light,
                lineHeight = 34.sp,
                maxLines = 1,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
        }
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
                    .background(Color.White.copy(alpha = if (i % 2 == 0) 0.45f else 0.2f)),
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

    AnnualScrollPage(
        active = active,
        decoration = {
            MonumentText(
                text = tr("双擎", "DUAL"),
                fontSize = 132,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 6.dp, y = 18.dp),
            )
        },
    ) {
        Reveal(active = active, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(top = 6.dp)) {
                DimLabel(tr("油与电的账", "Two streams, one ledger"))
                Spacer(Modifier.height(4.dp))
                Text(
                    text = tr("城里用电，远行用油", "Electric in town, fuel for the road"),
                    color = AnnualInk,
                    fontSize = 25.sp,
                    fontWeight = FontWeight.Light,
                )
            }
        }

        Reveal(active = active, delayMillis = 120, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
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
        }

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
                                            fontSize = 11.5.sp,
                                            letterSpacing = 1.1.sp,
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
                                                    fontSize = 28.sp,
                                                    fontWeight = FontWeight.Light,
                                                    color = AnnualInk,
                                                    fontFeatureSettings = "tnum",
                                                    lineHeight = 28.sp,
                                                ),
                                            )
                                        }
                                    }
                                    Text(
                                        text = tr("按全年总里程实算", "By the year's total distance"),
                                        color = AnnualSub,
                                        fontFamily = FontFamily.SansSerif,
                                        fontSize = 11.5.sp,
                                        lineHeight = 15.sp,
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
                                        .background(Color.White.copy(alpha = 0.1f)),
                                )
                                Spacer(Modifier.height(10.dp))
                            }
                            if (totalDiscount > 0.0) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            Modifier
                                                .width(12.dp)
                                                .height(1.5.dp)
                                                .background(AnnualAmber),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = savingsLabel,
                                            color = AnnualAmber.copy(alpha = 0.92f),
                                            fontSize = 12.5.sp,
                                            letterSpacing = 1.0.sp,
                                            fontWeight = FontWeight.Medium,
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Row(verticalAlignment = Alignment.Bottom) {
                                        Text(
                                            text = Units.currencySymbol,
                                            color = AnnualAmber,
                                            fontSize = 19.sp,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier.padding(bottom = 3.dp),
                                        )
                                        Text(
                                            text = Format.money(totalDiscount),
                                            color = AnnualAmber,
                                            fontSize = 32.sp,
                                            fontWeight = FontWeight.Light,
                                            lineHeight = 34.sp,
                                            maxLines = 1,
                                            style = TextStyle(fontFeatureSettings = "tnum"),
                                        )
                                    }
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
    }
}

@Composable
private fun DualEnergyCard(
    flow: AnnualEnergy,
    electric: Boolean,
    share: Double?,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(26.dp)
    val accent = if (electric) AnnualAmber else Color(0xFFB9B9C2)
    Box(
        modifier = modifier
            .clip(shape)
            .background(Color(0xFF141418))
            .border(1.dp, Color.White.copy(alpha = 0.13f), shape),
    ) {
        if (share != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(share.toFloat().coerceIn(0.08f, 0.92f))
                    .background(
                        Brush.verticalGradient(
                            if (electric) {
                                listOf(AnnualAmber.copy(alpha = 0.26f), AnnualAmber.copy(alpha = 0.03f))
                            } else {
                                listOf(Color(0x6673737C), Color(0x1173737C))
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
                    color = if (electric) AnnualAmber else Color(0xFFB4B4BC),
                    fontSize = 11.5.sp,
                    letterSpacing = 1.0.sp,
                )
                Spacer(Modifier.height(8.dp))
                val rateNow = flow.shownRate
                if (rateNow != null) {
                    CountUp(
                        value = rateNow,
                        decimals = if (electric) 1 else 2,
                        active = active,
                        style = TextStyle(
                            fontSize = 35.sp,
                            fontWeight = FontWeight.Light,
                            color = AnnualInk,
                            fontFeatureSettings = "tnum",
                            lineHeight = 35.sp,
                        ),
                    )
                } else {
                    Text("—", color = AnnualInk, fontSize = 35.sp, fontWeight = FontWeight.Light)
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (electric) tr("度 / 百公里", "kWh / 100 km") else tr("升 / 百公里", "L / 100 km"),
                    color = AnnualSub,
                    fontSize = 11.5.sp,
                )
            }
            Column {
                Text(
                    text = if (electric) {
                        tr("全年充电 %s %s", "%s %s charged", Format.fmt(flow.amount), Units.energyUnit)
                    } else {
                        tr("全年用油 %s %s", "%s %s used", Format.fmt(flow.amount), Units.volumeUnit)
                    },
                    color = Color(0xFFE0E0E4),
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

    AnnualScrollPage(active = active) {
        Reveal(active = active, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(top = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        text = tr("全年养车总花销", "Total spent on the car this year"),
                        color = AnnualDim,
                        fontSize = 11.5.sp,
                        letterSpacing = 1.5.sp,
                        modifier = Modifier.weight(1f),
                    )
                    if (yoy != null) {
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = yoy,
                            color = AnnualSub,
                            fontSize = 11.5.sp,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Spacer(Modifier.height(5.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    CountUp(
                        value = data.totalSpend,
                        decimals = totalDecimals,
                        active = active,
                        style = TextStyle(
                            fontSize = 52.sp,
                            fontWeight = FontWeight.ExtraLight,
                            letterSpacing = (-1.8).sp,
                            lineHeight = 52.sp,
                            fontFeatureSettings = "tnum",
                            brush = AnnualMetalBrush,
                        ),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = Units.money,
                        color = AnnualSub,
                        fontSize = 13.5.sp,
                        modifier = Modifier.padding(bottom = 5.dp),
                    )
                }
                if (topCats.isNotEmpty() && data.totalSpend > 0.0) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = topCats.joinToString(tr(" · ", " · ")) {
                            "${DataLabels.category(it.name, data.profile)} ${(it.value / data.totalSpend * 100).roundToInt()}%"
                        },
                        color = AnnualSub,
                        fontSize = 12.5.sp,
                        lineHeight = 16.sp,
                    )
                }
            }
        }

        Reveal(active = active, delayMillis = 120, modifier = Modifier.fillMaxWidth()) {
            Column {
                AluminumPlate(modifier = Modifier.fillMaxWidth(), padding = 14.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = if (I18n.english) {
                                    "${annualMonthLabel(activeIndex + 1)} ${data.year}"
                                } else {
                                    "${data.year} 年 ${activeIndex + 1} 月"
                                },
                                color = AnnualAmber,
                                fontSize = 12.5.sp,
                                letterSpacing = 0.8.sp,
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = buildString {
                                    append(tr("共记了 %d 笔", "%d entries", activeCount))
                                    if (activeIndex == peakIndex && activeAmount > 0.0) {
                                        append(tr(" · 全年花销最高", " · highest month"))
                                    }
                                },
                                color = AnnualSub,
                                fontSize = 11.5.sp,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${Format.fmt(activeAmount)} ${Units.money}",
                            color = AnnualInk,
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Light,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(214.dp)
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
                            color = Color(0xFFC8C8CE),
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
    val growth = remember { Animatable(0f) }
    LaunchedEffect(active) {
        if (active) {
            growth.snapTo(0f)
            delay(index * 28L)
            growth.animateTo(
                targetValue = fraction,
                animationSpec = tween(
                    durationMillis = 620,
                    easing = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f),
                ),
            )
        } else {
            growth.snapTo(0f)
        }
    }
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clickable(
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
                    .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                    .background(
                        Brush.verticalGradient(
                            if (selected) {
                                listOf(AnnualAmber, AnnualAmber.copy(alpha = 0.18f))
                            } else {
                                listOf(Color.White.copy(alpha = 0.34f), Color.White.copy(alpha = 0.04f))
                            },
                        ),
                    ),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(if (selected) Color(0xFFFFD3AD) else Color.White.copy(alpha = 0.4f)),
                )
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = annualMonthShort(index + 1),
            color = if (selected) AnnualAmber else AnnualDim,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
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

    AnnualScrollPage(active = active) {
        Reveal(active = active, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(top = 8.dp)) {
                DimLabel(
                    when {
                        care != null && location != null ->
                            tr("照料与常去的地方", "Care and favourite stops")
                        care != null -> tr("这一年的照料", "Care this year")
                        else -> tr("这一年的足迹", "This year's stops")
                    },
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (care != null) {
                        tr("悉心打理的凭证", "A receipt for every act of care")
                    } else {
                        tr("常去的地方，都记在这里", "The places you kept coming back to")
                    },
                    color = AnnualInk,
                    fontSize = 25.sp,
                    fontWeight = FontWeight.Light,
                )
            }
        }

        Reveal(active = active, delayMillis = 140, modifier = Modifier.fillMaxWidth()) {
            CareTicket(data = data, care = care, location = location, active = active)
        }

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
    }
}

@Composable
private fun CareTicket(
    data: AnnualReviewData,
    care: AnnualCare?,
    location: AnnualTopLocation?,
    active: Boolean,
) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .rotate(-0.7f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(
                    Brush.verticalGradient(listOf(Color(0xFF1B1B20), Color(0xFF141418))),
                )
                .border(1.dp, Color.White.copy(alpha = 0.13f), shape)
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
                        .clip(RoundedCornerShape(5.dp))
                        .border(1.dp, AnnualAmber.copy(alpha = 0.4f), RoundedCornerShape(5.dp))
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                ) {
                    Text(tr("已落档", "FILED"), color = AnnualAmber, fontSize = 11.sp)
                }
            }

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
                                    fontSize = 36.sp,
                                    fontWeight = FontWeight.ExtraLight,
                                    color = AnnualInk,
                                    fontFeatureSettings = "tnum",
                                    lineHeight = 38.sp,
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
                                    fontSize = 31.sp,
                                    fontWeight = FontWeight.ExtraLight,
                                    color = AnnualInk,
                                    fontFeatureSettings = "tnum",
                                    lineHeight = 31.sp,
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
                            color = Color(0xFFE0E0E4),
                            fontSize = 14.5.sp,
                            lineHeight = 18.sp,
                        )
                    }
                }
            }

            if (location != null) {
                if (care != null) {
                    Spacer(Modifier.height(16.dp))
                    DashedDivider()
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
                        fontSize = 12.5.sp,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = location.name,
                    color = AnnualInk,
                    fontSize = 17.5.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 22.sp,
                )
            }

            val bottomDate = care?.lastDate ?: location?.lastDate
            if (bottomDate != null) {
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TicketBarcode(Modifier.weight(1f))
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
                .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape),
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
private fun DashedDivider() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        repeat(32) {
            Box(
                Modifier
                    .width(5.dp)
                    .height(1.dp)
                    .background(Color.White.copy(alpha = 0.15f)),
            )
        }
    }
}

@Composable
private fun TicketBarcode(modifier: Modifier = Modifier) {
    val pattern = listOf(2, 1, 3, 1, 1, 2, 4, 1, 2, 1, 3, 2, 1, 2, 1, 3, 1, 2, 2, 1)
    Row(
        modifier = modifier
            .height(18.dp)
            .alpha(0.35f),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        pattern.forEach { width ->
            Box(
                Modifier
                    .width((width * 2).dp)
                    .fillMaxHeight()
                    .background(Color(0xFFD0D0D6)),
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
    AnnualScrollPage(active = active) {
        Reveal(active = active, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AmberLabel(tr("%d 年度印记", "%d annual imprint", data.year))
                Spacer(Modifier.height(4.dp))
                Text(
                    text = tr("来自这一年的专属称号", "A title earned by this year's road"),
                    color = AnnualSub,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Light,
                )
            }
        }

        Reveal(active = active, delayMillis = 100, modifier = Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                PersonaMedallion(data = data, title = title, active = active)
            }
        }

        Reveal(active = active, delayMillis = 220, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "「${annualPersonaQuote(data.persona.kind)}」",
                    color = Color(0xFFE2E2E6),
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 17.5.sp,
                    lineHeight = 24.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
                Spacer(Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.Center,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    data.persona.badges.forEach { badge ->
                        Box(
                            Modifier
                                .padding(horizontal = 4.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.04f))
                                .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = annualBadgeTitle(badge),
                                color = Color(0xFFD2D2D8),
                                fontSize = 12.5.sp,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    data.persona.badges.forEach { badge ->
                        Text(
                            text = "· ${annualBadgeEvidence(badge, data)}",
                            color = AnnualDim,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PersonaMedallion(
    data: AnnualReviewData,
    title: String,
    active: Boolean,
) {
    val fontScale = LocalDensity.current.fontScale
    val diameter = if (fontScale >= 1.5f) 290.dp else 248.dp
    val titleSize = if (I18n.english) 25.sp else 28.sp
    Box(
        modifier = Modifier.size(diameter),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f
            drawCircle(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        Color(0xFF222228), Color(0xFF141418), Color(0xFF2B2B32),
                        Color(0xFF131317), Color(0xFF24242A), Color(0xFF151519),
                        Color(0xFF222228),
                    ),
                    center = Offset(size.width / 2, size.height / 2),
                ),
                radius = radius,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x44FFFFFF), Color(0x0AFFFFFF), Color(0xE6101014)),
                    center = Offset(size.width * 0.34f, size.height * 0.27f),
                    radius = size.width * 0.8f,
                ),
                radius = radius,
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.18f),
                radius = radius - 2.dp.toPx(),
                style = Stroke(
                    width = 1.dp.toPx(),
                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                        floatArrayOf(2.dp.toPx(), 6.dp.toPx()),
                        0f,
                    ),
                ),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.12f),
                radius = radius - 15.dp.toPx(),
                style = Stroke(width = 1.dp.toPx()),
            )
            drawCircle(
                color = AnnualAmber,
                radius = 3.dp.toPx(),
                center = Offset(size.width / 2f, 5.dp.toPx()),
            )
        }
        Column(
            modifier = Modifier.padding(horizontal = if (diameter >= 270.dp) 34.dp else 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = tr("里程志 · %d", "MileNote · %d", data.year),
                color = AnnualSub,
                fontSize = 11.5.sp,
                letterSpacing = 2.4.sp,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = title,
                color = Color.Unspecified,
                fontSize = titleSize,
                fontWeight = FontWeight.SemiBold,
                lineHeight = titleSize * 1.14f,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(brush = AnnualMetalBrush),
            )
            Spacer(Modifier.height(7.dp))
            Box(
                Modifier
                    .width(32.dp)
                    .height(1.dp)
                    .background(AnnualAmber),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "${Format.fmt(data.totalKm)} ${Units.distanceUnit}",
                color = AnnualSub,
                fontSize = 12.5.sp,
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
    dark: Boolean,
    privacy: Boolean,
    onSkin: (Boolean) -> Unit,
    onPrivacy: (Boolean) -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
) {
    val largeFont = LocalDensity.current.fontScale >= 1.5f
    val shape = RoundedCornerShape(24.dp)
    val previewWidth = 224.dp
    AnnualScrollPage(active = active) {
        Reveal(active = active, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth()) {
                if (largeFont) {
                    Column(Modifier.fillMaxWidth()) {
                        Text(
                            text = tr("年度手账留念", "Annual journal keepsake"),
                            color = AnnualDim,
                            fontSize = 11.5.sp,
                            letterSpacing = 1.6.sp,
                        )
                        Spacer(Modifier.height(8.dp))
                        SkinToggle(dark = dark, onSkin = onSkin)
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = tr("年度手账留念", "Annual journal keepsake"),
                            color = AnnualDim,
                            fontSize = 11.5.sp,
                            letterSpacing = 1.6.sp,
                            modifier = Modifier.weight(1f),
                        )
                        SkinToggle(dark = dark, onSkin = onSkin)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    if (preview != null) {
                        Image(
                            bitmap = preview,
                            contentDescription = tr("年度手账预览", "Annual journal preview"),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(previewWidth)
                                .aspectRatio(9f / 16f)
                                .clip(shape)
                                .border(1.dp, Color.White.copy(alpha = 0.12f), shape),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .width(previewWidth)
                                .aspectRatio(9f / 16f)
                                .clip(shape)
                                .background(Color(0xFF131316))
                                .border(1.dp, Color.White.copy(alpha = 0.1f), shape),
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
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.White.copy(alpha = 0.03f))
                        .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(18.dp))
                        .clickable { onPrivacy(!privacy) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = tr("分享前隐藏车牌与花销金额", "Hide plate and spending before sharing"),
                        color = Color(0xFFCFCFD5),
                        fontSize = 13.sp,
                        lineHeight = 16.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (privacy) "**" else tr("显示", "Shown"),
                        color = if (privacy) AnnualAmber else AnnualDim,
                        fontSize = 12.sp,
                    )
                }
                Spacer(Modifier.height(9.dp))
                if (largeFont) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PosterButton(
                            text = tr("保存高清年度手账图片", "Save HD journal image"),
                            primary = true,
                            onClick = onSave,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        PosterButton(
                            text = tr("分享手账图片", "Share journal image"),
                            primary = false,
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
                            text = tr("保存高清年度手账图片", "Save HD journal image"),
                            primary = true,
                            onClick = onSave,
                            modifier = Modifier.weight(1f),
                        )
                        PosterButton(
                            text = tr("分享手账图片", "Share journal image"),
                            primary = false,
                            onClick = onShare,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = tr(
                        "1080 × 1920 · 在本机生成，不上传",
                        "1080 × 1920 · generated on this device, never uploaded",
                    ),
                    color = AnnualFaint,
                    fontSize = 11.sp,
                )
            }
        }
    }
}

@Composable
private fun SkinToggle(dark: Boolean, onSkin: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.5f))
            .border(1.dp, Color.White.copy(alpha = 0.1f), CircleShape)
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        SkinOption(
            text = tr("曜石黑", "Obsidian"),
            selected = dark,
            onClick = { onSkin(true) },
        )
        SkinOption(
            text = tr("暖纸白", "Warm paper"),
            selected = !dark,
            onClick = { onSkin(false) },
        )
    }
}

@Composable
private fun SkinOption(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(if (selected) AnnualInk else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (selected) AnnualBg else AnnualSub,
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
private fun PosterButton(
    text: String,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .heightIn(min = 50.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (primary) AnnualInk else Color.White.copy(alpha = 0.05f))
            .border(
                1.dp,
                if (primary) AnnualInk else Color.White.copy(alpha = 0.14f),
                RoundedCornerShape(18.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (primary) AnnualBg else AnnualInk,
            fontSize = 13.sp,
            fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Normal,
            textAlign = TextAlign.Center,
            lineHeight = 15.sp,
        )
    }
}
