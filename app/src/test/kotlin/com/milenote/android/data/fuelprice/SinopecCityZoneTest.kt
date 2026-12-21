package com.milenote.android.data.fuelprice

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 中石化价区价（市级别油价，方案 A）：解析、城市→价区映射、叠加到省级价。
 * 全部纯 JVM；需要网络的只有 [SinopecCityZoneProvider] 本身（生产在 IO 线程调用）。
 */
class SinopecCityZoneTest {

    /** 真实响应裁剪：云南三价区（红河）/ 一价区（昆明），注意 98 在 AIPAO_GAS_98。 */
    private val yunnanBody = """
        {
          "data": {
            "provinceCheck": {"PROVINCE_ID": 53, "PROVINCE_NAME": "云南"},
            "area": [
              {
                "areaCheck": {"AREA_ID": 53003, "AREA_NAME": "三价区",
                              "AREA_DESC": "适用于：昭通、红河、文山、大理"},
                "areaData": {"GAS_92": 8.31, "GAS_95": 8.92, "AIPAO_GAS_98": 9.6,
                             "CHECHAI_0": 7.93, "START_DATE": "2026-12-10 00:12:00"}
              },
              {
                "areaCheck": {"AREA_ID": 53005, "AREA_NAME": "一价区", "AREA_DESC": "适用于：昆明"},
                "areaData": {"GAS_92": 8.16, "GAS_95": 8.76, "AIPAO_GAS_98": 9.44,
                             "CHECHAI_0": 7.76, "START_DATE": "2026-12-10 00:12:00"}
              }
            ],
            "provinceData": null
          }
        }
    """.trimIndent()

    @Test
    fun `parses Sinopec price zones including AIPAO 98 and diesel`() {
        val zones = parseSinopecZones(yunnanBody)!!
        assertEquals(2, zones.size)
        val third = zones.first { it.areaId == 53003 }
        assertEquals("三价区", third.name)
        assertEquals("适用于：昭通、红河、文山、大理", third.desc)
        assertEquals(8.31, third.price92!!, 1e-9)
        assertEquals(8.92, third.price95!!, 1e-9)
        assertEquals(9.6, third.price98!!, 1e-9)
        assertEquals(7.93, third.price0!!, 1e-9)
    }

    @Test
    fun `parses GAS_98 when the dataset uses it instead of AIPAO_GAS_98`() {
        val body = """
            {"data":{"area":[{"areaCheck":{"AREA_ID":15002,"AREA_NAME":"西部区"},
              "areaData":{"GAS_92":8.02,"GAS_95":8.52,"GAS_98":9.31,"CHECHAI_0":7.54}}]}}
        """.trimIndent()
        val zone = parseSinopecZones(body)!!.single()
        assertEquals(9.31, zone.price98!!, 1e-9)
        assertEquals(7.54, zone.price0!!, 1e-9)
    }

    @Test
    fun `bad, empty or single-zone responses yield no zones`() {
        assertNull(parseSinopecZones(null))
        assertNull(parseSinopecZones(""))
        assertNull(parseSinopecZones("<html>风控</html>"))
        assertNull(parseSinopecZones("{}"))
        assertTrue(parseSinopecZones("""{"data":{"area":[],"provinceData":{"GAS_92":8.02}}}""").isNullOrEmpty())
    }

    @Test
    fun `city to zone id mapping normalises full prefecture names`() {
        assertEquals(SinopecZoneIds(gas = 53003), SinopecCityZones.zoneIdsFor("云南", "红河哈尼族彝族自治州"))
        assertEquals(SinopecZoneIds(gas = 53005), SinopecCityZones.zoneIdsFor("云南", "昆明市"))
        assertEquals(SinopecZoneIds(gas = 53001), SinopecCityZones.zoneIdsFor("云南", "西双版纳傣族自治州"))
        assertEquals(SinopecZoneIds(gas = 15001), SinopecCityZones.zoneIdsFor("内蒙古", "兴安盟"))
        assertEquals(SinopecZoneIds(gas = 51002), SinopecCityZones.zoneIdsFor("四川", "凉山彝族自治州"))
        assertEquals(SinopecZoneIds(gas = 63003), SinopecCityZones.zoneIdsFor("青海", "格尔木市"))
    }

