<p align="center">
  <img src="docs/icon.svg" width="104" alt="SkyCell Icon" />
</p>

<h1 align="center">SkyCell</h1>

<p align="center">
  <strong>极简风格的 Android 双卡 4G/5G 频段分析、Wi-Fi 信道频谱扫描与多国 GNSS 卫星监测工具</strong><br/>
  <sub>A Clean, Minimalist Android Dual-SIM 4G/5G RF Analyzer, Wi-Fi Channel Spectrum Scanner &amp; Multi-Constellation GNSS Monitor</sub>
</p>

<p align="center">
  <a href="#中文说明">中文说明</a> · <a href="#english">English</a>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android%2010%2B%20(API%2029)-3DDC84?logo=android&logoColor=white" alt="Android 10+" />
  <img src="https://img.shields.io/badge/Language-Kotlin%202.0-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin 2.0" />
  <img src="https://img.shields.io/badge/UI-Jetpack%20Compose%20%2B%20Material%203-4285F4?logo=jetpackcompose&logoColor=white" alt="Jetpack Compose MD3" />
  <img src="https://img.shields.io/badge/Version-v1.9.1-006B58" alt="Version v1.9.1" />
  <img src="https://img.shields.io/badge/License-MIT-006B58" alt="MIT License" />
</p>

---

<a id="中文说明"></a>
## 中文说明

**SkyCell**（*Sky* 天空卫星 + *Cell* 移动蜂窝网络）是一款基于 **Kotlin 2.0 + Jetpack Compose + Material Design 3** 原生开发的现代化 Android 无线射频监测应用。采用极简高对比度视觉语言，支持 **卡 1 · 卡 2 · Wi-Fi · 卫星** 四标签跟手切换，覆盖双卡 4G/5G 频段与免 Root 载波聚合、SIM 号码与 IMSI 识别、Cellular-Z 风格周边 Wi-Fi 信道频谱分析以及真北指南针多国 GNSS 卫星追踪。所有数据均在本地实时解析，**无广告、无后台联网上传**。

### 核心特性

#### 📶 双卡 4G / 5G 频段、载波聚合与 SIM 识别（卡 1 / 卡 2）
- **四标签跟手滑切**：顶部极简下划线标签栏支持 `卡 1 · 卡 2 · Wi-Fi · 卫星` 点击与全屏手势平滑滑动，同屏速览双卡制式、信号强度、周边 Wi-Fi 数量与搜星状态。
- **精准 3GPP 4G / 5G 频段解码**：
  - **5G NR（3GPP TS 38.101 / 38.104）**：解析 `n1 / n3 / n28 / n41 / n77 / n78 / n79 / mmWave` 等频段，展示 **NR-ARFCN、中心频率、双工模式（TDD/FDD）、SS-RSRP / SS-RSRQ / SS-SINR、CSI 指标、PCI、TAC、gNodeB ID、NCI**。
  - **4G LTE（3GPP TS 36.101）**：解析 `B1 / B3 / B5 / B7 / B8 / B28 / B34 / B38 / B39 / B40 / B41` 等频段，展示 **EARFCN、下行频率、载波带宽、RSRP / RSRQ / SINR / RSSI、CQI、PCI、TAC、eNodeB / 扇区号** 及基于 **TA（时间提前量）** 估算的基站距离。
- **免 Root / 免 Shizuku 载波聚合（CA）识别**：
  - 基于 Android 公开接口（`TelephonyDisplayInfo`、`ServiceState.cellBandwidths` 及多注册小区）识别 `4G+ (LTE-A)`、`5G-A (NR-CA)` 与 `5G NSA (EN-DC)`。
  - **干净内联规则**：1CC 或机型未通过公开接口上报时不冗余占位；识别到 2CC 及以上时直接在频段与频宽参数处内联显示（例如 `B3+B3` / `B3+B1`、`20MHz+15MHz`、`n78+n78`、`100MHz+100MHz`）。
- **SIM 卡号码与 IMSI 识别**：多源提取卡 1 / 卡 2 手机号码与 IMSI（Android 10+ 系统限制读取完整 IMSI 时自动回退识别归属 HPLMN `MCC+MNC` 与运营商），支持一键隐私脱敏与点击复制。
- **实用射频工具**：实时 RSRP 波动曲线（最高 / 均值 / 最低）、数据卡上下行实时速率（`TrafficStats`）、周边邻区按强度排序、暂停采样、参数说明手册与一键复制多语言诊断报告。

