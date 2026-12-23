package com.milenote.android.ui.screens.annual

import com.milenote.android.domain.calc.AnnualBadgeKind
import com.milenote.android.domain.calc.AnnualEnergy
import com.milenote.android.domain.calc.AnnualReviewData
import com.milenote.android.domain.calc.AnnualReviewPage
import com.milenote.android.domain.calc.Dates
import com.milenote.android.domain.calc.AnnualEnergyTotals
import com.milenote.android.domain.format.Format
import com.milenote.android.domain.model.EnergyProfile
import com.milenote.android.i18n.DataLabels
import com.milenote.android.i18n.I18n
import com.milenote.android.i18n.Units
import com.milenote.android.i18n.tr
import com.milenote.android.ui.Today
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/** 年度回顾里所有用户可见文案的统一出口（中英双语）。 */
internal fun annualKindLabel(profile: EnergyProfile): String = when (profile) {
    EnergyProfile.FUEL_ONLY -> tr("燃油车", "Petrol")
    EnergyProfile.ELECTRIC_ONLY -> tr("纯电车", "Electric")
    EnergyProfile.DUAL -> tr("插混 / 增程", "Plug-in hybrid")
}

internal fun annualPageTitle(page: AnnualReviewPage): String = when (page) {
    AnnualReviewPage.COVER -> tr("序章 · 启程", "Prologue · Departure")
    AnnualReviewPage.MILEAGE -> tr("里程 · 刻度", "Mileage · Scale")
    AnnualReviewPage.ENERGY -> tr("能耗 · 液位", "Energy · Gauge")
    AnnualReviewPage.SPEND -> tr("账单 · 节律", "Spending · Rhythm")
    AnnualReviewPage.CARE -> tr("照料 · 票据", "Care · Stub")
    AnnualReviewPage.PERSONA -> tr("印记 · 徽章", "Imprint · Medal")
    AnnualReviewPage.POSTER -> tr("手账 · 留念", "Journal · Keepsake")
}

/**
 * 序章开场句：只说这本书自己的首尾两笔和有记录的月份数。
 * 当前年用「今年」，回看往年用「{year} 年」，避免「今年」在旧年份里说不过去。
 */
internal fun annualReviewOpening(data: AnnualReviewData, currentYear: Int): String {
    val first = annualDateMonthDay(data.firstDate)
    val last = annualDateMonthDay(data.lastDate)
    val months = data.monthsWithData
    val isCurrentYear = data.year == currentYear
    if (first.isBlank() || last.isBlank()) {
        return if (isCurrentYear) {
            tr("今年一共记录了 %d 个月。", "You kept records in %d months this year.", months)
        } else {
            // 英文占位符顺序必须和中文参数顺序一致：先 year 再 months。
            tr("%d 年一共记录了 %d 个月。", "%d was the year you kept records in %d months.", data.year, months)
        }
    }
    return if (isCurrentYear) {
        tr(
            "从 %s的第一笔，到 %s的最后一笔，今年一共记录了 %d 个月。",
            "From your first entry on %s to your last on %s, you kept records in %d months this year.",
            first,
            last,
            months,
        )
    } else {
        tr(
            "从 %s的第一笔，到 %s的最后一笔，%d 年一共记录了 %d 个月。",
            "From your first entry on %s to your last on %s, %d was the year you kept records in %d months.",
            first,
            last,
            data.year,
            months,
        )
    }
}

/**
 * 年份的中文逐位写法（2026 → 二零二六），只给「年度纪念 / 手账」标题这类装饰性文案用。
 * 海报标题里的年份必须来自 data.year，不能写死成某一年。
 */
internal fun annualYearInChinese(year: Int): String =
    year.toString().map { digit -> "零一二三四五六七八九"[digit - '0'] }.joinToString("")

/**
 * 里程页 / 手账上的「一共跑了」标签：当前年用「今年」，回看往年带年份，
 * 免得 2025 年的回顾在标题里仍说「今年」。
 */
internal fun annualDistanceYearLabel(year: Int): String =
    if (year == Today.current.year) {
        tr("今年一共跑了", "Kilometres travelled this year")
    } else {
        tr("%d 年一共跑了", "Kilometres travelled in %d", year)
    }

