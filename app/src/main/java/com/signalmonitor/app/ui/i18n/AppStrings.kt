package com.signalmonitor.app.ui.i18n

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import com.signalmonitor.app.model.AppLanguage
import com.signalmonitor.app.model.RadioGeneration
import com.signalmonitor.app.model.SatelliteConstellation
import com.signalmonitor.app.model.SignalQuality
import java.util.Locale

@Immutable
data class GlossaryEntry(
    val title: String,
    val body: String
)

/**
 * Full multi-language string catalog supporting Simplified Chinese, Traditional Chinese,
 * English, and Japanese with zero-restart instant CompositionLocal switching.
 */
@Immutable
data class AppStrings(
    val appTitle: String,
    val demoBadge: String,
    val pausedBadge: String,
    val cdResume: String,
    val cdPause: String,
    val cdCopyReport: String,
    val cdRefresh: String,
    val cdSettings: String,
    val cdBack: String,
    val cdHelp: String,
    // Tabs
    val simTabLabel: (Int) -> String,
    val satelliteTabLabel: String,
    val noSimLabel: String,
    val searchingLabel: String,
    val satCountShort: (Int, Int) -> String,
    // Copy toasts
    val copiedSimReport: (Int) -> String,
    val copiedSatReport: String,
    val copiedCoordsToast: String,
    // Permissions & empty states
    val permTitle: String,
    val permSubtitle: String,
    val permBody: String,
    val btnGrantPerm: String,
    val btnOpenAppSettings: String,
    val btnViewDemo: String,
    val emptySimTitle: (Int) -> String,
    val emptySimBody: String,
    val btnEnableDemo: String,
    // Hero SIM card
    val dataSimBadge: String,
    val roamingBadge: String,
    val simSlotMeta: (Int, String, String) -> String,
    val signalQualityBadge: (SignalQuality) -> String,
    val mobileSpeedTitle: String,
    // RSRP chart
    val rsrpChartTitle: String,
    val rsrpChartStats: (Int, Int, Int) -> String,
    val rsrpChartCollecting: String,
    val rsrpChartRef: String,
    // 5G NR & 4G LTE Cards
    val nrCardTitle: String,
    val nrActiveBadge: String,
    val notCampedBadge: String,
    val nrEmptyText: (String) -> String,
    val lteCardTitle: String,
    val lteCardNsaTitle: String,
    val lteActiveBadge: String,
    val lteEmptyText: String,
    val labelSsRsrpLong: String,
    val labelRsrpLong: String,
    val labelBand5g: String,
    val labelBand4g: String,
    val labelCenterFreq: String,
    val labelDownlinkFreq: String,
    val labelNrArfcn: String,
    val labelEarfcn: String,
    val labelDuplex: String,
    val labelBandwidth: String,
    val labelPci: String,
    val labelTac: String,
    val labelGnbId: String,
    val labelNci: String,
    val labelEnbSector: String,
    val labelCqi: String,
    val labelTaDistance: String,
    // Neighbors
    val neighborsTitle: (Int) -> String,
    val expandAll: String,
    val collapse: String,
    // Glossary
    val glossaryTitle: String,
    val glossaryItems: List<GlossaryEntry>,
    // Satellite page
    val gnssOverviewTitle: String,
    val gnssUpdatedMeta: (String, Float?) -> String,
    val fixLocked: String,
    val fixSearching: String,
    val visibleSatUnit: String,
    val usedInFixLabel: String,
    val avgCn0Label: String,
    val countSatUnit: (Int) -> String,
    val gpsCoordsLabel: String,
    val altitudeLabel: String,
    val speedLabel: String,
    val ttffLabel: String,
    val tapToCopyHint: String,
    val groupSectionHint: String,
    val showAll: String,
    val groupUsedTotal: (Int, Int) -> String,
    val skyPlotTitle: String,
    val headingReadout: (Int, String) -> String,
    val noCompassSensor: String,
    val trueNorthTag: String,
    val magneticNorthTag: String,
    val northUpLockLabel: String,
    val headingUpLabel: String,
    val compassCalibrateWarning: String,
    val legendUsed: String,
    val legendTracking: String,
    val legendElevation: String,
    val northShort: String,
    val eastShort: String,
    val southShort: String,
    val westShort: String,
    val cardinals8: List<String>, // N, NE, E, SE, S, SW, W, NW
    val satListTitleAll: (Int) -> String,
    val satListTitleFiltered: (String, Int) -> String,
    val filterUsedOnly: String,
    val gpsDisabledTitle: String,
    val gpsSearchingTitle: String,
    val gpsEmptyBody: String,
    val btnOpenLocationSettings: String,
    val btnPreviewDemo: String,
    val satElevAzim: (Int, Int, String) -> String,
    val satUsedTag: String,
    val satTrackTag: String,
    // Satellite detail bottom sheet
    val satDetailTitle: String,
    val satDetailCarrierFreq: String,
    val satDetailElev: String,
    val satDetailAzim: String,
    val satDetailCn0: String,
    val satDetailEphemeris: String,
    val satDetailAlmanac: String,
    val satDetailFixStatus: String,
    val yesLabel: String,
    val noLabel: String,
    // Settings
    val settingsTitle: String,
    val sectionAppearance: String,
    val followSystemTitle: String,
    val followSystemOnSub: (Boolean) -> String,
    val followSystemOffSub: String,
    val darkModeTitle: String,
    val darkModeOnSub: String,
    val darkModeOffSub: String,
    val darkModeSystemSub: (Boolean) -> String,
    val monetTitle: String,
    val monetUnsupportedSub: String,
    val monetOnSub: String,
    val monetOffSub: String,
    val currentPaletteLabel: String,
    val languageTitle: String,
    val languageFollowSystemLabel: String,
    val languageSub: (String) -> String,
    val sectionMonitoring: String,
    val refreshIntervalTitle: String,
    val refreshIntervalSub: String,
    val secondsUnit: (Int) -> String,
    val keepScreenOnTitle: String,
    val keepScreenOnSubOn: String,
    val keepScreenOnSubOff: String,
    val demoModeTitle: String,
    val demoModeSub: String,
    val sectionAbout: String,
    val aboutDesc: String,
    // Enum label resolvers
    val qualityLabel: (SignalQuality) -> String,
    val generationLabel: (RadioGeneration) -> String,
    val constellationTitle: (SatelliteConstellation) -> String
) {
    fun azimuthToCardinal(azimuthDegrees: Float): String {
        val norm = ((azimuthDegrees % 360f) + 360f) % 360f
        val idx = (((norm + 22.5f) / 45f).toInt()) % 8
        return cardinals8[idx]
    }
}

val LocalAppStrings = staticCompositionLocalOf { StringsZhCn }

