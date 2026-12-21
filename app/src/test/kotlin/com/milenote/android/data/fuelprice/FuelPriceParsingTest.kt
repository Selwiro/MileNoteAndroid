package com.milenote.android.data.fuelprice

import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 油价多源解析、回退顺序与缓存周期策略（全部纯 JVM，不联网）。 */
class FuelPriceParsingTest {

    // ---------------- fanzbus 数据集（省级 + 城市级 + 预测方向） ----------------

    private val fanzbusPrices = """
        {
          "fetched_at": "2026-11-10T07:00:00+08:00",
          "next_adjustment_label": "11月12日24时",
          "provinces": [
            {"province": "北京", "p92": 8.89, "p95": 9.46, "p98": 10.96, "d0": 8.65},
            {"province": "云南", "p92": 9.25, "p95": 9.92, "p98": 10.60, "d0": 8.90}
          ]
        }
    """.trimIndent()

    private val fanzbusCities = """
        {
          "status": "ok",
          "non_unified_provinces": ["云南"],
          "provinces": {
            "云南": [
              {"city": "红河", "pinyin": "honghe", "p92": 9.19, "p95": 9.85, "p98": 10.53, "d0": 8.82, "status": "ok"},
              {"city": "昆明", "pinyin": "kunming", "p92": 9.31, "p95": 9.98, "p98": 10.66, "d0": 8.95, "status": "ok"}
            ]
          }
        }
    """.trimIndent()

    private val fanzbusForecast = """{"status":"estimated","as_of":"2026-11-10","direction":"下调","note":"规则估算，非官方预测"}"""

    @Test
    fun `fanzbus province price and downward forecast`() {
        val info = FuelPriceRepository.parseFanzbusJson(
            regionName = "北京", provinceName = "北京", cityName = null,
            pricesBody = fanzbusPrices, citiesBody = fanzbusCities, forecastBody = fanzbusForecast,
            today = LocalDate.parse("2026-11-10"),
        )!!
        assertEquals(8.89, info.price92!!, 1e-9)
        assertEquals(9.46, info.price95!!, 1e-9)
        assertEquals(10.96, info.price98!!, 1e-9)
        assertEquals(8.65, info.price0!!, 1e-9)
        assertEquals("下调", info.trend)
        assertEquals("11 月 12 日 24 时", info.nextAdjustmentText)
    }

    @Test
    fun `fanzbus uses city level price for non-unified province`() {
        val info = FuelPriceRepository.parseFanzbusJson(
            regionName = "云南红河", provinceName = "云南", cityName = "红河",
            pricesBody = fanzbusPrices, citiesBody = fanzbusCities, forecastBody = fanzbusForecast,
            today = LocalDate.parse("2026-11-10"),
        )!!
        assertEquals(9.19, info.price92!!, 1e-9)
        assertEquals(9.85, info.price95!!, 1e-9)
        assertEquals(8.82, info.price0!!, 1e-9)
        assertEquals("下调", info.trend)
        assertTrue(info.cityLevel)
    }

    @Test
    fun `fanzbus ignores city rows when the city file is behind the latest adjustment`() {
        // 省价已滚进 11-13 这轮（8.52），城市页还停在 11-12（红河 9.19）：旧城市价不能当今日价。
        val prices = """
            {
              "fetched_at": "2026-11-13T06:10:00+08:00",
              "last_change_at": "2026-11-13T00:00:00+08:00",
              "next_adjustment": "2026-11-27T00:00:00+08:00",
              "next_adjustment_rolled": false,
              "provinces": [{"province": "云南", "p92": 8.52}]
            }
        """.trimIndent()
        val cities = """
            {"fetched_at": "2026-11-12T10:40:28+08:00",
             "provinces": {"云南": [{"city": "红河", "p92": 9.19, "status": "ok"}]}}
        """.trimIndent()
        val info = FuelPriceRepository.parseFanzbusJson(
            regionName = "云南红河", provinceName = "云南", cityName = "红河",
            pricesBody = prices, citiesBody = cities, forecastBody = null,
            today = LocalDate.parse("2026-11-13"),
        )!!
        assertEquals(8.52, info.price92!!, 1e-9)
        assertFalse(info.cityLevel)
        assertFalse(info.dataStale)
    }

