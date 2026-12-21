package com.milenote.android.ui.screens.annual

import com.milenote.android.domain.calc.AnnualBadgeKind
import com.milenote.android.domain.calc.AnnualEnergy
import com.milenote.android.domain.calc.AnnualPersonaKind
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
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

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

internal fun annualPersonaTitle(kind: AnnualPersonaKind): String = when (kind) {
    AnnualPersonaKind.EXPLORER -> tr("远行探索者", "Long-Distance Explorer")
    AnnualPersonaKind.COMMUTER -> tr("纯电通勤达人", "Electric Commuter")
    AnnualPersonaKind.GOLDEN_FOOT -> tr("黄金右脚", "Golden Foot")
    AnnualPersonaKind.DEAL_HUNTER -> tr("精打细算老司机", "The Careful Spender")
    AnnualPersonaKind.CHRONICLER -> tr("长期主义记录官", "The Steady Chronicler")
    AnnualPersonaKind.FRESH -> tr("崭新启程", "Fresh Start")
}

internal fun annualPersonaQuote(kind: AnnualPersonaKind): String = when (kind) {
    AnnualPersonaKind.EXPLORER -> tr("路有多远，\n就把它记多远。", "However far the road runs, you kept the measure.")
    AnnualPersonaKind.COMMUTER -> tr(
        "城里安静用电，远行随时出发，\n两边都不将就。",
        "Quiet electric miles in town, ready for the long road any time.",
    )
    AnnualPersonaKind.GOLDEN_FOOT -> tr("脚感很稳，\n每一滴油都算数。", "A steady right foot — every drop of fuel counts.")
    AnnualPersonaKind.DEAL_HUNTER -> tr("该省的地方省，\n该走的路不省。", "Spend less where it counts, but never on the road ahead.")
    AnnualPersonaKind.CHRONICLER -> tr(
        "把每一次出发，\n都安安静静地记下来。",
        "Every departure is quietly written down.",
    )
    AnnualPersonaKind.FRESH -> tr("路还长，\n故事才写了个开头。", "The road is long; the story has only just begun.")
}

internal fun annualBadgeTitle(kind: AnnualBadgeKind): String = when (kind) {
    AnnualBadgeKind.CLUB -> tr("万公里俱乐部", "10k-km Club")
    AnnualBadgeKind.TANK -> tr("满箱记录派", "Full-Tank Tracker")
    AnnualBadgeKind.FULL_MONTHS -> tr("月度满勤", "Every Month Clocked")
    AnnualBadgeKind.LEAN -> tr("低耗通勤", "Low-Energy Commuter")
    AnnualBadgeKind.DUAL -> tr("油电双全", "Best of Both")
    AnnualBadgeKind.REGULAR -> tr("常客补能", "Regular Stop")
    AnnualBadgeKind.CAREFUL -> tr("养护有方", "Well Maintained")
    AnnualBadgeKind.FIRST_TRIP -> tr("第一笔足迹", "First Footprint")
    AnnualBadgeKind.ROOKIE -> tr("新手上路", "New on the Road")
}

internal fun annualBadgeEvidence(kind: AnnualBadgeKind, data: AnnualReviewData): String {
    val km = Format.fmt(data.totalKm)
    val year = data.year
    return when (kind) {
        AnnualBadgeKind.CLUB -> tr("全年行驶 %s 公里", "You drove %s km this year", km)
        AnnualBadgeKind.TANK -> tr(
            "%d 段满箱区间，把油耗算得明白",
            "%d full-tank spans, measured with care",
            data.energy.fuel?.intervals ?: 0,
        )
        AnnualBadgeKind.FULL_MONTHS -> tr(
            "%d 个月，每月都有记录",
            "Records in %d months",
            data.monthsWithData,
        )
        AnnualBadgeKind.LEAN -> tr(
            "平均电耗 %s",
            "Average consumption %s",
            annualRate(data.energy.electric, electric = true),
        )
        AnnualBadgeKind.DUAL -> tr(
            "加油 %d 次 + 充电 %d 次",
            "%d fuel fills + %d charges",
            data.energy.fuel?.count ?: 0,
            data.energy.electric?.count ?: 0,
        )
        AnnualBadgeKind.REGULAR -> tr(
            "「%s」全年到访 %d 次",
            "%s · %d visits this year",
            data.topLocation?.name.orEmpty(),
            data.topLocation?.visits ?: 0,
        )
        AnnualBadgeKind.CAREFUL -> tr("全年 %d 次细心养护", "%d care visits this year", data.care?.visits ?: 0)
        AnnualBadgeKind.FIRST_TRIP -> tr(
            "%d 年首笔记录在 %s",
            "First record in %d · %s",
            year,
            annualDateMonthDay(data.firstDate),
        )
        AnnualBadgeKind.ROOKIE -> if (I18n.english) {
            "%d entries · %s km · %d".format(Locale.US, data.recordCount, km, year)
        } else {
            "$year 年 · ${data.recordCount} 笔 · $km 公里"
        }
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