fun resolveAppStrings(
    language: AppLanguage,
    systemLocale: Locale = Locale.getDefault()
): AppStrings = when (language) {
    AppLanguage.ZH_CN -> StringsZhCn
    AppLanguage.ZH_TW -> StringsZhTw
    AppLanguage.EN -> StringsEn
    AppLanguage.JA -> StringsJa
    AppLanguage.SYSTEM -> {
        val lang = systemLocale.language.lowercase(Locale.ROOT)
        val country = systemLocale.country.uppercase(Locale.ROOT)
        val script = systemLocale.script
        when {
            lang == "ja" -> StringsJa
            lang == "zh" && (script.equals("Hant", true) || country in setOf("TW", "HK", "MO")) -> StringsZhTw
            lang == "zh" -> StringsZhCn
            else -> StringsEn
        }
    }
}

val StringsZhCn: AppStrings = AppStrings(
    appTitle = "SkyCell",
    demoBadge = "演示",
    pausedBadge = "已暂停",
    cdResume = "继续采集",
    cdPause = "暂停采集",
    cdCopyReport = "复制诊断报告",
    cdRefresh = "刷新信号",
    cdSettings = "设置",
    cdBack = "返回",
    cdHelp = "参数说明",
    simTabLabel = { "卡 $it" },
    satelliteTabLabel = "卫星",
    noSimLabel = "未插卡",
    searchingLabel = "搜星中",
    satCountShort = { used, total -> "$used/$total 颗" },
    copiedSimReport = { "已复制卡 $it 射频诊断报告" },
    copiedSatReport = "已复制卫星信号监测报告",
    copiedCoordsToast = "已复制 GPS 经纬度坐标",
    permTitle = "需要授予基站与电话权限",
    permSubtitle = "用于读取卡 1 / 卡 2 频段参数与卫星定位信号",
    permBody = "Android 系统要求授予「电话状态」与「精确定位」权限后，应用才能读取各 SIM 卡的 RSRP、频段、ARFCN、PCI 与 GNSS 卫星信息。所有数据仅在本地展示。",
    btnGrantPerm = "授予权限",
    btnOpenAppSettings = "应用权限设置",
    btnViewDemo = "查看演示数据",
    emptySimTitle = { "卡 $it 未检测到 SIM 卡" },
    emptySimBody = "请插入有效 SIM 卡，或左右滑动切换到另一张卡或卫星页面。",
    btnEnableDemo = "开启演示数据",
    dataSimBadge = "数据卡",
    roamingBadge = "漫游",
    simSlotMeta = { slot, plmn, time -> "卡槽 $slot · PLMN $plmn · 更新于 $time" },
    signalQualityBadge = { q -> "信号${StringsZhCn.qualityLabel(q)}" },
    mobileSpeedTitle = "移动数据实时速率",
    rsrpChartTitle = "RSRP 实时波动",
    rsrpChartStats = { max, avg, min -> "最高 $max / 均值 $avg / 最低 $min dBm" },
    rsrpChartCollecting = "正在采集实时信号样本...",
    rsrpChartRef = "参考线：-80 / -100 / -120 dBm",
    nrCardTitle = "5G NR 频段参数",
    nrActiveBadge = "5G 活跃",
    notCampedBadge = "未驻留",
    nrEmptyText = { gen -> "当前卡槽未检测到 5G NR 小区（$gen）" },
    lteCardTitle = "4G LTE 频段参数",
    lteCardNsaTitle = "4G LTE 频段参数 (NSA 锚点)",
    lteActiveBadge = "4G 活跃",
    lteEmptyText = "当前卡槽未检测到 4G LTE 小区（纯 5G SA 或无 4G 信号）",
    labelSsRsrpLong = "SS-RSRP (同步参考信号接收功率)",
    labelRsrpLong = "RSRP (参考信号接收功率)",
    labelBand5g = "5G 频段 (Band)",
    labelBand4g = "4G 频段 (Band)",
    labelCenterFreq = "中心频率",
    labelDownlinkFreq = "下行中心频率",
    labelNrArfcn = "5G 频点 (NR-ARFCN)",
    labelEarfcn = "频点 (EARFCN)",
    labelDuplex = "双工模式",
    labelBandwidth = "载波带宽",
    labelPci = "物理小区 (PCI)",
    labelTac = "跟踪区码 (TAC)",
    labelGnbId = "gNodeB ID",
    labelNci = "小区标识 (NCI)",
    labelEnbSector = "eNodeB / 扇区",
    labelCqi = "信道质量 (CQI)",
    labelTaDistance = "TA / 基站估算距离",
    neighborsTitle = { n -> "周边邻区 ($n，按信号强度排序)" },
    expandAll = "展开全部",
    collapse = "收起",
    glossaryTitle = "4G / 5G 射频参数参考手册",
    glossaryItems = listOf(
        GlossaryEntry("RSRP / SS-RSRP（信号强度，dBm）", "衡量基站参考信号接收功率，数值越大越好：≥ -85 极佳，-85~-95 良好，-95~-105 一般，-105~-115 较弱，< -115 极差。"),
        GlossaryEntry("RSRQ / SS-RSRQ（信号质量，dB）", "综合信号强度与干扰/负载水平。通常 ≥ -10 dB 表现优良，低于 -15 dB 表示周边同频干扰或小区负载较高。"),
        GlossaryEntry("SINR / RSSNR（信噪比，dB）", "有用信号与噪声干扰之比，直接决定下载峰值速率。≥ 20 dB 极佳，10~20 dB 良好，< 0 dB 吞吐会明显下降。"),
        GlossaryEntry("频段（Band）与频点（EARFCN / NR-ARFCN）", "低频（如 n28/B8 700~900MHz）穿墙强；中高频（如 n78 3.5GHz、n41 2.6GHz）带宽大、速率高。"),
        GlossaryEntry("PCI / TAC / eNodeB / gNodeB", "PCI 为物理小区标识；TAC 为跟踪区码；eNodeB（4G）与 gNodeB（5G）用于唯一定位当前连接的物理基站。"),
        GlossaryEntry("TA（时间提前量与估算距离）", "在 4G LTE 下每 1 单位 TA 约对应 78.12 米，可用于粗略估算手机与基站的直线距离。")
    ),
    gnssOverviewTitle = "GNSS 卫星总览",
    gnssUpdatedMeta = { time, acc ->
        if (acc != null) "更新于 $time · 定位精度 ${String.format(Locale.US, "%.1f", acc)} m" else "更新于 $time"
    },
    fixLocked = "已定位",
    fixSearching = "搜星中",
    visibleSatUnit = "颗可见卫星",
    usedInFixLabel = "已参与定位",
    avgCn0Label = "平均载噪比",
    countSatUnit = { "$it 颗" },
    gpsCoordsLabel = "当前位置坐标",
    altitudeLabel = "海拔",
    speedLabel = "速度",
    ttffLabel = "首次定位",
    tapToCopyHint = "点击复制",
    groupSectionHint = "按国家和星系分类（点击可筛选）",
    showAll = "显示全部",
    groupUsedTotal = { used, total -> "已定位 $used / 共 $total 颗" },
    skyPlotTitle = "卫星方位图",
    headingReadout = { deg, dir -> "朝向 ${deg.toString().padStart(3, '0')}° $dir" },
    noCompassSensor = "无指南针传感器",
    trueNorthTag = "真北",
    magneticNorthTag = "磁北",
    northUpLockLabel = "正北固定",
    headingUpLabel = "随动旋转",
    compassCalibrateWarning = "磁场受干扰，请以「8」字挥动手机校准指南针",
    legendUsed = "实心: 已定位",
    legendTracking = "空心: 观测中",
    legendElevation = "外圈 0° · 中心天顶 90°",
    northShort = "北",
    eastShort = "东",
    southShort = "南",
    westShort = "西",
    cardinals8 = listOf("北", "东北", "东", "东南", "南", "西南", "西", "西北"),
    satListTitleAll = { "卫星列表 ($it 颗)" },
    satListTitleFiltered = { name, n -> "$name ($n 颗)" },
    filterUsedOnly = "仅看已定位",
    gpsDisabledTitle = "系统位置服务 / GPS 未开启",
    gpsSearchingTitle = "正在搜索天空卫星信号...",
    gpsEmptyBody = "建议在靠窗或室外开阔处等待数秒以捕获北斗、GPS 等卫星，也可开启演示模式预览。",
    btnOpenLocationSettings = "开启系统定位",
    btnPreviewDemo = "开启演示模式预览",
    satElevAzim = { el, az, dir -> "仰角 ${el}° · 方位 ${az}° ($dir)" },
    satUsedTag = "定位",
    satTrackTag = "观测",
    satDetailTitle = "卫星详细参数",
    satDetailCarrierFreq = "载波频率 / 频段",
    satDetailElev = "仰角 (Elevation)",
    satDetailAzim = "方位角 (Azimuth)",
    satDetailCn0 = "载噪比 (C/N0)",
    satDetailEphemeris = "星历数据 (Ephemeris)",
    satDetailAlmanac = "历书数据 (Almanac)",
    satDetailFixStatus = "定位状态",
    yesLabel = "已获取",
    noLabel = "未获取",
    settingsTitle = "设置",
    sectionAppearance = "外观与语言",
    followSystemTitle = "暗色模式跟随系统",
    followSystemOnSub = { isDark -> if (isDark) "当前随系统启用深色主题" else "当前随系统启用浅色主题" },
    followSystemOffSub = "已关闭，由下方开关手动控制",
    darkModeTitle = "暗色模式",
    darkModeOnSub = "已手动开启深色主题",
    darkModeOffSub = "已手动使用浅色主题",
    darkModeSystemSub = { isDark -> "跟随系统中（当前${if (isDark) "深色" else "浅色"}），点击可手动切换" },
    monetTitle = "莫奈取色",
    monetUnsupportedSub = "需要 Android 12 及以上系统，当前使用默认主题",
    monetOnSub = "已开启 Material You 壁纸动态取色",
    monetOffSub = "已关闭，使用默认 Material 3 翡翠配色",
    currentPaletteLabel = "当前调色板",
    languageTitle = "界面语言",
    languageFollowSystemLabel = "跟随系统",
    languageSub = { current -> "当前：$current（切换立即生效）" },
    sectionMonitoring = "信号采集",
    refreshIntervalTitle = "自动刷新间隔",
    refreshIntervalSub = "控制实时采集基站频段与 RSRP 数据的频率",
    secondsUnit = { "$it 秒" },
    keepScreenOnTitle = "保持屏幕常亮",
    keepScreenOnSubOn = "已开启，外场走测与搜星期间不自动熄屏",
    keepScreenOnSubOff = "已关闭，遵循系统自动休眠设置",
    demoModeTitle = "演示模式",
    demoModeSub = "模拟卡 1 (5G SA)、卡 2 (5G NSA) 及多国卫星（北斗/GPS/伽利略等）实时数据",
    sectionAbout = "关于",
    aboutDesc = "支持双卡 4G/5G 频段解析、多国 GNSS 卫星监控、真北倾角补偿方位图，内置类澎湃 OS 物理弹簧动效。",
    qualityLabel = { q ->
        when (q) {
            SignalQuality.EXCELLENT -> "极佳"
            SignalQuality.GOOD -> "良好"
            SignalQuality.FAIR -> "一般"
            SignalQuality.POOR -> "较弱"
            SignalQuality.VERY_POOR -> "极差"
            SignalQuality.UNKNOWN -> "未知"
        }
    },
    generationLabel = { g ->
        when (g) {
            RadioGeneration.NO_SERVICE -> "无服务"
            else -> g.shortLabel
        }
    },
    constellationTitle = { c ->
        when (c) {
            SatelliteConstellation.BEIDOU -> "🇨🇳 中国 · 北斗"
            SatelliteConstellation.GPS -> "🇺🇸 美国 · GPS"
            SatelliteConstellation.GLONASS -> "🇷🇺 俄罗斯 · 格洛纳斯"
            SatelliteConstellation.GALILEO -> "🇪🇺 欧盟 · 伽利略"
            SatelliteConstellation.QZSS -> "🇯🇵 日本 · 准天顶"
            SatelliteConstellation.NAVIC -> "🇮🇳 印度 · NavIC"
            SatelliteConstellation.SBAS -> "🌐 国际 · SBAS 增强"
            SatelliteConstellation.UNKNOWN -> "🛰️ 未知 · 其他卫星"
        }
    }
)