    @Test
    fun `fanzbus falls back to province when city is missing`() {
        val info = FuelPriceRepository.parseFanzbusJson(
            regionName = "云南某市", provinceName = "云南", cityName = "不存在",
            pricesBody = fanzbusPrices, citiesBody = fanzbusCities, forecastBody = fanzbusForecast,
            today = LocalDate.parse("2026-11-10"),
        )!!
        assertEquals(9.25, info.price92!!, 1e-9)
    }

    @Test
    fun `fanzbus tolerates missing forecast and bad label`() {
        val prices = """{"next_adjustment_label":"待公布","provinces":[{"province":"北京","p92":8.89}]}"""
        val info = FuelPriceRepository.parseFanzbusJson(
            regionName = "北京", provinceName = "北京", cityName = null,
            pricesBody = prices, citiesBody = null, forecastBody = null,
            today = LocalDate.parse("2026-11-10"),
        )!!
        assertNull(info.trend)
        assertEquals("待公布", info.nextAdjustmentText)
    }

    // 上游 fanzbus 的实际形状：没有排下一轮时 next_adjustment / next_adjustment_label 是 **JSON null**。
    // JsonNull 也是 JsonPrimitive、content 是字符串 "null"，旧实现会把它当真值 → 油价卡显示「下次调价：null」。
    private val fanzbusNullAdjustmentPrices = """
        {
          "fetched_at": "2026-11-14T10:39:27+08:00",
          "last_change_at": "2026-11-14T10:39:27+08:00",
          "next_adjustment": null,
          "next_adjustment_label": null,
          "next_adjustment_rolled": false,
          "provinces": [{"province": "北京", "p92": 8.37, "p95": 8.92}]
        }
    """.trimIndent()

    @Test
    fun `json null adjustment label stays absent instead of the string null`() {
        val info = FuelPriceRepository.parseFanzbusJson(
            regionName = "北京", provinceName = "北京", cityName = null,
            pricesBody = fanzbusNullAdjustmentPrices, citiesBody = null, forecastBody = null,
            today = LocalDate.parse("2026-11-15"),
        )!!
        // 界面据此显示「下次调价：时间待公布」
        assertNull(info.nextAdjustmentText)
        assertFalse(info.dataStale)
    }

    @Test
    fun `json null forecast fields are absent, not null string or fake trend`() {
        // direction 为 JSON null 时不能落进 when 的 else 分支被当成「搁浅」。
        val forecast = """{"status":"pending","direction":null,"note":null}"""
        val info = FuelPriceRepository.parseFanzbusJson(
            regionName = "北京", provinceName = "北京", cityName = null,
            pricesBody = fanzbusNullAdjustmentPrices, citiesBody = null, forecastBody = forecast,
            today = LocalDate.parse("2026-11-15"),
        )!!
        assertNull(info.trend)
        assertNull(info.forecast)
    }

    @Test
    fun `oil price json null direction is not reported as an unchanged trend`() {
        val body = """
            {
              "next": {"date": null, "direction": null, "reason": null},
              "provinces_data": {"北京": {"92": [7.85, 8.89], "95": [8.35, 9.46]}}
            }
        """.trimIndent()
        val info = FuelPriceRepository.parseOilPriceJson(
            regionName = "北京", provinceName = "北京", body = body,
            today = LocalDate.parse("2026-11-15"),
        )!!
        assertNull(info.trend)
        assertNull(info.nextAdjustmentText)
        assertNull(info.forecast)
    }

    @Test
    fun `placeholder strings for the next adjustment are treated as missing`() {
        val today = LocalDate.parse("2026-11-15")
        assertNull(FuelPriceRepository.normalizeAdjustmentLabel("null", today))
        assertNull(FuelPriceRepository.normalizeAdjustmentLabel(" None ", today))
        assertNull(FuelPriceRepository.normalizeAdjustmentLabel("undefined", today))
        assertNull(FuelPriceRepository.normalizeAdjustmentLabel("-", today))
        // 正常值（含上游自己给的「待公布」）不受影响
        assertEquals("待公布", FuelPriceRepository.normalizeAdjustmentLabel("待公布", today))
        assertEquals("11 月 27 日 24 时", FuelPriceRepository.normalizeAdjustmentLabel("11月27日24时", today))
    }

    @Test
    fun `normalizes adjustment labels`() {
        val before = LocalDate.parse("2026-11-10")
        assertEquals("11 月 12 日 24 时", FuelPriceRepository.normalizeAdjustmentLabel("11月12日24时", before))
        assertEquals("11 月 12 日 24 时", FuelPriceRepository.normalizeAdjustmentLabel("11月12日24时调整", before))
        assertNull(FuelPriceRepository.normalizeAdjustmentLabel(null, before))
    }