    @Test
    fun `short city name strips only known ethnic suffixes`() {
        // 旧正则把「迪庆藏族」整段吃掉、把「西双版纳傣族」剥成「西」——价区映射对不上。
        assertEquals("西双版纳", FuelRegions.shortCityName("西双版纳傣族自治州"))
        assertEquals("迪庆", FuelRegions.shortCityName("迪庆藏族自治州"))
        assertEquals("黔东南", FuelRegions.shortCityName("黔东南苗族侗族自治州"))
        assertEquals("红河", FuelRegions.shortCityName("红河哈尼族彝族自治州"))
        assertEquals("阿坝", FuelRegions.shortCityName("阿坝藏族羌族自治州"))
        assertEquals("延边", FuelRegions.shortCityName("延边朝鲜族自治州"))
        assertEquals("阿拉善", FuelRegions.shortCityName("阿拉善盟"))
        assertEquals("昆明", FuelRegions.shortCityName("昆明市"))
    }

    @Test
    fun `Shaanxi diesel zone is picked separately from its gasoline zone`() {
        assertEquals(SinopecZoneIds(gas = 61008, diesel = 61006), SinopecCityZones.zoneIdsFor("陕西", "西安市"))
        assertEquals(SinopecZoneIds(gas = 61007, diesel = 61005), SinopecCityZones.zoneIdsFor("陕西", "汉中市"))
        // 其他多价区省，汽油柴油同一个价区。
        assertEquals(53003, SinopecCityZones.zoneIdsFor("云南", "红河")!!.diesel)
    }

    @Test
    fun `cities outside the published zones stay on the province price`() {
        // 黑龙江的价区描述只说「其他地市以当地油站实际价格为准」，不猜价。
        assertNull(SinopecCityZones.zoneIdsFor("黑龙江", "黑河市"))
        assertNull(SinopecCityZones.zoneIdsFor("北京", "北京市"))
        assertNull(SinopecCityZones.zoneIdsFor("云南", null))
    }

    @Test
    fun `applies the zone price over the province price and keeps the rest`() {
        val base = FuelPriceInfo(
            regionName = "云南红河",
            price92 = 8.16,
            price95 = 8.76,
            price98 = 9.44,
            price0 = 7.76,
            nextAdjustmentText = "12 月 24 日 24 时",
            trend = "下调",
            dataDate = "2026-12-21",
            source = "oil-price-json",
        )
        val out = applySinopecZonePrice(base, "云南", "红河哈尼族彝族自治州", parseSinopecZones(yunnanBody)!!)
        assertEquals(8.31, out.price92!!, 1e-9)
        assertEquals(8.92, out.price95!!, 1e-9)
        assertEquals(9.6, out.price98!!, 1e-9)
        assertEquals(7.93, out.price0!!, 1e-9)
        assertTrue(out.cityLevel)
        assertFalse(out.cityEstimated)
        // 调价文案 / 方向 / 数据日期 / 来源仍是省价源，不被价区源改掉。
        assertEquals("12 月 24 日 24 时", out.nextAdjustmentText)
        assertEquals("下调", out.trend)
        assertEquals("2026-12-21", out.dataDate)
        assertEquals("oil-price-json", out.source)
    }

    @Test
    fun `Shaanxi merges its gasoline zone and diesel zone`() {
        val zones = listOf(
            SinopecZone(61008, "汽油中北部", "", price92 = 7.9, price95 = 8.35, price98 = 9.54),
            SinopecZone(61007, "汽油陕南", "", price92 = 7.98, price95 = 8.43, price98 = 9.64),
            SinopecZone(61006, "柴油西安绕城内", "", price0 = 7.58),
            SinopecZone(61005, "柴油其他地区", "", price0 = 7.75),
        )
        val base = FuelPriceInfo("陕西", price92 = 7.9, price95 = 8.35, price98 = 9.54, price0 = 7.75)
        val xian = applySinopecZonePrice(base, "陕西", "西安市", zones)
        assertEquals(7.9, xian.price92!!, 1e-9)
        assertEquals(7.58, xian.price0!!, 1e-9)
        val hanzhong = applySinopecZonePrice(base, "陕西", "汉中市", zones)
        assertEquals(7.98, hanzhong.price92!!, 1e-9)
        assertEquals(7.75, hanzhong.price0!!, 1e-9)
        assertTrue(hanzhong.cityLevel)
    }

