package com.milenote.android.data.fuelprice

import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/** 中石化返回的一个价区：价区描述里的城市共用同一组 92/95/98/0# 价格。 */
internal data class SinopecZone(
    val areaId: Int,
    val name: String,
    val desc: String,
    val price92: Double? = null,
    val price95: Double? = null,
    val price98: Double? = null,
    val price0: Double? = null,
)

/**
 * 一个城市需要取的价区 id。
 *
 * 一般汽油、柴油同属一个价区；陕西例外——汽油分「中北部 / 陕南」、柴油分「西安绕城内 /
 * 其他地区」，两张表分开，所以按标号各取一个。
 */
internal data class SinopecZoneIds(val gas: Int, val diesel: Int = gas)

/** 价区数据来源；生产走 [SinopecCityZoneProvider]，测试可注入假实现。 */
internal fun interface CityZoneProvider {
    suspend fun zonesFor(provinceName: String): List<SinopecZone>?
}

/**
 * 中石化销售公司油价查询平台的价区接口（方案 A）。
 *
 * 网页自己用的 `POST /yjkqiantai/data/switchProvince` 会返回该省 `data.area`：
 * - `areaCheck.AREA_NAME / AREA_DESC`：价区名与适用城市（如云南三价区 = 昭通、红河、文山、大理）；
 * - `areaData.GAS_92 / GAS_95 / GAS_98`（或中石化「爱跑 98」的 `AIPAO_GAS_98`）与
 *   `CHECHAI_0`（0 号车用柴油）。
 *
 * 没有公开文档、也不需要账号，实测一次 POST 就返回整省价区（约 5 KB）。接口可能变，
 * 失败 / 结构不对时上层退回省级价，不影响现有卡片。
 */
internal class SinopecCityZoneProvider(
    private val client: OkHttpClient = FuelPriceRepository.defaultClient(),
    private val today: () -> LocalDate = { LocalDate.now(FuelPriceRepository.SHANGHAI) },
) : CityZoneProvider {

    /** 同省同一天只请求一次（切换城市 / 重复刷新不再发网）。 */
    private val cached = ConcurrentHashMap<String, Pair<LocalDate, List<SinopecZone>>>()

    override suspend fun zonesFor(provinceName: String): List<SinopecZone>? {
        val provinceId = SinopecCityZones.provinceId(provinceName) ?: return null
        val day = today()
        cached[provinceName]?.takeIf { it.first == day }?.let { return it.second }
        val body = runCatching { fetchZonesBody(provinceId) }.getOrNull() ?: return null
        val zones = parseSinopecZones(body) ?: return null
        if (zones.isEmpty()) return null
        cached[provinceName] = day to zones
        return zones
    }

    private fun fetchZonesBody(provinceId: String): String {
        val request = Request.Builder()
            .url(SWITCH_PROVINCE_URL)
            .header("User-Agent", FuelPriceRepository.USER_AGENT)
            .header("Accept", "application/json")
            .header("Origin", ORIGIN)
            .header("Referer", "$ORIGIN/yjkqiantai/")
            .post("""{"provinceId":"$provinceId"}""".toRequestBody(JSON_MEDIA_TYPE))
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code}")
            return response.body?.string() ?: error("empty body")
        }
    }

    private companion object {
        const val SWITCH_PROVINCE_URL =
            "https://cx.sinopecsales.com/yjkqiantai/data/switchProvince"
        const val ORIGIN = "https://cx.sinopecsales.com"
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}

/**
 * 解析 `switchProvince` 响应里的 `data.area`；不是预期结构（HTML、风控页、空数组）返回 null。
 *
 * 单资源价的省 `area` 是空数组、价格在 `provinceData` 里——这种省没有城市差价，不需要价区。
 */
