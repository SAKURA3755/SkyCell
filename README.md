<p align="center">
  <img src="docs/icon_pixel.png" width="108" alt="SkyCell Pixel Icon" />
</p>

<h1 align="center">SkyCell</h1>

<p align="center">
  <strong>一款採用 Material Design 3 風格打造的 Android 雙卡 4G/5G 頻段與多國 GNSS 衛星訊號監測工具</strong>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android%2010%2B%20(API%2029)-3DDC84?logo=android&logoColor=white" alt="Android 10+" />
  <img src="https://img.shields.io/badge/Language-Kotlin%202.0-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin 2.0" />
  <img src="https://img.shields.io/badge/UI-Jetpack%20Compose%20%2B%20Material%203-4285F4?logo=jetpackcompose&logoColor=white" alt="Jetpack Compose MD3" />
  <img src="https://img.shields.io/badge/License-MIT-006B58" alt="MIT License" />
</p>

---

**SkyCell**（*Sky* 天空衛星 + *Cell* 行動蜂巢網路）是一款專為 Android 設計的現代化無線電訊號監測應用。基於 **Kotlin + Jetpack Compose + Material Design 3** 原生開發，支援雙 SIM 卡槽（卡 1 / 卡 2）獨立讀取 4G LTE、5G NR（SA / NSA / 5G-A）射頻與頻段參數，並內建多國 GNSS 衛星追蹤與隨手機即時轉動的指南針方位圖，搭配類澎湃 OS 物理彈簧滑動手感與莫奈動態取色，純本地運行、無廣告、無網路資料上傳。

## 📸 應用截圖

| 卡 1 · 5G SA 頻段與波形（淺色模式） | 卡 2 · 5G NSA + 4G 錨點（暗色模式） | 衛星頁 · 國旗分類與隨動方位圖 | 設置頁 · 暗色與莫奈動態取色 |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/01_sim1_5g_light.png" width="210" alt="卡 1 5G SA 淺色介面" /> | <img src="docs/screenshots/02_sim2_nsa_dark.png" width="210" alt="卡 2 5G NSA 暗色介面" /> | <img src="docs/screenshots/03_satellite_skyplot.png" width="210" alt="GNSS 衛星方位圖與星系分類" /> | <img src="docs/screenshots/04_settings_dark.png" width="210" alt="設置與莫奈動態取色" /> |

---

## ✨ 核心特性

### 📶 雙卡 4G / 5G 頻段與基站參數（卡 1 / 卡 2）
- **三標籤跟手滑動切換**：頂部常駐 `卡 1 · 卡 2 · 衛星` 滑動膠囊切換器，支援點擊或全頁左右手勢滑動，同屏速覽雙卡制式、主頻段與即時 RSRP。
- **精準 3GPP 頻段與頻率解碼**：
  - **5G NR（3GPP TS 38.101 / 38.104）**：支援 `n1 / n3 / n28 / n41 / n77 / n78 / n79 / mmWave` 等頻段解析，即時顯示 **NR-ARFCN、中心頻率、雙工模式（TDD/FDD）、SS-RSRP、SS-RSRQ、SS-SINR、CSI 指標、PCI、TAC、gNodeB ID、NCI**。
  - **4G LTE（3GPP TS 36.101）**：支援 `B1 / B3 / B5 / B7 / B8 / B28 / B34 / B38 / B39 / B40 / B41` 等頻段解析，顯示 **EARFCN、下行頻率、載波頻寬（MHz）、RSRP、RSRQ、SINR、RSSI、CQI、PCI、TAC、eNodeB / 扇區號**，以及基於 **TA（時間提前量）** 自動換算的 **基站估算距離**。
  - **5G-A / 5G NSA / 4G+ 識別**：接入 Android 12+ `TelephonyCallback.DisplayInfoListener`，支援 EN-DC 模式下同時展示 5G NR 與 4G LTE 錨點參數。
- **實用射頻輔助工具**：
  - **RSRP 即時波動曲線**：流暢貝茲曲線圖展示最高 / 均值 / 最低 dBm。
  - **即時行動數據速率**：顯示數據卡下行 / 上行即時網速（`TrafficStats`）。
  - **暫停採集 & 一鍵複製診斷報告**：隨時定格畫面並複製格式化文字報告，方便反饋或分享。
  - **周邊鄰區排序 & 參數科普手冊**：鄰區依 RSRP 由強到弱排序；內建底部彈窗詳解各項射頻指標含義。

### 🛰️ GNSS 衛星監測與隨動指南針方位圖
- **按國家與星系分類統計（含國旗）**：
  - 頂部即時展示可見衛星總數、已參與定位顆數、定位精度與平均載噪比（CN0），並自動按國家與星系分類：
  - 🇨🇳 **中國 · 北斗** / 🇺🇸 **美國 · GPS** / 🇷🇺 **俄羅斯 · 格洛納斯** / 🇪🇺 **歐盟 · 伽利略** / 🇯🇵 **日本 · 準天頂** / 🇮🇳 **印度 · NavIC** / 🌐 **國際 · SBAS 增強**。
  - 點擊任意國家星系卡片即可聯動高亮方位圖並篩選下方衛星列表。