    @Test
    fun `unknown city or missing zone leaves the info untouched`() {
        val base = FuelPriceInfo("云南", price92 = 8.16)
        val zones = parseSinopecZones(yunnanBody)!!
        assertSame(base, applySinopecZonePrice(base, "云南", "不存在市", zones))
        assertSame(base, applySinopecZonePrice(base, "云南", null, zones))
        assertSame(base, applySinopecZonePrice(base, "云南", "红河", emptyList()))
    }

    @Test
    fun `a city level source is not overwritten by the zone price`() {
        val cityLevel = FuelPriceInfo("云南红河", price92 = 9.19, cityLevel = true)
        val out = applySinopecZonePrice(
            cityLevel, "云南", "红河", parseSinopecZones(yunnanBody)!!,
        )
        assertSame(cityLevel, out)
    }

    @Test
    fun `repository fills city price from the zone provider without changing the source`() = runBlocking {
        val provinceOnly = object : FuelPriceSource {
            override val id = "oil-price-json"
            override suspend fun fetch(location: FuelLocation): FuelPriceInfo? = FuelPriceInfo(
                regionName = "云南红河",
                price92 = 8.16,
                price95 = 8.76,
                price98 = 9.44,
                price0 = 7.76,
                nextAdjustmentText = "12 月 24 日 24 时",
                trend = "下调",
                dataDate = "2026-12-21",
            )
        }
        val repo = FuelPriceRepository(
            listOf(provinceOnly),
            cityZones = CityZoneProvider { parseSinopecZones(yunnanBody) },
        )
        val location = FuelLocation(FuelRegions.bySlug("yunnan")!!, "红河哈尼族彝族自治州")
        val info = repo.fetch(location)!!
        assertEquals(8.31, info.price92!!, 1e-9)
        assertEquals(7.93, info.price0!!, 1e-9)
        assertTrue(info.cityLevel)
        assertEquals("oil-price-json", info.source)
        assertEquals("下调", info.trend)
    }

    @Test
    fun `zone provider failure falls back to the province price`() = runBlocking {
        val provinceOnly = object : FuelPriceSource {
            override val id = "oil-price-json"
            override suspend fun fetch(location: FuelLocation): FuelPriceInfo? = FuelPriceInfo(
                regionName = "云南红河",
                price92 = 8.16,
                nextAdjustmentText = "12 月 24 日 24 时",
            )
        }
        val repo = FuelPriceRepository(
            listOf(provinceOnly),
            cityZones = CityZoneProvider { error("network down") },
        )
        val info = repo.fetch(FuelLocation(FuelRegions.bySlug("yunnan")!!, "红河"))!!
        assertEquals(8.16, info.price92!!, 1e-9)
        assertFalse(info.cityLevel)
    }

    @Test
    fun `zone provider is not queried for a province without price zones`() = runBlocking {
        var calls = 0
        val provinceOnly = object : FuelPriceSource {
            override val id = "oil-price-json"
            override suspend fun fetch(location: FuelLocation): FuelPriceInfo? = FuelPriceInfo(
                regionName = "北京",
                price92 = 8.02,
                nextAdjustmentText = "12 月 24 日 24 时",
            )
        }
        val repo = FuelPriceRepository(
            listOf(provinceOnly),
            cityZones = CityZoneProvider { calls += 1; null },
        )
        repo.fetch(FuelLocation())!!
        repo.fetch(FuelLocation(FuelRegions.beijing, "北京"))!!
        assertEquals(0, calls)
    }
}