    // ---------------- 每日静态 JSON 数据集 ----------------

    @Test
    fun `parses oil-price dataset prices and downward trend`() {
        val body = """
            {
              "meta": {"updated_at": "2026-11-13T04:00:00+08:00", "date_to": "2026-11-13"},
              "next": {"date":"2026-11-13","direction":"预计下调","reason":"本轮原油均价低于上一轮"},
              "provinces_data": {
                "北京": {
                  "92": [7.85, 7.82, 8.89],
                  "95": [8.35, 8.31, 9.46],
                  "98": [9.85, 9.80, 10.96],
                  "0":  [7.55, 7.50, 8.65]
                }
              }
            }
        """.trimIndent()
        val info = FuelPriceRepository.parseOilPriceJson("北京", "北京", body, LocalDate.parse("2026-11-13"))!!
        assertEquals(8.89, info.price92!!, 1e-9)
        assertEquals(9.46, info.price95!!, 1e-9)
        assertEquals(10.96, info.price98!!, 1e-9)
        assertEquals(8.65, info.price0!!, 1e-9)
        assertEquals("下调", info.trend)
        assertEquals("2026-11-13", info.dataDate)
        // 上游的 next.date 是估算的调价窗口，不再当「下次调价」展示；日期由窗口日历补。
        assertNull(info.nextAdjustmentText)
    }

    @Test
    fun `oil-price dataset for other province returns null`() {
        val body = """{"next":{},"provinces_data":{"上海":{"92":[8.0]}}}"""
        assertNull(FuelPriceRepository.parseOilPriceJson("北京", "北京", body))
    }

    @Test
    fun `parses oilpulse dataset`() {
        val body = """
            {"updated_at":"2026-11-10T07:12:28+08:00",
             "provinces":{"北京":{"province":"北京","t0":"8.65","t89":"8.26","t92":"8.89","t95":"9.46","t98":"10.96"}}}
        """.trimIndent()
        val info = FuelPriceRepository.parseOilPulseJson("北京", "北京", body, LocalDate.parse("2026-11-10"))!!
        assertEquals(8.89, info.price92!!, 1e-9)
        assertEquals(10.96, info.price98!!, 1e-9)
        assertEquals(8.65, info.price0!!, 1e-9)
        assertNull(info.trend)
    }

    @Test
    fun `static datasets reject garbage`() {
        assertNull(FuelPriceRepository.parseOilPriceJson("北京", "北京", "<html>502</html>"))
        assertNull(FuelPriceRepository.parseOilPulseJson("北京", "北京", "{}"))
    }

    // ---------------- 通用 JSON 解析（三种常见 schema） ----------------

    @Test
    fun `parses flat data object json`() {
        val body = """
            {"success":true,"data":{"province":"北京","p92":"7.45","p95":"7.93","p98":"8.66","p0":"7.11"}}
        """.trimIndent()
        val info = FuelPriceRepository.parseJsonFuelPrice("北京", "北京", null, body)!!
        assertEquals(7.45, info.price92!!, 1e-9)
        assertEquals(7.93, info.price95!!, 1e-9)
    }

    @Test
    fun `parses list of provinces json`() {
        val body = """
            {"code":200,"data":[
              {"province":"上海","p92":"7.50","p95":"7.98"},
              {"province":"北京","p92":7.45,"p95":7.93,"p98":8.66,"p0":7.11}
            ]}
        """.trimIndent()
        val info = FuelPriceRepository.parseJsonFuelPrice("北京", "北京", null, body)!!
        assertEquals(7.45, info.price92!!, 1e-9)
        assertEquals(8.66, info.price98!!, 1e-9)
    }

    @Test
    fun `parses province keyed nested json`() {
        val body = """
            {"code":200,"data":{"北京":{"p92":7.45,"p95":7.93,"p98":8.66,"p0":7.11}}}
        """.trimIndent()
        val info = FuelPriceRepository.parseJsonFuelPrice("北京", "北京", null, body)!!
        assertEquals(7.45, info.price92!!, 1e-9)
        assertEquals(7.11, info.price0!!, 1e-9)
    }

