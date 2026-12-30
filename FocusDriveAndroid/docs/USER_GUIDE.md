# FocusDrive — User Guide & Samsung Installation

## 1. Installing the APK on a Samsung Phone

### Via GitHub Actions (No Android Studio Required)
1. Download `FocusDrive-Android-Studio.zip` from the web app and unzip it.
2. Push or upload the contents of `FocusDriveAndroid/` (including hidden `.github/workflows/build-android.yml`) to a GitHub repository.
3. Open your repository's **Actions** tab, wait for **Build Android APK** to complete (or trigger it manually with **Run workflow**).
4. Open the completed workflow run and download the **FocusDrive-debug-apk** artifact (`.zip` containing `app-debug.apk`).
5. On your Samsung phone, unzip the artifact and tap `app-debug.apk`.
6. If prompted by One UI, enable **Settings → Security and privacy → Install unknown apps** for your file manager or browser, then tap **Install**.

*(An unsigned `app-release-unsigned.apk` artifact is also produced by CI purely to verify R8/ProGuard shrinking and cannot be installed until signed with your own keystore.)*

### Via Android Studio
1. Open `FocusDriveAndroid/` in **Android Studio Ladybug / Meerkat** or newer (JDK 17).
2. Allow Gradle Sync to complete and install **Android SDK Platform 35** if prompted.
3. Run `./gradlew test` and `./gradlew assembleDebug`, or click **Run ▶** on an Android device/emulator (API 26–35).

---

## 2. Navigation Overview
- **Home:** Quick launch for a practice run, next everyday task, focus session shortcut, and calm daily snapshot.
- **Train:** Duration presets (5 & 10 min labelled **Recommended**), optional in-drive **1-Back working memory cues**, and standalone **1-Back / 2-Back Working Memory** practice dialog.
- **Plan:** Tasks with subtasks, 2-minute quick-start cue, resume cues, and daily routines.
- **Focus:** Flexible focus timer with circular progress ring, pause/resume, distraction logger, and guided 4-4-4-4 box-breathing reset.
- **Progress:** Displays **Everyday Activity** and **Separate In-Game Performance Measures** (never merged into a single score), plus `FileProvider` CSV/JSON file exports.
- **Settings → Research Mode:** Dedicated isolated research screen gated by consent confirmation (*"Study team confirms valid consent/assent and ethics approval"*).

---

## 3. Controls & Accessibility
- **Real-Time Tilt Steering:** Uses Android's `TYPE_ROTATION_VECTOR` sensor (automatic accelerometer + magnetometer fallback) with portrait/landscape remapping and a **Recenter** button.
- **Touch & Drag Alternatives:** Press-and-hold **Left / Right / Center** buttons or drag across the 3D playfield. Toggle **Left-Handed Controls** in **Settings**.
- **ADHD-Friendly Feedback:** Cosmetic **Focus Points** only add for hits and streaks (never subtract for errors), calm neutral feedback avoids flashing/strobing, system **Reduce Motion** is respected, and gentle break hints appear around 5 and 10 minutes.

---

## 4. Research Mode (`FD-PROTO-0.1-DRAFT`)
1. Open **Settings → Research Mode**.
2. Enter/generate a pseudonymous participant code (`FD-P-XXXXXX`), choose study arm (`control` / `intervention` / `pilot`), visit (`baseline` / `followup`), duration, optional RNG seed, and **Adaptive Staircase** vs **Fixed Difficulty (1.0–10.0)**.
3. Confirm the mandatory consent checkbox before launching.
4. Export **Sessions CSV**, **Raw Events CSV**, or **Research JSON Bundle** (with `data_dictionary` and `audit_log`) as files via Android `FileProvider`.

---

## 5. Notice
*These are in-game performance measures. They do not diagnose or treat ADHD.* All data stays local on your device unless you manually trigger a file export.