internal fun annualBadgeTitle(kind: AnnualBadgeKind): String = when (kind) {
    AnnualBadgeKind.EXPLORER -> tr("远行探索者", "Long-Distance Explorer")
    AnnualBadgeKind.GOLDEN_FOOT -> tr("黄金右脚", "Golden Foot")
    AnnualBadgeKind.COMMUTER -> tr("纯电通勤达人", "Electric Commuter")
    AnnualBadgeKind.DEAL_HUNTER -> tr("精打细算老司机", "The Careful Spender")
    AnnualBadgeKind.CHRONICLER -> tr("长期主义记录官", "The Steady Chronicler")
    AnnualBadgeKind.CLUB -> tr("万公里俱乐部", "10k-km Club")
    AnnualBadgeKind.CAREFUL -> tr("养护有方", "Well Maintained")
    AnnualBadgeKind.DUAL -> tr("油电双全", "Best of Both")
    AnnualBadgeKind.LEAN -> tr("低耗通勤", "Low-Energy Commuter")
    AnnualBadgeKind.REGULAR -> tr("常客补能", "Regular Stop")
    AnnualBadgeKind.FRESH -> tr("崭新启程", "Fresh Start")
    AnnualBadgeKind.FIRST_TRIP -> tr("第一笔足迹", "First Footprint")
    AnnualBadgeKind.ROOKIE -> tr("新手上路", "New on the Road")
}

internal fun annualPersonaQuote(kind: AnnualBadgeKind): String = when (kind) {
    AnnualBadgeKind.EXPLORER -> tr("路有多远，\n就把它记多远。", "However far the road runs, you kept the measure.")
    AnnualBadgeKind.COMMUTER -> tr(
        "城里安静用电，远行随时出发，\n两边都不将就。",
        "Quiet electric miles in town, ready for the long road any time.",
    )
    AnnualBadgeKind.GOLDEN_FOOT -> tr("脚感很稳，\n每一滴油都算数。", "A steady right foot — every drop of fuel counts.")
    AnnualBadgeKind.DEAL_HUNTER -> tr("该省的地方省，\n该走的路不省。", "Spend less where it counts, but never on the road ahead.")
    AnnualBadgeKind.CHRONICLER -> tr(
        "把每一次出发，\n都安安静静地记下来。",
        "Every departure is quietly written down.",
    )
    AnnualBadgeKind.FRESH -> tr("路还长，\n故事才写了个开头。", "The road is long; the story has only just begun.")
    AnnualBadgeKind.CLUB -> tr("一万公里，\n都是一脚一脚攒下来的。", "Ten thousand kilometres, one journey at a time.")
    AnnualBadgeKind.LEAN -> tr("每一度电，\n都走在该走的路上。", "Every kilowatt-hour went exactly where it should.")
    AnnualBadgeKind.DUAL -> tr("城里用电，远行用油，\n两种节奏都从容。", "Electric in town, fuel on the open road — two paces, both easy.")
    AnnualBadgeKind.REGULAR -> tr("常去的地方，\n总有熟悉的一盏灯。", "The places you return to always leave a light on.")
    AnnualBadgeKind.CAREFUL -> tr("先把它照顾好，\n再放心出发。", "Look after the car first; the road can wait.")
    AnnualBadgeKind.FIRST_TRIP -> tr("故事，\n是从第一笔开始的。", "Every story starts with a single first entry.")
    AnnualBadgeKind.ROOKIE -> tr("路还长，\n这些记录只是开始。", "The road is long; these records are only the beginning.")
}

