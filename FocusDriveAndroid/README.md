# FocusDrive — Native Android (Kotlin + Jetpack Compose + OpenGL ES)

Original adaptive dual-task 3D attention-training game converted to a complete, standalone Android Studio project.

> **Environment Note:** This project was generated inside a web/Node.js sandbox that does not include the JDK, Gradle, Android SDK, or an Android emulator. Open it in **Android Studio** to run Gradle Sync, compile the APK, run unit tests, and verify on an emulator or physical Android device.

## Architecture & Key Features
- **UI & Navigation:** 100% Jetpack Compose + Material 3 dark theme (`Welcome`, `SelectSession`, `Instructions`, `Profile`, `GameplayHud`, `Results`, `Dashboard`, `Settings`).
- **3D Rendering:** Native `GLSurfaceView` + OpenGL ES 2.0/3.0 lighting & fog shader (`FocusDriveRenderer`, `GeometryBuilder`, `ShaderProgram`) with procedural hover-vehicle, target shapes (Sphere, Hex Prism, Diamond), No-Go octagon, hazard barriers, overhead gates, skyline monoliths, speed lines, particles, and portrait/landscape dynamic FOV.
- **Real-Time Phone Tilt:** `RotationVectorTiltController` backed by `Sensor.TYPE_ROTATION_VECTOR` with automatic display-rotation coordinate remapping for both **portrait** and **landscape** orientations, plus `TYPE_ACCELEROMETER` + `TYPE_MAGNETIC_FIELD` fallback, neutral recentering, deadzone, and smoothing.
- **Touch & Drag Fallback:** Press-and-hold Left / Right buttons, Center button, direct drag steering on the 3D surface, and left-handed button order option.
- **Adaptive Difficulty (1.0 – 10.0):** Rolling 10-second heuristic staircase (`AdaptiveEngine.kt`) with double waves, swaying stimuli, faster speed, shorter rule switches, and dual-task Go/No-Go flank tap prompts.
- **Offline Persistence:** Built-in SQLite (`LocalRepository.kt`) for session history + `SharedPreferences` for profile & settings, plus shareable CSV and JSON exports. Zero KSP/kapt annotation processor setup required.
- **Audio & Haptics:** Offline procedural `AudioTrack` PCM tones and Android `VibrationEffect` cues (`SoundHaptics.kt`).
- **Icon & Splash Screen:** Vector adaptive launcher icon + Android 12+ `androidx.core:core-splashscreen`.

## How to Build & Run in Android Studio
1. Extract or open the `FocusDriveAndroid/` folder in **Android Studio Ladybug / Meerkat** (or newer) with JDK 17.
2. Let Android Studio sync Gradle and install **SDK Platform 35** if prompted.
3. Run unit tests: `./gradlew test` (or right-click `AdaptiveEngineTest` → Run).
4. Select an **Android Emulator (API 26–35)** or a connected Android phone and click **Run ▶**.
   - On an emulator, test tilt controls via **Extended Controls → Virtual Sensors → Device Pose / Move**.
   - On a physical phone, tilt steering uses the hardware Rotation Vector sensor automatically; tap the Compass icon in the top-right HUD to recenter your neutral holding angle.

## Scientific Integrity
FocusDrive is an original experimental educational game — not an FDA-cleared medical device. Sensitivity (`d'`), RT variability (SD), omission rate, and in-game performance bands measure task performance inside the game only and do not diagnose, grade, or treat ADHD.