#### 📡 附近 Wi-Fi 扫描与信道频谱分析（Cellular-Z 风格）
- **2.4 GHz / 5 GHz / 6 GHz 全频段扫描**：展示当前连接热点（协商速率、IP、频宽、标准）与周边 AP 列表，支持按频段筛选、按信号强度或信道排序。
- **信道频谱与重叠视图**：可视化绘制各 AP 信道占用波形（20 / 40 / 80 / 160 / 320 MHz 带宽），自动计算并推荐最空闲信道。
- **深度热点解析**：识别 **Wi-Fi 4 / 5 / 6 / 6E / 7** 世代、安全协议（WPA3 / WPA2 / OWE / Enterprise 等）、路由器厂商 OUI 与自由空间路径损耗（FSPL）估算距离，点击可查看与复制完整 AP 详情。

#### 🛰️ 多国 GNSS 卫星监测与真北方位图
- **按国家与星系分类（带国旗）**：实时展示可见星数、参与定位数、定位精度、平均 C/N0、经纬度/海拔/速度/TTFF，自动归类 🇨🇳 北斗 / 🇺🇸 GPS / 🇷🇺 GLONASS / 🇪🇺 Galileo / 🇯🇵 QZSS / 🇮🇳 NavIC / 🌐 SBAS，点击即可联动筛选并高亮方位图。
- **倾斜补偿真北随动方位图**：融合旋转矢量传感器与磁偏角真北修正，支持**随动旋转 / 正北固定**切换及磁场干扰校准提醒，跨越 359° ↔ 0° 平滑无跳变。
- **高性能虚拟化卫星列表**：60+ 颗卫星依然流畅满帧，自动解析载波频段（`B1I / B1C / B2a / L1 / L5 / E1 / E5a / G1` 等），点击单颗卫星可查看星历、历书与信号详情弹窗。

#### 🎨 极简视觉、多语言与流畅动效
- **极简瑞士网格设计**：纯净浅白 / 曜黑画布与 `0.8dp` 细线卡片，支持**暗色模式跟随系统**、手动暗色开关及 Android 12+ **莫奈动态取色（Material You）**。
- **四语即时切换**：内置 **跟随系统 / 简体中文 / 繁體中文 / English / 日本語**，点击立即生效无需重启。
- **类澎湃 OS 物理弹簧动效**：自研阻尼越界拉伸、惯性回弹与设置页大标题平滑折叠；提供**保持屏幕常亮**、自定义刷新间隔与内置**演示模式**。

### 应用截图

> 以下为早期版本功能参考截图，当前 `v1.9.1` 已升级为更简洁的极简界面，并新增 Wi-Fi 信道频谱页、SIM 号码/IMSI 识别及内联 2CC+ 载波聚合展示。

| 卡 1 · 5G 频段与波形（浅色） | 卡 2 · 5G NSA + 4G 锚点（深色） | 卫星页 · 国旗分类与方位图 | 设置页 · 主题与莫奈取色 |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/01_sim1_5g_light.png" width="205" alt="SIM 1 5G Light" /> | <img src="docs/screenshots/02_sim2_nsa_dark.png" width="205" alt="SIM 2 NSA Dark" /> | <img src="docs/screenshots/03_satellite_skyplot.png" width="205" alt="GNSS Sky Plot" /> | <img src="docs/screenshots/04_settings_dark.png" width="205" alt="Settings Dark" /> |

### 下载与安装

