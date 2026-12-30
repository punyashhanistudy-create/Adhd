# Privacy Policy — FocusDrive 2.0

**Effective Date:** December 30, 2026

FocusDrive 2.0 is built with an **offline-first, privacy-by-design** architecture.

## 1. Data Collected & Stored Locally

All data is stored **exclusively on your device** in local SQLite (`focusdrive_local.db`, schema v2) and `SharedPreferences`:
- Pseudonymous local profile identifier (random UUID generated on-device).
- Optional display name and personal practice note entered by the user.
- Standardised assessment sessions, immutable trial-level timestamps/responses, validity flags, and derived task metrics.
- Adaptive training sessions, difficulty progression history, and motor steering statistics.
- Device hardware summary (`manufacturer`, `model`, `Android API level`) for local latency context.

## 2. Permissions & Third-Party SDKs

- **Permissions requested:** `VIBRATE` only (for optional haptic cues).
- **No** `INTERNET`, camera, microphone, location, contacts, or storage permissions.
- **No** advertising SDKs, analytics trackers, crash-upload services, or cloud servers.

## 3. Data Sharing & Export

FocusDrive never automatically uploads data. Users can explicitly export their own JSON/CSV backups via the standard Android share sheet.

## 4. Retention & Deletion

Data remains locally on your device until you either:
1. Delete individual sessions/assessments in the Dashboard,
2. Tap **Delete All Local Records Permanently** under **Settings → Privacy & Local Data Storage**, or
3. Uninstall the application.

## 5. Non-Medical Notice

FocusDrive 2.0 is an experimental educational game and cognitive-task platform. It does not diagnose, treat, cure, or prevent ADHD or any medical condition.