    @Test
    fun `json for other province is rejected`() {
        val body = """{"success":true,"data":{"province":"上海","p92":"7.50"}}"""
        assertNull(FuelPriceRepository.parseJsonFuelPrice("北京", "北京", null, body))
    }

    @Test
    fun `invalid json returns null instead of throwing`() {
        assertNull(FuelPriceRepository.parseJsonFuelPrice("北京", "北京", null, "<html>502</html>"))
        assertNull(FuelPriceRepository.parseJsonFuelPrice("北京", "北京", null, ""))
    }

    // ---------------- 数据新鲜度（上游停更 / 调价未滚动） ----------------

    /** fanzbus 文件的元信息齐全：用于验证「价格没变但数据已过期」的判定。 */
    private fun fanzbusMeta(
        fetchedAt: String,
        nextAdjustment: String?,
        rolled: Boolean?,
    ): String = buildString {
        append("""{"fetched_at":"$fetchedAt",""")
        if (nextAdjustment != null) append(""""next_adjustment":"$nextAdjustment",""")
        if (rolled != null) append(""""next_adjustment_rolled":$rolled,""")
        append(""""next_adjustment_label":"11月12日24时",""")
        append(""""provinces":[{"province":"北京","p92":8.89}]}""")
    }

    @Test
    fun `fanzbus data whose adjustment took effect but not rolled is stale`() {
        // 2026-11-13 当天：12 日 24 时已生效，文件仍写 rolled=false → 里面还是调价前的价。
        val body = fanzbusMeta("2026-11-13T00:30:00+08:00", "2026-11-13T00:00:00+08:00", false)
        val info = FuelPriceRepository.parseFanzbusJson(
            regionName = "北京", provinceName = "北京", cityName = null,
            pricesBody = body, citiesBody = null, forecastBody = null,
            today = LocalDate.parse("2026-11-13"),
        )!!
        assertTrue(info.dataStale)
        assertEquals("2026-11-13", info.dataDate)
        assertNull(info.nextAdjustmentText)
        assertNull(info.trend)
    }

    @Test
    fun `fanzbus data rolled into the new cycle is fresh`() {
        val body = fanzbusMeta("2026-11-13T06:10:00+08:00", "2026-11-27T00:00:00+08:00", false)
        val info = FuelPriceRepository.parseFanzbusJson(
            regionName = "北京", provinceName = "北京", cityName = null,
            pricesBody = body, citiesBody = null, forecastBody = null,
            today = LocalDate.parse("2026-11-13"),
        )!!
        assertFalse(info.dataStale)
    }

    @Test
    fun `fanzbus data older than one day is stale even before the next adjustment`() {
        val body = fanzbusMeta("2026-10-30T21:27:02+08:00", "2026-11-27T00:00:00+08:00", null)
        val info = FuelPriceRepository.parseFanzbusJson(
            regionName = "北京", provinceName = "北京", cityName = null,
            pricesBody = body, citiesBody = null, forecastBody = null,
            today = LocalDate.parse("2026-11-13"),
        )!!
        assertTrue(info.dataStale)
        assertEquals("2026-10-30", info.dataDate)
    }

    @Test
    fun `oil-price dataset from before the latest adjustment is stale`() {
        val body = """
            {
              "meta": {"date_to": "2026-10-30"},
              "next": {"date": "2026-11-13", "direction": "预计下调", "last_adjust": "2026-10-30"},
              "provinces_data": {"北京": {"92": [8.89], "95": [9.46]}}
            }
        """.trimIndent()
        val info = FuelPriceRepository.parseOilPriceJson(
            "北京", "北京", body, LocalDate.parse("2026-11-13"),
        )!!
        assertTrue(info.dataStale)
    }

    @Test
    fun `oil-price dataset covering the latest adjustment is fresh`() {
        val body = """
            {
              "meta": {"updated_at": "2026-11-13T04:00:00+08:00", "date_to": "2026-11-13"},
              "next": {"date": "2026-11-27", "direction": "可能搁浅", "last_adjust": "2026-11-13"},
              "provinces_data": {"北京": {"92": [8.89, 8.37], "95": [9.46, 8.91]}}
            }
        """.trimIndent()
        val info = FuelPriceRepository.parseOilPriceJson(
            "北京", "北京", body, LocalDate.parse("2026-11-13"),
        )!!
        assertFalse(info.dataStale)
        assertEquals(8.37, info.price92!!, 1e-9)
        assertEquals("搁浅", info.trend)
        assertNull(info.nextAdjustmentText)
    }

