package com.milenote.android.ui.screens.annual

import com.milenote.android.domain.calc.AnnualBadgeKind
import com.milenote.android.domain.calc.AnnualEnergyTotals
import com.milenote.android.domain.calc.AnnualPersona
import com.milenote.android.domain.calc.AnnualReviewData
import com.milenote.android.domain.model.EnergyProfile
import com.milenote.android.i18n.I18n
import com.milenote.android.ui.Today
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** 年度回顾文案的年份口径：往年回顾不得把年份 / 月数写反或继续写「今年 / 2026」。 */
class AnnualReviewCopyTest {
    @Before
    fun setUp() = I18n.applyEnglish(false)

    @After
    fun tearDown() = I18n.applyEnglish(false)

    private fun review(
        year: Int,
        months: Int,
        firstDate: String? = "2025-03-05",
        lastDate: String? = "2025-11-20",
    ) = AnnualReviewData(
        year = year,
        inProgress = false,
        name = "",
        model = "",
        plate = "",
        profile = EnergyProfile.FUEL_ONLY,
        companionDays = null,
        firstDate = firstDate,
        lastDate = lastDate,
        recordCount = 10,
        totalKm = null,
        dailyKm = null,
        yoyKmPercent = null,
        peakMonth = null,
        peakMonthKm = null,
        energy = AnnualEnergyTotals(),
        totalSpend = 0.0,
        yoySpendPercent = null,
        monthlySpend = emptyList(),
        monthlyCounts = List(12) { 0 },
        categories = emptyList(),
        topExpense = null,
        care = null,
        topLocation = null,
        persona = AnnualPersona(
            kind = AnnualBadgeKind.FRESH,
            badges = listOf(AnnualBadgeKind.FIRST_TRIP, AnnualBadgeKind.ROOKIE),
        ),
        monthsWithData = months,
        discountTotal = 0.0,
    )

    @Test
    fun `chinese opening of a past year uses its own year and months`() {
        val data = review(year = 2025, months = 8)
        assertEquals(
            "从 3 月 5 日的第一笔，到 11 月 20 日的最后一笔，2025 年一共记录了 8 个月。",
            annualReviewOpening(data, currentYear = 2026),
        )
    }

    @Test
    fun `english opening of a past year does not swap year and months`() {
        I18n.applyEnglish(true)
        val data = review(year = 2025, months = 8)
        assertEquals(
            "From your first entry on Mar 5 to your last on Nov 20, " +
                "2025 was the year you kept records in 8 months.",
            annualReviewOpening(data, currentYear = 2026),
        )
    }

    @Test
    fun `english opening without dates keeps the year and months order`() {
        I18n.applyEnglish(true)
        val data = review(year = 2025, months = 8, firstDate = null, lastDate = null)
        assertEquals(
            "2025 was the year you kept records in 8 months.",
            annualReviewOpening(data, currentYear = 2026),
        )
    }

    @Test
    fun `current year opening still says this year`() {
        val data = review(year = 2026, months = 8, firstDate = "2026-03-05", lastDate = "2026-11-20")
        assertEquals(
            "从 3 月 5 日的第一笔，到 11 月 20 日的最后一笔，今年一共记录了 8 个月。",
            annualReviewOpening(data, currentYear = 2026),
        )
        I18n.applyEnglish(true)
        assertEquals(
            "From your first entry on Mar 5 to your last on Nov 20, " +
                "you kept records in 8 months this year.",
            annualReviewOpening(data, currentYear = 2026),
        )
    }

    @Test
    fun `year in chinese follows the data year`() {
        assertEquals("二零二五", annualYearInChinese(2025))
        assertEquals("二零二六", annualYearInChinese(2026))
        assertEquals("二零二七", annualYearInChinese(2027))
    }

    @Test
    fun `distance label says this year only for the current year`() {
        val current = Today.current.year
        assertEquals("今年一共跑了", annualDistanceYearLabel(current))
        assertEquals("${current - 1} 年一共跑了", annualDistanceYearLabel(current - 1))

        I18n.applyEnglish(true)
        assertEquals("Kilometres travelled this year", annualDistanceYearLabel(current))
        assertEquals("Kilometres travelled in ${current - 1}", annualDistanceYearLabel(current - 1))
    }
}
