package com.milenote.android.ui.screens.annual

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.milenote.android.domain.calc.AnnualReviewData
import com.milenote.android.domain.format.Format
import com.milenote.android.i18n.Units
import com.milenote.android.i18n.tr

/**
 * 360×640dp 的手账海报底稿；离屏按 3× 密度录制就是 1080×1920px。
 *
 * 固定内边距与字号，不读取页面字号缩放（导出图必须和设备字体设置无关）。
 * 只有「曜石黑」一套皮肤；隐私模式隐藏车牌与全年花销，里程、能耗、称号保留。
 */
@Composable
internal fun AnnualPosterCard(
    data: AnnualReviewData,
    privacy: Boolean,
    modifier: Modifier = Modifier,
) {
    val bg = Color(0xFF080B10)
    val fg = Color(0xFFF4EFE6)
    val sub = Color(0xFFA6AFB5)
    val line = Color.White.copy(alpha = 0.12f)
    val ghost = Color.White.copy(alpha = 0.055f)
    val amber = Color(0xFFE7A76C)
    val person = annualBadgeTitle(data.persona.kind)

    val name = annualVehicleName(data.name)
    val meta = buildList {
        if (data.model.isNotBlank()) add(data.model)
        if (privacy) {
            add("**")
        } else if (data.plate.isNotBlank()) {
            add(data.plate)
        }
    }.joinToString("  ·  ")

    val statLabel = TextStyle(fontSize = 9.6.sp, color = sub, letterSpacing = 0.9.sp)
    val statValue = TextStyle(
        fontSize = 15.4.sp,
        fontWeight = FontWeight.Medium,
        color = fg,
        lineHeight = 18.sp,
        fontFeatureSettings = "tnum",
    )

    Box(modifier.background(bg)) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(24.dp)
                .border(0.67.dp, line),
        )
        Text(
            text = String.format(java.util.Locale.ROOT, "%02d", data.year % 100),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 4.dp, y = 15.dp),
            maxLines = 1,
            style = TextStyle(
                fontSize = 146.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-8).sp,
                lineHeight = 146.sp,
                color = ghost,
                drawStyle = Stroke(width = 1.dp.value),
            ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 43.dp, end = 44.dp, top = 36.dp, bottom = 28.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.5.dp).background(amber, CircleShape))
                Spacer(Modifier.width(7.dp))
                Text(
                    // 标题年份跟随本次回顾的年份，回看往年 / 跨年后不能写死 2026。
                    text = tr(
                        "里程志 · %s年度纪念",
                        "MileNote · The %d yearbook",
                        annualYearInChinese(data.year),
                        data.year,
                    ),
                    color = sub,
                    fontSize = 9.6.sp,
                    letterSpacing = 1.5.sp,
                )
            }
            Spacer(Modifier.height(13.dp))
            Text(
                text = data.year.toString(),
                color = fg,
                fontSize = 61.sp,
                fontWeight = FontWeight.ExtraLight,
                letterSpacing = (-1.8).sp,
                lineHeight = 62.sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = name,
                color = fg,
                fontSize = 17.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (meta.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = meta,
                    color = sub,
                    fontSize = 10.4.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(16.dp))
            Spacer(Modifier.weight(1f))
            Box(Modifier.fillMaxWidth().height(1.dp).background(line))
            Spacer(Modifier.height(14.dp))
            Text(
                text = annualDistanceYearLabel(data.year),
                color = sub,
                fontSize = 10.4.sp,
                letterSpacing = 1.1.sp,
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = data.totalKm?.let { Format.fmt(it) } ?: "—",
                color = fg,
                fontSize = 49.sp,
                fontWeight = FontWeight.ExtraLight,
                letterSpacing = (-1.5).sp,
                lineHeight = 55.sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
            Spacer(Modifier.height(1.dp))
            Text(text = Units.distanceUnit, color = sub, fontSize = 11.2.sp)
            Spacer(Modifier.height(14.dp))
            Spacer(Modifier.weight(1f))
            Box(Modifier.fillMaxWidth().height(1.dp).background(line))
            Spacer(Modifier.height(13.dp))
            Row(Modifier.fillMaxWidth()) {
                PosterStat(
                    label = tr("相伴天数", "Days together"),
                    value = data.companionDays?.let { tr("%d 天", "%d days", it) } ?: "—",
                    labelStyle = statLabel,
                    valueStyle = statValue,
                    modifier = Modifier.weight(1f),
                )
                PosterStat(
                    label = tr("全年记账", "Entries"),
                    value = tr("%d 笔", "%d entries", data.recordCount),
                    labelStyle = statLabel,
                    valueStyle = statValue,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(11.dp))
            Row(Modifier.fillMaxWidth()) {
                PosterStat(
                    label = tr("平均能耗", "Average energy"),
                    value = annualEnergySummary(data.energy),
                    labelStyle = statLabel,
                    valueStyle = statValue,
                    modifier = Modifier.weight(1f),
                )
                PosterStat(
                    label = tr("全年花销", "Total spending"),
                    value = if (privacy) {
                        "**"
                    } else {
                        "${Format.money(data.totalSpend)} ${Units.money}"
                    },
                    labelStyle = statLabel,
                    valueStyle = statValue,
                    modifier = Modifier.weight(1f),
                )
            }
            // 余量放在印记区上方：徽章名下面不能再被一个 weight 空白撑开。
            Spacer(Modifier.weight(1f))
            Box(Modifier.fillMaxWidth().height(1.dp).background(line))
            Spacer(Modifier.height(13.dp))
            Text(
                text = tr("%d 年度印记", "%d annual imprint", data.year),
                color = amber,
                fontSize = 9.8.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.4.sp,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = person,
                color = fg,
                fontSize = 20.5.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 23.sp,
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(18.dp).height(1.2.dp).background(amber))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = posterBadgeReason(
                        annualBadgeEvidence(data.persona.kind, data),
                        accent = amber,
                    ),
                    color = Color(0xFFCDD4D9),
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = tr("里程志 · 记录每一段真实的路", "MileNote · Every mile, truly recorded"),
                color = sub,
                fontSize = 9.6.sp,
                letterSpacing = 0.4.sp,
            )
        }
    }
}

/** 海报主徽章说明：数字用琥珀色提亮，其余保留柔和的灰白正文。 */
private fun posterBadgeReason(text: String, accent: Color) = buildAnnotatedString {
    val digitRun = Regex("[0-9][0-9,]*(?:\\.[0-9]+)?")
    var cursor = 0
    digitRun.findAll(text).forEach { match ->
        if (match.range.first > cursor) append(text.substring(cursor, match.range.first))
        pushStyle(SpanStyle(color = accent, fontWeight = FontWeight.Medium, fontSize = 13.4.sp))
        append(match.value)
        pop()
        cursor = match.range.last + 1
    }
    if (cursor < text.length) append(text.substring(cursor))
}

@Composable
private fun PosterStat(
    label: String,
    value: String,
    labelStyle: TextStyle,
    valueStyle: TextStyle,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.padding(end = 8.dp)) {
        Text(text = label, style = labelStyle)
        Spacer(Modifier.height(3.dp))
        Text(
            text = value,
            style = valueStyle,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
