package com.milenote.android.data.fuelprice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 调价方向文案归一。
 *
 * oil-price 的 `next.direction` 是现在唯一的方向来源（fanzbus 的 forecast.json 已随账号 404）；
 * 「未知」之类的非结论值必须保持未知，不能被当成「搁浅」。
 */
class FuelTrendDirectionTest {

    @Test
    fun `direction maps to the card wording`() {
        assertEquals("下调", FuelPriceRepository.trendFromDirection("预计下调"))
        assertEquals("上调", FuelPriceRepository.trendFromDirection("预计上调"))
        assertEquals("搁浅", FuelPriceRepository.trendFromDirection("可能搁浅"))
        assertEquals("搁浅", FuelPriceRepository.trendFromDirection("不作调整"))
    }

    @Test
    fun `missing, non-conclusive or placeholder directions stay unknown`() {
        assertNull(FuelPriceRepository.trendFromDirection(null))
        assertNull(FuelPriceRepository.trendFromDirection(""))
        assertNull(FuelPriceRepository.trendFromDirection("未知"))
        assertNull(FuelPriceRepository.trendFromDirection("待公布"))
    }
}