val StringsZhTw: AppStrings = AppStrings(
    appTitle = "SkyCell",
    demoBadge = "演示",
    pausedBadge = "已暫停",
    cdResume = "繼續採集",
    cdPause = "暫停採集",
    cdCopyReport = "複製診斷報告",
    cdRefresh = "重新整理訊號",
    cdSettings = "設定",
    cdBack = "返回",
    cdHelp = "參數說明",
    simTabLabel = { "卡 $it" },
    satelliteTabLabel = "衛星",
    noSimLabel = "未插卡",
    searchingLabel = "搜星中",
    satCountShort = { used, total -> "$used/$total 顆" },
    copiedSimReport = { "已複製卡 $it 射頻診斷報告" },
    copiedSatReport = "已複製衛星訊號監測報告",
    copiedCoordsToast = "已複製 GPS 經緯度座標",
    permTitle = "需要授予基地台與電話權限",
    permSubtitle = "用於讀取卡 1 / 卡 2 頻段參數與衛星定位訊號",
    permBody = "Android 系統要求授予「電話狀態」與「精確定位」權限後，應用才能讀取各 SIM 卡的 RSRP、頻段、ARFCN、PCI 與 GNSS 衛星資訊。所有資料僅在本地顯示。",
    btnGrantPerm = "授予權限",
    btnOpenAppSettings = "應用權限設定",
    btnViewDemo = "查看演示資料",
    emptySimTitle = { "卡 $it 未偵測到 SIM 卡" },
    emptySimBody = "請插入有效 SIM 卡，或左右滑動切換至另一張卡或衛星頁面。",
    btnEnableDemo = "開啟演示資料",
    dataSimBadge = "數據卡",
    roamingBadge = "漫遊",
    simSlotMeta = { slot, plmn, time -> "卡槽 $slot · PLMN $plmn · 更新於 $time" },
    signalQualityBadge = { q -> "訊號${StringsZhTw.qualityLabel(q)}" },
    mobileSpeedTitle = "行動數據即時速率",
    rsrpChartTitle = "RSRP 即時波動",
    rsrpChartStats = { max, avg, min -> "最高 $max / 均值 $avg / 最低 $min dBm" },
    rsrpChartCollecting = "正在採集即時訊號樣本...",
    rsrpChartRef = "參考線：-80 / -100 / -120 dBm",
    nrCardTitle = "5G NR 頻段參數",
    nrActiveBadge = "5G 活躍",
    notCampedBadge = "未駐留",
    nrEmptyText = { gen -> "目前卡槽未偵測到 5G NR 小區（$gen）" },
    lteCardTitle = "4G LTE 頻段參數",
    lteCardNsaTitle = "4G LTE 頻段參數 (NSA 錨點)",
    lteActiveBadge = "4G 活躍",
    lteEmptyText = "目前卡槽未偵測到 4G LTE 小區（純 5G SA 或無 4G 訊號）",
    labelSsRsrpLong = "SS-RSRP (同步參考訊號接收功率)",
    labelRsrpLong = "RSRP (參考訊號接收功率)",
    labelBand5g = "5G 頻段 (Band)",
    labelBand4g = "4G 頻段 (Band)",
    labelCenterFreq = "中心頻率",
    labelDownlinkFreq = "下行中心頻率",
    labelNrArfcn = "5G 頻點 (NR-ARFCN)",
    labelEarfcn = "頻點 (EARFCN)",
    labelDuplex = "雙工模式",
    labelBandwidth = "載波頻寬",
    labelPci = "實體小區 (PCI)",
    labelTac = "追蹤區碼 (TAC)",
    labelGnbId = "gNodeB ID",
    labelNci = "小區識別 (NCI)",
    labelEnbSector = "eNodeB / 扇區",
    labelCqi = "通道品質 (CQI)",
    labelTaDistance = "TA / 基地台估算距離",
    neighborsTitle = { n -> "周邊鄰區 ($n，依訊號強度排序)" },
    expandAll = "展開全部",
    collapse = "收起",
    glossaryTitle = "4G / 5G 射頻參數參考手冊",
    glossaryItems = listOf(
        GlossaryEntry("RSRP / SS-RSRP（訊號強度，dBm）", "衡量基地台參考訊號接收功率，數值越大越好：≥ -85 極佳，-85~-95 良好，-95~-105 一般，-105~-115 較弱，< -115 極差。"),
        GlossaryEntry("RSRQ / SS-RSRQ（訊號品質，dB）", "綜合訊號強度與干擾/負載水準。通常 ≥ -10 dB 表現優良，低於 -15 dB 表示周邊同頻干擾或小區負載較高。"),
        GlossaryEntry("SINR / RSSNR（信噪比，dB）", "有用訊號與雜訊干擾之比，直接決定下載峰值速率。≥ 20 dB 極佳，10~20 dB 良好，< 0 dB 吞吐會明顯下降。"),
        GlossaryEntry("頻段（Band）與頻點（EARFCN / NR-ARFCN）", "低頻（如 n28/B8 700~900MHz）穿牆強；中高頻（如 n78 3.5GHz、n41 2.6GHz）頻寬大、速率高。"),
        GlossaryEntry("PCI / TAC / eNodeB / gNodeB", "PCI 為實體小區識別；TAC 為追蹤區碼；eNodeB（4G）與 gNodeB（5G）用於唯一定位目前連線的基地台。"),
        GlossaryEntry("TA（時間提前量與估算距離）", "在 4G LTE 下每 1 單位 TA 約對應 78.12 公尺，可用於粗略估算手機與基地台的直線距離。")
    ),
    gnssOverviewTitle = "GNSS 衛星總覽",
    gnssUpdatedMeta = { time, acc ->
        if (acc != null) "更新於 $time · 定位精度 ${String.format(Locale.US, "%.1f", acc)} m" else "更新於 $time"
    },
    fixLocked = "已定位",
    fixSearching = "搜星中",
    visibleSatUnit = "顆可見衛星",
    usedInFixLabel = "已參與定位",
    avgCn0Label = "平均載噪比",
    countSatUnit = { "$it 顆" },
    gpsCoordsLabel = "目前位置座標",
    altitudeLabel = "海拔",
    speedLabel = "速度",
    ttffLabel = "首次定位",
    tapToCopyHint = "點擊複製",
    groupSectionHint = "按國家與星系分類（點擊可篩選）",
    showAll = "顯示全部",
    groupUsedTotal = { used, total -> "已定位 $used / 共 $total 顆" },
    skyPlotTitle = "衛星方位圖",
    headingReadout = { deg, dir -> "朝向 ${deg.toString().padStart(3, '0')}° $dir" },
    noCompassSensor = "無指南針感測器",
    trueNorthTag = "真北",
    magneticNorthTag = "磁北",
    northUpLockLabel = "正北固定",
    headingUpLabel = "隨動旋轉",
    compassCalibrateWarning = "磁場受干擾，請以「8」字揮動手機校準指南針",
    legendUsed = "實心: 已定位",
    legendTracking = "空心: 觀測中",
    legendElevation = "外圈 0° · 中心天頂 90°",
    northShort = "北",
    eastShort = "東",
    southShort = "南",
    westShort = "西",
    cardinals8 = listOf("北", "東北", "東", "東南", "南", "西南", "西", "西北"),
    satListTitleAll = { "衛星列表 ($it 顆)" },
    satListTitleFiltered = { name, n -> "$name ($n 顆)" },
    filterUsedOnly = "僅看已定位",
    gpsDisabledTitle = "系統位置服務 / GPS 未開啟",
    gpsSearchingTitle = "正在搜尋天空衛星訊號...",
    gpsEmptyBody = "建議在靠窗或室外開闊處等待數秒以捕獲北斗、GPS 等衛星，亦可開啟演示模式預覽。",
    btnOpenLocationSettings = "開啟系統定位",
    btnPreviewDemo = "開啟演示模式預覽",
    satElevAzim = { el, az, dir -> "仰角 ${el}° · 方位 ${az}° ($dir)" },
    satUsedTag = "定位",
    satTrackTag = "觀測",
    satDetailTitle = "衛星詳細參數",
    satDetailCarrierFreq = "載波頻率 / 頻段",
    satDetailElev = "仰角 (Elevation)",
    satDetailAzim = "方位角 (Azimuth)",
    satDetailCn0 = "載噪比 (C/N0)",
    satDetailEphemeris = "星曆資料 (Ephemeris)",
    satDetailAlmanac = "曆書資料 (Almanac)",
    satDetailFixStatus = "定位狀態",
    yesLabel = "已取得",
    noLabel = "未取得",
    settingsTitle = "設定",
    sectionAppearance = "外觀與語言",
    followSystemTitle = "暗色模式跟隨系統",
    followSystemOnSub = { isDark -> if (isDark) "目前隨系統啟用深色主題" else "目前隨系統啟用淺色主題" },
    followSystemOffSub = "已關閉，由下方開關手動控制",
    darkModeTitle = "暗色模式",
    darkModeOnSub = "已手動開啟深色主題",
    darkModeOffSub = "已手動使用淺色主題",
    darkModeSystemSub = { isDark -> "跟隨系統中（目前${if (isDark) "深色" else "淺色"}），點擊可手動切換" },
    monetTitle = "莫奈取色",
    monetUnsupportedSub = "需要 Android 12 及以上系統，目前使用預設主題",
    monetOnSub = "已開啟 Material You 桌布動態取色",
    monetOffSub = "已關閉，使用預設 Material 3 翡翠配色",
    currentPaletteLabel = "目前調色板",
    languageTitle = "介面語言",
    languageFollowSystemLabel = "跟隨系統",
    languageSub = { current -> "目前：$current（切換立即生效）" },
    sectionMonitoring = "訊號採集",
    refreshIntervalTitle = "自動更新間隔",
    refreshIntervalSub = "控制即時採集基地台頻段與 RSRP 資料的頻率",
    secondsUnit = { "$it 秒" },
    keepScreenOnTitle = "保持螢幕常亮",
    keepScreenOnSubOn = "已開啟，外場實測與搜星期間不自動熄屏",
    keepScreenOnSubOff = "已關閉，遵循系統自動休眠設定",
    demoModeTitle = "演示模式",
    demoModeSub = "模擬卡 1 (5G SA)、卡 2 (5G NSA) 及多國衛星（北斗/GPS/伽利略等）即時資料",
    sectionAbout = "關於",
    aboutDesc = "支援雙卡 4G/5G 頻段解析、多國 GNSS 衛星監控、真北傾角補償方位圖，內建類澎湃 OS 物理彈簧動效。",
    qualityLabel = { q ->
        when (q) {
            SignalQuality.EXCELLENT -> "極佳"
            SignalQuality.GOOD -> "良好"
            SignalQuality.FAIR -> "一般"
            SignalQuality.POOR -> "較弱"
            SignalQuality.VERY_POOR -> "極差"
            SignalQuality.UNKNOWN -> "未知"
        }
    },
    generationLabel = { g ->
        when (g) {
            RadioGeneration.NO_SERVICE -> "無服務"
            else -> g.shortLabel
        }
    },
    constellationTitle = { c ->
        when (c) {
            SatelliteConstellation.BEIDOU -> "🇨🇳 中國 · 北斗"
            SatelliteConstellation.GPS -> "🇺🇸 美國 · GPS"
            SatelliteConstellation.GLONASS -> "🇷🇺 俄羅斯 · 格洛納斯"
            SatelliteConstellation.GALILEO -> "🇪🇺 歐盟 · 伽利略"
            SatelliteConstellation.QZSS -> "🇯🇵 日本 · 準天頂"
            SatelliteConstellation.NAVIC -> "🇮🇳 印度 · NavIC"
            SatelliteConstellation.SBAS -> "🌐 國際 · SBAS 增強"
            SatelliteConstellation.UNKNOWN -> "🛰️ 未知 · 其他衛星"
        }
    }
)

