package com.milenote.android.domain.calc

import com.milenote.android.domain.model.EnergyProfile
import com.milenote.android.domain.model.Ledger
import com.milenote.android.domain.model.Record
import com.milenote.android.domain.model.energyProfile
import java.time.LocalDate

/** 年度回顾的七个章节；[annualReviewPages] 会按数据决定哪些章节真的出现。 */
enum class AnnualReviewPage {
    COVER,
    MILEAGE,
    ENERGY,
    SPEND,
    CARE,
    PERSONA,
    POSTER,
}

/** 主称号（优先级从高到低，见 [annualReview]）。 */
enum class AnnualPersonaKind {
    EXPLORER,
    COMMUTER,
    GOLDEN_FOOT,
    DEAL_HUNTER,
    CHRONICLER,
    FRESH,
}

/**
 * 两枚荣誉徽章；不足两枚时由 [FIRST_TRIP] / [ROOKIE] 兜底。
 *
 * 前六个来自用户给定的年度称号规则，可作主称号之后的附加徽章；
 * 后七个是保留的数据徽章（万公里俱乐部、低耗通勤、油电双全、常客补能、养护有方与两枚兜底）。
 * 「满箱记录派」「月度满勤」已分别因用户要求 / 与长期主义记录官重复而移除。
 */
enum class AnnualBadgeKind {
    /** 用户给定：里程 ≥ 20,000 km；命中时通常是主称号。 */
    EXPLORER,
    /** 用户给定：插混且充电次数 ≥ 加油次数 × 3。 */
    COMMUTER,
    /** 用户给定：燃油满箱法油耗 ≤ 6.5 L/100km 且至少 5 个满箱区间。 */
    GOLDEN_FOOT,
    /** 用户给定：全年优惠总额 ≥ ¥300。 */
    DEAL_HUNTER,
    /** 用户给定：全年记账月份 ≥ 10；取代原「月度满勤」。 */
    CHRONICLER,
    /** 用户给定：记录较少的新车主兜底。 */
    FRESH,
    /** 保留：全年里程 ≥ 10,000 km（主称号为远行探索者时仍不重复挂）。 */
    CLUB,
    /** 保留：纯电平均电耗 ≤ 15。 */
    LEAN,
    /** 保留：当年既有加油又有充电。 */
    DUAL,
    /** 保留：最常去地点到访 ≥ 8 次。 */
    REGULAR,
    /** 保留：全年养护 ≥ 4 次。 */
    CAREFUL,
    /** 兜底：有首笔记录日期。 */
    FIRST_TRIP,
    /** 兜底：仍有空位且有记录。 */
    ROOKIE,
}

data class AnnualPersona(
    val kind: AnnualPersonaKind,
    val badges: List<AnnualBadgeKind>,
)

/** 一条能量流（燃油或电荷）的年度数字。 */
data class AnnualEnergy(
    val count: Int,
    val amount: Double,
    val cost: Double,
    val unitPrice: Double?,
    val rate: Double?,
    val estimated: Double?,
    val intervals: Int,
    val minUnitPrice: Double?,
    val maxUnitPrice: Double?,
    val discount: Double,
) {
    /** 满箱/满电法优先，没有区间时退回累计估算（界面标注「估算」）。 */
    val shownRate: Double? get() = rate ?: estimated
    val rateIsEstimate: Boolean get() = rate == null && estimated != null
}

data class AnnualEnergyTotals(
    val fuel: AnnualEnergy? = null,
    val electric: AnnualEnergy? = null,
)

data class AnnualTopExpense(
    val date: String,
    val category: String,
    val note: String,
    val amount: Double,
)

data class AnnualCare(
    val visits: Int,
    val spend: Double,
    val project: String?,
    val projectCount: Int,
    val lastDate: String?,
) {
    /** 以次数降序、项目文字升序取第一项；项目全是空白时为 null。 */
    val topProject: String? get() = project?.takeIf { it.isNotBlank() }
}

data class AnnualTopLocation(
    val name: String,
    val visits: Int,
    val lastDate: String?,
)

/**
 * 2026 年度回顾的全部数字（纯数据，不含展示文案）。
 *
 * 所有合计沿用 [report] 的年报口径：支出 = [costOf]；里程 = 区间末读数 − 区间前最大读数；
 * 满箱 / 满电法区间来自 [stats]。没有的数据一律为 null，界面据此整页 / 整块隐藏。
 */