    @Test
    fun `oil-price freshness follows meta updated_at not the last adjustment date`() {
        // 2026-12-21 线上实况：price 序列停在 11-27（最近一次落价），文件今天还在刷新（updated_at），
        // next.last_adjust 也是 11-27。旧代码拿 date_to 当数据日期 → 误判停更并跳过主源，
        // 油价卡因此把「预计下调」丢成「预计待公布」。
        val body = """
            {
              "meta": {"updated_at": "2026-12-21T04:13:01.374189+08:00", "date_to": "2026-11-27"},
              "next": {"date": "2026-12-22", "direction": "预计下调", "last_adjust": "2026-11-27"},
              "provinces_data": {"北京": {"92": [8.37, 8.02], "95": [8.91, 8.54]}}
            }
        """.trimIndent()
        val info = FuelPriceRepository.parseOilPriceJson(
            "北京", "北京", body, LocalDate.parse("2026-12-21"),
        )!!
        assertFalse(info.dataStale)
        assertEquals("2026-12-21", info.dataDate)
        assertEquals("下调", info.trend)
        assertEquals(8.02, info.price92!!, 1e-9)
        // 上游猜的 12-22 不再当真：日期交给窗口日历（见下面 parseNextWindowFromIcs 的测试）。
        assertNull(info.nextAdjustmentText)
    }

    @Test
    fun `oil-price is stale when updated_at itself is old`() {
        val body = """
            {
              "meta": {"updated_at": "2026-12-18T04:00:00+08:00", "date_to": "2026-11-27"},
              "next": {"direction": "预计下调", "last_adjust": "2026-11-27"},
              "provinces_data": {"北京": {"92": [8.02]}}
            }
        """.trimIndent()
        val info = FuelPriceRepository.parseOilPriceJson(
            "北京", "北京", body, LocalDate.parse("2026-12-21"),
        )!!
        assertTrue(info.dataStale)
        assertNull(info.trend)
    }

    @Test
    fun `unrecognised direction is unknown instead of being reported as unchanged`() {
        assertNull(FuelPriceRepository.trendFromDirection("未知"))
        assertNull(FuelPriceRepository.trendFromDirection("待公布"))
        assertEquals("搁浅", FuelPriceRepository.trendFromDirection("可能搁浅"))
    }

    /** 调价窗口日历（ICS）：每个窗口两条 VEVENT，DESCRIPTION 会折行。 */
    private val windowCalendar = """
        BEGIN:VCALENDAR
        BEGIN:VEVENT
        DTSTART;TZID=Asia/Shanghai:20261224T090000
        SUMMARY:明天0时油价调整
        DESCRIPTION:调价窗口 2026-12-24 24:00（北京时间）。实际结果
         以国家发展改革委公告为准。
        END:VEVENT
        BEGIN:VEVENT
        DTSTART;TZID=Asia/Shanghai:20261225T090000
        DESCRIPTION:调价窗口 2026-12-24 24:00（北京时间）。实际结果
         以国家发展改革委公告为准。
        END:VEVENT
        BEGIN:VEVENT
        DESCRIPTION:调价窗口 2027-01-08 24:00（北京时间）。
        END:VEVENT
        BEGIN:VEVENT
        DESCRIPTION:调价窗口 2027-01-22 24:00（北京时间）。
        END:VEVENT
        END:VCALENDAR
    """.trimIndent()

    @Test
    fun `next adjustment window comes from the official-holiday calendar`() {
        assertEquals(
            "12 月 24 日 24 时",
            FuelPriceRepository.parseNextWindowFromIcs(windowCalendar, LocalDate.parse("2026-12-21")),
        )
        // 窗口当天仍算「下次」（今晚 24 时）；次日开始看下一轮。
        assertEquals(
            "12 月 24 日 24 时",
            FuelPriceRepository.parseNextWindowFromIcs(windowCalendar, LocalDate.parse("2026-12-24")),
        )
        assertEquals(
            "1 月 8 日 24 时",
            FuelPriceRepository.parseNextWindowFromIcs(windowCalendar, LocalDate.parse("2026-12-25")),
        )
        // 折行（续行以空格开头）已被接回，才能匹配到整段 DESCRIPTION。
        assertTrue(windowCalendar.contains("结果\n 以国家"))
    }