internal fun parseSinopecZones(body: String?): List<SinopecZone>? {
    if (body.isNullOrBlank()) return null
    val root = runCatching { Json.parseToJsonElement(body) as? JsonObject }.getOrNull() ?: return null
    val data = root["data"] as? JsonObject ?: return null
    val areas = data["area"] as? JsonArray ?: return null

    fun JsonObject.text(key: String): String? = (get(key) as? JsonPrimitive)
        ?.takeIf { it !is JsonNull }
        ?.content
        ?.trim()
        ?.takeIf { it.isNotEmpty() }

    fun JsonObject.price(key: String): Double? =
        text(key)?.toDoubleOrNull()?.takeIf { it in 2.0..20.0 }

    return areas.mapNotNull { element ->
        val obj = element as? JsonObject ?: return@mapNotNull null
        val check = obj["areaCheck"] as? JsonObject ?: return@mapNotNull null
        val id = check.text("AREA_ID")?.toIntOrNull() ?: return@mapNotNull null
        val price = obj["areaData"] as? JsonObject
        SinopecZone(
            areaId = id,
            name = check.text("AREA_NAME").orEmpty(),
            desc = check.text("AREA_DESC").orEmpty(),
            price92 = price?.price("GAS_92"),
            price95 = price?.price("GAS_95"),
            price98 = price?.price("GAS_98") ?: price?.price("AIPAO_GAS_98"),
            price0 = price?.price("CHECHAI_0"),
        )
    }
}

/**
 * 把中石化价区价叠到一份省级 [FuelPriceInfo] 上。
 *
 * 在 `[FuelRegions.shortCityName]` 之后的城市名查表（红河哈尼族彝族自治州 → 红河），
 * 查不到价区 / 价区里没有这个 id 时原样返回——上层继续显示省级价。
 * 雷区：`cityLevel` 已经为 true（老 fanzbus 快照推算过 / 别的城市级源）就不覆盖。
 */
internal fun applySinopecZonePrice(
    info: FuelPriceInfo,
    provinceName: String,
    cityName: String?,
    zones: List<SinopecZone>,
): FuelPriceInfo {
    if (info.cityLevel) return info
    val ids = SinopecCityZones.zoneIdsFor(provinceName, cityName) ?: return info
    val gas = zones.firstOrNull { it.areaId == ids.gas }
    val diesel = zones.firstOrNull { it.areaId == ids.diesel }
    if (gas == null && diesel == null) return info

    val price92 = gas?.price92 ?: info.price92
    val price95 = gas?.price95 ?: info.price95
    val price98 = gas?.price98 ?: info.price98
    val price0 = diesel?.price0 ?: info.price0
    if (price92 == info.price92 && price95 == info.price95 &&
        price98 == info.price98 && price0 == info.price0
    ) {
        return info
    }
    return info.copy(
        price92 = price92,
        price95 = price95,
        price98 = price98,
        price0 = price0,
        cityLevel = true,
    )
}

/**
 * 城市 → 中石化价区 id 的映射（2026-12-21 从接口的价区描述 + 各省价区表整理）。
 *
 * 城市名用 [FuelRegions.shortCityName] 归一后的结果。接口的 `AREA_DESC` 有 4 个省是空的
 * （青海、四川一价区、西藏阿里/昌都…）或只写片区（陕西），所以这里直接给完整的表，
 * 不解析自由文本。价区调整时更新这张表即可；id 对不上时自动回退省级价。
 *
 * 黑龙江只列了中石化公布价区价的城市（其他城市接口自己说「以当地油站实际价格为准」），
 * 查不到的城市不猜价。青海的格尔木按县级市列出，其余按地州。
 */
internal object SinopecCityZones {

    /** 有价区的 8 个省 → 接口用的省 id。 */
    private val PROVINCE_IDS: Map<String, String> = mapOf(
        "内蒙古" to "15",
        "黑龙江" to "23",
        "四川" to "51",
        "贵州" to "52",
        "云南" to "53",
        "西藏" to "54",
        "陕西" to "61",
        "青海" to "63",
    )

