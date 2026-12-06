# AGENTS.md — AI Agent Guidance for GPSPY

> **Repository:** `Max97k/GPSPY`  
> **Default Branch:** `main`  
> **Primary Technology Stack:** Kotlin 2.5.0 (JVM 17), AGP 9.5.2, Gradle 9.9.3, Android SDK 37.2 (`minSdk = 37`, `targetSdk = 37`), Jetpack Compose (BOM `2026.11.01`), Dagger-Hilt 2.61, Room 3.0.3 (`androidx.room3` + `AndroidSQLiteDriver`, KSP 2.3.15), Wear Compose Material 3 (`1.7.0`) + `wear-ongoing` 1.1.1, Play Services Location & Wearable  
> **Visibility:** Public  

---

## 1. Project Overview & Architecture

### 1.1 Purpose & Mission
**GPSPY** is an offline-first, high-precision 3D trajectory recording, routine recognition, and location telemetry analysis application for Android (Mobile) and Wear OS (Smartwatches). It provides continuous spatio-temporal tracking, intelligent daily routine analysis (Home, Work, Moving, Outdoor Stay), 3D altitude visualization, and standards-compliant GPX 1.1 export with zero dependency on third-party cloud analytics.

### 1.2 System Architecture & Component Diagram
```
+-----------------------------------------------------------------------------+
|                               GPSPY Architecture                            |
+-----------------------------------------------------------------------------+
|                                                                             |
|  +------------------------+                     +------------------------+  |
|  |     :app (Mobile)      |                     |      :wear (Watch)     |  |
|  |  - MainActivity        |  DataClient / Asset |  - MainActivity        |  |
|  |  - Jetpack Compose M3  |<===================>|  - DashboardViewModel  |  |
|  |  - Dagger-Hilt DI      |  & MessageClient    |  - WearLocationService |  |
|  |  - Routine Analyzer    |                     |  - OfflineTrackSyncer  |  |
|  +------------------------+                     +------------------------+  |
|               |                                              |              |
|               v                                              v              |
|  +-----------------------------------------------------------------------+  |
|  |                           Location Engine                             |  |
|  |  - Foreground LocationTrackingService (Channel + TrackingStateRepo)   |  |
|  |  - FusedLocationProviderClient + Native GnssStatus                    |  |
|  |  - Activity Recognition Transition API (RoutineStateMachine)          |  |
|  +-----------------------------------------------------------------------+  |
|                                       |                                     |
|                                       v                                     |
|  +-----------------------------------------------------------------------+  |
|  |                         Data & Export Layer                           |  |
|  |  - Room 3 Database (AppDatabase v3, MIGRATION_2_3) via KSP            |  |
|  |  - GpxGenerator / GpxExportHelper / RoutineExportHelper (FileProvider)|  |
|  |  - DataStore Preferences (Settings, activeSessionId, calibration)     |  |
|  +-----------------------------------------------------------------------+  |
|                                                                             |
+-----------------------------------------------------------------------------+
```

### 1.3 Key File & Directory Map
| Path | Purpose / Description |
|---|---|
| `app/src/main/java/com/gpsspy/gpstracker/` | Mobile application root package. |
| `app/.../MainActivity.kt` | Main entrypoint for phone UI with Compose navigation and optional foreground-only permission flow. |
| `app/.../service/LocationTrackingService.kt` | Foreground tracking service with sequential `Channel` processing, `START_STICKY` recovery, and `IMPORTANCE_LOW` notification. |
| `app/.../service/TrackingStateRepository.kt` | Singleton DI state holder for live tracking status and location. |
| `app/.../service/RoutineAnalysisManager.kt` | Activity Recognition Transition API manager with `Mutex`-guarded state updates. |
| `app/.../service/RoutineStateMachine.kt` | Pure Kotlin 5-minute stationary debounce and Haversine geofence classifier. |
| `app/.../service/ActivityUpdateReceiver.kt` | `goAsync()` broadcast receiver handling `ActivityTransitionResult`. |
| `app/.../service/WatchSyncService.kt` | Hilt-injected `WearableListenerService` handling remote control messages and `/offline-track/*` Asset imports. |
| `app/.../utils/GpxGenerator.kt` & `GpxExportHelper.kt` | Streaming batched GPX 1.1 XML builder and `FileProvider` share helper. |
| `app/.../utils/RoutineExportHelper.kt` | `FileProvider` JSON routine export helper. |
| `app/.../utils/OfflineTrackParser.kt` | Pure Kotlin JSONL parser for Wear offline track batches. |
| `app/.../update/` | Google Play In-App Updates (`AppUpdateStatus`, `AppUpdateRepository`). |
| `app/src/test/.../` | Unit tests: `GpxGeneratorTest.kt`, `RoutineStateMachineTest.kt`, `OfflineTrackParserTest.kt`, `AppUpdateRepositoryTest.kt`. |
| `wear/src/main/java/com/gpsspy/gpstracker/` | Wear OS standalone companion app (`TransformingLazyColumn` + `DashboardViewModel`). |
| `wear/.../service/WearLocationService.kt` | Wearable foreground location recorder with `OngoingActivity` and JSONL offline buffering. |
| `wear/.../service/WearOfflineTrackStore.kt` & `WearOfflineTrackSyncer.kt` | Local JSONL track store and Wearable Asset batch uploader. |
| `gradle/libs.versions.toml` | Centralized Gradle Version Catalog. |
| `scripts/local_build_check.ps1` | Local build, unit test, Lint, and AAB/APK verification script (Windows PowerShell). |
| `tools/publish_play_internal.py` | Local build, Play Console upload (`gcloud` impersonation), and GitHub Release sync script (`gh` CLI). |