data class AnnualReviewData(
    val year: Int,
    val inProgress: Boolean,
    val name: String,
    val model: String,
    val plate: String,
    val profile: EnergyProfile,
    val companionDays: Int?,
    val firstDate: String?,
    val lastDate: String?,
    val recordCount: Int,
    val totalKm: Double?,
    val dailyKm: Double?,
    val yoyKmPercent: Double?,
    val peakMonth: Int?,
    val peakMonthKm: Double?,
    val energy: AnnualEnergyTotals,
    val totalSpend: Double,
    val yoySpendPercent: Double?,
    val monthlySpend: List<Double>,
    val monthlyCounts: List<Int>,
    val categories: List<CategoryValue>,
    val topExpense: AnnualTopExpense?,
    val care: AnnualCare?,
    val topLocation: AnnualTopLocation?,
    val persona: AnnualPersona,
    val monthsWithData: Int,
    val discountTotal: Double,
) {
    /** 每公里能源费（油 + 电，按全年里程实算）；没有里程或不花钱时为 null。 */
    val energyCostPerKm: Double?
        get() {
            val km = totalKm?.takeIf { it > 0.0 } ?: return null
            val cost = (energy.fuel?.cost ?: 0.0) + (energy.electric?.cost ?: 0.0)
            return if (cost > 0.0) cost / km else null
        }
}

/**
 * 按数据生成某一年的年度回顾。整年没有任何记录时返回 null（界面走空态，不编造页面）。
 */
fun annualReview(
    ledger: Ledger,
    year: Int,
    today: LocalDate = Dates.today(),
): AnnualReviewData? {
    val period = ReportPeriod(ReportKind.YEAR, year, 1)
    val data = report(ledger, period, today)
    if (!data.hasData) return null

    val profile = ledger.energyProfile
    val fuel = annualEnergy(data.records, data.fuel, electric = false)
    val electric = annualEnergy(data.records, data.electric, electric = true)

    val totalKm = data.distance?.takeIf { it > 0.0 }
    val monthly = monthlyDistances(ledger, data, year)
    val peakIndex = monthly.indices.maxByOrNull { monthly[it] }?.takeIf { monthly[it] > 0.0 }

    val careRecords = data.records.filter {
        Categories.normalize(it.category) in CARE_CATEGORIES
    }
    val care = if (careRecords.isEmpty()) {
        null
    } else {
        val projectCounts = careRecords
            .flatMap { splitProjects(it.projects) }
            .groupingBy { it }
            .eachCount()
        val top = projectCounts.entries.minWithOrNull(
            compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key },
        )
        AnnualCare(
            visits = careRecords.size,
            spend = careRecords.sumOf { costOf(it, ledger) },
            project = top?.key,
            projectCount = top?.value ?: 0,
            lastDate = careRecords.maxOfOrNull { it.date },
        )
    }

    val locationCounts = data.records
        .mapNotNull { r -> r.location?.trim()?.takeIf { it.isNotEmpty() }?.let { it to r.date } }
        .groupBy({ it.first }, { it.second })
    val topLocation = locationCounts.entries
        .map { (name, dates) -> AnnualTopLocation(name, dates.size, dates.maxOrNull()) }
        .sortedWith(
            compareByDescending<AnnualTopLocation> { it.visits }
                .thenByDescending { it.lastDate ?: "" }
                .thenBy { it.name },
        )
        .firstOrNull()

    val topExpense = data.highlights.topExpense?.let { record ->
        AnnualTopExpense(
            date = record.date,
            category = Categories.normalize(record.category),
            note = record.note.trim(),
            amount = costOf(record, ledger),
        )
    }

    val monthsWithData = data.monthsWithData
    val discountTotal = (fuel?.discount ?: 0.0) + (electric?.discount ?: 0.0)
    val persona = personaFor(
        profile = profile,
        totalKm = totalKm,
        monthsWithData = monthsWithData,
        firstDate = data.records.minOfOrNull { it.date },
        recordCount = data.recordCount,
        fuelCount = fuel?.count ?: 0,
        electricCount = electric?.count ?: 0,
        fuelIntervals = fuel?.intervals ?: 0,
        fuelRate = fuel?.shownRate,
        electricRate = electric?.shownRate,
        discountTotal = discountTotal,
        topLocationVisits = topLocation?.visits ?: 0,
        careVisits = care?.visits ?: 0,
    )

    val asOf = if (year == today.year) today else LocalDate.of(year, 12, 31)
    val companionDays = Companion.days(ledger.vehicle.companionDate, asOf)

    return AnnualReviewData(
        year = year,
        inProgress = data.inProgress,
        name = ledger.vehicle.name,
        model = ledger.vehicle.model,
        plate = ledger.vehicle.plate,
        profile = profile,
        companionDays = companionDays,
        firstDate = data.records.minOfOrNull { it.date },
        lastDate = data.records.maxOfOrNull { it.date },
        recordCount = data.recordCount,
        totalKm = totalKm,
        dailyKm = totalKm?.let { data.distance / data.days },
        yoyKmPercent = data.metrics.distance.yearOverYear?.percent,
        peakMonth = peakIndex?.plus(1),
        peakMonthKm = peakIndex?.let { monthly[it] },
        energy = AnnualEnergyTotals(fuel = fuel, electric = electric),
        totalSpend = data.total,
        yoySpendPercent = data.totalDelta?.percent,
        monthlySpend = data.monthlyTrend.map { it.total }.takeIf { it.size == 12 }.orEmpty(),
        monthlyCounts = monthCounts(data.records),
        categories = data.categories.filter { it.value > 0.0 },
        topExpense = topExpense,
        care = care,
        topLocation = topLocation,
        persona = persona,
        monthsWithData = monthsWithData,
        discountTotal = discountTotal,
    )
}

