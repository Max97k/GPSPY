# Open GPS Tracker (GPSPY)

一個離線優先、高精準度的 Android 3D 軌跡追蹤應用程式。

[English](README.md) | **繁體中文**

![Platform: Android](https://img.shields.io/badge/Platform-Android-3DDC84?style=flat-square&logo=android)
![Language: Kotlin](https://img.shields.io/badge/Language-Kotlin-7F52FF?style=flat-square&logo=kotlin)
![UI: Jetpack Compose](https://img.shields.io/badge/UI-Jetpack_Compose-4285F4?style=flat-square&logo=android)
[![授權：All Rights Reserved](https://img.shields.io/badge/License-All_Rights_Reserved-red.svg?style=flat-square)](LICENSE)

<br />

**Open GPS Tracker** 是一款 Android 應用程式，專為長時間背景記錄 3D 移動軌跡（包括飛行路徑、徒步健行、開車路線）而設計。它完全支援離線運作，並允許你輕鬆管理與匯出包含完整高度及元數據的標準 GPX 檔案。

---

## ✨ 主要功能

* **高精度 3D 追蹤：** 捕捉精確的緯度、經度、高度 (GPX `<ele>` 標籤)、速度與方向。
* **離線優先架構：** 無需網路連線，非常適合深山探險與飛行追蹤。
* **智慧背景服務：** 透過 Android 前景服務（`FOREGROUND_SERVICE_LOCATION`）搭配 `START_STICKY` 會話恢復與活動轉換動態調頻，在不使用 WakeLock 的情況下兼顧省電與背景紀錄穩定度。
* **GNSS 衛星詳細監控：** 即時查看 GPS 資料，並透過狀態標籤清楚掌握衛星系統使用狀態（GPS、GLONASS、Galileo、BEIDOU 等）。
* **智慧監控：** 自動偵測系統定位功能是否開啟，並主動提示使用者，防止遺失數據。
* **動態頻率控制：** 可即時調整記錄間隔（例如 1 秒 至 60 秒），無需中斷記錄。
* **Wear OS 伴侶與離線同步：** 支援獨立 Wear OS 應用、`OngoingActivity` 捷徑、`TransformingLazyColumn` 介面，以及離線 JSONL 軌跡暫存與 Wearable Asset 批次同步。
* **完整的軌跡管理：** 透過清單介面查看所有歷史記錄及其持續時間。
* **輕鬆匯出：** 透過 `FileProvider` 分批串流匯出為標準 `GPX 1.1` XML 檔案，支援刪除與備份。
* **智能例行活動分析：** 高階背景引擎，24/7 監控用戶行為以識別日常生活模式。請參見下方的 [深度解析](#-例行活動分析深度解析) 章節。

---

## 🔍 例行活動分析深度解析

**例行活動分析 (Routine Activity Analysis)** 引擎超越了單純的經緯度記錄，為用戶提供了在時間與空間維度下時間分配的全面分析。

### 🧠 智能狀態機
分析的核心是一個強大的狀態機，將時間歸類為四種主要狀態：
- **🏠 居家 (HOME)：** 當在設定的住家坐標自定義半徑內停留在原地時，系統會自動偵測。
- **💼 辦公 (WORK)：** 當停留在預先定義的工作場所時識別。
- **🏃 移動 (MOVING)：** 由活動轉換事件（步行、跑步、騎行或開車）觸發。
- **🌲 戶外停留 (OUTDOOR STAY)：** 在主要區域（如公園、商店或朋友家）之外偵測到的靜止期間。

### 🛠 技術實現細節
- **活動轉換 API (Activity Recognition Transition API)：** 整合 Google Play 服務 `requestActivityTransitionUpdates` 進行低功耗行為轉換偵測，與輪詢相比大幅降低電池消耗。
- **時間去抖動 (Temporal Debouncing)：** 於 `RoutineStateMachine` 實現 5 分鐘的「靜止去抖動」邏輯，要求在從 `MOVING` 切換到靜止狀態前必須有持續的靜止期，有效過濾等紅綠燈或短暫停頓。
- **坐標匹配：** 使用 Haversine 距離算法匹配當前坐標與設定檔，允許精細的地理圍欄控制（預設 100 公尺半徑）。
- **架構設計：** 採用解耦的服務架構（`RoutineAnalysisManager`、`RoutineStateMachine`、`TrackingStateRepository` 與 `ActivityUpdateReceiver`），確保即使主應用程式被系統回收，分析仍能持續運作。

### 📊 數據洞察與匯出
- **自定義圓餅圖：** 使用 Jetpack Compose `Canvas` 自定義繪製的高性能視覺化組件，提供流暢的每日總結。
- **科研級 JSON 匯出：** 透過 `FileProvider` 將每日分析結果匯出為結構化 JSON 檔案，方便進行進階外部分析。

## 🛠 技術棧

* **語言：** [Kotlin 2.5.0](https://kotlinlang.org/)（JVM 17）
* **建置系統：** Gradle 9.9.3 / AGP 9.5.2（Version Catalog）
* **UI：** [Jetpack Compose](https://developer.android.com/jetpack/compose)（Material 3 / BOM `2026.11.01`）與 Wear Compose Material 3（`1.7.0`）
* **架構：** Clean Architecture + MVVM
* **相依性注入：** [Dagger-Hilt 2.61](https://dagger.dev/hilt/)
* **本地儲存：** [Room 3 (`androidx.room3` 3.0.3)](https://developer.android.com/training/data-storage/room) 搭配 `AndroidSQLiteDriver`
* **SDK 版本：** `compileSdk 37.2` / `minSdk 37` / `targetSdk 37`

## 🚀 如何開始

### 安裝與構建

1. **複製儲存庫：**
   ```bash
   git clone https://github.com/Max97k/GPSPY.git
   cd GPSPY
   ```

2. **Android Studio：** 導入專案，Gradle 會自動下載所有依賴。

3. **命令列構建：**
   ```bash
   # 編譯 Debug APK
   ./gradlew assembleDebug
   ```

## ⚙️ 自動化 CI/CD
本專案使用 **GitHub Actions** 自動化構建與發布。當你推送到任何分支時，它都會觸發構建流程，並將產出的 APK/AAB 檔案放在 GitHub Releases 中。

## 🤝 參與貢獻
非常歡迎任何形式的貢獻！請查看 `CONTRIBUTING.md` 了解詳情。

## 📄 授權條款
Copyright (c) 2026 Max97k. 保留所有權利 (All Rights Reserved)。詳情請見 [`LICENSE`](LICENSE) 檔案。