/** 徽章下方的事实句：只说数据，不写门槛、也不写「达到 XX 线」。 */
internal fun annualBadgeEvidence(kind: AnnualBadgeKind, data: AnnualReviewData): String {
    val km = Format.fmt(data.totalKm)
    return when (kind) {
        AnnualBadgeKind.EXPLORER -> tr("跑了 %s 公里", "You drove %s km", km)
        AnnualBadgeKind.GOLDEN_FOOT -> tr(
            "平均油耗 %s",
            "Average fuel use %s",
            annualRate(data.energy.fuel, electric = false),
        )
        AnnualBadgeKind.COMMUTER -> tr(
            "充电 %d 次、加油 %d 次",
            "%d charges · %d fill-ups",
            data.energy.electric?.count ?: 0,
            data.energy.fuel?.count ?: 0,
        )
        AnnualBadgeKind.DEAL_HUNTER -> tr(
            "优惠合计 %s%s",
            "Discounts total %s%s",
            Units.currencySymbol,
            Format.money(data.discountTotal),
        )
        AnnualBadgeKind.CHRONICLER -> tr(
            "%d 个月都有记录",
            "Records in %d months",
            data.monthsWithData,
        )
        AnnualBadgeKind.CLUB -> tr("行驶 %s 公里", "You drove %s km", km)
        AnnualBadgeKind.CAREFUL -> tr("%d 次养护", "%d care visits", data.care?.visits ?: 0)
        AnnualBadgeKind.DUAL -> tr(
            "加油 %d 次、充电 %d 次",
            "Fuel %d times · Charged %d times",
            data.energy.fuel?.count ?: 0,
            data.energy.electric?.count ?: 0,
        )
        AnnualBadgeKind.LEAN -> tr(
            "纯电平均电耗 %s",
            "Average electricity use %s",
            annualRate(data.energy.electric, electric = true),
        )
        AnnualBadgeKind.REGULAR -> tr(
            "「%s」到访 %d 次",
            "%s · %d visits",
            data.topLocation?.name.orEmpty(),
            data.topLocation?.visits ?: 0,
        )
        AnnualBadgeKind.FRESH -> tr("记了 %d 笔", "%d entries", data.recordCount)
        AnnualBadgeKind.FIRST_TRIP -> tr(
            "第一笔在 %s",
            "First record on %s",
            annualDateMonthDay(data.firstDate),
        )
        AnnualBadgeKind.ROOKIE -> tr("%s 公里", "%s km", km)
    }
}

internal fun annualDateLong(iso: String?): String {
    val date = iso?.let { Dates.parse(it) } ?: return ""
    return if (I18n.english) {
        date.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH))
    } else {
        "${date.year} 年 ${date.monthValue} 月 ${date.dayOfMonth} 日"
    }
}

internal fun annualDateMonthDay(iso: String?): String {
    val date = iso?.let { Dates.parse(it) } ?: return ""
    return if (I18n.english) {
        date.format(DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH))
    } else {
        "${date.monthValue} 月 ${date.dayOfMonth} 日"
    }
}

internal fun annualMonthLabel(month: Int): String = if (I18n.english) {
    LocalDate.of(2026, month, 1).format(DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH))
} else {
    "${month} 月"
}

/** 柱状图下面的月份刻度：1–12 数字在两种语言与放大字号下都不会拥挤。 */
internal fun annualMonthShort(month: Int): String = "$month"

internal fun annualYoyKm(pct: Double?, inProgress: Boolean): String? {
    if (pct == null) return null
    val value = String.format(Locale.ROOT, "%.1f", kotlin.math.abs(pct))
    if (kotlin.math.abs(pct) < 0.05) {
        return if (inProgress) tr("与去年同期持平", "Same as last year to date") else tr("与去年持平", "Same as last year")
    }
    return when {
        pct > 0 -> if (inProgress) {
            tr("比去年同期多跑 %s%%", "%s%% more km than last year to date", value)
        } else {
            tr("比去年多跑 %s%%", "%s%% more km than last year", value)
        }
        else -> if (inProgress) {
            tr("比去年同期少跑 %s%%", "%s%% fewer km than last year to date", value)
        } else {
            tr("比去年少跑 %s%%", "%s%% fewer km than last year", value)
        }
    }
}

/**
 * 第二页的里程类比：一整年只取一条，按年里程落入的路线区间决定。
 *
 * 所有基准距离都是公开可核对的近似值（上海—北京约 1,200 km、成都—拉萨约 2,100 km、
 * G318 全程约 5,400 km、上海—北京往返约 2,400 km、中国陆地边境线约 22,000 km、赤道约 40,075 km）。
 * 不足 100 km 不显示；倍率不出现小数点：0.85–1.15 说「刚好一圈 / 一趟」，1.35–1.65 说「一圈半 /
 * 一个半来回」，其余四舍五入取整；不足半圈 / 半趟时说「还不到…」。整句用「差不多」而不是「约等于 / 相当于」。
 */
private enum class AnnualAnalogyRoute(val baseKm: Double) {
    QINGHAI_LOOP(360.0),
    SHANGHAI_BEIJING_ONE_WAY(1_200.0),
    CHENGDU_LHASA(2_100.0),
    G318_FULL(5_400.0),
    SHANGHAI_BEIJING_ROUND_TRIP(2_400.0),
    CHINA_LAND_BORDER(22_000.0),
    EARTH_EQUATOR(40_075.0),
}