/** 7 页按数据裁剪；封面 / 印记 / 手账永远存在（前提是整年有记录）。 */
fun annualReviewPages(data: AnnualReviewData): List<AnnualReviewPage> = buildList {
    add(AnnualReviewPage.COVER)
    if (data.totalKm != null) add(AnnualReviewPage.MILEAGE)
    if (data.energy.fuel != null || data.energy.electric != null) add(AnnualReviewPage.ENERGY)
    if (data.recordCount > 0 || data.totalSpend > 0.0) add(AnnualReviewPage.SPEND)
    if (data.care != null || data.topLocation != null) add(AnnualReviewPage.CARE)
    add(AnnualReviewPage.PERSONA)
    add(AnnualReviewPage.POSTER)
}

/** 保养 / 维修 / 美容三类记录都算「照料」；旧名「维修保养」归一到「保养」。 */
private val CARE_CATEGORIES = setOf("保养", "维修", "汽车美容")

/**
 * 主称号按固定优先级命中；两枚徽章从数据候选里取，避免与主称号重复。
 * 候选不足时补 [AnnualBadgeKind.FIRST_TRIP] / [AnnualBadgeKind.ROOKIE]，让每辆车都有两枚。
 */
private fun personaFor(
    profile: EnergyProfile,
    totalKm: Double?,
    monthsWithData: Int,
    firstDate: String?,
    recordCount: Int,
    fuelCount: Int,
    electricCount: Int,
    fuelIntervals: Int,
    fuelRate: Double?,
    electricRate: Double?,
    discountTotal: Double,
    topLocationVisits: Int,
    careVisits: Int,
): AnnualPersona {
    // 用户给定的六条称号规则（主称号与附加徽章共用，不再另造同义标签）。
    val explorer = (totalKm ?: 0.0) >= 20_000.0
    val commuter = profile == EnergyProfile.DUAL && electricCount > 0 && electricCount >= fuelCount * 3
    val goldenFoot = fuelRate != null && fuelRate <= 6.5 && fuelIntervals >= 5
    val dealHunter = discountTotal >= 300.0
    val chronicler = monthsWithData >= 10
    val title = when {
        explorer -> AnnualPersonaKind.EXPLORER
        commuter -> AnnualPersonaKind.COMMUTER
        goldenFoot -> AnnualPersonaKind.GOLDEN_FOOT
        dealHunter -> AnnualPersonaKind.DEAL_HUNTER
        chronicler -> AnnualPersonaKind.CHRONICLER
        else -> AnnualPersonaKind.FRESH
    }
    // 同一个名声不在主称号和徽章里出现两次；数据徽章仍保留原有避重。
    val titleBadge = when (title) {
        AnnualPersonaKind.EXPLORER -> AnnualBadgeKind.EXPLORER
        AnnualPersonaKind.COMMUTER -> AnnualBadgeKind.COMMUTER
        AnnualPersonaKind.GOLDEN_FOOT -> AnnualBadgeKind.GOLDEN_FOOT
        AnnualPersonaKind.DEAL_HUNTER -> AnnualBadgeKind.DEAL_HUNTER
        AnnualPersonaKind.CHRONICLER -> AnnualBadgeKind.CHRONICLER
        AnnualPersonaKind.FRESH -> AnnualBadgeKind.FRESH
    }
    val legacyExclusion = when (title) {
        AnnualPersonaKind.EXPLORER -> AnnualBadgeKind.CLUB
        AnnualPersonaKind.COMMUTER -> AnnualBadgeKind.DUAL
        else -> null
    }
    // 用户给的荣誉优先：先取除主称号外的其他命中项（按给定顺序）。
    val userHonors = buildList {
        if (explorer) add(AnnualBadgeKind.EXPLORER)
        if (commuter) add(AnnualBadgeKind.COMMUTER)
        if (goldenFoot) add(AnnualBadgeKind.GOLDEN_FOOT)
        if (dealHunter) add(AnnualBadgeKind.DEAL_HUNTER)
        if (chronicler) add(AnnualBadgeKind.CHRONICLER)
        if (title == AnnualPersonaKind.FRESH) add(AnnualBadgeKind.FRESH)
    }
    // 再补保留的数据徽章：万公里俱乐部 / 低耗通勤 / 油电双全 / 常客补能 / 养护有方。
    val dataBadges = buildList {
        if ((totalKm ?: 0.0) >= 10_000.0) add(AnnualBadgeKind.CLUB)
        if (electricRate != null && electricRate <= 15.0) add(AnnualBadgeKind.LEAN)
        if (fuelCount > 0 && electricCount > 0) add(AnnualBadgeKind.DUAL)
        if (topLocationVisits >= 8) add(AnnualBadgeKind.REGULAR)
        if (careVisits >= 4) add(AnnualBadgeKind.CAREFUL)
    }
    val badges = (userHonors + dataBadges)
        .filter { it != titleBadge && it != legacyExclusion }
        .take(2)
        .toMutableList()
    if (badges.size < 2 && firstDate != null) badges.add(AnnualBadgeKind.FIRST_TRIP)
    if (badges.size < 2 && recordCount > 0) badges.add(AnnualBadgeKind.ROOKIE)
    return AnnualPersona(kind = title, badges = badges.take(2))
}