val StringsEn: AppStrings = AppStrings(
    appTitle = "SkyCell",
    demoBadge = "Demo",
    pausedBadge = "Paused",
    cdResume = "Resume sampling",
    cdPause = "Pause sampling",
    cdCopyReport = "Copy diagnostic report",
    cdRefresh = "Refresh signal",
    cdSettings = "Settings",
    cdBack = "Back",
    cdHelp = "RF parameter guide",
    simTabLabel = { "SIM $it" },
    satelliteTabLabel = "Satellites",
    noSimLabel = "No SIM",
    searchingLabel = "Searching",
    satCountShort = { used, total -> "$used/$total" },
    copiedSimReport = { "Copied SIM $it RF diagnostic report" },
    copiedSatReport = "Copied GNSS satellite report",
    copiedCoordsToast = "Copied GPS coordinates",
    permTitle = "Phone & Location Permissions Required",
    permSubtitle = "Needed to read SIM 1 / SIM 2 bands and GNSS satellites",
    permBody = "Android requires Phone State and Fine Location permissions to access RSRP, 4G/5G bands, ARFCN, PCI, cell IDs, and GNSS status. All data stays strictly on your device.",
    btnGrantPerm = "Grant Permissions",
    btnOpenAppSettings = "App Settings",
    btnViewDemo = "Preview Demo",
    emptySimTitle = { "No SIM Detected in Slot $it" },
    emptySimBody = "Insert an active SIM card, or swipe horizontally to view the other SIM or Satellite tab.",
    btnEnableDemo = "Enable Demo Data",
    dataSimBadge = "Data",
    roamingBadge = "Roaming",
    simSlotMeta = { slot, plmn, time -> "Slot $slot · PLMN $plmn · $time" },
    signalQualityBadge = { q -> StringsEn.qualityLabel(q) },
    mobileSpeedTitle = "Mobile Data Throughput",
    rsrpChartTitle = "Live RSRP Trend",
    rsrpChartStats = { max, avg, min -> "Max $max / Avg $avg / Min $min dBm" },
    rsrpChartCollecting = "Collecting live signal samples...",
    rsrpChartRef = "Ref: -80 / -100 / -120 dBm",
    nrCardTitle = "5G NR Band Parameters",
    nrActiveBadge = "5G Active",
    notCampedBadge = "Idle",
    nrEmptyText = { gen -> "No 5G NR serving cell detected on this slot ($gen)" },
    lteCardTitle = "4G LTE Band Parameters",
    lteCardNsaTitle = "4G LTE Band Parameters (NSA Anchor)",
    lteActiveBadge = "4G Active",
    lteEmptyText = "No 4G LTE cell detected on this slot (5G SA only or no service)",
    labelSsRsrpLong = "SS-RSRP (Sync Signal Ref. Power)",
    labelRsrpLong = "RSRP (Reference Signal Power)",
    labelBand5g = "5G Band",
    labelBand4g = "4G Band",
    labelCenterFreq = "Center Frequency",
    labelDownlinkFreq = "Downlink Frequency",
    labelNrArfcn = "NR-ARFCN",
    labelEarfcn = "EARFCN",
    labelDuplex = "Duplex Mode",
    labelBandwidth = "Bandwidth",
    labelPci = "PCI",
    labelTac = "TAC",
    labelGnbId = "gNodeB ID",
    labelNci = "NR Cell ID (NCI)",
    labelEnbSector = "eNodeB / Sector",
    labelCqi = "Channel Quality (CQI)",
    labelTaDistance = "TA / Est. Distance",
    neighborsTitle = { n -> "Neighbor Cells ($n, strongest first)" },
    expandAll = "Show all",
    collapse = "Collapse",
    glossaryTitle = "4G / 5G RF Parameter Guide",
    glossaryItems = listOf(
        GlossaryEntry("RSRP / SS-RSRP (dBm)", "Reference Signal Received Power. Higher is stronger: ≥ -85 Excellent, -85..-95 Good, -95..-105 Fair, -105..-115 Poor, < -115 Very Poor."),
        GlossaryEntry("RSRQ / SS-RSRQ (dB)", "Reference Signal Received Quality reflecting interference and cell load. ≥ -10 dB is strong; below -15 dB indicates congestion or interference."),
        GlossaryEntry("SINR / RSSNR (dB)", "Signal-to-Interference-plus-Noise Ratio directly affecting peak throughput. ≥ 20 dB is excellent; below 0 dB degrades speed."),
        GlossaryEntry("Band & ARFCN / EARFCN", "Low bands (e.g. n28/B8 700–900 MHz) penetrate walls better; mid-bands (n78 3.5 GHz, n41 2.6 GHz) deliver wider bandwidth and higher speed."),
        GlossaryEntry("PCI / TAC / eNodeB / gNodeB", "PCI identifies the physical sector; TAC is the Tracking Area Code; eNodeB (4G) and gNodeB (5G) identify the physical cell tower."),
        GlossaryEntry("Timing Advance (TA) & Distance", "In 4G LTE, each TA unit equals ~78.12 meters, allowing rough estimation of line-of-sight distance to the serving tower.")
    ),
    gnssOverviewTitle = "GNSS Overview",
    gnssUpdatedMeta = { time, acc ->
        if (acc != null) "Updated $time · Accuracy ${String.format(Locale.US, "%.1f", acc)} m" else "Updated $time"
    },
    fixLocked = "3D Fix",
    fixSearching = "Searching",
    visibleSatUnit = "visible",
    usedInFixLabel = "Used in Fix",
    avgCn0Label = "Avg C/N0",
    countSatUnit = { "$it" },
    gpsCoordsLabel = "Position",
    altitudeLabel = "Alt",
    speedLabel = "Speed",
    ttffLabel = "TTFF",
    tapToCopyHint = "Tap to copy",
    groupSectionHint = "By Country & Constellation (tap to filter)",
    showAll = "Show All",
    groupUsedTotal = { used, total -> "Fix $used / Total $total" },
    skyPlotTitle = "Satellite Sky Plot",
    headingReadout = { deg, dir -> "Heading ${deg.toString().padStart(3, '0')}° $dir" },
    noCompassSensor = "No Compass Sensor",
    trueNorthTag = "True N",
    magneticNorthTag = "Mag N",
    northUpLockLabel = "North Up",
    headingUpLabel = "Heading Up",
    compassCalibrateWarning = "Magnetic interference — wave phone in a figure-8 to calibrate",
    legendUsed = "Solid: In Fix",
    legendTracking = "Hollow: Tracking",
    legendElevation = "Edge 0° · Zenith 90°",
    northShort = "N",
    eastShort = "E",
    southShort = "S",
    westShort = "W",
    cardinals8 = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW"),
    satListTitleAll = { "Satellite List ($it)" },
    satListTitleFiltered = { name, n -> "$name ($n)" },
    filterUsedOnly = "In Fix Only",
    gpsDisabledTitle = "Location / GPS is Disabled",
    gpsSearchingTitle = "Acquiring GNSS satellites...",
    gpsEmptyBody = "Move near a window or outdoors for a few seconds to lock onto satellites, or enable Demo Mode to preview.",
    btnOpenLocationSettings = "Location Settings",
    btnPreviewDemo = "Enable Demo Preview",
    satElevAzim = { el, az, dir -> "Elev ${el}° · Azim ${az}° ($dir)" },
    satUsedTag = "Fix",
    satTrackTag = "Track",
    satDetailTitle = "Satellite Details",
    satDetailCarrierFreq = "Carrier Band / Frequency",
    satDetailElev = "Elevation",
    satDetailAzim = "Azimuth",
    satDetailCn0 = "Signal Strength (C/N0)",
    satDetailEphemeris = "Ephemeris Data",
    satDetailAlmanac = "Almanac Data",
    satDetailFixStatus = "Fix Status",
    yesLabel = "Yes",
    noLabel = "No",
    settingsTitle = "Settings",
    sectionAppearance = "Appearance & Language",
    followSystemTitle = "Follow System Dark Mode",
    followSystemOnSub = { isDark -> if (isDark) "Following system (Dark)" else "Following system (Light)" },
    followSystemOffSub = "Off — controlled manually below",
    darkModeTitle = "Dark Mode",
    darkModeOnSub = "Dark theme enabled",
    darkModeOffSub = "Light theme enabled",
    darkModeSystemSub = { isDark -> "Following system (${if (isDark) "Dark" else "Light"}), tap to override" },
    monetTitle = "Monet Dynamic Color",
    monetUnsupportedSub = "Requires Android 12+; using default emerald palette",
    monetOnSub = "Material You wallpaper palette active",
    monetOffSub = "Off — using default Material 3 emerald palette",
    currentPaletteLabel = "Active Palette",
    languageTitle = "Language",
    languageFollowSystemLabel = "System",
    languageSub = { current -> "Current: $current (applies instantly)" },
    sectionMonitoring = "Signal Monitoring",
    refreshIntervalTitle = "Auto-Refresh Interval",
    refreshIntervalSub = "How often cellular bands and RSRP are sampled",
    secondsUnit = { "${it}s" },
    keepScreenOnTitle = "Keep Screen On",
    keepScreenOnSubOn = "Screen stays awake during field tests & GPS lock",
    keepScreenOnSubOff = "Off — uses system display timeout",
    demoModeTitle = "Demo Mode",
    demoModeSub = "Simulate SIM 1 (5G SA), SIM 2 (5G NSA), and multi-constellation GNSS data",
    sectionAbout = "About",
    aboutDesc = "Dual-SIM 4G/5G band analyzer, tilt-compensated True-North GNSS sky plot, and HyperOS-style spring scroll physics.",
    qualityLabel = { q ->
        when (q) {
            SignalQuality.EXCELLENT -> "Excellent"
            SignalQuality.GOOD -> "Good"
            SignalQuality.FAIR -> "Fair"
            SignalQuality.POOR -> "Poor"
            SignalQuality.VERY_POOR -> "Very Poor"
            SignalQuality.UNKNOWN -> "Unknown"
        }
    },
    generationLabel = { g ->
        when (g) {
            RadioGeneration.NO_SERVICE -> "No Service"
            else -> g.shortLabel
        }
    },
    constellationTitle = { c ->
        when (c) {
            SatelliteConstellation.BEIDOU -> "🇨🇳 China · BeiDou"
            SatelliteConstellation.GPS -> "🇺🇸 USA · GPS"
            SatelliteConstellation.GLONASS -> "🇷🇺 Russia · GLONASS"
            SatelliteConstellation.GALILEO -> "🇪🇺 EU · Galileo"
            SatelliteConstellation.QZSS -> "🇯🇵 Japan · QZSS"
            SatelliteConstellation.NAVIC -> "🇮🇳 India · NavIC"
            SatelliteConstellation.SBAS -> "🌐 Global · SBAS"
            SatelliteConstellation.UNKNOWN -> "🛰️ Unknown"
        }
    }
)