private fun analogyRouteFor(km: Double): AnnualAnalogyRoute? = when {
    km < 100.0 -> null
    km < 500.0 -> AnnualAnalogyRoute.QINGHAI_LOOP
    km < 1_600.0 -> AnnualAnalogyRoute.SHANGHAI_BEIJING_ONE_WAY
    km < 3_800.0 -> AnnualAnalogyRoute.CHENGDU_LHASA
    km < 7_500.0 -> AnnualAnalogyRoute.G318_FULL
    km < 18_000.0 -> AnnualAnalogyRoute.SHANGHAI_BEIJING_ROUND_TRIP
    km < 28_000.0 -> AnnualAnalogyRoute.CHINA_LAND_BORDER
    else -> AnnualAnalogyRoute.EARTH_EQUATOR
}

/**
 * 返回该年里程对应的唯一一句类比；里程 < 100 km 或非法值返回 null（整行隐藏）。
 */
internal fun annualDistanceAnalogy(km: Double): String? {
    if (!km.isFinite()) return null
    val route = analogyRouteFor(km) ?: return null
    val ratio = km / route.baseKm
    val half = ratio >= 1.35 && ratio <= 1.65
    val exact = ratio >= 0.85 && ratio <= 1.15
    val count = ratio.roundToInt()
    return when (route) {
        AnnualAnalogyRoute.QINGHAI_LOOP -> when {
            half -> tr("差不多绕青海湖一圈半", "About one and a half loops around Qinghai Lake")
            exact -> tr("差不多刚好绕青海湖一圈", "Almost exactly one loop around Qinghai Lake")
            count <= 0 -> tr("还不到绕青海湖一圈", "Not quite one loop around Qinghai Lake")
            count == 1 -> tr("差不多绕青海湖一圈", "About one loop around Qinghai Lake")
            else -> tr("差不多绕青海湖 %d 圈", "About %d loops around Qinghai Lake", count)
        }
        AnnualAnalogyRoute.SHANGHAI_BEIJING_ONE_WAY -> when {
            half -> tr("差不多跑了一个半上海到北京", "About one and a half Shanghai–Beijing runs")
            count <= 0 -> tr("还不到一趟上海到北京", "Not quite one Shanghai–Beijing trip")
            count == 1 -> tr("差不多从上海开到了北京", "About the drive from Shanghai to Beijing")
            else -> tr("差不多从上海开到北京 %d 趟", "About %d drives from Shanghai to Beijing", count)
        }
        AnnualAnalogyRoute.CHENGDU_LHASA -> when {
            half -> tr("差不多跑了一个半成都到拉萨", "About one and a half drives from Chengdu to Lhasa")
            count <= 0 -> tr("还不到一趟成都到拉萨", "Not quite one drive from Chengdu to Lhasa")
            count == 1 -> tr("差不多从成都开到了拉萨", "About the drive from Chengdu to Lhasa")
            else -> tr("差不多从成都开到拉萨 %d 趟", "About %d drives from Chengdu to Lhasa", count)
        }
        AnnualAnalogyRoute.G318_FULL -> when {
            half -> tr("差不多把 G318 全程走了一趟半", "About one and a half full runs of G318")
            exact -> tr("差不多刚好走完了整条 G318", "Almost exactly the whole length of G318")
            count <= 0 -> tr("还不到走完 G318 全程", "Not quite the whole length of G318")
            count == 1 -> tr("差不多走完了整条 G318", "About the whole length of G318")
            else -> tr("差不多把 G318 全程走了 %d 趟", "About %d full runs of G318", count)
        }
        AnnualAnalogyRoute.SHANGHAI_BEIJING_ROUND_TRIP -> when {
            half -> tr("差不多在上海和北京之间跑了一个半来回", "About one and a half Shanghai–Beijing round trips")
            exact -> tr("差不多刚好在上海和北京之间打了个来回", "Almost exactly one Shanghai–Beijing round trip")
            count <= 0 -> tr("还不到在上海和北京之间打个来回", "Not quite one Shanghai–Beijing round trip")
            count == 1 -> tr("差不多在上海和北京之间打了个来回", "About one Shanghai–Beijing round trip")
            else -> tr("差不多在上海和北京之间来回 %d 趟", "About %d Shanghai–Beijing round trips", count)
        }
        AnnualAnalogyRoute.CHINA_LAND_BORDER -> when {
            half -> tr("差不多沿中国陆地边境线走了一圈半", "About one and a half laps of China's land border")
            exact -> tr("差不多刚好沿中国陆地边境线走了一圈", "Almost exactly one lap of China's land border")
            count <= 0 -> tr("还不到沿中国陆地边境线走一圈", "Not quite one lap of China's land border")
            count == 1 -> tr("差不多沿中国陆地边境线走了一圈", "About one lap of China's land border")
            else -> tr("差不多沿中国陆地边境线走了 %d 圈", "About %d laps of China's land border", count)
        }
        AnnualAnalogyRoute.EARTH_EQUATOR -> when {
            half -> tr("差不多绕地球赤道一圈半", "About one and a half laps around the Earth's equator")
            exact -> tr("差不多刚好绕地球赤道一圈", "Almost exactly one lap around the Earth's equator")
            count <= 0 -> tr("还不到绕地球赤道一圈", "Not quite one lap around the Earth's equator")
            count == 1 -> tr("差不多绕地球赤道一圈", "About one lap around the Earth's equator")
            else -> tr("差不多绕地球赤道 %d 圈", "About %d laps around the Earth's equator", count)
        }
    }
}