- **隨手機即時旋轉的圓形方位圖**：
  - 採用硬體 `TYPE_ROTATION_VECTOR` 融合感測器（帶加速度計+磁力計回退）與正餘弦環形低通濾波，跨越正北 359° ↔ 0° 平滑無跳變。
  - 標註 **北 / 東 / 南 / 西** 與 `0° / 30° / 60° / 90°` 仰角同心圓，實心光暈代表已參與定位、空心圓環代表觀測中。
- **虛擬化衛星列表（60+ 顆衛星依然滿幀）**：
  - 顯示每顆衛星的星號（`C06 / G03 / E04...`）、**載波頻段**（自動解析 `B1I / B1C / B2a / L1 / L5 / E1 / E5a / G1`）、仰角、方位角與 CN0 訊號條。

### 🎨 Material Design 3、多語言與流暢動效體驗
- **暗色模式（支援跟隨系統）& 莫奈動態取色（Material You）**：設置頁提供「暗色模式跟隨系統」、手動暗色開關、莫奈動態取色開關與即時調色板預覽，Android 12+ 動態提取系統桌布配色。
- **多語言即時切換**：內建 **跟隨系統 / 简体中文 / 繁體中文 / English / 日本語**，點選即可無重啟即時切換全介面、星系名稱與羅盤方位標示。
- **類澎湃 OS 物理彈簧滑動**：自研阻尼越界拉伸、慣性撞邊回彈、逐卡片彈性間距與設置頁大標題平滑折疊。
- **極致效能優化**：細粒度 `StateFlow` 隔離高頻感測器與 UI 狀態、非衛星頁自動釋放指南針、衛星列表全面 `LazyColumn` 虛擬化，並透過 GitHub Actions 自動編譯 **R8 + ART Baseline Profile** 發行版 APK（約 **2.2 MB**）。
- **內建演示模式**：可在無卡、室內或模擬器環境一鍵預覽雙卡 5G/4G 與多國衛星介面。

---

## 📦 下載與安裝

前往本倉庫的 [Releases](https://github.com/SAKURA3755/SkyCell/releases) 頁面下載最新版 APK 直接安裝（需 Android 10 / API 29 及以上系統）。

---

## 🔐 權限說明

| 權限 | 用途 |
| :--- | :--- |
| `READ_PHONE_STATE` | 讀取雙 SIM 卡槽資訊、電信商與行動網路制式 |
| `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` | Android 系統強制要求此權限以存取基站小區（CellInfo）與硬體 GNSS 衛星狀態 |
| `ACCESS_NETWORK_STATE` | 讀取行動網路連線狀態 |

> **隱私聲明**：SkyCell 不包含任何追蹤 SDK 或遠端伺服器，所有基站、定位與衛星資料僅在裝置本地即時呈現。

---

## 🛠️ 從原始碼編譯

### 環境需求
- JDK 17 或以上
- Android SDK（`compileSdk = 35`，`minSdk = 29`）

### 編譯指令

```bash
git clone https://github.com/SAKURA3755/SkyCell.git
cd SkyCell

# 執行單元測試（3GPP 4G/5G 頻段解碼 + GNSS 載波與指南針測試）
./gradlew testDebugUnitTest

# 編譯 R8 全優化 Release APK
./gradlew assembleRelease
```

編譯完成後的 APK 位於 `app/build/outputs/apk/release/app-release.apk`。

---

## 🏗️ 專案結構

```text
app/src/main/java/com/signalmonitor/app/
├── MainActivity.kt                  # Edge-to-Edge 入口、生命週期感知與 Shared Axis 轉場
├── data/
│   ├── TelephonySignalRepository.kt # 雙卡 TelephonyManager / DisplayInfo / TrafficStats 採集
│   ├── GnssRepository.kt            # 硬體 GnssStatus 衛星狀態串流
│   ├── CompassRepository.kt         # Rotation Vector 融合指南針與環形濾波
│   └── SettingsRepository.kt        # 暗色模式、莫奈取色與採集設定持久化
├── telephony/
│   ├── BandDecoder.kt               # 3GPP 4G EARFCN / 5G NR-ARFCN 頻段與頻率解碼器
│   └── DemoSignalProvider.kt        # 雙卡 5G/4G 演示資料產生器
├── gnss/
│   ├── GnssDecoder.kt               # GNSS 星系國旗、載波頻段與方位角解碼器
│   └── DemoSatelliteProvider.kt     # 多國衛星演示資料產生器
├── model/                           # @Immutable 資料模型
└── ui/
    ├── SignalViewModel.kt           # 獨立細粒度 StateFlow 狀態管理
    ├── theme/                       # MD3 淺/深色與 Android 12+ 莫奈動態配色
    ├── components/                  # 3 標籤滑動切換器、隨動方位圖、波形圖、澎湃彈簧物理引擎
    └── screens/                     # 主頁（卡 1 / 卡 2）、衛星頁、設置頁
```

---

## 📄 開源協議

本專案基於 [MIT License](LICENSE) 開源，歡迎 Star、Issue 與 Pull Request！