    @Test
    fun `window calendar rejects missing, garbage, exhausted and far-future calendars`() {
        val today = LocalDate.parse("2026-12-21")
        assertNull(FuelPriceRepository.parseNextWindowFromIcs(null, today))
        assertNull(FuelPriceRepository.parseNextWindowFromIcs("", today))
        assertNull(FuelPriceRepository.parseNextWindowFromIcs("<html>502</html>", today))
        assertNull(FuelPriceRepository.parseNextWindowFromIcs("BEGIN:VCALENDAR\nEND:VCALENDAR", today))
        // 只有一个已经过去的窗口：不能当成下一次。
        assertNull(
            FuelPriceRepository.parseNextWindowFromIcs("DESCRIPTION:调价窗口 2026-12-10 24:00", today),
        )
        // 太远的脏值不展示（与 nextAdjustmentLabel 的 31 天窗口一致）。
        assertNull(
            FuelPriceRepository.parseNextWindowFromIcs("DESCRIPTION:调价窗口 2027-03-01 24:00", today),
        )
    }

    @Test
    fun `stale data is skipped in favor of the next fresh source`() = runBlocking {
        val stale = object : FuelPriceSource {
            override val id = "stale"
            override suspend fun fetch(location: FuelLocation): FuelPriceInfo? =
                FuelPriceInfo("北京", price92 = 8.89, dataDate = "2026-10-30", dataStale = true)
        }
        val fresh = object : FuelPriceSource {
            override val id = "fresh"
            override suspend fun fetch(location: FuelLocation): FuelPriceInfo? =
                FuelPriceInfo("北京", price92 = 8.37, dataDate = "2026-11-13")
        }
        val info = FuelPriceRepository(listOf(stale, fresh)).fetch(FuelLocation())!!
        assertEquals("fresh", info.source)
        assertEquals(8.37, info.price92!!, 1e-9)
        assertFalse(info.dataStale)
    }

    @Test
    fun `stale source is used as fallback only when every source is stale`() = runBlocking {
        val stale = object : FuelPriceSource {
            override val id = "stale"
            override suspend fun fetch(location: FuelLocation): FuelPriceInfo? =
                FuelPriceInfo("北京", price92 = 8.89, dataDate = "2026-10-30", dataStale = true)
        }
        val info = FuelPriceRepository(listOf(stale)).fetch(FuelLocation())!!
        assertEquals("stale", info.source)
        assertTrue(info.dataStale)
    }

    @Test
    fun `stale-by-age allows one day of publish lag`() {
        val today = LocalDate.parse("2026-11-13")
        assertFalse(FuelPriceRepository.isStaleByAge(LocalDate.parse("2026-11-12"), today))
        assertTrue(FuelPriceRepository.isStaleByAge(LocalDate.parse("2026-11-11"), today))
        assertFalse(FuelPriceRepository.isStaleByAge(null, today))
    }

    // ---------------- 城市级价格：省价 + 城市固定差价 ----------------
    // 真实场景（2026-11-13）：fanzbus 停更（城市价还是调价前的 9.19），回退源只有云南省均价 8.52，
    // 红河实际 8.67 = 8.52 + (9.19 - 9.04)。差价是省内运杂费、跨调价周期固定。

    private val realPrices = """
        {
          "fetched_at": "2026-10-30T21:27:02+08:00",
          "last_change_at": "2026-10-30T21:27:02+08:00",
          "next_adjustment": "2026-11-13T00:00:00+08:00",
          "next_adjustment_rolled": false,
          "provinces": [
            {"province": "北京", "p92": 8.89, "p95": 9.46, "p98": 10.96, "d0": 8.65},
            {"province": "云南", "p92": 9.04, "p95": 9.70, "p98": 10.38, "d0": 8.65}
          ]
        }
    """.trimIndent()

    private val realCities = """
        {
          "fetched_at": "2026-11-12T10:40:28+08:00",
          "status": "ok",
          "non_unified_provinces": ["云南"],
          "provinces": {
            "云南": [
              {"city": "红河", "p92": 9.19, "p95": 9.85, "p98": 10.53, "d0": 8.82, "status": "ok"},
              {"city": "昆明", "p92": 9.04, "p95": 9.70, "p98": 10.38, "d0": 8.65, "status": "ok"},
              {"city": "串价", "p92": 10.50, "status": "ok"}
            ]
          }
        }
    """.trimIndent()

