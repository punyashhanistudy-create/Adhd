# FocusDrive v2.0 — Native Android (Kotlin + Jetpack Compose + OpenGL ES + Room)

Original, offline-first adaptive 3D attention-training, everyday executive-functioning, and research-oriented Android application built with Kotlin, Jetpack Compose, OpenGL ES 2.0/3.0, Room, WorkManager, and Android motion sensors.

> **BUILD / TEST STATUS: NOT COMPILED, NOT RUN.**  
> This project was authored inside a Linux Node.js sandbox **without** Java/JDK, Gradle, the Android SDK, or an Android emulator. No Gradle compilation, APK build, JUnit execution, or device/emulator testing was run here.

---

## Local / CI Build Commands (Requires JDK 17 + Android SDK 35)
If regenerating the Gradle wrapper locally, run `gradle wrapper --gradle-version 8.9` (a Gradle 8.9 wrapper jar is already included in `gradle/wrapper/`).

```bash
./gradlew test
./gradlew assembleDebug
```

Debug APK output path: `app/build/outputs/apk/debug/app-debug.apk`.  
GitHub Actions workflow: `.github/workflows/build-android.yml` (runs unit tests, `assembleDebug`, and unsigned `assembleRelease` check).

---

## Key Architecture (`FD-PROTO-0.1-DRAFT`)
- **Stack:** Kotlin `2.0.21`, Jetpack Compose (BOM `2024.12.01`), Room `2.6.1` (`DB_VERSION = 2` with non-destructive `MIGRATION_1_2`), WorkManager `2.10.0`, `compileSdk 35`, `minSdk 26`, `targetSdk 35`.
- **Research Layer (`research/`):**
  - `ResearchCore.kt`: monotonic `SessionLog`, `seededRandom`, 20-resolved-trial `Staircase` (±0.1 step, optional `lockedLevel` 1.0–10.0), and pure `ResearchMetrics` (unclamped log-linear `d'` & `c`, sample SD `n-1`, CV, `exGaussian` only for `n >= 30`, `blockSlope`).
  - `SessionAnalytics.kt`: derives separate per-session metrics from raw append-only `events` without combining them into any composite score.
- **Database & Exports (`data/`):**
  - Room tables include `sessions` (with full session metadata), `events(session_id, t_ns, type, id, kind, rt_ms, value)`, and `audit_log(ts, action, detail)`.
  - `android:allowBackup="false"` and `res/xml/data_extraction_rules.xml` exclude `database` and `sharedpref`.
  - Exports use `FileProvider` (`cacheDir/exports/`) with `Intent.EXTRA_STREAM` (no `Intent.EXTRA_TEXT`).
- **Gameplay & UI (`gl/`, `sensor/`, `ui/`):**
  - 3D OpenGL ES engine with `TYPE_ROTATION_VECTOR` real-time tilt + touch/drag fallback.
  - Additive-only cosmetic **Focus Points** (never subtracted for errors; never feed metrics or `Staircase`), personal best/last comparison, calm feedback without flashing/strobing, system Reduce Motion respected, and gentle 5–10 min break hints.
  - **Research Mode** sits behind **Settings → Research Mode**, gated by *"Study team confirms valid consent/assent and ethics approval"*.
- **Unit Tests (`app/src/test/`):**
  - `research/ResearchCoreTest.kt`, `research/SessionAnalyticsTest.kt`, `AdaptiveEngineTest.kt`, `ResearchAndAnalyticsTest.kt`, `FocusSessionEngineTest.kt`, `WorkingMemoryEngineTest.kt`.
- **Documentation (`docs/`):**
  - `DATA_DICTIONARY.md`, `PRIVACY_POLICY_TEMPLATE.md`, `USER_GUIDE.md`, `SCIENTIFIC_AND_IP_NOTES.md`.

---

## Notice
*These are in-game performance measures. They do not diagnose or treat ADHD.* FocusDrive is an original project and does not copy proprietary code, assets, or branding from EndeavorRx/EndeavorOTC.