val StringsJa: AppStrings = AppStrings(
    appTitle = "SkyCell",
    demoBadge = "デモ",
    pausedBadge = "一時停止",
    cdResume = "計測を再開",
    cdPause = "計測を一時停止",
    cdCopyReport = "診断レポートをコピー",
    cdRefresh = "更新",
    cdSettings = "設定",
    cdBack = "戻る",
    cdHelp = "RF パラメータ解説",
    simTabLabel = { "SIM $it" },
    satelliteTabLabel = "衛星",
    noSimLabel = "SIM なし",
    searchingLabel = "測位中",
    satCountShort = { used, total -> "$used/$total 基" },
    copiedSimReport = { "SIM $it の電波診断レポートをコピーしました" },
    copiedSatReport = "GNSS 衛星レポートをコピーしました",
    copiedCoordsToast = "GPS 緯度・経度をコピーしました",
    permTitle = "電話と位置情報の権限が必要です",
    permSubtitle = "SIM 1 / SIM 2 のバンド情報と GNSS 衛星の取得に使用します",
    permBody = "Android の仕様上、RSRP・4G/5G バンド・ARFCN・PCI・基地局情報および衛星ステータスを取得するには「電話」と「正確な位置情報」の許可が必要です。データは端末内のみで処理されます。",
    btnGrantPerm = "権限を許可",
    btnOpenAppSettings = "アプリ設定を開く",
    btnViewDemo = "デモを見る",
    emptySimTitle = { "スロット $it に SIM が検出されません" },
    emptySimBody = "有効な SIM を挿入するか、左右にスワイプして他の SIM または衛星タブをご覧ください。",
    btnEnableDemo = "デモデータを有効化",
    dataSimBadge = "データ",
    roamingBadge = "ローミング",
    simSlotMeta = { slot, plmn, time -> "スロット $slot · PLMN $plmn · $time 更新" },
    signalQualityBadge = { q -> "電波: ${StringsJa.qualityLabel(q)}" },
    mobileSpeedTitle = "モバイル通信速度",
    rsrpChartTitle = "RSRP リアルタイム推移",
    rsrpChartStats = { max, avg, min -> "最大 $max / 平均 $avg / 最小 $min dBm" },
    rsrpChartCollecting = "電波サンプルを収集中...",
    rsrpChartRef = "基準線：-80 / -100 / -120 dBm",
    nrCardTitle = "5G NR バンド情報",
    nrActiveBadge = "5G 接続中",
    notCampedBadge = "未接続",
    nrEmptyText = { gen -> "このスロットでは 5G NR セルを未検出です（$gen）" },
    lteCardTitle = "4G LTE バンド情報",
    lteCardNsaTitle = "4G LTE バンド情報 (NSA アンカー)",
    lteActiveBadge = "4G 接続中",
    lteEmptyText = "このスロットでは 4G LTE セルを未検出です（5G SA のみ、または圏外）",
    labelSsRsrpLong = "SS-RSRP（同期基準信号受信電力）",
    labelRsrpLong = "RSRP（基準信号受信電力）",
    labelBand5g = "5G バンド",
    labelBand4g = "4G バンド",
    labelCenterFreq = "中心周波数",
    labelDownlinkFreq = "下り中心周波数",
    labelNrArfcn = "5G 周波数番号 (NR-ARFCN)",
    labelEarfcn = "周波数番号 (EARFCN)",
    labelDuplex = "複信方式",
    labelBandwidth = "帯域幅",
    labelPci = "物理セル ID (PCI)",
    labelTac = "トラッキングエリア (TAC)",
    labelGnbId = "gNodeB ID",
    labelNci = "セル識別子 (NCI)",
    labelEnbSector = "eNodeB / セクタ",
    labelCqi = "チャネル品質 (CQI)",
    labelTaDistance = "TA / 基地局推定距離",
    neighborsTitle = { n -> "周辺セル ($n 件・電波強度順)" },
    expandAll = "すべて表示",
    collapse = "折りたたむ",
    glossaryTitle = "4G / 5G 電波パラメータガイド",
    glossaryItems = listOf(
        GlossaryEntry("RSRP / SS-RSRP（受信電力・dBm）", "基地局からの基準信号の強さ。値が大きいほど良好：-85 以上 極めて良好、-85〜-95 良好、-95〜-105 普通、-105〜-115 弱い、-115 未満 圏外付近。"),
        GlossaryEntry("RSRQ / SS-RSRQ（信号品質・dB）", "受信強度と干渉・混雑度を総合した品質指標。-10 dB 以上が良好で、-15 dB 未満は干渉や混雑の影響が大きい状態です。"),
        GlossaryEntry("SINR / RSSNR（信号対雑音比・dB）", "通信速度に直結するノイズ耐性。20 dB 以上で非常に高速、0 dB 未満ではスループットが低下します。"),
        GlossaryEntry("バンドと ARFCN / EARFCN", "プラチナバンド等の低周波（n28/B8/B19）は建物に強く、Sub-6 中高周波（n77/n78/n41）は広帯域で高速通信が可能です。"),
        GlossaryEntry("PCI / TAC / eNodeB / gNodeB", "PCI は物理セル番号、TAC はエリアコード、eNodeB（4G）と gNodeB（5G）は接続先の基地局を特定します。"),
        GlossaryEntry("TA（タイミングアドバンスと推定距離）", "4G LTE では 1 TA ≒ 78.12 m として基地局までのおおよその直線距離を推定できます。")
    ),
    gnssOverviewTitle = "GNSS 衛星ステータス",
    gnssUpdatedMeta = { time, acc ->
        if (acc != null) "$time 更新 · 精度 ${String.format(Locale.US, "%.1f", acc)} m" else "$time 更新"
    },
    fixLocked = "測位完了",
    fixSearching = "探索中",
    visibleSatUnit = "基の衛星を捕捉",
    usedInFixLabel = "測位に使用",
    avgCn0Label = "平均 C/N0",
    countSatUnit = { "$it 基" },
    gpsCoordsLabel = "現在地座標",
    altitudeLabel = "標高",
    speedLabel = "速度",
    ttffLabel = "初回測位",
    tapToCopyHint = "タップでコピー",
    groupSectionHint = "国・衛星システム別（タップで絞り込み）",
    showAll = "すべて表示",
    groupUsedTotal = { used, total -> "使用 $used / 全 $total 基" },
    skyPlotTitle = "衛星スカイプロット",
    headingReadout = { deg, dir -> "方位 ${deg.toString().padStart(3, '0')}° $dir" },
    noCompassSensor = "コンパス未搭載",
    trueNorthTag = "真北",
    magneticNorthTag = "磁北",
    northUpLockLabel = "北固定",
    headingUpLabel = "回転連動",
    compassCalibrateWarning = "磁気干渉を検出：端末を 8 の字に動かして調整してください",
    legendUsed = "塗りつぶし: 測位中",
    legendTracking = "白抜き: 捕捉中",
    legendElevation = "外周 0° · 天頂 90°",
    northShort = "北",
    eastShort = "東",
    southShort = "南",
    westShort = "西",
    cardinals8 = listOf("北", "北東", "東", "南東", "南", "南西", "西", "北西"),
    satListTitleAll = { "衛星リスト ($it 基)" },
    satListTitleFiltered = { name, n -> "$name ($n 基)" },
    filterUsedOnly = "測位中のみ",
    gpsDisabledTitle = "位置情報 / GPS がオフです",
    gpsSearchingTitle = "衛星信号を探索しています...",
    gpsEmptyBody = "窓際や屋外の開けた場所で数秒お待ちいただくか、デモモードで表示を確認できます。",
    btnOpenLocationSettings = "位置情報設定を開く",
    btnPreviewDemo = "デモモードでプレビュー",
    satElevAzim = { el, az, dir -> "仰角 ${el}° · 方位 ${az}° ($dir)" },
    satUsedTag = "測位",
    satTrackTag = "捕捉",
    satDetailTitle = "衛星の詳細情報",
    satDetailCarrierFreq = "搬送波バンド / 周波数",
    satDetailElev = "仰角 (Elevation)",
    satDetailAzim = "方位角 (Azimuth)",
    satDetailCn0 = "受信強度 (C/N0)",
    satDetailEphemeris = "エフェメリス (軌道歴)",
    satDetailAlmanac = "アルマナック (概略歴)",
    satDetailFixStatus = "測位ステータス",
    yesLabel = "取得済",
    noLabel = "未取得",
    settingsTitle = "設定",
    sectionAppearance = "外観と言語",
    followSystemTitle = "システム設定に従う（ダークモード）",
    followSystemOnSub = { isDark -> if (isDark) "システム連動中（ダーク）" else "システム連動中（ライト）" },
    followSystemOffSub = "オフ — 下のスイッチで手動切替",
    darkModeTitle = "ダークモード",
    darkModeOnSub = "ダークテーマを手動で有効化中",
    darkModeOffSub = "ライトテーマを手動で使用中",
    darkModeSystemSub = { isDark -> "システム連動中（現在：${if (isDark) "ダーク" else "ライト"}）、タップで手動切替" },
    monetTitle = "モネ動的カラー (Material You)",
    monetUnsupportedSub = "Android 12 以降で対応（デフォルト配色を使用中）",
    monetOnSub = "壁紙からダイナミックカラーを抽出中",
    monetOffSub = "オフ — Material 3 エメラルド配色を使用",
    currentPaletteLabel = "現在のパレット",
    languageTitle = "表示言語",
    languageFollowSystemLabel = "システムに従う",
    languageSub = { current -> "現在：$current（即時反映）" },
    sectionMonitoring = "計測設定",
    refreshIntervalTitle = "自動更新間隔",
    refreshIntervalSub = "基地局バンドと RSRP の取得間隔を設定",
    secondsUnit = { "$it 秒" },
    keepScreenOnTitle = "画面を常時点灯",
    keepScreenOnSubOn = "オン — 電波測定や測位中に画面が消えません",
    keepScreenOnSubOff = "オフ — システムのスリープ設定に従います",
    demoModeTitle = "デモモード",
    demoModeSub = "SIM 1 (5G SA)・SIM 2 (5G NSA) および各国衛星のサンプルデータを表示",
    sectionAbout = "このアプリについて",
    aboutDesc = "デュアル SIM 4G/5G バンド解析、真北・傾斜補正コンパス連動型 GNSS スカイプロット、HyperOS 風スプリングスクロールを搭載。",
    qualityLabel = { q ->
        when (q) {
            SignalQuality.EXCELLENT -> "極めて良好"
            SignalQuality.GOOD -> "良好"
            SignalQuality.FAIR -> "普通"
            SignalQuality.POOR -> "弱い"
            SignalQuality.VERY_POOR -> "非常に弱い"
            SignalQuality.UNKNOWN -> "不明"
        }
    },
    generationLabel = { g ->
        when (g) {
            RadioGeneration.NO_SERVICE -> "圏外"
            else -> g.shortLabel
        }
    },
    constellationTitle = { c ->
        when (c) {
            SatelliteConstellation.BEIDOU -> "🇨🇳 中国 · 北斗 (BDS)"
            SatelliteConstellation.GPS -> "🇺🇸 アメリカ · GPS"
            SatelliteConstellation.GLONASS -> "🇷🇺 ロシア · GLONASS"
            SatelliteConstellation.GALILEO -> "🇪🇺 欧州 · Galileo"
            SatelliteConstellation.QZSS -> "🇯🇵 日本 · みちびき (QZSS)"
            SatelliteConstellation.NAVIC -> "🇮🇳 インド · NavIC"
            SatelliteConstellation.SBAS -> "🌐 国際 · SBAS"
            SatelliteConstellation.UNKNOWN -> "🛰️ 不明"
        }
    }
)