internal fun annualYoySpend(pct: Double?, inProgress: Boolean): String? {
    if (pct == null) return null
    val value = String.format(Locale.ROOT, "%.1f", kotlin.math.abs(pct))
    if (kotlin.math.abs(pct) < 0.05) {
        return if (inProgress) tr("与去年同期持平", "Same as last year to date") else tr("与去年持平", "Same as last year")
    }
    return when {
        pct > 0 -> if (inProgress) {
            tr("比去年同期多花 %s%%", "%s%% more spent than last year to date", value)
        } else {
            tr("比去年多花 %s%%", "%s%% more spent than last year", value)
        }
        else -> if (inProgress) {
            tr("比去年同期少花 %s%%", "%s%% less spent than last year to date", value)
        } else {
            tr("比去年少花 %s%%", "%s%% less spent than last year", value)
        }
    }
}

/** 单条能量流的「满箱法 / 满电法」或估算值；没有区间时返回 null。 */
internal fun annualRateText(flow: AnnualEnergy?, electric: Boolean): String? {
    val rate = flow?.shownRate ?: return null
    val unit = if (electric) Units.energyConsumption else Units.consumption
    return "${Format.fmt(rate)} $unit"
}

/** 徽章 / 手账里用的短能耗文案，如「7.2 升/百公里」「3.7 升 + 13.2 度/百公里」。 */
internal fun annualRate(flow: AnnualEnergy?, electric: Boolean): String {
    val rate = flow?.shownRate ?: return tr("暂无区间", "No span")
    return if (electric) {
        "${annualTrimmedMoney(rate)} ${Units.energyConsumption}"
    } else {
        "${annualTrimmedMoney(rate)} ${Units.consumption}"
    }
}

/** 2 位以内小数的紧凑数字：`14.60` → `14.6`，`7.00` → `7`，`6.63` 保持 `6.63`。 */
private fun annualTrimmedMoney(value: Double): String =
    Format.money(value).trimEnd('0').trimEnd('.')

/** 手账海报的「平均能耗」值（燃油 / 纯电 / 油电双行分别处理）。 */
internal fun annualEnergySummary(energy: AnnualEnergyTotals): String {
    val fuel = energy.fuel
    val electric = energy.electric
    return when {
        fuel != null && electric != null -> {
            val fuelRate = fuel.shownRate
            val electricRate = electric.shownRate
            when {
                fuelRate != null && electricRate != null -> tr(
                    "%s 升 + %s 度",
                    "%s L + %s kWh",
                    annualTrimmedMoney(fuelRate),
                    annualTrimmedMoney(electricRate),
                )
                fuelRate != null -> tr("%s 升", "%s L", annualTrimmedMoney(fuelRate))
                electricRate != null -> tr("%s 度", "%s kWh", annualTrimmedMoney(electricRate))
                else -> tr("暂无区间", "No span")
            }
        }
        fuel != null -> annualRate(fuel, electric = false)
        electric != null -> annualRate(electric, electric = true)
        else -> tr("暂无区间", "No span")
    }
}

/** 报告 / 年度回顾入口卡里的车辆显示名（缺省为「我的爱车」）。 */
internal fun annualVehicleName(name: String?): String = DataLabels.vehicleName(name)