    /** 汽油价区（城市 → AREA_ID）。 */
    private val GAS_ZONE_BY_CITY: Map<String, Map<String, Int>> = mapOf(
        "内蒙古" to mapOf(
            "呼和浩特" to 15002, "包头" to 15002, "鄂尔多斯" to 15002, "巴彦淖尔" to 15002,
            "乌兰察布" to 15002, "乌海" to 15002, "阿拉善" to 15002,
            "赤峰" to 15001, "锡林郭勒" to 15001, "通辽" to 15001, "呼伦贝尔" to 15001,
            "兴安" to 15001,
        ),
        "黑龙江" to mapOf(
            "哈尔滨" to 23002, "牡丹江" to 23002, "大庆" to 23002, "鸡西" to 23002,
            "七台河" to 23002,
            "齐齐哈尔" to 23001, "佳木斯" to 23001, "绥化" to 23001,
        ),
        "四川" to mapOf(
            "成都" to 51003, "自贡" to 51003, "泸州" to 51003, "德阳" to 51003, "绵阳" to 51003,
            "广元" to 51003, "遂宁" to 51003, "内江" to 51003, "乐山" to 51003, "南充" to 51003,
            "眉山" to 51003, "宜宾" to 51003, "广安" to 51003, "达州" to 51003, "雅安" to 51003,
            "巴中" to 51003, "资阳" to 51003, "阿坝" to 51003, "甘孜" to 51003,
            "凉山" to 51002, "攀枝花" to 51002,
        ),
        "贵州" to mapOf(
            "贵阳" to 52003,
            "安顺" to 52002, "黔南" to 52002,
            "遵义" to 52001, "铜仁" to 52001, "毕节" to 52001, "六盘水" to 52001,
            "黔东南" to 52001, "黔西南" to 52001,
        ),
        "云南" to mapOf(
            "昆明" to 53005,
            "曲靖" to 53004, "楚雄" to 53004, "玉溪" to 53004,
            "昭通" to 53003, "红河" to 53003, "文山" to 53003, "大理" to 53003,
            "普洱" to 53002, "保山" to 53002, "丽江" to 53002,
            "西双版纳" to 53001, "德宏" to 53001, "迪庆" to 53001, "怒江" to 53001,
            "临沧" to 53001,
        ),
        "西藏" to mapOf(
            "拉萨" to 54001, "日喀则" to 54001, "山南" to 54001, "林芝" to 54001, "那曲" to 54001,
            "昌都" to 54002,
            "阿里" to 54003,
        ),
        "陕西" to mapOf(
            "西安" to 61008, "铜川" to 61008, "宝鸡" to 61008, "咸阳" to 61008, "渭南" to 61008,
            "延安" to 61008, "榆林" to 61008,
            "汉中" to 61007, "安康" to 61007, "商洛" to 61007,
        ),
        "青海" to mapOf(
            "西宁" to 63003, "海东" to 63003, "格尔木" to 63003,
            "海南" to 63002, "海西" to 63002, "海北" to 63002, "黄南" to 63002,
            "玉树" to 63001, "果洛" to 63001,
        ),
    )

    /** 只有陕西的柴油价区与汽油价区不是同一张表（柴油按「西安绕城内 / 其他地区」分）。 */
    private val DIESEL_ZONE_BY_CITY: Map<String, Map<String, Int>> = mapOf(
        "陕西" to mapOf(
            "西安" to 61006,
            "铜川" to 61005, "宝鸡" to 61005, "咸阳" to 61005, "渭南" to 61005,
            "延安" to 61005, "榆林" to 61005, "汉中" to 61005, "安康" to 61005,
            "商洛" to 61005,
        ),
    )

    /** 只有这 8 个省有价区，其它省不要发价区请求。 */
    fun provinceId(provinceName: String): String? = PROVINCE_IDS[provinceName]

    /** 城市归一后查汽油 / 柴油价区 id；查不到（或省份无多价区）返回 null。 */
    fun zoneIdsFor(provinceName: String, cityName: String?): SinopecZoneIds? {
        val city = cityName?.takeIf { it.isNotBlank() }?.let(FuelRegions::shortCityName)
            ?: return null
        val gas = GAS_ZONE_BY_CITY[provinceName]?.get(city) ?: return null
        val diesel = DIESEL_ZONE_BY_CITY[provinceName]?.get(city) ?: gas
        return SinopecZoneIds(gas = gas, diesel = diesel)
    }
}