private fun annualEnergy(
    records: List<Record>,
    line: ReportEnergyLine?,
    electric: Boolean,
): AnnualEnergy? {
    if (line == null) return null
    val amountOf: (Record) -> Double? = if (electric) { r -> r.kwh } else { r -> r.liters }
    val counted = records.filter {
        Categories.isEnergy(it.category) && it.kind != "manual" && (amountOf(it) ?: 0.0) > 0.0
    }
    val prices = counted.mapNotNull { record ->
        record.unitPrice?.takeIf { it > 0.0 }
            ?: amountOf(record)?.let { volume -> record.amount / volume }.takeIf { it != null && it > 0.0 }
    }
    return AnnualEnergy(
        count = line.count,
        amount = line.amount,
        cost = line.cost,
        unitPrice = line.unitPrice,
        rate = line.rate,
        estimated = line.estimated,
        intervals = line.intervals,
        minUnitPrice = prices.minOrNull(),
        maxUnitPrice = prices.maxOrNull(),
        discount = counted.sumOf { it.discount ?: 0.0 },
    )
}

/** 按账本的月度读数口径推「最忙的月份」；与年报总里程同一基线，纵向不重复算。 */
private fun monthlyDistances(ledger: Ledger, data: ReportData, year: Int): List<Double> {
    val readingsByMonth = mutableMapOf<Int, Double>()
    data.records.forEach { record ->
        val odo = record.odometer ?: return@forEach
        val date = Dates.parse(record.date) ?: return@forEach
        if (date.year != year) return@forEach
        readingsByMonth[date.monthValue] = maxOf(readingsByMonth[date.monthValue] ?: odo, odo)
    }
    if (readingsByMonth.isEmpty()) return emptyList()
    val before = ledger.records
        .filter { it.odometer != null && it.date < Dates.iso(LocalDate.of(year, 1, 1)) }
        .maxOfOrNull { it.odometer!! }
    var previous = before ?: readingsByMonth.values.min()
    val result = MutableList(12) { 0.0 }
    for (month in 1..12) {
        val maxInMonth = readingsByMonth[month] ?: continue
        result[month - 1] = (maxInMonth - previous).coerceAtLeast(0.0)
        if (maxInMonth > previous) previous = maxInMonth
    }
    return result
}

private fun monthCounts(records: List<Record>): List<Int> {
    val counts = IntArray(12)
    records.forEach { record ->
        val date = Dates.parse(record.date) ?: return@forEach
        if (date.monthValue in 1..12) counts[date.monthValue - 1] += 1
    }
    return counts.toList()
}