---

## 2. Development, Build & Verification Commands

### 2.1 Prerequisites & Environment Setup
- **JDK:** OpenJDK 17 or higher (`JAVA_HOME` configured).
- **Android SDK:** `compileSdk 37.2`, `minSdk = 37`, `targetSdk = 37`.
- **Gradle:** Gradle `9.9.3` (managed via Gradle Wrapper `./gradlew`).

### 2.2 Build & Compilation Commands
```bash
# Build Mobile Debug APK
./gradlew :app:assembleDebug

# Build Wear OS Debug APK
./gradlew :wear:assembleDebug

# Build Release Android App Bundles (AAB)
./gradlew :app:bundleRelease :wear:bundleRelease
```

### 2.3 Verification & Testing Suite
```bash
# Run all unit tests
./gradlew testDebugUnitTest

# Run specific unit tests
./gradlew :app:testDebugUnitTest --tests "com.gpsspy.gpstracker.utils.GpxGeneratorTest"
./gradlew :app:testDebugUnitTest --tests "com.gpsspy.gpstracker.service.RoutineStateMachineTest"
./gradlew :app:testDebugUnitTest --tests "com.gpsspy.gpstracker.utils.OfflineTrackParserTest"

# Run Android Lint quality checks
./gradlew lint
```

### 2.4 Clean & Reset
```bash
./gradlew clean
```

---

## 3. Coding Standards & Conventions

### 3.1 Code Style & Idioms
- **Kotlin Standard:** Kotlin 2.5+ idioms, immutable data classes, coroutines with structured concurrency (`viewModelScope`, `lifecycleScope`), `compilerOptions` DSL.
- **Dependency Injection:** Use Dagger-Hilt (`@AndroidEntryPoint`, `@HiltViewModel`, `@Inject`) with `androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel`.
- **Modern Jetpack Compose:** Material 3 declarative UI patterns (`SliderState`, `TextFieldState`, `TransformingLazyColumn` on Wear) without direct View hierarchy manipulation.

### 3.2 File & Module Organization
- Keep business logic in domain/state-machine classes, database DAOs in data layers, and UI Composables in feature-specific packages.
- Shared constants, XML/JSONL parsers, and `FileProvider` export helpers belong in `utils/`.

### 3.3 State Management & Error Handling
- Use Kotlin `StateFlow` for reactive UI state and `Channel` / `Flow` for one-shot UI events.
- Gracefully handle location provider disablement (GPS turned off, airplane mode, missing `Geocoder`) and display actionable dialogs/messages.

---

## 4. Safety, Security & Resource Constraints

### 4.1 Secrets & Environment Management
- **Keystore Credentials:** Never commit keystores, `keystore.properties`, signing passwords, or `play-console-key.json` into source control. Supply via `keystore.properties` (git-ignored), Gradle project properties (`-Pandroid.signingConfigs.release.storeFile=...`), or environment variables. Play Console publishing uses `gcloud` service-account impersonation via `tools/publish_play_internal.py`.

### 4.2 Android Platform & Power Constraints
- **Foreground Service Policy:** Declare and maintain `FOREGROUND_SERVICE_LOCATION` for both `:app` and `:wear` tracking services.
- **Battery Optimization:** Dynamically throttle location update intervals when the device is detected as `STILL` by the Activity Recognition Transition API. Avoid unnecessary partial wake locks.
- **Privacy Compliance:** Maintain prominent disclosure for background location access (`allowBackup="false"` on both mobile and wear); all GPS records are strictly local to the device Room 3 database.

### 4.3 Git & Branch Workflow
- **Default Branch:** `main`.
- **Commit Standards:** Use conventional commit messages: `feat:`, `fix:`, `docs:`, `refactor:`, `test:`, `chore:`.
