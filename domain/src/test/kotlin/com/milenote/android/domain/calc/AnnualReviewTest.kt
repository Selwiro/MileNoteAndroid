package com.milenote.android.domain.calc

import com.milenote.android.domain.d
import com.milenote.android.domain.fuelRecord
import com.milenote.android.domain.model.Record
import com.milenote.android.domain.testLedger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnnualReviewTest {
    private val today = d("2026-12-21")

    private fun plain(
        date: String,
        category: String,
        amount: Double,
        odometer: Double? = null,
    ) = Record(
        id = "$date-$category-$amount",
        date = date,
        category = category,
        amount = amount,
        odometer = odometer,
    )

    @Test
    fun `empty year is null and no pages are fabricated`() {
        assertNull(annualReview(testLedger(), 2026, today))
    }

    @Test
    fun `annual review exposes first and last record dates with distinct months`() {
        val ledger = testLedger(
            listOf(
                plain("2026-03-05", "停车费", 10.0),
                plain("2026-11-20", "停车费", 10.0),
                plain("2026-06-01", "停车费", 10.0),
            ),
        )
        val data = annualReview(ledger, 2026, today)!!
        assertEquals("2026-03-05", data.firstDate)
        assertEquals("2026-11-20", data.lastDate)
        assertEquals(3, data.monthsWithData)
    }

    @Test
    fun `pages hide missing mileage energy care and location`() {
        val ledger = testLedger(
            listOf(
                plain("2026-03-02", "停车费", 12.0),
                plain("2026-08-04", "保险", 2200.0),
            ),
        )
        val data = annualReview(ledger, 2026, today)!!
        assertEquals(
            listOf(
                AnnualReviewPage.COVER,
                AnnualReviewPage.SPEND,
                AnnualReviewPage.PERSONA,
                AnnualReviewPage.POSTER,
            ),
            annualReviewPages(data),
        )
        assertNull(data.totalKm)
        assertNull(data.energy.fuel)
        assertNull(data.care)
        assertNull(data.topLocation)
        assertEquals(2212.0, data.totalSpend, 0.001)
        assertEquals(1, data.monthlyCounts[2])
        assertEquals(1, data.monthlyCounts[7])
    }

    @Test
    fun `mileage uses odometer baseline and finds the busiest month`() {
        val ledger = testLedger(
            listOf(
                fuelRecord("2026-01-02", 1000.0, 40.0, amount = 300.0),
                fuelRecord("2026-02-02", 1500.0, 40.0, amount = 300.0),
                fuelRecord("2026-03-02", 2600.0, 40.0, amount = 300.0),
            ),
        )
        val data = annualReview(ledger, 2026, today)!!
        assertEquals(1600.0, data.totalKm!!, 0.001)
        assertEquals(3, data.peakMonth)
        assertEquals(1100.0, data.peakMonthKm!!, 0.001)
        assertEquals(1600.0 / 355.0, data.dailyKm!!, 0.001)
    }

    @Test
    fun `care rolls up visits spend project and location`() {
        val ledger = testLedger(
            listOf(
                plain("2026-03-01", "保养", 500.0).copy(projects = "机油机滤、空调滤芯"),
                plain("2026-07-01", "保养", 500.0).copy(projects = "机油机滤"),
                plain("2026-08-01", "维修", 200.0),
                plain("2026-05-01", "停车费", 10.0).copy(location = "滨江停车场"),
                plain("2026-06-01", "油费", 300.0).copy(location = "城西加油站"),
                plain("2026-07-02", "油费", 300.0).copy(location = "城西加油站"),
            ),
        )
        val data = annualReview(ledger, 2026, today)!!
        val care = data.care!!
        assertEquals(3, care.visits)
        assertEquals(1200.0, care.spend, 0.001)
        assertEquals("机油机滤", care.project)
        assertEquals(2, care.projectCount)
        assertEquals("2026-08-01", care.lastDate)
        assertEquals("城西加油站", data.topLocation!!.name)
        assertEquals(2, data.topLocation!!.visits)
        assertTrue(AnnualReviewPage.CARE in annualReviewPages(data))
    }

    @Test
    fun `energy keeps full tank intervals and discount`() {
        val ledger = testLedger(
            listOf(
                fuelRecord("2026-01-02", 1000.0, 40.0, amount = 320.0).copy(discount = 20.0),
                fuelRecord("2026-02-02", 1520.0, 35.0, amount = 280.0).copy(discount = 15.0),
                fuelRecord("2026-03-02", 2040.0, 36.0, amount = 300.0).copy(discount = 10.0),
            ),
        )
        val fuel = annualReview(ledger, 2026, today)!!.energy.fuel!!
        assertEquals(3, fuel.count)
        assertEquals(111.0, fuel.amount, 0.001)
        assertEquals(900.0, fuel.cost, 0.001)
        assertEquals(2, fuel.intervals)
        assertNotNull(fuel.rate)
        assertFalse(fuel.rateIsEstimate)
        assertEquals(45.0, fuel.discount, 0.001)
        assertTrue(fuel.minUnitPrice!! > 0.0)
        assertTrue(fuel.maxUnitPrice!! >= fuel.minUnitPrice!!)
    }

    @Test
    fun `persona explorer takes priority and hides club badge`() {
        val ledger = testLedger(
            listOf(
                fuelRecord("2026-01-02", 1000.0, 40.0, amount = 320.0),
                fuelRecord("2026-12-02", 22000.0, 40.0, amount = 320.0),
            ),
        )
        val data = annualReview(ledger, 2026, today)!!
        assertEquals(AnnualBadgeKind.EXPLORER, data.persona.kind)
        assertFalse(AnnualBadgeKind.CLUB in data.persona.badges)
        assertEquals(2, data.persona.badges.size)
    }

    @Test
    fun `persona chronicler for a long steady year`() {
        val records = (1..12).map { month ->
            plain("2026-%02d-10".format(month), "停车费", 10.0)
        }
        val data = annualReview(testLedger(records), 2026, today)!!
        assertEquals(AnnualBadgeKind.CHRONICLER, data.persona.kind)
        assertEquals(12, data.monthsWithData)
        // 长期主义记录官已作主称号，不在徽章里重复；旧「月度满勤」已移除。
        assertFalse(AnnualBadgeKind.CHRONICLER in data.persona.badges)
        assertEquals(2, data.persona.badges.size)
    }

    @Test
    fun `user honors join the badge pool behind the main title`() {
        // 12 个月都有记录，且里程跨过 20,000：主称号远行探索者；长期主义记录官转为附加徽章。
        val records = (1..12).map { month ->
            plain("2026-%02d-10".format(month), "停车费", 10.0)
        } + listOf(
            fuelRecord("2026-01-02", 1000.0, 40.0, amount = 320.0),
            fuelRecord("2026-12-02", 22000.0, 40.0, amount = 320.0),
        )
        val data = annualReview(testLedger(records), 2026, today)!!
        assertEquals(AnnualBadgeKind.EXPLORER, data.persona.kind)
        assertTrue(AnnualBadgeKind.CHRONICLER in data.persona.badges)
        assertFalse(AnnualBadgeKind.EXPLORER in data.persona.badges)
        assertFalse(AnnualBadgeKind.CLUB in data.persona.badges)
        assertEquals(2, data.persona.badges.size)
    }

    @Test
    fun `badge rarity order is the confirmed unified list`() {
        assertEquals(
            listOf(
                AnnualBadgeKind.EXPLORER,
                AnnualBadgeKind.GOLDEN_FOOT,
                AnnualBadgeKind.COMMUTER,
                AnnualBadgeKind.DEAL_HUNTER,
                AnnualBadgeKind.CHRONICLER,
                AnnualBadgeKind.CLUB,
                AnnualBadgeKind.CAREFUL,
                AnnualBadgeKind.DUAL,
                AnnualBadgeKind.LEAN,
                AnnualBadgeKind.REGULAR,
                AnnualBadgeKind.FRESH,
                AnnualBadgeKind.FIRST_TRIP,
                AnnualBadgeKind.ROOKIE,
            ),
            annualBadgeRarityOrder,
        )
    }

    @Test
    fun `a legacy badge can be the primary when it is the rarest earned`() {
        val ledger = testLedger(
            listOf(
                fuelRecord("2026-01-02", 1000.0, 40.0, full = false, amount = 320.0),
                fuelRecord("2026-12-02", 14000.0, 40.0, full = false, amount = 320.0),
            ),
        )
        val data = annualReview(ledger, 2026, today)!!
        assertEquals(AnnualBadgeKind.CLUB, data.persona.kind)
        assertEquals(listOf(AnnualBadgeKind.FIRST_TRIP, AnnualBadgeKind.ROOKIE), data.persona.badges)
    }

    @Test
    fun `legacy club badge survives and fallback badges fill the second slot`() {
        // 里程 13,000 只够万公里俱乐部；长期主义记录官是主称号，不再以「月度满勤」重复。
        val records = (1..12).map { month ->
            plain("2026-%02d-10".format(month), "停车费", 10.0)
        } + listOf(
            fuelRecord("2026-01-02", 1000.0, 40.0, full = false, amount = 320.0),
            fuelRecord("2026-12-02", 14000.0, 40.0, full = false, amount = 320.0),
        )
        val data = annualReview(testLedger(records), 2026, today)!!
        assertEquals(AnnualBadgeKind.CHRONICLER, data.persona.kind)
        assertEquals(
            listOf(AnnualBadgeKind.CLUB, AnnualBadgeKind.FIRST_TRIP),
            data.persona.badges,
        )
    }
}