前往 [Releases](https://github.com/SAKURA3755/SkyCell/releases) 页面下载最新版 APK 直接安装（需 **Android 10 / API 29** 及以上系统，R8 压缩后约 **2.4 MB**）。

### 权限说明

| 权限 | 用途 |
| :--- | :--- |
| `READ_PHONE_STATE` | 读取双 SIM 卡槽状态、运营商与蜂窝网络制式 |
| `READ_PHONE_NUMBERS` | 读取 SIM 卡 1 / 卡 2 本机号码（可选，拒绝不影响其余功能） |
| `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` | Android 系统要求该权限以读取基站小区（CellInfo）、周边 Wi-Fi 扫描结果与 GNSS 卫星状态 |
| `ACCESS_NETWORK_STATE` | 检测网络状态与数据流量统计 |
| `ACCESS_WIFI_STATE` / `CHANGE_WIFI_STATE` | 读取当前 Wi-Fi 连接参数并触发周边热点扫描 |

> **隐私承诺**：SkyCell 不含任何统计 SDK、广告或远程接口，所有蜂窝、SIM、Wi-Fi 与定位数据仅在设备本地展示。

### 从源码编译

```bash
git clone https://github.com/SAKURA3755/SkyCell.git
cd SkyCell

# 运行全部单元测试（37 项：3GPP 频段 / 载波聚合 / SIM 识别 / Wi-Fi 解码 / GNSS / 多语言）
./gradlew testDebugUnitTest

# 编译 R8 压缩与资源裁剪的 Release APK
./gradlew assembleRelease
```

产物位于 `app/build/outputs/apk/release/app-release.apk`。

---

<a id="english"></a>
## English

**SkyCell** (*Sky* GNSS Satellites + *Cell* Cellular Networks) is a native Android RF diagnostics app built with **Kotlin 2.0, Jetpack Compose, and Material Design 3**. Featuring a clean Swiss-minimalist visual style and HyperOS-inspired spring scroll physics, it combines **dual-SIM 4G/5G band & non-root carrier aggregation analysis**, **SIM phone number / IMSI identification**, a **Cellular-Z style nearby Wi-Fi channel spectrum scanner**, and a **multi-constellation True-North GNSS satellite tracker** — 100% offline, ad-free, and privacy-first.

### Key Features

#### 📶 Dual-SIM 4G / 5G RF, Non-Root Carrier Aggregation & SIM Identity (SIM 1 / SIM 2)
- **4-Tab Swipeable Navigation**: Smooth underline switcher (`SIM 1 · SIM 2 · Wi-Fi · GNSS`) with full-page horizontal swipe and at-a-glance status badges.
- **3GPP 4G LTE & 5G NR Band Decoding**:
  - **5G NR (TS 38.101 / 38.104)**: Decodes `n1 / n3 / n28 / n41 / n77 / n78 / n79 / mmWave` with **NR-ARFCN, center frequency, TDD/FDD duplex, SS-RSRP / SS-RSRQ / SS-SINR, CSI metrics, PCI, TAC, gNodeB ID, and NCI**.
  - **4G LTE (TS 36.101)**: Decodes `B1 / B3 / B5 / B7 / B8 / B28 / B34 / B38 / B39 / B40 / B41` and more with **EARFCN, downlink frequency, bandwidth, RSRP / RSRQ / SINR / RSSI, CQI, PCI, TAC, eNodeB / Sector ID**, and **Timing Advance (TA)** tower distance estimation.
- **Non-Root / Non-Shizuku Carrier Aggregation (CA)**:
  - Combines public Android Telephony APIs (`TelephonyDisplayInfo`, `ServiceState.cellBandwidths`, and multi-registered `CellInfo`) to detect `4G+ (LTE-A)`, `5G-A (NR-CA)`, and `5G NSA (EN-DC)`.
  - **Clean Inline Display Rule**: Hidden completely on 1CC or when unreported by the OEM modem; when `>= 2CC` is confirmed, band combos and per-carrier widths appear directly inside the RF parameter rows (e.g., `B3+B3` / `B3+B1`, `20MHz+15MHz`, `n78+n78`, `100MHz+100MHz`).
- **SIM Identity Card**: Multi-source MSISDN phone number extraction and IMSI / HPLMN (`MCC+MNC`) carrier recognition with 1-tap privacy masking and clipboard copy.
- **RF Utilities**: Live RSRP trend chart (Max / Avg / Min), real-time mobile data throughput (`TrafficStats`), signal-sorted neighbor cells, pause/resume sampling, built-in RF glossary, and 1-tap localized diagnostic report export.

#### 📡 Nearby Wi-Fi Scanner & Channel Spectrum Analyzer
- **Tri-Band 2.4 / 5 / 6 GHz Scanning**: Active connection card (link speed, IP, standard, width) plus filterable and sortable nearby AP list.
- **Channel Overlap Spectrum Graph**: Visualizes 20 / 40 / 80 / 160 / 320 MHz channel occupancy and automatically recommends the cleanest channels per band.
- **Detailed AP Inspection**: Identifies **Wi-Fi 4 / 5 / 6 / 6E / 7**, security protocols (WPA3 / WPA2 / OWE / Enterprise), vendor OUI lookup, and FSPL distance estimation with a full detail bottom sheet.

#### 🛰️ Multi-Constellation GNSS Monitor & True-North Sky Plot
- **Country & Constellation Grouping**: Displays visible/fixed count, accuracy, average C/N0, live GPS coordinates/altitude/speed/TTFF, and interactive flag cards for 🇨🇳 BeiDou, 🇺🇸 GPS, 🇷🇺 GLONASS, 🇪🇺 Galileo, 🇯🇵 QZSS, 🇮🇳 NavIC, and 🌐 SBAS.
- **Tilt-Compensated Rotating Sky Plot**: Uses hardware rotation-vector fusion with geomagnetic True-North correction, smooth circular low-pass filtering across 359° ↔ 0°, **Heading-Up / North-Up** toggle, and magnetic interference alerts.
- **Virtualized High-FPS Satellite List**: Smooth scrolling even with 60+ satellites, showing carrier bands (`B1I / B1C / B2a / L1 / L5 / E1 / E5a / G1`), elevation/azimuth, C/N0 bars, and tap-to-inspect detail sheets (ephemeris / almanac / fix status).

#### 🎨 Minimalist UI, Multi-Language & Fluid Motion
- **Swiss-Minimalist Theme**: Pure porcelain light / obsidian dark palettes with `0.8dp` hairline cards, **Follow-System Dark Mode**, manual dark toggle, and Android 12+ **Monet Dynamic Color (Material You)**.
- **Instant Multi-Language Switching**: **System / 简体中文 / 繁體中文 / English / 日本語** applied immediately with zero restart.
- **HyperOS-Style Spring Physics**: Custom damped overscroll bounce, smooth collapsing Settings header, **Keep Screen On** for field testing, configurable polling interval, and built-in **Demo Mode**.

### Download & Install

Download the latest R8-optimized APK (~**2.4 MB**, Android 10 / API 29+) from the [Releases](https://github.com/SAKURA3755/SkyCell/releases) page.

### Permissions

| Permission | Purpose |
| :--- | :--- |
| `READ_PHONE_STATE` | Read dual-SIM slot metadata, operator info, and cellular network generation |
| `READ_PHONE_NUMBERS` | Read SIM 1 / SIM 2 phone numbers (optional; denying does not affect other features) |
| `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` | Required by Android to access cellular `CellInfo`, nearby Wi-Fi scan results, and GNSS status |
| `ACCESS_NETWORK_STATE` | Monitor active network state and mobile throughput |
| `ACCESS_WIFI_STATE` / `CHANGE_WIFI_STATE` | Inspect connected Wi-Fi link parameters and trigger nearby Wi-Fi scans |

> **Privacy**: SkyCell contains zero analytics SDKs, ads, or remote servers. All cellular, SIM, Wi-Fi, and GNSS data stays strictly on your device.

### Build from Source

- **Requirements**: JDK 17+, Android SDK (`compileSdk = 35`, `minSdk = 29`)

```bash
git clone https://github.com/SAKURA3755/SkyCell.git
cd SkyCell

# Run all 37 unit tests (3GPP bands, CA, SIM identity, Wi-Fi, GNSS, i18n)
./gradlew testDebugUnitTest

# Build R8-minified Release APK
./gradlew assembleRelease
```

### Project Structure

```text
app/src/main/java/com/signalmonitor/app/
├── MainActivity.kt                  # Edge-to-edge host, Keep-Screen-On & Shared-Axis transitions
├── data/
│   ├── TelephonySignalRepository.kt # Dual-SIM CellInfo, DisplayInfo, ServiceState CA & SIM identity
│   ├── WifiScannerRepository.kt     # 2.4/5/6 GHz Wi-Fi scan stream & connected link telemetry
│   ├── GnssRepository.kt            # Hardware GnssStatus & Fused/GPS location telemetry
│   ├── CompassRepository.kt         # Tilt-compensated True-North rotation vector compass
│   └── SettingsRepository.kt        # Theme, Monet, language, polling & Demo Mode persistence
├── telephony/
│   ├── BandDecoder.kt               # 3GPP LTE EARFCN / NR-ARFCN decoder & RF report builder
│   ├── CarrierAggregationDecoder.kt # Non-root >= 2CC LTE/NR CA & bandwidth chain resolver
│   ├── SimIdentityDecoder.kt        # MSISDN formatting, privacy masking & HPLMN/IMSI decoder
│   └── DemoSignalProvider.kt        # Dual-SIM 5G-A 2CC & 4G LTE-A 2CC demo snapshots
├── wifi/
│   ├── WifiDecoder.kt               # Wi-Fi 4-7 standard, security, OUI vendor & channel recommender
│   └── DemoWifiProvider.kt          # Tri-band demo Wi-Fi scan provider
├── gnss/
│   ├── GnssDecoder.kt               # Constellation flags, carrier band & azimuth decoder
│   └── DemoSatelliteProvider.kt     # Multi-constellation demo satellite provider
├── model/                           # @Immutable data models (Signal, Wi-Fi, GNSS, Settings)
└── ui/
    ├── SignalViewModel.kt           # Fine-grained StateFlow state holder
    ├── i18n/AppStrings.kt           # Instant zh-CN / zh-TW / EN / JA catalog
    ├── theme/                       # Minimalist light/dark & Android 12+ Monet palette
    ├── components/                  # CleanDesignSystem, HyperOS physics, SkyPlot, Wi-Fi chart
    └── screens/                     # HomeScreen (SIM 1/2), WifiPage, SatellitePage, SettingsScreen
```

---

## License

Licensed under the [MIT License](LICENSE).