    @Test
    fun `city surcharge is the city price minus the province price`() {
        val surcharges = FuelPriceRepository.parseCitySurcharges(realPrices, realCities)
        val yunnan = surcharges["云南"]!!
        assertEquals(0.15, yunnan["红河"]!!.p92!!, 1e-9)
        assertEquals(0.15, yunnan["红河"]!!.p95!!, 1e-9)
        assertEquals(0.17, yunnan["红河"]!!.d0!!, 1e-9)
        assertEquals(0.0, yunnan["昆明"]!!.p92!!, 1e-9)
        // 差价超出正常范围（脏数据）的城市整条丢掉，不会把价格带偏。
        assertNull(yunnan["串价"])
        assertNull(surcharges["北京"])
    }

    @Test
    fun `city surcharge is dropped when the city snapshot predates the latest adjustment`() {
        val prices = realPrices.replace(
            "\"last_change_at\": \"2026-10-30T21:27:02+08:00\"",
            "\"last_change_at\": \"2026-11-13T00:00:00+08:00\"",
        )
        assertTrue(FuelPriceRepository.parseCitySurcharges(prices, realCities).isEmpty())
    }

    @Test
    fun `city price is derived from the fresh province price plus the surcharge`() = runBlocking {
        val snapshot = CityPriceSnapshot()
        snapshot.store(FuelPriceRepository.parseCitySurcharges(realPrices, realCities))
        val provinceOnly = object : FuelPriceSource {
            override val id = "oil-price-json"
            override suspend fun fetch(location: FuelLocation): FuelPriceInfo? = FuelPriceInfo(
                regionName = "云南红河",
                price92 = 8.52,
                price95 = 9.14,
                price98 = 10.19,
                price0 = 8.12,
                dataDate = "2026-11-13",
            )
        }
        val repo = FuelPriceRepository(listOf(provinceOnly), citySnapshot = snapshot)
        val location = FuelLocation(FuelRegions.bySlug("yunnan")!!, "红河哈尼族彝族自治州")
        val info = repo.fetch(location)!!
        assertEquals(8.67, info.price92!!, 1e-9)
        assertEquals(9.29, info.price95!!, 1e-9)
        assertEquals(10.34, info.price98!!, 1e-9)
        assertEquals(8.29, info.price0!!, 1e-9)
        assertTrue(info.cityLevel)
        assertTrue(info.cityEstimated)
        assertEquals("oil-price-json", info.source)
    }

    @Test
    fun `province price is untouched without a known city or surcharge`() = runBlocking {
        val snapshot = CityPriceSnapshot()
        snapshot.store(FuelPriceRepository.parseCitySurcharges(realPrices, realCities))
        val provinceOnly = object : FuelPriceSource {
            override val id = "oil-price-json"
            override suspend fun fetch(location: FuelLocation): FuelPriceInfo? =
                FuelPriceInfo("云南", price92 = 8.52)
        }
        // 这个用例只验旧的「差价快照」回退路径；关掉中石化价区源，曲靖不会改价。
        val repo = FuelPriceRepository(
            listOf(provinceOnly),
            citySnapshot = snapshot,
            cityZones = CityZoneProvider { null },
        )
        val provinceLocation = FuelLocation(FuelRegions.bySlug("yunnan")!!, null)
        assertEquals(8.52, repo.fetch(provinceLocation)!!.price92!!, 1e-9)
        val unknownCity = FuelLocation(FuelRegions.bySlug("yunnan")!!, "曲靖")
        val unknown = repo.fetch(unknownCity)!!
        assertEquals(8.52, unknown.price92!!, 1e-9)
        assertFalse(unknown.cityEstimated)
        // 统一的省（北京）没有城市差价，价格保持不变。
        val beijing = object : FuelPriceSource {
            override val id = "oil-price-json"
            override suspend fun fetch(location: FuelLocation): FuelPriceInfo? =
                FuelPriceInfo("北京", price92 = 8.52)
        }
        assertEquals(8.52, FuelPriceRepository(listOf(beijing), citySnapshot = snapshot).fetch(FuelLocation())!!.price92!!, 1e-9)
    }

