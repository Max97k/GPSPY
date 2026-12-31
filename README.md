# Open GPS Tracker

An offline-first, high-accuracy 3D trajectory tracking app for Android.

[English](README.md) | [繁體中文](README_zh.md)

![Platform: Android](https://img.shields.io/badge/Platform-Android-3DDC84?style=flat-square&logo=android)
![Language: Kotlin](https://img.shields.io/badge/Language-Kotlin-7F52FF?style=flat-square&logo=kotlin)
![UI: Jetpack Compose](https://img.shields.io/badge/UI-Jetpack_Compose-4285F4?style=flat-square&logo=android)
[![License: All Rights Reserved](https://img.shields.io/badge/License-All_Rights_Reserved-red.svg?style=flat-square)](LICENSE)

<br />

**Open GPS Tracker** is an Android application designed for long-term background recording of your 3D movement trajectory (including flight paths, hiking trails, and driving routes). It saves data locally, functions entirely offline, and allows you to easily manage and export standard GPX files containing full altitude and metadata.

---

## 🚀 Downloads
You can download the latest version of the app directly from our **[GitHub Releases](https://github.com/Max97k/GPSPY/releases)** page.

---

## ✨ Key Features

* **High-Accuracy 3D Tracking:** Captures precise latitude, longitude, altitude (`<ele>` tag in GPX), speed, and bearing.
* **Offline-First Architecture:** No internet required. Perfect for deep wilderness hikes and flight tracking.
* **Smart Background Service:** Utilizes Android Foreground Services (`FOREGROUND_SERVICE_LOCATION`) with `START_STICKY` session recovery and Activity Recognition Transition-based frequency throttling to survive Doze Mode without unnecessary wake locks.
* **GNSS Constellation Details:** View real-time GPS data and see exactly which GNSS satellites (GPS, GLONASS, Galileo, BEIDOU, SBAS, etc.) are currently in use with visual indicators.
* **Intelligent GPS Monitoring:** Automatically detects when the system's location provider is disabled and prompts the user, preventing silent data loss.
* **Dynamic Frequency Control:** Adjust your recording intervals dynamically (e.g., from 1 second to 60 seconds) without needing to interrupt the active session.
* **Wear OS Companion & Offline Sync:** Standalone Wear OS app with `OngoingActivity` support, `TransformingLazyColumn` UI, and local JSONL offline track buffering synced to the phone via Wearable Assets.
* **Comprehensive Track Management:** A clean, tabbed interface to view all historical recorded sessions, their start times, and durations.
* **Easy Export & Deletion:** Stream large tracking sessions to standard `GPX 1.1` XML files via `FileProvider` or delete them permanently from the local Room database to save space.
* **Intelligent Routine Analysis:** A sophisticated background engine that monitors user behavior 24/7 to identify daily life patterns. See the [Deep Dive](#-routine-activity-analysis-deep-dive) section below.
* **Google Play Policy Compliant:** Meets all strict background location policies (including prominent disclosures and optional foreground-only mode) for seamless publishing.

---

## 🔍 Routine Activity Analysis Deep Dive

The **Routine Activity Analysis** engine moves beyond simple coordinates, providing users with a comprehensive breakdown of how they spend their time across space and time.

### 🧠 The Intelligent State Machine
The core of the analysis is a robust state machine that categorizes time into four primary states:
- **🏠 HOME:** Automatically detected when stationary within a customizable radius of your set home coordinates.
- **💼 WORK:** Identified when staying at your pre-defined workplace.
- **🏃 MOVING:** Triggered by Activity Recognition Transition events (Walking, Running, Cycling, or Driving).
- **🌲 OUTDOOR STAY:** Stationary periods detected in locations outside of your primary zones (e.g., parks, shops, or friend's houses).

### 🛠 Technical Implementation
- **Activity Recognition Transition API:** Integrates with Google Play Services `requestActivityTransitionUpdates` for low-power behavior sensing, significantly reducing battery drain compared to continuous polling.
- **Temporal Debouncing:** Implements a 5-minute "Stationary Debounce" logic in `RoutineStateMachine`. The engine requires a sustained period of immobility before transitioning from `MOVING` to a stationary state, effectively filtering out sensor noise during stops at traffic lights or short pauses.
- **Coordinate Matching:** Uses Haversine distance calculation to match current coordinates against user-defined profiles, allowing for fine-grained geofencing control (default 100m radius).
- **Architecture:** Built on a decoupled service architecture using `RoutineAnalysisManager`, `RoutineStateMachine`, `TrackingStateRepository`, and `ActivityUpdateReceiver`, ensuring analysis continues even if the main UI application is cleared from memory.

### 📊 Data Insights & Export
- **Custom Pie Chart:** A high-performance visualization component custom-drawn using Jetpack Compose `Canvas` for fluid daily summaries.
- **Scientific JSON Export:** All analysis summaries are exportable as structured JSON files via `FileProvider`, facilitating advanced external analysis for spatial research or personal productivity audits.

## 🛠 Tech Stack

The app is built utilizing modern Android development practices and the latest Jetpack libraries:

* **Language:** [Kotlin 2.5.0](https://kotlinlang.org/) (JVM 17)
* **Build System:** Gradle 9.9.3 & Android Gradle Plugin 9.5.2 (Version Catalog)
* **UI Toolkit:** [Jetpack Compose](https://developer.android.com/jetpack/compose) (Material Design 3, BOM `2026.11.01`) & Wear Compose Material 3 (`1.7.0`)
* **Architecture:** Clean Architecture + MVVM (Model-View-ViewModel)
* **Dependency Injection:** [Dagger-Hilt 2.61](https://dagger.dev/hilt/)
* **Local Storage:** [Room 3 (`androidx.room3` 3.0.3)](https://developer.android.com/training/data-storage/room) with `AndroidSQLiteDriver`
* **Preferences:** Jetpack DataStore
* **Asynchronous Programming:** Kotlin Coroutines, `Channel`, & `Flow`
* **Location & Sensors:** Google Play Services `FusedLocationProviderClient`, `ActivityTransition` API, & Native `GnssStatus`
* **SDK Versions:** `compileSdk 37.2`, `minSdk 37`, `targetSdk 37`

## 🚀 Getting Started

### Prerequisites
* **Android Studio:** Panda / 2026+ with Android SDK 37.2 installed.
* **JDK:** Version 17+

### Installation & Build

1. **Clone the repository:**
   ```bash
   git clone https://github.com/Max97k/GPSPY.git
   cd GPSPY
   ```

2. **Open in Android Studio:**
   Import the project into Android Studio. Gradle will automatically sync and download required dependencies.

3. **Build via Command Line (Optional):**
   ```bash
   # Compile and build the debug APKs
   ./gradlew assembleDebug

   # Run local unit tests
   ./gradlew testDebugUnitTest

   # Run lint checks
   ./gradlew lint
   ```

4. **Install on your device:** Run the app directly via Android Studio, or locate the APK in `app/build/outputs/apk/debug/app-debug.apk` and install it manually via `adb`.

## ⚙️ Automated CI/CD

This project uses **GitHub Actions** for Continuous Integration and Deployment. It will automatically build the APK and AAB files upon every push to the `main` branch or when a Pull Request is submitted.

To enable automated signed releases, configure the following **GitHub Secrets** in your repository settings:
* `KEYSTORE_BASE64`: Your release keystore, Base64 encoded.
* `KEY_ALIAS`: The alias of your release key.
* `KEY_PASSWORD`: The password for your key.
* `STORE_PASSWORD`: The password for your keystore.

## 🤝 Contributing

Contributions are always welcome! Whether it's reporting a bug, discussing improvements, or submitting a Pull Request, your input is highly valued.

1. Fork the Project
2. Create your Feature Branch (`git checkout -b feature/AmazingFeature`)
3. Commit your Changes (`git commit -m 'Add some AmazingFeature'`)
4. Push to the Branch (`git push origin feature/AmazingFeature`)
5. Open a Pull Request

Please read our [CONTRIBUTING.md](CONTRIBUTING.md) for details on the process for submitting pull requests to us.

## 📄 License

Copyright (c) 2026 Max97k. All rights reserved. See [`LICENSE`](LICENSE) for more information.