    @Test
    fun `city level source is not adjusted twice`() = runBlocking {
        val snapshot = CityPriceSnapshot()
        snapshot.store(FuelPriceRepository.parseCitySurcharges(realPrices, realCities))
        val cityLevel = object : FuelPriceSource {
            override val id = "fanzbus-json"
            override suspend fun fetch(location: FuelLocation): FuelPriceInfo? =
                FuelPriceInfo("云南红河", price92 = 9.19, cityLevel = true, dataDate = "2026-11-12")
        }
        val repo = FuelPriceRepository(listOf(cityLevel), citySnapshot = snapshot)
        val info = repo.fetch(FuelLocation(FuelRegions.bySlug("yunnan")!!, "红河"))!!
        assertEquals(9.19, info.price92!!, 1e-9)
        assertFalse(info.cityEstimated)
    }

    // ---------------- 多源回退顺序 ----------------

    @Test
    fun `default sources use the live static datasets first and the retired fanzbus last`() {
        // fanzbus 账号 2026-12-21 起 404；不能再挡在 oil-price 前面白等一次请求。
        assertEquals(
            listOf("oil-price-json", "oilpulse-json", "vvhan-json", "oioweb-json", "tenapi-json", "fanzbus-json"),
            FuelPriceRepository.defaultSources().map { it.id },
        )
    }

    @Test
    fun `repository falls back to next source when one fails`() = runBlocking {
        val failing = object : FuelPriceSource {
            override val id = "bad"
            override suspend fun fetch(location: FuelLocation): FuelPriceInfo? = error("network down")
        }
        val empty = object : FuelPriceSource {
            override val id = "empty"
            override suspend fun fetch(location: FuelLocation): FuelPriceInfo? = null
        }
        val good = object : FuelPriceSource {
            override val id = "good"
            override suspend fun fetch(location: FuelLocation): FuelPriceInfo? =
                FuelPriceInfo("北京", price92 = 7.45)
        }
        val repo = FuelPriceRepository(listOf(failing, empty, good))
        val info = repo.fetch(FuelLocation())!!
        assertEquals("good", info.source)
        assertEquals(7.45, info.price92!!, 1e-9)
    }

    @Test
    fun `repository returns null when all sources fail`() = runBlocking {
        val repo = FuelPriceRepository(
            listOf(
                object : FuelPriceSource {
                    override val id = "bad"
                    override suspend fun fetch(location: FuelLocation): FuelPriceInfo? = error("down")
                },
            ),
        )
        assertNull(repo.fetch(FuelLocation()))
        assertTrue(repo.referenceInfo(FuelLocation()).isFallback)
    }

    // ---------------- 缓存与刷新周期 ----------------

    @Test
    fun `cache is fresh within the same day and stale after midnight`() {
        val zone = ZoneId.of("Asia/Shanghai")
        fun millis(y: Int, m: Int, d: Int, h: Int, min: Int) =
            java.time.ZonedDateTime.of(y, m, d, h, min, 0, 0, zone).toInstant().toEpochMilli()
        val fetched = millis(2026, 11, 10, 9, 0)
        assertFalse(FuelPriceCache.isStale(fetched, millis(2026, 11, 10, 23, 59), zone))
        assertTrue(FuelPriceCache.isStale(fetched, millis(2026, 11, 11, 0, 1), zone))
        assertTrue(FuelPriceCache.isStale(0L, millis(2026, 11, 10, 12, 0), zone))
    }

    @Test
    fun `cache entry round trips through json`() {
        val cached = CachedFuelPrice(
            info = FuelPriceInfo("北京", price92 = 7.45, nextAdjustmentText = "11 月 12 日 24 时", trend = "上调"),
            fetchedAtMillis = 1_700_000_000_000L,
            version = FuelPriceCache.CACHE_VERSION,
        )
        val decoded = FuelPriceCache.decode(FuelPriceCache.encode(cached))
        assertNotNull(decoded)
        assertEquals(7.45, decoded!!.info.price92!!, 1e-9)
        assertEquals("上调", decoded.info.trend)
        assertEquals(1_700_000_000_000L, decoded.fetchedAtMillis)
    }

    @Test
    fun `cache decode tolerates garbage`() {
        assertNull(FuelPriceCache.decode("not json"))
    }

    @Test
    fun `legacy cache without version is rejected so upgrades refetch`() {
        // 0.36.0 及更早版本没有 version 字段（旧数据源 qiyoujiage）：升级后必须视为失效。
        val legacy = """{"info":{"regionName":"北京","price92":8.89},"fetchedAtMillis":1794279667005}"""
        assertNull(FuelPriceCache.decode(legacy))
    }
}
